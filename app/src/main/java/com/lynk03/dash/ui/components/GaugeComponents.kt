package com.lynk03.dash.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lynk03.dash.data.TpmsReadings
import com.lynk03.dash.ui.theme.DashPalette
import kotlin.math.cos
import kotlin.math.sin

/**
 * Classic motorsport analog circular dial (Porsche white-dial / red-needle & black-needle heritage).
 * Renders outer metallic bezel, ceramic face, major/minor ticks, bold numerals, redline arc,
 * tapered shadow needle, brushed center boss cap, and crisp digital readout below center.
 */
@Composable
fun ClassicAnalogDial(
    value: Float,
    maxValue: Float,
    redlineStart: Float?,
    majorStep: Float,
    minorSubdivisions: Int,
    labelDivisor: Float = 1f,
    title: String,
    unit: String,
    digitalText: String,
    palette: DashPalette,
    needleColor: Color = palette.needleColor,
    modifier: Modifier = Modifier,
) {
    val animated by animateFloatAsState(
        targetValue = value.coerceIn(0f, maxValue),
        animationSpec = tween(durationMillis = 120),
        label = "classic_dial_$title",
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val diameter = minOf(size.width, size.height)
            val radius = diameter / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val startAngle = 135f
            val sweepTotal = 270f

            // Outer brushed metallic bezel ring
            drawCircle(
                brush = Brush.linearGradient(
                    colors = if (palette.isLight) {
                        listOf(Color(0xFFD5DCE6), Color(0xFF94A3B8), Color(0xFFE2E8F0))
                    } else {
                        listOf(Color(0xFF334155), Color(0xFF1E293B), Color(0xFF475569))
                    },
                    start = Offset(center.x - radius, center.y - radius),
                    end = Offset(center.x + radius, center.y + radius),
                ),
                radius = radius,
                center = center,
            )

            // Ceramic dial face
            val faceRadius = radius * 0.935f
            drawCircle(color = palette.dialFace, radius = faceRadius, center = center)
            // Subtle inner recessed ring
            drawCircle(
                color = palette.border.copy(alpha = 0.7f),
                radius = faceRadius * 0.97f,
                center = center,
                style = Stroke(width = 2f),
            )

            // Redline zone band
            if (redlineStart != null && redlineStart < maxValue) {
                val redFrac = (redlineStart / maxValue).coerceIn(0f, 1f)
                val arcInset = radius * 0.145f
                val arcDiameter = (radius - arcInset) * 2f
                drawArc(
                    color = palette.danger,
                    startAngle = startAngle + sweepTotal * redFrac,
                    sweepAngle = sweepTotal * (1f - redFrac),
                    useCenter = false,
                    topLeft = Offset(center.x - arcDiameter / 2f, center.y - arcDiameter / 2f),
                    size = Size(arcDiameter, arcDiameter),
                    style = Stroke(width = radius * 0.055f, cap = StrokeCap.Butt),
                )
            }

            // Minor and major tick marks + numerals
            val majorCount = (maxValue / majorStep).toInt().coerceAtLeast(1)
            val totalMinor = majorCount * minorSubdivisions
            val tickOuter = faceRadius * 0.91f
            val majorInner = faceRadius * 0.77f
            val minorInner = faceRadius * 0.84f
            val labelRadius = faceRadius * 0.63f

            val textPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = android.graphics.Paint.Align.CENTER
                textSize = (faceRadius * 0.145f).coerceAtLeast(18f)
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            }

            for (i in 0..totalMinor) {
                val frac = i.toFloat() / totalMinor
                val v = frac * maxValue
                val angleDeg = startAngle + sweepTotal * frac
                val rad = Math.toRadians(angleDeg.toDouble())
                val isMajor = i % minorSubdivisions == 0
                val inRed = redlineStart != null && v >= redlineStart
                val tickColor = when {
                    inRed -> palette.danger
                    isMajor -> palette.textPrimary
                    else -> palette.textMuted.copy(alpha = 0.75f)
                }
                val rIn = if (isMajor) majorInner else minorInner
                drawLine(
                    color = tickColor,
                    start = Offset(
                        center.x + (rIn * cos(rad)).toFloat(),
                        center.y + (rIn * sin(rad)).toFloat(),
                    ),
                    end = Offset(
                        center.x + (tickOuter * cos(rad)).toFloat(),
                        center.y + (tickOuter * sin(rad)).toFloat(),
                    ),
                    strokeWidth = if (isMajor) radius * 0.024f else radius * 0.011f,
                    cap = StrokeCap.Butt,
                )

                if (isMajor) {
                    val labelNum = (v / labelDivisor).toInt()
                    val lx = center.x + (labelRadius * cos(rad)).toFloat()
                    val ly = center.y + (labelRadius * sin(rad)).toFloat() + textPaint.textSize * 0.35f
                    textPaint.color = if (inRed) {
                        palette.danger.toArgb()
                    } else {
                        palette.textPrimary.toArgb()
                    }
                    drawContext.canvas.nativeCanvas.drawText("$labelNum", lx, ly, textPaint)
                }
            }

            // Title & unit printed inside dial (classic cluster placement)
            val subPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = android.graphics.Paint.Align.CENTER
                textSize = (faceRadius * 0.088f).coerceAtLeast(12f)
                color = palette.textMuted.toArgb()
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            }
            drawContext.canvas.nativeCanvas.drawText(title, center.x, center.y - faceRadius * 0.25f, subPaint)
            drawContext.canvas.nativeCanvas.drawText(unit, center.x, center.y + faceRadius * 0.34f, subPaint)

            // Digital readout at 6 o'clock inside the dial
            val valPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = android.graphics.Paint.Align.CENTER
                textSize = (faceRadius * 0.19f).coerceAtLeast(22f)
                color = palette.textPrimary.toArgb()
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
            }
            drawContext.canvas.nativeCanvas.drawText(digitalText, center.x, center.y + faceRadius * 0.56f, valPaint)

            // Tapered analog needle with subtle drop shadow
            val needleAngle = startAngle + sweepTotal * (animated / maxValue).coerceIn(0f, 1f)
            val nRad = Math.toRadians(needleAngle.toDouble())
            val perpRad = nRad + Math.PI / 2.0
            val tipLen = faceRadius * 0.80f
            val tailLen = faceRadius * 0.19f
            val halfBase = radius * 0.028f
            val halfTip = radius * 0.007f

            fun needlePath(ox: Float, oy: Float): Path = Path().apply {
                val tipX = center.x + ox + (tipLen * cos(nRad)).toFloat()
                val tipY = center.y + oy + (tipLen * sin(nRad)).toFloat()
                val tailX = center.x + ox - (tailLen * cos(nRad)).toFloat()
                val tailY = center.y + oy - (tailLen * sin(nRad)).toFloat()
                val px = cos(perpRad).toFloat()
                val py = sin(perpRad).toFloat()
                moveTo(tailX + px * halfBase, tailY + py * halfBase)
                lineTo(tipX + px * halfTip, tipY + py * halfTip)
                lineTo(tipX - px * halfTip, tipY - py * halfTip)
                lineTo(tailX - px * halfBase, tailY - py * halfBase)
                close()
            }

            // Shadow
            drawPath(
                path = needlePath(ox = 3f, oy = 5f),
                color = Color.Black.copy(alpha = if (palette.isLight) 0.22f else 0.45f),
            )
            // Main needle
            drawPath(path = needlePath(ox = 0f, oy = 0f), color = needleColor)

            // Metallic center hub cap
            drawCircle(color = if (palette.isLight) Color(0xFF1E293B) else Color(0xFF0F172A), radius = radius * 0.088f, center = center)
            drawCircle(color = needleColor.copy(alpha = 0.85f), radius = radius * 0.042f, center = center)
        }
    }
}

