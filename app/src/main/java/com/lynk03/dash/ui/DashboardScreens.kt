package com.lynk03.dash.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lynk03.dash.data.DashThemeMode
import com.lynk03.dash.data.DataSourceMode
import com.lynk03.dash.data.TelemetryState
import com.lynk03.dash.ui.components.AccentStripeBar
import com.lynk03.dash.ui.components.BoostHistoryCard
import com.lynk03.dash.ui.components.ClassicAnalogDial
import com.lynk03.dash.ui.components.GnssCompassCard
import com.lynk03.dash.ui.components.MetricCard
import com.lynk03.dash.ui.components.PrecisionAnalogDial
import com.lynk03.dash.ui.components.ShiftLightBar
import com.lynk03.dash.ui.components.SpeedBandBar
import com.lynk03.dash.ui.components.SpeedHistoryCard
import com.lynk03.dash.ui.components.TachometerArc
import com.lynk03.dash.ui.components.TpmsCard
import com.lynk03.dash.ui.components.rememberSmoothedValue
import com.lynk03.dash.vehicle.ClusterPresentationHelper
import com.lynk03.dash.vehicle.GpsSpeedReader
import com.lynk03.dash.ui.theme.DashPalette
import com.lynk03.dash.ui.theme.paletteFor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DashboardRoot(
    state: TelemetryState,
    themeMode: DashThemeMode,
    sourceMode: DataSourceMode,
    shiftRpm: Int,
    redlineRpm: Int,
    speedAlertKmh: Int,
    audioAlertsEnabled: Boolean,
    clusterProjectionEnabled: Boolean,
    clusterProjectionStatus: String,
    secondaryDisplays: List<ClusterPresentationHelper.DisplayInfo>,
    dimNaviStatus: String,
    probeReportPath: String?,
    probeExporting: Boolean,
    wifiHost: String,
    wifiPort: Int,
    pairedDevices: List<Pair<String, String>>,
    onThemeSelected: (DashThemeMode) -> Unit,
    onSourceSelected: (DataSourceMode) -> Unit,
    onConnectObd: (String, String?) -> Unit,
    onConnectWifiObd: (String, Int) -> Unit,
    onToggleRecording: () -> Unit,
    onToggleAudioAlerts: (Boolean) -> Unit,
    onToggleClusterProjection: (Boolean) -> Unit,
    onExportProbeReport: () -> Unit,
    onReadDtcs: () -> Unit,
    onResetPeaks: () -> Unit,
    onUpdateShiftRpm: (Int) -> Unit,
    onUpdateSpeedAlert: (Int) -> Unit,
    onRefreshDevices: () -> Unit,
) {
    val palette = paletteFor(themeMode)
    val smoothSpeed = rememberSmoothedValue(target = state.speedKmh, maxValue = 260f)
    val smoothRpm = rememberSmoothedValue(target = state.rpm.toFloat(), omega = 8.0f, maxValue = 8000f)
    var settingsOpen by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(horizontal = 22.dp, vertical = 16.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopCockpitBar(
                state = state,
                themeMode = themeMode,
                palette = palette,
                onToggleRecording = onToggleRecording,
                onCycleTheme = {
                    val entries = DashThemeMode.entries
                    onThemeSelected(entries[(entries.indexOf(themeMode) + 1) % entries.size])
                },
                onOpenSettings = {
                    onRefreshDevices()
                    settingsOpen = true
                },
            )
            if (state.activeWarning != null) {
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.danger.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
                        .border(1.dp, palette.danger, RoundedCornerShape(10.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = state.activeWarning,
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            AccentStripeBar(colors = palette.stripeColors)
            if (palette.stripeColors.isNotEmpty()) Spacer(Modifier.height(6.dp))
            if (state.hasObdEngineData) {
                ShiftLightBar(
                    rpm = state.rpm,
                    shiftRpm = shiftRpm,
                    redlineRpm = redlineRpm,
                    palette = palette,
                )
            } else {
                SpeedBandBar(
                    smoothSpeed = smoothSpeed,
                    speedAlertKmh = speedAlertKmh,
                    palette = palette,
                )
            }
            Spacer(Modifier.height(14.dp))

            when (themeMode) {
                DashThemeMode.PORSCHE_WHITE,
                DashThemeMode.WHITE_BLACK_CLASSIC,
                -> if (state.hasObdEngineData) {
                    PorscheClassicClusterLayout(
                        state = state,
                        smoothSpeed = smoothSpeed,
                        smoothRpm = smoothRpm,
                        redlineRpm = redlineRpm,
                        speedAlertKmh = speedAlertKmh,
                        palette = palette,
                        onResetPeaks = onResetPeaks,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    GnssClassicClusterLayout(
                        state = state,
                        smoothSpeed = smoothSpeed,
                        speedAlertKmh = speedAlertKmh,
                        palette = palette,
                        onResetPeaks = onResetPeaks,
                        modifier = Modifier.weight(1f),
                    )
                }
                DashThemeMode.WHITE_BLUE_SPORT -> if (state.hasObdEngineData) {
                    SportDashboardLayout(
                        state = state,
                        smoothSpeed = smoothSpeed,
                        smoothRpm = smoothRpm,
                        redlineRpm = redlineRpm,
                        speedAlertKmh = speedAlertKmh,
                        palette = palette,
                        onResetPeaks = onResetPeaks,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    GnssSportClusterLayout(
                        state = state,
                        smoothSpeed = smoothSpeed,
                        speedAlertKmh = speedAlertKmh,
                        palette = palette,
                        onResetPeaks = onResetPeaks,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (settingsOpen) {
            SettingsOverlay(
                state = state,
                themeMode = themeMode,
                sourceMode = sourceMode,
                shiftRpm = shiftRpm,
                speedAlertKmh = speedAlertKmh,
                audioAlertsEnabled = audioAlertsEnabled,
                clusterProjectionEnabled = clusterProjectionEnabled,
                clusterProjectionStatus = clusterProjectionStatus,
                secondaryDisplays = secondaryDisplays,
                dimNaviStatus = dimNaviStatus,
                probeReportPath = probeReportPath,
                probeExporting = probeExporting,
                wifiHost = wifiHost,
                wifiPort = wifiPort,
                pairedDevices = pairedDevices,
                palette = palette,
                onThemeSelected = onThemeSelected,
                onSourceSelected = onSourceSelected,
                onConnectObd = onConnectObd,
                onConnectWifiObd = onConnectWifiObd,
                onToggleAudioAlerts = onToggleAudioAlerts,
                onToggleClusterProjection = onToggleClusterProjection,
                onExportProbeReport = onExportProbeReport,
                onReadDtcs = onReadDtcs,
                onUpdateShiftRpm = onUpdateShiftRpm,
                onUpdateSpeedAlert = onUpdateSpeedAlert,
                onDismiss = { settingsOpen = false },
            )
        }
    }
}

@Composable
private fun TopCockpitBar(
    state: TelemetryState,
    themeMode: DashThemeMode,
    palette: DashPalette,
    onToggleRecording: () -> Unit,
    onCycleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val minuteBucket = System.currentTimeMillis() / 30_000L
    val timeText = remember(minuteBucket) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }
    val statusBadgeText = buildString {
        append(state.activeSource)
        if (!state.hasObdEngineData && state.satellitesUsed != null && state.satellitesTotal != null) {
            append(" · ${state.satellitesUsed}/${state.satellitesTotal}星")
        }
        if (!state.hasObdEngineData && state.accuracyMeters != null) {
            append(" · ±${"%.1f".format(state.accuracyMeters)}m")
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .background(palette.surface, RoundedCornerShape(10.dp))
                    .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = buildString {
                        append("LYNK & CO 03  •  CS11_A4")
                        state.driveMode?.let { append("  •  $it") }
                    },
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
            }
            Row(
                modifier = Modifier
                    .background(palette.surface, RoundedCornerShape(10.dp))
                    .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .height(8.dp)
                        .width(8.dp)
                        .background(if (state.connected) Color(0xFF22C55E) else palette.warning, CircleShape),
                )
                Text(text = statusBadgeText, color = palette.textMuted, fontSize = 13.sp)
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = timeText,
                color = palette.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
            )
            OutlinedButton(onClick = onToggleRecording) {
                Text(
                    text = if (state.isRecording) "● 停止日志 (${state.logSampleCount})" else "录制 CSV",
                    color = if (state.isRecording) palette.danger else palette.textPrimary,
                    fontSize = 13.sp,
                )
            }
            OutlinedButton(onClick = onCycleTheme) {
                Text("表盘：${themeMode.label}", color = palette.textPrimary, fontSize = 13.sp)
            }
            Button(
                onClick = onOpenSettings,
                colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
            ) {
                Text("数据源 / 设置", color = palette.onPrimaryAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * GNSS-first layouts for CS11_A4 when OBD/ECARX RPM is absent: displays only genuine readable
 * GNSS telemetry (speed dial, speed curve, compass heading, altitude/accuracy, trip & 0-60/0-100).
 */
@Composable
private fun GnssClassicClusterLayout(
    state: TelemetryState,
    smoothSpeed: State<Float>,
    speedAlertKmh: Int,
    palette: DashPalette,
    onResetPeaks: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(
            modifier = Modifier
                .weight(1.22f)
                .fillMaxHeight()
                .background(palette.surface, RoundedCornerShape(24.dp))
                .border(1.dp, palette.border, RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center,
        ) {
            PrecisionAnalogDial(
                value = state.speedKmh,
                maxValue = 260f,
                redlineStart = speedAlertKmh.toFloat(),
                majorStep = 20f,
                minorSubdivisions = 2,
                labelDivisor = 1f,
                title = "KM/H",
                unit = state.gear,
                palette = palette,
                smoothValue = smoothSpeed,
                modifier = Modifier.fillMaxSize().padding(6.dp),
            )
        }

        Column(
            modifier = Modifier.weight(0.98f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GnssCompassCard(
                headingDeg = state.headingDeg,
                directionLabel = GpsSpeedReader.compassDirectionLabel(state.headingDeg),
                altitudeMeters = state.altitudeMeters,
                accuracyMeters = state.accuracyMeters,
                satellitesUsed = state.satellitesUsed,
                satellitesTotal = state.satellitesTotal,
                palette = palette,
                modifier = Modifier.fillMaxWidth(),
            )
            SprintMetricsRow(state = state, palette = palette, onResetPeaks = onResetPeaks, modifier = Modifier.weight(1f))
            TripTelemetryRow(state = state, palette = palette, onResetPeaks = onResetPeaks, modifier = Modifier.weight(1f))
            OptionalVehicleExtrasRow(state = state, palette = palette)
        }

        Column(
            modifier = Modifier.weight(1.05f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SpeedHistoryCard(
                speedKmh = state.speedKmh,
                maxSpeedKmh = state.maxSpeedKmh,
                avgSpeedKmh = state.avgSpeedKmh,
                history = state.speedHistory,
                palette = palette,
                smoothSpeed = smoothSpeed,
                modifier = Modifier.weight(1.15f).fillMaxWidth(),
            )
            GnssSignalGrid(state = state, palette = palette, onResetPeaks = onResetPeaks, modifier = Modifier.weight(0.85f))
        }
    }
}

@Composable
private fun GnssSportClusterLayout(
    state: TelemetryState,
    smoothSpeed: State<Float>,
    speedAlertKmh: Int,
    palette: DashPalette,
    onResetPeaks: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SpeedHistoryCard(
                speedKmh = state.speedKmh,
                maxSpeedKmh = state.maxSpeedKmh,
                avgSpeedKmh = state.avgSpeedKmh,
                history = state.speedHistory,
                palette = palette,
                smoothSpeed = smoothSpeed,
                modifier = Modifier.weight(1.1f).fillMaxWidth(),
            )
            SprintMetricsRow(state = state, palette = palette, onResetPeaks = onResetPeaks, modifier = Modifier.weight(0.9f))
        }

        Box(
            modifier = Modifier
                .weight(1.35f)
                .fillMaxHeight()
                .background(palette.surface, RoundedCornerShape(24.dp))
                .border(1.dp, palette.border, RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center,
        ) {
            TachometerArc(
                rpm = state.rpm,
                speedKmh = state.speedKmh,
                gear = state.gear,
                palette = palette,
                speedAlertKmh = speedAlertKmh,
                primaryValue = state.speedKmh,
                primaryMax = 240f,
                primaryAlertStart = speedAlertKmh.toFloat(),
                smoothPrimary = smoothSpeed,
                smoothSpeed = smoothSpeed,
                footerLabel = "KM/H  •  均速 ${state.avgSpeedKmh.toInt()} km/h",
                modifier = Modifier.fillMaxSize().padding(8.dp),
            )
        }

        Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            GnssCompassCard(
                headingDeg = state.headingDeg,
                directionLabel = GpsSpeedReader.compassDirectionLabel(state.headingDeg),
                altitudeMeters = state.altitudeMeters,
                accuracyMeters = state.accuracyMeters,
                satellitesUsed = state.satellitesUsed,
                satellitesTotal = state.satellitesTotal,
                palette = palette,
                modifier = Modifier.fillMaxWidth(),
            )
            TripTelemetryRow(state = state, palette = palette, onResetPeaks = onResetPeaks, modifier = Modifier.weight(1f))
            OptionalVehicleExtrasRow(state = state, palette = palette)
        }
    }
}

@Composable
private fun SprintMetricsRow(
    state: TelemetryState,
    palette: DashPalette,
    onResetPeaks: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MetricCard(
            title = "0 - 60 km/h",
            value = (state.zeroToSixtyBestSec ?: state.zeroToSixtySec)?.let { "%.2f".format(it) } ?: "--",
            unit = "s",
            subtitle = state.zeroToSixtySec?.let { "本次 ${"%.2f".format(it)} s" } ?: "静止起步自动触发",
            palette = palette,
            modifier = Modifier.weight(1f).fillMaxHeight().clickable { onResetPeaks() },
        )
        MetricCard(
            title = "0 - 100 km/h",
            value = (state.zeroToHundredBestSec ?: state.zeroToHundredSec)?.let { "%.2f".format(it) } ?: "--",
            unit = "s",
            subtitle = state.zeroToHundredSec?.let { "本次 ${"%.2f".format(it)} s" } ?: "点击重置极值",
            palette = palette,
            modifier = Modifier.weight(1f).fillMaxHeight().clickable { onResetPeaks() },
        )
    }
}

@Composable
private fun TripTelemetryRow(
    state: TelemetryState,
    palette: DashPalette,
    onResetPeaks: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MetricCard(
            title = "本次行程",
            value = "%.2f".format(state.tripDistanceKm),
            unit = "km",
            subtitle = "行驶 ${GpsSpeedReader.formatDurationSeconds(state.tripMovingSec)}（点击清零）",
            palette = palette,
            modifier = Modifier.weight(1f).fillMaxHeight().clickable { onResetPeaks() },
        )
        MetricCard(
            title = "最高 / 平均车速",
            value = "${state.maxSpeedKmh.toInt()} / ${state.avgSpeedKmh.toInt()}",
            unit = "km/h",
            subtitle = "实时 GNSS 统计",
            palette = palette,
            modifier = Modifier.weight(1f).fillMaxHeight().clickable { onResetPeaks() },
        )
    }
}

@Composable
private fun GnssSignalGrid(
    state: TelemetryState,
    palette: DashPalette,
    onResetPeaks: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MetricCard(
            title = "海拔高度",
            value = state.altitudeMeters?.toInt()?.toString() ?: "--",
            unit = "m",
            subtitle = state.accuracyMeters?.let { "定位误差 ±${"%.1f".format(it)} m" } ?: "等待 GNSS 锁定",
            palette = palette,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        MetricCard(
            title = "本次最高车速",
            value = "${state.maxSpeedKmh.toInt()}",
            unit = "km/h",
            subtitle = "均速 ${state.avgSpeedKmh.toInt()} km/h · 点击清零",
            palette = palette,
            accent = palette.secondaryAccent,
            modifier = Modifier.weight(1f).fillMaxHeight().clickable { onResetPeaks() },
        )
    }
}

@Composable
private fun OptionalVehicleExtrasRow(state: TelemetryState, palette: DashPalette) {
    if (!state.hasTpmsPressure && state.coolantTempC == null && state.ambientTempC == null && state.odometerKm == null) {
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (state.hasTpmsPressure) {
            TpmsCard(tpms = state.tpms, palette = palette, modifier = Modifier.fillMaxWidth())
        }
        val items = buildList {
            state.coolantTempC?.let { add(Triple("冷却液水温", "${it.toInt()}", "°C")) }
            state.ambientTempC?.let { add(Triple("车外气温", "%.1f".format(it), "°C")) }
            state.odometerKm?.let { add(Triple("表显总里程", "$it", "km")) }
        }
        if (items.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items.forEach { (title, v, unit) ->
                    MetricCard(title = title, value = v, unit = unit, palette = palette, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * Classic Porsche-inspired dual analog dial layout (most popular style across 酷安 / 懂车帝 / GitHub):
 * Left = Analog RPM tachometer, Right = Analog Speedometer, Center = Gear + Boost + Temps + TPMS.
 */
@Composable
private fun PorscheClassicClusterLayout(
    state: TelemetryState,
    smoothSpeed: State<Float>,
    smoothRpm: State<Float>,
    redlineRpm: Int,
    speedAlertKmh: Int,
    palette: DashPalette,
    onResetPeaks: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val speedDisplayInt by remember(smoothSpeed) {
        derivedStateOf { smoothSpeed.value.roundToInt().coerceAtLeast(0) }
    }
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        // Left classic analog tachometer (0..8 x1000 RPM)
        Box(
            modifier = Modifier
                .weight(1.18f)
                .fillMaxHeight()
                .background(palette.surface, RoundedCornerShape(24.dp))
                .border(1.dp, palette.border, RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center,
        ) {
            ClassicAnalogDial(
                value = state.rpm.toFloat(),
                maxValue = 8000f,
                redlineStart = redlineRpm.toFloat(),
                majorStep = 1000f,
                minorSubdivisions = 4,
                labelDivisor = 1000f,
                title = "RPM ×1000",
                unit = "挡位 ${state.gear}",
                palette = palette,
                smoothValue = smoothRpm,
                modifier = Modifier.fillMaxSize().padding(4.dp),
            )
        }

        // Center telemetry column
        Column(
            modifier = Modifier.weight(0.95f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface, RoundedCornerShape(16.dp))
                    .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("当前挡位", color = palette.textMuted, fontSize = 12.sp)
                    Text(
                        text = state.gear,
                        color = palette.needleColor,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("实时车速", color = palette.textMuted, fontSize = 12.sp)
                    Text(
                        text = "$speedDisplayInt km/h",
                        color = if (state.speedKmh >= speedAlertKmh) palette.danger else palette.textPrimary,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        style = TextStyle(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
                    )
                }
            }
            BoostHistoryCard(
                boostBar = state.boostBar,
                maxBoostBar = state.maxBoostBar,
                history = state.boostHistory,
                palette = palette,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard(
                    title = "水温",
                    value = state.coolantTempC?.toInt()?.toString() ?: "--",
                    unit = "°C",
                    palette = palette,
                    accent = if ((state.coolantTempC ?: 0f) > 105f) palette.danger else palette.primaryAccent,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                MetricCard(
                    title = "油温",
                    value = state.oilTempC?.toInt()?.toString() ?: "--",
                    unit = "°C",
                    palette = palette,
                    accent = if ((state.oilTempC ?: 0f) > 118f) palette.danger else palette.warning,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
            TpmsCard(
                tpms = state.tpms,
                palette = palette,
                modifier = Modifier.fillMaxWidth().clickable { onResetPeaks() },
            )
        }

        // Right classic analog speedometer (0..260 km/h)
        Box(
            modifier = Modifier
                .weight(1.18f)
                .fillMaxHeight()
                .background(palette.surface, RoundedCornerShape(24.dp))
                .border(1.dp, palette.border, RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center,
        ) {
            ClassicAnalogDial(
                value = state.speedKmh,
                maxValue = 260f,
                redlineStart = speedAlertKmh.toFloat().coerceAtLeast(160f),
                majorStep = 20f,
                minorSubdivisions = 2,
                labelDivisor = 1f,
                title = "SPEED",
                unit = "km/h",
                palette = palette,
                smoothValue = smoothSpeed,
                modifier = Modifier.fillMaxSize().padding(4.dp),
            )
        }
    }
}

@Composable
private fun SportDashboardLayout(
    state: TelemetryState,
    smoothSpeed: State<Float>,
    smoothRpm: State<Float>,
    redlineRpm: Int,
    speedAlertKmh: Int,
    palette: DashPalette,
    onResetPeaks: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BoostHistoryCard(
                boostBar = state.boostBar,
                maxBoostBar = state.maxBoostBar,
                history = state.boostHistory,
                palette = palette,
                modifier = Modifier.weight(1.1f).fillMaxWidth(),
            )
            Row(modifier = Modifier.weight(0.9f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricCard(
                    title = "冷却液水温",
                    value = state.coolantTempC?.toInt()?.toString() ?: "--",
                    unit = "°C",
                    palette = palette,
                    accent = if ((state.coolantTempC ?: 0f) > 105f) palette.danger else palette.secondaryAccent,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                MetricCard(
                    title = "机油温度",
                    value = state.oilTempC?.toInt()?.toString() ?: "--",
                    unit = "°C",
                    palette = palette,
                    accent = if ((state.oilTempC ?: 0f) > 118f) palette.danger else palette.warning,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
            Row(modifier = Modifier.weight(0.85f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricCard(
                    title = "电瓶电压",
                    value = state.batteryVolts?.let { "%.1f".format(it) } ?: "--",
                    unit = "V",
                    palette = palette,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                MetricCard(
                    title = "油门 / 节气门",
                    value = (state.acceleratorPercent ?: state.throttlePercent)?.toInt()?.toString() ?: "--",
                    unit = "%",
                    palette = palette,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1.35f)
                .fillMaxHeight()
                .background(palette.surface, RoundedCornerShape(24.dp))
                .border(1.dp, palette.border, RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center,
        ) {
            TachometerArc(
                rpm = state.rpm,
                redlineRpm = redlineRpm,
                speedKmh = state.speedKmh,
                gear = state.gear,
                palette = palette,
                speedAlertKmh = speedAlertKmh,
                smoothPrimary = smoothRpm,
                smoothSpeed = smoothSpeed,
                modifier = Modifier.fillMaxSize().padding(8.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            TpmsCard(tpms = state.tpms, palette = palette, modifier = Modifier.fillMaxWidth())
            MetricCard(
                title = "0 - 100 km/h 加速计时",
                value = state.zeroToHundredSec?.let { "%.2f".format(it) } ?: "--",
                unit = "s",
                subtitle = state.zeroToHundredBestSec?.let { "最佳成绩 ${"%.2f".format(it)} s" } ?: "静止起步自动触发",
                palette = palette,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface, RoundedCornerShape(16.dp))
                    .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                    .clickable { onResetPeaks() }
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("本次极值（点击清零）", color = palette.textMuted, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "最高 ${state.maxSpeedKmh.toInt()} km/h  |  ${state.maxRpm} RPM",
                        color = palette.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }
    }
}

@Composable
private fun MinimalDashboardLayout(
    state: TelemetryState,
    redlineRpm: Int,
    speedAlertKmh: Int,
    palette: DashPalette,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        TachometerArc(
            rpm = state.rpm,
            redlineRpm = redlineRpm,
            speedKmh = state.speedKmh,
            gear = state.gear,
            palette = palette,
            speedAlertKmh = speedAlertKmh,
            modifier = Modifier
                .weight(1.4f)
                .fillMaxHeight()
                .background(palette.surface, RoundedCornerShape(24.dp))
                .border(1.dp, palette.border, RoundedCornerShape(24.dp)),
        )
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            MetricCard(
                title = "涡轮增压",
                value = state.boostBar?.let { "%.2f".format(it) } ?: "--",
                unit = "bar",
                palette = palette,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            MetricCard(
                title = "水温 / 油温",
                value = "${state.coolantTempC?.toInt() ?: "--"} / ${state.oilTempC?.toInt() ?: "--"}",
                unit = "°C",
                palette = palette,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            MetricCard(
                title = "环境温度 / 续航",
                value = "${state.ambientTempC?.let { "%.1f".format(it) } ?: "--"}°C  |  ${state.rangeKm ?: "--"} km",
                unit = "",
                subtitle = state.odometerKm?.let { "总里程 $it km" },
                palette = palette,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun TrackTelemetryLayout(
    state: TelemetryState,
    palette: DashPalette,
    onResetPeaks: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            MetricCard("车速 (${state.gear})", "${state.speedKmh.toInt()}", "km/h", palette,
                subtitle = "峰值 ${state.maxSpeedKmh.toInt()} km/h", modifier = Modifier.weight(1f).fillMaxHeight())
            MetricCard("发动机转速", "${state.rpm}", "RPM", palette,
                subtitle = "峰值 ${state.maxRpm} RPM", modifier = Modifier.weight(1f).fillMaxHeight())
            MetricCard("涡轮压力", state.boostBar?.let { "%.2f".format(it) } ?: "--", "bar", palette,
                subtitle = state.maxBoostBar?.let { "峰值 ${"%.2f".format(it)} bar" }, modifier = Modifier.weight(1f).fillMaxHeight())
            MetricCard("发动机负载", state.engineLoadPercent?.toInt()?.toString() ?: "--", "%", palette,
                subtitle = "油门 ${(state.acceleratorPercent ?: state.throttlePercent)?.toInt() ?: "--"}%",
                modifier = Modifier.weight(1f).fillMaxHeight())
        }
        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            MetricCard("冷却液水温", state.coolantTempC?.toInt()?.toString() ?: "--", "°C", palette,
                modifier = Modifier.weight(1f).fillMaxHeight())
            MetricCard("机油温度", state.oilTempC?.toInt()?.toString() ?: "--", "°C", palette,
                modifier = Modifier.weight(1f).fillMaxHeight())
            MetricCard("进气 / 环境", "${state.intakeTempC?.toInt() ?: "--"} / ${state.ambientTempC?.toInt() ?: "--"}", "°C", palette,
                subtitle = state.rangeKm?.let { "续航 $it km" },
                modifier = Modifier.weight(1f).fillMaxHeight())
            MetricCard("电瓶 / 0-100", state.batteryVolts?.let { "%.1fV".format(it) } ?: "--",
                state.zeroToHundredBestSec?.let { "最佳 ${"%.2f".format(it)}s" } ?: "",
                palette,
                subtitle = "点击卡片重置极值",
                modifier = Modifier.weight(1f).fillMaxHeight().clickable { onResetPeaks() })
        }
    }
}

@Composable
private fun SettingsOverlay(
    state: TelemetryState,
    themeMode: DashThemeMode,
    sourceMode: DataSourceMode,
    shiftRpm: Int,
    speedAlertKmh: Int,
    audioAlertsEnabled: Boolean,
    clusterProjectionEnabled: Boolean,
    clusterProjectionStatus: String,
    secondaryDisplays: List<ClusterPresentationHelper.DisplayInfo>,
    dimNaviStatus: String,
    probeReportPath: String?,
    probeExporting: Boolean,
    wifiHost: String,
    wifiPort: Int,
    pairedDevices: List<Pair<String, String>>,
    palette: DashPalette,
    onThemeSelected: (DashThemeMode) -> Unit,
    onSourceSelected: (DataSourceMode) -> Unit,
    onConnectObd: (String, String?) -> Unit,
    onConnectWifiObd: (String, Int) -> Unit,
    onToggleAudioAlerts: (Boolean) -> Unit,
    onToggleClusterProjection: (Boolean) -> Unit,
    onExportProbeReport: () -> Unit,
    onReadDtcs: () -> Unit,
    onUpdateShiftRpm: (Int) -> Unit,
    onUpdateSpeedAlert: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var hostInput by remember(wifiHost) { mutableStateOf(wifiHost) }
    var portInput by remember(wifiPort) { mutableStateOf(wifiPort.toString()) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .fillMaxHeight(0.92f)
                .background(palette.surface, RoundedCornerShape(22.dp))
                .border(1.dp, palette.border, RoundedCornerShape(22.dp))
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("领克03 开源车机仪表 · 本地免登录设置", color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent)) {
                    Text("关闭", color = palette.onPrimaryAccent)
                }
            }

            Text("诊断状态：${state.sourceDetail}", color = palette.textMuted, fontSize = 13.sp)
            if (state.lastLogFileName != null) {
                Text("最近 CSV 日志：Documents/Lynk03Dash/${state.lastLogFileName} (${state.logSampleCount} 条)",
                    color = palette.secondaryAccent, fontSize = 12.sp)
            }

            Text("数据源模式（领克 03 CS11_A4 默认纯 GNSS 仅显示可读数据）", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DataSourceMode.entries.chunked(3).forEach { rowModes ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowModes.forEach { mode ->
                            val selected = mode == sourceMode
                            Button(
                                onClick = { onSourceSelected(mode) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selected) palette.primaryAccent else palette.surfaceElevated,
                                ),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(mode.label, color = if (selected) palette.onPrimaryAccent else palette.textPrimary, fontSize = 13.sp)
                            }
                        }
                        repeat(3 - rowModes.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            Text("表盘风格（共 3 套白色系主题）", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DashThemeMode.entries.chunked(3).forEach { rowModes ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowModes.forEach { mode ->
                            val selected = mode == themeMode
                            Button(
                                onClick = { onThemeSelected(mode) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selected) palette.primaryAccent else palette.surfaceElevated,
                                ),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(mode.label, color = if (selected) palette.onPrimaryAccent else palette.textPrimary, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceElevated, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("车机硬件与参数接口探测日志（纯只读 · 零写入）", color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = probeReportPath?.let { "最近保存：$it" } ?: "启动时自动探测并写入 Downloads/Lynk03Dash/",
                            color = palette.textMuted,
                            fontSize = 12.sp,
                        )
                    }
                    Button(
                        onClick = onExportProbeReport,
                        enabled = !probeExporting,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
                    ) {
                        Text(if (probeExporting) "导出中…" else "立即导出探测报告", color = palette.onPrimaryAccent, fontSize = 13.sp)
                    }
                }
                Text(
                    text = "自动记录：屏幕/副屏分辨率与DPI、GNSS定位速度能力、ECARX/VHAL传感器支持清单与读数、DimNaviService只读状态、车机固件与运行日志（绝不影响原车任何功能与显示）。",
                    color = palette.textMuted,
                    fontSize = 12.sp,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceElevated, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("仪表 / 副屏投射（只读安全模式）", color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Switch(checked = clusterProjectionEnabled, onCheckedChange = onToggleClusterProjection)
                }
                Text("状态：$clusterProjectionStatus", color = palette.textMuted, fontSize = 12.sp)
                Text("DimNaviService：$dimNaviStatus", color = palette.textMuted, fontSize = 12.sp)
                Text(
                    text = if (secondaryDisplays.isEmpty()) {
                        "系统第二屏：当前未检测到车机开放的第二屏（领克 03 原厂仪表车速仍由原厂系统显示；若固件开放副屏即可自动镜像）。"
                    } else {
                        "检测到副屏：" + secondaryDisplays.joinToString("；") { "${it.name} (#${it.id}, ${it.width}x${it.height})" }
                    },
                    color = palette.textMuted,
                    fontSize = 12.sp,
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("超速 / 高温蜂鸣警示音效", color = palette.textPrimary, fontSize = 15.sp)
                Switch(checked = audioAlertsEnabled, onCheckedChange = onToggleAudioAlerts)
            }

            Text("换挡提示灯阈值：$shiftRpm RPM", color = palette.textPrimary, fontSize = 15.sp)
            Slider(
                value = shiftRpm.toFloat(),
                onValueChange = { onUpdateShiftRpm((it / 100).toInt() * 100) },
                valueRange = 3500f..7000f,
                colors = SliderDefaults.colors(thumbColor = palette.primaryAccent, activeTrackColor = palette.primaryAccent),
            )

            Text("超速警示阈值：$speedAlertKmh km/h", color = palette.textPrimary, fontSize = 15.sp)
            Slider(
                value = speedAlertKmh.toFloat(),
                onValueChange = { onUpdateSpeedAlert((it / 5).toInt() * 5) },
                valueRange = 60f..220f,
                colors = SliderDefaults.colors(thumbColor = palette.secondaryAccent, activeTrackColor = palette.secondaryAccent),
            )

            Text("Wi-Fi ELM327 TCP 连接（无线 CarPlay 占蓝牙时推荐）", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = hostInput,
                    onValueChange = { hostInput = it },
                    label = { Text("IP 地址") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f),
                )
                OutlinedTextField(
                    value = portInput,
                    onValueChange = { portInput = it.filter(Char::isDigit) },
                    label = { Text("端口") },
                    singleLine = true,
                    modifier = Modifier.weight(0.8f),
                )
                Button(
                    onClick = { onConnectWifiObd(hostInput, portInput.toIntOrNull() ?: 35000) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.secondaryAccent),
                ) {
                    Text("连接 Wi-Fi OBD", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }

            Text("已配对蓝牙设备（点击连接蓝牙 ELM327 OBD-II）", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            if (pairedDevices.isEmpty()) {
                Text("未发现已配对蓝牙设备（请在车机系统蓝牙中先配对 ELM327，或授予定位/蓝牙权限）", color = palette.textMuted, fontSize = 13.sp)
            } else {
                pairedDevices.forEach { (name, mac) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.surfaceElevated, RoundedCornerShape(10.dp))
                            .clickable { onConnectObd(mac, name) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(name, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(mac, color = palette.textMuted, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onReadDtcs) {
                    Text("只读检测 ECU 故障码", color = palette.textPrimary)
                }
                Text(
                    text = if (state.dtcCodes.isEmpty()) "故障码：无（纯只读，不清除冻结帧）" else "故障码：${state.dtcCodes.joinToString()}",
                    color = if (state.dtcCodes.isEmpty()) palette.textMuted else palette.danger,
                    fontSize = 14.sp,
                )
            }
        }
    }
}
