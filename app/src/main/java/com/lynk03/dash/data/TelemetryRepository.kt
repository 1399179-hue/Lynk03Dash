package com.lynk03.dash.data

import android.content.Context
import android.os.BatteryManager
import android.os.SystemClock
import com.lynk03.dash.obd.Elm327BluetoothClient
import com.lynk03.dash.obd.Elm327Parser
import com.lynk03.dash.vehicle.EcarxSensorReader
import com.lynk03.dash.vehicle.GpsSpeedReader
import com.lynk03.dash.vehicle.LynkHeadUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import kotlin.math.sin

/**
 * Pure-local multi-source vehicle telemetry engine.
 * Combines ECARX head-unit sensors, GNSS speed fallback, Bluetooth ELM327 OBD-II, or offline demo mode.
 */
class TelemetryRepository(context: Context) {
    private val appContext = context.applicationContext
    private val ecarx = EcarxSensorReader(appContext)
    private val gps = GpsSpeedReader(appContext)
    private val obd = Elm327BluetoothClient(appContext)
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
        gps.stop()
        obd.close()
    }

    fun setSourceMode(mode: DataSourceMode) {
        sourceMode = mode
        DashPreferences.saveSource(appContext, mode)
        if (mode == DataSourceMode.AUTO_HEADUNIT) gps.start() else gps.stop()
        if (mode != DataSourceMode.OBD_BLUETOOTH) obd.close()
    }

    fun pairedBluetoothDevices(): List<Pair<String, String>> = obd.pairedDevices()

    fun connectObd(address: String, name: String?) {
        DashPreferences.saveObdAddress(appContext, address, name)
        setSourceMode(DataSourceMode.OBD_BLUETOOTH)
        worker?.execute {
            obdConnecting = true
            _state.value = _state.value.copy(
                activeSource = "正在连接 OBD-II",
                sourceDetail = name ?: address,
                connected = false,
            )
            val ok = obd.connect(address)
            obdConnecting = false
            if (!ok) {
                _state.value = _state.value.copy(
                    activeSource = "OBD 连接失败",
                    sourceDetail = "请确认 ${name ?: address} 已插好且车机蓝牙已配对",
                    connected = false,
                )
            }
        }
    }

    fun readDtcs() {
        worker?.execute {
            val raw = obd.sendCommand("03", timeoutMs = 1200)
            val codes = raw?.let(Elm327Parser::parseDtcs).orEmpty()
            _state.value = _state.value.copy(dtcCodes = codes)
        }
    }

    fun clearDtcs() {
        worker?.execute {
            obd.sendCommand("04", timeoutMs = 1200)
            _state.value = _state.value.copy(dtcCodes = emptyList())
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

    private fun pollTick() {
        val next = when (sourceMode) {
            DataSourceMode.AUTO_HEADUNIT -> pollHeadUnit()
            DataSourceMode.OBD_BLUETOOTH -> pollObd()
            DataSourceMode.DEMO -> pollDemo()
        }
        _state.value = withPeaksAndHistory(_state.value, next)
    }

    private fun pollHeadUnit(): TelemetryState {
        val prev = _state.value
        val snap = ecarx.read()
        val gpsSpeed = gps.latestSpeedKmh()
        val speed = snap.speedKmh ?: gpsSpeed ?: 0f
        val speedSource = when {
            snap.speedKmh != null -> "ECARX 车速"
            gpsSpeed != null -> "GNSS GPS 车速"
            else -> "等待车速信号"
        }
        val detail = "${headUnit.displayLabel} | ${snap.diagnostic} | GPS=${if (gps.hasGpsProvider()) "可用" else "无"}"
        return prev.copy(
            speedKmh = speed,
            rpm = snap.rpm ?: 0,
            gear = snap.gear ?: if (speed > 2f) "D" else "P",
            ambientTempC = snap.ambientTempC,
            batteryVolts = readAndroidVoltage(),
            activeSource = speedSource,
            sourceDetail = detail,
            connected = snap.available || gpsSpeed != null,
        )
    }

    private fun pollObd(): TelemetryState {
        val prev = _state.value
        if (obdConnecting) return prev
        val saved = DashPreferences.loadObdAddress(appContext)
        if (obd.connectedAddress == null) {
            val mac = saved.first
            if (mac != null) {
                connectObd(mac, saved.second)
            }
            return prev.copy(
                activeSource = "未连接 OBD-II",
                sourceDetail = "请在右上角设置中选择已配对的 ELM327 蓝牙适配器",
                connected = false,
            )
        }

        val rpm = obd.sendCommand("010C")?.let(Elm327Parser::parseRpm) ?: prev.rpm
        val speed = obd.sendCommand("010D")?.let(Elm327Parser::parseSpeedKmh) ?: prev.speedKmh
        val boost = obd.sendCommand("010B")?.let(Elm327Parser::parseBoostBar) ?: prev.boostBar
        val throttle = obd.sendCommand("0111")?.let(Elm327Parser::parseThrottlePercent) ?: prev.throttlePercent
        val ecarxGear = ecarx.read().gear

        var coolant = prev.coolantTempC
        var oil = prev.oilTempC
        var intake = prev.intakeTempC
        var load = prev.engineLoadPercent
        var volts = prev.batteryVolts

        if (slowTick++ % 8 == 0) {
            obd.sendCommand("0105")?.let(Elm327Parser::parseCoolantTempC)?.let { coolant = it }
            obd.sendCommand("015C")?.let(Elm327Parser::parseOilTempC)?.let { oil = it }
            obd.sendCommand("010F")?.let(Elm327Parser::parseIntakeTempC)?.let { intake = it }
            obd.sendCommand("0104")?.let(Elm327Parser::parseEngineLoadPercent)?.let { load = it }
            obd.sendCommand("0142")?.let(Elm327Parser::parseBatteryVolts)?.let { volts = it }
        }

        return prev.copy(
            speedKmh = speed,
            rpm = rpm,
            gear = ecarxGear ?: if (speed > 2f) "D" else "P",
            boostBar = boost,
            coolantTempC = coolant,
            oilTempC = oil,
            intakeTempC = intake,
            throttlePercent = throttle,
            engineLoadPercent = load,
            batteryVolts = volts,
            activeSource = "ELM327 OBD-II",
            sourceDetail = "已连接 ${saved.second ?: obd.connectedAddress}",
            connected = obd.connectedAddress != null,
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
            engineLoadPercent = (24f + wave * 64f),
            batteryVolts = 14.1f,
            ambientTempC = 22.5f,
            rangeKm = 468,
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

    private fun readAndroidVoltage(): Float? {
        val bm = appContext.getSystemService(BatteryManager::class.java) ?: return null
        val mv = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        return if (mv == Int.MIN_VALUE) null else null
    }
}
