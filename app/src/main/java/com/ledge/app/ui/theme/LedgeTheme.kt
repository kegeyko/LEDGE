package com.ledge.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object LedgeColors {
    val Background = Color(0xFF0A0B10)
    val Surface = Color(0xFF141622)
    val SurfaceElevated = Color(0xFF1D2032)
    val Border = Color(0xFF282C42)
    val TextPrimary = Color(0xFFF4F6FB)
    val TextSecondary = Color(0xFF949CB8)
    val Success = Color(0xFF22C55E)
    val Warning = Color(0xFFF59E0B)
    val Danger = Color(0xFFEF4444)
    val DefaultAccent = Color(0xFF00E5FF)
}

@Composable
fun LedgeTheme(
    accentColor: Color = LedgeColors.DefaultAccent,
    content: @Composable () -> Unit
) {
    val colorScheme = darkColorScheme(
        primary = accentColor,
        onPrimary = Color(0xFF05070D),
        secondary = Color(0xFF8B5CF6),
        onSecondary = Color.White,
        background = LedgeColors.Background,
        onBackground = LedgeColors.TextPrimary,
        surface = LedgeColors.Surface,
        onSurface = LedgeColors.TextPrimary,
        surfaceVariant = LedgeColors.SurfaceElevated,
        onSurfaceVariant = LedgeColors.TextSecondary,
        outline = LedgeColors.Border
    )

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
