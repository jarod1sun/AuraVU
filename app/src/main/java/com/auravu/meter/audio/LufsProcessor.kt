package com.auravu.meter.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.tan

/**
 * ITU-R BS.1770-4 / EBU R128 K-weighted LUFS loudness processor.
 *
 * Computes:
 * - Momentary LUFS (M, 400ms sliding window)
 * - Short-Term LUFS (S, 3.0s sliding window)
 * - Integrated LUFS (I, two-stage absolute -70 LUFS + relative -10 LU gated loudness)
 * - Loudness Range (LRA, 10th-95th percentile spread of gated 3s short-term loudness)
 * - True Peak estimate (dBTP via 4x cubic Catmull-Rom inter-sample interpolation)
 * - Rolling LUFS history for real-time studio loudness graphing
 */
class LufsProcessor(private val sampleRate: Int = 44100) {

    companion object {
        private const val FLOOR_LUFS = -70.0f
        private const val ABSOLUTE_GATE_LUFS = -70.0
        private const val RELATIVE_GATE_OFFSET = -10.0
        private const val LRA_RELATIVE_OFFSET = -20.0
        private const val MAX_INTEGRATED_BLOCKS = 36000 // ~1 hour of 100ms hops
        private const val HISTORY_SIZE = 120            // ~12s at 10Hz history ticks
    }

    private class Biquad(
        private val b0: Double,
        private val b1: Double,
        private val b2: Double,
        private val a1: Double,
        private val a2: Double
    ) {
        private var z1 = 0.0
        private var z2 = 0.0

        fun process(x: Double): Double {
            val y = b0 * x + z1
            z1 = b1 * x - a1 * y + z2
            z2 = b2 * x - a2 * y
            return y
        }

        fun reset() {
            z1 = 0.0
            z2 = 0.0
        }
    }

    data class Snapshot(
        val momentaryLufs: Float,
        val shortTermLufs: Float,
        val integratedLufs: Float,
        val loudnessRangeLu: Float,
        val truePeakDb: Float,
        val history: FloatArray
    )

    private val stage1L: Biquad
    private val stage1R: Biquad
    private val stage2L: Biquad
    private val stage2R: Biquad

    init {
        // Stage 1: ITU-R BS.1770-4 High-Shelf Pre-Filter (+3.99984 dB, f0 = 1681.97 Hz)
        val db = 3.999843853973347
        val f0Shelf = 1681.974450955533
        val qShelf = 0.7071752369554196
        val k1 = tan(PI * f0Shelf / sampleRate)
        val vh = 10.0.pow(db / 20.0)
        val vb = vh.pow(0.4996667741545416)
        val a0s = 1.0 + k1 / qShelf + k1 * k1
        val s1b0 = (vh + vb * k1 / qShelf + k1 * k1) / a0s
        val s1b1 = 2.0 * (k1 * k1 - vh) / a0s
        val s1b2 = (vh - vb * k1 / qShelf + k1 * k1) / a0s
        val s1a1 = 2.0 * (k1 * k1 - 1.0) / a0s
        val s1a2 = (1.0 - k1 / qShelf + k1 * k1) / a0s

        stage1L = Biquad(s1b0, s1b1, s1b2, s1a1, s1a2)
        stage1R = Biquad(s1b0, s1b1, s1b2, s1a1, s1a2)

        // Stage 2: ITU-R BS.1770-4 High-Pass RLB Weighting Filter (f0 = 38.135 Hz)
        val f0Hp = 38.13547087602444
        val qHp = 0.5003270373238773
        val k2 = tan(PI * f0Hp / sampleRate)
        val a0h = 1.0 + k2 / qHp + k2 * k2
        val s2b0 = 1.0 / a0h
        val s2b1 = -2.0 / a0h
        val s2b2 = 1.0 / a0h
        val s2a1 = 2.0 * (k2 * k2 - 1.0) / a0h
        val s2a2 = (1.0 - k2 / qHp + k2 * k2) / a0h

        stage2L = Biquad(s2b0, s2b1, s2b2, s2a1, s2a2)
        stage2R = Biquad(s2b0, s2b1, s2b2, s2a1, s2a2)
    }

    // 100ms hop blocks
    private val hopSamples = max(1, sampleRate / 10)
    private var hopEnergyAccum = 0.0
    private var hopSampleCount = 0

    // Sliding window of 30 recent 100ms blocks (3.0s short-term; last 4 = 400ms momentary)
    private val recentHops = DoubleArray(30)
    private var recentHopIndex = 0
    private var recentHopCount = 0

    // Integrated 400ms block mean energies & 3s short-term loudness values for LRA
    private val integratedBlocks = DoubleArray(MAX_INTEGRATED_BLOCKS)
    private var integratedBlockCount = 0
    private var integratedWriteIndex = 0

    private val shortTermBlocks = DoubleArray(MAX_INTEGRATED_BLOCKS / 2)
    private var shortTermBlockCount = 0
    private var shortTermWriteIndex = 0

    // Rolling visual history (10 Hz)
    private val historyRing = FloatArray(HISTORY_SIZE) { FLOOR_LUFS }
    private var historyIndex = 0

