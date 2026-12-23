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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.auravu.meter.model.MeterConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Authentic Hi-Fi analog needle VU meter rendered on Jetpack Compose Canvas.
 * Includes brushed bezel, corner screws, backlit dial gradient, dual dB/% scale,
 * red overload track, peak-hold arc marker, afterglow ghost needle, tapered
 * needle with drop shadow, clip LED, glass reflection, and optional numeric dB readout.
 */
@Composable
fun AnalogVuMeter(
    channelLabel: String,
    normalizedLevel: Float,
    peakNormalized: Float,
    trailNormalized: Float,
    currentDb: Float,
    peakDb: Float,
    isClipping: Boolean,
    config: MeterConfig,
    modifier: Modifier = Modifier
) {
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }
    val subPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
    }
    val vuTitlePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w < 40f || h < 40f) return@Canvas

        val outerCorner = min(w, h) * 0.06f
        val bezelThickness = (min(w, h) * 0.042f).coerceIn(6f, 16f)

        // 1. Brushed metallic outer housing bezel
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF2B313C),
                    Color(0xFF141820),
                    Color(0xFF0A0D12),
                    Color(0xFF232933)
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            ),
            cornerRadius = CornerRadius(outerCorner, outerCorner)
        )
        drawRoundRect(
            color = Color(0x38FFFFFF),
            cornerRadius = CornerRadius(outerCorner, outerCorner),
            style = Stroke(width = 1.5f)
        )

        // Corner chassis screws
        val screwOffset = bezelThickness * 0.56f
        val screwRadius = (bezelThickness * 0.24f).coerceIn(2.2f, 4.5f)
        val corners = listOf(
            Offset(screwOffset, screwOffset),
            Offset(w - screwOffset, screwOffset),
            Offset(screwOffset, h - screwOffset),
            Offset(w - screwOffset, h - screwOffset)
        )
        corners.forEach { c ->
            drawCircle(color = Color(0xFF090B0E), radius = screwRadius * 1.25f, center = c)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF5A6270), Color(0xFF1E232B)),
                    center = c - Offset(screwRadius * 0.3f, screwRadius * 0.3f),
                    radius = screwRadius * 1.4f
                ),
                radius = screwRadius,
                center = c
            )
            drawLine(
                color = Color(0xFF0D1015),
                start = c + Offset(-screwRadius * 0.6f, -screwRadius * 0.35f),
                end = c + Offset(screwRadius * 0.6f, screwRadius * 0.35f),
                strokeWidth = 1.1f
            )
        }

        // Inner window rect
        val innerLeft = bezelThickness
        val innerTop = bezelThickness
        val innerW = w - bezelThickness * 2f
        val innerH = h - bezelThickness * 2f
        val innerCorner = (outerCorner - bezelThickness * 0.4f).coerceAtLeast(6f)
        val dialPath = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    rect = Rect(innerLeft, innerTop, innerLeft + innerW, innerTop + innerH),
                    cornerRadius = CornerRadius(innerCorner, innerCorner)
                )
            )
        }

        clipPath(dialPath) {
            val dialBg = config.activeDialBg
            val dialGlow = config.activeDialGlow
            val scaleColor = config.activeScale
            val peakColor = config.activePeak
            val needleColor = config.activeNeedle
            val primaryColor = config.activePrimary
            val glowAlpha = config.backlightIntensity.coerceIn(0f, 1f)

            // 2. Dial face base & radial incandescent/LED backlight
            drawRect(
                color = dialBg,
                topLeft = Offset(innerLeft, innerTop),
                size = Size(innerW, innerH)
            )

            // Dual lamp upper-edge glow + center bloom
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        dialGlow.copy(alpha = 0.55f * glowAlpha),
                        dialGlow.copy(alpha = 0.22f * glowAlpha),
                        Color.Transparent
                    ),
                    center = Offset(innerLeft + innerW * 0.5f, innerTop + innerH * 0.22f),
                    radius = maxOf(innerW, innerH) * 0.78f
                ),
                topLeft = Offset(innerLeft, innerTop),
                size = Size(innerW, innerH)
            )

            // Subtle warm/cool vignette around recessed glass edge
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.28f + (1f - glowAlpha) * 0.26f)
                    ),
                    center = Offset(innerLeft + innerW * 0.5f, innerTop + innerH * 0.52f),
                    radius = maxOf(innerW, innerH) * 0.75f
                ),
                topLeft = Offset(innerLeft, innerTop),
                size = Size(innerW, innerH)
            )

            // 3. Pivot geometry & scale arc
            // Sweep from -46 deg to +46 deg around straight-up (-90 deg in Canvas coordinates)
            val sweepHalfDeg = 46f
            val startAngleDeg = -90f - sweepHalfDeg
            val totalSweepDeg = sweepHalfDeg * 2f

            // Compute pivot anchored cleanly at the metallic cap so needle never detaches at any aspect ratio
            val pivotX = innerLeft + innerW * 0.5f
            val pivotY = innerTop + innerH * 0.95f
            val maxRadiusByWidth = (innerW * 0.39f) / sin(Math.toRadians(sweepHalfDeg.toDouble())).toFloat()
            val maxRadiusByHeight = innerH * 0.71f
            val arcRadius = min(maxRadiusByWidth, maxRadiusByHeight)
            val pivot = Offset(pivotX, pivotY)

            val overloadStartFraction = 0.74f // 0 VU position (~74% of scale)
            val arcStroke = (arcRadius * 0.015f).coerceIn(2f, 4.5f)

            val arcRect = Rect(
                left = pivot.x - arcRadius,
                top = pivot.y - arcRadius,
                right = pivot.x + arcRadius,
                bottom = pivot.y + arcRadius
            )

            // Main lower arc (-minDb to 0 VU)
            drawArc(
                color = scaleColor.copy(alpha = 0.9f),
                startAngle = startAngleDeg,
                sweepAngle = totalSweepDeg * overloadStartFraction,
                useCenter = false,
                topLeft = arcRect.topLeft,
                size = arcRect.size,
                style = Stroke(width = arcStroke, cap = StrokeCap.Butt)
            )

            // Bold Hi-Fi red overload double track (0 VU to +3 VU)
            drawArc(
                color = peakColor,
                startAngle = startAngleDeg + totalSweepDeg * overloadStartFraction,
                sweepAngle = totalSweepDeg * (1f - overloadStartFraction),
                useCenter = false,
                topLeft = arcRect.topLeft,
                size = arcRect.size,
                style = Stroke(width = arcStroke * 2.4f, cap = StrokeCap.Butt)
            )

            // Inner percentage arc (0% - 100%)
            val innerArcRadius = arcRadius * 0.875f
            val innerArcRect = Rect(
                left = pivot.x - innerArcRadius,
                top = pivot.y - innerArcRadius,
                right = pivot.x + innerArcRadius,
                bottom = pivot.y + innerArcRadius
            )
            drawArc(
                color = scaleColor.copy(alpha = 0.42f),
                startAngle = startAngleDeg,
                sweepAngle = totalSweepDeg * overloadStartFraction,
                useCenter = false,
                topLeft = innerArcRect.topLeft,
                size = innerArcRect.size,
                style = Stroke(width = arcStroke * 0.65f)
            )

            // 4. Precision ticks and dB labels along the arc
            val span = config.dynamicRangeSpan
            val majorPoints = listOf(
                0.00f to "${config.minDb.roundToInt()}",
                0.18f to "${(config.minDb + span * 0.25f).roundToInt()}",
                0.35f to "${(config.minDb + span * 0.48f).roundToInt()}",
                0.50f to "-10",
                0.62f to "-5",
                0.74f to "0",
                0.83f to "+1",
                0.91f to "+2",
                1.00f to "+3"
            )

            // Minor ticks
            val minorCount = 36
            for (i in 0..minorCount) {
                val frac = i.toFloat() / minorCount
                val angleRad = Math.toRadians((startAngleDeg + totalSweepDeg * frac).toDouble())
                val isOverload = frac >= overloadStartFraction
                val isMedium = i % 4 == 0
                val innerR = arcRadius - (if (isMedium) arcRadius * 0.055f else arcRadius * 0.032f)
                val outerR = arcRadius + (if (isMedium) arcRadius * 0.03f else arcRadius * 0.015f)
                drawLine(
                    color = if (isOverload) peakColor.copy(alpha = 0.9f) else scaleColor.copy(alpha = 0.65f),
                    start = Offset(
                        pivot.x + cos(angleRad).toFloat() * innerR,
                        pivot.y + sin(angleRad).toFloat() * innerR
                    ),
                    end = Offset(
                        pivot.x + cos(angleRad).toFloat() * outerR,
                        pivot.y + sin(angleRad).toFloat() * outerR
                    ),
                    strokeWidth = if (isMedium) arcStroke * 0.85f else arcStroke * 0.45f,
                    cap = StrokeCap.Round
                )
            }

            // Major ticks and labels
            val labelTextSize = (min(innerW, innerH) * 0.056f).coerceIn(18f, 34f)
            labelPaint.textSize = labelTextSize

            majorPoints.forEach { (frac, text) ->
                val angleDeg = startAngleDeg + totalSweepDeg * frac
                val angleRad = Math.toRadians(angleDeg.toDouble())
                val isOverload = frac >= overloadStartFraction

                val tickStartR = arcRadius - arcRadius * 0.07f
                val tickEndR = arcRadius + arcRadius * 0.055f
                drawLine(
                    color = if (isOverload) peakColor else scaleColor,
                    start = Offset(
                        pivot.x + cos(angleRad).toFloat() * tickStartR,
                        pivot.y + sin(angleRad).toFloat() * tickStartR
                    ),
                    end = Offset(
                        pivot.x + cos(angleRad).toFloat() * tickEndR,
                        pivot.y + sin(angleRad).toFloat() * tickEndR
                    ),
                    strokeWidth = arcStroke * 1.15f,
                    cap = StrokeCap.Round
                )

                val textR = arcRadius + arcRadius * 0.125f
                val tx = pivot.x + cos(angleRad).toFloat() * textR
                val ty = pivot.y + sin(angleRad).toFloat() * textR + labelTextSize * 0.35f

                labelPaint.color = (if (isOverload) peakColor else scaleColor).toArgb()
                drawContext.canvas.nativeCanvas.drawText(text, tx, ty, labelPaint)
            }

            // 5. Center "VU" emblem & Channel badge
            val vuFontSize = (min(innerW, innerH) * 0.145f).coerceIn(28f, 76f)
            vuTitlePaint.textSize = vuFontSize
            vuTitlePaint.color = scaleColor.copy(alpha = 0.82f).toArgb()
            drawContext.canvas.nativeCanvas.drawText(
                "VU",
                pivot.x,
                innerTop + innerH * 0.56f,
                vuTitlePaint
            )

            if (!config.cleanMinimalUi) {
                subPaint.textSize = (min(innerW, innerH) * 0.052f).coerceIn(16f, 28f)
                subPaint.color = scaleColor.copy(alpha = 0.62f).toArgb()
                drawContext.canvas.nativeCanvas.drawText(
                    channelLabel,
                    innerLeft + innerW * 0.13f,
                    innerTop + innerH * 0.14f,
                    subPaint
                )
            }

            // 6. PEAK / CLIP LED indicator in top-right corner
            val ledCenter = Offset(innerLeft + innerW * 0.88f, innerTop + innerH * 0.12f)
            val ledRadius = (min(innerW, innerH) * 0.028f).coerceIn(5f, 11f)
            if (isClipping) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(peakColor.copy(alpha = 0.78f), Color.Transparent),
                        center = ledCenter,
                        radius = ledRadius * 3.8f
                    ),
                    radius = ledRadius * 3.8f,
                    center = ledCenter
                )
            }
            drawCircle(
                color = if (isClipping) peakColor else peakColor.copy(alpha = 0.2f),
                radius = ledRadius,
                center = ledCenter
            )
            drawCircle(
                color = if (isClipping) Color.White.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.12f),
                radius = ledRadius * 0.35f,
                center = ledCenter - Offset(ledRadius * 0.25f, ledRadius * 0.25f)
            )
            if (!config.cleanMinimalUi) {
                subPaint.textSize = (min(innerW, innerH) * 0.036f).coerceIn(13f, 20f)
                subPaint.color = (if (isClipping) peakColor else scaleColor.copy(alpha = 0.45f)).toArgb()
                drawContext.canvas.nativeCanvas.drawText(
                    "PEAK",
                    ledCenter.x,
                    ledCenter.y + ledRadius * 2.5f,
                    subPaint
                )
            }

            // 7. Peak-hold floating arc indicator dot
            if (peakNormalized > 0.02f) {
                val peakAngleRad = Math.toRadians(
                    (startAngleDeg + totalSweepDeg * peakNormalized.coerceIn(0f, 1f)).toDouble()
                )
                val dotPos = Offset(
                    pivot.x + cos(peakAngleRad).toFloat() * (arcRadius - arcStroke * 1.2f),
                    pivot.y + sin(peakAngleRad).toFloat() * (arcRadius - arcStroke * 1.2f)
                )
                val dotColor = if (peakNormalized >= overloadStartFraction) peakColor else primaryColor
                drawCircle(
                    color = dotColor.copy(alpha = 0.42f),
                    radius = arcStroke * 2.4f,
                    center = dotPos
                )
                drawCircle(
                    color = dotColor,
                    radius = arcStroke * 1.15f,
                    center = dotPos
                )
            }

            // 8. Afterglow ghost needle (subtle phosphor persistence during fade-out)
            if (config.afterglow > 0.08f && trailNormalized > normalizedLevel + 0.015f) {
                val trailAngleRad = Math.toRadians(
                    (startAngleDeg + totalSweepDeg * trailNormalized.coerceIn(0f, 1.03f)).toDouble()
                )
                val needleLen = arcRadius * 1.045f
                val trailTip = Offset(
                    pivot.x + cos(trailAngleRad).toFloat() * needleLen,
                    pivot.y + sin(trailAngleRad).toFloat() * needleLen
                )
                drawLine(
                    color = primaryColor.copy(alpha = (0.28f * config.afterglow).coerceIn(0.05f, 0.35f)),
                    start = pivot,
                    end = trailTip,
                    strokeWidth = (arcRadius * 0.018f).coerceIn(2.5f, 6f),
                    cap = StrokeCap.Round
                )
            }

            // 9. Main tapered analog VU needle + soft shadow
            val levelAngleDeg = startAngleDeg + totalSweepDeg * normalizedLevel.coerceIn(0f, 1.04f)
            val levelAngleRad = Math.toRadians(levelAngleDeg.toDouble())
            val needleLen = arcRadius * 1.055f
            val tip = Offset(
                pivot.x + cos(levelAngleRad).toFloat() * needleLen,
                pivot.y + sin(levelAngleRad).toFloat() * needleLen
            )

            // Drop shadow on dial face
            val shadowOffset = Offset(3.5f, 4.5f)
            drawLine(
                color = Color.Black.copy(alpha = 0.34f),
                start = pivot + shadowOffset,
                end = tip + shadowOffset,
                strokeWidth = (arcRadius * 0.019f).coerceIn(3f, 7f),
                cap = StrokeCap.Round
            )

            // Tapered needle polygon
            val perpX = -sin(levelAngleRad).toFloat()
            val perpY = cos(levelAngleRad).toFloat()
            val baseHalfW = (arcRadius * 0.016f).coerceIn(2.6f, 6.2f)
            val tipHalfW = (arcRadius * 0.0045f).coerceIn(1.0f, 2.0f)

            val needlePath = Path().apply {
                moveTo(pivot.x + perpX * baseHalfW, pivot.y + perpY * baseHalfW)
                lineTo(tip.x + perpX * tipHalfW, tip.y + perpY * tipHalfW)
                lineTo(tip.x - perpX * tipHalfW, tip.y - perpY * tipHalfW)
                lineTo(pivot.x - perpX * baseHalfW, pivot.y - perpY * baseHalfW)
                close()
            }

            drawPath(path = needlePath, color = needleColor)

            // Subtle highlight tip on needle when in overload zone
            if (normalizedLevel >= overloadStartFraction) {
                val redStart = Offset(
                    pivot.x + cos(levelAngleRad).toFloat() * (needleLen * 0.72f),
                    pivot.y + sin(levelAngleRad).toFloat() * (needleLen * 0.72f)
                )
                drawLine(
                    color = peakColor,
                    start = redStart,
                    end = tip,
                    strokeWidth = tipHalfW * 2.4f,
                    cap = StrokeCap.Round
                )
            }

            // 10. Bottom pivot cover / metallic housing cap
            val capCenter = Offset(pivot.x, innerTop + innerH * 0.96f)
            val capRadius = (min(innerW, innerH) * 0.145f).coerceIn(18f, 52f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF4A5362), Color(0xFF151921), Color(0xFF0A0C10)),
                    center = capCenter - Offset(capRadius * 0.2f, capRadius * 0.35f),
                    radius = capRadius * 1.15f
                ),
                radius = capRadius,
                center = capCenter
            )
            drawCircle(
                color = Color(0x44FFFFFF),
                radius = capRadius,
                center = capCenter,
                style = Stroke(width = 1.5f)
            )

            // 11. Optional numeric dBFS / Peak readout along bottom corners
            if (config.effectiveShowReadout) {
                val readoutSize = (min(innerW, innerH) * 0.048f).coerceIn(15f, 26f)
                subPaint.textSize = readoutSize
                subPaint.color = scaleColor.copy(alpha = 0.85f).toArgb()
                val dbText = if (currentDb <= -88f) "-∞ dB" else String.format("%+.1f dB", currentDb)
                val pkText = if (peakDb <= -88f) "PK -∞" else String.format("PK %+.1f", peakDb)

                subPaint.textAlign = Paint.Align.LEFT
                drawContext.canvas.nativeCanvas.drawText(
                    dbText,
                    innerLeft + innerW * 0.055f,
                    innerTop + innerH * 0.935f,
                    subPaint
                )
                subPaint.textAlign = Paint.Align.RIGHT
                subPaint.color = (if (isClipping) peakColor else scaleColor.copy(alpha = 0.7f)).toArgb()
                drawContext.canvas.nativeCanvas.drawText(
                    pkText,
                    innerLeft + innerW * 0.945f,
                    innerTop + innerH * 0.935f,
                    subPaint
                )
                subPaint.textAlign = Paint.Align.CENTER
            }

            // 12. Optional glossy curved glass reflection
            if (config.glassReflection) {
                drawGlassSheen(innerLeft, innerTop, innerW, innerH)
            }

            // Inner bezel shadow frame
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.55f),
                topLeft = Offset(innerLeft, innerTop),
                size = Size(innerW, innerH),
                cornerRadius = CornerRadius(innerCorner, innerCorner),
                style = Stroke(width = 4f)
            )
        }
    }
}

internal fun DrawScope.drawGlassSheen(
    left: Float,
    top: Float,
    width: Float,
    height: Float
) {
    val sheenPath = Path().apply {
        moveTo(left, top)
        lineTo(left + width, top)
        lineTo(left + width, top + height * 0.24f)
        quadraticTo(
            left + width * 0.52f,
            top + height * 0.36f,
            left,
            top + height * 0.14f
        )
        close()
    }
    drawPath(
        path = sheenPath,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.14f),
                Color.White.copy(alpha = 0.03f),
                Color.Transparent
            ),
            startY = top,
            endY = top + height * 0.36f
        )
    )
}
