package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.shell.AnsiParser
import com.example.core.shell.LineKind
import com.example.core.shell.ShellMode
import com.example.core.shell.TerminalLine
import com.example.core.shell.TerminalSession
import com.example.data.local.UserPreferences
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TerminalPalette
import com.example.ui.theme.terminalPaletteById
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TerminalScreen(
    sessions: List<TerminalSession>,
    activeSessionId: String?,
    preferences: UserPreferences,
    onSelectSession: (String) -> Unit,
    onNewHostTab: () -> Unit,
    onCloseTab: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onToast: (String) -> Unit,
    onFontSizeChange: ((Float) -> Unit)? = null,
    externalInputText: String? = null,
    onExternalInputTextChange: ((String) -> Unit)? = null,
    androidKeyboardEnabled: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val inputFocusRequester = remember { FocusRequester() }
    val palette = remember(preferences.terminalPaletteId) {
        terminalPaletteById(preferences.terminalPaletteId)
    }
    val activeSession = sessions.firstOrNull { it.id == activeSessionId } ?: sessions.firstOrNull()
    val sessionState = if (activeSession != null) {
        key(activeSession.id) {
            activeSession.state.collectAsStateWithLifecycle().value
        }
    } else {
        null
    }

    var localInputText by rememberSaveable { mutableStateOf("") }
    val inputText = externalInputText ?: localInputText
    fun setInputText(value: String) {
        if (onExternalInputTextChange != null) onExternalInputTextChange(value)
        else localInputText = value
    }

    LaunchedEffect(androidKeyboardEnabled) {
        if (androidKeyboardEnabled) {
            delay(80L)
            runCatching { inputFocusRequester.requestFocus() }
            keyboardController?.show()
        } else {
            keyboardController?.hide()
        }
    }

    var ctrlArmed by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var liveFontSizeSp by remember(preferences.terminalFontSizeSp) {
        mutableFloatStateOf(preferences.terminalFontSizeSp)
    }
    var showZoomBadge by remember { mutableStateOf(false) }
    LaunchedEffect(showZoomBadge, liveFontSizeSp) {
        if (showZoomBadge) {
            delay(1400L)
            showZoomBadge = false
        }
    }
    val listState = rememberLazyListState()
    var viewportWidthPx by remember { mutableIntStateOf(0) }
    var viewportHeightPx by remember { mutableIntStateOf(0) }

    // Debounce viewport resize events, clamp to >= 1x1, and ignore dead sessions
    LaunchedEffect(activeSession?.id, sessionState?.isRunning, viewportWidthPx, viewportHeightPx, liveFontSizeSp) {
        val session = activeSession ?: return@LaunchedEffect
        if (sessionState?.isRunning != true) return@LaunchedEffect
        if (viewportWidthPx <= 0 || viewportHeightPx <= 0) return@LaunchedEffect
        delay(80L)
        val charWidthPx = with(density) { (liveFontSizeSp.coerceIn(9.5f, 22f) * 0.62f).dp.toPx() }.coerceAtLeast(1f)
        val lineHeightPx = with(density) { (liveFontSizeSp.coerceIn(9.5f, 22f) * 1.42f).dp.toPx() }.coerceAtLeast(1f)
        val cols = (viewportWidthPx / charWidthPx).toInt().coerceAtLeast(1)
        val rows = (viewportHeightPx / lineHeightPx).toInt().coerceAtLeast(1)
        session.resize(cols, rows)
    }

    val lineCount = sessionState?.lines?.size ?: 0
    LaunchedEffect(activeSessionId, lineCount, preferences.autoScroll) {
        if (preferences.autoScroll && lineCount > 0) {
            runCatching {
                val total = listState.layoutInfo.totalItemsCount
                if (total > 0) {
                    listState.animateScrollToItem((lineCount - 1).coerceIn(0, total - 1))
                }
            }
        }
    }

    fun submitInput() {
        val session = activeSession ?: return
        val cmd = inputText
        setInputText("")
        if (ctrlArmed && cmd.length == 1) {
            session.sendControlChar(cmd.first())
            ctrlArmed = false
            return
        }
        ctrlArmed = false
        session.sendCommand(cmd)
    }

    val devToolsCmd =
        "apt update && apt install -y curl git gnupg nodejs npm python3 && npm install -g @anthropic-ai/claude-code"

    fun runSetupDevTools() {
        val session = activeSession ?: return
        if (session.mode == ShellMode.HOST_SHELL) {
            session.appendSystemNote(
                "[Setup dev tools] Requires an active Ubuntu/Debian rootfs session (PRoot or Chroot). " +
                    "Open 'Distros & Root' to install/launch one, then tap 'Setup dev tools' again.",
            )
            onToast("Launch a PRoot or Chroot Ubuntu session first")
        } else {
            session.sendCommand(devToolsCmd)
            onToast("Running dev tools setup…")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        // Top Tab Strip & Session Status Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Status pulse dot + brand
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(
                                if (sessionState?.isRunning == true) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.error,
                            ),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "LinCore",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.width(8.dp))
                    if (sessionState != null) {
                        val badgeColor = when (sessionState.mode) {
                            ShellMode.HOST_SHELL -> MaterialTheme.colorScheme.primary
                            ShellMode.CHROOT -> MaterialTheme.colorScheme.secondary
                            ShellMode.PROOT -> MaterialTheme.colorScheme.tertiary
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(badgeColor.copy(alpha = 0.16f))
                                .border(1.dp, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = sessionState.mode.badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                            )
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    IconButton(
                        onClick = onNewHostTab,
                        modifier = Modifier.testTag("terminal_new_tab_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = stringResource(R.string.action_new_tab),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("terminal_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.action_settings),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("terminal_overflow_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = "Terminal actions",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_copy_output)) },
                                leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                                onClick = {
                                    menuExpanded = false
                                    val text = activeSession?.getPlainTranscript().orEmpty()
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("LinCore Output", text))
                                    onToast("Copied terminal transcript")
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_clear)) },
                                leadingIcon = { Icon(Icons.Outlined.DeleteSweep, null) },
                                onClick = {
                                    menuExpanded = false
                                    activeSession?.clear()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_interrupt)) },
                                leadingIcon = { Icon(Icons.Outlined.StopCircle, null) },
                                onClick = {
                                    menuExpanded = false
                                    activeSession?.sendInterrupt()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Setup dev tools") },
                                leadingIcon = { Icon(Icons.Outlined.Build, null) },
                                onClick = {
                                    menuExpanded = false
                                    runSetupDevTools()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_restart_session)) },
                                leadingIcon = { Icon(Icons.Outlined.Refresh, null) },
                                onClick = {
                                    menuExpanded = false
                                    activeSession?.restart(showBanner = true)
                                },
                            )
                        }
                    }
                }

                // Multi-session tabs row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    sessions.forEach { session ->
                        val sState by session.state.collectAsStateWithLifecycle()
                        val selected = session.id == activeSession?.id
                        val bg = if (selected) palette.background else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        val border = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.outlineVariant
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                                .background(bg)
                                .border(1.dp, border, RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                                .clickable { onSelectSession(session.id) }
                                .padding(start = 12.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = sState.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (sState.osPid != null) {
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = ":${sState.osPid}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.muted,
                                )
                            }
                            if (sessions.size > 1) {
                                IconButton(
                                    onClick = { onCloseTab(session.id) },
                                    modifier = Modifier.testTag("close_tab_${sState.title}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.action_close_tab),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            } else {
                                Spacer(Modifier.width(8.dp))
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        // Scrollable terminal output viewport (pinch or Ctrl+wheel zooms font size)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(palette.background)
                .onSizeChanged { size ->
                    viewportWidthPx = size.width.coerceAtLeast(0)
                    viewportHeightPx = size.height.coerceAtLeast(0)
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        var didPinch = false
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            if (event.type == PointerEventType.Scroll && event.keyboardModifiers.isCtrlPressed) {
                                val dy = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                                if (dy != 0f) {
                                    val next = (liveFontSizeSp - dy * 0.8f).coerceIn(9.5f, 22f)
                                    liveFontSizeSp = next
                                    showZoomBadge = true
                                    onFontSizeChange?.invoke(next)
                                    event.changes.forEach { it.consume() }
                                }
                                if (event.changes.none { it.pressed }) break
                                continue
                            }
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.size >= 2) {
                                val zoom = event.calculateZoom()
                                if (kotlin.math.abs(zoom - 1f) > 0.008f) {
                                    didPinch = true
                                    liveFontSizeSp = (liveFontSizeSp * zoom).coerceIn(9.5f, 22f)
                                    showZoomBadge = true
                                    event.changes.forEach { it.consume() }
                                }
                            }
                            if (pressed.isEmpty()) {
                                if (didPinch) {
                                    onFontSizeChange?.invoke(liveFontSizeSp)
                                }
                                break
                            }
                        }
                    }
                },
        ) {
            SelectionContainer {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("terminal_output_list"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(
                        items = sessionState?.lines.orEmpty(),
                        key = { it.id },
                    ) { line ->
                        TerminalLineView(
                            line = line,
                            palette = palette,
                            fontSizeSp = liveFontSizeSp,
                        )
                    }
                }
            }

            // Transient font-size pill while pinching
            androidx.compose.animation.AnimatedVisibility(
                visible = showZoomBadge,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = String.format(java.util.Locale.US, "%.1f sp", liveFontSizeSp),
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }

            // Subtle PID / exit status chip pinned bottom-right above input
            if (sessionState != null && sessionState.lastExitCode != null && sessionState.lastExitCode != 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "exit ${sessionState.lastExitCode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }

        // Extra Terminal Control Keys Row
        AnimatedVisibility(visible = preferences.showExtraKeysBar) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ExtraKeyChip(
                    label = "TAB",
                    palette = palette,
                    testTag = "key_tab",
                    onClick = {
                        activeSession?.let { setInputText(it.tabComplete(inputText)) }
                    },
                )
                ExtraKeyChip(
                    label = "CTRL",
                    palette = palette,
                    active = ctrlArmed,
                    testTag = "key_ctrl",
                    onClick = { ctrlArmed = !ctrlArmed },
                )
                ExtraKeyChip(
                    label = "^C",
                    palette = palette,
                    accent = true,
                    testTag = "key_sigint",
                    onClick = {
                        ctrlArmed = false
                        activeSession?.sendInterrupt()
                    },
                )
                ExtraKeyChip(
                    label = "↑",
                    palette = palette,
                    testTag = "key_up",
                    onClick = {
                        activeSession?.navigateHistoryUp()?.let { setInputText(it) }
                    },
                )
                ExtraKeyChip(
                    label = "↓",
                    palette = palette,
                    testTag = "key_down",
                    onClick = {
                        activeSession?.let { setInputText(it.navigateHistoryDown()) }
                    },
                )
                listOf("/", "-", "|", "~", "$", "*", "&", ">").forEach { symbol ->
                    ExtraKeyChip(
                        label = symbol,
                        palette = palette,
                        testTag = "key_sym_${symbol.hashCode()}",
                        onClick = { setInputText(inputText + symbol) },
                    )
                }
                ExtraKeyChip(
                    label = "CLR",
                    palette = palette,
                    testTag = "key_clear",
                    onClick = { activeSession?.clear() },
                )
                ExtraKeyChip(
                    label = "Setup dev tools",
                    palette = palette,
                    active = activeSession?.mode != ShellMode.HOST_SHELL,
                    testTag = "setup_dev_tools_button",
                    onClick = { runSetupDevTools() },
                )
            }
        }

        // Live Command Prompt Input Bar
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface)
                .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val shortCwd = remember(sessionState?.cwd) {
                val raw = sessionState?.cwd ?: "~"
                if (raw.contains("/files/home")) raw.substringAfter("/files/home").ifBlank { "/" }.let { if (it == "/") "~" else "~$it" }
                else raw.takeLast(18)
            }
            Text(
                text = if (ctrlArmed) "^" else "$shortCwd \$",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = (preferences.terminalFontSizeSp).sp,
                color = if (ctrlArmed) MaterialTheme.colorScheme.tertiary else palette.promptSymbol,
                maxLines = 1,
            )
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (inputText.isEmpty()) {
                    Text(
                        text = if (sessionState?.isRunning == true) "Enter Linux command…" else "Session stopped — tap send to restart",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = preferences.terminalFontSizeSp.sp,
                        color = palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                InterceptPlatformTextInput(
                    interceptor = { request, nextHandler ->
                        if (androidKeyboardEnabled) nextHandler.startInputMethod(request)
                        else awaitCancellation()
                    },
                ) {
                    BasicTextField(
                        value = inputText,
                        onValueChange = { setInputText(it) },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = preferences.terminalFontSizeSp.sp,
                            color = palette.foreground,
                        ),
                        cursorBrush = SolidColor(palette.promptSymbol),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Send,
                        ),
                        keyboardActions = KeyboardActions(onSend = { submitInput() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(inputFocusRequester)
                            .padding(vertical = 10.dp)
                            .testTag("terminal_command_input"),
                    )
                }
            }
            IconButton(
                onClick = { submitInput() },
                modifier = Modifier.testTag("terminal_send_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Run command",
                    tint = palette.promptSymbol,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun TerminalLineView(
    line: TerminalLine,
    palette: TerminalPalette,
    fontSizeSp: Float,
) {
    val lineHeightSp = (fontSizeSp * 1.42f).sp
    when (line.kind) {
        LineKind.COMMAND -> {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = palette.promptUser, fontWeight = FontWeight.SemiBold)) {
                        append(line.promptPrefix)
                    }
                    withStyle(SpanStyle(color = palette.foreground, fontWeight = FontWeight.Medium)) {
                        append(line.text)
                    }
                },
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = fontSizeSp.sp,
                lineHeight = lineHeightSp,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        LineKind.STDERR -> {
            val annotated = remember(line.text, palette.id) {
                AnsiParser.parse(line.text, palette, defaultColor = palette.stderr)
            }
            Text(
                text = annotated,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = fontSizeSp.sp,
                lineHeight = lineHeightSp,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        LineKind.SYSTEM -> {
            Text(
                text = line.text,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = (fontSizeSp - 0.5f).coerceAtLeast(9f).sp,
                lineHeight = lineHeightSp,
                color = palette.muted,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        LineKind.BANNER, LineKind.STDOUT -> {
            val annotated = remember(line.text, palette.id) {
                AnsiParser.parse(line.text, palette, defaultColor = palette.foreground)
            }
            Text(
                text = annotated,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = fontSizeSp.sp,
                lineHeight = lineHeightSp,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ExtraKeyChip(
    label: String,
    palette: TerminalPalette,
    active: Boolean = false,
    accent: Boolean = false,
    testTag: String,
    onClick: () -> Unit,
) {
    val bg = when {
        active -> palette.promptSymbol.copy(alpha = 0.25f)
        accent -> palette.stderr.copy(alpha = 0.16f)
        else -> palette.background
    }
    val fg = when {
        active -> palette.promptSymbol
        accent -> palette.stderr
        else -> palette.foreground
    }
    val border = when {
        active -> palette.promptSymbol
        accent -> palette.stderr.copy(alpha = 0.4f)
        else -> palette.muted.copy(alpha = 0.25f)
    }
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
        )
    }
}
