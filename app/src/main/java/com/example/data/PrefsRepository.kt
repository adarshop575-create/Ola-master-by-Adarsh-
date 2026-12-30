package com.example.data

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

private val Context.dashDataStore by preferencesDataStore(name = "opendash_prefs")

class PrefsRepository(private val context: Context) {

    private object Keys {
        val PALETTE_ID = stringPreferencesKey("palette_id")
        val AUTO_DAY_NIGHT = booleanPreferencesKey("auto_day_night")
        val USE_MILES = booleanPreferencesKey("use_miles")
        val USE_FAHRENHEIT = booleanPreferencesKey("use_fahrenheit")
        val REGEN_LEVEL = stringPreferencesKey("regen_level")
        val CHARGE_LIMIT = intPreferencesKey("charge_limit_pct")
        val PASSCODE = stringPreferencesKey("passcode")
        val DIY_TOP_SPEED = intPreferencesKey("diy_top_speed")
        val DIY_POWER_PCT = intPreferencesKey("diy_power_pct")
        val DIY_THROTTLE = intPreferencesKey("diy_throttle")
        val DIY_REGEN = intPreferencesKey("diy_regen")
        val CUSTOM_DASH_JSON = stringPreferencesKey("custom_dash_json")
        val CUSTOM_WALLPAPER_PATH = stringPreferencesKey("custom_wallpaper_path")
        val SAVED_PRESETS_JSON = stringPreferencesKey("saved_presets_json")
        val LITE_MODE = booleanPreferencesKey("lite_mode")
        val READ_ONLY_SAFETY = booleanPreferencesKey("read_only_safety")
        val SAVED_SCOOTER_ADDRESS = stringPreferencesKey("saved_scooter_address")
        val AUTO_CLEAN_BROWSER = booleanPreferencesKey("auto_clean_browser")
    }

    val preferences: Flow<DashPreferences> = context.dashDataStore.data.map { prefs ->
        val regenName = prefs[Keys.REGEN_LEVEL] ?: RegenLevel.DEFAULT.name
        val regen = RegenLevel.entries.find { it.name == regenName } ?: RegenLevel.DEFAULT
        val wallpaperPath = prefs[Keys.CUSTOM_WALLPAPER_PATH]?.takeIf { it.isNotBlank() }
        val customDashRaw = prefs[Keys.CUSTOM_DASH_JSON] ?: ""
        val customDash = if (customDashRaw.isNotBlank()) {
            CustomDashboardConfig.fromJsonString(customDashRaw, wallpaperPath).getOrNull()?.first
                ?: CustomDashboardConfig(wallpaperPath = wallpaperPath)
        } else {
            CustomDashboardConfig(wallpaperPath = wallpaperPath)
        }
        val savedPresets = decodePresetsJson(prefs[Keys.SAVED_PRESETS_JSON] ?: "")

        DashPreferences(
            paletteId = prefs[Keys.PALETTE_ID] ?: "dark",
            autoDayNight = prefs[Keys.AUTO_DAY_NIGHT] ?: false,
            useMiles = prefs[Keys.USE_MILES] ?: false,
            useFahrenheit = prefs[Keys.USE_FAHRENHEIT] ?: false,
            regenLevel = regen,
            chargeLimitPct = prefs[Keys.CHARGE_LIMIT] ?: 100,
            passcode = prefs[Keys.PASSCODE] ?: "1234",
            customRide = CustomRideConfig(
                topSpeedKmh = prefs[Keys.DIY_TOP_SPEED] ?: 95,
                powerPercent = prefs[Keys.DIY_POWER_PCT] ?: 80,
                throttleResponse = prefs[Keys.DIY_THROTTLE] ?: 65,
                regenPercent = prefs[Keys.DIY_REGEN] ?: 70,
            ),
            customDashboard = customDash,
            savedPresets = savedPresets,
            liteMode = prefs[Keys.LITE_MODE] ?: true,
            readOnlySafety = prefs[Keys.READ_ONLY_SAFETY] ?: true,
            savedScooterAddress = prefs[Keys.SAVED_SCOOTER_ADDRESS] ?: "",
            autoCleanBrowser = prefs[Keys.AUTO_CLEAN_BROWSER] ?: true,
        )
    }

