package com.lynk03.dash.data

import android.content.Context
import android.os.Environment
import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Local CSV datalog recorder writing telemetry snapshots to app Documents storage.
 * Works completely offline with no storage permission prompt on Android 10+/11.
 */
class CsvDatalogger(private val context: Context) {
    private var writer: BufferedWriter? = null
    private var startedAtMs: Long = 0L

    @Volatile var isRecording: Boolean = false
        private set

    @Volatile var sampleCount: Int = 0
        private set

    @Volatile var currentFileName: String? = null
        private set

    @Synchronized
    fun toggle(): Boolean {
        return if (isRecording) {
            stop()
            false
        } else {
            start()
        }
    }

    @Synchronized
    fun start(): Boolean {
        if (isRecording) return true
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
        val outDir = File(dir, "Lynk03Dash").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(outDir, "dash_$stamp.csv")
        return runCatching {
            val bw = BufferedWriter(FileWriter(file, false))
            bw.write(CSV_HEADER)
            bw.newLine()
            bw.flush()
            writer = bw
            startedAtMs = System.currentTimeMillis()
            sampleCount = 0
            currentFileName = file.name
            isRecording = true
            true
        }.getOrElse {
            stop()
            false
        }
    }

    @Synchronized
    fun record(state: TelemetryState) {
        val bw = writer ?: return
        if (!isRecording) return
        val elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
        runCatching {
            bw.write(formatCsvRow(elapsedMs, state))
            bw.newLine()
            sampleCount++
            if (sampleCount % 10 == 0) bw.flush()
        }
    }

    @Synchronized
    fun stop() {
        isRecording = false
        runCatching {
            writer?.flush()
            writer?.close()
        }
        writer = null
    }

    companion object {
        const val CSV_HEADER =
            "elapsed_ms,speed_kmh,rpm,gear,boost_bar,coolant_c,oil_c,intake_c,throttle_pct,battery_v,ambient_c"

        internal fun formatCsvRow(elapsedMs: Long, s: TelemetryState): String = buildString {
            append(elapsedMs).append(',')
            append(String.format(Locale.US, "%.1f", s.speedKmh)).append(',')
            append(s.rpm).append(',')
            append(s.gear).append(',')
            append(s.boostBar?.let { String.format(Locale.US, "%.2f", it) }.orEmpty()).append(',')
            append(s.coolantTempC?.let { String.format(Locale.US, "%.1f", it) }.orEmpty()).append(',')
            append(s.oilTempC?.let { String.format(Locale.US, "%.1f", it) }.orEmpty()).append(',')
            append(s.intakeTempC?.let { String.format(Locale.US, "%.1f", it) }.orEmpty()).append(',')
            append(s.throttlePercent?.let { String.format(Locale.US, "%.1f", it) }.orEmpty()).append(',')
            append(s.batteryVolts?.let { String.format(Locale.US, "%.2f", it) }.orEmpty()).append(',')
            append(s.ambientTempC?.let { String.format(Locale.US, "%.1f", it) }.orEmpty())
        }
    }
}
