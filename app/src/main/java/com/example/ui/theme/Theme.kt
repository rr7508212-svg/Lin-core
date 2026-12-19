package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val LinCoreDarkColorScheme = darkColorScheme(
    primary = GoogleBlueDark,
    onPrimary = Color(0xFF062E6F),
    primaryContainer = GoogleBlueContainerDark,
    onPrimaryContainer = GoogleBlueOnContainerDark,
    secondary = GoogleSkyDark,
    onSecondary = Color(0xFF003549),
    secondaryContainer = GoogleSkyContainerDark,
    onSecondaryContainer = GoogleSkyOnContainerDark,
    tertiary = GoogleGreenDark,
    onTertiary = Color(0xFF003915),
    tertiaryContainer = GoogleGreenContainerDark,
    onTertiaryContainer = GoogleGreenOnContainerDark,
    error = GoogleRedDark,
    onError = Color(0xFF601410),
    errorContainer = GoogleRedContainerDark,
    onErrorContainer = GoogleRedOnContainerDark,
    background = ObsidianVoid,
    onBackground = TextPrimaryDark,
    surface = ObsidianVoid,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateContainerHigh,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = Color(0xFF0C0E13),
    surfaceContainerLow = CarbonSurface,
    surfaceContainer = SlateContainer,
    surfaceContainerHigh = SlateContainerHigh,
    surfaceContainerHighest = Color(0xFF33353A),
    outline = SlateOutline,
    outlineVariant = SlateOutlineVariant,
)

private val LinCoreLightColorScheme = lightColorScheme(
    primary = GoogleBlueLight,
    onPrimary = PaperSurface,
    primaryContainer = GoogleBlueContainerLight,
    onPrimaryContainer = GoogleBlueOnContainerLight,
    secondary = GoogleSkyLight,
    onSecondary = PaperSurface,
    secondaryContainer = GoogleSkyContainerLight,
    onSecondaryContainer = GoogleSkyOnContainerLight,
    tertiary = EmeraldInk,
    onTertiary = PaperSurface,
    tertiaryContainer = EmeraldInkContainer,
    onTertiaryContainer = EmeraldInkOnContainer,
    error = CrimsonError,
    onError = PaperSurface,
    errorContainer = CrimsonContainer,
    onErrorContainer = Color(0xFF410E0B),
    background = PaperBackground,
    onBackground = TextPrimaryLight,
    surface = PaperBackground,
    onSurface = TextPrimaryLight,
    surfaceVariant = PaperContainerHigh,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = PaperSurface,
    surfaceContainerLow = Color(0xFFF3F4F9),
    surfaceContainer = PaperContainer,
    surfaceContainerHigh = PaperContainerHigh,
    surfaceContainerHighest = Color(0xFFE1E2E9),
    outline = PaperOutline,
    outlineVariant = PaperOutlineVariant,
)

val LinCoreShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun LinCoreTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> LinCoreDarkColorScheme
        else -> LinCoreLightColorScheme
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = LinCoreTypography,
        shapes = LinCoreShapes,
        content = content,
    )
}
