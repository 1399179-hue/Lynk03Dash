package com.lynk03.dash.vehicle

import android.content.Context
import android.os.SystemClock
import com.lynk03.dash.data.TpmsReadings

/**
 * Reflection reader for Geely / Lynk ECARX AdaptAPI (`Car`, `ISensor`, `ICarFunction`, `TPMS`, `Device`).
 * Safe on devices without the vendor framework: every reflection call is guarded.
 */
class EcarxSensorReader(context: Context) {
    private val appContext = context.applicationContext
    private var carInstance: Any? = null
    private var sensorManager: Any? = null
    private var carFunction: Any? = null
    private var tpmsManager: Any? = null
    private var dayNightManager: Any? = null
    private var lastCarAttemptMs = 0L
    private var lastTpmsAttemptMs = 0L
    private var lastDeviceAttemptMs = 0L
    private var speedSupported: Boolean? = null
    private var ipkSpeedSupported: Boolean? = null
    private var rpmSupported: Boolean? = null
    @Volatile private var permissionDenied = false
    private var lastError: String? = null

    data class Snapshot(
        val available: Boolean,
        val speedKmh: Float? = null,
        val rpm: Int? = null,
        val gear: String? = null,
        val coolantTempC: Float? = null,
        val ambientTempC: Float? = null,
        val rangeKm: Int? = null,
        val odometerKm: Int? = null,
        val fuelPercent: Float? = null,
        val acceleratorPercent: Float? = null,
        val driveMode: String? = null,
        val tpms: TpmsReadings? = null,
        val isNightMode: Boolean? = null,
        val diagnostic: String = "",
    )

    fun isPresent(): Boolean = runCatching {
        Class.forName(CAR_CLASS)
        Class.forName(SENSOR_CLASS)
    }.isSuccess

    fun read(): Snapshot {
        if (!isPresent()) {
            return Snapshot(available = false, diagnostic = "ECARX AdaptAPI 不存在")
        }
        if (permissionDenied) {
            return Snapshot(available = false, diagnostic = "ECARX 传感器需系统签名，已切换 GNSS")
        }
        val manager = ensureSensorManager() ?: return Snapshot(
            available = false,
            diagnostic = if (permissionDenied) "ECARX 传感器需系统签名，已切换 GNSS" else "ECARX Car.create 未就绪 (${lastError ?: "等待重连"})",
        )
        val gear = readEvent(manager, SENSOR_TYPE_GEAR)?.let(::decodeGear)
        val ipkSpeed = if (isSupported(manager, SENSOR_TYPE_CAR_SPEED_FROM_IPK, ipkSpeedSupported) { ipkSpeedSupported = it }) {
            readLatestFloat(manager, SENSOR_TYPE_CAR_SPEED_FROM_IPK)?.takeIf { it.isFinite() && it in 0f..320f }
        } else null
        val rawSpeedMs = if (ipkSpeed == null && isSupported(manager, SENSOR_TYPE_CAR_SPEED, speedSupported) { speedSupported = it }) {
            readLatestFloat(manager, SENSOR_TYPE_CAR_SPEED)?.takeIf { it.isFinite() && it in 0f..90f }
        } else null
        val speedKmh = ipkSpeed ?: rawSpeedMs?.times(3.6f)

        val rpm = if (isSupported(manager, SENSOR_TYPE_RPM, rpmSupported) { rpmSupported = it }) {
            readLatestFloat(manager, SENSOR_TYPE_RPM)?.takeIf { it.isFinite() && it in 0f..10000f }?.toInt()
        } else null
        val coolant = readLatestFloat(manager, SENSOR_TYPE_ENGINE_COOLANT_TEMPERATURE)
            ?.takeIf { it.isFinite() && it in -40f..160f }
        val ambient = readLatestFloat(manager, SENSOR_TYPE_TEMPERATURE_AMBIENT)
            ?.takeIf { it.isFinite() && it in -50f..80f }
        val rangeKm = readLatestFloat(manager, SENSOR_TYPE_ENDURANCE_MILEAGE)
            ?.let(VhalVehicleReader::normalizeRangeKm)
        val odometerKm = readLatestFloat(manager, SENSOR_TYPE_ODOMETER)
            ?.takeIf { it.isFinite() && it > 0f && it <= 2_000_000f }
            ?.toInt()
        val fuel = readLatestFloat(manager, SENSOR_TYPE_FUEL_LEVEL)
            ?.let(::normalizeFuelPercent)
        val accel = readLatestFloat(manager, SENSOR_TYPE_ACCELERATOR_DEPTH)
            ?.takeIf { it.isFinite() && it in 0f..100f }
        val driveMode = readDriveMode()
        val tpms = readTpms()
        val isNight = readDayNight()

        val diag = buildString {
            append("ECARX 已连接")
            append(" | speed=${if (ipkSpeedSupported == true || speedSupported == true) "支持" else "不支持/未授权"}")
            append(" | rpm=${if (rpmSupported == true) "支持" else "不支持"}")
            if (gear != null) append(" | gear=$gear")
            if (driveMode != null) append(" | mode=$driveMode")
        }
        return Snapshot(
            available = speedKmh != null || gear != null || rpm != null || tpms != null,
            speedKmh = speedKmh,
            rpm = rpm,
            gear = gear,
            coolantTempC = coolant,
            ambientTempC = ambient,
            rangeKm = rangeKm,
            odometerKm = odometerKm,
            fuelPercent = fuel,
            acceleratorPercent = accel,
            driveMode = driveMode,
            tpms = tpms,
            isNightMode = isNight,
            diagnostic = diag,
        )
    }

