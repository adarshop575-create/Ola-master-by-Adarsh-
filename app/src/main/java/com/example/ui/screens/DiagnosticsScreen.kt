package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BrowserCleaner
import com.example.data.BrowserStorageStats
import com.example.data.DashPreferences
import com.example.data.DiagTab
import com.example.data.FaultEntry
import com.example.data.VehicleTelemetry
import com.example.data.formatTemp
import com.example.ui.theme.ArchivoFamily
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.DashPalette

@Composable
fun DiagnosticsScreen(
    telemetry: VehicleTelemetry,
    prefs: DashPreferences,
    palette: DashPalette,
    accent: Color,
    selectedTab: DiagTab,
    faultCatalog: List<FaultEntry>,
    onSelectTab: (DiagTab) -> Unit,
    onToggleSafeMode: () -> Unit,
    onRetryScooter: () -> Unit,
    browserStorage: BrowserStorageStats = BrowserStorageStats(),
    isCleaningBrowser: Boolean = false,
    onWipeBrowserStorage: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Text(
            text = "DIAGNOSTICS (REAL HARDWARE)",
            fontFamily = BarlowCondensedFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            letterSpacing = 1.6.sp,
            color = palette.ash,
            modifier = Modifier.padding(top = 6.dp, bottom = 8.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DiagTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                Surface(
                    color = if (isSelected) accent.copy(alpha = 0.18f) else palette.inkLift,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (isSelected) accent else palette.slate),
                    modifier = Modifier
                        .testTag("diag_tab_${tab.name.lowercase()}")
                        .clickable { onSelectTab(tab) },
                ) {
                    Text(
                        text = tab.label.uppercase(),
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 1.1.sp,
                        color = if (isSelected) accent else palette.ash,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (selectedTab) {
                DiagTab.OVERVIEW -> OverviewTabContent(telemetry, prefs, palette, accent, onRetryScooter)
                DiagTab.BATTERY -> BatteryTabContent(telemetry, prefs, palette, accent)
                DiagTab.LIVE -> LiveTabContent(telemetry, prefs, palette, accent)
                DiagTab.FAULTS -> FaultsTabContent(telemetry, palette, accent, faultCatalog)
                DiagTab.SYSTEM -> SystemTabContent(
                    telemetry = telemetry,
                    prefs = prefs,
                    palette = palette,
                    accent = accent,
                    browserStorage = browserStorage,
                    isCleaningBrowser = isCleaningBrowser,
                    onWipeBrowserStorage = onWipeBrowserStorage,
                    onToggleSafeMode = onToggleSafeMode,
                )
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun OverviewTabContent(
    telemetry: VehicleTelemetry,
    prefs: DashPreferences,
    palette: DashPalette,
    accent: Color,
    onRetryScooter: () -> Unit,
) {
    val snap = telemetry.hhmisSnapshot
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DiagStatCard(
            label = "SCOOTER PACK",
            value = if (telemetry.isScooterLive) "${telemetry.socPct.toInt()}%" else "--",
            sub = if (telemetry.isScooterLive) telemetry.chargeStatusLabel else "HHMIS offline",
            valueColor = if (!telemetry.isScooterLive) palette.ash else if (telemetry.socPct <= 20f) palette.warning else palette.eco,
            palette = palette,
            modifier = Modifier.weight(1f),
        )
        DiagStatCard(
            label = "PACK VOLTS",
            value = if (telemetry.isScooterLive && telemetry.packVoltageV > 0f) String.format("%.1f V", telemetry.packVoltageV) else "--",
            sub = if (telemetry.isScooterLive) String.format("%.1f A · %.2f kW", telemetry.packCurrentA, telemetry.powerKw) else "Device: ${String.format("%.2f V", telemetry.deviceBatteryVoltageV)}",
            valueColor = if (telemetry.isScooterLive) accent else palette.ash,
            palette = palette,
            modifier = Modifier.weight(1f),
        )
    }

    Surface(
        color = palette.inkLift,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, palette.slate),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            DiagKvRow("HHMIS Link", snap.linkState.label, palette)
            DiagKvRow("HHMIS Version", snap.hhmisVersion.ifBlank { "Not installed" }, palette)
            DiagKvRow("Contract Match", snap.contractName.ifBlank { "--" }, palette)
            DiagKvRow("Scooter Packets", snap.packetsReceived.toString(), palette)
            DiagKvRow("Telemetry Source", telemetry.telemetrySource.label, palette)
            DiagKvRow("Device Battery", "${telemetry.deviceBatteryPct.toInt()}% (${String.format("%.2f V", telemetry.deviceBatteryVoltageV)})", palette)
            DiagKvRow("App RAM Usage", "${telemetry.appRamUsedMb} MB", palette)
            if (snap.lastError.isNotBlank()) {
                Text(
                    text = snap.lastError,
                    fontFamily = ArchivoFamily,
                    fontSize = 11.sp,
                    color = palette.warning,
                )
            }
            Button(
                onClick = onRetryScooter,
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("diag_retry_hhmis_button"),
            ) {
                Text("RETRY OLA S1 HHMIS CONNECTION", fontFamily = BarlowCondensedFamily, fontWeight = FontWeight.Bold, letterSpacing = 1.0.sp)
            }
        }
    }

    if (snap.installedPackages.isNotEmpty()) {
        Surface(
            color = palette.inkLift,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, palette.slate),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "DETECTED OLA S1 SYSTEM SERVICES",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 1.1.sp,
                    color = palette.eco,
                )
                snap.installedPackages.forEach { pkg ->
                    DiagKvRow(pkg.label, pkg.versionName, palette)
                }
            }
        }
    }
}

