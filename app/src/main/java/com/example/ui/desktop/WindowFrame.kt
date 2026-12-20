package com.example.ui.desktop

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.example.core.shellconfig.ShellConfig
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LinCoreMotion
import com.example.ui.theme.springPressScale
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
    val effectiveTitleBarHeight = shellConfig.windowTitleBarHeightDp.coerceAtLeast(48).dp

    // Smooth GPU-only mount reveal (macOS-like gentle zoom + fade in)
    var mounted by remember(window.id) { mutableStateOf(false) }
    LaunchedEffect(window.id) { mounted = true }
    val mountProgress by animateFloatAsState(
        targetValue = if (mounted) 1f else 0f,
        animationSpec = LinCoreMotion.SmoothSpring,
        label = "win_mount_${window.id}",
    )

    // Smooth maximize / restore interpolation
    val maxProgress by animateFloatAsState(
        targetValue = if (window.isMaximized) 1f else 0f,
        animationSpec = LinCoreMotion.GentleSpring,
        label = "win_max_${window.id}",
    )

    val corner by animateDpAsState(
        targetValue = if (window.isMaximized) 0.dp else shellConfig.windowCornerRadiusDp.dp,
        animationSpec = LinCoreMotion.DpSpring,
        label = "win_corner_${window.id}",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (window.isMaximized) 0.dp else shellConfig.windowBorderWidthDp.dp,
        animationSpec = LinCoreMotion.DpSpring,
        label = "win_border_w_${window.id}",
    )
    val resolvedBorder by animateColorAsState(
        targetValue = if (isFocused) accentColor.copy(alpha = 0.30f) else borderColor.copy(alpha = 0.35f),
        animationSpec = LinCoreMotion.ColorSpring,
        label = "win_border_c_${window.id}",
    )
    val animatedTitleBarBg by animateColorAsState(
        targetValue = if (isFocused) titleBarColor else titleBarColor.copy(alpha = 0.72f),
        animationSpec = LinCoreMotion.ColorSpring,
        label = "win_title_bg_${window.id}",
    )
    val elevation by animateDpAsState(
        targetValue = if (isFocused && !window.isMaximized) 14.dp else 4.dp,
        animationSpec = LinCoreMotion.DpSpring,
        label = "win_elev_${window.id}",
    )
    val focusScale by animateFloatAsState(
        targetValue = if (isFocused || window.isMaximized) 1f else 0.99f,
        animationSpec = LinCoreMotion.SmoothSpring,
        label = "win_focus_scale_${window.id}",
    )

    val safeCorner = corner.coerceAtLeast(0.dp)
    val safeBorderWidth = borderWidth.coerceAtLeast(0.dp)
    val safeElevation = elevation.coerceAtLeast(0.dp)
    val safeMaxProgress = maxProgress.coerceIn(0f, 1f)

    // Drag offsets are mutated in gesture callbacks and read exclusively inside graphicsLayer
    // so dragging never triggers recomposition or relayout of the window content.
    val dragDxState = remember(window.id, window.xFraction) { mutableFloatStateOf(0f) }
    val dragDyState = remember(window.id, window.yFraction) { mutableFloatStateOf(0f) }
    var lastDragEndMs by remember(window.id) { mutableStateOf(0L) }
    var resizeDwPx by remember(window.id, window.widthFraction) { mutableFloatStateOf(0f) }
    var resizeDhPx by remember(window.id, window.heightFraction) { mutableFloatStateOf(0f) }

    val snapPositionAfterDrag = remember(window.xFraction, window.yFraction, lastDragEndMs) {
        android.os.SystemClock.uptimeMillis() - lastDragEndMs < 200L
    }
    val animX by animateFloatAsState(
        targetValue = window.xFraction.takeIf { it.isFinite() }?.coerceIn(0f, 0.95f) ?: 0f,
        animationSpec = if (snapPositionAfterDrag) {
            androidx.compose.animation.core.snap()
        } else {
            LinCoreMotion.SmoothSpring
        },
        label = "win_x_${window.id}",
    )
    val animY by animateFloatAsState(
        targetValue = window.yFraction.takeIf { it.isFinite() }?.coerceIn(0f, 0.95f) ?: 0f,
        animationSpec = if (snapPositionAfterDrag) {
            androidx.compose.animation.core.snap()
        } else {
            LinCoreMotion.SmoothSpring
        },
        label = "win_y_${window.id}",
    )
    val animW by animateFloatAsState(
        targetValue = window.widthFraction.takeIf { it.isFinite() }?.coerceIn(0.2f, 1f) ?: 0.9f,
        animationSpec = LinCoreMotion.SmoothSpring,
        label = "win_w_${window.id}",
    )
    val animH by animateFloatAsState(
        targetValue = window.heightFraction.takeIf { it.isFinite() }?.coerceIn(0.2f, 1f) ?: 0.7f,
        animationSpec = LinCoreMotion.SmoothSpring,
        label = "win_h_${window.id}",
    )

    val safeCanvasW = canvasWidthPx.takeIf { it.isFinite() && it > 0f } ?: 1f
    val safeCanvasH = canvasHeightPx.takeIf { it.isFinite() && it > 0f } ?: 1f
    val minWinWPx = minOf(with(density) { 180.dp.toPx() }, safeCanvasW)
    val minWinHPx = minOf(with(density) { 150.dp.toPx() }, safeCanvasH)
    val normalW = (safeCanvasW * animW.coerceIn(0.1f, 1f) + resizeDwPx).coerceIn(minWinWPx, safeCanvasW)
    val normalH = (safeCanvasH * animH.coerceIn(0.1f, 1f) + resizeDhPx).coerceIn(minWinHPx, safeCanvasH)
    val normalX = (safeCanvasW * animX.coerceIn(0f, 1f)).coerceIn(0f, (safeCanvasW - normalW).coerceAtLeast(0f))
    val normalY = (safeCanvasH * animY.coerceIn(0f, 1f)).coerceIn(0f, (safeCanvasH - normalH).coerceAtLeast(0f))

    val winW = lerp(normalW, safeCanvasW, safeMaxProgress).coerceIn(1f, safeCanvasW)
    val winH = lerp(normalH, safeCanvasH, safeMaxProgress).coerceIn(1f, safeCanvasH)
    val basePosX = lerp(normalX, 0f, safeMaxProgress).coerceAtLeast(0f)
    val basePosY = lerp(normalY, 0f, safeMaxProgress).coerceAtLeast(0f)

    val widthDp = with(density) { winW.toDp() }.coerceAtLeast(1.dp)
    val heightDp = with(density) { winH.toDp() }.coerceAtLeast(1.dp)
    val windowShape = RoundedCornerShape(safeCorner)

    Surface(
        color = windowBgColor.copy(alpha = shellConfig.windowOpacity),
        shape = windowShape,
        shadowElevation = safeElevation,
        tonalElevation = if (isFocused) 4.dp else 1.dp,
        modifier = modifier
            .offset { IntOffset(basePosX.roundToInt(), basePosY.roundToInt()) }
            .width(widthDp)
            .height(heightDp)
            .graphicsLayer {
                val maxDx = (safeCanvasW - winW).coerceAtLeast(0f)
                val maxDy = (safeCanvasH - winH).coerceAtLeast(0f)
                val clampedX = (basePosX + dragDxState.floatValue).coerceIn(0f, maxDx)
                val clampedY = (basePosY + dragDyState.floatValue).coerceIn(0f, maxDy)
                translationX = if (window.isMaximized) 0f else (clampedX - basePosX)
                translationY = (if (window.isMaximized) 0f else (clampedY - basePosY)) +
                    (1f - mountProgress.coerceIn(0f, 1f)) * 18.dp.toPx()
                val scale = (lerp(0.94f, 1f, mountProgress.coerceIn(0f, 1.05f)) * focusScale).coerceAtLeast(0.01f)
                scaleX = scale
                scaleY = scale
                alpha = mountProgress.coerceIn(0f, 1f)
            }
            .then(
                if (safeBorderWidth > 0.dp) {
                    Modifier.border(safeBorderWidth, resolvedBorder, windowShape)
                } else {
                    Modifier
                },
            )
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
                        .background(animatedTitleBarBg)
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
                                            dragDxState.floatValue += dragAmount.x
                                            dragDyState.floatValue += dragAmount.y
                                        }
                                    },
                                    onDragEnd = {
                                        if (!window.isMaximized && canvasWidthPx > 0f && canvasHeightPx > 0f) {
                                            lastDragEndMs = android.os.SystemClock.uptimeMillis()
                                            val dx = dragDxState.floatValue / canvasWidthPx
                                            val dy = dragDyState.floatValue / canvasHeightPx
                                            dragDxState.floatValue = 0f
                                            dragDyState.floatValue = 0f
                                            onMoveByFraction(dx, dy)
                                        }
                                    },
                                    onDragCancel = {
                                        dragDxState.floatValue = 0f
                                        dragDyState.floatValue = 0f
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
                                    if (safeCanvasW > 1f && safeCanvasH > 1f) {
                                        val dw = (resizeDwPx / safeCanvasW).takeIf { it.isFinite() } ?: 0f
                                        val dh = (resizeDhPx / safeCanvasH).takeIf { it.isFinite() } ?: 0f
                                        resizeDwPx = 0f
                                        resizeDhPx = 0f
                                        if (dw != 0f || dh != 0f) {
                                            onResizeByFraction(dw, dh)
                                        }
                                    } else {
                                        resizeDwPx = 0f
                                        resizeDhPx = 0f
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
    val animatedBg by animateColorAsState(
        targetValue = bgColor,
        animationSpec = LinCoreMotion.ColorSpring,
        label = "wcb_bg_$testTag",
    )
    val animatedTint by animateColorAsState(
        targetValue = tint,
        animationSpec = LinCoreMotion.ColorSpring,
        label = "wcb_tint_$testTag",
    )
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minWidth = 44.dp, minHeight = 48.dp)
            .springPressScale(pressedScale = 0.86f, key = testTag)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(animatedBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = animatedTint,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}
