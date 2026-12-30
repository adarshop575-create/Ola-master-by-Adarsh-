package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ACCENT_SWATCH_HEXES
import com.example.data.CustomDashboardConfig
import com.example.data.DashPreferences
import com.example.data.DashSkinStyle
import com.example.data.OPENDASH_GITHUB_URL
import com.example.data.OPENDASH_GIT_CLONE_URL
import com.example.data.SAMPLE_DASHBOARD_JSON
import com.example.data.SavedDashboardPreset
import com.example.data.parseHexColorOrFallback
import com.example.ui.components.WallpaperBackdrop
import com.example.ui.theme.ArchivoFamily
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.DashPalette

@Composable
fun DashboardStudioScreen(
    prefs: DashPreferences,
    palette: DashPalette,
    accent: Color,
    onUpdateCustom: (CustomDashboardConfig) -> Unit,
    onUploadWallpaper: (Uri) -> Unit,
    onRemoveWallpaper: () -> Unit,
    onSavePreset: () -> Unit,
    onApplyPreset: (SavedDashboardPreset) -> Unit,
    onDeletePreset: (String) -> Unit,
    onImportJson: (String) -> Unit,
    onImportJsonUri: (Uri) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val custom = prefs.customDashboard
    var showPasteDialog by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker for custom dashboard wallpaper
    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onUploadWallpaper(uri)
    }

    // SAF Document Picker for uploading custom dashboard .json files
    val jsonFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onImportJsonUri(uri)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "CUSTOMIZE & UPLOAD STUDIO",
            fontFamily = BarlowCondensedFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            letterSpacing = 1.6.sp,
            color = palette.ash,
        )

        // Live Mini Preview Card
        Surface(
            color = palette.ink,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(142.dp),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (!custom.wallpaperPath.isNullOrBlank()) {
                    WallpaperBackdrop(
                        wallpaperPath = custom.wallpaperPath,
                        dimAlpha = custom.wallpaperDim,
                        palette = palette,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = custom.skinStyle.label.uppercase() + " PREVIEW",
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.4.sp,
                            color = accent,
                        )
                        Text(
                            text = custom.name,
                            fontFamily = ArchivoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = palette.bone,
                        )
                        Text(
                            text = "by ${custom.author}",
                            fontFamily = ArchivoFamily,
                            fontSize = 12.sp,
                            color = palette.ash,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(top = 4.dp)) {
                            listOf(palette.eco, palette.normal, palette.sport, palette.hyper).forEach { c ->
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(c),
                                )
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "64",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 48.sp,
                            lineHeight = 48.sp,
                            color = palette.bone,
                        )
                        Text(
                            text = if (prefs.useMiles) "MPH · 78%" else "KM/H · 78%",
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = accent,
                        )
                    }
                }
            }
        }

        // Skin Style Selector (Classic / Ola S1 MoveOS / Track Bolt)
        StudioCard(title = "OLA S1 DASHBOARD STYLE", palette = palette) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DashSkinStyle.entries.forEach { skin ->
                    val selected = custom.skinStyle == skin
                    Surface(
                        color = if (selected) accent.copy(alpha = 0.16f) else palette.ink,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (selected) accent else palette.slate),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_skin_${skin.id}")
                            .clickable { onUpdateCustom(custom.copy(skinStyle = skin)) },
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
                                    text = skin.label,
                                    fontFamily = ArchivoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = if (selected) accent else palette.bone,
                                )
                                Text(
                                    text = skin.description,
                                    fontFamily = ArchivoFamily,
                                    fontSize = 12.sp,
                                    color = palette.ash,
                                )
                            }
                            if (selected) {
                                Icon(Icons.Default.Check, contentDescription = "Selected", tint = accent)
                            }
                        }
                    }
                }
            }
        }

        // Name, Author & Wallpaper Upload
        StudioCard(title = "IDENTITY & WALLPAPER UPLOAD", palette = palette) {
            OutlinedTextField(
                value = custom.name,
                onValueChange = { onUpdateCustom(custom.copy(name = it.take(32))) },
                label = { Text("Dashboard Name", color = palette.ash) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = palette.slate,
                    focusedTextColor = palette.bone,
                    unfocusedTextColor = palette.bone,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_name_input"),
            )
            OutlinedTextField(
                value = custom.author,
                onValueChange = { onUpdateCustom(custom.copy(author = it.take(24))) },
                label = { Text("Creator Name", color = palette.ash) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = palette.slate,
                    focusedTextColor = palette.bone,
                    unfocusedTextColor = palette.bone,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_author_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        wallpaperPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = if (palette.isLight) Color.White else palette.ink),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("upload_wallpaper_button"),
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Upload Wallpaper", fontFamily = ArchivoFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                if (!custom.wallpaperPath.isNullOrBlank()) {
                    IconButton(
                        onClick = onRemoveWallpaper,
                        modifier = Modifier.testTag("remove_wallpaper_button"),
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Remove wallpaper", tint = palette.critical)
                    }
                }
            }

            if (!custom.wallpaperPath.isNullOrBlank()) {
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Wallpaper Dimming", fontFamily = ArchivoFamily, fontSize = 12.sp, color = palette.ash)
                        Text("${(custom.wallpaperDim * 100).toInt()}%", fontFamily = ChakraPetchFamily, fontSize = 12.sp, color = accent)
                    }
                    Slider(
                        value = custom.wallpaperDim,
                        onValueChange = { onUpdateCustom(custom.copy(wallpaperDim = it)) },
                        valueRange = 0.1f..0.88f,
                        colors = SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = palette.slate,
                        ),
                    )
                }
            }
        }

        // Custom Mode Accent Colors
        StudioCard(title = "CUSTOM RIDE MODE COLORS", palette = palette) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Enable Custom Mode Accents", fontFamily = ArchivoFamily, fontSize = 14.sp, color = palette.bone)
                Switch(
                    checked = custom.useCustomAccents,
                    onCheckedChange = { onUpdateCustom(custom.copy(useCustomAccents = it)) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.ink,
                        checkedTrackColor = accent,
                        uncheckedThumbColor = palette.ash,
                        uncheckedTrackColor = palette.slate,
                    ),
                    modifier = Modifier.testTag("toggle_custom_accents"),
                )
            }
            if (custom.useCustomAccents) {
                ColorSwatchRow("ECO", custom.ecoColorHex, palette) {
                    onUpdateCustom(custom.copy(ecoColorHex = it))
                }
                ColorSwatchRow("NORMAL", custom.normalColorHex, palette) {
                    onUpdateCustom(custom.copy(normalColorHex = it))
                }
                ColorSwatchRow("SPORT", custom.sportColorHex, palette) {
                    onUpdateCustom(custom.copy(sportColorHex = it))
                }
                ColorSwatchRow("HYPER", custom.hyperColorHex, palette) {
                    onUpdateCustom(custom.copy(hyperColorHex = it))
                }
            }
        }

        // Widget Toggles
        StudioCard(title = "DASHBOARD WIDGETS", palette = palette) {
            WidgetToggleRow("Power / Regen Bar", custom.showPowerBar, palette, accent) {
                onUpdateCustom(custom.copy(showPowerBar = it))
            }
            WidgetToggleRow("Trip & Motor Temp Card", custom.showTripCard, palette, accent) {
                onUpdateCustom(custom.copy(showTripCard = it))
            }
            WidgetToggleRow("Media / YT Quick Bar", custom.showMediaBar, palette, accent) {
                onUpdateCustom(custom.copy(showMediaBar = it))
            }
            WidgetToggleRow("Live GPS Card", custom.showThrottleCard, palette, accent) {
                onUpdateCustom(custom.copy(showThrottleCard = it))
            }
        }

        // Upload / Import / Export / Save Presets
        StudioCard(title = "UPLOAD, EXPORT & SHARE DASHBOARD", palette = palette) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { jsonFilePicker.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = if (palette.isLight) Color.White else palette.ink),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("import_json_file_button"),
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Upload JSON", fontFamily = ArchivoFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = { showPasteDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, accent),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("paste_json_button"),
                ) {
                    Icon(Icons.Default.Code, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Paste JSON", color = accent, fontFamily = ArchivoFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onSavePreset,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.slate),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_preset_button"),
                ) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = null, tint = palette.bone, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Preset", color = palette.bone, fontFamily = ArchivoFamily, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        val json = custom.toJsonString(prefs.paletteId)
                        shareText(context, "OpenDash Custom Theme: ${custom.name}", json)
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.slate),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("share_json_button"),
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = palette.bone, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export JSON", color = palette.bone, fontFamily = ArchivoFamily, fontSize = 12.sp)
                }
            }

            if (prefs.savedPresets.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "MY SAVED DASHBOARDS (${prefs.savedPresets.size})",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.1.sp,
                    color = palette.ash,
                )
                prefs.savedPresets.forEach { preset ->
                    Surface(
                        color = palette.ink,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.slate),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onApplyPreset(preset) },
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(preset.config.name, fontFamily = ArchivoFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = palette.bone)
                                Text("${preset.config.skinStyle.label} · ${preset.config.author}", fontFamily = ArchivoFamily, fontSize = 11.sp, color = palette.ash)
                            }
                            IconButton(onClick = { onDeletePreset(preset.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete preset", tint = palette.critical, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // GitHub Source Repo + Full Language/Size/Cost Details
        StudioCard(title = "OPENDASH SOURCE, LANGUAGE & DETAILS", palette = palette) {
            InfoDetailRow("Original Repo", "abhijithvijayan/opendash", accent, palette)
            InfoDetailRow("Original Language", "Flutter (Dart) + Android Java/Kotlin (AIDL)", palette.bone, palette)
            InfoDetailRow("This App Stack", "Kotlin + Jetpack Compose + Material 3 + DataStore", palette.bone, palette)
            InfoDetailRow("Cost / License", "₹0 (100% Free & Open-Source, GPLv3)", palette.eco, palette)
            InfoDetailRow("App Size / Platform", "~12–18 MB APK · Offline / Local Storage", palette.bone, palette)
            InfoDetailRow("Target Display", "Ola S1 (7\" 800×480 Android Head Unit) + Phone", palette.bone, palette)

            Surface(
                color = palette.ink,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, palette.slate),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = OPENDASH_GIT_CLONE_URL,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = accent,
                    modifier = Modifier.padding(10.dp),
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { openUrl(context, OPENDASH_GITHUB_URL) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.slate, contentColor = palette.bone),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("open_github_button"),
                ) {
                    Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open GitHub", fontFamily = ArchivoFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        copyText(context, "OpenDash Git URL", OPENDASH_GIT_CLONE_URL)
                        onToast("Git URL copied!")
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.slate),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("copy_github_button"),
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, tint = palette.bone, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Clone URL", color = palette.bone, fontFamily = ArchivoFamily, fontSize = 12.sp)
                }
            }
        }

        // Detailed Instructions: How to Make & Upload Your Own Dashboard
        StudioCard(title = "HOW TO MAKE & UPLOAD A DASHBOARD (GUIDE)", palette = palette) {
            GuideStep("1", "Pick Your Base Style & Colors", "Choose Classic (arc), Ola S1 (MoveOS aura), or Track Bolt above. Enable Custom Mode Accents to set colors for Eco, Normal, Sport, and Hyper.", palette, accent)
            GuideStep("2", "Upload a Background Wallpaper", "Tap 'Upload Wallpaper' to select any photo or carbon/neon image from your phone gallery (zero storage permissions needed). Adjust Dimming so speed stays crisp.", palette, accent)
            GuideStep("3", "Customize Widgets", "Turn off or on the Power Bar, Trip Card, Media Bar, or Demo Throttle to design a clean Ola S1 cockpit.", palette, accent)
            GuideStep("4", "Export or Build Your Own JSON", "Tap 'Export JSON' to save/share your config, or edit the JSON format below in any text editor and re-upload it using 'Upload JSON' or 'Paste JSON'.", palette, accent)
            GuideStep("5", "Install OpenDash on Ola S1 Scooter", "Clone the GitHub repo (Flutter SDK 3.x required) or use the OpenDash Companion app over local Wi-Fi/hotspot to flash themes directly to the scooter display.", palette, accent)

            Surface(
                color = palette.ink,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, palette.slate),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = SAMPLE_DASHBOARD_JSON,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    color = palette.bone,
                    modifier = Modifier
                        .padding(10.dp)
                        .horizontalScroll(rememberScrollState()),
                )
            }

            OutlinedButton(
                onClick = {
                    copyText(context, "OpenDash Sample JSON", SAMPLE_DASHBOARD_JSON)
                    onToast("Sample JSON copied! Edit & paste to upload.")
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("copy_sample_json_button"),
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copy Sample Dashboard JSON", color = accent, fontFamily = ArchivoFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(20.dp))
    }

    if (showPasteDialog) {
        var jsonText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            containerColor = palette.inkLift,
            title = {
                Text("Paste Dashboard JSON", color = palette.bone, fontFamily = ArchivoFamily, fontWeight = FontWeight.Bold)
            },
            text = {
                OutlinedTextField(
                    value = jsonText,
                    onValueChange = { jsonText = it },
                    placeholder = { Text(SAMPLE_DASHBOARD_JSON.take(65) + "...", color = palette.ash, fontSize = 11.sp) },
                    minLines = 6,
                    maxLines = 10,
                    textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = palette.bone),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = jsonText.isNotBlank(),
                    onClick = {
                        onImportJson(jsonText)
                        showPasteDialog = false
                    },
                ) { Text("Upload & Apply", color = accent) }
            },
            dismissButton = {
                TextButton(onClick = { showPasteDialog = false }) { Text("Cancel", color = palette.ash) }
            },
        )
    }
}

