package com.lynk03.dash.data

import android.content.Context

enum class DashThemeMode(val label: String) {
    LYNK_SPORT("赛道红黑"),
    NORDIC_MINIMAL("极简数字"),
    TRACK_TELEMETRY("赛道遥测"),
}

enum class DataSourceMode(val label: String) {
    AUTO_HEADUNIT("自动（车机原生 + GPS）"),
    OBD_BLUETOOTH("蓝牙 OBD-II (ELM327)"),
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
    val gear: String = "P",
    val boostBar: Float? = null,
    val coolantTempC: Float? = null,
    val oilTempC: Float? = null,
    val intakeTempC: Float? = null,
    val throttlePercent: Float? = null,
    val engineLoadPercent: Float? = null,
    val batteryVolts: Float? = null,
    val ambientTempC: Float? = null,
    val rangeKm: Int? = null,
    val tpms: TpmsReadings = TpmsReadings(),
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
)

object DashPreferences {
    private const val PREFS = "lynk03_dash_prefs"
    private const val KEY_THEME = "theme_mode"
    private const val KEY_SOURCE = "source_mode"
    private const val KEY_OBD_MAC = "obd_mac"
    private const val KEY_OBD_NAME = "obd_name"
    private const val KEY_SHIFT_RPM = "shift_rpm"
    private const val KEY_REDLINE_RPM = "redline_rpm"
    private const val KEY_SPEED_LIMIT = "speed_limit_kmh"

    fun loadTheme(context: Context): DashThemeMode =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_THEME, null)
            ?.let { runCatching { DashThemeMode.valueOf(it) }.getOrNull() }
            ?: DashThemeMode.LYNK_SPORT

    fun saveTheme(context: Context, mode: DashThemeMode) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_THEME, mode.name).apply()
    }

    fun loadSource(context: Context): DataSourceMode =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SOURCE, null)
            ?.let { runCatching { DataSourceMode.valueOf(it) }.getOrNull() }
            ?: DataSourceMode.AUTO_HEADUNIT

    fun saveSource(context: Context, mode: DataSourceMode) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_SOURCE, mode.name).apply()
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
}
