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
                DiagTab.OVERVIEW -> OverviewTabContent(telemetry, prefs, palette, accent)
                DiagTab.BATTERY -> BatteryTabContent(telemetry, prefs, palette, accent)
                DiagTab.LIVE -> LiveTabContent(telemetry, prefs, palette, accent)
                DiagTab.FAULTS -> FaultsTabContent(telemetry, palette, accent, faultCatalog)
                DiagTab.SYSTEM -> SystemTabContent(telemetry, prefs, palette, accent, onToggleSafeMode)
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
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DiagStatCard(
            label = "DEVICE BATTERY",
            value = "${telemetry.socPct.toInt()}%",
            sub = if (telemetry.isCharging) "Charging now" else "Discharging",
            valueColor = if (telemetry.socPct <= 20f) palette.warning else palette.eco,
            palette = palette,
            modifier = Modifier.weight(1f),
        )
        DiagStatCard(
            label = "BATTERY VOLTS",
            value = String.format("%.2f V", telemetry.packVoltageV),
            sub = if (telemetry.motorTempC > 0f) formatTemp(telemetry.motorTempC, prefs.useFahrenheit) else "N/A",
            valueColor = accent,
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
            DiagKvRow("Telemetry Source", telemetry.telemetrySource.label, palette)
            DiagKvRow("Ola S1 Head Unit", if (telemetry.olaServiceDetected) "Detected" else "Not on this device", palette)
            DiagKvRow("GPS Accuracy", if (telemetry.gpsAccuracyM > 0f) "±${telemetry.gpsAccuracyM.toInt()} m" else "Inactive", palette)
            DiagKvRow("App RAM Usage", "${telemetry.appRamUsedMb} MB", palette)
            DiagKvRow("Low-RAM Hardware", if (telemetry.isLowRamDevice) "Yes (Lite Mode best)" else "No", palette)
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
                    text = "No scooter BMS cell stream connected yet.\n\nOn an Ola S1 head unit with the OpenDash AIDL service installed, all 14 individual cell voltages and 6 pack thermal sensors will render live here.",
                    fontFamily = ArchivoFamily,
                    fontSize = 13.sp,
                    color = palette.ash,
                    lineHeight = 19.sp,
                )
                DiagKvRow("Local Battery Level", "${telemetry.socPct.toInt()}%", palette)
                DiagKvRow("Local Voltage", String.format("%.2f V", telemetry.packVoltageV), palette)
                DiagKvRow("Local Temperature", if (telemetry.motorTempC > 0f) formatTemp(telemetry.motorTempC, prefs.useFahrenheit) else "--", palette)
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
        DiagStatCard("LIVE SPEED", "${telemetry.speedKmh.toInt()} $speedUnit", telemetry.gpsStatusText, accent, palette, Modifier.weight(1f))
        DiagStatCard("TOP SEEN", "${telemetry.topSpeedSeenKmh} $speedUnit", "This session", palette.bone, palette, Modifier.weight(1f))
    }
    Surface(
        color = palette.inkLift,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, palette.slate),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            DiagKvRow("GPS Active", if (telemetry.gpsActive) "Yes (1 Hz low-power)" else "Paused", palette)
            DiagKvRow("Battery Level", "${telemetry.socPct.toInt()}%", palette)
            DiagKvRow("Battery Voltage", String.format("%.2f V", telemetry.packVoltageV), palette)
            DiagKvRow("Battery Temp", if (telemetry.motorTempC > 0f) formatTemp(telemetry.motorTempC, prefs.useFahrenheit) else "--", palette)
            DiagKvRow("Charging State", if (telemetry.isCharging) "Charging" else "Unplugged", palette)
            DiagKvRow("Motor / MCU CAN", if (telemetry.olaServiceDetected) "Ready" else "Requires Ola S1 unit", palette)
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
