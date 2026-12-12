package com.tejasjain.noir.playback

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class BeatSnapshot(
    val bass: Float = 0f,
    val mid: Float = 0f,
    val treble: Float = 0f,
    val overall: Float = 0f,
    val beatPulse: Float = 0f,
    val spectrumBars: List<Float> = List(24) { 0f },
    val isActive: Boolean = false
)

@Singleton
class BeatAnalyzerEngine @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _snapshot = MutableStateFlow(BeatSnapshot())
    val snapshot: StateFlow<BeatSnapshot> = _snapshot.asStateFlow()

    @Volatile private var isPlaying = false
    @Volatile private var smoothBass = 0f
    @Volatile private var smoothMid = 0f
    @Volatile private var smoothTreble = 0f
    @Volatile private var bassMovingAvg = 0.08f
    @Volatile private var beatPulse = 0f
    @Volatile private var lastPcmFeedAtMs = 0L

    private var visualizer: Visualizer? = null
    private var attachedSessionId: Int = 0
    private var decayJob: Job? = null
    private var animPhase = 0f

    init {
        startTicker()
    }

    fun setPlaying(playing: Boolean) {
        isPlaying = playing
        if (!playing) {
            beatPulse = 0f
        }
    }

    fun attachAudioSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == attachedSessionId) return
        attachedSessionId = audioSessionId
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) return

        releaseVisualizer()
        runCatching {
            val vis = Visualizer(audioSessionId).apply {
                captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(512)
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            visualizer: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int
                        ) = Unit

                        override fun onFftDataCapture(
                            visualizer: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (fft != null && fft.size >= 32 && isPlaying) {
                                // Only use Visualizer if PCM meter hasn't fed us in the last 120ms
                                if (System.currentTimeMillis() - lastPcmFeedAtMs > 120L) {
                                    processVisualizerFft(fft)
                                }
                            }
                        }
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    false,
                    true
                )
                enabled = true
            }
            visualizer = vis
        }
    }

    fun releaseVisualizer() {
        runCatching {
            visualizer?.enabled = false
            visualizer?.release()
        }
        visualizer = null
        attachedSessionId = 0
    }

    fun onPcmMeterFrame(rawBass: Float, rawMid: Float, rawTreble: Float, peak: Float) {
        if (!isPlaying) return
        lastPcmFeedAtMs = System.currentTimeMillis()

        smoothBass = smoothBass * 0.55f + rawBass.coerceIn(0f, 1f) * 0.45f
        smoothMid = smoothMid * 0.60f + rawMid.coerceIn(0f, 1f) * 0.40f
        smoothTreble = smoothTreble * 0.60f + rawTreble.coerceIn(0f, 1f) * 0.40f

        bassMovingAvg = bassMovingAvg * 0.92f + smoothBass * 0.08f
        if (smoothBass > bassMovingAvg * 1.28f && smoothBass > 0.16f) {
            beatPulse = ((smoothBass - bassMovingAvg) * 3.2f).coerceIn(0.25f, 1f)
        }

        val overall = ((smoothBass * 0.5f + smoothMid * 0.35f + peak * 0.15f)).coerceIn(0f, 1f)
        emitSnapshot(overall)
    }

    private fun processVisualizerFft(fft: ByteArray) {
        val bins = fft.size / 2
        if (bins < 8) return
        var bassSum = 0f
        var midSum = 0f
        var highSum = 0f
        for (i in 1 until bins) {
            val re = fft[2 * i].toFloat()
            val im = fft[2 * i + 1].toFloat()
            val mag = (hypot(re, im) / 128f).coerceIn(0f, 1f)
            when {
                i < bins / 6 -> bassSum += mag
                i < bins / 2 -> midSum += mag
                else -> highSum += mag
            }
        }
        val b = (bassSum / (bins / 6).coerceAtLeast(1)).coerceIn(0f, 1f)
        val m = (midSum / (bins / 3).coerceAtLeast(1)).coerceIn(0f, 1f)
        val t = (highSum / (bins / 2).coerceAtLeast(1)).coerceIn(0f, 1f)
        onPcmMeterFrame(b, m, t, maxOf(b, m))
    }

    private fun startTicker() {
        if (decayJob?.isActive == true) return
        decayJob = scope.launch {
            while (isActive) {
                animPhase += 0.18f
                if (animPhase > 1000f) animPhase -= 1000f

                if (!isPlaying) {
                    if (smoothBass > 0.005f || smoothMid > 0.005f || smoothTreble > 0.005f || beatPulse > 0.005f) {
                        smoothBass *= 0.78f
                        smoothMid *= 0.78f
                        smoothTreble *= 0.78f
                        beatPulse *= 0.72f
                        emitSnapshot((smoothBass + smoothMid) * 0.4f, active = false)
                    } else if (_snapshot.value.isActive) {
                        _snapshot.value = BeatSnapshot()
                    }
                } else {
                    beatPulse *= 0.85f
                    if (System.currentTimeMillis() - lastPcmFeedAtMs > 180L) {
                        // Gentle fallback cadence when hardware offload bypasses PCM AudioProcessor
                        val b = (0.30f + 0.18f * abs(sin(animPhase * 0.9f))).coerceIn(0f, 1f)
                        val m = (0.24f + 0.14f * abs(sin(animPhase * 1.4f + 0.7f))).coerceIn(0f, 1f)
                        val t = (0.18f + 0.12f * abs(sin(animPhase * 2.1f + 1.4f))).coerceIn(0f, 1f)
                        smoothBass = smoothBass * 0.7f + b * 0.3f
                        smoothMid = smoothMid * 0.7f + m * 0.3f
                        smoothTreble = smoothTreble * 0.7f + t * 0.3f
                        emitSnapshot((smoothBass * 0.5f + smoothMid * 0.3f + smoothTreble * 0.2f), active = true)
                    } else {
                        emitSnapshot((smoothBass * 0.5f + smoothMid * 0.35f + smoothTreble * 0.15f), active = true)
                    }
                }
                delay(33L)
            }
        }
    }

    private fun emitSnapshot(overall: Float, active: Boolean = isPlaying) {
        val bars = List(24) { index ->
            val norm = index / 23f
            val baseBand = when {
                norm < 0.33f -> smoothBass
                norm < 0.72f -> smoothMid
                else -> smoothTreble
            }
            val wave = 0.72f + 0.28f * sin(animPhase * 1.5f + index * (PI.toFloat() / 5f))
            val pulseBoost = if (norm < 0.4f) beatPulse * 0.25f else beatPulse * 0.12f
            ((baseBand * wave) + pulseBoost).coerceIn(0.03f, 1f)
        }
        _snapshot.value = BeatSnapshot(
            bass = smoothBass.coerceIn(0f, 1f),
            mid = smoothMid.coerceIn(0f, 1f),
            treble = smoothTreble.coerceIn(0f, 1f),
            overall = overall.coerceIn(0f, 1f),
            beatPulse = beatPulse.coerceIn(0f, 1f),
            spectrumBars = bars,
            isActive = active
        )
    }
}
