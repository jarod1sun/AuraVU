package com.auravu.meter.model

import androidx.compose.ui.graphics.Color

enum class MeterMode(val label: String, val shortLabel: String) {
    DUAL_VU("Hi-Fi 模拟 VU 表", "VU 表"),
    STEREO_LED("双声道 LED 电平柱", "LED 柱"),
    SPECTRUM("多频段频谱仪", "多频段"),
    LUFS("LUFS 响度计", "LUFS"),
    OSCILLOSCOPE("Hi-Fi 示波器", "示波器"),
    HYBRID("Hi-Fi 综合仪表台", "综合台")
}

enum class ScopeDisplayMode(val label: String) {
    DUAL_SPLIT("波形 + 相位"),
    WAVEFORM("双轨波形"),
    XY_LISSAJOUS("X-Y 相位图")
}

enum class ChannelMode(val label: String) {
    STEREO("立体声"),
    DUAL_SPREAD("微差双表"),
    MONO("单声道")
}

enum class OrientationMode(val label: String) {
    AUTO("自动旋转"),
    LANDSCAPE("锁定横屏"),
    PORTRAIT("锁定竖屏")
}

enum class ThemePreset(
    val label: String,
    val chassisColor: Long,
    val dialBackgroundColor: Long,
    val dialGlowColor: Long,
    val primaryColor: Long,
    val midColor: Long,
    val peakColor: Long,
    val scaleColor: Long,
    val needleColor: Long,
    val isLightDial: Boolean
) {
    MCINTOSH_BLUE(
        label = "麦景图蓝",
        chassisColor = 0xFF090C11,
        dialBackgroundColor = 0xFF0A244F,
        dialGlowColor = 0xFF1F6FEB,
        primaryColor = 0xFF4CC9FF,
        midColor = 0xFF7BE8FF,
        peakColor = 0xFFFF3653,
        scaleColor = 0xFFD9F3FF,
        needleColor = 0xFFF4FAFF,
        isLightDial = false
    ),
    VINTAGE_AMBER(
        label = "复古暖琥珀",
        chassisColor = 0xFF120E0B,
        dialBackgroundColor = 0xFFE5A446,
        dialGlowColor = 0xFFFFD180,
        primaryColor = 0xFFFFB74D,
        midColor = 0xFFFF8A2B,
        peakColor = 0xFFD32F2F,
        scaleColor = 0xFF23160B,
        needleColor = 0xFF1A1008,
        isLightDial = true
    ),
    ACCUPHASE_IVORY(
        label = "金嗓子象牙",
        chassisColor = 0xFF171410,
        dialBackgroundColor = 0xFFF2E6CC,
        dialGlowColor = 0xFFFFF8E8,
        primaryColor = 0xFFD4A24C,
        midColor = 0xFFE58C2A,
        peakColor = 0xFFC62828,
        scaleColor = 0xFF201D18,
        needleColor = 0xFF1B1916,
        isLightDial = true
    ),
    STUDIO_OBSIDIAN(
        label = "监听暗黑",
        chassisColor = 0xFF0A0C0F,
        dialBackgroundColor = 0xFF131820,
        dialGlowColor = 0xFF243447,
        primaryColor = 0xFF2EE58B,
        midColor = 0xFFFFC13B,
        peakColor = 0xFFFF3B4E,
        scaleColor = 0xFFD3DCE6,
        needleColor = 0xFF39F29B,
        isLightDial = false
    ),
    VFD_PHOSPHOR(
        label = "VFD 荧光绿",
        chassisColor = 0xFF070C0C,
        dialBackgroundColor = 0xFF071A19,
        dialGlowColor = 0xFF12524D,
        primaryColor = 0xFF2DF5C6,
        midColor = 0xFF7BFFE0,
        peakColor = 0xFFFF5252,
        scaleColor = 0xFF8CFFDF,
        needleColor = 0xFF3BFFCE,
        isLightDial = false
    ),
    CYBER_ROSE(
        label = "赛博霓虹",
        chassisColor = 0xFF0B0814,
        dialBackgroundColor = 0xFF180C2E,
        dialGlowColor = 0xFF531B8A,
        primaryColor = 0xFF38E8FF,
        midColor = 0xFFC855FF,
        peakColor = 0xFFFF2E7E,
        scaleColor = 0xFFE6D6FF,
        needleColor = 0xFFFF4DA6,
        isLightDial = false
    )
}