/**
 * Lexus LFA moving-ring tachometer homage: machined metallic outer bezel, concentric RPM halo
 * that shifts bright crimson at high revs, giant digital speed, and crisp gear badge.
 */
@Composable
fun LfaMovingRingGauge(
    rpm: Int,
    maxRpmScale: Int = 8000,
    redlineRpm: Int = 6500,
    speedKmh: Float,
    gear: String,
    speedAlertKmh: Int,
    palette: DashPalette,
    modifier: Modifier = Modifier,
    primaryValue: Float = rpm.toFloat(),
    primaryMax: Float = maxRpmScale.toFloat(),
    primaryAlertStart: Float = redlineRpm.toFloat(),
    footerLabel: String = "KM/H  •  $rpm RPM",
) {
    val animatedPrimary by animateFloatAsState(
        targetValue = primaryValue.coerceIn(0f, primaryMax),
        animationSpec = tween(durationMillis = 90),
        label = "lfa_primary",
    )
    val highAlert = primaryValue >= primaryAlertStart * 0.88f
    val ringColor = when {
        primaryValue >= primaryAlertStart -> palette.danger
        highAlert -> palette.warning
        else -> Color(0xFFE5E7EB)
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            val d = minOf(size.width, size.height)
            val r = d / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val startAngle = 125f
            val sweepTotal = 290f

            // Machined outer titanium ring
            drawCircle(
                brush = Brush.sweepGradient(
                    listOf(Color(0xFF2B3240), Color(0xFF8B95A5), Color(0xFF1E2430), Color(0xFF6B7280), Color(0xFF2B3240)),
                    center = center,
                ),
                radius = r,
                center = center,
                style = Stroke(width = r * 0.075f),
            )
            // Deep dial backing
            drawCircle(color = palette.dialFace, radius = r * 0.92f, center = center)

            // Segmented track
            val trackRadius = r * 0.78f
            val trackSize = Size(trackRadius * 2f, trackRadius * 2f)
            val trackTopLeft = Offset(center.x - trackRadius, center.y - trackRadius)
            drawArc(
                color = palette.surfaceElevated,
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = trackTopLeft,
                size = trackSize,
                style = Stroke(width = r * 0.11f, cap = StrokeCap.Butt),
            )

            // Active luminous band
            val frac = (animatedPrimary / primaryMax.coerceAtLeast(1f)).coerceIn(0f, 1f)
            if (frac > 0.005f) {
                drawArc(
                    color = ringColor,
                    startAngle = startAngle,
                    sweepAngle = sweepTotal * frac,
                    useCenter = false,
                    topLeft = trackTopLeft,
                    size = trackSize,
                    style = Stroke(width = r * 0.11f, cap = StrokeCap.Butt),
                )
            }

            // Sharp crimson redline / alert tail band
            val redFrac = (primaryAlertStart / primaryMax.coerceAtLeast(1f)).coerceIn(0f, 1f)
            drawArc(
                color = palette.danger.copy(alpha = 0.75f),
                startAngle = startAngle + sweepTotal * redFrac,
                sweepAngle = sweepTotal * (1f - redFrac),
                useCenter = false,
                topLeft = Offset(center.x - r * 0.875f, center.y - r * 0.875f),
                size = Size(r * 1.75f, r * 1.75f),
                style = Stroke(width = r * 0.025f, cap = StrokeCap.Butt),
            )

            // Inner metallic ring frame
            drawCircle(
                color = if (highAlert) palette.danger else Color(0xFF9CA3AF),
                radius = r * 0.62f,
                center = center,
                style = Stroke(width = r * 0.022f),
            )
            // Fine needle tip indicator on the outer ring
            val rad = Math.toRadians((startAngle + sweepTotal * frac).toDouble())
            drawLine(
                color = palette.needleColor,
                start = Offset(center.x + (r * 0.66f * cos(rad)).toFloat(), center.y + (r * 0.66f * sin(rad)).toFloat()),
                end = Offset(center.x + (r * 0.89f * cos(rad)).toFloat(), center.y + (r * 0.89f * sin(rad)).toFloat()),
                strokeWidth = r * 0.032f,
                cap = StrokeCap.Butt,
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = gear,
                color = if (highAlert) palette.danger else palette.secondaryAccent,
                fontSize = 30.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 3.sp,
            )
            Text(
                text = "${speedKmh.toInt()}",
                color = if (speedKmh >= speedAlertKmh) palette.danger else palette.textPrimary,
                fontSize = 96.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                lineHeight = 96.sp,
            )
            Text(
                text = footerLabel,
                color = palette.textMuted,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.5.sp,
            )
        }
    }
}

