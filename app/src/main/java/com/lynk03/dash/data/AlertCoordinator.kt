package com.lynk03.dash.data

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock

/**
 * Cooldown-gated audible and active warning evaluator for overspeed, shift RPM, and thermal thresholds.
 */
class AlertCoordinator {
    private var toneGenerator: ToneGenerator? = null
    private var lastBeepMs: Long = 0L

    data class Status(
        val overspeed: Boolean = false,
        val highCoolant: Boolean = false,
        val highOil: Boolean = false,
        val shiftReady: Boolean = false,
        val bannerMessage: String? = null,
    )

    fun evaluate(
        state: TelemetryState,
        speedAlertKmh: Int,
        shiftRpm: Int,
        audioEnabled: Boolean,
    ): Status {
        val status = computeStatus(state, speedAlertKmh, shiftRpm)
        if (audioEnabled && (status.overspeed || status.highCoolant || status.highOil)) {
            maybeBeep(urgent = status.highCoolant || status.highOil)
        }
        return status
    }

    private fun maybeBeep(urgent: Boolean) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastBeepMs < BEEP_COOLDOWN_MS) return
        lastBeepMs = now
        runCatching {
            val tg = toneGenerator ?: ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75).also {
                toneGenerator = it
            }
            val tone = if (urgent) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP
            tg.startTone(tone, 180)
        }
    }

    fun release() {
        runCatching { toneGenerator?.release() }
        toneGenerator = null
    }

    companion object {
        const val COOLANT_ALERT_C = 106f
        const val OIL_ALERT_C = 122f
        private const val BEEP_COOLDOWN_MS = 4_000L

        internal fun computeStatus(
            state: TelemetryState,
            speedAlertKmh: Int,
            shiftRpm: Int,
        ): Status {
            val overspeed = state.speedKmh >= speedAlertKmh && speedAlertKmh > 0
            val highCoolant = (state.coolantTempC ?: 0f) >= COOLANT_ALERT_C
            val highOil = (state.oilTempC ?: 0f) >= OIL_ALERT_C
            val shiftReady = state.rpm >= shiftRpm && shiftRpm > 0
            val banner = when {
                highCoolant -> "警告：冷却液温度过高 (${state.coolantTempC?.toInt()}°C)"
                highOil -> "警告：机油温度过高 (${state.oilTempC?.toInt()}°C)"
                overspeed -> "超速警示：已达 ${state.speedKmh.toInt()} km/h (阈值 $speedAlertKmh)"
                else -> null
            }
            return Status(
                overspeed = overspeed,
                highCoolant = highCoolant,
                highOil = highOil,
                shiftReady = shiftReady,
                bannerMessage = banner,
            )
        }
    }
}
