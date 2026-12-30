package com.example.data

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.BatteryManager
import android.os.Bundle
import android.os.Debug
import android.os.Looper
import androidx.core.content.ContextCompat

enum class TelemetrySource(val label: String) {
    LIVE_GPS("LIVE GPS"),
    SCOOTER_UNIT("HEAD UNIT"),
    STANDBY("GPS READY"),
    NO_PERMISSION("GPS OFF"),
}

data class DeviceHealthSnapshot(
    val batteryPct: Float,
    val isCharging: Boolean,
    val batteryTempC: Float,
    val batteryVoltageV: Float,
    val ramUsedMb: Int,
    val ramTotalMb: Int,
    val appRamUsedMb: Int,
    val isLowRamDevice: Boolean,
    val olaServiceDetected: Boolean,
)

/**
 * Lightweight real hardware telemetry reader (no mock/demo loops).
 * Reads real Android BatteryManager, ActivityManager RAM, and LocationManager GPS speed.
 * Also checks cleanly if Ola S1 / vehicle head-unit services exist without crashing on phones.
 */
class RealVehicleSensors(private val context: Context) {

    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager

    private var activeListener: LocationListener? = null
    private var lastLocation: Location? = null

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun readDeviceHealth(): DeviceHealthSnapshot {
        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()

        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100f / scale) else 0f

        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val rawTemp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = if (rawTemp > 0) rawTemp / 10f else 0f

        val rawVoltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val voltageV = if (rawVoltageMv > 0) rawVoltageMv / 1000f else 0f

        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)
        val totalMb = (memInfo.totalMem / (1024L * 1024L)).toInt().coerceAtLeast(1)
        val availMb = (memInfo.availMem / (1024L * 1024L)).toInt().coerceAtLeast(0)
        val usedMb = (totalMb - availMb).coerceAtLeast(0)
        val appRamMb = (Debug.getNativeHeapAllocatedSize() / (1024L * 1024L)).toInt()
            .coerceAtLeast(((Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024L * 1024L)).toInt())

        val olaDetected = detectOlaHeadUnitPackage()

        return DeviceHealthSnapshot(
            batteryPct = batteryPct,
            isCharging = isCharging,
            batteryTempC = tempC,
            batteryVoltageV = voltageV,
            ramUsedMb = usedMb,
            ramTotalMb = totalMb,
            appRamUsedMb = appRamMb.coerceAtLeast(1),
            isLowRamDevice = activityManager?.isLowRamDevice == true || totalMb <= 3500,
            olaServiceDetected = olaDetected,
        )
    }

    private fun detectOlaHeadUnitPackage(): Boolean {
        val pm = context.packageManager
        val knownPackages = listOf(
            "com.olaelectric.companion",
            "com.olaelectric.hmi",
            "com.olaelectric.vehicleservice",
        )
        return knownPackages.any { pkg ->
            runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
        }
    }

    @SuppressLint("MissingPermission")
    fun startGpsTracking(
        onSpeedUpdate: (speedKmh: Float, deltaKm: Float, accuracyM: Float) -> Unit,
        onStatusChanged: (String) -> Unit,
    ) {
        stopGpsTracking()
        val lm = locationManager ?: run {
            onStatusChanged("Location service unavailable")
            return
        }
        if (!hasLocationPermission()) {
            onStatusChanged("Location permission needed for live speed")
            return
        }

        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                val speedMs = if (location.hasSpeed()) {
                    location.speed.coerceAtLeast(0f)
                } else {
                    val prev = lastLocation
                    if (prev != null) {
                        val dtSec = (location.time - prev.time) / 1000f
                        if (dtSec > 0.2f) (prev.distanceTo(location) / dtSec).coerceAtLeast(0f) else 0f
                    } else 0f
                }
                val speedKmh = (speedMs * 3.6f).let { if (it < 1.2f) 0f else it }
                val prev = lastLocation
                val deltaKm = if (prev != null) {
                    val dMeters = prev.distanceTo(location)
                    // Filter noisy jitter
                    if (dMeters in 2.5f..500f) dMeters / 1000f else 0f
                } else 0f
                lastLocation = location
                val acc = if (location.hasAccuracy()) location.accuracy else 0f
                onSpeedUpdate(speedKmh, deltaKm, acc)
            }

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            override fun onProviderEnabled(provider: String) {
                onStatusChanged("Searching GPS satellites...")
            }
            override fun onProviderDisabled(provider: String) {
                onStatusChanged("Turn on GPS for live scooter speed")
            }
        }

        activeListener = listener
        val gpsEnabled = runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
        val netEnabled = runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)

        if (!gpsEnabled && !netEnabled) {
            onStatusChanged("GPS is turned off")
            return
        }

        runCatching {
            if (gpsEnabled) {
                lm.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    1000L, // 1 Hz lightweight polling to save Ola S1 CPU & battery
                    1.0f,
                    listener,
                    Looper.getMainLooper(),
                )
            }
            if (netEnabled) {
                lm.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    3000L,
                    5.0f,
                    listener,
                    Looper.getMainLooper(),
                )
            }
            onStatusChanged("Searching GPS signal...")
        }.onFailure {
            onStatusChanged("GPS listener error")
        }
    }

    fun stopGpsTracking() {
        val listener = activeListener ?: return
        runCatching { locationManager?.removeUpdates(listener) }
        activeListener = null
        lastLocation = null
    }
}
