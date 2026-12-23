package com.lynk03.dash.vehicle

import android.content.Context
import android.os.SystemClock

/**
 * Reflection reader for Geely / Lynk ECARX AdaptAPI `ISensor` exposed on the boot classpath.
 * Never crashes on devices without the vendor framework.
 */
class EcarxSensorReader(context: Context) {
    private val appContext = context.applicationContext
    private var sensorManager: Any? = null
    private var lastAttemptMs = 0L
    private var speedSupported: Boolean? = null
    private var rpmSupported: Boolean? = null
    private var lastError: String? = null

    data class Snapshot(
        val available: Boolean,
        val speedKmh: Float? = null,
        val rpm: Int? = null,
        val gear: String? = null,
        val ambientTempC: Float? = null,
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
        val manager = ensureManager() ?: return Snapshot(
            available = false,
            diagnostic = "ECARX Car.create 未就绪 (${lastError ?: "等待重连"})",
        )
        val gear = readEvent(manager, SENSOR_TYPE_GEAR)?.let(::decodeGear)
        val speedMs = if (isSupported(manager, SENSOR_TYPE_CAR_SPEED, speedSupported) { speedSupported = it }) {
            readLatestFloat(manager, SENSOR_TYPE_CAR_SPEED)?.takeIf { it.isFinite() && it in 0f..90f }
        } else null
        val rpm = if (isSupported(manager, SENSOR_TYPE_RPM, rpmSupported) { rpmSupported = it }) {
            readLatestFloat(manager, SENSOR_TYPE_RPM)?.takeIf { it.isFinite() && it in 0f..10000f }?.toInt()
        } else null
        val ambient = readLatestFloat(manager, SENSOR_TYPE_AMBIENT_TEMP)
            ?.takeIf { it.isFinite() && it in -50f..80f }

        val diag = buildString {
            append("ECARX 已连接")
            append(" | speed=${if (speedSupported == true) "支持" else "不支持/未授权"}")
            append(" | rpm=${if (rpmSupported == true) "支持" else "不支持"}")
            if (gear != null) append(" | gear=$gear")
        }
        return Snapshot(
            available = speedSupported == true || gear != null || rpm != null,
            speedKmh = speedMs?.times(3.6f),
            rpm = rpm,
            gear = gear,
            ambientTempC = ambient,
            diagnostic = diag,
        )
    }

    private fun ensureManager(): Any? {
        sensorManager?.let { return it }
        val now = SystemClock.elapsedRealtime()
        if (lastAttemptMs != 0L && now - lastAttemptMs < RETRY_INTERVAL_MS) return null
        lastAttemptMs = now
        return runCatching {
            val car = Class.forName(CAR_CLASS).getMethod("create", Context::class.java).invoke(null, appContext)
            Class.forName(ICAR_CLASS).getMethod("getSensorManager").invoke(car)
        }.onSuccess {
            sensorManager = it
            lastError = null
        }.onFailure {
            lastError = (it.cause ?: it).javaClass.simpleName
        }.getOrNull()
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

        private const val SENSOR_TYPE_CAR_SPEED = 1048832
        private const val SENSOR_TYPE_RPM = 1050624
        private const val SENSOR_TYPE_AMBIENT_TEMP = 1051648
        private const val SENSOR_TYPE_GEAR = 2097664

        private const val GEAR_PARK = 2097712
        private const val GEAR_REVERSE = 2097728
        private const val GEAR_NEUTRAL = 2097680
        private const val GEAR_DRIVE = 2097696
        private val GEAR_MANUAL = 2097665..2097674

        private const val RETRY_INTERVAL_MS = 5_000L

        internal fun decodeGear(event: Int): String? = when (event) {
            GEAR_PARK -> "P"
            GEAR_REVERSE -> "R"
            GEAR_NEUTRAL -> "N"
            GEAR_DRIVE -> "D"
            in GEAR_MANUAL -> "M${event - 2097664}"
            else -> null
        }
    }
}
