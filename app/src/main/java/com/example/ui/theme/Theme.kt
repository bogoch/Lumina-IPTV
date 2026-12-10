package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LuminaDarkColorScheme = darkColorScheme(
    primary = ElectricSapphire,
    onPrimary = PlatinumText,
    primaryContainer = ElectricSapphireContainer,
    onPrimaryContainer = ElectricSapphireBright,
    secondary = CinemaGold,
    onSecondary = ObsidianCanvas,
    secondaryContainer = CinemaGoldContainer,
    onSecondaryContainer = CinemaGold,
    tertiary = LiveCrimson,
    onTertiary = PlatinumText,
    tertiaryContainer = LiveCrimsonContainer,
    onTertiaryContainer = PlatinumText,
    background = ObsidianCanvas,
    onBackground = PlatinumText,
    surface = ObsidianSurface,
    onSurface = PlatinumText,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = SlateMutedText,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    outline = ObsidianGlassBorder,
    outlineVariant = SubtleDivider,
    error = LiveCrimson,
    onError = PlatinumText,
    errorContainer = LiveCrimsonContainer,
    onErrorContainer = PlatinumText
)

val LuminaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LuminaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LuminaDarkColorScheme,
        typography = LuminaTypography,
        shapes = LuminaShapes,
        content = content
    )
}
