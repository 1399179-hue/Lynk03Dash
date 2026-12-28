package com.lynk03.dash.data

import android.content.Context
import android.os.SystemClock
import com.lynk03.dash.obd.Elm327BluetoothClient
import com.lynk03.dash.obd.Elm327Parser
import com.lynk03.dash.obd.Elm327Transport
import com.lynk03.dash.obd.Elm327WifiClient
import com.lynk03.dash.vehicle.EcarxSensorReader
import com.lynk03.dash.vehicle.GpsSpeedReader
import com.lynk03.dash.vehicle.HeadunitProbeLogger
import com.lynk03.dash.vehicle.LynkHeadUnit
import com.lynk03.dash.vehicle.VhalVehicleReader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import kotlin.math.sin

/**
 * Pure-local multi-source vehicle telemetry engine.
 * Combines ECARX AdaptAPI sensors, AOSP CarPropertyManager fallback, GNSS speed,
 * Bluetooth/Wi-Fi ELM327 OBD-II, CSV datalogger, and threshold alerts without login or cloud calls.
 */
class TelemetryRepository(context: Context) {
    private val appContext = context.applicationContext
    private val ecarx = EcarxSensorReader(appContext)
    private val vhal = VhalVehicleReader(appContext)
    private val gps = GpsSpeedReader(appContext)
    private val btObd = Elm327BluetoothClient(appContext)
    private val wifiObd = Elm327WifiClient()
    private val datalogger = CsvDatalogger(appContext)
    private val alerts = AlertCoordinator()
    private val headUnit = LynkHeadUnit.current()

    private val _state = MutableStateFlow(
        TelemetryState(
            activeSource = headUnit.displayLabel,
            sourceDetail = headUnit.summary,
        ),
    )
    val state: StateFlow<TelemetryState> = _state.asStateFlow()

    @Volatile var sourceMode: DataSourceMode = DashPreferences.loadSource(appContext)
        private set

    @Volatile var shiftRpmThreshold: Int = DashPreferences.loadShiftRpm(appContext)
    @Volatile var speedAlertThreshold: Int = DashPreferences.loadSpeedAlertKmh(appContext)
    @Volatile var audioAlertsEnabled: Boolean = DashPreferences.loadAudioAlerts(appContext)

    private var worker: ScheduledExecutorService? = null
    private var slowTick = 0
    private var demoPhase = 0.0
    private var sprintStartMs: Long? = null
    private var obdConnecting = false

