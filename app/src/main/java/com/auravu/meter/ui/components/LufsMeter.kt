package com.auravu.meter.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auravu.meter.model.MeterConfig
import com.auravu.meter.model.MeterFrame
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Broadcast / Hi-Fi ITU-R BS.1770 LUFS Loudness Meter Deck.
 * Displays Momentary (M), Short-Term (S), Integrated (I), True Peak (dBTP),
 * Loudness Range (LRA), target reference loudness bar, and real-time loudness history graph.
 */
@Composable
fun LufsMeter(
    frame: MeterFrame,
    config: MeterConfig,
    isLandscape: Boolean,
    modifier: Modifier = Modifier
) {
    val dialBg = config.activeDialBg
    val scale = config.activeScale
    val primary = config.activePrimary
    val mid = config.activeMid
    val peak = config.activePeak

    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(dialBg)
            .border(1.5.dp, Color(0x32FFFFFF), RoundedCornerShape(16.dp))
            .padding(12.dp)
    ) {
        if (isLandscape) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Left column: Numeric LUFS Telemetry Cards
                Column(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LufsHeroCard(
                        title = "INTEGRATED (I)",
                        valueText = formatLufs(frame.integratedLufs),
                        unit = "LUFS",
                        subtitle = "TARGET ${config.lufsTarget.roundToInt()} LUFS",
                        valueColor = if (frame.integratedLufs > config.lufsTarget + 1f) peak else primary,
                        scaleColor = scale,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1.15f)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LufsMetricCard(
                            title = "MOMENTARY (M)",
                            valueText = formatLufs(frame.momentaryLufs),
                            unit = "LUFS",
                            valueColor = if (frame.momentaryLufs > config.lufsTarget + 2f) peak else primary,
                            scaleColor = scale,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        LufsMetricCard(
                            title = "SHORT-TERM (S)",
                            valueText = formatLufs(frame.shortTermLufs),
                            unit = "LUFS",
                            valueColor = mid,
                            scaleColor = scale,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.85f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LufsMetricCard(
                            title = "TRUE PEAK",
                            valueText = formatDbTp(frame.truePeakDb),
                            unit = "dBTP",
                            valueColor = if (frame.truePeakDb >= -1.0f) peak else scale,
                            scaleColor = scale,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        LufsMetricCard(
                            title = "RANGE (LRA)",
                            valueText = String.format("%.1f", frame.loudnessRangeLu),
                            unit = "LU",
                            valueColor = scale,
                            scaleColor = scale,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }

                // Right column: Live LUFS Loudness Bar + Scrolling History Graph
                Column(
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LufsTargetBar(
                        momentaryLufs = frame.momentaryLufs,
                        shortTermLufs = frame.shortTermLufs,
                        targetLufs = config.lufsTarget,
                        config = config,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    )
                    LufsHistoryChart(
                        history = frame.lufsHistory,
                        targetLufs = config.lufsTarget,
                        config = config,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        } else {
            // Portrait: Top Telemetry Cards + Target Bar + Tall History Graph
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LufsHeroCard(
                    title = "INTEGRATED LOUDNESS (ITU-R BS.1770)",
                    valueText = formatLufs(frame.integratedLufs),
                    unit = "LUFS",
                    subtitle = "TARGET ${config.lufsTarget.roundToInt()} LUFS  •  LRA ${String.format("%.1f", frame.loudnessRangeLu)} LU",
                    valueColor = if (frame.integratedLufs > config.lufsTarget + 1f) peak else primary,
                    scaleColor = scale,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.24f)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.18f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LufsMetricCard(
                        title = "MOMENTARY",
                        valueText = formatLufs(frame.momentaryLufs),
                        unit = "LUFS",
                        valueColor = if (frame.momentaryLufs > config.lufsTarget + 2f) peak else primary,
                        scaleColor = scale,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    LufsMetricCard(
                        title = "SHORT-TERM",
                        valueText = formatLufs(frame.shortTermLufs),
                        unit = "LUFS",
                        valueColor = mid,
                        scaleColor = scale,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    LufsMetricCard(
                        title = "TRUE PEAK",
                        valueText = formatDbTp(frame.truePeakDb),
                        unit = "dBTP",
                        valueColor = if (frame.truePeakDb >= -1.0f) peak else scale,
                        scaleColor = scale,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }

                LufsTargetBar(
                    momentaryLufs = frame.momentaryLufs,
                    shortTermLufs = frame.shortTermLufs,
                    targetLufs = config.lufsTarget,
                    config = config,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                )

                LufsHistoryChart(
                    history = frame.lufsHistory,
                    targetLufs = config.lufsTarget,
                    config = config,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.58f)
                )
            }
        }
    }
}

@Composable
private fun LufsHeroCard(
    title: String,
    valueText: String,
    unit: String,
    subtitle: String,
    valueColor: Color,
    scaleColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x28000000))
            .border(1.dp, scaleColor.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            color = scaleColor.copy(alpha = 0.65f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp
        )
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = valueText,
                color = valueColor,
                fontSize = 36.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = unit,
                color = scaleColor.copy(alpha = 0.7f),
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        Text(
            text = subtitle,
            color = scaleColor.copy(alpha = 0.55f),
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun LufsMetricCard(
    title: String,
    valueText: String,
    unit: String,
    valueColor: Color,
    scaleColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x24000000))
            .border(1.dp, scaleColor.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            color = scaleColor.copy(alpha = 0.62f),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = valueText,
                color = valueColor,
                fontSize = 21.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = unit,
                color = scaleColor.copy(alpha = 0.62f),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        }
    }
}

@Composable
private fun LufsTargetBar(
    momentaryLufs: Float,
    shortTermLufs: Float,
    targetLufs: Float,
    config: MeterConfig,
    modifier: Modifier = Modifier
) {
    val axisPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
    }

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x28000000))
            .border(1.dp, config.activeScale.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
    ) {
        val w = size.width
        val h = size.height
        val padX = 16f
        val barTop = h * 0.18f
        val barH = h * 0.38f
        val barW = (w - padX * 2f).coerceAtLeast(40f)

        val minLufs = -54f
        val maxLufs = 0f
        fun toFrac(lufs: Float) = ((lufs - minLufs) / (maxLufs - minLufs)).coerceIn(0f, 1f)

        val mFrac = toFrac(momentaryLufs)
        val sFrac = toFrac(shortTermLufs)
        val tFrac = toFrac(targetLufs)

        val segments = 40
        val gap = (barW / segments) * 0.22f
        val segW = (barW - gap * (segments - 1)) / segments

        for (i in 0 until segments) {
            val frac = (i + 1).toFloat() / segments
            val x = padX + i * (segW + gap)
            val col = when {
                frac >= tFrac + 0.04f -> config.activePeak
                frac >= tFrac - 0.12f -> config.activeMid
                else -> config.activePrimary
            }
            val lit = frac <= mFrac + 0.005f
            drawRoundRect(
                color = if (lit) col else col.copy(alpha = 0.12f),
                topLeft = Offset(x, barTop),
                size = Size(segW, barH),
                cornerRadius = CornerRadius(3f, 3f)
            )
        }

        // Target LUFS vertical tick marker
        val tx = padX + barW * tFrac
        drawLine(
            color = config.activePeak,
            start = Offset(tx, barTop - 5f),
            end = Offset(tx, barTop + barH + 5f),
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )

        // Short-Term diamond marker
        val sx = padX + barW * sFrac
        val cy = barTop + barH * 0.5f
        val d = 6f
        val diamond = Path().apply {
            moveTo(sx, cy - d)
            lineTo(sx + d, cy)
            lineTo(sx, cy + d)
            lineTo(sx - d, cy)
            close()
        }
        drawPath(path = diamond, color = Color.White)

        // Scale ticks
        axisPaint.textSize = (h * 0.22f).coerceIn(13f, 20f)
        listOf(-48, -36, -23, -14, -6, 0).forEach { mark ->
            val mx = padX + barW * toFrac(mark.toFloat())
            val isTarget = kotlin.math.abs(mark - targetLufs) < 1.5f
            axisPaint.color = (if (isTarget) config.activePeak else config.activeScale.copy(alpha = 0.62f)).toArgb()
            drawContext.canvas.nativeCanvas.drawText("$mark", mx, h * 0.88f, axisPaint)
        }
    }
}

