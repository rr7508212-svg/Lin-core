package com.example.ui.desktop

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import com.example.ui.theme.LinCoreMotion
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.automirrored.outlined.KeyboardReturn
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.KeyboardCapslock
import androidx.compose.material.icons.outlined.KeyboardHide
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun PcKeyboardOverlay(
    state: PcKeyboardState,
    shellConfig: ShellConfig,
    activeTargetLabel: String,
    liveInputPreview: String = "",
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
    var symbolsPage by remember { mutableStateOf(false) }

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

    val trayBg = scheme.surfaceContainer
    val keyBg = scheme.surfaceContainerHighest
    val specialBg = scheme.secondaryContainer.copy(alpha = 0.72f)
    val activeBg = scheme.primaryContainer
    val activeFg = scheme.onPrimaryContainer
    val fg = scheme.onSurface
    val muted = scheme.onSurfaceVariant

    AnimatedVisibility(
        visible = state.visible,
        enter = slideInVertically(animationSpec = LinCoreMotion.GentleOffsetSpring) { it / 2 } +
            expandVertically(animationSpec = LinCoreMotion.GentleSizeSpring) +
            fadeIn(animationSpec = LinCoreMotion.QuickFadeIn),
        exit = slideOutVertically(animationSpec = LinCoreMotion.SnappyOffsetSpring) { it / 2 } +
            shrinkVertically(animationSpec = LinCoreMotion.SnappySizeSpring) +
            fadeOut(animationSpec = LinCoreMotion.QuickFadeOut),
        modifier = modifier.fillMaxWidth(),
    ) {
        Surface(
            color = trayBg,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            shadowElevation = 10.dp,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Toolbar: Live target preview + Android KB switch + Hide
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        color = scheme.surfaceContainerLow,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = if (liveInputPreview.isNotEmpty()) {
                                "$activeTargetLabel › $liveInputPreview"
                            } else {
                                "Typing to: $activeTargetLabel"
                            },
                            fontFamily = if (liveInputPreview.isNotEmpty()) JetBrainsMonoFontFamily else InterFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (liveInputPreview.isNotEmpty()) scheme.primary else muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                    Surface(
                        color = specialBg,
                        shape = CircleShape,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onSwitchToAndroidKeyboard)
                            .testTag("pc_keyboard_switch_android"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Outlined.Keyboard, null, tint = fg, modifier = Modifier.size(14.dp))
                            Text("System", fontFamily = InterFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = fg)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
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
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }

                // Scrollable Linux Control & Navigation Strip (roomy tap targets)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ChipKey("ESC", specialBg, fg, width = 46.dp) { dispatchKey(PcSpecialKey.ESCAPE) }
                    ChipKey("TAB", specialBg, fg, width = 48.dp) { dispatchKey(PcSpecialKey.TAB) }
                    ChipKey(
                        label = "CTRL",
                        bg = if (state.ctrl) activeBg else specialBg,
                        fg = if (state.ctrl) activeFg else fg,
                        width = 52.dp,
                        onClick = onToggleCtrl,
                    )
                    ChipKey(
                        label = "ALT",
                        bg = if (state.alt) activeBg else specialBg,
                        fg = if (state.alt) activeFg else fg,
                        width = 46.dp,
                        onClick = onToggleAlt,
                    )
                    ChipKey(
                        label = "SYS",
                        bg = if (state.superKey) scheme.tertiaryContainer else specialBg,
                        fg = if (state.superKey) scheme.onTertiaryContainer else fg,
                        width = 44.dp,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onKey(PcKeyEvent(PcSpecialKey.SUPER, superKey = true))
                        },
                    )
                    ChipKey("^C", scheme.errorContainer.copy(alpha = 0.85f), scheme.onErrorContainer, width = 42.dp) {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onKey(PcKeyEvent(PcSpecialKey.CHAR, char = 'c', ctrl = true))
                    }
                    ChipKey("←", specialBg, fg, width = 38.dp) { dispatchKey(PcSpecialKey.ARROW_LEFT) }
                    ChipKey("↓", specialBg, fg, width = 38.dp) { dispatchKey(PcSpecialKey.ARROW_DOWN) }
                    ChipKey("↑", specialBg, fg, width = 38.dp) { dispatchKey(PcSpecialKey.ARROW_UP) }
                    ChipKey("→", specialBg, fg, width = 38.dp) { dispatchKey(PcSpecialKey.ARROW_RIGHT) }
                    ChipKey(
                        label = if (state.showFunctionRow) "FN ▲" else "FN",
                        bg = if (state.showFunctionRow) activeBg else specialBg,
                        fg = if (state.showFunctionRow) activeFg else fg,
                        width = 48.dp,
                        onClick = onToggleFunctionRow,
                    )
                }

                // Optional Function Row (F1–F12 + Home/End/Del)
                if (state.showFunctionRow) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        ChipKey("HOME", specialBg, muted, width = 50.dp) { dispatchKey(PcSpecialKey.HOME) }
                        ChipKey("END", specialBg, muted, width = 44.dp) { dispatchKey(PcSpecialKey.END) }
                        ChipKey("DEL", scheme.errorContainer.copy(alpha = 0.8f), scheme.onErrorContainer, width = 44.dp) {
                            dispatchKey(PcSpecialKey.DELETE)
                        }
                        val fKeys = listOf(
                            "F1" to PcSpecialKey.F1, "F2" to PcSpecialKey.F2, "F3" to PcSpecialKey.F3,
                            "F4" to PcSpecialKey.F4, "F5" to PcSpecialKey.F5, "F6" to PcSpecialKey.F6,
                            "F7" to PcSpecialKey.F7, "F8" to PcSpecialKey.F8, "F9" to PcSpecialKey.F9,
                            "F10" to PcSpecialKey.F10, "F11" to PcSpecialKey.F11, "F12" to PcSpecialKey.F12,
                        )
                        fKeys.forEach { (label, key) ->
                            ChipKey(label, specialBg, fg, width = 42.dp) { dispatchKey(key) }
                        }
                    }
                }

                if (!symbolsPage) {
                    // Number Row (10 large keys)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        val nums = listOf('1', '2', '3', '4', '5', '6', '7', '8', '9', '0')
                        nums.forEach { ch ->
                            KeyCap(ch.toString(), keyBg, fg, height = 40.dp, fontSize = 15.sp, weight = 1f) {
                                dispatchKey(PcSpecialKey.CHAR, ch)
                            }
                        }
                    }

                    // QWERTY Row 1 (10 spacious keys)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        "qwertyuiop".forEach { ch ->
                            val out = if (useUpper) ch.uppercaseChar() else ch
                            KeyCap(out.toString(), keyBg, fg, height = 46.dp, fontSize = 17.sp, weight = 1f) {
                                dispatchKey(PcSpecialKey.CHAR, out)
                            }
                        }
                    }

                    // ASDF Row 2 (9 spacious centered keys)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        "asdfghjkl".forEach { ch ->
                            val out = if (useUpper) ch.uppercaseChar() else ch
                            KeyCap(out.toString(), keyBg, fg, height = 46.dp, fontSize = 17.sp, weight = 1f) {
                                dispatchKey(PcSpecialKey.CHAR, out)
                            }
                        }
                    }

                    // Shift + ZXCV Row 3 + Backspace
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1.45f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (state.shift || state.capsLock) activeBg else specialBg)
                                .clickable {
                                    if (state.shift) {
                                        onToggleShift()
                                        onToggleCaps()
                                    } else if (state.capsLock) {
                                        onToggleCaps()
                                    } else {
                                        onToggleShift()
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.KeyboardCapslock,
                                contentDescription = "Shift / Caps",
                                tint = if (state.shift || state.capsLock) activeFg else fg,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        "zxcvbnm".forEach { ch ->
                            val out = if (useUpper) ch.uppercaseChar() else ch
                            KeyCap(out.toString(), keyBg, fg, height = 46.dp, fontSize = 17.sp, weight = 1f) {
                                dispatchKey(PcSpecialKey.CHAR, out)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1.45f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(specialBg)
                                .clickable { dispatchKey(PcSpecialKey.BACKSPACE) }
                                .testTag("pc_key_backspace"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Backspace,
                                contentDescription = "Backspace",
                                tint = fg,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                } else {
                    // Dedicated spacious Symbols / Linux Operators page
                    val symRows = listOf(
                        listOf('~', '`', '|', '\\', '/', '-', '_', '=', '+', ':'),
                        listOf('!', '@', '#', '$', '%', '^', '&', '*', '(', ')'),
                        listOf('{', '}', '[', ']', '<', '>', ';', '"', '\'', '?'),
                    )
                    symRows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            row.forEach { ch ->
                                KeyCap(ch.toString(), keyBg, fg, height = 46.dp, fontSize = 17.sp, weight = 1f) {
                                    dispatchKey(PcSpecialKey.CHAR, ch)
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        listOf(",", ".", "--", "&&", "||", "| ", "> ", "~/", "./").forEach { token ->
                            KeyCap(token.trim(), specialBg, fg, height = 44.dp, fontSize = 13.sp, weight = 1f) {
                                token.forEach { ch -> dispatchKey(PcSpecialKey.CHAR, ch) }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1.4f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(specialBg)
                                .clickable { dispatchKey(PcSpecialKey.BACKSPACE) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Backspace, contentDescription = "Backspace", tint = fg, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                // Bottom Action Row: ?123/ABC + , + / + SPACE + - + . + ENTER
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    KeyCap(
                        label = if (symbolsPage) "ABC" else "?123",
                        bg = if (symbolsPage) activeBg else specialBg,
                        fg = if (symbolsPage) activeFg else fg,
                        height = 46.dp,
                        fontSize = 13.sp,
                        weight = 1.45f,
                        shape = CircleShape,
                        onClick = { symbolsPage = !symbolsPage },
                    )
                    KeyCap("/", keyBg, fg, height = 46.dp, fontSize = 17.sp, weight = 0.85f) {
                        dispatchKey(PcSpecialKey.CHAR, '/')
                    }
                    KeyCap("-", keyBg, fg, height = 46.dp, fontSize = 17.sp, weight = 0.85f) {
                        dispatchKey(PcSpecialKey.CHAR, '-')
                    }
                    KeyCap(
                        label = "space",
                        bg = keyBg,
                        fg = muted,
                        height = 46.dp,
                        fontSize = 13.sp,
                        weight = 3.7f,
                        shape = CircleShape,
                        onClick = { dispatchKey(PcSpecialKey.CHAR, ' ') },
                    )
                    KeyCap(".", keyBg, fg, height = 46.dp, fontSize = 17.sp, weight = 0.85f) {
                        dispatchKey(PcSpecialKey.CHAR, '.')
                    }
                    Box(
                        modifier = Modifier
                            .weight(1.7f)
                            .height(46.dp)
                            .clip(CircleShape)
                            .background(activeBg)
                            .clickable { dispatchKey(PcSpecialKey.ENTER) }
                            .testTag("pc_key_enter"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardReturn,
                            contentDescription = "Enter / Run",
                            tint = activeFg,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
            }
        }
    }
}

@Composable
private fun ChipKey(
    label: String,
    bg: Color,
    fg: Color,
    width: Dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(34.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
        )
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
    shape: Shape = RoundedCornerShape(10.dp),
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
