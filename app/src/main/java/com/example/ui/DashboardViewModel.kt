package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChargerType
import com.example.data.CruiseMode
import com.example.data.CustomDashboardConfig
import com.example.data.CustomRideConfig
import com.example.data.DashPreferences
import com.example.data.DashScreen
import com.example.data.DashSkinStyle
import com.example.data.DiagTab
import com.example.data.DriveMode
import com.example.data.FaultCodeRepository
import com.example.data.FaultEntry
import com.example.data.HeadlampMode
import com.example.data.PrefsRepository
import com.example.data.RealVehicleSensors
import com.example.data.RegenLevel
import com.example.data.SafetyAlertType
import com.example.data.SavedDashboardPreset
import com.example.data.TelemetrySource
import com.example.data.TurnSignal
import com.example.data.VehicleState
import com.example.data.VehicleTelemetry
import com.example.data.parseHexColorOrFallback
import com.example.ui.theme.DashPalette
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.max

/**
 * Lightweight, zero-demo production ViewModel:
 * - No wasteful 20Hz physics loops or fake data/contacts.
 * - Uses real Android LocationManager GPS speed, BatteryManager, and ActivityManager RAM.
 * - Safely checks if Ola S1 head-unit packages are present without crashing on phones.
 * - Polls device health at a gentle 0.33 Hz (every 3s) only while foregrounded.
 */
