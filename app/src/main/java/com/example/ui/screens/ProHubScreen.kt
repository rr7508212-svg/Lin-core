package com.example.ui.screens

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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Window
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.springPressScale

enum class WorkspaceWorkflow(
    val id: String,
    val title: String,
    val subtitle: String,
    val layoutNote: String,
    val icon: ImageVector,
    val accentHex: Long,
) {
    CODING_DESK(
        id = "coding",
        title = "Coding Desk",
        subtitle = "VS Code Web + Terminal snapped side-by-side for real editing & CLI work.",
        layoutNote = "50 / 50 Split",
        icon = Icons.Outlined.Code,
        accentHex = 0xFF007ACC,
    ),
    DEVOPS_FLEET(
        id = "devops",
        title = "DevOps & SSH Desk",
        subtitle = "Remote SSH Fleet + Terminal + System Monitor auto-tiled for server control.",
        layoutNote = "3-Window Grid",
        icon = Icons.Outlined.Dns,
        accentHex = 0xFF00897B,
    ),
    WINDOWS_LAB(
        id = "winlab",
        title = "Windows Lab",
        subtitle = "Windows Apps (.exe / .msi inspector & Wine runner) + Files side-by-side.",
        layoutNote = "50 / 50 Split",
        icon = Icons.Outlined.Window,
        accentHex = 0xFF0078D4,
    ),
    CREATOR_STUDIO(
        id = "creator",
        title = "Creator & UI Desk",
        subtitle = "UI Studio visual desktop designer + Code Editor ready for live theme work.",
        layoutNote = "50 / 50 Split",
        icon = Icons.Outlined.Palette,
        accentHex = 0xFF8E24AA,
    ),
}

@Composable
fun ProHubScreen(
    onLaunchWorkflow: (WorkspaceWorkflow) -> Unit,
    onTileAllWindows: () -> Unit,
    onOpenRemoteSsh: () -> Unit,
    onOpenWinApps: () -> Unit,
    onNotifyProWaitlist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val freeFeatures = remember {
        listOf(
            "Local Linux terminal, Files, Code Editor & Firefox with persistent logins",
            "Right-click context menus, marquee select, pinch zoom & PC keyboard",
            "Official Alpine / Ubuntu minirootfs downloader & custom rootfs import",
            "Windows .exe / .msi downloader & real PE header / SHA-256 inspector",
        )
    }
    val proFeatures = remember {
        listOf(
            "One-Tap Workspace Workflows (Coding Desk, DevOps Fleet, Windows Lab)",
            "Animated Split-Screen Tiling & Snap Left/Right/Quad Window Manager",
            "Unlimited Saved Remote SSH / SFTP Hosts with Live TCP Latency Probes",
            "Custom Desktop Themes, Live UI Studio JSON Presets & Multi-Workspaces",
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Hero Header
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WorkspacePremium,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "LinCore Pro Studio",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "Pocket workstation tools people actually pay for",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                        }
                    }
                    Text(
                        text = "Every workflow below works right now inside LinCore — snap windows smoothly, manage remote Linux/Windows servers via SSH, and launch full desk layouts in one tap.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onTileAllWindows,
                            modifier = Modifier
                                .weight(1f)
                                .springPressScale(pressedScale = 0.94f, key = "pro_tile_now")
                                .testTag("pro_tile_windows_button"),
                        ) {
                            Icon(Icons.Outlined.GridView, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tile Open Windows", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = onOpenRemoteSsh,
                            modifier = Modifier
                                .springPressScale(pressedScale = 0.94f, key = "pro_open_ssh")
                                .testTag("pro_open_ssh_button"),
                        ) {
                            Icon(Icons.Outlined.Dns, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("SSH", maxLines = 1)
                        }
                    }
                }
            }
        }

        // One-Tap Workspace Workflows
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "One-Tap Workspace Workflows",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        items(WorkspaceWorkflow.entries, key = { it.id }) { workflow ->
            val accent = Color(workflow.accentHex)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .springPressScale(pressedScale = 0.97f, key = "wf_${workflow.id}"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(workflow.icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = workflow.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.14f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text(workflow.layoutNote, style = MaterialTheme.typography.labelSmall, color = accent)
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = workflow.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onLaunchWorkflow(workflow) },
                        modifier = Modifier
                            .springPressScale(pressedScale = 0.92f, key = "launch_wf_${workflow.id}")
                            .testTag("launch_workflow_${workflow.id}"),
                    ) {
                        Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("Launch")
                    }
                }
            }
        }

        // Honest Free vs Pro Plan Comparison (Zero Fake Billing)
        item {
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.DesktopWindows, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Plan Blueprint (Free vs Pro)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Included Free", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    freeFeatures.forEach { feat ->
                        PlanFeatureRow(feat, highlight = false)
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "LinCore Pro",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "Suggested: ₹299/mo · ₹1,999 lifetime",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    proFeatures.forEach { feat ->
                        PlanFeatureRow(feat, highlight = true)
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onNotifyProWaitlist,
                            modifier = Modifier.weight(1f).testTag("pro_billing_info_button"),
                        ) {
                            Text("Enable Play Billing Later")
                        }
                        OutlinedButton(onClick = onOpenWinApps) {
                            Text("WinApps")
                        }
                    }
                    Text(
                        text = "Preview mode: Google Play Billing is not wired yet, so all Pro workspace tools are unlocked right now with zero charges.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f),
                    )
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun PlanFeatureRow(text: String, highlight: Boolean) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(
            imageVector = Icons.Outlined.CheckCircle,
            contentDescription = null,
            tint = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 1.dp).size(16.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
