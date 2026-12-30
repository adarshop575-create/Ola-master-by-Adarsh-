package com.example.ui

import android.app.Application
import android.net.Uri
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BluetoothScanState
import com.example.data.BrowserCleanResult
import com.example.data.BrowserCleaner
import com.example.data.BrowserStorageStats
import com.example.data.ChargerType
import com.example.data.CruiseMode
import com.example.data.CustomDashboardConfig
import com.example.data.CustomRideConfig
import com.example.data.DashPreferences
import com.example.data.NetworkLinkSnapshot
import com.example.data.NetworkLinkState
import com.example.data.NetworkScooterLink
import com.example.data.RealBluetoothHelper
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
import com.example.data.hhmis.HhmisConnection
import com.example.data.hhmis.HhmisEventMapper
import com.example.data.hhmis.HhmisLinkState
import com.example.data.hhmis.HhmisSnapshot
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
 * Production zero-demo ViewModel:
 * - Binds directly to Ola S1 `com.android.hmiserverapp.VehicleParserService` via HHMIS Binder.
 * - Strictly separates real scooter telemetry from device BatteryManager/RAM and phone GPS.
 * - Never fabricates scooter voltage, motor temp, SOC, or pretends offline toggles control hardware.
 */
class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = PrefsRepository(application)
    private val faultRepo = FaultCodeRepository(application)
    private val sensors = RealVehicleSensors(application)
    private val _btState = MutableStateFlow(BluetoothScanState())
    val btState: StateFlow<BluetoothScanState> = _btState.asStateFlow()
    private val btHelper = RealBluetoothHelper(application) { next ->
        _btState.value = next
    }
    private val _connectSheetOpen = MutableStateFlow(false)
    val connectSheetOpen: StateFlow<Boolean> = _connectSheetOpen.asStateFlow()
    private val hhmis = HhmisConnection(
        context = application,
        onEvent = ::handleHhmisEvent,
        onSnapshotChanged = ::handleHhmisSnapshot,
    )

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

    private val _browserStorage = MutableStateFlow(BrowserStorageStats())
    val browserStorage: StateFlow<BrowserStorageStats> = _browserStorage.asStateFlow()

    private val _isCleaningBrowser = MutableStateFlow(false)
    val isCleaningBrowser: StateFlow<Boolean> = _isCleaningBrowser.asStateFlow()

    private val _lastBrowserClean = MutableStateFlow<BrowserCleanResult?>(null)
    val lastBrowserClean: StateFlow<BrowserCleanResult?> = _lastBrowserClean.asStateFlow()

    private var healthJob: Job? = null
    private var toastJob: Job? = null
    private var lockoutJob: Job? = null
    private var isAppForeground = true

    init {
        refreshDeviceHealth()
        refreshBrowserStorage()
        hhmis.start()
        if (sensors.hasLocationPermission()) {
            startGps()
        }
        viewModelScope.launch {
            _faultCatalog.value = faultRepo.loadCatalog()
        }
        startLightweightHealthMonitor()
    }

    fun openConnectSheet() {
        btHelper.refreshPairedDevices()
        refreshHotspotInterfaces()
        _connectSheetOpen.value = true
    }

    fun closeConnectSheet() {
        btHelper.stopScan()
        _connectSheetOpen.value = false
    }

    fun continueOfflineMode() {
        btHelper.stopScan()
        _connectSheetOpen.value = false
        showToast("Offline mode active (read-only phone sensors)")
    }

    fun refreshHotspotInterfaces() {
        viewModelScope.launch {
            val ifaces = NetworkScooterLink.readLocalHotspotInterfaces()
            _telemetry.update { current ->
                current.copy(
                    networkLink = current.networkLink.copy(localInterfaces = ifaces),
                )
            }
        }
    }

    fun connectByIpOrMac(rawAddress: String) {
        val trimmed = rawAddress.trim()
        val format = NetworkScooterLink.detectFormat(trimmed)
        _telemetry.update { current ->
            current.copy(
                networkLink = NetworkLinkSnapshot(
                    state = NetworkLinkState.CHECKING,
                    inputAddress = trimmed,
                    format = format,
                    statusDetail = "Checking $trimmed (read-only reachability check)...",
                    localInterfaces = current.networkLink.localInterfaces,
                )
            )
        }
        viewModelScope.launch {
            if (trimmed.isNotEmpty()) {
                prefsRepo.setSavedScooterAddress(trimmed)
            }
            val result = NetworkScooterLink.probeScooter(trimmed)
            _telemetry.update { it.copy(networkLink = result) }
            showToast(
                when (result.state) {
                    NetworkLinkState.REACHABLE -> "Scooter reachable (${result.latencyMs} ms)"
                    NetworkLinkState.INVALID -> "Invalid IPv4 / IPv6 / MAC address"
                    else -> "Scooter not reachable on hotspot"
                }
            )
        }
    }

    private fun canWriteToScooter(): Boolean {
        if (!hhmis.isConnected) {
            showToast("Connect to Ola S1 head unit first")
            return false
        }
        if (preferences.value.readOnlySafety) {
            showToast("Read-Only Safety ON — disable in Settings to send commands")
            return false
        }
        return true
    }

    fun refreshBluetoothDevices() = btHelper.refreshPairedDevices()
    fun startBluetoothScan() = btHelper.startScan()
    fun stopBluetoothScan() = btHelper.stopScan()
    fun openBluetoothSettings() = btHelper.openBluetoothSettings()

    fun retryScooterConnection() {
        hhmis.retryNow()
        val state = _telemetry.value.hhmisSnapshot.linkState
        showToast(
            when (state) {
                HhmisLinkState.NOT_INSTALLED -> "Ola S1 HHMIS service not installed on this device"
                HhmisLinkState.CONNECTED -> "Reconnecting to Ola S1 scooter..."
                else -> "Trying Ola S1 HHMIS connection..."
            }
        )
    }

    private fun handleHhmisSnapshot(snap: HhmisSnapshot) {
        _telemetry.update { current ->
            val hhmisPresent = snap.linkState != HhmisLinkState.NOT_INSTALLED
            val source = computeTelemetrySource(
                hhmisState = snap.linkState,
                gpsActive = current.gpsActive && sensors.hasLocationPermission(),
            )
            current.copy(
                hhmisSnapshot = snap,
                olaServiceDetected = hhmisPresent,
                telemetrySource = source,
            )
        }
    }

    private fun handleHhmisEvent(key: String, value: Any?) {
        when (key) {
            "_connected" -> {
                val up = value == true
                showToast(if (up) "Connected to Ola S1 scooter!" else "Ola S1 connection lost")
            }
            "_unlocked" -> {
                _telemetry.update { it.copy(locked = false, vehicleState = VehicleState.PARKED) }
                _pinInput.value = ""
                _pinError.value = null
                _currentScreen.value = DashScreen.DASHBOARD
                showToast("Scooter unlocked")
            }
            "_passcode" -> {
                val pair = value as? Pair<*, *>
                val ok = pair?.first == true
                val remaining = (pair?.second as? Int) ?: 0
                if (ok) {
                    _pinInput.value = ""
                    _pinError.value = null
                } else {
                    _pinInput.value = ""
                    _pinError.value = "Wrong scooter passcode ($remaining left)"
                }
            }
            else -> {
                _telemetry.update { current ->
                    HhmisEventMapper.applyEvent(current, key, value)
                }
            }
        }
    }

    private fun computeTelemetrySource(hhmisState: HhmisLinkState, gpsActive: Boolean): TelemetrySource {
        return when {
            hhmisState == HhmisLinkState.CONNECTED -> TelemetrySource.SCOOTER_LIVE
            hhmisState == HhmisLinkState.BINDING -> TelemetrySource.SCOOTER_CONNECTING
            gpsActive -> TelemetrySource.LIVE_GPS
            else -> TelemetrySource.STANDBY
        }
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
            // Stop phone GPS in background to save battery; keep HHMIS scooter link alive.
            sensors.stopGpsTracking()
        }
    }

    private fun startLightweightHealthMonitor() {
        healthJob?.cancel()
        healthJob = viewModelScope.launch {
            while (isActive && isAppForeground) {
                refreshDeviceHealth()
                val intervalMs = if (preferences.value.liteMode) 5000L else 3000L
                delay(intervalMs)
            }
        }
    }

    fun refreshDeviceHealth() {
        val snap = sensors.readDeviceHealth()
        _telemetry.update { current ->
            val source = computeTelemetrySource(
                hhmisState = current.hhmisSnapshot.linkState,
                gpsActive = current.gpsActive && sensors.hasLocationPermission(),
            )
            current.copy(
                telemetrySource = source,
                // Keep device battery strictly separate from scooter BMS values!
                deviceBatteryPct = snap.batteryPct,
                deviceBatteryVoltageV = snap.batteryVoltageV,
                deviceBatteryTempC = snap.batteryTempC,
                deviceCharging = snap.isCharging,
                headUnitRamUsedMb = snap.ramUsedMb,
                headUnitRamTotalMb = snap.ramTotalMb,
                appRamUsedMb = snap.appRamUsedMb,
                isLowRamDevice = snap.isLowRamDevice,
            )
        }
    }

    fun hasLocationPermission(): Boolean = sensors.hasLocationPermission()

    fun startGps() {
        if (!sensors.hasLocationPermission()) {
            _telemetry.update { current ->
                current.copy(
                    gpsActive = false,
                    telemetrySource = computeTelemetrySource(current.hhmisSnapshot.linkState, gpsActive = false),
                    gpsStatusText = "Allow Location permission for phone GPS speed",
                )
            }
            return
        }
        _telemetry.update { current ->
            current.copy(
                gpsActive = true,
                telemetrySource = computeTelemetrySource(current.hhmisSnapshot.linkState, gpsActive = true),
                gpsStatusText = "Searching GPS signal...",
            )
        }
        sensors.startGpsTracking(
            onSpeedUpdate = { speedKmh, deltaKm, accuracyM ->
                _telemetry.update { current ->
                    // Never overwrite real scooter wheel speed/odometer when HHMIS is live!
                    if (current.isScooterLive) {
                        current.copy(
                            gpsAccuracyM = accuracyM,
                            gpsStatusText = if (accuracyM > 0f) "Backup GPS ready · ±${accuracyM.toInt()}m" else "Backup GPS ready",
                        )
                    } else {
                        current.copy(
                            speedKmh = speedKmh,
                            tripAKm = current.tripAKm + deltaKm,
                            topSpeedSeenKmh = max(current.topSpeedSeenKmh, speedKmh.toInt()),
                            gpsAccuracyM = accuracyM,
                            gpsStatusText = if (accuracyM > 0f) "Phone GPS live · ±${accuracyM.toInt()}m" else "Phone GPS live",
                            vehicleState = when {
                                current.locked -> VehicleState.PARKED
                                speedKmh > 1.2f -> VehicleState.RIDING
                                else -> VehicleState.READY
                            },
                        )
                    }
                }
            },
            onStatusChanged = { msg ->
                _telemetry.update { it.copy(gpsStatusText = msg) }
            },
        )
    }

    fun stopGps() {
        sensors.stopGpsTracking()
        _telemetry.update { current ->
            current.copy(
                gpsActive = false,
                speedKmh = if (current.isScooterLive) current.speedKmh else 0f,
                telemetrySource = computeTelemetrySource(current.hhmisSnapshot.linkState, gpsActive = false),
                gpsStatusText = "GPS paused",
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

    // --- Real Scooter Controls (sent over HHMIS Binder when live; no fake offline simulation) ---
    fun setDriveMode(mode: DriveMode) {
        if (hhmis.isConnected) {
            showToast("Switch riding mode on handlebar switch cube")
        } else {
            _telemetry.update { it.copy(driveMode = mode) }
            showToast("${mode.label} gauge theme (connect Ola S1 for live mode)")
        }
    }

    fun toggleCruise() {
        if (!hhmis.isConnected) {
            showToast("Cruise control requires Ola S1 HHMIS connection")
            return
        }
        showToast("Use handlebar Cruise button on scooter")
    }

    fun toggleHillHold() {
        if (!hhmis.isConnected) {
            showToast("Hill Hold requires Ola S1 HHMIS connection")
            return
        }
        showToast("Hill Hold activates on brake hold when stopped")
    }

    fun toggleReverse() {
        if (!hhmis.isConnected) {
            showToast("Reverse requires Ola S1 HHMIS connection")
            return
        }
        showToast("Use handlebar Reverse switch on scooter")
    }

    fun toggleSideStand() {
        if (hhmis.isConnected) {
            showToast(if (_telemetry.value.sideStandDown) "Retract physical side stand" else "Side stand sensor active")
        } else {
            showToast("Side stand sensor requires Ola S1 HHMIS connection")
        }
    }

    fun toggleTurnSignal(target: TurnSignal) {
        if (!canWriteToScooter()) return
        val ok = when (target) {
            TurnSignal.HAZARD -> hhmis.sendIntCmd(
                "HAZARD_LIGHT_TOGGLE",
                if (_telemetry.value.turnSignal == TurnSignal.HAZARD) 0 else 1,
            )
            TurnSignal.LEFT -> hhmis.sendVoidCmd(
                if (_telemetry.value.turnSignal == TurnSignal.LEFT) "PARTY_MODE_LEFT_INDICATOR_OFF" else "PARTY_MODE_LEFT_INDICATOR_ON"
            )
            TurnSignal.RIGHT -> hhmis.sendVoidCmd(
                if (_telemetry.value.turnSignal == TurnSignal.RIGHT) "PARTY_MODE_RIGHT_INDICATOR_OFF" else "PARTY_MODE_RIGHT_INDICATOR_ON"
            )
            TurnSignal.OFF -> hhmis.sendIntCmd("HAZARD_LIGHT_TOGGLE", 0)
        }
        if (!ok) showToast("Scooter rejected indicator command")
    }

    fun cycleHeadlamp() {
        if (!canWriteToScooter()) return
        val turnOnHigh = _telemetry.value.headlampMode != HeadlampMode.HIGH
        val ok = hhmis.sendVoidCmd(if (turnOnHigh) "PARTY_MODE_HIGH_BEAM_ON" else "PARTY_MODE_HIGH_BEAM_OFF")
        if (!ok) showToast("Scooter rejected headlamp command")
    }

    fun toggleTrunk() {
        if (!canWriteToScooter()) return
        val ok = hhmis.sendVoidCmd("VOID_UNLOCK_SEAT")
        showToast(if (ok) "Boot unlock sent to scooter" else "Scooter refused boot unlock")
    }

    fun setBrightness(pct: Int) {
        val clamped = pct.coerceIn(15, 100)
        _telemetry.update { it.copy(brightnessPct = clamped) }
        if (hhmis.isConnected && !preferences.value.readOnlySafety) {
            hhmis.sendBrightness(clamped)
        }
    }

    fun setVolume(pct: Int) {
        val clamped = pct.coerceIn(0, 100)
        _telemetry.update { it.copy(volumePct = clamped) }
        if (hhmis.isConnected && !preferences.value.readOnlySafety) {
            hhmis.sendVolume(clamped)
        }
    }

    fun resetTripA() {
        if (hhmis.isConnected) {
            if (!canWriteToScooter()) return
            val ok = hhmis.sendVoidCmd("VOID_RESET_TRIPO_METER_B")
            showToast(if (ok) "Trip reset sent to scooter" else "Scooter refused trip reset")
        } else {
            _telemetry.update { it.copy(tripAKm = 0f, topSpeedSeenKmh = 0) }
            showToast("Phone GPS trip reset")
        }
    }

    fun selectChargerType(type: ChargerType) {
        _telemetry.update { it.copy(chargerType = type) }
    }

    // --- Lock & Passcode ---
    fun lockScooter() {
        if (hhmis.isConnected) {
            if (!canWriteToScooter()) return
            hhmis.sendIntCmd("INT_ESCL_LOCK_CMD", 0)
            showToast("Lock command sent to Ola S1")
        } else {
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
        if (hhmis.isConnected) {
            val sent = hhmis.sendPasscode(entered, verifyOnly = false)
            if (!sent) {
                _pinInput.value = ""
                _pinError.value = "Could not reach scooter service"
            }
            return
        }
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
        val currentAlert = _telemetry.value.safetyAlert
        if (hhmis.isConnected && currentAlert == SafetyAlertType.FALL_DETECTED) {
            hhmis.sendVoidCmd("ACCIDENT_RECOVERY_IAM_SAFE")
        }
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
    fun setRegenLevel(level: RegenLevel) = viewModelScope.launch {
        prefsRepo.setRegenLevel(level)
        if (hhmis.isConnected && !preferences.value.readOnlySafety) {
            val wire = when (level) {
                RegenLevel.OFF -> 0
                RegenLevel.LOW -> 1
                RegenLevel.DEFAULT -> 2
                RegenLevel.HIGH -> 3
            }
            hhmis.sendIntCmd("REGEN_SETTINGS_UPDATE", wire)
        }
    }
    fun setChargeLimit(limitPct: Int) = viewModelScope.launch {
        prefsRepo.setChargeLimit(limitPct)
        if (hhmis.isConnected && !preferences.value.readOnlySafety) {
            hhmis.sendIntCmd("INT_HC_SOC_LIMIT_SET", limitPct.coerceIn(50, 100))
        }
    }
    fun setReadOnlySafety(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setReadOnlySafety(enabled)
        showToast(if (enabled) "Read-Only Safety Lock ON (recommended)" else "Scooter commands enabled — use carefully")
    }
    fun setLiteMode(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setLiteMode(enabled)
        showToast(if (enabled) "Lite Mode ON (low CPU/RAM)" else "Full animations ON")
    }
    fun setAutoCleanBrowser(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setAutoCleanBrowser(enabled)
        showToast(
            if (enabled) "Auto-wipe ON — YT/Web data deleted on close"
            else "Auto-wipe OFF — login & cache kept until manual wipe",
        )
    }

    fun refreshBrowserStorage() {
        viewModelScope.launch {
            _browserStorage.value = BrowserCleaner.measureStorage(getApplication())
        }
    }

    fun wipeAllBrowserData(webView: WebView? = null, quietIfAlreadyEmpty: Boolean = false) {
        if (_isCleaningBrowser.value) return
        _isCleaningBrowser.value = true
        viewModelScope.launch {
            try {
                val result = BrowserCleaner.wipeAllBrowserData(getApplication(), webView)
                _lastBrowserClean.value = result
                _browserStorage.value = BrowserCleaner.measureStorage(getApplication())
                refreshDeviceHealth()
                val freedLabel = BrowserCleaner.formatBytes(result.freedBytes)
                val leftLabel = BrowserCleaner.formatBytes(result.afterBytes)
                if (!quietIfAlreadyEmpty || result.freedBytes > 0L || result.deletedItems > 0) {
                    showToast(
                        if (result.freedBytes > 0L || result.deletedItems > 0) {
                            "Wiped $freedLabel (${result.deletedItems} items) · $leftLabel left"
                        } else {
                            "Browser already clean ($leftLabel on disk)"
                        }
                    )
                }
            } finally {
                _isCleaningBrowser.value = false
            }
        }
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
        btHelper.stopScan()
        hhmis.stop()
    }
}
