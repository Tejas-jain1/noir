package com.tejasjain.noir.playback.dsp

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.tanh

@UnstableApi
class CustomEqualizerAudioProcessor : AudioProcessor {

    private var sampleRate = 0
    private var channelCount = 0
    private var encoding = C.ENCODING_INVALID
    private var isActive = false

    @Volatile private var equalizerEnabled = false
    @Volatile private var bassBoostStrength = 0
    @Volatile private var normalizationEnabled = false
    @Volatile private var preampDb: Float = 0f
    @Volatile private var preampGain: Double = 1.0
    @Volatile private var bandConfigs: List<EqBandConfig> = EqPresets.ISO_10_FREQUENCIES.map {
        EqBandConfig(frequencyHz = it, gainDb = 0f)
    }

    @Volatile private var filters: List<BiquadFilter> = emptyList()
    private var limiterEnvelope = 1.0

    private var outputBuffer: ByteBuffer = EMPTY_BUFFER
    private var inputEnded = false

    @Synchronized
    fun updateSettings(
        enabled: Boolean,
        bandGainsDb: List<Float>,
        preampDb: Float,
        bassBoostStrength: Int,
        normalizationEnabled: Boolean
    ) {
        this.equalizerEnabled = enabled
        this.preampDb = preampDb.coerceIn(-12f, 12f)
        this.preampGain = 10.0.pow(this.preampDb / 20.0)
        this.bassBoostStrength = bassBoostStrength.coerceIn(0, 1000)
        this.normalizationEnabled = normalizationEnabled
        this.bandConfigs = EqPresets.ISO_10_FREQUENCIES.mapIndexed { idx, freq ->
            EqBandConfig(
                frequencyHz = freq,
                gainDb = bandGainsDb.getOrElse(idx) { 0f }.coerceIn(-12f, 12f),
                q = 1.41f,
                filterType = FilterType.PK,
                enabled = true
            )
        }
        rebuildFilters()
    }

    private fun rebuildFilters() {
        if (sampleRate <= 0) return
        val active = mutableListOf<BiquadFilter>()
        if (equalizerEnabled) {
            bandConfigs
                .filter { it.enabled && it.frequencyHz < sampleRate / 2.0f && abs(it.gainDb) > 0.05f }
                .forEach { band ->
                    active.add(
                        BiquadFilter(
                            sampleRate = sampleRate,
                            frequency = band.frequencyHz.toDouble(),
                            gainDb = band.gainDb.toDouble(),
                            q = band.q.toDouble(),
                            filterType = band.filterType
                        )
                    )
                }
        }
        if (bassBoostStrength > 0) {
            val boostDb = (bassBoostStrength / 1000.0) * 9.0
            active.add(
                BiquadFilter(
                    sampleRate = sampleRate,
                    frequency = 85.0,
                    gainDb = boostDb,
                    q = 0.85,
                    filterType = FilterType.LSC
                )
            )
        }
        filters = active
    }

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        sampleRate = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount
        encoding = inputAudioFormat.encoding

        if (encoding != C.ENCODING_PCM_16BIT || channelCount !in 1..2) {
            isActive = false
            return AudioProcessor.AudioFormat.NOT_SET
        }

        rebuildFilters()
        isActive = true
        return inputAudioFormat
    }

    override fun isActive(): Boolean = isActive

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        if (outputBuffer.capacity() < remaining) {
            outputBuffer = ByteBuffer.allocateDirect(remaining).order(ByteOrder.nativeOrder())
        } else {
            outputBuffer.clear()
        }

        val currentFilters = filters
        val needProcessing = (equalizerEnabled && (currentFilters.isNotEmpty() || abs(preampGain - 1.0) > 0.005)) ||
            bassBoostStrength > 0 ||
            normalizationEnabled

        if (!needProcessing) {
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        outputBuffer.order(ByteOrder.LITTLE_ENDIAN)

        val effectiveGain = if (equalizerEnabled) preampGain else 1.0
        val normBoost = if (normalizationEnabled) 1.25 else 1.0
        val totalGain = effectiveGain * normBoost

        if (channelCount == 1) {
            val frames = remaining / 2
            repeat(frames) {
                var sample = inputBuffer.short.toDouble() / 32768.0
                for (i in currentFilters.indices) {
                    sample = currentFilters[i].processSample(sample)
                }
                sample *= totalGain
                val limited = softLimit(sample)
                outputBuffer.putShort((limited * 32767.0).toInt().coerceIn(-32768, 32767).toShort())
            }
        } else {
            val frames = remaining / 4
            repeat(frames) {
                var left = inputBuffer.short.toDouble() / 32768.0
                var right = inputBuffer.short.toDouble() / 32768.0
                for (i in currentFilters.indices) {
                    val f = currentFilters[i]
                    left = f.processLeft(left)
                    right = f.processRight(right)
                }
                left *= totalGain
                right *= totalGain
                val limitedL = softLimit(left)
                val limitedR = softLimit(right)
                outputBuffer.putShort((limitedL * 32767.0).toInt().coerceIn(-32768, 32767).toShort())
                outputBuffer.putShort((limitedR * 32767.0).toInt().coerceIn(-32768, 32767).toShort())
            }
        }

        outputBuffer.flip()
    }

    private fun softLimit(x: Double): Double {
        val absX = abs(x)
        if (absX <= 0.92 && !normalizationEnabled) return x
        if (normalizationEnabled && absX > 0.7) {
            limiterEnvelope = (limiterEnvelope * 0.995 + (0.7 / absX) * 0.005).coerceIn(0.45, 1.0)
        } else {
            limiterEnvelope = (limiterEnvelope * 0.999 + 0.001).coerceAtMost(1.0)
        }
        val scaled = x * limiterEnvelope
        return if (abs(scaled) > 0.85) tanh(scaled) else scaled
    }

    override fun getOutput(): ByteBuffer {
        val out = outputBuffer
        outputBuffer = EMPTY_BUFFER
        return out
    }

    override fun isEnded(): Boolean = inputEnded && outputBuffer === EMPTY_BUFFER

    @Deprecated("Deprecated in Java")
    override fun flush() {
        outputBuffer = EMPTY_BUFFER
        inputEnded = false
        limiterEnvelope = 1.0
        filters.forEach { it.reset() }
    }

    override fun reset() {
        @Suppress("DEPRECATION")
        flush()
        sampleRate = 0
        channelCount = 0
        encoding = C.ENCODING_INVALID
        isActive = false
        filters = emptyList()
    }

    override fun queueEndOfStream() {
        inputEnded = true
    }

    companion object {
        private val EMPTY_BUFFER: ByteBuffer =
            ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
    }
}
