package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ElectricScooter
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AddressFormat
import com.example.data.BluetoothScanState
import com.example.data.DashPreferences
import com.example.data.NetworkLinkState
import com.example.data.NetworkScooterLink
import com.example.data.VehicleTelemetry
import com.example.data.hhmis.HhmisLinkState
import com.example.ui.theme.ArchivoFamily
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.DashPalette

/**
 * 1-tap Connect Ola S1 sheet with 3 safe, real connection modes:
 * 1. Wi-Fi / Hotspot (IPv4, IPv6 like `fe80::...%wlan2`, or MAC) — read-only reachability check
 * 2. Direct Scooter Head Unit (HHMIS Binder — full real telemetry, read-only by default)
 * 3. Bluetooth (paired/nearby scanner for calls/audio/proximity — never claims CAN/BMS data)
 */
@Composable
fun ConnectScooterSheet(
    telemetry: VehicleTelemetry,
    prefs: DashPreferences,
    btState: BluetoothScanState,
    palette: DashPalette,
    accent: Color,
    onConnectIpOrMac: (String) -> Unit,
    onRefreshHotspot: () -> Unit,
    onContinueOffline: () -> Unit,
    onRetryHhmis: () -> Unit,
    onRefreshBluetooth: () -> Unit,
    onStartBtScan: () -> Unit,
    onStopBtScan: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    // Default to Wi-Fi/IP when on a phone, Head Unit when running directly on Ola S1.
    var tab by remember { mutableIntStateOf(if (telemetry.olaServiceDetected) 1 else 0) }
    var addressText by remember(prefs.savedScooterAddress) {
        mutableStateOf(
            telemetry.networkLink.inputAddress.ifBlank { prefs.savedScooterAddress }
        )
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val ok = grants.values.any { it }
        if (ok) onStartBtScan() else onRefreshBluetooth()
    }

    fun requestBtScan() {
        val needed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        if (btState.hasPermission) onStartBtScan() else btPermissionLauncher.launch(needed)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.74f))
            .clickable {
                onStopBtScan()
                onDismiss()
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            color = palette.inkLift,
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            border = BorderStroke(1.dp, palette.slate),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .clickable(enabled = false) {},
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.ElectricScooter,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "CONNECT OLA S1",
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            letterSpacing = 1.4.sp,
                            color = palette.bone,
                        )
                    }
                    IconButton(
                        onClick = {
                            onStopBtScan()
                            onDismiss()
                        },
                        modifier = Modifier.testTag("close_connect_sheet_button"),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = palette.ash)
                    }
                }

                // Safety lock badge
                Surface(
                    color = (if (prefs.readOnlySafety) palette.eco else palette.warning).copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, (if (prefs.readOnlySafety) palette.eco else palette.warning).copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = if (prefs.readOnlySafety) palette.eco else palette.warning,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = if (prefs.readOnlySafety) {
                                "Read-Only Safety Lock ON · Zero risky writes · OTA blocked"
                            } else {
                                "Write commands unlocked in Settings · OTA stays blocked"
                            },
                            fontFamily = ArchivoFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = if (prefs.readOnlySafety) palette.eco else palette.warning,
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ConnectModeTab(
                        label = "WI-FI / IP",
                        selected = tab == 0,
                        accent = accent,
                        palette = palette,
                        tag = "connect_tab_wifi_ip",
                        onClick = {
                            tab = 0
                            onRefreshHotspot()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    ConnectModeTab(
                        label = "HEAD UNIT",
                        selected = tab == 1,
                        accent = accent,
                        palette = palette,
                        tag = "connect_tab_headunit",
                        onClick = { tab = 1 },
                        modifier = Modifier.weight(1f),
                    )
                    ConnectModeTab(
                        label = "BLUETOOTH",
                        selected = tab == 2,
                        accent = accent,
                        palette = palette,
                        tag = "connect_tab_bluetooth",
                        onClick = {
                            tab = 2
                            onRefreshBluetooth()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (tab) {
                        0 -> WifiIpConnectSection(
                            addressText = addressText,
                            onAddressChange = { addressText = it },
                            telemetry = telemetry,
                            palette = palette,
                            accent = accent,
                            onConnect = { onConnectIpOrMac(addressText) },
                            onCancel = onDismiss,
                            onContinueOffline = onContinueOffline,
                            onRefreshHotspot = onRefreshHotspot,
                        )
                        1 -> HeadUnitConnectSection(telemetry, palette, accent, onRetryHhmis)
                        else -> BluetoothConnectSection(
                            btState = btState,
                            palette = palette,
                            accent = accent,
                            onScanClick = ::requestBtScan,
                            onOpenSettings = onOpenBluetoothSettings,
                        )
                    }

                    Text(
                        text = "Use at your own risk. The developer is not liable.\nZero tracking · No Google Analytics · 100% local.",
                        fontFamily = ArchivoFamily,
                        fontSize = 11.sp,
                        color = palette.ash.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center,
                        lineHeight = 15.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WifiIpConnectSection(
    addressText: String,
    onAddressChange: (String) -> Unit,
    telemetry: VehicleTelemetry,
    palette: DashPalette,
    accent: Color,
    onConnect: () -> Unit,
    onCancel: () -> Unit,
    onContinueOffline: () -> Unit,
    onRefreshHotspot: () -> Unit,
) {
    val detected = NetworkScooterLink.detectFormat(addressText)
    val net = telemetry.networkLink
    val stateColor = when (net.state) {
        NetworkLinkState.REACHABLE -> palette.eco
        NetworkLinkState.CHECKING -> palette.warning
        NetworkLinkState.UNREACHABLE, NetworkLinkState.INVALID -> palette.critical
        NetworkLinkState.IDLE -> palette.ash
    }

    // Clear IP & MAC instructions matching real Ola S1 Hotspot workflow
    Surface(
        color = palette.ink,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.slate),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Wifi, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "SCOOTER HOTSPOT CONNECTION",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.0.sp,
                    color = palette.bone,
                )
            }
            Text(
                text = "IP: on the scooter, open Settings → Wi-Fi and tap the connected network to see its IP address.",
                fontFamily = ArchivoFamily,
                fontSize = 12.sp,
                color = palette.ash,
                lineHeight = 16.sp,
            )
            Text(
                text = "MAC: on your phone, open Hotspot devices to see the scooter's MAC.",
                fontFamily = ArchivoFamily,
                fontSize = 12.sp,
                color = palette.ash,
                lineHeight = 16.sp,
            )
        }
    }

    // Status row
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .background(stateColor, CircleShape),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = net.state.label,
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 1.0.sp,
                color = stateColor,
            )
        }
        val badgeText = when (detected) {
            AddressFormat.EMPTY -> "AUTO-DETECT"
            else -> detected.label
        }
        val badgeColor = when (detected) {
            AddressFormat.IPV4, AddressFormat.IPV6, AddressFormat.MAC -> accent
            AddressFormat.INVALID -> palette.critical
            AddressFormat.EMPTY -> palette.ash
        }
        Surface(
            color = badgeColor.copy(alpha = 0.16f),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f)),
        ) {
            Text(
                text = badgeText,
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = badgeColor,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }

    OutlinedTextField(
        value = addressText,
        onValueChange = onAddressChange,
        label = { Text("IP or MAC address", fontFamily = ArchivoFamily, fontSize = 12.sp) },
        placeholder = { Text("fe80::...%wlan2 or 192.168.43.x", fontFamily = ChakraPetchFamily, fontSize = 12.sp) },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = accent,
            unfocusedBorderColor = palette.slate,
            focusedLabelColor = accent,
            unfocusedLabelColor = palette.ash,
            focusedTextColor = palette.bone,
            unfocusedTextColor = palette.bone,
            focusedContainerColor = palette.ink,
            unfocusedContainerColor = palette.ink,
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scooter_ip_mac_input"),
    )

    if (net.statusDetail.isNotBlank()) {
        Text(
            text = net.statusDetail,
            fontFamily = ArchivoFamily,
            fontSize = 11.sp,
            color = if (net.state == NetworkLinkState.REACHABLE) palette.eco else palette.ash,
            lineHeight = 16.sp,
        )
    }

    // Exact Cancel / Connect actions
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedButton(
            onClick = onCancel,
            border = BorderStroke(1.dp, palette.slate),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("connect_cancel_button"),
        ) {
            Text(
                text = "CANCEL",
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = palette.bone,
            )
        }
        Button(
            onClick = onConnect,
            enabled = net.state != NetworkLinkState.CHECKING,
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("connect_ip_button"),
        ) {
            if (net.state == NetworkLinkState.CHECKING) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.Black)
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = if (net.state == NetworkLinkState.CHECKING) "CHECKING..." else "CONNECT",
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
        }
    }

    TextButton(
        onClick = onContinueOffline,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("continue_offline_button"),
    ) {
        Text(
            text = "Continue in offline mode",
            fontFamily = ArchivoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            color = palette.bone,
        )
    }

    // Active local hotspot interfaces (helps user verify zone name like %wlan2)
    Surface(
        color = palette.ink,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, palette.slate),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "THIS DEVICE INTERFACES",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 0.9.sp,
                    color = palette.ash,
                )
                Text(
                    text = "REFRESH",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = accent,
                    modifier = Modifier
                        .clickable { onRefreshHotspot() }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            if (net.localInterfaces.isEmpty()) {
                Text(
                    text = "No active Wi-Fi/Hotspot interface detected.",
                    fontFamily = ArchivoFamily,
                    fontSize = 11.sp,
                    color = palette.ash,
                )
            } else {
                net.localInterfaces.forEach { iface ->
                    Text(
                        text = iface,
                        fontFamily = ChakraPetchFamily,
                        fontSize = 11.sp,
                        color = palette.bone,
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectModeTab(
    label: String,
    selected: Boolean,
    accent: Color,
    palette: DashPalette,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (selected) accent.copy(alpha = 0.20f) else palette.ink,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (selected) accent else palette.slate),
        modifier = modifier
            .testTag(tag)
            .clickable { onClick() },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
        ) {
            Text(
                text = label,
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 0.9.sp,
                maxLines = 1,
                color = if (selected) accent else palette.ash,
            )
        }
    }
}

@Composable
private fun HeadUnitConnectSection(
    telemetry: VehicleTelemetry,
    palette: DashPalette,
    accent: Color,
    onRetryHhmis: () -> Unit,
) {
    val snap = telemetry.hhmisSnapshot
    val isLive = telemetry.isScooterLive
    val statusColor = when (snap.linkState) {
        HhmisLinkState.CONNECTED -> palette.eco
        HhmisLinkState.BINDING -> palette.warning
        else -> palette.warning
    }

    Surface(
        color = palette.ink,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isLive) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = snap.linkState.label,
                    fontFamily = ChakraPetchFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = statusColor,
                )
            }
            Text(
                text = when (snap.linkState) {
                    HhmisLinkState.CONNECTED -> "Live scooter stream active! Packets: ${snap.packetsReceived}. Contract: ${snap.contractName}."
                    HhmisLinkState.NOT_INSTALLED -> "com.android.hmiserverapp is only present on the Ola S1 scooter head unit. Install this APK directly on your scooter screen for safe, real-time speed, SOC, pack volts/amps, temps, range, odo, and fault codes."
                    HhmisLinkState.BINDING -> "Binding read-only to com.android.hmiserverapp.VehicleParserService..."
                    else -> snap.lastError.ifBlank { "Tap Connect Now to bind with Ola S1 head unit." }
                },
                fontFamily = ArchivoFamily,
                fontSize = 12.sp,
                color = palette.ash,
                lineHeight = 17.sp,
            )
        }
    }

    Button(
        onClick = onRetryHhmis,
        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("sheet_connect_hhmis_button"),
    ) {
        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (isLive) "REBIND SCOOTER SERVICE" else "CONNECT TO OLA S1 HEAD UNIT",
            fontFamily = BarlowCondensedFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            letterSpacing = 1.0.sp,
        )
    }
}