@Composable
private fun BatteryTabContent(
    telemetry: VehicleTelemetry,
    prefs: DashPreferences,
    palette: DashPalette,
    accent: Color,
) {
    Surface(
        color = palette.inkLift,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, palette.slate),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.BatteryChargingFull, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "14S BMS CELL TELEMETRY",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 1.1.sp,
                    color = palette.bone,
                )
            }
            if (telemetry.cellVoltagesV.isEmpty()) {
                Text(
                    text = if (telemetry.isScooterLive) {
                        "Connected to Ola S1 HHMIS. Individual cell voltages are not broadcast over the stock HMI binder; showing real pack voltage, current, and min/max/effective temperatures below."
                    } else {
                        "Not connected to Ola S1 HHMIS (com.android.hmiserverapp). Phone batteries cannot read scooter BMS data."
                    },
                    fontFamily = ArchivoFamily,
                    fontSize = 13.sp,
                    color = palette.ash,
                    lineHeight = 19.sp,
                )
                DiagKvRow("Scooter Pack SOC", if (telemetry.isScooterLive) "${telemetry.socPct.toInt()}%" else "--", palette)
                DiagKvRow("Scooter Pack Voltage", if (telemetry.isScooterLive && telemetry.packVoltageV > 0f) String.format("%.2f V", telemetry.packVoltageV) else "--", palette)
                DiagKvRow("Scooter Pack Current", if (telemetry.isScooterLive) String.format("%.2f A", telemetry.packCurrentA) else "--", palette)
                DiagKvRow("Pack Effective Temp", if (telemetry.isScooterLive && telemetry.batteryEffTempC > 0f) formatTemp(telemetry.batteryEffTempC, prefs.useFahrenheit) else "--", palette)
                DiagKvRow("Pack Min / Max Temp", if (telemetry.isScooterLive && telemetry.batteryMaxTempC > 0f) "${formatTemp(telemetry.batteryMinTempC, prefs.useFahrenheit)} / ${formatTemp(telemetry.batteryMaxTempC, prefs.useFahrenheit)}" else "--", palette)
                DiagKvRow("Battery Health (SOH)", when (telemetry.batteryHealthGood) { true -> "Good"; false -> "Service needed"; null -> "--" }, palette)
            } else {
                val avg = telemetry.avgCellV
                Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                    val count = telemetry.cellVoltagesV.size
                    val slotW = size.width / count
                    val barW = slotW * 0.62f
                    telemetry.cellVoltagesV.forEachIndexed { idx, v ->
                        val norm = ((v - 3.0f) / 1.25f).coerceIn(0.08f, 1f)
                        val barH = size.height * norm
                        drawRoundRect(
                            color = if ((v - avg) * 1000f < -12f) palette.warning else accent,
                            topLeft = Offset(idx * slotW + (slotW - barW) / 2f, size.height - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveTabContent(
    telemetry: VehicleTelemetry,
    prefs: DashPreferences,
    palette: DashPalette,
    accent: Color,
) {
    val speedUnit = if (prefs.useMiles) "mph" else "km/h"
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DiagStatCard("LIVE SPEED", "${telemetry.speedKmh.toInt()} $speedUnit", if (telemetry.isScooterLive) "HHMIS wheel speed" else telemetry.gpsStatusText, accent, palette, Modifier.weight(1f))
        DiagStatCard("TOP SEEN", "${telemetry.topSpeedSeenKmh} $speedUnit", "This session", palette.bone, palette, Modifier.weight(1f))
    }
    Surface(
        color = palette.inkLift,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, palette.slate),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            DiagKvRow("Source", telemetry.telemetrySource.label, palette)
            DiagKvRow("Motor RPM", if (telemetry.isScooterLive) "${telemetry.motorRpm}" else "--", palette)
            DiagKvRow("Motor Torque", if (telemetry.isScooterLive) String.format("%.1f Nm", telemetry.torqueNm) else "--", palette)
            DiagKvRow("Motor Temp", if (telemetry.isScooterLive && telemetry.motorTempC > 0f) formatTemp(telemetry.motorTempC, prefs.useFahrenheit) else "--", palette)
            DiagKvRow("Odometer", if (telemetry.isScooterLive && telemetry.odometerKm > 0f) "${telemetry.odometerKm.toInt()} km" else "--", palette)
            DiagKvRow("Efficiency (Today)", if (telemetry.isScooterLive && telemetry.avgEfficiencyWhKm > 0f) String.format("%.1f Wh/km", telemetry.avgEfficiencyWhKm) else "--", palette)
            DiagKvRow("Charging State", if (telemetry.isScooterLive) telemetry.chargeStatusLabel else "Offline", palette)
            DiagKvRow("Side Stand", if (telemetry.isScooterLive) (if (telemetry.sideStandDown) "DOWN" else "UP") else "--", palette)
            DiagKvRow("Boot / Trunk", if (telemetry.isScooterLive) (if (telemetry.trunkOpen) "OPEN" else "CLOSED") else "--", palette)
        }
    }
}

@Composable
private fun FaultsTabContent(
    telemetry: VehicleTelemetry,
    palette: DashPalette,
    accent: Color,
    catalog: List<FaultEntry>,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, catalog) {
        if (query.isBlank()) catalog.take(20)
        else catalog.filter {
            it.code.contains(query, ignoreCase = true) ||
                it.description.contains(query, ignoreCase = true) ||
                it.controller.contains(query, ignoreCase = true)
        }.take(30)
    }

    Surface(
        color = if (telemetry.activeFaults.isEmpty()) palette.inkLift else palette.critical.copy(alpha = 0.14f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (telemetry.activeFaults.isEmpty()) palette.slate else palette.critical),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (telemetry.activeFaults.isEmpty()) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (telemetry.activeFaults.isEmpty()) palette.eco else palette.critical,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (telemetry.activeFaults.isEmpty()) "No Active Controller Faults" else "${telemetry.activeFaults.size} Active Faults",
                fontFamily = ArchivoFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = palette.bone,
            )
        }
    }

    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = { Text("Search ${catalog.size} OpenDash DTC codes...", color = palette.ash, fontSize = 13.sp) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = palette.ash) },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = accent,
            unfocusedBorderColor = palette.slate,
            focusedTextColor = palette.bone,
            unfocusedTextColor = palette.bone,
            focusedContainerColor = palette.inkLift,
            unfocusedContainerColor = palette.inkLift,
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("fault_search_input"),
    )

    filtered.forEach { entry ->
        Surface(
            color = palette.inkLift,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.slate),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(color = palette.slate, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = entry.controller,
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = palette.bone,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(entry.code, fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = accent)
                    Text(entry.description, fontFamily = ArchivoFamily, fontSize = 12.sp, color = palette.ash)
                }
            }
        }
    }
}