/**
 * Calibrated analog dial where numerals sit at 0.74 R (clear of both outer ticks and needle tip
 * at 0.64 R), preventing zero/needle overlap and mid-arc crowding observed on 260 km/h dials.
 */
@Composable
fun PrecisionAnalogDial(
    value: Float,
    maxValue: Float,
    redlineStart: Float,
    majorStep: Float,
    minorSubdivisions: Int,
    labelDivisor: Float,
    title: String,
    unit: String,
    digitalText: String,
    palette: DashPalette,
    modifier: Modifier = Modifier,
) {
    val clamped = value.coerceIn(0f, maxValue)
    val animatedVal by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 120),
        label = "precision_dial",
    )
    val textColorArgb = android.graphics.Color.argb(
        (palette.textPrimary.alpha * 255).toInt(),
        (palette.textPrimary.red * 255).toInt(),
        (palette.textPrimary.green * 255).toInt(),
        (palette.textPrimary.blue * 255).toInt(),
    )
    val dangerColorArgb = android.graphics.Color.argb(
        (palette.danger.alpha * 255).toInt(),
        (palette.danger.red * 255).toInt(),
        (palette.danger.green * 255).toInt(),
        (palette.danger.blue * 255).toInt(),
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val d = minOf(size.width, size.height)
            val faceRadius = d / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val startAngle = 135f
            val sweepTotal = 270f

            drawCircle(
                color = palette.border.copy(alpha = 0.75f),
                radius = faceRadius * 0.99f,
                center = center,
                style = Stroke(width = faceRadius * 0.025f),
            )
            drawCircle(color = palette.dialFace, radius = faceRadius * 0.96f, center = center)

            val redFrac = (redlineStart / maxValue.coerceAtLeast(1f)).coerceIn(0f, 1f)
            if (redFrac < 1f) {
                drawArc(
                    color = palette.danger.copy(alpha = 0.30f),
                    startAngle = startAngle + sweepTotal * redFrac,
                    sweepAngle = sweepTotal * (1f - redFrac),
                    useCenter = false,
                    topLeft = Offset(center.x - faceRadius * 0.91f, center.y - faceRadius * 0.91f),
                    size = Size(faceRadius * 1.82f, faceRadius * 1.82f),
                    style = Stroke(width = faceRadius * 0.055f, cap = StrokeCap.Butt),
                )
            }

            val majorCount = (maxValue / majorStep).toInt().coerceAtLeast(1)
            val totalSteps = majorCount * minorSubdivisions.coerceAtLeast(1)
            val labelPaint = Paint().apply {
                isAntiAlias = true
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textSize = (faceRadius * 0.105f).coerceIn(13f, 34f)
            }
            for (i in 0..totalSteps) {
                val frac = i.toFloat() / totalSteps
                val tickVal = frac * maxValue
                val isMajor = i % minorSubdivisions.coerceAtLeast(1) == 0
                val deg = startAngle + sweepTotal * frac
                val rad = Math.toRadians(deg.toDouble())
                val outerR = faceRadius * 0.95f
                val innerR = faceRadius * if (isMajor) 0.855f else 0.90f
                val tickColor = if (tickVal >= redlineStart) palette.danger else palette.textMuted
                drawLine(
                    color = tickColor,
                    start = Offset(center.x + (innerR * cos(rad)).toFloat(), center.y + (innerR * sin(rad)).toFloat()),
                    end = Offset(center.x + (outerR * cos(rad)).toFloat(), center.y + (outerR * sin(rad)).toFloat()),
                    strokeWidth = if (isMajor) 3.5f else 1.8f,
                    cap = StrokeCap.Round,
                )
                if (isMajor) {
                    val labelR = faceRadius * 0.74f
                    val lx = center.x + (labelR * cos(rad)).toFloat()
                    val ly = center.y + (labelR * sin(rad)).toFloat() - (labelPaint.descent() + labelPaint.ascent()) / 2f
                    labelPaint.color = if (tickVal >= redlineStart) dangerColorArgb else textColorArgb
                    val textVal = (tickVal / labelDivisor).toInt()
                    drawContext.canvas.nativeCanvas.drawText("$textVal", lx, ly, labelPaint)
                }
            }

            // Needle stops at 0.64 R (never overlaps numerals at 0.74 R), plus outer active tick ray
            val needleFrac = (animatedVal / maxValue.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val needleRad = Math.toRadians((startAngle + sweepTotal * needleFrac).toDouble())
            drawLine(
                color = palette.needleColor,
                start = Offset(center.x + (faceRadius * 0.86f * cos(needleRad)).toFloat(), center.y + (faceRadius * 0.86f * sin(needleRad)).toFloat()),
                end = Offset(center.x + (faceRadius * 0.96f * cos(needleRad)).toFloat(), center.y + (faceRadius * 0.96f * sin(needleRad)).toFloat()),
                strokeWidth = 6f,
                cap = StrokeCap.Round,
            )

            val tipLen = faceRadius * 0.64f
            val tailLen = faceRadius * 0.16f
            val perpRad = needleRad + Math.PI / 2.0
            val halfBase = faceRadius * 0.028f
            val tip = Offset(center.x + (tipLen * cos(needleRad)).toFloat(), center.y + (tipLen * sin(needleRad)).toFloat())
            val tail = Offset(center.x - (tailLen * cos(needleRad)).toFloat(), center.y - (tailLen * sin(needleRad)).toFloat())
            val left = Offset(center.x + (halfBase * cos(perpRad)).toFloat(), center.y + (halfBase * sin(perpRad)).toFloat())
            val right = Offset(center.x - (halfBase * cos(perpRad)).toFloat(), center.y - (halfBase * sin(perpRad)).toFloat())
            val needlePath = Path().apply {
                moveTo(tail.x, tail.y)
                lineTo(left.x, left.y)
                lineTo(tip.x, tip.y)
                lineTo(right.x, right.y)
                close()
            }
            drawPath(path = needlePath, color = palette.needleColor)
            drawCircle(color = palette.border, radius = faceRadius * 0.075f, center = center)
            drawCircle(color = palette.surfaceElevated, radius = faceRadius * 0.052f, center = center)
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 26.dp)
                .background(palette.surfaceElevated.copy(alpha = 0.92f), RoundedCornerShape(12.dp))
                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                .padding(horizontal = 18.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = digitalText,
                color = if (clamped >= redlineStart) palette.danger else palette.textPrimary,
                fontSize = 36.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                lineHeight = 38.sp,
            )
            Text(
                text = "$title • $unit",
                color = palette.textMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/** Slim top speed-intensity bar shown in GNSS mode instead of blank 0-RPM LED pills. */
@Composable
fun SpeedBandBar(
    speedKmh: Float,
    speedAlertKmh: Int,
    palette: DashPalette,
    modifier: Modifier = Modifier,
) {
    val fraction = (speedKmh / speedAlertKmh.coerceAtLeast(60).toFloat()).coerceIn(0f, 1f)
    val barColor = when {
        speedKmh >= speedAlertKmh -> palette.danger
        fraction >= 0.78f -> palette.warning
        else -> palette.primaryAccent
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .background(palette.surfaceElevated, RoundedCornerShape(3.dp)),
    ) {
        if (fraction > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(6.dp)
                    .background(barColor, RoundedCornerShape(3.dp)),
            )
        }
    }
}

/** Optional BMW M tricolor accent stripe for `BMW_M_SPORT` theme. */
@Composable
fun AccentStripeBar(colors: List<Color>, modifier: Modifier = Modifier) {
    if (colors.isEmpty()) return
    Row(modifier = modifier.height(5.dp).fillMaxWidth()) {
        colors.forEach { c ->
            Box(modifier = Modifier.weight(1f).height(5.dp).background(c))
        }
    }
}

@Composable
fun ShiftLightBar(
    rpm: Int,
    shiftRpm: Int,
    redlineRpm: Int,
    palette: DashPalette,
    modifier: Modifier = Modifier,
) {
    val startRpm = (shiftRpm - 2000).coerceAtLeast(1500)
    val fraction = ((rpm - startRpm).toFloat() / (redlineRpm - startRpm).coerceAtLeast(500)).coerceIn(0f, 1f)
    val ledCount = 12
    val lit = (fraction * ledCount).toInt()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until ledCount) {
            val active = i < lit
            val color = when {
                !active -> palette.surfaceElevated
                i < 4 -> Color(0xFF22C55E)
                i < 8 -> palette.warning
                else -> palette.danger
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(if (rpm >= shiftRpm && active) 12.dp else 8.dp)
                    .background(color, RoundedCornerShape(4.dp)),
            )
        }
    }
}

