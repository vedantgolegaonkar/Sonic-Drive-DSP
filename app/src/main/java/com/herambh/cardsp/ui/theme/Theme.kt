package com.herambh.cardsp.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object AutomotiveColors {
    val Background = Color(0xFF0B0E14)
    val Surface = Color(0xFF141A24)
    val SurfaceVariant = Color(0xFF1C2432)
    val PrimaryCyan = Color(0xFF00E5FF)
    val ActiveGreen = Color(0xFF00E676)
    val WarningAmber = Color(0xFFFF9100)
    val AlertRed = Color(0xFFFF5252)
    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val BorderSubtle = Color(0xFF283345)
}

private val DarkAutomotiveScheme = darkColorScheme(
    primary = AutomotiveColors.PrimaryCyan,
    onPrimary = Color(0xFF001F24),
    secondary = AutomotiveColors.ActiveGreen,
    tertiary = AutomotiveColors.WarningAmber,
    error = AutomotiveColors.AlertRed,
    background = AutomotiveColors.Background,
    onBackground = AutomotiveColors.TextPrimary,
    surface = AutomotiveColors.Surface,
    onSurface = AutomotiveColors.TextPrimary,
    surfaceVariant = AutomotiveColors.SurfaceVariant,
    onSurfaceVariant = AutomotiveColors.TextSecondary,
    outline = AutomotiveColors.BorderSubtle
)

@Composable
fun CarDspTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkAutomotiveScheme,
        content = content
    )
}
