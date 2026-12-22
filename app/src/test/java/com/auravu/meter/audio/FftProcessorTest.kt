package com.auravu.meter.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class FftProcessorTest {

    @Test
    fun `pure 1kHz sine wave peaks near 1kHz bin and reports near 0 dBFS`() {
        val sampleRate = 44100
        val fftSize = 2048
        val processor = FftProcessor(fftSize = fftSize, sampleRate = sampleRate)

        val targetFreq = 1000f
        val samples = FloatArray(fftSize) { i ->
            sin(2.0 * PI * targetFreq * i / sampleRate).toFloat()
        }

        val magDb = processor.computeMagnitudeDb(samples)
        val expectedBin = (targetFreq * fftSize / sampleRate).toInt()

        var maxBin = 0
        var maxDb = -200f
        for (i in 1 until magDb.size) {
            if (magDb[i] > maxDb) {
                maxDb = magDb[i]
                maxBin = i
            }
        }

        assertTrue("Peak bin $maxBin should be within 1 bin of $expectedBin", kotlin.math.abs(maxBin - expectedBin) <= 1)
        assertTrue("Full-scale sine should measure near 0 dBFS, got $maxDb", maxDb in -2.5f..1.0f)
    }

    @Test
    fun `logarithmic multi-band output isolates low and high tones cleanly`() {
        val sampleRate = 44100
        val fftSize = 2048
        val processor = FftProcessor(fftSize = fftSize, sampleRate = sampleRate)
        val bandCount = 20

        val lowTone = FloatArray(fftSize) { i ->
            (0.5 * sin(2.0 * PI * 100.0 * i / sampleRate)).toFloat()
        }
        val highTone = FloatArray(fftSize) { i ->
            (0.5 * sin(2.0 * PI * 8000.0 * i / sampleRate)).toFloat()
        }

        val lowBands = processor.computeLogBandsDb(lowTone, bandCount)
        val highBands = processor.computeLogBandsDb(highTone, bandCount)

        val lowPeakIndex = lowBands.indices.maxByOrNull { lowBands[it] } ?: -1
        val highPeakIndex = highBands.indices.maxByOrNull { highBands[it] } ?: -1

        assertTrue("100Hz tone should peak in lower third of bands, got $lowPeakIndex", lowPeakIndex in 1..6)
        assertTrue("8kHz tone should peak in upper third of bands, got $highPeakIndex", highPeakIndex >= 14)

        val centers = processor.computeBandCenters(bandCount)
        assertEquals(bandCount, centers.size)
        for (i in 1 until centers.size) {
            assertTrue("Band centers must be strictly increasing", centers[i] > centers[i - 1])
        }
    }
}
