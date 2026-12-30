package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.UTurnLeft
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CruiseMode
import com.example.data.DashPreferences
import com.example.data.DashSkinStyle
import com.example.data.DriveMode
import com.example.data.TurnSignal
import com.example.data.VehicleTelemetry
import com.example.data.formatDistance
import com.example.data.formatTemp
import com.example.ui.components.BatteryRing
import com.example.ui.components.ModeLadder
import com.example.ui.components.OlaS1SpeedDial
import com.example.ui.components.PowerBar
import com.example.ui.components.SpeedDial
import com.example.ui.components.TelltaleStrip
import com.example.ui.components.TrackSpeedGauge
import com.example.ui.components.WallpaperBackdrop
import com.example.ui.theme.ArchivoFamily
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.DashPalette

@Composable
fun DashboardScreen(
    telemetry: VehicleTelemetry,
    prefs: DashPreferences,
    palette: DashPalette,
    accent: Color,
    hasLocationPermission: Boolean,
    onSelectMode: (DriveMode) -> Unit,
    onSelectSkin: (DashSkinStyle) -> Unit,
    onStartGps: () -> Unit,
    onStopGps: () -> Unit,
    onToggleCruise: () -> Unit,
    onToggleHillHold: () -> Unit,
    onToggleReverse: () -> Unit,
    onToggleTurnSignal: (TurnSignal) -> Unit,
    onCycleBeam: () -> Unit,
    onToggleSideStand: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenCharging: () -> Unit,
    onResetTripA: () -> Unit,
    onRetryScooter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val custom = prefs.customDashboard
    val dialMark = when {
        telemetry.locked -> "P"
        telemetry.hillHoldActive -> "H"
        else -> null
    }
    val maxScale = if (telemetry.driveMode == DriveMode.HYPER) 140 else 120
    val cruiseSet = if (telemetry.cruiseMode == CruiseMode.ACTIVE && telemetry.cruiseSetKmh > 0) telemetry.cruiseSetKmh else null

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) onStartGps()
    }

    fun handleGpsToggle() {
        if (telemetry.gpsActive) {
            onStopGps()
        } else if (hasLocationPermission) {
            onStartGps()
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                )
            )
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(palette.ink, palette.inkLift.copy(alpha = 0.85f), palette.ink),
                )
            ),
    ) {
        if (!custom.wallpaperPath.isNullOrBlank()) {
            WallpaperBackdrop(
                wallpaperPath = custom.wallpaperPath,
                dimAlpha = custom.wallpaperDim,
                palette = palette,
                modifier = Modifier.fillMaxSize(),
            )
        }

        val isWide = maxWidth >= 660.dp

        if (isWide) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
            ) {
                TelltaleStrip(
                    telemetry = telemetry,
                    palette = palette,
                    onToggleSignal = onToggleTurnSignal,
                    onCycleBeam = onCycleBeam,
                    onToggleSideStand = onToggleSideStand,
                    onToggleCruise = onToggleCruise,
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(0.30f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        BatteryRing(
                            socPct = if (telemetry.isScooterLive) telemetry.socPct else 0f,
                            accent = if (telemetry.isScooterLive) accent else palette.slate,
                            palette = palette,
                            subtitle = when {
                                !telemetry.isScooterLive -> "NO SCOOTER"
                                telemetry.isCharging -> "CHARGING"
                                telemetry.packVoltageV > 0f -> String.format("%.1f V", telemetry.packVoltageV)
                                else -> "LIVE"
                            },
                            isCharging = telemetry.isCharging && telemetry.isScooterLive,
                            ringSizeDp = 122,
                        )
                        if (custom.showTripCard) {
                            TripMetricsCard(
                                telemetry = telemetry,
                                prefs = prefs,
                                palette = palette,
                                onResetTripA = onResetTripA,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(0.42f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        DashSkinQuickChips(
                            selected = custom.skinStyle,
                            palette = palette,
                            accent = accent,
                            onSelect = onSelectSkin,
                        )
                        Spacer(Modifier.height(4.dp))
                        HeroGaugeForSkin(
                            skin = custom.skinStyle,
                            telemetry = telemetry,
                            maxScale = maxScale,
                            accent = accent,
                            palette = palette,
                            useMiles = prefs.useMiles,
                            liteMode = prefs.liteMode,
                            dialMark = dialMark,
                            cruiseSet = cruiseSet,
                            modifier = Modifier.fillMaxWidth(0.95f),
                        )
                        if (custom.showPowerBar) {
                            PowerBar(
                                powerKw = telemetry.powerKw,
                                maxPowerKw = telemetry.maxDischargeLimitKw,
                                maxRegenKw = telemetry.maxRegenLimitKw,
                                accent = accent,
                                palette = palette,
                                limited = telemetry.powerLimited,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.34f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ModeLadder(
                            selectedMode = telemetry.driveMode,
                            palette = palette,
                            onSelectMode = onSelectMode,
                        )
                        OlaScooterLinkCard(
                            telemetry = telemetry,
                            palette = palette,
                            accent = accent,
                            onRetry = onRetryScooter,
                        )
                        RealGpsControlCard(
                            telemetry = telemetry,
                            palette = palette,
                            accent = accent,
                            onToggleGps = ::handleGpsToggle,
                        )
                        QuickRideActionsRow(
                            telemetry = telemetry,
                            palette = palette,
                            accent = accent,
                            onToggleCruise = onToggleCruise,
                            onToggleHillHold = onToggleHillHold,
                            onToggleReverse = onToggleReverse,
                            onOpenCharging = onOpenCharging,
                        )
                        if (custom.showMediaBar) {
                            QuickWebYtBar(palette = palette, accent = accent, onOpenBrowser = onOpenBrowser)
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TelltaleStrip(
                    telemetry = telemetry,
                    palette = palette,
                    onToggleSignal = onToggleTurnSignal,
                    onCycleBeam = onCycleBeam,
                    onToggleSideStand = onToggleSideStand,
                    onToggleCruise = onToggleCruise,
                )

                DashSkinQuickChips(
                    selected = custom.skinStyle,
                    palette = palette,
                    accent = accent,
                    onSelect = onSelectSkin,
                    modifier = Modifier.padding(bottom = 6.dp),
                )

                if (telemetry.sideStandDown) {
                    Surface(
                        color = palette.warning.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .clickable { onToggleSideStand() },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = palette.warning, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Side stand warning — tap to clear",
                                fontFamily = ArchivoFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                                color = palette.warning,
                            )
                        }
                    }
                }

                HeroGaugeForSkin(
                    skin = custom.skinStyle,
                    telemetry = telemetry,
                    maxScale = maxScale,
                    accent = accent,
                    palette = palette,
                    useMiles = prefs.useMiles,
                    liteMode = prefs.liteMode,
                    dialMark = dialMark,
                    cruiseSet = cruiseSet,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                )

                if (custom.showPowerBar) {
                    PowerBar(
                        powerKw = telemetry.powerKw,
                        maxPowerKw = telemetry.maxDischargeLimitKw,
                        maxRegenKw = telemetry.maxRegenLimitKw,
                        accent = accent,
                        palette = palette,
                        limited = telemetry.powerLimited,
                        modifier = Modifier.padding(top = 6.dp, bottom = 14.dp),
                    )
                } else {
                    Spacer(Modifier.height(10.dp))
                }

                ModeLadder(
                    selectedMode = telemetry.driveMode,
                    palette = palette,
                    onSelectMode = onSelectMode,
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = palette.inkLift.copy(alpha = 0.90f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, palette.slate),
                        modifier = Modifier
                            .testTag("battery_summary_card")
                            .clickable { onOpenCharging() },
                    ) {
                        Box(modifier = Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
                            BatteryRing(
                                socPct = if (telemetry.isScooterLive) telemetry.socPct else 0f,
                                accent = if (telemetry.isScooterLive) accent else palette.slate,
                                palette = palette,
                                subtitle = when {
                                    !telemetry.isScooterLive -> "NO SCOOTER"
                                    telemetry.isCharging -> "CHARGING"
                                    telemetry.packVoltageV > 0f -> String.format("%.1fV", telemetry.packVoltageV)
                                    else -> "LIVE"
                                },
                                isCharging = telemetry.isCharging && telemetry.isScooterLive,
                                ringSizeDp = 96,
                            )
                        }
                    }

                    if (custom.showTripCard) {
                        TripMetricsCard(
                            telemetry = telemetry,
                            prefs = prefs,
                            palette = palette,
                            onResetTripA = onResetTripA,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }

                Spacer(Modifier.height(12.dp))

                QuickRideActionsRow(
                    telemetry = telemetry,
                    palette = palette,
                    accent = accent,
                    onToggleCruise = onToggleCruise,
                    onToggleHillHold = onToggleHillHold,
                    onToggleReverse = onToggleReverse,
                    onOpenCharging = onOpenCharging,
                )

                Spacer(Modifier.height(12.dp))

                OlaScooterLinkCard(
                    telemetry = telemetry,
                    palette = palette,
                    accent = accent,
                    onRetry = onRetryScooter,
                )

                Spacer(Modifier.height(10.dp))

                RealGpsControlCard(
                    telemetry = telemetry,
                    palette = palette,
                    accent = accent,
                    onToggleGps = ::handleGpsToggle,
                )

                if (custom.showMediaBar) {
                    Spacer(Modifier.height(12.dp))
                    QuickWebYtBar(palette = palette, accent = accent, onOpenBrowser = onOpenBrowser)
                }

                Spacer(Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun HeroGaugeForSkin(
    skin: DashSkinStyle,
    telemetry: VehicleTelemetry,
    maxScale: Int,
    accent: Color,
    palette: DashPalette,
    useMiles: Boolean,
    liteMode: Boolean,
    dialMark: String?,
    cruiseSet: Int?,
    modifier: Modifier = Modifier,
) {
    when (skin) {
        DashSkinStyle.CLASSIC -> SpeedDial(
            speedKmh = telemetry.speedKmh,
            scaleMaxKmh = maxScale,
            accent = accent,
            palette = palette,
            useMiles = useMiles,
            dialMark = dialMark,
            isBackward = telemetry.reverseActive,
            cruiseSetKmh = cruiseSet,
            modeLabel = telemetry.driveMode.label,
            modifier = modifier,
        )
        DashSkinStyle.OLA_S1 -> OlaS1SpeedDial(
            speedKmh = telemetry.speedKmh,
            scaleMaxKmh = maxScale,
            accent = accent,
            palette = palette,
            useMiles = useMiles,
            dialMark = dialMark,
            isBackward = telemetry.reverseActive,
            cruiseSetKmh = cruiseSet,
            modeLabel = telemetry.driveMode.label,
            liteMode = liteMode,
            modifier = modifier,
        )
        DashSkinStyle.TRACK -> TrackSpeedGauge(
            speedKmh = telemetry.speedKmh,
            scaleMaxKmh = maxScale,
            rpm = telemetry.motorRpm,
            torqueNm = telemetry.torqueNm,
            accent = accent,
            palette = palette,
            useMiles = useMiles,
            dialMark = dialMark,
            isBackward = telemetry.reverseActive,
            modeLabel = telemetry.driveMode.label,
            modifier = modifier,
        )
    }
}

@Composable
private fun OlaScooterLinkCard(
    telemetry: VehicleTelemetry,
    palette: DashPalette,
    accent: Color,
    onRetry: () -> Unit,
) {
    val snap = telemetry.hhmisSnapshot
    val isLive = telemetry.isScooterLive
    val statusColor = when (snap.linkState) {
        com.example.data.hhmis.HhmisLinkState.CONNECTED -> palette.eco
        com.example.data.hhmis.HhmisLinkState.BINDING -> palette.warning
        com.example.data.hhmis.HhmisLinkState.PERMISSION_DENIED,
        com.example.data.hhmis.HhmisLinkState.BIND_FAILED -> palette.critical
        else -> palette.warning
    }
    val subtitle = when (snap.linkState) {
        com.example.data.hhmis.HhmisLinkState.CONNECTED -> buildString {
            append("HHMIS ${snap.hhmisVersion.ifBlank { "live" }}")
            if (snap.contractName.isNotBlank()) append(" · ${snap.contractName}")
            append(" · ${snap.packetsReceived} pkts")
        }
        com.example.data.hhmis.HhmisLinkState.NOT_INSTALLED ->
            "Install this APK on your Ola S1 head unit for real motor/BMS/CAN data. Phone sensors cannot read scooter internals."
        com.example.data.hhmis.HhmisLinkState.BINDING ->
            "Binding to com.android.hmiserverapp.VehicleParserService..."
        else -> snap.lastError.ifBlank { "Tap Retry to reconnect to scooter HHMIS service" }
    }
    Surface(
        color = palette.inkLift.copy(alpha = 0.92f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isLive) {
                        "OLA S1 CONNECTED${if (telemetry.scooterName.isNotBlank()) " · ${telemetry.scooterName}" else ""}"
                    } else {
                        "OLA S1 LINK · ${snap.linkState.label}"
                    },
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 1.0.sp,
                    color = statusColor,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontFamily = ArchivoFamily,
                    fontSize = 11.sp,
                    color = palette.ash,
                    lineHeight = 15.sp,
                )
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isLive) palette.slate else statusColor,
                    contentColor = if (isLive) palette.bone else Color.Black,
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("retry_scooter_link_button"),
            ) {
                Text(
                    text = if (isLive) "REBIND" else "CONNECT",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 0.9.sp,
                )
            }
        }
    }
}

@Composable
private fun RealGpsControlCard(
    telemetry: VehicleTelemetry,
    palette: DashPalette,
    accent: Color,
    onToggleGps: () -> Unit,
) {
    Surface(
        color = palette.inkLift.copy(alpha = 0.90f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (telemetry.gpsActive) accent.copy(alpha = 0.55f) else palette.slate),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (telemetry.gpsActive) Icons.Default.GpsFixed else Icons.Default.GpsOff,
                    contentDescription = "GPS status",
                    tint = if (telemetry.gpsActive) accent else palette.ash,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (telemetry.isScooterLive) "Backup Phone GPS Sensor" else "Phone GPS Speed (Fallback)",
                        fontFamily = ArchivoFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = palette.bone,
                    )
                    Text(
                        text = telemetry.gpsStatusText,
                        fontFamily = ArchivoFamily,
                        fontSize = 11.sp,
                        color = palette.ash,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onToggleGps,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (telemetry.gpsActive) palette.slate else accent,
                    contentColor = if (telemetry.gpsActive) palette.bone else if (palette.isLight) Color.White else palette.ink,
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("toggle_gps_button"),
            ) {
                Text(
                    text = if (telemetry.gpsActive) "STOP" else "ENABLE GPS",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 0.9.sp,
                )
            }
        }
    }
}

@Composable
private fun QuickWebYtBar(
    palette: DashPalette,
    accent: Color,
    onOpenBrowser: () -> Unit,
) {
    Surface(
        color = palette.inkLift.copy(alpha = 0.90f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, palette.slate),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_open_yt_web")
            .clickable { onOpenBrowser() },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(palette.critical.copy(alpha = 0.16f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = palette.critical, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "YouTube & Web Browser",
                        fontFamily = ArchivoFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = palette.bone,
                    )
                    Text(
                        text = "Tap to launch · zero RAM when closed",
                        fontFamily = ArchivoFamily,
                        fontSize = 11.sp,
                        color = palette.ash,
                    )
                }
            }
            Icon(Icons.Default.Public, contentDescription = "Open Browser", tint = accent, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun DashSkinQuickChips(
    selected: DashSkinStyle,
    palette: DashPalette,
    accent: Color,
    onSelect: (DashSkinStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DashSkinStyle.entries.forEach { skin ->
            val isSelected = skin == selected
            Surface(
                color = if (isSelected) accent.copy(alpha = 0.20f) else palette.inkLift.copy(alpha = 0.85f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (isSelected) accent else palette.slate),
                modifier = Modifier
                    .testTag("skin_chip_${skin.id}")
                    .clickable { onSelect(skin) },
            ) {
                Text(
                    text = skin.label.uppercase(),
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.0.sp,
                    color = if (isSelected) accent else palette.ash,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
    }
}

@Composable
private fun TripMetricsCard(
    telemetry: VehicleTelemetry,
    prefs: DashPreferences,
    palette: DashPalette,
    onResetTripA: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unit = if (prefs.useMiles) "mi" else "km"
    Surface(
        color = palette.inkLift.copy(alpha = 0.90f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, palette.slate),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onResetTripA() },
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MetricCell("TRIP A", "${formatDistance(telemetry.tripAKm, prefs.useMiles)} $unit", palette)
                MetricCell("TOP", "${telemetry.topSpeedSeenKmh}", palette, Alignment.End)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MetricCell(
                    if (telemetry.isScooterLive) "RANGE" else "RAM",
                    if (telemetry.isScooterLive && telemetry.trueRangeKm > 0) "${telemetry.trueRangeKm} $unit" else "${telemetry.appRamUsedMb} MB",
                    palette,
                )
                MetricCell(
                    if (telemetry.isScooterLive) "MOTOR" else "MOTOR",
                    if (telemetry.isScooterLive && telemetry.motorTempC > 0f) formatTemp(telemetry.motorTempC, prefs.useFahrenheit) else "--",
                    palette,
                    Alignment.End,
                )
            }
        }
    }
}

@Composable
private fun MetricCell(
    label: String,
    value: String,
    palette: DashPalette,
    align: Alignment.Horizontal = Alignment.Start,
) {
    Column(horizontalAlignment = align) {
        Text(
            text = label,
            fontFamily = BarlowCondensedFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 1.0.sp,
            color = palette.ash,
        )
        Text(
            text = value,
            fontFamily = ChakraPetchFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            color = palette.bone,
        )
    }
}

@Composable
private fun QuickRideActionsRow(
    telemetry: VehicleTelemetry,
    palette: DashPalette,
    accent: Color,
    onToggleCruise: () -> Unit,
    onToggleHillHold: () -> Unit,
    onToggleReverse: () -> Unit,
    onOpenCharging: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ActionPill(Icons.Default.Speed, "Cruise", telemetry.cruiseMode == CruiseMode.ACTIVE, palette.eco, palette, "pill_cruise", onToggleCruise, Modifier.weight(1f))
        ActionPill(Icons.Default.Terrain, "Hold", telemetry.hillHoldActive, accent, palette, "pill_hill_hold", onToggleHillHold, Modifier.weight(1f))
        ActionPill(Icons.Default.UTurnLeft, "Rev", telemetry.reverseActive, palette.warning, palette, "pill_reverse", onToggleReverse, Modifier.weight(1f))
        ActionPill(Icons.Default.Bolt, "Charge", telemetry.isCharging, palette.charging, palette, "pill_charge", onOpenCharging, Modifier.weight(1f))
    }
}

@Composable
private fun ActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    palette: DashPalette,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (active) activeColor.copy(alpha = 0.20f) else palette.inkLift.copy(alpha = 0.90f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (active) activeColor else palette.slate),
        modifier = modifier
            .testTag(tag)
            .clickable { onClick() },
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = label, tint = if (active) activeColor else palette.ash, modifier = Modifier.size(19.dp))
            Text(label, fontFamily = ArchivoFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, color = if (active) activeColor else palette.bone)
        }
    }
}
