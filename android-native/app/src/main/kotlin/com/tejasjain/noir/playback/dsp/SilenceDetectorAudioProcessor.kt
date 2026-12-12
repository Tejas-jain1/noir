package com.tejasjain.noir.playback.dsp

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

@UnstableApi
class SilenceDetectorAudioProcessor(
    private val minSilenceDurationUs: Long = 1_800_000L,
    private val silenceThreshold: Int = 260,
    private val onLongSilence: () -> Unit,
    private val onAudioMeterFrame: (bass: Float, mid: Float, treble: Float, peak: Float) -> Unit
) : AudioProcessor {

    private var sampleRate = 44100
    private var channelCount = 2
    private var encoding = C.ENCODING_INVALID

    private var outputBuffer: ByteBuffer = EMPTY_BUFFER
    private var inputEnded = false
    private var active = false

    @Volatile var skipSilenceEnabled: Boolean = false
    @Volatile var meterEnabled: Boolean = true

    private var consecutiveSilentFrames: Long = 0
    private var notifiedThisSilence = false

    // Lightweight 1-pole crossovers for live 3-band beat metering
    private var lpBass = 0f
    private var lpMid = 0f

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        channelCount = inputAudioFormat.channelCount
        encoding = inputAudioFormat.encoding

        if (encoding != C.ENCODING_PCM_16BIT || channelCount !in 1..2) {
            active = false
            return AudioProcessor.AudioFormat.NOT_SET
        }

        active = true
        return inputAudioFormat
    }

    override fun isActive(): Boolean = active

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) {
            outputBuffer = EMPTY_BUFFER
            return
        }

        if (outputBuffer.capacity() < remaining) {
            outputBuffer = ByteBuffer.allocateDirect(remaining).order(ByteOrder.nativeOrder())
        } else {
            outputBuffer.clear()
        }

        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        val basePos = inputBuffer.position()
        val frameCount = remaining / 2 / channelCount

        if (frameCount > 0 && (skipSilenceEnabled || meterEnabled)) {
            analyzeBuffer(inputBuffer, basePos, frameCount)
        } else {
            clearSilenceState()
        }

        outputBuffer.put(inputBuffer)
        outputBuffer.flip()
    }

    private fun analyzeBuffer(inputBuffer: ByteBuffer, basePos: Int, frameCount: Int) {
        var peakVal = 0
        var bassSum = 0f
        var midSum = 0f
        var trebleSum = 0f
        var samplesRead = 0
        val stride = if (frameCount > 512) 4 else 1

        var f = 0
        while (f < frameCount) {
            val byteOffset = basePos + f * channelCount * 2
            val s0 = inputBuffer.getShort(byteOffset).toInt()
            val s1 = if (channelCount == 2) inputBuffer.getShort(byteOffset + 2).toInt() else s0
            val absPeak = maxOf(abs(s0), abs(s1))
            if (absPeak > peakVal) peakVal = absPeak

            if (skipSilenceEnabled) {
                if (absPeak < silenceThreshold) {
                    consecutiveSilentFrames += stride
                    val silentUs = (consecutiveSilentFrames * 1_000_000L) / sampleRate
                    if (silentUs >= minSilenceDurationUs && !notifiedThisSilence) {
                        notifiedThisSilence = true
                        onLongSilence()
                    }
                } else {
                    clearSilenceState()
                }
            }

            if (meterEnabled) {
                val mono = ((s0 + s1) * 0.5f) / 32768f
                lpBass += 0.04f * (mono - lpBass)
                lpMid += 0.25f * (mono - lpMid)
                val midBand = lpMid - lpBass
                val highBand = mono - lpMid

                bassSum += abs(lpBass)
                midSum += abs(midBand)
                trebleSum += abs(highBand)
                samplesRead++
            }

            f += stride
        }

        if (meterEnabled && samplesRead > 0) {
            val bass = (bassSum / samplesRead * 3.4f).coerceIn(0f, 1f)
            val mid = (midSum / samplesRead * 4.5f).coerceIn(0f, 1f)
            val treble = (trebleSum / samplesRead * 6.0f).coerceIn(0f, 1f)
            val peak = (peakVal / 32768f).coerceIn(0f, 1f)
            onAudioMeterFrame(bass, mid, treble, peak)
        }
    }

    private fun clearSilenceState() {
        consecutiveSilentFrames = 0
        notifiedThisSilence = false
    }

    override fun queueEndOfStream() {
        inputEnded = true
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
        clearSilenceState()
    }

    override fun reset() {
        @Suppress("DEPRECATION")
        flush()
        sampleRate = 44100
        channelCount = 2
        encoding = C.ENCODING_INVALID
        active = false
        lpBass = 0f
        lpMid = 0f
    }

    companion object {
        private val EMPTY_BUFFER: ByteBuffer =
            ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
    }
}
