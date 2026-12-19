package com.example.core.shell

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.example.ui.theme.TerminalPalette

object AnsiParser {
    private val ansiRegex = Regex("\u001B\\[[0-9;]*[A-Za-z]")
    private val oscRegex = Regex("\u001B\\][^\u0007\u001B]*(?:\u0007|\u001B\\\\)")
    private val controlRegex = Regex("[\u0000-\u0008\u000B\u000C\u000E-\u001A\u001C-\u001F\u007F]")

    fun stripAnsi(input: String): String =
        input
            .replace(oscRegex, "")
            .replace(ansiRegex, "")
            .replace(controlRegex, "")

    fun parse(raw: String, palette: TerminalPalette, defaultColor: Color = palette.foreground): AnnotatedString {
        val cleaned = raw.replace(oscRegex, "").replace(controlRegex, "")
        if (!cleaned.contains('\u001B')) {
            return AnnotatedString(cleaned, SpanStyle(color = defaultColor))
        }

        return buildAnnotatedString {
            var currentFg: Color? = defaultColor
            var currentBg: Color? = null
            var isBold = false
            var isDim = false
            var isItalic = false
            var isUnderline = false
            var isInverse = false

            fun currentStyle(): SpanStyle {
                val fg = if (isInverse) (currentBg ?: palette.background) else (currentFg ?: defaultColor)
                val bg = if (isInverse) (currentFg ?: defaultColor) else currentBg
                val effectiveFg = if (isDim) fg.copy(alpha = 0.65f) else fg
                return SpanStyle(
                    color = effectiveFg,
                    background = bg ?: Color.Transparent,
                    fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                    textDecoration = if (isUnderline) TextDecoration.Underline else TextDecoration.None,
                )
            }

            var lastEnd = 0
            for (match in ansiRegex.findAll(cleaned)) {
                if (match.range.first > lastEnd) {
                    val segment = cleaned.substring(lastEnd, match.range.first)
                    val start = length
                    append(segment)
                    addStyle(currentStyle(), start, length)
                }

                val seq = match.value
                if (seq.endsWith('m')) {
                    val paramsText = seq.substring(2, seq.length - 1)
                    val codes = if (paramsText.isEmpty()) listOf(0)
                    else paramsText.split(';').mapNotNull { it.toIntOrNull() }

                    var i = 0
                    while (i < codes.size) {
                        when (val code = codes[i]) {
                            0 -> {
                                currentFg = defaultColor
                                currentBg = null
                                isBold = false
                                isDim = false
                                isItalic = false
                                isUnderline = false
                                isInverse = false
                            }
                            1 -> isBold = true
                            2 -> isDim = true
                            3 -> isItalic = true
                            4 -> isUnderline = true
                            7 -> isInverse = true
                            22 -> {
                                isBold = false
                                isDim = false
                            }
                            23 -> isItalic = false
                            24 -> isUnderline = false
                            27 -> isInverse = false
                            in 30..37 -> currentFg = palette.ansi[code - 30]
                            39 -> currentFg = defaultColor
                            in 40..47 -> currentBg = palette.ansi[code - 40]
                            49 -> currentBg = null
                            in 90..97 -> currentFg = palette.ansi[8 + (code - 90)]
                            in 100..107 -> currentBg = palette.ansi[8 + (code - 100)]
                            38 -> {
                                if (i + 2 < codes.size && codes[i + 1] == 5) {
                                    currentFg = color256(codes[i + 2], palette)
                                    i += 2
                                } else if (i + 4 < codes.size && codes[i + 1] == 2) {
                                    currentFg = Color(
                                        red = codes[i + 2].coerceIn(0, 255),
                                        green = codes[i + 3].coerceIn(0, 255),
                                        blue = codes[i + 4].coerceIn(0, 255),
                                    )
                                    i += 4
                                }
                            }
                            48 -> {
                                if (i + 2 < codes.size && codes[i + 1] == 5) {
                                    currentBg = color256(codes[i + 2], palette)
                                    i += 2
                                } else if (i + 4 < codes.size && codes[i + 1] == 2) {
                                    currentBg = Color(
                                        red = codes[i + 2].coerceIn(0, 255),
                                        green = codes[i + 3].coerceIn(0, 255),
                                        blue = codes[i + 4].coerceIn(0, 255),
                                    )
                                    i += 4
                                }
                            }
                        }
                        i++
                    }
                }
                lastEnd = match.range.last + 1
            }
            if (lastEnd < cleaned.length) {
                val start = length
                append(cleaned.substring(lastEnd))
                addStyle(currentStyle(), start, length)
            }
        }
    }

    private fun color256(index: Int, palette: TerminalPalette): Color {
        if (index in 0..15) return palette.ansi[index]
        if (index in 16..231) {
            val c = index - 16
            val r = (c / 36)
            val g = (c % 36) / 6
            val b = c % 6
            fun level(v: Int) = if (v == 0) 0 else 55 + v * 40
            return Color(level(r), level(g), level(b))
        }
        if (index in 232..255) {
            val gray = 8 + (index - 232) * 10
            return Color(gray, gray, gray)
        }
        return palette.foreground
    }
}