    private fun ensureSensorManager(): Any? {
        if (permissionDenied) return null
        sensorManager?.let { return it }
        val now = SystemClock.elapsedRealtime()
        if (lastCarAttemptMs != 0L && now - lastCarAttemptMs < RETRY_INTERVAL_MS) return null
        lastCarAttemptMs = now
        return runCatching {
            val car = carInstance ?: Class.forName(CAR_CLASS)
                .getMethod("create", Context::class.java)
                .invoke(null, appContext)
                .also { carInstance = it }
            val iCarClass = Class.forName(ICAR_CLASS)
            carFunction = runCatching { iCarClass.getMethod("getICarFunction").invoke(car) }.getOrNull()
            iCarClass.getMethod("getSensorManager").invoke(car)
        }.onSuccess {
            sensorManager = it
            lastError = null
        }.onFailure { error ->
            lastError = (error.cause ?: error).javaClass.simpleName
            if (isPermissionFailure(error)) permissionDenied = true
        }.getOrNull()
    }

    private fun readDriveMode(): String? {
        val fn = carFunction ?: return null
        val raw = runCatching {
            fn.javaClass.methods.firstOrNull {
                it.name == "getFunctionValue" && it.parameterTypes.size == 2
            }?.invoke(fn, FUNC_DRIVE_MODE_SELECT, DRIVE_MODE_ZONE) as? Int
                ?: fn.javaClass.methods.firstOrNull {
                    it.name == "getFunctionValue" && it.parameterTypes.size == 1
                }?.invoke(fn, FUNC_DRIVE_MODE_SELECT) as? Int
        }.getOrNull() ?: return null
        return decodeDriveMode(raw)
    }

    private fun readTpms(): TpmsReadings? {
        val manager = ensureTpmsManager() ?: return null
        val getState = manager.javaClass.methods.firstOrNull {
            it.name == "getTireState" && it.parameterTypes.size == 1
        } ?: return null

        fun readBar(pos: Int): Float? {
            val state = runCatching { getState.invoke(manager, pos) }.getOrNull() ?: return null
            val raw = runCatching {
                state.javaClass.methods.firstOrNull {
                    it.name == "getPressure" && it.parameterTypes.isEmpty()
                }?.invoke(state) as? Float
            }.getOrNull()
            return validPressureBar(raw)
        }

        val fl = readBar(1)
        val fr = readBar(3)
        val rl = readBar(2)
        val rr = readBar(4)
        if (fl == null && fr == null && rl == null && rr == null) return null
        return TpmsReadings(fl, fr, rl, rr)
    }

    private fun ensureTpmsManager(): Any? {
        tpmsManager?.let { return it }
        val now = SystemClock.elapsedRealtime()
        if (lastTpmsAttemptMs != 0L && now - lastTpmsAttemptMs < RETRY_INTERVAL_MS * 3) return null
        lastTpmsAttemptMs = now
        return runCatching {
            val cls = Class.forName(TPMS_CLASS)
            val inst = cls.getMethod("create", Context::class.java).invoke(null, appContext)
            runCatching { inst?.javaClass?.getMethod("connect")?.invoke(inst) }
            inst
        }.getOrNull()?.also { tpmsManager = it }
    }

    private fun readDayNight(): Boolean? {
        val manager = ensureDayNightManager() ?: return null
        val value = runCatching {
            manager.javaClass.getMethod("getDayNight").invoke(manager) as? Int
        }.getOrNull() ?: return null
        return when (value) {
            2 -> true
            1 -> false
            else -> null
        }
    }

    private fun ensureDayNightManager(): Any? {
        dayNightManager?.let { return it }
        val now = SystemClock.elapsedRealtime()
        if (lastDeviceAttemptMs != 0L && now - lastDeviceAttemptMs < RETRY_INTERVAL_MS * 3) return null
        lastDeviceAttemptMs = now
        return runCatching {
            val device = Class.forName(DEVICE_CLASS)
                .getMethod("create", Context::class.java)
                .invoke(null, appContext)
            device?.javaClass?.getMethod("getDayNightMode")?.invoke(device)
        }.getOrNull()?.also { dayNightManager = it }
    }

