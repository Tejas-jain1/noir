package com.tejasjain.noir.playback.dsp

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

@UnstableApi
class StereoWidenerAudioProcessor : AudioProcessor {

    @Volatile
    var width: Float = 1f
        set(value) {
            field = value.coerceIn(1f, 2f)
        }

    private var channelCount = 0
    private var encoding = C.ENCODING_INVALID
    private var active = false
    private var outputBuffer: ByteBuffer = EMPTY_BUFFER
    private var inputEnded = false

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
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
        val inputSize = inputBuffer.remaining()
        if (inputSize == 0) return

        if (outputBuffer.capacity() < inputSize) {
            outputBuffer = ByteBuffer.allocateDirect(inputSize).order(ByteOrder.nativeOrder())
        } else {
            outputBuffer.clear()
        }

        val widthNow = width
        if (channelCount != 2 || widthNow <= 1.01f) {
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        outputBuffer.order(ByteOrder.LITTLE_ENDIAN)

        val frames = inputSize / 4
        repeat(frames) {
            val left = inputBuffer.short.toInt()
            val right = inputBuffer.short.toInt()

            val mid = (left + right) * 0.5
            val side = (left - right) * 0.5 * widthNow

            var outLeft = mid + side
            var outRight = mid - side

            val peak = maxOf(abs(outLeft), abs(outRight))
            if (peak > 32767.0) {
                val scale = 32767.0 / peak
                outLeft *= scale
                outRight *= scale
            }

            outputBuffer.putShort(outLeft.toInt().coerceIn(-32768, 32767).toShort())
            outputBuffer.putShort(outRight.toInt().coerceIn(-32768, 32767).toShort())
        }

        outputBuffer.flip()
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
    }

    override fun reset() {
        @Suppress("DEPRECATION")
        flush()
        channelCount = 0
        encoding = C.ENCODING_INVALID
        active = false
    }

    override fun queueEndOfStream() {
        inputEnded = true
    }

    companion object {
        private val EMPTY_BUFFER: ByteBuffer =
            ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
    }
}
