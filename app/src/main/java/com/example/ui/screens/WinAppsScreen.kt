package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Window
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.kernel.KernelSnapshot
import com.example.core.kernel.formatBytes
import com.example.core.winapps.InstantWebDesktopApp
import com.example.core.winapps.PeInspectionReport
import com.example.core.winapps.WindowsAppCatalog
import com.example.core.winapps.WindowsAppTemplate
import com.example.core.winapps.WindowsDownloadState
import com.example.core.winapps.WindowsFileKind
import com.example.core.winapps.WindowsRunnerStatus
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LinCoreMotion
import com.example.ui.theme.springPressScale
import java.io.File

@Composable
fun WinAppsScreen(
    snapshot: KernelSnapshot,
    hasInstalledDistro: Boolean,
    downloadedFiles: List<PeInspectionReport>,
    downloadState: WindowsDownloadState,
    runners: List<WindowsRunnerStatus>,
    focusedFilePath: String = "",
    onRefresh: () -> Unit,
    onDownloadTemplate: (WindowsAppTemplate) -> Unit,
    onDownloadCustomUrl: (String) -> Unit,
    onImportFile: (android.net.Uri) -> Unit,
    onCancelDownload: () -> Unit,
    onClearStatus: () -> Unit,
    onRunViaWine: (PeInspectionReport) -> Unit,
    onCopyLaunchScript: (PeInspectionReport) -> String,
    onDeleteFile: (File) -> Unit,
    onOpenWebUrl: (String) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var customUrl by remember { mutableStateOf("") }
    var inspectedReport by remember(focusedFilePath, downloadedFiles) {
        mutableStateOf(
            if (focusedFilePath.isNotBlank()) downloadedFiles.firstOrNull { it.file.absolutePath == focusedFilePath }
            else null,
        )
    }
    var launchGuideReport by remember { mutableStateOf<PeInspectionReport?>(null) }
    var pendingDelete by remember { mutableStateOf<PeInspectionReport?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onImportFile(uri)
    }

    val isBusy = downloadState is WindowsDownloadState.Resolving || downloadState is WindowsDownloadState.Downloading
    val canRunLocallyWithWine = (snapshot.isRootAvailable || snapshot.isProotAvailable) && hasInstalledDistro
    val installedExternalRunners = remember(runners) { runners.filter { it.installed } }

    fun copyToClipboard(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        onToast("Copied $label")
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Windows Apps",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Download .exe / .msi · PE Inspector · Wine & Web Desktop",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(onClick = onRefresh, modifier = Modifier.testTag("winapps_refresh_button")) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh Windows apps")
                }
                FilledTonalButton(
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    enabled = !isBusy,
                    modifier = Modifier
                        .springPressScale(pressedScale = 0.94f, key = "winapps_import_btn")
                        .testTag("winapps_import_button"),
                ) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import")
                }
            }
        }

        // Honest Runtime Engine Card
        item {
            WindowsEngineStatusCard(
                snapshot = snapshot,
                hasInstalledDistro = hasInstalledDistro,
                installedRunners = installedExternalRunners,
                onOpenWebUrl = onOpenWebUrl,
                onLaunchRunner = { runner ->
                    runner.launchIntent?.let { intent ->
                        runCatching { context.startActivity(intent) }
                            .onFailure { onToast("Could not launch ${runner.label}") }
                    }
                },
            )
        }

        // Download Progress Banner
        item {
            AnimatedVisibility(
                visible = downloadState !is WindowsDownloadState.Idle,
                enter = fadeIn(LinCoreMotion.QuickFadeIn) +
                    scaleIn(initialScale = 0.95f, animationSpec = LinCoreMotion.SnappySpring) +
                    slideInVertically(LinCoreMotion.SnappyOffsetSpring) { -it / 4 },
                exit = fadeOut(LinCoreMotion.QuickFadeOut) +
                    scaleOut(targetScale = 0.96f, animationSpec = LinCoreMotion.QuickFadeOut) +
                    slideOutVertically(LinCoreMotion.SnappyOffsetSpring) { -it / 4 },
            ) {
                WindowsDownloadBanner(
                    state = downloadState,
                    onCancel = onCancelDownload,
                    onDismiss = onClearStatus,
                )
            }
        }

        // Custom Direct URL Downloader
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Download Any .exe / .msi Link",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = customUrl,
                            onValueChange = { customUrl = it },
                            placeholder = { Text("https://example.com/setup.exe", maxLines = 1) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("winapps_custom_url_input"),
                        )
                        Button(
                            onClick = {
                                if (customUrl.isNotBlank()) {
                                    onDownloadCustomUrl(customUrl.trim())
                                    customUrl = ""
                                }
                            },
                            enabled = !isBusy && customUrl.isNotBlank(),
                            modifier = Modifier
                                .springPressScale(pressedScale = 0.93f, key = "winapps_custom_dl_btn")
                                .testTag("winapps_custom_download_button"),
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Get")
                        }
                    }
                }
            }
        }

        // Downloaded / Imported Windows Files
        item {
            WinSectionHeader(
                title = "Downloaded Windows Apps (${downloadedFiles.size})",
                icon = Icons.Outlined.Window,
            )
        }

        if (downloadedFiles.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "No .exe or .msi files yet",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Download PuTTY, 7-Zip, Notepad++, or paste any direct .exe / .msi link above. Files are saved to ~/Downloads/WindowsApps and verified with a real PE header inspector.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(downloadedFiles, key = { it.file.absolutePath }) { report ->
                DownloadedWinAppCard(
                    report = report,
                    canRunLocallyWithWine = canRunLocallyWithWine,
                    onRun = {
                        if (!report.isValidBinary) {
                            onToast(report.compatibilityNote)
                        } else if (canRunLocallyWithWine) {
                            onRunViaWine(report)
                        } else {
                            onToast("Set up Linux environment first")
                            launchGuideReport = report
                        }
                    },
                    onInspect = { inspectedReport = report },
                    onCopyScript = {
                        if (canRunLocallyWithWine) {
                            copyToClipboard("Wine launch script", onCopyLaunchScript(report))
                        } else {
                            onToast("Set up Linux environment first")
                            launchGuideReport = report
                        }
                    },
                    onDelete = { pendingDelete = report },
                )
            }
        }

        // Instant Windows Equivalents Right Inside LinCore
        item {
            Spacer(Modifier.height(4.dp))
            WinSectionHeader(
                title = "Run Windows Alternatives Right Inside LinCore",
                icon = Icons.Outlined.Language,
            )
        }

        items(WindowsAppCatalog.instantWebApps, key = { it.id }) { webApp ->
            InstantWebAppCard(
                app = webApp,
                onOpen = { onOpenWebUrl(webApp.url) },
            )
        }

        // Official Downloadable Windows Installers Catalog
        item {
            Spacer(Modifier.height(4.dp))
            WinSectionHeader(
                title = "Official Windows Software Catalog",
                icon = Icons.Outlined.Download,
            )
        }

        items(WindowsAppCatalog.downloadableApps, key = { it.id }) { template ->
            WinCatalogCard(
                template = template,
                enabled = !isBusy,
                onDownload = { onDownloadTemplate(template) },
                onOpenWeb = template.webEquivalentUrl?.let { url -> { onOpenWebUrl(url) } },
            )
        }

        item { Spacer(Modifier.height(14.dp)) }
    }

    // PE / MSI Inspector Dialog
    inspectedReport?.let { rep ->
        AlertDialog(
            onDismissRequest = { inspectedReport = null },
            shape = RoundedCornerShape(26.dp),
            title = {
                Text(
                    text = rep.fileName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoLine("Status", if (rep.isValidBinary) "Valid Windows Binary" else "Invalid / Unrecognized")
                    InfoLine("Format", rep.bitness)
                    InfoLine("CPU Arch", rep.architecture)
                    InfoLine("Subsystem", rep.subsystem)
                    if (rep.sectionCount > 0) InfoLine("PE Sections", rep.sectionCount.toString())
                    InfoLine("File Size", formatBytes(rep.sizeBytes))
                    InfoLine("SHA-256", rep.sha256Short)
                    InfoLine("Runner", rep.recommendedRunner)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = rep.compatibilityNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = rep.file.absolutePath,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = rep.isValidBinary,
                    onClick = {
                        inspectedReport = null
                        if (canRunLocallyWithWine) {
                            onRunViaWine(rep)
                        } else {
                            onToast("Set up Linux environment first")
                            launchGuideReport = rep
                        }
                    },
                ) {
                    Text(
                        when {
                            !rep.isValidBinary -> "Invalid PE"
                            canRunLocallyWithWine -> "Run via Wine"
                            else -> "Set up Linux first"
                        },
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { inspectedReport = null }) {
                    Text("Close")
                }
            },
        )
    }

    // Wine / Winlator / Termux Launch Options Dialog (for unrooted devices without PRoot)
    launchGuideReport?.let { rep ->
        val script = remember(rep) { onCopyLaunchScript(rep) }
        AlertDialog(
            onDismissRequest = { launchGuideReport = null },
            shape = RoundedCornerShape(26.dp),
            title = { Text("Run ${rep.fileName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Set up Linux environment first. Wine commands only run once a PRoot (or rooted Chroot) Linux rootfs is installed — they will not run in the Android host shell. ${rep.compatibilityNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (installedExternalRunners.isNotEmpty()) {
                        Text(
                            text = "Detected on your device:",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        installedExternalRunners.forEach { runner ->
                            FilledTonalButton(
                                onClick = {
                                    copyToClipboard("Wine launch script", script)
                                    runner.launchIntent?.let { intent ->
                                        runCatching { context.startActivity(intent) }
                                    }
                                    launchGuideReport = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy script & open ${runner.label}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                onOpenWebUrl("https://github.com/brunodev85/winlator/releases")
                                launchGuideReport = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.OpenInNew, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Get Winlator (Open Source Wine + Box64)")
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .padding(10.dp),
                    ) {
                        Text(
                            text = script,
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        copyToClipboard("Wine launch script", script)
                        launchGuideReport = null
                    },
                ) {
                    Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Command")
                }
            },
            dismissButton = {
                TextButton(onClick = { launchGuideReport = null }) {
                    Text("Close")
                }
            },
        )
    }

    // Delete Confirmation
    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            shape = RoundedCornerShape(26.dp),
            title = { Text("Delete ${target.fileName}?") },
            text = { Text("Removes ${formatBytes(target.sizeBytes)} from ~/Downloads/WindowsApps.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteFile(target.file)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun WindowsEngineStatusCard(
    snapshot: KernelSnapshot,
    hasInstalledDistro: Boolean,
    installedRunners: List<WindowsRunnerStatus>,
    onOpenWebUrl: (String) -> Unit,
    onLaunchRunner: (WindowsRunnerStatus) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Windows Execution Layers",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            StatusBadgeLine(
                label = "Downloader & PE/MSI Inspector",
                badge = "READY",
                ready = true,
                detail = "Downloads real .exe/.msi files to ~/Downloads/WindowsApps and verifies PE headers & SHA-256.",
            )
            StatusBadgeLine(
                label = "In-App Web Desktop Apps",
                badge = "READY",
                ready = true,
                detail = "Run VS Code, Office 365, Photopea & Figma inside LinCore Firefox with zero root.",
            )
            StatusBadgeLine(
                label = "Local Wine / Box64 (Root or PRoot)",
                badge = if ((snapshot.isRootAvailable || snapshot.isProotAvailable) && hasInstalledDistro) "READY" else "NEEDS SETUP",
                ready = (snapshot.isRootAvailable || snapshot.isProotAvailable) && hasInstalledDistro,
                detail = when {
                    snapshot.isRootAvailable && hasInstalledDistro -> "Root + rootfs ready. Tap Run on any .exe/.msi to bootstrap Wine in Terminal."
                    snapshot.isProotAvailable && hasInstalledDistro -> "PRoot + rootfs ready. Tap Run to execute Wine launch script."
                    installedRunners.isNotEmpty() -> "Detected ${installedRunners.joinToString { it.label }} on this device for native Box64 + Wine."
                    else -> "Unrooted Android blocks raw .exe execution directly. Use Web Desktop apps above, or hand off downloaded .exe/.msi files to Winlator/Termux."
                },
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val primaryRunner = installedRunners.firstOrNull()
                if (primaryRunner != null) {
                    FilledTonalButton(
                        onClick = { onLaunchRunner(primaryRunner) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Open ${primaryRunner.label.substringBefore(" ")}", maxLines = 1)
                    }
                } else {
                    OutlinedButton(
                        onClick = { onOpenWebUrl("https://github.com/brunodev85/winlator/releases") },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Winlator (Wine)", maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = { onOpenWebUrl("https://f-droid.org/packages/com.termux/") },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Termux", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun StatusBadgeLine(label: String, badge: String, ready: Boolean, detail: String) {
    val color = if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.14f))
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
                Text(badge, style = MaterialTheme.typography.labelSmall, color = color)
            }
        }
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WindowsDownloadBanner(
    state: WindowsDownloadState,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isCompletedValid = state is WindowsDownloadState.Completed && state.report.isValidBinary
    val container = when {
        state is WindowsDownloadState.Failed -> MaterialTheme.colorScheme.errorContainer
        state is WindowsDownloadState.Completed && !state.report.isValidBinary -> MaterialTheme.colorScheme.errorContainer
        isCompletedValid -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val fg = when {
        state is WindowsDownloadState.Failed -> MaterialTheme.colorScheme.onErrorContainer
        state is WindowsDownloadState.Completed && !state.report.isValidBinary -> MaterialTheme.colorScheme.onErrorContainer
        isCompletedValid -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = container),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    when (state) {
                        is WindowsDownloadState.Resolving -> {
                            Text("Finding latest ${state.name} release…", style = MaterialTheme.typography.titleSmall, color = fg)
                        }
                        is WindowsDownloadState.Downloading -> {
                            Text("Downloading ${state.name}", style = MaterialTheme.typography.titleSmall, color = fg)
                            val detail = if (state.totalBytes > 0L) {
                                "${formatBytes(state.bytesRead)} / ${formatBytes(state.totalBytes)} · ${formatBytes(state.bytesPerSec)}/s"
                            } else {
                                "${formatBytes(state.bytesRead)} · ${formatBytes(state.bytesPerSec)}/s"
                            }
                            Text(detail, style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.85f))
                        }
                        is WindowsDownloadState.Completed -> {
                            if (state.report.isValidBinary) {
                                Text("Downloaded ${state.file.name}", style = MaterialTheme.typography.titleSmall, color = fg)
                                Text(
                                    "${state.report.badgeLabel} · ${formatBytes(state.report.sizeBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = fg.copy(alpha = 0.85f),
                                )
                            } else {
                                Text("Invalid file: ${state.file.name}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                                Text(state.report.compatibilityNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                        is WindowsDownloadState.Failed -> {
                            Text("Failed: ${state.name}", style = MaterialTheme.typography.titleSmall, color = fg)
                            Text(state.message, style = MaterialTheme.typography.bodySmall, color = fg)
                        }
                        WindowsDownloadState.Idle -> Unit
                    }
                }
                if (state is WindowsDownloadState.Resolving || state is WindowsDownloadState.Downloading) {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.Outlined.Close, contentDescription = "Cancel download", tint = fg)
                    }
                } else {
                    val isSuccess = state is WindowsDownloadState.Completed && state.report.isValidBinary
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = if (isSuccess) Icons.Outlined.CheckCircle else Icons.Outlined.Close,
                            contentDescription = "Dismiss",
                            tint = fg,
                        )
                    }
                }
            }
            when (state) {
                is WindowsDownloadState.Downloading -> {
                    if (state.totalBytes > 0L) {
                        LinearProgressIndicator(
                            progress = { (state.bytesRead.toFloat() / state.totalBytes).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                            color = fg,
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = fg)
                    }
                }
                is WindowsDownloadState.Resolving -> {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = fg)
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun DownloadedWinAppCard(
    report: PeInspectionReport,
    canRunLocallyWithWine: Boolean,
    onRun: () -> Unit,
    onInspect: () -> Unit,
    onCopyScript: () -> Unit,
    onDelete: () -> Unit,
) {
    val badgeColor = when {
        !report.isValidBinary -> MaterialTheme.colorScheme.error
        report.kind == WindowsFileKind.MSI_INSTALLER -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("winapp_file_${report.fileName}"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = report.fileName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${formatBytes(report.sizeBytes)} · SHA-256 ${report.sha256Short}",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(badgeColor.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(report.badgeLabel, style = MaterialTheme.typography.labelSmall, color = badgeColor, maxLines = 1)
                }
            }
            Text(
                text = report.compatibilityNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onRun,
                    enabled = report.isValidBinary,
                    modifier = Modifier
                        .weight(1f)
                        .springPressScale(pressedScale = 0.94f, key = "run_${report.fileName}"),
                ) {
                    Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = when {
                            !report.isValidBinary -> "Invalid PE"
                            canRunLocallyWithWine -> "Run (Wine)"
                            else -> "Set up Linux first"
                        },
                        maxLines = 1,
                    )
                }
                IconButton(onClick = onInspect) {
                    Icon(Icons.Outlined.Info, contentDescription = "Inspect PE headers")
                }
                IconButton(onClick = onCopyScript) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy Wine command")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete file", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun InstantWebAppCard(
    app: InstantWebDesktopApp,
    onOpen: () -> Unit,
) {
    val accent = Color(app.accentHex)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        onClick = onOpen,
        modifier = Modifier
            .fillMaxWidth()
            .springPressScale(pressedScale = 0.97f, key = "web_${app.id}")
            .testTag("win_web_${app.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Language, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(app.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(app.replaces, style = MaterialTheme.typography.labelSmall, color = accent)
                Text(
                    app.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Outlined.OpenInNew, contentDescription = "Open ${app.name}", tint = accent, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun WinCatalogCard(
    template: WindowsAppTemplate,
    enabled: Boolean,
    onDownload: () -> Unit,
    onOpenWeb: (() -> Unit)?,
) {
    val accent = Color(template.accentHex)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(accent),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = template.name,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(accent.copy(alpha = 0.14f))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "${template.fileFormat} · ${template.approxSizeLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                    )
                }
            }
            Text(
                text = "${template.category} — ${template.summary}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onDownload,
                    enabled = enabled,
                    modifier = Modifier
                        .weight(1f)
                        .springPressScale(pressedScale = 0.94f, key = "dl_${template.id}")
                        .testTag("download_winapp_${template.id}"),
                ) {
                    Icon(Icons.Outlined.Download, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Download .${template.fileFormat.lowercase()}", maxLines = 1)
                }
                if (onOpenWeb != null) {
                    OutlinedButton(onClick = onOpenWeb) {
                        Icon(Icons.Outlined.Terminal, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Web", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun WinSectionHeader(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(92.dp),
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}
