package com.example.data

import androidx.compose.runtime.Immutable

enum class DriveMode(
    val label: String,
    val maxSpeedKmh: Int,
    val maxPowerKw: Float,
    val efficiencyWhKm: Float,
    val rangeFactor: Float,
) {
    ECO("ECO", 45, 2.2f, 22.0f, 1.0f),
    NORMAL("NORMAL", 85, 5.2f, 28.5f, 0.80f),
    SPORT("SPORT", 100, 7.6f, 34.0f, 0.68f),
    HYPER("HYPER", 120, 11.0f, 41.0f, 0.56f),
    DIY("DIY", 95, 6.8f, 31.0f, 0.74f),
}

enum class RegenLevel(val label: String, val maxRegenKw: Float) {
    OFF("Off", 0.0f),
    LOW("Low", 1.4f),
    DEFAULT("Default", 2.6f),
    HIGH("High", 3.8f),
}

enum class HeadlampMode(val label: String) {
    OFF("Off"),
    LOW("Low"),
    HIGH("High"),
    AUTO("Auto"),
}

enum class ChargerType(val label: String, val maxPowerKw: Float) {
    PORTABLE("Portable 750W", 0.75f),
    FAST("Fast 3.5kW", 3.5f),
    HYPER("Hyper 6kW", 6.0f),
}

enum class CruiseMode { OFF, STANDBY, ACTIVE }

enum class TurnSignal { OFF, LEFT, RIGHT, HAZARD }

enum class VehicleState { PARKED, READY, RIDING, CHARGING }

enum class DashScreen {
    DASHBOARD,
    BROWSER,
    STUDIO,
    CHARGING,
    DIAGNOSTICS,
    SETTINGS,
    LOCKED,
}

enum class DiagTab(val label: String) {
    OVERVIEW("Overview"),
    BATTERY("Battery"),
    LIVE("Live"),
    FAULTS("Faults"),
    SYSTEM("System"),
}

enum class SafetyAlertType(val title: String, val message: String, val isCritical: Boolean) {
    SIDE_STAND("Side Stand Down", "Retract the side stand before throttling.", false),
    LOW_BATTERY("Low Battery", "Pack charge is at or below 20%. Eco mode recommended.", false),
    FALL_DETECTED("Fall Detected", "Tilt sensor triggered. Tap I'm OK to clear warning.", true),
}

@Immutable
data class FaultEntry(
    val controller: String, // BMS, MCU, VCU
    val code: String,
    val description: String,
    val isActive: Boolean = true,
)

@Immutable
data class ChargeSessionRecord(
    val id: Long,
    val timestampLabel: String,
    val startSoc: Int,
    val endSoc: Int,
    val energyKwh: Float,
    val durationMinutes: Int,
    val peakPowerKw: Float,
    val avgPowerKw: Float,
    val chargerLabel: String,
)

@Immutable
data class CustomRideConfig(
    val topSpeedKmh: Int = 95,
    val powerPercent: Int = 80,
    val throttleResponse: Int = 65,
    val regenPercent: Int = 70,
)

@Immutable
data class DashPreferences(
    val paletteId: String = "dark",
    val autoDayNight: Boolean = false,
    val useMiles: Boolean = false,
    val useFahrenheit: Boolean = false,
    val regenLevel: RegenLevel = RegenLevel.DEFAULT,
    val chargeLimitPct: Int = 100,
    val passcode: String = "1234",
    val customRide: CustomRideConfig = CustomRideConfig(),
    val customDashboard: CustomDashboardConfig = CustomDashboardConfig(),
    val savedPresets: List<SavedDashboardPreset> = emptyList(),
    val liteMode: Boolean = true,
    val readOnlySafety: Boolean = true,
    val savedScooterAddress: String = "",
    val autoCleanBrowser: Boolean = true,
)

