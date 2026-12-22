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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class MeterViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SettingsRepository(application)

    private val _config = MutableStateFlow(repository.load())
    val config: StateFlow<MeterConfig> = _config.asStateFlow()

    private val _micPermissionGranted = MutableStateFlow(false)
    val micPermissionGranted: StateFlow<Boolean> = _micPermissionGranted.asStateFlow()

    private val audioEngine = AudioCaptureEngine(
        scope = viewModelScope,
        configProvider = { _config.value }
    )

    val frame: StateFlow<MeterFrame> = audioEngine.frames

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

    fun updateConfig(transform: (MeterConfig) -> MeterConfig) {
        _config.update { current ->
            val updated = transform(current)
            repository.save(updated)
            updated
        }
    }

    fun setMeterMode(mode: MeterMode) = updateConfig { it.copy(meterMode = mode) }

    fun setChannelMode(mode: ChannelMode) = updateConfig { it.copy(channelMode = mode) }

    fun setOrientationMode(mode: OrientationMode) = updateConfig { it.copy(orientationMode = mode) }

    fun applyPreset(preset: ThemePreset) = updateConfig { it.withPreset(preset) }

    fun resetDefaults() = updateConfig { MeterConfig(demoMode = it.demoMode) }

    override fun onCleared() {
        super.onCleared()
        audioEngine.stop()
    }
}
