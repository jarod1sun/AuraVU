package com.auravu.meter.data

import android.content.Context
import android.content.SharedPreferences
import com.auravu.meter.model.ChannelMode
import com.auravu.meter.model.MeterConfig
import com.auravu.meter.model.MeterMode
import com.auravu.meter.model.OrientationMode
import com.auravu.meter.model.ScopeDisplayMode
import com.auravu.meter.model.ThemePreset
import java.io.File

/**
 * Dual-layer synchronous settings repository:
 * 1. Primary: atomic fsync-ed Properties file under app filesDir (`auravu_config.properties`)
 * 2. Mirror: synchronous `SharedPreferences.commit()` backup
 */
class SettingsRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("auravu_meter_settings", Context.MODE_PRIVATE)
    private val configFile = File(appContext.filesDir, "auravu_config.properties")
    private val lock = Any()

    fun load(): MeterConfig = synchronized(lock) {
        MeterConfigCodec.readFile(configFile)?.let { return it }

        if (prefs.all.isNotEmpty()) {
            val migrated = loadFromPrefs()
            try {
                MeterConfigCodec.writeAtomic(configFile, migrated)
            } catch (_: Exception) {
            }
            return migrated
        }

        return MeterConfig()
    }

    fun saveSync(config: MeterConfig) = synchronized(lock) {
        try {
            MeterConfigCodec.writeAtomic(configFile, config)
        } catch (_: Exception) {
        }
        try {
            writeToPrefs(config).commit()
        } catch (_: Exception) {
        }
    }

    private fun loadFromPrefs(): MeterConfig {
        val default = MeterConfig()
        val presetName = prefs.getString("theme_preset", default.themePreset.name)
        val preset = ThemePreset.entries.find { it.name == presetName } ?: default.themePreset

        val modeName = prefs.getString("meter_mode", default.meterMode.name)
        val meterMode = MeterMode.entries.find { it.name == modeName } ?: default.meterMode

        val channelName = prefs.getString("channel_mode", default.channelMode.name)
        val channelMode = ChannelMode.entries.find { it.name == channelName } ?: default.channelMode

        val orientationName = prefs.getString("orientation_mode", default.orientationMode.name)
        val orientationMode =
            OrientationMode.entries.find { it.name == orientationName } ?: default.orientationMode

        val scopeModeName = prefs.getString("scope_display_mode", default.scopeDisplayMode.name)
        val scopeDisplayMode =
            ScopeDisplayMode.entries.find { it.name == scopeModeName } ?: default.scopeDisplayMode

        val bandCount = prefs.getInt("band_count", default.bandCount)
            .let { if (it in listOf(12, 20, 31)) it else default.bandCount }

        val minDb = prefs.getFloat("min_db", default.minDb).coerceIn(-72f, -24f)
        val maxDb = prefs.getFloat("max_db", default.maxDb).coerceIn(-12f, 0f)
            .coerceAtLeast(minDb + 12f)

        val calGain = if (prefs.contains("last_cal_gain_db")) {
            prefs.getFloat("last_cal_gain_db", 0f).coerceIn(-12f, 30f)
        } else null
        val calMin = if (prefs.contains("last_cal_min_db")) {
            prefs.getFloat("last_cal_min_db", -54f).coerceIn(-72f, -24f)
        } else null

        return MeterConfig(
            meterMode = meterMode,
            channelMode = channelMode,
            orientationMode = orientationMode,
            themePreset = preset,
            useCustomColors = prefs.getBoolean("use_custom_colors", default.useCustomColors),
            dialBackgroundColor = prefs.getLong("dial_bg_color", preset.dialBackgroundColor),
            primaryColor = prefs.getLong("primary_color", preset.primaryColor),
            midColor = prefs.getLong("mid_color", preset.midColor),
            peakColor = prefs.getLong("peak_color", preset.peakColor),
            scaleColor = prefs.getLong("scale_color", preset.scaleColor),
            needleColor = prefs.getLong("needle_color", preset.needleColor),
            backlightIntensity = prefs.getFloat("backlight_intensity", default.backlightIntensity)
                .coerceIn(0f, 1f),
            attackMs = prefs.getFloat("attack_ms", default.attackMs).coerceIn(5f, 250f),
            releaseMs = prefs.getFloat("release_ms", default.releaseMs).coerceIn(60f, 1600f),
            peakHoldMs = prefs.getFloat("peak_hold_ms", default.peakHoldMs).coerceIn(0f, 3000f),
            peakFallSpeed = prefs.getFloat("peak_fall_speed", default.peakFallSpeed)
                .coerceIn(0.1f, 2.0f),
            afterglow = prefs.getFloat("afterglow", default.afterglow).coerceIn(0f, 1f),
            minDb = minDb,
            maxDb = maxDb,
            inputGainDb = prefs.getFloat("input_gain_db", default.inputGainDb).coerceIn(-12f, 30f),
            lastCalibratedGainDb = calGain,
            lastCalibratedMinDb = calMin,
            bandCount = bandCount,
            vuDamping = prefs.getFloat("vu_damping", default.vuDamping).coerceIn(0.2f, 1f),
            lufsTarget = prefs.getFloat("lufs_target", default.lufsTarget).coerceIn(-24f, -8f),
            scopeDisplayMode = scopeDisplayMode,
            scopeTimebaseMs = prefs.getFloat("scope_timebase_ms", default.scopeTimebaseMs)
                .coerceIn(4f, 32f),
            scopeGain = prefs.getFloat("scope_gain", default.scopeGain).coerceIn(0.5f, 5.0f),
            powerSaverMode = prefs.getBoolean("power_saver_mode", default.powerSaverMode),
            cleanMinimalUi = prefs.getBoolean("clean_minimal_ui", default.cleanMinimalUi),
            glassReflection = prefs.getBoolean("glass_reflection", default.glassReflection),
            keepScreenOn = prefs.getBoolean("keep_screen_on", default.keepScreenOn),
            showNumericReadout = prefs.getBoolean("show_numeric_readout", default.showNumericReadout),
            demoMode = prefs.getBoolean("demo_mode", default.demoMode)
        )
    }

    private fun writeToPrefs(config: MeterConfig): SharedPreferences.Editor = prefs.edit()
        .putString("meter_mode", config.meterMode.name)
        .putString("channel_mode", config.channelMode.name)
        .putString("orientation_mode", config.orientationMode.name)
        .putString("theme_preset", config.themePreset.name)
        .putBoolean("use_custom_colors", config.useCustomColors)
        .putLong("dial_bg_color", config.dialBackgroundColor)
        .putLong("primary_color", config.primaryColor)
        .putLong("mid_color", config.midColor)
        .putLong("peak_color", config.peakColor)
        .putLong("scale_color", config.scaleColor)
        .putLong("needle_color", config.needleColor)
        .putFloat("backlight_intensity", config.backlightIntensity)
        .putFloat("attack_ms", config.attackMs)
        .putFloat("release_ms", config.releaseMs)
        .putFloat("peak_hold_ms", config.peakHoldMs)
        .putFloat("peak_fall_speed", config.peakFallSpeed)
        .putFloat("afterglow", config.afterglow)
        .putFloat("min_db", config.minDb)
        .putFloat("max_db", config.maxDb)
        .putFloat("input_gain_db", config.inputGainDb)
        .apply {
            if (config.lastCalibratedGainDb != null) {
                putFloat("last_cal_gain_db", config.lastCalibratedGainDb)
            } else {
                remove("last_cal_gain_db")
            }
            if (config.lastCalibratedMinDb != null) {
                putFloat("last_cal_min_db", config.lastCalibratedMinDb)
            } else {
                remove("last_cal_min_db")
            }
        }
        .putInt("band_count", config.bandCount)
        .putFloat("vu_damping", config.vuDamping)
        .putFloat("lufs_target", config.lufsTarget)
        .putString("scope_display_mode", config.scopeDisplayMode.name)
        .putFloat("scope_timebase_ms", config.scopeTimebaseMs)
        .putFloat("scope_gain", config.scopeGain)
        .putBoolean("power_saver_mode", config.powerSaverMode)
        .putBoolean("clean_minimal_ui", config.cleanMinimalUi)
        .putBoolean("glass_reflection", config.glassReflection)
        .putBoolean("keep_screen_on", config.keepScreenOn)
        .putBoolean("show_numeric_readout", config.showNumericReadout)
        .putBoolean("demo_mode", config.demoMode)
}