    // True peak Catmull-Rom 4-tap state per channel
    private val prevL = DoubleArray(3)
    private val prevR = DoubleArray(3)
    private var maxTruePeakLinear = 0.0

    // Cached outputs
    private var cachedMomentary = FLOOR_LUFS
    private var cachedShortTerm = FLOOR_LUFS
    private var cachedIntegrated = FLOOR_LUFS
    private var cachedLra = 0f

    fun reset() {
        stage1L.reset()
        stage1R.reset()
        stage2L.reset()
        stage2R.reset()
        hopEnergyAccum = 0.0
        hopSampleCount = 0
        recentHops.fill(0.0)
        recentHopIndex = 0
        recentHopCount = 0
        integratedBlockCount = 0
        integratedWriteIndex = 0
        shortTermBlockCount = 0
        shortTermWriteIndex = 0
        historyRing.fill(FLOOR_LUFS)
        historyIndex = 0
        prevL.fill(0.0)
        prevR.fill(0.0)
        maxTruePeakLinear = 0.0
        cachedMomentary = FLOOR_LUFS
        cachedShortTerm = FLOOR_LUFS
        cachedIntegrated = FLOOR_LUFS
        cachedLra = 0f
    }

    fun processBlock(
        left: FloatArray,
        right: FloatArray,
        inputGainDb: Float = 0f
    ): Snapshot {
        val count = minOf(left.size, right.size)
        val gainLinear = 10.0.pow(inputGainDb / 20.0)

        for (i in 0 until count) {
            val lIn = left[i] * gainLinear
            val rIn = right[i] * gainLinear

            updateTruePeak(lIn, prevL)
            updateTruePeak(rIn, prevR)

            val kl = stage2L.process(stage1L.process(lIn))
            val kr = stage2R.process(stage1R.process(rIn))

            // BS.1770 stereo weighting: G_L = 1.0, G_R = 1.0
            hopEnergyAccum += (kl * kl + kr * kr)
            hopSampleCount++

            if (hopSampleCount >= hopSamples) {
                val meanEnergy = hopEnergyAccum / hopSampleCount
                commitHopBlock(meanEnergy)
                hopEnergyAccum = 0.0
                hopSampleCount = 0
            }
        }

        // Smooth intra-hop momentary update so UI responds fluidly at 60fps
        val liveMomentary = computeLiveMomentary()
        cachedMomentary = liveMomentary

        val truePeakDb = if (maxTruePeakLinear > 1e-6) {
            (20.0 * log10(maxTruePeakLinear)).toFloat().coerceIn(-90f, 12f)
        } else {
            -90f
        }

        return Snapshot(
            momentaryLufs = cachedMomentary,
            shortTermLufs = cachedShortTerm,
            integratedLufs = cachedIntegrated,
            loudnessRangeLu = cachedLra,
            truePeakDb = truePeakDb,
            history = buildOrderedHistory()
        )
    }

    private fun commitHopBlock(hopMeanEnergy: Double) {
        recentHops[recentHopIndex] = hopMeanEnergy
        recentHopIndex = (recentHopIndex + 1) % recentHops.size
        if (recentHopCount < recentHops.size) recentHopCount++

        // 400ms momentary energy (last 4 hops)
        val mCount = minOf(recentHopCount, 4)
        val momentaryEnergy = averageRecentHops(mCount)
        val momentaryLufs = energyToLufs(momentaryEnergy)
        cachedMomentary = momentaryLufs

        // Push to rolling history
        historyRing[historyIndex] = momentaryLufs
        historyIndex = (historyIndex + 1) % HISTORY_SIZE

        // Record 400ms block for Integrated LUFS once we have at least 4 hops (400ms)
        if (recentHopCount >= 4) {
            integratedBlocks[integratedWriteIndex] = momentaryEnergy
            integratedWriteIndex = (integratedWriteIndex + 1) % MAX_INTEGRATED_BLOCKS
            if (integratedBlockCount < MAX_INTEGRATED_BLOCKS) integratedBlockCount++
            cachedIntegrated = computeIntegratedLufs()
        }

        // 3.0s short-term energy (up to 30 hops)
        val sCount = minOf(recentHopCount, 30)
        val shortTermEnergy = averageRecentHops(sCount)
        cachedShortTerm = energyToLufs(shortTermEnergy)

        if (recentHopCount >= 30) {
            shortTermBlocks[shortTermWriteIndex] = shortTermEnergy
            shortTermWriteIndex = (shortTermWriteIndex + 1) % shortTermBlocks.size
            if (shortTermBlockCount < shortTermBlocks.size) shortTermBlockCount++
            cachedLra = computeLoudnessRange()
        }
    }

