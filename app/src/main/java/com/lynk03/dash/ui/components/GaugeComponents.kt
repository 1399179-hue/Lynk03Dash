package com.lynk03.dash.ui.components

import android.graphics.Paint
import android.graphics.Typeface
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
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lynk03.dash.data.TpmsReadings
import com.lynk03.dash.ui.theme.DashPalette
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val DIAL_START_ANGLE = 135f
private const val DIAL_SWEEP_TOTAL = 270f

/**
 * Classic motorsport analog circular dial (white ceramic dial + red/black/blue needle heritage).
 *
 * 60fps architecture:
 * - Static bezel, face, redline arc, ticks, numerals & labels are cached in `drawWithCache`.
 * - Needle rotates exclusively inside `graphicsLayer { rotationZ = ... }` (skips Composition & Layout).
 * - Digital readout uses `derivedStateOf { smoothValue.value.roundToInt() }` + tabular numerals (`tnum`).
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
    palette: DashPalette,
    needleColor: Color = palette.needleColor,
    smoothValue: State<Float> = rememberSmoothedValue(value, maxValue = maxValue),
    digitalOverrideText: String? = null,
    modifier: Modifier = Modifier,
) {
    val displayInt by remember(smoothValue) {
        derivedStateOf { smoothValue.value.roundToInt().coerceAtLeast(0) }
    }
    val digitalText = digitalOverrideText ?: "$displayInt"

    Box(modifier = modifier.padding(10.dp), contentAlignment = Alignment.Center) {
        // Layer 1: Static dial face cached until size or palette changes
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val diameter = minOf(size.width, size.height)
                    val radius = diameter / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val faceRadius = radius * 0.935f
                    val textColorArgb = palette.textPrimary.toArgb()
                    val dangerColorArgb = palette.danger.toArgb()
                    val mutedColorArgb = palette.textMuted.toArgb()

                    val bezelBrush = Brush.linearGradient(
                        colors = listOf(Color(0xFFD5DCE6), Color(0xFF94A3B8), Color(0xFFE2E8F0)),
                        start = Offset(center.x - radius, center.y - radius),
                        end = Offset(center.x + radius, center.y + radius),
                    )
                    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        textAlign = Paint.Align.CENTER
                        textSize = (faceRadius * 0.142f).coerceAtLeast(18f)
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        textAlign = Paint.Align.CENTER
                        textSize = (faceRadius * 0.088f).coerceAtLeast(12f)
                        color = mutedColorArgb
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    val majorCount = (maxValue / majorStep).toInt().coerceAtLeast(1)
                    val totalMinor = majorCount * minorSubdivisions.coerceAtLeast(1)
                    val tickOuter = faceRadius * 0.91f
                    val majorInner = faceRadius * 0.77f
                    val minorInner = faceRadius * 0.84f
                    val labelRadius = faceRadius * 0.63f

                    onDrawBehind {
                        drawCircle(brush = bezelBrush, radius = radius, center = center)
                        drawCircle(color = palette.dialFace, radius = faceRadius, center = center)
                        drawCircle(
                            color = palette.border.copy(alpha = 0.7f),
                            radius = faceRadius * 0.97f,
                            center = center,
                            style = Stroke(width = 2f),
                        )

                        if (redlineStart != null && redlineStart < maxValue) {
                            val redFrac = (redlineStart / maxValue.coerceAtLeast(1f)).coerceIn(0f, 1f)
                            val arcInset = radius * 0.145f
                            val arcDiameter = (radius - arcInset) * 2f
                            drawArc(
                                color = palette.danger,
                                startAngle = DIAL_START_ANGLE + DIAL_SWEEP_TOTAL * redFrac,
                                sweepAngle = DIAL_SWEEP_TOTAL * (1f - redFrac),
                                useCenter = false,
                                topLeft = Offset(center.x - arcDiameter / 2f, center.y - arcDiameter / 2f),
                                size = Size(arcDiameter, arcDiameter),
                                style = Stroke(width = radius * 0.055f, cap = StrokeCap.Butt),
                            )
                        }

                        for (i in 0..totalMinor) {
                            val frac = i.toFloat() / totalMinor
                            val v = frac * maxValue
                            val rad = Math.toRadians((DIAL_START_ANGLE + DIAL_SWEEP_TOTAL * frac).toDouble())
                            val isMajor = i % minorSubdivisions.coerceAtLeast(1) == 0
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
                                textPaint.color = if (inRed) dangerColorArgb else textColorArgb
                                drawContext.canvas.nativeCanvas.drawText("$labelNum", lx, ly, textPaint)
                            }
                        }

                        drawContext.canvas.nativeCanvas.drawText(title, center.x, center.y - faceRadius * 0.25f, subPaint)
                        drawContext.canvas.nativeCanvas.drawText(unit, center.x, center.y + faceRadius * 0.32f, subPaint)
                    }
                },
        )

        // Layer 2: Digital readout (only recomposes when rounded integer changes)
        Text(
            text = digitalText,
            color = palette.textPrimary,
            fontSize = 30.sp,
            fontWeight = FontWeight.ExtraBold,
            style = TextStyle(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 44.dp),
        )

        // Layer 3: GPU-rotated tapered needle (pointing right +X at 0°, rotated clockwise)
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val frac = (smoothValue.value / maxValue.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    rotationZ = DIAL_START_ANGLE + DIAL_SWEEP_TOTAL * frac
                }
                .drawWithCache {
                    val diameter = minOf(size.width, size.height)
                    val radius = diameter / 2f
                    val faceRadius = radius * 0.935f
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val tipLen = faceRadius * 0.80f
                    val tailLen = faceRadius * 0.19f
                    val halfBase = radius * 0.028f
                    val halfTip = radius * 0.007f

                    val shadowPath = Path().apply {
                        moveTo(cx - tailLen + 2f, cy - halfBase + 4f)
                        lineTo(cx + tipLen + 2f, cy - halfTip + 4f)
                        lineTo(cx + tipLen + 2f, cy + halfTip + 4f)
                        lineTo(cx - tailLen + 2f, cy + halfBase + 4f)
                        close()
                    }
                    val needlePath = Path().apply {
                        moveTo(cx - tailLen, cy - halfBase)
                        lineTo(cx + tipLen, cy - halfTip)
                        lineTo(cx + tipLen, cy + halfTip)
                        lineTo(cx - tailLen, cy + halfBase)
                        close()
                    }
                    onDrawBehind {
                        drawPath(path = shadowPath, color = Color.Black.copy(alpha = 0.18f))
                        drawPath(path = needlePath, color = needleColor)
                    }
                },
        )

        // Layer 4: Static metallic center hub cap
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = minOf(size.width, size.height) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(color = Color(0xFF1E293B), radius = radius * 0.088f, center = center)
            drawCircle(color = needleColor.copy(alpha = 0.9f), radius = radius * 0.042f, center = center)
        }
    }
}

/**
 * Calibrated 60fps white-series analog dial where numerals sit at 0.74 R (clear of both outer ticks
 * and needle tip at 0.64 R), preventing zero/needle overlap and mid-arc crowding on 260 km/h dials.
 *
 * Uses full Compose Phase Deferral:
 * - Static dial face cached inside `drawWithCache` (zero per-frame Paint/Typeface/Path allocations).
 * - Needle + active outer tick ray rotate solely via `graphicsLayer { rotationZ = ... }` on the GPU.
 * - Digital readout uses `derivedStateOf` integer rounding with tabular monospace numerals (`tnum`).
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
    palette: DashPalette,
    smoothValue: State<Float> = rememberSmoothedValue(value, maxValue = maxValue),
    modifier: Modifier = Modifier,
) {
    val displayInt by remember(smoothValue) {
        derivedStateOf { smoothValue.value.roundToInt().coerceAtLeast(0) }
    }
    val isOverAlert by remember(smoothValue, redlineStart) {
        derivedStateOf { smoothValue.value >= redlineStart }
    }

    Box(modifier = modifier.padding(10.dp), contentAlignment = Alignment.Center) {
        // Layer 1: Cached static bezel, white ceramic face, redline band, ticks & calibrated numerals
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val d = minOf(size.width, size.height)
                    val faceRadius = d / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val textColorArgb = palette.textPrimary.toArgb()
                    val dangerColorArgb = palette.danger.toArgb()

                    val bezelBrush = Brush.linearGradient(
                        colors = listOf(Color(0xFFDDE3EC), Color(0xFFB4C0D0), Color(0xFFEBF0F6)),
                        start = Offset(center.x - faceRadius, center.y - faceRadius),
                        end = Offset(center.x + faceRadius, center.y + faceRadius),
                    )
                    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        textAlign = Paint.Align.CENTER
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        textSize = (faceRadius * 0.105f).coerceIn(13f, 34f)
                    }
                    val majorCount = (maxValue / majorStep).toInt().coerceAtLeast(1)
                    val totalSteps = majorCount * minorSubdivisions.coerceAtLeast(1)
                    val redFrac = (redlineStart / maxValue.coerceAtLeast(1f)).coerceIn(0f, 1f)

                    onDrawBehind {
                        drawCircle(brush = bezelBrush, radius = faceRadius, center = center)
                        drawCircle(color = palette.dialFace, radius = faceRadius * 0.955f, center = center)
                        drawCircle(
                            color = palette.border.copy(alpha = 0.72f),
                            radius = faceRadius * 0.945f,
                            center = center,
                            style = Stroke(width = 2f),
                        )

                        if (redFrac < 1f) {
                            drawArc(
                                color = palette.danger.copy(alpha = 0.28f),
                                startAngle = DIAL_START_ANGLE + DIAL_SWEEP_TOTAL * redFrac,
                                sweepAngle = DIAL_SWEEP_TOTAL * (1f - redFrac),
                                useCenter = false,
                                topLeft = Offset(center.x - faceRadius * 0.90f, center.y - faceRadius * 0.90f),
                                size = Size(faceRadius * 1.80f, faceRadius * 1.80f),
                                style = Stroke(width = faceRadius * 0.055f, cap = StrokeCap.Butt),
                            )
                        }

                        for (i in 0..totalSteps) {
                            val frac = i.toFloat() / totalSteps
                            val tickVal = frac * maxValue
                            val isMajor = i % minorSubdivisions.coerceAtLeast(1) == 0
                            val rad = Math.toRadians((DIAL_START_ANGLE + DIAL_SWEEP_TOTAL * frac).toDouble())
                            val outerR = faceRadius * 0.94f
                            val innerR = faceRadius * if (isMajor) 0.845f else 0.89f
                            val tickColor = when {
                                tickVal >= redlineStart -> palette.danger
                                isMajor -> palette.textPrimary
                                else -> palette.textMuted.copy(alpha = 0.78f)
                            }
                            drawLine(
                                color = tickColor,
                                start = Offset(center.x + (innerR * cos(rad)).toFloat(), center.y + (innerR * sin(rad)).toFloat()),
                                end = Offset(center.x + (outerR * cos(rad)).toFloat(), center.y + (outerR * sin(rad)).toFloat()),
                                strokeWidth = if (isMajor) 3.8f else 1.8f,
                                cap = StrokeCap.Round,
                            )
                            if (isMajor) {
                                val labelR = faceRadius * 0.735f
                                val lx = center.x + (labelR * cos(rad)).toFloat()
                                val ly = center.y + (labelR * sin(rad)).toFloat() - (labelPaint.descent() + labelPaint.ascent()) / 2f
                                labelPaint.color = if (tickVal >= redlineStart) dangerColorArgb else textColorArgb
                                val textVal = (tickVal / labelDivisor).toInt()
                                drawContext.canvas.nativeCanvas.drawText("$textVal", lx, ly, labelPaint)
                            }
                        }
                    }
                },
        )

        // Layer 2: GPU-rotated needle + outer active tick ray (zero Composition/Layout on frames!)
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val frac = (smoothValue.value / maxValue.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    rotationZ = DIAL_START_ANGLE + DIAL_SWEEP_TOTAL * frac
                }
                .drawWithCache {
                    val d = minOf(size.width, size.height)
                    val faceRadius = d / 2f
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val tipLen = faceRadius * 0.64f
                    val tailLen = faceRadius * 0.16f
                    val halfBase = faceRadius * 0.030f
                    val halfTip = faceRadius * 0.008f

                    val shadowPath = Path().apply {
                        moveTo(cx - tailLen + 2f, cy - halfBase + 4f)
                        lineTo(cx + tipLen + 2f, cy - halfTip + 4f)
                        lineTo(cx + tipLen + 2f, cy + halfTip + 4f)
                        lineTo(cx - tailLen + 2f, cy + halfBase + 4f)
                        close()
                    }
                    val needlePath = Path().apply {
                        moveTo(cx - tailLen, cy - halfBase)
                        lineTo(cx + tipLen, cy - halfTip)
                        lineTo(cx + tipLen, cy + halfTip)
                        lineTo(cx - tailLen, cy + halfBase)
                        close()
                    }

                    onDrawBehind {
                        // Active outer tick highlight
                        drawLine(
                            color = palette.needleColor,
                            start = Offset(cx + faceRadius * 0.84f, cy),
                            end = Offset(cx + faceRadius * 0.95f, cy),
                            strokeWidth = 6.5f,
                            cap = StrokeCap.Round,
                        )
                        // Subtle shadow + tapered precision needle
                        drawPath(path = shadowPath, color = Color.Black.copy(alpha = 0.16f))
                        drawPath(path = needlePath, color = palette.needleColor)
                    }
                },
        )

        // Layer 3: Machined center pivot cap
        Canvas(modifier = Modifier.fillMaxSize()) {
            val faceRadius = minOf(size.width, size.height) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(color = palette.border, radius = faceRadius * 0.080f, center = center)
            drawCircle(color = palette.surfaceElevated, radius = faceRadius * 0.056f, center = center)
            drawCircle(color = palette.needleColor, radius = faceRadius * 0.026f, center = center)
        }

        // Layer 4: Smooth tabular digital speed pill at 6 o'clock
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 26.dp)
                .background(palette.surfaceElevated.copy(alpha = 0.94f), RoundedCornerShape(12.dp))
                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "$displayInt",
                color = if (isOverAlert) palette.danger else palette.textPrimary,
                fontSize = 38.sp,
                fontWeight = FontWeight.ExtraBold,
                style = TextStyle(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
                lineHeight = 40.sp,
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

/** Slim top speed-intensity bar rendered with GPU-only `scaleX` transform (60fps). */
@Composable
fun SpeedBandBar(
    smoothSpeed: State<Float>,
    speedAlertKmh: Int,
    palette: DashPalette,
    modifier: Modifier = Modifier,
) {
    val alertMax = speedAlertKmh.coerceAtLeast(60).toFloat()
    val barColor by remember(smoothSpeed, alertMax, palette) {
        derivedStateOf {
            val s = smoothSpeed.value
            when {
                s >= alertMax -> palette.danger
                s >= alertMax * 0.78f -> palette.warning
                else -> palette.primaryAccent
            }
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .background(palette.surfaceElevated, RoundedCornerShape(3.dp)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = (smoothSpeed.value / alertMax).coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                .background(barColor, RoundedCornerShape(3.dp)),
        )
    }
}

/** Optional tricolor accent stripe for `WHITE_BLUE_SPORT` daylight cockpit theme. */
@Composable
fun AccentStripeBar(colors: List<Color>, modifier: Modifier = Modifier) {
    if (colors.isEmpty()) return
    Row(modifier = modifier.height(4.dp).fillMaxWidth()) {
        colors.forEach { c ->
            Box(modifier = Modifier.weight(1f).height(4.dp).background(c))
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

/**
 * 60fps white-series sport arc gauge used by `WHITE_BLUE_SPORT` (and OBD fallback layouts).
 * Static outer track, alert band & ticks are cached in `drawWithCache`; active arc and needle tip
 * read `smoothPrimary.value` strictly inside the draw phase.
 */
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
    smoothPrimary: State<Float> = rememberSmoothedValue(primaryValue, maxValue = primaryMax),
    smoothSpeed: State<Float> = rememberSmoothedValue(speedKmh, maxValue = 260f),
    footerLabel: String = "KM/H  •  $rpm RPM",
) {
    val startAngle = 140f
    val sweepTotal = 260f

    val speedDisplayInt by remember(smoothSpeed) {
        derivedStateOf { smoothSpeed.value.roundToInt().coerceAtLeast(0) }
    }
    val overAlert by remember(smoothSpeed, speedAlertKmh) {
        derivedStateOf { smoothSpeed.value >= speedAlertKmh }
    }

    Box(modifier = modifier.padding(14.dp), contentAlignment = Alignment.Center) {
        // Layer 1: Cached static track, alert zone & major ticks
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val diameter = minOf(size.width, size.height)
                    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                    val arcSize = Size(diameter, diameter)
                    val stroke = diameter * 0.082f
                    val redFraction = (primaryAlertStart / primaryMax.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val rOuter = diameter / 2f - stroke * 0.72f
                    val rInner = rOuter - stroke * 0.55f
                    val ringStroke = Stroke(width = stroke, cap = StrokeCap.Round)

                    onDrawBehind {
                        drawArc(
                            color = palette.surfaceElevated,
                            startAngle = startAngle,
                            sweepAngle = sweepTotal,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = ringStroke,
                        )
                        drawArc(
                            color = palette.danger.copy(alpha = 0.28f),
                            startAngle = startAngle + sweepTotal * redFraction,
                            sweepAngle = sweepTotal * (1f - redFraction),
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = ringStroke,
                        )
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
                },
        )

        // Layer 2: Dynamic active sweep arc (draw-phase only)
        val activeBrush = remember(palette) {
            Brush.sweepGradient(
                0.0f to palette.secondaryAccent,
                0.55f to palette.primaryAccent,
                1.0f to palette.danger,
            )
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val diameter = minOf(size.width, size.height)
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            val stroke = diameter * 0.082f
            val progress = (smoothPrimary.value / primaryMax.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val activeSweep = sweepTotal * progress
            if (activeSweep > 0.4f) {
                drawArc(
                    brush = activeBrush,
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }

        // Layer 3: GPU-rotated crisp indicator tick riding the outer edge of the active arc
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val progress = (smoothPrimary.value / primaryMax.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    rotationZ = startAngle + sweepTotal * progress
                }
                .drawWithCache {
                    val diameter = minOf(size.width, size.height)
                    val r = diameter / 2f
                    val stroke = diameter * 0.082f
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    onDrawBehind {
                        drawLine(
                            color = palette.needleColor,
                            start = Offset(cx + r - stroke * 0.58f, cy),
                            end = Offset(cx + r + stroke * 0.52f, cy),
                            strokeWidth = stroke * 0.24f,
                            cap = StrokeCap.Round,
                        )
                    }
                },
        )

        // Layer 4: Smooth tabular digital speed readout
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = gear,
                color = palette.primaryAccent,
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp,
            )
            Text(
                text = "$speedDisplayInt",
                color = if (overAlert) palette.danger else palette.textPrimary,
                fontSize = 96.sp,
                fontWeight = FontWeight.ExtraBold,
                style = TextStyle(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
                lineHeight = 98.sp,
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
    smoothSpeed: State<Float> = rememberSmoothedValue(speedKmh, maxValue = 260f),
    modifier: Modifier = Modifier,
) {
    val speedDisplayInt by remember(smoothSpeed) {
        derivedStateOf { smoothSpeed.value.roundToInt().coerceAtLeast(0) }
    }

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
                text = "$speedDisplayInt",
                color = palette.textPrimary,
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
            )
            Text(
                text = " km/h",
                color = palette.primaryAccent,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 5.dp),
            )
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(64.dp)) {
            if (history.size < 2) return@Canvas
            val maxVal = maxOf(120f, maxSpeedKmh, history.maxOrNull() ?: 120f)
            val pts = history.mapIndexed { idx, v ->
                val x = idx.toFloat() / (history.size - 1) * size.width
                val norm = (v / maxVal).coerceIn(0f, 1f)
                val y = size.height * (1f - norm * 0.86f)
                Offset(x, y)
            }
            val linePath = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                for (i in 1 until pts.size) {
                    val prev = pts[i - 1]
                    val curr = pts[i]
                    val midX = (prev.x + curr.x) / 2f
                    cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    listOf(palette.primaryAccent.copy(alpha = 0.22f), Color.Transparent),
                ),
            )
            drawPath(
                path = linePath,
                color = palette.primaryAccent,
                style = Stroke(width = 4.5f, cap = StrokeCap.Round),
            )
            val tip = pts.last()
            drawCircle(color = palette.dialFace, radius = 7f, center = tip)
            drawCircle(color = palette.needleColor, radius = 4.5f, center = tip)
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
    val smoothAngle = rememberSmoothedAngle(headingDeg ?: 0f)
    Row(
        modifier = modifier
            .background(palette.surface, RoundedCornerShape(16.dp))
            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(86.dp), contentAlignment = Alignment.Center) {
            // Static compass bezel & cardinal ticks cached
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val r = minOf(size.width, size.height) / 2f
                        val center = Offset(size.width / 2f, size.height / 2f)
                        onDrawBehind {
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
                        }
                    },
            )
            // GPU-rotated compass needle (points North/up at 0°, shortest-path wrap across 359° <-> 1°)
            if (headingDeg != null) {
                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { rotationZ = smoothAngle.value }
                        .drawWithCache {
                            val r = minOf(size.width, size.height) / 2f
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val tip = Offset(center.x, center.y - r * 0.64f)
                            val tail = Offset(center.x, center.y + r * 0.28f)
                            onDrawBehind {
                                drawLine(color = palette.needleColor, start = center, end = tip, strokeWidth = 5f, cap = StrokeCap.Round)
                                drawLine(color = palette.textMuted, start = tail, end = center, strokeWidth = 4f, cap = StrokeCap.Round)
                                drawCircle(color = palette.primaryAccent, radius = 5f, center = center)
                            }
                        },
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("GNSS 航向罗盘", color = palette.textMuted, fontSize = 13.sp)
            Text(
                text = if (headingDeg != null) "$directionLabel ${headingDeg.toInt()}°" else "起步后显示航向",
                color = palette.textPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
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
                style = TextStyle(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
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
            style = TextStyle(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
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
            style = TextStyle(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
        )
    }
}
