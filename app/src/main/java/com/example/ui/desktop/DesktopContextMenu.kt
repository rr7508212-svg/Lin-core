package com.example.ui.desktop

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import com.example.ui.theme.LinCoreMotion
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.ui.theme.InterFontFamily
import kotlin.math.roundToInt

data class ContextMenuEntry(
    val label: String,
    val icon: ImageVector,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

data class ContextMenuRequest(
    val title: String,
    val subtitle: String? = null,
    val anchorInCanvasPx: Offset = Offset.Zero,
    val entries: List<ContextMenuEntry>,
)

/**
 * Mouse/touch-style pointer gesture modifier:
 * - Single tap (or mouse left click) -> Left click (onLeftClick)
 * - Hold (long press) or hardware mouse right-click -> Right click (onRightClick)
 * - Optional two-finger tap -> Right click when allowTwoFingerTap = true
 *
 * Single-finger drags past touchSlop are not consumed so scrolling and marquee selection work naturally.
 */
@Composable
fun Modifier.desktopPointerGestures(
    key: Any? = Unit,
    onLeftClick: (() -> Unit)? = null,
    onRightClick: (rootOffset: Offset) -> Unit,
    allowLongPress: Boolean = true,
    allowTwoFingerTap: Boolean = false,
    pass: PointerEventPass = PointerEventPass.Main,
): Modifier {
    val view = LocalView.current
    val originHolder = remember { FloatArray(2) }
    return this
        .onGloballyPositioned { coords ->
            val p = coords.positionInRoot()
            originHolder[0] = p.x
            originHolder[1] = p.y
        }
        .pointerInput(key, onLeftClick != null, allowLongPress, allowTwoFingerTap) {
            val touchSlop = viewConfiguration.touchSlop
            val longPressMs = viewConfiguration.longPressTimeoutMillis
            awaitEachGesture {
                val firstDown = awaitFirstDown(requireUnconsumed = false, pass = pass)
                val downTime = firstDown.uptimeMillis
                val startPos = firstDown.position
                var maxPointers = 1
                var draggedFar = false
                var twoFingerMidpoint = startPos
                var twoFingerInitialMidpoint: Offset? = null
                var triggeredLongPress = false

                // Support physical USB/Bluetooth mouse secondary button (right-click) immediately on press
                if (currentEvent.buttons.isSecondaryPressed) {
                    firstDown.consume()
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    onRightClick(Offset(originHolder[0] + startPos.x, originHolder[1] + startPos.y))
                    while (true) {
                        val drain = awaitPointerEvent(pass = pass)
                        drain.changes.forEach { it.consume() }
                        if (drain.changes.none { it.pressed }) break
                    }
                    return@awaitEachGesture
                }

                while (true) {
                    val elapsed = (android.os.SystemClock.uptimeMillis() - downTime).coerceAtLeast(0L)
                    val waitForLongPress = allowLongPress && maxPointers == 1 && !draggedFar
                    val remaining = if (waitForLongPress) {
                        (longPressMs - elapsed).coerceIn(1L, longPressMs)
                    } else {
                        Long.MAX_VALUE / 2
                    }

                    val event = if (waitForLongPress) {
                        withTimeoutOrNull(remaining) { awaitPointerEvent(pass = pass) }
                    } else {
                        awaitPointerEvent(pass = pass)
                    }

                    if (event == null) {
                        // Long-press fired while single finger remained steady
                        if (allowLongPress && maxPointers == 1 && !draggedFar) {
                            triggeredLongPress = true
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            onRightClick(Offset(originHolder[0] + startPos.x, originHolder[1] + startPos.y))
                            // Drain remaining events until finger lifts so child clickable doesn't fire
                            while (true) {
                                val drain = awaitPointerEvent(pass = pass)
                                drain.changes.forEach { it.consume() }
                                if (drain.changes.none { it.pressed }) break
                            }
                        }
                        break
                    }

                    if (event.buttons.isSecondaryPressed && !triggeredLongPress) {
                        triggeredLongPress = true
                        val pos = event.changes.firstOrNull()?.position ?: startPos
                        event.changes.forEach { it.consume() }
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        onRightClick(Offset(originHolder[0] + pos.x, originHolder[1] + pos.y))
                        while (true) {
                            val drain = awaitPointerEvent(pass = pass)
                            drain.changes.forEach { it.consume() }
                            if (drain.changes.none { it.pressed }) break
                        }
                        break
                    }

                    val pressed = event.changes.filter { it.pressed }
                    if (event.changes.size >= 2 || pressed.size >= 2) {
                        maxPointers = maxOf(maxPointers, maxOf(event.changes.size, pressed.size))
                        val pts = if (pressed.isNotEmpty()) pressed else event.changes
                        val mid = Offset(
                            x = pts.map { it.position.x }.average().toFloat(),
                            y = pts.map { it.position.y }.average().toFloat(),
                        )
                        if (twoFingerInitialMidpoint == null) {
                            twoFingerInitialMidpoint = mid
                        } else if ((mid - twoFingerInitialMidpoint).getDistance() > touchSlop * 2.5f) {
                            draggedFar = true
                        }
                        twoFingerMidpoint = mid
                    }

                    // Check drag distance for single-finger scroll / marquee selection passthrough
                    if (maxPointers == 1) {
                        val move = event.changes.firstOrNull { it.id == firstDown.id }
                        if (move != null) {
                            val dist = (move.position - startPos).getDistance()
                            if (dist > touchSlop || move.positionChange().getDistance() > touchSlop * 2f) {
                                draggedFar = true
                            }
                            if (move.isConsumed && !move.changedToUp()) {
                                draggedFar = true
                            }
                        }
                    }

                    if (pressed.isEmpty()) {
                        if (!triggeredLongPress) {
                            val releaseTime = event.changes.maxOfOrNull { it.uptimeMillis } ?: downTime
                            val duration = releaseTime - downTime
                            if (allowTwoFingerTap && maxPointers >= 2 && !draggedFar && duration < 550L && event.changes.none { it.isConsumed }) {
                                event.changes.forEach { it.consume() }
                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                onRightClick(Offset(originHolder[0] + twoFingerMidpoint.x, originHolder[1] + twoFingerMidpoint.y))
                            } else if (maxPointers == 1 && !draggedFar && onLeftClick != null && event.changes.none { it.isConsumed }) {
                                event.changes.forEach { it.consume() }
                                onLeftClick()
                            }
                        }
                        break
                    }
                }
            }
        }
}

@Composable
fun DesktopContextMenuOverlay(
    request: ContextMenuRequest?,
    canvasOriginInRoot: Offset,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    onDismiss: () -> Unit,
) {
    val density = LocalDensity.current
    val scheme = MaterialTheme.colorScheme

    var lastRequest by remember { mutableStateOf<ContextMenuRequest?>(null) }
    if (request != null) {
        lastRequest = request
    }
    val activeRequest = request ?: lastRequest ?: return
    val visible = request != null

    val menuWidthPx = with(density) { 236.dp.toPx() }
    val estMenuHeightPx = with(density) { (44 + activeRequest.entries.size * 44).dp.toPx() }
    val padPx = with(density) { 10.dp.toPx() }

    val anchorX = activeRequest.anchorInCanvasPx.x - canvasOriginInRoot.x
    val anchorY = activeRequest.anchorInCanvasPx.y - canvasOriginInRoot.y
    val localX = anchorX.coerceIn(padPx, (canvasWidthPx - menuWidthPx - padPx).coerceAtLeast(padPx))
    val localY = anchorY.coerceIn(padPx, (canvasHeightPx - estMenuHeightPx - padPx).coerceAtLeast(padPx))
    val originX = ((anchorX - localX) / menuWidthPx).coerceIn(0f, 1f)
    val originY = ((anchorY - localY) / estMenuHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(999f)
            .then(
                if (visible) {
                    Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss,
                        )
                        .testTag("desktop_context_menu_scrim")
                } else {
                    Modifier
                },
            ),
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = LinCoreMotion.QuickFadeIn) +
                scaleIn(
                    initialScale = 0.86f,
                    transformOrigin = TransformOrigin(originX, originY),
                    animationSpec = LinCoreMotion.SnappySpring,
                ),
            exit = fadeOut(animationSpec = LinCoreMotion.QuickFadeOut) +
                scaleOut(
                    targetScale = 0.93f,
                    transformOrigin = TransformOrigin(originX, originY),
                    animationSpec = LinCoreMotion.QuickFadeOut,
                ),
            modifier = Modifier.offset { IntOffset(localX.roundToInt(), localY.roundToInt()) },
        ) {
            Surface(
                color = scheme.surfaceContainerHigh,
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 14.dp,
                tonalElevation = 8.dp,
                modifier = Modifier
                    .width(236.dp)
                    .heightIn(max = 420.dp)
                    .testTag("desktop_context_menu"),
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Mouse,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeRequest.title,
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            activeRequest.subtitle?.let { sub ->
                                Text(
                                    text = sub,
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.5.sp,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    HorizontalDivider(
                        color = scheme.outlineVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(vertical = 4.dp, horizontal = 10.dp),
                    )
                    activeRequest.entries.forEach { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    entry.onClick()
                                }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = entry.icon,
                                contentDescription = null,
                                tint = if (entry.destructive) scheme.error else scheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = entry.label,
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                                color = if (entry.destructive) scheme.error else scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DockShortcutsDialog(
    pinnedAppIds: List<String>,
    onToggleApp: (DesktopAppType) -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Bottom Dock Shortcuts",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Add or remove apps shown in the bottom shortcut bar. You can also hold any shortcut to open its menu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                DesktopAppType.entries.forEach { app ->
                    val pinned = app.id in pinnedAppIds
                    Surface(
                        color = if (pinned) scheme.secondaryContainer.copy(alpha = 0.65f) else scheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onToggleApp(app) }
                            .testTag("dock_toggle_${app.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (pinned) scheme.primaryContainer else scheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = app.icon(),
                                    contentDescription = null,
                                    tint = if (pinned) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = scheme.onSurface,
                                )
                                Text(
                                    text = if (pinned) "Pinned in dock" else "Tap to add",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = pinned,
                                onCheckedChange = { onToggleApp(app) },
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onResetDefaults) {
                Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Defaults")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        },
    )
}
