package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightStudioColors = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = IndigoSoft,
    onPrimaryContainer = IndigoPrimaryDark,
    secondary = ZoneWorkColor,
    onSecondary = Color.White,
    tertiary = ZoneLobbyColor,
    onTertiary = Color.White,
    background = StudioBgDay,
    onBackground = InkDark,
    surface = Color.White,
    onSurface = InkDark,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = InkMuted,
    outline = HudBorderDay,
)

private val DarkStudioColors = darkColorScheme(
    primary = Color(0xFF818CF8),
    onPrimary = Color(0xFF0F172A),
    primaryContainer = Color(0xFF312E81),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF042F2E),
    tertiary = Color(0xFFF472B6),
    onTertiary = Color(0xFF500724),
    background = StudioBgNight,
    onBackground = InkLight,
    surface = Color(0xFF1E253D),
    onSurface = InkLight,
    surfaceVariant = Color(0xFF283252),
    onSurfaceVariant = InkLightMuted,
    outline = HudBorderNight,
)

private val MusengShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun MusengTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkStudioColors else LightStudioColors,
        typography = Typography,
        shapes = MusengShapes,
        content = content,
    )
}
