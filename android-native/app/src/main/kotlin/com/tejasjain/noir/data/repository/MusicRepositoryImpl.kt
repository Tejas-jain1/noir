package com.tejasjain.noir.data.repository

import com.tejasjain.noir.data.local.LocalAudioScanner
import com.tejasjain.noir.data.mapper.toDomain
import com.tejasjain.noir.data.mapper.toEntity
import com.tejasjain.noir.database.dao.SongDao
import com.tejasjain.noir.domain.model.AudioSource
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.domain.repository.MusicRepository
import com.tejasjain.noir.domain.repository.OnlineDiscoveryFeed
import com.tejasjain.noir.domain.repository.PreferencesRepository
import com.tejasjain.noir.network.saavn.SaavnAlbumDetails
import com.tejasjain.noir.network.saavn.SaavnApi
import com.tejasjain.noir.network.saavn.SaavnArtistDetails
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class MusicRepositoryImpl @Inject constructor(
    private val songDao: SongDao,
    private val localAudioScanner: LocalAudioScanner,
    private val saavnApi: SaavnApi,
    private val preferencesRepository: PreferencesRepository
) : MusicRepository {

    private val _discoveryFeed = MutableStateFlow(OnlineDiscoveryFeed())
    private val discoveryMutex = Mutex()
    private val onlineSongCache = ConcurrentHashMap<String, Song>()
    private val queryCache = ConcurrentHashMap<String, CachedQueryResult>()
    private var rotationIndex = 0

    override fun observeAllSongs(): Flow<List<Song>> =
        songDao.observeAllSongs().map { list -> list.map { it.toDomain() } }

    override fun observeLocalSongs(): Flow<List<Song>> =
        songDao.observeBySource(AudioSource.LOCAL_DEVICE.name).map { list -> list.map { it.toDomain() } }

    override fun observeOnlineDiscovery(): StateFlow<OnlineDiscoveryFeed> =
        _discoveryFeed.asStateFlow()

    override fun searchSongs(query: String): Flow<List<Song>> =
        if (query.isBlank()) {
            observeAllSongs()
        } else {
            songDao.searchSongs(query.trim()).map { list -> list.map { it.toDomain() } }
        }

    override fun observeSongsByArtist(artist: String): Flow<List<Song>> =
        songDao.observeByArtist(artist).map { list -> list.map { it.toDomain() } }

    override fun observeSongsByAlbum(album: String): Flow<List<Song>> =
        songDao.observeByAlbum(album).map { list -> list.map { it.toDomain() } }

    override suspend fun getSongById(songId: String): Song? =
        onlineSongCache[songId] ?: songDao.getSongById(songId)?.toDomain()

    override suspend fun refreshLocalLibrary(): Result<Int> = runCatching {
        val scanned = localAudioScanner.scanUserAudio()
        if (scanned.isEmpty()) {
            songDao.deleteAllBySource(AudioSource.LOCAL_DEVICE.name)
            0
        } else {
            val entities = scanned.map { it.toEntity() }
            songDao.upsertSongs(entities)
            songDao.deleteStaleBySource(
                source = AudioSource.LOCAL_DEVICE.name,
                activeIds = entities.map { it.id }
            )
            entities.size
        }
    }

    override suspend fun refreshOnlineDiscovery(forceRefresh: Boolean): Result<OnlineDiscoveryFeed> =
        discoveryMutex.withLock {
            val current = _discoveryFeed.value
            val now = System.currentTimeMillis()
            if (!forceRefresh &&
                current.allTracks.isNotEmpty() &&
                now - current.lastUpdatedMs < DISCOVERY_TTL_MS
            ) {
                return@withLock Result.success(current.copy(isLoading = false))
            }

            if (forceRefresh) {
                rotationIndex = (rotationIndex + 1) % NEW_RELEASE_QUERIES.size
            }

            _discoveryFeed.update {
                it.copy(isLoading = true, errorMessage = null)
            }

            val prefs = runCatching { preferencesRepository.preferences.first() }.getOrNull()
            val newReleaseQuery = NEW_RELEASE_QUERIES[rotationIndex % NEW_RELEASE_QUERIES.size]
            val recommendedQuery = buildRecommendationQuery(
                favoriteGenres = prefs?.favoriteGenres.orEmpty(),
                favoriteArtists = prefs?.favoriteArtists.orEmpty(),
                rotation = rotationIndex
            )
            val trendingPage = if (forceRefresh) (rotationIndex % 3) + 1 else 1

            return@withLock runCatching {
                coroutineScope {
                    val trendingDeferred = async {
                        runCatching {
                            saavnApi.getTrending(page = trendingPage)
                        }
                    }
                    val newReleasesDeferred = async {
                        runCatching {
                            saavnApi.search(
                                query = newReleaseQuery,
                                maxResults = 18
                            )
                        }
                    }
                    val recommendedDeferred = async {
                        runCatching {
                            saavnApi.search(
                                query = recommendedQuery,
                                maxResults = 18
                            )
                        }
                    }

                    val trendingResult = trendingDeferred.await()
                    val newReleasesResult = newReleasesDeferred.await()
                    val recommendedResult = recommendedDeferred.await()

                    val trending = diversifyFeedByArtwork(
                        trendingResult.getOrDefault(emptyList())
                    ).take(16)
                    val seenIds = trending.mapTo(mutableSetOf()) { it.id }

                    val newReleases = diversifyFeedByArtwork(
                        newReleasesResult.getOrDefault(emptyList()).filter { seenIds.add(it.id) }
                    ).take(16)

                    val recommended = diversifyFeedByArtwork(
                        recommendedResult.getOrDefault(emptyList()).filter { seenIds.add(it.id) }
                    ).take(16)

                    val combined = (recommended + newReleases + trending).distinctBy { it.id }
                    if (combined.isEmpty()) {
                        val firstError = trendingResult.exceptionOrNull()
                            ?: newReleasesResult.exceptionOrNull()
                            ?: recommendedResult.exceptionOrNull()
                        throw firstError ?: IllegalStateException("Unable to load tracks from JioSaavn.")
                    }

                    combined.forEach { song -> onlineSongCache[song.id] = song }

                    val heroPool = diversifyFeedByArtwork(
                        buildList {
                            recommended.filter { !it.artworkUri.isNullOrBlank() }.take(2).forEach(::add)
                            trending.filter { !it.artworkUri.isNullOrBlank() }.take(2).forEach(::add)
                            newReleases.filter { !it.artworkUri.isNullOrBlank() }.take(2).forEach(::add)
                        }.distinctBy { it.id },
                        maxPerAlbum = 1
                    ).take(5)

                    val feed = OnlineDiscoveryFeed(
                        isLoading = false,
                        trendingTracks = trending,
                        newReleases = newReleases,
                        recommendedTracks = recommended,
                        heroTracks = heroPool,
                        errorMessage = null,
                        lastUpdatedMs = System.currentTimeMillis()
                    )
                    _discoveryFeed.value = feed
                    feed
                }
            }.onFailure { err ->
                _discoveryFeed.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "Unable to reach JioSaavn."
                    )
                }
            }
        }

    override suspend fun searchOnlineMusic(query: String, maxResults: Int): Result<List<Song>> =
        runCatching {
            val clean = query.trim()
            if (clean.isBlank()) return@runCatching emptyList()

            val cacheKey = "${clean.lowercase()}_$maxResults"
            val cached = queryCache[cacheKey]
            val now = System.currentTimeMillis()
            if (cached != null && now - cached.timestampMs < QUERY_TTL_MS) {
                return@runCatching cached.songs
            }

            val results = saavnApi.search(query = clean, maxResults = maxResults)
            results.forEach { song -> onlineSongCache[song.id] = song }
            queryCache[cacheKey] = CachedQueryResult(results, now)
            results
        }

    override suspend fun fetchOnlineMoodTracks(moodQuery: String): Result<List<Song>> =
        searchOnlineMusic(query = moodQuery, maxResults = 16)

    override suspend fun fetchArtistDetails(artistName: String): Result<SaavnArtistDetails?> =
        runCatching {
            val details = saavnApi.getArtistDetails(artistName)
            details?.tracks?.forEach { onlineSongCache[it.id] = it }
            details
        }

    override suspend fun fetchAlbumDetails(albumTitle: String): Result<SaavnAlbumDetails?> =
        runCatching {
            val details = saavnApi.getAlbumDetails(albumTitle)
            details?.tracks?.forEach { onlineSongCache[it.id] = it }
            details
        }

    private fun diversifyFeedByArtwork(tracks: List<Song>, maxPerAlbum: Int = 2): List<Song> {
        if (tracks.size <= 1) return tracks
        val counts = HashMap<String, Int>()
        val primary = mutableListOf<Song>()
        val deferred = mutableListOf<Song>()
        for (track in tracks) {
            val key = track.album.ifBlank { track.artworkUri ?: track.id }.lowercase().trim()
            val count = counts[key] ?: 0
            if (count < maxPerAlbum) {
                counts[key] = count + 1
                primary.add(track)
            } else {
                deferred.add(track)
            }
        }
        return primary + deferred
    }

    private fun buildRecommendationQuery(
        favoriteGenres: Set<String>,
        favoriteArtists: Set<String>,
        rotation: Int
    ): String {
        val artistList = favoriteArtists.toList()
        if (artistList.isNotEmpty()) {
            return "${artistList[rotation % artistList.size]} songs"
        }
        val genreList = favoriteGenres.toList()
        if (genreList.isNotEmpty()) {
            return "${genreList[rotation % genreList.size]} hits"
        }
        return GUEST_DISCOVERY_QUERIES[rotation % GUEST_DISCOVERY_QUERIES.size]
    }

    private data class CachedQueryResult(
        val songs: List<Song>,
        val timestampMs: Long
    )

    companion object {
        private const val DISCOVERY_TTL_MS = 15 * 60 * 1000L
        private const val QUERY_TTL_MS = 5 * 60 * 1000L

        private val NEW_RELEASE_QUERIES = listOf(
            "new songs 2025",
            "latest hindi songs",
            "latest hits",
            "new pop songs",
            "new punjabi releases",
            "top songs 2025"
        )

        private val GUEST_DISCOVERY_QUERIES = listOf(
            "bollywood hits",
            "lo-fi chillhop beats",
            "top hits 2025",
            "indie pop songs",
            "punjabi pop hits",
            "electronic dance music"
        )
    }
}
