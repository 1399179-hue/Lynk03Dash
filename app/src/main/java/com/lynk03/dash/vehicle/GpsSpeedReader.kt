package com.lynk03.dash.vehicle

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Primary GNSS telemetry reader (speed, bearing, altitude, accuracy, and satellite lock).
 * Falls back cleanly to inter-fix Haversine speed if a head unit omits `Location.hasSpeed()`,
 * while holding last moving bearing cleanly so stationary readings never jitter wildly.
 */
class GpsSpeedReader(context: Context) {
    private val appContext = context.applicationContext
    private val locationManager = appContext.getSystemService(LocationManager::class.java)
    @Volatile private var started = false
    @Volatile private var latestLocation: Location? = null
    @Volatile private var prevFix: FixPoint? = null
    @Volatile private var updatedAtMs = 0L
    @Volatile private var cachedBearingDeg: Float? = null
    @Volatile private var derivedSpeedKmh: Float? = null
    @Volatile private var satellitesUsed: Int? = null
    @Volatile private var satellitesTotal: Int? = null

    data class Snapshot(
        val hasFix: Boolean = false,
        val speedKmh: Float? = null,
        val bearingDeg: Float? = null,
        val altitudeMeters: Double? = null,
        val accuracyMeters: Float? = null,
        val satellitesUsed: Int? = null,
        val satellitesTotal: Int? = null,
        val updatedAtMs: Long = 0L,
    )

    private data class FixPoint(val lat: Double, val lon: Double, val atMs: Long)

