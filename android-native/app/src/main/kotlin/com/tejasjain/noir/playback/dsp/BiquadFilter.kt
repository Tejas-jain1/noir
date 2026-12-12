package com.tejasjain.noir.playback.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class FilterType {
    PK,
    LSC,
    HSC
}

data class EqBandConfig(
    val frequencyHz: Float,
    val gainDb: Float,
    val q: Float = 1.41f,
    val filterType: FilterType = FilterType.PK,
    val enabled: Boolean = true
)

data class EqPreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val preampDb: Float,
    val bandGainsDb: List<Float>
)

object EqPresets {
    val ISO_10_FREQUENCIES = listOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)

    val BUILT_IN: List<EqPreset> = listOf(
        EqPreset(
            id = "flat",
            name = "Flat",
            subtitle = "Reference uncolored response",
            preampDb = 0f,
            bandGainsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
        ),
        EqPreset(
            id = "noir_studio",
            name = "NOIR Signature",
            subtitle = "Deep sub-bass & velvet highs",
            preampDb = -1.5f,
            bandGainsDb = listOf(4.0f, 3.5f, 2.0f, 0.5f, -0.5f, 0.5f, 1.5f, 2.5f, 3.5f, 3.0f)
        ),
        EqPreset(
            id = "bass_boost",
            name = "Bass Boost",
            subtitle = "Punchy low-end extension",
            preampDb = -3.0f,
            bandGainsDb = listOf(6.0f, 5.5f, 4.0f, 2.0f, 0f, 0f, 0f, 0.5f, 1.0f, 1.0f)
        ),
        EqPreset(
            id = "vocal",
            name = "Vocal Clarity",
            subtitle = "Forward presence & lyrics focus",
            preampDb = -1.0f,
            bandGainsDb = listOf(-2.0f, -1.5f, -0.5f, 1.0f, 3.0f, 4.0f, 3.5f, 2.0f, 0.5f, 0f)
        ),
        EqPreset(
            id = "treble_boost",
            name = "Air & Sparkle",
            subtitle = "Crisp harmonics & detail",
            preampDb = -2.0f,
            bandGainsDb = listOf(0f, 0f, 0f, 0f, 0.5f, 1.5f, 3.0f, 4.5f, 5.5f, 6.0f)
        ),
        EqPreset(
            id = "electronic",
            name = "Electronic",
            subtitle = "Club sub-impact & synth clarity",
            preampDb = -2.5f,
            bandGainsDb = listOf(5.0f, 4.5f, 2.5f, 0f, -1.5f, 1.0f, 2.0f, 3.5f, 4.5f, 5.0f)
        ),
        EqPreset(
            id = "rock",
            name = "Rock",
            subtitle = "Warm guitars & snare snap",
            preampDb = -2.0f,
            bandGainsDb = listOf(4.0f, 3.0f, 1.5f, 0f, -1.0f, 0.5f, 2.5f, 3.5f, 4.0f, 3.5f)
        ),
        EqPreset(
            id = "pop",
            name = "Pop",
            subtitle = "Balanced modern curve",
            preampDb = -1.5f,
            bandGainsDb = listOf(2.0f, 3.0f, 2.0f, 0f, -0.5f, 1.0f, 2.5f, 3.0f, 2.0f, 1.5f)
        ),
        EqPreset(
            id = "jazz",
            name = "Jazz & Acoustic",
            subtitle = "Natural wood & upright warmth",
            preampDb = -1.0f,
            bandGainsDb = listOf(2.5f, 2.0f, 1.0f, 2.0f, -1.0f, -0.5f, 1.0f, 2.0f, 2.5f, 2.0f)
        ),
        EqPreset(
            id = "late_night",
            name = "Late Night",
            subtitle = "Gentle low-volume fullness",
            preampDb = -1.0f,
            bandGainsDb = listOf(3.5f, 3.0f, 1.5f, 0f, 0.5f, 1.0f, 1.5f, 1.0f, 2.0f, 2.5f)
        )
    )

    fun findById(id: String): EqPreset = BUILT_IN.firstOrNull { it.id == id } ?: BUILT_IN.first()
}