    fun start() {
        if (worker != null) return
        if (sourceMode == DataSourceMode.AUTO_HEADUNIT) gps.start()
        worker = Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "lynk03-telemetry").apply { isDaemon = true }
        }.also {
            it.scheduleWithFixedDelay(::pollTick, 0, 100, TimeUnit.MILLISECONDS)
        }
    }

    fun stop() {
        worker?.shutdownNow()
        worker = null
        datalogger.stop()
        alerts.release()
        gps.stop()
        btObd.close()
        wifiObd.close()
    }

    fun setSourceMode(mode: DataSourceMode) {
        sourceMode = mode
        DashPreferences.saveSource(appContext, mode)
        HeadunitProbeLogger.record("sourceMode -> ${mode.name}")
        if (mode == DataSourceMode.AUTO_HEADUNIT) gps.start() else gps.stop()
        if (mode != DataSourceMode.OBD_BLUETOOTH) btObd.close()
        if (mode != DataSourceMode.OBD_WIFI) wifiObd.close()
    }

    fun pairedBluetoothDevices(): List<Pair<String, String>> = btObd.pairedDevices()

    fun connectObd(address: String, name: String?) {
        DashPreferences.saveObdAddress(appContext, address, name)
        setSourceMode(DataSourceMode.OBD_BLUETOOTH)
        worker?.execute {
            obdConnecting = true
            _state.value = _state.value.copy(
                activeSource = "正在连接蓝牙 OBD-II",
                sourceDetail = name ?: address,
                connected = false,
            )
            val ok = btObd.connect(address)
            obdConnecting = false
            if (!ok) {
                _state.value = _state.value.copy(
                    activeSource = "蓝牙 OBD 连接失败",
                    sourceDetail = "请确认 ${name ?: address} 已插好且车机蓝牙已配对",
                    connected = false,
                )
            }
        }
    }

    fun connectWifiObd(host: String, port: Int) {
        DashPreferences.saveWifiObd(appContext, host, port)
        setSourceMode(DataSourceMode.OBD_WIFI)
        worker?.execute {
            obdConnecting = true
            _state.value = _state.value.copy(
                activeSource = "正在连接 Wi-Fi OBD-II",
                sourceDetail = "$host:$port",
                connected = false,
            )
            val ok = wifiObd.connect(host, port)
            obdConnecting = false
            if (!ok) {
                _state.value = _state.value.copy(
                    activeSource = "Wi-Fi OBD 连接失败",
                    sourceDetail = "请确认车机已连接 OBD Wi-Fi 并检查 $host:$port",
                    connected = false,
                )
            }
        }
    }

    fun toggleRecording() {
        worker?.execute {
            datalogger.toggle()
            _state.value = _state.value.copy(
                isRecording = datalogger.isRecording,
                logSampleCount = datalogger.sampleCount,
                lastLogFileName = datalogger.currentFileName,
            )
        }
    }

    fun readDtcs() {
        worker?.execute {
            val transport = activeObdTransport() ?: return@execute
            val raw = transport.sendCommand("03", timeoutMs = 1200)
            val codes = raw?.let(Elm327Parser::parseDtcs).orEmpty()
            _state.value = _state.value.copy(dtcCodes = codes)
        }
    }

    fun resetPeaks() {
        sprintStartMs = null
        _state.value = _state.value.copy(
            maxSpeedKmh = 0f,
            maxRpm = 0,
            maxBoostBar = null,
            zeroToHundredSec = null,
            zeroToHundredBestSec = null,
        )
    }

    private fun activeObdTransport(): Elm327Transport? = when (sourceMode) {
        DataSourceMode.OBD_BLUETOOTH -> btObd
        DataSourceMode.OBD_WIFI -> wifiObd
        else -> null
    }

    private fun pollTick() {
        val rawNext = when (sourceMode) {
            DataSourceMode.AUTO_HEADUNIT -> pollHeadUnit()
            DataSourceMode.OBD_BLUETOOTH -> pollBluetoothObd()
            DataSourceMode.OBD_WIFI -> pollWifiObd()
            DataSourceMode.DEMO -> pollDemo()
        }
        val withStats = withPeaksAndHistory(_state.value, rawNext)
        val alertStatus = alerts.evaluate(
            state = withStats,
            speedAlertKmh = speedAlertThreshold,
            shiftRpm = shiftRpmThreshold,
            audioEnabled = audioAlertsEnabled && sourceMode != DataSourceMode.DEMO,
        )
        if (datalogger.isRecording) {
            datalogger.record(withStats)
        }
        if (rawNext.activeSource != _state.value.activeSource) {
            HeadunitProbeLogger.record("activeSource=${rawNext.activeSource} detail=${rawNext.sourceDetail}")
        }
        _state.value = withStats.copy(
            activeWarning = alertStatus.bannerMessage,
            isRecording = datalogger.isRecording,
            logSampleCount = datalogger.sampleCount,
            lastLogFileName = datalogger.currentFileName,
        )
    }

    private fun pollHeadUnit(): TelemetryState {
        val prev = _state.value
        val ecarxSnap = ecarx.read()
        val vhalSnap = vhal.read()
        val gpsSpeed = gps.latestSpeedKmh()

        val speed = ecarxSnap.speedKmh ?: vhalSnap.speedKmh ?: gpsSpeed ?: 0f
        val rpm = ecarxSnap.rpm ?: vhalSnap.rpm ?: 0
        val gear = ecarxSnap.gear ?: vhalSnap.gear ?: if (speed > 2f) "D" else "P"
        val speedSource = when {
            ecarxSnap.speedKmh != null -> "ECARX 车速"
            vhalSnap.speedKmh != null -> "VHAL 车速"
            gpsSpeed != null -> "GNSS GPS 车速"
            else -> "等待车速信号"
        }
        val detail = "${headUnit.displayLabel} | ${ecarxSnap.diagnostic} | " +
            "VHAL=${if (vhalSnap.available) "可用" else "无"} | GPS=${if (gps.hasGpsProvider()) "可用" else "无"}"

        return prev.copy(
            speedKmh = speed,
            rpm = rpm,
            gear = gear,
            coolantTempC = ecarxSnap.coolantTempC ?: prev.coolantTempC,
            ambientTempC = ecarxSnap.ambientTempC ?: vhalSnap.ambientTempC ?: prev.ambientTempC,
            rangeKm = ecarxSnap.rangeKm ?: vhalSnap.rangeKm ?: prev.rangeKm,
            odometerKm = ecarxSnap.odometerKm ?: vhalSnap.odometerKm ?: prev.odometerKm,
            fuelPercent = ecarxSnap.fuelPercent ?: prev.fuelPercent,
            acceleratorPercent = ecarxSnap.acceleratorPercent ?: prev.acceleratorPercent,
            driveMode = ecarxSnap.driveMode ?: prev.driveMode,
            tpms = ecarxSnap.tpms ?: prev.tpms,
            isNightMode = ecarxSnap.isNightMode ?: prev.isNightMode,
            activeSource = speedSource,
            sourceDetail = detail,
            connected = ecarxSnap.available || vhalSnap.available || gpsSpeed != null,
        )
    }

    private fun pollBluetoothObd(): TelemetryState {
        val prev = _state.value
        if (obdConnecting) return prev
        val saved = DashPreferences.loadObdAddress(appContext)
        if (btObd.endpointLabel == null) {
            val mac = saved.first
            if (mac != null) connectObd(mac, saved.second)
            return prev.copy(
                activeSource = "未连接蓝牙 OBD-II",
                sourceDetail = "请在右上角设置中选择已配对的 ELM327 蓝牙适配器",
                connected = false,
            )
        }
        return pollObdWithHeadUnitOverlay(btObd, "蓝牙 OBD-II (${saved.second ?: btObd.endpointLabel})")
    }

    private fun pollWifiObd(): TelemetryState {
        val prev = _state.value
        if (obdConnecting) return prev
        val (host, port) = DashPreferences.loadWifiObd(appContext)
        if (wifiObd.endpointLabel == null) {
            connectWifiObd(host, port)
            return prev.copy(
                activeSource = "未连接 Wi-Fi OBD-II",
                sourceDetail = "正在尝试 $host:$port",
                connected = false,
            )
        }
        return pollObdWithHeadUnitOverlay(wifiObd, "Wi-Fi OBD-II ($host:$port)")
    }

    private fun pollObdWithHeadUnitOverlay(transport: Elm327Transport, label: String): TelemetryState {
        val prev = _state.value
        val rpm = transport.sendCommand("010C")?.let(Elm327Parser::parseRpm) ?: prev.rpm
        val speed = transport.sendCommand("010D")?.let(Elm327Parser::parseSpeedKmh) ?: prev.speedKmh
        val boost = transport.sendCommand("010B")?.let(Elm327Parser::parseBoostBar) ?: prev.boostBar
        val throttle = transport.sendCommand("0111")?.let(Elm327Parser::parseThrottlePercent) ?: prev.throttlePercent
        val ecarxSnap = ecarx.read()

        var coolant = prev.coolantTempC
        var oil = prev.oilTempC
        var intake = prev.intakeTempC
        var load = prev.engineLoadPercent
        var volts = prev.batteryVolts

        if (slowTick++ % 8 == 0) {
            transport.sendCommand("0105")?.let(Elm327Parser::parseCoolantTempC)?.let { coolant = it }
            transport.sendCommand("015C")?.let(Elm327Parser::parseOilTempC)?.let { oil = it }
            transport.sendCommand("010F")?.let(Elm327Parser::parseIntakeTempC)?.let { intake = it }
            transport.sendCommand("0104")?.let(Elm327Parser::parseEngineLoadPercent)?.let { load = it }
            transport.sendCommand("0142")?.let(Elm327Parser::parseBatteryVolts)?.let { volts = it }
        }

        return prev.copy(
            speedKmh = speed,
            rpm = rpm,
            gear = ecarxSnap.gear ?: if (speed > 2f) "D" else "P",
            boostBar = boost,
            coolantTempC = coolant ?: ecarxSnap.coolantTempC,
            oilTempC = oil,
            intakeTempC = intake,
            throttlePercent = throttle,
            acceleratorPercent = ecarxSnap.acceleratorPercent ?: throttle,
            engineLoadPercent = load,
            batteryVolts = volts,
            ambientTempC = ecarxSnap.ambientTempC ?: prev.ambientTempC,
            rangeKm = ecarxSnap.rangeKm ?: prev.rangeKm,
            odometerKm = ecarxSnap.odometerKm ?: prev.odometerKm,
            fuelPercent = ecarxSnap.fuelPercent ?: prev.fuelPercent,
            driveMode = ecarxSnap.driveMode ?: prev.driveMode,
            tpms = ecarxSnap.tpms ?: prev.tpms,
            isNightMode = ecarxSnap.isNightMode ?: prev.isNightMode,
            activeSource = "ELM327 OBD-II",
            sourceDetail = "$label | 原车TPMS=${if (ecarxSnap.tpms != null) "正常" else "未读到"}",
            connected = transport.endpointLabel != null,
        )
    }

    private fun pollDemo(): TelemetryState {
        demoPhase += 0.08
        val wave = ((sin(demoPhase) + 1.0) / 2.0).toFloat()
        val speed = (wave * 118f).coerceIn(0f, 160f)
        val gearIndex = when {
            speed < 2f -> 0
            speed < 25f -> 1
            speed < 48f -> 2
            speed < 75f -> 3
            speed < 105f -> 4
            else -> 5
        }
        val rpm = if (gearIndex == 0) 780 else (1600 + ((speed % 26f) / 26f) * 4600f).toInt()
        val boost = if (rpm < 1500) -0.45f else (-0.2f + (rpm - 1500) / 4800f * 1.38f)
        val prev = _state.value
        return prev.copy(
            speedKmh = speed,
            rpm = rpm,
            gear = if (gearIndex == 0) "P" else "M$gearIndex",
            boostBar = boost,
            coolantTempC = 89f,
            oilTempC = 96f,
            intakeTempC = 34f,
            throttlePercent = (12f + wave * 76f),
            acceleratorPercent = (10f + wave * 78f),
            engineLoadPercent = (24f + wave * 64f),
            batteryVolts = 14.1f,
            ambientTempC = 22.5f,
            rangeKm = 468,
            odometerKm = 12840,
            fuelPercent = 68f,
            driveMode = "赛道",
            tpms = TpmsReadings(2.4f, 2.4f, 2.3f, 2.3f),
            activeSource = "离线演示模式",
            sourceDetail = "${headUnit.displayLabel} | 模拟领克03 2.0T 工况",
            connected = true,
        )
    }

    private fun withPeaksAndHistory(prev: TelemetryState, next: TelemetryState): TelemetryState {
        val now = SystemClock.elapsedRealtime()
        var currentSprint = prev.zeroToHundredSec
        var bestSprint = prev.zeroToHundredBestSec
        if (next.speedKmh < 1.5f) {
            sprintStartMs = null
        } else {
            if (sprintStartMs == null && prev.speedKmh < 3f) {
                sprintStartMs = now
            }
            val started = sprintStartMs
            if (started != null && next.speedKmh >= 100f && prev.speedKmh < 100f) {
                val sec = (now - started) / 1000f
                currentSprint = sec
                bestSprint = if (bestSprint == null) sec else minOf(bestSprint, sec)
                sprintStartMs = null
            }
        }

        val maxBoost = listOfNotNull(prev.maxBoostBar, next.boostBar).maxOrNull()
        val boostHist = next.boostBar?.let { (prev.boostHistory + it).takeLast(40) } ?: prev.boostHistory
        val rpmHist = (prev.rpmHistory + next.rpm).takeLast(40)

        return next.copy(
            maxSpeedKmh = maxOf(prev.maxSpeedKmh, next.speedKmh),
            maxRpm = maxOf(prev.maxRpm, next.rpm),
            maxBoostBar = maxBoost,
            zeroToHundredSec = currentSprint,
            zeroToHundredBestSec = bestSprint,
            boostHistory = boostHist,
            rpmHistory = rpmHist,
        )
    }
}
