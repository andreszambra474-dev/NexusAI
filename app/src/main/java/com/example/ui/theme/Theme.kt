package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val NexusDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianBg,
    primaryContainer = DeepCyanContainer,
    onPrimaryContainer = TextPrimaryDark,
    secondary = AuroraViolet,
    onSecondary = TextPrimaryDark,
    secondaryContainer = DeepVioletContainer,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = UltramaxGold,
    onTertiary = ObsidianBg,
    tertiaryContainer = DeepGoldContainer,
    onTertiaryContainer = TextPrimaryDark,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerHigh = ObsidianCardElevated,
    outline = ObsidianOutline,
    error = CoralError,
    onError = ObsidianBg,
    errorContainer = DeepErrorContainer,
    onErrorContainer = TextPrimaryDark
)

private val NexusLightColorScheme = lightColorScheme(
    primary = LightCyanPrimary,
    onPrimary = LightSurface,
    primaryContainer = LightCyanContainer,
    onPrimaryContainer = TextPrimaryLight,
    secondary = LightVioletSecondary,
    onSecondary = LightSurface,
    secondaryContainer = LightVioletContainer,
    onSecondaryContainer = TextPrimaryLight,
    tertiary = UltramaxGold,
    onTertiary = TextPrimaryLight,
    background = LightBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    outline = LightOutline
)

val NexusShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NexusAITheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) NexusDarkColorScheme else NexusLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NexusTypography,
        shapes = NexusShapes,
        content = content
    )
}
