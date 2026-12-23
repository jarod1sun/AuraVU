package com.auravu.meter.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class ScopeTriggerTest {

    @Test
    fun `schmitt trigger aligns shifted sine waves to consistent rising zero crossing`() {
        val sampleRate = 44100
        val size = 2048
        val freq = 220.0

        val waveA = FloatArray(size) { i ->
            (0.6 * sin(2.0 * PI * freq * i / sampleRate + 0.35)).toFloat()
        }
        val waveB = FloatArray(size) { i ->
            (0.6 * sin(2.0 * PI * freq * i / sampleRate + 2.15)).toFloat()
        }

        val (outA, _) = ScopeTrigger.extractStabilizedWindow(
            linearLeft = waveA,
            linearRight = waveA,
            sampleRate = sampleRate,
            timebaseMs = 12f,
            gainLinear = 1f,
            outputPoints = 128
        )
        val (outB, _) = ScopeTrigger.extractStabilizedWindow(
            linearLeft = waveB,
            linearRight = waveB,
            sampleRate = sampleRate,
            timebaseMs = 12f,
            gainLinear = 1f,
            outputPoints = 128
        )

        assertEquals(128, outA.size)
        // Both waveforms should align closely despite 1.8 rad initial phase offset
        var meanAbsDiff = 0f
        for (i in outA.indices) {
            meanAbsDiff += abs(outA[i] - outB[i])
        }
        meanAbsDiff /= outA.size
        assertTrue(
            "Phase-shifted sine waves should align tightly after Schmitt trigger, meanDiff=$meanAbsDiff",
            meanAbsDiff < 0.08f
        )
    }
}
