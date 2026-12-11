package com.tejasjain.noir.ui.search

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.domain.repository.LibraryRepository
import com.tejasjain.noir.domain.repository.MusicRepository
import com.tejasjain.noir.playback.PlaybackState
import com.tejasjain.noir.playback.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BrowseGenreCategory(
    val id: String,
    val label: String,
    val subtitle: String,
    val discoveryQuery: String,
    val startColor: Color,
    val endColor: Color,
    val keywords: List<String>
)

val NOIR_GENRE_CATEGORIES = listOf(
    BrowseGenreCategory(
        id = "hits",
        label = "Top Hits",
        subtitle = "Popular chart-toppers and global favorites",
        discoveryQuery = "top global hits",
        startColor = Color(0xFFD97706),
        endColor = Color(0xFFF59E0B),
        keywords = listOf("hit", "top", "remix", "pop", "chart")
    ),
    BrowseGenreCategory(
        id = "bollywood",
        label = "Bollywood",
        subtitle = "Iconic & modern Hindi cinema soundtracks",
        discoveryQuery = "bollywood hits hindi songs",
        startColor = Color(0xFFBE123C),
        endColor = Color(0xFFF43F5E),
        keywords = listOf("bollywood", "hindi", "arijit", "pritam", "shreya", "rahman", "filmi", "dil", "ishq")
    ),
    BrowseGenreCategory(
        id = "punjabi",
        label = "Punjabi Party",
        subtitle = "High-energy Punjabi club & Bhangra anthems",
        discoveryQuery = "punjabi party hits songs",
        startColor = Color(0xFF7C3AED),
        endColor = Color(0xFFA855F7),
        keywords = listOf("punjabi", "diljit", "ap dhillon", "sidhu", "karan", "jatt", "bhangra", "guru")
    ),
    BrowseGenreCategory(
        id = "lofi",
        label = "Lo-Fi & Chill",
        subtitle = "Laid-back lo-fi remixes and chill instrumentals",
        discoveryQuery = "lofi chillhop beats relax",
        startColor = Color(0xFF059669),
        endColor = Color(0xFF10B981),
        keywords = listOf("lofi", "lo-fi", "chill", "slowed", "reverb", "acoustic", "ambient", "soft")
    ),
    BrowseGenreCategory(
        id = "hiphop",
        label = "Hip-Hop",
        subtitle = "Hard-hitting hip-hop bars, rap & trap tracks",
        discoveryQuery = "hip hop rap hits music",
        startColor = Color(0xFF1D4ED8),
        endColor = Color(0xFF3B82F6),
        keywords = listOf("hip", "hop", "rap", "trap", "kendrick", "drake", "divine", "raftaar", "krsna")
    ),
    BrowseGenreCategory(
        id = "pop",
        label = "Pop",
        subtitle = "Chart-topping pop hits and global earworms",
        discoveryQuery = "pop hits songs",
        startColor = Color(0xFFDB2777),
        endColor = Color(0xFFEC4899),
        keywords = listOf("pop", "weeknd", "taylor", "dua", "bruno", "ariana", "billie", "synth")
    ),
    BrowseGenreCategory(
        id = "romantic",
        label = "Romantic",
        subtitle = "Heartfelt melodies and soulful love songs",
        discoveryQuery = "romantic love songs melodies",
        startColor = Color(0xFF9333EA),
        endColor = Color(0xFFEC4899),
        keywords = listOf("love", "romantic", "pyar", "ishq", "heart", "soul", "ballad", "melody")
    ),
    BrowseGenreCategory(
        id = "workout",
        label = "Workout",
        subtitle = "Upbeat pump-up tracks to power your session",
        discoveryQuery = "workout gym motivation music",
        startColor = Color(0xFFC2410C),
        endColor = Color(0xFFF97316),
        keywords = listOf("workout", "gym", "pump", "energy", "power", "bass", "rock", "run")
    )
)

