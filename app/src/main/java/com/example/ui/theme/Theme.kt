package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val LocalDashPalette = staticCompositionLocalOf { DashPalette.Dark }
val LocalLiveAccent = staticCompositionLocalOf { DashPalette.Dark.eco }

private val OpenDashShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun OpenDashTheme(
    palette: DashPalette = DashPalette.Dark,
    liveAccent: Color = palette.eco,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (palette.isLight) {
        lightColorScheme(
            primary = liveAccent,
            onPrimary = Color.White,
            secondary = palette.normal,
            onSecondary = Color.White,
            tertiary = palette.charging,
            background = palette.ink,
            onBackground = palette.bone,
            surface = palette.inkLift,
            onSurface = palette.bone,
            surfaceVariant = palette.slate,
            onSurfaceVariant = palette.ash,
            outline = palette.slate,
            error = palette.critical,
            onError = Color.White,
        )
    } else {
        darkColorScheme(
            primary = liveAccent,
            onPrimary = palette.ink,
            secondary = palette.normal,
            onSecondary = palette.ink,
            tertiary = palette.charging,
            background = palette.ink,
            onBackground = palette.bone,
            surface = palette.inkLift,
            onSurface = palette.bone,
            surfaceVariant = palette.slate,
            onSurfaceVariant = palette.ash,
            outline = palette.slate,
            error = palette.critical,
            onError = Color.White,
        )
    }

    CompositionLocalProvider(
        LocalDashPalette provides palette,
        LocalLiveAccent provides liveAccent,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = OpenDashTypography,
            shapes = OpenDashShapes,
            content = content,
        )
    }
}
