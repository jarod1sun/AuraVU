package com.auravu.meter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auravu.meter.model.ChannelMode
import com.auravu.meter.model.MeterConfig
import com.auravu.meter.model.OrientationMode
import com.auravu.meter.model.ScopeDisplayMode
import com.auravu.meter.model.ThemePreset
import com.auravu.meter.viewmodel.CalibrationPhase
import com.auravu.meter.viewmodel.CalibrationState
import kotlin.math.roundToInt

private val DIAL_BG_SWATCHES = listOf(
    0xFF0A244F, // McIntosh Sapphire
    0xFF131820, // Studio Obsidian
    0xFF071A19, // VFD Deep Teal
    0xFF180C2E, // Cyber Indigo
    0xFF221116, // Deep Burgundy
    0xFF1B1915, // Matte Bronze
    0xFFE5A446, // Vintage Tungsten Amber
    0xFFF2E6CC, // Accuphase Ivory
    0xFFEAF0F5, // Studio Silver White
    0xFF090B0E  // Pure Piano Black
)

private val PRIMARY_COLOR_SWATCHES = listOf(
    0xFF4CC9FF, // Ice Cyan
    0xFF2EE58B, // Studio Emerald
    0xFF2DF5C6, // VFD Mint
    0xFFFFB74D, // Warm Amber
    0xFFD4A24C, // Champagne Gold
    0xFFFF4DA6, // Neon Rose
    0xFF9C6BFF, // Electric Violet
    0xFFF4FAFF, // Pure White
    0xFF1A1008  // Classic Charcoal (for light dials)
)

private val PEAK_COLOR_SWATCHES = listOf(
    0xFFFF3653, // Hi-Fi Crimson
    0xFFFF3B30, // Studio Red
    0xFFD32F2F, // Vintage Deep Red
    0xFFFF6D00, // Vivid Orange
    0xFFFF2E7E, // Hot Magenta
    0xFFFFD600  // Warning Gold
)

private val SCALE_COLOR_SWATCHES = listOf(
    0xFFD9F3FF, // Cyan White
    0xFFEAF2FA, // Cool White
    0xFF8CFFDF, // Phosphor Mint
    0xFFFFD782, // Warm Gold
    0xFF23160B, // Dark Espresso (light dials)
    0xFF1A1A1A  // Graphite Black (light dials)
)

/**
 * Real-time Hi-Fi effect tuning console organized into 3 clean tabs:
 * 1. 表头色彩 (Presets, custom dial/needle/peak/scale colors, backlight, glass)
 * 2. 淡入淡出 (Fade-in attack, fade-out release, peak hold, afterglow, needle damping)
 * 3. 动态与设置 (Dynamic range min/max dB, mic gain, LUFS target, scope settings, orientation)
 */
