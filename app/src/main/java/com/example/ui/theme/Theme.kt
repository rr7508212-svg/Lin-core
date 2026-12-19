package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LinCoreDarkColorScheme = darkColorScheme(
    primary = PhosphorGreen,
    onPrimary = ObsidianVoid,
    primaryContainer = PhosphorGreenContainer,
    onPrimaryContainer = PhosphorOnContainer,
    secondary = KernelCyan,
    onSecondary = ObsidianVoid,
    secondaryContainer = KernelCyanContainer,
    onSecondaryContainer = KernelCyanOnContainer,
    tertiary = SignalAmber,
    onTertiary = ObsidianVoid,
    tertiaryContainer = SignalAmberContainer,
    onTertiaryContainer = SignalAmberOnContainer,
    error = AlertRose,
    onError = ObsidianVoid,
    errorContainer = AlertRoseContainer,
    onErrorContainer = AlertRoseOnContainer,
    background = ObsidianVoid,
    onBackground = TextPrimaryDark,
    surface = CarbonSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateContainer,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = CarbonSurface,
    surfaceContainer = SlateContainer,
    surfaceContainerHigh = SlateContainerHigh,
    surfaceContainerHighest = SlateOutline,
    outline = SlateOutline,
    outlineVariant = SlateOutlineVariant,
)

private val LinCoreLightColorScheme = lightColorScheme(
    primary = EmeraldInk,
    onPrimary = PaperSurface,
    primaryContainer = EmeraldInkContainer,
    onPrimaryContainer = EmeraldInkOnContainer,
    secondary = SteelCyan,
    onSecondary = PaperSurface,
    secondaryContainer = SteelCyanContainer,
    onSecondaryContainer = SteelCyanOnContainer,
    tertiary = WarmAmber,
    onTertiary = PaperSurface,
    tertiaryContainer = WarmAmberContainer,
    onTertiaryContainer = WarmAmber,
    error = CrimsonError,
    onError = PaperSurface,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonError,
    background = PaperBackground,
    onBackground = TextPrimaryLight,
    surface = PaperSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = PaperContainer,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = PaperSurface,
    surfaceContainerLow = PaperBackground,
    surfaceContainer = PaperContainer,
    surfaceContainerHigh = PaperContainerHigh,
    surfaceContainerHighest = PaperOutline,
    outline = PaperOutline,
    outlineVariant = PaperOutlineVariant,
)

val LinCoreShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

@Composable
fun LinCoreTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) LinCoreDarkColorScheme else LinCoreLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = LinCoreTypography,
        shapes = LinCoreShapes,
        content = content,
    )
}