    private val gnssCallback = object : GnssStatus.Callback() {
        override fun onSatelliteStatusChanged(status: GnssStatus) {
            var used = 0
            val total = status.satelliteCount
            for (i in 0 until total) {
                if (status.usedInFix(i)) used++
            }
            satellitesUsed = used
            satellitesTotal = total
        }
    }

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            val nowMs = SystemClock.elapsedRealtime()
            val prev = prevFix
            val computedSpeed = if (location.hasSpeed()) {
                (location.speed * 3.6f).coerceIn(0f, 320f)
            } else if (prev != null) {
                deriveSpeedKmh(prev.lat, prev.lon, prev.atMs, location.latitude, location.longitude, nowMs)
            } else {
                null
            }
            derivedSpeedKmh = computedSpeed
            if (location.hasBearing() && (computedSpeed ?: 0f) >= MIN_BEARING_SPEED_KMH) {
                cachedBearingDeg = normalizeDegrees(location.bearing)
            }
            prevFix = FixPoint(location.latitude, location.longitude, nowMs)
            latestLocation = location
            updatedAtMs = nowMs
        }

        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
        override fun onStatusChanged(provider: String, status: Int, extras: Bundle?) = Unit
    }

    fun hasGpsProvider(): Boolean = runCatching {
        locationManager != null && LocationManager.GPS_PROVIDER in locationManager.allProviders
    }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (started) return true
        val manager = locationManager ?: return false
        if (appContext.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        if (LocationManager.GPS_PROVIDER !in manager.allProviders) return false
        return runCatching {
            val looper = Looper.getMainLooper()
            manager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                250L,
                0f,
                listener,
                looper,
            )
            runCatching {
                manager.registerGnssStatusCallback(gnssCallback, Handler(looper))
            }
            // Seed with last known fix if recent (< 30 s) so first paint isn't empty on warm start.
            runCatching { manager.getLastKnownLocation(LocationManager.GPS_PROVIDER) }
                ?.getOrNull()
                ?.takeIf { System.currentTimeMillis() - it.time in 0L..30_000L }
                ?.let { seed ->
                    latestLocation = seed
                    updatedAtMs = SystemClock.elapsedRealtime()
                    derivedSpeedKmh = if (seed.hasSpeed()) (seed.speed * 3.6f).coerceIn(0f, 320f) else null
                }
            started = true
            true
        }.getOrDefault(false)
    }

    fun stop() {
        if (!started) return
        started = false
        runCatching { locationManager?.removeUpdates(listener) }
        runCatching { locationManager?.unregisterGnssStatusCallback(gnssCallback) }
    }

    fun read(): Snapshot {
        val loc = latestLocation
        val nowMs = SystemClock.elapsedRealtime()
        val fresh = loc != null && (nowMs - updatedAtMs <= FIX_STALE_MS)
        if (!fresh) {
            return Snapshot(
                hasFix = false,
                satellitesUsed = satellitesUsed,
                satellitesTotal = satellitesTotal,
            )
        }
        val activeLoc = loc!!
        val speed = if (activeLoc.hasSpeed()) {
            (activeLoc.speed * 3.6f).coerceIn(0f, 320f)
        } else {
            derivedSpeedKmh
        }
        val bearing = when {
            activeLoc.hasBearing() && (speed ?: 0f) >= MIN_BEARING_SPEED_KMH ->
                normalizeDegrees(activeLoc.bearing).also { cachedBearingDeg = it }
            else -> cachedBearingDeg
        }
        return Snapshot(
            hasFix = true,
            speedKmh = speed,
            bearingDeg = bearing,
            altitudeMeters = if (activeLoc.hasAltitude()) activeLoc.altitude else null,
            accuracyMeters = if (activeLoc.hasAccuracy()) activeLoc.accuracy else null,
            satellitesUsed = satellitesUsed,
            satellitesTotal = satellitesTotal,
            updatedAtMs = updatedAtMs,
        )
    }

    fun latestSpeedKmh(): Float? = read().let { if (it.hasFix) it.speedKmh else null }

    companion object {
        private const val EARTH_RADIUS_METERS = 6_371_000.0
        private const val FIX_STALE_MS = 5_000L
        private const val MIN_BEARING_SPEED_KMH = 3.5f

        internal fun normalizeDegrees(deg: Float): Float {
            if (!deg.isFinite()) return 0f
            val mod = deg % 360f
            return if (mod < 0f) mod + 360f else mod
        }

        internal fun compassDirectionLabel(bearingDeg: Float?): String {
            val deg = bearingDeg?.takeIf { it.isFinite() } ?: return "--"
            val norm = normalizeDegrees(deg)
            val labels = arrayOf("正北", "东北", "正东", "东南", "正南", "西南", "正西", "西北")
            val index = (((norm + 22.5f) / 45f).toInt()) % 8
            return labels[index]
        }

        internal fun formatDurationSeconds(totalSeconds: Long): String {
            val safe = totalSeconds.coerceAtLeast(0L)
            val hours = safe / 3600L
            val minutes = (safe % 3600L) / 60L
            val seconds = safe % 60L
            return if (hours > 0L) {
                String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format(Locale.US, "%02d:%02d", minutes, seconds)
            }
        }

        internal fun deriveSpeedKmh(
            lat1: Double,
            lon1: Double,
            t1Ms: Long,
            lat2: Double,
            lon2: Double,
            t2Ms: Long,
        ): Float? {
            val dtMs = t2Ms - t1Ms
            if (dtMs !in 250L..10_000L) return null
            val dist = haversineMeters(lat1, lon1, lat2, lon2)
            if (dist < 1.2) return 0f
            val kmh = ((dist / (dtMs / 1000.0)) * 3.6).toFloat()
            return kmh.takeIf { it.isFinite() && it in 0f..320f }
        }

        internal fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val phi1 = Math.toRadians(lat1)
            val phi2 = Math.toRadians(lat2)
            val dPhi = Math.toRadians(lat2 - lat1)
            val dLambda = Math.toRadians(lon2 - lon1)
            val a = sin(dPhi / 2.0) * sin(dPhi / 2.0) +
                cos(phi1) * cos(phi2) * sin(dLambda / 2.0) * sin(dLambda / 2.0)
            return 2.0 * EARTH_RADIUS_METERS * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        }
    }
}
