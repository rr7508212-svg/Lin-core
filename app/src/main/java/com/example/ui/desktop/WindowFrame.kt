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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.core.shellconfig.ShellConfig
import com.example.ui.theme.InterFontFamily
import kotlin.math.roundToInt

@Composable
fun FloatingWindowFrame(
    window: DesktopWindow,
    isFocused: Boolean,
    shellConfig: ShellConfig,
    windowBgColor: Color = shellConfig.windowBgColor,
    titleBarColor: Color = shellConfig.titleBarColor,
    accentColor: Color = shellConfig.accentColor,
    dangerColor: Color = shellConfig.dangerColor,
    textColor: Color = shellConfig.textColor,
    mutedColor: Color = shellConfig.mutedColor,
    borderColor: Color = shellConfig.borderColor,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    onFocus: () -> Unit,
    onMoveByFraction: (dx: Float, dy: Float) -> Unit,
    onResizeByFraction: (dw: Float, dh: Float) -> Unit,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    onTitleBarRightClick: ((Offset) -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val corner = if (window.isMaximized) 0.dp else shellConfig.windowCornerRadiusDp.dp
    val borderWidth = if (window.isMaximized) 0.dp else shellConfig.windowBorderWidthDp.dp
    val resolvedBorder = if (isFocused) accentColor.copy(alpha = 0.28f) else borderColor.copy(alpha = 0.35f)
    val effectiveTitleBarHeight = shellConfig.windowTitleBarHeightDp.coerceAtLeast(48).dp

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
    val elevation = if (isFocused && !window.isMaximized) 12.dp else 4.dp

    Surface(
        color = windowBgColor.copy(alpha = shellConfig.windowOpacity),
        shape = RoundedCornerShape(corner),
        shadowElevation = elevation,
        tonalElevation = if (isFocused) 4.dp else 1.dp,
        modifier = modifier
            .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
            .width(widthDp)
            .height(heightDp)
            .border(borderWidth, resolvedBorder, RoundedCornerShape(corner))
            // Focus window on any touch down without consuming the event or stealing taps from X / content
            .pointerInput(window.id, isFocused) {
                if (isFocused) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        if (event.changes.any { it.changedToDownIgnoreConsumed() }) {
                            onFocus()
                        }
                    }
                }
            },
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // ChromeOS / Material 3 Draggable Title Bar (drag only on icon+title area so controls never drop taps)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(effectiveTitleBarHeight)
                        .background(
                            if (isFocused) titleBarColor
                            else titleBarColor.copy(alpha = 0.72f),
                        )
                        .padding(start = 14.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .then(
                                if (onTitleBarRightClick != null) {
                                    Modifier.desktopPointerGestures(
                                        key = "win_title_${window.id}",
                                        onLeftClick = null,
                                        onRightClick = onTitleBarRightClick,
                                        allowLongPress = true,
                                        allowTwoFingerTap = false,
                                        pass = PointerEventPass.Initial,
                                    )
                                } else {
                                    Modifier
                                },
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
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = window.appType.icon(),
                            contentDescription = null,
                            tint = if (isFocused) accentColor else mutedColor,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = window.title,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = (14f * shellConfig.fontScale).sp,
                            color = if (isFocused) textColor else mutedColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(
                        modifier = Modifier.zIndex(2f),
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WindowControlBtn(
                            icon = Icons.Outlined.Remove,
                            contentDescription = "Minimize ${window.title}",
                            tint = mutedColor,
                            bgColor = Color.Transparent,
                            testTag = "win_min_${window.appType.id}",
                            onClick = onMinimize,
                        )
                        WindowControlBtn(
                            icon = if (window.isMaximized) Icons.Outlined.FilterNone else Icons.Outlined.CropSquare,
                            contentDescription = if (window.isMaximized) "Restore ${window.title}" else "Maximize ${window.title}",
                            tint = mutedColor,
                            bgColor = Color.Transparent,
                            testTag = "win_max_${window.appType.id}",
                            onClick = onToggleMaximize,
                        )
                        WindowControlBtn(
                            icon = Icons.Outlined.Close,
                            contentDescription = "Close ${window.title}",
                            tint = if (isFocused) MaterialTheme.colorScheme.onErrorContainer else dangerColor,
                            bgColor = if (isFocused) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f) else Color.Transparent,
                            testTag = "win_close_${window.appType.id}",
                            onClick = onClose,
                        )
                    }
                }
                HorizontalDivider(color = borderColor.copy(alpha = 0.35f))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    content()
                }
            }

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
                        tint = mutedColor.copy(alpha = 0.45f),
                        modifier = Modifier.padding(5.dp).size(12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WindowControlBtn(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    bgColor: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minWidth = 44.dp, minHeight = 48.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(bgColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}
