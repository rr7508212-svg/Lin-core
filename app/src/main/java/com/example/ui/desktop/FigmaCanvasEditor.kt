package com.example.ui.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Grid4x4
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.SmartButton
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.design.DesignActionType
import com.example.core.design.DesignDocument
import com.example.core.design.DesignLayer
import com.example.core.design.DesignLayerType
import com.example.core.design.FigmaDesignEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlin.math.roundToInt

private enum class CanvasDrawer { NONE, ADD, LAYERS, INSPECT }

private val SWATCH_COLORS = listOf(
    "#0E141D", "#10161F", "#16202C", "#132A1C",
    "#39D353", "#38BDF8", "#A78BFA", "#F59E0B",
    "#2DD4BF", "#F43F5E", "#E6EDF3", "#00000000",
)

@Composable
fun FigmaCanvasEditor(
    document: DesignDocument,
    canUndo: Boolean,
    canRedo: Boolean,
    ramPercent: Int,
    powerBadge: String,
    clockText: String,
    onUpdateDocument: (DesignDocument, Boolean) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onResetStarter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedLayerId by remember { mutableStateOf<String?>(document.layers.lastOrNull()?.id) }
    var activeDrawer by remember { mutableStateOf(CanvasDrawer.NONE) }
    var zoom by remember { mutableFloatStateOf(1.0f) }

    // Local smooth drag buffer — keeps whole desktop from recomposing at 120Hz during drags!
    var draftLayers by remember(document.layers) { mutableStateOf(document.layers) }

    val selectedLayer = remember(draftLayers, selectedLayerId) {
        draftLayers.firstOrNull { it.id == selectedLayerId }
    }

    val currentDoc by rememberUpdatedState(document)

    Column(modifier = modifier.fillMaxSize().background(Color(0xFF0A0D12))) {
        // Top Figma-Style Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.testTag("figma_undo")) {
                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.testTag("figma_redo")) {
                Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo", modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = { onUpdateDocument(document.copy(snapToGrid = !document.snapToGrid), true) },
                modifier = Modifier.testTag("figma_snap_toggle"),
            ) {
                Icon(
                    Icons.Outlined.Grid4x4,
                    contentDescription = "Snap to grid",
                    tint = if (document.snapToGrid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            // Zoom controls
            Text(
                text = "${(zoom * 100).roundToInt()}%",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        zoom = when {
                            zoom < 0.99f -> 1.0f
                            zoom < 1.3f -> 1.4f
                            else -> 0.8f
                        }
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
            // Live on Desktop toggle pill
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (document.showLiveOnDesktop) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        else MaterialTheme.colorScheme.surfaceVariant,
                    )
                    .border(
                        1.dp,
                        if (document.showLiveOnDesktop) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(8.dp),
                    )
                    .clickable {
                        onUpdateDocument(document.copy(showLiveOnDesktop = !document.showLiveOnDesktop), true)
                    }
                    .padding(horizontal = 9.dp, vertical = 6.dp)
                    .testTag("figma_live_toggle"),
            ) {
                Text(
                    text = if (document.showLiveOnDesktop) "LIVE ON" else "SHOW LIVE",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (document.showLiveOnDesktop) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Central Dot-Grid Artboard Workspace (cached drawing, crisp vector sizing)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF0C1016))
                .drawWithCache {
                    val spacing = 20.dp.toPx()
                    val dotColor = Color(0xFF1F2B3B)
                    val radius = 1.2.dp.toPx()
                    onDrawBehind {
                        var x = 0f
                        while (x < size.width) {
                            var y = 0f
                            while (y < size.height) {
                                drawCircle(dotColor, radius = radius, center = Offset(x, y))
                                y += spacing
                            }
                            x += spacing
                        }
                    }
                }
                .clickable { selectedLayerId = null },
            contentAlignment = Alignment.Center,
        ) {
            // Crisp Vector Phone Artboard Frame (real size changes instead of blurry raster scale!)
            val boardHeightFraction = (0.90f * zoom).coerceIn(0.65f, 0.98f)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxHeight(boardHeightFraction)
                    .aspectRatio(9f / 17.5f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF0B1220),
                                Color(0xFF0E1B24),
                                Color(0xFF090D14),
                            ),
                        ),
                    )
                    .border(1.5.dp, Color(0xFF2D3E52), RoundedCornerShape(18.dp))
                    .drawWithCache {
                        val showGrid = document.snapToGrid
                        val lineCol = Color.White.copy(alpha = 0.055f)
                        onDrawWithContent {
                            drawContent()
                            if (showGrid) {
                                val stepX = size.width * 0.10f
                                val stepY = size.height * 0.10f
                                var gx = stepX
                                while (gx < size.width) {
                                    drawLine(lineCol, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                                    gx += stepX
                                }
                                var gy = stepY
                                while (gy < size.height) {
                                    drawLine(lineCol, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                                    gy += stepY
                                }
                            }
                        }
                    },
            ) {
                val density = LocalDensity.current
                val boardW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                val boardH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

                // Render layers bottom-to-top using local draftLayers for 120fps buttery dragging
                draftLayers.filter { it.visible }.forEach { layer ->
                    val isSelected = layer.id == selectedLayerId
                    val lx = (layer.x * boardW).roundToInt()
                    val ly = (layer.y * boardH).roundToInt()
                    val lwDp = with(density) { (layer.width * boardW).toDp() }
                    val lhDp = with(density) { (layer.height * boardH).toDp() }

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(lx, ly) }
                            .size(width = lwDp, height = lhDp)
                            .clickable { selectedLayerId = layer.id }
                            .pointerInput(layer.id, layer.locked, boardW, boardH) {
                                if (layer.locked) return@pointerInput
                                detectDragGestures(
                                    onDragStart = { selectedLayerId = layer.id },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val step = currentDoc.gridStepFraction
                                        val snap = currentDoc.snapToGrid
                                        draftLayers = draftLayers.map { item ->
                                            if (item.id != layer.id) item
                                            else {
                                                val rawX = (item.x + dragAmount.x / boardW).coerceIn(0f, 1f - item.width)
                                                val rawY = (item.y + dragAmount.y / boardH).coerceIn(0f, 1f - item.height)
                                                val nx = FigmaDesignEngine.snapValue(rawX, step, snap)
                                                val ny = FigmaDesignEngine.snapValue(rawY, step, snap)
                                                item.copy(
                                                    x = nx.coerceIn(0f, 1f - item.width),
                                                    y = ny.coerceIn(0f, 1f - item.height),
                                                )
                                            }
                                        }
                                    },
                                    onDragEnd = {
                                        onUpdateDocument(currentDoc.copy(layers = draftLayers), true)
                                    },
                                )
                            },
                    ) {
                        DesignLayerVisual(
                            layer = layer,
                            ramPercent = ramPercent,
                            powerBadge = powerBadge,
                            clockText = clockText,
                            scaleFactor = (0.72f * zoom).coerceIn(0.55f, 1.0f),
                            modifier = Modifier.fillMaxSize(),
                        )

                        // Selection outline + corner handle (Figma style)
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .border(1.5.dp, Color(0xFF38BDF8), RoundedCornerShape(2.dp)),
                            )
                            if (!layer.locked) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .offset(x = 5.dp, y = 5.dp)
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF38BDF8))
                                        .border(2.dp, Color.White, CircleShape)
                                        .pointerInput(layer.id, boardW, boardH) {
                                            detectDragGestures(
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    val step = currentDoc.gridStepFraction
                                                    val snap = currentDoc.snapToGrid
                                                    draftLayers = draftLayers.map { item ->
                                                        if (item.id != layer.id) item
                                                        else {
                                                            val rawW = (item.width + dragAmount.x / boardW).coerceIn(0.08f, 1f - item.x)
                                                            val rawH = (item.height + dragAmount.y / boardH).coerceIn(0.025f, 1f - item.y)
                                                            val nw = FigmaDesignEngine.snapValue(rawW, step, snap)
                                                            val nh = FigmaDesignEngine.snapValue(rawH, step, snap)
                                                            item.copy(
                                                                width = nw.coerceIn(0.08f, 1f - item.x),
                                                                height = nh.coerceIn(0.025f, 1f - item.y),
                                                            )
                                                        }
                                                    }
                                                },
                                                onDragEnd = {
                                                    onUpdateDocument(currentDoc.copy(layers = draftLayers), true)
                                                },
                                            )
                                        },
                                )
                            }
                        }
                    }
                }
            }

            // Floating live coordinates badge for selected layer
            selectedLayer?.let { l ->
                Surface(
                    color = Color(0xFF10161F).copy(alpha = 0.92f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 6.dp)
                        .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
                ) {
                    Text(
                        text = "${l.name}  ·  X ${(l.x * 100).roundToInt()}%  Y ${(l.y * 100).roundToInt()}%  ·  ${(l.width * 100).roundToInt()}×${(l.height * 100).roundToInt()}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.5.sp,
                        color = Color(0xFF38BDF8),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // Expandable Drawer Panel (+ Add / Layers / Inspector)
        AnimatedVisibility(visible = activeDrawer != CanvasDrawer.NONE) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                when (activeDrawer) {
                    CanvasDrawer.ADD -> AddLayerDrawer(
                        onAdd = { type ->
                            val newLayer = FigmaDesignEngine.createLayer(type, document.layers.size)
                            onUpdateDocument(document.copy(layers = document.layers + newLayer), true)
                            selectedLayerId = newLayer.id
                            activeDrawer = CanvasDrawer.INSPECT
                        },
                        onResetStarter = {
                            onResetStarter()
                            selectedLayerId = null
                        },
                    )
                    CanvasDrawer.LAYERS -> LayersPanelDrawer(
                        layers = document.layers,
                        selectedLayerId = selectedLayerId,
                        onSelect = { selectedLayerId = it },
                        onToggleVisible = { id ->
                            onUpdateDocument(FigmaDesignEngine.updateLayer(document, id) { it.copy(visible = !it.visible) }, true)
                        },
                        onToggleLock = { id ->
                            onUpdateDocument(FigmaDesignEngine.updateLayer(document, id) { it.copy(locked = !it.locked) }, true)
                        },
                        onMoveZ = { id, forward ->
                            onUpdateDocument(FigmaDesignEngine.moveLayerZ(document, id, forward), true)
                        },
                        onDuplicate = { id ->
                            val (next, newId) = FigmaDesignEngine.duplicateLayer(document, id)
                            onUpdateDocument(next, true)
                            selectedLayerId = newId
                        },
                        onDelete = { id ->
                            onUpdateDocument(FigmaDesignEngine.deleteLayer(document, id), true)
                            if (selectedLayerId == id) selectedLayerId = null
                        },
                    )
                    CanvasDrawer.INSPECT -> LayerInspectorDrawer(
                        layer = selectedLayer,
                        onChange = { updated ->
                            selectedLayerId?.let { id ->
                                onUpdateDocument(FigmaDesignEngine.updateLayer(document, id) { updated }, true)
                            }
                        },
                        onDelete = {
                            selectedLayerId?.let { id ->
                                onUpdateDocument(FigmaDesignEngine.deleteLayer(document, id), true)
                                selectedLayerId = null
                            }
                        },
                        onDuplicate = {
                            selectedLayerId?.let { id ->
                                val (next, newId) = FigmaDesignEngine.duplicateLayer(document, id)
                                onUpdateDocument(next, true)
                                selectedLayerId = newId
                            }
                        },
                    )
                    CanvasDrawer.NONE -> Unit
                }
            }
        }

        // Bottom Figma Tool Dock
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolDockButton(
                label = "Move",
                icon = Icons.Outlined.OpenWith,
                selected = activeDrawer == CanvasDrawer.NONE,
                onClick = { activeDrawer = CanvasDrawer.NONE },
                testTag = "figma_tool_move",
            )
            ToolDockButton(
                label = "+ Add",
                icon = Icons.Outlined.Add,
                selected = activeDrawer == CanvasDrawer.ADD,
                onClick = { activeDrawer = if (activeDrawer == CanvasDrawer.ADD) CanvasDrawer.NONE else CanvasDrawer.ADD },
                testTag = "figma_tool_add",
            )
            ToolDockButton(
                label = "Layers (${document.layers.size})",
                icon = Icons.Outlined.Layers,
                selected = activeDrawer == CanvasDrawer.LAYERS,
                onClick = { activeDrawer = if (activeDrawer == CanvasDrawer.LAYERS) CanvasDrawer.NONE else CanvasDrawer.LAYERS },
                testTag = "figma_tool_layers",
            )
            ToolDockButton(
                label = "Inspect",
                icon = Icons.Outlined.Tune,
                selected = activeDrawer == CanvasDrawer.INSPECT,
                onClick = { activeDrawer = if (activeDrawer == CanvasDrawer.INSPECT) CanvasDrawer.NONE else CanvasDrawer.INSPECT },
                testTag = "figma_tool_inspect",
            )
        }
    }
}

