package com.auravu.meter.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.auravu.meter.model.MeterConfig
import com.auravu.meter.model.MeterFrame
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Multi-band real-time FFT spectrum / RTA analyzer (12 / 20 / 31 logarithmic bands)
 * with Hi-Fi segmented LEDs, afterglow fade-out trails, floating peak-hold caps,
 * dB grid lines, frequency axis labels, and subtle bottom glass reflection.
 */
@Composable
fun SpectrumMeter(
    frame: MeterFrame,
    config: MeterConfig,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val axisPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w < 40f || h < 40f) return@Canvas

        val corner = min(w, h) * (if (compact) 0.07f else 0.045f)
        val padH = (w * 0.032f).coerceIn(10f, 24f)
        val padTop = (h * 0.06f).coerceIn(8f, 20f)
        val axisH = (h * (if (compact) 0.16f else 0.10f)).coerceIn(22f, 38f)
        val leftRulerW = if (compact) 0f else (w * 0.065f).coerceIn(36f, 58f)

        // Recessed backlit instrument housing
        drawRoundRect(
            color = config.activeDialBg,
            cornerRadius = CornerRadius(corner, corner)
        )
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    config.activeDialGlow.copy(alpha = 0.34f * config.backlightIntensity),
                    Color.Transparent
                ),
                center = Offset(w * 0.5f, h * 0.35f),
                radius = maxOf(w, h) * 0.72f
            ),
            cornerRadius = CornerRadius(corner, corner)
        )
        drawRoundRect(
            color = Color(0x30FFFFFF),
            cornerRadius = CornerRadius(corner, corner),
            style = Stroke(width = 2f)
        )

        val plotLeft = padH + leftRulerW
        val plotRight = w - padH
        val plotTop = padTop
        val plotBottom = h - axisH
        val plotW = (plotRight - plotLeft).coerceAtLeast(40f)
        val plotH = (plotBottom - plotTop).coerceAtLeast(40f)

        val scaleColor = config.activeScale
        val primary = config.activePrimary
        val mid = config.activeMid
        val peak = config.activePeak

        // Horizontal dB reference grid
        val gridSteps = if (compact) 3 else 4
        axisPaint.textSize = (min(w, h) * (if (compact) 0.065f else 0.032f)).coerceIn(13f, 21f)

        for (g in 0..gridSteps) {
            val frac = g.toFloat() / gridSteps
            val y = plotBottom - plotH * frac
            drawLine(
                color = scaleColor.copy(alpha = if (g == 0) 0.28f else 0.12f),
                start = Offset(plotLeft, y),
                end = Offset(plotRight, y),
                strokeWidth = 1.2f
            )
            if (!compact && leftRulerW > 0f) {
                val dbVal = (config.minDb + config.dynamicRangeSpan * frac).roundToInt()
                axisPaint.color = scaleColor.copy(alpha = 0.55f).toArgb()
                axisPaint.textAlign = Paint.Align.RIGHT
                drawContext.canvas.nativeCanvas.drawText(
                    "$dbVal",
                    plotLeft - 8f,
                    y + axisPaint.textSize * 0.34f,
                    axisPaint
                )
            }
        }
        axisPaint.textAlign = Paint.Align.CENTER

        val bands = frame.bands
        val bandPeaks = frame.bandPeaks
        val bandTrails = frame.bandTrails
        val bandCenters = frame.bandCenterHz
        val bandCount = bands.size.coerceAtLeast(1)

        val bandGap = (plotW / bandCount * 0.22f).coerceIn(2f, 8f)
        val barW = ((plotW - bandGap * (bandCount - 1)) / bandCount).coerceAtLeast(3f)

        val segments = if (compact) 16 else 26
        val segGap = (plotH / segments * 0.22f).coerceIn(1.5f, 4f)
        val segH = ((plotH - segGap * (segments - 1)) / segments).coerceAtLeast(2f)

        fun segColor(frac: Float): Color = when {
            frac >= 0.85f -> peak
            frac >= 0.64f -> mid
            else -> primary
        }

        val labelStride = when {
            bandCount >= 28 -> 4
            bandCount >= 18 -> 3
            else -> 2
        }

        for (b in 0 until bandCount) {
            val x = plotLeft + b * (barW + bandGap)
            val level = bands[b].coerceIn(0f, 1f)
            val peakVal = bandPeaks.getOrElse(b) { level }.coerceIn(0f, 1f)
            val trailVal = bandTrails.getOrElse(b) { level }.coerceIn(0f, 1f)

            val peakSegIndex = if (peakVal > 0.02f) {
                ((peakVal * segments).toInt() - 1).coerceIn(0, segments - 1)
            } else {
                -1
            }

            for (s in 0 until segments) {
                val frac = (s + 1).toFloat() / segments
                val y = plotBottom - (s + 1) * segH - s * segGap
                val col = segColor(frac)
                val isLit = frac <= level + 0.01f
                val isPeak = s == peakSegIndex
                val isTrail = !isLit && config.afterglow > 0.05f && frac <= trailVal

                // Recessed unlit cell
                drawRoundRect(
                    color = col.copy(alpha = 0.08f),
                    topLeft = Offset(x, y),
                    size = Size(barW, segH),
                    cornerRadius = CornerRadius(2.5f, 2.5f)
                )

                if (isLit || isPeak) {
                    if (config.backlightIntensity > 0.1f) {
                        drawRoundRect(
                            color = col.copy(alpha = 0.24f * config.backlightIntensity),
                            topLeft = Offset(x - 1.5f, y - 1.5f),
                            size = Size(barW + 3f, segH + 3f),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                    drawRoundRect(
                        color = if (isPeak) col else col.copy(alpha = 0.95f),
                        topLeft = Offset(x, y),
                        size = Size(barW, segH),
                        cornerRadius = CornerRadius(2.5f, 2.5f)
                    )
                } else if (isTrail) {
                    val alpha = (0.48f * config.afterglow).coerceIn(0.08f, 0.55f)
                    drawRoundRect(
                        color = col.copy(alpha = alpha),
                        topLeft = Offset(x, y),
                        size = Size(barW, segH),
                        cornerRadius = CornerRadius(2.5f, 2.5f)
                    )
                }
            }

            // Frequency axis label
            if (b % labelStride == 0 || b == bandCount - 1) {
                val hz = bandCenters.getOrElse(b) { 0f }
                if (hz > 0f) {
                    axisPaint.color = scaleColor.copy(alpha = 0.72f).toArgb()
                    drawContext.canvas.nativeCanvas.drawText(
                        formatHz(hz),
                        x + barW * 0.5f,
                        plotBottom + axisH * 0.70f,
                        axisPaint
                    )
                }
            }
        }

        if (config.glassReflection) {
            drawGlassSheen(0f, 0f, w, h)
        }
    }
}

private fun formatHz(hz: Float): String {
    return when {
        hz >= 10000f -> "${(hz / 1000f).roundToInt()}k"
        hz >= 1000f -> {
            val k = hz / 1000f
            if (kotlin.math.abs(k - k.roundToInt()) < 0.15f) {
                "${k.roundToInt()}k"
            } else {
                String.format("%.1fk", k)
            }
        }
        else -> "${hz.roundToInt()}"
    }
}
