package com.auravu.meter.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AuraDarkScheme = darkColorScheme(
    primary = Color(0xFF4CC9FF),
    onPrimary = Color(0xFF041422),
    secondary = Color(0xFFFFB74D),
    onSecondary = Color(0xFF1F1400),
    background = Color(0xFF090C11),
    onBackground = Color(0xFFEAF2FA),
    surface = Color(0xFF121720),
    onSurface = Color(0xFFEAF2FA),
    surfaceVariant = Color(0xFF1B2330),
    onSurfaceVariant = Color(0xFFAAB8C8),
    outline = Color(0xFF2D3A4D),
    error = Color(0xFFFF3B4E)
)

@Composable
fun AuraVuTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AuraDarkScheme,
        content = content
    )
}