data class SearchUiState(
    val query: String = "",
    val activeCategory: BrowseGenreCategory? = null,
    val results: List<Song> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isGenreCuratedFallback: Boolean = false,
    val recentTracks: List<Song> = emptyList(),
    val tileArtworks: List<String?> = emptyList(),
    val likedIds: Set<String> = emptySet()
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val musicRepository: MusicRepository,
    private val libraryRepository: LibraryRepository,
    private val playerController: PlayerController
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _activeCategory = MutableStateFlow<BrowseGenreCategory?>(null)
    val playbackState: StateFlow<PlaybackState> = playerController.playbackState

    private data class RemoteSearchState(
        val songs: List<Song> = emptyList(),
        val isLoading: Boolean = false,
        val errorMessage: String? = null
    )

    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    private val remoteSearchFlow = combine(
        _query.debounce(350L).distinctUntilChanged(),
        _activeCategory
    ) { q, category -> q to category }
        .flatMapLatest { (q, category) ->
            flow {
                val targetQuery = when {
                    category != null -> category.discoveryQuery
                    q.isNotBlank() -> q.trim()
                    else -> ""
                }
                if (targetQuery.isBlank()) {
                    emit(RemoteSearchState())
                    return@flow
                }
                emit(RemoteSearchState(isLoading = true))
                val result = musicRepository.searchOnlineMusic(targetQuery, maxResults = 20)
                result.fold(
                    onSuccess = { list ->
                        emit(RemoteSearchState(songs = list, isLoading = false, errorMessage = null))
                    },
                    onFailure = { err ->
                        emit(
                            RemoteSearchState(
                                songs = emptyList(),
                                isLoading = false,
                                errorMessage = err.localizedMessage ?: "Search failed."
                            )
                        )
                    }
                )
            }
        }

    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    private val localSearchFlow = _query.debounce(180L).flatMapLatest { q ->
        musicRepository.searchSongs(q)
    }

    private data class LibrarySnapshot(
        val allSongs: List<Song>,
        val discoveryTracks: List<Song>,
        val recent: List<Song>,
        val likedIds: Set<String>
    )

    private val librarySnapshotFlow = combine(
        musicRepository.observeAllSongs(),
        musicRepository.observeOnlineDiscovery(),
        libraryRepository.observeListeningHistory(limit = 12),
        libraryRepository.observeLikedSongs()
    ) { allSongs, discovery, history, liked ->
        LibrarySnapshot(
            allSongs = allSongs,
            discoveryTracks = discovery.allTracks,
            recent = history.map { it.song }.distinctBy { it.id },
            likedIds = liked.map { it.id }.toSet()
        )
    }

    val uiState: StateFlow<SearchUiState> = combine(
        _query,
        _activeCategory,
        remoteSearchFlow,
        localSearchFlow,
        librarySnapshotFlow
    ) { q, category, remote, localResults, snapshot ->
        val tilePool = (snapshot.recent + snapshot.discoveryTracks + snapshot.allSongs)
            .distinctBy { it.id }
            .mapNotNull { it.artworkUri }
        val tileArts = NOIR_GENRE_CATEGORIES.indices.map { idx ->
            if (tilePool.isNotEmpty()) tilePool[idx % tilePool.size] else null
        }

        val (finalResults, isFallback) = when {
            category != null -> {
                val localMatches = snapshot.allSongs.filter { song ->
                    val haystack = "${song.title} ${song.artist} ${song.album}".lowercase()
                    category.keywords.any { kw -> haystack.contains(kw) }
                }
                val merged = (remote.songs + localMatches).distinctBy { it.id }
                if (merged.isNotEmpty() || remote.isLoading) {
                    merged to false
                } else {
                    val pool = (snapshot.discoveryTracks + snapshot.allSongs).distinctBy { it.id }
                    val offset = NOIR_GENRE_CATEGORIES.indexOf(category).coerceAtLeast(0)
                    val rotated = if (pool.isEmpty()) {
                        emptyList()
                    } else {
                        val split = offset % pool.size
                        (pool.drop(split) + pool.take(split)).take(16)
                    }
                    rotated to rotated.isNotEmpty()
                }
            }
            q.isNotBlank() -> {
                val merged = (remote.songs + localResults).distinctBy { it.id }
                merged to false
            }
            else -> emptyList<Song>() to false
        }

        SearchUiState(
            query = q,
            activeCategory = category,
            results = finalResults,
            isLoading = remote.isLoading,
            errorMessage = if (finalResults.isEmpty()) remote.errorMessage else null,
            isGenreCuratedFallback = isFallback,
            recentTracks = snapshot.recent,
            tileArtworks = tileArts,
            likedIds = snapshot.likedIds
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SearchUiState()
    )

    fun onQueryChange(newQuery: String) {
        if (newQuery.isNotBlank() && _activeCategory.value != null) {
            _activeCategory.value = null
        }
        _query.value = newQuery
    }

    fun selectCategory(category: BrowseGenreCategory) {
        _query.value = ""
        _activeCategory.value = category
    }

    fun clearToBrowse() {
        _query.value = ""
        _activeCategory.value = null
    }

    fun playSong(song: Song, queue: List<Song>) {
        if (playbackState.value.currentSong?.id == song.id) {
            playerController.togglePlayPause()
        } else {
            playerController.playSong(song, queue)
        }
    }

    fun playAllResults(shuffle: Boolean = false) {
        val list = uiState.value.results
        if (list.isEmpty()) return
        val target = if (shuffle) list.shuffled() else list
        playerController.playSong(target.first(), target)
    }

    fun clearRecents() {
        viewModelScope.launch { libraryRepository.clearHistory() }
    }

    fun toggleLike(song: Song) {
        viewModelScope.launch { libraryRepository.toggleLike(song) }
    }

    fun addToQueue(song: Song) = playerController.addToQueue(song)

    fun playNext(song: Song) = playerController.playNext(song)
}