class BiquadFilter(
    private val sampleRate: Int,
    private val frequency: Double,
    private val gainDb: Double,
    private val q: Double = 1.41,
    private val filterType: FilterType = FilterType.PK
) {
    private var a0 = 1.0
    private var a1 = 0.0
    private var a2 = 0.0
    private var b0 = 1.0
    private var b1 = 0.0
    private var b2 = 0.0

    private var x1L = 0.0
    private var x2L = 0.0
    private var y1L = 0.0
    private var y2L = 0.0

    private var x1R = 0.0
    private var x2R = 0.0
    private var y1R = 0.0
    private var y2R = 0.0

    init {
        calculateCoefficients()
    }

    private fun calculateCoefficients() {
        when (filterType) {
            FilterType.PK -> calculatePeakingCoefficients()
            FilterType.LSC -> calculateLowShelfCoefficients()
            FilterType.HSC -> calculateHighShelfCoefficients()
        }
    }

    private fun calculatePeakingCoefficients() {
        val safeSampleRate = if (sampleRate >= 22) sampleRate else 44100
        val safeFrequency = frequency.coerceIn(10.0, (safeSampleRate / 2.0) - 1.0)
        val safeQ = if (q.isFinite() && q > 0.0) q else 1.41

        val a = 10.0.pow(gainDb / 40.0)
        val omega = 2.0 * PI * safeFrequency / safeSampleRate
        val sinOmega = sin(omega)
        val cosOmega = cos(omega)
        val alpha = sinOmega / (2.0 * safeQ)

        b0 = 1.0 + alpha * a
        b1 = -2.0 * cosOmega
        b2 = 1.0 - alpha * a
        a0 = 1.0 + alpha / a
        a1 = -2.0 * cosOmega
        a2 = 1.0 - alpha / a

        normalize()
    }

    private fun calculateLowShelfCoefficients() {
        val safeSampleRate = if (sampleRate >= 22) sampleRate else 44100
        val safeFrequency = frequency.coerceIn(10.0, (safeSampleRate / 2.0) - 1.0)

        val a = sqrt(10.0.pow(gainDb / 20.0))
        val omega = 2.0 * PI * safeFrequency / safeSampleRate
        val sinOmega = sin(omega)
        val cosOmega = cos(omega)
        val s = 1.0
        val alpha = sinOmega / 2.0 * sqrt((a + 1.0 / a) * (1.0 / s - 1.0) + 2.0)
        val sqrtA = sqrt(a)

        val aPlusOne = a + 1.0
        val aMinusOne = a - 1.0
        val twoSqrtAAlpha = 2.0 * sqrtA * alpha

        b0 = a * (aPlusOne - aMinusOne * cosOmega + twoSqrtAAlpha)
        b1 = 2.0 * a * (aMinusOne - aPlusOne * cosOmega)
        b2 = a * (aPlusOne - aMinusOne * cosOmega - twoSqrtAAlpha)
        a0 = aPlusOne + aMinusOne * cosOmega + twoSqrtAAlpha
        a1 = -2.0 * (aMinusOne + aPlusOne * cosOmega)
        a2 = aPlusOne + aMinusOne * cosOmega - twoSqrtAAlpha

        normalize()
    }

    private fun calculateHighShelfCoefficients() {
        val safeSampleRate = if (sampleRate >= 22) sampleRate else 44100
        val safeFrequency = frequency.coerceIn(10.0, (safeSampleRate / 2.0) - 1.0)

        val a = sqrt(10.0.pow(gainDb / 20.0))
        val omega = 2.0 * PI * safeFrequency / safeSampleRate
        val sinOmega = sin(omega)
        val cosOmega = cos(omega)
        val s = 1.0
        val alpha = sinOmega / 2.0 * sqrt((a + 1.0 / a) * (1.0 / s - 1.0) + 2.0)
        val sqrtA = sqrt(a)

        val aPlusOne = a + 1.0
        val aMinusOne = a - 1.0
        val twoSqrtAAlpha = 2.0 * sqrtA * alpha

        b0 = a * (aPlusOne + aMinusOne * cosOmega + twoSqrtAAlpha)
        b1 = -2.0 * a * (aMinusOne + aPlusOne * cosOmega)
        b2 = a * (aPlusOne + aMinusOne * cosOmega - twoSqrtAAlpha)
        a0 = aPlusOne - aMinusOne * cosOmega + twoSqrtAAlpha
        a1 = 2.0 * (aMinusOne - aPlusOne * cosOmega)
        a2 = aPlusOne - aMinusOne * cosOmega - twoSqrtAAlpha

        normalize()
    }

    private fun normalize() {
        if (a0 != 0.0) {
            b0 /= a0
            b1 /= a0
            b2 /= a0
            a1 /= a0
            a2 /= a0
            a0 = 1.0
        }
    }

    fun processSample(input: Double): Double {
        val output = b0 * input + b1 * x1L + b2 * x2L - a1 * y1L - a2 * y2L
        x2L = x1L
        x1L = input
        y2L = y1L
        y1L = output
        return output
    }

    fun processLeft(inputLeft: Double): Double {
        val outputLeft = b0 * inputLeft + b1 * x1L + b2 * x2L - a1 * y1L - a2 * y2L
        x2L = x1L
        x1L = inputLeft
        y2L = y1L
        y1L = outputLeft
        return outputLeft
    }

    fun processRight(inputRight: Double): Double {
        val outputRight = b0 * inputRight + b1 * x1R + b2 * x2R - a1 * y1R - a2 * y2R
        x2R = x1R
        x1R = inputRight
        y2R = y1R
        y1R = outputRight
        return outputRight
    }

    fun magnitudeDbAt(freqHz: Double): Double {
        val safeRate = if (sampleRate >= 22) sampleRate.toDouble() else 44100.0
        val w = 2.0 * PI * freqHz.coerceIn(10.0, safeRate / 2.0 - 1.0) / safeRate
        val cosW = cos(w)
        val sinW = sin(w)
        val cos2W = cos(2.0 * w)
        val sin2W = sin(2.0 * w)

        val numRe = b0 + b1 * cosW + b2 * cos2W
        val numIm = -b1 * sinW - b2 * sin2W
        val denRe = 1.0 + a1 * cosW + a2 * cos2W
        val denIm = -a1 * sinW - a2 * sin2W

        val numMagSq = numRe * numRe + numIm * numIm
        val denMagSq = (denRe * denRe + denIm * denIm).coerceAtLeast(1e-18)
        return 10.0 * log10((numMagSq / denMagSq).coerceAtLeast(1e-12))
    }

    fun reset() {
        x1L = 0.0
        x2L = 0.0
        y1L = 0.0
        y2L = 0.0
        x1R = 0.0
        x2R = 0.0
        y1R = 0.0
        y2R = 0.0
    }
}
