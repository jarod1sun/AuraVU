package com.auravu.meter.data

import com.auravu.meter.model.ChannelMode
import com.auravu.meter.model.MeterConfig
import com.auravu.meter.model.MeterMode
import com.auravu.meter.model.OrientationMode
import com.auravu.meter.model.ScopeDisplayMode
import com.auravu.meter.model.ThemePreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MeterConfigCodecTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `atomic write and read preserves every MeterConfig field accurately`() {
        val file = tempFolder.newFile("auravu_config.properties")
        val custom = MeterConfig(
            meterMode = MeterMode.OSCILLOSCOPE,
            channelMode = ChannelMode.DUAL_SPREAD,
            orientationMode = OrientationMode.LANDSCAPE,
            themePreset = ThemePreset.VFD_PHOSPHOR,
            useCustomColors = true,
            dialBackgroundColor = 0xFF221116,
            primaryColor = 0xFFFFB74D,
            midColor = 0xFF9C6BFF,
            peakColor = 0xFFFF6D00,
            scaleColor = 0xFFFFD782,
            needleColor = 0xFFFFB74D,
            backlightIntensity = 0.35f,
            attackMs = 75f,
            releaseMs = 920f,
            peakHoldMs = 2400f,
            peakFallSpeed = 1.35f,
            afterglow = 0.82f,
            minDb = -66f,
            maxDb = -6f,
            inputGainDb = 18f,
            lastCalibratedGainDb = 14f,
            lastCalibratedMinDb = -58f,
            bandCount = 31,
            vuDamping = 0.45f,
            lufsTarget = -23f,
            scopeDisplayMode = ScopeDisplayMode.XY_LISSAJOUS,
            scopeTimebaseMs = 24f,
            scopeGain = 3.2f,
            powerSaverMode = true,
            cleanMinimalUi = true,
            glassReflection = false,
            keepScreenOn = false,
            showNumericReadout = false,
            demoMode = true
        )

        MeterConfigCodec.writeAtomic(file, custom)
        val loaded = MeterConfigCodec.readFile(file)

        assertNotNull("Loaded config should not be null", loaded)
        assertEquals(custom, loaded)
    }

    @Test
    fun `missing or empty config file returns null cleanly`() {
        val missing = tempFolder.root.resolve("does_not_exist.properties")
        assertNull(MeterConfigCodec.readFile(missing))

        val empty = tempFolder.newFile("empty.properties")
        assertNull(MeterConfigCodec.readFile(empty))
    }
}
