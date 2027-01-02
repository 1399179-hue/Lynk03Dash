package com.lynk03.dash.data

import android.content.Context
import com.lynk03.dash.obd.Elm327WifiClient

enum class DashThemeMode(val label: String) {
    PORSCHE_WHITE("白底红针"),
    BLACK_RED_CLASSIC("黑底红针"),
    WHITE_BLACK_CLASSIC("白底黑针"),
    LYNK_SPORT("领克赛道"),
    LEXUS_LFA("LFA 机械环"),
    AUDI_VIRTUAL("奥迪座舱"),
    BMW_M_SPORT("宝马 M 风格"),
    BRITISH_RACING("英伦竞速绿"),
}

enum class DataSourceMode(val label: String) {
    GNSS_GPS("GNSS 卫星遥测（默认）"),
    AUTO_HEADUNIT("车机原生 + GNSS"),
    OBD_BLUETOOTH("蓝牙 OBD-II (ELM327)"),
    OBD_WIFI("Wi-Fi OBD-II (TCP)"),
    DEMO("离线演示模式"),
}

data class TpmsReadings(
    val frontLeftBar: Float? = null,
    val frontRightBar: Float? = null,
    val rearLeftBar: Float? = null,
    val rearRightBar: Float? = null,
)

data class TelemetryState(
    val speedKmh: Float = 0f,
    val rpm: Int = 0,
    val gear: String = "待命",
    val boostBar: Float? = null,
    val coolantTempC: Float? = null,
    val oilTempC: Float? = null,
    val intakeTempC: Float? = null,
    val throttlePercent: Float? = null,
    val acceleratorPercent: Float? = null,
    val engineLoadPercent: Float? = null,
    val batteryVolts: Float? = null,
    val ambientTempC: Float? = null,
    val rangeKm: Int? = null,
    val odometerKm: Int? = null,
    val fuelPercent: Float? = null,
    val driveMode: String? = null,
    val tpms: TpmsReadings = TpmsReadings(),
    val headingDeg: Float? = null,
    val altitudeMeters: Double? = null,
    val accuracyMeters: Float? = null,
    val satellitesUsed: Int? = null,
    val satellitesTotal: Int? = null,
    val gnssHasFix: Boolean = false,
    val tripDistanceKm: Float = 0f,
    val tripMovingSec: Long = 0L,
    val avgSpeedKmh: Float = 0f,
    val speedHistory: List<Float> = emptyList(),
    val zeroToSixtySec: Float? = null,
    val zeroToSixtyBestSec: Float? = null,
    val hasObdEngineData: Boolean = false,
    val activeSource: String = "初始化中",
    val sourceDetail: String = "",
    val connected: Boolean = false,
    val dtcCodes: List<String> = emptyList(),
    val maxSpeedKmh: Float = 0f,
    val maxRpm: Int = 0,
    val maxBoostBar: Float? = null,
    val zeroToHundredSec: Float? = null,
    val zeroToHundredBestSec: Float? = null,
    val boostHistory: List<Float> = emptyList(),
    val rpmHistory: List<Int> = emptyList(),
    val activeWarning: String? = null,
    val isNightMode: Boolean = true,
    val isRecording: Boolean = false,
    val logSampleCount: Int = 0,
    val lastLogFileName: String? = null,
) {
    val hasTpmsPressure: Boolean
        get() = tpms.frontLeftBar != null || tpms.frontRightBar != null ||
            tpms.rearLeftBar != null || tpms.rearRightBar != null
}

object DashPreferences {
    private const val PREFS = "lynk03_dash_prefs"
    private const val KEY_THEME = "theme_mode"
    private const val KEY_SOURCE = "source_mode"
    private const val KEY_SOURCE_V2 = "source_mode_v2"
    private const val KEY_OBD_MAC = "obd_mac"
    private const val KEY_OBD_NAME = "obd_name"
    private const val KEY_WIFI_HOST = "wifi_obd_host"
    private const val KEY_WIFI_PORT = "wifi_obd_port"
    private const val KEY_SHIFT_RPM = "shift_rpm"
    private const val KEY_REDLINE_RPM = "redline_rpm"
    private const val KEY_SPEED_LIMIT = "speed_limit_kmh"
    private const val KEY_AUDIO_ALERTS = "audio_alerts"
    private const val KEY_CLUSTER_PROJECTION = "cluster_projection_enabled"

    fun loadTheme(context: Context): DashThemeMode =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_THEME, null)
            ?.let { runCatching { DashThemeMode.valueOf(it) }.getOrNull() }
            ?: DashThemeMode.PORSCHE_WHITE

    fun saveTheme(context: Context, mode: DashThemeMode) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_THEME, mode.name).apply()
    }

    fun loadSource(context: Context): DataSourceMode =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SOURCE_V2, null)
            ?.let { runCatching { DataSourceMode.valueOf(it) }.getOrNull() }
            ?: DataSourceMode.GNSS_GPS

    fun saveSource(context: Context, mode: DataSourceMode) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_SOURCE_V2, mode.name).apply()
    }

    fun loadObdAddress(context: Context): Pair<String?, String?> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getString(KEY_OBD_MAC, null) to prefs.getString(KEY_OBD_NAME, null)
    }

    fun saveObdAddress(context: Context, mac: String?, name: String?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_OBD_MAC, mac)
            .putString(KEY_OBD_NAME, name)
            .apply()
    }

    fun loadWifiObd(context: Context): Pair<String, Int> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val host = prefs.getString(KEY_WIFI_HOST, null)?.takeIf { it.isNotBlank() }
            ?: Elm327WifiClient.DEFAULT_HOST
        val port = prefs.getInt(KEY_WIFI_PORT, Elm327WifiClient.DEFAULT_PORT).coerceIn(1, 65535)
        return host to port
    }

    fun saveWifiObd(context: Context, host: String, port: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_WIFI_HOST, host.trim().ifEmpty { Elm327WifiClient.DEFAULT_HOST })
            .putInt(KEY_WIFI_PORT, port.coerceIn(1, 65535))
            .apply()
    }

    fun loadShiftRpm(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_SHIFT_RPM, 5800).coerceIn(3000, 7500)

    fun saveShiftRpm(context: Context, rpm: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY_SHIFT_RPM, rpm.coerceIn(3000, 7500)).apply()
    }

    fun loadRedlineRpm(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_REDLINE_RPM, 6500).coerceIn(5000, 8000)

    fun saveRedlineRpm(context: Context, rpm: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY_REDLINE_RPM, rpm.coerceIn(5000, 8000)).apply()
    }

    fun loadSpeedAlertKmh(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_SPEED_LIMIT, 120).coerceIn(60, 260)

    fun saveSpeedAlertKmh(context: Context, kmh: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY_SPEED_LIMIT, kmh.coerceIn(60, 260)).apply()
    }

    fun loadAudioAlerts(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUDIO_ALERTS, true)

    fun saveAudioAlerts(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AUDIO_ALERTS, enabled).apply()
    }

    fun loadClusterProjection(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_CLUSTER_PROJECTION, false)

    fun saveClusterProjection(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_CLUSTER_PROJECTION, enabled).apply()
    }
}
