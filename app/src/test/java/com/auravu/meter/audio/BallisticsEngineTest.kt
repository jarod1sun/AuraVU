package com.auravu.meter.audio

import com.auravu.meter.model.MeterConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BallisticsEngineTest {

    @Test
    fun `dbToNormalized maps dynamic range boundaries accurately`() {
        assertEquals(0f, BallisticsEngine.dbToNormalized(-60f, -60f, 0f), 0.001f)
        assertEquals(0.5f, BallisticsEngine.dbToNormalized(-30f, -60f, 0f), 0.001f)
        assertEquals(1f, BallisticsEngine.dbToNormalized(0f, -60f, 0f), 0.001f)
        assertEquals(0f, BallisticsEngine.dbToNormalized(-90f, -60f, 0f), 0.001f)
        assertEquals(1f, BallisticsEngine.dbToNormalized(6f, -60f, 0f), 0.001f)
    }

    @Test
    fun `attack fade-in rises faster than release fade-out when attackMs is shorter`() {
        val engine = BallisticsEngine(initialBands = 12)
        val config = MeterConfig(
            minDb = -60f,
            maxDb = 0f,
            inputGainDb = 0f,
            attackMs = 20f,
            releaseMs = 600f,
            vuDamping = 0.98f,
            peakHoldMs = 1000f,
            afterglow = 0.7f
        )
        val highBands = FloatArray(12) { -6f }
        val silentBands = FloatArray(12) { -90f }

        // Drive high for 5 frames (~80ms)
        var snap = engine.step(-6f, -6f, highBands, 0.016f, config)
        repeat(4) {
            snap = engine.step(-6f, -6f, highBands, 0.016f, config)
        }
        val raisedLevel = snap.leftNormalized
        assertTrue("Signal should rise quickly above 0.80, got $raisedLevel", raisedLevel > 0.80f)

        // Drop to silence for 5 frames (~80ms)
        repeat(5) {
            snap = engine.step(-90f, -90f, silentBands, 0.016f, config)
        }
        assertTrue(
            "Slow release should retain noticeable level after 80ms silence, got ${snap.leftNormalized}",
            snap.leftNormalized > 0.55f
        )
        assertTrue(
            "Peak hold should preserve peak while within peakHoldMs",
            snap.leftPeakNormalized >= raisedLevel - 0.01f
        )
        assertTrue(
            "Afterglow trail should decay slower than main bar",
            snap.leftTrailNormalized >= snap.leftNormalized
        )
    }

    @Test
    fun `clip indicator triggers near maxDb and clears on peak reset`() {
        val engine = BallisticsEngine(initialBands = 12)
        val config = MeterConfig(minDb = -54f, maxDb = -2f, inputGainDb = 0f)
        val bands = FloatArray(12) { -40f }

        val clipped = engine.step(-1f, -30f, bands, 0.016f, config)
        assertTrue("Left channel above maxDb should latch clip LED", clipped.leftClip)
        assertFalse("Right channel at -30dB should not clip", clipped.rightClip)

        engine.resetPeaks()
        val afterReset = engine.step(-40f, -40f, bands, 0.016f, config)
        assertFalse("Clip LED should clear after resetPeaks", afterReset.leftClip)
    }
}
