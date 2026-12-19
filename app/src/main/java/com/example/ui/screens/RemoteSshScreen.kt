package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.remote.RemoteHostProfile
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LinCoreMotion
import com.example.ui.theme.springPressScale

@Composable
fun RemoteSshScreen(
    hosts: List<RemoteHostProfile>,
    probingHostIds: Set<String>,
    onAddHost: (RemoteHostProfile) -> Unit,
    onDeleteHost: (String) -> Unit,
    onProbeHost: (RemoteHostProfile) -> Unit,
    onRunCommand: (String) -> Unit,
    onOpenWebUrl: (String) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<RemoteHostProfile?>(null) }

    fun copy(label: String, value: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, value))
        onToast("Copied $label")
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Remote & SSH",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Saved PCs & VPS · Live TCP Ping · SSH/SFTP Tunnels",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier
                        .springPressScale(pressedScale = 0.93f, key = "ssh_add_btn")
                        .testTag("ssh_add_host_button"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Host")
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Key-Safe Connections",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Text(
                        text = "Turn any VPS, home Linux box, or Mac into your phone's full desktop backend. LinCore never stores passwords — only connection info, optional SSH key paths, and port-forward rules.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f),
                    )
                }
            }
        }

        if (hosts.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Dns,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp),
                        )
                        Text("No saved servers or PCs yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Tap Add Host to save a VPS, Raspberry Pi, office PC, or Tailscale node. You can run real TCP reachability tests and launch SSH, SFTP, or port-forward tunnels in one tap.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(hosts, key = { it.id }) { profile ->
                val isProbing = profile.id in probingHostIds
                RemoteHostCard(
                    profile = profile,
                    isProbing = isProbing,
                    onProbe = { onProbeHost(profile) },
                    onConnectSsh = {
                        val cmd = profile.buildSshCommand()
                        copy("SSH command", cmd)
                        onRunCommand(cmd)
                    },
                    onConnectSftp = {
                        val cmd = profile.buildSftpCommand()
                        copy("SFTP command", cmd)
                        onRunCommand(cmd)
                    },
                    onCopyTunnel = {
                        copy("SSH port-forward command", profile.buildTunnelCommand())
                    },
                    onDelete = { deleteTarget = profile },
                )
            }
        }

        // Cloud PC quick launch cards
        item {
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Cloud, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Need a Cloud Linux PC?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
        }

        item {
            QuickCloudLinkCard(
                title = "GitHub Codespaces",
                subtitle = "Instant Ubuntu dev container with VS Code, terminal, Node & Python inside LinCore.",
                onOpen = { onOpenWebUrl("https://github.com/codespaces") },
            )
        }
        item {
            QuickCloudLinkCard(
                title = "Tailscale Mesh VPN",
                subtitle = "Connect securely to your home Windows/Linux PC from mobile data without port forwarding.",
                onOpen = { onOpenWebUrl("https://tailscale.com/download") },
            )
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showAddDialog) {
        AddRemoteHostDialog(
            onDismiss = { showAddDialog = false },
            onSave = { profile ->
                onAddHost(profile)
                showAddDialog = false
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            shape = RoundedCornerShape(26.dp),
            title = { Text("Remove ${target.name}?") },
            text = { Text("Deletes saved host profile ${target.username}@${target.host}:${target.port}.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteHost(target.id)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun RemoteHostCard(
    profile: RemoteHostProfile,
    isProbing: Boolean,
    onProbe: () -> Unit,
    onConnectSsh: () -> Unit,
    onConnectSftp: () -> Unit,
    onCopyTunnel: () -> Unit,
    onDelete: () -> Unit,
) {
    val statusColor by animateColorAsState(
        targetValue = when (profile.lastOnline) {
            true -> MaterialTheme.colorScheme.primary
            false -> MaterialTheme.colorScheme.error
            null -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = LinCoreMotion.ColorSpring,
        label = "ssh_status_${profile.id}",
    )
    val statusText = when {
        isProbing -> "PINGING…"
        profile.lastOnline == true -> "ONLINE · ${profile.lastLatencyMs ?: 0} ms"
        profile.lastOnline == false -> "UNREACHABLE"
        else -> profile.tag.uppercase()
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ssh_host_card_${profile.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${profile.username}@${profile.host}:${profile.port}",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(statusColor.copy(alpha = 0.14f))
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                ) {
                    Text(statusText, style = MaterialTheme.typography.labelSmall, color = statusColor)
                }
            }
            if (profile.localForward.isNotBlank() || profile.notes.isNotBlank()) {
                Text(
                    text = listOfNotNull(
                        profile.localForward.takeIf { it.isNotBlank() }?.let { "Forward: $it" },
                        profile.notes.takeIf { it.isNotBlank() },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onConnectSsh,
                    modifier = Modifier
                        .weight(1f)
                        .springPressScale(pressedScale = 0.94f, key = "ssh_conn_${profile.id}"),
                ) {
                    Icon(Icons.Outlined.Terminal, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("SSH", maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onConnectSftp,
                    modifier = Modifier.springPressScale(pressedScale = 0.94f, key = "sftp_${profile.id}"),
                ) {
                    Icon(Icons.Outlined.FolderOpen, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("SFTP", maxLines = 1)
                }
                IconButton(onClick = onProbe, enabled = !isProbing) {
                    if (isProbing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.NetworkCheck, contentDescription = "Test TCP reachability & latency")
                    }
                }
                IconButton(onClick = onCopyTunnel) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy SSH port-forward command")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete host", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun QuickCloudLinkCard(
    title: String,
    subtitle: String,
    onOpen: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        onClick = onOpen,
        modifier = Modifier
            .fillMaxWidth()
            .springPressScale(pressedScale = 0.97f, key = "cloud_$title"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Outlined.OpenInNew, contentDescription = "Open $title", tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun AddRemoteHostDialog(
    onDismiss: () -> Unit,
    onSave: (RemoteHostProfile) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var portText by remember { mutableStateOf("22") }
    var username by remember { mutableStateOf("ubuntu") }
    var keyHint by remember { mutableStateOf("") }
    var forward by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf("VPS") }
    val tags = listOf("VPS", "Home PC", "Pi / Lab", "Cloud")

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        title = { Text("Add SSH / Remote Host") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Label") },
                    placeholder = { Text("My Ubuntu VPS") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ssh_input_name"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = host,
                        onValueChange = { host = it },
                        label = { Text("Host / IP") },
                        placeholder = { Text("203.0.113.10") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("ssh_input_host"),
                    )
                    OutlinedTextField(
                        value = portText,
                        onValueChange = { portText = it.filter(Char::isDigit).take(5) },
                        label = { Text("Port") },
                        singleLine = true,
                        modifier = Modifier.width(84.dp),
                    )
                }
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = keyHint,
                    onValueChange = { keyHint = it },
                    label = { Text("SSH key path (optional)") },
                    placeholder = { Text("~/.ssh/id_ed25519") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = forward,
                    onValueChange = { forward = it },
                    label = { Text("Local forward -L (optional)") },
                    placeholder = { Text("8080:127.0.0.1:8080") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    tags.forEach { t ->
                        FilterChip(
                            selected = tag == t,
                            onClick = { tag = t },
                            label = { Text(t, maxLines = 1) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanHost = host.trim()
                    if (cleanHost.isNotEmpty()) {
                        onSave(
                            RemoteHostProfile(
                                name = name.trim().ifBlank { cleanHost },
                                host = cleanHost,
                                port = portText.toIntOrNull()?.coerceIn(1, 65535) ?: 22,
                                username = username.trim().ifBlank { "root" },
                                tag = tag,
                                keyPathHint = keyHint.trim(),
                                localForward = forward.trim(),
                            ),
                        )
                    }
                },
                enabled = host.isNotBlank(),
                modifier = Modifier.testTag("ssh_save_host_button"),
            ) {
                Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save Host")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
