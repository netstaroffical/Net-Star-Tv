package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.NetStarThemeMode
import com.example.data.model.NetStarThemePreset

private fun buildDarkColorScheme(
    preset: NetStarThemePreset,
    amoled: Boolean
): ColorScheme = darkColorScheme(
    primary = Color(preset.primaryHex),
    onPrimary = SubtleInk,
    primaryContainer = Color(preset.containerHex),
    onPrimaryContainer = Color(preset.primaryHex),
    secondary = Color(preset.secondaryHex),
    onSecondary = DeepVioletInk,
    secondaryContainer = StellarVioletContainer,
    onSecondaryContainer = Color(preset.secondaryHex),
    tertiary = AmberGold,
    onTertiary = SubtleInk,
    background = if (amoled) AmoledBlack else ObsidianBlack,
    onBackground = CrispWhite,
    surface = if (amoled) AmoledSurface else DeepSlate,
    onSurface = CrispWhite,
    surfaceVariant = if (amoled) AmoledCard else MidnightCard,
    onSurfaceVariant = CoolSilver,
    surfaceContainerLowest = if (amoled) AmoledBlack else ObsidianBlack,
    surfaceContainerLow = if (amoled) AmoledSurface else DeepSlate,
    surfaceContainer = if (amoled) AmoledCard else MidnightCard,
    surfaceContainerHigh = if (amoled) AmoledElevated else ElevatedSlate,
    surfaceContainerHighest = if (amoled) AmoledHigh else HighSlate,
    outline = if (amoled) AmoledBorder else GlassBorder,
    outlineVariant = if (amoled) Color(0xFF171C27) else Color(0xFF1F2738),
    error = LiveCrimson,
    onError = CrispWhite,
    errorContainer = LiveCrimsonContainer,
    onErrorContainer = LiveCrimson
)

private fun buildLightColorScheme(preset: NetStarThemePreset): ColorScheme = lightColorScheme(
    primary = Color(preset.lightPrimaryHex),
    onPrimary = Color.White,
    primaryContainer = Color(preset.lightContainerHex),
    onPrimaryContainer = Color(preset.lightPrimaryHex),
    secondary = Color(preset.secondaryHex).copy(alpha = 0.92f),
    onSecondary = Color.White,
    secondaryContainer = LightVioletContainer,
    onSecondaryContainer = DaylightInk,
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    background = DaylightCanvas,
    onBackground = DaylightInk,
    surface = DaylightSurface,
    onSurface = DaylightInk,
    surfaceVariant = DaylightCard,
    onSurfaceVariant = DaylightMutedInk,
    surfaceContainerLowest = DaylightSurface,
    surfaceContainerLow = DaylightCanvas,
    surfaceContainer = DaylightSurface,
    surfaceContainerHigh = DaylightCard,
    surfaceContainerHighest = DaylightElevated,
    outline = DaylightBorder,
    outlineVariant = DaylightOutlineVariant,
    error = Color(0xFFE11D48),
    onError = Color.White,
    errorContainer = LightCrimsonContainer,
    onErrorContainer = Color(0xFF9F1239)
)

private val NetStarShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun isNetStarDarkTheme(mode: NetStarThemeMode): Boolean = when (mode) {
    NetStarThemeMode.SYSTEM -> isSystemInDarkTheme()
    NetStarThemeMode.DARK, NetStarThemeMode.AMOLED -> true
    NetStarThemeMode.LIGHT -> false
}

@Composable
fun NetStarTheme(
    preset: NetStarThemePreset = NetStarThemePreset.STARLIGHT_CYAN,
    mode: NetStarThemeMode = NetStarThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = isNetStarDarkTheme(mode)
    val colorScheme = if (isDark) {
        buildDarkColorScheme(preset = preset, amoled = mode == NetStarThemeMode.AMOLED)
    } else {
        buildLightColorScheme(preset = preset)
    }
    MaterialTheme(
        colorScheme = colorScheme,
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