@Composable
private fun LufsHistoryChart(
    history: FloatArray,
    targetLufs: Float,
    config: MeterConfig,
    modifier: Modifier = Modifier
) {
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
    }

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x32000000))
            .border(1.dp, config.activeScale.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
    ) {
        val w = size.width
        val h = size.height
        if (w < 60f || h < 50f) return@Canvas

        val leftAxisW = 54f
        val padRight = 14f
        val padY = 16f
        val plotLeft = leftAxisW
        val plotW = (w - plotLeft - padRight).coerceAtLeast(30f)
        val plotTop = padY
        val plotH = (h - padY * 2f).coerceAtLeast(30f)

        val minLufs = -54f
        val maxLufs = 0f
        fun yFor(lufs: Float): Float {
            val f = ((lufs - minLufs) / (maxLufs - minLufs)).coerceIn(0f, 1f)
            return plotTop + plotH * (1f - f)
        }

        // Backlight subtle glow
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    config.activeDialGlow.copy(alpha = 0.24f * config.backlightIntensity),
                    Color.Transparent
                ),
                center = Offset(w * 0.5f, h * 0.4f),
                radius = maxOf(w, h) * 0.7f
            )
        )

        // Horizontal LUFS grid
        labelPaint.textSize = (min(w, h) * 0.055f).coerceIn(13f, 20f)
        listOf(-48f, -36f, -23f, -14f, -6f, 0f).forEach { lvl ->
            val y = yFor(lvl)
            drawLine(
                color = config.activeScale.copy(alpha = 0.14f),
                start = Offset(plotLeft, y),
                end = Offset(plotLeft + plotW, y),
                strokeWidth = 1.2f
            )
            labelPaint.color = config.activeScale.copy(alpha = 0.6f).toArgb()
            drawContext.canvas.nativeCanvas.drawText(
                "${lvl.roundToInt()}",
                plotLeft - 8f,
                y + labelPaint.textSize * 0.35f,
                labelPaint
            )
        }

        // Dashed Target LUFS line
        val targetY = yFor(targetLufs)
        drawLine(
            color = config.activePeak.copy(alpha = 0.85f),
            start = Offset(plotLeft, targetY),
            end = Offset(plotLeft + plotW, targetY),
            strokeWidth = 2.2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
        )

        // Scrolling LUFS history curve + fill
        if (history.size >= 2) {
            val linePath = Path()
            val fillPath = Path()
            val stepX = plotW / (history.size - 1)

            for (i in history.indices) {
                val x = plotLeft + i * stepX
                val y = yFor(history[i])
                if (i == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, plotTop + plotH)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(plotLeft + plotW, plotTop + plotH)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        config.activePrimary.copy(alpha = 0.34f),
                        config.activePrimary.copy(alpha = 0.02f)
                    ),
                    startY = plotTop,
                    endY = plotTop + plotH
                )
            )
            drawPath(
                path = linePath,
                color = config.activePrimary.copy(alpha = 0.35f * config.backlightIntensity),
                style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = linePath,
                color = config.activePrimary,
                style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        if (config.glassReflection) {
            drawGlassSheen(0f, 0f, w, h)
        }
    }
}

private fun formatLufs(lufs: Float): String =
    if (lufs <= -69.5f) "-∞" else String.format("%+.1f", lufs)

private fun formatDbTp(db: Float): String =
    if (db <= -88f) "-∞" else String.format("%+.1f", db)