@Immutable
data class VehicleTelemetry(
    val vehicleState: VehicleState = VehicleState.READY,
    val locked: Boolean = false,
    val driveMode: DriveMode = DriveMode.NORMAL,
    val telemetrySource: TelemetrySource = TelemetrySource.STANDBY,
    val gpsActive: Boolean = false,
    val gpsAccuracyM: Float = 0f,
    val gpsStatusText: String = "Tap Enable GPS for real speed",
    val olaServiceDetected: Boolean = false,
    val hhmisSnapshot: com.example.data.hhmis.HhmisSnapshot = com.example.data.hhmis.HhmisSnapshot(),
    val networkLink: NetworkLinkSnapshot = NetworkLinkSnapshot(),
    val scooterName: String = "",
    val hardwareInfo: Map<Int, String> = emptyMap(),
    val batteryEffTempC: Float = 0f,
    val batteryMinTempC: Float = 0f,
    val batteryMaxTempC: Float = 0f,
    val batteryHealthGood: Boolean? = null,
    val chargeStatusLabel: String = "No scooter data",
    val minutesToFullCharge: Int = 0,
    val deviceBatteryPct: Float = 0f,
    val deviceBatteryVoltageV: Float = 0f,
    val deviceBatteryTempC: Float = 0f,
    val deviceCharging: Boolean = false,
    val isLowRamDevice: Boolean = false,
    val speedKmh: Float = 0f,
    val powerKw: Float = 0f,
    val maxDischargeLimitKw: Float = 8.5f,
    val maxRegenLimitKw: Float = 3.8f,
    val socPct: Float = 0f,
    val sohPct: Float = 0f,
    val packVoltageV: Float = 0f,
    val packCurrentA: Float = 0f,
    val measuredCapacityKwh: Float = 0f,
    val nominalCapacityKwh: Float = 0f,
    val trueRangeKm: Int = 0,
    val stockRangeKm: Int = 0,
    val odometerKm: Float = 0f,
    val tripAKm: Float = 0f,
    val tripBKm: Float = 0f,
    val avgEfficiencyWhKm: Float = 0f,
    val topSpeedSeenKmh: Int = 0,
    val motorRpm: Int = 0,
    val torqueNm: Float = 0f,
    val motorTempC: Float = 0f,
    val mcuTempC: Float = 0f,
    val pduTempC: Float = 0f,
    val packTempsC: List<Float> = emptyList(),
    val cellVoltagesV: List<Float> = emptyList(),
    val throttleVoltageV: Float = 0f,
    val brakeActive: Boolean = false,
    val cruiseMode: CruiseMode = CruiseMode.OFF,
    val cruiseSetKmh: Int = 0,
    val hillHoldActive: Boolean = false,
    val reverseActive: Boolean = false,
    val sideStandDown: Boolean = false,
    val trunkOpen: Boolean = false,
    val headlampMode: HeadlampMode = HeadlampMode.OFF,
    val turnSignal: TurnSignal = TurnSignal.OFF,
    val isCharging: Boolean = false,
    val chargerType: ChargerType = ChargerType.FAST,
    val chargingPowerKw: Float = 0f,
    val chargeSessionEnergyKwh: Float = 0f,
    val chargeSessionElapsedSec: Float = 0f,
    val chargeSessionPeakKw: Float = 0f,
    val chargeSessionStartSoc: Int = 0,
    val brightnessPct: Int = 80,
    val volumePct: Int = 60,
    val headUnitRamUsedMb: Int = 0,
    val headUnitRamTotalMb: Int = 1,
    val appRamUsedMb: Int = 0,
    val safeModeActive: Boolean = false,
    val activeFaults: List<FaultEntry> = emptyList(),
    val safetyAlert: SafetyAlertType? = null,
    val chargeHistory: List<ChargeSessionRecord> = emptyList(),
    val toastMessage: String? = null,
) {
    val isScooterLive: Boolean get() = hhmisSnapshot.linkState == com.example.data.hhmis.HhmisLinkState.CONNECTED
    val maxCellV: Float get() = cellVoltagesV.maxOrNull() ?: 0f
    val minCellV: Float get() = cellVoltagesV.minOrNull() ?: 0f
    val avgCellV: Float get() = if (cellVoltagesV.isEmpty()) 0f else cellVoltagesV.average().toFloat()
    val cellDeltaMv: Int get() = if (cellVoltagesV.isEmpty()) 0 else ((maxCellV - minCellV) * 1000f).toInt()
    val isRegenActive: Boolean get() = powerKw < -0.15f
    val powerLimited: Boolean get() = socPct in 1f..20f
    val estimatedTimeToFullMin: Int
        get() {
            if (!isCharging || chargingPowerKw <= 0.1f || measuredCapacityKwh <= 0f) return 0
            val remainingKwh = ((100f - socPct).coerceAtLeast(0f) / 100f) * measuredCapacityKwh
            return ((remainingKwh / chargingPowerKw) * 60f).toInt().coerceAtLeast(1)
        }
}

const val KM_PER_MILE = 1.609344f
const val MI_PER_KM = 1f / KM_PER_MILE

fun formatSpeed(kmh: Float, useMiles: Boolean): Int {
    return if (useMiles) (kmh * MI_PER_KM).toInt() else kmh.toInt()
}

fun formatDistance(km: Float, useMiles: Boolean): String {
    val value = if (useMiles) km * MI_PER_KM else km
    return String.format("%.1f", value)
}

fun formatRange(km: Int, useMiles: Boolean): Int {
    return if (useMiles) (km * MI_PER_KM).toInt() else km
}

fun formatTemp(celsius: Float, useFahrenheit: Boolean): String {
    return if (useFahrenheit) {
        "${(celsius * 9f / 5f + 32f).toInt()}°F"
    } else {
        "${celsius.toInt()}°C"
    }
}
