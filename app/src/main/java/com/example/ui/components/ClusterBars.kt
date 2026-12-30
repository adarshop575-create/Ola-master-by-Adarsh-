package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CruiseMode
import com.example.data.DriveMode
import com.example.data.HeadlampMode
import com.example.data.TurnSignal
import com.example.data.VehicleTelemetry
import com.example.ui.theme.ArchivoFamily
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.DashPalette
import com.example.ui.theme.SignalColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Top instrument status bar with live clock, connectivity badges, DEMO indicator,
 * and quick-control panel trigger.
 */
@Composable
fun DashStatusBar(
    palette: DashPalette,
    telemetry: VehicleTelemetry,
    accent: Color,
    onOpenControls: () -> Unit,
    onLockClick: () -> Unit,
    onConnectClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var timeText by remember {
        mutableStateOf(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()))
    }
    LaunchedEffect(Unit) {
        while (true) {
            timeText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            delay(15_000L)
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = timeText,
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
                color = palette.bone,
            )
            Spacer(Modifier.width(10.dp))
            val pillColor = when {
                telemetry.safeModeActive -> palette.warning
                telemetry.telemetrySource == com.example.data.TelemetrySource.SCOOTER_LIVE -> palette.eco
                telemetry.telemetrySource == com.example.data.TelemetrySource.SCOOTER_CONNECTING -> palette.warning
                telemetry.telemetrySource == com.example.data.TelemetrySource.LIVE_GPS -> accent
                else -> palette.ash
            }
            Surface(
                color = pillColor.copy(alpha = 0.16f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, pillColor.copy(alpha = 0.6f)),
                modifier = Modifier
                    .testTag("status_connect_button")
                    .minimumInteractiveComponentSize()
                    .clickable { onConnectClick() },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.Bluetooth,
                        contentDescription = "Connect Ola S1",
                        tint = pillColor,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (telemetry.safeModeActive) "SAFE MODE" else "${telemetry.telemetrySource.label} · CONNECT",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 0.9.sp,
                        color = pillColor,
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Wifi,
                contentDescription = "Wi-Fi connected",
                tint = palette.bone.copy(alpha = 0.85f),
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Default.Bluetooth,
                contentDescription = "Phone Bluetooth connected",
                tint = palette.normal,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            IconButton(
                onClick = onOpenControls,
                modifier = Modifier.testTag("open_controls_button"),
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = "Open quick control panel",
                    tint = palette.bone,
                    modifier = Modifier.size(21.dp),
                )
            }
            IconButton(
                onClick = onLockClick,
                modifier = Modifier.testTag("status_lock_button"),
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Lock scooter",
                    tint = palette.ash,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

/**
 * ISO 2575 compliant tell-tale indicator strip:
 * Turn signals & low beam fixed green; high beam fixed blue; warnings amber/red.
 */
@Composable
fun TelltaleStrip(
    telemetry: VehicleTelemetry,
    palette: DashPalette,
    onToggleSignal: (TurnSignal) -> Unit,
    onCycleBeam: () -> Unit,
    onToggleSideStand: () -> Unit,
    onToggleCruise: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val blinkTransition = rememberInfiniteTransition(label = "blink")
    val blinkAlpha by blinkTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "blinkAlpha",
    )

    val leftOn = telemetry.turnSignal == TurnSignal.LEFT || telemetry.turnSignal == TurnSignal.HAZARD
    val rightOn = telemetry.turnSignal == TurnSignal.RIGHT || telemetry.turnSignal == TurnSignal.HAZARD
    val turnGreen = SignalColors.turn(palette.isLight)
    val lowGreen = SignalColors.lowBeam(palette.isLight)
    val highBlue = SignalColors.highBeam(palette.isLight)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(
            onClick = { onToggleSignal(TurnSignal.LEFT) },
            modifier = Modifier.testTag("turn_left_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Left turn signal",
                tint = if (leftOn) turnGreen else palette.slate,
                modifier = Modifier
                    .size(26.dp)
                    .alpha(if (leftOn) blinkAlpha else 1f),
            )
        }

        // Center lamp tell-tales
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconButton(
                onClick = onCycleBeam,
                modifier = Modifier.testTag("headlamp_button"),
            ) {
                Icon(
                    imageVector = if (telemetry.headlampMode == HeadlampMode.AUTO) {
                        Icons.Outlined.WbSunny
                    } else {
                        Icons.Default.Highlight
                    },
                    contentDescription = "Headlamp ${telemetry.headlampMode.label}",
                    tint = when (telemetry.headlampMode) {
                        HeadlampMode.OFF -> palette.slate
                        HeadlampMode.HIGH -> highBlue
                        HeadlampMode.LOW, HeadlampMode.AUTO -> lowGreen
                    },
                    modifier = Modifier.size(22.dp),
                )
            }

            IconButton(
                onClick = onToggleCruise,
                modifier = Modifier.testTag("cruise_button"),
            ) {
                Icon(
                    imageVector = Icons.Default.Speed,
                    contentDescription = "Cruise control",
                    tint = if (telemetry.cruiseMode == CruiseMode.ACTIVE) palette.eco else palette.slate,
                    modifier = Modifier.size(22.dp),
                )
            }

            if (telemetry.isCharging) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(palette.charging.copy(alpha = 0.2f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = "Charging active",
                        tint = palette.charging,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            if (telemetry.activeFaults.isNotEmpty() || telemetry.sideStandDown) {
                IconButton(
                    onClick = onToggleSideStand,
                    modifier = Modifier.testTag("warning_telltale_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Active warning indicator",
                        tint = if (telemetry.activeFaults.isNotEmpty()) palette.critical else palette.warning,
                        modifier = Modifier.size(22.dp),
                    )
                }
            } else {
                IconButton(
                    onClick = onToggleSideStand,
                    modifier = Modifier.testTag("stand_toggle_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Ready to ride — tap to test side stand",
                        tint = palette.eco.copy(alpha = 0.72f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        IconButton(
            onClick = { onToggleSignal(TurnSignal.RIGHT) },
            modifier = Modifier.testTag("turn_right_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Right turn signal",
                tint = if (rightOn) turnGreen else palette.slate,
                modifier = Modifier
                    .size(26.dp)
                    .alpha(if (rightOn) blinkAlpha else 1f),
            )
        }
    }
}

/**
 * Interactive drive-mode ladder (`ECO` / `NORMAL` / `SPORT` / `HYPER` / `DIY`).
 */
@Composable
fun ModeLadder(
    selectedMode: DriveMode,
    palette: DashPalette,
    onSelectMode: (DriveMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DriveMode.entries.forEach { mode ->
            val isSelected = mode == selectedMode
            val modeColor = palette.accentFor(mode)
            val bg by animateColorAsState(
                targetValue = if (isSelected) modeColor.copy(alpha = 0.18f) else palette.inkLift,
                animationSpec = tween(180),
                label = "modeBg",
            )
            val border by animateColorAsState(
                targetValue = if (isSelected) modeColor else palette.slate,
                animationSpec = tween(180),
                label = "modeBorder",
            )

            Surface(
                color = bg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, border),
                modifier = Modifier
                    .weight(1f)
                    .testTag("mode_${mode.name.lowercase()}_button")
                    .clickable { onSelectMode(mode) },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(vertical = 14.dp, horizontal = 2.dp),
                ) {
                    Text(
                        text = mode.label,
                        fontFamily = ArchivoFamily,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 11.sp,
                        letterSpacing = 0.7.sp,
                        maxLines = 1,
                        color = if (isSelected) modeColor else palette.ash,
                    )
                }
            }
        }
    }
}
