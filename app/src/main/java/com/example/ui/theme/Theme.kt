package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SmartFarmDarkColorScheme = darkColorScheme(
    primary = EmeraldBright,
    onPrimary = ObsidianBackground,
    primaryContainer = EmeraldDarkPill,
    onPrimaryContainer = EmeraldSoftText,
    secondary = WaterBlue,
    onSecondary = ObsidianBackground,
    secondaryContainer = WaterBlueDeep,
    onSecondaryContainer = WaterBlue,
    tertiary = AmberWarn,
    onTertiary = ObsidianBackground,
    tertiaryContainer = AmberDeep,
    onTertiaryContainer = AmberWarn,
    background = ObsidianBackground,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder.copy(alpha = 0.6f),
    error = CoralStop,
    onError = TextPrimary,
    errorContainer = CoralDeep,
    onErrorContainer = CoralStop,
)

private val SmartFarmShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SmartFarmTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SmartFarmDarkColorScheme,
        typography = SmartFarmTypography,
        shapes = SmartFarmShapes,
        content = content
    )
}