@Composable
fun TuningPanel(
    config: MeterConfig,
    calibrationState: CalibrationState,
    onUpdate: ((MeterConfig) -> MeterConfig) -> Unit,
    onUpdateSlider: ((MeterConfig) -> MeterConfig) -> Unit,
    onFlushConfig: () -> Unit,
    onCalibrateReference: () -> Unit,
    onCalibrateNoiseFloor: () -> Unit,
    onRestoreCalibration: () -> Unit,
    onApplyPreset: (ThemePreset) -> Unit,
    onResetDefaults: () -> Unit,
    onOpenAbout: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var confirmResetOpen by remember { mutableStateOf(false) }
    val tabs = listOf("表头色彩", "淡入淡出", "动态与设置")

    Column(
        modifier = modifier
            .background(Color(0xF011161F), RoundedCornerShape(18.dp))
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "效果调谐台",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFEAF2FA)
                )
                Text(
                    text = "参数修改自动实时保存",
                    fontSize = 10.sp,
                    color = Color(0xFF8194A8)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onOpenAbout) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = "关于与说明",
                        tint = Color(0xFFAAB8C8)
                    )
                }
                IconButton(onClick = { confirmResetOpen = true }) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = "恢复默认",
                        tint = Color(0xFFAAB8C8)
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "关闭",
                        tint = Color(0xFFEAF2FA)
                    )
                }
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color.Transparent,
            contentColor = config.activePrimary,
            divider = { HorizontalDivider(color = Color(0x22FFFFFF)) }
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = title,
                            fontSize = 13.sp,
                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                0 -> AppearanceTab(
                    config = config,
                    onUpdate = onUpdate,
                    onUpdateSlider = onUpdateSlider,
                    onFlushConfig = onFlushConfig,
                    onApplyPreset = onApplyPreset
                )
                1 -> BallisticsTab(
                    config = config,
                    onUpdateSlider = onUpdateSlider,
                    onFlushConfig = onFlushConfig
                )
                2 -> AudioAndDisplayTab(
                    config = config,
                    calibrationState = calibrationState,
                    onUpdate = onUpdate,
                    onUpdateSlider = onUpdateSlider,
                    onFlushConfig = onFlushConfig,
                    onCalibrateReference = onCalibrateReference,
                    onCalibrateNoiseFloor = onCalibrateNoiseFloor,
                    onRestoreCalibration = onRestoreCalibration
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (confirmResetOpen) {
        AlertDialog(
            onDismissRequest = { confirmResetOpen = false },
            containerColor = Color(0xFF151C27),
            titleContentColor = Color(0xFFF0F6FC),
            textContentColor = Color(0xFFB5C4D4),
            title = { Text("恢复默认参数？", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = { Text("将重置所有表盘配色、动态范围、淡入淡出与示波器参数为初始默认值。", fontSize = 13.sp) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmResetOpen = false
                        onResetDefaults()
                    }
                ) {
                    Text("确认重置", color = config.activePeak, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetOpen = false }) {
                    Text("取消", color = Color(0xFF9EB0C4))
                }
            }
        )
    }
}

@Composable
private fun AppearanceTab(
    config: MeterConfig,
    onUpdate: ((MeterConfig) -> MeterConfig) -> Unit,
    onUpdateSlider: ((MeterConfig) -> MeterConfig) -> Unit,
    onFlushConfig: () -> Unit,
    onApplyPreset: (ThemePreset) -> Unit
) {
    SectionLabel("经典 Hi-Fi 表头预设")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ThemePreset.entries.forEach { preset ->
            val selected = !config.useCustomColors && config.themePreset == preset
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(preset.dialBackgroundColor))
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) Color(preset.primaryColor) else Color(0x38FFFFFF),
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable { onApplyPreset(preset) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(preset.primaryColor))
                    )
                    Text(
                        text = preset.label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (preset.isLightDial) Color(0xFF1A140C) else Color(0xFFF0F6FC)
                    )
                }
            }
        }
    }

    ColorSwatchRow(
        title = "表头底色 (Dial Face)",
        swatches = DIAL_BG_SWATCHES,
        selectedColor = config.dialBackgroundColor,
        onSelect = { colorHex ->
            onUpdate {
                val lightDial = isLightColor(colorHex)
                it.copy(
                    useCustomColors = true,
                    dialBackgroundColor = colorHex,
                    scaleColor = if (lightDial) 0xFF201A12 else 0xFFDCEBF8,
                    needleColor = if (lightDial) 0xFF1A120A else it.primaryColor
                )
            }
        }
    )

    ColorSwatchRow(
        title = "主电平 / 指针色彩",
        swatches = PRIMARY_COLOR_SWATCHES,
        selectedColor = config.primaryColor,
        onSelect = { colorHex ->
            onUpdate {
                it.copy(
                    useCustomColors = true,
                    primaryColor = colorHex,
                    needleColor = colorHex
                )
            }
        }
    )

    ColorSwatchRow(
        title = "峰值 / 过载红区色彩",
        swatches = PEAK_COLOR_SWATCHES,
        selectedColor = config.peakColor,
        onSelect = { colorHex ->
            onUpdate { it.copy(useCustomColors = true, peakColor = colorHex) }
        }
    )

    ColorSwatchRow(
        title = "刻度线与标尺文字颜色",
        swatches = SCALE_COLOR_SWATCHES,
        selectedColor = config.scaleColor,
        onSelect = { colorHex ->
            onUpdate { it.copy(useCustomColors = true, scaleColor = colorHex) }
        }
    )

    TuningSlider(
        label = "表头背光亮度 / 发光强度",
        valueText = "${(config.backlightIntensity * 100).roundToInt()}%",
        value = config.backlightIntensity,
        range = 0f..1f,
        accent = config.activePrimary,
        onValueChange = { v -> onUpdateSlider { it.copy(backlightIntensity = v) } },
        onValueChangeFinished = onFlushConfig
    )

    ToggleRow(
        title = "高光玻璃反光质感",
        subtitle = "模拟实体 Hi-Fi 仪表玻璃罩高光",
        checked = config.glassReflection,
        onCheckedChange = { c -> onUpdate { it.copy(glassReflection = c) } }
    )
}

