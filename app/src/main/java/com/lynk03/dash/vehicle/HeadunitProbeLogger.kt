package com.lynk03.dash.vehicle

import android.app.ActivityManager
import android.content.ContentValues
import android.content.Context
import android.hardware.display.DisplayManager
import android.location.LocationManager
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.os.Parcel
import android.os.SystemClock
import android.provider.MediaStore
import android.util.DisplayMetrics
import android.view.Display
import java.io.File
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Strictly read-only head-unit capability probe & rolling diagnostic log exporter.
 *
 * SAFETY GUARANTEE:
 * - Zero CAN / OBD writes.
 * - Zero `setFunctionValue`, `setProperty`, or `DimNaviService.setShown` calls.
 * - Zero overlay, window, display-mode, or system-setting mutations.
 * - All reflection calls are wrapped in `runCatching` and run off the main thread.
 *
 * Exports plain-text reports to `Downloads/Lynk03Dash/probe_YYYYMMDD_HHmmss.txt`
 * (or app-external files fallback if Downloads is unavailable) so the owner can
 * copy the report back for targeted head-unit adaptation.
 */
object HeadunitProbeLogger {
    private const val MAX_LOG_LINES = 200
    private const val DIR_NAME = "Lynk03Dash"

    private val lock = Any()
    private val ringLog = ArrayDeque<String>(MAX_LOG_LINES)
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "lynk03-probe-logger").apply { isDaemon = true }
    }

    @Volatile var lastReportPath: String? = null
        private set

    @Volatile private var startupProbeRan = false

    fun record(message: String) {
        val ts = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
        synchronized(lock) {
            if (ringLog.size >= MAX_LOG_LINES) ringLog.removeFirst()
            ringLog.addLast("[$ts] $message")
        }
    }

    fun runStartupProbeAsync(context: Context, onComplete: (String) -> Unit = {}) {
        if (startupProbeRan) return
        startupProbeRan = true
        val app = context.applicationContext
        executor.execute {
            val path = runCatching { writeReport(app, tag = "startup") }
                .getOrElse { "导出失败: ${it.javaClass.simpleName}: ${it.message}" }
            lastReportPath = path
            onComplete(path)
        }
    }

    fun exportNowAsync(context: Context, onComplete: (String) -> Unit) {
        val app = context.applicationContext
        executor.execute {
            val path = runCatching { writeReport(app, tag = "manual") }
                .getOrElse { "导出失败: ${it.javaClass.simpleName}: ${it.message}" }
            lastReportPath = path
            onComplete(path)
        }
    }

    private fun writeReport(context: Context, tag: String): String {
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "probe_${tag}_$ts.txt"
        val body = buildReport(context, tag)

        // Android 10+: save to public Downloads/Lynk03Dash via MediaStore for easy USB/file-manager copy.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$DIR_NAME")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    return "Downloads/$DIR_NAME/$fileName"
                }
            }
        }

        // Legacy / fallback: app-specific external files dir (always accessible via ADB / file manager).
        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
            ?: File(context.filesDir, DIR_NAME)
        val outDir = File(baseDir, DIR_NAME).apply { mkdirs() }
        val file = File(outDir, fileName)
        file.writeText(body, Charsets.UTF_8)
        return file.absolutePath
    }

    private fun buildReport(context: Context, tag: String): String = buildString {
        val nowStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())
        appendLine("================================================================")
        appendLine("Lynk03Dash Head-Unit Read-Only Probe Report")
        appendLine("Generated: $nowStr | Trigger: $tag | Safety: READ-ONLY (0 writes)")
        appendLine("================================================================")
        appendLine()

        appendDeviceInfo(context)
        appendDisplays(context)
        appendLocationInfo(context)
        appendEcarxApiProbe(context)
        appendDimNaviReadOnlyProbe()
        appendVhalReadOnlyProbe(context)
        appendInstalledPackages(context)
        appendRuntimeLog()
    }

    private fun StringBuilder.appendDeviceInfo(context: Context) {
        appendLine("--- [1] Device & OS ---")
        appendLine("BRAND=${Build.BRAND} MANUFACTURER=${Build.MANUFACTURER} MODEL=${Build.MODEL}")
        appendLine("DEVICE=${Build.DEVICE} PRODUCT=${Build.PRODUCT} BOARD=${Build.BOARD} HARDWARE=${Build.HARDWARE}")
        appendLine("DISPLAY=${Build.DISPLAY}")
        appendLine("FINGERPRINT=${Build.FINGERPRINT}")
        appendLine("ANDROID=${Build.VERSION.RELEASE} (SDK=${Build.VERSION.SDK_INT}) SECURITY_PATCH=${Build.VERSION.SECURITY_PATCH}")
        appendLine("SUPPORTED_ABIS=${Build.SUPPORTED_ABIS.joinToString(",")}")
        appendLine("CPU_CORES=${Runtime.getRuntime().availableProcessors()}")
        runCatching {
            val am = context.getSystemService(ActivityManager::class.java)
            val mem = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(mem)
            val totalMb = mem.totalMem / (1024 * 1024)
            val availMb = mem.availMem / (1024 * 1024)
            appendLine("RAM_MB=total:$totalMb avail:$availMb lowMemory:${mem.lowMemory}")
        }
        appendLine("UPTIME_MS=${SystemClock.elapsedRealtime()}")
        appendLine()
    }

    private fun StringBuilder.appendDisplays(context: Context) {
        appendLine("--- [2] Displays (Center / Cluster / HUD / Presentation) ---")
        val dm = context.getSystemService(DisplayManager::class.java)
        if (dm == null) {
            appendLine("DisplayManager unavailable")
            appendLine()
            return
        }
        val presentationIds = dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .map { it.displayId }.toSet()
        appendLine("totalDisplays=${dm.displays.size} presentationCategoryIds=$presentationIds")
        for (d in dm.displays) {
            val mode = d.mode
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            d.getRealMetrics(metrics)
            val modesStr = d.supportedModes.joinToString(" | ") {
                "${it.physicalWidth}x${it.physicalHeight}@${"%.1f".format(Locale.US, it.refreshRate)}Hz"
            }
            val stateName = when (d.state) {
                Display.STATE_ON -> "ON"
                Display.STATE_OFF -> "OFF"
                Display.STATE_DOZE -> "DOZE"
                else -> "STATE_${d.state}"
            }
            appendLine(
                "displayId=${d.displayId} name=\"${d.name}\" state=$stateName valid=${d.isValid} " +
                    "isPresentation=${d.displayId in presentationIds} flags=0x${d.flags.toString(16)} " +
                    "rotation=${d.rotation} curMode=${mode.physicalWidth}x${mode.physicalHeight}@${"%.1f".format(Locale.US, mode.refreshRate)}Hz " +
                    "realPx=${metrics.widthPixels}x${metrics.heightPixels} dpi=${metrics.densityDpi} " +
                    "xdpi=${"%.1f".format(Locale.US, metrics.xdpi)} ydpi=${"%.1f".format(Locale.US, metrics.ydpi)}",
            )
            appendLine("  supportedModes: $modesStr")
        }
        appendLine()
    }

    @Suppress("MissingPermission")
    private fun StringBuilder.appendLocationInfo(context: Context) {
        appendLine("--- [3] Location / GNSS Providers (Coordinates Redacted) ---")
        val lm = context.getSystemService(LocationManager::class.java)
        if (lm == null) {
            appendLine("LocationManager unavailable")
            appendLine()
            return
        }
        appendLine("allProviders=${lm.allProviders}")
        for (p in lm.allProviders) {
            val enabled = runCatching { lm.isProviderEnabled(p) }.getOrNull()
            val last = runCatching { lm.getLastKnownLocation(p) }.getOrNull()
            if (last == null) {
                appendLine("  provider=$p enabled=$enabled lastKnown=null")
            } else {
                val ageMs = (System.currentTimeMillis() - last.time).coerceAtLeast(0L)
                appendLine(
                    "  provider=$p enabled=$enabled ageMs=$ageMs " +
                        "hasSpeed=${last.hasSpeed()} speedMps=${if (last.hasSpeed()) "%.2f".format(Locale.US, last.speed) else "N/A"} " +
                        "hasBearing=${last.hasBearing()} hasAccuracy=${last.hasAccuracy()} " +
                        "accM=${if (last.hasAccuracy()) "%.1f".format(Locale.US, last.accuracy) else "N/A"}",
                )
            }
        }
        appendLine()
    }

    private fun StringBuilder.appendEcarxApiProbe(context: Context) {
        appendLine("--- [4] ECARX AdaptAPI Reflection Probe (READ-ONLY) ---")
        val probeClasses = listOf(
            "com.ecarx.xui.adaptapi.car.Car",
            "com.ecarx.xui.adaptapi.car.ICar",
            "com.ecarx.xui.adaptapi.car.sensor.ISensor",
            "com.ecarx.xui.adaptapi.car.base.ICarFunction",
            "com.ecarx.xui.adaptapi.tpms.TPMS",
            "com.ecarx.xui.adaptapi.device.Device",
            "com.ecarx.xui.adaptapi.diminteraction.DimInteraction",
            "com.ecarx.xui.adaptapi.diminteraction.INaviInteraction",
            "com.ecarx.xui.adaptapi.diminteraction.IMediaInteraction",
            "android.car.Car",
            "android.car.hardware.property.CarPropertyManager",
        )
        for (clsName in probeClasses) {
            val cls = runCatching { Class.forName(clsName) }.getOrNull()
            if (cls == null) {
                appendLine("  [ABSENT]  $clsName")
            } else {
                val methods = cls.methods.map { it.name }.distinct().sorted().take(18).joinToString(",")
                appendLine("  [PRESENT] $clsName methods=[$methods]")
            }
        }

        // Read-only sensor checks via ISensor
        runCatching {
            val car = Class.forName("com.ecarx.xui.adaptapi.car.Car")
                .getMethod("create", Context::class.java).invoke(null, context)
            val sensor = Class.forName("com.ecarx.xui.adaptapi.car.ICar")
                .getMethod("getSensorManager").invoke(car)
            val sensorCls = Class.forName("com.ecarx.xui.adaptapi.car.sensor.ISensor")
            val isSupportedM = sensorCls.getMethod("isSensorSupported", Int::class.javaPrimitiveType)
            val latestM = sensorCls.getMethod("getSensorLatestValue", Int::class.javaPrimitiveType)
            val eventM = sensorCls.getMethod("getSensorEvent", Int::class.javaPrimitiveType)

            val knownSensors = listOf(
                1048832 to "CAR_SPEED",
                1055232 to "CAR_SPEED_FROM_IPK",
                1050880 to "RPM",
                1050112 to "FUEL_LEVEL",
                1050368 to "ODOMETER",
                1050624 to "ENDURANCE_MILEAGE",
                1051392 to "TEMP_AMBIENT",
                1052416 to "ENGINE_COOLANT_TEMP",
                1053440 to "BRAKE_DEPTH",
                1053696 to "ACCELERATOR_DEPTH",
                2097664 to "GEAR",
                1052672 to "OIL_TEMP_CANDIDATE",
                1052928 to "OIL_LEVEL_CANDIDATE",
            )
            appendLine("  ISensor read-only scan:")
            for ((id, label) in knownSensors) {
                val sup = runCatching { isSupportedM.invoke(sensor, id)?.toString() }.getOrElse { "ERR:${it.javaClass.simpleName}" }
                val latest = runCatching { latestM.invoke(sensor, id) }.getOrNull()
                val evt = runCatching { eventM.invoke(sensor, id) }.getOrNull()
                appendLine("    id=$id ($label) supported=$sup latest=${latest?.let { "${it.javaClass.simpleName}:$it" } ?: "null"} event=$evt")
            }
        }.onFailure {
            appendLine("  ISensor scan skipped/unavailable: ${it.cause ?: it}")
        }

        // Read-only TPMS check
        runCatching {
            val tpmsCls = Class.forName("com.ecarx.xui.adaptapi.tpms.TPMS")
            val tpms = tpmsCls.getMethod("create", Context::class.java).invoke(null, context)
            val getState = tpms?.javaClass?.methods?.firstOrNull { it.name == "getTireState" && it.parameterTypes.size == 1 }
            if (getState != null) {
                appendLine("  TPMS read-only scan:")
                for (pos in 1..4) {
                    val state = runCatching { getState.invoke(tpms, pos) }.getOrNull()
                    val p = runCatching { state?.javaClass?.getMethod("getPressure")?.invoke(state) }.getOrNull()
                    val t = runCatching { state?.javaClass?.getMethod("getTemperature")?.invoke(state) }.getOrNull()
                    appendLine("    pos=$pos pressure=$p temp=$t")
                }
            }
        }.onFailure {
            appendLine("  TPMS scan unavailable: ${it.javaClass.simpleName}")
        }
        appendLine()
    }

    private fun StringBuilder.appendDimNaviReadOnlyProbe() {
        appendLine("--- [5] DimNaviService Binder Probe (READ-ONLY tx=10 only, NEVER tx=9) ---")
        val service = runCatching {
            Class.forName("android.os.ServiceManager")
                .getMethod("checkService", String::class.java)
                .invoke(null, "DimNaviService") as? IBinder
        }.getOrNull()
        if (service == null) {
            appendLine("  DimNaviService=ABSENT")
            appendLine()
            return
        }
        val desc = runCatching { service.interfaceDescriptor }.getOrNull()
        appendLine("  DimNaviService=PRESENT alive=${service.isBinderAlive} descriptor=$desc")
        if (desc == "ecarx.dimprotocol.custom.service.IDimNaviService") {
            val isShown = runCatching {
                val data = Parcel.obtain()
                val reply = Parcel.obtain()
                try {
                    data.writeInterfaceToken(desc)
                    service.transact(10, data, reply, 0)
                    reply.readException()
                    reply.readInt()
                } finally {
                    reply.recycle()
                    data.recycle()
                }
            }.getOrElse { "ERR:${it.javaClass.simpleName}" }
            appendLine("  isShown(tx=10)=$isShown")
        }
        appendLine()
    }

    private fun StringBuilder.appendVhalReadOnlyProbe(context: Context) {
        appendLine("--- [6] Android Car / VHAL Property List (READ-ONLY) ---")
        runCatching {
            val carCls = Class.forName("android.car.Car")
            val car = runCatching {
                carCls.getMethod("createCar", Context::class.java).invoke(null, context)
            }.getOrNull() ?: return@runCatching appendLine("  Car.createCar(Context) returned null")
            val mgr = carCls.getMethod("getCarManager", String::class.java).invoke(car, "property")
                ?: return@runCatching appendLine("  property manager null")
            val list = mgr.javaClass.getMethod("getPropertyList").invoke(mgr) as? List<*>
                ?: return@runCatching appendLine("  propertyList empty/null")
            appendLine("  propertyCount=${list.size}")
            for (cfg in list.take(80)) {
                val id = runCatching { cfg?.javaClass?.getMethod("getPropertyId")?.invoke(cfg) }.getOrNull()
                val access = runCatching { cfg?.javaClass?.getMethod("getAccess")?.invoke(cfg) }.getOrNull()
                val area = runCatching { cfg?.javaClass?.getMethod("getAreaType")?.invoke(cfg) }.getOrNull()
                appendLine("    propId=0x${(id as? Int)?.toString(16) ?: id} access=$access areaType=$area")
            }
        }.onFailure {
            appendLine("  VHAL probe unavailable: ${it.javaClass.simpleName}: ${it.message}")
        }
        appendLine()
    }

    private fun StringBuilder.appendInstalledPackages(context: Context) {
        appendLine("--- [7] Relevant Head-Unit Packages ---")
        val pm = context.packageManager
        val prefixes = listOf("com.ecarx", "com.lynk", "com.flyme", "com.geely", "com.autonavi", "com.baidu.navi", "com.shihab.diplay", "com.desaysv")
        runCatching {
            val pkgs = pm.getInstalledPackages(0)
                .filter { p -> prefixes.any { p.packageName.startsWith(it) } }
                .sortedBy { it.packageName }
            for (p in pkgs.take(60)) {
                appendLine("  ${p.packageName} v=${p.versionName} (${p.longVersionCode})")
            }
        }.onFailure {
            appendLine("  package listing restricted: ${it.javaClass.simpleName}")
        }
        appendLine()
    }

    private fun StringBuilder.appendRuntimeLog() {
        appendLine("--- [8] Rolling Runtime Telemetry Log ---")
        val snapshot = synchronized(lock) { ringLog.toList() }
        if (snapshot.isEmpty()) {
            appendLine("  (no runtime events recorded yet)")
        } else {
            for (line in snapshot) appendLine("  $line")
        }
        appendLine()
    }
}