@Composable
private fun StudioCard(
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
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Info, contentDescription = null, tint = palette.ash, modifier = Modifier.size(14.dp))
                Text(
                    text = title,
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 1.2.sp,
                    color = palette.ash,
                )
            }
            content()
        }
    }
}

@Composable
private fun ColorSwatchRow(
    modeLabel: String,
    selectedHex: String,
    palette: DashPalette,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(modeLabel, fontFamily = BarlowCondensedFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = palette.bone)
            Text(selectedHex, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = palette.ash)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ACCENT_SWATCH_HEXES.forEach { hex ->
                val color = parseHexColorOrFallback(hex, palette.eco)
                val selected = hex.equals(selectedHex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) palette.bone else Color.Transparent,
                            shape = CircleShape,
                        )
                        .clickable { onSelect(hex) },
                )
            }
        }
    }
}

@Composable
private fun WidgetToggleRow(
    label: String,
    checked: Boolean,
    palette: DashPalette,
    accent: Color,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, fontFamily = ArchivoFamily, fontSize = 14.sp, color = palette.bone)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.ink,
                checkedTrackColor = accent,
                uncheckedThumbColor = palette.ash,
                uncheckedTrackColor = palette.slate,
            ),
        )
    }
}

@Composable
private fun InfoDetailRow(label: String, value: String, valueColor: Color, palette: DashPalette) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            fontFamily = BarlowCondensedFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 0.8.sp,
            color = palette.ash,
        )
        Text(
            text = value,
            fontFamily = ArchivoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            color = valueColor,
        )
    }
}

@Composable
private fun GuideStep(
    num: String,
    title: String,
    body: String,
    palette: DashPalette,
    accent: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = num,
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = accent,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontFamily = ArchivoFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = palette.bone)
            Text(body, fontFamily = ArchivoFamily, fontSize = 12.sp, color = palette.ash, lineHeight = 16.sp)
        }
    }
}

private fun copyText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun shareText(context: Context, subject: String, body: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    context.startActivity(Intent.createChooser(intent, "Export OpenDash Theme"))
}

private fun openUrl(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    }
}
