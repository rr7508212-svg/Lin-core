package com.example.ui.desktop

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardHide
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.keyboard.PcKeyEvent
import com.example.core.keyboard.PcKeyboardState
import com.example.core.keyboard.PcSpecialKey
import com.example.core.shellconfig.ShellConfig
import com.example.ui.theme.InterFontFamily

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
    onSwitchToAndroidKeyboard: () -> Unit = {},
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
    val scheme = MaterialTheme.colorScheme

    // Authentic Google Gboard Material 3 tonal palette
    val trayBg = scheme.surfaceContainer
    val keyBg = scheme.surfaceContainerHighest
    val specialBg = scheme.secondaryContainer.copy(alpha = 0.55f)
    val activeBg = scheme.primaryContainer
    val activeFg = scheme.onPrimaryContainer
    val fg = scheme.onSurface
    val muted = scheme.onSurfaceVariant

    AnimatedVisibility(
        visible = state.visible,
        enter = expandVertically(),
        exit = shrinkVertically(),
        modifier = modifier.fillMaxWidth(),
    ) {
        Surface(
            color = trayBg,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            shadowElevation = 8.dp,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                // Gboard-style Toolbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "PC Keyboard · $activeTargetLabel",
                        fontFamily = InterFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    KeyCap(
                        label = "Android KB",
                        bg = specialBg,
                        fg = fg,
                        height = 28.dp,
                        fontSize = 9.5.sp,
                        shape = CircleShape,
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .width(72.dp)
                            .testTag("pc_keyboard_switch_android"),
                        onClick = onSwitchToAndroidKeyboard,
                    )
                    KeyCap(
                        label = if (state.showFunctionRow) "FN ▲" else "FN ▼",
                        bg = if (state.showFunctionRow) activeBg else specialBg,
                        fg = if (state.showFunctionRow) activeFg else fg,
                        height = 28.dp,
                        fontSize = 10.sp,
                        shape = CircleShape,
                        modifier = Modifier.padding(end = 6.dp).width(52.dp),
                        onClick = onToggleFunctionRow,
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 38.dp, height = 28.dp)
                            .clip(CircleShape)
                            .background(specialBg)
                            .clickable { onHide() }
                            .testTag("pc_keyboard_hide"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.KeyboardHide,
                            contentDescription = "Hide PC keyboard",
                            tint = fg,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                // Function & Navigation Row
                if (state.showFunctionRow) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        KeyCap("ESC", specialBg, fg, height = 30.dp, fontSize = 9.sp, weight = 1.2f, shape = RoundedCornerShape(7.dp)) {
                            dispatchKey(PcSpecialKey.ESCAPE)
                        }
                        val fKeys = listOf(
                            "F1" to PcSpecialKey.F1, "F2" to PcSpecialKey.F2, "F3" to PcSpecialKey.F3,
                            "F4" to PcSpecialKey.F4, "F5" to PcSpecialKey.F5, "F6" to PcSpecialKey.F6,
                            "F7" to PcSpecialKey.F7, "F8" to PcSpecialKey.F8, "F9" to PcSpecialKey.F9,
                            "F10" to PcSpecialKey.F10, "F11" to PcSpecialKey.F11, "F12" to PcSpecialKey.F12,
                        )
                        fKeys.forEach { (label, key) ->
                            KeyCap(label, specialBg, muted, height = 30.dp, fontSize = 8.5.sp, weight = 0.9f, shape = RoundedCornerShape(7.dp)) {
                                dispatchKey(key)
                            }
                        }
                        KeyCap("DEL", scheme.errorContainer.copy(alpha = 0.7f), scheme.onErrorContainer, height = 30.dp, fontSize = 8.5.sp, weight = 1.15f, shape = RoundedCornerShape(7.dp)) {
                            dispatchKey(PcSpecialKey.DELETE)
                        }
                    }
                }

                // Number / Symbol Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val nums = if (state.shift) {
                        listOf('~', '!', '@', '#', '$', '%', '^', '&', '*', '(', ')', '_', '+')
                    } else {
                        listOf('`', '1', '2', '3', '4', '5', '6', '7', '8', '9', '0', '-', '=')
                    }
                    nums.forEach { ch ->
                        KeyCap(ch.toString(), keyBg, fg, height = 36.dp, fontSize = 12.sp, weight = 1f) {
                            dispatchKey(PcSpecialKey.CHAR, ch)
                        }
                    }
                    KeyCap("⌫", specialBg, fg, height = 36.dp, fontSize = 14.sp, weight = 1.6f, shape = CircleShape) {
                        dispatchKey(PcSpecialKey.BACKSPACE)
                    }
                }

                // QWERTY Row 1
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    KeyCap("TAB", specialBg, fg, height = 37.dp, fontSize = 9.5.sp, weight = 1.45f, shape = CircleShape) {
                        dispatchKey(PcSpecialKey.TAB)
                    }
                    "qwertyuiop".forEach { ch ->
                        val out = if (useUpper) ch.uppercaseChar() else ch
                        KeyCap(out.toString(), keyBg, fg, height = 37.dp, fontSize = 13.sp, weight = 1f) {
                            dispatchKey(PcSpecialKey.CHAR, out)
                        }
                    }
                    val b1 = if (state.shift) '{' else '['
                    val b2 = if (state.shift) '}' else ']'
                    val b3 = if (state.shift) '|' else '\\'
                    KeyCap(b1.toString(), keyBg, fg, height = 37.dp, fontSize = 11.5.sp, weight = 0.85f) {
                        dispatchKey(PcSpecialKey.CHAR, b1)
                    }
                    KeyCap(b2.toString(), keyBg, fg, height = 37.dp, fontSize = 11.5.sp, weight = 0.85f) {
                        dispatchKey(PcSpecialKey.CHAR, b2)
                    }
                    KeyCap(b3.toString(), keyBg, fg, height = 37.dp, fontSize = 11.5.sp, weight = 0.85f) {
                        dispatchKey(PcSpecialKey.CHAR, b3)
                    }
                }

                // Home Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    KeyCap(
                        label = "CAPS",
                        bg = if (state.capsLock) activeBg else specialBg,
                        fg = if (state.capsLock) activeFg else fg,
                        height = 37.dp,
                        fontSize = 9.sp,
                        weight = 1.6f,
                        shape = CircleShape,
                        onClick = onToggleCaps,
                    )
                    "asdfghjkl".forEach { ch ->
                        val out = if (useUpper) ch.uppercaseChar() else ch
                        KeyCap(out.toString(), keyBg, fg, height = 37.dp, fontSize = 13.sp, weight = 1f) {
                            dispatchKey(PcSpecialKey.CHAR, out)
                        }
                    }
                    val semi = if (state.shift) ':' else ';'
                    val quot = if (state.shift) '"' else '\''
                    KeyCap(semi.toString(), keyBg, fg, height = 37.dp, fontSize = 11.5.sp, weight = 0.9f) {
                        dispatchKey(PcSpecialKey.CHAR, semi)
                    }
                    KeyCap(quot.toString(), keyBg, fg, height = 37.dp, fontSize = 11.5.sp, weight = 0.9f) {
                        dispatchKey(PcSpecialKey.CHAR, quot)
                    }
                    KeyCap("↵", activeBg, activeFg, height = 37.dp, fontSize = 15.sp, weight = 1.85f, shape = CircleShape) {
                        dispatchKey(PcSpecialKey.ENTER)
                    }
                }

                // Shift + ZXCV Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    KeyCap(
                        label = "⇧",
                        bg = if (state.shift) activeBg else specialBg,
                        fg = if (state.shift) activeFg else fg,
                        height = 37.dp,
                        fontSize = 14.sp,
                        weight = 1.75f,
                        shape = CircleShape,
                        onClick = onToggleShift,
                    )
                    "zxcvbnm".forEach { ch ->
                        val out = if (useUpper) ch.uppercaseChar() else ch
                        KeyCap(out.toString(), keyBg, fg, height = 37.dp, fontSize = 13.sp, weight = 1f) {
                            dispatchKey(PcSpecialKey.CHAR, out)
                        }
                    }
                    val p1 = if (state.shift) '<' else ','
                    val p2 = if (state.shift) '>' else '.'
                    val p3 = if (state.shift) '?' else '/'
                    KeyCap(p1.toString(), keyBg, fg, height = 37.dp, fontSize = 12.sp, weight = 0.95f) {
                        dispatchKey(PcSpecialKey.CHAR, p1)
                    }
                    KeyCap(p2.toString(), keyBg, fg, height = 37.dp, fontSize = 12.sp, weight = 0.95f) {
                        dispatchKey(PcSpecialKey.CHAR, p2)
                    }
                    KeyCap(p3.toString(), keyBg, fg, height = 37.dp, fontSize = 12.sp, weight = 0.95f) {
                        dispatchKey(PcSpecialKey.CHAR, p3)
                    }
                    KeyCap("↑", specialBg, fg, height = 37.dp, fontSize = 13.sp, weight = 1.15f, shape = CircleShape) {
                        dispatchKey(PcSpecialKey.ARROW_UP)
                    }
                    KeyCap("HM", specialBg, muted, height = 37.dp, fontSize = 8.5.sp, weight = 1f, shape = CircleShape) {
                        dispatchKey(PcSpecialKey.HOME)
                    }
                }

                // Bottom Modifier Row + Space Pill + Arrows
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    KeyCap(
                        label = "CTRL",
                        bg = if (state.ctrl) activeBg else specialBg,
                        fg = if (state.ctrl) activeFg else fg,
                        height = 38.dp,
                        fontSize = 9.sp,
                        weight = 1.3f,
                        shape = CircleShape,
                        onClick = onToggleCtrl,
                    )
                    KeyCap(
                        label = "SYS",
                        bg = if (state.superKey) scheme.tertiaryContainer else specialBg,
                        fg = if (state.superKey) scheme.onTertiaryContainer else fg,
                        height = 38.dp,
                        fontSize = 9.sp,
                        weight = 1.05f,
                        shape = CircleShape,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onKey(PcKeyEvent(PcSpecialKey.SUPER, superKey = true))
                        },
                    )
                    KeyCap(
                        label = "ALT",
                        bg = if (state.alt) activeBg else specialBg,
                        fg = if (state.alt) activeFg else fg,
                        height = 38.dp,
                        fontSize = 9.sp,
                        weight = 1.1f,
                        shape = CircleShape,
                        onClick = onToggleAlt,
                    )
                    KeyCap("space", keyBg, muted, height = 38.dp, fontSize = 11.sp, weight = 3.9f, shape = CircleShape) {
                        dispatchKey(PcSpecialKey.CHAR, ' ')
                    }
                    KeyCap("←", specialBg, fg, height = 38.dp, fontSize = 13.sp, weight = 1.0f, shape = CircleShape) {
                        dispatchKey(PcSpecialKey.ARROW_LEFT)
                    }
                    KeyCap("↓", specialBg, fg, height = 38.dp, fontSize = 13.sp, weight = 1.0f, shape = CircleShape) {
                        dispatchKey(PcSpecialKey.ARROW_DOWN)
                    }
                    KeyCap("→", specialBg, fg, height = 38.dp, fontSize = 13.sp, weight = 1.0f, shape = CircleShape) {
                        dispatchKey(PcSpecialKey.ARROW_RIGHT)
                    }
                    KeyCap("END", specialBg, muted, height = 38.dp, fontSize = 8.5.sp, weight = 1.0f, shape = CircleShape) {
                        dispatchKey(PcSpecialKey.END)
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.KeyCap(
    label: String,
    bg: Color,
    fg: Color,
    height: Dp,
    fontSize: TextUnit,
    weight: Float,
    shape: Shape = RoundedCornerShape(9.dp),
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .weight(weight)
            .height(height)
            .clip(shape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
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
    bg: Color,
    fg: Color,
    height: Dp,
    fontSize: TextUnit,
    shape: Shape = RoundedCornerShape(9.dp),
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontSize = fontSize,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1,
        )
    }
}
