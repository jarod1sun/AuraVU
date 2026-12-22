package com.auravu.meter.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class LufsProcessorTest {

    @Test
    fun `full-scale 1kHz stereo sine measures close to ITU-R BS1770 reference -0_69 LUFS`() {
        val sampleRate = 44100
        val processor = LufsProcessor(sampleRate = sampleRate)
        val blockSize = 4410 // 100ms
        val left = FloatArray(blockSize)
        val right = FloatArray(blockSize)

        var snap = processor.processBlock(FloatArray(0), FloatArray(0))
        var sampleIdx = 0L
        // Run 3.5 seconds so Momentary (400ms), Short-Term (3s), and Integrated all stabilize
        repeat(35) {
            for (i in 0 until blockSize) {
                val s = sin(2.0 * PI * 1000.0 * sampleIdx / sampleRate).toFloat()
                left[i] = s
                right[i] = s
                sampleIdx++
            }
            snap = processor.processBlock(left, right, inputGainDb = 0f)
        }

        // Standard BS.1770 stereo 0 dBFS 1kHz sine is ~ -0.691 LUFS (plus tiny ~+0.6 dB from 1kHz K-weighting shelf)
        assertTrue(
            "Momentary LUFS should be within [-1.2, +0.6], got ${snap.momentaryLufs}",
            snap.momentaryLufs in -1.2f..0.6f
        )
        assertTrue(
            "Short-term LUFS should match Momentary closely, got ${snap.shortTermLufs}",
            kotlin.math.abs(snap.shortTermLufs - snap.momentaryLufs) < 0.3f
        )
        assertTrue(
            "Integrated LUFS should match steady sine, got ${snap.integratedLufs}",
            kotlin.math.abs(snap.integratedLufs - snap.momentaryLufs) < 0.3f
        )
        assertTrue(
            "True peak of full-scale sine should be near 0 dBTP, got ${snap.truePeakDb}",
            snap.truePeakDb in -0.2f..0.3f
        )
    }

    @Test
    fun `k-weighting attenuates sub-30Hz rumble relative to 1kHz and reset clears state`() {
        val sampleRate = 44100
        val lowProc = LufsProcessor(sampleRate)
        val midProc = LufsProcessor(sampleRate)
        val blockSize = 4410
        val lowBuf = FloatArray(blockSize)
        val midBuf = FloatArray(blockSize)

        var idx = 0L
        var lowSnap = lowProc.processBlock(FloatArray(0), FloatArray(0))
        var midSnap = midProc.processBlock(FloatArray(0), FloatArray(0))
        repeat(10) {
            for (i in 0 until blockSize) {
                lowBuf[i] = (0.25 * sin(2.0 * PI * 20.0 * idx / sampleRate)).toFloat()
                midBuf[i] = (0.25 * sin(2.0 * PI * 1000.0 * idx / sampleRate)).toFloat()
                idx++
            }
            lowSnap = lowProc.processBlock(lowBuf, lowBuf)
            midSnap = midProc.processBlock(midBuf, midBuf)
        }

        assertTrue(
            "20Hz rumble (${lowSnap.momentaryLufs} LUFS) should be significantly quieter than 1kHz (${midSnap.momentaryLufs} LUFS)",
            lowSnap.momentaryLufs < midSnap.momentaryLufs - 6f
        )

        midProc.reset()
        val afterReset = midProc.processBlock(FloatArray(blockSize), FloatArray(blockSize))
        assertEquals(-70f, afterReset.integratedLufs, 0.1f)
        assertEquals(-90f, afterReset.truePeakDb, 0.1f)
    }
}