/** Shared live visual renderer — used inside BOTH the Figma artboard AND the real LinCore desktop! */
@Composable
fun DesignLayerVisual(
    layer: DesignLayer,
    ramPercent: Int,
    powerBadge: String,
    clockText: String,
    scaleFactor: Float = 1f,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape((layer.cornerRadiusDp * scaleFactor).dp)
    val baseMod = modifier
        .alpha(layer.opacity)
        .clip(shape)
        .background(layer.fillColor)
        .then(
            if (layer.strokeWidthDp > 0f && !layer.strokeHex.equals("#00000000", ignoreCase = true)) {
                Modifier.border((layer.strokeWidthDp * scaleFactor).coerceAtLeast(0.5f).dp, layer.strokeColor, shape)
            } else Modifier,
        )
        .then(
            if (onClick != null && layer.action != DesignActionType.NONE) Modifier.clickable(onClick = onClick)
            else Modifier,
        )

    when (layer.type) {
        DesignLayerType.FRAME, DesignLayerType.DIVIDER -> Box(modifier = baseMod)
        DesignLayerType.TEXT -> Box(modifier = baseMod.padding(horizontal = 4.dp), contentAlignment = Alignment.CenterStart) {
            Text(
                text = layer.text,
                fontFamily = SpaceGroteskFontFamily,
                fontSize = (layer.fontSizeSp * scaleFactor).sp,
                fontWeight = if (layer.isBold) FontWeight.Bold else FontWeight.Normal,
                color = layer.textColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DesignLayerType.BUTTON -> Box(modifier = baseMod.padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
            Text(
                text = layer.text,
                fontFamily = SpaceGroteskFontFamily,
                fontSize = (layer.fontSizeSp * scaleFactor).sp,
                fontWeight = FontWeight.SemiBold,
                color = layer.textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DesignLayerType.SHORTCUT -> Column(
            modifier = baseMod.padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.SmartButton,
                contentDescription = layer.text,
                tint = layer.strokeColor.takeIf { layer.strokeWidthDp > 0f } ?: layer.textColor,
                modifier = Modifier.size((18 * scaleFactor).coerceAtLeast(12f).dp),
            )
            if (layer.text.isNotBlank()) {
                Text(
                    text = layer.text,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = (layer.fontSizeSp * scaleFactor * 0.9f).sp,
                    color = layer.textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
        DesignLayerType.STATUS_PILL -> Box(modifier = baseMod.padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
            val resolved = layer.text
                .replace("RAM", "${ramPercent}%", ignoreCase = true)
                .replace("PWR", powerBadge, ignoreCase = true)
                .replace("TIME", clockText.ifBlank { "--:--" }, ignoreCase = true)
            Text(
                text = resolved,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = (layer.fontSizeSp * scaleFactor).sp,
                fontWeight = FontWeight.Bold,
                color = layer.textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ToolDockButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
        Text(label, fontFamily = JetBrainsMonoFontFamily, fontSize = 9.5.sp, color = tint, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddLayerDrawer(
    onAdd: (DesignLayerType) -> Unit,
    onResetStarter: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Add Layer to Artboard", style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = onResetStarter) {
                Icon(Icons.Outlined.RestartAlt, null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Reset Starter", fontSize = 11.sp)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DesignLayerType.entries.forEach { type ->
                FilterChip(
                    selected = false,
                    onClick = { onAdd(type) },
                    leadingIcon = { Icon(Icons.Outlined.Add, null, modifier = Modifier.size(15.dp)) },
                    label = { Text(type.label, fontSize = 11.sp) },
                    modifier = Modifier.testTag("figma_add_${type.id}"),
                )
            }
        }
        Text(
            text = "Tip: Drag any layer to move it on the phone artboard, drag the blue corner dot to resize, then tap SHOW LIVE to run your design on your real desktop.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LayersPanelDrawer(
    layers: List<DesignLayer>,
    selectedLayerId: String?,
    onSelect: (String) -> Unit,
    onToggleVisible: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onMoveZ: (String, Boolean) -> Unit,
    onDuplicate: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("Layers (top-most first)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        layers.asReversed().forEach { layer ->
            val selected = layer.id == selectedLayerId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) Color(0xFF38BDF8).copy(alpha = 0.14f) else MaterialTheme.colorScheme.background)
                    .border(1.dp, if (selected) Color(0xFF38BDF8) else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                    .clickable { onSelect(layer.id) }
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(layer.name, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(layer.type.label, fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onMoveZ(layer.id, true) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.ArrowUpward, contentDescription = "Bring forward", modifier = Modifier.size(15.dp))
                }
                IconButton(onClick = { onMoveZ(layer.id, false) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.ArrowDownward, contentDescription = "Send backward", modifier = Modifier.size(15.dp))
                }
                IconButton(onClick = { onToggleVisible(layer.id) }, modifier = Modifier.size(32.dp)) {
                    Icon(
                        if (layer.visible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                        contentDescription = "Toggle visibility",
                        modifier = Modifier.size(15.dp),
                    )
                }
                IconButton(onClick = { onToggleLock(layer.id) }, modifier = Modifier.size(32.dp)) {
                    Icon(
                        if (layer.locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                        contentDescription = "Toggle lock",
                        modifier = Modifier.size(15.dp),
                    )
                }
                IconButton(onClick = { onDuplicate(layer.id) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Duplicate", modifier = Modifier.size(15.dp))
                }
                IconButton(onClick = { onDelete(layer.id) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LayerInspectorDrawer(
    layer: DesignLayer?,
    onChange: (DesignLayer) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    if (layer == null) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Text(
                "Tap any layer on the canvas to inspect its style, position, and click action.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(layer.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            IconButton(onClick = onDuplicate, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = "Duplicate layer", modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete layer", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
            }
        }

        // Editable Text Label (when applicable)
        if (layer.type != DesignLayerType.FRAME && layer.type != DesignLayerType.DIVIDER) {
            CompactField("Text (supports RAM, PWR, TIME)", layer.text) { onChange(layer.copy(text = it)) }
        }

        // Fill Color Swatches
        Text("Fill Color", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SWATCH_COLORS.forEach { hex ->
                val col = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Transparent)
                val sel = layer.fillHex.equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(col)
                        .border(if (sel) 2.dp else 1.dp, if (sel) Color.White else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        .clickable { onChange(layer.copy(fillHex = hex)) },
                )
            }
        }

        // Stroke Color Swatches
        Text("Stroke / Accent Color", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SWATCH_COLORS.forEach { hex ->
                val col = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Transparent)
                val sel = layer.strokeHex.equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(col)
                        .border(if (sel) 2.dp else 1.dp, if (sel) Color.White else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        .clickable { onChange(layer.copy(strokeHex = hex, strokeWidthDp = if (hex == "#00000000") 0f else layer.strokeWidthDp.coerceAtLeast(1f))) },
                )
            }
        }

        MiniSlider("Corner Radius", "${layer.cornerRadiusDp.roundToInt()} dp", layer.cornerRadiusDp, 0f..32f) {
            onChange(layer.copy(cornerRadiusDp = it))
        }
        MiniSlider("Opacity", "${(layer.opacity * 100).roundToInt()}%", layer.opacity, 0.1f..1f) {
            onChange(layer.copy(opacity = it))
        }
        if (layer.type != DesignLayerType.FRAME && layer.type != DesignLayerType.DIVIDER) {
            MiniSlider("Font Size", "${layer.fontSizeSp.roundToInt()} sp", layer.fontSizeSp, 9f..26f) {
                onChange(layer.copy(fontSizeSp = it))
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Bold Text", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
                Switch(checked = layer.isBold, onCheckedChange = { onChange(layer.copy(isBold = it)) })
            }
        }

        // Real Desktop Click Action Binding
        Text("Tap Action on Live Desktop", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            DesignActionType.entries.forEach { act ->
                FilterChip(
                    selected = layer.action == act,
                    onClick = { onChange(layer.copy(action = act)) },
                    label = { Text(act.label, fontSize = 10.sp) },
                )
            }
        }
        if (layer.action == DesignActionType.RUN_COMMAND) {
            CompactField("Shell command to run", layer.commandPayload) { onChange(layer.copy(commandPayload = it)) }
        }
    }
}

@Composable
private fun CompactField(label: String, value: String, onValueChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.background)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun MiniSlider(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
            Text(valueText, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}