@Composable
fun TachometerArc(
    rpm: Int,
    maxRpmScale: Int = 8000,
    redlineRpm: Int = 6500,
    speedKmh: Float,
    gear: String,
    palette: DashPalette,
    speedAlertKmh: Int,
    modifier: Modifier = Modifier,
    primaryValue: Float = rpm.toFloat(),
    primaryMax: Float = maxRpmScale.toFloat(),
    primaryAlertStart: Float = redlineRpm.toFloat(),
    footerLabel: String = "KM/H  •  $rpm RPM",
) {
    val animatedPrimary by animateFloatAsState(
        targetValue = primaryValue.coerceIn(0f, primaryMax),
        animationSpec = tween(durationMillis = 120),
        label = "arc_primary",
    )
    val speedColor = if (speedKmh >= speedAlertKmh) palette.danger else palette.textPrimary

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            val diameter = minOf(size.width, size.height)
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            val stroke = diameter * 0.085f
            val startAngle = 140f
            val sweepTotal = 260f

            // Track background
            drawArc(
                color = palette.surfaceElevated,
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )

            // Redline / alert zone
            val redFraction = (primaryAlertStart / primaryMax.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val redStart = startAngle + sweepTotal * redFraction
            val redSweep = sweepTotal * (1f - redFraction)
            drawArc(
                color = palette.danger.copy(alpha = 0.35f),
                startAngle = redStart,
                sweepAngle = redSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )

            // Active sweep
            val progress = (animatedPrimary / primaryMax.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val activeSweep = sweepTotal * progress
            if (activeSweep > 0.5f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to palette.secondaryAccent,
                        0.65f to palette.primaryAccent,
                        1.0f to palette.danger,
                    ),
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }

            // Major tick marks
            val center = Offset(size.width / 2f, size.height / 2f)
            val rOuter = diameter / 2f - stroke * 0.72f
            val rInner = rOuter - stroke * 0.55f
            for (step in 0..8) {
                val deg = startAngle + sweepTotal * (step / 8f)
                val rad = Math.toRadians(deg.toDouble())
                val tickColor = if (step / 8f >= redFraction) palette.danger else palette.textMuted
                drawLine(
                    color = tickColor,
                    start = Offset(
                        center.x + (rInner * cos(rad)).toFloat(),
                        center.y + (rInner * sin(rad)).toFloat(),
                    ),
                    end = Offset(
                        center.x + (rOuter * cos(rad)).toFloat(),
                        center.y + (rOuter * sin(rad)).toFloat(),
                    ),
                    strokeWidth = 4f,
                    cap = StrokeCap.Round,
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = gear,
                color = palette.primaryAccent,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp,
            )
            Text(
                text = "${speedKmh.toInt()}",
                color = speedColor,
                fontSize = 94.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                lineHeight = 96.sp,
            )
            Text(
                text = footerLabel,
                color = palette.textMuted,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
            )
        }
    }
}

