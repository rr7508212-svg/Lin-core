package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Obsidian Kernel Dark Palette (Primary Signature Identity)
val ObsidianVoid = Color(0xFF0A0E14)
val CarbonSurface = Color(0xFF10161F)
val SlateContainer = Color(0xFF161F2B)
val SlateContainerHigh = Color(0xFF1D2838)
val SlateOutline = Color(0xFF2B3A4E)
val SlateOutlineVariant = Color(0xFF1F2B3B)

val PhosphorGreen = Color(0xFF39D353)
val PhosphorGreenContainer = Color(0xFF10331D)
val PhosphorOnContainer = Color(0xFF8EF5A1)

val KernelCyan = Color(0xFF38BDF8)
val KernelCyanContainer = Color(0xFF0C2B3D)
val KernelCyanOnContainer = Color(0xFF9EE4FF)

val SignalAmber = Color(0xFFF59E0B)
val SignalAmberContainer = Color(0xFF3A2506)
val SignalAmberOnContainer = Color(0xFFFCD34D)

val AlertRose = Color(0xFFF43F5E)
val AlertRoseContainer = Color(0xFF3D0E19)
val AlertRoseOnContainer = Color(0xFFFDA4AF)

val TextPrimaryDark = Color(0xFFE6EDF3)
val TextSecondaryDark = Color(0xFF94A3B8)
val TextMutedDark = Color(0xFF64748B)

// Clean Engineering Light Palette
val PaperBackground = Color(0xFFF4F6F9)
val PaperSurface = Color(0xFFFFFFFF)
val PaperContainer = Color(0xFFE9EEF4)
val PaperContainerHigh = Color(0xFFDDE5EE)
val PaperOutline = Color(0xFFB8C4D4)
val PaperOutlineVariant = Color(0xFFD6DFE9)

val EmeraldInk = Color(0xFF0E8A44)
val EmeraldInkContainer = Color(0xFFD1FAE5)
val EmeraldInkOnContainer = Color(0xFF064E3B)

val SteelCyan = Color(0xFF0284C7)
val SteelCyanContainer = Color(0xFFE0F2FE)
val SteelCyanOnContainer = Color(0xFF0C4A6E)

val WarmAmber = Color(0xFFB45309)
val WarmAmberContainer = Color(0xFFFEF3C7)

val CrimsonError = Color(0xFFBE123C)
val CrimsonContainer = Color(0xFFFFE4E6)

val TextPrimaryLight = Color(0xFF0F172A)
val TextSecondaryLight = Color(0xFF475569)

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
        label = "Obsidian Phosphor",
        background = Color(0xFF080C12),
        surface = Color(0xFF111822),
        foreground = Color(0xFFE2E8F0),
        muted = Color(0xFF64748B),
        promptUser = Color(0xFF39D353),
        promptPath = Color(0xFF38BDF8),
        promptSymbol = Color(0xFF39D353),
        stderr = Color(0xFFFB7185),
        ansi = listOf(
            Color(0xFF1E293B), Color(0xFFF43F5E), Color(0xFF39D353), Color(0xFFF59E0B),
            Color(0xFF38BDF8), Color(0xFFA78BFA), Color(0xFF2DD4BF), Color(0xFFCBD5E1),
            Color(0xFF475569), Color(0xFFFB7185), Color(0xFF6EE7B7), Color(0xFFFCD34D),
            Color(0xFF7DD3FC), Color(0xFFC4B5FD), Color(0xFF5EEAD4), Color(0xFFF8FAFC),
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
        label = "Gruvbox Amber",
        background = Color(0xFF141311),
        surface = Color(0xFF1E1C19),
        foreground = Color(0xFFEBDBB2),
        muted = Color(0xFF928374),
        promptUser = Color(0xFFFABD2F),
        promptPath = Color(0xFFB8BB26),
        promptSymbol = Color(0xFFFE8019),
        stderr = Color(0xFFFB4934),
        ansi = listOf(
            Color(0xFF282828), Color(0xFFCC241D), Color(0xFF98971A), Color(0xFFD79921),
            Color(0xFF458588), Color(0xFFB16286), Color(0xFF689D6A), Color(0xFFA89984),
            Color(0xFF665C54), Color(0xFFFB4934), Color(0xFFB8BB26), Color(0xFFFABD2F),
            Color(0xFF83A598), Color(0xFFD3869B), Color(0xFF8EC07C), Color(0xFFEBDBB2),
        ),
    ),
    TerminalPalette(
        id = "paper",
        label = "Light Paper",
        background = Color(0xFFFAFBFD),
        surface = Color(0xFFEEF2F6),
        foreground = Color(0xFF0F172A),
        muted = Color(0xFF64748B),
        promptUser = Color(0xFF0E8A44),
        promptPath = Color(0xFF0284C7),
        promptSymbol = Color(0xFF0E8A44),
        stderr = Color(0xFFBE123C),
        ansi = listOf(
            Color(0xFF1E293B), Color(0xFFBE123C), Color(0xFF0E8A44), Color(0xFFB45309),
            Color(0xFF0284C7), Color(0xFF7C3AED), Color(0xFF0F766E), Color(0xFF475569),
            Color(0xFF64748B), Color(0xFFE11D48), Color(0xFF16A34A), Color(0xFFD97706),
            Color(0xFF2563EB), Color(0xFF9333EA), Color(0xFF0D9488), Color(0xFF0F172A),
        ),
    ),
)

fun terminalPaletteById(id: String): TerminalPalette =
    TerminalPalettes.firstOrNull { it.id == id } ?: TerminalPalettes.first()
