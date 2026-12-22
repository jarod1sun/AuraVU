package com.auravu.meter.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Real-time Radix-2 Cooley-Tukey FFT processor with Hann windowing and
 * logarithmic multi-band octave/third-octave RTA aggregation.
 */
class FftProcessor(
    val fftSize: Int = 2048,
    val sampleRate: Int = 44100
) {
    init {
        require(fftSize > 0 && (fftSize and (fftSize - 1)) == 0) {
            "fftSize must be a power of 2"
        }
    }

    private val halfSize = fftSize / 2
    private val window = FloatArray(fftSize) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (fftSize - 1)))).toFloat()
    }

    // Coherent gain of Hann window is 0.5 -> positive-frequency amplitude of a full-scale sine is N/4
    private val magnitudeScale = 4.0f / fftSize

    private val real = FloatArray(fftSize)
    private val imag = FloatArray(fftSize)
    private val magnitudeDb = FloatArray(halfSize)

    private val bitRev = IntArray(fftSize)
    private val cosTable = FloatArray(halfSize)
    private val sinTable = FloatArray(halfSize)

    init {
        val bits = Integer.numberOfTrailingZeros(fftSize)
        for (i in 0 until fftSize) {
            var x = i
            var r = 0
            for (b in 0 until bits) {
                r = (r shl 1) or (x and 1)
                x = x ushr 1
            }
            bitRev[i] = r
        }
        for (i in 0 until halfSize) {
            val angle = -2.0 * PI * i / fftSize
            cosTable[i] = cos(angle).toFloat()
            sinTable[i] = sin(angle).toFloat()
        }
    }

    /**
     * Computes magnitude spectrum in dBFS for the given normalized [-1, 1] PCM window.
     * Returns internal array of length fftSize / 2.
     */
    fun computeMagnitudeDb(samples: FloatArray): FloatArray {
        val count = minOf(samples.size, fftSize)
        for (i in 0 until fftSize) {
            val s = if (i < count) samples[i] else 0f
            val rev = bitRev[i]
            real[rev] = s * window[i]
            imag[rev] = 0f
        }

        // Iterative Cooley-Tukey FFT
        var len = 2
        while (len <= fftSize) {
            val halfLen = len ushr 1
            val tableStep = fftSize / len
            var i = 0
            while (i < fftSize) {
                var k = 0
                for (j in 0 until halfLen) {
                    val c = cosTable[k]
                    val s = sinTable[k]
                    val uR = real[i + j]
                    val uI = imag[i + j]
                    val tR = real[i + j + halfLen] * c - imag[i + j + halfLen] * s
                    val tI = real[i + j + halfLen] * s + imag[i + j + halfLen] * c

                    real[i + j] = uR + tR
                    imag[i + j] = uI + tI
                    real[i + j + halfLen] = uR - tR
                    imag[i + j + halfLen] = uI - tI
                    k += tableStep
                }
                i += len
            }
            len = len shl 1
        }

        for (i in 0 until halfSize) {
            val mag = sqrt(real[i] * real[i] + imag[i] * imag[i]) * magnitudeScale
            magnitudeDb[i] = if (mag > 1e-6f) {
                (20.0 * log10(mag.toDouble())).toFloat().coerceIn(-100f, 6f)
            } else {
                -100f
            }
        }
        return magnitudeDb
    }

    /**
     * Aggregates FFT bins into [bandCount] logarithmically spaced frequency bands
     * from [minFreqHz] to [maxFreqHz], returning dB per band.
     */
    fun computeLogBandsDb(
        samples: FloatArray,
        bandCount: Int,
        minFreqHz: Float = 32f,
        maxFreqHz: Float = 16000f,
        outputDb: FloatArray = FloatArray(bandCount)
    ): FloatArray {
        val specDb = computeMagnitudeDb(samples)
        val nyquist = sampleRate / 2f
        val effectiveMax = minOf(maxFreqHz, nyquist * 0.96f)
        val logRatio = ln(effectiveMax / minFreqHz)
        val binWidth = sampleRate.toFloat() / fftSize

        for (b in 0 until bandCount) {
            val fLow = minFreqHz * kotlin.math.exp(logRatio * b / bandCount)
            val fHigh = minFreqHz * kotlin.math.exp(logRatio * (b + 1) / bandCount)
            val fCenter = sqrt(fLow * fHigh)

            val startBin = (fLow / binWidth).toInt().coerceIn(1, halfSize - 1)
            val endBin = max(startBin, (fHigh / binWidth).toInt().coerceIn(1, halfSize - 1))

            // Blend peak and energy average so narrowband tones & wideband music both look vivid
            var peakDb = -100f
            var energySum = 0.0
            val binCount = (endBin - startBin + 1)
            for (k in startBin..endBin) {
                val db = specDb[k]
                if (db > peakDb) peakDb = db
                val linear = 10.0.pow(db / 10.0)
                energySum += linear
            }
            val avgDb = if (energySum > 1e-12) {
                (10.0 * log10(energySum / binCount)).toFloat()
            } else {
                -100f
            }

            // Pink-noise visual tilt: slight +1.8 dB/octave above 250 Hz so highs remain lively
            val octavesFrom250 = ln(fCenter / 250f) / ln(2f)
            val tiltDb = (octavesFrom250 * 1.4f).coerceIn(-3f, 8f)

            outputDb[b] = (peakDb * 0.65f + avgDb * 0.35f + tiltDb).coerceIn(-100f, 6f)
        }
        return outputDb
    }

    /**
     * Returns the geometric center frequency (Hz) for each logarithmic band.
     */
    fun computeBandCenters(
        bandCount: Int,
        minFreqHz: Float = 32f,
        maxFreqHz: Float = 16000f
    ): FloatArray {
        val nyquist = sampleRate / 2f
        val effectiveMax = minOf(maxFreqHz, nyquist * 0.96f)
        val logRatio = ln(effectiveMax / minFreqHz)
        return FloatArray(bandCount) { b ->
            val fLow = minFreqHz * kotlin.math.exp(logRatio * b / bandCount)
            val fHigh = minFreqHz * kotlin.math.exp(logRatio * (b + 1) / bandCount)
            sqrt(fLow * fHigh)
        }
    }
}