@Composable
fun SpeedHistoryCard(
    speedKmh: Float,
    maxSpeedKmh: Float,
    avgSpeedKmh: Float,
    history: List<Float>,
    palette: DashPalette,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(palette.surface, RoundedCornerShape(16.dp))
            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("实时速度曲线 (GNSS)", color = palette.textMuted, fontSize = 14.sp)
            Text(
                text = "峰值 ${maxSpeedKmh.toInt()} • 均速 ${avgSpeedKmh.toInt()}",
                color = palette.secondaryAccent,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = "${speedKmh.toInt()}",
                color = palette.textPrimary,
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                text = " km/h",
                color = palette.primaryAccent,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 5.dp),
            )
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(58.dp)) {
            if (history.size < 2) return@Canvas
            val maxVal = maxOf(120f, maxSpeedKmh, history.maxOrNull() ?: 120f)
            val linePath = Path()
            val fillPath = Path()
            history.forEachIndexed { idx, v ->
                val x = idx.toFloat() / (history.size - 1) * size.width
                val norm = (v / maxVal).coerceIn(0f, 1f)
                val y = size.height * (1f - norm * 0.88f)
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(size.width, size.height)
            fillPath.close()
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    listOf(palette.primaryAccent.copy(alpha = 0.25f), Color.Transparent),
                ),
            )
            drawPath(
                path = linePath,
                color = palette.primaryAccent,
                style = Stroke(width = 4f, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
fun GnssCompassCard(
    headingDeg: Float?,
    directionLabel: String,
    altitudeMeters: Double?,
    accuracyMeters: Float?,
    satellitesUsed: Int?,
    satellitesTotal: Int?,
    palette: DashPalette,
    modifier: Modifier = Modifier,
) {
    val animatedDeg by animateFloatAsState(
        targetValue = headingDeg ?: 0f,
        animationSpec = tween(durationMillis = 180),
        label = "compass",
    )
    Row(
        modifier = modifier
            .background(palette.surface, RoundedCornerShape(16.dp))
            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(modifier = Modifier.size(86.dp)) {
            val r = minOf(size.width, size.height) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(color = palette.surfaceElevated, radius = r, center = center)
            drawCircle(color = palette.border, radius = r, center = center, style = Stroke(width = 2.5f))
            for (q in 0..3) {
                val rad = Math.toRadians(q * 90.0 - 90.0)
                val inner = r * 0.78f
                val outer = r * 0.94f
                drawLine(
                    color = if (q == 0) palette.danger else palette.textMuted,
                    start = Offset(center.x + (inner * cos(rad)).toFloat(), center.y + (inner * sin(rad)).toFloat()),
                    end = Offset(center.x + (outer * cos(rad)).toFloat(), center.y + (outer * sin(rad)).toFloat()),
                    strokeWidth = if (q == 0) 4f else 2f,
                    cap = StrokeCap.Round,
                )
            }
            if (headingDeg != null) {
                val pointerRad = Math.toRadians(animatedDeg.toDouble() - 90.0)
                val tip = Offset(center.x + (r * 0.64f * cos(pointerRad)).toFloat(), center.y + (r * 0.64f * sin(pointerRad)).toFloat())
                val tail = Offset(center.x - (r * 0.28f * cos(pointerRad)).toFloat(), center.y - (r * 0.28f * sin(pointerRad)).toFloat())
                drawLine(color = palette.needleColor, start = center, end = tip, strokeWidth = 5f, cap = StrokeCap.Round)
                drawLine(color = palette.textMuted, start = tail, end = center, strokeWidth = 4f, cap = StrokeCap.Round)
                drawCircle(color = palette.primaryAccent, radius = 5f, center = center)
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("GNSS 航向罗盘", color = palette.textMuted, fontSize = 13.sp)
            Text(
                text = if (headingDeg != null) "$directionLabel ${headingDeg.toInt()}°" else "起步后显示航向",
                color = palette.textPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
            )
            val altStr = altitudeMeters?.let { "海拔 ${it.toInt()}m" } ?: "海拔 --"
            val accStr = accuracyMeters?.let { "精度 ±${"%.1f".format(it)}m" } ?: "精度待定"
            val satStr = if (satellitesUsed != null && satellitesTotal != null) "$satellitesUsed/$satellitesTotal 星" else "GPS在线"
            Text("$altStr  •  $accStr", color = palette.textMuted, fontSize = 12.sp)
            Text("定位状态：$satStr", color = palette.secondaryAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun MetricCard(
    title: String,
    value: String,
    unit: String,
    palette: DashPalette,
    accent: Color = palette.primaryAccent,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(palette.surface, RoundedCornerShape(16.dp))
            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            color = palette.textMuted,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                color = palette.textPrimary,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
            )
            if (unit.isNotEmpty()) {
                Text(
                    text = " $unit",
                    color = accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 5.dp),
                )
            }
        }
        if (subtitle != null) {
            Text(
                text = subtitle,
                color = palette.textMuted,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
fun BoostHistoryCard(
    boostBar: Float?,
    maxBoostBar: Float?,
    history: List<Float>,
    palette: DashPalette,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(palette.surface, RoundedCornerShape(16.dp))
            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            .padding(18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("涡轮增压压力 (BOOST)", color = palette.textMuted, fontSize = 14.sp)
            Text(
                text = maxBoostBar?.let { "峰值 ${"%.2f".format(it)} bar" } ?: "峰值 --",
                color = palette.secondaryAccent,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = boostBar?.let { "${"%.2f".format(it)} bar" } ?: "-- bar",
            color = if ((boostBar ?: 0f) > 1.0f) palette.primaryAccent else palette.textPrimary,
            fontSize = 36.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
        )
        Spacer(Modifier.height(10.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(56.dp)) {
            if (history.size < 2) return@Canvas
            val minVal = -0.8f
            val maxVal = 1.8f
            val path = Path()
            history.forEachIndexed { idx, v ->
                val x = idx.toFloat() / (history.size - 1) * size.width
                val norm = ((v - minVal) / (maxVal - minVal)).coerceIn(0f, 1f)
                val y = size.height * (1f - norm)
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = palette.primaryAccent,
                style = Stroke(width = 4f, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
fun TpmsCard(
    tpms: TpmsReadings,
    palette: DashPalette,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(palette.surface, RoundedCornerShape(16.dp))
            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        Text("四轮实时胎压 (bar)", color = palette.textMuted, fontSize = 14.sp)
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TirePill("左前", tpms.frontLeftBar, palette)
            TirePill("右前", tpms.frontRightBar, palette)
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TirePill("左后", tpms.rearLeftBar, palette)
            TirePill("右后", tpms.rearRightBar, palette)
        }
    }
}

@Composable
private fun TirePill(label: String, bar: Float?, palette: DashPalette) {
    val color = when {
        bar == null -> palette.textMuted
        bar < 2.0f || bar > 2.9f -> palette.danger
        else -> palette.secondaryAccent
    }
    Column(
        modifier = Modifier
            .background(palette.surfaceElevated, RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(label, color = palette.textMuted, fontSize = 12.sp)
        Text(
            text = bar?.let { "%.1f".format(it) } ?: "--",
            color = color,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
        )
    }
}
