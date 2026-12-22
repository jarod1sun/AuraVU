package com.auravu.meter.audio

import com.auravu.meter.model.MeterConfig
import kotlin.math.exp

/**
 * Pure, deterministic ballistics and dynamic-range engine for Hi-Fi VU meters,
 * LED peak bargraphs, and multi-band spectrum analyzers.
 *
 * Supports:
 * - Dynamic range mapping (minDb .. maxDb) + input gain calibration
 * - Asymmetric fade-in (attackMs) and fade-out (releaseMs)
 * - Analog needle spring-damper inertia (vuDamping)
 * - Peak-hold timers and smooth peak decay
 * - Phosphor / LED afterglow trails
 * - Clip indicator latch
 */
class BallisticsEngine(initialBands: Int = 20) {

    private class ChannelState {
        var value: Float = 0f
        var velocity: Float = 0f
        var peak: Float = 0f
        var peakHoldRemainingMs: Float = 0f
        var trail: Float = 0f
        var peakDb: Float = -90f
        var clipHoldRemainingMs: Float = 0f
    }

    private val leftState = ChannelState()
    private val rightState = ChannelState()

    private var bandValues = FloatArray(initialBands)
    private var bandPeaks = FloatArray(initialBands)
    private var bandPeakHoldMs = FloatArray(initialBands)
    private var bandTrails = FloatArray(initialBands)

    data class Snapshot(
        val leftNormalized: Float,
        val rightNormalized: Float,
        val leftPeakNormalized: Float,
        val rightPeakNormalized: Float,
        val leftTrailNormalized: Float,
        val rightTrailNormalized: Float,
        val leftDb: Float,
        val rightDb: Float,
        val leftPeakDb: Float,
        val rightPeakDb: Float,
        val leftClip: Boolean,
        val rightClip: Boolean,
        val bands: FloatArray,
        val bandPeaks: FloatArray,
        val bandTrails: FloatArray
    )

    fun resetPeaks() {
        leftState.peak = leftState.value
        leftState.peakDb = -90f
        leftState.peakHoldRemainingMs = 0f
        leftState.clipHoldRemainingMs = 0f

        rightState.peak = rightState.value
        rightState.peakDb = -90f
        rightState.peakHoldRemainingMs = 0f
        rightState.clipHoldRemainingMs = 0f

        for (i in bandPeaks.indices) {
            bandPeaks[i] = bandValues[i]
            bandPeakHoldMs[i] = 0f
        }
    }

    fun step(
        rawLeftDb: Float,
        rawRightDb: Float,
        rawBandDb: FloatArray,
        dtSeconds: Float,
        config: MeterConfig
    ): Snapshot {
        val dt = dtSeconds.coerceIn(0.001f, 0.1f)
        val dtMs = dt * 1000f

        ensureBandCapacity(rawBandDb.size)

        val gainedLeftDb = (rawLeftDb + config.inputGainDb).coerceIn(-90f, 12f)
        val gainedRightDb = (rawRightDb + config.inputGainDb).coerceIn(-90f, 12f)

        val targetLeft = dbToNormalized(gainedLeftDb, config.minDb, config.maxDb)
        val targetRight = dbToNormalized(gainedRightDb, config.minDb, config.maxDb)

        updateChannel(leftState, targetLeft, gainedLeftDb, dt, dtMs, config)
        updateChannel(rightState, targetRight, gainedRightDb, dt, dtMs, config)

        val attackCoeff = expCoeff(dt, config.attackMs / 1000f)
        val releaseCoeff = expCoeff(dt, config.releaseMs / 1000f)
        val trailReleaseSec = (config.releaseMs / 1000f) * (1.2f + config.afterglow * 3.2f)
        val trailReleaseCoeff = expCoeff(dt, trailReleaseSec)

        for (i in rawBandDb.indices) {
            val gainedBandDb = (rawBandDb[i] + config.inputGainDb).coerceIn(-90f, 12f)
            val target = dbToNormalized(gainedBandDb, config.minDb, config.maxDb)
            val prev = bandValues[i]
            val coeff = if (target >= prev) attackCoeff else releaseCoeff
            val next = (prev + (target - prev) * coeff).coerceIn(0f, 1f)
            bandValues[i] = next

            // Peak hold per band
            if (next >= bandPeaks[i]) {
                bandPeaks[i] = next
                bandPeakHoldMs[i] = config.peakHoldMs
            } else if (bandPeakHoldMs[i] > 0f) {
                bandPeakHoldMs[i] = (bandPeakHoldMs[i] - dtMs).coerceAtLeast(0f)
            } else {
                bandPeaks[i] = (bandPeaks[i] - config.peakFallSpeed * dt).coerceAtLeast(next)
            }

            // Afterglow trail per band
            bandTrails[i] = if (next >= bandTrails[i]) {
                next
            } else {
                (bandTrails[i] + (next - bandTrails[i]) * trailReleaseCoeff).coerceIn(0f, 1f)
            }
        }

        return Snapshot(
            leftNormalized = leftState.value,
            rightNormalized = rightState.value,
            leftPeakNormalized = leftState.peak,
            rightPeakNormalized = rightState.peak,
            leftTrailNormalized = leftState.trail,
            rightTrailNormalized = rightState.trail,
            leftDb = gainedLeftDb,
            rightDb = gainedRightDb,
            leftPeakDb = leftState.peakDb,
            rightPeakDb = rightState.peakDb,
            leftClip = leftState.clipHoldRemainingMs > 0f,
            rightClip = rightState.clipHoldRemainingMs > 0f,
            bands = bandValues.copyOf(),
            bandPeaks = bandPeaks.copyOf(),
            bandTrails = bandTrails.copyOf()
        )
    }

