package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.CruiseMode
import com.example.data.DashScreen
import com.example.data.TurnSignal
import com.example.data.VehicleState
import com.example.ui.DashboardViewModel
import com.example.ui.components.DashStatusBar
import com.example.ui.components.QuickControlPanelOverlay
import com.example.ui.components.SafetyAlertOverlay
import com.example.ui.screens.BrowserScreen
import com.example.ui.screens.ChargingScreen
import com.example.ui.screens.ConnectScooterSheet
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DashboardStudioScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.LockedScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ArchivoFamily
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.OpenDashTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OpenDashApp()
        }
    }
}

private data class NavDestination(
    val screen: DashScreen,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
)

private val NavDestinations = listOf(
    NavDestination(DashScreen.DASHBOARD, "Ride", Icons.Filled.Speed, Icons.Outlined.Speed, "nav_dashboard"),
    NavDestination(DashScreen.BROWSER, "YT/Web", Icons.Filled.Public, Icons.Outlined.Public, "nav_browser"),
    NavDestination(DashScreen.STUDIO, "Studio", Icons.Filled.Palette, Icons.Outlined.Palette, "nav_studio"),
    NavDestination(DashScreen.DIAGNOSTICS, "Diag", Icons.Filled.Build, Icons.Outlined.Build, "nav_diagnostics"),
    NavDestination(DashScreen.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings"),
)

@Composable
fun OpenDashApp(vm: DashboardViewModel = viewModel()) {
    val telemetry by vm.telemetry.collectAsStateWithLifecycle()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val currentScreen by vm.currentScreen.collectAsStateWithLifecycle()
    val diagTab by vm.diagTab.collectAsStateWithLifecycle()
    val controlPanelOpen by vm.controlPanelOpen.collectAsStateWithLifecycle()
    val connectSheetOpen by vm.connectSheetOpen.collectAsStateWithLifecycle()
    val btState by vm.btState.collectAsStateWithLifecycle()
    val faultCatalog by vm.faultCatalog.collectAsStateWithLifecycle()
    val pinInput by vm.pinInput.collectAsStateWithLifecycle()
    val pinError by vm.pinError.collectAsStateWithLifecycle()
    val lockoutSeconds by vm.lockoutSeconds.collectAsStateWithLifecycle()
    val browserStorage by vm.browserStorage.collectAsStateWithLifecycle()
    val isCleaningBrowser by vm.isCleaningBrowser.collectAsStateWithLifecycle()
    val lastBrowserClean by vm.lastBrowserClean.collectAsStateWithLifecycle()

    // Pause GPS & health polling when app goes to background (lightweight for Ola S1)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> vm.onLifecycleChanged(true)
                Lifecycle.Event.ON_PAUSE -> vm.onLifecycleChanged(false)
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val palette = vm.resolvePalette(prefs)
    val liveAccent: Color = when {
        telemetry.isCharging -> palette.charging
        telemetry.locked -> palette.parked
        telemetry.reverseActive -> palette.warning
        telemetry.vehicleState == VehicleState.PARKED -> palette.parked
        telemetry.cruiseMode == CruiseMode.ACTIVE -> palette.eco
        else -> palette.accentFor(telemetry.driveMode)
    }

    BackHandler(enabled = connectSheetOpen || controlPanelOpen || (currentScreen != DashScreen.DASHBOARD && currentScreen != DashScreen.BROWSER && !telemetry.locked)) {
        when {
            connectSheetOpen -> vm.closeConnectSheet()
            controlPanelOpen -> vm.setControlPanelOpen(false)
            currentScreen != DashScreen.DASHBOARD && !telemetry.locked -> vm.navigate(DashScreen.DASHBOARD)
        }
    }

    OpenDashTheme(palette = palette, liveAccent = liveAccent) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.ink),
        ) {
            val useRail = maxWidth >= 700.dp && !telemetry.locked

            Scaffold(
                containerColor = palette.ink,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!telemetry.locked && !useRail) {
                        NavigationBar(containerColor = palette.inkLift, tonalElevation = 0.dp) {
                            NavDestinations.forEach { dest ->
                                val selected = currentScreen == dest.screen
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { vm.navigate(dest.screen) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dest.label,
                                            fontFamily = BarlowCondensedFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 11.sp,
                                            letterSpacing = 0.7.sp,
                                            maxLines = 1,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = liveAccent,
                                        selectedTextColor = liveAccent,
                                        unselectedIconColor = palette.ash,
                                        unselectedTextColor = palette.ash,
                                        indicatorColor = liveAccent.copy(alpha = 0.16f),
                                    ),
                                    modifier = Modifier.testTag(dest.tag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useRail) {
                        NavigationRail(containerColor = palette.inkLift) {
                            NavDestinations.forEach { dest ->
                                val selected = currentScreen == dest.screen
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { vm.navigate(dest.screen) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dest.label,
                                            fontFamily = BarlowCondensedFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = liveAccent,
                                        selectedTextColor = liveAccent,
                                        unselectedIconColor = palette.ash,
                                        unselectedTextColor = palette.ash,
                                        indicatorColor = liveAccent.copy(alpha = 0.16f),
                                    ),
                                    modifier = Modifier.testTag(dest.tag),
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        if (!telemetry.locked) {
                            DashStatusBar(
                                palette = palette,
                                telemetry = telemetry,
                                accent = liveAccent,
                                onOpenControls = { vm.setControlPanelOpen(true) },
                                onLockClick = { vm.lockScooter() },
                                onConnectClick = vm::openConnectSheet,
                            )
                        }

                        AnimatedContent(
                            targetState = if (telemetry.locked) DashScreen.LOCKED else currentScreen,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            modifier = Modifier.weight(1f),
                            label = "screenTransition",
                        ) { screen ->
                            when (screen) {
                                DashScreen.DASHBOARD -> DashboardScreen(
                                    telemetry = telemetry,
                                    prefs = prefs,
                                    palette = palette,
                                    accent = liveAccent,
                                    hasLocationPermission = vm.hasLocationPermission(),
                                    onSelectMode = vm::setDriveMode,
                                    onSelectSkin = vm::selectDashSkin,
                                    onStartGps = vm::startGps,
                                    onStopGps = vm::stopGps,
                                    onToggleCruise = vm::toggleCruise,
                                    onToggleHillHold = vm::toggleHillHold,
                                    onToggleReverse = vm::toggleReverse,
                                    onToggleTurnSignal = vm::toggleTurnSignal,
                                    onCycleBeam = vm::cycleHeadlamp,
                                    onToggleSideStand = vm::toggleSideStand,
                                    onOpenBrowser = { vm.navigate(DashScreen.BROWSER) },
                                    onOpenCharging = { vm.navigate(DashScreen.CHARGING) },
                                    onResetTripA = vm::resetTripA,
                                    onRetryScooter = vm::openConnectSheet,
                                )

                                DashScreen.BROWSER -> BrowserScreen(
                                    telemetry = telemetry,
                                    prefs = prefs,
                                    palette = palette,
                                    accent = liveAccent,
                                    browserStorage = browserStorage,
                                    isCleaning = isCleaningBrowser,
                                    lastCleanResult = lastBrowserClean,
                                    onRefreshStorage = vm::refreshBrowserStorage,
                                    onWipeAllData = { wv -> vm.wipeAllBrowserData(wv) },
                                    onToggleAutoClean = vm::setAutoCleanBrowser,
                                    onBackToRide = { vm.navigate(DashScreen.DASHBOARD) },
                                    onToast = vm::showToast,
                                )

                                DashScreen.STUDIO -> DashboardStudioScreen(
                                    prefs = prefs,
                                    palette = palette,
                                    accent = liveAccent,
                                    onUpdateCustom = vm::updateCustomDashboard,
                                    onUploadWallpaper = vm::uploadWallpaper,
                                    onRemoveWallpaper = vm::removeWallpaper,
                                    onSavePreset = vm::saveCurrentAsPreset,
                                    onApplyPreset = vm::applyPreset,
                                    onDeletePreset = vm::deletePreset,
                                    onImportJson = vm::importDashboardJson,
                                    onImportJsonUri = vm::importDashboardJsonUri,
                                    onToast = vm::showToast,
                                )

                                DashScreen.CHARGING -> ChargingScreen(
                                    telemetry = telemetry,
                                    prefs = prefs,
                                    palette = palette,
                                    onChargeLimitChange = vm::setChargeLimit,
                                )

                                DashScreen.DIAGNOSTICS -> DiagnosticsScreen(
                                    telemetry = telemetry,
                                    prefs = prefs,
                                    palette = palette,
                                    accent = liveAccent,
                                    selectedTab = diagTab,
                                    faultCatalog = faultCatalog,
                                    onSelectTab = vm::selectDiagTab,
                                    onToggleSafeMode = vm::toggleSafeMode,
                                    onRetryScooter = vm::retryScooterConnection,
                                    browserStorage = browserStorage,
                                    isCleaningBrowser = isCleaningBrowser,
                                    onWipeBrowserStorage = { vm.wipeAllBrowserData(null) },
                                )

                                DashScreen.SETTINGS -> SettingsScreen(
                                    prefs = prefs,
                                    palette = palette,
                                    accent = liveAccent,
                                    onSelectPalette = vm::setPalette,
                                    onAutoDayNightChange = vm::setAutoDayNight,
                                    onLiteModeChange = vm::setLiteMode,
                                    onReadOnlySafetyChange = vm::setReadOnlySafety,
                                    onUseMilesChange = vm::setUseMiles,
                                    onUseFahrenheitChange = vm::setUseFahrenheit,
                                    onRegenLevelChange = vm::setRegenLevel,
                                    onCustomRideChange = vm::updateCustomRide,
                                    onUpdatePasscode = vm::updatePasscode,
                                    onTriggerSafetyAlert = vm::triggerSafetyAlert,
                                )

                                DashScreen.LOCKED -> LockedScreen(
                                    palette = palette,
                                    accent = liveAccent,
                                    pinInput = pinInput,
                                    pinError = pinError,
                                    lockoutSeconds = lockoutSeconds,
                                    onAppendDigit = vm::appendPinDigit,
                                    onDeleteDigit = vm::deletePinDigit,
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = controlPanelOpen && !telemetry.locked,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                QuickControlPanelOverlay(
                    telemetry = telemetry,
                    palette = palette,
                    accent = liveAccent,
                    onDismiss = { vm.setControlPanelOpen(false) },
                    onBrightnessChange = vm::setBrightness,
                    onVolumeChange = vm::setVolume,
                    onCycleBeam = vm::cycleHeadlamp,
                    onToggleHazard = { vm.toggleTurnSignal(TurnSignal.HAZARD) },
                    onToggleTrunk = vm::toggleTrunk,
                    onOpenBrowser = { vm.navigate(DashScreen.BROWSER) },
                    onOpenCharging = { vm.navigate(DashScreen.CHARGING) },
                    onLockScooter = vm::lockScooter,
                )
            }

            AnimatedVisibility(
                visible = connectSheetOpen && !telemetry.locked,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                ConnectScooterSheet(
                    telemetry = telemetry,
                    prefs = prefs,
                    btState = btState,
                    palette = palette,
                    accent = liveAccent,
                    onConnectIpOrMac = vm::connectByIpOrMac,
                    onRefreshHotspot = vm::refreshHotspotInterfaces,
                    onContinueOffline = vm::continueOfflineMode,
                    onRetryHhmis = vm::retryScooterConnection,
                    onRefreshBluetooth = vm::refreshBluetoothDevices,
                    onStartBtScan = vm::startBluetoothScan,
                    onStopBtScan = vm::stopBluetoothScan,
                    onOpenBluetoothSettings = vm::openBluetoothSettings,
                    onDismiss = vm::closeConnectSheet,
                )
            }

            AnimatedVisibility(
                visible = telemetry.toastMessage != null,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 92.dp, start = 20.dp, end = 20.dp),
            ) {
                telemetry.toastMessage?.let { msg ->
                    Surface(
                        color = palette.inkLift.copy(alpha = 0.96f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, liveAccent.copy(alpha = 0.55f)),
                    ) {
                        Text(
                            text = msg,
                            fontFamily = ArchivoFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = palette.bone,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            telemetry.safetyAlert?.let { alert ->
                SafetyAlertOverlay(
                    alert = alert,
                    palette = palette,
                    onDismiss = vm::dismissSafetyAlert,
                )
            }
        }
    }
}
