package com.tejasjain.noir

import com.tejasjain.noir.playback.dsp.BiquadFilter
import com.tejasjain.noir.playback.dsp.EqPresets
import com.tejasjain.noir.playback.dsp.EqualPowerCurve
import com.tejasjain.noir.playback.dsp.FilterType
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EchoDspUnitTest {

    @Test
    fun `biquad peaking filter boosts target frequency and preserves unity elsewhere`() {
        val filter = BiquadFilter(
            sampleRate = 48_000,
            frequency = 1_000.0,
            gainDb = 6.0,
            q = 1.41,
            filterType = FilterType.PK
        )

        val gainAtCenter = filter.magnitudeDbAt(1_000.0)
        val gainFarLow = filter.magnitudeDbAt(40.0)
        val gainFarHigh = filter.magnitudeDbAt(16_000.0)

        assertEquals(6.0, gainAtCenter, 0.25)
        assertTrue(gainFarLow < 0.5)
        assertTrue(gainFarHigh < 0.5)
    }

    @Test
    fun `biquad low shelf and high shelf filters shape bass and treble accurately`() {
        val lowShelf = BiquadFilter(
            sampleRate = 48_000,
            frequency = 120.0,
            gainDb = 5.0,
            filterType = FilterType.LSC
        )
        assertEquals(5.0, lowShelf.magnitudeDbAt(25.0), 0.35)
        assertTrue(lowShelf.magnitudeDbAt(10_000.0) < 0.2)

        val highShelf = BiquadFilter(
            sampleRate = 48_000,
            frequency = 6_000.0,
            gainDb = 4.5,
            filterType = FilterType.HSC
        )
        assertEquals(4.5, highShelf.magnitudeDbAt(18_000.0), 0.5)
        assertTrue(highShelf.magnitudeDbAt(100.0) < 0.2)
    }

    @Test
    fun `biquad stereo processing amplifies resonant sine wave`() {
        val sampleRate = 48_000
        val filter = BiquadFilter(
            sampleRate = sampleRate,
            frequency = 1_000.0,
            gainDb = 6.0,
            q = 1.41,
            filterType = FilterType.PK
        )
        var inSqSum = 0.0
        var outSqSum = 0.0
        for (n in 0 until 4_800) {
            val sample = 0.25 * sin(2.0 * PI * 1_000.0 * n / sampleRate)
            val outL = filter.processLeft(sample)
            val outR = filter.processRight(sample)
            assertEquals(outL, outR, 1e-9)
            if (n >= 2_400) {
                inSqSum += sample * sample
                outSqSum += outL * outL
            }
        }
        val ratio = sqrt(outSqSum / inSqSum)
        assertTrue("Expected ~2x (+6 dB) amplitude gain, got $ratio", ratio in 1.8..2.2)
    }

    @Test
    fun `eq presets all expose 10 iso bands and fallback lookup resolves cleanly`() {
        assertEquals(10, EqPresets.ISO_10_FREQUENCIES.size)
        assertTrue(EqPresets.BUILT_IN.size >= 10)
        EqPresets.BUILT_IN.forEach { preset ->
            assertEquals("Preset ${preset.id} must have 10 bands", 10, preset.bandGainsDb.size)
        }
        assertEquals("noir_studio", EqPresets.findById("noir_studio").id)
        assertEquals("flat", EqPresets.findById("non_existent_preset").id)
    }

    @Test
    fun `equal power curve maintains constant power and handles edge inputs`() {
        for (step in 0..20) {
            val progress = step / 20f
            val gains = EqualPowerCurve.calculateGains(progress)
            val power = gains.outgoingGain * gains.outgoingGain + gains.incomingGain * gains.incomingGain
            assertEquals("Power must remain 1.0 at progress=$progress", 1.0f, power, 1e-4f)
            assertTrue(gains.outgoingGain in 0.0f..1.0f)
            assertTrue(gains.incomingGain in 0.0f..1.0f)
        }

        val start = EqualPowerCurve.calculateGains(-1f)
        assertEquals(1.0f, start.outgoingGain, 1e-5f)
        assertEquals(0.0f, start.incomingGain, 1e-5f)

        val end = EqualPowerCurve.calculateGains(2f)
        assertEquals(0.0f, end.outgoingGain, 1e-5f)
        assertEquals(1.0f, end.incomingGain, 1e-5f)

        val nan = EqualPowerCurve.calculateGains(Float.NaN)
        assertEquals(1.0f, nan.outgoingGain, 1e-5f)
        assertEquals(0.0f, nan.incomingGain, 1e-5f)
    }
}
