package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val LocalIsDarkTheme = compositionLocalOf { true }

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

private val TradeIncLightColorScheme = lightColorScheme(
    primary = LightEmerald,
    onPrimary = Color.White,
    primaryContainer = LightEmeraldDim,
    onPrimaryContainer = LightEmerald,
    secondary = LightCyan,
    onSecondary = Color.White,
    secondaryContainer = LightCyanDim,
    onSecondaryContainer = LightCyan,
    tertiary = LightAmber,
    onTertiary = Color.White,
    tertiaryContainer = LightAmberDim,
    onTertiaryContainer = LightAmber,
    error = LightCrimson,
    onError = Color.White,
    errorContainer = LightCrimsonDim,
    onErrorContainer = LightCrimson,
    background = LightCanvas,
    onBackground = LightInkPrimary,
    surface = LightSurface,
    onSurface = LightInkPrimary,
    surfaceVariant = LightCard,
    onSurfaceVariant = LightInkSecondary,
    surfaceContainerLowest = LightCanvas,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightCard,
    surfaceContainerHigh = LightElevated,
    surfaceContainerHighest = LightElevated,
    outline = LightBorder,
    outlineVariant = LightBorderSubtle,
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
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) TradeIncDarkColorScheme else TradeIncLightColorScheme,
            typography = TradeIncTypography,
            shapes = TradeIncShapes,
            content = content,
        )
    }
}
