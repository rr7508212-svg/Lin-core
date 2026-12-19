package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Google Material 3 Dark Baseline (Pixel / ChromeOS tonal blue-charcoal)
val ObsidianVoid = Color(0xFF111318)
val CarbonSurface = Color(0xFF191C20)
val SlateContainer = Color(0xFF1D2024)
val SlateContainerHigh = Color(0xFF282A2F)
val SlateOutline = Color(0xFF8E9099)
val SlateOutlineVariant = Color(0xFF44474F)

val GoogleBlueDark = Color(0xFFA8C7FA)
val GoogleBlueContainerDark = Color(0xFF0842A0)
val GoogleBlueOnContainerDark = Color(0xFFD3E3FD)

val GoogleSkyDark = Color(0xFF7FCFFF)
val GoogleSkyContainerDark = Color(0xFF004C69)
val GoogleSkyOnContainerDark = Color(0xFFC2E7FF)

val GoogleGreenDark = Color(0xFF6DD58C)
val GoogleGreenContainerDark = Color(0xFF0F5223)
val GoogleGreenOnContainerDark = Color(0xFFC4EED0)

val GoogleAmberDark = Color(0xFFFDD663)
val GoogleAmberContainerDark = Color(0xFF563D00)
val GoogleAmberOnContainerDark = Color(0xFFFFEFC3)

val GoogleRedDark = Color(0xFFF2B8B5)
val GoogleRedContainerDark = Color(0xFF8C1D18)
val GoogleRedOnContainerDark = Color(0xFFF9DEDC)

// Legacy semantic aliases tuned to Material 3 palette
val PhosphorGreen = GoogleGreenDark
val PhosphorGreenContainer = GoogleGreenContainerDark
val PhosphorOnContainer = GoogleGreenOnContainerDark

val KernelCyan = GoogleBlueDark
val KernelCyanContainer = GoogleBlueContainerDark
val KernelCyanOnContainer = GoogleBlueOnContainerDark

val SignalAmber = GoogleAmberDark
val SignalAmberContainer = GoogleAmberContainerDark
val SignalAmberOnContainer = GoogleAmberOnContainerDark

val AlertRose = GoogleRedDark
val AlertRoseContainer = GoogleRedContainerDark
val AlertRoseOnContainer = GoogleRedOnContainerDark

val TextPrimaryDark = Color(0xFFE2E2E9)
val TextSecondaryDark = Color(0xFFC4C6D0)
val TextMutedDark = Color(0xFF8E9099)

// Google Material 3 Light Baseline
val PaperBackground = Color(0xFFFAF9FD)
val PaperSurface = Color(0xFFFFFFFF)
val PaperContainer = Color(0xFFEDEEF4)
val PaperContainerHigh = Color(0xFFE7E8EE)
val PaperOutline = Color(0xFF74777F)
val PaperOutlineVariant = Color(0xFFC4C6D0)

val GoogleBlueLight = Color(0xFF0B57D0)
val GoogleBlueContainerLight = Color(0xFFD3E3FD)
val GoogleBlueOnContainerLight = Color(0xFF041E49)

val GoogleSkyLight = Color(0xFF00639B)
val GoogleSkyContainerLight = Color(0xFFC2E7FF)
val GoogleSkyOnContainerLight = Color(0xFF001D35)

val EmeraldInk = Color(0xFF146C2E)
val EmeraldInkContainer = Color(0xFFC4EED0)
val EmeraldInkOnContainer = Color(0xFF072711)

val SteelCyan = GoogleSkyLight
val SteelCyanContainer = GoogleSkyContainerLight
val SteelCyanOnContainer = GoogleSkyOnContainerLight

val WarmAmber = Color(0xFF8F4E00)
val WarmAmberContainer = Color(0xFFFFEFC3)

val CrimsonError = Color(0xFFB3261E)
val CrimsonContainer = Color(0xFFF9DEDC)

val TextPrimaryLight = Color(0xFF1A1C20)
val TextSecondaryLight = Color(0xFF44474F)

// Terminal Color Presets
data class TerminalPalette(
    val id: String,
    val label: String,
    val background: Color,
    val surface: Color,
    val foreground: Color,
    val muted: Color,
    val promptUser: Color,
    val promptPath: Color,
    val promptSymbol: Color,
    val stderr: Color,
    val ansi: List<Color>, // 16 colors: 0-7 normal, 8-15 bright
)

