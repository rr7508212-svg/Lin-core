package com.example.ui.desktop

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.root.RootStatus
import com.example.core.shellconfig.ShellConfig
import com.example.ui.screens.DistrosScreen
import com.example.ui.screens.FilesScreen
import com.example.ui.screens.KernelScreen
import com.example.ui.screens.SettingsSheet
import com.example.ui.screens.TerminalScreen
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.LinCoreViewModel
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DesktopShell(
    viewModel: LinCoreViewModel,
    onPowerOffRemoveTask: () -> Unit,
) {
    val boot by viewModel.bootState.collectAsStateWithLifecycle()
    val setupComplete by viewModel.setupComplete.collectAsStateWithLifecycle()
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
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
    val uiStudioDraftJson by viewModel.uiStudioDraftJson.collectAsStateWithLifecycle()
    val designDocument by viewModel.designDocument.collectAsStateWithLifecycle()
    val designCanUndo by viewModel.designCanUndo.collectAsStateWithLifecycle()
    val designCanRedo by viewModel.designCanRedo.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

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

    if (!setupComplete) {
        FirstRunSetupWizard(
            rootReport = rootReport,
            onComplete = { preset, openRootGuide -> viewModel.completeFirstRunSetup(preset, openRootGuide) },
            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        )
        return
    }

    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(androidKeyboardEnabled) {
        if (!androidKeyboardEnabled) {
            keyboardController?.hide()
        }
    }

    BackHandler(enabled = launcherOpen || pcKeyboardState.visible || androidKeyboardEnabled) {
        when {
            launcherOpen -> viewModel.toggleLauncher()
            pcKeyboardState.visible -> viewModel.hidePcKeyboard()
            androidKeyboardEnabled -> viewModel.disableAndroidKeyboard()
        }
    }

    val panelAtTop = shellConfig.panelPosition == "top"
    val visibleWindows = remember(windows, activeWorkspace) {
        windows.filter { it.workspace == activeWorkspace && !it.isMinimized }.sortedBy { it.zOrder }
    }
    val focusedAppLabel = remember(windows, focusedWindowId) {
        windows.firstOrNull { it.id == focusedWindowId }?.title ?: "Desktop"
    }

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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(effectiveShellBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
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
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val density = LocalDensity.current
                val canvasWidthPx = with(density) { maxWidth.toPx() }
                val canvasHeightPx = with(density) { maxHeight.toPx() }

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

                // Desktop Icons Grid (Material 3 tonal squircles)
                if (shellConfig.showDesktopIcons) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(shellConfig.desktopGridColumns),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(DesktopAppType.entries) { app ->
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { viewModel.openApp(app) }
                                    .padding(vertical = 10.dp, horizontal = 6.dp)
                                    .testTag("desktop_icon_${app.id}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    color = effectivePanelBg.copy(alpha = 0.92f),
                                    shape = RoundedCornerShape(18.dp),
                                    shadowElevation = 3.dp,
                                    tonalElevation = 4.dp,
                                    modifier = Modifier.size(54.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = app.icon(),
                                            contentDescription = app.label,
                                            tint = effectiveAccent,
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                }
                                Surface(
                                    color = effectiveShellBg.copy(alpha = 0.56f),
                                    shape = CircleShape,
                                ) {
                                    Text(
                                        text = app.shortLabel,
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 11.5.sp,
                                        color = effectiveText,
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

                // Floating Material 3 Expressive Pill Dock
                if (shellConfig.showDock) {
                    Surface(
                        color = effectivePanelBg.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(28.dp),
                        shadowElevation = 8.dp,
                        tonalElevation = 6.dp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val pinned = listOf(
                                DesktopAppType.FILES,
                                DesktopAppType.BROWSER,
                                DesktopAppType.TERMINAL,
                                DesktopAppType.EDITOR,
                                DesktopAppType.UI_STUDIO,
                                DesktopAppType.DISTROS,
                            )
                            pinned.forEach { app ->
                                val isOpen = windows.any { it.appType == app && it.workspace == activeWorkspace }
                                Column(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(if (isOpen) effectiveAccentContainer else Color.Transparent)
                                        .clickable { viewModel.openApp(app) },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        app.icon(),
                                        contentDescription = app.label,
                                        tint = if (isOpen) effectiveOnAccentContainer else effectiveText,
                                        modifier = Modifier.size(21.dp),
                                    )
                                    if (isOpen) {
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
                    }
                }

                // Floating Windows Layer
                visibleWindows.forEach { win ->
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
                        onClose = { viewModel.closeWindow(win.id) },
                    ) {
                        when (win.appType) {
                            DesktopAppType.TERMINAL -> TerminalScreen(
                                sessions = sessions,
                                activeSessionId = activeSessionId,
                                preferences = preferences,
                                onSelectSession = viewModel::selectSession,
                                onNewHostTab = viewModel::newHostTab,
                                onCloseTab = viewModel::closeTab,
                                onOpenSettings = { viewModel.setSettingsOpen(true) },
                                onToast = viewModel::showToast,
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
                                onOpenFile = { viewModel.openFileInEditor(it) },
                                onUpdateEditorContent = viewModel::updateEditorContent,
                                onSaveFile = viewModel::saveEditorFile,
                                onCloseEditor = viewModel::closeEditor,
                                onRunScript = viewModel::runScriptInShell,
                                onCreateFile = viewModel::createNewFile,
                                onCreateFolder = viewModel::createNewFolder,
                                onRenameItem = viewModel::renameFile,
                                onDeleteItem = viewModel::deleteFile,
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
                                )
                            }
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
                        }
                    }
                }

                // Material 3 Elevated App Launcher Card
                androidx.compose.animation.AnimatedVisibility(
                    visible = launcherOpen,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(if (panelAtTop) Alignment.TopStart else Alignment.BottomStart)
                        .padding(12.dp),
                ) {
                    Surface(
                        color = effectivePanelBg,
                        shape = RoundedCornerShape(28.dp),
                        shadowElevation = 10.dp,
                        tonalElevation = 6.dp,
                        modifier = Modifier.width(288.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Apps",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = effectiveText,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                            DesktopAppType.entries.forEach { app ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(CircleShape)
                                        .clickable { viewModel.openApp(app) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(effectiveAccentContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            app.icon(),
                                            contentDescription = null,
                                            tint = effectiveOnAccentContainer,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        app.label,
                                        color = effectiveText,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                            HorizontalDivider(
                                color = effectiveBorder.copy(alpha = 0.55f),
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                FilledTonalButton(
                                    onClick = { viewModel.toggleLauncher(); viewModel.setSettingsOpen(true) },
                                ) {
                                    Icon(Icons.Outlined.Settings, null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Settings")
                                }
                                TextButton(
                                    onClick = { viewModel.toggleLauncher(); viewModel.setPowerMenuOpen(true) },
                                    colors = ButtonDefaults.textButtonColors(contentColor = effectiveDanger),
                                ) {
                                    Icon(Icons.Outlined.PowerSettingsNew, null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Power")
                                }
                            }
                        }
                    }
                }

                // Material 3 Snackbar / Toast Pill
                toastMessage?.let { msg ->
                    LaunchedEffect(msg) {
                        delay(2600L)
                        viewModel.consumeToast()
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.inverseSurface,
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                        shape = RoundedCornerShape(24.dp),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 14.dp, start = 20.dp, end = 20.dp),
                    ) {
                        Text(
                            text = msg,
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
                modifier = Modifier.size(40.dp).testTag("panel_launcher_button"),
            ) {
                Icon(
                    Icons.Outlined.Apps,
                    contentDescription = "Applications",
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
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(if (active) accentContainer else Color.Transparent)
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
                                color = if (active) onAccentContainer else mutedColor,
                            )
                        }
                    }
                    if (workspaceCount < 8) {
                        Box(
                            modifier = Modifier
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
                    Surface(
                        color = if (focused) accentContainer else windowBg.copy(alpha = 0.85f),
                        shape = CircleShape,
                        modifier = Modifier.clickable { onSelectWindow(w.id) },
                    ) {
                        Text(
                            text = w.title.take(10),
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = if (focused) onAccentContainer else mutedColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.width(4.dp))

            // Material 3 Power Mode Status Pill
            Surface(
                color = if (powerHot) MaterialTheme.colorScheme.errorContainer else accentContainer,
                shape = CircleShape,
                modifier = Modifier
                    .clickable(onClick = onOpenPowerMonitor)
                    .testTag("panel_power_mode_pill"),
            ) {
                Text(
                    text = powerBadge,
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (powerHot) MaterialTheme.colorScheme.onErrorContainer else onAccentContainer,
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

            IconButton(
                onClick = onToggleKeyboard,
                modifier = Modifier.size(36.dp).testTag("panel_keyboard_toggle"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Keyboard,
                    contentDescription = "Toggle PC keyboard",
                    tint = if (pcKeyboardVisible) accent else mutedColor,
                    modifier = Modifier.size(19.dp),
                )
            }
            IconButton(
                onClick = onOpenPower,
                modifier = Modifier.size(36.dp).testTag("panel_power_button"),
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
