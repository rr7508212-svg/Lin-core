package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.UploadFile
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.CircularProgressIndicator
import kotlinx.coroutines.launch
import com.example.core.distro.DistroCatalog
import com.example.core.distro.DistroInstallState
import com.example.core.distro.DistroTemplate
import com.example.core.kernel.KernelSnapshot
import com.example.core.kernel.ProotVerificationReport
import com.example.core.kernel.ProotVerifier
import com.example.core.kernel.formatBytes
import com.example.core.shell.ShellMode
import com.example.data.local.DistroEntity
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.io.File

@Composable
fun DistrosScreen(
    snapshot: KernelSnapshot,
    installedDistros: List<DistroEntity>,
    installState: DistroInstallState,
    onInstallTemplate: (DistroTemplate) -> Unit,
    onImportArchive: (android.net.Uri) -> Unit,
    onCancelJob: () -> Unit,
    onClearStatus: () -> Unit,
    onLaunchDistro: (DistroEntity, ShellMode) -> Unit,
    onBrowseRootfs: (DistroEntity) -> Unit,
    onDeleteDistro: (DistroEntity) -> Unit,
    onCopyChrootScript: (File) -> String,
    onToast: (String) -> Unit,
    chrootStates: Map<String, com.example.core.root.ChrootMountState> = emptyMap(),
    onBootstrapGui: (DistroEntity) -> Unit = {},
    onLaunchGui: (DistroEntity) -> Unit = {},
    onStopUnmount: (DistroEntity) -> Unit = {},
    onOpenWebUrl: (String) -> Unit = {},
    onOpenWinApps: () -> Unit = {},
    customProotPath: String = "",
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingDelete by remember { mutableStateOf<DistroEntity?>(null) }
    var isVerifyingProot by remember { mutableStateOf(false) }
    var prootReport by remember { mutableStateOf<ProotVerificationReport?>(null) }

    val archivePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onImportArchive(uri)
    }

    val isBusy = installState is DistroInstallState.Downloading || installState is DistroInstallState.Extracting

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header + import button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Linux Rootfs",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Native ${snapshot.primaryAbi} · Direct kernel · Zero VM",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                FilledTonalButton(
                    onClick = { archivePicker.launch(arrayOf("application/gzip", "application/x-tar", "application/octet-stream", "*/*")) },
                    enabled = !isBusy,
                    modifier = Modifier.testTag("import_rootfs_button"),
                ) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import")
                }
            }
        }

        // Execution Layer Status Card (Honest, Zero-Mock)
        item {
            ExecutionModeCard(
                snapshot = snapshot,
                isVerifyingProot = isVerifyingProot,
                onVerifyProot = {
                    if (!isVerifyingProot) {
                        isVerifyingProot = true
                        scope.launch {
                            try {
                                prootReport = ProotVerifier.verify(context, customProotPath)
                            } finally {
                                isVerifyingProot = false
                            }
                        }
                    }
                },
            )
        }

        // Practical workarounds for unrooted phones
        if (!snapshot.isRootAvailable && !snapshot.isProotAvailable) {
            item {
                RunInsideLinCoreCard(onOpenWebUrl = onOpenWebUrl)
            }
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)),
                    shape = MaterialTheme.shapes.large,
                    onClick = onOpenWinApps,
                    modifier = Modifier.fillMaxWidth().testTag("open_winapps_from_distros"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Windows Apps (.exe / .msi)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Text(
                                text = "Download PuTTY, 7-Zip, Notepad++, inspect PE headers & run via Wine/Winlator or Web Desktop.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Outlined.OpenInNew,
                            contentDescription = "Open Windows Apps",
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }
            item {
                UnrootedWorkaroundsCard(
                    onOpenWebUrl = onOpenWebUrl,
                    onCopyText = { label, value ->
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText(label, value))
                        onToast("Copied $label")
                    },
                    onToast = onToast,
                )
            }
        }

        // Active download/extraction progress
        item {
            AnimatedVisibility(visible = installState !is DistroInstallState.Idle) {
                InstallProgressBanner(
                    installState = installState,
                    onCancel = onCancelJob,
                    onDismiss = onClearStatus,
                )
            }
        }

        // Installed Distros section
        item {
            SectionHeading(
                title = "Installed Environments (${installedDistros.size})",
                icon = Icons.Outlined.Layers,
            )
        }

        if (installedDistros.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Terminal,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "Host kernel shell is already active",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Download Alpine Linux or Ubuntu Base below to unpack a real local rootfs onto your device storage.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        } else {
            items(installedDistros, key = { it.id }) { distro ->
                val mountState = chrootStates[distro.id] ?: com.example.core.root.ChrootMountState.UNMOUNTED
                InstalledDistroCard(
                    distro = distro,
                    snapshot = snapshot,
                    mountState = mountState,
                    onLaunchChroot = { onLaunchDistro(distro, ShellMode.CHROOT) },
                    onLaunchProot = { onLaunchDistro(distro, ShellMode.PROOT) },
                    onBrowse = { onBrowseRootfs(distro) },
                    onOpenInHostShell = { onLaunchDistro(distro, ShellMode.HOST_SHELL) },
                    onBootstrapGui = { onBootstrapGui(distro) },
                    onLaunchGui = { onLaunchGui(distro) },
                    onStopUnmount = { onStopUnmount(distro) },
                    onCopyScript = {
                        val script = onCopyChrootScript(File(distro.rootfsPath))
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("chroot script", script))
                        onToast("Copied chroot bootstrap script")
                    },
                    onDelete = { pendingDelete = distro },
                )
            }
        }

        // Official Downloadable Catalog
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeading(
                title = "Official Minirootfs Catalog",
                icon = Icons.Outlined.Download,
            )
        }

        items(DistroCatalog.templates, key = { it.id }) { template ->
            val alreadyInstalled = installedDistros.any { it.id == template.id }
            CatalogTemplateCard(
                template = template,
                abi = snapshot.primaryAbi,
                alreadyInstalled = alreadyInstalled,
                enabled = !isBusy,
                onInstall = { onInstallTemplate(template) },
            )
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Remove ${target.name}?") },
            text = { Text("This deletes the entire extracted rootfs (${formatBytes(target.sizeBytes)}) from local app storage.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteDistro(target)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    prootReport?.let { report ->
        val summaryText = remember(report) {
            buildString {
                appendLine("PRoot Verification: ${if (report.passed) "PASSED" else "FAILED"}")
                appendLine("nativeLibraryDir: ${report.nativeLibraryDir}")
                appendLine(
                    "libproot-loader.so: " + if (report.loaderExists) {
                        "EXISTS (${formatBytes(report.loaderSizeBytes)}) at ${report.loaderPath}"
                    } else {
                        "MISSING at ${report.loaderPath}"
                    },
                )
                report.checks.forEach { check ->
                    appendLine()
                    appendLine("[${check.label}] ${if (check.passed) "PASS" else "FAIL"}")
                    appendLine("  Path: ${check.path}")
                    appendLine(
                        "  Exists: ${if (check.exists) "YES (${formatBytes(check.sizeBytes)}, executable=${check.canExecute})" else "NO"}",
                    )
                    appendLine(
                        "  ELF magic: ${if (check.hasElfMagic) "YES (${check.headerHex})" else "NO (${check.headerHex})"}",
                    )
                    if (check.versionAttempted) {
                        appendLine("  --version exit code: ${check.exitCode ?: "none"}")
                        if (check.stdout.isNotBlank()) appendLine("  stdout:\n${check.stdout}")
                        if (check.stderr.isNotBlank()) appendLine("  stderr:\n${check.stderr}")
                    } else {
                        appendLine("  --version: not run")
                    }
                    if (!check.error.isNullOrBlank()) {
                        appendLine("  Error: ${check.error}")
                    }
                }
            }.trimEnd()
        }
        AlertDialog(
            onDismissRequest = { prootReport = null },
            title = {
                Text(
                    text = if (report.passed) "PRoot Verification Passed" else "PRoot Verification Failed",
                    color = if (report.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = summaryText,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("PRoot Verification", summaryText))
                        onToast("Copied PRoot verification report")
                    },
                ) {
                    Text("Copy")
                }
            },
            dismissButton = {
                TextButton(onClick = { prootReport = null }) {
                    Text("Close")
                }
            },
        )
    }
}

