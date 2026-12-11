package com.tejasjain.noir.network.lyrics

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.isSuccess
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlinx.serialization.Serializable

@Serializable
data class LrcLibResponseDto(
    val id: Long? = null,
    val trackName: String? = null,
    val artistName: String? = null,
    val albumName: String? = null,
    val duration: Double? = null,
    val instrumental: Boolean = false,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null
)

@Singleton
class LrcLibApi @Inject constructor(
    private val httpClient: HttpClient
) {
    suspend fun fetchLyrics(title: String, artist: String, durationMs: Long): LrcLibResponseDto? {
        if (title.isBlank()) return null
        val durationSec = durationMs / 1000.0

        val direct = runCatching {
            val response = httpClient.get("https://lrclib.net/api/get") {
                header("User-Agent", "NOIR-Android/1.0")
                parameter("track_name", title)
                if (artist.isNotBlank()) parameter("artist_name", artist)
            }
            if (response.status.isSuccess()) response.body<LrcLibResponseDto>() else null
        }.getOrNull()

        if (direct != null && matchesDuration(direct.duration, durationSec) && (!direct.syncedLyrics.isNullOrBlank() || !direct.plainLyrics.isNullOrBlank())) {
            return direct
        }

        val results = runCatching {
            val response = httpClient.get("https://lrclib.net/api/search") {
                header("User-Agent", "NOIR-Android/1.0")
                parameter("track_name", title)
                if (artist.isNotBlank()) parameter("artist_name", artist)
            }
            if (response.status.isSuccess()) response.body<List<LrcLibResponseDto>>() else emptyList()
        }.getOrDefault(emptyList())

        val valid = results.filter { matchesDuration(it.duration, durationSec) }.ifEmpty { results }
        return valid.firstOrNull { !it.syncedLyrics.isNullOrBlank() }
            ?: valid.firstOrNull { !it.plainLyrics.isNullOrBlank() }
    }

    private fun matchesDuration(candidateSec: Double?, targetSec: Double): Boolean {
        if (candidateSec == null || candidateSec <= 0.0 || targetSec <= 0.0) return true
        return abs(candidateSec - targetSec) <= 30.0
    }
}