@Composable
private fun BluetoothConnectSection(
    btState: BluetoothScanState,
    palette: DashPalette,
    accent: Color,
    onScanClick: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Surface(
        color = palette.warning.copy(alpha = 0.12f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = "Safe Bluetooth mode: only scans & opens Android pairing settings for calls/audio/proximity. It does NOT send raw Bluetooth commands or touch scooter firmware/BMS.",
            fontFamily = ArchivoFamily,
            fontSize = 11.sp,
            color = palette.warning,
            lineHeight = 16.sp,
            modifier = Modifier.padding(12.dp),
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = onScanClick,
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("bt_scan_button"),
        ) {
            if (btState.isScanning) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.Black)
            } else {
                Icon(Icons.Default.BluetoothSearching, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (btState.isScanning) "SCANNING..." else "SCAN NEARBY",
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
            )
        }
        OutlinedButton(
            onClick = onOpenSettings,
            border = BorderStroke(1.dp, palette.slate),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag("bt_settings_button"),
        ) {
            Icon(Icons.Default.Settings, contentDescription = null, tint = palette.bone, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("PAIR", fontFamily = BarlowCondensedFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = palette.bone)
        }
    }

    Text(
        text = btState.statusText,
        fontFamily = ArchivoFamily,
        fontSize = 12.sp,
        color = palette.ash,
    )

    btState.devices.forEach { dev ->
        Surface(
            color = palette.ink,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, if (dev.isLikelyOla) palette.eco else palette.slate),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenSettings() },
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
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(
                                (if (dev.isLikelyOla) palette.eco else accent).copy(alpha = 0.16f),
                                CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (dev.isLikelyOla) Icons.Default.ElectricScooter else Icons.Default.Bluetooth,
                            contentDescription = null,
                            tint = if (dev.isLikelyOla) palette.eco else accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = dev.name,
                            fontFamily = ArchivoFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = palette.bone,
                        )
                        Text(
                            text = "${dev.address}${if (dev.isLikelyOla) " · Likely Ola S1" else ""}",
                            fontFamily = ArchivoFamily,
                            fontSize = 11.sp,
                            color = if (dev.isLikelyOla) palette.eco else palette.ash,
                        )
                    }
                }
                Text(
                    text = if (dev.isBonded) "PAIRED" else "PAIR",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.0.sp,
                    color = if (dev.isBonded) palette.eco else accent,
                )
            }
        }
    }
}
