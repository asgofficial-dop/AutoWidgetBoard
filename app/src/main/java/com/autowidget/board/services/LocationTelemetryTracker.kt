package com.autowidget.board.services

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.BatteryManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.autowidget.board.data.LiveDashboardHub

/**
 * Tracks GPS location, speed, heading bearing, accuracy, and phone battery state.
 */
class LocationTelemetryTracker(private val context: Context) {

    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private var isStarted = false
    private var lastBearing = 0f

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            publishBattery(intent)
        }
    }

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            publishLocation(location)
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun start() {
        if (isStarted) {
            LiveDashboardHub.updatePermissions { it.copy(hasLocationPermission = hasLocationPermission()) }
            return
        }
        isStarted = true

        // Register battery updates
        val sticky = runCatching {
            context.registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        publishBattery(sticky)

        val permitted = hasLocationPermission()
        LiveDashboardHub.updatePermissions { it.copy(hasLocationPermission = permitted) }
        if (!permitted) return
        val lm = locationManager ?: return

        runCatching {
            val lastGps = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            val lastNet = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            val bestLast = listOfNotNull(lastGps, lastNet).maxByOrNull { it.time }
            if (bestLast != null) publishLocation(bestLast)

            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    1000L,
                    1f,
                    locationListener,
                    Looper.getMainLooper()
                )
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    5000L,
                    10f,
                    locationListener,
                    Looper.getMainLooper()
                )
            }
        }
    }

    fun stop() {
        if (!isStarted) return
        isStarted = false
        runCatching { context.unregisterReceiver(batteryReceiver) }
        runCatching { locationManager?.removeUpdates(locationListener) }
    }

    fun restartForPermissionChange() {
        stop()
        start()
    }

    private fun publishBattery(intent: Intent?) {
        intent ?: return
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 100
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        LiveDashboardHub.updateTelemetry {
            it.copy(batteryPercent = pct, isCharging = charging)
        }
    }

    private fun publishLocation(loc: Location) {
        val speed = if (loc.hasSpeed()) loc.speed.coerceAtLeast(0f) else 0f
        if (loc.hasBearing() && speed > 0.7f) {
            lastBearing = loc.bearing
        }
        LiveDashboardHub.updateTelemetry {
            it.copy(
                latitude = loc.latitude,
                longitude = loc.longitude,
                speedMps = speed,
                bearingDeg = lastBearing,
                accuracyMeters = if (loc.hasAccuracy()) loc.accuracy else 0f,
                hasLocation = true,
                lastLocationAtMs = System.currentTimeMillis()
            )
        }
    }
}
