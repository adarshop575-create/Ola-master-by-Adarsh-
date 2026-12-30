package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.data.DriveMode

/**
 * Complete color palette matching OpenDash's built-in themes (`lib/theme/dash_theme.dart`).
 * Every palette enforces high contrast for cockpit readability in both dark and bright sunlight.
 */
@Immutable
data class DashPalette(
    val id: String,
    val name: String,
    val ink: Color,
    val inkLift: Color,
    val bone: Color,
    val ash: Color,
    val slate: Color,
    val eco: Color,
    val normal: Color,
    val sport: Color,
    val hyper: Color,
    val charging: Color,
    val parked: Color,
    val critical: Color,
    val warning: Color,
    val diy: Color,
) {
    val isLight: Boolean get() = ink.luminance() > 0.5f
    val glowScale: Float get() = if (isLight) 0.42f else 1.0f

    fun accentFor(mode: DriveMode): Color = when (mode) {
        DriveMode.ECO -> eco
        DriveMode.NORMAL -> normal
        DriveMode.SPORT -> sport
        DriveMode.HYPER -> hyper
        DriveMode.DIY -> diy
    }

    companion object {
        private val DiyNight = Color(0xFFE0457B)
        private val DiyDay = Color(0xFFB0245A)

        val Dark = DashPalette(
            id = "dark",
            name = "Dark",
            ink = Color(0xFF05070A),
            inkLift = Color(0xFF0B0E13),
            bone = Color(0xFFECEEF1),
            ash = Color(0xFF8A919C),
            slate = Color(0xFF232932),
            eco = Color(0xFF35D39E),
            normal = Color(0xFF78AEFF),
            sport = Color(0xFFFF7A1A),
            hyper = Color(0xFFD65CFF),
            charging = Color(0xFF4CE0D2),
            parked = Color(0xFF6E7886),
            critical = Color(0xFFFF3B4E),
            warning = Color(0xFFFFC53D),
            diy = Color(0xFFF0559A),
        )

        val Midnight = DashPalette(
            id = "midnight",
            name = "Midnight",
            ink = Color(0xFF0A0A14),
            inkLift = Color(0xFF10101E),
            bone = Color(0xFFD8DCE6),
            ash = Color(0xFF787E98),
            slate = Color(0xFF1E1E32),
            eco = Color(0xFF2EC48A),
            normal = Color(0xFF6B9EFF),
            sport = Color(0xFFFF6B2C),
            hyper = Color(0xFFC44DFF),
            charging = Color(0xFF40D6C8),
            parked = Color(0xFF5C6278),
            critical = Color(0xFFFF3040),
            warning = Color(0xFFFFB830),
            diy = DiyNight,
        )

        val Ember = DashPalette(
            id = "ember",
            name = "Ember",
            ink = Color(0xFF0C0806),
            inkLift = Color(0xFF141008),
            bone = Color(0xFFF0E8DC),
            ash = Color(0xFF9A8E7E),
            slate = Color(0xFF2A2218),
            eco = Color(0xFF4EC87A),
            normal = Color(0xFFE8A040),
            sport = Color(0xFFFF5522),
            hyper = Color(0xFFE04CC8),
            charging = Color(0xFF60C8A0),
            parked = Color(0xFF7A6E5E),
            critical = Color(0xFFFF2828),
            warning = Color(0xFFFFF04A),
            diy = DiyNight,
        )

        val CarbonGt = DashPalette(
            id = "carbon_gt",
            name = "Carbon GT",
            ink = Color(0xFF090A0D),
            inkLift = Color(0xFF14171E),
            bone = Color(0xFFF5F7FA),
            ash = Color(0xFF8C95A6),
            slate = Color(0xFF292F3B),
            eco = Color(0xFF2ED573),
            normal = Color(0xFFFFB020),
            sport = Color(0xFFFF6A00),
            hyper = Color(0xFFFF2D55),
            charging = Color(0xFF38BDF8),
            parked = Color(0xFF6C7485),
            critical = Color(0xFFFF3B30),
            warning = Color(0xFFFFCC00),
            diy = Color(0xFFF0559A),
        )

        val NeonPulse = DashPalette(
            id = "neon_pulse",
            name = "Neon Pulse",
            ink = Color(0xFF060814),
            inkLift = Color(0xFF0F142B),
            bone = Color(0xFFEEF6FF),
            ash = Color(0xFF7C8FB8),
            slate = Color(0xFF23305E),
            eco = Color(0xFF00FFA3),
            normal = Color(0xFF00F0FF),
            sport = Color(0xFF9B6BFF),
            hyper = Color(0xFFFF2E93),
            charging = Color(0xFF38F9D7),
            parked = Color(0xFF5D6B94),
            critical = Color(0xFFFF3366),
            warning = Color(0xFFFFD166),
            diy = Color(0xFFF080F0),
        )

        val EmeraldStealth = DashPalette(
            id = "emerald_stealth",
            name = "Emerald Stealth",
            ink = Color(0xFF050B08),
            inkLift = Color(0xFF0D1A14),
            bone = Color(0xFFECFDF5),
            ash = Color(0xFF7EA695),
            slate = Color(0xFF1F3B2E),
            eco = Color(0xFF22E58B),
            normal = Color(0xFF38BDF8),
            sport = Color(0xFFF59E0B),
            hyper = Color(0xFFA855F7),
            charging = Color(0xFF6EF3B5),
            parked = Color(0xFF5A7A6B),
            critical = Color(0xFFFF4D4F),
            warning = Color(0xFFFBBF24),
            diy = DiyNight,
        )

        val CrimsonTrack = DashPalette(
            id = "crimson_track",
            name = "Crimson Track",
            ink = Color(0xFF0D0709),
            inkLift = Color(0xFF1A0F13),
            bone = Color(0xFFFFF1F2),
            ash = Color(0xFFA8858B),
            slate = Color(0xFF3A2228),
            eco = Color(0xFF4ADE80),
            normal = Color(0xFFFF47C2),
            sport = Color(0xFFFF5536),
            hyper = Color(0xFFFF9500),
            charging = Color(0xFF38BDF8),
            parked = Color(0xFF7D5F66),
            critical = Color(0xFFFF1744),
            warning = Color(0xFFFFA726),
            diy = Color(0xFFF0559A),
        )

        val Light = DashPalette(
            id = "light",
            name = "Light",
            ink = Color(0xFFF2F4F7),
            inkLift = Color(0xFFFFFFFF),
            bone = Color(0xFF1A1D23),
            ash = Color(0xFF686E7C),
            slate = Color(0xFFE5E7EB),
            eco = Color(0xFF1E9D6F),
            normal = Color(0xFF4A8AE6),
            sport = Color(0xFFE5651A),
            hyper = Color(0xFFB84CE0),
            charging = Color(0xFF2C9A91),
            parked = Color(0xFF838B9A),
            critical = Color(0xFFD52222),
            warning = Color(0xFFA55A05),
            diy = DiyDay,
        )

        val GlacierLight = DashPalette(
            id = "glacier_light",
            name = "Glacier Light",
            ink = Color(0xFFEAF1F8),
            inkLift = Color(0xFFFFFFFF),
            bone = Color(0xFF0B1220),
            ash = Color(0xFF4B5C74),
            slate = Color(0xFFCBD7E6),
            eco = Color(0xFF059669),
            normal = Color(0xFF0066FF),
            sport = Color(0xFFEA580C),
            hyper = Color(0xFF9333EA),
            charging = Color(0xFF0891B2),
            parked = Color(0xFF798BA2),
            critical = Color(0xFFC81E1E),
            warning = Color(0xFFAF5109),
            diy = DiyDay,
        )

        val BuiltIn: List<DashPalette> = listOf(
            Dark,
            Midnight,
            Ember,
            CarbonGt,
            NeonPulse,
            EmeraldStealth,
            CrimsonTrack,
            Light,
            GlacierLight,
        )

        fun byId(id: String): DashPalette = BuiltIn.find { it.id == id } ?: Dark
    }
}

/**
 * ISO 2575 lamp tell-tale colors (fixed across all themes/palettes for safety).
 */
object SignalColors {
    private val GreenNight = Color(0xFF2EDB5B)
    private val GreenDay = Color(0xFF0E7530)
    private val BlueNight = Color(0xFF4A93FF)
    private val BlueDay = Color(0xFF1452C2)

    fun turn(isLight: Boolean): Color = if (isLight) GreenDay else GreenNight
    fun lowBeam(isLight: Boolean): Color = if (isLight) GreenDay else GreenNight
    fun highBeam(isLight: Boolean): Color = if (isLight) BlueDay else BlueNight
}
