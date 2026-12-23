package com.auravu.meter.audio

import kotlin.math.abs
import kotlin.math.max

/**
 * Stabilized rising-edge Schmitt trigger with low-pass pre-filtering on the trigger
 * path and sub-sample linear interpolation for rock-steady CRT oscilloscope waveforms.
 */
object ScopeTrigger {

    /**
     * Extracts a stabilized stereo waveform window of [outputPoints] samples from
     * linearized ring buffers [linearLeft] and [linearRight].
     */
    fun extractStabilizedWindow(
        linearLeft: FloatArray,
        linearRight: FloatArray,
        sampleRate: Int,
        timebaseMs: Float,
        gainLinear: Float,
        outputPoints: Int = 256
    ): Pair<FloatArray, FloatArray> {
        val totalLen = minOf(linearLeft.size, linearRight.size)
        if (totalLen < 32 || outputPoints < 2) {
            return FloatArray(outputPoints) to FloatArray(outputPoints)
        }

        val windowSamples = ((timebaseMs.coerceIn(4f, 36f) / 1000f) * sampleRate)
            .toInt()
            .coerceIn(64, max(64, totalLen - 64))

        val maxStart = (totalLen - windowSamples - 2).coerceAtLeast(1)

        // Build mono trigger path with light 1-pole low-pass (~450 Hz) so high-frequency
        // noise/harmonics don't cause jitter while the displayed traces stay full-bandwidth.
        val searchLimit = minOf(maxStart, totalLen - windowSamples - 2)
        val filtered = FloatArray(searchLimit + 2)
        val alpha = 0.08f
        var lp = 0f
        var peak = 0f
        for (i in filtered.indices) {
            val m = (linearLeft[i] + linearRight[i]) * 0.5f
            lp += alpha * (m - lp)
            filtered[i] = lp
            val a = abs(lp)
            if (a > peak) peak = a
        }

        // Adaptive Schmitt trigger hysteresis (~15% of recent filtered peak)
        val hysteresis = max(0.005f, peak * 0.15f)
        var triggerPos = (maxStart / 2).toFloat()
        var armed = false

        // Skip initial filter settle transient (~24 samples)
        val startSearch = minOf(24, searchLimit / 4)
        for (i in startSearch until searchLimit) {
            val prev = filtered[i - 1]
            val curr = filtered[i]
            if (!armed) {
                if (curr < -hysteresis) {
                    armed = true
                }
            } else if (prev < 0f && curr >= 0f) {
                // Sub-sample linear interpolation of exact zero-crossing instant
                val denom = (curr - prev).coerceAtLeast(1e-7f)
                val frac = (-prev / denom).coerceIn(0f, 1f)
                triggerPos = (i - 1) + frac
                break
            }
        }

        val outL = FloatArray(outputPoints)
        val outR = FloatArray(outputPoints)
        val step = windowSamples.toFloat() / (outputPoints - 1)

        for (p in 0 until outputPoints) {
            val pos = triggerPos + p * step
            val idx0 = pos.toInt().coerceIn(0, totalLen - 2)
            val frac = (pos - idx0).coerceIn(0f, 1f)
            val l = linearLeft[idx0] + (linearLeft[idx0 + 1] - linearLeft[idx0]) * frac
            val r = linearRight[idx0] + (linearRight[idx0 + 1] - linearRight[idx0]) * frac
            outL[p] = (l * gainLinear).coerceIn(-1.15f, 1.15f)
            outR[p] = (r * gainLinear).coerceIn(-1.15f, 1.15f)
        }
        return outL to outR
    }
}
