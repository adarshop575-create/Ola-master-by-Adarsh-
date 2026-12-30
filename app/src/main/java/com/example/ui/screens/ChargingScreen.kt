package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DashPreferences
import com.example.data.VehicleTelemetry
import com.example.data.formatTemp
import com.example.ui.components.BatteryRing
import com.example.ui.theme.ArchivoFamily
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.DashPalette

@Composable
fun ChargingScreen(
    telemetry: VehicleTelemetry,
    prefs: DashPreferences,
    palette: DashPalette,
    onChargeLimitChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = palette.charging
    val isCharging = telemetry.isCharging

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = when {
                        !telemetry.isScooterLive -> "SCOOTER NOT CONNECTED"
                        isCharging -> "SCOOTER CHARGING"
                        else -> "UNPLUGGED"
                    },
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    letterSpacing = 1.6.sp,
                    color = when {
                        !telemetry.isScooterLive -> palette.warning
                        isCharging -> accent
                        else -> palette.ash
                    },
                )
                Text(
                    text = if (telemetry.isScooterLive) {
                        telemetry.chargeStatusLabel
                    } else {
                        "Device battery: ${telemetry.deviceBatteryPct.toInt()}% (${String.format("%.2f V", telemetry.deviceBatteryVoltageV)})"
                    },
                    fontFamily = ArchivoFamily,
                    fontSize = 13.sp,
                    color = palette.bone,
                )
            }
            Surface(
                color = if (isCharging && telemetry.isScooterLive) accent.copy(alpha = 0.18f) else palette.inkLift,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (isCharging && telemetry.isScooterLive) accent else palette.slate),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Bolt, contentDescription = null, tint = if (isCharging && telemetry.isScooterLive) accent else palette.ash, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = when {
                            !telemetry.isScooterLive -> "OFFLINE"
                            isCharging -> "CHARGING"
                            else -> "IDLE"
                        },
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = palette.bone,
                    )
                }
            }
        }

        BatteryRing(
            socPct = if (telemetry.isScooterLive) telemetry.socPct else 0f,
            accent = if (telemetry.isScooterLive) accent else palette.slate,
            palette = palette,
            subtitle = when {
                !telemetry.isScooterLive -> "NO SCOOTER"
                telemetry.minutesToFullCharge > 0 -> "${telemetry.minutesToFullCharge}m TO FULL"
                isCharging -> "CHARGING"
                else -> "READY"
            },
            isCharging = isCharging && telemetry.isScooterLive,
            ringSizeDp = 176,
            modifier = Modifier.padding(vertical = 6.dp),
        )

        Surface(
            color = palette.inkLift,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, palette.slate),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ChargeMetric("PACK SOC", if (telemetry.isScooterLive) "${telemetry.socPct.toInt()}%" else "--", if (telemetry.isScooterLive) accent else palette.ash, palette)
                ChargeMetric("PACK VOLT", if (telemetry.isScooterLive && telemetry.packVoltageV > 0f) String.format("%.1f V", telemetry.packVoltageV) else "--", palette.bone, palette)
                ChargeMetric(
                    "BATT TEMP",
                    if (telemetry.isScooterLive && telemetry.batteryEffTempC > 0f) formatTemp(telemetry.batteryEffTempC, prefs.useFahrenheit) else "--",
                    palette.bone,
                    palette,
                )
            }
        }

        Surface(
            color = palette.inkLift,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, palette.slate),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "TARGET CHARGE REMINDER",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        letterSpacing = 1.2.sp,
                        color = palette.ash,
                    )
                    Text(
                        text = "${prefs.chargeLimitPct}%",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = accent,
                    )
                }
                Slider(
                    value = prefs.chargeLimitPct.toFloat(),
                    onValueChange = { onChargeLimitChange((it / 5f).toInt() * 5) },
                    valueRange = 50f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent,
                        inactiveTrackColor = palette.slate,
                    ),
                    modifier = Modifier.testTag("charge_limit_slider"),
                )
            }
        }

        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.History, contentDescription = null, tint = palette.ash, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "SESSION HISTORY",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    letterSpacing = 1.2.sp,
                    color = palette.ash,
                )
            }
            if (telemetry.chargeHistory.isEmpty()) {
                Surface(
                    color = palette.inkLift,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.slate),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No charging sessions recorded yet. Real scooter charge history populates automatically when connected to an Ola S1 BMS bridge.",
                        fontFamily = ArchivoFamily,
                        fontSize = 13.sp,
                        color = palette.ash,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun ChargeMetric(label: String, value: String, valueColor: Color, palette: DashPalette) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontFamily = BarlowCondensedFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.0.sp, color = palette.ash)
        Spacer(Modifier.height(2.dp))
        Text(value, fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = valueColor)
    }
}
