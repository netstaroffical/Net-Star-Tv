package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val NetStarDarkColorScheme = darkColorScheme(
    primary = StarlightCyan,
    onPrimary = SubtleInk,
    primaryContainer = StarlightCyanContainer,
    onPrimaryContainer = StarlightCyan,
    secondary = StellarViolet,
    onSecondary = DeepVioletInk,
    secondaryContainer = StellarVioletContainer,
    onSecondaryContainer = StellarViolet,
    tertiary = AmberGold,
    onTertiary = SubtleInk,
    background = ObsidianBlack,
    onBackground = CrispWhite,
    surface = DeepSlate,
    onSurface = CrispWhite,
    surfaceVariant = MidnightCard,
    onSurfaceVariant = CoolSilver,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = DeepSlate,
    surfaceContainer = MidnightCard,
    surfaceContainerHigh = ElevatedSlate,
    surfaceContainerHighest = HighSlate,
    outline = GlassBorder,
    outlineVariant = Color(0xFF1F2738),
    error = LiveCrimson,
    onError = CrispWhite,
    errorContainer = LiveCrimsonContainer,
    onErrorContainer = LiveCrimson
)

private val NetStarShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NetStarTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NetStarDarkColorScheme,
        typography = NetStarTypography,
        shapes = NetStarShapes,
        content = content
    )
}

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    NetStarTheme(content = content)
}