val TerminalPalettes = listOf(
    TerminalPalette(
        id = "obsidian",
        label = "Material Dark",
        background = Color(0xFF111318),
        surface = Color(0xFF1D2024),
        foreground = Color(0xFFE2E2E9),
        muted = Color(0xFF8E9099),
        promptUser = Color(0xFFA8C7FA),
        promptPath = Color(0xFF7FCFFF),
        promptSymbol = Color(0xFF6DD58C),
        stderr = Color(0xFFF2B8B5),
        ansi = listOf(
            Color(0xFF282A2F), Color(0xFFF2B8B5), Color(0xFF6DD58C), Color(0xFFFDD663),
            Color(0xFFA8C7FA), Color(0xFFD7BDE4), Color(0xFF7FCFFF), Color(0xFFC4C6D0),
            Color(0xFF5F6368), Color(0xFFF9DEDC), Color(0xFFC4EED0), Color(0xFFFFEFC3),
            Color(0xFFD3E3FD), Color(0xFFECDCFF), Color(0xFFC2E7FF), Color(0xFFFFFFFF),
        ),
    ),
    TerminalPalette(
        id = "nord",
        label = "Nord Frost",
        background = Color(0xFF1E242E),
        surface = Color(0xFF272F3C),
        foreground = Color(0xFFECEFF4),
        muted = Color(0xFF7B88A1),
        promptUser = Color(0xFF88C0D0),
        promptPath = Color(0xFFA3BE8C),
        promptSymbol = Color(0xFF81A1C1),
        stderr = Color(0xFFBF616A),
        ansi = listOf(
            Color(0xFF3B4252), Color(0xFFBF616A), Color(0xFFA3BE8C), Color(0xFFEBCB8B),
            Color(0xFF81A1C1), Color(0xFFB48EAD), Color(0xFF88C0D0), Color(0xFFE5E9F0),
            Color(0xFF4C566A), Color(0xFFD06F79), Color(0xFFB1D196), Color(0xFFF0D399),
            Color(0xFF8FAFD0), Color(0xFFC89EC0), Color(0xFF93CCDC), Color(0xFFECEFF4),
        ),
    ),
    TerminalPalette(
        id = "amber",
        label = "Warm Slate",
        background = Color(0xFF181613),
        surface = Color(0xFF23201B),
        foreground = Color(0xFFEDE4D4),
        muted = Color(0xFF9C907E),
        promptUser = Color(0xFFFDD663),
        promptPath = Color(0xFF6DD58C),
        promptSymbol = Color(0xFFFFB74D),
        stderr = Color(0xFFF2B8B5),
        ansi = listOf(
            Color(0xFF2D2822), Color(0xFFF28B82), Color(0xFF81C995), Color(0xFFFDD663),
            Color(0xFF8AB4F8), Color(0xFFC58AF9), Color(0xFF78D9EC), Color(0xFFDADCE0),
            Color(0xFF5F6368), Color(0xFFFAD2CF), Color(0xFFCEEAD6), Color(0xFFFEEFC3),
            Color(0xFFD2E3FC), Color(0xFFE9D2FD), Color(0xFFCBF0F8), Color(0xFFFFFFFF),
        ),
    ),
    TerminalPalette(
        id = "paper",
        label = "Material Light",
        background = Color(0xFFFAF9FD),
        surface = Color(0xFFEDEEF4),
        foreground = Color(0xFF1A1C20),
        muted = Color(0xFF5F6368),
        promptUser = Color(0xFF0B57D0),
        promptPath = Color(0xFF00639B),
        promptSymbol = Color(0xFF146C2E),
        stderr = Color(0xFFB3261E),
        ansi = listOf(
            Color(0xFF1A1C20), Color(0xFFB3261E), Color(0xFF146C2E), Color(0xFF8F4E00),
            Color(0xFF0B57D0), Color(0xFF6750A4), Color(0xFF00639B), Color(0xFF44474F),
            Color(0xFF74777F), Color(0xFFD93025), Color(0xFF1E8E3E), Color(0xFFF9AB00),
            Color(0xFF1A73E8), Color(0xFF9334E6), Color(0xFF12B5CB), Color(0xFF000000),
        ),
    ),
)

fun terminalPaletteById(id: String): TerminalPalette =
    TerminalPalettes.firstOrNull { it.id == id } ?: TerminalPalettes.first()
