package com.example.ui.desktop

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardHide
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.keyboard.PcKeyEvent
import com.example.core.keyboard.PcKeyboardState
import com.example.core.keyboard.PcSpecialKey
import com.example.core.shellconfig.ShellConfig
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun PcKeyboardOverlay(
    state: PcKeyboardState,
    shellConfig: ShellConfig,
    activeTargetLabel: String,
    onToggleFunctionRow: () -> Unit,
    onToggleCtrl: () -> Unit,
    onToggleAlt: () -> Unit,
    onToggleShift: () -> Unit,
    onToggleCaps: () -> Unit,
    onToggleSuper: () -> Unit,
    onKey: (PcKeyEvent) -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current

    fun dispatchKey(key: PcSpecialKey, char: Char? = null) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        onKey(
            PcKeyEvent(
                key = key,
                char = char,
                ctrl = state.ctrl,
                alt = state.alt,
                shift = state.shift || state.capsLock,
                superKey = state.superKey,
            ),
        )
    }

    val useUpper = state.shift xor state.capsLock

    val keyBg = shellConfig.windowBgColor
    val specialBg = shellConfig.titleBarColor
    val activeAccent = shellConfig.accentColor
    val fg = shellConfig.textColor
    val muted = shellConfig.mutedColor
    val borderCol = shellConfig.borderColor

    AnimatedVisibility(
        visible = state.visible,
        enter = expandVertically(),
        exit = shrinkVertically(),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(shellConfig.panelBgColor)
                .border(1.dp, borderCol)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            // Compact PC Keyboard Toolbar (target indicator, Fn toggle, hide)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "PC KEYBOARD · $activeTargetLabel",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = activeAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                KeyCap(
                    label = if (state.showFunctionRow) "FN ▲" else "FN ▼",
                    bg = if (state.showFunctionRow) activeAccent.copy(alpha = 0.2f) else specialBg,
                    fg = if (state.showFunctionRow) activeAccent else fg,
                    borderCol = if (state.showFunctionRow) activeAccent else borderCol,
                    height = 24.dp,
                    fontSize = 9.sp,
                    modifier = Modifier.padding(end = 4.dp).width(46.dp),
                    onClick = onToggleFunctionRow,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(specialBg)
                        .border(1.dp, borderCol, RoundedCornerShape(5.dp))
                        .clickable { onHide() }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                        .testTag("pc_keyboard_hide"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.KeyboardHide,
                        contentDescription = "Hide PC keyboard",
                        tint = muted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            // Optional Function & Navigation Row (ESC, F1–F12, HOME, END, PGUP, PGDN, DEL)
            if (state.showFunctionRow) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    KeyCap("ESC", specialBg, fg, borderCol, height = 28.dp, fontSize = 8.5.sp, weight = 1.2f) {
                        dispatchKey(PcSpecialKey.ESCAPE)
                    }
                    val fKeys = listOf(
                        "F1" to PcSpecialKey.F1, "F2" to PcSpecialKey.F2, "F3" to PcSpecialKey.F3,
                        "F4" to PcSpecialKey.F4, "F5" to PcSpecialKey.F5, "F6" to PcSpecialKey.F6,
                        "F7" to PcSpecialKey.F7, "F8" to PcSpecialKey.F8, "F9" to PcSpecialKey.F9,
                        "F10" to PcSpecialKey.F10, "F11" to PcSpecialKey.F11, "F12" to PcSpecialKey.F12,
                    )
                    fKeys.forEach { (label, key) ->
                        KeyCap(label, specialBg, muted, borderCol, height = 28.dp, fontSize = 8.sp, weight = 0.9f) {
                            dispatchKey(key)
                        }
                    }
                    KeyCap("DEL", specialBg, shellConfig.dangerColor, borderCol, height = 28.dp, fontSize = 8.sp, weight = 1.15f) {
                        dispatchKey(PcSpecialKey.DELETE)
                    }
                }
            }

            // Number / Symbol Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val nums = if (state.shift) {
                    listOf('~', '!', '@', '#', '$', '%', '^', '&', '*', '(', ')', '_', '+')
                } else {
                    listOf('`', '1', '2', '3', '4', '5', '6', '7', '8', '9', '0', '-', '=')
                }
                nums.forEach { ch ->
                    KeyCap(ch.toString(), keyBg, fg, borderCol, height = 34.dp, fontSize = 11.5.sp, weight = 1f) {
                        dispatchKey(PcSpecialKey.CHAR, ch)
                    }
                }
                KeyCap("⌫", specialBg, fg, borderCol, height = 34.dp, fontSize = 13.sp, weight = 1.6f) {
                    dispatchKey(PcSpecialKey.BACKSPACE)
                }
            }

            // QWERTY Row 1
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                KeyCap("TAB", specialBg, fg, borderCol, height = 35.dp, fontSize = 9.sp, weight = 1.45f) {
                    dispatchKey(PcSpecialKey.TAB)
                }
                val r1 = "qwertyuiop"
                r1.forEach { ch ->
                    val out = if (useUpper) ch.uppercaseChar() else ch
                    KeyCap(out.toString(), keyBg, fg, borderCol, height = 35.dp, fontSize = 12.sp, weight = 1f) {
                        dispatchKey(PcSpecialKey.CHAR, out)
                    }
                }
                val b1 = if (state.shift) '{' else '['
                val b2 = if (state.shift) '}' else ']'
                val b3 = if (state.shift) '|' else '\\'
                KeyCap(b1.toString(), keyBg, fg, borderCol, height = 35.dp, fontSize = 11.sp, weight = 0.85f) {
                    dispatchKey(PcSpecialKey.CHAR, b1)
                }
                KeyCap(b2.toString(), keyBg, fg, borderCol, height = 35.dp, fontSize = 11.sp, weight = 0.85f) {
                    dispatchKey(PcSpecialKey.CHAR, b2)
                }
                KeyCap(b3.toString(), keyBg, fg, borderCol, height = 35.dp, fontSize = 11.sp, weight = 0.85f) {
                    dispatchKey(PcSpecialKey.CHAR, b3)
                }
            }

            // Home Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                KeyCap(
                    label = "CAPS",
                    bg = if (state.capsLock) activeAccent.copy(alpha = 0.25f) else specialBg,
                    fg = if (state.capsLock) activeAccent else fg,
                    borderCol = if (state.capsLock) activeAccent else borderCol,
                    height = 35.dp,
                    fontSize = 8.5.sp,
                    weight = 1.6f,
                    onClick = onToggleCaps,
                )
                "asdfghjkl".forEach { ch ->
                    val out = if (useUpper) ch.uppercaseChar() else ch
                    KeyCap(out.toString(), keyBg, fg, borderCol, height = 35.dp, fontSize = 12.sp, weight = 1f) {
                        dispatchKey(PcSpecialKey.CHAR, out)
                    }
                }
                val semi = if (state.shift) ':' else ';'
                val quot = if (state.shift) '"' else '\''
                KeyCap(semi.toString(), keyBg, fg, borderCol, height = 35.dp, fontSize = 11.sp, weight = 0.9f) {
                    dispatchKey(PcSpecialKey.CHAR, semi)
                }
                KeyCap(quot.toString(), keyBg, fg, borderCol, height = 35.dp, fontSize = 11.sp, weight = 0.9f) {
                    dispatchKey(PcSpecialKey.CHAR, quot)
                }
                KeyCap("ENTER", activeAccent.copy(alpha = 0.22f), activeAccent, activeAccent.copy(alpha = 0.6f), height = 35.dp, fontSize = 9.sp, weight = 1.85f) {
                    dispatchKey(PcSpecialKey.ENTER)
                }
            }

            // Shift + ZXCV Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                KeyCap(
                    label = "SHIFT",
                    bg = if (state.shift) activeAccent.copy(alpha = 0.25f) else specialBg,
                    fg = if (state.shift) activeAccent else fg,
                    borderCol = if (state.shift) activeAccent else borderCol,
                    height = 35.dp,
                    fontSize = 8.5.sp,
                    weight = 1.75f,
                    onClick = onToggleShift,
                )
                "zxcvbnm".forEach { ch ->
                    val out = if (useUpper) ch.uppercaseChar() else ch
                    KeyCap(out.toString(), keyBg, fg, borderCol, height = 35.dp, fontSize = 12.sp, weight = 1f) {
                        dispatchKey(PcSpecialKey.CHAR, out)
                    }
                }
                val p1 = if (state.shift) '<' else ','
                val p2 = if (state.shift) '>' else '.'
                val p3 = if (state.shift) '?' else '/'
                KeyCap(p1.toString(), keyBg, fg, borderCol, height = 35.dp, fontSize = 11.5.sp, weight = 0.95f) {
                    dispatchKey(PcSpecialKey.CHAR, p1)
                }
                KeyCap(p2.toString(), keyBg, fg, borderCol, height = 35.dp, fontSize = 11.5.sp, weight = 0.95f) {
                    dispatchKey(PcSpecialKey.CHAR, p2)
                }
                KeyCap(p3.toString(), keyBg, fg, borderCol, height = 35.dp, fontSize = 11.5.sp, weight = 0.95f) {
                    dispatchKey(PcSpecialKey.CHAR, p3)
                }
                KeyCap("↑", specialBg, fg, borderCol, height = 35.dp, fontSize = 13.sp, weight = 1.15f) {
                    dispatchKey(PcSpecialKey.ARROW_UP)
                }
                KeyCap("HM", specialBg, muted, borderCol, height = 35.dp, fontSize = 8.sp, weight = 1f) {
                    dispatchKey(PcSpecialKey.HOME)
                }
            }

            // Bottom Modifier Row + Space + Arrows
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                KeyCap(
                    label = "CTRL",
                    bg = if (state.ctrl) activeAccent.copy(alpha = 0.28f) else specialBg,
                    fg = if (state.ctrl) activeAccent else fg,
                    borderCol = if (state.ctrl) activeAccent else borderCol,
                    height = 36.dp,
                    fontSize = 8.5.sp,
                    weight = 1.3f,
                    onClick = onToggleCtrl,
                )
                KeyCap(
                    label = "SYS",
                    bg = if (state.superKey) shellConfig.secondaryColor.copy(alpha = 0.28f) else specialBg,
                    fg = if (state.superKey) shellConfig.secondaryColor else fg,
                    borderCol = if (state.superKey) shellConfig.secondaryColor else borderCol,
                    height = 36.dp,
                    fontSize = 8.5.sp,
                    weight = 1.05f,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onKey(PcKeyEvent(PcSpecialKey.SUPER, superKey = true))
                    },
                )
                KeyCap(
                    label = "ALT",
                    bg = if (state.alt) activeAccent.copy(alpha = 0.28f) else specialBg,
                    fg = if (state.alt) activeAccent else fg,
                    borderCol = if (state.alt) activeAccent else borderCol,
                    height = 36.dp,
                    fontSize = 8.5.sp,
                    weight = 1.1f,
                    onClick = onToggleAlt,
                )
                KeyCap("SPACE", keyBg, muted, borderCol, height = 36.dp, fontSize = 9.sp, weight = 3.9f) {
                    dispatchKey(PcSpecialKey.CHAR, ' ')
                }
                KeyCap("←", specialBg, fg, borderCol, height = 36.dp, fontSize = 13.sp, weight = 1.0f) {
                    dispatchKey(PcSpecialKey.ARROW_LEFT)
                }
                KeyCap("↓", specialBg, fg, borderCol, height = 36.dp, fontSize = 13.sp, weight = 1.0f) {
                    dispatchKey(PcSpecialKey.ARROW_DOWN)
                }
                KeyCap("→", specialBg, fg, borderCol, height = 36.dp, fontSize = 13.sp, weight = 1.0f) {
                    dispatchKey(PcSpecialKey.ARROW_RIGHT)
                }
                KeyCap("END", specialBg, muted, borderCol, height = 36.dp, fontSize = 8.sp, weight = 1.0f) {
                    dispatchKey(PcSpecialKey.END)
                }
            }
        }
    }
}

@Composable
private fun RowScope.KeyCap(
    label: String,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color,
    borderCol: androidx.compose.ui.graphics.Color,
    height: Dp,
    fontSize: androidx.compose.ui.unit.TextUnit,
    weight: Float,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .weight(weight)
            .height(height)
            .clip(RoundedCornerShape(5.dp))
            .background(bg)
            .border(1.dp, borderCol, RoundedCornerShape(5.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = fontSize,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
private fun KeyCap(
    label: String,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color,
    borderCol: androidx.compose.ui.graphics.Color,
    height: Dp,
    fontSize: androidx.compose.ui.unit.TextUnit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(5.dp))
            .background(bg)
            .border(1.dp, borderCol, RoundedCornerShape(5.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = fontSize,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1,
        )
    }
}