    private fun updateChannel(
        state: ChannelState,
        target: Float,
        gainedDb: Float,
        dt: Float,
        dtMs: Float,
        config: MeterConfig
    ) {
        val attackCoeff = expCoeff(dt, config.attackMs / 1000f)
        val releaseCoeff = expCoeff(dt, config.releaseMs / 1000f)

        // Blend first-order envelope with damped spring inertia for authentic analog VU feel
        val desired = if (target >= state.value) {
            state.value + (target - state.value) * attackCoeff
        } else {
            state.value + (target - state.value) * releaseCoeff
        }

        val damping = config.vuDamping.coerceIn(0.2f, 1.0f)
        if (damping >= 0.95f) {
            state.value = desired.coerceIn(0f, 1f)
            state.velocity = 0f
        } else {
            val omega = 18f + (1f - damping) * 14f
            val accel = omega * omega * (desired - state.value) - 2f * damping * omega * state.velocity
            state.velocity += accel * dt
            state.value = (state.value + state.velocity * dt).coerceIn(0f, 1.04f)
            if (state.value <= 0f || state.value >= 1.04f) {
                state.velocity *= 0.25f
            }
        }

        val clamped = state.value.coerceIn(0f, 1f)

        // Peak hold
        if (clamped >= state.peak) {
            state.peak = clamped
            state.peakHoldRemainingMs = config.peakHoldMs
        } else if (state.peakHoldRemainingMs > 0f) {
            state.peakHoldRemainingMs = (state.peakHoldRemainingMs - dtMs).coerceAtLeast(0f)
        } else {
            state.peak = (state.peak - config.peakFallSpeed * dt).coerceAtLeast(clamped)
        }

        if (gainedDb > state.peakDb) {
            state.peakDb = gainedDb
        } else if (state.peakHoldRemainingMs <= 0f) {
            state.peakDb = (state.peakDb - 8f * dt).coerceAtLeast(gainedDb)
        }

        // Afterglow trail
        val trailReleaseSec = (config.releaseMs / 1000f) * (1.25f + config.afterglow * 3.5f)
        val trailCoeff = expCoeff(dt, trailReleaseSec)
        state.trail = if (clamped >= state.trail) {
            clamped
        } else {
            (state.trail + (clamped - state.trail) * trailCoeff).coerceIn(0f, 1f)
        }

        // Clip LED latch (triggers near ceiling)
        if (gainedDb >= config.maxDb - 0.5f) {
            state.clipHoldRemainingMs = 650f
        } else if (state.clipHoldRemainingMs > 0f) {
            state.clipHoldRemainingMs = (state.clipHoldRemainingMs - dtMs).coerceAtLeast(0f)
        }
    }

    private fun ensureBandCapacity(count: Int) {
        if (bandValues.size != count) {
            bandValues = FloatArray(count)
            bandPeaks = FloatArray(count)
            bandPeakHoldMs = FloatArray(count)
            bandTrails = FloatArray(count)
        }
    }

    companion object {
        fun dbToNormalized(db: Float, minDb: Float, maxDb: Float): Float {
            val span = (maxDb - minDb).coerceAtLeast(6f)
            return ((db - minDb) / span).coerceIn(0f, 1f)
        }

        fun expCoeff(dtSeconds: Float, timeConstantSeconds: Float): Float {
            val tau = timeConstantSeconds.coerceAtLeast(0.002f)
            return (1.0 - exp((-dtSeconds / tau).toDouble())).toFloat().coerceIn(0f, 1f)
        }
    }
}
