package com.example.ui.desktop

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.root.RootReadinessReport
import com.example.core.root.RootStatus
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun RootGuideWindow(
    report: RootReadinessReport,
    completedSteps: Set<String>,
    onToggleStep: (String) -> Unit,
    onRecheckRoot: () -> Unit,
    onContinueWithoutRoot: () -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val badgeColor = when (report.status) {
        RootStatus.ROOT_ACTIVE -> MaterialTheme.colorScheme.primary
        RootStatus.POSSIBLY_UNLOCKABLE -> MaterialTheme.colorScheme.tertiary
        RootStatus.LIKELY_LOCKED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val badgeText = when (report.status) {
        RootStatus.ROOT_ACTIVE -> "ROOT ACTIVE"
        RootStatus.POSSIBLY_UNLOCKABLE -> "POSSIBLY UNLOCKABLE"
        RootStatus.LIKELY_LOCKED -> "LIKELY LOCKED"
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Security, null, tint = badgeColor, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${report.manufacturer} ${report.model}",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(badgeColor.copy(alpha = 0.16f))
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                        ) {
                            Text(badgeText, style = MaterialTheme.typography.labelSmall, color = badgeColor)
                        }
                    }
                    Text(report.compatibilityNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MiniSpec("Kernel", report.kernelRelease.take(16), Modifier.weight(1f))
                        MiniSpec("Patch Image", report.patchTargetImage, Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MiniSpec("Tool", report.recommendedTool.substringBefore(" "), Modifier.weight(1f))
                        MiniSpec("Slot", report.slotSuffix, Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onRecheckRoot,
                            modifier = Modifier.weight(1f).testTag("recheck_root_button"),
                        ) {
                            Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Re-Check Root", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = onContinueWithoutRoot,
                            modifier = Modifier.weight(1f).testTag("continue_without_root_button"),
                        ) {
                            Text("Use Unrooted", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        if (report.status != RootStatus.ROOT_ACTIVE) {
            item {
                Text(
                    text = "Optional Step-by-Step Rooting Guide (Tap to check off)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            items(report.steps, key = { it.id }) { step ->
                val done = completedSteps.contains(step.id)
                val borderCol = when {
                    step.isWarning -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
                    done -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    else -> MaterialTheme.colorScheme.outlineVariant
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (done) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.surfaceContainer,
                        )
                        .clickable { onToggleStep(step.id) }
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = when {
                                done -> Icons.Outlined.CheckCircle
                                step.isWarning -> Icons.Outlined.WarningAmber
                                else -> Icons.Outlined.RadioButtonUnchecked
                            },
                            contentDescription = null,
                            tint = when {
                                done -> MaterialTheme.colorScheme.primary
                                step.isWarning -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = step.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text(step.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!step.commandHint.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.background)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = step.commandHint,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("fastboot", step.commandHint))
                                    onToast("Copied command")
                                },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy command", modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun MiniSpec(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 8.dp, vertical = 5.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}
