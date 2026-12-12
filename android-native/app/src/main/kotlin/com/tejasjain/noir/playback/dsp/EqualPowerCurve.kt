package com.tejasjain.noir.playback.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object EqualPowerCurve {
    data class Gains(val outgoingGain: Float, val incomingGain: Float)

    fun calculateGains(progress: Float): Gains {
        val safeProgress = if (progress.isFinite()) progress else 0.0f
        val clamped = safeProgress.coerceIn(0.0f, 1.0f)
        val angle = clamped * (PI.toFloat() / 2.0f)
        return Gains(
            outgoingGain = cos(angle).coerceIn(0.0f, 1.0f),
            incomingGain = sin(angle).coerceIn(0.0f, 1.0f)
        )
    }
}