@Composable
private fun BallisticsTab(
    config: MeterConfig,
    onUpdateSlider: ((MeterConfig) -> MeterConfig) -> Unit,
    onFlushConfig: () -> Unit
) {
    TuningSlider(
        label = "淡入响应时间 (Attack)",
        valueText = "${config.attackMs.roundToInt()} ms",
        value = config.attackMs,
        range = 5f..250f,
        accent = config.activePrimary,
        onValueChange = { v -> onUpdateSlider { it.copy(attackMs = v) } },
        onValueChangeFinished = onFlushConfig
    )

    TuningSlider(
        label = "淡出回落时间 (Release)",
        valueText = "${config.releaseMs.roundToInt()} ms",
        value = config.releaseMs,
        range = 60f..1600f,
        accent = config.activePrimary,
        onValueChange = { v -> onUpdateSlider { it.copy(releaseMs = v) } },
        onValueChangeFinished = onFlushConfig
    )

    TuningSlider(
        label = "余晖淡出拖尾 (Afterglow)",
        valueText = "${(config.afterglow * 100).roundToInt()}%",
        value = config.afterglow,
        range = 0f..1f,
        accent = config.activePrimary,
        onValueChange = { v -> onUpdateSlider { it.copy(afterglow = v) } },
        onValueChangeFinished = onFlushConfig
    )

    TuningSlider(
        label = "峰值保持时间 (Peak Hold)",
        valueText = String.format("%.1f s", config.peakHoldMs / 1000f),
        value = config.peakHoldMs,
        range = 0f..3000f,
        accent = config.activePeak,
        onValueChange = { v -> onUpdateSlider { it.copy(peakHoldMs = v) } },
        onValueChangeFinished = onFlushConfig
    )

    TuningSlider(
        label = "峰值回落速度",
        valueText = String.format("%.2fx", config.peakFallSpeed),
        value = config.peakFallSpeed,
        range = 0.1f..2.0f,
        accent = config.activePeak,
        onValueChange = { v -> onUpdateSlider { it.copy(peakFallSpeed = v) } },
        onValueChangeFinished = onFlushConfig
    )

    TuningSlider(
        label = "模拟指针机械阻尼 (VU Damping)",
        valueText = "${(config.vuDamping * 100).roundToInt()}%",
        value = config.vuDamping,
        range = 0.25f..1.0f,
        accent = config.activeMid,
        onValueChange = { v -> onUpdateSlider { it.copy(vuDamping = v) } },
        onValueChangeFinished = onFlushConfig
    )
}

