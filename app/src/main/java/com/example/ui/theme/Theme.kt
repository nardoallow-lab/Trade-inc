package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TradeIncDarkColorScheme = darkColorScheme(
    primary = SignalEmerald,
    onPrimary = InkOnSignal,
    primaryContainer = SignalEmeraldDim,
    onPrimaryContainer = SignalEmerald,
    secondary = SignalCyan,
    onSecondary = InkOnSignal,
    secondaryContainer = SignalCyanDim,
    onSecondaryContainer = SignalCyan,
    tertiary = SignalAmber,
    onTertiary = InkOnSignal,
    tertiaryContainer = SignalAmberDim,
    onTertiaryContainer = SignalAmber,
    error = SignalCrimson,
    onError = InkPrimary,
    errorContainer = SignalCrimsonDim,
    onErrorContainer = SignalCrimson,
    background = Obsidian,
    onBackground = InkPrimary,
    surface = ObsidianSurface,
    onSurface = InkPrimary,
    surfaceVariant = SlateCard,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = Obsidian,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = SlateCard,
    surfaceContainerHigh = SlateElevated,
    surfaceContainerHighest = SlateElevated,
    outline = SlateBorder,
    outlineVariant = SlateBorderSubtle,
)

private val TradeIncShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun TradeIncTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = TradeIncDarkColorScheme,
        typography = TradeIncTypography,
        shapes = TradeIncShapes,
        content = content,
    )
}
