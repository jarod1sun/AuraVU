package com.auravu.meter.data

import com.auravu.meter.model.ChannelMode
import com.auravu.meter.model.MeterConfig
import com.auravu.meter.model.MeterMode
import com.auravu.meter.model.OrientationMode
import com.auravu.meter.model.ScopeDisplayMode
import com.auravu.meter.model.ThemePreset
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Properties

/**
 * Pure JVM-testable codec and atomic disk store for [MeterConfig].
 * Uses java.util.Properties written to a temp file, fsynced to disk, and
 * atomically renamed so settings survive abrupt Android process kills (SIGKILL).
 */
object MeterConfigCodec {

    fun toProperties(config: MeterConfig): Properties = Properties().apply {
        setProperty("meter_mode", config.meterMode.name)
        setProperty("channel_mode", config.channelMode.name)
        setProperty("orientation_mode", config.orientationMode.name)
        setProperty("theme_preset", config.themePreset.name)
        setProperty("use_custom_colors", config.useCustomColors.toString())
        setProperty("dial_bg_color", config.dialBackgroundColor.toString())
        setProperty("primary_color", config.primaryColor.toString())
        setProperty("mid_color", config.midColor.toString())
        setProperty("peak_color", config.peakColor.toString())
        setProperty("scale_color", config.scaleColor.toString())
        setProperty("needle_color", config.needleColor.toString())
        setProperty("backlight_intensity", config.backlightIntensity.toString())
        setProperty("attack_ms", config.attackMs.toString())
        setProperty("release_ms", config.releaseMs.toString())
        setProperty("peak_hold_ms", config.peakHoldMs.toString())
        setProperty("peak_fall_speed", config.peakFallSpeed.toString())
        setProperty("afterglow", config.afterglow.toString())
        setProperty("min_db", config.minDb.toString())
        setProperty("max_db", config.maxDb.toString())
        setProperty("input_gain_db", config.inputGainDb.toString())
        config.lastCalibratedGainDb?.let { setProperty("last_cal_gain_db", it.toString()) }
        config.lastCalibratedMinDb?.let { setProperty("last_cal_min_db", it.toString()) }
        setProperty("band_count", config.bandCount.toString())
        setProperty("vu_damping", config.vuDamping.toString())
        setProperty("lufs_target", config.lufsTarget.toString())
        setProperty("scope_display_mode", config.scopeDisplayMode.name)
        setProperty("scope_timebase_ms", config.scopeTimebaseMs.toString())
        setProperty("scope_gain", config.scopeGain.toString())
        setProperty("power_saver_mode", config.powerSaverMode.toString())
        setProperty("clean_minimal_ui", config.cleanMinimalUi.toString())
        setProperty("glass_reflection", config.glassReflection.toString())
        setProperty("keep_screen_on", config.keepScreenOn.toString())
        setProperty("show_numeric_readout", config.showNumericReadout.toString())
        setProperty("demo_mode", config.demoMode.toString())
    }