    private fun isSupported(manager: Any, sensorType: Int, cached: Boolean?, update: (Boolean) -> Unit): Boolean {
        if (cached == true) return true
        val status = runCatching {
            Class.forName(SENSOR_CLASS)
                .getMethod("isSensorSupported", Int::class.javaPrimitiveType)
                .invoke(manager, sensorType)
                ?.toString()
        }.getOrNull()
        val ok = status != null && !status.equals("notavailable", true) && !status.equals("error", true)
        update(ok)
        return ok
    }

    private fun readEvent(manager: Any, sensorType: Int): Int? = runCatching {
        Class.forName(SENSOR_CLASS)
            .getMethod("getSensorEvent", Int::class.javaPrimitiveType)
            .invoke(manager, sensorType) as? Int
    }.getOrNull()

    private fun readLatestFloat(manager: Any, sensorType: Int): Float? = runCatching {
        Class.forName(SENSOR_CLASS)
            .getMethod("getSensorLatestValue", Int::class.javaPrimitiveType)
            .invoke(manager, sensorType) as? Float
    }.getOrNull()

    companion object {
        private const val CAR_CLASS = "com.ecarx.xui.adaptapi.car.Car"
        private const val ICAR_CLASS = "com.ecarx.xui.adaptapi.car.ICar"
        private const val SENSOR_CLASS = "com.ecarx.xui.adaptapi.car.sensor.ISensor"
        private const val TPMS_CLASS = "com.ecarx.xui.adaptapi.tpms.TPMS"
        private const val DEVICE_CLASS = "com.ecarx.xui.adaptapi.device.Device"

        internal const val SENSOR_TYPE_CAR_SPEED = 1048832
        internal const val SENSOR_TYPE_FUEL_LEVEL = 1050112
        internal const val SENSOR_TYPE_ODOMETER = 1050368
        internal const val SENSOR_TYPE_ENDURANCE_MILEAGE = 1050624
        internal const val SENSOR_TYPE_RPM = 1050880
        internal const val SENSOR_TYPE_TEMPERATURE_AMBIENT = 1051392
        internal const val SENSOR_TYPE_ENGINE_COOLANT_TEMPERATURE = 1052416
        internal const val SENSOR_TYPE_BRAKE_DEPTH = 1053440
        internal const val SENSOR_TYPE_ACCELERATOR_DEPTH = 1053696
        internal const val SENSOR_TYPE_CAR_SPEED_FROM_IPK = 1055232
        internal const val SENSOR_TYPE_GEAR = 2097664

        internal const val FUNC_DRIVE_MODE_SELECT = 570491136 // 0x22010100
        internal const val DRIVE_MODE_ZONE = 2

        private const val GEAR_PARK = 2097712
        private const val GEAR_REVERSE = 2097728
        private const val GEAR_NEUTRAL = 2097680
        private const val GEAR_DRIVE = 2097696
        private val GEAR_MANUAL = 2097665..2097674

        private const val TPMS_EPSILON_KPA = 1e-4f
        private const val TPMS_UPPER_LIMIT_KPA = 637.5f
        private const val RETRY_INTERVAL_MS = 5_000L

        internal fun decodeGear(event: Int): String? = when (event) {
            GEAR_PARK -> "P"
            GEAR_REVERSE -> "R"
            GEAR_NEUTRAL -> "N"
            GEAR_DRIVE -> "D"
            in GEAR_MANUAL -> "M${event - 2097664}"
            else -> null
        }

        internal fun decodeDriveMode(raw: Int): String? = when (raw) {
            570491137, 570491152, 570491156 -> "ECO"
            570491138, 570491153 -> "舒适"
            570491139, 570491144 -> "运动"
            570491157 -> "赛道"
            570491145 -> "雪地"
            570491146, 570491147, 570491149, 570491155 -> "越野"
            570491142, 570491143, 570491148 -> "混动"
            570491200 -> "个性化"
            else -> null
        }

        internal fun validPressureBar(rawKpa: Float?): Float? {
            if (rawKpa == null || !rawKpa.isFinite()) return null
            if (rawKpa <= TPMS_EPSILON_KPA || rawKpa >= TPMS_UPPER_LIMIT_KPA) return null
            return rawKpa * 0.01f
        }

        internal fun normalizeFuelPercent(raw: Float): Float? {
            if (!raw.isFinite() || raw <= 0f) return null
            return if (raw <= 100f) raw else (raw / 1000f).takeIf { it in 1f..100f }
        }

        internal fun isPermissionFailure(error: Throwable): Boolean {
            var current: Throwable? = error
            var depth = 0
            while (current != null && depth++ < 8) {
                if (current is SecurityException) return true
                current = current.cause
            }
            return false
        }
    }
}
