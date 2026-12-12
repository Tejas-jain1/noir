package com.tejasjain.noir.playback.recognition

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.domain.repository.MusicRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

data class EchoFindMatch(
    val title: String,
    val artist: String,
    val album: String = "",
    val artworkUrl: String? = null,
    val playableSong: Song? = null
)

sealed interface EchoFindStatus {
    data object Idle : EchoFindStatus
    data object Listening : EchoFindStatus
    data object Matching : EchoFindStatus
    data class Matched(val match: EchoFindMatch) : EchoFindStatus
    data class NoMatch(val reason: String) : EchoFindStatus
    data class Error(val message: String) : EchoFindStatus
}

@Singleton
class EchoFindRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val httpClient: HttpClient,
    private val json: Json,
    private val musicRepository: MusicRepository
) {
    private val _status = MutableStateFlow<EchoFindStatus>(EchoFindStatus.Idle)
    val status: StateFlow<EchoFindStatus> = _status.asStateFlow()

    private val _micLevel = MutableStateFlow(0f)
    val micLevel: StateFlow<Float> = _micLevel.asStateFlow()

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun reset() {
        _micLevel.value = 0f
        _status.value = EchoFindStatus.Idle
    }

    @SuppressLint("MissingPermission")
    suspend fun identifyAroundYou(recordDurationMs: Long = 7_500L): EchoFindStatus =
        withContext(Dispatchers.IO) {
            if (!hasMicPermission()) {
                val err = EchoFindStatus.Error("Microphone permission is required for Echo Find.")
                _status.value = err
                return@withContext err
            }

            _status.value = EchoFindStatus.Listening
            _micLevel.value = 0f

            val pcm16At16k = runCatching { capturePcm16k(recordDurationMs) }.getOrElse { err ->
                val st = EchoFindStatus.Error(err.localizedMessage ?: "Unable to record audio.")
                _status.value = st
                _micLevel.value = 0f
                return@withContext st
            }

            _micLevel.value = 0f
            if (pcm16At16k.size < 16_000) {
                val st = EchoFindStatus.NoMatch("Audio sample was too short. Hold closer to the music.")
                _status.value = st
                return@withContext st
            }

            _status.value = EchoFindStatus.Matching
            val signature = runCatching { ShazamSignatureGenerator.fromI16(pcm16At16k) }.getOrElse { err ->
                val st = EchoFindStatus.Error("Signature generation failed: ${err.localizedMessage}")
                _status.value = st
                return@withContext st
            }

            val sampleDurationMs = (pcm16At16k.size / 2) * 1000L / 16_000L
            val recognized = queryShazamDiscovery(signature, sampleDurationMs)
            val resultStatus = recognized.fold(
                onSuccess = { match ->
                    if (match == null) {
                        EchoFindStatus.NoMatch("No match found. Try again with clearer audio.")
                    } else {
                        val playable = musicRepository.searchOnlineMusic("${match.title} ${match.artist}", 5)
                            .getOrDefault(emptyList())
                            .firstOrNull { it.isPlayable }
                        EchoFindStatus.Matched(match.copy(playableSong = playable))
                    }
                },
                onFailure = { err ->
                    EchoFindStatus.Error(err.localizedMessage ?: "Recognition service unreachable.")
                }
            )
            _status.value = resultStatus
            resultStatus
        }

    @SuppressLint("MissingPermission")
    private suspend fun capturePcm16k(durationMs: Long): ByteArray = withContext(Dispatchers.IO) {
        var sampleRate = 16_000
        var minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) {
            sampleRate = 44_100
            minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)
        }

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2
        )

        val out = ByteArrayOutputStream()
        val buf = ByteArray(minBuf)
        val started = System.currentTimeMillis()
        try {
            recorder.startRecording()
            while (System.currentTimeMillis() - started < durationMs && isActive) {
                val read = recorder.read(buf, 0, buf.size)
                if (read > 0) {
                    out.write(buf, 0, read)
                    _micLevel.value = computeLevel(buf, read)
                }
            }
        } finally {
            runCatching { recorder.stop() }
            runCatching { recorder.release() }
        }
        val raw = out.toByteArray()
        if (sampleRate == 16_000) raw else ShazamSignatureGenerator.downsample44100To16000(raw)
    }

    private fun computeLevel(bytes: ByteArray, length: Int): Float {
        if (length < 2) return 0f
        val bb = ByteBuffer.wrap(bytes, 0, length).order(ByteOrder.LITTLE_ENDIAN)
        var peak = 0
        while (bb.remaining() >= 2) {
            val s = abs(bb.short.toInt())
            if (s > peak) peak = s
        }
        return (peak / 18_000f).coerceIn(0f, 1f)
    }

    private suspend fun queryShazamDiscovery(signatureUri: String, sampleMs: Long): Result<EchoFindMatch?> =
        runCatching {
            val uuid1 = UUID.randomUUID().toString().uppercase()
            val uuid2 = UUID.randomUUID().toString().uppercase()
            val url = "https://amp.shazam.com/discovery/v5/en-US/US/android/-/tag/$uuid1/$uuid2" +
                "?sync=true&webv3=true&sampling=true&connected=&shazamapiversion=v3&sharehub=true&hubv5minorversion=v5.1&hidelb=true&video=v3"

            val payload = buildJsonObject {
                putJsonObject("signature") {
                    put("uri", signatureUri)
                    put("samplems", sampleMs)
                }
                put("timestamp", System.currentTimeMillis())
                put("timezone", "Asia/Kolkata")
            }.toString()

            val resp = httpClient.post(url) {
                header("User-Agent", "Dalvik/2.1.0 (Linux; U; Android 14)")
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
            if (!resp.status.isSuccess()) {
                error("Recognition HTTP ${resp.status.value}")
            }

            val root = json.parseToJsonElement(resp.bodyAsText()).jsonObject
            val track = root["track"]?.jsonObject ?: return@runCatching null
            val title = track["title"]?.jsonPrimitive?.content ?: return@runCatching null
            val artist = track["subtitle"]?.jsonPrimitive?.content ?: "Unknown Artist"
            val artwork = track["images"]?.jsonObject?.get("coverarthq")?.jsonPrimitive?.content
                ?: track["images"]?.jsonObject?.get("coverart")?.jsonPrimitive?.content
            val album = track["sections"]?.jsonArray
                ?.firstOrNull()?.jsonObject
                ?.get("metadata")?.jsonArray
                ?.firstOrNull { it.jsonObject["title"]?.jsonPrimitive?.content == "Album" }
                ?.jsonObject?.get("text")?.jsonPrimitive?.content.orEmpty()

            EchoFindMatch(
                title = title,
                artist = artist,
                album = album,
                artworkUrl = artwork
            )
        }
}
