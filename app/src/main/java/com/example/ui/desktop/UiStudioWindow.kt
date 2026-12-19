package com.example.ui.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.design.DesignDocument
import com.example.core.shellconfig.ShellConfig
import com.example.core.shellconfig.ShellConfigEngine
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun UiStudioWindow(
    currentConfig: ShellConfig,
    savedDraftJson: String,
    designDocument: DesignDocument = DesignDocument(showLiveOnDesktop = false),
    canUndoDesign: Boolean = false,
    canRedoDesign: Boolean = false,
    ramPercent: Int = 0,
    powerBadge: String = "AUTO",
    clockText: String = "",
    onUpdateDesign: (DesignDocument, Boolean) -> Unit = { _, _ -> },
    onUndoDesign: () -> Unit = {},
    onRedoDesign: () -> Unit = {},
    onResetDesign: () -> Unit = {},
    onDraftChange: (String) -> Unit,
    onApplyConfig: (ShellConfig) -> Unit,
    onApplyRawJson: (String) -> Result<ShellConfig>,
    onApplyPreset: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var mode by remember { mutableIntStateOf(0) } // 0 = Figma Canvas, 1 = Theme Inspector, 2 = shell.json Code
    var rawJson by remember { mutableStateOf(savedDraftJson.ifBlank { currentConfig.toPrettyJson() }) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(currentConfig) {
        if (mode != 2) {
            rawJson = currentConfig.toPrettyJson()
        }
    }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(
                selected = mode == 0,
                onClick = { mode = 0 },
                leadingIcon = { Icon(Icons.Outlined.DashboardCustomize, null, modifier = Modifier.size(16.dp)) },
                label = { Text("Canvas", fontSize = 11.sp) },
                modifier = Modifier.testTag("ui_studio_tab_canvas"),
            )
            FilterChip(
                selected = mode == 1,
                onClick = { mode = 1 },
                leadingIcon = { Icon(Icons.Outlined.Tune, null, modifier = Modifier.size(16.dp)) },
                label = { Text("Theme", fontSize = 11.sp) },
            )
            FilterChip(
                selected = mode == 2,
                onClick = { mode = 2 },
                leadingIcon = { Icon(Icons.Outlined.Code, null, modifier = Modifier.size(16.dp)) },
                label = { Text("shell.json", fontSize = 11.sp) },
            )
            if (mode == 2) {
                Button(
                    onClick = {
                        val res = onApplyRawJson(rawJson)
                        errorMsg = res.exceptionOrNull()?.message
                    },
                    modifier = Modifier.testTag("ui_studio_hot_reload"),
                ) {
                    Icon(Icons.Outlined.Bolt, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Hot-Reload", fontSize = 11.sp)
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (mode == 0) {
            FigmaCanvasEditor(
                document = designDocument,
                canUndo = canUndoDesign,
                canRedo = canRedoDesign,
                ramPercent = ramPercent,
                powerBadge = powerBadge,
                clockText = clockText,
                onUpdateDocument = onUpdateDesign,
                onUndo = onUndoDesign,
                onRedo = onRedoDesign,
                onResetStarter = onResetDesign,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        } else if (mode == 1) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Live Shell Tree · ~/.config/lincore/shell.json",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )

                // Preset Selector
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = currentConfig.presetId == "workstation",
                        onClick = { onApplyPreset("workstation") },
                        label = { Text("Workstation") },
                    )
                    FilterChip(
                        selected = currentConfig.presetId == "classic",
                        onClick = { onApplyPreset("classic") },
                        label = { Text("Linux Classic") },
                    )
                    TextButton(onClick = { onApplyPreset("workstation") }) {
                        Icon(Icons.Outlined.RestartAlt, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset")
                    }
                }

                // Panel node
                NodeSection("panel { ... }") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = currentConfig.panelPosition == "top",
                            onClick = { onApplyConfig(currentConfig.copy(presetId = "custom", panelPosition = "top")) },
                            label = { Text("position: top") },
                        )
                        FilterChip(
                            selected = currentConfig.panelPosition == "bottom",
                            onClick = { onApplyConfig(currentConfig.copy(presetId = "custom", panelPosition = "bottom")) },
                            label = { Text("position: bottom") },
                        )
                    }
                    LabeledSlider(
                        label = "heightDp",
                        valueText = "${currentConfig.panelHeightDp} dp",
                        value = currentConfig.panelHeightDp.toFloat(),
                        range = 36f..60f,
                        onChange = { onApplyConfig(currentConfig.copy(presetId = "custom", panelHeightDp = it.toInt())) },
                    )
                    InlineToggle("showWorkspaces", currentConfig.showWorkspaces) {
                        onApplyConfig(currentConfig.copy(presetId = "custom", showWorkspaces = it))
                    }
                    InlineToggle("showRamTray", currentConfig.showRamTray) {
                        onApplyConfig(currentConfig.copy(presetId = "custom", showRamTray = it))
                    }
                }

                // Window Chrome node
                NodeSection("window { ... }") {
                    LabeledSlider(
                        label = "cornerRadiusDp",
                        valueText = "${currentConfig.windowCornerRadiusDp} dp",
                        value = currentConfig.windowCornerRadiusDp.toFloat(),
                        range = 0f..24f,
                        onChange = { onApplyConfig(currentConfig.copy(presetId = "custom", windowCornerRadiusDp = it.toInt())) },
                    )
                    LabeledSlider(
                        label = "borderWidthDp",
                        valueText = String.format("%.1f dp", currentConfig.windowBorderWidthDp),
                        value = currentConfig.windowBorderWidthDp,
                        range = 0f..3f,
                        onChange = { onApplyConfig(currentConfig.copy(presetId = "custom", windowBorderWidthDp = it)) },
                    )
                    LabeledSlider(
                        label = "titleBarHeightDp",
                        valueText = "${currentConfig.windowTitleBarHeightDp} dp",
                        value = currentConfig.windowTitleBarHeightDp.toFloat(),
                        range = 32f..52f,
                        onChange = { onApplyConfig(currentConfig.copy(presetId = "custom", windowTitleBarHeightDp = it.toInt())) },
                    )
                    LabeledSlider(
                        label = "opacity",
                        valueText = "${(currentConfig.windowOpacity * 100).toInt()}%",
                        value = currentConfig.windowOpacity,
                        range = 0.72f..1f,
                        onChange = { onApplyConfig(currentConfig.copy(presetId = "custom", windowOpacity = it)) },
                    )
                }

                // Desktop node
                NodeSection("desktop { ... }") {
                    InlineToggle("showDock", currentConfig.showDock) {
                        onApplyConfig(currentConfig.copy(presetId = "custom", showDock = it))
                    }
                    InlineToggle("showIcons", currentConfig.showDesktopIcons) {
                        onApplyConfig(currentConfig.copy(presetId = "custom", showDesktopIcons = it))
                    }
                    LabeledSlider(
                        label = "wallpaperDim",
                        valueText = "${(currentConfig.wallpaperDimAlpha * 100).toInt()}%",
                        value = currentConfig.wallpaperDimAlpha,
                        range = 0f..0.8f,
                        onChange = { onApplyConfig(currentConfig.copy(presetId = "custom", wallpaperDimAlpha = it)) },
                    )
                }

                // Tokens / Color Palette node
                NodeSection("tokens { accent, fontScale }") {
                    val accentSwatches = listOf(
                        "#39D353" to "Phosphor",
                        "#38BDF8" to "Cyan",
                        "#A78BFA" to "Violet",
                        "#F59E0B" to "Amber",
                        "#2DD4BF" to "Teal",
                        "#FB7185" to "Coral",
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        accentSwatches.forEach { (hex, name) ->
                            val selected = currentConfig.accentHex.equals(hex, ignoreCase = true)
                            val col = Color(android.graphics.Color.parseColor(hex))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(
                                        if (selected) 2.dp else 1.dp,
                                        if (selected) col else MaterialTheme.colorScheme.outlineVariant,
                                        RoundedCornerShape(8.dp),
                                    )
                                    .clickable { onApplyConfig(currentConfig.copy(presetId = "custom", accentHex = hex)) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(col))
                                Text(name, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    LabeledSlider(
                        label = "fontScale",
                        valueText = String.format("%.2fx", currentConfig.fontScale),
                        value = currentConfig.fontScale,
                        range = 0.8f..1.25f,
                        onChange = { onApplyConfig(currentConfig.copy(presetId = "custom", fontScale = it)) },
                    )
                }
            }
        } else {
            // Raw Declarative shell.json Editor
            Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (errorMsg != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "JSON error: $errorMsg",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
                val lineCount = remember(rawJson) { rawJson.count { it == '\n' } + 1 }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 10.dp),
                ) {
                    Column(
                        modifier = Modifier.width(38.dp).padding(end = 8.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        for (i in 1..lineCount) {
                            Text(
                                text = i.toString(),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.5.sp,
                                lineHeight = 18.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            )
                        }
                    }
                    BasicTextField(
                        value = rawJson,
                        onValueChange = {
                            rawJson = it
                            onDraftChange(it)
                            errorMsg = ShellConfigEngine.parse(it).exceptionOrNull()?.message
                        },
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.weight(1f).padding(end = 12.dp).testTag("ui_studio_json_editor"),
                    )
                }
            }
        }
    }
}

@Composable
private fun NodeSection(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
        )
        content()
    }
}

@Composable
private fun LabeledSlider(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall)
            Text(valueText, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun InlineToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
