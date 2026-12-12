package com.tejasjain.noir.network.lyrics

import android.util.Base64
import com.tejasjain.noir.core.util.MetadataCleaner
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class FetchedLyricsResult(
    val source: String,
    val syncedLrc: String?,
    val plainLyrics: String?,
    val isInstrumental: Boolean = false
)

@Singleton
class MultiProviderLyricsApi @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json
) {
    suspend fun fetchFromWaterfall(
        title: String,
        artist: String,
        album: String,
        durationMs: Long
    ): FetchedLyricsResult? {
        val cleanTitle = MetadataCleaner.cleanTitle(title)
        val cleanArtist = MetadataCleaner.cleanArtist(artist)
        if (cleanTitle.isBlank()) return null

        fetchSimpMusic(cleanTitle, cleanArtist)?.let { return it }
        fetchLyricsPlus(cleanTitle, cleanArtist, album, durationMs)?.let { return it }
        fetchPaxSenix(cleanTitle, cleanArtist)?.let { return it }
        fetchKuGou(cleanTitle, cleanArtist, durationMs)?.let { return it }
        return null
    }

    private suspend fun fetchSimpMusic(title: String, artist: String): FetchedLyricsResult? =
        withTimeoutOrNull(4_500L) {
            runCatching {
                val resp = httpClient.get("https://api-lyrics.simpmusic.org/v1/search") {
                    parameter("q", "$title $artist".trim())
                }
                if (!resp.status.isSuccess()) return@runCatching null
                val root = json.parseToJsonElement(resp.bodyAsText()).jsonObject
                val data = root["data"] as? JsonArray ?: return@runCatching null
                for (el in data) {
                    val obj = el.jsonObject
                    val synced = obj["syncedLyrics"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                    val plain = obj["plainLyric"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                        ?: obj["plainLyrics"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                    if (!synced.isNullOrBlank() || !plain.isNullOrBlank()) {
                        return@runCatching FetchedLyricsResult("simpmusic", synced, plain)
                    }
                }
                null
            }.getOrNull()
        }

    private suspend fun fetchLyricsPlus(
        title: String,
        artist: String,
        album: String,
        durationMs: Long
    ): FetchedLyricsResult? = withTimeoutOrNull(4_500L) {
        runCatching {
            val resp = httpClient.get("https://lyricsplus.prjktla.workers.dev/v2/lyrics/get") {
                parameter("title", title)
                parameter("artist", artist)
                if (album.isNotBlank()) parameter("album", album)
                if (durationMs > 0L) parameter("duration", (durationMs / 1000L).toString())
            }
            if (!resp.status.isSuccess()) return@runCatching null
            val obj = json.parseToJsonElement(resp.bodyAsText()).jsonObject
            val lyricsArr = obj["lyrics"] as? JsonArray ?: return@runCatching null
            if (lyricsArr.isEmpty()) return@runCatching null

            val lrcBuilder = StringBuilder()
            val plainBuilder = StringBuilder()
            for (el in lyricsArr) {
                val lineObj = el.jsonObject
                val timeMs = lineObj["time"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L
                val lineText = lineObj["text"]?.jsonPrimitive?.content.orEmpty()
                if (lineText.isBlank()) continue
                val syllabus = lineObj["syllabus"] as? JsonArray
                val stamp = formatLrcTimestamp(timeMs)
                if (syllabus != null && syllabus.isNotEmpty()) {
                    lrcBuilder.append(stamp)
                    for (w in syllabus) {
                        val wObj = w.jsonObject
                        val wt = wObj["time"]?.jsonPrimitive?.content?.toLongOrNull() ?: timeMs
                        val wTxt = wObj["text"]?.jsonPrimitive?.content.orEmpty()
                        if (wTxt.isNotBlank()) {
                            lrcBuilder.append(formatWordTimestamp(wt)).append(wTxt).append(' ')
                        }
                    }
                    lrcBuilder.append('\n')
                } else {
                    lrcBuilder.append(stamp).append(lineText).append('\n')
                }
                plainBuilder.append(lineText).append('\n')
            }
            val synced = lrcBuilder.toString().trim().takeIf { it.isNotBlank() }
            val plain = plainBuilder.toString().trim().takeIf { it.isNotBlank() }
            if (synced != null || plain != null) FetchedLyricsResult("lyricsplus", synced, plain) else null
        }.getOrNull()
    }

    private suspend fun fetchPaxSenix(title: String, artist: String): FetchedLyricsResult? =
        withTimeoutOrNull(4_500L) {
            runCatching {
                val resp = httpClient.get("https://lyrics.paxsenix.org/apple-music/search") {
                    parameter("q", "$title $artist".trim())
                }
                if (!resp.status.isSuccess()) return@runCatching null
                val arr = json.parseToJsonElement(resp.bodyAsText()).jsonArray
                val first = arr.firstOrNull()?.jsonObject ?: return@runCatching null
                val id = first["id"]?.jsonPrimitive?.content ?: return@runCatching null
                val lyricsResp = httpClient.get("https://lyrics.paxsenix.org/apple-music/lyrics") {
                    parameter("id", id)
                }
                if (!lyricsResp.status.isSuccess()) return@runCatching null
                val lyricsObj = json.parseToJsonElement(lyricsResp.bodyAsText()).jsonObject
                val lrc = lyricsObj["lrc"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                    ?: lyricsObj["elrc"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                val plain = lyricsObj["plain"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                if (!lrc.isNullOrBlank() || !plain.isNullOrBlank()) {
                    FetchedLyricsResult("betterlyrics", lrc, plain)
                } else null
            }.getOrNull()
        }

    private suspend fun fetchKuGou(title: String, artist: String, durationMs: Long): FetchedLyricsResult? =
        withTimeoutOrNull(4_500L) {
            runCatching {
                val keyword = "$title - $artist".trim()
                val searchResp = httpClient.get("https://lyrics.kugou.com/search") {
                    parameter("ver", "1")
                    parameter("man", "yes")
                    parameter("client", "pc")
                    parameter("keyword", keyword)
                    if (durationMs > 0L) parameter("duration", durationMs.toString())
                    header("User-Agent", "Mozilla/5.0")
                }
                if (!searchResp.status.isSuccess()) return@runCatching null
                val root = json.parseToJsonElement(searchResp.bodyAsText()).jsonObject
                val candidates = root["candidates"]?.jsonArray ?: return@runCatching null
                val best = candidates.firstOrNull()?.jsonObject ?: return@runCatching null
                val id = best["id"]?.jsonPrimitive?.content ?: return@runCatching null
                val accesskey = best["accesskey"]?.jsonPrimitive?.content ?: return@runCatching null

                val dlResp = httpClient.get("https://lyrics.kugou.com/download") {
                    parameter("ver", "1")
                    parameter("client", "pc")
                    parameter("id", id)
                    parameter("accesskey", accesskey)
                    parameter("fmt", "lrc")
                    parameter("charset", "utf8")
                }
                if (!dlResp.status.isSuccess()) return@runCatching null
                val dlObj = json.parseToJsonElement(dlResp.bodyAsText()).jsonObject
                val encoded = dlObj["content"]?.jsonPrimitive?.content ?: return@runCatching null
                val decoded = String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8)
                if (decoded.isBlank()) return@runCatching null
                FetchedLyricsResult("kugou", decoded, null)
            }.getOrNull()
        }

    private fun formatLrcTimestamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val mins = safe / 60_000L
        val secs = (safe % 60_000L) / 1000L
        val hundredths = (safe % 1000L) / 10L
        return "[%02d:%02d.%02d]".format(mins, secs, hundredths)
    }

    private fun formatWordTimestamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val mins = safe / 60_000L
        val secs = (safe % 60_000L) / 1000L
        val hundredths = (safe % 1000L) / 10L
        return "<%02d:%02d.%02d>".format(mins, secs, hundredths)
    }
}
