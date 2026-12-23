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
import com.auravu.meter.model.ChannelMode
import com.auravu.meter.model.MeterConfig
import com.auravu.meter.model.MeterFrame
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Studio / Hi-Fi segmented LED bargraph meter supporting stereo (L/R) or mono,
 * with glowing segments, afterglow trails, floating peak-hold caps, dB ruler,
 * and automatic horizontal (landscape) / vertical (portrait) orientation adaptation.
 */
@Composable
fun StereoLedMeter(
    frame: MeterFrame,
    config: MeterConfig,
    isLandscape: Boolean,
    modifier: Modifier = Modifier
) {
    val textPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w < 40f || h < 40f) return@Canvas

        val corner = min(w, h) * 0.045f
        val pad = (min(w, h) * 0.04f).coerceIn(10f, 24f)

        // Recessed studio meter chassis
        drawRoundRect(
            color = config.activeDialBg,
            cornerRadius = CornerRadius(corner, corner)
        )
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    config.activeDialGlow.copy(alpha = 0.28f * config.backlightIntensity),
                    Color.Transparent
                ),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = maxOf(w, h) * 0.72f
            ),
            cornerRadius = CornerRadius(corner, corner)
        )
        drawRoundRect(
            color = Color(0x30FFFFFF),
            cornerRadius = CornerRadius(corner, corner),
            style = Stroke(width = 2f)
        )

        val isMono = config.channelMode == ChannelMode.MONO
        val segmentCount = 36
        val primary = config.activePrimary
        val mid = config.activeMid
        val peak = config.activePeak
        val scaleColor = config.activeScale

        fun segmentColor(frac: Float): Color = when {
            frac >= 0.85f -> peak
            frac >= 0.65f -> mid
            else -> primary
        }

        val scaleMarks = listOf(0f, 0.25f, 0.5f, 0.72f, 0.86f, 1f)

        if (isLandscape) {
            // Horizontal wide Hi-Fi rack LED bars (L on top, dB ruler center, R on bottom)
            val labelColW = (w * 0.085f).coerceIn(48f, 92f)
            val readoutColW = if (config.effectiveShowReadout) (w * 0.135f).coerceIn(84f, 150f) else pad
            val barLeft = pad + labelColW
            val barWidth = (w - barLeft - readoutColW - pad).coerceAtLeast(60f)
            val rulerH = (h * 0.14f).coerceIn(24f, 44f)
            val usableH = h - pad * 2f - rulerH
            val barH = if (isMono) (usableH * 0.44f).coerceAtMost(90f) else (usableH * 0.42f).coerceAtMost(84f)

            val topBarY = if (isMono) (h - barH) * 0.5f - rulerH * 0.3f else pad + usableH * 0.04f
            val rulerY = if (isMono) topBarY + barH + rulerH * 0.65f else topBarY + barH + rulerH * 0.6f
            val bottomBarY = rulerY + rulerH * 0.42f

            fun drawHorizontalBar(
                y: Float,
                label: String,
                level: Float,
                peakVal: Float,
                trailVal: Float,
                db: Float,
                clip: Boolean
            ) {
                val gap = (barWidth / segmentCount) * 0.22f
                val segW = (barWidth - gap * (segmentCount - 1)) / segmentCount

                // Channel badge
                textPaint.textSize = (barH * 0.42f).coerceIn(22f, 40f)
                textPaint.color = scaleColor.toArgb()
                drawContext.canvas.nativeCanvas.drawText(
                    label,
                    pad + labelColW * 0.42f,
                    y + barH * 0.64f,
                    textPaint
                )

                for (i in 0 until segmentCount) {
                    val frac = (i + 1).toFloat() / segmentCount
                    val x = barLeft + i * (segW + gap)
                    val col = segmentColor(frac)
                    val isLit = frac <= level + 0.005f
                    val isPeak = peakVal > 0.02f && i == ((peakVal * segmentCount).toInt() - 1).coerceIn(0, segmentCount - 1)
                    val isTrail = !isLit && config.afterglow > 0.05f && frac <= trailVal

                    // Unlit housing
                    drawRoundRect(
                        color = col.copy(alpha = 0.12f),
                        topLeft = Offset(x, y),
                        size = Size(segW, barH),
                        cornerRadius = CornerRadius(4f, 4f)
                    )

                    if (isLit || isPeak) {
                        val alpha = if (isPeak) 1f else 0.96f
                        // Glow halo
                        drawRoundRect(
                            color = col.copy(alpha = 0.28f * config.backlightIntensity),
                            topLeft = Offset(x - 2f, y - 3f),
                            size = Size(segW + 4f, barH + 6f),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                        drawRoundRect(
                            color = col.copy(alpha = alpha),
                            topLeft = Offset(x, y),
                            size = Size(segW, barH),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    } else if (isTrail) {
                        val trailFrac = ((trailVal - frac) / (trailVal - level).coerceAtLeast(0.05f))
                            .coerceIn(0.12f, 0.7f)
                        drawRoundRect(
                            color = col.copy(alpha = trailFrac * 0.55f * config.afterglow),
                            topLeft = Offset(x, y),
                            size = Size(segW, barH),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                }

                // Numeric dB readout + clip LED
                if (config.effectiveShowReadout) {
                    val rx = barLeft + barWidth + readoutColW * 0.55f
                    textPaint.textSize = (barH * 0.30f).coerceIn(18f, 30f)
                    textPaint.color = (if (clip) peak else scaleColor).toArgb()
                    val dbText = if (db <= -88f) "-∞ dB" else String.format("%+.1f", db)
                    drawContext.canvas.nativeCanvas.drawText(dbText, rx, y + barH * 0.62f, textPaint)
                }
            }

            drawHorizontalBar(
                y = topBarY,
                label = if (isMono) "M" else "L",
                level = frame.leftNormalized,
                peakVal = frame.leftPeakNormalized,
                trailVal = frame.leftTrailNormalized,
                db = frame.leftDb,
                clip = frame.leftClip
            )

            if (!isMono) {
                drawHorizontalBar(
                    y = bottomBarY,
                    label = "R",
                    level = frame.rightNormalized,
                    peakVal = frame.rightPeakNormalized,
                    trailVal = frame.rightTrailNormalized,
                    db = frame.rightDb,
                    clip = frame.rightClip
                )
            }

            // Center dB ruler
            textPaint.textSize = (rulerH * 0.45f).coerceIn(15f, 24f)
            scaleMarks.forEach { frac ->
                val dbVal = (config.minDb + config.dynamicRangeSpan * frac).roundToInt()
                val x = barLeft + barWidth * frac
                textPaint.color = (if (frac >= 0.85f) peak else scaleColor.copy(alpha = 0.72f)).toArgb()
                val txt = if (dbVal == 0) "0dB" else "$dbVal"
                drawContext.canvas.nativeCanvas.drawText(txt, x, rulerY, textPaint)
            }
        } else {
            // Portrait vertical studio twin-column LED meters with center dB scale
            val topHeaderH = (h * 0.085f).coerceIn(36f, 64f)
            val bottomFooterH = if (config.effectiveShowReadout) (h * 0.095f).coerceIn(44f, 76f) else pad
            val barTop = pad + topHeaderH
            val barHeight = (h - barTop - bottomFooterH - pad).coerceAtLeast(100f)

            val centerScaleW = (w * 0.16f).coerceIn(52f, 92f)
            val colW = if (isMono) {
                (w * 0.34f).coerceIn(64f, 150f)
            } else {
                ((w - pad * 2f - centerScaleW) * 0.42f).coerceIn(48f, 130f)
            }

            val leftColX = if (isMono) (w - colW) * 0.5f - centerScaleW * 0.32f else w * 0.5f - centerScaleW * 0.5f - colW
            val rightColX = w * 0.5f + centerScaleW * 0.5f
            val scaleCenterX = if (isMono) leftColX + colW + centerScaleW * 0.55f else w * 0.5f

            fun drawVerticalBar(
                x: Float,
                label: String,
                level: Float,
                peakVal: Float,
                trailVal: Float,
                db: Float,
                clip: Boolean
            ) {
                val gap = (barHeight / segmentCount) * 0.24f
                val segH = (barHeight - gap * (segmentCount - 1)) / segmentCount

                // Top channel badge + clip dot
                textPaint.textSize = (topHeaderH * 0.48f).coerceIn(20f, 34f)
                textPaint.color = (if (clip) peak else scaleColor).toArgb()
                drawContext.canvas.nativeCanvas.drawText(
                    label,
                    x + colW * 0.5f,
                    pad + topHeaderH * 0.62f,
                    textPaint
                )

                for (i in 0 until segmentCount) {
                    val frac = (i + 1).toFloat() / segmentCount
                    val y = barTop + barHeight - (i + 1) * segH - i * gap
                    val col = segmentColor(frac)
                    val isLit = frac <= level + 0.005f
                    val isPeak = peakVal > 0.02f && i == ((peakVal * segmentCount).toInt() - 1).coerceIn(0, segmentCount - 1)
                    val isTrail = !isLit && config.afterglow > 0.05f && frac <= trailVal

                    drawRoundRect(
                        color = col.copy(alpha = 0.12f),
                        topLeft = Offset(x, y),
                        size = Size(colW, segH),
                        cornerRadius = CornerRadius(4f, 4f)
                    )

                    if (isLit || isPeak) {
                        drawRoundRect(
                            color = col.copy(alpha = 0.28f * config.backlightIntensity),
                            topLeft = Offset(x - 3f, y - 2f),
                            size = Size(colW + 6f, segH + 4f),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                        drawRoundRect(
                            color = col,
                            topLeft = Offset(x, y),
                            size = Size(colW, segH),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    } else if (isTrail) {
                        val trailFrac = ((trailVal - frac) / (trailVal - level).coerceAtLeast(0.05f))
                            .coerceIn(0.12f, 0.7f)
                        drawRoundRect(
                            color = col.copy(alpha = trailFrac * 0.55f * config.afterglow),
                            topLeft = Offset(x, y),
                            size = Size(colW, segH),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                }

                if (config.effectiveShowReadout) {
                    textPaint.textSize = (bottomFooterH * 0.36f).coerceIn(18f, 28f)
                    textPaint.color = (if (clip) peak else scaleColor).toArgb()
                    val dbText = if (db <= -88f) "-∞ dB" else String.format("%+.1f dB", db)
                    drawContext.canvas.nativeCanvas.drawText(
                        dbText,
                        x + colW * 0.5f,
                        barTop + barHeight + bottomFooterH * 0.68f,
                        textPaint
                    )
                }
            }

            drawVerticalBar(
                x = leftColX,
                label = if (isMono) "MONO" else "LEFT",
                level = frame.leftNormalized,
                peakVal = frame.leftPeakNormalized,
                trailVal = frame.leftTrailNormalized,
                db = frame.leftDb,
                clip = frame.leftClip
            )

            if (!isMono) {
                drawVerticalBar(
                    x = rightColX,
                    label = "RIGHT",
                    level = frame.rightNormalized,
                    peakVal = frame.rightPeakNormalized,
                    trailVal = frame.rightTrailNormalized,
                    db = frame.rightDb,
                    clip = frame.rightClip
                )
            }

            // Vertical dB ruler in center
            textPaint.textSize = (centerScaleW * 0.28f).coerceIn(16f, 24f)
            scaleMarks.forEach { frac ->
                val dbVal = (config.minDb + config.dynamicRangeSpan * frac).roundToInt()
                val y = barTop + barHeight * (1f - frac) + 6f
                textPaint.color = (if (frac >= 0.85f) peak else scaleColor.copy(alpha = 0.72f)).toArgb()
                drawContext.canvas.nativeCanvas.drawText("$dbVal", scaleCenterX, y, textPaint)
            }
        }

        if (config.glassReflection) {
            drawGlassSheen(0f, 0f, w, h)
        }
    }
}
