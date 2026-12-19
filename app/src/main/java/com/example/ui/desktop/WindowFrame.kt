package com.example.ui.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.shellconfig.ShellConfig
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlin.math.roundToInt

@Composable
fun FloatingWindowFrame(
    window: DesktopWindow,
    isFocused: Boolean,
    shellConfig: ShellConfig,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    onFocus: () -> Unit,
    onMoveByFraction: (dx: Float, dy: Float) -> Unit,
    onResizeByFraction: (dw: Float, dh: Float) -> Unit,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val corner = if (window.isMaximized) 0.dp else shellConfig.windowCornerRadiusDp.dp
    val borderWidth = if (window.isMaximized) 0.dp else shellConfig.windowBorderWidthDp.dp
    val borderColor = if (isFocused) shellConfig.accentColor.copy(alpha = 0.72f) else shellConfig.borderColor

    var dragDxPx by remember(window.id, window.xFraction) { mutableFloatStateOf(0f) }
    var dragDyPx by remember(window.id, window.yFraction) { mutableFloatStateOf(0f) }
    var resizeDwPx by remember(window.id, window.widthFraction) { mutableFloatStateOf(0f) }
    var resizeDhPx by remember(window.id, window.heightFraction) { mutableFloatStateOf(0f) }

    val baseW = if (window.isMaximized) canvasWidthPx else (canvasWidthPx * window.widthFraction)
    val baseH = if (window.isMaximized) canvasHeightPx else (canvasHeightPx * window.heightFraction)
    val winW = if (window.isMaximized) canvasWidthPx else (baseW + resizeDwPx).coerceAtLeast(with(density) { 210.dp.toPx() })
    val winH = if (window.isMaximized) canvasHeightPx else (baseH + resizeDhPx).coerceAtLeast(with(density) { 180.dp.toPx() })
    val posX = if (window.isMaximized) 0f else (canvasWidthPx * window.xFraction + dragDxPx).coerceIn(0f, (canvasWidthPx - winW).coerceAtLeast(0f))
    val posY = if (window.isMaximized) 0f else (canvasHeightPx * window.yFraction + dragDyPx).coerceIn(0f, (canvasHeightPx - winH).coerceAtLeast(0f))

    val widthDp = with(density) { winW.toDp() }
    val heightDp = with(density) { winH.toDp() }
    val elevation = if (isFocused && !window.isMaximized) 10.dp else 3.dp

    Surface(
        color = shellConfig.windowBgColor.copy(alpha = shellConfig.windowOpacity),
        shape = RoundedCornerShape(corner),
        shadowElevation = elevation,
        modifier = Modifier
            .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
            .width(widthDp)
            .height(heightDp)
            .border(borderWidth, borderColor, RoundedCornerShape(corner))
            .clickable(onClick = onFocus),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Draggable Window Title Bar (commits onDragEnd for 120Hz smooth dragging)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(shellConfig.windowTitleBarHeightDp.dp)
                        .background(
                            if (isFocused) shellConfig.titleBarColor
                            else shellConfig.titleBarColor.copy(alpha = 0.78f),
                        )
                        .pointerInput(window.id, window.isMaximized, canvasWidthPx, canvasHeightPx) {
                            detectDragGestures(
                                onDragStart = { onFocus() },
                                onDrag = { change, dragAmount ->
                                    if (!window.isMaximized && canvasWidthPx > 0f && canvasHeightPx > 0f) {
                                        change.consume()
                                        dragDxPx += dragAmount.x
                                        dragDyPx += dragAmount.y
                                    }
                                },
                                onDragEnd = {
                                    if (!window.isMaximized && canvasWidthPx > 0f && canvasHeightPx > 0f) {
                                        val dx = dragDxPx / canvasWidthPx
                                        val dy = dragDyPx / canvasHeightPx
                                        dragDxPx = 0f
                                        dragDyPx = 0f
                                        onMoveByFraction(dx, dy)
                                    }
                                },
                                onDragCancel = {
                                    dragDxPx = 0f
                                    dragDyPx = 0f
                                },
                            )
                        }
                        .padding(start = 10.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = window.appType.icon(),
                        contentDescription = null,
                        tint = if (isFocused) shellConfig.accentColor else shellConfig.mutedColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = window.title,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (13f * shellConfig.fontScale).sp,
                        color = if (isFocused) shellConfig.textColor else shellConfig.mutedColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WindowControlBtn(
                            icon = Icons.Outlined.Remove,
                            contentDescription = "Minimize ${window.title}",
                            tint = shellConfig.mutedColor,
                            testTag = "win_min_${window.appType.id}",
                            onClick = onMinimize,
                        )
                        WindowControlBtn(
                            icon = if (window.isMaximized) Icons.Outlined.FilterNone else Icons.Outlined.CropSquare,
                            contentDescription = if (window.isMaximized) "Restore ${window.title}" else "Maximize ${window.title}",
                            tint = shellConfig.mutedColor,
                            testTag = "win_max_${window.appType.id}",
                            onClick = onToggleMaximize,
                        )
                        WindowControlBtn(
                            icon = Icons.Outlined.Close,
                            contentDescription = "Close ${window.title}",
                            tint = shellConfig.dangerColor,
                            testTag = "win_close_${window.appType.id}",
                            onClick = onClose,
                        )
                    }
                }
                HorizontalDivider(color = shellConfig.borderColor.copy(alpha = 0.7f))

                // Window Body Content
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    content()
                }
            }

            // Bottom-Right Resize Grip (only when floating)
            if (!window.isMaximized) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(28.dp)
                        .pointerInput(window.id, canvasWidthPx, canvasHeightPx) {
                            detectDragGestures(
                                onDragStart = { onFocus() },
                                onDrag = { change, dragAmount ->
                                    if (canvasWidthPx > 0f && canvasHeightPx > 0f) {
                                        change.consume()
                                        resizeDwPx += dragAmount.x
                                        resizeDhPx += dragAmount.y
                                    }
                                },
                                onDragEnd = {
                                    if (canvasWidthPx > 0f && canvasHeightPx > 0f) {
                                        val dw = resizeDwPx / canvasWidthPx
                                        val dh = resizeDhPx / canvasHeightPx
                                        resizeDwPx = 0f
                                        resizeDhPx = 0f
                                        onResizeByFraction(dw, dh)
                                    }
                                },
                                onDragCancel = {
                                    resizeDwPx = 0f
                                    resizeDhPx = 0f
                                },
                            )
                        },
                    contentAlignment = Alignment.BottomEnd,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInFull,
                        contentDescription = "Resize window",
                        tint = shellConfig.mutedColor.copy(alpha = 0.55f),
                        modifier = Modifier.padding(4.dp).size(12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WindowControlBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: androidx.compose.ui.graphics.Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
    }
}
