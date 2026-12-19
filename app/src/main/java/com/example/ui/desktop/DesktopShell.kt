package com.example.ui.desktop

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.viewmodel.LinCoreViewModel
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
    val focusedWindowId by viewModel.focusedWindowId.collectAsStateWithLifecycle()
    val launcherOpen by viewModel.launcherOpen.collectAsStateWithLifecycle()
    val powerMenuOpen by viewModel.powerMenuOpen.collectAsStateWithLifecycle()
    val settingsOpen by viewModel.settingsOpen.collectAsStateWithLifecycle()
    val pcKeyboardState by viewModel.pcKeyboardState.collectAsStateWithLifecycle()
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

    BackHandler(enabled = launcherOpen || pcKeyboardState.visible) {
        when {
            launcherOpen -> viewModel.toggleLauncher()
            pcKeyboardState.visible -> viewModel.hidePcKeyboard()
        }
    }

    val panelAtTop = shellConfig.panelPosition == "top"
    val visibleWindows = remember(windows, activeWorkspace) {
        windows.filter { it.workspace == activeWorkspace && !it.isMinimized }.sortedBy { it.zOrder }
    }
    val focusedAppLabel = remember(windows, focusedWindowId) {
        windows.firstOrNull { it.id == focusedWindowId }?.title ?: "Desktop"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(shellConfig.bgColor)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (panelAtTop) {
                DesktopPanel(
                    shellConfig = shellConfig,
                    windows = windows.filter { it.workspace == activeWorkspace },
                    focusedWindowId = focusedWindowId,
                    activeWorkspace = activeWorkspace,
                    isRootActive = rootReport?.status == RootStatus.ROOT_ACTIVE,
                    ramPercent = (kernelSnapshot.memUsedFraction * 100).toInt(),
                    powerBadge = if (powerTelemetry.thermalGuardActive) "COOL" else powerTelemetry.selectedMode.shortLabel,
                    powerHot = powerTelemetry.thermalGuardActive,
                    clockText = clockText,
                    pcKeyboardVisible = pcKeyboardState.visible,
                    onToggleLauncher = viewModel::toggleLauncher,
                    onSelectWindow = viewModel::focusWindow,
                    onSelectWorkspace = viewModel::switchWorkspace,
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

                // Generated Dark Workstation Wallpaper
                Image(
                    painter = painterResource(R.drawable.wallpaper_lincore_desktop_1797644291916),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(shellConfig.bgColor.copy(alpha = shellConfig.wallpaperDimAlpha)),
                )

                // Desktop Icons Grid
                if (shellConfig.showDesktopIcons) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(shellConfig.desktopGridColumns),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(DesktopAppType.entries) { app ->
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { viewModel.openApp(app) }
                                    .padding(vertical = 10.dp, horizontal = 6.dp)
                                    .testTag("desktop_icon_${app.id}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(shellConfig.windowBgColor.copy(alpha = 0.85f))
                                        .border(1.dp, shellConfig.borderColor, RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = app.icon(),
                                        contentDescription = app.label,
                                        tint = shellConfig.accentColor,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                                Text(
                                    text = app.shortLabel,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.5.sp,
                                    color = shellConfig.textColor,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Live Figma-Designed Custom Layers Overlay (interactive on real desktop!)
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
                                .offset { androidx.compose.ui.unit.IntOffset(lxPx, lyPx) }
                                .size(width = lwDp, height = lhDp),
                        )
                    }
                }

                // Floating Dock (optional via shell.json)
                if (shellConfig.showDock) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(shellConfig.panelBgColor.copy(alpha = 0.90f))
                            .border(1.dp, shellConfig.borderColor, RoundedCornerShape(16.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isOpen) shellConfig.accentColor.copy(alpha = 0.16f)
                                        else androidx.compose.ui.graphics.Color.Transparent,
                                    )
                                    .clickable { viewModel.openApp(app) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(app.icon(), contentDescription = app.label, tint = if (isOpen) shellConfig.accentColor else shellConfig.textColor, modifier = Modifier.size(20.dp))
                                if (isOpen) {
                                    Spacer(Modifier.height(2.dp))
                                    Box(Modifier.size(4.dp).clip(CircleShape).background(shellConfig.accentColor))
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

                // App Launcher Overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = launcherOpen,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(if (panelAtTop) Alignment.TopStart else Alignment.BottomStart).padding(10.dp),
                ) {
                    Surface(
                        color = shellConfig.panelBgColor.copy(alpha = 0.96f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .width(280.dp)
                            .border(1.dp, shellConfig.borderColor, RoundedCornerShape(14.dp)),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Applications",
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = shellConfig.accentColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            )
                            HorizontalDivider(color = shellConfig.borderColor)
                            DesktopAppType.entries.forEach { app ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { viewModel.openApp(app) }
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(app.icon(), null, tint = shellConfig.accentColor, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text(app.label, color = shellConfig.textColor, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            HorizontalDivider(color = shellConfig.borderColor)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                TextButton(onClick = { viewModel.toggleLauncher(); viewModel.setSettingsOpen(true) }) {
                                    Icon(Icons.Outlined.Settings, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Settings")
                                }
                                TextButton(onClick = { viewModel.toggleLauncher(); viewModel.setPowerMenuOpen(true) }) {
                                    Icon(Icons.Outlined.PowerSettingsNew, null, tint = shellConfig.dangerColor, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Power", color = shellConfig.dangerColor)
                                }
                            }
                        }
                    }
                }

                // Inline Toast Notification
                toastMessage?.let { msg ->
                    LaunchedEffect(msg) {
                        delay(2600L)
                        viewModel.consumeToast()
                    }
                    Surface(
                        color = shellConfig.titleBarColor,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp)
                            .border(1.dp, shellConfig.accentColor.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                    ) {
                        Text(
                            text = msg,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = shellConfig.textColor,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            if (!panelAtTop) {
                DesktopPanel(
                    shellConfig = shellConfig,
                    windows = windows.filter { it.workspace == activeWorkspace },
                    focusedWindowId = focusedWindowId,
                    activeWorkspace = activeWorkspace,
                    isRootActive = rootReport?.status == RootStatus.ROOT_ACTIVE,
                    ramPercent = (kernelSnapshot.memUsedFraction * 100).toInt(),
                    powerBadge = if (powerTelemetry.thermalGuardActive) "COOL" else powerTelemetry.selectedMode.shortLabel,
                    powerHot = powerTelemetry.thermalGuardActive,
                    clockText = clockText,
                    pcKeyboardVisible = pcKeyboardState.visible,
                    onToggleLauncher = viewModel::toggleLauncher,
                    onSelectWindow = viewModel::focusWindow,
                    onSelectWorkspace = viewModel::switchWorkspace,
                    onOpenPowerMonitor = { viewModel.openApp(DesktopAppType.MONITOR) },
                    onToggleKeyboard = viewModel::togglePcKeyboard,
                    onOpenPower = { viewModel.setPowerMenuOpen(true) },
                )
            }

            // Full Tactile On-Screen PC Hardware Keyboard Overlay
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
            )
        }
    }

    // Power Menu (Save & Power Off -> Zero Background!)
    if (powerMenuOpen) {
        AlertDialog(
            onDismissRequest = { viewModel.setPowerMenuOpen(false) },
            title = { Text("LinCore Power") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Save & Power Off saves all open windows, drafts, tabs, and terminal state to local storage, safely unmounts rooted chroot, stops all background processes, and removes LinCore from Recents.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { viewModel.powerOff(onPowerOffRemoveTask) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().testTag("power_off_button"),
                    ) {
                        Icon(Icons.Outlined.PowerSettingsNew, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save & Power Off")
                    }
                    OutlinedButton(
                        onClick = { viewModel.restartDesktop() },
                        modifier = Modifier.fillMaxWidth(),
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

@Composable
private fun DesktopPanel(
    shellConfig: ShellConfig,
    windows: List<DesktopWindow>,
    focusedWindowId: String?,
    activeWorkspace: Int,
    isRootActive: Boolean,
    ramPercent: Int,
    powerBadge: String,
    powerHot: Boolean,
    clockText: String,
    pcKeyboardVisible: Boolean,
    onToggleLauncher: () -> Unit,
    onSelectWindow: (String) -> Unit,
    onSelectWorkspace: (Int) -> Unit,
    onOpenPowerMonitor: () -> Unit,
    onToggleKeyboard: () -> Unit,
    onOpenPower: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(shellConfig.panelHeightDp.dp)
            .background(shellConfig.panelBgColor)
            .border(0.5.dp, shellConfig.borderColor)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onToggleLauncher, modifier = Modifier.size(36.dp).testTag("panel_launcher_button")) {
            Icon(Icons.Outlined.Apps, contentDescription = "Applications", tint = shellConfig.accentColor, modifier = Modifier.size(20.dp))
        }

        // Workspaces 1–4
        if (shellConfig.showWorkspaces) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                (1..4).forEach { ws ->
                    val active = ws == activeWorkspace
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (active) shellConfig.accentColor.copy(alpha = 0.25f) else androidx.compose.ui.graphics.Color.Transparent)
                            .border(
                                1.dp,
                                if (active) shellConfig.accentColor else shellConfig.borderColor.copy(alpha = 0.5f),
                                RoundedCornerShape(5.dp),
                            )
                            .clickable { onSelectWorkspace(ws) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = ws.toString(),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = if (active) shellConfig.accentColor else shellConfig.mutedColor,
                        )
                    }
                }
            }
            Spacer(Modifier.width(6.dp))
        }

        // Running window pills
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            windows.forEach { w ->
                val focused = w.id == focusedWindowId && !w.isMinimized
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (focused) shellConfig.accentColor.copy(alpha = 0.18f)
                            else shellConfig.windowBgColor.copy(alpha = 0.65f),
                        )
                        .border(
                            1.dp,
                            if (focused) shellConfig.accentColor.copy(alpha = 0.6f)
                            else shellConfig.borderColor,
                            RoundedCornerShape(6.dp),
                        )
                        .clickable { onSelectWindow(w.id) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = w.title.take(10),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = if (focused) shellConfig.accentColor else shellConfig.mutedColor,
                        maxLines = 1,
                    )
                }
            }
        }

        // System tray: Power pill + Root dot + RAM + Clock + PC Keyboard + Power
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(
                    if (powerHot) shellConfig.dangerColor.copy(alpha = 0.22f)
                    else shellConfig.accentColor.copy(alpha = 0.14f),
                )
                .border(
                    0.5.dp,
                    if (powerHot) shellConfig.dangerColor.copy(alpha = 0.6f)
                    else shellConfig.accentColor.copy(alpha = 0.4f),
                    RoundedCornerShape(5.dp),
                )
                .clickable(onClick = onOpenPowerMonitor)
                .padding(horizontal = 5.dp, vertical = 2.dp)
                .testTag("panel_power_mode_pill"),
        ) {
            Text(
                text = powerBadge,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = if (powerHot) shellConfig.dangerColor else shellConfig.accentColor,
            )
        }
        Spacer(Modifier.width(5.dp))
        if (shellConfig.showRamTray) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (isRootActive) shellConfig.accentColor else shellConfig.secondaryColor),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = "${ramPercent}%",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                color = shellConfig.mutedColor,
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = clockText,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.5.sp,
            color = shellConfig.textColor,
        )
        IconButton(onClick = onToggleKeyboard, modifier = Modifier.size(34.dp).testTag("panel_keyboard_toggle")) {
            Icon(
                imageVector = Icons.Outlined.Keyboard,
                contentDescription = "Toggle PC keyboard",
                tint = if (pcKeyboardVisible) shellConfig.accentColor else shellConfig.mutedColor,
                modifier = Modifier.size(18.dp),
            )
        }
        IconButton(onClick = onOpenPower, modifier = Modifier.size(34.dp).testTag("panel_power_button")) {
            Icon(
                imageVector = Icons.Outlined.PowerSettingsNew,
                contentDescription = "Power menu",
                tint = shellConfig.dangerColor,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@Composable
private fun StandaloneEditorWindow(
    fileName: String,
    content: String,
    isDirty: Boolean,
    onContentChange: (String) -> Unit,
    onSave: () -> Unit,
    onRun: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (isDirty) "$fileName * (auto-saved draft)" else fileName,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = if (isDirty) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRun) { Text("Run") }
            IconButton(onClick = onSave, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Outlined.Save, contentDescription = "Save", modifier = Modifier.size(17.dp))
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
            BasicTextField(
                value = content,
                onValueChange = onContentChange,
                textStyle = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.5.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.weight(1f).padding(end = 10.dp),
            )
        }
    }
}
