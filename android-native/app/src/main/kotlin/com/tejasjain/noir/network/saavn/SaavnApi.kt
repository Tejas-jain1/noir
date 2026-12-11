package com.tejasjain.noir.network.saavn

import com.tejasjain.noir.domain.model.AudioSource
import com.tejasjain.noir.domain.model.Song
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

data class SaavnArtistDetails(
    val id: String,
    val name: String,
    val portraitUrl: String?,
    val monthlyListeners: String,
    val genre: String,
    val tracks: List<Song>
)

data class SaavnAlbumDetails(
    val id: String,
    val title: String,
    val artist: String,
    val posterUrl: String?,
    val year: Int,
    val tracks: List<Song>
)

@Singleton
class SaavnApi @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json
) {
    /**
     * Fetches official JioSaavn Top Trending chart or rotated popular Hindi/Pop hits.
     */
    suspend fun getTrending(page: Int = 1): List<Song> {
        if (page <= 1) {
            val chartJson = fetchJson(
                "__call=playlist.getDetails&_format=json&listid=$TRENDING_PLAYLIST_ID&api_version=4&ctx=web6dot0"
            )
            val listArray = chartJson?.array("list")
            if (listArray != null && listArray.isNotEmpty()) {
                val tracks = listArray
                    .mapNotNull { (it as? JsonObject)?.let(::formatSaavnTrack) }
                    .filter { it.isPlayable }
                if (tracks.isNotEmpty()) {
                    return resolveCanonicalPostersForTopTracks(tracks, maxToResolve = 8)
                }
            }
        }
        val query = if (page % 2 == 0) "latest bollywood hits" else "top hindi songs"
        return search(query, maxResults = 24)
    }

    /**
     * Multi-tier JioSaavn song search with autocomplete spell-correction, artist top tracks,
     * deduplication, and automatic 500x500 original film/album poster resolution.
     */
    suspend fun search(query: String, maxResults: Int = 30): List<Song> {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return emptyList()

        return coroutineScope {
            val primaryDeferred = async {
                fetchJson(
                    "__call=search.getResults&_format=json&_marker=0&api_version=4&ctx=web6dot0&q=${encode(cleanQuery)}&n=40&p=1"
                )
            }
            val autoDeferred = async {
                fetchJson(
                    "__call=autocomplete.get&_format=json&_marker=0&ctx=web6dot0&query=${encode(cleanQuery.lowercase())}"
                )
            }
            val needsSongsSuffix = !SONG_QUERY_REGEX.containsMatchIn(cleanQuery)
            val suffixDeferred = if (needsSongsSuffix) {
                async {
                    fetchJson(
                        "__call=search.getResults&_format=json&_marker=0&api_version=4&ctx=web6dot0&q=${encode("$cleanQuery songs")}&n=25&p=1"
                    )
                }
            } else {
                null
            }

            val primaryData = primaryDeferred.await()
            val autoData = autoDeferred.await()
            val suffixData = suffixDeferred?.await()

            val candidateItems = mutableListOf<JsonObject>()
            primaryData?.array("results")?.forEach { (it as? JsonObject)?.let(candidateItems::add) }

            if (autoData != null) {
                val topQuery = autoData.obj("topquery")?.array("data")?.firstOrNull() as? JsonObject
                val correctedTitle = topQuery?.str("title")?.let(SaavnArtworkUtils::decodeHtml)
                if (!correctedTitle.isNullOrBlank() &&
                    !correctedTitle.equals(cleanQuery, ignoreCase = true)
                ) {
                    val correctedData = fetchJson(
                        "__call=search.getResults&_format=json&_marker=0&api_version=4&ctx=web6dot0&q=${encode(correctedTitle)}&n=20&p=1"
                    )
                    correctedData?.array("results")?.forEach { (it as? JsonObject)?.let(candidateItems::add) }
                }

                val artistMatch = if (topQuery?.str("type") == "artist") {
                    topQuery
                } else {
                    autoData.obj("artists")?.array("data")?.firstOrNull() as? JsonObject
                }
                val artistId = artistMatch?.str("id")
                if (!artistId.isNullOrBlank()) {
                    val artistPage = fetchJson(
                        "__call=artist.getArtistPageDetails&_format=json&artistId=${encode(artistId)}&n=20"
                    )
                    val topSongsArray = extractTopSongsArray(artistPage)
                    topSongsArray.forEach { (it as? JsonObject)?.let(candidateItems::add) }
                }
            }

            suffixData?.array("results")?.forEach { (it as? JsonObject)?.let(candidateItems::add) }

            val formatted = candidateItems
                .mapNotNull(::formatSaavnTrack)
                .filter { it.isPlayable }

            if (formatted.isEmpty()) return@coroutineScope emptyList()

            // Prefer studio albums over compilation repackages, then deduplicate by ID & title+artist
            val sorted = formatted.sortedBy {
                if (SaavnArtworkUtils.isCompilationAlbum(it.album, it.title)) 1 else 0
            }

            val seenIds = HashSet<String>()
            val seenSignatures = HashSet<String>()
            val deduped = mutableListOf<Song>()

            for (track in sorted) {
                if (!seenIds.add(track.id)) continue
                val normTitle = SaavnArtworkUtils.cleanCanonicalTrackTitle(track.title)
                    .lowercase()
                    .replace(Regex("[^a-z0-9]"), "")
                val normArtist = track.artist
                    .split(",")
                    .firstOrNull()
                    .orEmpty()
                    .lowercase()
                    .replace(Regex("[^a-z0-9]"), "")
                val signature = "${normTitle}__$normArtist"
                if (normTitle.isNotEmpty() && !seenSignatures.add(signature)) continue
                deduped.add(track)
                if (deduped.size >= maxResults) break
            }

            resolveCanonicalPostersForTopTracks(deduped, maxToResolve = 8)
        }
    }

    /**
     * Collects official 500x500 film/album posters for compilation-repackaged top tracks.
     */
    private suspend fun resolveCanonicalPostersForTopTracks(
        tracks: List<Song>,
        maxToResolve: Int
    ): List<Song> {
        if (tracks.isEmpty()) return tracks
        val updated = tracks.toMutableList()
        val headCount = minOf(maxToResolve, tracks.size)
        val resolvedHead = coroutineScope {
            (0 until headCount).map { idx ->
                async {
                    val track = updated[idx]
                    val originalFilm = SaavnArtworkUtils.extractOriginalFilmOrAlbum(track.title)
                    val isComp = SaavnArtworkUtils.isCompilationAlbum(track.album, track.title)
                    if (!originalFilm.isNullOrBlank() || isComp) {
                        val resolved = resolveCanonicalArtwork(track)
                        if (resolved != null && resolved.thumbnail.isNotBlank()) {
                            track.copy(
                                artworkUri = resolved.thumbnail,
                                album = resolved.album.ifBlank { track.album }
                            )
                        } else {
                            track
                        }
                    } else {
                        track
                    }
                }
            }.awaitAll()
        }
        for (i in 0 until headCount) {
            updated[i] = resolvedHead[i]
        }
        return updated
    }

    suspend fun resolveCanonicalArtwork(track: Song): CanonicalArtworkResult? {
        val originalFilm = SaavnArtworkUtils.extractOriginalFilmOrAlbum(track.title)
        val isComp = SaavnArtworkUtils.isCompilationAlbum(track.album, track.title)
        if (originalFilm.isNullOrBlank() && !isComp) {
            val art = track.artworkUri.orEmpty()
            return if (art.isNotBlank()) CanonicalArtworkResult(art, track.album) else null
        }

        val targetKey = originalFilm
            ?: SaavnArtworkUtils.cleanCanonicalTrackTitle(track.title).ifBlank { track.title }
        SaavnArtworkUtils.getCachedCanonicalPoster(targetKey)?.let { return it }

        if (!originalFilm.isNullOrBlank()) {
            val albumDetails = getAlbumDetails(originalFilm)
            if (albumDetails != null && !albumDetails.posterUrl.isNullOrBlank()) {
                val res = CanonicalArtworkResult(
                    thumbnail = albumDetails.posterUrl,
                    album = albumDetails.title.ifBlank { originalFilm },
                    albumId = albumDetails.id
                )
                SaavnArtworkUtils.putCachedCanonicalPoster(targetKey, res)
                return res
            }
        }

        val cleanTitle = SaavnArtworkUtils.cleanCanonicalTrackTitle(track.title)
        if (cleanTitle.isNotBlank()) {
            val albumDetails = getAlbumDetails(cleanTitle)
            if (albumDetails != null &&
                !albumDetails.posterUrl.isNullOrBlank() &&
                !SaavnArtworkUtils.isCompilationAlbum(albumDetails.title)
            ) {
                val res = CanonicalArtworkResult(
                    thumbnail = albumDetails.posterUrl,
                    album = albumDetails.title,
                    albumId = albumDetails.id
                )
                SaavnArtworkUtils.putCachedCanonicalPoster(targetKey, res)
                return res
            }
        }
        return null
    }

    suspend fun getAlbumDetails(albumIdOrQuery: String): SaavnAlbumDetails? {
        val cleanQuery = SaavnArtworkUtils.decodeHtml(albumIdOrQuery).trim()
        if (cleanQuery.isEmpty()) return null

        val isDirectId = cleanQuery.all(Char::isDigit) || cleanQuery.endsWith("_")
        if (isDirectId) {
            val data = fetchJson("__call=content.getAlbumDetails&_format=json&albumid=${encode(cleanQuery)}")
            parseAlbumDetailObject(data, fallbackId = cleanQuery, fallbackTitle = cleanQuery)?.let {
                return it
            }
        }

        val searchTitle = cleanQuery.replace(Regex("[-_]+"), " ")
        val searchData = fetchJson(
            "__call=search.getAlbumResults&_format=json&_marker=0&api_version=4&ctx=web6dot0&q=${encode(searchTitle)}&n=5"
        )
        val firstAlbum = searchData?.array("results")?.firstOrNull() as? JsonObject
        val firstAlbumId = firstAlbum?.str("id")
        if (!firstAlbumId.isNullOrBlank()) {
            val detailData = fetchJson("__call=content.getAlbumDetails&_format=json&albumid=${encode(firstAlbumId)}")
            val fallbackCover = SaavnArtworkUtils.getHighResArtworkUrl(firstAlbum.str("image"))
            val parsed = parseAlbumDetailObject(
                data = detailData,
                fallbackId = firstAlbumId,
                fallbackTitle = firstAlbum.str("title")?.let(SaavnArtworkUtils::decodeHtml) ?: cleanQuery,
                fallbackCover = fallbackCover
            )
            if (parsed != null) return parsed
        }

        val albumSongs = search("$searchTitle album", maxResults = 20)
        if (albumSongs.isNotEmpty()) {
            val matching = albumSongs.filter { it.album.contains(searchTitle, ignoreCase = true) }
            val finalTracks = if (matching.isNotEmpty()) matching else albumSongs.take(12)
            return SaavnAlbumDetails(
                id = "saavn-album-${cleanQuery.lowercase().replace(Regex("[^a-z0-9]+"), "-")}",
                title = cleanQuery,
                artist = finalTracks.firstOrNull()?.artist ?: "Various Artists",
                posterUrl = finalTracks.firstNotNullOfOrNull { it.artworkUri },
                year = finalTracks.firstOrNull { it.year > 0 }?.year ?: 0,
                tracks = finalTracks
            )
        }
        return null
    }

    suspend fun getArtistDetails(artistNameOrId: String): SaavnArtistDetails? {
        val cleanName = SaavnArtworkUtils.decodeHtml(artistNameOrId).trim()
        if (cleanName.isEmpty()) return null

        val searchData = fetchJson(
            "__call=search.getArtistResults&_format=json&_marker=0&api_version=4&ctx=web6dot0&q=${encode(cleanName)}&n=5"
        )
        val results = searchData?.array("results")?.mapNotNull { it as? JsonObject }.orEmpty()
        val artistMatch = results.firstOrNull {
            it.str("name")?.let(SaavnArtworkUtils::decodeHtml)?.equals(cleanName, ignoreCase = true) == true
        } ?: results.firstOrNull()

        val artistId = artistMatch?.str("id")
        var portrait = SaavnArtworkUtils.getHighResArtworkUrl(artistMatch?.str("image"))
            ?: SaavnArtworkUtils.findFeaturedArtistPortrait(cleanName)

        if (!artistId.isNullOrBlank()) {
            val detailData = fetchJson(
                "__call=artist.getArtistPageDetails&_format=json&artistId=${encode(artistId)}&n=25"
            )
            if (detailData != null) {
                val detailPortrait = SaavnArtworkUtils.getHighResArtworkUrl(detailData.str("image"))
                if (!detailPortrait.isNullOrBlank()) portrait = detailPortrait

                val tracks = extractTopSongsArray(detailData)
                    .mapNotNull { (it as? JsonObject)?.let(::formatSaavnTrack) }
                    .filter { it.isPlayable }

                val followerCount = detailData.str("follower_count")?.toDoubleOrNull()?.let { count ->
                    if (count >= 1_000_000.0) {
                        String.format(java.util.Locale.US, "%.1fM listeners", count / 1_000_000.0)
                    } else if (count >= 1_000.0) {
                        String.format(java.util.Locale.US, "%.0fK listeners", count / 1_000.0)
                    } else {
                        "Verified Artist"
                    }
                } ?: "Verified Artist"

                val genre = detailData.str("dominantType")
                    ?: detailData.str("dominantLanguage")
                    ?: "Artist"

                return SaavnArtistDetails(
                    id = artistId,
                    name = detailData.str("name")?.let(SaavnArtworkUtils::decodeHtml) ?: cleanName,
                    portraitUrl = portrait ?: tracks.firstNotNullOfOrNull { it.artworkUri },
                    monthlyListeners = followerCount,
                    genre = SaavnArtworkUtils.decodeHtml(genre),
                    tracks = tracks
                )
            }
        }

        val songTracks = search("$cleanName songs", maxResults = 20)
        return SaavnArtistDetails(
            id = "artist-${cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "-")}",
            name = cleanName,
            portraitUrl = portrait ?: songTracks.firstNotNullOfOrNull { it.artworkUri },
            monthlyListeners = "Verified Artist",
            genre = "Artist",
            tracks = songTracks
        )
    }

    suspend fun getLyrics(trackId: String): String? {
        val cleanId = trackId.removePrefix("saavn-track-").trim()
        if (cleanId.isEmpty() || cleanId.startsWith("local-")) return null
        val data = fetchJson(
            "__call=lyrics.getLyrics&lyrics_id=${encode(cleanId)}&ctx=web6dot0&_format=json"
        ) ?: return null
        if (data.str("status") == "failure") return null
        val rawLyrics = data.str("lyrics") ?: return null
        val formatted = SaavnArtworkUtils.decodeHtml(rawLyrics)
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
        return formatted.takeIf { it.isNotEmpty() }
    }

    fun formatSaavnTrack(item: JsonObject): Song? {
        val moreInfo = item["more_info"] as? JsonObject

        val encryptedUrl = moreInfo?.str("encrypted_media_url") ?: item.str("encrypted_media_url")
        val streamUrl = SaavnCrypto.decryptMediaUrl(encryptedUrl) ?: return null

        val rawTitle = item.str("song") ?: item.str("title") ?: return null
        val cleanTitle = SaavnArtworkUtils.decodeHtml(rawTitle)
        if (cleanTitle.isEmpty()) return null

        val artist = extractArtistName(item, moreInfo)
        val rawAlbum = moreInfo?.str("album")
            ?: item.str("album")
            ?: item.str("subtitle")
                ?.takeIf { it.contains("-") }
                ?.substringAfter("-")
                ?.trim()
            ?: "Single"
        var finalAlbum = SaavnArtworkUtils.decodeHtml(rawAlbum).ifBlank { "Single" }

        var posterUrl = SaavnArtworkUtils.extractOfficialArtwork(item)
        val originalFilm = SaavnArtworkUtils.extractOriginalFilmOrAlbum(cleanTitle)
        if (!originalFilm.isNullOrBlank() && SaavnArtworkUtils.isCompilationAlbum(finalAlbum, cleanTitle)) {
            val cached = SaavnArtworkUtils.getCachedCanonicalPoster(originalFilm)
            if (cached != null && cached.thumbnail.isNotBlank()) {
                posterUrl = cached.thumbnail
                finalAlbum = cached.album.ifBlank { originalFilm }
            }
        }

        val id = SaavnArtworkUtils.getDeterministicTrackId(item)
        if (posterUrl.isNotBlank()) {
            SaavnArtworkUtils.cacheTrackArtwork(id, posterUrl)
        }

        val durationSec = (moreInfo?.str("duration") ?: item.str("duration"))
            ?.toLongOrNull()
            ?.coerceAtLeast(0L)
            ?: 0L

        val year = extractYear(item, moreInfo)

        return Song(
            id = id,
            title = cleanTitle,
            artist = artist,
            album = finalAlbum,
            durationMs = durationSec * 1_000L,
            contentUri = streamUrl,
            artworkUri = posterUrl.takeIf { it.isNotBlank() },
            mimeType = "audio/mp4",
            dateAddedSec = System.currentTimeMillis() / 1_000L,
            trackNumber = 0,
            year = year,
            source = AudioSource.SAAVN
        )
    }

    private fun extractArtistName(item: JsonObject, moreInfo: JsonObject?): String {
        val artistMap = moreInfo?.obj("artistMap")
        val primaryArray = artistMap?.array("primary_artists")
        if (primaryArray != null && primaryArray.isNotEmpty()) {
            val names = primaryArray.mapNotNull { entry ->
                (entry as? JsonObject)?.str("name")?.let(SaavnArtworkUtils::decodeHtml)
            }.filter { it.isNotBlank() }
            if (names.isNotEmpty()) return names.joinToString(", ")
        }

        val rawPrimary = moreInfo?.str("primary_artists")
            ?: item.str("primary_artists")
            ?: item.str("singers")
            ?: item.str("subtitle")?.substringBefore("-")?.trim()
            ?: "Unknown Artist"

        return SaavnArtworkUtils.decodeHtml(rawPrimary).ifBlank { "Unknown Artist" }
    }

    private fun extractYear(item: JsonObject, moreInfo: JsonObject?): Int {
        val raw = item.str("year") ?: moreInfo?.str("release_date") ?: item.str("release_date") ?: ""
        val match = YEAR_REGEX.find(raw) ?: return 0
        return match.value.toIntOrNull() ?: 0
    }

    private fun parseAlbumDetailObject(
        data: JsonObject?,
        fallbackId: String,
        fallbackTitle: String,
        fallbackCover: String? = null
    ): SaavnAlbumDetails? {
        if (data == null) return null
        val rawSongs = data.array("songs") ?: data.array("list") ?: return null
        val tracks = rawSongs
            .mapNotNull { (it as? JsonObject)?.let(::formatSaavnTrack) }
            .filter { it.isPlayable }
        if (tracks.isEmpty()) return null

        val poster = SaavnArtworkUtils.getHighResArtworkUrl(data.str("image"))
            ?: fallbackCover
            ?: tracks.firstNotNullOfOrNull { it.artworkUri }

        val title = SaavnArtworkUtils.decodeHtml(
            data.str("title") ?: data.str("name") ?: fallbackTitle
        ).ifBlank { fallbackTitle }

        val artist = SaavnArtworkUtils.decodeHtml(
            data.str("primary_artists")
                ?: data.str("artist")
                ?: tracks.firstOrNull()?.artist
                ?: "Various Artists"
        )

        val yearStr = data.str("year") ?: data.str("release_date") ?: ""
        val year = YEAR_REGEX.find(yearStr)?.value?.toIntOrNull()
            ?: tracks.firstOrNull { it.year > 0 }?.year
            ?: 0

        return SaavnAlbumDetails(
            id = data.str("albumid") ?: fallbackId,
            title = title,
            artist = artist,
            posterUrl = poster,
            year = year,
            tracks = tracks
        )
    }

    private fun extractTopSongsArray(artistPage: JsonObject?): List<JsonElement> {
        if (artistPage == null) return emptyList()
        return when (val topSongs = artistPage["topSongs"]) {
            is JsonArray -> topSongs.toList()
            is JsonObject -> topSongs.array("songs")?.toList().orEmpty()
            else -> emptyList()
        }
    }

    private suspend fun fetchJson(paramsString: String): JsonObject? {
        val url = "$JIOSAAVN_API_URL?$paramsString"
        return runCatching {
            val response = httpClient.get(url) {
                header(HttpHeaders.UserAgent, BROWSER_USER_AGENT)
                header(HttpHeaders.Accept, "application/json, text/plain, */*")
            }
            if (!response.status.isSuccess()) return@runCatching null
            val raw = response.bodyAsText().trim()
            if (raw.isEmpty() || !raw.startsWith("{")) return@runCatching null
            json.parseToJsonElement(raw) as? JsonObject
        }.getOrNull()
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.obj(key: String): JsonObject? =
        this[key] as? JsonObject

    private fun JsonObject.array(key: String): JsonArray? =
        this[key] as? JsonArray

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    companion object {
        private const val JIOSAAVN_API_URL = "https://www.jiosaavn.com/api.php"
        private const val TRENDING_PLAYLIST_ID = "1134543272"
        private const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private val SONG_QUERY_REGEX = Regex("""\b(songs?|track|music)\b""", RegexOption.IGNORE_CASE)
        private val YEAR_REGEX = Regex("""(?:19|20)\d{2}""")
    }
}