@Composable
private fun ExecutionModeCard(
    snapshot: KernelSnapshot,
    isVerifyingProot: Boolean,
    onVerifyProot: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Local Execution Engines",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            EngineStatusRow(
                label = "Host Kernel Shell (${snapshot.shellPath})",
                status = "READY",
                isReady = true,
                detail = "Direct POSIX execution on ${snapshot.sysname} ${snapshot.kernelRelease} — no root needed.",
            )
            EngineStatusRow(
                label = "Native chroot (Root / su)",
                status = if (snapshot.isRootAvailable) "AVAILABLE" else "UNROOTED",
                isReady = snapshot.isRootAvailable,
                detail = if (snapshot.isRootAvailable) "Detected su at ${snapshot.suPath}. Runs rootfs with zero overhead."
                else "Requires root (su) to mount /proc, /sys, /dev and call chroot(2).",
            )
            EngineStatusRow(
                label = "PRoot Userspace (ptrace)",
                status = if (snapshot.isProotAvailable) "READY" else "NOT SET",
                isReady = snapshot.isProotAvailable,
                detail = if (snapshot.isProotAvailable) "Detected local binary at ${snapshot.prootPath}."
                else "Optional unrooted rootfs launcher. Configure a local binary path in Settings.",
            )
            OutlinedButton(
                onClick = onVerifyProot,
                enabled = !isVerifyingProot,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("verify_proot_button"),
            ) {
                if (isVerifyingProot) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Verifying PRoot…")
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Security,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Verify PRoot")
                }
            }
        }
    }
}

