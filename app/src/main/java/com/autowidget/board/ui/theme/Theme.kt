package com.autowidget.board.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgObsidian = Color(0xFF070B13)
val SurfaceCard = Color(0xFF111827)
val SurfaceElevated = Color(0xFF1A2334)
val BorderSubtle = Color(0xFF26334B)
val AccentBlue = Color(0xFF4C9EFF)
val AccentGreen = Color(0xFF10B981)
val AccentPurple = Color(0xFF8B5CF6)
val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFF94A3B8)

private val AutoDarkScheme = darkColorScheme(
    primary = AccentBlue,
    secondary = AccentGreen,
    tertiary = AccentPurple,
    background = BgObsidian,
    surface = SurfaceCard,
    surfaceVariant = SurfaceElevated,
    onPrimary = Color(0xFF06111F),
    onSecondary = Color(0xFF052016),
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle
)

@Composable
fun AutoWidgetTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AutoDarkScheme,
        content = content
    )
}