    suspend fun setPalette(paletteId: String) {
        context.dashDataStore.edit { it[Keys.PALETTE_ID] = paletteId }
    }

    suspend fun setAutoDayNight(enabled: Boolean) {
        context.dashDataStore.edit { it[Keys.AUTO_DAY_NIGHT] = enabled }
    }

    suspend fun setUseMiles(enabled: Boolean) {
        context.dashDataStore.edit { it[Keys.USE_MILES] = enabled }
    }

    suspend fun setUseFahrenheit(enabled: Boolean) {
        context.dashDataStore.edit { it[Keys.USE_FAHRENHEIT] = enabled }
    }

    suspend fun setRegenLevel(level: RegenLevel) {
        context.dashDataStore.edit { it[Keys.REGEN_LEVEL] = level.name }
    }

    suspend fun setChargeLimit(limitPct: Int) {
        context.dashDataStore.edit { it[Keys.CHARGE_LIMIT] = limitPct.coerceIn(50, 100) }
    }

    suspend fun setLiteMode(enabled: Boolean) {
        context.dashDataStore.edit { it[Keys.LITE_MODE] = enabled }
    }

    suspend fun setReadOnlySafety(enabled: Boolean) {
        context.dashDataStore.edit { it[Keys.READ_ONLY_SAFETY] = enabled }
    }

    suspend fun setSavedScooterAddress(address: String) {
        context.dashDataStore.edit { it[Keys.SAVED_SCOOTER_ADDRESS] = address.trim() }
    }

    suspend fun setAutoCleanBrowser(enabled: Boolean) {
        context.dashDataStore.edit { it[Keys.AUTO_CLEAN_BROWSER] = enabled }
    }

    suspend fun setPasscode(code: String) {
        context.dashDataStore.edit { it[Keys.PASSCODE] = code }
    }

    suspend fun setCustomRide(config: CustomRideConfig) {
        context.dashDataStore.edit {
            it[Keys.DIY_TOP_SPEED] = config.topSpeedKmh
            it[Keys.DIY_POWER_PCT] = config.powerPercent
            it[Keys.DIY_THROTTLE] = config.throttleResponse
            it[Keys.DIY_REGEN] = config.regenPercent
        }
    }

    suspend fun saveCustomDashboard(config: CustomDashboardConfig, paletteId: String) {
        context.dashDataStore.edit {
            it[Keys.CUSTOM_DASH_JSON] = config.toJsonString(paletteId)
            it[Keys.CUSTOM_WALLPAPER_PATH] = config.wallpaperPath ?: ""
        }
    }

    suspend fun savePresets(presets: List<SavedDashboardPreset>) {
        context.dashDataStore.edit {
            it[Keys.SAVED_PRESETS_JSON] = encodePresetsJson(presets)
        }
    }

    /**
     * Copies a user-picked wallpaper from the zero-permission Android Photo Picker
     * into app-internal storage so it persists across restarts.
     */
    suspend fun copyWallpaperToInternal(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val destFile = File(context.filesDir, "custom_wallpaper_${System.currentTimeMillis()}.jpg")
            // Clean older wallpapers
            context.filesDir.listFiles { f -> f.name.startsWith("custom_wallpaper_") }?.forEach { it.delete() }
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
            } ?: return@runCatching null
            destFile.absolutePath
        }.getOrNull()
    }

    suspend fun clearWallpaperFile() = withContext(Dispatchers.IO) {
        context.filesDir.listFiles { f -> f.name.startsWith("custom_wallpaper_") }?.forEach { it.delete() }
    }
}
