package com.auravu.meter.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auravu.meter.model.ChannelMode
import com.auravu.meter.model.MeterConfig
import com.auravu.meter.model.MeterFrame
import com.auravu.meter.model.MeterMode
import com.auravu.meter.model.OrientationMode
import com.auravu.meter.model.ThemePreset
import com.auravu.meter.ui.components.AboutDialog
import com.auravu.meter.ui.components.AnalogVuMeter
import com.auravu.meter.ui.components.HybridDeckMeter
import com.auravu.meter.ui.components.LufsMeter
import com.auravu.meter.ui.components.OscilloscopeMeter
import com.auravu.meter.ui.components.SpectrumMeter
import com.auravu.meter.ui.components.StereoLedMeter
import com.auravu.meter.ui.components.TuningPanel
import com.auravu.meter.viewmodel.CalibrationState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun MeterScreen(
    config: MeterConfig,
    frame: MeterFrame,
    calibrationState: CalibrationState,
    micPermissionGranted: Boolean,
    onRequestMicPermission: () -> Unit,
    onSelectMode: (MeterMode) -> Unit,
    onUpdateConfig: ((MeterConfig) -> MeterConfig) -> Unit,
    onUpdateSlider: ((MeterConfig) -> MeterConfig) -> Unit,
    onFlushConfig: () -> Unit,
    onCalibrateReference: () -> Unit,
    onCalibrateNoiseFloor: () -> Unit,
    onRestoreCalibration: () -> Unit,
    onShareScreenshot: () -> Unit,
    onApplyPreset: (ThemePreset) -> Unit,
    onResetPeaks: () -> Unit,
    onResetDefaults: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val uiScope = rememberCoroutineScope()

    var hudVisible by remember { mutableStateOf(true) }
    var tuningOpen by remember { mutableStateOf(false) }
    var aboutOpen by remember { mutableStateOf(false) }

    // Auto-hide HUD after 5.5s when tuning panel and about dialog are closed so desk mode looks like pure hardware
    LaunchedEffect(hudVisible, tuningOpen, aboutOpen) {
        if (hudVisible && !tuningOpen && !aboutOpen) {
            delay(5500)
            hudVisible = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(config.activeChassis)
            .safeDrawingPadding()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (!tuningOpen) {
                    hudVisible = !hudVisible
                }
            }
            .padding(if (isLandscape) 10.dp else 12.dp)
    ) {
        if (isLandscape) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MeterStage(
                    config = config,
                    frame = frame,
                    isLandscape = true,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )

                AnimatedVisibility(
                    visible = tuningOpen,
                    enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                    exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut()
                ) {
                    TuningPanel(
                        config = config,
                        calibrationState = calibrationState,
                        onUpdate = onUpdateConfig,
                        onUpdateSlider = onUpdateSlider,
                        onFlushConfig = onFlushConfig,
                        onCalibrateReference = onCalibrateReference,
                        onCalibrateNoiseFloor = onCalibrateNoiseFloor,
                        onRestoreCalibration = onRestoreCalibration,
                        onApplyPreset = onApplyPreset,
                        onResetDefaults = onResetDefaults,
                        onOpenAbout = { aboutOpen = true },
                        onClose = {
                            onFlushConfig()
                            tuningOpen = false
                        },
                        modifier = Modifier
                            .width(340.dp)
                            .fillMaxHeight()
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MeterStage(
                    config = config,
                    frame = frame,
                    isLandscape = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(if (tuningOpen) 0.44f else 1f)
                )

                AnimatedVisibility(
                    visible = tuningOpen,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.56f)
                ) {
                    TuningPanel(
                        config = config,
                        calibrationState = calibrationState,
                        onUpdate = onUpdateConfig,
                        onUpdateSlider = onUpdateSlider,
                        onFlushConfig = onFlushConfig,
                        onCalibrateReference = onCalibrateReference,
                        onCalibrateNoiseFloor = onCalibrateNoiseFloor,
                        onRestoreCalibration = onRestoreCalibration,
                        onApplyPreset = onApplyPreset,
                        onResetDefaults = onResetDefaults,
                        onOpenAbout = { aboutOpen = true },
                        onClose = {
                            onFlushConfig()
                            tuningOpen = false
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Translucent floating top HUD (auto-hides for pure desk display)
        AnimatedVisibility(
            visible = hudVisible && !tuningOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            TopHudBar(
                config = config,
                frame = frame,
                micPermissionGranted = micPermissionGranted,
                onRequestMicPermission = onRequestMicPermission,
                onSelectMode = onSelectMode,
                onCycleOrientation = {
                    val next = when (config.orientationMode) {
                        OrientationMode.AUTO -> OrientationMode.LANDSCAPE
                        OrientationMode.LANDSCAPE -> OrientationMode.PORTRAIT
                        OrientationMode.PORTRAIT -> OrientationMode.AUTO
                    }
                    onUpdateConfig { it.copy(orientationMode = next) }
                },
                onResetPeaks = onResetPeaks,
                onShareScreenshot = {
                    // Hide HUD momentarily so the shared photo is pure Hi-Fi meter glass
                    hudVisible = false
                    uiScope.launch {
                        delay(140)
                        onShareScreenshot()
                    }
                },
                onOpenAbout = { aboutOpen = true },
                onOpenTuning = {
                    tuningOpen = true
                    hudVisible = true
                }
            )
        }

        // Microphone permission banner when permission is not yet granted and not explicitly in demo mode
        if (!micPermissionGranted && !config.demoMode && !tuningOpen) {
            MicPermissionBanner(
                accent = config.activePrimary,
                onRequestPermission = onRequestMicPermission,
                onUseDemo = { onUpdateConfig { it.copy(demoMode = true) } },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
            )
        }

        if (aboutOpen) {
            AboutDialog(
                config = config,
                onDismiss = { aboutOpen = false }
            )
        }
    }
}

@Composable
private fun MeterStage(
    config: MeterConfig,
    frame: MeterFrame,
    isLandscape: Boolean,
    modifier: Modifier = Modifier
) {
    val isMono = config.channelMode == ChannelMode.MONO

    Box(modifier = modifier) {
        when (config.meterMode) {
            MeterMode.DUAL_VU -> {
                if (isMono) {
                    AnalogVuMeter(
                        channelLabel = "MONO",
                        normalizedLevel = frame.leftNormalized,
                        peakNormalized = frame.leftPeakNormalized,
                        trailNormalized = frame.leftTrailNormalized,
                        currentDb = frame.leftDb,
                        peakDb = frame.leftPeakDb,
                        isClipping = frame.leftClip,
                        config = config,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AnalogVuMeter(
                            channelLabel = "CH-L",
                            normalizedLevel = frame.leftNormalized,
                            peakNormalized = frame.leftPeakNormalized,
                            trailNormalized = frame.leftTrailNormalized,
                            currentDb = frame.leftDb,
                            peakDb = frame.leftPeakDb,
                            isClipping = frame.leftClip,
                            config = config,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        AnalogVuMeter(
                            channelLabel = "CH-R",
                            normalizedLevel = frame.rightNormalized,
                            peakNormalized = frame.rightPeakNormalized,
                            trailNormalized = frame.rightTrailNormalized,
                            currentDb = frame.rightDb,
                            peakDb = frame.rightPeakDb,
                            isClipping = frame.rightClip,
                            config = config,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AnalogVuMeter(
                            channelLabel = "CH-L",
                            normalizedLevel = frame.leftNormalized,
                            peakNormalized = frame.leftPeakNormalized,
                            trailNormalized = frame.leftTrailNormalized,
                            currentDb = frame.leftDb,
                            peakDb = frame.leftPeakDb,
                            isClipping = frame.leftClip,
                            config = config,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                        AnalogVuMeter(
                            channelLabel = "CH-R",
                            normalizedLevel = frame.rightNormalized,
                            peakNormalized = frame.rightPeakNormalized,
                            trailNormalized = frame.rightTrailNormalized,
                            currentDb = frame.rightDb,
                            peakDb = frame.rightPeakDb,
                            isClipping = frame.rightClip,
                            config = config,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }
            }

            MeterMode.STEREO_LED -> {
                StereoLedMeter(
                    frame = frame,
                    config = config,
                    isLandscape = isLandscape,
                    modifier = Modifier.fillMaxSize()
                )
            }

            MeterMode.SPECTRUM -> {
                SpectrumMeter(
                    frame = frame,
                    config = config,
                    compact = false,
                    modifier = Modifier.fillMaxSize()
                )
            }

            MeterMode.LUFS -> {
                LufsMeter(
                    frame = frame,
                    config = config,
                    isLandscape = isLandscape,
                    modifier = Modifier.fillMaxSize()
                )
            }

            MeterMode.OSCILLOSCOPE -> {
                OscilloscopeMeter(
                    frame = frame,
                    config = config,
                    isLandscape = isLandscape,
                    modifier = Modifier.fillMaxSize()
                )
            }

            MeterMode.HYBRID -> {
                HybridDeckMeter(
                    frame = frame,
                    config = config,
                    isLandscape = isLandscape,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun TopHudBar(
    config: MeterConfig,
    frame: MeterFrame,
    micPermissionGranted: Boolean,
    onRequestMicPermission: () -> Unit,
    onSelectMode: (MeterMode) -> Unit,
    onCycleOrientation: () -> Unit,
    onResetPeaks: () -> Unit,
    onShareScreenshot: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenTuning: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xCC0D121A))
            .border(1.dp, Color(0x2DFFFFFF), RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Live input status badge
        val statusColor = when {
            frame.isIdleSleeping -> Color(0xFF7FA6C9)
            frame.isCapturingMic -> Color(0xFF2EE58B)
            frame.isDemoSignal -> Color(0xFFFFB74D)
            else -> Color(0xFFFF5252)
        }
        val statusLabel = when {
            frame.isIdleSleeping -> "省电待机"
            frame.isCapturingMic && frame.isHardwareStereo -> if (config.powerSaverMode) "立体声·省电" else "MIC 立体声"
            frame.isCapturingMic -> if (config.powerSaverMode) "拾音·省电" else "MIC 拾音"
            config.demoMode -> "演示信号"
            !micPermissionGranted -> "待授权"
            else -> "空闲"
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0x22FFFFFF))
                .clickable {
                    if (!micPermissionGranted) onRequestMicPermission()
                }
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )
            Icon(
                imageVector = if (frame.isCapturingMic) Icons.Rounded.Mic else Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = statusLabel,
                color = Color(0xFFEAF2FA),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }

        // Mode switcher pills
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MeterMode.entries.forEach { mode ->
                val active = config.meterMode == mode
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (active) config.activePrimary.copy(alpha = 0.24f) else Color.Transparent
                        )
                        .border(
                            width = 1.dp,
                            color = if (active) config.activePrimary else Color(0x28FFFFFF),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelectMode(mode) }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = mode.shortLabel,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        color = if (active) config.activePrimary else Color(0xFFB8C6D6)
                    )
                }
            }
        }

        // Action icons: Share, Peak Reset, Orientation Cycle, Effect Tuning, About
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onShareScreenshot,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoCamera,
                    contentDescription = "截图分享",
                    tint = Color(0xFFC2D0E0),
                    modifier = Modifier.size(17.dp)
                )
            }
            IconButton(
                onClick = onResetPeaks,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "重置峰值",
                    tint = Color(0xFFC2D0E0),
                    modifier = Modifier.size(17.dp)
                )
            }
            IconButton(
                onClick = onCycleOrientation,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ScreenRotation,
                    contentDescription = "切换屏幕方向",
                    tint = if (config.orientationMode == OrientationMode.AUTO) {
                        Color(0xFFC2D0E0)
                    } else {
                        config.activePrimary
                    },
                    modifier = Modifier.size(17.dp)
                )
            }
            IconButton(
                onClick = onOpenTuning,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "效果调谐",
                    tint = config.activePrimary,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(
                onClick = onOpenAbout,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = "关于与说明",
                    tint = Color(0xFFC2D0E0),
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
private fun MicPermissionBanner(
    accent: Color,
    onRequestPermission: () -> Unit,
    onUseDemo: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xE6111722))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "当前正在播放演示信号",
                color = Color(0xFFF0F6FC),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "授予麦克风权限即可将手机变为实时桌面拾音表",
                color = Color(0xFF9EB0C4),
                fontSize = 11.sp
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(
                onClick = onUseDemo,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0x28FFFFFF),
                    contentColor = Color(0xFFDCE6F2)
                ),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = 10.dp,
                    vertical = 6.dp
                )
            ) {
                Text("保持演示", fontSize = 12.sp)
            }
            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = Color(0xFF06101B)
                ),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = 12.dp,
                    vertical = 6.dp
                )
            ) {
                Text("开启拾音", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
