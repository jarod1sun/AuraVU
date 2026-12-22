package com.auravu.meter.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Process
import com.auravu.meter.model.ChannelMode
import com.auravu.meter.model.MeterConfig
import com.auravu.meter.model.MeterFrame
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
 * computes stereo RMS/peak loudness, multi-band FFT spectrum, ITU-R BS.1770 K-weighted LUFS,
 * and zero-crossing stabilized stereo oscilloscope waveforms at ~60fps.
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

        // Subtle single-pole filters for dual-mono stereo spread mode on single-mic devices
        var lpState = 0f
        var lastTimestampNs = System.nanoTime()

        try {
            while (scope.isActive) {
                if (pendingReset) {
                    pendingReset = false
                    lufsProcessor.reset()
                }

                val cfg = configProvider()
                val shouldUseMic = micPermissionGranted && !cfg.demoMode
                val wantsStereo = cfg.channelMode == ChannelMode.STEREO

                // Reconfigure AudioRecord only if mic mode or stereo preference changed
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
                    delay(16)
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

                // Push samples into FFT & Oscilloscope circular buffers
                for (i in 0 until FRAME_SAMPLES) {
                    val l = leftBlock[i]
                    val r = rightBlock[i]
                    ringLeft[ringPos] = l
                    ringRight[ringPos] = r
                    ringMono[ringPos] = (l + r) * 0.5f
                    ringPos = (ringPos + 1) % FFT_SIZE
                }

                // Linearize circular buffers
                val firstPart = FFT_SIZE - ringPos
                System.arraycopy(ringMono, ringPos, fftWindow, 0, firstPart)
                System.arraycopy(ringLeft, ringPos, linearLeft, 0, firstPart)
                System.arraycopy(ringRight, ringPos, linearRight, 0, firstPart)
                if (ringPos > 0) {
                    System.arraycopy(ringMono, 0, fftWindow, firstPart, ringPos)
                    System.arraycopy(ringLeft, 0, linearLeft, firstPart, ringPos)
                    System.arraycopy(ringRight, 0, linearRight, firstPart, ringPos)
                }

                val leftDb = computeRmsDb(leftBlock)
                val rightDb = computeRmsDb(rightBlock)

                val bandCount = cfg.bandCount.coerceIn(8, 31)
                if (bandCount != lastBandCount) {
                    cachedBandCenters = fft.computeBandCenters(bandCount)
                    lastBandCount = bandCount
                }
                val rawBandDb = fft.computeLogBandsDb(fftWindow, bandCount)

                val lufsSnap = lufsProcessor.processBlock(
                    left = leftBlock,
                    right = rightBlock,
                    inputGainDb = cfg.inputGainDb
                )

                val (scopeL, scopeR) = extractStabilizedScope(
                    linearLeft = linearLeft,
                    linearRight = linearRight,
                    timebaseMs = cfg.scopeTimebaseMs,
                    gainLinear = (10.0.pow(cfg.inputGainDb / 20.0) * cfg.scopeGain).toFloat()
                )

                val nowNs = System.nanoTime()
                val dtSec = ((nowNs - lastTimestampNs) / 1_000_000_000.0).toFloat()
                    .coerceIn(0.004f, 0.08f)
                lastTimestampNs = nowNs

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
                    leftPeakDb = snap.leftPeakDb,
                    rightPeakDb = snap.rightPeakDb,
                    leftClip = snap.leftClip,
                    rightClip = snap.rightClip,
                    bands = snap.bands,
                    bandPeaks = snap.bandPeaks,
                    bandTrails = snap.bandTrails,
                    bandCenterHz = cachedBandCenters,
                    momentaryLufs = lufsSnap.momentaryLufs,
                    shortTermLufs = lufsSnap.shortTermLufs,
                    integratedLufs = lufsSnap.integratedLufs,
                    loudnessRangeLu = lufsSnap.loudnessRangeLu,
                    truePeakDb = lufsSnap.truePeakDb,
                    lufsHistory = lufsSnap.history,
                    scopeLeft = scopeL,
                    scopeRight = scopeR,
                    isHardwareStereo = isHwStereo && isMicLive,
                    isCapturingMic = isMicLive,
                    isDemoSignal = !isMicLive
                )
            }
        } finally {
            releaseRecorder(recorder)
        }
    }

    /**
     * Extracts a rising-edge zero-crossing-triggered stereo waveform window
     * resampled cleanly to [SCOPE_OUTPUT_POINTS] points.
     */
    private fun extractStabilizedScope(
        linearLeft: FloatArray,
        linearRight: FloatArray,
        timebaseMs: Float,
        gainLinear: Float
    ): Pair<FloatArray, FloatArray> {
        val windowSamples = ((timebaseMs.coerceIn(4f, 36f) / 1000f) * SAMPLE_RATE)
            .toInt()
            .coerceIn(160, SCOPE_RING_SIZE - 128)

        val maxStart = SCOPE_RING_SIZE - windowSamples - 1
        var triggerStart = maxStart / 2
        val hysteresis = 0.008f
        var armed = false

        // Search rising-edge zero-crossing on mono sum for rock-steady waveform lock
        val searchEnd = minOf(maxStart, SCOPE_RING_SIZE - windowSamples)
        for (i in 4 until searchEnd) {
            val m = (linearLeft[i] + linearRight[i]) * 0.5f
            if (!armed) {
                if (m < -hysteresis) armed = true
            } else if (m >= 0f) {
                triggerStart = i
                break
            }
        }

        val outL = FloatArray(SCOPE_OUTPUT_POINTS)
        val outR = FloatArray(SCOPE_OUTPUT_POINTS)
        val step = windowSamples.toFloat() / (SCOPE_OUTPUT_POINTS - 1)

        for (p in 0 until SCOPE_OUTPUT_POINTS) {
            val pos = triggerStart + p * step
            val idx0 = pos.toInt().coerceIn(0, SCOPE_RING_SIZE - 2)
            val frac = pos - idx0
            val l = linearLeft[idx0] + (linearLeft[idx0 + 1] - linearLeft[idx0]) * frac
            val r = linearRight[idx0] + (linearRight[idx0 + 1] - linearRight[idx0]) * frac
            outL[p] = (l * gainLinear).coerceIn(-1.15f, 1.15f)
            outR[p] = (r * gainLinear).coerceIn(-1.15f, 1.15f)
        }
        return outL to outR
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
