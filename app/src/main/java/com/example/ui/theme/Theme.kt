package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SniperDarkColorScheme = darkColorScheme(
    primary = GoldChampagne,
    onPrimary = ObsidianBg,
    primaryContainer = NeutralAmberContainer,
    onPrimaryContainer = GoldChampagne,
    secondary = BullEmerald,
    onSecondary = ObsidianBg,
    secondaryContainer = BullEmeraldContainer,
    onSecondaryContainer = BullEmerald,
    tertiary = CyanTelemetry,
    onTertiary = ObsidianBg,
    tertiaryContainer = CyanContainer,
    onTertiaryContainer = CyanTelemetry,
    error = BearCrimson,
    onError = TextPrimary,
    errorContainer = BearCrimsonContainer,
    onErrorContainer = BearCrimson,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder
)

val SniperShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun SniperAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SniperDarkColorScheme,
        typography = SniperTypography,
        shapes = SniperShapes,
        content = content
    )
}
