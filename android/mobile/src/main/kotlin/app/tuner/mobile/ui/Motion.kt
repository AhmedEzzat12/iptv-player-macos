package app.tuner.mobile.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

/** Smooth decelerating curve inspired by Apple TV / iOS navigation transitions. */
internal val CinemaEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/** Balanced easing for secondary exits and sheet dismissals. */
internal val CinemaEaseInOut = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

/** Responsive spring tuned for 120 Hz mobile displays without sloppy overshoot. */
internal fun <T> cinemaSpring(dampingRatio: Float = 0.82f, stiffness: Float = 520f) =
    spring<T>(dampingRatio = dampingRatio, stiffness = stiffness)

/** Subtle tactile press scale for cards, pills, and floating controls. */
internal fun Modifier.cinemaPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.965f,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 620f),
        label = "pressScale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