    fun fromProperties(props: Properties, fallback: MeterConfig = MeterConfig()): MeterConfig {
        val presetName = props.getProperty("theme_preset", fallback.themePreset.name)
        val preset = ThemePreset.entries.find { it.name == presetName } ?: fallback.themePreset

        val modeName = props.getProperty("meter_mode", fallback.meterMode.name)
        val meterMode = MeterMode.entries.find { it.name == modeName } ?: fallback.meterMode

        val channelName = props.getProperty("channel_mode", fallback.channelMode.name)
        val channelMode = ChannelMode.entries.find { it.name == channelName } ?: fallback.channelMode

        val orientationName = props.getProperty("orientation_mode", fallback.orientationMode.name)
        val orientationMode =
            OrientationMode.entries.find { it.name == orientationName } ?: fallback.orientationMode

        val scopeModeName = props.getProperty("scope_display_mode", fallback.scopeDisplayMode.name)
        val scopeDisplayMode =
            ScopeDisplayMode.entries.find { it.name == scopeModeName } ?: fallback.scopeDisplayMode

        val bandCount = props.getProperty("band_count")?.toIntOrNull()
            ?.let { if (it in listOf(12, 20, 31)) it else fallback.bandCount }
            ?: fallback.bandCount

        val minDb = (props.getProperty("min_db")?.toFloatOrNull() ?: fallback.minDb)
            .coerceIn(-72f, -24f)
        val maxDb = (props.getProperty("max_db")?.toFloatOrNull() ?: fallback.maxDb)
            .coerceIn(-12f, 0f)
            .coerceAtLeast(minDb + 12f)

        return MeterConfig(
            meterMode = meterMode,
            channelMode = channelMode,
            orientationMode = orientationMode,
            themePreset = preset,
            useCustomColors = props.getProperty("use_custom_colors")?.toBooleanStrictOrNull()
                ?: fallback.useCustomColors,
            dialBackgroundColor = props.getProperty("dial_bg_color")?.toLongOrNull()
                ?: preset.dialBackgroundColor,
            primaryColor = props.getProperty("primary_color")?.toLongOrNull()
                ?: preset.primaryColor,
            midColor = props.getProperty("mid_color")?.toLongOrNull()
                ?: preset.midColor,
            peakColor = props.getProperty("peak_color")?.toLongOrNull()
                ?: preset.peakColor,
            scaleColor = props.getProperty("scale_color")?.toLongOrNull()
                ?: preset.scaleColor,
            needleColor = props.getProperty("needle_color")?.toLongOrNull()
                ?: preset.needleColor,
            backlightIntensity = (props.getProperty("backlight_intensity")?.toFloatOrNull()
                ?: fallback.backlightIntensity).coerceIn(0f, 1f),
            attackMs = (props.getProperty("attack_ms")?.toFloatOrNull() ?: fallback.attackMs)
                .coerceIn(5f, 250f),
            releaseMs = (props.getProperty("release_ms")?.toFloatOrNull() ?: fallback.releaseMs)
                .coerceIn(60f, 1600f),
            peakHoldMs = (props.getProperty("peak_hold_ms")?.toFloatOrNull() ?: fallback.peakHoldMs)
                .coerceIn(0f, 3000f),
            peakFallSpeed = (props.getProperty("peak_fall_speed")?.toFloatOrNull()
                ?: fallback.peakFallSpeed).coerceIn(0.1f, 2.0f),
            afterglow = (props.getProperty("afterglow")?.toFloatOrNull() ?: fallback.afterglow)
                .coerceIn(0f, 1f),
            minDb = minDb,
            maxDb = maxDb,
            inputGainDb = (props.getProperty("input_gain_db")?.toFloatOrNull()
                ?: fallback.inputGainDb).coerceIn(-12f, 30f),
            lastCalibratedGainDb = props.getProperty("last_cal_gain_db")?.toFloatOrNull()
                ?.coerceIn(-12f, 30f),
            lastCalibratedMinDb = props.getProperty("last_cal_min_db")?.toFloatOrNull()
                ?.coerceIn(-72f, -24f),
            bandCount = bandCount,
            vuDamping = (props.getProperty("vu_damping")?.toFloatOrNull() ?: fallback.vuDamping)
                .coerceIn(0.2f, 1f),
            lufsTarget = (props.getProperty("lufs_target")?.toFloatOrNull() ?: fallback.lufsTarget)
                .coerceIn(-24f, -8f),
            scopeDisplayMode = scopeDisplayMode,
            scopeTimebaseMs = (props.getProperty("scope_timebase_ms")?.toFloatOrNull()
                ?: fallback.scopeTimebaseMs).coerceIn(4f, 32f),
            scopeGain = (props.getProperty("scope_gain")?.toFloatOrNull() ?: fallback.scopeGain)
                .coerceIn(0.5f, 5.0f),
            powerSaverMode = props.getProperty("power_saver_mode")?.toBooleanStrictOrNull()
                ?: fallback.powerSaverMode,
            cleanMinimalUi = props.getProperty("clean_minimal_ui")?.toBooleanStrictOrNull()
                ?: fallback.cleanMinimalUi,
            glassReflection = props.getProperty("glass_reflection")?.toBooleanStrictOrNull()
                ?: fallback.glassReflection,
            keepScreenOn = props.getProperty("keep_screen_on")?.toBooleanStrictOrNull()
                ?: fallback.keepScreenOn,
            showNumericReadout = props.getProperty("show_numeric_readout")?.toBooleanStrictOrNull()
                ?: fallback.showNumericReadout,
            demoMode = props.getProperty("demo_mode")?.toBooleanStrictOrNull()
                ?: fallback.demoMode
        )
    }

    fun writeAtomic(file: File, config: MeterConfig) {
        file.parentFile?.mkdirs()
        val tmpFile = File(file.parentFile, "${file.name}.tmp")
        val props = toProperties(config)
        FileOutputStream(tmpFile).use { fos ->
            props.store(fos, "AuraVU persisted settings")
            fos.flush()
            fos.fd.sync()
        }
        if (!tmpFile.renameTo(file)) {
            tmpFile.copyTo(file, overwrite = true)
            tmpFile.delete()
        }
    }

    fun readFile(file: File): MeterConfig? {
        if (!file.exists() || file.length() == 0L) return null
        return try {
            val props = Properties()
            FileInputStream(file).use { fis -> props.load(fis) }
            if (props.isEmpty) null else fromProperties(props)
        } catch (_: Exception) {
            null
        }
    }
}
