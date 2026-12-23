package com.auravu.meter.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.auravu.meter.audio.AudioCaptureEngine
import com.auravu.meter.data.SettingsRepository
import com.auravu.meter.model.ChannelMode
import com.auravu.meter.model.MeterConfig
import com.auravu.meter.model.MeterFrame
import com.auravu.meter.model.MeterMode
import com.auravu.meter.model.OrientationMode
import com.auravu.meter.model.ThemePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class CalibrationPhase {
    IDLE,
    SAMPLING_REFERENCE,
    SAMPLING_NOISE_FLOOR
}

data class CalibrationState(
    val phase: CalibrationPhase = CalibrationPhase.IDLE,
    val message: String? = null
)

class MeterViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SettingsRepository(application)

    private val _config = MutableStateFlow(repository.load())
    val config: StateFlow<MeterConfig> = _config.asStateFlow()

    private val _micPermissionGranted = MutableStateFlow(false)
    val micPermissionGranted: StateFlow<Boolean> = _micPermissionGranted.asStateFlow()

    private val _calibrationState = MutableStateFlow(CalibrationState())
    val calibrationState: StateFlow<CalibrationState> = _calibrationState.asStateFlow()

    private val audioEngine = AudioCaptureEngine(
        scope = viewModelScope,
        configProvider = { _config.value }
    )

    val frame: StateFlow<MeterFrame> = audioEngine.frames

    private var debouncedSaveJob: Job? = null
    private var calibrationJob: Job? = null

    fun onMicPermissionChanged(granted: Boolean) {
        _micPermissionGranted.value = granted
        audioEngine.setMicPermission(granted)
    }

    fun startCapture() {
        audioEngine.start()
    }

    fun stopCapture() {
        audioEngine.stop()
    }

    fun resetPeaks() {
        audioEngine.resetPeaks()
    }

    fun updateConfig(immediate: Boolean = true, transform: (MeterConfig) -> MeterConfig) {
        val updated = _config.updateAndGet(transform)
        if (immediate) {
            debouncedSaveJob?.cancel()
            repository.saveSync(updated)
        } else {
            debouncedSaveJob?.cancel()
            debouncedSaveJob = viewModelScope.launch(Dispatchers.IO) {
                delay(150)
                repository.saveSync(_config.value)
            }
        }
    }

    fun flushConfigSync() {
        debouncedSaveJob?.cancel()
        repository.saveSync(_config.value)
    }

    /**
     * Quick Reference Calibration: samples live audio for ~1.4s and adjusts inputGainDb
     * so current playback level lands smoothly around the Hi-Fi 0 VU sweet spot (maxDb - 4 dB).
     */
    fun calibrateReferenceLevel() {
        if (_calibrationState.value.phase != CalibrationPhase.IDLE) return
        calibrationJob?.cancel()
        calibrationJob = viewModelScope.launch {
            _calibrationState.value = CalibrationState(
                phase = CalibrationPhase.SAMPLING_REFERENCE,
                message = "正在采样当前播放声压 (1.4s)…"
            )
            val samples = mutableListOf<Float>()
            repeat(28) {
                val raw = frame.value.rawAmbientDb
                if (raw > -85f) samples.add(raw)
                delay(50)
            }
            if (samples.isEmpty()) {
                _calibrationState.value = CalibrationState(
                    phase = CalibrationPhase.IDLE,
                    message = "未检测到足够声音，请先播放音乐再试"
                )
                return@launch
            }
            // Use 75th percentile so brief pauses in music don't over-boost gain
            samples.sort()
            val refRawDb = samples[(samples.size * 0.75f).toInt().coerceIn(0, samples.lastIndex)]
            val targetVuDb = _config.value.maxDb - 4f
            val optimalGain = (targetVuDb - refRawDb).roundToInt().toFloat().coerceIn(-12f, 30f)

            updateConfig(immediate = true) {
                it.copy(
                    inputGainDb = optimalGain,
                    lastCalibratedGainDb = optimalGain
                )
            }
            _calibrationState.value = CalibrationState(
                phase = CalibrationPhase.IDLE,
                message = "校准完成：增益已设为 ${String.format("%+.0f dB", optimalGain)} 并记住"
            )
        }
    }

    /**
     * Ambient Noise Floor Calibration: samples quiet room level for ~1.4s and sets
     * minDb slightly above room noise (+4 dB headroom) so needles rest cleanly when silent.
     */
    fun calibrateNoiseFloor() {
        if (_calibrationState.value.phase != CalibrationPhase.IDLE) return
        calibrationJob?.cancel()
        calibrationJob = viewModelScope.launch {
            _calibrationState.value = CalibrationState(
                phase = CalibrationPhase.SAMPLING_NOISE_FLOOR,
                message = "请保持安静，正在标定环境底噪 (1.4s)…"
            )
            val samples = mutableListOf<Float>()
            repeat(28) {
                samples.add(frame.value.rawAmbientDb)
                delay(50)
            }
            samples.sort()
            val medianRawDb = samples[samples.size / 2]
            val currentCfg = _config.value
            val gainedNoiseDb = medianRawDb + currentCfg.inputGainDb
            val safeMaxFloor = minOf(-24f, currentCfg.maxDb - 12f)
            val optimalMinDb = (gainedNoiseDb + 4f).roundToInt().toFloat().coerceIn(-72f, safeMaxFloor)

            updateConfig(immediate = true) {
                it.copy(
                    minDb = optimalMinDb,
                    lastCalibratedMinDb = optimalMinDb
                )
            }
            _calibrationState.value = CalibrationState(
                phase = CalibrationPhase.IDLE,
                message = "底噪标定完成：门限已设为 ${optimalMinDb.roundToInt()} dB 并记住"
            )
        }
    }

    fun restoreLastCalibration() {
        val cfg = _config.value
        val savedGain = cfg.lastCalibratedGainDb
        val savedMin = cfg.lastCalibratedMinDb
        if (savedGain == null && savedMin == null) {
            _calibrationState.value = CalibrationState(message = "尚未保存过校准记录")
            return
        }
        updateConfig(immediate = true) { current ->
            val newGain = savedGain ?: current.inputGainDb
            val newMin = (savedMin ?: current.minDb).coerceAtMost(current.maxDb - 12f)
            current.copy(inputGainDb = newGain, minDb = newMin)
        }
        _calibrationState.value = CalibrationState(
            phase = CalibrationPhase.IDLE,
            message = "已恢复上次校准参数"
        )
    }

    fun setMeterMode(mode: MeterMode) = updateConfig(immediate = true) { it.copy(meterMode = mode) }

    fun setChannelMode(mode: ChannelMode) = updateConfig(immediate = true) { it.copy(channelMode = mode) }

    fun setOrientationMode(mode: OrientationMode) =
        updateConfig(immediate = true) { it.copy(orientationMode = mode) }

    fun applyPreset(preset: ThemePreset) = updateConfig(immediate = true) { it.withPreset(preset) }

    fun resetDefaults() = updateConfig(immediate = true) { MeterConfig(demoMode = it.demoMode) }

    override fun onCleared() {
        calibrationJob?.cancel()
        flushConfigSync()
        super.onCleared()
        audioEngine.stop()
    }
}
