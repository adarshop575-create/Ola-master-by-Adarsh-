package com.example.data

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

enum class DashSkinStyle(val id: String, val label: String, val description: String) {
    CLASSIC("classic", "Classic", "240° OpenDash arc dial with precision ticks"),
    OLA_S1("ola_s1", "Ola S1", "Signature MoveOS glowing aura ring & bold speed"),
    TRACK("track", "Track Bolt", "Horizontal RPM/power bar & racing telemetry");

    companion object {
        fun byId(id: String): DashSkinStyle = entries.find { it.id == id } ?: CLASSIC
    }
}

@Immutable
data class CustomDashboardConfig(
    val name: String = "My Ola S1 Dash",
    val author: String = "Rider",
    val skinStyle: DashSkinStyle = DashSkinStyle.CLASSIC,
    val wallpaperPath: String? = null,
    val wallpaperDim: Float = 0.55f,
    val useCustomAccents: Boolean = false,
    val ecoColorHex: String = "#35D39E",
    val normalColorHex: String = "#78AEFF",
    val sportColorHex: String = "#FF7A1A",
    val hyperColorHex: String = "#D65CFF",
    val showPowerBar: Boolean = true,
    val showTripCard: Boolean = true,
    val showMediaBar: Boolean = true,
    val showThrottleCard: Boolean = true,
) {
    fun toJsonString(paletteId: String): String {
        val obj = JSONObject().apply {
            put("format", "opendash-custom-v1")
            put("name", name)
            put("author", author)
            put("skinStyle", skinStyle.id)
            put("paletteId", paletteId)
            put("wallpaperDim", wallpaperDim.toDouble())
            put("useCustomAccents", useCustomAccents)
            put(
                "accents",
                JSONObject().apply {
                    put("eco", ecoColorHex)
                    put("normal", normalColorHex)
                    put("sport", sportColorHex)
                    put("hyper", hyperColorHex)
                },
            )
            put(
                "widgets",
                JSONObject().apply {
                    put("showPowerBar", showPowerBar)
                    put("showTripCard", showTripCard)
                    put("showMediaBar", showMediaBar)
                    put("showThrottleCard", showThrottleCard)
                },
            )
        }
        return obj.toString(2)
    }

    companion object {
        fun fromJsonString(raw: String, existingWallpaperPath: String? = null): Result<Pair<CustomDashboardConfig, String?>> {
            return runCatching {
                val obj = JSONObject(raw)
                val accents = obj.optJSONObject("accents")
                val widgets = obj.optJSONObject("widgets")
                val paletteId = obj.optString("paletteId", "").ifBlank { null }
                val config = CustomDashboardConfig(
                    name = obj.optString("name", "Imported Dash").ifBlank { "Imported Dash" }.take(32),
                    author = obj.optString("author", "Community").ifBlank { "Community" }.take(24),
                    skinStyle = DashSkinStyle.byId(obj.optString("skinStyle", "classic")),
                    wallpaperPath = existingWallpaperPath,
                    wallpaperDim = obj.optDouble("wallpaperDim", 0.55).toFloat().coerceIn(0f, 0.9f),
                    useCustomAccents = obj.optBoolean("useCustomAccents", accents != null),
                    ecoColorHex = sanitizeHex(accents?.optString("eco"), "#35D39E"),
                    normalColorHex = sanitizeHex(accents?.optString("normal"), "#78AEFF"),
                    sportColorHex = sanitizeHex(accents?.optString("sport"), "#FF7A1A"),
                    hyperColorHex = sanitizeHex(accents?.optString("hyper"), "#D65CFF"),
                    showPowerBar = widgets?.optBoolean("showPowerBar", true) ?: true,
                    showTripCard = widgets?.optBoolean("showTripCard", true) ?: true,
                    showMediaBar = widgets?.optBoolean("showMediaBar", true) ?: true,
                    showThrottleCard = widgets?.optBoolean("showThrottleCard", true) ?: true,
                )
                config to paletteId
            }
        }

        private fun sanitizeHex(input: String?, fallback: String): String {
            if (input.isNullOrBlank()) return fallback
            val cleaned = input.trim().uppercase()
            return if (Regex("^#[0-9A-F]{6}$").matches(cleaned)) cleaned else fallback
        }
    }
}

@Immutable
data class SavedDashboardPreset(
    val id: String,
    val config: CustomDashboardConfig,
    val paletteId: String,
)

fun parseHexColorOrFallback(hex: String, fallback: Color): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(fallback)
}

fun encodePresetsJson(presets: List<SavedDashboardPreset>): String {
    val arr = JSONArray()
    presets.forEach { preset ->
        val obj = JSONObject(preset.config.toJsonString(preset.paletteId))
        obj.put("id", preset.id)
        arr.put(obj)
    }
    return arr.toString()
}

fun decodePresetsJson(raw: String): List<SavedDashboardPreset> {
    if (raw.isBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val parsed = CustomDashboardConfig.fromJsonString(obj.toString()).getOrNull() ?: continue
                add(
                    SavedDashboardPreset(
                        id = obj.optString("id", "preset_$i"),
                        config = parsed.first,
                        paletteId = parsed.second ?: "dark",
                    )
                )
            }
        }
    }.getOrDefault(emptyList())
}

const val OPENDASH_GITHUB_URL = "https://github.com/abhijithvijayan/opendash"
const val OPENDASH_GIT_CLONE_URL = "https://github.com/abhijithvijayan/opendash.git"

val SAMPLE_DASHBOARD_JSON = """
{
  "format": "opendash-custom-v1",
  "name": "Ola S1 Neon",
  "author": "OpenDash Rider",
  "skinStyle": "ola_s1",
  "paletteId": "neon_pulse",
  "wallpaperDim": 0.55,
  "useCustomAccents": true,
  "accents": {
    "eco": "#00FFA3",
    "normal": "#00F0FF",
    "sport": "#FF7A1A",
    "hyper": "#FF2E93"
  },
  "widgets": {
    "showPowerBar": true,
    "showTripCard": true,
    "showMediaBar": true,
    "showThrottleCard": true
  }
}
""".trimIndent()

val ACCENT_SWATCH_HEXES = listOf(
    "#35D39E", "#00FFA3", "#78AEFF", "#00F0FF",
    "#FF7A1A", "#FF5522", "#D65CFF", "#FF2E93",
    "#FFC53D", "#FF3B4E", "#4CE0D2", "#A855F7",
)
