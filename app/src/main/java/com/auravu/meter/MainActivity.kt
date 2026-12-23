package com.auravu.meter

import android.Manifest
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auravu.meter.model.OrientationMode
import com.auravu.meter.ui.MeterScreen
import com.auravu.meter.ui.theme.AuraVuTheme
import com.auravu.meter.viewmodel.MeterViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: MeterViewModel by viewModels()

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onMicPermissionChanged(granted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureImmersiveMode()

        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onMicPermissionChanged(hasMic)
        if (!hasMic) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }

        setContent {
            AuraVuTheme {
                val config by viewModel.config.collectAsStateWithLifecycle()
                val frame by viewModel.frame.collectAsStateWithLifecycle()
                val calibrationState by viewModel.calibrationState.collectAsStateWithLifecycle()
                val micGranted by viewModel.micPermissionGranted.collectAsStateWithLifecycle()

                LaunchedEffect(config.keepScreenOn) {
                    if (config.keepScreenOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                LaunchedEffect(config.orientationMode) {
                    requestedOrientation = when (config.orientationMode) {
                        OrientationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                        OrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        OrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                    }
                }

                MeterScreen(
                    config = config,
                    frame = frame,
                    calibrationState = calibrationState,
                    micPermissionGranted = micGranted,
                    onRequestMicPermission = {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onSelectMode = viewModel::setMeterMode,
                    onUpdateConfig = { transform -> viewModel.updateConfig(immediate = true, transform = transform) },
                    onUpdateSlider = { transform -> viewModel.updateConfig(immediate = false, transform = transform) },
                    onFlushConfig = viewModel::flushConfigSync,
                    onCalibrateReference = viewModel::calibrateReferenceLevel,
                    onCalibrateNoiseFloor = viewModel::calibrateNoiseFloor,
                    onRestoreCalibration = viewModel::restoreLastCalibration,
                    onShareScreenshot = {
                        com.auravu.meter.ui.ShareHelper.captureAndShare(this@MainActivity)
                    },
                    onApplyPreset = viewModel::applyPreset,
                    onResetPeaks = viewModel::resetPeaks,
                    onResetDefaults = viewModel::resetDefaults
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onMicPermissionChanged(hasMic)
        viewModel.startCapture()
    }

    override fun onPause() {
        viewModel.flushConfigSync()
        super.onPause()
    }

    override fun onStop() {
        viewModel.flushConfigSync()
        super.onStop()
        viewModel.stopCapture()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            configureImmersiveMode()
        }
    }

    private fun configureImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
