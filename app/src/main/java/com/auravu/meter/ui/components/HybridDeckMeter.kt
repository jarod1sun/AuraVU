package com.auravu.meter.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.auravu.meter.model.ChannelMode
import com.auravu.meter.model.MeterConfig
import com.auravu.meter.model.MeterFrame

/**
 * Flagship Hi-Fi amplifier front-panel layout combining Dual Analog VU Meters
 * with a live Multi-Band FFT Spectrum Analyzer, adapting cleanly between
 * Portrait and Landscape orientations.
 */
@Composable
fun HybridDeckMeter(
    frame: MeterFrame,
    config: MeterConfig,
    isLandscape: Boolean,
    modifier: Modifier = Modifier
) {
    val isMono = config.channelMode == ChannelMode.MONO

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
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
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(if (isLandscape) 0.58f else 0.52f)
            )
        } else if (isLandscape) {
            // Landscape: twin VU dials side-by-side on top, full-width spectrum strip below
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.58f),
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
            // Portrait: compact twin VU pair on top, spectrum analyzer below
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.36f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnalogVuMeter(
                    channelLabel = "L",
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
                    channelLabel = "R",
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
        }

        SpectrumMeter(
            frame = frame,
            config = config,
            compact = isLandscape,
            modifier = Modifier
                .fillMaxWidth()
                .weight(if (isLandscape) 0.42f else 0.64f)
        )
    }
}
