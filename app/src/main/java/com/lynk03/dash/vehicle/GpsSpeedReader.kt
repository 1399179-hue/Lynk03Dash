package com.lynk03.dash.vehicle

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock

/**
 * Lightweight Android GNSS fallback so vehicle speed remains usable even without OBD-II or ECARX.
 */
class GpsSpeedReader(context: Context) {
    private val appContext = context.applicationContext
    private val locationManager = appContext.getSystemService(LocationManager::class.java)
    @Volatile private var started = false
    @Volatile private var latestLocation: Location? = null
    @Volatile private var updatedAtMs = 0L

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            latestLocation = location
            updatedAtMs = SystemClock.elapsedRealtime()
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
            manager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                250L,
                0f,
                listener,
                Looper.getMainLooper(),
            )
            started = true
            true
        }.getOrDefault(false)
    }

    fun stop() {
        if (!started) return
        started = false
        runCatching { locationManager?.removeUpdates(listener) }
    }

    fun latestSpeedKmh(): Float? {
        val loc = latestLocation ?: return null
        if (SystemClock.elapsedRealtime() - updatedAtMs > 5_000L) return null
        if (!loc.hasSpeed()) return null
        return (loc.speed * 3.6f).coerceIn(0f, 320f)
    }
}
