package com.lynk03.dash.obd

/**
 * Pure SAE J1979 Mode 01 / Mode 03 parser for ELM327 hex replies.
 * Handles responses with or without spaces, multi-frame echoes, and "NO DATA".
 */
object Elm327Parser {
    private const val ATMOSPHERIC_KPA = 101.325f

    private fun extractMode01Bytes(raw: String, pidHex: String): List<Int>? {
        val cleaned = raw.uppercase()
            .replace("\r", " ")
            .replace("\n", " ")
            .replace(">", " ")
        if (cleaned.contains("NO DATA") || cleaned.contains("ERROR") || cleaned.contains("UNABLE")) {
            return null
        }
        val hexOnly = cleaned.replace(Regex("[^0-9A-F]"), "")
        val marker = "41${pidHex.uppercase()}"
        val idx = hexOnly.indexOf(marker)
        if (idx < 0) return null
        val payload = hexOnly.substring(idx + marker.length)
        val bytes = ArrayList<Int>(4)
        var i = 0
        while (i + 1 < payload.length && bytes.size < 4) {
            bytes += payload.substring(i, i + 2).toInt(16)
            i += 2
        }
        return bytes
    }

    /** Mode 01 PID 0C: Engine RPM = ((A * 256) + B) / 4 */
    fun parseRpm(raw: String): Int? {
        val b = extractMode01Bytes(raw, "0C") ?: return null
        if (b.size < 2) return null
        return ((b[0] * 256) + b[1]) / 4
    }

    /** Mode 01 PID 0D: Vehicle Speed (km/h) = A */
    fun parseSpeedKmh(raw: String): Float? {
        val b = extractMode01Bytes(raw, "0D") ?: return null
        return b.firstOrNull()?.toFloat()
    }

    /** Mode 01 PID 05: Coolant Temperature (°C) = A - 40 */
    fun parseCoolantTempC(raw: String): Float? {
        val b = extractMode01Bytes(raw, "05") ?: return null
        return b.firstOrNull()?.minus(40)?.toFloat()
    }

    /** Mode 01 PID 0F: Intake Air Temperature (°C) = A - 40 */
    fun parseIntakeTempC(raw: String): Float? {
        val b = extractMode01Bytes(raw, "0F") ?: return null
        return b.firstOrNull()?.minus(40)?.toFloat()
    }

    /** Mode 01 PID 5C: Engine Oil Temperature (°C) = A - 40 */
    fun parseOilTempC(raw: String): Float? {
        val b = extractMode01Bytes(raw, "5C") ?: return null
        return b.firstOrNull()?.minus(40)?.toFloat()
    }

    /** Mode 01 PID 0B: Intake Manifold Absolute Pressure (kPa) -> gauge boost (bar) */
    fun parseBoostBar(raw: String): Float? {
        val b = extractMode01Bytes(raw, "0B") ?: return null
        val mapKpa = b.firstOrNull()?.toFloat() ?: return null
        return (mapKpa - ATMOSPHERIC_KPA) / 100f
    }

    /** Mode 01 PID 11: Throttle Position (%) = A * 100 / 255 */
    fun parseThrottlePercent(raw: String): Float? {
        val b = extractMode01Bytes(raw, "11") ?: return null
        return b.firstOrNull()?.let { it * 100f / 255f }
    }

    /** Mode 01 PID 04: Calculated Engine Load (%) = A * 100 / 255 */
    fun parseEngineLoadPercent(raw: String): Float? {
        val b = extractMode01Bytes(raw, "04") ?: return null
        return b.firstOrNull()?.let { it * 100f / 255f }
    }

    /** Mode 01 PID 42: Control Module Voltage (V) = ((A * 256) + B) / 1000 */
    fun parseBatteryVolts(raw: String): Float? {
        val b = extractMode01Bytes(raw, "42") ?: return null
        if (b.size < 2) return null
        return ((b[0] * 256) + b[1]) / 1000f
    }

    /** Mode 03: Stored Diagnostic Trouble Codes (e.g. "43 01 03 00" -> ["P0103"]) */
    fun parseDtcs(raw: String): List<String> {
        val hexOnly = raw.uppercase()
            .replace("\r", "")
            .replace("\n", "")
            .replace(">", "")
            .replace(Regex("[^0-9A-F]"), "")
        val idx = hexOnly.indexOf("43")
        if (idx < 0) return emptyList()
        val payload = hexOnly.substring(idx + 2)
        val result = ArrayList<String>()
        var i = 0
        while (i + 3 < payload.length) {
            val high = payload.substring(i, i + 2).toInt(16)
            val low = payload.substring(i + 2, i + 4).toInt(16)
            i += 4
            if (high == 0 && low == 0) continue
            val prefix = when ((high ushr 6) and 0x03) {
                0 -> 'P'
                1 -> 'C'
                2 -> 'B'
                else -> 'U'
            }
            val second = (high ushr 4) and 0x03
            val rest = ((high and 0x0F) shl 8) or low
            result += "$prefix$second${rest.toString(16).uppercase().padStart(3, '0')}"
        }
        return result.distinct()
    }
}
