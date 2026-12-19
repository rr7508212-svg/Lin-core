package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.UserPreferences
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TerminalPalettes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    preferences: UserPreferences,
    onDismiss: () -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
    onPaletteChange: (String) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onExtraKeysChange: (Boolean) -> Unit,
    onAutoScrollChange: (Boolean) -> Unit,
    onSaveProotPath: (String) -> Unit,
    onClearHistory: () -> Unit,
) {
    var prootDraft by remember(preferences.customProotPath) { mutableStateOf(preferences.customProotPath) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Settings", style = MaterialTheme.typography.headlineSmall)

            // Terminal Color Theme Presets
            Text("Terminal Color Theme", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TerminalPalettes.forEach { pal ->
                    val selected = pal.id == preferences.terminalPaletteId
                    Column(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .background(pal.background)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable { onPaletteChange(pal.id) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(pal.promptUser, pal.promptPath, pal.stderr).forEach { dot ->
                                Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = pal.label,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = pal.foreground,
                        )
                    }
                }
            }

            // Font size slider with live preview
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Terminal Font Size", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "${String.format("%.1f", preferences.terminalFontSizeSp)} sp",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = preferences.terminalFontSizeSp,
                    onValueChange = onFontSizeChange,
                    valueRange = 9.5f..20f,
                    modifier = Modifier.testTag("settings_font_slider"),
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SwitchRow(
                label = "Dark App Theme",
                subtitle = "Obsidian Kernel dark surfaces",
                checked = preferences.darkTheme,
                onCheckedChange = onDarkThemeChange,
            )
            SwitchRow(
                label = "Extra Control Keys Bar",
                subtitle = "Show TAB, CTRL, ^C, arrows, and symbols above keyboard",
                checked = preferences.showExtraKeysBar,
                onCheckedChange = onExtraKeysChange,
            )
            SwitchRow(
                label = "Auto-scroll Output",
                subtitle = "Jump to latest output line as commands stream",
                checked = preferences.autoScroll,
                onCheckedChange = onAutoScrollChange,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Optional local PRoot binary path
            Text("Local PRoot Binary (Optional)", style = MaterialTheme.typography.titleSmall)
            Text(
                text = "If you already have an executable proot binary on device, enter its path here to enable unrooted rootfs launching.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = prootDraft,
                    onValueChange = { prootDraft = it },
                    singleLine = true,
                    placeholder = { Text("/data/.../bin/proot") },
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onSaveProotPath(prootDraft) }) {
                    Text("Save")
                }
            }

            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = onClearHistory,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Clear Saved Command History")
            }
        }
    }
}

@Composable
private fun SwitchRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
