package com.example.ui.desktop

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.distro.DistroCatalog
import com.example.core.root.RootReadinessReport
import com.example.core.root.RootStatus
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily

@Composable
fun BootSequenceScreen(
    boot: BootStatusUi,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Terminal,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(
                        text = "LinCore",
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "On-Device Linux",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            LinearProgressIndicator(
                progress = { boot.progressFraction.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round,
            )
            Text(
                text = boot.statusLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    boot.logs.takeLast(6).forEach { line ->
                        Text(
                            text = line,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FirstRunSetupWizard(
    rootReport: RootReadinessReport?,
    initialUsername: String = "",
    initialDisplayName: String = "",
    initialHostname: String = "lincore",
    initialDistroId: String = "",
    initialPresetId: String = "workstation",
    onComplete: (
        presetId: String,
        openRootGuide: Boolean,
        username: String,
        displayName: String,
        hostname: String,
        selectedDistroId: String?,
        localArchiveUri: Uri?,
    ) -> Unit,
    onCancel: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var step by remember { mutableIntStateOf(0) }
    var username by remember { mutableStateOf(initialUsername.ifBlank { "user" }) }
    BackHandler(enabled = step > 0 || onCancel != null) {
        if (step > 0) step -= 1 else onCancel?.invoke()
    }
    var displayName by remember { mutableStateOf(initialDisplayName) }
    var hostname by remember { mutableStateOf(initialHostname.ifBlank { "lincore" }) }
    var selectedDistroId by remember {
        mutableStateOf<String?>(initialDistroId.ifBlank { null })
    }
    var localArchiveUri by remember { mutableStateOf<Uri?>(null) }
    var localArchiveLabel by remember { mutableStateOf<String?>(null) }
    var selectedPreset by remember { mutableStateOf(initialPresetId.ifBlank { "workstation" }) }

    val cleanUsername = username.trim().lowercase().replace(Regex("[^a-z0-9_-]"), "").ifBlank { "user" }
    val cleanHostname = hostname.trim().lowercase().replace(Regex("[^a-z0-9-]"), "").ifBlank { "lincore" }

    val archivePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            localArchiveUri = uri
            localArchiveLabel = uri.lastPathSegment?.substringAfterLast('/') ?: "Selected rootfs archive"
            selectedDistroId = null
        }
    }

    val scheme = MaterialTheme.colorScheme

    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.drawable.wallpaper_lincore_desktop_1797644291916),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.surface.copy(alpha = 0.88f)),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top progress & step header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Step ${step + 1} of 3",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                if (onCancel != null) {
                    TextButton(onClick = onCancel) {
                        Text("Close")
                    }
                }
            }
            LinearProgressIndicator(
                progress = { (step + 1) / 3f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = scheme.primary,
                trackColor = scheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round,
            )

            when (step) {
                0 -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(
                            color = scheme.primaryContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Person, contentDescription = null, tint = scheme.onPrimaryContainer)
                            }
                        }
                        Column {
                            Text("Create Local Linux Account", style = MaterialTheme.typography.headlineSmall, color = scheme.onSurface)
                            Text(
                                "Stored only on this phone — no cloud login required.",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }

                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it.take(24) },
                        singleLine = true,
                        label = { Text("Linux username") },
                        placeholder = { Text("e.g. alex") },
                        supportingText = { Text("Lowercase letters, numbers, - or _") },
                        modifier = Modifier.fillMaxWidth().testTag("wizard_username_input"),
                    )

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(40) },
                        singleLine = true,
                        label = { Text("Display name (optional)") },
                        placeholder = { Text("e.g. Alex Rivera") },
                        modifier = Modifier.fillMaxWidth().testTag("wizard_display_name_input"),
                    )

                    OutlinedTextField(
                        value = hostname,
                        onValueChange = { hostname = it.take(24) },
                        singleLine = true,
                        label = { Text("Device hostname") },
                        placeholder = { Text("lincore") },
                        modifier = Modifier.fillMaxWidth().testTag("wizard_hostname_input"),
                    )

                    Surface(
                        color = scheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text("Terminal prompt preview", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                            Text(
                                text = "$cleanUsername@$cleanHostname:~\$ ",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 14.sp,
                                color = scheme.primary,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                1 -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(
                            color = scheme.primaryContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Layers, contentDescription = null, tint = scheme.onPrimaryContainer)
                            }
                        }
                        Column {
                            Text("Choose a Linux OS", style = MaterialTheme.typography.headlineSmall, color = scheme.onSurface)
                            Text(
                                "Select an ARM64 rootfs to install or pick your own archive.",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Honest technical note
                    Surface(
                        color = scheme.secondaryContainer.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(Icons.Outlined.Info, contentDescription = null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Android already runs a real Linux kernel. Instead of a bare-metal PC .iso dual-boot, LinCore installs a native ARM64 Linux rootfs (.tar.gz / .tar.xz) launched via root chroot or a configured PRoot binary. Real apk / apt commands require an installed rootfs.",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSecondaryContainer,
                            )
                        }
                    }

                    DistroCatalog.templates.forEach { tpl ->
                        val isSelected = selectedDistroId == tpl.id && localArchiveUri == null
                        OptionSelectCard(
                            title = "${tpl.name} ${tpl.version}",
                            badge = "${tpl.approxSizeLabel} · ${tpl.packageManager}",
                            subtitle = tpl.summary,
                            selected = isSelected,
                            onClick = {
                                selectedDistroId = tpl.id
                                localArchiveUri = null
                                localArchiveLabel = null
                            },
                            testTag = "wizard_distro_${tpl.id}",
                        )
                    }

                    OptionSelectCard(
                        title = "Import Local OS Archive File",
                        badge = ".tar.gz / .tar.xz",
                        subtitle = localArchiveLabel?.let { "Selected: $it" }
                            ?: "Pick a rootfs tarball already saved on your phone (no storage permission required).",
                        selected = localArchiveUri != null,
                        onClick = {
                            archivePicker.launch(
                                arrayOf(
                                    "application/gzip",
                                    "application/x-gzip",
                                    "application/x-xz",
                                    "application/x-tar",
                                    "application/octet-stream",
                                    "*/*",
                                ),
                            )
                        },
                        testTag = "wizard_import_local_os",
                    )

                    OutlinedButton(
                        onClick = {
                            archivePicker.launch(
                                arrayOf(
                                    "application/gzip",
                                    "application/x-gzip",
                                    "application/x-xz",
                                    "application/x-tar",
                                    "application/octet-stream",
                                    "*/*",
                                ),
                            )
                        },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (localArchiveUri != null) "Change Local OS File…" else "Browse Local OS File…")
                    }

                    OptionSelectCard(
                        title = "Host Shell Only (for now)",
                        badge = "/system/bin/sh",
                        subtitle = "Skip downloading a rootfs right now. You can install Alpine, Ubuntu, or import a file anytime in Distros & Root or Settings.",
                        selected = selectedDistroId == null && localArchiveUri == null,
                        onClick = {
                            selectedDistroId = null
                            localArchiveUri = null
                            localArchiveLabel = null
                        },
                        testTag = "wizard_distro_host_only",
                    )
                }

                else -> {
                    Text(
                        text = "Desktop Style & Boot",
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "Review your local Linux setup before launching the desktop.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PresetCard(
                            title = "Material Dark",
                            subtitle = "Top bar + pill dock\nFollows wallpaper",
                            selected = selectedPreset == "workstation",
                            onClick = { selectedPreset = "workstation" },
                            modifier = Modifier.weight(1f),
                        )
                        PresetCard(
                            title = "Material Light",
                            subtitle = "Bottom shelf\nBright tonal look",
                            selected = selectedPreset == "classic",
                            onClick = { selectedPreset = "classic" },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Surface(
                        color = scheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("Ready to launch", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Account: $cleanUsername@$cleanHostname" +
                                    if (displayName.isNotBlank()) " (${displayName.trim()})" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                            val osSummary = when {
                                localArchiveUri != null -> "Import local file: ${localArchiveLabel ?: "archive"}"
                                selectedDistroId != null -> {
                                    val t = DistroCatalog.findById(selectedDistroId!!)
                                    "Install ${t?.name ?: selectedDistroId} (${t?.approxSizeLabel.orEmpty()})"
                                }
                                else -> "Host Shell (/system/bin/sh) — install a distro later anytime"
                            }
                            Text(
                                text = "Linux OS: $osSummary",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (rootReport != null) {
                        val containerColor = when (rootReport.status) {
                            RootStatus.ROOT_ACTIVE -> scheme.primaryContainer
                            RootStatus.POSSIBLY_UNLOCKABLE -> scheme.tertiaryContainer
                            RootStatus.LIKELY_LOCKED -> scheme.surfaceContainerHigh
                        }
                        val contentColor = when (rootReport.status) {
                            RootStatus.ROOT_ACTIVE -> scheme.onPrimaryContainer
                            RootStatus.POSSIBLY_UNLOCKABLE -> scheme.onTertiaryContainer
                            RootStatus.LIKELY_LOCKED -> scheme.onSurface
                        }
                        Surface(
                            color = containerColor.copy(alpha = 0.94f),
                            contentColor = contentColor,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Security, null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = when (rootReport.status) {
                                            RootStatus.ROOT_ACTIVE -> "Root Detected — Full chroot Ready"
                                            RootStatus.POSSIBLY_UNLOCKABLE -> "Root Optional (${rootReport.manufacturer})"
                                            RootStatus.LIKELY_LOCKED -> "Unrooted Mode Recommended"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                }
                                Text(
                                    text = rootReport.compatibilityNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = contentColor.copy(alpha = 0.85f),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            if (step == 2 && rootReport != null && rootReport.status == RootStatus.POSSIBLY_UNLOCKABLE) {
                FilledTonalButton(
                    onClick = {
                        onComplete(
                            selectedPreset,
                            true,
                            cleanUsername,
                            displayName.trim(),
                            cleanHostname,
                            selectedDistroId,
                            localArchiveUri,
                        )
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("wizard_open_root_guide"),
                ) {
                    Icon(Icons.Outlined.Security, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Guide Me Through Rooting (Optional)")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step -= 1 },
                        shape = CircleShape,
                        modifier = Modifier.height(52.dp).testTag("wizard_back"),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Back")
                    }
                }
                Button(
                    onClick = {
                        if (step < 2) {
                            step += 1
                        } else {
                            onComplete(
                                selectedPreset,
                                false,
                                cleanUsername,
                                displayName.trim(),
                                cleanHostname,
                                selectedDistroId,
                                localArchiveUri,
                            )
                        }
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag(if (step < 2) "wizard_next" else "wizard_boot_desktop"),
                ) {
                    if (step < 2) {
                        Text(if (step == 0) "Next: Choose Linux OS" else "Next: Desktop Style")
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    } else {
                        Icon(Icons.Outlined.DesktopWindows, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (selectedDistroId != null || localArchiveUri != null) "Save, Install & Boot"
                            else if (rootReport?.status == RootStatus.ROOT_ACTIVE) "Boot Linux Desktop"
                            else "Continue to Linux Desktop",
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun OptionSelectCard(
    title: String,
    badge: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val scheme = MaterialTheme.colorScheme
    val bg = if (selected) scheme.primaryContainer.copy(alpha = 0.92f) else scheme.surfaceContainerHigh.copy(alpha = 0.92f)
    val fg = if (selected) scheme.onPrimaryContainer else scheme.onSurface
    val sub = if (selected) fg.copy(alpha = 0.85f) else scheme.onSurfaceVariant
    val borderColor = if (selected) scheme.primary else scheme.outlineVariant.copy(alpha = 0.45f)

    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = if (selected) 4.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                if (selected) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                } else {
                    Text(
                        text = badge,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.5.sp,
                        color = scheme.primary,
                    )
                }
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = sub)
        }
    }
}

@Composable
private fun PresetCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)
    val fg = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    val sub = if (selected) fg.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(24.dp),
        tonalElevation = if (selected) 4.dp else 1.dp,
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (selected) {
                    Icon(Icons.Outlined.CheckCircle, null, modifier = Modifier.size(18.dp))
                }
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = sub)
        }
    }
}
