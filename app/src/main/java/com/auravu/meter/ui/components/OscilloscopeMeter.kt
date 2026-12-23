package com.auravu.meter.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.auravu.meter.model.ChannelMode
import com.auravu.meter.model.MeterConfig
import com.auravu.meter.model.MeterFrame
import com.auravu.meter.model.ScopeDisplayMode
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Vintage Hi-Fi CRT Oscilloscope (McIntosh MPI-4 / Tektronix inspired).
 * Supports:
 * - Zero-crossing stabilized Dual-Channel Stereo Waveform Trace
 * - 45-degree Rotated X-Y Stereo Lissajous Phase Scope (Goniometer)
 * - Dual Split View showing Waveform + X-Y Phase Scope simultaneously
 */
@Composable
fun OscilloscopeMeter(
    frame: MeterFrame,
    config: MeterConfig,
    isLandscape: Boolean,
    modifier: Modifier = Modifier
) {
    when (config.scopeDisplayMode) {
        ScopeDisplayMode.WAVEFORM -> {
            WaveformScopePanel(
                frame = frame,
                config = config,
                modifier = modifier.fillMaxSize()
            )
        }
        ScopeDisplayMode.XY_LISSAJOUS -> {
            LissajousScopePanel(
                frame = frame,
                config = config,
                modifier = modifier.fillMaxSize()
            )
        }
        ScopeDisplayMode.DUAL_SPLIT -> {
            if (isLandscape) {
                Row(
                    modifier = modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WaveformScopePanel(
                        frame = frame,
                        config = config,
                        modifier = Modifier
                            .weight(0.58f)
                            .fillMaxHeight()
                    )
                    LissajousScopePanel(
                        frame = frame,
                        config = config,
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                    )
                }
            } else {
                Column(
                    modifier = modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WaveformScopePanel(
                        frame = frame,
                        config = config,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.50f)
                    )
                    LissajousScopePanel(
                        frame = frame,
                        config = config,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.50f)
                    )
                }
            }
        }
    }
}

