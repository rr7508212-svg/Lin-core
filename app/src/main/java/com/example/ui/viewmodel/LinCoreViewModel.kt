package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.browser.BrowserDownloadState
import com.example.core.browser.DownloadPipeline
import com.example.core.design.DesignActionType
import com.example.core.design.DesignDocument
import com.example.core.design.DesignHistoryStack
import com.example.core.design.DesignLayer
import com.example.core.design.FigmaDesignEngine
import com.example.core.distro.DistroCatalog
import com.example.core.distro.DistroInstallState
import com.example.core.distro.DistroManager
import com.example.core.distro.DistroTemplate
import com.example.core.files.FileWorkspaceManager
import com.example.core.files.WorkspaceFileItem
import com.example.core.kernel.KernelSnapshot
import com.example.core.kernel.KernelTelemetry
import com.example.core.keyboard.PcKeyEvent
import com.example.core.keyboard.PcKeyboardState
import com.example.core.keyboard.PcSpecialKey
import com.example.core.power.PowerGovernorEngine
import com.example.core.power.PowerProfileMode
import com.example.core.power.PowerTelemetrySnapshot
import com.example.core.power.WorkloadSignals
import com.example.core.root.ChrootMountState
import com.example.core.root.RootManager
import com.example.core.root.RootReadinessReport
import com.example.core.root.RootStatus
import com.example.core.session.DesktopSessionSnapshot
import com.example.core.session.SavedBrowserTab
import com.example.core.session.SavedTerminalTab
import com.example.core.session.SavedWindowRecord
import com.example.core.session.SessionPersistence
import com.example.core.shell.ShellManager
import com.example.core.shell.ShellMode
import com.example.core.shell.TerminalSession
import com.example.core.shellconfig.ShellConfig
import com.example.core.shellconfig.ShellConfigEngine
import com.example.core.remote.RemoteHostManager
import com.example.core.remote.RemoteHostProfile
import com.example.core.vnc.VncClient
import com.example.core.winapps.PeInspectionReport
import com.example.core.winapps.PeInspector
import com.example.core.winapps.WindowsAppManager
import com.example.core.winapps.WindowsAppTemplate
import com.example.core.winapps.WindowsDownloadState
import com.example.core.winapps.WindowsRunnerStatus
import com.example.data.local.BookmarkEntity
import com.example.data.local.CommandHistoryEntity
import com.example.data.local.DistroEntity
import com.example.data.local.DownloadEntity
import com.example.data.local.LinCoreDatabase
import com.example.data.local.PreferencesManager
import com.example.data.local.SnippetEntity
import com.example.data.local.UserPreferences
import com.example.ui.desktop.BootStatusUi
import com.example.ui.desktop.BrowserTab
import com.example.ui.desktop.DesktopAppType
import com.example.ui.desktop.DesktopWindow
import com.example.ui.desktop.FIREFOX_HOME_URL
import com.example.ui.desktop.LinuxSettingsCategory
import com.example.ui.desktop.WindowSnapMode
import com.example.ui.screens.WorkspaceWorkflow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import java.lang.ref.WeakReference
import java.util.UUID

data class FileBrowserUiState(
    val rootLabel: String = "~ (Home)",
    val rootDir: File? = null,
    val currentDir: File? = null,
    val items: List<WorkspaceFileItem> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val openFile: File? = null,
    val editorContent: String = "",
    val editorOriginalContent: String = "",
    val editorError: String? = null,
    val isEditorLoading: Boolean = false,
) {
    val isEditorDirty: Boolean get() = editorContent != editorOriginalContent
}

class LinCoreViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val database = LinCoreDatabase.getInstance(appContext)
    val preferencesManager = PreferencesManager(appContext)
    val shellManager = ShellManager(appContext, viewModelScope)
    val distroManager = DistroManager(appContext)
    val fileManager = FileWorkspaceManager(appContext)
    val downloadPipeline = DownloadPipeline(fileManager.downloadsDir, appContext)
    val windowsAppManager = WindowsAppManager(appContext, fileManager.downloadsDir)
    val remoteHostManager = RemoteHostManager(fileManager.homeDir)
    val vncClient = VncClient(viewModelScope)

    val preferences: StateFlow<UserPreferences> = preferencesManager.preferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val installedDistros: StateFlow<List<DistroEntity>> = database.distroDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val snippets: StateFlow<List<SnippetEntity>> = database.snippetDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bookmarks: StateFlow<List<BookmarkEntity>> = database.bookmarkDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloads: StateFlow<List<DownloadEntity>> = database.downloadDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sessions: StateFlow<List<TerminalSession>> = shellManager.sessions
    val activeSessionId: StateFlow<String?> = shellManager.activeSessionId
    val installState: StateFlow<DistroInstallState> = distroManager.installState
    val downloadState: StateFlow<BrowserDownloadState> = downloadPipeline.state
    val windowsDownloadState: StateFlow<WindowsDownloadState> = windowsAppManager.downloadState

    private val _windowsFiles = MutableStateFlow<List<PeInspectionReport>>(emptyList())
    val windowsFiles: StateFlow<List<PeInspectionReport>> = _windowsFiles.asStateFlow()

    private val _windowsRunners = MutableStateFlow<List<WindowsRunnerStatus>>(emptyList())
    val windowsRunners: StateFlow<List<WindowsRunnerStatus>> = _windowsRunners.asStateFlow()

    private val _remoteHosts = MutableStateFlow<List<RemoteHostProfile>>(emptyList())
    val remoteHosts: StateFlow<List<RemoteHostProfile>> = _remoteHosts.asStateFlow()

    private val _probingHostIds = MutableStateFlow<Set<String>>(emptySet())
    val probingHostIds: StateFlow<Set<String>> = _probingHostIds.asStateFlow()

    // Boot State
    private val _bootState = MutableStateFlow(BootStatusUi(isBooting = true))
    val bootState: StateFlow<BootStatusUi> = _bootState.asStateFlow()

    // Desktop Shell Config (hot-reloadable ~/.config/lincore/shell.json)
    private val _shellConfig = MutableStateFlow(ShellConfig.WorkstationDefault)
    val shellConfig: StateFlow<ShellConfig> = _shellConfig.asStateFlow()

    private val _uiStudioDraftJson = MutableStateFlow("")
    val uiStudioDraftJson: StateFlow<String> = _uiStudioDraftJson.asStateFlow()

    // Figma-Style Visual Desktop Design Document (~/.config/lincore/design.json)
    private val designHistory = DesignHistoryStack()
    private val _designDocument = MutableStateFlow(DesignDocument(showLiveOnDesktop = false))
    val designDocument: StateFlow<DesignDocument> = _designDocument.asStateFlow()
    private val _designCanUndo = MutableStateFlow(false)
    val designCanUndo: StateFlow<Boolean> = _designCanUndo.asStateFlow()
    private val _designCanRedo = MutableStateFlow(false)
    val designCanRedo: StateFlow<Boolean> = _designCanRedo.asStateFlow()

    // Window Manager
    private val _windows = MutableStateFlow<List<DesktopWindow>>(emptyList())
    val windows: StateFlow<List<DesktopWindow>> = _windows.asStateFlow()

    private val _activeWorkspace = MutableStateFlow(1)
    val activeWorkspace: StateFlow<Int> = _activeWorkspace.asStateFlow()

    private val _workspaceCount = MutableStateFlow(1)
    val workspaceCount: StateFlow<Int> = _workspaceCount.asStateFlow()

    private val _focusedWindowId = MutableStateFlow<String?>(null)
    val focusedWindowId: StateFlow<String?> = _focusedWindowId.asStateFlow()

    private val _launcherOpen = MutableStateFlow(false)
    val launcherOpen: StateFlow<Boolean> = _launcherOpen.asStateFlow()

    private val _powerMenuOpen = MutableStateFlow(false)
    val powerMenuOpen: StateFlow<Boolean> = _powerMenuOpen.asStateFlow()

    private val _settingsOpen = MutableStateFlow(false)
    val settingsOpen: StateFlow<Boolean> = _settingsOpen.asStateFlow()

    // PC Keyboard Overlay & explicit Android keyboard gate (off by default)
    private val _pcKeyboardState = MutableStateFlow(PcKeyboardState(visible = false))
    val pcKeyboardState: StateFlow<PcKeyboardState> = _pcKeyboardState.asStateFlow()

    private val _androidKeyboardEnabled = MutableStateFlow(false)
    val androidKeyboardEnabled: StateFlow<Boolean> = _androidKeyboardEnabled.asStateFlow()

    private val _terminalInputText = MutableStateFlow("")
    val terminalInputText: StateFlow<String> = _terminalInputText.asStateFlow()

    private val _activeSettingsCategory = MutableStateFlow<LinuxSettingsCategory?>(null)
    val activeSettingsCategory: StateFlow<LinuxSettingsCategory?> = _activeSettingsCategory.asStateFlow()
    private val _settingsOpenToken = MutableStateFlow(0)
    val settingsOpenToken: StateFlow<Int> = _settingsOpenToken.asStateFlow()

    // Browser Tabs (Firefox Home default)
    private val _browserTabs = MutableStateFlow(
        listOf(BrowserTab("tab-1", "Firefox Home", FIREFOX_HOME_URL)),
    )
    val browserTabs: StateFlow<List<BrowserTab>> = _browserTabs.asStateFlow()

    private val _activeBrowserTabId = MutableStateFlow("tab-1")
    val activeBrowserTabId: StateFlow<String> = _activeBrowserTabId.asStateFlow()

    private val _browserDesktopMode = MutableStateFlow(true)
    val browserDesktopMode: StateFlow<Boolean> = _browserDesktopMode.asStateFlow()

    // Kernel & Root Readiness
    private val _kernelSnapshot = MutableStateFlow(KernelTelemetry.collect(appContext))
    val kernelSnapshot: StateFlow<KernelSnapshot> = _kernelSnapshot.asStateFlow()

    private val _rootReport = MutableStateFlow<RootReadinessReport?>(null)
    val rootReport: StateFlow<RootReadinessReport?> = _rootReport.asStateFlow()

    private val _completedRootSteps = MutableStateFlow<Set<String>>(emptySet())
    val completedRootSteps: StateFlow<Set<String>> = _completedRootSteps.asStateFlow()

    private val _chrootStates = MutableStateFlow<Map<String, ChrootMountState>>(emptyMap())
    val chrootStates: StateFlow<Map<String, ChrootMountState>> = _chrootStates.asStateFlow()

    // Files & Standalone Code Editor
    private val _fileBrowserState = MutableStateFlow(
        FileBrowserUiState(rootDir = fileManager.homeDir, currentDir = fileManager.homeDir),
    )
    val fileBrowserState: StateFlow<FileBrowserUiState> = _fileBrowserState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    val powerTelemetry: StateFlow<PowerTelemetrySnapshot> = PowerGovernorEngine.snapshot

    private var zCounter = 10
    private var autoSaveJob: Job? = null
    private var powerLoopJob: Job? = null
    private var activeMountedDistroId: String? = null
    private var lastInteractionMs: Long = System.currentTimeMillis()
    private var activityRef: WeakReference<android.app.Activity>? = null

    init {
        bootDesktop()
        startAdaptivePowerLoop()
    }

    fun attachActivity(activity: android.app.Activity) {
        activityRef = WeakReference(activity)
        evaluatePowerNow()
    }

    fun detachActivity(activity: android.app.Activity) {
        if (activityRef?.get() === activity) activityRef = null
    }

    fun setPowerProfileMode(mode: PowerProfileMode) {
        viewModelScope.launch {
            preferencesManager.setPowerProfileMode(mode.id)
            evaluatePowerNow(explicitMode = mode)
            showToast("Power mode: ${mode.label}")
        }
    }

    fun refreshPowerTelemetry() {
        evaluatePowerNow()
    }

    private fun markUserInteraction() {
        lastInteractionMs = System.currentTimeMillis()
    }

    private fun buildWorkloadSignals(): WorkloadSignals {
        val shellBusy = shellManager.sessions.value.any { it.state.value.isBusy }
        val distroBusy = installState.value is DistroInstallState.Downloading ||
            installState.value is DistroInstallState.Extracting
        val dlBusy = downloadState.value is BrowserDownloadState.Downloading
        val guiActive = vncClient.state.value is com.example.core.vnc.VncConnectionState.Connected ||
            _chrootStates.value.values.any { it == ChrootMountState.GUI_RUNNING }
        val browserLoading = _browserTabs.value.any { it.isLoading }
        val recentInteraction = (System.currentTimeMillis() - lastInteractionMs) < 12_000L
        return WorkloadSignals(
            activeShellRunning = shellBusy,
            isDownloadingOrExtracting = distroBusy || dlBusy,
            isLocalDisplayRunning = guiActive,
            isBrowserLoading = browserLoading,
            hasActiveUserInteraction = recentInteraction,
        )
    }

    private fun evaluatePowerNow(explicitMode: PowerProfileMode? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val mode = explicitMode ?: PowerProfileMode.fromId(preferences.value.powerProfileMode)
            val isRoot = _rootReport.value?.status == RootStatus.ROOT_ACTIVE
            PowerGovernorEngine.evaluateAndApply(
                context = appContext,
                mode = mode,
                workload = buildWorkloadSignals(),
                isRootActive = isRoot,
                activity = activityRef?.get(),
            )
        }
    }

    private fun startAdaptivePowerLoop() {
        powerLoopJob?.cancel()
        powerLoopJob = viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                val mode = PowerProfileMode.fromId(preferences.value.powerProfileMode)
                val isRoot = _rootReport.value?.status == RootStatus.ROOT_ACTIVE
                val snap = PowerGovernorEngine.evaluateAndApply(
                    context = appContext,
                    mode = mode,
                    workload = buildWorkloadSignals(),
                    isRootActive = isRoot,
                    activity = activityRef?.get(),
                )
                delay(snap.recommendedPollIntervalMs)
            }
        }
    }

    private fun bootDesktop() {
        viewModelScope.launch(Dispatchers.IO) {
            fun logBoot(msg: String, progress: Float) {
                _bootState.update {
                    it.copy(
                        isBooting = true,
                        statusLabel = msg,
                        progressFraction = progress,
                        logs = it.logs + "[BOOT] $msg",
                    )
                }
            }

            logBoot("Initializing on-device Linux workspace…", 0.15f)
            fileManager.ensureStarterScripts()
            if (database.snippetDao().count() == 0) {
                database.snippetDao().insertAll(LinCoreDatabase.seedSnippets)
            }
            if (database.bookmarkDao().count() == 0) {
                database.bookmarkDao().insertAll(LinCoreDatabase.seedBookmarks)
            }

            logBoot("Attaching directly to phone kernel (no remote PC, no VM)…", 0.35f)
            val loadedPrefs = runCatching { preferencesManager.preferences.first() }.getOrDefault(UserPreferences())
            shellManager.updateIdentity(
                username = loadedPrefs.linuxUsername.ifBlank { "user" },
                hostname = loadedPrefs.linuxHostname.ifBlank { "lincore" },
            )
            val snap = KernelTelemetry.collect(appContext, loadedPrefs.customProotPath)
            _kernelSnapshot.value = snap

            logBoot("Inspecting phone bootloader & thermal controls…", 0.55f)
            val rootRep = RootManager.inspect(appContext)
            _rootReport.value = rootRep

            logBoot("Loading ~/.config/lincore/shell.json…", 0.72f)
            val shellCfg = ShellConfigEngine.loadOrCreate(fileManager.homeDir)
            _shellConfig.value = shellCfg
            _designDocument.value = FigmaDesignEngine.loadOrCreate(fileManager.homeDir)

            logBoot("Restoring saved on-device session…", 0.88f)
            val saved = SessionPersistence.load(fileManager.homeDir)
            if (saved != null) {
                _workspaceCount.value = saved.workspaceCount.coerceIn(1, 8)
                _activeWorkspace.value = saved.activeWorkspace.coerceIn(1, _workspaceCount.value)
                _completedRootSteps.value = saved.completedRootSteps
                _browserDesktopMode.value = saved.browserDesktopMode
                _uiStudioDraftJson.value = saved.uiStudioDraftJson

                val migratedTabs = saved.browserTabs.map {
                    val isOldDefault = saved.browserTabs.size == 1 &&
                        it.url == "https://alpinelinux.org/downloads/" &&
                        it.title == "Alpine Linux"
                    if (isOldDefault) BrowserTab(id = it.id, title = "Firefox Home", url = FIREFOX_HOME_URL)
                    else BrowserTab(id = it.id, title = it.title, url = it.url)
                }
                _browserTabs.value = migratedTabs
                _activeBrowserTabId.value = saved.activeBrowserTabId

                val restoredWindows = saved.windows.map { w ->
                    DesktopWindow(
                        id = w.id,
                        appType = DesktopAppType.fromId(w.appType),
                        title = w.title,
                        workspace = w.workspace,
                        xFraction = w.xFraction,
                        yFraction = w.yFraction,
                        widthFraction = w.widthFraction,
                        heightFraction = w.heightFraction,
                        zOrder = w.zOrder,
                        isMinimized = w.isMinimized,
                        isMaximized = w.isMaximized,
                        payload = w.payload,
                    )
                }
                _windows.value = restoredWindows
                zCounter = (restoredWindows.maxOfOrNull { it.zOrder } ?: 0) + 1
                _focusedWindowId.value = saved.activeWindowId ?: restoredWindows.maxByOrNull { it.zOrder }?.id

                // Restore open editor file + unsaved draft buffer!
                if (!saved.editorOpenFilePath.isNullOrBlank()) {
                    val f = File(saved.editorOpenFilePath)
                    val diskText = if (f.exists()) runCatching { f.readText() }.getOrDefault("") else ""
                    _fileBrowserState.update {
                        it.copy(
                            openFile = f,
                            editorContent = if (saved.editorIsDirty) saved.editorDraftContent else diskText,
                            editorOriginalContent = diskText,
                            isEditorLoading = false,
                        )
                    }
                }

                // Restore terminal tabs & transcripts
                if (saved.terminalTabs.isNotEmpty()) {
                    saved.terminalTabs.forEach { t ->
                        val session = shellManager.createHostSession(snap, title = t.title)
                        session.restoreTranscript(t.recentTranscript, t.cwd)
                    }
                } else {
                    shellManager.ensureDefaultSession(snap)
                }

                val startDir = saved.filesCurrentDirPath?.let(::File)?.takeIf { it.isDirectory }
                    ?: fileManager.homeDir
                refreshFiles(startDir)
            } else {
                shellManager.ensureDefaultSession(snap)
                refreshFiles(fileManager.homeDir)
                // Open Terminal by default on first launch
                openApp(DesktopAppType.TERMINAL)
            }

            activeMountedDistroId = saved?.lastDistroIdForVnc

            // Re-attach to any in-flight background DownloadManager download from before app restart
            if (downloadPipeline.hasActiveOrPersistedSystemDownload()) {
                viewModelScope.launch(Dispatchers.IO) {
                    val res = downloadPipeline.attachToPersistedSystemDownloadIfAny() ?: return@launch
                    res.onSuccess { (file, size) ->
                        val url = downloadPipeline.lastPendingMeta?.url.orEmpty()
                        database.downloadDao().insert(
                            DownloadEntity(
                                fileName = file.name,
                                filePath = file.absolutePath,
                                sourceUrl = url,
                                sizeBytes = size,
                            ),
                        )
                        refreshFiles()
                        showToast("Downloaded ${file.name} → ~/Downloads")
                    }
                }
            }
            _windowsRunners.value = windowsAppManager.detectExternalRunners()
            _windowsFiles.value = windowsAppManager.scanInstalledWindowsFiles()
            _remoteHosts.value = remoteHostManager.loadHosts()
            logBoot("Desktop ready (${snap.sysname} ${snap.kernelRelease})", 1.0f)
            _bootState.update { it.copy(isBooting = false, progressFraction = 1f) }
        }
    }

    // ---- Local Linux Identity ----

    fun saveLinuxAccount(username: String, displayName: String, hostname: String) {
        val cleanUser = username.trim().lowercase().replace(Regex("[^a-z0-9_-]"), "").ifBlank { "user" }
        val cleanHost = hostname.trim().lowercase().replace(Regex("[^a-z0-9-]"), "").ifBlank { "lincore" }
        shellManager.updateIdentity(cleanUser, cleanHost)
        viewModelScope.launch {
            preferencesManager.saveLinuxAccount(cleanUser, displayName, cleanHost)
            showToast("Saved account: $cleanUser@$cleanHost")
        }
    }

    // ---- Window Manager ----

    fun openApp(appType: DesktopAppType, customTitle: String? = null, payload: String = "") {
        markUserInteraction()
        _launcherOpen.value = false
        val existing = _windows.value.firstOrNull { it.appType == appType && it.workspace == _activeWorkspace.value }
        if (existing != null) {
            _windows.update { list ->
                list.map {
                    if (it.id == existing.id) {
                        it.copy(
                            isMinimized = false,
                            zOrder = ++zCounter,
                            title = customTitle ?: it.title,
                            payload = if (payload.isNotEmpty()) payload else it.payload,
                        )
                    } else it
                }
            }
            _focusedWindowId.value = existing.id
            scheduleAutoSave()
            return
        }

        val countOnWs = _windows.value.count { it.workspace == _activeWorkspace.value }
        val offsetStep = (countOnWs % 4) * 0.025f
        val newWin = DesktopWindow(
            id = UUID.randomUUID().toString(),
            appType = appType,
            title = customTitle ?: appType.label,
            workspace = _activeWorkspace.value,
            xFraction = (0.03f + offsetStep).coerceAtMost(0.18f),
            yFraction = (0.03f + offsetStep).coerceAtMost(0.18f),
            widthFraction = appType.defaultWidthFraction,
            heightFraction = appType.defaultHeightFraction,
            zOrder = ++zCounter,
            isMinimized = false,
            isMaximized = false,
            payload = payload,
        )
        _windows.update { it + newWin }
        _focusedWindowId.value = newWin.id
        scheduleAutoSave()
    }

    fun focusWindow(windowId: String) {
        _windows.update { list ->
            list.map {
                if (it.id == windowId) it.copy(zOrder = ++zCounter, isMinimized = false) else it
            }
        }
        _focusedWindowId.value = windowId
    }

    fun moveWindow(windowId: String, dx: Float, dy: Float) {
        _windows.update { list ->
            list.map { w ->
                if (w.id == windowId) {
                    w.copy(
                        xFraction = (w.xFraction + dx).coerceIn(0f, (1f - w.widthFraction).coerceAtLeast(0f)),
                        yFraction = (w.yFraction + dy).coerceIn(0f, (1f - w.heightFraction).coerceAtLeast(0f)),
                    )
                } else w
            }
        }
        scheduleAutoSave()
    }

    fun resizeWindow(windowId: String, dw: Float, dh: Float) {
        _windows.update { list ->
            list.map { w ->
                if (w.id == windowId) {
                    w.copy(
                        widthFraction = (w.widthFraction + dw).coerceIn(0.45f, 1f - w.xFraction),
                        heightFraction = (w.heightFraction + dh).coerceIn(0.32f, 1f - w.yFraction),
                    )
                } else w
            }
        }
        scheduleAutoSave()
    }

    fun minimizeWindow(windowId: String) {
        _windows.update { list ->
            list.map { if (it.id == windowId) it.copy(isMinimized = true) else it }
        }
        if (_focusedWindowId.value == windowId) {
            _focusedWindowId.value = _windows.value
                .filter { it.workspace == _activeWorkspace.value && !it.isMinimized }
                .maxByOrNull { it.zOrder }?.id
        }
        viewModelScope.launch(Dispatchers.IO) { saveSessionSnapshotInternal() }
    }

    fun toggleMaximizeWindow(windowId: String) {
        _windows.update { list ->
            list.map {
                if (it.id == windowId) it.copy(isMaximized = !it.isMaximized, zOrder = ++zCounter) else it
            }
        }
        _focusedWindowId.value = windowId
        scheduleAutoSave()
    }

    fun closeWindow(windowId: String) {
        _windows.update { list -> list.filterNot { it.id == windowId } }
        if (_focusedWindowId.value == windowId) {
            _focusedWindowId.value = _windows.value
                .filter { it.workspace == _activeWorkspace.value && !it.isMinimized }
                .maxByOrNull { it.zOrder }?.id
        }
        viewModelScope.launch(Dispatchers.IO) { saveSessionSnapshotInternal() }
    }

    fun switchWorkspace(workspace: Int) {
        val target = workspace.coerceIn(1, _workspaceCount.value)
        _activeWorkspace.value = target
        _focusedWindowId.value = _windows.value
            .filter { it.workspace == target && !it.isMinimized }
            .maxByOrNull { it.zOrder }?.id
        scheduleAutoSave()
    }

    fun addWorkspace() {
        val current = _workspaceCount.value
        if (current >= 8) {
            showToast("Maximum 8 workspaces reached")
            return
        }
        val next = current + 1
        _workspaceCount.value = next
        _activeWorkspace.value = next
        _focusedWindowId.value = null
        viewModelScope.launch(Dispatchers.IO) { saveSessionSnapshotInternal() }
        showToast("Added Workspace $next (long-press a workspace to remove)")
    }

    fun removeWorkspace(workspace: Int) {
        val current = _workspaceCount.value
        if (current <= 1 || workspace !in 1..current) return
        val fallbackWs = (workspace - 1).coerceAtLeast(1)
        _windows.update { list ->
            list.map { w ->
                when {
                    w.workspace == workspace -> w.copy(workspace = fallbackWs)
                    w.workspace > workspace -> w.copy(workspace = w.workspace - 1)
                    else -> w
                }
            }
        }
        val newCount = current - 1
        _workspaceCount.value = newCount
        val nextActive = when {
            _activeWorkspace.value == workspace -> fallbackWs
            _activeWorkspace.value > workspace -> _activeWorkspace.value - 1
            else -> _activeWorkspace.value
        }.coerceIn(1, newCount)
        _activeWorkspace.value = nextActive
        _focusedWindowId.value = _windows.value
            .filter { it.workspace == nextActive && !it.isMinimized }
            .maxByOrNull { it.zOrder }?.id
        viewModelScope.launch(Dispatchers.IO) { saveSessionSnapshotInternal() }
        showToast("Removed Workspace $workspace")
    }

    fun cycleWindowFocus() {
        val wsWins = _windows.value.filter { it.workspace == _activeWorkspace.value }
        if (wsWins.isEmpty()) return
        val currentIdx = wsWins.indexOfFirst { it.id == _focusedWindowId.value }
        val next = wsWins[(currentIdx + 1) % wsWins.size]
        focusWindow(next.id)
    }

    fun toggleLauncher() {
        _launcherOpen.value = !_launcherOpen.value
    }

    fun setPowerMenuOpen(open: Boolean) {
        _powerMenuOpen.value = open
    }

    fun setSettingsOpen(open: Boolean) {
        _settingsOpen.value = open
    }

    // ---- Shell Config / UI Studio ----

    fun updateShellConfig(config: ShellConfig) {
        _shellConfig.value = config
        viewModelScope.launch(Dispatchers.IO) {
            ShellConfigEngine.save(fileManager.homeDir, config)
        }
        scheduleAutoSave()
    }

    fun applyShellJson(rawJson: String): Result<ShellConfig> {
        val result = ShellConfigEngine.saveRawAndParse(fileManager.homeDir, rawJson)
        result.onSuccess { cfg ->
            _shellConfig.value = cfg
            _uiStudioDraftJson.value = ""
            showToast("Hot-reloaded shell.json")
            scheduleAutoSave()
        }
        return result
    }

    fun applyShellPreset(presetId: String) {
        val cfg = ShellConfig.forPreset(presetId)
        updateShellConfig(cfg)
        showToast("Applied ${presetId.replaceFirstChar { it.uppercase() }} layout")
    }

    fun updateUiStudioDraft(draft: String) {
        _uiStudioDraftJson.value = draft
        scheduleAutoSave()
    }

    // ---- Figma-Style Visual Design Canvas ----
    private var designSaveJob: Job? = null

    fun updateDesignDocument(next: DesignDocument, pushUndo: Boolean) {
        if (pushUndo) {
            designHistory.pushSnapshot(_designDocument.value)
        }
        val wasLive = _designDocument.value.showLiveOnDesktop
        _designDocument.value = next
        _designCanUndo.value = designHistory.canUndo
        _designCanRedo.value = designHistory.canRedo
        if (!wasLive && next.showLiveOnDesktop) {
            showToast("Custom design published LIVE to desktop!")
        }
        // Debounce disk writes to avoid hammering flash storage during drags
        designSaveJob?.cancel()
        designSaveJob = viewModelScope.launch(Dispatchers.IO) {
            delay(450L)
            FigmaDesignEngine.save(fileManager.homeDir, next)
        }
    }

    fun undoDesign() {
        val prev = designHistory.undo(_designDocument.value) ?: return
        _designDocument.value = prev
        _designCanUndo.value = designHistory.canUndo
        _designCanRedo.value = designHistory.canRedo
        viewModelScope.launch(Dispatchers.IO) {
            FigmaDesignEngine.save(fileManager.homeDir, prev)
        }
    }

    fun redoDesign() {
        val next = designHistory.redo(_designDocument.value) ?: return
        _designDocument.value = next
        _designCanUndo.value = designHistory.canUndo
        _designCanRedo.value = designHistory.canRedo
        viewModelScope.launch(Dispatchers.IO) {
            FigmaDesignEngine.save(fileManager.homeDir, next)
        }
    }

    fun resetStarterDesign() {
        updateDesignDocument(
            DesignDocument(showLiveOnDesktop = _designDocument.value.showLiveOnDesktop),
            pushUndo = true,
        )
        showToast("Reset artboard to starter layers")
    }

    fun triggerDesignAction(layer: DesignLayer) {
        when (layer.action) {
            DesignActionType.NONE -> Unit
            DesignActionType.OPEN_FILES -> openApp(DesktopAppType.FILES)
            DesignActionType.OPEN_BROWSER -> openApp(DesktopAppType.BROWSER)
            DesignActionType.OPEN_TERMINAL -> openApp(DesktopAppType.TERMINAL)
            DesignActionType.OPEN_EDITOR -> openApp(DesktopAppType.EDITOR)
            DesignActionType.OPEN_MONITOR -> openApp(DesktopAppType.MONITOR)
            DesignActionType.OPEN_DISTROS -> openApp(DesktopAppType.DISTROS)
            DesignActionType.OPEN_DISPLAY -> openApp(DesktopAppType.VNC)
            DesignActionType.OPEN_UI_STUDIO -> openApp(DesktopAppType.UI_STUDIO)
            DesignActionType.TOGGLE_KEYBOARD -> togglePcKeyboard()
            DesignActionType.OPEN_POWER -> setPowerMenuOpen(true)
            DesignActionType.RUN_COMMAND -> {
                if (layer.commandPayload.isNotBlank()) {
                    executeCommand(layer.commandPayload, switchToTerminal = true)
                }
            }
        }
    }

    // ---- PC Keyboard Overlay & Global Key Routing ----

    fun togglePcKeyboard() {
        if (_androidKeyboardEnabled.value) {
            _androidKeyboardEnabled.value = false
            _pcKeyboardState.update { it.copy(visible = false) }
            return
        }
        val nextVisible = !_pcKeyboardState.value.visible
        _pcKeyboardState.update { it.copy(visible = nextVisible) }
    }

    fun hidePcKeyboard() {
        _pcKeyboardState.update { it.copy(visible = false) }
    }

    fun enableAndroidKeyboardAndHidePc() {
        _pcKeyboardState.update { it.copy(visible = false) }
        _androidKeyboardEnabled.value = true
    }

    fun disableAndroidKeyboard() {
        _androidKeyboardEnabled.value = false
    }

    fun updateTerminalInputText(text: String) {
        _terminalInputText.value = text
    }

    fun togglePcFunctionRow() = _pcKeyboardState.update { it.copy(showFunctionRow = !it.showFunctionRow) }
    fun togglePcCtrl() = _pcKeyboardState.update { it.copy(ctrl = !it.ctrl) }
    fun togglePcAlt() = _pcKeyboardState.update { it.copy(alt = !it.alt) }
    fun togglePcShift() = _pcKeyboardState.update { it.copy(shift = !it.shift) }
    fun togglePcCaps() = _pcKeyboardState.update { it.copy(capsLock = !it.capsLock) }
    fun togglePcSuper() = _pcKeyboardState.update { it.copy(superKey = !it.superKey) }

    fun handlePcKeyEvent(event: PcKeyEvent) {
        // Consume one-shot sticky modifiers after non-modifier press
        _pcKeyboardState.update { it.copy(ctrl = false, alt = false, shift = false, superKey = false) }

        // Global PC shortcuts
        if (event.key == PcSpecialKey.SUPER) {
            toggleLauncher()
            return
        }
        if (event.key == PcSpecialKey.ESCAPE && _launcherOpen.value) {
            _launcherOpen.value = false
            return
        }
        if (event.alt && event.key == PcSpecialKey.TAB) {
            cycleWindowFocus()
            return
        }
        if (event.ctrl && event.char?.lowercaseChar() == 't') {
            val focused = _windows.value.firstOrNull { it.id == _focusedWindowId.value }?.appType
            if (focused == DesktopAppType.BROWSER) newBrowserTab(FIREFOX_HOME_URL)
            else newHostTab()
            return
        }
        if (event.ctrl && event.char?.lowercaseChar() == 'w') {
            _focusedWindowId.value?.let { closeWindow(it) }
            return
        }
        if (event.ctrl && event.char?.lowercaseChar() == 's') {
            val focused = _windows.value.firstOrNull { it.id == _focusedWindowId.value }?.appType
            if (focused == DesktopAppType.EDITOR) saveEditorFile()
            else if (focused == DesktopAppType.UI_STUDIO && _uiStudioDraftJson.value.isNotBlank()) {
                applyShellJson(_uiStudioDraftJson.value)
            }
            return
        }

        val focusedApp = _windows.value.firstOrNull { it.id == _focusedWindowId.value }?.appType
        when (focusedApp) {
            DesktopAppType.VNC -> {
                val sym = event.toX11KeySym()
                if (event.ctrl) vncClient.sendKey(0xFFE3, true)
                if (event.alt) vncClient.sendKey(0xFFE9, true)
                vncClient.sendKeyTap(sym)
                if (event.ctrl) vncClient.sendKey(0xFFE3, false)
                if (event.alt) vncClient.sendKey(0xFFE9, false)
            }
            DesktopAppType.EDITOR -> {
                val current = _fileBrowserState.value.editorContent
                val updated = when (event.key) {
                    PcSpecialKey.ENTER -> "$current\n"
                    PcSpecialKey.BACKSPACE -> current.dropLast(1)
                    PcSpecialKey.TAB -> "$current  "
                    PcSpecialKey.CHAR -> event.char?.let { current + it } ?: current
                    else -> current
                }
                if (updated != current) updateEditorContent(updated)
            }
            else -> {
                // Default route to active Terminal session
                val session = shellManager.activeSession() ?: return
                if (event.ctrl && event.char != null) {
                    session.sendControlChar(event.char)
                    return
                }
                when (event.key) {
                    PcSpecialKey.ENTER -> {
                        val cmd = _terminalInputText.value
                        _terminalInputText.value = ""
                        executeCommand(cmd, switchToTerminal = focusedApp != DesktopAppType.TERMINAL)
                    }
                    PcSpecialKey.BACKSPACE -> {
                        val cur = _terminalInputText.value
                        if (cur.isNotEmpty()) _terminalInputText.value = cur.dropLast(1)
                    }
                    PcSpecialKey.TAB -> {
                        _terminalInputText.value = session.tabComplete(_terminalInputText.value)
                    }
                    PcSpecialKey.ARROW_UP -> {
                        session.navigateHistoryUp()?.let {
                            _terminalInputText.value = it
                        }
                    }
                    PcSpecialKey.ARROW_DOWN -> {
                        _terminalInputText.value = session.navigateHistoryDown()
                    }
                    PcSpecialKey.CHAR -> {
                        event.char?.let { _terminalInputText.value += it }
                    }
                    else -> Unit
                }
            }
        }
    }

    // ---- Power Lifecycle: Save, Shutdown (Zero Background), Restart, Fresh Session ----

    fun saveSessionSnapshotBlocking() {
        runBlocking(Dispatchers.IO) {
            saveSessionSnapshotInternal()
        }
    }

    private fun scheduleAutoSave() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch(Dispatchers.IO) {
            delay(600L)
            saveSessionSnapshotInternal()
        }
    }

    private fun saveSessionSnapshotInternal() {
        val fState = _fileBrowserState.value
        val tTabs = shellManager.sessions.value.map { s ->
            val st = s.state.value
            SavedTerminalTab(
                title = st.title,
                cwd = st.cwd,
                recentTranscript = s.getTranscriptForSave(),
                mode = st.mode.name,
            )
        }
        val snap = DesktopSessionSnapshot(
            setupComplete = true,
            activeWorkspace = _activeWorkspace.value,
            workspaceCount = _workspaceCount.value,
            activeWindowId = _focusedWindowId.value,
            windows = _windows.value.map { w ->
                SavedWindowRecord(
                    id = w.id,
                    appType = w.appType.id,
                    title = w.title,
                    workspace = w.workspace,
                    xFraction = w.xFraction,
                    yFraction = w.yFraction,
                    widthFraction = w.widthFraction,
                    heightFraction = w.heightFraction,
                    zOrder = w.zOrder,
                    isMinimized = w.isMinimized,
                    isMaximized = w.isMaximized,
                    payload = w.payload,
                )
            },
            browserTabs = _browserTabs.value.map { SavedBrowserTab(it.id, it.title, it.url) },
            activeBrowserTabId = _activeBrowserTabId.value,
            browserDesktopMode = _browserDesktopMode.value,
            editorOpenFilePath = fState.openFile?.absolutePath,
            editorDraftContent = fState.editorContent,
            editorIsDirty = fState.isEditorDirty,
            filesCurrentDirPath = fState.currentDir?.absolutePath,
            uiStudioDraftJson = _uiStudioDraftJson.value,
            terminalTabs = tTabs,
            completedRootSteps = _completedRootSteps.value,
            lastDistroIdForVnc = activeMountedDistroId,
        )
        SessionPersistence.save(fileManager.homeDir, snap)
    }

    fun powerOff(onRemoveFromBackground: () -> Unit) {
        _powerMenuOpen.value = false
        viewModelScope.launch(Dispatchers.IO) {
            saveSessionSnapshotInternal()
            vncClient.disconnect()
            downloadPipeline.cancel()
            distroManager.cancelActiveJob()
            // Restore stock CPU/GPU governors cleanly before shutting down
            PowerGovernorEngine.restoreDefaultsOnShutdown(
                isRootActive = _rootReport.value?.status == RootStatus.ROOT_ACTIVE,
            )
            // Unmount any active rooted chroot safely before terminating
            activeMountedDistroId?.let { id ->
                val rf = distroManager.getRootfsDir(id)
                if (rf.exists()) RootManager.unmountChroot(rf)
            }
            shellManager.shutdownAll()
            viewModelScope.launch(Dispatchers.Main) {
                onRemoveFromBackground()
            }
        }
    }

    fun restartDesktop() {
        _powerMenuOpen.value = false
        viewModelScope.launch(Dispatchers.IO) {
            saveSessionSnapshotInternal()
            vncClient.disconnect()
            shellManager.shutdownAll()
            _windows.value = emptyList()
            bootDesktop()
        }
    }

    fun freshSession() {
        _powerMenuOpen.value = false
        _windows.value = emptyList()
        _workspaceCount.value = 1
        _activeWorkspace.value = 1
        openApp(DesktopAppType.TERMINAL)
        showToast("Started fresh window session (all saved files kept)")
        scheduleAutoSave()
    }

    // ---- Browser ----

    fun selectBrowserTab(tabId: String) {
        _activeBrowserTabId.value = tabId
        scheduleAutoSave()
    }

    fun newBrowserTab(url: String = FIREFOX_HOME_URL) {
        val id = "tab-${System.currentTimeMillis() % 100000}"
        val title = if (url == FIREFOX_HOME_URL) "Firefox Home" else "New Tab"
        _browserTabs.update { it + BrowserTab(id, title, url) }
        _activeBrowserTabId.value = id
        scheduleAutoSave()
    }

    fun openWebUrlInFirefox(url: String) {
        val resolved = url.ifBlank { FIREFOX_HOME_URL }
        if (resolved == FIREFOX_HOME_URL) {
            val existingHome = _browserTabs.value.firstOrNull { it.url == FIREFOX_HOME_URL }
            if (existingHome != null) _activeBrowserTabId.value = existingHome.id
            else newBrowserTab(FIREFOX_HOME_URL)
        } else {
            newBrowserTab(resolved)
        }
        openApp(DesktopAppType.BROWSER)
    }

    fun closeBrowserTab(tabId: String) {
        val remaining = _browserTabs.value.filterNot { it.id == tabId }
        if (remaining.isEmpty()) {
            newBrowserTab(FIREFOX_HOME_URL)
            return
        }
        _browserTabs.value = remaining
        if (_activeBrowserTabId.value == tabId) {
            _activeBrowserTabId.value = remaining.last().id
        }
        scheduleAutoSave()
    }

    fun updateBrowserTab(id: String, title: String?, url: String?, loading: Boolean?) {
        _browserTabs.update { list ->
            list.map { t ->
                if (t.id == id) t.copy(
                    title = title?.takeIf { it.isNotBlank() } ?: t.title,
                    url = url?.takeIf { it.isNotBlank() } ?: t.url,
                    isLoading = loading ?: t.isLoading,
                ) else t
            }
        }
        scheduleAutoSave()
    }

    fun toggleBrowserDesktopMode() {
        _browserDesktopMode.value = !_browserDesktopMode.value
        scheduleAutoSave()
    }

    fun startBrowserDownload(url: String, contentDisposition: String?, userAgent: String?) {
        viewModelScope.launch {
            val res = downloadPipeline.download(url, contentDisposition, userAgent)
            res.onSuccess { (file, size) ->
                database.downloadDao().insert(
                    DownloadEntity(
                        fileName = file.name,
                        filePath = file.absolutePath,
                        sourceUrl = url,
                        sizeBytes = size,
                    ),
                )
                refreshFiles()
                if (PeInspector.isWindowsPackageFile(file.name)) {
                    refreshWindowsApps()
                    showToast("Downloaded Windows package ${file.name} → WinApps")
                } else {
                    showToast("Downloaded ${file.name} → ~/Downloads")
                }
            }.onFailure { err ->
                if (err !is InterruptedException) showToast(err.message ?: "Download failed")
            }
        }
    }

    fun resumeBrowserDownload() {
        viewModelScope.launch {
            val url = downloadPipeline.lastPendingMeta?.url.orEmpty()
            val res = downloadPipeline.resumeLast()
            res.onSuccess { (file, size) ->
                database.downloadDao().insert(
                    DownloadEntity(
                        fileName = file.name,
                        filePath = file.absolutePath,
                        sourceUrl = url,
                        sizeBytes = size,
                    ),
                )
                refreshFiles()
                if (PeInspector.isWindowsPackageFile(file.name)) {
                    refreshWindowsApps()
                    showToast("Downloaded Windows package ${file.name} → WinApps")
                } else {
                    showToast("Downloaded ${file.name} → ~/Downloads")
                }
            }.onFailure { err ->
                if (err !is InterruptedException) showToast(err.message ?: "Resume failed")
            }
        }
    }

    fun toggleBookmark(title: String, url: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = bookmarks.value.firstOrNull { it.url == url }
            if (existing != null) {
                database.bookmarkDao().delete(existing)
                showToast("Removed bookmark")
            } else {
                database.bookmarkDao().insert(BookmarkEntity(title = title.ifBlank { url }.take(28), url = url))
                showToast("Bookmarked")
            }
        }
    }

    fun openDownloadsFolder() {
        switchFileRoot("~/Downloads", fileManager.downloadsDir)
        openApp(DesktopAppType.FILES)
    }

    // ---- Root Readiness & Rooted Chroot GUI ----

    fun recheckRoot() {
        viewModelScope.launch {
            val rep = RootManager.inspect(appContext)
            _rootReport.value = rep
            _kernelSnapshot.value = KernelTelemetry.collect(appContext, preferences.value.customProotPath)
            showToast(
                if (rep.status == RootStatus.ROOT_ACTIVE) "Root verified! Native chroot unlocked."
                else "No active root (su) detected yet.",
            )
        }
    }

    fun toggleRootStep(stepId: String) {
        _completedRootSteps.update { cur ->
            if (cur.contains(stepId)) cur - stepId else cur + stepId
        }
        scheduleAutoSave()
    }

    fun bootstrapRootedGui(distro: DistroEntity) {
        viewModelScope.launch {
            val rf = File(distro.rootfsPath)
            val mountRes = RootManager.mountChroot(rf, fileManager.downloadsDir)
            if (mountRes.isFailure) {
                showToast("Mount failed: ${mountRes.exceptionOrNull()?.message}")
                return@launch
            }
            activeMountedDistroId = distro.id
            _chrootStates.update { it + (distro.id to ChrootMountState.MOUNTED) }
            val cmd = RootManager.buildGuiBootstrapCommand(rf, distro.packageManager)
            openApp(DesktopAppType.TERMINAL)
            executeCommand(cmd)
            showToast("Installing on-device XFCE4 desktop inside ${distro.name}…")
        }
    }

    fun launchRootedGui(distro: DistroEntity) {
        viewModelScope.launch {
            val rf = File(distro.rootfsPath)
            val mountRes = RootManager.mountChroot(rf, fileManager.downloadsDir)
            if (mountRes.isFailure) {
                showToast("Mount failed: ${mountRes.exceptionOrNull()?.message}")
                return@launch
            }
            activeMountedDistroId = distro.id
            val startScript = RootManager.buildStartVncScript(rf)
            val res = RootManager.runRootCommand(startScript)
            if (res.isFailure || res.getOrDefault("").contains("VNC_MISSING")) {
                showToast("Linux desktop packages not installed yet — tap Setup XFCE Desktop first.")
                return@launch
            }
            _chrootStates.update { it + (distro.id to ChrootMountState.GUI_RUNNING) }
            openApp(DesktopAppType.VNC, customTitle = "${distro.name} Desktop")
            delay(800L)
            vncClient.connect("127.0.0.1", 5901)
            evaluatePowerNow()
            scheduleAutoSave()
        }
    }

    fun stopAndUnmountChroot(distro: DistroEntity) {
        viewModelScope.launch {
            vncClient.disconnect()
            RootManager.unmountChroot(File(distro.rootfsPath))
            if (activeMountedDistroId == distro.id) activeMountedDistroId = null
            _chrootStates.update { it + (distro.id to ChrootMountState.UNMOUNTED) }
            showToast("Stopped GUI and cleanly unmounted ${distro.name}")
        }
    }

    // ---- Existing Terminal, Distro, File, Snippet, Prefs methods ----

    fun consumeToast() { _toastMessage.value = null }
    fun showToast(msg: String) { _toastMessage.value = msg }

    fun refreshKernel() {
        viewModelScope.launch(Dispatchers.IO) {
            _kernelSnapshot.value = KernelTelemetry.collect(appContext, preferences.value.customProotPath)
        }
    }

    fun newHostTab() {
        shellManager.createHostSession(_kernelSnapshot.value)
        openApp(DesktopAppType.TERMINAL)
        scheduleAutoSave()
    }

    fun closeTab(sessionId: String) {
        shellManager.closeSession(sessionId, _kernelSnapshot.value)
        scheduleAutoSave()
    }

    fun selectSession(sessionId: String) {
        shellManager.selectSession(sessionId)
    }

    fun executeCommand(command: String, switchToTerminal: Boolean = false) {
        markUserInteraction()
        if (switchToTerminal) openApp(DesktopAppType.TERMINAL)
        val session = shellManager.activeSession() ?: run {
            shellManager.createHostSession(_kernelSnapshot.value)
            shellManager.activeSession()
        }
        session?.sendCommand(command)
        if (command.isNotBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                database.historyDao().insert(CommandHistoryEntity(command = command.trim()))
            }
        }
        evaluatePowerNow()
        scheduleAutoSave()
    }

    fun runScriptInShell(scriptFile: File) {
        val escaped = scriptFile.absolutePath.replace("'", "'\"'\"'")
        openApp(DesktopAppType.TERMINAL)
        executeCommand("sh '$escaped'")
    }

    fun launchDistro(distro: DistroEntity, requestedMode: ShellMode) {
        val rootfsDir = File(distro.rootfsPath)
        if (!rootfsDir.exists()) {
            showToast("Rootfs folder missing for ${distro.name}")
            return
        }
        viewModelScope.launch {
            val snap = KernelTelemetry.collect(appContext, preferences.value.customProotPath)
            _kernelSnapshot.value = snap
            when (requestedMode) {
                ShellMode.CHROOT -> {
                    if (!snap.isRootAvailable) {
                        openApp(DesktopAppType.ROOT_GUIDE)
                        showToast("Root required for chroot — view Root Assistant.")
                        return@launch
                    }
                    RootManager.mountChroot(rootfsDir, fileManager.downloadsDir)
                    activeMountedDistroId = distro.id
                    _chrootStates.update { it + (distro.id to ChrootMountState.MOUNTED) }
                    shellManager.createRootfsSession(snap, distro.name, rootfsDir, ShellMode.CHROOT)
                    openApp(DesktopAppType.TERMINAL)
                }
                ShellMode.PROOT -> {
                    if (!snap.isProotAvailable) {
                        showToast("No PRoot binary found. Configure its local path in Settings.")
                        return@launch
                    }
                    shellManager.createRootfsSession(snap, distro.name, rootfsDir, ShellMode.PROOT, preferences.value.customProotPath)
                    openApp(DesktopAppType.TERMINAL)
                }
                ShellMode.HOST_SHELL -> {
                    val session = shellManager.createHostSession(snap, title = distro.name.take(8).lowercase())
                    val escaped = rootfsDir.absolutePath.replace("'", "'\"'\"'")
                    session.sendCommand("cd '$escaped' && ls -la")
                    openApp(DesktopAppType.TERMINAL)
                }
            }
        }
    }

    fun installDistro(template: DistroTemplate) {
        viewModelScope.launch {
            val abi = _kernelSnapshot.value.primaryAbi
            distroManager.downloadAndInstall(template, abi)
                .onSuccess { stats ->
                    database.distroDao().upsert(
                        DistroEntity(
                            id = template.id,
                            name = template.name,
                            version = template.version,
                            arch = template.supportedArchLabel(abi),
                            rootfsPath = stats.rootfsDir.absolutePath,
                            sizeBytes = stats.sizeBytes,
                            fileCount = stats.fileCount,
                            packageManager = template.packageManager,
                            installedAtMs = System.currentTimeMillis(),
                        ),
                    )
                    refreshKernel()
                    showToast("${template.name} installed (${stats.fileCount} files)")
                }
                .onFailure { if (it !is InterruptedException) showToast(it.message ?: "Install failed") }
        }
    }

    fun importLocalRootfs(uri: Uri) {
        viewModelScope.launch {
            val name = resolveDisplayName(uri) ?: "custom-rootfs.tar.gz"
            distroManager.importLocalArchive(uri, name)
                .onSuccess { (id, stats) ->
                    database.distroDao().upsert(
                        DistroEntity(
                            id = id,
                            name = stats.osReleasePretty ?: name.substringBeforeLast(".tar"),
                            version = "local import",
                            arch = _kernelSnapshot.value.alpineArch,
                            rootfsPath = stats.rootfsDir.absolutePath,
                            sizeBytes = stats.sizeBytes,
                            fileCount = stats.fileCount,
                            packageManager = detectPkgManager(stats.rootfsDir),
                            installedAtMs = System.currentTimeMillis(),
                        ),
                    )
                    showToast("Imported rootfs (${stats.fileCount} files)")
                }
                .onFailure { showToast(it.message ?: "Import failed") }
        }
    }

    fun deleteDistro(distro: DistroEntity) {
        viewModelScope.launch {
            RootManager.unmountChroot(File(distro.rootfsPath))
            distroManager.deleteDistro(distro.id)
            database.distroDao().deleteById(distro.id)
            refreshKernel()
            showToast("Removed ${distro.name}")
        }
    }

    fun cancelDistroJob() { distroManager.cancelActiveJob() }
    fun clearDistroStatus() { distroManager.clearStatus() }

    // Files & Editor
    fun switchFileRoot(label: String, dir: File) {
        _fileBrowserState.update { it.copy(rootLabel = label, rootDir = dir, currentDir = dir) }
        refreshFiles(dir)
        scheduleAutoSave()
    }

    fun browseDistroRootfs(distro: DistroEntity) {
        val dir = File(distro.rootfsPath)
        if (dir.exists()) {
            switchFileRoot(distro.name, dir)
            openApp(DesktopAppType.FILES)
        }
    }

    fun refreshFiles(dir: File? = _fileBrowserState.value.currentDir) {
        val target = dir ?: fileManager.homeDir
        viewModelScope.launch {
            _fileBrowserState.update { it.copy(isLoading = true, error = null) }
            val items = fileManager.listDirectory(target)
            _fileBrowserState.update { it.copy(currentDir = target, items = items, isLoading = false) }
        }
    }

    fun openDirectory(dir: File) {
        refreshFiles(dir)
        scheduleAutoSave()
    }

    fun navigateUpDirectory(): Boolean {
        val s = _fileBrowserState.value
        val cur = s.currentDir ?: return false
        val root = s.rootDir ?: fileManager.homeDir
        if (cur.absolutePath == root.absolutePath) return false
        val parent = cur.parentFile ?: return false
        if (!parent.absolutePath.startsWith(root.absolutePath)) return false
        refreshFiles(parent)
        scheduleAutoSave()
        return true
    }

    fun openFileInEditor(file: File) {
        openApp(DesktopAppType.EDITOR, customTitle = file.name)
        viewModelScope.launch {
            _fileBrowserState.update { it.copy(openFile = file, isEditorLoading = true, editorError = null) }
            fileManager.readTextFile(file)
                .onSuccess { text ->
                    _fileBrowserState.update {
                        it.copy(editorContent = text, editorOriginalContent = text, isEditorLoading = false, editorError = null)
                    }
                    scheduleAutoSave()
                }
                .onFailure { err ->
                    _fileBrowserState.update { it.copy(isEditorLoading = false, editorError = err.message ?: "Unable to read file") }
                }
        }
    }

    fun updateEditorContent(text: String) {
        _fileBrowserState.update { it.copy(editorContent = text) }
        scheduleAutoSave()
    }

    fun saveEditorFile() {
        val s = _fileBrowserState.value
        val file = s.openFile ?: return
        viewModelScope.launch {
            fileManager.writeTextFile(file, s.editorContent)
                .onSuccess {
                    _fileBrowserState.update { it.copy(editorOriginalContent = s.editorContent) }
                    refreshFiles()
                    scheduleAutoSave()
                    showToast("Saved ${file.name}")
                }
                .onFailure { showToast(it.message ?: "Save failed") }
        }
    }

    fun closeEditor() {
        _fileBrowserState.update { it.copy(openFile = null, editorContent = "", editorOriginalContent = "", editorError = null) }
        scheduleAutoSave()
    }

    fun createNewFile(name: String, isScript: Boolean) {
        val dir = _fileBrowserState.value.currentDir ?: fileManager.homeDir
        val finalName = if (isScript && !name.endsWith(".sh")) "$name.sh" else name
        val tpl = if (isScript) "#!/system/bin/sh\n\necho \"Hello from LinCore\"\n" else ""
        viewModelScope.launch {
            fileManager.createFile(dir, finalName, tpl)
                .onSuccess { created -> refreshFiles(dir); openFileInEditor(created) }
                .onFailure { showToast(it.message ?: "Create file failed") }
        }
    }

    fun createNewFolder(name: String) {
        val dir = _fileBrowserState.value.currentDir ?: fileManager.homeDir
        viewModelScope.launch {
            fileManager.createFolder(dir, name)
                .onSuccess { refreshFiles(dir); showToast("Created folder $name") }
                .onFailure { showToast(it.message ?: "Create folder failed") }
        }
    }

    fun createHomeFile(name: String, isScript: Boolean) {
        val dir = fileManager.homeDir
        val finalName = if (isScript && !name.endsWith(".sh")) "$name.sh" else name.trim()
        val tpl = if (isScript) "#!/system/bin/sh\n\necho \"Hello from LinCore\"\n" else ""
        viewModelScope.launch {
            fileManager.createFile(dir, finalName, tpl)
                .onSuccess { created ->
                    refreshFiles(dir)
                    showToast("Created ~/$finalName")
                    openFileInEditor(created)
                }
                .onFailure { showToast(it.message ?: "Create file failed") }
        }
    }

    fun createHomeFolder(name: String) {
        val dir = fileManager.homeDir
        val cleanName = name.trim()
        viewModelScope.launch {
            fileManager.createFolder(dir, cleanName)
                .onSuccess {
                    refreshFiles(dir)
                    showToast("Created folder ~/$cleanName")
                }
                .onFailure { showToast(it.message ?: "Create folder failed") }
        }
    }

    fun renameFile(file: File, newName: String) {
        viewModelScope.launch {
            fileManager.renameItem(file, newName)
                .onSuccess { refreshFiles(); showToast("Renamed to $newName") }
                .onFailure { showToast(it.message ?: "Rename failed") }
        }
    }

    fun deleteFile(file: File) {
        viewModelScope.launch {
            fileManager.deleteItem(file)
                .onSuccess {
                    if (_fileBrowserState.value.openFile?.absolutePath == file.absolutePath) closeEditor()
                    refreshFiles()
                    showToast("Deleted ${file.name}")
                }
                .onFailure { showToast(it.message ?: "Delete failed") }
        }
    }

    // Settings Navigation & Preferences
    fun openSettingsList() {
        _activeSettingsCategory.value = null
        _settingsOpenToken.value += 1
        _launcherOpen.value = false
        _settingsOpen.value = false
        openApp(DesktopAppType.SETTINGS)
    }
    fun openSettingsCategory(category: LinuxSettingsCategory) {
        _activeSettingsCategory.value = category
        _settingsOpenToken.value += 1
        _launcherOpen.value = false
        _settingsOpen.value = false
        openApp(DesktopAppType.SETTINGS)
    }
    fun selectSettingsCategory(category: LinuxSettingsCategory) {
        _activeSettingsCategory.value = category
    }
    fun setDarkTheme(enabled: Boolean) { viewModelScope.launch { preferencesManager.setDarkTheme(enabled) } }
    fun setHideStatusBar(hide: Boolean) { viewModelScope.launch { preferencesManager.setHideStatusBar(hide) } }
    fun toggleDockApp(appType: DesktopAppType) {
        viewModelScope.launch {
            val current = preferences.value.dockAppIds.toMutableList()
            if (appType.id in current) {
                current.remove(appType.id)
                preferencesManager.setDockAppIds(current)
                showToast("Removed ${appType.shortLabel} from dock")
            } else {
                current.add(appType.id)
                preferencesManager.setDockAppIds(current)
                showToast("Added ${appType.shortLabel} to dock")
            }
        }
    }
    fun removeDockApp(appType: DesktopAppType) {
        viewModelScope.launch {
            val current = preferences.value.dockAppIds.filterNot { it == appType.id }
            preferencesManager.setDockAppIds(current)
            showToast("Removed ${appType.shortLabel} from dock")
        }
    }
    fun addDockApp(appType: DesktopAppType) {
        viewModelScope.launch {
            val current = preferences.value.dockAppIds
            if (appType.id !in current) {
                preferencesManager.setDockAppIds(current + appType.id)
                showToast("Added ${appType.shortLabel} to dock")
            }
        }
    }
    fun resetDockApps() {
        viewModelScope.launch {
            preferencesManager.setDockAppIds(com.example.data.local.DEFAULT_DOCK_APP_IDS)
            showToast("Reset dock shortcuts to default")
        }
    }
    fun setTerminalPalette(id: String) { viewModelScope.launch { preferencesManager.setTerminalPalette(id) } }
    fun setTerminalFontSize(sizeSp: Float) { viewModelScope.launch { preferencesManager.setTerminalFontSize(sizeSp) } }
    fun setShowExtraKeys(show: Boolean) { viewModelScope.launch { preferencesManager.setShowExtraKeys(show) } }
    fun setAutoScroll(enabled: Boolean) { viewModelScope.launch { preferencesManager.setAutoScroll(enabled) } }
    fun setCustomProotPath(path: String) {
        viewModelScope.launch {
            preferencesManager.setCustomProotPath(path)
            _kernelSnapshot.value = KernelTelemetry.collect(appContext, path)
            showToast("Updated PRoot path")
        }
    }
    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            database.historyDao().clearAll()
            showToast("Cleared command history")
        }
    }
    fun clearAppCache() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { appContext.cacheDir.deleteRecursively(); appContext.cacheDir.mkdirs() }
            showToast("Cleared temporary cache")
        }
    }

    private fun resolveDisplayName(uri: Uri): String? = runCatching {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun detectPkgManager(rootfsDir: File): String = when {
        File(rootfsDir, "sbin/apk").exists() || File(rootfsDir, "usr/bin/apk").exists() -> "apk"
        File(rootfsDir, "usr/bin/apt").exists() -> "apt"
        else -> "sh"
    }

    // ---- Windows Apps (.exe / .msi / Wine / PE Inspector) ----

    fun openWinAppsWithFile(file: File) {
        refreshWindowsApps()
        openApp(DesktopAppType.WIN_APPS, payload = file.absolutePath)
    }

    fun refreshWindowsApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _windowsRunners.value = windowsAppManager.detectExternalRunners()
            _windowsFiles.value = windowsAppManager.scanInstalledWindowsFiles()
        }
    }

    fun downloadWindowsTemplate(template: WindowsAppTemplate) {
        viewModelScope.launch {
            windowsAppManager.downloadTemplate(template)
                .onSuccess { report ->
                    database.downloadDao().insert(
                        DownloadEntity(
                            fileName = report.fileName,
                            filePath = report.file.absolutePath,
                            sourceUrl = template.directUrl ?: "https://github.com/${template.githubRepo}",
                            sizeBytes = report.sizeBytes,
                        ),
                    )
                    refreshWindowsApps()
                    refreshFiles()
                    showToast("Downloaded ${report.fileName} (${report.badgeLabel})")
                }
                .onFailure { err ->
                    if (err !is InterruptedException) showToast(err.message ?: "Download failed")
                }
        }
    }

    fun downloadWindowsCustomUrl(url: String) {
        viewModelScope.launch {
            windowsAppManager.downloadFromUrl(url)
                .onSuccess { report ->
                    database.downloadDao().insert(
                        DownloadEntity(
                            fileName = report.fileName,
                            filePath = report.file.absolutePath,
                            sourceUrl = url,
                            sizeBytes = report.sizeBytes,
                        ),
                    )
                    refreshWindowsApps()
                    refreshFiles()
                    showToast("Downloaded ${report.fileName}")
                }
                .onFailure { err ->
                    if (err !is InterruptedException) showToast(err.message ?: "Download failed")
                }
        }
    }

    fun importWindowsFile(uri: Uri) {
        viewModelScope.launch {
            windowsAppManager.importLocalWindowsFile(uri)
                .onSuccess { report ->
                    refreshWindowsApps()
                    refreshFiles()
                    showToast("Imported ${report.fileName} (${report.badgeLabel})")
                }
                .onFailure { err ->
                    showToast(err.message ?: "Failed to import Windows file")
                }
        }
    }

    fun deleteWindowsFile(file: File) {
        viewModelScope.launch {
            if (windowsAppManager.deleteFile(file)) {
                refreshWindowsApps()
                refreshFiles()
                showToast("Deleted ${file.name}")
            } else {
                showToast("Could not delete ${file.name}")
            }
        }
    }

    fun runWindowsAppViaWine(report: PeInspectionReport) {
        val snap = _kernelSnapshot.value
        val distro = installedDistros.value.firstOrNull()
        val pkgMgr = distro?.packageManager ?: "apt"
        val scriptFile = File(windowsAppManager.windowsAppsDir, "run_${report.file.nameWithoutExtension}.sh")
        runCatching {
            scriptFile.writeText(windowsAppManager.buildWineSetupScript(report, pkgMgr))
            scriptFile.setExecutable(true)
        }
        if (distro != null && (snap.isRootAvailable || snap.isProotAvailable)) {
            openApp(DesktopAppType.TERMINAL)
            val mode = if (snap.isRootAvailable) ShellMode.CHROOT else ShellMode.PROOT
            launchDistro(distro, mode)
            executeCommand(windowsAppManager.buildWineLaunchCommand(report), switchToTerminal = true)
            showToast("Launching ${report.fileName} via Wine…")
        } else {
            showToast("Install Winlator or configure root/PRoot to execute ${report.fileName}")
        }
    }

    // ---- Remote & SSH Host Profiles (Real TCP Latency Probes) ----

    fun addRemoteHost(profile: RemoteHostProfile) {
        viewModelScope.launch {
            val updated = _remoteHosts.value + profile
            _remoteHosts.value = updated
            remoteHostManager.saveHosts(updated)
            showToast("Saved ${profile.name}")
            probeRemoteHost(profile)
        }
    }

    fun deleteRemoteHost(hostId: String) {
        viewModelScope.launch {
            val target = _remoteHosts.value.firstOrNull { it.id == hostId }
            val updated = _remoteHosts.value.filterNot { it.id == hostId }
            _remoteHosts.value = updated
            remoteHostManager.saveHosts(updated)
            showToast("Removed ${target?.name ?: "host"}")
        }
    }

    fun probeRemoteHost(profile: RemoteHostProfile) {
        viewModelScope.launch {
            _probingHostIds.update { it + profile.id }
            val res = remoteHostManager.probeHost(profile)
            _probingHostIds.update { it - profile.id }
            val updated = _remoteHosts.value.map { h ->
                if (h.id == profile.id) h.copy(lastOnline = res.reachable, lastLatencyMs = res.latencyMs) else h
            }
            _remoteHosts.value = updated
            remoteHostManager.saveHosts(updated)
            showToast("${profile.name}: ${res.message}")
        }
    }

    // ---- Animated Window Snapping, Auto-Tiling & One-Tap Pro Workflows ----

    fun snapWindow(windowId: String, mode: WindowSnapMode) {
        val gap = 0.012f
        val (x, y, w, h) = when (mode) {
            WindowSnapMode.LEFT_HALF -> listOf(gap, gap, 0.5f - gap * 1.5f, 1f - gap * 2f)
            WindowSnapMode.RIGHT_HALF -> listOf(0.5f + gap * 0.5f, gap, 0.5f - gap * 1.5f, 1f - gap * 2f)
            WindowSnapMode.TOP_HALF -> listOf(gap, gap, 1f - gap * 2f, 0.5f - gap * 1.5f)
            WindowSnapMode.BOTTOM_HALF -> listOf(gap, 0.5f + gap * 0.5f, 1f - gap * 2f, 0.5f - gap * 1.5f)
            WindowSnapMode.CENTER_LARGE -> listOf(0.06f, 0.05f, 0.88f, 0.86f)
        }
        _windows.update { list ->
            list.map { win ->
                if (win.id == windowId) {
                    win.copy(
                        isMaximized = false,
                        isMinimized = false,
                        xFraction = x,
                        yFraction = y,
                        widthFraction = w,
                        heightFraction = h,
                        zOrder = ++zCounter,
                    )
                } else win
            }
        }
        _focusedWindowId.value = windowId
        scheduleAutoSave()
    }

    fun tileVisibleWindows() {
        val ws = _activeWorkspace.value
        val active = _windows.value.filter { it.workspace == ws && !it.isMinimized }.sortedBy { it.zOrder }
        if (active.isEmpty()) {
            showToast("Open 2+ windows to tile them")
            return
        }
        val gap = 0.012f
        val layouts: Map<String, FloatArray> = when (active.size) {
            1 -> mapOf(active[0].id to floatArrayOf(0.03f, 0.03f, 0.94f, 0.86f))
            2 -> mapOf(
                active[0].id to floatArrayOf(gap, gap, 0.5f - gap * 1.5f, 1f - gap * 2f),
                active[1].id to floatArrayOf(0.5f + gap * 0.5f, gap, 0.5f - gap * 1.5f, 1f - gap * 2f),
            )
            3 -> mapOf(
                active[0].id to floatArrayOf(gap, gap, 0.5f - gap * 1.5f, 1f - gap * 2f),
                active[1].id to floatArrayOf(0.5f + gap * 0.5f, gap, 0.5f - gap * 1.5f, 0.5f - gap * 1.5f),
                active[2].id to floatArrayOf(0.5f + gap * 0.5f, 0.5f + gap * 0.5f, 0.5f - gap * 1.5f, 0.5f - gap * 1.5f),
            )
            else -> {
                val cols = if (active.size <= 4) 2 else 3
                val rows = ((active.size + cols - 1) / cols)
                val cellW = (1f - gap * (cols + 1)) / cols
                val cellH = (1f - gap * (rows + 1)) / rows
                active.mapIndexed { idx, win ->
                    val r = idx / cols
                    val c = idx % cols
                    win.id to floatArrayOf(
                        gap + c * (cellW + gap),
                        gap + r * (cellH + gap),
                        cellW,
                        cellH,
                    )
                }.toMap()
            }
        }
        _windows.update { list ->
            list.map { win ->
                val rect = layouts[win.id]
                if (rect != null) {
                    win.copy(
                        isMaximized = false,
                        isMinimized = false,
                        xFraction = rect[0],
                        yFraction = rect[1],
                        widthFraction = rect[2],
                        heightFraction = rect[3],
                    )
                } else win
            }
        }
        showToast("Tiled ${active.size} window${if (active.size == 1) "" else "s"}")
        scheduleAutoSave()
    }

    fun launchWorkflow(workflow: WorkspaceWorkflow) {
        val ws = _activeWorkspace.value
        val targetApps = when (workflow) {
            WorkspaceWorkflow.CODING_DESK -> {
                openWebUrlInFirefox("https://vscode.dev")
                listOf(DesktopAppType.BROWSER, DesktopAppType.TERMINAL)
            }
            WorkspaceWorkflow.DEVOPS_FLEET -> listOf(
                DesktopAppType.TERMINAL,
                DesktopAppType.REMOTE_SSH,
                DesktopAppType.MONITOR,
            )
            WorkspaceWorkflow.WINDOWS_LAB -> listOf(
                DesktopAppType.WIN_APPS,
                DesktopAppType.FILES,
            )
            WorkspaceWorkflow.CREATOR_STUDIO -> listOf(
                DesktopAppType.UI_STUDIO,
                DesktopAppType.EDITOR,
            )
        }
        // Minimize other windows on this workspace so the launched desk feels crisp & focused
        _windows.update { list ->
            list.map { w -> if (w.workspace == ws) w.copy(isMinimized = w.appType !in targetApps, isMaximized = false) else w }
        }
        targetApps.forEach { app -> openApp(app) }
        tileVisibleWindows()
        showToast("Launched ${workflow.title}")
    }

    override fun onCleared() {
        super.onCleared()
        powerLoopJob?.cancel()
        saveSessionSnapshotBlocking()
        vncClient.disconnect()
        shellManager.shutdownAll()
    }
}
