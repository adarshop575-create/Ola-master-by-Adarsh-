package com.example.ui.components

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SafetyAlertType
import com.example.data.TurnSignal
import com.example.data.VehicleTelemetry
import com.example.ui.theme.ArchivoFamily
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.DashPalette

/**
 * Pull-down quick control panel (`lib/widgets/controls/control_panel.dart`)
 * for brightness, volume, lights, hazard, trunk, auto-ride, charging, and lock.
 */
@Composable
fun QuickControlPanelOverlay(
    telemetry: VehicleTelemetry,
    palette: DashPalette,
    accent: Color,
    onDismiss: () -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onVolumeChange: (Int) -> Unit,
    onCycleBeam: () -> Unit,
    onToggleHazard: () -> Unit,
    onToggleTrunk: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenCharging: () -> Unit,
    onLockScooter: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable { onDismiss() },
        contentAlignment = Alignment.TopCenter,
    ) {
        Surface(
            color = palette.inkLift,
            shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
            border = BorderStroke(1.dp, palette.slate),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false) {},
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "CONTROL PANEL",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = 1.6.sp,
                        color = palette.bone,
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_controls_button"),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close controls", tint = palette.ash)
                    }
                }

                // Quick action tiles row 1
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ControlTile(
                        icon = Icons.Default.Highlight,
                        label = "Beam: ${telemetry.headlampMode.label}",
                        active = telemetry.headlampMode != com.example.data.HeadlampMode.OFF,
                        activeColor = palette.normal,
                        palette = palette,
                        onClick = onCycleBeam,
                        modifier = Modifier.weight(1f),
                    )
                    ControlTile(
                        icon = Icons.Default.Warning,
                        label = "Hazard",
                        active = telemetry.turnSignal == TurnSignal.HAZARD,
                        activeColor = palette.warning,
                        palette = palette,
                        onClick = onToggleHazard,
                        modifier = Modifier.weight(1f),
                    )
                    ControlTile(
                        icon = Icons.Default.Luggage,
                        label = if (telemetry.trunkOpen) "Boot Open" else "Open Boot",
                        active = telemetry.trunkOpen,
                        activeColor = accent,
                        palette = palette,
                        onClick = onToggleTrunk,
                        modifier = Modifier.weight(1f),
                    )
                }

                // Quick action tiles row 2
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ControlTile(
                        icon = Icons.Default.Public,
                        label = "YT / Web",
                        active = false,
                        activeColor = accent,
                        palette = palette,
                        onClick = onOpenBrowser,
                        modifier = Modifier.weight(1f),
                    )
                    ControlTile(
                        icon = Icons.Default.Bolt,
                        label = if (telemetry.isCharging) "Charging" else "Charge",
                        active = telemetry.isCharging,
                        activeColor = palette.charging,
                        palette = palette,
                        onClick = onOpenCharging,
                        modifier = Modifier.weight(1f),
                    )
                    ControlTile(
                        icon = Icons.Default.Lock,
                        label = "Lock",
                        active = false,
                        activeColor = palette.critical,
                        palette = palette,
                        onClick = onLockScooter,
                        modifier = Modifier.weight(1f),
                    )
                }

                // Brightness slider
                ControlSliderRow(
                    icon = Icons.Default.Brightness6,
                    label = "Brightness",
                    value = telemetry.brightnessPct,
                    accent = accent,
                    palette = palette,
                    onChange = onBrightnessChange,
                )

                // Volume slider
                ControlSliderRow(
                    icon = Icons.Default.VolumeUp,
                    label = "Volume",
                    value = telemetry.volumePct,
                    accent = accent,
                    palette = palette,
                    onChange = onVolumeChange,
                )
            }
        }
    }
}

@Composable
private fun ControlTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    palette: DashPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (active) activeColor.copy(alpha = 0.2f) else palette.ink,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (active) activeColor else palette.slate),
        modifier = modifier.clickable { onClick() },
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) activeColor else palette.bone,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                fontFamily = ArchivoFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                maxLines = 1,
                color = if (active) activeColor else palette.bone,
            )
        }
    }
}

@Composable
private fun ControlSliderRow(
    icon: ImageVector,
    label: String,
    value: Int,
    accent: Color,
    palette: DashPalette,
    onChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = label, tint = palette.ash, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt()) },
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = palette.slate,
            ),
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = "$value%",
            fontFamily = ChakraPetchFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = palette.bone,
            modifier = Modifier.width(40.dp),
            textAlign = TextAlign.End,
        )
    }
}

/**
 * Full-screen safety overlay drawn above everything (`lib/screens/safety/safety_overlay.dart`).
 */
@Composable
fun SafetyAlertOverlay(
    alert: SafetyAlertType,
    palette: DashPalette,
    onDismiss: () -> Unit,
) {
    val alertColor = if (alert.isCritical) palette.critical else palette.warning
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = palette.inkLift,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(2.dp, alertColor),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = alert.title,
                    tint = alertColor,
                    modifier = Modifier.size(48.dp),
                )
                Text(
                    text = alert.title.uppercase(),
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    letterSpacing = 1.6.sp,
                    color = alertColor,
                )
                Text(
                    text = alert.message,
                    fontFamily = ArchivoFamily,
                    fontSize = 14.sp,
                    color = palette.bone,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = alertColor,
                        contentColor = if (alert.isCritical) Color.White else palette.ink,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("dismiss_safety_alert_button"),
                ) {
                    Text(
                        text = if (alert.isCritical) "I'M OK — CLEAR ALERT" else "ACKNOWLEDGE",
                        fontFamily = ArchivoFamily,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