class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = PrefsRepository(application)
    private val faultRepo = FaultCodeRepository(application)
    private val sensors = RealVehicleSensors(application)

    val preferences: StateFlow<DashPreferences> = prefsRepo.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = DashPreferences(),
    )

    private val _telemetry = MutableStateFlow(VehicleTelemetry())
    val telemetry: StateFlow<VehicleTelemetry> = _telemetry.asStateFlow()

    private val _currentScreen = MutableStateFlow(DashScreen.DASHBOARD)
    val currentScreen: StateFlow<DashScreen> = _currentScreen.asStateFlow()

    private val _diagTab = MutableStateFlow(DiagTab.OVERVIEW)
    val diagTab: StateFlow<DiagTab> = _diagTab.asStateFlow()

    private val _controlPanelOpen = MutableStateFlow(false)
    val controlPanelOpen: StateFlow<Boolean> = _controlPanelOpen.asStateFlow()

    private val _faultCatalog = MutableStateFlow<List<FaultEntry>>(emptyList())
    val faultCatalog: StateFlow<List<FaultEntry>> = _faultCatalog.asStateFlow()

    private val _pinInput = MutableStateFlow("")
    val pinInput: StateFlow<String> = _pinInput.asStateFlow()

    private val _pinError = MutableStateFlow<String?>(null)
    val pinError: StateFlow<String?> = _pinError.asStateFlow()

    private val _lockoutSeconds = MutableStateFlow(0)
    val lockoutSeconds: StateFlow<Int> = _lockoutSeconds.asStateFlow()

    private var healthJob: Job? = null
    private var toastJob: Job? = null
    private var lockoutJob: Job? = null
    private var isAppForeground = true

    init {
        refreshDeviceHealth()
        if (sensors.hasLocationPermission()) {
            startGps()
        }
        viewModelScope.launch {
            _faultCatalog.value = faultRepo.loadCatalog()
        }
        startLightweightHealthMonitor()
    }

    fun onLifecycleChanged(foreground: Boolean) {
        isAppForeground = foreground
        if (foreground) {
            refreshDeviceHealth()
            startLightweightHealthMonitor()
            if (_telemetry.value.gpsActive && sensors.hasLocationPermission()) {
                startGps()
            }
        } else {
            healthJob?.cancel()
            healthJob = null
            // Keep GPS stopped in background to protect Ola S1 battery/CPU
            sensors.stopGpsTracking()
        }
    }

    private fun startLightweightHealthMonitor() {
        healthJob?.cancel()
        healthJob = viewModelScope.launch {
            while (isActive && isAppForeground) {
                refreshDeviceHealth()
                // Very light 3s poll interval (5s when Lite Mode is ON)
                val intervalMs = if (preferences.value.liteMode) 5000L else 3000L
                delay(intervalMs)
            }
        }
    }

    fun refreshDeviceHealth() {
        val snap = sensors.readDeviceHealth()
        _telemetry.update { current ->
            val source = when {
                snap.olaServiceDetected -> TelemetrySource.SCOOTER_UNIT
                current.gpsActive && sensors.hasLocationPermission() -> TelemetrySource.LIVE_GPS
                !sensors.hasLocationPermission() -> TelemetrySource.NO_PERMISSION
                else -> TelemetrySource.STANDBY
            }
            val nextState = when {
                current.locked -> VehicleState.PARKED
                snap.isCharging -> VehicleState.CHARGING
                current.speedKmh > 1.2f -> VehicleState.RIDING
                else -> VehicleState.READY
            }
            current.copy(
                vehicleState = nextState,
                telemetrySource = source,
                socPct = snap.batteryPct,
                isCharging = snap.isCharging,
                packVoltageV = snap.batteryVoltageV,
                motorTempC = snap.batteryTempC,
                headUnitRamUsedMb = snap.ramUsedMb,
                headUnitRamTotalMb = snap.ramTotalMb,
                appRamUsedMb = snap.appRamUsedMb,
                isLowRamDevice = snap.isLowRamDevice,
                olaServiceDetected = snap.olaServiceDetected,
            )
        }
    }

    fun hasLocationPermission(): Boolean = sensors.hasLocationPermission()

    fun startGps() {
        if (!sensors.hasLocationPermission()) {
            _telemetry.update {
                it.copy(
                    gpsActive = false,
                    telemetrySource = TelemetrySource.NO_PERMISSION,
                    gpsStatusText = "Allow Location permission for live GPS speed",
                )
            }
            return
        }
        _telemetry.update {
            it.copy(
                gpsActive = true,
                telemetrySource = TelemetrySource.LIVE_GPS,
                gpsStatusText = "Searching GPS signal...",
            )
        }
        sensors.startGpsTracking(
            onSpeedUpdate = { speedKmh, deltaKm, accuracyM ->
                _telemetry.update { current ->
                    current.copy(
                        speedKmh = speedKmh,
                        tripAKm = current.tripAKm + deltaKm,
                        tripBKm = current.tripBKm + deltaKm,
                        odometerKm = current.odometerKm + deltaKm,
                        topSpeedSeenKmh = max(current.topSpeedSeenKmh, speedKmh.toInt()),
                        gpsAccuracyM = accuracyM,
                        gpsStatusText = if (accuracyM > 0f) "GPS live · ±${accuracyM.toInt()}m" else "GPS live",
                        vehicleState = when {
                            current.locked -> VehicleState.PARKED
                            current.isCharging -> VehicleState.CHARGING
                            speedKmh > 1.2f -> VehicleState.RIDING
                            else -> VehicleState.READY
                        },
                    )
                }
            },
            onStatusChanged = { msg ->
                _telemetry.update { it.copy(gpsStatusText = msg) }
            },
        )
        showToast("Live GPS enabled")
    }

    fun stopGps() {
        sensors.stopGpsTracking()
        _telemetry.update {
            it.copy(
                gpsActive = false,
                speedKmh = 0f,
                telemetrySource = if (it.olaServiceDetected) TelemetrySource.SCOOTER_UNIT else TelemetrySource.STANDBY,
                gpsStatusText = "GPS paused (battery saver)",
            )
        }
        showToast("GPS paused")
    }

    fun resolvePalette(prefs: DashPreferences): DashPalette {
        val chosen = DashPalette.byId(prefs.paletteId)
        val dayNightAdjusted = if (!prefs.autoDayNight) {
            chosen
        } else {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val isDay = hour in 6..17
            if (isDay && !chosen.isLight) DashPalette.Light
            else if (!isDay && chosen.isLight) DashPalette.Dark
            else chosen
        }
        val custom = prefs.customDashboard
        return if (!custom.useCustomAccents) {
            dayNightAdjusted
        } else {
            dayNightAdjusted.copy(
                eco = parseHexColorOrFallback(custom.ecoColorHex, dayNightAdjusted.eco),
                normal = parseHexColorOrFallback(custom.normalColorHex, dayNightAdjusted.normal),
                sport = parseHexColorOrFallback(custom.sportColorHex, dayNightAdjusted.sport),
                hyper = parseHexColorOrFallback(custom.hyperColorHex, dayNightAdjusted.hyper),
            )
        }
    }

    // --- Navigation ---
    fun navigate(screen: DashScreen) {
        if (_telemetry.value.locked && screen != DashScreen.LOCKED) {
            showToast("Unlock scooter with passcode first")
            return
        }
        _currentScreen.value = screen
        _controlPanelOpen.value = false
    }

    fun selectDiagTab(tab: DiagTab) {
        _diagTab.value = tab
    }

    fun setControlPanelOpen(open: Boolean) {
        _controlPanelOpen.value = open
    }

    // --- Controls ---
    fun setDriveMode(mode: DriveMode) {
        _telemetry.update { it.copy(driveMode = mode, reverseActive = false) }
        showToast("${mode.label} profile")
    }

    fun toggleCruise() {
        _telemetry.update { current ->
            if (current.cruiseMode == CruiseMode.ACTIVE) {
                showToast("Cruise indicator off")
                current.copy(cruiseMode = CruiseMode.OFF, cruiseSetKmh = 0)
            } else {
                val target = current.speedKmh.toInt()
                showToast(if (target > 0) "Target speed $target km/h" else "Move to set target speed")
                current.copy(cruiseMode = CruiseMode.ACTIVE, cruiseSetKmh = target, hillHoldActive = false)
            }
        }
    }

    fun toggleHillHold() {
        _telemetry.update { current ->
            val next = !current.hillHoldActive
            showToast(if (next) "Hill Hold marker on" else "Hill Hold marker off")
            current.copy(hillHoldActive = next)
        }
    }

    fun toggleReverse() {
        _telemetry.update { current ->
            val next = !current.reverseActive
            showToast(if (next) "Reverse indicator on" else "Forward indicator")
            current.copy(reverseActive = next)
        }
    }

    fun toggleSideStand() {
        _telemetry.update { current ->
            val next = !current.sideStandDown
            current.copy(
                sideStandDown = next,
                safetyAlert = if (next) SafetyAlertType.SIDE_STAND else null,
            )
        }
    }

    fun toggleTurnSignal(target: TurnSignal) {
        _telemetry.update { current ->
            current.copy(turnSignal = if (current.turnSignal == target) TurnSignal.OFF else target)
        }
    }

    fun cycleHeadlamp() {
        _telemetry.update { current ->
            val values = HeadlampMode.entries
            val next = values[(values.indexOf(current.headlampMode) + 1) % values.size]
            showToast("Headlamp: ${next.label}")
            current.copy(headlampMode = next)
        }
    }

    fun toggleTrunk() {
        _telemetry.update { current ->
            val next = !current.trunkOpen
            showToast(if (next) "Boot indicator open" else "Boot indicator closed")
            current.copy(trunkOpen = next)
        }
    }

    fun setBrightness(pct: Int) {
        _telemetry.update { it.copy(brightnessPct = pct.coerceIn(15, 100)) }
    }

    fun setVolume(pct: Int) {
        _telemetry.update { it.copy(volumePct = pct.coerceIn(0, 100)) }
    }

    fun resetTripA() {
        _telemetry.update { it.copy(tripAKm = 0f) }
        showToast("Trip A reset")
    }

    fun selectChargerType(type: ChargerType) {
        _telemetry.update { it.copy(chargerType = type) }
    }

    // --- Lock & Passcode ---
    fun lockScooter() {
        sensors.stopGpsTracking()
        _telemetry.update {
            it.copy(
                locked = true,
                gpsActive = false,
                vehicleState = VehicleState.PARKED,
                speedKmh = 0f,
                cruiseMode = CruiseMode.OFF,
            )
        }
        _pinInput.value = ""
        _pinError.value = null
        _controlPanelOpen.value = false
        _currentScreen.value = DashScreen.LOCKED
    }

    fun appendPinDigit(digit: String) {
        if (_lockoutSeconds.value > 0 || _pinInput.value.length >= 4) return
        val next = _pinInput.value + digit
        _pinInput.value = next
        _pinError.value = null
        if (next.length == 4) verifyPin(next)
    }

    fun deletePinDigit() {
        if (_lockoutSeconds.value > 0) return
        if (_pinInput.value.isNotEmpty()) {
            _pinInput.value = _pinInput.value.dropLast(1)
            _pinError.value = null
        }
    }

    private fun verifyPin(entered: String) {
        if (entered == preferences.value.passcode) {
            _failedPinAttempts.value = 0
            _pinInput.value = ""
            _pinError.value = null
            _telemetry.update { it.copy(locked = false, vehicleState = VehicleState.READY) }
            _currentScreen.value = DashScreen.DASHBOARD
            showToast("Unlocked")
        } else {
            val fails = _failedPinAttempts.value + 1
            _failedPinAttempts.value = fails
            _pinInput.value = ""
            if (fails >= 5) {
                startLockout(15)
                _pinError.value = "Too many tries. Wait 15s."
            } else {
                _pinError.value = "Incorrect passcode ($fails/5)"
            }
        }
    }

    private val _failedPinAttempts = MutableStateFlow(0)

    private fun startLockout(seconds: Int) {
        lockoutJob?.cancel()
        lockoutJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                _lockoutSeconds.value = remaining
                delay(1000L)
                remaining--
            }
            _lockoutSeconds.value = 0
            _failedPinAttempts.value = 0
            _pinError.value = null
        }
    }

    // --- Safety ---
    fun triggerSafetyAlert(alert: SafetyAlertType) {
        _telemetry.update { it.copy(safetyAlert = alert) }
        _controlPanelOpen.value = false
    }

    fun dismissSafetyAlert() {
        _telemetry.update { current ->
            val clearStand = current.safetyAlert == SafetyAlertType.SIDE_STAND
            current.copy(safetyAlert = null, sideStandDown = if (clearStand) false else current.sideStandDown)
        }
    }

    fun toggleSafeMode() {
        _telemetry.update { current ->
            val next = !current.safeModeActive
            showToast(if (next) "Safe Mode enabled" else "Safe Mode exited")
            current.copy(safeModeActive = next)
        }
    }

    // --- Preferences ---
    fun setPalette(id: String) = viewModelScope.launch { prefsRepo.setPalette(id) }
    fun setAutoDayNight(enabled: Boolean) = viewModelScope.launch { prefsRepo.setAutoDayNight(enabled) }
    fun setUseMiles(enabled: Boolean) = viewModelScope.launch { prefsRepo.setUseMiles(enabled) }
    fun setUseFahrenheit(enabled: Boolean) = viewModelScope.launch { prefsRepo.setUseFahrenheit(enabled) }
    fun setRegenLevel(level: RegenLevel) = viewModelScope.launch { prefsRepo.setRegenLevel(level) }
    fun setChargeLimit(limitPct: Int) = viewModelScope.launch { prefsRepo.setChargeLimit(limitPct) }
    fun setLiteMode(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setLiteMode(enabled)
        showToast(if (enabled) "Lite Mode ON (low CPU/RAM)" else "Full animations ON")
    }
    fun updateCustomRide(config: CustomRideConfig) = viewModelScope.launch { prefsRepo.setCustomRide(config) }
    fun updatePasscode(newCode: String) = viewModelScope.launch {
        if (newCode.length == 4 && newCode.all { it.isDigit() }) {
            prefsRepo.setPasscode(newCode)
            showToast("Passcode updated")
        }
    }

    // --- Custom Dashboard Studio ---
    fun updateCustomDashboard(config: CustomDashboardConfig) = viewModelScope.launch {
        prefsRepo.saveCustomDashboard(config, preferences.value.paletteId)
    }

    fun selectDashSkin(skin: DashSkinStyle) = viewModelScope.launch {
        val current = preferences.value
        prefsRepo.saveCustomDashboard(current.customDashboard.copy(skinStyle = skin), current.paletteId)
        showToast("${skin.label} style active")
    }

    fun uploadWallpaper(uri: Uri) = viewModelScope.launch {
        val savedPath = prefsRepo.copyWallpaperToInternal(uri)
        if (savedPath != null) {
            val current = preferences.value
            prefsRepo.saveCustomDashboard(current.customDashboard.copy(wallpaperPath = savedPath), current.paletteId)
            showToast("Wallpaper uploaded!")
        } else {
            showToast("Could not load selected image")
        }
    }

    fun removeWallpaper() = viewModelScope.launch {
        prefsRepo.clearWallpaperFile()
        val current = preferences.value
        prefsRepo.saveCustomDashboard(current.customDashboard.copy(wallpaperPath = null), current.paletteId)
        showToast("Wallpaper removed")
    }

    fun saveCurrentAsPreset() = viewModelScope.launch {
        val current = preferences.value
        val preset = SavedDashboardPreset(
            id = System.currentTimeMillis().toString(),
            config = current.customDashboard.copy(wallpaperPath = null),
            paletteId = current.paletteId,
        )
        prefsRepo.savePresets(listOf(preset) + current.savedPresets)
        showToast("Saved '${preset.config.name}'")
    }

    fun applyPreset(preset: SavedDashboardPreset) = viewModelScope.launch {
        val current = preferences.value
        prefsRepo.setPalette(preset.paletteId)
        prefsRepo.saveCustomDashboard(
            preset.config.copy(wallpaperPath = current.customDashboard.wallpaperPath),
            preset.paletteId,
        )
        showToast("Applied '${preset.config.name}'")
    }

    fun deletePreset(id: String) = viewModelScope.launch {
        prefsRepo.savePresets(preferences.value.savedPresets.filterNot { it.id == id })
        showToast("Preset removed")
    }

    fun importDashboardJson(rawJson: String) = viewModelScope.launch {
        val current = preferences.value
        CustomDashboardConfig.fromJsonString(rawJson, current.customDashboard.wallpaperPath)
            .onSuccess { (config, paletteId) ->
                val targetPalette = paletteId ?: current.paletteId
                prefsRepo.setPalette(targetPalette)
                prefsRepo.saveCustomDashboard(config, targetPalette)
                val newPreset = SavedDashboardPreset(
                    id = System.currentTimeMillis().toString(),
                    config = config.copy(wallpaperPath = null),
                    paletteId = targetPalette,
                )
                prefsRepo.savePresets(listOf(newPreset) + current.savedPresets)
                showToast("Uploaded '${config.name}'!")
            }.onFailure {
                showToast("Invalid dashboard JSON format")
            }
    }

    fun importDashboardJsonUri(uri: Uri) = viewModelScope.launch {
        val text = runCatching {
            getApplication<Application>().contentResolver.openInputStream(uri)
                ?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
        if (text.isNullOrBlank()) showToast("Could not read JSON file")
        else importDashboardJson(text)
    }

    fun showToast(message: String) {
        toastJob?.cancel()
        _telemetry.update { it.copy(toastMessage = message) }
        toastJob = viewModelScope.launch {
            delay(2200L)
            _telemetry.update { it.copy(toastMessage = null) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        healthJob?.cancel()
        sensors.stopGpsTracking()
    }
}