@Composable
private fun WaveformScopePanel(
    frame: MeterFrame,
    config: MeterConfig,
    modifier: Modifier = Modifier
) {
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w < 40f || h < 40f) return@Canvas

        val corner = min(w, h) * 0.055f
        val bezel = (min(w, h) * 0.032f).coerceIn(5f, 12f)

        // Metallic bezel housing
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF282E38), Color(0xFF10141B), Color(0xFF212731))
            ),
            cornerRadius = CornerRadius(corner, corner)
        )
        drawRoundRect(
            color = Color(0x30FFFFFF),
            cornerRadius = CornerRadius(corner, corner),
            style = Stroke(width = 1.5f)
        )

        val innerRect = Rect(bezel, bezel, w - bezel, h - bezel)
        val innerCorner = (corner - bezel * 0.4f).coerceAtLeast(6f)
        val clip = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    rect = innerRect,
                    cornerRadius = CornerRadius(innerCorner, innerCorner)
                )
            )
        }

        clipPath(clip) {
            val iw = innerRect.width
            val ih = innerRect.height
            val cx = innerRect.left + iw * 0.5f
            val cy = innerRect.top + ih * 0.5f

            // CRT Phosphor Screen Base + Radial Vignette
            drawRect(
                color = config.activeDialBg,
                topLeft = innerRect.topLeft,
                size = innerRect.size
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        config.activeDialGlow.copy(alpha = 0.36f * config.backlightIntensity),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.42f)
                    ),
                    center = Offset(cx, cy),
                    radius = maxOf(iw, ih) * 0.72f
                ),
                topLeft = innerRect.topLeft,
                size = innerRect.size
            )

            // Illuminated CRT Graticule (10 cols x 8 rows + center fine ticks)
            val cols = 10
            val rows = 8
            val gridColor = config.activeScale.copy(alpha = 0.16f)
            val axisColor = config.activeScale.copy(alpha = 0.36f)

            for (c in 1 until cols) {
                val x = innerRect.left + iw * c / cols
                drawLine(
                    color = if (c == cols / 2) axisColor else gridColor,
                    start = Offset(x, innerRect.top),
                    end = Offset(x, innerRect.bottom),
                    strokeWidth = if (c == cols / 2) 1.6f else 1f
                )
            }
            for (r in 1 until rows) {
                val y = innerRect.top + ih * r / rows
                drawLine(
                    color = if (r == rows / 2) axisColor else gridColor,
                    start = Offset(innerRect.left, y),
                    end = Offset(innerRect.right, y),
                    strokeWidth = if (r == rows / 2) 1.6f else 1f
                )
            }

            // Fine center-axis reticle ticks
            val tickLen = (min(iw, ih) * 0.018f).coerceIn(3f, 7f)
            for (i in 1 until cols * 5) {
                val x = innerRect.left + iw * i / (cols * 5)
                drawLine(axisColor, Offset(x, cy - tickLen), Offset(x, cy + tickLen), 1f)
            }
            for (i in 1 until rows * 5) {
                val y = innerRect.top + ih * i / (rows * 5)
                drawLine(axisColor, Offset(cx - tickLen, y), Offset(cx + tickLen, y), 1f)
            }

            // Draw stereo / mono phosphor waveform traces
            val leftSamples = frame.scopeLeft
            val rightSamples = frame.scopeRight
            val isMono = config.channelMode == ChannelMode.MONO

            fun drawTrace(samples: FloatArray, color: Color, yCenter: Float, yScale: Float) {
                if (samples.size < 2) return
                val path = Path()
                val dx = iw / (samples.size - 1)
                for (i in samples.indices) {
                    val x = innerRect.left + i * dx
                    val y = (yCenter - samples[i] * yScale)
                        .coerceIn(innerRect.top + 4f, innerRect.bottom - 4f)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }

                // Multi-pass CRT phosphor bloom glow
                val glowFactor = (0.3f + config.afterglow * 0.55f) * (0.4f + config.backlightIntensity * 0.6f)
                drawPath(
                    path = path,
                    color = color.copy(alpha = (0.20f * glowFactor).coerceIn(0.05f, 0.35f)),
                    style = Stroke(width = 14f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = path,
                    color = color.copy(alpha = (0.45f * glowFactor).coerceIn(0.15f, 0.65f)),
                    style = Stroke(width = 6.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                // Bright CRT hot core
                drawPath(
                    path = path,
                    color = Color.White.copy(alpha = 0.55f),
                    style = Stroke(width = 1.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            if (isMono) {
                drawTrace(leftSamples, config.activePrimary, cy, ih * 0.42f)
            } else {
                // Slight vertical offset when stereo so L and R remain distinctly legible, or overlaid cleanly
                drawTrace(rightSamples, config.activeMid, cy + ih * 0.14f, ih * 0.30f)
                drawTrace(leftSamples, config.activePrimary, cy - ih * 0.14f, ih * 0.30f)
            }

            // Corner HUD telemetry inside CRT glass
            if (!config.cleanMinimalUi) {
                val txtSize = (min(iw, ih) * 0.052f).coerceIn(15f, 24f)
                labelPaint.textSize = txtSize
                labelPaint.textAlign = Paint.Align.LEFT
                labelPaint.color = config.activePrimary.toArgb()
                drawContext.canvas.nativeCanvas.drawText(
                    if (isMono) "CH-M" else "CH-L",
                    innerRect.left + 12f,
                    innerRect.top + txtSize + 8f,
                    labelPaint
                )
                if (!isMono) {
                    labelPaint.color = config.activeMid.toArgb()
                    drawContext.canvas.nativeCanvas.drawText(
                        "CH-R",
                        innerRect.left + 12f,
                        innerRect.bottom - 12f,
                        labelPaint
                    )
                }

                labelPaint.textAlign = Paint.Align.RIGHT
                labelPaint.color = config.activeScale.copy(alpha = 0.72f).toArgb()
                val msPerDiv = config.scopeTimebaseMs / 10f
                drawContext.canvas.nativeCanvas.drawText(
                    String.format("%.1f ms/div  •  %.1fx", msPerDiv, config.scopeGain),
                    innerRect.right - 12f,
                    innerRect.top + txtSize + 8f,
                    labelPaint
                )
            }

            if (config.glassReflection) {
                drawGlassSheen(innerRect.left, innerRect.top, iw, ih)
            }
        }
    }
}

@Composable
private fun LissajousScopePanel(
    frame: MeterFrame,
    config: MeterConfig,
    modifier: Modifier = Modifier
) {
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w < 40f || h < 40f) return@Canvas

        val corner = min(w, h) * 0.055f
        val bezel = (min(w, h) * 0.032f).coerceIn(5f, 12f)

        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF282E38), Color(0xFF10141B), Color(0xFF212731))
            ),
            cornerRadius = CornerRadius(corner, corner)
        )
        drawRoundRect(
            color = Color(0x30FFFFFF),
            cornerRadius = CornerRadius(corner, corner),
            style = Stroke(width = 1.5f)
        )

        val innerRect = Rect(bezel, bezel, w - bezel, h - bezel)
        val innerCorner = (corner - bezel * 0.4f).coerceAtLeast(6f)
        val clip = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    rect = innerRect,
                    cornerRadius = CornerRadius(innerCorner, innerCorner)
                )
            )
        }

        clipPath(clip) {
            val iw = innerRect.width
            val ih = innerRect.height
            val cx = innerRect.left + iw * 0.5f
            val cy = innerRect.top + ih * 0.5f
            val radius = min(iw, ih) * 0.42f

            drawRect(
                color = config.activeDialBg,
                topLeft = innerRect.topLeft,
                size = innerRect.size
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        config.activeDialGlow.copy(alpha = 0.36f * config.backlightIntensity),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.44f)
                    ),
                    center = Offset(cx, cy),
                    radius = radius * 1.6f
                ),
                topLeft = innerRect.topLeft,
                size = innerRect.size
            )

            // Polar CRT Goniometer Reticle (concentric circles + L/R 45° + M/S crosshairs)
            val reticleColor = config.activeScale.copy(alpha = 0.22f)
            val diagOffset = radius * 0.7071f

            drawCircle(reticleColor, radius = radius, center = Offset(cx, cy), style = Stroke(1.6f))
            drawCircle(reticleColor, radius = radius * 0.66f, center = Offset(cx, cy), style = Stroke(1.1f))
            drawCircle(reticleColor, radius = radius * 0.33f, center = Offset(cx, cy), style = Stroke(1.0f))

            // Vertical (Mono M = L+R) and Horizontal (Side S = L-R) axes
            drawLine(reticleColor, Offset(cx, cy - radius), Offset(cx, cy + radius), 1.3f)
            drawLine(reticleColor, Offset(cx - radius, cy), Offset(cx + radius, cy), 1.3f)

            // Diagonal L and R axes
            drawLine(
                config.activePrimary.copy(alpha = 0.30f),
                Offset(cx - diagOffset, cy - diagOffset),
                Offset(cx + diagOffset, cy + diagOffset),
                1.4f
            )
            drawLine(
                config.activeMid.copy(alpha = 0.30f),
                Offset(cx + diagOffset, cy - diagOffset),
                Offset(cx - diagOffset, cy + diagOffset),
                1.4f
            )

            // Axis labels: M, L, R, S
            val txtSize = (min(iw, ih) * 0.055f).coerceIn(14f, 22f)
            labelPaint.textSize = txtSize
            labelPaint.color = config.activeScale.copy(alpha = 0.72f).toArgb()
            drawContext.canvas.nativeCanvas.drawText("+M", cx, cy - radius - 6f, labelPaint)
            drawContext.canvas.nativeCanvas.drawText("X-Y PHASE", cx, innerRect.bottom - 10f, labelPaint)

            labelPaint.color = config.activePrimary.copy(alpha = 0.85f).toArgb()
            drawContext.canvas.nativeCanvas.drawText("L", cx - diagOffset - 10f, cy - diagOffset, labelPaint)

            labelPaint.color = config.activeMid.copy(alpha = 0.85f).toArgb()
            drawContext.canvas.nativeCanvas.drawText("R", cx + diagOffset + 10f, cy - diagOffset, labelPaint)

            // Plot 45°-rotated Stereo Lissajous (Goniometer) phosphor beam
            val left = frame.scopeLeft
            val right = frame.scopeRight
            val n = minOf(left.size, right.size)
            if (n >= 2) {
                val invSqrt2 = (1.0 / sqrt(2.0)).toFloat()
                val path = Path()
                for (i in 0 until n) {
                    val l = left[i]
                    val r = right[i]
                    // Classic broadcast goniometer rotation:
                    // Vertical = (L + R) / sqrt(2) [in-phase mono], Horizontal = (R - L) / sqrt(2) [stereo width]
                    val xNorm = ((r - l) * invSqrt2).coerceIn(-1.1f, 1.1f)
                    val yNorm = ((l + r) * invSqrt2).coerceIn(-1.1f, 1.1f)
                    val px = cx + xNorm * radius * 0.92f
                    val py = cy - yNorm * radius * 0.92f
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }

                val beamColor = config.activePrimary
                val glowFactor = (0.35f + config.afterglow * 0.6f) * (0.4f + config.backlightIntensity * 0.6f)
                drawPath(
                    path = path,
                    color = beamColor.copy(alpha = (0.20f * glowFactor).coerceIn(0.05f, 0.38f)),
                    style = Stroke(width = 12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = path,
                    color = beamColor.copy(alpha = (0.48f * glowFactor).coerceIn(0.18f, 0.7f)),
                    style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = path,
                    color = beamColor,
                    style = Stroke(width = 2.1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = path,
                    color = Color.White.copy(alpha = 0.55f),
                    style = Stroke(width = 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            if (config.glassReflection) {
                drawGlassSheen(innerRect.left, innerRect.top, iw, ih)
            }
        }
    }
}
