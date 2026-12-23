package com.lynk03.dash.vehicle

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.os.IBinder
import android.os.SystemClock

/**
 * Reflection reader for AOSP/AAOS `CarPropertyManager` (`car_service`).
 * Complements ECARX AdaptAPI by handling ECARX's `Car.createCar(Context, ServiceConnection)` signature
 * as well as direct `ServiceManager.getService("car_service")` lookup.
 */
class VhalVehicleReader(context: Context) {
    private val appContext = context.applicationContext
    private var car: Any? = null
    private var propertyManager: Any? = null
    private var lastAttemptMs = 0L

    data class Snapshot(
        val available: Boolean,
        val speedKmh: Float? = null,
        val rpm: Int? = null,
        val gear: String? = null,
        val ambientTempC: Float? = null,
        val rangeKm: Int? = null,
        val odometerKm: Int? = null,
        val lowBatteryWarning: Boolean? = null,
    )

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) = Unit
        override fun onServiceDisconnected(name: ComponentName?) {
            propertyManager = null
        }
    }

    fun read(): Snapshot {
        val manager = ensureManager() ?: return Snapshot(available = false)
        val speedMs = readFloatProperty(manager, PROP_PERF_VEHICLE_SPEED)
            ?.takeIf { it.isFinite() && it in 0f..90f }
        val rpm = readFloatProperty(manager, PROP_ENGINE_RPM)
            ?.takeIf { it.isFinite() && it in 0f..10000f }?.toInt()
        val gearRaw = readIntProperty(manager, PROP_CURRENT_GEAR)
            ?: readIntProperty(manager, PROP_GEAR_SELECTION)
        val gear = gearRaw?.let(::decodeAospGear)
        val ambient = readFloatProperty(manager, PROP_ENV_OUTSIDE_TEMPERATURE)
            ?.takeIf { it.isFinite() && it in -50f..80f }
        val rangeKm = readFloatProperty(manager, PROP_RANGE_REMAINING)
            ?.let(::normalizeRangeKm)
        val odometerKm = readFloatProperty(manager, PROP_PERF_ODOMETER)
            ?.takeIf { it.isFinite() && it > 0f && it <= 2_000_000f }
            ?.toInt()
        val energyLevel = readIntProperty(manager, PROP_GEELY_ENERGY_LEVEL)
        val available = speedMs != null || rpm != null || gear != null ||
            ambient != null || rangeKm != null || odometerKm != null

        return Snapshot(
            available = available,
            speedKmh = speedMs?.times(3.6f),
            rpm = rpm,
            gear = gear,
            ambientTempC = ambient,
            rangeKm = rangeKm,
            odometerKm = odometerKm,
            lowBatteryWarning = when (energyLevel) {
                0 -> true
                1 -> false
                else -> null
            },
        )
    }

    private fun ensureManager(): Any? {
        propertyManager?.let { return it }
        val now = SystemClock.elapsedRealtime()
        if (lastAttemptMs != 0L && now - lastAttemptMs < RETRY_INTERVAL_MS) return null
        lastAttemptMs = now

        // Path A: direct car_service binder -> PropertyManager
        runCatching {
            val sm = Class.forName(CLS_SERVICE_MANAGER)
            val binder = sm.getMethod("getService", String::class.java).invoke(null, "car_service") as? IBinder
            if (binder != null) {
                val iCarStub = Class.forName(CLS_ICAR_STUB)
                val iCar = iCarStub.getMethod("asInterface", IBinder::class.java).invoke(null, binder)
                val propBinder = iCar.javaClass.getMethod("getCarService", String::class.java)
                    .invoke(iCar, "property") as? IBinder
                if (propBinder != null) {
                    val iProp = Class.forName(CLS_IPROPERTY_STUB)
                        .getMethod("asInterface", IBinder::class.java)
                        .invoke(null, propBinder)
                    val iPropInterface = Class.forName(CLS_IPROPERTY_MANAGER)
                    val pmClass = Class.forName(CLS_PROPERTY_MANAGER)
                    val ctor = pmClass.constructors.firstOrNull { c ->
                        c.parameterTypes.isNotEmpty() && iPropInterface.isAssignableFrom(c.parameterTypes[0])
                    }
                    if (ctor != null) {
                        val args = Array<Any?>(ctor.parameterTypes.size) { idx -> if (idx == 0) iProp else null }
                        propertyManager = ctor.newInstance(*args)
                        return propertyManager
                    }
                }
            }
        }

        // Path B: android.car.Car (handle both standard and ECARX Car.createCar signatures)
        runCatching {
            val carCls = Class.forName(CLS_CAR)
            val c = car ?: run {
                val withConn = runCatching {
                    carCls.getMethod("createCar", Context::class.java, ServiceConnection::class.java)
                        .invoke(null, appContext, connection)
                }.getOrNull()
                val singleArg = withConn ?: runCatching {
                    carCls.getMethod("createCar", Context::class.java).invoke(null, appContext)
                }.getOrNull()
                singleArg?.also {
                    runCatching { carCls.getMethod("connect").invoke(it) }
                    car = it
                }
            }
            if (c != null) {
                propertyManager = carCls.getMethod("getCarManager", String::class.java).invoke(c, "property")
            }
        }

        return propertyManager
    }

    private fun readFloatProperty(manager: Any, propId: Int): Float? = runCatching {
        val getFloat = manager.javaClass.methods.firstOrNull {
            it.name == "getFloatProperty" && it.parameterTypes.size == 2
        }
        if (getFloat != null) {
            return@runCatching (getFloat.invoke(manager, propId, 0) as? Number)?.toFloat()
        }
        val propVal = manager.javaClass.methods.firstOrNull {
            it.name == "getProperty" && it.parameterTypes.size == 2
        }?.invoke(manager, propId, 0) ?: return@runCatching null
        (propVal.javaClass.getMethod("getValue").invoke(propVal) as? Number)?.toFloat()
    }.getOrNull()

    private fun readIntProperty(manager: Any, propId: Int): Int? = runCatching {
        val getInt = manager.javaClass.methods.firstOrNull {
            it.name == "getIntProperty" && it.parameterTypes.size == 2
        }
        if (getInt != null) {
            return@runCatching (getInt.invoke(manager, propId, 0) as? Number)?.toInt()
        }
        val propVal = manager.javaClass.methods.firstOrNull {
            it.name == "getProperty" && it.parameterTypes.size == 2
        }?.invoke(manager, propId, 0) ?: return@runCatching null
        (propVal.javaClass.getMethod("getValue").invoke(propVal) as? Number)?.toInt()
    }.getOrNull()

    companion object {
        private const val CLS_SERVICE_MANAGER = "android.os.ServiceManager"
        private const val CLS_CAR = "android.car.Car"
        private const val CLS_ICAR_STUB = "android.car.ICar\$Stub"
        private const val CLS_IPROPERTY_STUB = "android.car.hardware.property.IPropertyManager\$Stub"
        private const val CLS_IPROPERTY_MANAGER = "android.car.hardware.property.IPropertyManager"
        private const val CLS_PROPERTY_MANAGER = "android.car.hardware.property.PropertyManager"

        private const val PROP_PERF_ODOMETER = 0x11600204
        private const val PROP_PERF_VEHICLE_SPEED = 0x11600207
        private const val PROP_ENGINE_RPM = 0x11600305
        private const val PROP_FUEL_LEVEL = 0x11600307
        private const val PROP_RANGE_REMAINING = 0x11600308
        private const val PROP_GEAR_SELECTION = 0x11400400
        private const val PROP_CURRENT_GEAR = 0x11400401
        private const val PROP_ENV_OUTSIDE_TEMPERATURE = 0x11600703
        private const val PROP_GEELY_ENERGY_LEVEL = 0x21404303

        private const val RETRY_INTERVAL_MS = 10_000L

        internal fun normalizeRangeKm(raw: Float): Int? {
            if (!raw.isFinite() || raw <= 0f) return null
            val km = if (raw <= 3000f) raw.toInt() else (raw / 1000f).toInt()
            return km.takeIf { it in 1..2999 }
        }

        internal fun decodeAospGear(bitmask: Int): String? = when (bitmask) {
            1 -> "N"
            2 -> "R"
            4 -> "P"
            8 -> "D"
            16 -> "M1"
            32 -> "M2"
            64 -> "M3"
            128 -> "M4"
            256 -> "M5"
            512 -> "M6"
            1024 -> "M7"
            2048 -> "M8"
            else -> null
        }
    }
}