data class MeterConfig(
    val meterMode: MeterMode = MeterMode.DUAL_VU,
    val channelMode: ChannelMode = ChannelMode.STEREO,
    val orientationMode: OrientationMode = OrientationMode.AUTO,
    val themePreset: ThemePreset = ThemePreset.MCINTOSH_BLUE,
    val useCustomColors: Boolean = false,
    val dialBackgroundColor: Long = ThemePreset.MCINTOSH_BLUE.dialBackgroundColor,
    val primaryColor: Long = ThemePreset.MCINTOSH_BLUE.primaryColor,
    val midColor: Long = ThemePreset.MCINTOSH_BLUE.midColor,
    val peakColor: Long = ThemePreset.MCINTOSH_BLUE.peakColor,
    val scaleColor: Long = ThemePreset.MCINTOSH_BLUE.scaleColor,
    val needleColor: Long = ThemePreset.MCINTOSH_BLUE.needleColor,
    val backlightIntensity: Float = 0.72f,
    val attackMs: Float = 28f,
    val releaseMs: Float = 380f,
    val peakHoldMs: Float = 1100f,
    val peakFallSpeed: Float = 0.55f,
    val afterglow: Float = 0.45f,
    val minDb: Float = -54f,
    val maxDb: Float = -2f,
    val inputGainDb: Float = 8f,
    val lastCalibratedGainDb: Float? = null,
    val lastCalibratedMinDb: Float? = null,
    val bandCount: Int = 20,
    val vuDamping: Float = 0.72f,
    val lufsTarget: Float = -14f,
    val scopeDisplayMode: ScopeDisplayMode = ScopeDisplayMode.DUAL_SPLIT,
    val scopeTimebaseMs: Float = 12f,
    val scopeGain: Float = 1.6f,
    val powerSaverMode: Boolean = false,
    val cleanMinimalUi: Boolean = false,
    val glassReflection: Boolean = true,
    val keepScreenOn: Boolean = true,
    val showNumericReadout: Boolean = true,
    val demoMode: Boolean = false
) {
    val activeDialBg: Color
        get() = Color(if (useCustomColors) dialBackgroundColor else themePreset.dialBackgroundColor)

    val activeDialGlow: Color
        get() = if (useCustomColors) {
            Color(dialBackgroundColor).copy(alpha = 1f)
        } else {
            Color(themePreset.dialGlowColor)
        }

    val activePrimary: Color
        get() = Color(if (useCustomColors) primaryColor else themePreset.primaryColor)

    val activeMid: Color
        get() = Color(if (useCustomColors) midColor else themePreset.midColor)

    val activePeak: Color
        get() = Color(if (useCustomColors) peakColor else themePreset.peakColor)

    val activeScale: Color
        get() = Color(if (useCustomColors) scaleColor else themePreset.scaleColor)

    val activeNeedle: Color
        get() = Color(if (useCustomColors) needleColor else themePreset.needleColor)

    val activeChassis: Color
        get() = Color(themePreset.chassisColor)

    val dynamicRangeSpan: Float
        get() = (maxDb - minDb).coerceAtLeast(12f)

    val effectiveShowReadout: Boolean
        get() = showNumericReadout && !cleanMinimalUi

    fun withPreset(preset: ThemePreset): MeterConfig = copy(
        themePreset = preset,
        useCustomColors = false,
        dialBackgroundColor = preset.dialBackgroundColor,
        primaryColor = preset.primaryColor,
        midColor = preset.midColor,
        peakColor = preset.peakColor,
        scaleColor = preset.scaleColor,
        needleColor = preset.needleColor
    )
}

data class MeterFrame(
    val leftNormalized: Float = 0f,
    val rightNormalized: Float = 0f,
    val leftPeakNormalized: Float = 0f,
    val rightPeakNormalized: Float = 0f,
    val leftTrailNormalized: Float = 0f,
    val rightTrailNormalized: Float = 0f,
    val leftDb: Float = -90f,
    val rightDb: Float = -90f,
    val rawAmbientDb: Float = -90f,
    val leftPeakDb: Float = -90f,
    val rightPeakDb: Float = -90f,
    val leftClip: Boolean = false,
    val rightClip: Boolean = false,
    val bands: FloatArray = FloatArray(20),
    val bandPeaks: FloatArray = FloatArray(20),
    val bandTrails: FloatArray = FloatArray(20),
    val bandCenterHz: FloatArray = FloatArray(20),
    val momentaryLufs: Float = -70f,
    val shortTermLufs: Float = -70f,
    val integratedLufs: Float = -70f,
    val loudnessRangeLu: Float = 0f,
    val truePeakDb: Float = -90f,
    val lufsHistory: FloatArray = FloatArray(0),
    val scopeLeft: FloatArray = FloatArray(0),
    val scopeRight: FloatArray = FloatArray(0),
    val isHardwareStereo: Boolean = false,
    val isCapturingMic: Boolean = false,
    val isDemoSignal: Boolean = false,
    val isIdleSleeping: Boolean = false
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MeterFrame) return false
        return leftNormalized == other.leftNormalized &&
            rightNormalized == other.rightNormalized &&
            leftPeakNormalized == other.leftPeakNormalized &&
            rightPeakNormalized == other.rightPeakNormalized &&
            leftTrailNormalized == other.leftTrailNormalized &&
            rightTrailNormalized == other.rightTrailNormalized &&
            leftDb == other.leftDb &&
            rightDb == other.rightDb &&
            rawAmbientDb == other.rawAmbientDb &&
            leftPeakDb == other.leftPeakDb &&
            rightPeakDb == other.rightPeakDb &&
            leftClip == other.leftClip &&
            rightClip == other.rightClip &&
            momentaryLufs == other.momentaryLufs &&
            shortTermLufs == other.shortTermLufs &&
            integratedLufs == other.integratedLufs &&
            loudnessRangeLu == other.loudnessRangeLu &&
            truePeakDb == other.truePeakDb &&
            bands.contentEquals(other.bands) &&
            bandPeaks.contentEquals(other.bandPeaks) &&
            bandTrails.contentEquals(other.bandTrails) &&
            bandCenterHz.contentEquals(other.bandCenterHz) &&
            lufsHistory.contentEquals(other.lufsHistory) &&
            scopeLeft.contentEquals(other.scopeLeft) &&
            scopeRight.contentEquals(other.scopeRight) &&
            isHardwareStereo == other.isHardwareStereo &&
            isCapturingMic == other.isCapturingMic &&
            isDemoSignal == other.isDemoSignal &&
            isIdleSleeping == other.isIdleSleeping
    }

    override fun hashCode(): Int {
        var result = leftNormalized.hashCode()
        result = 31 * result + rightNormalized.hashCode()
        result = 31 * result + momentaryLufs.hashCode()
        result = 31 * result + bands.contentHashCode()
        result = 31 * result + scopeLeft.contentHashCode()
        return result
    }
}