@Composable
private fun AudioAndDisplayTab(
    config: MeterConfig,
    calibrationState: CalibrationState,
    onUpdate: ((MeterConfig) -> MeterConfig) -> Unit,
    onUpdateSlider: ((MeterConfig) -> MeterConfig) -> Unit,
    onFlushConfig: () -> Unit,
    onCalibrateReference: () -> Unit,
    onCalibrateNoiseFloor: () -> Unit,
    onRestoreCalibration: () -> Unit
) {
    // Quick Calibration Card
    val isBusy = calibrationState.phase != CalibrationPhase.IDLE
    val hasSavedCal = config.lastCalibratedGainDb != null || config.lastCalibratedMinDb != null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x22FFFFFF))
            .border(1.dp, config.activePrimary.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "麦克风快速校准（适配不同手机与桌面距离）",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = config.activePrimary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onCalibrateReference,
                enabled = !isBusy,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFEAF2FA))
            ) {
                Text(
                    text = if (calibrationState.phase == CalibrationPhase.SAMPLING_REFERENCE) "采样中…" else "一键校准 0 VU",
                    fontSize = 11.sp
                )
            }
            OutlinedButton(
                onClick = onCalibrateNoiseFloor,
                enabled = !isBusy,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFEAF2FA))
            ) {
                Text(
                    text = if (calibrationState.phase == CalibrationPhase.SAMPLING_NOISE_FLOOR) "采样中…" else "标定环境底噪",
                    fontSize = 11.sp
                )
            }
        }
        if (hasSavedCal) {
            val savedSummary = buildString {
                config.lastCalibratedGainDb?.let { append(String.format("增益 %+.0fdB", it)) }
                if (config.lastCalibratedGainDb != null && config.lastCalibratedMinDb != null) append(" / ")
                config.lastCalibratedMinDb?.let { append("底噪 ${it.roundToInt()}dB") }
            }
            OutlinedButton(
                onClick = onRestoreCalibration,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = config.activeMid)
            ) {
                Text("恢复上次校准值 ($savedSummary)", fontSize = 11.sp)
            }
        }
        calibrationState.message?.let { msg ->
            Text(
                text = msg,
                fontSize = 11.sp,
                color = config.activeMid
            )
        }
    }

    TuningSlider(
        label = "麦克风输入增益 / 灵敏度",
        valueText = String.format("%+.0f dB", config.inputGainDb),
        value = config.inputGainDb,
        range = -12f..30f,
        accent = config.activePrimary,
        onValueChange = { v -> onUpdateSlider { it.copy(inputGainDb = v) } },
        onValueChangeFinished = onFlushConfig
    )

    TuningSlider(
        label = "动态范围下限 (底噪门限 Min dB)",
        valueText = "${config.minDb.roundToInt()} dB",
        value = config.minDb,
        range = -72f..-24f,
        accent = config.activePrimary,
        onValueChange = { v ->
            onUpdateSlider {
                val safeMin = minOf(v, it.maxDb - 12f)
                it.copy(minDb = safeMin)
            }
        },
        onValueChangeFinished = onFlushConfig
    )

    TuningSlider(
        label = "动态范围上限 (满度基准 Max dB)",
        valueText = "${config.maxDb.roundToInt()} dB",
        value = config.maxDb,
        range = -12f..0f,
        accent = config.activePeak,
        onValueChange = { v ->
            onUpdateSlider {
                val safeMax = maxOf(v, it.minDb + 12f)
                it.copy(maxDb = safeMax)
            }
        },
        onValueChangeFinished = onFlushConfig
    )

    SectionLabel("声道指示模式")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ChannelMode.entries.forEach { mode ->
            FilterChip(
                selected = config.channelMode == mode,
                onClick = { onUpdate { it.copy(channelMode = mode) } },
                label = { Text(mode.label, fontSize = 12.sp) }
            )
        }
    }

    SectionLabel("多频段数量 (FFT 频谱)")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(12, 20, 31).forEach { count ->
            FilterChip(
                selected = config.bandCount == count,
                onClick = { onUpdate { it.copy(bandCount = count) } },
                label = { Text("${count} 频段", fontSize = 12.sp) }
            )
        }
    }

    SectionLabel("LUFS 目标响度基准 (ITU-R BS.1770)")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(-14f to "-14 流媒体", -16f to "-16 音乐", -23f to "-23 广播").forEach { (target, label) ->
            FilterChip(
                selected = kotlin.math.abs(config.lufsTarget - target) < 0.5f,
                onClick = { onUpdate { it.copy(lufsTarget = target) } },
                label = { Text(label, fontSize = 12.sp) }
            )
        }
    }

    SectionLabel("示波器显示模式 (Hi-Fi CRT)")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ScopeDisplayMode.entries.forEach { mode ->
            FilterChip(
                selected = config.scopeDisplayMode == mode,
                onClick = { onUpdate { it.copy(scopeDisplayMode = mode) } },
                label = { Text(mode.label, fontSize = 12.sp) }
            )
        }
    }

    TuningSlider(
        label = "示波器时基窗口 (Timebase)",
        valueText = "${config.scopeTimebaseMs.roundToInt()} ms",
        value = config.scopeTimebaseMs,
        range = 4f..32f,
        accent = config.activePrimary,
        onValueChange = { v -> onUpdateSlider { it.copy(scopeTimebaseMs = v) } },
        onValueChangeFinished = onFlushConfig
    )

    TuningSlider(
        label = "示波器垂直倍率 (Vertical Gain)",
        valueText = String.format("%.1fx", config.scopeGain),
        value = config.scopeGain,
        range = 0.5f..5.0f,
        accent = config.activeMid,
        onValueChange = { v -> onUpdateSlider { it.copy(scopeGain = v) } },
        onValueChangeFinished = onFlushConfig
    )

    SectionLabel("屏幕方向 (竖屏 / 横屏)")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OrientationMode.entries.forEach { mode ->
            FilterChip(
                selected = config.orientationMode == mode,
                onClick = { onUpdate { it.copy(orientationMode = mode) } },
                label = { Text(mode.label, fontSize = 12.sp) }
            )
        }
    }

    ToggleRow(
        title = "桌面省电模式 (30fps + 静音休眠)",
        subtitle = "长时间放置于功放旁时显著降低功耗与发热",
        checked = config.powerSaverMode,
        onCheckedChange = { c -> onUpdate { it.copy(powerSaverMode = c) } }
    )

    ToggleRow(
        title = "极简纯净表盘",
        subtitle = "隐藏数字读数与辅助角标，呈现纯物理表盘质感",
        checked = config.cleanMinimalUi,
        onCheckedChange = { c -> onUpdate { it.copy(cleanMinimalUi = c) } }
    )

    ToggleRow(
        title = "桌面模式屏幕常亮",
        subtitle = "作为桌面拾音表时防止自动熄屏",
        checked = config.keepScreenOn,
        onCheckedChange = { c -> onUpdate { it.copy(keepScreenOn = c) } }
    )

    ToggleRow(
        title = "显示数字 dB 响度读数",
        subtitle = "在表盘边缘显示实时 dBFS 与峰值",
        checked = config.showNumericReadout,
        onCheckedChange = { c -> onUpdate { it.copy(showNumericReadout = c) } }
    )

    ToggleRow(
        title = "内置音乐演示信号 (Demo)",
        subtitle = "开启后使用模拟双声道音乐测试视觉效果",
        checked = config.demoMode,
        onCheckedChange = { c -> onUpdate { it.copy(demoMode = c) } }
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color(0xFF9FB0C4)
    )
}

@Composable
private fun ColorSwatchRow(
    title: String,
    swatches: List<Long>,
    selectedColor: Long,
    onSelect: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionLabel(title)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            swatches.forEach { hex ->
                val isSelected = selectedColor == hex
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) Color.White else Color(0x55FFFFFF),
                            shape = CircleShape
                        )
                        .clickable { onSelect(hex) }
                )
            }
        }
    }
}

@Composable
private fun TuningSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, fontSize = 12.sp, color = Color(0xFFDCE6F2))
            Text(
                text = valueText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = Color(0x33FFFFFF)
            ),
            modifier = Modifier.height(34.dp)
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 13.sp, color = Color(0xFFEAF2FA))
            Text(text = subtitle, fontSize = 11.sp, color = Color(0xFF8C9DB0))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun isLightColor(argb: Long): Boolean {
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val luma = 0.299f * r + 0.587f * g + 0.114f * b
    return luma > 0.52f
}
