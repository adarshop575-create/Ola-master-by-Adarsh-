package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CustomRideConfig
import com.example.data.DashPreferences
import com.example.data.RegenLevel
import com.example.data.SafetyAlertType
import com.example.ui.theme.ArchivoFamily
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.DashPalette

@Composable
fun SettingsScreen(
    prefs: DashPreferences,
    palette: DashPalette,
    accent: Color,
    onSelectPalette: (String) -> Unit,
    onAutoDayNightChange: (Boolean) -> Unit,
    onLiteModeChange: (Boolean) -> Unit,
    onReadOnlySafetyChange: (Boolean) -> Unit,
    onUseMilesChange: (Boolean) -> Unit,
    onUseFahrenheitChange: (Boolean) -> Unit,
    onRegenLevelChange: (RegenLevel) -> Unit,
    onCustomRideChange: (CustomRideConfig) -> Unit,
    onUpdatePasscode: (String) -> Unit,
    onTriggerSafetyAlert: (SafetyAlertType) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPinDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "SETTINGS & THEMES",
            fontFamily = BarlowCondensedFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            letterSpacing = 1.6.sp,
            color = palette.ash,
        )

        // Theme Picker — all 9 built-in OpenDash palettes
        SettingsSection(title = "PALETTE (${DashPalette.BuiltIn.size} BUILT-IN)", palette = palette) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DashPalette.BuiltIn.chunked(3).forEach { rowPalettes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowPalettes.forEach { p ->
                            val selected = prefs.paletteId == p.id
                            Surface(
                                color = p.ink,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) accent else p.slate),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("theme_${p.id}")
                                    .clickable { onSelectPalette(p.id) },
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            listOf(p.eco, p.normal, p.sport, p.hyper).forEach { dot ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(dot),
                                                )
                                            }
                                        }
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected",
                                                tint = p.eco,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = p.name,
                                        fontFamily = ArchivoFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        color = p.bone,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            SettingsToggleRow(
                label = "Lite Mode (Low CPU / RAM)",
                subtitle = "Pauses orbital animations & reduces polling for Ola S1",
                checked = prefs.liteMode,
                palette = palette,
                accent = accent,
                tag = "toggle_lite_mode",
                onCheckedChange = onLiteModeChange,
            )
            SettingsToggleRow(
                label = "Auto Day / Night",
                subtitle = "Switches light/dark by time of day",
                checked = prefs.autoDayNight,
                palette = palette,
                accent = accent,
                tag = "toggle_auto_day_night",
                onCheckedChange = onAutoDayNightChange,
            )
        }

        // Units & Riding
        SettingsSection(title = "UNITS & REGEN", palette = palette) {
            SettingsToggleRow(
                label = "Use Miles (mph)",
                subtitle = "Switch distance & speed from km/h",
                checked = prefs.useMiles,
                palette = palette,
                accent = accent,
                tag = "toggle_miles",
                onCheckedChange = onUseMilesChange,
            )
            SettingsToggleRow(
                label = "Fahrenheit (°F)",
                subtitle = "Motor and battery thermal readouts",
                checked = prefs.useFahrenheit,
                palette = palette,
                accent = accent,
                tag = "toggle_fahrenheit",
                onCheckedChange = onUseFahrenheitChange,
            )
            Text(
                text = "REGENERATIVE BRAKING",
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 1.0.sp,
                color = palette.ash,
                modifier = Modifier.padding(top = 6.dp),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RegenLevel.entries.forEach { level ->
                    val selected = level == prefs.regenLevel
                    Surface(
                        color = if (selected) accent.copy(alpha = 0.18f) else palette.ink,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (selected) accent else palette.slate),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("regen_${level.name.lowercase()}")
                            .clickable { onRegenLevelChange(level) },
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(vertical = 12.dp),
                        ) {
                            Text(
                                text = level.label,
                                fontFamily = ArchivoFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = if (selected) accent else palette.bone,
                            )
                        }
                    }
                }
            }
        }

        // Custom Ride (DIY / My Mode) Tuning
        SettingsSection(title = "DIY (MY MODE) TUNING", palette = palette) {
            TuningSlider(
                label = "Top Speed",
                valueText = "${prefs.customRide.topSpeedKmh} km/h",
                value = prefs.customRide.topSpeedKmh.toFloat(),
                range = 40f..120f,
                accent = palette.diy,
                palette = palette,
                onChange = { onCustomRideChange(prefs.customRide.copy(topSpeedKmh = it.toInt())) },
            )
            TuningSlider(
                label = "Peak Power",
                valueText = "${prefs.customRide.powerPercent}%",
                value = prefs.customRide.powerPercent.toFloat(),
                range = 30f..100f,
                accent = palette.diy,
                palette = palette,
                onChange = { onCustomRideChange(prefs.customRide.copy(powerPercent = it.toInt())) },
            )
            TuningSlider(
                label = "Throttle Response",
                valueText = "${prefs.customRide.throttleResponse}%",
                value = prefs.customRide.throttleResponse.toFloat(),
                range = 20f..100f,
                accent = palette.diy,
                palette = palette,
                onChange = { onCustomRideChange(prefs.customRide.copy(throttleResponse = it.toInt())) },
            )
            TuningSlider(
                label = "Regen Strength",
                valueText = "${prefs.customRide.regenPercent}%",
                value = prefs.customRide.regenPercent.toFloat(),
                range = 0f..100f,
                accent = palette.diy,
                palette = palette,
                onChange = { onCustomRideChange(prefs.customRide.copy(regenPercent = it.toInt())) },
            )
        }

        // Security & Safety Simulation
        SettingsSection(title = "SCOOTER SAFETY & SECURITY", palette = palette) {
            SettingsToggleRow(
                label = "Read-Only Safety Lock",
                subtitle = "Blocks all write commands to scooter (recommended). OTA firmware calls are permanently blocked.",
                checked = prefs.readOnlySafety,
                palette = palette,
                accent = palette.eco,
                tag = "toggle_read_only_safety",
                onCheckedChange = onReadOnlySafetyChange,
            )
            Button(
                onClick = { showPinDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = palette.slate, contentColor = palette.bone),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("change_passcode_button"),
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Change Lock Passcode", fontFamily = ArchivoFamily, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SafetyAlertType.entries.forEach { alert ->
                    Surface(
                        color = (if (alert.isCritical) palette.critical else palette.warning).copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (alert.isCritical) palette.critical else palette.warning),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("test_alert_${alert.name.lowercase()}")
                            .clickable { onTriggerSafetyAlert(alert) },
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (alert.isCritical) palette.critical else palette.warning,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = when (alert) {
                                    SafetyAlertType.SIDE_STAND -> "Stand"
                                    SafetyAlertType.LOW_BATTERY -> "Low Batt"
                                    SafetyAlertType.FALL_DETECTED -> "Fall"
                                },
                                fontFamily = ArchivoFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.bone,
                            )
                        }
                    }
                }
            }
        }

        // About
        Surface(
            color = palette.inkLift,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, palette.slate),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "OpenDash for Android",
                    fontFamily = ArchivoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = palette.bone,
                )
                Text(
                    text = "Native Kotlin & Jetpack Compose port inspired by abhijithvijayan/opendash (GPLv3). Uses real GPS speed, Android BatteryManager, RAM telemetry, and lightweight WebView for YouTube & Browser.",
                    fontFamily = ArchivoFamily,
                    fontSize = 12.sp,
                    color = palette.ash,
                )
            }
        }

        Spacer(Modifier.height(18.dp))
    }

    if (showPinDialog) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            containerColor = palette.inkLift,
            title = { Text("Change Passcode", color = palette.bone, fontFamily = ArchivoFamily) },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPin = it },
                    label = { Text("4-digit PIN", color = palette.ash) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = newPin.length == 4,
                    onClick = {
                        onUpdatePasscode(newPin)
                        showPinDialog = false
                    },
                ) { Text("Save", color = accent) }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("Cancel", color = palette.ash) }
            },
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    palette: DashPalette,
    content: @Composable () -> Unit,
) {
    Surface(
        color = palette.inkLift,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, palette.slate),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = title,
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 1.2.sp,
                color = palette.ash,
            )
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    palette: DashPalette,
    accent: Color,
    tag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                fontFamily = ArchivoFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                color = palette.bone,
            )
            Text(
                text = subtitle,
                fontFamily = ArchivoFamily,
                fontSize = 12.sp,
                color = palette.ash,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.ink,
                checkedTrackColor = accent,
                uncheckedThumbColor = palette.ash,
                uncheckedTrackColor = palette.slate,
            ),
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
private fun TuningSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    palette: DashPalette,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontFamily = ArchivoFamily, fontSize = 13.sp, color = palette.bone)
            Text(valueText, fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = accent)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = palette.slate,
            ),
        )
    }
}
