package com.example.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/**
 * Shared Apple-inspired motion tokens for LinCore.
 * Critically damped springs give fluid, interruptible motion with zero harsh jitter.
 */
object LinCoreMotion {
    val SmoothSpring = spring<Float>(
        dampingRatio = 0.86f,
        stiffness = 380f,
    )

    val SmoothOffsetSpring = spring<IntOffset>(
        dampingRatio = 0.86f,
        stiffness = 380f,
    )

    val SnappySpring = spring<Float>(
        dampingRatio = 0.80f,
        stiffness = 540f,
    )

    val SnappyOffsetSpring = spring<IntOffset>(
        dampingRatio = 0.82f,
        stiffness = 520f,
    )

    val SnappySizeSpring = spring<IntSize>(
        dampingRatio = 0.82f,
        stiffness = 520f,
    )

    val GentleSpring = spring<Float>(
        dampingRatio = 0.90f,
        stiffness = 290f,
    )

    val GentleOffsetSpring = spring<IntOffset>(
        dampingRatio = 0.90f,
        stiffness = 290f,
    )

    val GentleSizeSpring = spring<IntSize>(
        dampingRatio = 0.90f,
        stiffness = 290f,
    )

    val TactileSpring = spring<Float>(
        dampingRatio = 0.68f,
        stiffness = 620f,
    )

    val ColorSpring = spring<Color>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 420f,
    )

    val DpSpring = spring<Dp>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 380f,
    )

    val QuickFadeIn = tween<Float>(
        durationMillis = 160,
        easing = FastOutSlowInEasing,
    )

    val QuickFadeOut = tween<Float>(
        durationMillis = 130,
        easing = FastOutSlowInEasing,
    )

    val MediumFade = tween<Float>(
        durationMillis = 210,
        easing = FastOutSlowInEasing,
    )
}

/**
 * Non-consuming GPU press-scale feedback (mimics iOS/macOS spring press)
 * without stealing taps, drags, or right-click long-press gestures.
 */
fun Modifier.springPressScale(
    pressedScale: Float = 0.92f,
    restScale: Float = 1f,
    key: Any = Unit,
): Modifier = composed {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else restScale,
        animationSpec = LinCoreMotion.TactileSpring,
        label = "press_scale",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(key) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val anyDown = event.changes.any { it.pressed }
                    if (pressed != anyDown) {
                        pressed = anyDown
                    }
                }
            }
        }
}
