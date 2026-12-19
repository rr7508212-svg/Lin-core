package com.example.ui.desktop

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.key
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.root.RootStatus
import com.example.core.shellconfig.ShellConfig
import com.example.core.winapps.PeInspector
import com.example.ui.screens.DistrosScreen
import com.example.ui.screens.FilesScreen
import com.example.ui.screens.KernelScreen
import com.example.ui.screens.ProHubScreen
import com.example.ui.screens.RemoteSshScreen
import com.example.ui.screens.SettingsSheet
import com.example.ui.screens.TerminalScreen
import com.example.ui.screens.WinAppsScreen
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LinCoreMotion
import com.example.ui.theme.springPressScale
import com.example.ui.viewmodel.LinCoreViewModel
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun DesktopShell(
    viewModel: LinCoreViewModel,
    onPowerOffRemoveTask: () -> Unit,
) {
    val boot by viewModel.bootState.collectAsStateWithLifecycle()
    val shellConfig by viewModel.shellConfig.collectAsStateWithLifecycle()
    val windows by viewModel.windows.collectAsStateWithLifecycle()
    val activeWorkspace by viewModel.activeWorkspace.collectAsStateWithLifecycle()
    val workspaceCount by viewModel.workspaceCount.collectAsStateWithLifecycle()
    val focusedWindowId by viewModel.focusedWindowId.collectAsStateWithLifecycle()
    val launcherOpen by viewModel.launcherOpen.collectAsStateWithLifecycle()
    val powerMenuOpen by viewModel.powerMenuOpen.collectAsStateWithLifecycle()
    val settingsOpen by viewModel.settingsOpen.collectAsStateWithLifecycle()
    val pcKeyboardState by viewModel.pcKeyboardState.collectAsStateWithLifecycle()
    val androidKeyboardEnabled by viewModel.androidKeyboardEnabled.collectAsStateWithLifecycle()
    val terminalInputText by viewModel.terminalInputText.collectAsStateWithLifecycle()
    val kernelSnapshot by viewModel.kernelSnapshot.collectAsStateWithLifecycle()
    val powerTelemetry by viewModel.powerTelemetry.collectAsStateWithLifecycle()
    val rootReport by viewModel.rootReport.collectAsStateWithLifecycle()
    val completedRootSteps by viewModel.completedRootSteps.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val activeSessionId by viewModel.activeSessionId.collectAsStateWithLifecycle()
    val installedDistros by viewModel.installedDistros.collectAsStateWithLifecycle()
    val installState by viewModel.installState.collectAsStateWithLifecycle()
    val fileBrowserState by viewModel.fileBrowserState.collectAsStateWithLifecycle()
    val browserTabs by viewModel.browserTabs.collectAsStateWithLifecycle()
    val activeBrowserTabId by viewModel.activeBrowserTabId.collectAsStateWithLifecycle()
    val browserDesktopMode by viewModel.browserDesktopMode.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val snippets by viewModel.snippets.collectAsStateWithLifecycle()
    val activeSettingsCategory by viewModel.activeSettingsCategory.collectAsStateWithLifecycle()
    val settingsOpenToken by viewModel.settingsOpenToken.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
    val windowsFiles by viewModel.windowsFiles.collectAsStateWithLifecycle()
    val windowsDownloadState by viewModel.windowsDownloadState.collectAsStateWithLifecycle()
    val windowsRunners by viewModel.windowsRunners.collectAsStateWithLifecycle()
    val remoteHosts by viewModel.remoteHosts.collectAsStateWithLifecycle()
    val probingHostIds by viewModel.probingHostIds.collectAsStateWithLifecycle()
    val uiStudioDraftJson by viewModel.uiStudioDraftJson.collectAsStateWithLifecycle()
    val designDocument by viewModel.designDocument.collectAsStateWithLifecycle()
    val designCanUndo by viewModel.designCanUndo.collectAsStateWithLifecycle()
    val designCanRedo by viewModel.designCanRedo.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Live system clock
    var clockText by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            clockText = fmt.format(Date())
            delay(15_000L)
        }
    }

    if (boot.isBooting) {
        BootSequenceScreen(boot = boot, modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing))
        return
    }

    val visibleWindows = remember(windows, activeWorkspace) {
        windows.filter { it.workspace == activeWorkspace && !it.isMinimized }.sortedBy { it.zOrder }
    }
    val focusedAppLabel = remember(windows, focusedWindowId) {
        windows.firstOrNull { it.id == focusedWindowId }?.title ?: "Desktop"
    }

    var contextMenu by remember { mutableStateOf<ContextMenuRequest?>(null) }
    var lastIconMenuMs by remember { mutableStateOf(0L) }
    var showDockEditor by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var canvasOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var desktopZoom by remember { mutableFloatStateOf(1f) }
    val desktopGridState = rememberLazyGridState()
    val desktopScope = rememberCoroutineScope()
    // Plain non-observable HashMap so onGloballyPositioned bounds writes never trigger recompositions.
    val iconBoundsInCanvas = remember { HashMap<String, Rect>() }
    var selectedAppIds by remember { mutableStateOf(emptySet<String>()) }
    var marqueeStart by remember { mutableStateOf<Offset?>(null) }
    var marqueeCurrent by remember { mutableStateOf<Offset?>(null) }

    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(androidKeyboardEnabled) {
        if (!androidKeyboardEnabled) {
            keyboardController?.hide()
        }
    }

    // Intercept phone Back gesture: dismiss overlays first, then close focused software window
    // instead of exiting the whole LinCore app while windows are open.
    BackHandler(
        enabled = contextMenu != null ||
            showDockEditor ||
            showNewFileDialog ||
            showNewFolderDialog ||
            launcherOpen ||
            pcKeyboardState.visible ||
            androidKeyboardEnabled ||
            settingsOpen ||
            powerMenuOpen ||
            visibleWindows.isNotEmpty(),
    ) {
        when {
            contextMenu != null -> contextMenu = null
            showNewFileDialog -> showNewFileDialog = false
            showNewFolderDialog -> showNewFolderDialog = false
            showDockEditor -> showDockEditor = false
            launcherOpen -> viewModel.toggleLauncher()
            pcKeyboardState.visible -> viewModel.hidePcKeyboard()
            androidKeyboardEnabled -> viewModel.disableAndroidKeyboard()
            settingsOpen -> viewModel.setSettingsOpen(false)
            powerMenuOpen -> viewModel.setPowerMenuOpen(false)
            visibleWindows.isNotEmpty() -> {
                val target = visibleWindows.firstOrNull { it.id == focusedWindowId } ?: visibleWindows.last()
                viewModel.closeWindow(target.id)
                viewModel.showToast("Closed ${target.title}")
            }
        }
    }

    val panelAtTop = shellConfig.panelPosition == "top"
    // Bind default Material preset to live Android 12+ Material You dynamic color scheme;
    // honor explicit custom hex tokens when the user edits shell.json or picks Classic Light.
    val scheme = MaterialTheme.colorScheme
    val useDynamicM3 = shellConfig.presetId == "workstation"
    val effectiveShellBg = if (useDynamicM3) scheme.background else shellConfig.bgColor
    val effectivePanelBg = if (useDynamicM3) scheme.surfaceContainer else shellConfig.panelBgColor
    val effectiveWindowBg = if (useDynamicM3) scheme.surfaceContainerLow else shellConfig.windowBgColor
    val effectiveTitleBarBg = if (useDynamicM3) scheme.surfaceContainer else shellConfig.titleBarColor
    val effectiveAccent = if (useDynamicM3) scheme.primary else shellConfig.accentColor
    val effectiveAccentContainer = if (useDynamicM3) scheme.primaryContainer else shellConfig.accentColor.copy(alpha = 0.2f)
    val effectiveOnAccentContainer = if (useDynamicM3) scheme.onPrimaryContainer else shellConfig.accentColor
    val effectiveSecondary = if (useDynamicM3) scheme.secondary else shellConfig.secondaryColor
    val effectiveDanger = if (useDynamicM3) scheme.error else shellConfig.dangerColor
    val effectiveText = if (useDynamicM3) scheme.onSurface else shellConfig.textColor
    val effectiveMuted = if (useDynamicM3) scheme.onSurfaceVariant else shellConfig.mutedColor
    val effectiveBorder = if (useDynamicM3) scheme.outlineVariant else shellConfig.borderColor

    val openDesktopContextMenu: (Offset) -> Unit = { pos ->
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastIconMenuMs >= 300L) {
        val selectedApps = DesktopAppType.entries.filter { it.id in selectedAppIds }
        contextMenu = ContextMenuRequest(
            title = if (selectedApps.isNotEmpty()) "${selectedApps.size} selected" else "Desktop",
            subtitle = "Hold for right-click menu",
            anchorInCanvasPx = pos,
            entries = buildList {
                if (selectedApps.isNotEmpty()) {
                    add(ContextMenuEntry("Open selected (${selectedApps.size})", Icons.Outlined.OpenInNew) {
                        selectedApps.forEach { viewModel.openApp(it) }
                        selectedAppIds = emptySet()
                    })
                    add(ContextMenuEntry("Add selected to Dock", Icons.Outlined.PushPin) {
                        selectedApps.forEach { viewModel.addDockApp(it) }
                        selectedAppIds = emptySet()
                    })
                    add(ContextMenuEntry("Clear selection", Icons.Outlined.Close) {
                        selectedAppIds = emptySet()
                    })
                }
                add(ContextMenuEntry("New File…", Icons.Outlined.NoteAdd) { showNewFileDialog = true })
                add(ContextMenuEntry("New Folder…", Icons.Outlined.CreateNewFolder) { showNewFolderDialog = true })
                add(ContextMenuEntry("Open Terminal", Icons.Outlined.Terminal) { viewModel.openApp(DesktopAppType.TERMINAL) })
                add(ContextMenuEntry("Remote & SSH Hosts", Icons.Outlined.OpenInNew) { viewModel.openApp(DesktopAppType.REMOTE_SSH) })
                add(ContextMenuEntry("Open Windows Apps", Icons.Outlined.OpenInNew) { viewModel.openApp(DesktopAppType.WIN_APPS) })
                add(ContextMenuEntry("Pro Studio & Workflows", Icons.Outlined.OpenInNew) { viewModel.openApp(DesktopAppType.PRO_HUB) })
                add(ContextMenuEntry("Tile Open Windows", Icons.Outlined.CropSquare) { viewModel.tileVisibleWindows() })
                add(ContextMenuEntry("Open Firefox", Icons.Outlined.OpenInNew) { viewModel.openApp(DesktopAppType.BROWSER) })
                add(ContextMenuEntry("Open Files", Icons.Outlined.FolderOpen) { viewModel.openApp(DesktopAppType.FILES) })
                if (abs(desktopZoom - 1f) > 0.01f) {
                    add(ContextMenuEntry("Reset zoom (${(desktopZoom * 100).roundToInt()}% → 100%)", Icons.Outlined.ZoomIn) { desktopZoom = 1f })
                }
                add(ContextMenuEntry("Customize Dock Shortcuts", Icons.Outlined.Tune) { showDockEditor = true })
                add(ContextMenuEntry("Add Workspace", Icons.Outlined.Add) { viewModel.addWorkspace() })
                add(ContextMenuEntry("Toggle PC Keyboard", Icons.Outlined.Keyboard) { viewModel.togglePcKeyboard() })
                add(ContextMenuEntry("Display & Wallpaper", Icons.Outlined.Palette) { viewModel.openSettingsCategory(LinuxSettingsCategory.DISPLAYS) })
                add(ContextMenuEntry("System Settings", Icons.Outlined.Settings) { viewModel.openSettingsList() })
                add(ContextMenuEntry("Power Options", Icons.Outlined.PowerSettingsNew, destructive = true) { viewModel.setPowerMenuOpen(true) })
            },
        )
        }
    }

    val openAppContextMenu: (DesktopAppType, Offset, Boolean) -> Unit = { app, pos, fromDock ->
        lastIconMenuMs = android.os.SystemClock.uptimeMillis()
        val runningWin = windows.firstOrNull { it.appType == app && it.workspace == activeWorkspace }
        val isPinned = app.id in preferences.dockAppIds
        val inMultiSelection = app.id in selectedAppIds && selectedAppIds.size > 1
        contextMenu = ContextMenuRequest(
            title = if (inMultiSelection) "${selectedAppIds.size} apps selected" else app.label,
            subtitle = if (runningWin != null) "Running · Workspace $activeWorkspace" else "Application",
            anchorInCanvasPx = pos,
            entries = buildList {
                if (inMultiSelection) {
                    val selectedApps = DesktopAppType.entries.filter { it.id in selectedAppIds }
                    add(ContextMenuEntry("Open all selected", Icons.Outlined.OpenInNew) {
                        selectedApps.forEach { viewModel.openApp(it) }
                        selectedAppIds = emptySet()
                    })
                    add(ContextMenuEntry("Add all to Dock", Icons.Outlined.PushPin) {
                        selectedApps.forEach { viewModel.addDockApp(it) }
                        selectedAppIds = emptySet()
                    })
                    add(ContextMenuEntry("Clear selection", Icons.Outlined.Close) {
                        selectedAppIds = emptySet()
                    })
                } else {
                    add(ContextMenuEntry("Open", Icons.Outlined.OpenInNew) { viewModel.openApp(app) })
                }
                if (runningWin != null) {
                    add(ContextMenuEntry("Minimize", Icons.Outlined.Remove) { viewModel.minimizeWindow(runningWin.id) })
                    add(ContextMenuEntry("Close window", Icons.Outlined.Close, destructive = true) {
                        viewModel.closeWindow(runningWin.id)
                        viewModel.showToast("Closed ${app.label}")
                    })
                }
                if (isPinned) {
                    add(ContextMenuEntry("Remove from Dock", Icons.Outlined.DeleteOutline) { viewModel.removeDockApp(app) })
                } else {
                    add(ContextMenuEntry("Add to Dock", Icons.Outlined.PushPin) { viewModel.addDockApp(app) })
                }
                if (fromDock) {
                    add(ContextMenuEntry("Manage Dock Shortcuts", Icons.Outlined.Tune) { showDockEditor = true })
                }
                add(ContextMenuEntry("Settings", Icons.Outlined.Settings) { viewModel.openSettingsCategory(LinuxSettingsCategory.APPS) })
            },
        )
    }

    val rootInsets = if (preferences.hideStatusBar) {
        WindowInsets.navigationBars.union(WindowInsets.displayCutout)
    } else {
        WindowInsets.safeDrawing
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(effectiveShellBg)
            .windowInsetsPadding(rootInsets)
            .imePadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (panelAtTop) {
                DesktopPanel(
                    shellConfig = shellConfig,
                    panelBg = effectivePanelBg,
                    windowBg = effectiveWindowBg,
                    accent = effectiveAccent,
                    accentContainer = effectiveAccentContainer,
                    onAccentContainer = effectiveOnAccentContainer,
                    secondary = effectiveSecondary,
                    danger = effectiveDanger,
                    textColor = effectiveText,
                    mutedColor = effectiveMuted,
                    windows = windows.filter { it.workspace == activeWorkspace },
                    focusedWindowId = focusedWindowId,
                    activeWorkspace = activeWorkspace,
                    workspaceCount = workspaceCount,
                    isRootActive = rootReport?.status == RootStatus.ROOT_ACTIVE,
                    ramPercent = (kernelSnapshot.memUsedFraction * 100).toInt(),
                    powerBadge = if (powerTelemetry.thermalGuardActive) "Cool" else powerTelemetry.selectedMode.shortLabel,
                    powerHot = powerTelemetry.thermalGuardActive,
                    clockText = clockText,
                    pcKeyboardVisible = pcKeyboardState.visible || androidKeyboardEnabled,
                    onToggleLauncher = viewModel::toggleLauncher,
                    onSelectWindow = viewModel::focusWindow,
                    onSelectWorkspace = viewModel::switchWorkspace,
                    onAddWorkspace = viewModel::addWorkspace,
                    onRemoveWorkspace = viewModel::removeWorkspace,
                    onOpenPowerMonitor = { viewModel.openApp(DesktopAppType.MONITOR) },
                    onToggleKeyboard = viewModel::togglePcKeyboard,
                    onOpenPower = { viewModel.setPowerMenuOpen(true) },
                )
            }

            // Desktop Canvas + Floating Windows
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned {
                        val origin = it.positionInRoot()
                        if (origin != canvasOriginInRoot) canvasOriginInRoot = origin
                    },
            ) {
                val density = LocalDensity.current
                val canvasWidthPx = with(density) { maxWidth.toPx() }
                val canvasHeightPx = with(density) { maxHeight.toPx() }

                // Dedicated desktop background + icon surface behind floating windows so
                // windows receive completely untouched touch/pinch/scroll gestures.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .desktopPointerGestures(
                            key = "desktop_canvas",
                            onLeftClick = {
                                if (launcherOpen) viewModel.toggleLauncher()
                                contextMenu = null
                                selectedAppIds = emptySet()
                            },
                            onRightClick = openDesktopContextMenu,
                            allowLongPress = true,
                            allowTwoFingerTap = false,
                        )
                        // Single-finger drag = marquee box select; Two-finger pinch = zoom;
                        // Two-finger parallel drag = scroll; Hardware wheel = scroll (Ctrl+wheel = zoom).
                        .pointerInput(Unit) {
                            val touchSlop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                val firstDown = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                val startPos = firstDown.position
                                var isDraggingMarquee = false
                                var isMultiTouch = false

                                while (true) {
                                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                    if (event.type == PointerEventType.Scroll) {
                                        val delta = event.changes.firstOrNull()?.scrollDelta ?: Offset.Zero
                                        if (delta != Offset.Zero) {
                                            if (event.keyboardModifiers.isCtrlPressed) {
                                                desktopZoom = (desktopZoom * (1f - delta.y * 0.1f)).coerceIn(0.75f, 1.60f)
                                            } else {
                                                desktopScope.launch { desktopGridState.scrollBy(delta.y * 64f) }
                                            }
                                            event.changes.forEach { it.consume() }
                                        }
                                        if (event.changes.none { it.pressed }) break
                                        continue
                                    }

                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.size >= 2) {
                                        if (isDraggingMarquee) {
                                            isDraggingMarquee = false
                                            marqueeStart = null
                                            marqueeCurrent = null
                                        }
                                        isMultiTouch = true
                                        val zoomChange = event.calculateZoom()
                                        val pan = event.calculatePan()
                                        if (abs(zoomChange - 1f) > 0.005f) {
                                            desktopZoom = (desktopZoom * zoomChange).coerceIn(0.75f, 1.60f)
                                            event.changes.forEach { it.consume() }
                                        }
                                        if (abs(pan.y) > 0.5f) {
                                            desktopScope.launch { desktopGridState.scrollBy(-pan.y) }
                                            event.changes.forEach { it.consume() }
                                        }
                                    } else if (!isMultiTouch && pressed.size == 1) {
                                        val current = pressed.first()
                                        val dist = (current.position - startPos).getDistance()
                                        if (!isDraggingMarquee && dist > touchSlop * 1.5f) {
                                            isDraggingMarquee = true
                                            marqueeStart = startPos
                                            contextMenu = null
                                            if (launcherOpen) viewModel.toggleLauncher()
                                        }
                                        if (isDraggingMarquee) {
                                            marqueeCurrent = current.position
                                            current.consume()
                                            val s = marqueeStart ?: startPos
                                            val e = current.position
                                            val rect = Rect(
                                                left = min(s.x, e.x),
                                                top = min(s.y, e.y),
                                                right = max(s.x, e.x),
                                                bottom = max(s.y, e.y),
                                            )
                                            selectedAppIds = iconBoundsInCanvas
                                                .filterValues { bounds -> bounds.overlaps(rect) }
                                                .keys
                                                .toSet()
                                        }
                                    }

                                    if (pressed.isEmpty()) {
                                        marqueeStart = null
                                        marqueeCurrent = null
                                        break
                                    }
                                }
                            }
                        },
                ) {
                    Image(
                        painter = painterResource(R.drawable.wallpaper_lincore_desktop_1797644291916),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(effectiveShellBg.copy(alpha = shellConfig.wallpaperDimAlpha)),
                    )

                    // Desktop Icons Grid: tap=open, hold=right-click, drag=marquee select,
                    // two-finger drag=scroll, pinch=zoom.
                    if (shellConfig.showDesktopIcons) {
                        val minTileDp = (92f * desktopZoom).coerceIn(62f, 168f).dp
                        val iconBoxDp = (54f * desktopZoom).coerceIn(38f, 86f).dp
                        val iconGlyphDp = (26f * desktopZoom).coerceIn(18f, 40f).dp
                        val labelSp = (11.5f * desktopZoom).coerceIn(9.5f, 16.5f).sp
                        val gridSpacingDp = (16f * desktopZoom).coerceIn(8f, 28f).dp
                        LazyVerticalGrid(
                            state = desktopGridState,
                            userScrollEnabled = false,
                            columns = GridCells.Adaptive(minSize = minTileDp),
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(gridSpacingDp),
                            horizontalArrangement = Arrangement.spacedBy((10f * desktopZoom).coerceIn(6f, 20f).dp),
                        ) {
                            items(DesktopAppType.entries, key = { it.id }) { app ->
                                val isSelected = app.id in selectedAppIds
                                val tileBg by animateColorAsState(
                                    targetValue = if (isSelected) effectiveAccentContainer.copy(alpha = 0.48f) else Color.Transparent,
                                    animationSpec = LinCoreMotion.ColorSpring,
                                    label = "icon_bg_${app.id}",
                                )
                                val tileBorder by animateColorAsState(
                                    targetValue = if (isSelected) effectiveAccent else Color.Transparent,
                                    animationSpec = LinCoreMotion.ColorSpring,
                                    label = "icon_border_${app.id}",
                                )
                                val labelBg by animateColorAsState(
                                    targetValue = if (isSelected) effectiveAccent else effectiveShellBg.copy(alpha = 0.56f),
                                    animationSpec = LinCoreMotion.ColorSpring,
                                    label = "icon_label_bg_${app.id}",
                                )
                                val selectScale by animateFloatAsState(
                                    targetValue = if (isSelected) 1.04f else 1f,
                                    animationSpec = LinCoreMotion.SnappySpring,
                                    label = "icon_sel_scale_${app.id}",
                                )
                                Column(
                                    modifier = Modifier
                                        .onGloballyPositioned { coords ->
                                            val topLeft = coords.positionInRoot() - canvasOriginInRoot
                                            iconBoundsInCanvas[app.id] = Rect(
                                                offset = topLeft,
                                                size = Size(coords.size.width.toFloat(), coords.size.height.toFloat()),
                                            )
                                        }
                                        .graphicsLayer {
                                            scaleX = selectScale
                                            scaleY = selectScale
                                        }
                                        .springPressScale(pressedScale = 0.91f, key = "desk_press_${app.id}")
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(tileBg)
                                        .border(
                                            width = if (isSelected) 1.5.dp else 0.dp,
                                            color = tileBorder,
                                            shape = RoundedCornerShape(20.dp),
                                        )
                                        .desktopPointerGestures(
                                            key = "desktop_icon_${app.id}",
                                            onLeftClick = {
                                                selectedAppIds = emptySet()
                                                viewModel.openApp(app)
                                            },
                                            onRightClick = { pos -> openAppContextMenu(app, pos, false) },
                                            allowLongPress = true,
                                            allowTwoFingerTap = false,
                                        )
                                        .padding(vertical = 10.dp, horizontal = 6.dp)
                                        .testTag("desktop_icon_${app.id}"),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Surface(
                                        color = effectivePanelBg.copy(alpha = 0.92f),
                                        shape = RoundedCornerShape((18f * desktopZoom).coerceIn(12f, 26f).dp),
                                        shadowElevation = 3.dp,
                                        tonalElevation = 4.dp,
                                        modifier = Modifier.size(iconBoxDp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = app.icon(),
                                                contentDescription = app.label,
                                                tint = effectiveAccent,
                                                modifier = Modifier.size(iconGlyphDp),
                                            )
                                        }
                                    }
                                    Surface(
                                        color = labelBg,
                                        shape = CircleShape,
                                    ) {
                                        Text(
                                            text = app.shortLabel,
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = labelSp,
                                            color = if (isSelected) scheme.onPrimary else effectiveText,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Live Marquee Click-and-Drag Selection Rectangle
                    val mStart = marqueeStart
                    val mCurrent = marqueeCurrent
                    if (mStart != null && mCurrent != null) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val topLeft = Offset(min(mStart.x, mCurrent.x), min(mStart.y, mCurrent.y))
                            val rectSize = Size(abs(mCurrent.x - mStart.x), abs(mCurrent.y - mStart.y))
                            drawRoundRect(
                                color = effectiveAccent.copy(alpha = 0.18f),
                                topLeft = topLeft,
                                size = rectSize,
                                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                            )
                            drawRoundRect(
                                color = effectiveAccent.copy(alpha = 0.9f),
                                topLeft = topLeft,
                                size = rectSize,
                                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                                style = Stroke(width = 1.5.dp.toPx()),
                            )
                        }
                    }

                    // Pinch Zoom Reset Pill (shown when desktop zoom != 100%)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = abs(desktopZoom - 1f) > 0.01f,
                        enter = fadeIn(LinCoreMotion.QuickFadeIn) +
                            scaleIn(initialScale = 0.88f, animationSpec = LinCoreMotion.SnappySpring) +
                            slideInVertically(LinCoreMotion.SnappyOffsetSpring) { -it / 2 },
                        exit = fadeOut(LinCoreMotion.QuickFadeOut) +
                            scaleOut(targetScale = 0.90f, animationSpec = LinCoreMotion.QuickFadeOut) +
                            slideOutVertically(LinCoreMotion.SnappyOffsetSpring) { -it / 2 },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp),
                    ) {
                        Surface(
                            color = effectivePanelBg.copy(alpha = 0.94f),
                            shape = CircleShape,
                            shadowElevation = 6.dp,
                            tonalElevation = 6.dp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { desktopZoom = 1f }
                                .testTag("desktop_zoom_reset_pill"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ZoomIn,
                                    contentDescription = "Reset desktop zoom",
                                    tint = effectiveAccent,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "${(desktopZoom * 100).roundToInt()}% · Reset",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                    color = effectiveText,
                                )
                            }
                        }
                    }

                    // Selection Action Bar when 1+ desktop icons are marquee-selected
                    androidx.compose.animation.AnimatedVisibility(
                        visible = selectedAppIds.isNotEmpty(),
                        enter = fadeIn(LinCoreMotion.QuickFadeIn) +
                            scaleIn(initialScale = 0.90f, animationSpec = LinCoreMotion.SnappySpring) +
                            slideInVertically(LinCoreMotion.SnappyOffsetSpring) { it / 2 },
                        exit = fadeOut(LinCoreMotion.QuickFadeOut) +
                            scaleOut(targetScale = 0.94f, animationSpec = LinCoreMotion.QuickFadeOut) +
                            slideOutVertically(LinCoreMotion.SnappyOffsetSpring) { it / 2 },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = if (shellConfig.showDock) 82.dp else 16.dp, start = 16.dp, end = 16.dp),
                    ) {
                        val selectedApps = DesktopAppType.entries.filter { it.id in selectedAppIds }
                        Surface(
                            color = scheme.surfaceContainerHigh,
                            shape = CircleShape,
                            shadowElevation = 8.dp,
                            tonalElevation = 6.dp,
                            modifier = Modifier.testTag("desktop_selection_bar"),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "${selectedApps.size} selected",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.onSurface,
                                )
                                Spacer(Modifier.width(4.dp))
                                TextButton(
                                    onClick = {
                                        selectedApps.forEach { viewModel.openApp(it) }
                                        selectedAppIds = emptySet()
                                    },
                                ) {
                                    Text("Open")
                                }
                                TextButton(
                                    onClick = {
                                        selectedApps.forEach { viewModel.addDockApp(it) }
                                        selectedAppIds = emptySet()
                                    },
                                ) {
                                    Text("Dock")
                                }
                                IconButton(onClick = { selectedAppIds = emptySet() }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Clear selection", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                // Live Figma-Designed Custom Layers Overlay
                if (designDocument.showLiveOnDesktop) {
                    designDocument.layers.filter { it.visible }.forEach { layer ->
                        val lxPx = (layer.x * canvasWidthPx).toInt()
                        val lyPx = (layer.y * canvasHeightPx).toInt()
                        val lwDp = with(density) { (layer.width * canvasWidthPx).toDp() }
                        val lhDp = with(density) { (layer.height * canvasHeightPx).toDp() }
                        DesignLayerVisual(
                            layer = layer,
                            ramPercent = (kernelSnapshot.memUsedFraction * 100).toInt(),
                            powerBadge = if (powerTelemetry.thermalGuardActive) "COOL" else powerTelemetry.selectedMode.shortLabel,
                            clockText = clockText,
                            scaleFactor = 1f,
                            onClick = { viewModel.triggerDesignAction(layer) },
                            modifier = Modifier
                                .offset { IntOffset(lxPx, lyPx) }
                                .size(width = lwDp, height = lhDp),
                        )
                    }
                }

                // Floating Material 3 Expressive Customizable Pill Dock
                if (shellConfig.showDock) {
                    val pinnedApps = remember(preferences.dockAppIds) {
                        preferences.dockAppIds.mapNotNull { id -> DesktopAppType.entries.firstOrNull { it.id == id } }
                    }
                    Surface(
                        color = effectivePanelBg.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(28.dp),
                        shadowElevation = 8.dp,
                        tonalElevation = 6.dp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            pinnedApps.forEach { app ->
                                val isOpen = windows.any { it.appType == app && it.workspace == activeWorkspace }
                                val dockBg by animateColorAsState(
                                    targetValue = if (isOpen) effectiveAccentContainer else Color.Transparent,
                                    animationSpec = LinCoreMotion.ColorSpring,
                                    label = "dock_bg_${app.id}",
                                )
                                val dockTint by animateColorAsState(
                                    targetValue = if (isOpen) effectiveOnAccentContainer else effectiveText,
                                    animationSpec = LinCoreMotion.ColorSpring,
                                    label = "dock_tint_${app.id}",
                                )
                                Column(
                                    modifier = Modifier
                                        .springPressScale(pressedScale = 0.88f, key = "dock_press_${app.id}")
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(dockBg)
                                        .desktopPointerGestures(
                                            key = "dock_${app.id}",
                                            onLeftClick = { viewModel.openApp(app) },
                                            onRightClick = { pos -> openAppContextMenu(app, pos, true) },
                                            allowLongPress = true,
                                            allowTwoFingerTap = false,
                                        )
                                        .testTag("dock_shortcut_${app.id}"),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        app.icon(),
                                        contentDescription = app.label,
                                        tint = dockTint,
                                        modifier = Modifier.size(21.dp),
                                    )
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = isOpen,
                                        enter = fadeIn(LinCoreMotion.QuickFadeIn) + scaleIn(initialScale = 0.4f, animationSpec = LinCoreMotion.SnappySpring),
                                        exit = fadeOut(LinCoreMotion.QuickFadeOut) + scaleOut(targetScale = 0.4f, animationSpec = LinCoreMotion.QuickFadeOut),
                                    ) {
                                        Column {
                                            Spacer(Modifier.height(2.dp))
                                            Box(
                                                Modifier
                                                    .width(12.dp)
                                                    .height(3.dp)
                                                    .clip(CircleShape)
                                                    .background(effectiveOnAccentContainer),
                                            )
                                        }
                                    }
                                }
                            }
                            // Add / Remove Dock Shortcuts button
                            Box(
                                modifier = Modifier
                                    .springPressScale(pressedScale = 0.90f, key = "dock_add_press")
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(scheme.surfaceContainerHighest.copy(alpha = 0.72f))
                                    .clickable { showDockEditor = true }
                                    .testTag("dock_customize_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Outlined.Add,
                                    contentDescription = "Add or remove dock shortcuts",
                                    tint = effectiveAccent,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                // Floating Windows Layer (keyed by window id so close/focus always target exact window)
                visibleWindows.forEachIndexed { index, win ->
                    key(win.id) {
                        val isFocused = win.id == focusedWindowId
                        FloatingWindowFrame(
                            window = win,
                            isFocused = isFocused,
                            shellConfig = shellConfig,
                            windowBgColor = effectiveWindowBg,
                            titleBarColor = effectiveTitleBarBg,
                            accentColor = effectiveAccent,
                            dangerColor = effectiveDanger,
                            textColor = effectiveText,
                            mutedColor = effectiveMuted,
                            borderColor = effectiveBorder,
                            canvasWidthPx = canvasWidthPx,
                            canvasHeightPx = canvasHeightPx,
                            onFocus = { viewModel.focusWindow(win.id) },
                            onMoveByFraction = { dx, dy -> viewModel.moveWindow(win.id, dx, dy) },
                            onResizeByFraction = { dw, dh -> viewModel.resizeWindow(win.id, dw, dh) },
                            onMinimize = { viewModel.minimizeWindow(win.id) },
                            onToggleMaximize = { viewModel.toggleMaximizeWindow(win.id) },
                            onClose = {
                                viewModel.closeWindow(win.id)
                                viewModel.showToast("Closed ${win.title}")
                            },
                            onTitleBarRightClick = { pos ->
                                val isPinned = win.appType.id in preferences.dockAppIds
                                contextMenu = ContextMenuRequest(
                                    title = win.title,
                                    subtitle = "Window options",
                                    anchorInCanvasPx = pos,
                                    entries = listOf(
                                        ContextMenuEntry("Minimize", Icons.Outlined.Remove) { viewModel.minimizeWindow(win.id) },
                                        ContextMenuEntry(
                                            if (win.isMaximized) "Restore" else "Maximize",
                                            Icons.Outlined.CropSquare,
                                        ) { viewModel.toggleMaximizeWindow(win.id) },
                                        ContextMenuEntry("Snap Left 50%", Icons.Outlined.OpenInNew) { viewModel.snapWindow(win.id, WindowSnapMode.LEFT_HALF) },
                                        ContextMenuEntry("Snap Right 50%", Icons.Outlined.OpenInNew) { viewModel.snapWindow(win.id, WindowSnapMode.RIGHT_HALF) },
                                        ContextMenuEntry("Snap Top 50%", Icons.Outlined.OpenInNew) { viewModel.snapWindow(win.id, WindowSnapMode.TOP_HALF) },
                                        ContextMenuEntry("Snap Bottom 50%", Icons.Outlined.OpenInNew) { viewModel.snapWindow(win.id, WindowSnapMode.BOTTOM_HALF) },
                                        ContextMenuEntry("Tile All Windows", Icons.Outlined.Apps) { viewModel.tileVisibleWindows() },
                                        if (isPinned) {
                                            ContextMenuEntry("Remove from Dock", Icons.Outlined.DeleteOutline) { viewModel.removeDockApp(win.appType) }
                                        } else {
                                            ContextMenuEntry("Add to Dock", Icons.Outlined.PushPin) { viewModel.addDockApp(win.appType) }
                                        },
                                        ContextMenuEntry("Close Window", Icons.Outlined.Close, destructive = true) {
                                            viewModel.closeWindow(win.id)
                                            viewModel.showToast("Closed ${win.title}")
                                        },
                                    ),
                                )
                            },
                            modifier = Modifier.zIndex(10f + index),
                        ) {
                        when (win.appType) {
                            DesktopAppType.TERMINAL -> TerminalScreen(
                                sessions = sessions,
                                activeSessionId = activeSessionId,
                                preferences = preferences,
                                onSelectSession = viewModel::selectSession,
                                onNewHostTab = viewModel::newHostTab,
                                onCloseTab = viewModel::closeTab,
                                onOpenSettings = { viewModel.openSettingsCategory(LinuxSettingsCategory.TERMINAL) },
                                onToast = viewModel::showToast,
                                onFontSizeChange = viewModel::setTerminalFontSize,
                                externalInputText = terminalInputText,
                                onExternalInputTextChange = viewModel::updateTerminalInputText,
                                androidKeyboardEnabled = androidKeyboardEnabled,
                            )
                            DesktopAppType.FILES -> FilesScreen(
                                state = fileBrowserState,
                                homeDir = viewModel.fileManager.homeDir,
                                installedDistros = installedDistros,
                                onSwitchRoot = viewModel::switchFileRoot,
                                onOpenDirectory = viewModel::openDirectory,
                                onNavigateUp = viewModel::navigateUpDirectory,
                                onRefresh = { viewModel.refreshFiles() },
                                onOpenFile = { file ->
                                    if (PeInspector.isWindowsPackageFile(file.name)) {
                                        viewModel.openWinAppsWithFile(file)
                                    } else {
                                        viewModel.openFileInEditor(file)
                                    }
                                },
                                onUpdateEditorContent = viewModel::updateEditorContent,
                                onSaveFile = viewModel::saveEditorFile,
                                onCloseEditor = viewModel::closeEditor,
                                onRunScript = viewModel::runScriptInShell,
                                onCreateFile = viewModel::createNewFile,
                                onCreateFolder = viewModel::createNewFolder,
                                onRenameItem = viewModel::renameFile,
                                onDeleteItem = viewModel::deleteFile,
                                onFileRightClick = { item, pos ->
                                    val isWinPkg = !item.isDirectory && PeInspector.isWindowsPackageFile(item.name)
                                    contextMenu = ContextMenuRequest(
                                        title = item.name,
                                        subtitle = if (item.isDirectory) "Folder" else if (isWinPkg) "Windows Package" else item.permissions,
                                        anchorInCanvasPx = pos,
                                        entries = buildList {
                                            add(ContextMenuEntry(
                                                if (item.isDirectory) "Open folder" else if (isWinPkg) "Inspect / Run in WinApps" else "Open",
                                                Icons.Outlined.OpenInNew,
                                            ) {
                                                if (item.isDirectory) viewModel.openDirectory(item.file)
                                                else if (isWinPkg) viewModel.openWinAppsWithFile(item.file)
                                                else if (!item.isSymlink) viewModel.openFileInEditor(item.file)
                                            })
                                            if (item.name.endsWith(".sh") && !item.isDirectory) {
                                                add(ContextMenuEntry("Run script", Icons.Outlined.PlayArrow) { viewModel.runScriptInShell(item.file) })
                                            }
                                            add(ContextMenuEntry("Copy path", Icons.Outlined.ContentCopy) {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(ClipData.newPlainText("Path", item.file.absolutePath))
                                                viewModel.showToast("Copied ${item.file.absolutePath}")
                                            })
                                            add(ContextMenuEntry("Delete", Icons.Outlined.DeleteOutline, destructive = true) {
                                                viewModel.deleteFile(item.file)
                                            })
                                        },
                                    )
                                },
                            )
                            DesktopAppType.EDITOR -> StandaloneEditorWindow(
                                fileName = fileBrowserState.openFile?.name ?: "scratch.sh",
                                content = fileBrowserState.editorContent,
                                isDirty = fileBrowserState.isEditorDirty,
                                androidKeyboardEnabled = androidKeyboardEnabled,
                                onContentChange = viewModel::updateEditorContent,
                                onSave = viewModel::saveEditorFile,
                                onRun = {
                                    fileBrowserState.openFile?.let(viewModel::runScriptInShell)
                                        ?: viewModel.showToast("Open or create a .sh file in Files first")
                                },
                            )
                            DesktopAppType.BROWSER -> BrowserAppWindow(
                                tabs = browserTabs,
                                activeTabId = activeBrowserTabId,
                                desktopMode = browserDesktopMode,
                                bookmarks = bookmarks,
                                downloads = downloads,
                                downloadState = downloadState,
                                onSelectTab = viewModel::selectBrowserTab,
                                onNewTab = viewModel::newBrowserTab,
                                onCloseTab = viewModel::closeBrowserTab,
                                onUpdateTab = viewModel::updateBrowserTab,
                                onToggleDesktopMode = viewModel::toggleBrowserDesktopMode,
                                onDownloadFile = viewModel::startBrowserDownload,
                                onCancelDownload = { viewModel.downloadPipeline.cancel() },
                                onResumeDownload = viewModel::resumeBrowserDownload,
                                onToggleBookmark = viewModel::toggleBookmark,
                                onOpenDownloadsFolder = viewModel::openDownloadsFolder,
                            )
                            DesktopAppType.DISTROS -> {
                                val chrootStates by viewModel.chrootStates.collectAsStateWithLifecycle()
                                DistrosScreen(
                                    snapshot = kernelSnapshot,
                                    installedDistros = installedDistros,
                                    installState = installState,
                                    onInstallTemplate = viewModel::installDistro,
                                    onImportArchive = viewModel::importLocalRootfs,
                                    onCancelJob = viewModel::cancelDistroJob,
                                    onClearStatus = viewModel::clearDistroStatus,
                                    onLaunchDistro = viewModel::launchDistro,
                                    onBrowseRootfs = viewModel::browseDistroRootfs,
                                    onDeleteDistro = viewModel::deleteDistro,
                                    onCopyChrootScript = { viewModel.distroManager.generateChrootScript(it) },
                                    onToast = viewModel::showToast,
                                    chrootStates = chrootStates,
                                    onBootstrapGui = viewModel::bootstrapRootedGui,
                                    onLaunchGui = viewModel::launchRootedGui,
                                    onStopUnmount = viewModel::stopAndUnmountChroot,
                                    onOpenWebUrl = viewModel::openWebUrlInFirefox,
                                    onOpenWinApps = { viewModel.openApp(DesktopAppType.WIN_APPS) },
                                )
                            }
                            DesktopAppType.WIN_APPS -> WinAppsScreen(
                                snapshot = kernelSnapshot,
                                hasInstalledDistro = installedDistros.isNotEmpty(),
                                downloadedFiles = windowsFiles,
                                downloadState = windowsDownloadState,
                                runners = windowsRunners,
                                focusedFilePath = win.payload,
                                onRefresh = viewModel::refreshWindowsApps,
                                onDownloadTemplate = viewModel::downloadWindowsTemplate,
                                onDownloadCustomUrl = viewModel::downloadWindowsCustomUrl,
                                onImportFile = viewModel::importWindowsFile,
                                onCancelDownload = { viewModel.windowsAppManager.cancelDownload() },
                                onClearStatus = { viewModel.windowsAppManager.clearStatus() },
                                onRunViaWine = viewModel::runWindowsAppViaWine,
                                onCopyLaunchScript = { report ->
                                    val pkgMgr = installedDistros.firstOrNull()?.packageManager ?: "apt"
                                    viewModel.windowsAppManager.buildWineSetupScript(report, pkgMgr)
                                },
                                onDeleteFile = viewModel::deleteWindowsFile,
                                onOpenWebUrl = viewModel::openWebUrlInFirefox,
                                onToast = viewModel::showToast,
                            )
                            DesktopAppType.REMOTE_SSH -> RemoteSshScreen(
                                hosts = remoteHosts,
                                probingHostIds = probingHostIds,
                                onAddHost = viewModel::addRemoteHost,
                                onDeleteHost = viewModel::deleteRemoteHost,
                                onProbeHost = viewModel::probeRemoteHost,
                                onRunCommand = { cmd -> viewModel.executeCommand(cmd, switchToTerminal = true) },
                                onOpenWebUrl = viewModel::openWebUrlInFirefox,
                                onToast = viewModel::showToast,
                            )
                            DesktopAppType.PRO_HUB -> ProHubScreen(
                                onLaunchWorkflow = viewModel::launchWorkflow,
                                onTileAllWindows = viewModel::tileVisibleWindows,
                                onOpenRemoteSsh = { viewModel.openApp(DesktopAppType.REMOTE_SSH) },
                                onOpenWinApps = { viewModel.openApp(DesktopAppType.WIN_APPS) },
                                onNotifyProWaitlist = {
                                    viewModel.showToast("Ready for Google Play Billing — all Pro tools unlocked in preview")
                                },
                            )
                            DesktopAppType.VNC -> VncAppWindow(
                                vncClient = viewModel.vncClient,
                                isRootAvailable = rootReport?.status == RootStatus.ROOT_ACTIVE,
                                hasInstalledDistro = installedDistros.isNotEmpty(),
                                onStartRootedGui = {
                                    installedDistros.firstOrNull()?.let(viewModel::launchRootedGui)
                                },
                                onOpenDistros = { viewModel.openApp(DesktopAppType.DISTROS) },
                            )
                            DesktopAppType.MONITOR -> KernelScreen(
                                snapshot = kernelSnapshot,
                                powerTelemetry = powerTelemetry,
                                onSelectPowerMode = viewModel::setPowerProfileMode,
                                onRefresh = {
                                    viewModel.refreshKernel()
                                    viewModel.refreshPowerTelemetry()
                                },
                                onRunProbe = { cmd -> viewModel.executeCommand(cmd, switchToTerminal = true) },
                                onToast = viewModel::showToast,
                            )
                            DesktopAppType.UI_STUDIO -> UiStudioWindow(
                                currentConfig = shellConfig,
                                savedDraftJson = uiStudioDraftJson,
                                designDocument = designDocument,
                                canUndoDesign = designCanUndo,
                                canRedoDesign = designCanRedo,
                                ramPercent = (kernelSnapshot.memUsedFraction * 100).toInt(),
                                powerBadge = if (powerTelemetry.thermalGuardActive) "COOL" else powerTelemetry.selectedMode.shortLabel,
                                clockText = clockText,
                                onUpdateDesign = viewModel::updateDesignDocument,
                                onUndoDesign = viewModel::undoDesign,
                                onRedoDesign = viewModel::redoDesign,
                                onResetDesign = viewModel::resetStarterDesign,
                                onDraftChange = viewModel::updateUiStudioDraft,
                                onApplyConfig = viewModel::updateShellConfig,
                                onApplyRawJson = viewModel::applyShellJson,
                                onApplyPreset = viewModel::applyShellPreset,
                            )
                            DesktopAppType.ROOT_GUIDE -> {
                                rootReport?.let { rep ->
                                    RootGuideWindow(
                                        report = rep,
                                        completedSteps = completedRootSteps,
                                        onToggleStep = viewModel::toggleRootStep,
                                        onRecheckRoot = viewModel::recheckRoot,
                                        onContinueWithoutRoot = { viewModel.closeWindow(win.id) },
                                        onToast = viewModel::showToast,
                                    )
                                }
                            }
                            DesktopAppType.SETTINGS -> LinuxSettingsWindow(
                                initialCategory = activeSettingsCategory,
                                openToDetailToken = settingsOpenToken,
                                preferences = preferences,
                                shellConfig = shellConfig,
                                kernelSnapshot = kernelSnapshot,
                                powerTelemetry = powerTelemetry,
                                installedDistros = installedDistros,
                                cacheDir = context.cacheDir,
                                onSelectCategory = viewModel::selectSettingsCategory,
                                onDarkThemeChange = viewModel::setDarkTheme,
                                onHideStatusBarChange = viewModel::setHideStatusBar,
                                onPaletteChange = viewModel::setTerminalPalette,
                                onFontSizeChange = viewModel::setTerminalFontSize,
                                onExtraKeysChange = viewModel::setShowExtraKeys,
                                onAutoScrollChange = viewModel::setAutoScroll,
                                onSaveProotPath = viewModel::setCustomProotPath,
                                onSelectPowerMode = viewModel::setPowerProfileMode,
                                onUpdateShellConfig = viewModel::updateShellConfig,
                                onApplyShellPreset = viewModel::applyShellPreset,
                                onClearHistory = viewModel::clearHistory,
                                onClearCache = viewModel::clearAppCache,
                                onOpenApp = viewModel::openApp,
                                onOpenDockEditor = { showDockEditor = true },
                                onRunProbe = { cmd -> viewModel.executeCommand(cmd, switchToTerminal = true) },
                                onToggleKeyboard = viewModel::togglePcKeyboard,
                                onToast = viewModel::showToast,
                            )
                        }
                    }
                    }
                }

                // Windows/GNOME-style Start & Search Hub (Combined / Local / Internet)
                val hubOrigin = if (panelAtTop) TransformOrigin(0.12f, 0f) else TransformOrigin(0.12f, 1f)
                androidx.compose.animation.AnimatedVisibility(
                    visible = launcherOpen,
                    enter = fadeIn(LinCoreMotion.MediumFade) +
                        scaleIn(initialScale = 0.92f, transformOrigin = hubOrigin, animationSpec = LinCoreMotion.SmoothSpring) +
                        slideInVertically(LinCoreMotion.SmoothOffsetSpring) { if (panelAtTop) -it / 10 else it / 10 },
                    exit = fadeOut(LinCoreMotion.QuickFadeOut) +
                        scaleOut(targetScale = 0.95f, transformOrigin = hubOrigin, animationSpec = LinCoreMotion.QuickFadeOut) +
                        slideOutVertically(LinCoreMotion.SnappyOffsetSpring) { if (panelAtTop) -it / 14 else it / 14 },
                    modifier = Modifier
                        .zIndex(500f)
                        .align(if (panelAtTop) Alignment.TopStart else Alignment.BottomStart)
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                ) {
                    StartSearchHub(
                        homeDir = viewModel.fileManager.homeDir,
                        installedDistros = installedDistros,
                        snippets = snippets,
                        bookmarks = bookmarks,
                        userLabel = if (rootReport?.status == RootStatus.ROOT_ACTIVE) {
                            "root@${preferences.linuxHostname.ifBlank { "lincore" }}"
                        } else {
                            "${preferences.linuxUsername.ifBlank { "user" }}@${preferences.linuxHostname.ifBlank { "lincore" }}"
                        },
                        panelBg = effectivePanelBg,
                        accent = effectiveAccent,
                        accentContainer = effectiveAccentContainer,
                        onAccentContainer = effectiveOnAccentContainer,
                        textColor = effectiveText,
                        mutedColor = effectiveMuted,
                        dangerColor = effectiveDanger,
                        onOpenApp = viewModel::openApp,
                        onOpenSettingsCategory = viewModel::openSettingsCategory,
                        onOpenAllSettings = viewModel::openSettingsList,
                        onOpenLocalFile = viewModel::openFileInEditor,
                        onRunCommand = { cmd -> viewModel.executeCommand(cmd, switchToTerminal = true) },
                        onOpenWebUrl = viewModel::openWebUrlInFirefox,
                        onToggleKeyboard = viewModel::togglePcKeyboard,
                        onRestart = viewModel::restartDesktop,
                        onPowerOff = { viewModel.setPowerMenuOpen(true) },
                        onDismiss = viewModel::toggleLauncher,
                    )
                }

                // Material 3 Right-Click Context Menu Overlay
                DesktopContextMenuOverlay(
                    request = contextMenu,
                    canvasOriginInRoot = canvasOriginInRoot,
                    canvasWidthPx = canvasWidthPx,
                    canvasHeightPx = canvasHeightPx,
                    onDismiss = { contextMenu = null },
                )

                // Material 3 Snackbar / Toast Pill (animated spring slide from top)
                var lastToastMessage by remember { mutableStateOf("") }
                if (toastMessage != null) {
                    lastToastMessage = toastMessage!!
                }
                LaunchedEffect(toastMessage) {
                    if (toastMessage != null) {
                        delay(2600L)
                        viewModel.consumeToast()
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = toastMessage != null,
                    enter = fadeIn(LinCoreMotion.QuickFadeIn) +
                        scaleIn(initialScale = 0.92f, animationSpec = LinCoreMotion.SnappySpring) +
                        slideInVertically(LinCoreMotion.SnappyOffsetSpring) { -it },
                    exit = fadeOut(LinCoreMotion.QuickFadeOut) +
                        scaleOut(targetScale = 0.94f, animationSpec = LinCoreMotion.QuickFadeOut) +
                        slideOutVertically(LinCoreMotion.SnappyOffsetSpring) { -it },
                    modifier = Modifier
                        .zIndex(1000f)
                        .align(Alignment.TopCenter)
                        .padding(top = 14.dp, start = 20.dp, end = 20.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.inverseSurface,
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                        shape = RoundedCornerShape(24.dp),
                        shadowElevation = 6.dp,
                    ) {
                        Text(
                            text = lastToastMessage,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            if (!panelAtTop) {
                DesktopPanel(
                    shellConfig = shellConfig,
                    panelBg = effectivePanelBg,
                    windowBg = effectiveWindowBg,
                    accent = effectiveAccent,
                    accentContainer = effectiveAccentContainer,
                    onAccentContainer = effectiveOnAccentContainer,
                    secondary = effectiveSecondary,
                    danger = effectiveDanger,
                    textColor = effectiveText,
                    mutedColor = effectiveMuted,
                    windows = windows.filter { it.workspace == activeWorkspace },
                    focusedWindowId = focusedWindowId,
                    activeWorkspace = activeWorkspace,
                    workspaceCount = workspaceCount,
                    isRootActive = rootReport?.status == RootStatus.ROOT_ACTIVE,
                    ramPercent = (kernelSnapshot.memUsedFraction * 100).toInt(),
                    powerBadge = if (powerTelemetry.thermalGuardActive) "Cool" else powerTelemetry.selectedMode.shortLabel,
                    powerHot = powerTelemetry.thermalGuardActive,
                    clockText = clockText,
                    pcKeyboardVisible = pcKeyboardState.visible || androidKeyboardEnabled,
                    onToggleLauncher = viewModel::toggleLauncher,
                    onSelectWindow = viewModel::focusWindow,
                    onSelectWorkspace = viewModel::switchWorkspace,
                    onAddWorkspace = viewModel::addWorkspace,
                    onRemoveWorkspace = viewModel::removeWorkspace,
                    onOpenPowerMonitor = { viewModel.openApp(DesktopAppType.MONITOR) },
                    onToggleKeyboard = viewModel::togglePcKeyboard,
                    onOpenPower = { viewModel.setPowerMenuOpen(true) },
                )
            }

            PcKeyboardOverlay(
                state = pcKeyboardState,
                shellConfig = shellConfig,
                activeTargetLabel = focusedAppLabel,
                liveInputPreview = if (focusedAppLabel != "Code Editor" && !focusedAppLabel.contains("Display")) {
                    terminalInputText
                } else {
                    ""
                },
                onToggleFunctionRow = viewModel::togglePcFunctionRow,
                onToggleCtrl = viewModel::togglePcCtrl,
                onToggleAlt = viewModel::togglePcAlt,
                onToggleShift = viewModel::togglePcShift,
                onToggleCaps = viewModel::togglePcCaps,
                onToggleSuper = viewModel::togglePcSuper,
                onKey = viewModel::handlePcKeyEvent,
                onHide = viewModel::hidePcKeyboard,
                onSwitchToAndroidKeyboard = viewModel::enableAndroidKeyboardAndHidePc,
            )
        }
    }

    // Material 3 Power Dialog (Save & Power Off -> Zero Background!)
    if (powerMenuOpen) {
        AlertDialog(
            onDismissRequest = { viewModel.setPowerMenuOpen(false) },
            shape = RoundedCornerShape(28.dp),
            icon = {
                Icon(
                    imageVector = Icons.Outlined.PowerSettingsNew,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = { Text("LinCore Power") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Save & Power Off saves all open windows, drafts, tabs, and terminal state to local storage, safely unmounts rooted chroot, stops all background processes, and removes LinCore from Recents.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { viewModel.powerOff(onPowerOffRemoveTask) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("power_off_button"),
                    ) {
                        Icon(Icons.Outlined.PowerSettingsNew, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save & Power Off")
                    }
                    FilledTonalButton(
                        onClick = { viewModel.restartDesktop() },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Restart Desktop")
                    }
                    TextButton(
                        onClick = { viewModel.freshSession() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Fresh Window Session (keep all files)")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { viewModel.setPowerMenuOpen(false) }) { Text("Cancel") }
            },
        )
    }

    if (showDockEditor) {
        DockShortcutsDialog(
            pinnedAppIds = preferences.dockAppIds,
            onToggleApp = viewModel::toggleDockApp,
            onResetDefaults = viewModel::resetDockApps,
            onDismiss = { showDockEditor = false },
        )
    }

    if (showNewFileDialog) {
        var fileName by remember { mutableStateOf("") }
        var asScript by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("New File in ~/") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !asScript,
                            onClick = { asScript = false },
                            label = { Text("Text / config") },
                        )
                        FilterChip(
                            selected = asScript,
                            onClick = { asScript = true },
                            label = { Text("Script (.sh)") },
                        )
                    }
                    OutlinedTextField(
                        value = fileName,
                        onValueChange = { fileName = it },
                        singleLine = true,
                        label = { Text(if (asScript) "Script name (e.g. setup.sh)" else "File name (e.g. notes.txt)") },
                        modifier = Modifier.fillMaxWidth().testTag("desktop_new_file_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (fileName.isNotBlank()) {
                            viewModel.createHomeFile(fileName, asScript)
                            showNewFileDialog = false
                        }
                    },
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showNewFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("New Folder in ~/") },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    singleLine = true,
                    label = { Text("Folder name") },
                    modifier = Modifier.fillMaxWidth().testTag("desktop_new_folder_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (folderName.isNotBlank()) {
                            viewModel.createHomeFolder(folderName)
                            showNewFolderDialog = false
                        }
                    },
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (settingsOpen) {
        SettingsSheet(
            preferences = preferences,
            onDismiss = { viewModel.setSettingsOpen(false) },
            onDarkThemeChange = viewModel::setDarkTheme,
            onPaletteChange = viewModel::setTerminalPalette,
            onFontSizeChange = viewModel::setTerminalFontSize,
            onExtraKeysChange = viewModel::setShowExtraKeys,
            onAutoScrollChange = viewModel::setAutoScroll,
            onSaveProotPath = viewModel::setCustomProotPath,
            onClearHistory = viewModel::clearHistory,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DesktopPanel(
    shellConfig: ShellConfig,
    panelBg: Color,
    windowBg: Color,
    accent: Color,
    accentContainer: Color,
    onAccentContainer: Color,
    secondary: Color,
    danger: Color,
    textColor: Color,
    mutedColor: Color,
    windows: List<DesktopWindow>,
    focusedWindowId: String?,
    activeWorkspace: Int,
    workspaceCount: Int,
    isRootActive: Boolean,
    ramPercent: Int,
    powerBadge: String,
    powerHot: Boolean,
    clockText: String,
    pcKeyboardVisible: Boolean,
    onToggleLauncher: () -> Unit,
    onSelectWindow: (String) -> Unit,
    onSelectWorkspace: (Int) -> Unit,
    onAddWorkspace: () -> Unit,
    onRemoveWorkspace: (Int) -> Unit,
    onOpenPowerMonitor: () -> Unit,
    onToggleKeyboard: () -> Unit,
    onOpenPower: () -> Unit,
) {
    Surface(
        color = panelBg,
        shadowElevation = 2.dp,
        tonalElevation = 3.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(shellConfig.panelHeightDp.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onToggleLauncher,
                modifier = Modifier
                    .springPressScale(pressedScale = 0.88f, key = "panel_launcher")
                    .size(40.dp)
                    .testTag("panel_launcher_button"),
            ) {
                Icon(
                    Icons.Outlined.Apps,
                    contentDescription = "Start and Search",
                    tint = accent,
                    modifier = Modifier.size(21.dp),
                )
            }

            // Workspaces (starts with 1, tap '+' to add up to 8, long-press to remove)
            if (shellConfig.showWorkspaces) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    (1..workspaceCount).forEach { ws ->
                        val active = ws == activeWorkspace
                        val wsBg by animateColorAsState(
                            targetValue = if (active) accentContainer else Color.Transparent,
                            animationSpec = LinCoreMotion.ColorSpring,
                            label = "ws_bg_$ws",
                        )
                        val wsFg by animateColorAsState(
                            targetValue = if (active) onAccentContainer else mutedColor,
                            animationSpec = LinCoreMotion.ColorSpring,
                            label = "ws_fg_$ws",
                        )
                        Box(
                            modifier = Modifier
                                .springPressScale(pressedScale = 0.86f, key = "ws_press_$ws")
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(wsBg)
                                .combinedClickable(
                                    onClick = { onSelectWorkspace(ws) },
                                    onLongClick = { if (workspaceCount > 1) onRemoveWorkspace(ws) },
                                )
                                .testTag("panel_workspace_$ws"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = ws.toString(),
                                fontFamily = InterFontFamily,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp,
                                color = wsFg,
                            )
                        }
                    }
                    if (workspaceCount < 8) {
                        Box(
                            modifier = Modifier
                                .springPressScale(pressedScale = 0.86f, key = "ws_add_press")
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(windowBg.copy(alpha = 0.85f))
                                .clickable(onClick = onAddWorkspace)
                                .testTag("panel_add_workspace_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Add workspace",
                                tint = mutedColor,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.width(6.dp))
            }

            // Running window chips
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                windows.forEach { w ->
                    val focused = w.id == focusedWindowId && !w.isMinimized
                    val chipBg by animateColorAsState(
                        targetValue = if (focused) accentContainer else windowBg.copy(alpha = 0.85f),
                        animationSpec = LinCoreMotion.ColorSpring,
                        label = "win_chip_bg_${w.id}",
                    )
                    val chipFg by animateColorAsState(
                        targetValue = if (focused) onAccentContainer else mutedColor,
                        animationSpec = LinCoreMotion.ColorSpring,
                        label = "win_chip_fg_${w.id}",
                    )
                    Surface(
                        color = chipBg,
                        shape = CircleShape,
                        modifier = Modifier
                            .springPressScale(pressedScale = 0.92f, key = "win_chip_press_${w.id}")
                            .clickable { onSelectWindow(w.id) },
                    ) {
                        Text(
                            text = w.title.take(10),
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = chipFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.width(4.dp))

            // Material 3 Power Mode Status Pill
            val powerPillBg by animateColorAsState(
                targetValue = if (powerHot) MaterialTheme.colorScheme.errorContainer else accentContainer,
                animationSpec = LinCoreMotion.ColorSpring,
                label = "power_pill_bg",
            )
            val powerPillFg by animateColorAsState(
                targetValue = if (powerHot) MaterialTheme.colorScheme.onErrorContainer else onAccentContainer,
                animationSpec = LinCoreMotion.ColorSpring,
                label = "power_pill_fg",
            )
            Surface(
                color = powerPillBg,
                shape = CircleShape,
                modifier = Modifier
                    .springPressScale(pressedScale = 0.92f, key = "panel_power_pill")
                    .clickable(onClick = onOpenPowerMonitor)
                    .testTag("panel_power_mode_pill"),
            ) {
                Text(
                    text = powerBadge,
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = powerPillFg,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Spacer(Modifier.width(6.dp))

            if (shellConfig.showRamTray) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isRootActive) accent else secondary),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "${ramPercent}%",
                    fontFamily = InterFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = mutedColor,
                )
                Spacer(Modifier.width(6.dp))
            }

            Text(
                text = clockText,
                fontFamily = InterFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = textColor,
            )

            val kbTint by animateColorAsState(
                targetValue = if (pcKeyboardVisible) accent else mutedColor,
                animationSpec = LinCoreMotion.ColorSpring,
                label = "kb_toggle_tint",
            )
            IconButton(
                onClick = onToggleKeyboard,
                modifier = Modifier
                    .springPressScale(pressedScale = 0.88f, key = "panel_kb_press")
                    .size(36.dp)
                    .testTag("panel_keyboard_toggle"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Keyboard,
                    contentDescription = "Toggle PC keyboard",
                    tint = kbTint,
                    modifier = Modifier.size(19.dp),
                )
            }
            IconButton(
                onClick = onOpenPower,
                modifier = Modifier
                    .springPressScale(pressedScale = 0.88f, key = "panel_pwr_press")
                    .size(36.dp)
                    .testTag("panel_power_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.PowerSettingsNew,
                    contentDescription = "Power menu",
                    tint = danger,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun StandaloneEditorWindow(
    fileName: String,
    content: String,
    isDirty: Boolean,
    androidKeyboardEnabled: Boolean,
    onContentChange: (String) -> Unit,
    onSave: () -> Unit,
    onRun: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLowest)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (isDirty) "$fileName • Unsaved draft" else fileName,
                style = MaterialTheme.typography.labelMedium,
                color = if (isDirty) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            FilledTonalButton(
                onClick = onRun,
                modifier = Modifier.height(34.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 0.dp),
            ) {
                Text("Run", fontSize = 12.sp)
            }
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = onSave, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Outlined.Save, contentDescription = "Save", modifier = Modifier.size(18.dp))
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        val lines = remember(content) { content.count { it == '\n' } + 1 }
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 10.dp),
        ) {
            Column(modifier = Modifier.width(36.dp).padding(end = 6.dp), horizontalAlignment = Alignment.End) {
                for (i in 1..lines) {
                    Text(
                        i.toString(),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    )
                }
            }
            InterceptPlatformTextInput(
                interceptor = { request, nextHandler ->
                    if (androidKeyboardEnabled) nextHandler.startInputMethod(request)
                    else awaitCancellation()
                },
            ) {
                BasicTextField(
                    value = content,
                    onValueChange = onContentChange,
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                )
            }
        }
    }
}
