package com.auravu.meter.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Process
import com.auravu.meter.model.ChannelMode
import com.auravu.meter.model.MeterConfig
import com.auravu.meter.model.MeterFrame
import com.auravu.meter.model.MeterMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Captures real-time microphone audio via AudioRecord (stereo with graceful mono fallback),
 * computes stereo RMS/peak loudness, mode-aware multi-band FFT spectrum, ITU-R BS.1770 LUFS,
 * and Schmitt-triggered oscilloscope waveforms with Power Saver 30fps + silence sleep gating.
 */
class AudioCaptureEngine(
    private val scope: CoroutineScope,
    private val configProvider: () -> MeterConfig
) {
    companion object {
        private const val SAMPLE_RATE = 44100
        private const val FFT_SIZE = 2048
        private const val SCOPE_RING_SIZE = 2048
        private const val SCOPE_OUTPUT_POINTS = 256
        private const val FRAME_SAMPLES = 735 // ~16.6ms @ 44.1kHz (~60fps)
        private const val SILENCE_SLEEP_AFTER_SEC = 3.0f
    }

    private val _frames = MutableStateFlow(MeterFrame())
    val frames: StateFlow<MeterFrame> = _frames.asStateFlow()

    private val fft = FftProcessor(fftSize = FFT_SIZE, sampleRate = SAMPLE_RATE)
    private val ballistics = BallisticsEngine(initialBands = 20)
    private val lufsProcessor = LufsProcessor(sampleRate = SAMPLE_RATE)
    private val demoGenerator = DemoSignalGenerator(sampleRate = SAMPLE_RATE)

    private var job: Job? = null
    private var lastBandCount = -1
    private var cachedBandCenters = FloatArray(20)

    @Volatile
    private var micPermissionGranted = false

    @Volatile
    private var pendingReset = false

    fun setMicPermission(granted: Boolean) {
        val changed = micPermissionGranted != granted
        micPermissionGranted = granted
        if (changed && job?.isActive == true) {
            restart()
        }
    }

    fun start() {
        if (job?.isActive == true) return
        job = scope.launch(Dispatchers.Default) {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            runLoop()
        }
    }

    fun restart() {
        stop()
        start()
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    fun resetPeaks() {
        ballistics.resetPeaks()
        pendingReset = true
    }

    @SuppressLint("MissingPermission")
    private suspend fun runLoop() {
        var recorder: AudioRecord? = null
        var isHwStereo = false
        var activeUseMic = false
        var activeRequestedStereo = false

        val ringMono = FloatArray(FFT_SIZE)
        val ringLeft = FloatArray(SCOPE_RING_SIZE)
        val ringRight = FloatArray(SCOPE_RING_SIZE)
        var ringPos = 0

        val fftWindow = FloatArray(FFT_SIZE)
        val linearLeft = FloatArray(SCOPE_RING_SIZE)
        val linearRight = FloatArray(SCOPE_RING_SIZE)

        val leftBlock = FloatArray(FRAME_SAMPLES)
        val rightBlock = FloatArray(FRAME_SAMPLES)
        var pcmShortBuffer = ShortArray(FRAME_SAMPLES * 2)

        var lpState = 0f
        var lastTimestampNs = System.nanoTime()
        var silentElapsedSec = 0f
        var tickCounter = 0L

        var lastLufsSnap = LufsProcessor.Snapshot(-70f, -70f, -70f, 0f, -90f, FloatArray(0))
        var emptyBandsDb = FloatArray(20) { -100f }

        try {
            while (scope.isActive) {
                if (pendingReset) {
                    pendingReset = false
                    lufsProcessor.reset()
                    lastLufsSnap = LufsProcessor.Snapshot(-70f, -70f, -70f, 0f, -90f, FloatArray(0))
                }

                val cfg = configProvider()
                val shouldUseMic = micPermissionGranted && !cfg.demoMode
                val wantsStereo = cfg.channelMode == ChannelMode.STEREO

                if (shouldUseMic != activeUseMic || (shouldUseMic && wantsStereo != activeRequestedStereo)) {
                    releaseRecorder(recorder)
                    recorder = null
                    isHwStereo = false
                    activeUseMic = shouldUseMic
                    activeRequestedStereo = wantsStereo

                    if (shouldUseMic) {
                        val created = createAudioRecord(preferStereo = wantsStereo)
                        recorder = created.first
                        isHwStereo = created.second
                        try {
                            recorder?.startRecording()
                        } catch (_: Exception) {
                            releaseRecorder(recorder)
                            recorder = null
                            isHwStereo = false
                        }
                    }
                }

                val activeRecorder = recorder
                val isMicLive = activeRecorder != null &&
                    activeRecorder.recordingState == AudioRecord.RECORDSTATE_RECORDING

                if (isMicLive) {
                    val rec = activeRecorder!!
                    val channels = if (isHwStereo) 2 else 1
                    val samplesToRead = FRAME_SAMPLES * channels
                    if (pcmShortBuffer.size < samplesToRead) {
                        pcmShortBuffer = ShortArray(samplesToRead)
                    }
                    val read = rec.read(pcmShortBuffer, 0, samplesToRead)
                    if (read > 0) {
                        val framesRead = read / channels
                        val count = minOf(framesRead, FRAME_SAMPLES)
                        if (isHwStereo) {
                            for (i in 0 until count) {
                                leftBlock[i] = pcmShortBuffer[i * 2] / 32768f
                                rightBlock[i] = pcmShortBuffer[i * 2 + 1] / 32768f
                            }
                        } else {
                            for (i in 0 until count) {
                                val mono = pcmShortBuffer[i] / 32768f
                                if (cfg.channelMode == ChannelMode.DUAL_SPREAD) {
                                    lpState += 0.14f * (mono - lpState)
                                    val hp = mono - lpState
                                    leftBlock[i] = (mono * 0.86f + lpState * 0.24f).coerceIn(-1f, 1f)
                                    rightBlock[i] = (mono * 0.86f + hp * 0.28f).coerceIn(-1f, 1f)
                                } else {
                                    leftBlock[i] = mono
                                    rightBlock[i] = mono
                                }
                            }
                        }
                        if (count < FRAME_SAMPLES) {
                            leftBlock.fill(0f, count, FRAME_SAMPLES)
                            rightBlock.fill(0f, count, FRAME_SAMPLES)
                        }
                    } else {
                        delay(16)
                        continue
                    }
                } else {
                    demoGenerator.fillStereoBlock(leftBlock, rightBlock)
                    delay(if (cfg.powerSaverMode) 32 else 16)
                }

                // Channel mode post-processing
                if (cfg.channelMode == ChannelMode.MONO) {
                    for (i in 0 until FRAME_SAMPLES) {
                        val m = (leftBlock[i] + rightBlock[i]) * 0.5f
                        leftBlock[i] = m
                        rightBlock[i] = m
                    }
                } else if (cfg.channelMode == ChannelMode.DUAL_SPREAD && isHwStereo) {
                    for (i in 0 until FRAME_SAMPLES) {
                        val m = (leftBlock[i] + rightBlock[i]) * 0.5f
                        lpState += 0.14f * (m - lpState)
                        val hp = m - lpState
                        leftBlock[i] = (leftBlock[i] * 0.85f + lpState * 0.22f).coerceIn(-1f, 1f)
                        rightBlock[i] = (rightBlock[i] * 0.85f + hp * 0.25f).coerceIn(-1f, 1f)
                    }
                }

                // Always keep ring buffers current so switching modes or waking from silence is instant
                for (i in 0 until FRAME_SAMPLES) {
                    val l = leftBlock[i]
                    val r = rightBlock[i]
                    ringLeft[ringPos] = l
                    ringRight[ringPos] = r
                    ringMono[ringPos] = (l + r) * 0.5f
                    ringPos = (ringPos + 1) % FFT_SIZE
                }

                val leftDb = computeRmsDb(leftBlock)
                val rightDb = computeRmsDb(rightBlock)
                val rawAmbientDb = maxOf(leftDb, rightDb)

                val nowNs = System.nanoTime()
                val dtSec = ((nowNs - lastTimestampNs) / 1_000_000_000.0).toFloat()
                    .coerceIn(0.004f, 0.12f)

                // Silence idle detection for Power Saver mode
                val effectiveLevelDb = rawAmbientDb + cfg.inputGainDb
                if (cfg.powerSaverMode && effectiveLevelDb < cfg.minDb - 5f) {
                    silentElapsedSec = (silentElapsedSec + dtSec).coerceAtMost(30f)
                } else {
                    silentElapsedSec = 0f
                }
                val isIdleSleeping = cfg.powerSaverMode && silentElapsedSec >= SILENCE_SLEEP_AFTER_SEC

                tickCounter++
                // In Power Saver mode: throttle live rendering to 30fps (skip every other mic block),
                // and when silent-sleeping, throttle to ~10fps idle watch.
                if (isMicLive && cfg.powerSaverMode) {
                    val skipMod = if (isIdleSleeping) 6L else 2L
                    if (tickCounter % skipMod != 0L) {
                        // Still feed LUFS processor when on LUFS mode so integrated timing stays exact
                        if (cfg.meterMode == MeterMode.LUFS && !isIdleSleeping) {
                            lastLufsSnap = lufsProcessor.processBlock(leftBlock, rightBlock, cfg.inputGainDb)
                        }
                        continue
                    }
                }

                lastTimestampNs = nowNs

                // Mode-aware DSP: skip unused heavy transforms to reduce CPU heat & battery drain
                val needsFft = !isIdleSleeping &&
                    (cfg.meterMode == MeterMode.SPECTRUM || cfg.meterMode == MeterMode.HYBRID)
                val needsLufs = !isIdleSleeping && cfg.meterMode == MeterMode.LUFS
                val needsScope = !isIdleSleeping && cfg.meterMode == MeterMode.OSCILLOSCOPE

                val bandCount = cfg.bandCount.coerceIn(8, 31)
                if (bandCount != lastBandCount) {
                    cachedBandCenters = fft.computeBandCenters(bandCount)
                    emptyBandsDb = FloatArray(bandCount) { -100f }
                    lastBandCount = bandCount
                }

                val rawBandDb = if (needsFft) {
                    val firstPart = FFT_SIZE - ringPos
                    System.arraycopy(ringMono, ringPos, fftWindow, 0, firstPart)
                    if (ringPos > 0) {
                        System.arraycopy(ringMono, 0, fftWindow, firstPart, ringPos)
                    }
                    fft.computeLogBandsDb(fftWindow, bandCount)
                } else {
                    emptyBandsDb
                }

                if (needsLufs) {
                    lastLufsSnap = lufsProcessor.processBlock(
                        left = leftBlock,
                        right = rightBlock,
                        inputGainDb = cfg.inputGainDb
                    )
                }

                val (scopeL, scopeR) = if (needsScope) {
                    val firstPart = SCOPE_RING_SIZE - ringPos
                    System.arraycopy(ringLeft, ringPos, linearLeft, 0, firstPart)
                    System.arraycopy(ringRight, ringPos, linearRight, 0, firstPart)
                    if (ringPos > 0) {
                        System.arraycopy(ringLeft, 0, linearLeft, firstPart, ringPos)
                        System.arraycopy(ringRight, 0, linearRight, firstPart, ringPos)
                    }
                    ScopeTrigger.extractStabilizedWindow(
                        linearLeft = linearLeft,
                        linearRight = linearRight,
                        sampleRate = SAMPLE_RATE,
                        timebaseMs = cfg.scopeTimebaseMs,
                        gainLinear = (10.0.pow(cfg.inputGainDb / 20.0) * cfg.scopeGain).toFloat(),
                        outputPoints = SCOPE_OUTPUT_POINTS
                    )
                } else {
                    FloatArray(0) to FloatArray(0)
                }

                val snap = ballistics.step(
                    rawLeftDb = leftDb,
                    rawRightDb = rightDb,
                    rawBandDb = rawBandDb,
                    dtSeconds = dtSec,
                    config = cfg
                )

                _frames.value = MeterFrame(
                    leftNormalized = snap.leftNormalized,
                    rightNormalized = snap.rightNormalized,
                    leftPeakNormalized = snap.leftPeakNormalized,
                    rightPeakNormalized = snap.rightPeakNormalized,
                    leftTrailNormalized = snap.leftTrailNormalized,
                    rightTrailNormalized = snap.rightTrailNormalized,
                    leftDb = snap.leftDb,
                    rightDb = snap.rightDb,
                    rawAmbientDb = rawAmbientDb,
                    leftPeakDb = snap.leftPeakDb,
                    rightPeakDb = snap.rightPeakDb,
                    leftClip = snap.leftClip,
                    rightClip = snap.rightClip,
                    bands = snap.bands,
                    bandPeaks = snap.bandPeaks,
                    bandTrails = snap.bandTrails,
                    bandCenterHz = cachedBandCenters,
                    momentaryLufs = lastLufsSnap.momentaryLufs,
                    shortTermLufs = lastLufsSnap.shortTermLufs,
                    integratedLufs = lastLufsSnap.integratedLufs,
                    loudnessRangeLu = lastLufsSnap.loudnessRangeLu,
                    truePeakDb = lastLufsSnap.truePeakDb,
                    lufsHistory = lastLufsSnap.history,
                    scopeLeft = scopeL,
                    scopeRight = scopeR,
                    isHardwareStereo = isHwStereo && isMicLive,
                    isCapturingMic = isMicLive,
                    isDemoSignal = !isMicLive,
                    isIdleSleeping = isIdleSleeping
                )
            }
        } finally {
            releaseRecorder(recorder)
        }
    }

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(preferStereo: Boolean): Pair<AudioRecord?, Boolean> {
        val sources = listOf(
            MediaRecorder.AudioSource.UNPROCESSED,
            MediaRecorder.AudioSource.CAMCORDER,
            MediaRecorder.AudioSource.MIC
        )

        if (preferStereo) {
            val stereoMinBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (stereoMinBuf > 0) {
                val bufSize = maxOf(stereoMinBuf * 2, FRAME_SAMPLES * 2 * 4)
                for (source in sources) {
                    try {
                        val ar = AudioRecord(
                            source,
                            SAMPLE_RATE,
                            AudioFormat.CHANNEL_IN_STEREO,
                            AudioFormat.ENCODING_PCM_16BIT,
                            bufSize
                        )
                        if (ar.state == AudioRecord.STATE_INITIALIZED) {
                            return ar to true
                        }
                        ar.release()
                    } catch (_: Exception) {
                    }
                }
            }
        }

        val monoMinBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (monoMinBuf > 0) {
            val bufSize = maxOf(monoMinBuf * 2, FRAME_SAMPLES * 2 * 4)
            for (source in listOf(MediaRecorder.AudioSource.MIC, MediaRecorder.AudioSource.DEFAULT)) {
                try {
                    val ar = AudioRecord(
                        source,
                        SAMPLE_RATE,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufSize
                    )
                    if (ar.state == AudioRecord.STATE_INITIALIZED) {
                        return ar to false
                    }
                    ar.release()
                } catch (_: Exception) {
                }
            }
        }

        return null to false
    }

    private fun releaseRecorder(recorder: AudioRecord?) {
        try {
            if (recorder?.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                recorder.stop()
            }
        } catch (_: Exception) {
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
    }

    private fun computeRmsDb(samples: FloatArray): Float {
        if (samples.isEmpty()) return -90f
        var sumSq = 0.0
        for (s in samples) {
            sumSq += s * s
        }
        val rms = sqrt(sumSq / samples.size)
        return if (rms > 1e-6) {
            (20.0 * log10(rms)).toFloat().coerceIn(-90f, 0f)
        } else {
            -90f
        }
    }
}
