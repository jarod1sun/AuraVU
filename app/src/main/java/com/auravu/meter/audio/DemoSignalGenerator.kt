package com.auravu.meter.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates realistic musical stereo PCM frames (bass groove, snare transients,
 * stereo-panned warm chords, and sparkling high-frequency harmonics) for
 * previewing and tuning the Hi-Fi meters without requiring external audio.
 */
class DemoSignalGenerator(private val sampleRate: Int = 44100) {

    private var sampleIndex: Long = 0L
    private val rng = Random(42)

    fun fillStereoBlock(leftOut: FloatArray, rightOut: FloatArray) {
        val count = minOf(leftOut.size, rightOut.size)
        val bpm = 114.0
        val beatDuration = 60.0 / bpm

        for (i in 0 until count) {
            val t = sampleIndex.toDouble() / sampleRate
            sampleIndex++

            val beatPhase = (t % beatDuration) / beatDuration
            val barPhase = (t % (beatDuration * 4.0)) / (beatDuration * 4.0)
            val phraseEnv = 0.68 + 0.32 * sin(2.0 * PI * t * 0.14)

            // Kick drum sub-bass punch on each beat
            val kickEnv = exp(-beatPhase * 11.0)
            val kickFreq = 52.0 + 75.0 * exp(-beatPhase * 28.0)
            val kick = sin(2.0 * PI * kickFreq * t) * kickEnv * 0.42

            // Snare / clap mid-high transient on beats 2 & 4
            val snarePhase = ((t + beatDuration) % (beatDuration * 2.0)) / (beatDuration * 2.0)
            val snareEnv = if (snarePhase < 0.25) exp(-snarePhase * 24.0) else 0.0
            val snareNoise = (rng.nextDouble() * 2.0 - 1.0) * snareEnv * 0.24
            val snareBody = sin(2.0 * PI * 210.0 * t) * snareEnv * 0.16

            // Stereo panned warm chord progression
            val rootHz = when {
                barPhase < 0.25 -> 130.81 // C3
                barPhase < 0.50 -> 146.83 // D3
                barPhase < 0.75 -> 164.81 // E3
                else -> 110.00            // A2
            }
            val padLeft = (sin(2.0 * PI * rootHz * 2.0 * t) * 0.14 +
                sin(2.0 * PI * rootHz * 3.0 * t) * 0.10 +
                sin(2.0 * PI * rootHz * 5.0 * t) * 0.06) * (0.65 + 0.35 * sin(2.0 * PI * t * 0.37))

            val padRight = (sin(2.0 * PI * rootHz * 2.0 * t + 0.7) * 0.13 +
                sin(2.0 * PI * rootHz * 2.5 * t) * 0.11 +
                sin(2.0 * PI * rootHz * 6.0 * t) * 0.06) * (0.65 + 0.35 * sin(2.0 * PI * t * 0.43 + 1.4))

            // Melody lead gently panning L <-> R
            val pan = 0.5 + 0.42 * sin(2.0 * PI * t * 0.28)
            val melodyNote = rootHz * (4.0 + 2.0 * abs(sin(2.0 * PI * t * 0.5)))
            val melody = sin(2.0 * PI * melodyNote * t) * exp(-((t % (beatDuration * 0.5)) / (beatDuration * 0.5)) * 4.5) * 0.16

            // Crisp hi-hat shimmer on 8th notes
            val hatPhase = (t % (beatDuration * 0.5)) / (beatDuration * 0.5)
            val hatEnv = exp(-hatPhase * 34.0)
            val hat = (sin(2.0 * PI * 6800.0 * t) + sin(2.0 * PI * 10400.0 * t) + (rng.nextDouble() - 0.5)) * hatEnv * 0.065

            val l = ((kick + snareBody + snareNoise * 0.9 + padLeft + melody * (1.0 - pan) + hat * 0.85) * phraseEnv)
                .toFloat().coerceIn(-0.98f, 0.98f)
            val r = ((kick + snareBody + snareNoise * 1.05 + padRight + melody * pan + hat * 1.1) * phraseEnv)
                .toFloat().coerceIn(-0.98f, 0.98f)

            leftOut[i] = l
            rightOut[i] = r
        }
    }
}
