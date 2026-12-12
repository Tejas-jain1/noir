package com.tejasjain.noir.network.dna

import com.tejasjain.noir.core.util.MetadataCleaner
import com.tejasjain.noir.domain.model.Song
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class SongDnaInfo(
    val trackTitle: String,
    val artistName: String,
    val albumTitle: String,
    val releaseYear: Int,
    val songStoryTitle: String? = null,
    val songStory: String? = null,
    val artistBioTitle: String? = null,
    val artistBio: String? = null,
    val artistImageUrl: String? = null,
    val geniusUrl: String? = null,
    val geniusHighlights: List<String> = emptyList()
)

@Singleton
class SongDnaRepository @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json
) {
    private val cache = ConcurrentHashMap<String, SongDnaInfo>()

    suspend fun getSongDna(song: Song): SongDnaInfo = withContext(Dispatchers.IO) {
        cache[song.id]?.let { return@withContext it }

        val cleanTitle = MetadataCleaner.cleanTitle(song.title)
        val cleanArtist = MetadataCleaner.cleanArtist(song.artist)
        val ostName = MetadataCleaner.extractSoundtrackName(song.title)

        coroutineScope {
            val songStoryDeferred = async { fetchSongStory(cleanTitle, cleanArtist, ostName, song.album) }
            val artistBioDeferred = async { fetchArtistBio(cleanArtist) }
            val geniusDeferred = async { fetchGeniusTrackContext(cleanTitle, cleanArtist) }

            val story = songStoryDeferred.await()
            val bio = artistBioDeferred.await()
            val genius = geniusDeferred.await()

            val info = SongDnaInfo(
                trackTitle = song.title,
                artistName = song.artist,
                albumTitle = song.album,
                releaseYear = song.year,
                songStoryTitle = story?.first,
                songStory = story?.second,
                artistBioTitle = bio?.title,
                artistBio = bio?.extract,
                artistImageUrl = bio?.thumbnailUrl,
                geniusUrl = genius?.url,
                geniusHighlights = genius?.highlights.orEmpty()
            )
            cache[song.id] = info
            info
        }
    }

    private data class WikiEntry(val title: String, val extract: String, val thumbnailUrl: String?, val description: String?)

    private suspend fun fetchWikiSummary(pageTitle: String): WikiEntry? {
        val slug = URLEncoder.encode(pageTitle.replace(" ", "_"), "UTF-8").replace("+", "%20")
        val resp = runCatching {
            httpClient.get("https://en.wikipedia.org/api/rest_v1/page/summary/$slug") {
                header("User-Agent", "NOIR-Music/1.0 (Android)")
            }
        }.getOrNull() ?: return null
        if (!resp.status.isSuccess()) return null
        val obj = runCatching { json.parseToJsonElement(resp.bodyAsText()).jsonObject }.getOrNull() ?: return null
        val extract = obj["extract"]?.jsonPrimitive?.content ?: return null
        if (extract.contains("may refer to:", ignoreCase = true)) return null
        return WikiEntry(
            title = obj["title"]?.jsonPrimitive?.content ?: pageTitle,
            extract = extract,
            thumbnailUrl = obj["thumbnail"]?.jsonObject?.get("source")?.jsonPrimitive?.content,
            description = obj["description"]?.jsonPrimitive?.content
        )
    }

    private suspend fun searchWikipedia(query: String, keywords: List<String>): WikiEntry? {
        val resp = runCatching {
            httpClient.get("https://en.wikipedia.org/w/api.php") {
                header("User-Agent", "NOIR-Music/1.0 (Android)")
                parameter("action", "query")
                parameter("list", "search")
                parameter("srsearch", query)
                parameter("utf8", "")
                parameter("format", "json")
            }
        }.getOrNull() ?: return null
        if (!resp.status.isSuccess()) return null
        val root = runCatching { json.parseToJsonElement(resp.bodyAsText()).jsonObject }.getOrNull() ?: return null
        val items = root["query"]?.jsonObject?.get("search") as? JsonArray ?: return null
        for (el in items.take(5)) {
            val item = el.jsonObject
            val title = item["title"]?.jsonPrimitive?.content ?: continue
            val snippet = item["snippet"]?.jsonPrimitive?.content.orEmpty()
            if (keywords.isEmpty() || keywords.any { snippet.contains(it, true) || title.contains(it, true) }) {
                val summary = fetchWikiSummary(title)
                if (summary != null) return summary
            }
        }
        return null
    }

    private suspend fun fetchArtistBio(artist: String): WikiEntry? {
        if (artist.isBlank()) return null
        val musicKeywords = listOf("music", "singer", "composer", "artist", "band", "song", "rapper", "producer", "playback")
        val direct = fetchWikiSummary("$artist (musician)")
            ?: fetchWikiSummary("$artist (singer)")
            ?: fetchWikiSummary("$artist (composer)")
            ?: fetchWikiSummary(artist)?.takeIf { entry ->
                val text = "${entry.description.orEmpty()} ${entry.extract}".lowercase()
                musicKeywords.any { it in text }
            }
        return direct ?: searchWikipedia("$artist singer musician", musicKeywords)
    }

    private suspend fun fetchSongStory(
        cleanTitle: String,
        cleanArtist: String,
        ostName: String?,
        albumTitle: String
    ): Pair<String, String>? {
        val direct = fetchWikiSummary("$cleanTitle (song)")
            ?: fetchWikiSummary("$cleanTitle ($cleanArtist song)")
            ?: if (!ostName.isNullOrBlank()) {
                fetchWikiSummary("$ostName (soundtrack)") ?: fetchWikiSummary(ostName)
            } else null
            ?: if (albumTitle.isNotBlank() && !albumTitle.equals(cleanTitle, ignoreCase = true)) {
                fetchWikiSummary("$albumTitle (album)")
            } else null

        if (direct != null) return direct.title to direct.extract

        val searched = searchWikipedia(
            "$cleanTitle $cleanArtist song",
            listOf("song", "single", "soundtrack", "album", "track", cleanArtist)
        )
        return searched?.let { it.title to it.extract }
    }

    private data class GeniusContext(val url: String?, val highlights: List<String>)

    private suspend fun fetchGeniusTrackContext(title: String, artist: String): GeniusContext? {
        val resp = runCatching {
            httpClient.get("https://genius.com/api/search/multi") {
                parameter("q", "$title $artist".trim())
                header("User-Agent", "Mozilla/5.0 (Android; NOIR)")
            }
        }.getOrNull() ?: return null
        if (!resp.status.isSuccess()) return null

        val root = runCatching { json.parseToJsonElement(resp.bodyAsText()).jsonObject }.getOrNull() ?: return null
        val sections = root["response"]?.jsonObject?.get("sections")?.jsonArray ?: return null
        val songSection = sections.firstOrNull {
            it.jsonObject["type"]?.jsonPrimitive?.content == "song"
        }?.jsonObject ?: return null

        val firstHit = songSection["hits"]?.jsonArray?.firstOrNull()?.jsonObject?.get("result")?.jsonObject
            ?: return null

        val url = firstHit["url"]?.jsonPrimitive?.content
        val highlights = buildList {
            firstHit["full_title"]?.jsonPrimitive?.content?.let { add("Title: $it") }
            firstHit["release_date_for_display"]?.jsonPrimitive?.content?.let { add("Released: $it") }
            firstHit["stats"]?.jsonObject?.get("pageviews")?.jsonPrimitive?.content?.toLongOrNull()?.let { views ->
                val formatted = if (views >= 1_000_000) "${views / 1_000_000}M+ views" else "${views / 1_000}K+ reads"
                add("Genius Popularity: $formatted")
            }
        }
        return GeniusContext(url = url, highlights = highlights)
    }
}