    private fun computeLiveMomentary(): Float {
        if (recentHopCount == 0 && hopSampleCount == 0) return FLOOR_LUFS
        val partialEnergy = if (hopSampleCount > 0) hopEnergyAccum / hopSampleCount else 0.0
        val partialWeight = hopSampleCount.toDouble() / hopSamples
        var sum = partialEnergy * partialWeight
        var weight = partialWeight

        val fullHops = minOf(recentHopCount, 3)
        for (k in 0 until fullHops) {
            val idx = (recentHopIndex - 1 - k + recentHops.size) % recentHops.size
            sum += recentHops[idx]
            weight += 1.0
        }
        return if (weight > 1e-6) energyToLufs(sum / weight) else FLOOR_LUFS
    }

    private fun averageRecentHops(count: Int): Double {
        if (count <= 0) return 0.0
        var sum = 0.0
        for (k in 0 until count) {
            val idx = (recentHopIndex - 1 - k + recentHops.size) % recentHops.size
            sum += recentHops[idx]
        }
        return sum / count
    }

    private fun computeIntegratedLufs(): Float {
        if (integratedBlockCount == 0) return FLOOR_LUFS
        val absThreshEnergy = lufsToEnergy(ABSOLUTE_GATE_LUFS)

        // Pass 1: absolute gate (-70 LUFS)
        var absSum = 0.0
        var absCount = 0
        for (i in 0 until integratedBlockCount) {
            val e = integratedBlocks[i]
            if (e > absThreshEnergy) {
                absSum += e
                absCount++
            }
        }
        if (absCount == 0) return FLOOR_LUFS

        val ungatedLufs = -0.691 + 10.0 * log10(absSum / absCount)
        val relThreshEnergy = lufsToEnergy(ungatedLufs + RELATIVE_GATE_OFFSET)

        // Pass 2: relative gate (-10 LU)
        var relSum = 0.0
        var relCount = 0
        for (i in 0 until integratedBlockCount) {
            val e = integratedBlocks[i]
            if (e > absThreshEnergy && e > relThreshEnergy) {
                relSum += e
                relCount++
            }
        }
        return if (relCount > 0) energyToLufs(relSum / relCount) else FLOOR_LUFS
    }

    private fun computeLoudnessRange(): Float {
        if (shortTermBlockCount < 4) return 0f
        val absThreshEnergy = lufsToEnergy(ABSOLUTE_GATE_LUFS)
        var sum = 0.0
        var count = 0
        for (i in 0 until shortTermBlockCount) {
            val e = shortTermBlocks[i]
            if (e > absThreshEnergy) {
                sum += e
                count++
            }
        }
        if (count < 4) return 0f

        val meanLufs = -0.691 + 10.0 * log10(sum / count)
        val relThreshEnergy = lufsToEnergy(meanLufs + LRA_RELATIVE_OFFSET)

        val gated = DoubleArray(count)
        var gCount = 0
        for (i in 0 until shortTermBlockCount) {
            val e = shortTermBlocks[i]
            if (e > absThreshEnergy && e > relThreshEnergy) {
                gated[gCount++] = -0.691 + 10.0 * log10(e)
            }
        }
        if (gCount < 4) return 0f

        gated.sort(0, gCount)
        val p10 = gated[((gCount - 1) * 0.10).toInt()]
        val p95 = gated[((gCount - 1) * 0.95).toInt()]
        return (p95 - p10).toFloat().coerceIn(0f, 40f)
    }

    private fun updateTruePeak(sample: Double, prev: DoubleArray) {
        val x0 = prev[0]
        val x1 = prev[1]
        val x2 = prev[2]
        val x3 = sample

        var localMax = max(abs(x1), abs(x2))
        // Evaluate Catmull-Rom cubic interpolation at t = 0.25, 0.5, 0.75 between x1 and x2
        val c0 = x1
        val c1 = 0.5 * (x2 - x0)
        val c2 = x0 - 2.5 * x1 + 2.0 * x2 - 0.5 * x3
        val c3 = 0.5 * (x3 - x0) + 1.5 * (x1 - x2)

        val p25 = abs(c0 + 0.25 * (c1 + 0.25 * (c2 + 0.25 * c3)))
        val p50 = abs(c0 + 0.50 * (c1 + 0.50 * (c2 + 0.50 * c3)))
        val p75 = abs(c0 + 0.75 * (c1 + 0.75 * (c2 + 0.75 * c3)))

        localMax = max(localMax, max(p25, max(p50, p75)))
        if (localMax > maxTruePeakLinear) {
            maxTruePeakLinear = localMax
        }

        prev[0] = x1
        prev[1] = x2
        prev[2] = x3
    }

    private fun buildOrderedHistory(): FloatArray {
        val out = FloatArray(HISTORY_SIZE)
        val firstPart = HISTORY_SIZE - historyIndex
        System.arraycopy(historyRing, historyIndex, out, 0, firstPart)
        if (historyIndex > 0) {
            System.arraycopy(historyRing, 0, out, firstPart, historyIndex)
        }
        return out
    }

    private fun energyToLufs(energy: Double): Float {
        return if (energy > 1e-10) {
            (-0.691 + 10.0 * log10(energy)).toFloat().coerceIn(FLOOR_LUFS, 6f)
        } else {
            FLOOR_LUFS
        }
    }

    private fun lufsToEnergy(lufs: Double): Double = 10.0.pow((lufs + 0.691) / 10.0)
}