@Composable
private fun RunInsideLinCoreCard(
    onOpenWebUrl: (String) -> Unit,
) {
    data class InAppTool(
        val id: String,
        val title: String,
        val subtitle: String,
        val url: String,
        val icon: androidx.compose.ui.graphics.vector.ImageVector,
    )

    val tools = remember {
        listOf(
            InAppTool(
                id = "claude",
                title = "Claude",
                subtitle = "Chat & coding inside LinCore",
                url = "https://claude.ai",
                icon = Icons.Outlined.AutoAwesome,
            ),
            InAppTool(
                id = "codespaces",
                title = "Ubuntu Linux VM (Codespaces)",
                subtitle = "Real sudo apt, Node, Python & Claude Code CLI in a live terminal",
                url = "https://github.com/codespaces",
                icon = Icons.Outlined.Cloud,
            ),
            InAppTool(
                id = "vscode",
                title = "VS Code",
                subtitle = "Full code editor window inside LinCore",
                url = "https://vscode.dev",
                icon = Icons.Outlined.Code,
            ),
            InAppTool(
                id = "colab",
                title = "Python Linux Shell (Colab)",
                subtitle = "Cloud Ubuntu container with Python & !apt install",
                url = "https://colab.research.google.com",
                icon = Icons.Outlined.Terminal,
            ),
            InAppTool(
                id = "stackblitz",
                title = "Node.js & npm (StackBlitz)",
                subtitle = "Live Node.js, npm & web dev terminal",
                url = "https://stackblitz.com",
                icon = Icons.Outlined.PlayArrow,
            ),
            InAppTool(
                id = "photopea",
                title = "Photopea",
                subtitle = "Desktop-grade image & layer editor",
                url = "https://www.photopea.com",
                icon = Icons.Outlined.Brush,
            ),
        )
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Run Real Software Right Inside LinCore",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = "No root and no other app required — each opens directly in a LinCore Firefox window. For real sudo apt and Claude Code CLI inside LinCore, launch Ubuntu Linux VM (Codespaces).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f),
            )
            tools.forEach { tool ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)),
                    shape = RoundedCornerShape(14.dp),
                    onClick = { onOpenWebUrl(tool.url) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("in_app_tool_${tool.id}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = tool.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tool.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = tool.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Outlined.OpenInNew,
                            contentDescription = "Open ${tool.title} in LinCore",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UnrootedWorkaroundsCard(
    onOpenWebUrl: (String) -> Unit,
    onCopyText: (label: String, value: String) -> Unit,
    onToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val termuxIntent = remember {
        runCatching { context.packageManager.getLaunchIntentForPackage("com.termux") }.getOrNull()
    }
    val termuxSetupCmd = "pkg update -y && pkg install -y proot-distro && proot-distro install ubuntu && proot-distro login ubuntu"
    val claudeCodeCmd = "apt update && apt install -y curl nodejs npm git python3 && npm install -g @anthropic-ai/claude-code"

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "How to Install Real Linux Software (No Root)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text = "Modern Android (targetSdk 37) blocks apps from executing downloaded binaries in writable folders without root, so `sudo apt` cannot run inside /system/bin/sh alone. Here are the real working options:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.88f),
            )
            Text(
                text = "1. Built into LinCore right now (no root needed):",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text = "curl, wget, jq, tree, unzip, sha256sum, md5sum, base64, whoami, hostname — type `help` in Terminal.",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
            )
            Text(
                text = "2. Full Ubuntu + apt + Python + Node + Claude Code (Termux + proot-distro, no root):",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                    .padding(10.dp),
            ) {
                Text(
                    text = "$termuxSetupCmd\n\n# Then inside Ubuntu:\n$claudeCodeCmd",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = { onCopyText("Termux Ubuntu setup", termuxSetupCmd) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy Setup", maxLines = 1)
                }
                FilledTonalButton(
                    onClick = { onCopyText("Claude Code CLI", claudeCodeCmd) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy CLI Cmd", maxLines = 1)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (termuxIntent != null) {
                    Button(
                        onClick = {
                            runCatching { context.startActivity(termuxIntent) }
                                .onFailure { onToast("Could not launch Termux") }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Open Termux", maxLines = 1)
                    }
                } else {
                    Button(
                        onClick = { onOpenWebUrl("https://f-droid.org/packages/com.termux/") },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Get Termux (F-Droid)", maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = { onOpenWebUrl("https://claude.ai") },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Open claude.ai", maxLines = 1)
                }
            }
            Text(
                text = "Note: x86_64-only PC installers (like DaVinci Resolve) cannot run natively on ARM64 phones without heavy Box64 emulation or a remote PC.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f),
            )
        }
    }
}

@Composable
private fun EngineStatusRow(label: String, status: String, isReady: Boolean, detail: String) {
    val color = if (isReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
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
                Text(text = status, style = MaterialTheme.typography.labelSmall, color = color)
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
private fun InstallProgressBanner(
    installState: DistroInstallState,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    val containerColor = when (installState) {
        is DistroInstallState.Failed -> MaterialTheme.colorScheme.errorContainer
        is DistroInstallState.Completed -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val contentColor = when (installState) {
        is DistroInstallState.Failed -> MaterialTheme.colorScheme.onErrorContainer
        is DistroInstallState.Completed -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    when (installState) {
                        is DistroInstallState.Downloading -> {
                            Text("Downloading ${installState.name}", style = MaterialTheme.typography.titleSmall, color = contentColor)
                            val sizeLabel = if (installState.totalBytes > 0L) {
                                "${formatBytes(installState.bytesRead)} / ${formatBytes(installState.totalBytes)} · ${formatBytes(installState.bytesPerSec)}/s"
                            } else {
                                "${formatBytes(installState.bytesRead)} · ${formatBytes(installState.bytesPerSec)}/s"
                            }
                            Text(sizeLabel, style = MaterialTheme.typography.labelSmall, color = contentColor.copy(alpha = 0.85f))
                        }
                        is DistroInstallState.Extracting -> {
                            Text("Extracting ${installState.name}", style = MaterialTheme.typography.titleSmall, color = contentColor)
                            Text(
                                "${installState.filesExtracted} files · ${installState.currentEntry}",
                                style = MaterialTheme.typography.labelSmall,
                                color = contentColor.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        is DistroInstallState.Completed -> {
                            Text("${installState.name} ready", style = MaterialTheme.typography.titleSmall, color = contentColor)
                            Text(
                                "${installState.fileCount} files unpacked (${formatBytes(installState.sizeBytes)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = contentColor.copy(alpha = 0.85f),
                            )
                        }
                        is DistroInstallState.Failed -> {
                            Text("Install failed: ${installState.name}", style = MaterialTheme.typography.titleSmall, color = contentColor)
                            Text(installState.message, style = MaterialTheme.typography.bodySmall, color = contentColor)
                        }
                        DistroInstallState.Idle -> Unit
                    }
                }
                if (installState is DistroInstallState.Downloading || installState is DistroInstallState.Extracting) {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.Outlined.Close, contentDescription = "Cancel", tint = contentColor)
                    }
                } else {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = "Dismiss", tint = contentColor)
                    }
                }
            }
            when (installState) {
                is DistroInstallState.Downloading -> {
                    if (installState.totalBytes > 0L) {
                        LinearProgressIndicator(
                            progress = { (installState.bytesRead.toFloat() / installState.totalBytes).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                            color = contentColor,
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = contentColor)
                    }
                }
                is DistroInstallState.Extracting -> {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = contentColor)
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun InstalledDistroCard(
    distro: DistroEntity,
    snapshot: KernelSnapshot,
    mountState: com.example.core.root.ChrootMountState,
    onLaunchChroot: () -> Unit,
    onLaunchProot: () -> Unit,
    onBrowse: () -> Unit,
    onOpenInHostShell: () -> Unit,
    onBootstrapGui: () -> Unit,
    onLaunchGui: () -> Unit,
    onStopUnmount: () -> Unit,
    onCopyScript: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(distro.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${distro.version} · ${distro.arch} · ${distro.packageManager} · ${formatBytes(distro.sizeBytes)} (${distro.fileCount} files)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_distro_${distro.id}")) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Remove ${distro.name}",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (snapshot.isRootAvailable) {
                    Button(
                        onClick = onLaunchChroot,
                        modifier = Modifier.weight(1f).testTag("launch_chroot_${distro.id}"),
                    ) {
                        Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Chroot")
                    }
                } else if (snapshot.isProotAvailable) {
                    Button(
                        onClick = onLaunchProot,
                        modifier = Modifier.weight(1f).testTag("launch_proot_${distro.id}"),
                    ) {
                        Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PRoot")
                    }
                } else {
                    Button(
                        onClick = onOpenInHostShell,
                        modifier = Modifier.weight(1f).testTag("open_shell_${distro.id}"),
                    ) {
                        Icon(Icons.Outlined.Terminal, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Open Shell")
                    }
                }
                OutlinedButton(
                    onClick = onBrowse,
                    modifier = Modifier.weight(1f).testTag("browse_rootfs_${distro.id}"),
                ) {
                    Icon(Icons.Outlined.FolderOpen, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Browse")
                }
            }

            if (snapshot.isRootAvailable) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilledTonalButton(
                        onClick = onBootstrapGui,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Setup XFCE Desktop", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = onLaunchGui,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Launch Desktop", maxLines = 1)
                    }
                }
                if (mountState != com.example.core.root.ChrootMountState.UNMOUNTED) {
                    OutlinedButton(
                        onClick = onStopUnmount,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Stop GUI & Safely Unmount (${mountState.name})")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = distro.rootfsPath,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onCopyScript) {
                    Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("chroot script")
                }
            }
        }
    }
}

@Composable
private fun CatalogTemplateCard(
    template: DistroTemplate,
    abi: String,
    alreadyInstalled: Boolean,
    enabled: Boolean,
    onInstall: () -> Unit,
) {
    val accent = Color(template.accentHex)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(accent),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${template.name} ${template.version}",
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
                        text = template.supportedArchLabel(abi),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                    )
                }
            }
            Text(
                text = template.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Archive ${template.approxSizeLabel} · pkg: ${template.packageManager}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = onInstall,
                    enabled = enabled,
                    modifier = Modifier.testTag("install_${template.id}"),
                ) {
                    Icon(Icons.Outlined.Download, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (alreadyInstalled) "Reinstall" else "Download")
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
