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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lynk03.dash.data.DashThemeMode
import com.lynk03.dash.data.DataSourceMode
import com.lynk03.dash.data.TelemetryState
import com.lynk03.dash.ui.components.BoostHistoryCard
import com.lynk03.dash.ui.components.MetricCard
import com.lynk03.dash.ui.components.ShiftLightBar
import com.lynk03.dash.ui.components.TachometerArc
import com.lynk03.dash.ui.components.TpmsCard
import com.lynk03.dash.ui.theme.DashPalette
import com.lynk03.dash.ui.theme.paletteFor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardRoot(
    state: TelemetryState,
    themeMode: DashThemeMode,
    sourceMode: DataSourceMode,
    shiftRpm: Int,
    redlineRpm: Int,
    speedAlertKmh: Int,
    pairedDevices: List<Pair<String, String>>,
    onThemeSelected: (DashThemeMode) -> Unit,
    onSourceSelected: (DataSourceMode) -> Unit,
    onConnectObd: (String, String?) -> Unit,
    onReadDtcs: () -> Unit,
    onClearDtcs: () -> Unit,
    onResetPeaks: () -> Unit,
    onUpdateShiftRpm: (Int) -> Unit,
    onUpdateSpeedAlert: (Int) -> Unit,
    onRefreshDevices: () -> Unit,
) {
    val palette = paletteFor(themeMode)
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
                onCycleTheme = {
                    val entries = DashThemeMode.entries
                    onThemeSelected(entries[(entries.indexOf(themeMode) + 1) % entries.size])
                },
                onOpenSettings = {
                    onRefreshDevices()
                    settingsOpen = true
                },
            )
            Spacer(Modifier.height(10.dp))
            ShiftLightBar(
                rpm = state.rpm,
                shiftRpm = shiftRpm,
                redlineRpm = redlineRpm,
                palette = palette,
            )
            Spacer(Modifier.height(14.dp))

            when (themeMode) {
                DashThemeMode.LYNK_SPORT -> SportDashboardLayout(
                    state = state,
                    redlineRpm = redlineRpm,
                    speedAlertKmh = speedAlertKmh,
                    palette = palette,
                    onResetPeaks = onResetPeaks,
                    modifier = Modifier.weight(1f),
                )
                DashThemeMode.NORDIC_MINIMAL -> MinimalDashboardLayout(
                    state = state,
                    redlineRpm = redlineRpm,
                    speedAlertKmh = speedAlertKmh,
                    palette = palette,
                    modifier = Modifier.weight(1f),
                )
                DashThemeMode.TRACK_TELEMETRY -> TrackTelemetryLayout(
                    state = state,
                    palette = palette,
                    onResetPeaks = onResetPeaks,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (settingsOpen) {
            SettingsOverlay(
                state = state,
                themeMode = themeMode,
                sourceMode = sourceMode,
                shiftRpm = shiftRpm,
                speedAlertKmh = speedAlertKmh,
                pairedDevices = pairedDevices,
                palette = palette,
                onThemeSelected = onThemeSelected,
                onSourceSelected = onSourceSelected,
                onConnectObd = onConnectObd,
                onReadDtcs = onReadDtcs,
                onClearDtcs = onClearDtcs,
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
    onCycleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val timeText = remember(state.rpm, state.speedKmh) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .background(palette.surface, RoundedCornerShape(10.dp))
                    .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "LYNK & CO 03  •  CS11_A4",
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
                Text(text = state.activeSource, color = palette.textMuted, fontSize = 13.sp)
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
            OutlinedButton(onClick = onCycleTheme) {
                Text("表盘：${themeMode.label}", color = palette.textPrimary, fontSize = 13.sp)
            }
            Button(
                onClick = onOpenSettings,
                colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
            ) {
                Text("数据源 / 设置", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SportDashboardLayout(
    state: TelemetryState,
    redlineRpm: Int,
    speedAlertKmh: Int,
    palette: DashPalette,
    onResetPeaks: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        // Left telemetry column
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
                    title = "节气门开度",
                    value = state.throttlePercent?.toInt()?.toString() ?: "--",
                    unit = "%",
                    palette = palette,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }

        // Center Hero Tachometer + Speedometer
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
                modifier = Modifier.fillMaxSize().padding(8.dp),
            )
        }

        // Right column: TPMS + Sprint + Peaks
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
                subtitle = "节气门 ${state.throttlePercent?.toInt() ?: "--"}%", modifier = Modifier.weight(1f).fillMaxHeight())
        }
        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            MetricCard("冷却液水温", state.coolantTempC?.toInt()?.toString() ?: "--", "°C", palette,
                modifier = Modifier.weight(1f).fillMaxHeight())
            MetricCard("机油温度", state.oilTempC?.toInt()?.toString() ?: "--", "°C", palette,
                modifier = Modifier.weight(1f).fillMaxHeight())
            MetricCard("进气温度", state.intakeTempC?.toInt()?.toString() ?: "--", "°C", palette,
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
    pairedDevices: List<Pair<String, String>>,
    palette: DashPalette,
    onThemeSelected: (DashThemeMode) -> Unit,
    onSourceSelected: (DataSourceMode) -> Unit,
    onConnectObd: (String, String?) -> Unit,
    onReadDtcs: () -> Unit,
    onClearDtcs: () -> Unit,
    onUpdateShiftRpm: (Int) -> Unit,
    onUpdateSpeedAlert: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.84f)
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
                    Text("关闭", color = Color.White)
                }
            }

            Text("诊断状态：${state.sourceDetail}", color = palette.textMuted, fontSize = 13.sp)

            Text("数据源模式", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DataSourceMode.entries.forEach { mode ->
                    val selected = mode == sourceMode
                    Button(
                        onClick = { onSourceSelected(mode) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selected) palette.primaryAccent else palette.surfaceElevated,
                        ),
                    ) {
                        Text(mode.label, color = palette.textPrimary, fontSize = 13.sp)
                    }
                }
            }

            Text("表盘风格", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DashThemeMode.entries.forEach { mode ->
                    val selected = mode == themeMode
                    Button(
                        onClick = { onThemeSelected(mode) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selected) palette.secondaryAccent else palette.surfaceElevated,
                        ),
                    ) {
                        Text(mode.label, color = if (selected) Color.Black else palette.textPrimary, fontSize = 13.sp)
                    }
                }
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

            Text("已配对蓝牙设备（点击连接 ELM327 OBD-II）", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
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
                    Text("读取 ECU 故障码", color = palette.textPrimary)
                }
                OutlinedButton(onClick = onClearDtcs) {
                    Text("清除故障码", color = palette.warning)
                }
                Text(
                    text = if (state.dtcCodes.isEmpty()) "故障码：无" else "故障码：${state.dtcCodes.joinToString()}",
                    color = if (state.dtcCodes.isEmpty()) palette.textMuted else palette.danger,
                    fontSize = 14.sp,
                )
            }
        }
    }
}
