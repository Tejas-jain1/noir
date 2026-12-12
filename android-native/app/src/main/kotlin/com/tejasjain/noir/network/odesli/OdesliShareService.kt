package com.tejasjain.noir.network.odesli

import android.content.Context
import android.content.Intent
import com.tejasjain.noir.core.util.MetadataCleaner
import com.tejasjain.noir.domain.model.Song
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class OdesliShareLinks(
    val universalPageUrl: String,
    val spotifyUrl: String? = null,
    val appleMusicUrl: String? = null,
    val youtubeMusicUrl: String? = null
)

@Singleton
class OdesliShareService @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json
) {
    suspend fun resolveShareLinks(song: Song): OdesliShareLinks = withContext(Dispatchers.IO) {
        val cleanTitle = MetadataCleaner.cleanTitle(song.title)
        val cleanArtist = MetadataCleaner.cleanArtist(song.artist)
        val fallbackSearch = "https://song.link/?q=${URLEncoder.encode("$cleanTitle $cleanArtist", "UTF-8")}"

        // If the song carries a public https link (or iTunes/YouTube search fallback), ask Odesli
        val queryUrl = if (song.contentUri.startsWith("https://www.jiosaavn.com") ||
            song.contentUri.startsWith("https://music.youtube.com") ||
            song.contentUri.startsWith("https://open.spotify.com")
        ) {
            song.contentUri
        } else {
            findItunesTrackUrl(cleanTitle, cleanArtist)
        }

        if (queryUrl.isNullOrBlank()) {
            return@withContext OdesliShareLinks(universalPageUrl = fallbackSearch)
        }

        val response = runCatching {
            httpClient.get("https://api.song.link/v1-alpha.1/links") {
                parameter("url", queryUrl)
                parameter("userCountry", "IN")
            }
        }.getOrNull()

        if (response == null || !response.status.isSuccess()) {
            return@withContext OdesliShareLinks(universalPageUrl = fallbackSearch)
        }

        val root = runCatching { json.parseToJsonElement(response.bodyAsText()).jsonObject }.getOrNull()
            ?: return@withContext OdesliShareLinks(universalPageUrl = fallbackSearch)

        val pageUrl = root["pageUrl"]?.jsonPrimitive?.content ?: fallbackSearch
        val linksByPlatform = root["linksByPlatform"]?.jsonObject
        val spotify = linksByPlatform?.get("spotify")?.jsonObject?.get("url")?.jsonPrimitive?.content
        val apple = linksByPlatform?.get("appleMusic")?.jsonObject?.get("url")?.jsonPrimitive?.content
        val ytMusic = linksByPlatform?.get("youtubeMusic")?.jsonObject?.get("url")?.jsonPrimitive?.content

        OdesliShareLinks(
            universalPageUrl = pageUrl,
            spotifyUrl = spotify,
            appleMusicUrl = apple,
            youtubeMusicUrl = ytMusic
        )
    }

    private suspend fun findItunesTrackUrl(title: String, artist: String): String? {
        val term = "$title $artist".trim()
        if (term.isBlank()) return null
        val resp = runCatching {
            httpClient.get("https://itunes.apple.com/search") {
                parameter("term", term)
                parameter("entity", "song")
                parameter("limit", "1")
            }
        }.getOrNull() ?: return null
        if (!resp.status.isSuccess()) return null
        val root = runCatching { json.parseToJsonElement(resp.bodyAsText()).jsonObject }.getOrNull() ?: return null
        val results = root["results"] as? kotlinx.serialization.json.JsonArray ?: return null
        val first = results.firstOrNull()?.jsonObject ?: return null
        return first["trackViewUrl"]?.jsonPrimitive?.content
    }

    fun launchShareSheet(context: Context, song: Song, links: OdesliShareLinks) {
        val text = buildString {
            append("${song.title} — ${song.artist}\n")
            append("Listen anywhere: ${links.universalPageUrl}")
            links.spotifyUrl?.let { append("\nSpotify: $it") }
            links.appleMusicUrl?.let { append("\nApple Music: $it") }
            links.youtubeMusicUrl?.let { append("\nYT Music: $it") }
            append("\n\nShared via NOIR")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "${song.title} — ${song.artist}")
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${song.title}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}
