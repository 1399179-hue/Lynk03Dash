package com.lynk03.dash.ui.components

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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lynk03.dash.data.TpmsReadings
import com.lynk03.dash.ui.theme.DashPalette
import kotlin.math.cos
import kotlin.math.sin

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
) {
    val animatedRpm by animateFloatAsState(
        targetValue = rpm.coerceIn(0, maxRpmScale).toFloat(),
        animationSpec = tween(durationMillis = 120),
        label = "rpm",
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

            // Redline zone
            val redFraction = redlineRpm.toFloat() / maxRpmScale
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

            // Active RPM sweep
            val progress = (animatedRpm / maxRpmScale).coerceIn(0f, 1f)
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

            // Major tick marks (0..8 x1000)
            val center = Offset(size.width / 2f, size.height / 2f)
            val rOuter = diameter / 2f - stroke * 0.72f
            val rInner = rOuter - stroke * 0.55f
            for (step in 0..8) {
                val deg = startAngle + sweepTotal * (step / 8f)
                val rad = Math.toRadians(deg.toDouble())
                val tickColor = if (step * 1000 >= redlineRpm) palette.danger else palette.textMuted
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
                text = "KM/H  •  $rpm RPM",
                color = palette.textMuted,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
            )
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
