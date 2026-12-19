package com.example.ui.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.Surface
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
    var mode by remember { mutableIntStateOf(0) }
    var rawJson by remember { mutableStateOf(savedDraftJson.ifBlank { currentConfig.toPrettyJson() }) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(currentConfig) {
        if (mode != 2) {
            rawJson = currentConfig.toPrettyJson()
        }
    }

    val scheme = MaterialTheme.colorScheme

    Column(modifier = modifier.fillMaxSize().background(scheme.surface)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(scheme.surfaceContainerLow)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = mode == 0,
                onClick = { mode = 0 },
                shape = CircleShape,
                leadingIcon = { Icon(Icons.Outlined.DashboardCustomize, null, modifier = Modifier.size(16.dp)) },
                label = { Text("Canvas") },
                modifier = Modifier.testTag("ui_studio_tab_canvas"),
            )
            FilterChip(
                selected = mode == 1,
                onClick = { mode = 1 },
                shape = CircleShape,
                leadingIcon = { Icon(Icons.Outlined.Tune, null, modifier = Modifier.size(16.dp)) },
                label = { Text("Theme") },
            )
            FilterChip(
                selected = mode == 2,
                onClick = { mode = 2 },
                shape = CircleShape,
                leadingIcon = { Icon(Icons.Outlined.Code, null, modifier = Modifier.size(16.dp)) },
                label = { Text("shell.json") },
            )
            if (mode == 2) {
                Button(
                    onClick = {
                        val res = onApplyRawJson(rawJson)
                        errorMsg = res.exceptionOrNull()?.message
                    },
                    shape = CircleShape,
                    modifier = Modifier.testTag("ui_studio_hot_reload"),
                ) {
                    Icon(Icons.Outlined.Bolt, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Apply")
                }
            }
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))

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
                    text = "Saved to ~/.config/lincore/shell.json",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = currentConfig.presetId == "workstation",
                        onClick = { onApplyPreset("workstation") },
                        shape = CircleShape,
                        label = { Text("Material Dark") },
                    )
                    FilterChip(
                        selected = currentConfig.presetId == "classic",
                        onClick = { onApplyPreset("classic") },
                        shape = CircleShape,
                        label = { Text("Material Light") },
                    )
                    TextButton(onClick = { onApplyPreset("workstation") }) {
                        Icon(Icons.Outlined.RestartAlt, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset")
                    }
                }

                NodeSection("Panel & Bar") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = currentConfig.panelPosition == "top",
                            onClick = { onApplyConfig(currentConfig.copy(presetId = "custom", panelPosition = "top")) },
                            shape = CircleShape,
                            label = { Text("Top Bar") },
                        )
                        FilterChip(
                            selected = currentConfig.panelPosition == "bottom",
                            onClick = { onApplyConfig(currentConfig.copy(presetId = "custom", panelPosition = "bottom")) },
                            shape = CircleShape,
                            label = { Text("Bottom Shelf") },
                        )
                    }
                    LabeledSlider(
                        label = "Bar Height",
                        valueText = "${currentConfig.panelHeightDp} dp",
                        value = currentConfig.panelHeightDp.toFloat(),
                        range = 36f..60f,
                        onChange = { onApplyConfig(currentConfig.copy(presetId = "custom", panelHeightDp = it.toInt())) },
                    )
                    InlineToggle("Show Workspaces (1–4)", currentConfig.showWorkspaces) {
                        onApplyConfig(currentConfig.copy(presetId = "custom", showWorkspaces = it))
                    }
                    InlineToggle("Show RAM Tray", currentConfig.showRamTray) {
                        onApplyConfig(currentConfig.copy(presetId = "custom", showRamTray = it))
                    }
                }

                NodeSection("Windows") {
                    LabeledSlider(
                        label = "Corner Radius",
                        valueText = "${currentConfig.windowCornerRadiusDp} dp",
                        value = currentConfig.windowCornerRadiusDp.toFloat(),
                        range = 0f..32f,
                        onChange = { onApplyConfig(currentConfig.copy(presetId = "custom", windowCornerRadiusDp = it.toInt())) },
                    )
                    LabeledSlider(
                        label = "Border Width",
                        valueText = String.format("%.1f dp", currentConfig.windowBorderWidthDp),
                        value = currentConfig.windowBorderWidthDp,
                        range = 0f..3f,
                        onChange = { onApplyConfig(currentConfig.copy(presetId = "custom", windowBorderWidthDp = it)) },
                    )
                    LabeledSlider(
                        label = "Title Bar Height",
                        valueText = "${currentConfig.windowTitleBarHeightDp} dp",
                        value = currentConfig.windowTitleBarHeightDp.toFloat(),
                        range = 32f..56f,
                        onChange = { onApplyConfig(currentConfig.copy(presetId = "custom", windowTitleBarHeightDp = it.toInt())) },
                    )
                    LabeledSlider(
                        label = "Window Opacity",
                        valueText = "${(currentConfig.windowOpacity * 100).toInt()}%",
                        value = currentConfig.windowOpacity,
                        range = 0.72f..1f,
                        onChange = { onApplyConfig(currentConfig.copy(presetId = "custom", windowOpacity = it)) },
                    )
                }

                NodeSection("Desktop & Dock") {
                    InlineToggle("Show Floating Dock", currentConfig.showDock) {
                        onApplyConfig(currentConfig.copy(presetId = "custom", showDock = it))
                    }
                    InlineToggle("Show Desktop Icons", currentConfig.showDesktopIcons) {
                        onApplyConfig(currentConfig.copy(presetId = "custom", showDesktopIcons = it))
                    }
                    LabeledSlider(
                        label = "Wallpaper Dim",
                        valueText = "${(currentConfig.wallpaperDimAlpha * 100).toInt()}%",
                        value = currentConfig.wallpaperDimAlpha,
                        range = 0f..0.8f,
                        onChange = { onApplyConfig(currentConfig.copy(presetId = "custom", wallpaperDimAlpha = it)) },
                    )
                }

                NodeSection("Accent & Scale") {
                    val accentSwatches = listOf(
                        "#A8C7FA" to "Pixel Blue",
                        "#7FCFFF" to "Sky",
                        "#6DD58C" to "Sage",
                        "#FDD663" to "Amber",
                        "#D7BDE4" to "Lavender",
                        "#F2B8B5" to "Coral",
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        accentSwatches.forEach { (hex, name) ->
                            val selected = currentConfig.accentHex.equals(hex, ignoreCase = true)
                            val col = Color(android.graphics.Color.parseColor(hex))
                            Surface(
                                color = if (selected) scheme.secondaryContainer else scheme.surfaceContainerHigh,
                                shape = CircleShape,
                                modifier = Modifier.clickable {
                                    onApplyConfig(currentConfig.copy(presetId = "custom", accentHex = hex))
                                },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                ) {
                                    Box(Modifier.size(12.dp).clip(CircleShape).background(col))
                                    Text(name, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    LabeledSlider(
                        label = "Title Font Scale",
                        valueText = String.format("%.2fx", currentConfig.fontScale),
                        value = currentConfig.fontScale,
                        range = 0.8f..1.25f,
                        onChange = { onApplyConfig(currentConfig.copy(presetId = "custom", fontScale = it)) },
                    )
                }
            }
        } else {
            Column(modifier = Modifier.weight(1f).fillMaxWidth().background(scheme.surfaceContainerLowest)) {
                if (errorMsg != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(scheme.errorContainer)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "JSON error: $errorMsg",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onErrorContainer,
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
                                color = scheme.onSurfaceVariant.copy(alpha = 0.5f),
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
                            color = scheme.onSurface,
                        ),
                        cursorBrush = SolidColor(scheme.primary),
                        modifier = Modifier.weight(1f).padding(end = 12.dp).testTag("ui_studio_json_editor"),
                    )
                }
            }
        }
    }
}

@Composable
private fun NodeSection(title: String, content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            content()
        }
    }
}

@Composable
private fun LabeledSlider(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun InlineToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
