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

    private var debouncedSaveJob: Job? = null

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

    /**
     * Updates [config] and persists it.
     * - For discrete controls (`immediate = true`), flushes synchronously to disk right away.
     * - For continuous slider drags (`immediate = false`), debounces background IO writes
     *   and pairs with [flushConfigSync] on slider release and Activity pause/stop.
     */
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

    /**
     * Synchronously flushes the current configuration to disk (atomic file + SharedPreferences.commit).
     * Called on slider drag release, TuningPanel close, Activity onPause(), and onStop().
     */
    fun flushConfigSync() {
        debouncedSaveJob?.cancel()
        repository.saveSync(_config.value)
    }

    fun setMeterMode(mode: MeterMode) = updateConfig(immediate = true) { it.copy(meterMode = mode) }

    fun setChannelMode(mode: ChannelMode) = updateConfig(immediate = true) { it.copy(channelMode = mode) }

    fun setOrientationMode(mode: OrientationMode) =
        updateConfig(immediate = true) { it.copy(orientationMode = mode) }

    fun applyPreset(preset: ThemePreset) = updateConfig(immediate = true) { it.withPreset(preset) }

    fun resetDefaults() = updateConfig(immediate = true) { MeterConfig(demoMode = it.demoMode) }

    override fun onCleared() {
        flushConfigSync()
        super.onCleared()
        audioEngine.stop()
    }
}