@Composable
private fun SystemTabContent(
    telemetry: VehicleTelemetry,
    prefs: DashPreferences,
    palette: DashPalette,
    accent: Color,
    browserStorage: BrowserStorageStats,
    isCleaningBrowser: Boolean,
    onWipeBrowserStorage: () -> Unit,
    onToggleSafeMode: () -> Unit,
) {
    val ramFrac = (telemetry.headUnitRamUsedMb.toFloat() / telemetry.headUnitRamTotalMb.coerceAtLeast(1)).coerceIn(0f, 1f)
    Surface(
        color = palette.inkLift,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, palette.slate),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Memory, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "LIVE DEVICE MEMORY",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 1.1.sp,
                    color = palette.bone,
                )
            }
            LinearProgressIndicator(
                progress = { ramFrac },
                color = accent,
                trackColor = palette.slate,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
            )
            DiagKvRow("System RAM", "${telemetry.headUnitRamUsedMb} / ${telemetry.headUnitRamTotalMb} MB", palette)
            DiagKvRow("OpenDash Heap", "${telemetry.appRamUsedMb} MB", palette)
            DiagKvRow("Polling Interval", if (prefs.liteMode) "Every 5s (Lite Mode)" else "Every 3s (Standard)", palette)
            DiagKvRow("GPS Rate", "1 Hz low-power (paused in bg)", palette)
            DiagKvRow("Platform", "Kotlin · Jetpack Compose · No Mock Loop", palette)
        }
    }

    Surface(
        color = palette.inkLift,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, palette.slate),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = palette.critical, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "YT / BROWSER STORAGE",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 1.1.sp,
                    color = palette.bone,
                )
            }
            DiagKvRow("Total on Disk", BrowserCleaner.formatBytes(browserStorage.totalBytes), palette)
            DiagKvRow("Cache / WebView", "${BrowserCleaner.formatBytes(browserStorage.cacheBytes)} / ${BrowserCleaner.formatBytes(browserStorage.webViewDataBytes)}", palette)
            DiagKvRow("File Count", "${browserStorage.fileCount}", palette)
            DiagKvRow("Auto-Wipe on Close", if (prefs.autoCleanBrowser) "ON" else "OFF", palette)
            Button(
                onClick = onWipeBrowserStorage,
                enabled = !isCleaningBrowser,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.critical,
                    contentColor = Color.White,
                    disabledContainerColor = palette.slate,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("diag_wipe_browser_button"),
            ) {
                Text(
                    text = if (isCleaningBrowser) "WIPING..." else "WIPE ALL BROWSER & CACHE DATA",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.0.sp,
                )
            }
        }
    }

    Button(
        onClick = onToggleSafeMode,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (telemetry.safeModeActive) palette.warning else palette.slate,
            contentColor = if (telemetry.safeModeActive) palette.ink else palette.bone,
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("safe_mode_button"),
    ) {
        Text(
            text = if (telemetry.safeModeActive) "EXIT SAFE MODE" else "ENABLE SAFE MODE",
            fontFamily = ArchivoFamily,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun DiagStatCard(
    label: String,
    value: String,
    sub: String,
    valueColor: Color,
    palette: DashPalette,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = palette.inkLift,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, palette.slate),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, fontFamily = BarlowCondensedFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.0.sp, color = palette.ash)
            Text(value, fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = valueColor)
            Text(sub, fontFamily = ArchivoFamily, fontSize = 11.sp, color = palette.ash, maxLines = 1)
        }
    }
}

@Composable
private fun DiagKvRow(label: String, value: String, palette: DashPalette) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontFamily = ArchivoFamily, fontSize = 13.sp, color = palette.ash)
        Text(value, fontFamily = ChakraPetchFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = palette.bone)
    }
}
