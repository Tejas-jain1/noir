package com.tejasjain.noir.network.extension

import android.net.Uri
import com.tejasjain.noir.core.util.MetadataCleaner
import com.tejasjain.noir.domain.model.AudioSource
import com.tejasjain.noir.domain.model.Song
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ExtensionManifestDto(
    val id: String = "",
    val name: String = "",
    val version: String = ""
)

@Serializable
data class ExtensionTrackDto(
    val id: String = "",
    val title: String = "",
    val artist: String = "",
    val duration: Int? = null,
    val artworkURL: String? = null,
    val albumArtworkURL: String? = null
)

@Serializable
data class ExtensionSearchResponseDto(
    val tracks: List<ExtensionTrackDto> = emptyList()
)

@Serializable
data class ExtensionStreamDto(
    val url: String = "",
    val format: String = "",
    val quality: String = "",
    val streamQuality: String = "",
    val audioQuality: String = "",
    val codec: String? = null
)

@Singleton
class ExtensionAudioClient @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json
) {
    fun sanitizeUrl(rawUrl: String): String {
        var u = rawUrl.trim()
        if (u.isBlank()) return ""
        if (!u.startsWith("http://") && !u.startsWith("https://")) {
            u = "https://$u"
        }
        u = u.removeSuffix("/")
        if (u.endsWith("/manifest.json", ignoreCase = true)) {
            u = u.substringBeforeLast("/manifest.json")
        }
        return u.removeSuffix("/")
    }

    suspend fun fetchManifestName(rawUrl: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val base = sanitizeUrl(rawUrl)
            require(base.isNotBlank()) { "Extension URL is empty." }
            val resp = httpClient.get("$base/manifest.json")
            require(resp.status.isSuccess()) { "Manifest HTTP ${resp.status.value}" }
            val manifest = json.decodeFromString<ExtensionManifestDto>(resp.bodyAsText())
            manifest.name.ifBlank { "Custom Audio Extension" }
        }
    }

    suspend fun searchTracks(rawUrl: String, query: String): Result<List<Song>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val base = sanitizeUrl(rawUrl)
                require(base.isNotBlank()) { "Extension URL is not configured." }
                val resp = httpClient.get("$base/search") {
                    parameter("q", query.trim())
                }
                require(resp.status.isSuccess()) { "Extension search HTTP ${resp.status.value}" }
                val parsed = json.decodeFromString<ExtensionSearchResponseDto>(resp.bodyAsText())
                parsed.tracks.mapNotNull { t ->
                    if (t.id.isBlank() || t.title.isBlank()) return@mapNotNull null
                    val stream = resolveStream(base, t.id) ?: return@mapNotNull null
                    Song(
                        id = "ext_${t.id}",
                        title = t.title,
                        artist = t.artist.ifBlank { "Unknown Artist" },
                        album = "Extension • ${stream.qualityLabel}",
                        durationMs = (t.duration ?: 0) * 1000L,
                        contentUri = stream.url,
                        artworkUri = t.artworkURL ?: t.albumArtworkURL,
                        mimeType = stream.mimeType,
                        source = AudioSource.SAAVN
                    )
                }
            }
        }

    suspend fun findBestLosslessStream(
        rawUrl: String,
        title: String,
        artist: String,
        durationMs: Long?
    ): ResolvedStream? = withContext(Dispatchers.IO) {
        val base = sanitizeUrl(rawUrl)
        if (base.isBlank()) return@withContext null
        withTimeoutOrNull(7_000L) {
            runCatching {
                val query = "${MetadataCleaner.cleanTitle(title)} ${MetadataCleaner.cleanArtist(artist)}".trim()
                val resp = httpClient.get("$base/search") {
                    parameter("q", query)
                }
                if (!resp.status.isSuccess()) return@runCatching null
                val parsed = json.decodeFromString<ExtensionSearchResponseDto>(resp.bodyAsText())
                val best = selectBestMatch(parsed.tracks, title, artist, durationMs) ?: return@runCatching null
                resolveStream(base, best.id)
            }.getOrNull()
        }
    }

    data class ResolvedStream(val url: String, val qualityLabel: String, val mimeType: String?)

    private suspend fun resolveStream(baseUrl: String, trackId: String): ResolvedStream? {
        val resp = runCatching {
            httpClient.get("$baseUrl/stream/${Uri.encode(trackId)}") {
                parameter("quality", "LOSSLESS")
            }
        }.getOrNull() ?: return null
        if (!resp.status.isSuccess()) return null
        val dto = runCatching { json.decodeFromString<ExtensionStreamDto>(resp.bodyAsText()) }.getOrNull()
            ?: return null
        if (dto.url.isBlank()) return null
        val qLabel = dto.audioQuality.ifBlank {
            dto.streamQuality.ifBlank { dto.quality.ifBlank { "LOSSLESS" } }
        }
        val mime = when {
            dto.format.contains("flac", true) || qLabel.contains("flac", true) -> "audio/flac"
            dto.format.contains("mp3", true) -> "audio/mpeg"
            else -> "audio/mp4"
        }
        return ResolvedStream(dto.url, qLabel, mime)
    }

    private fun selectBestMatch(
        tracks: List<ExtensionTrackDto>,
        title: String,
        artist: String,
        durationMs: Long?
    ): ExtensionTrackDto? {
        if (tracks.isEmpty()) return null
        val wantTokens = tokenize(MetadataCleaner.cleanTitle(title))
        if (wantTokens.isEmpty()) return null
        val wantQualifiers = wantTokens.filter { it in QUALIFIER_TOKENS }.toSet()
        val wantBase = wantTokens.filterNot { it in QUALIFIER_TOKENS || it in CREDIT_TOKENS }
        if (wantBase.isEmpty()) return null
        val artistTokens = tokenize(MetadataCleaner.cleanArtist(artist))

        var best: ExtensionTrackDto? = null
        var bestScore = Int.MIN_VALUE

        for (track in tracks) {
            if (track.id.isBlank() || track.title.isBlank()) continue
            val gotTokens = tokenize(MetadataCleaner.cleanTitle(track.title))
            if (gotTokens.isEmpty()) continue
            val gotQualifiers = gotTokens.filter { it in QUALIFIER_TOKENS }.toSet()
            val gotBase = gotTokens.filterNot { it in QUALIFIER_TOKENS || it in CREDIT_TOKENS }
            if (gotBase.isEmpty()) continue
            if (!coversAllTokens(gotBase, wantBase)) continue
            if (!wantQualifiers.all { wanted -> gotQualifiers.any { tokensMatch(it, wanted) } }) continue

            val artistMatched = artistMatches(artistTokens, tokenize(track.artist))
            if (artistTokens.isNotEmpty() && !artistMatched) continue

            var score = if (gotBase == wantBase) 100 else 50
            if (artistMatched) score += 60
            if (gotQualifiers == wantQualifiers) score += 20
            if (durationMs != null && durationMs > 0 && track.duration != null && track.duration > 0) {
                val diffMs = abs(track.duration * 1000L - durationMs)
                if (diffMs <= 8_000L) score += 10
            }
            if (score > bestScore) {
                bestScore = score
                best = track
            }
        }
        return best
    }

    private fun normalize(value: String): String =
        value.lowercase().replace(Regex("[\\p{Punct}]"), " ").replace(Regex("\\s+"), " ").trim()

    private fun tokenize(value: String): List<String> =
        normalize(value).split(" ").filter { it.isNotBlank() }

    private fun artistMatches(want: List<String>, got: List<String>): Boolean {
        val wantSig = want.filter { it.length >= 2 && it !in ARTIST_STOP_TOKENS }
        val gotSig = got.filter { it.length >= 2 && it !in ARTIST_STOP_TOKENS }
        if (wantSig.isEmpty() || gotSig.isEmpty()) return false
        return wantSig.any { it in gotSig }
    }

    private fun coversAllTokens(shorter: List<String>, longer: List<String>): Boolean {
        val (fewer, more) = if (shorter.size <= longer.size) shorter to longer else longer to shorter
        return fewer.all { t -> more.any { tokensMatch(t, it) } }
    }

    private fun tokensMatch(a: String, b: String): Boolean {
        if (a == b) return true
        val shorter = if (a.length <= b.length) a else b
        val longer = if (a.length <= b.length) b else a
        if (shorter.length < 4) return false
        return longer.startsWith(shorter) && longer.length - shorter.length <= 3
    }

    companion object {
        private val QUALIFIER_TOKENS = setOf("remix", "live", "acoustic", "instrumental", "karaoke", "slowed", "reverb", "sped", "cover", "unplugged", "radio", "edit")
        private val CREDIT_TOKENS = setOf("feat", "ft", "featuring", "with", "prod")
        private val ARTIST_STOP_TOKENS = setOf("the", "and", "feat", "ft", "featuring", "with", "vs", "by", "of")
    }
}
