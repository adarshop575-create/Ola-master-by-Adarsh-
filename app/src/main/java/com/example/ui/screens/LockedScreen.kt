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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ArchivoFamily
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.DashPalette

@Composable
fun LockedScreen(
    palette: DashPalette,
    accent: Color,
    pinInput: String,
    pinError: String?,
    lockoutSeconds: Int,
    onAppendDigit: (String) -> Unit,
    onDeleteDigit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showEmergencySheet by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.ink)
            .padding(horizontal = 28.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(palette.slate.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Scooter locked",
                    tint = palette.bone,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "LOCKED",
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                letterSpacing = 2.6.sp,
                color = palette.bone,
            )
            Text(
                text = if (lockoutSeconds > 0) {
                    "Locked out for ${lockoutSeconds}s"
                } else {
                    "Enter 4-digit passcode (default 1234)"
                },
                fontFamily = ArchivoFamily,
                fontSize = 13.sp,
                color = if (lockoutSeconds > 0) palette.critical else palette.ash,
            )

            Spacer(Modifier.height(22.dp))

            // 4-dot PIN indicator
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                repeat(4) { index ->
                    val filled = index < pinInput.length
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    pinError != null && lockoutSeconds == 0 -> palette.critical.copy(alpha = 0.6f)
                                    filled -> accent
                                    else -> palette.slate
                                }
                            ),
                    )
                }
            }

            if (pinError != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = pinError,
                    fontFamily = ArchivoFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    color = palette.critical,
                )
            }
        }

        // Custom OpenDash numeric keypad
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("EMERG", "0", "DEL"),
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.width(290.dp),
        ) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    row.forEach { key ->
                        when (key) {
                            "EMERG" -> KeypadTile(
                                label = "SOS",
                                palette = palette,
                                textColor = palette.warning,
                                tag = "keypad_emergency",
                                onClick = { showEmergencySheet = true },
                                modifier = Modifier.weight(1f),
                            )
                            "DEL" -> Surface(
                                color = palette.inkLift,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, palette.slate),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(64.dp)
                                    .testTag("keypad_delete")
                                    .clickable(enabled = lockoutSeconds == 0) { onDeleteDigit() },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                                        contentDescription = "Delete digit",
                                        tint = palette.bone,
                                    )
                                }
                            }
                            else -> KeypadTile(
                                label = key,
                                palette = palette,
                                textColor = palette.bone,
                                tag = "keypad_$key",
                                enabled = lockoutSeconds == 0,
                                onClick = { onAppendDigit(key) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = "Turn handlebar left to engage steering lock",
            fontFamily = ArchivoFamily,
            fontSize = 12.sp,
            color = palette.ash,
        )
    }

    if (showEmergencySheet) {
        AlertDialog(
            onDismissRequest = { showEmergencySheet = false },
            containerColor = palette.inkLift,
            title = {
                Text("Emergency Info", color = palette.bone, fontFamily = ArchivoFamily, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "OpenDash lock screen protects vehicle controls while displaying owner emergency info. No active SOS call is made in demo mode.",
                    color = palette.ash,
                    fontFamily = ArchivoFamily,
                )
            },
            confirmButton = {
                TextButton(onClick = { showEmergencySheet = false }) {
                    Text("Close", color = accent)
                }
            },
        )
    }
}

@Composable
private fun KeypadTile(
    label: String,
    palette: DashPalette,
    textColor: Color,
    tag: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = palette.inkLift,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, palette.slate),
        modifier = modifier
            .height(64.dp)
            .testTag(tag)
            .clickable(enabled = enabled) { onClick() },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontFamily = if (label == "SOS") BarlowCondensedFamily else ChakraPetchFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = if (label == "SOS") 15.sp else 26.sp,
                color = if (enabled) textColor else palette.ash,
            )
        }
    }
}
