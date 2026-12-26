package co.cloudtv.app.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.TransformOrigin

/**
 * Motion is deliberately minimal, as in the reference experience: fades, subtle press
 * scale and short transitions. Nothing decorative, and system reduced-motion preferences
 * are respected by keeping durations short and avoiding loops.
 */
object CloudMotion {
    const val PRESS_SCALE = 0.97f
    const val FOCUS_SCALE = 1.04f
    val focusTransformOrigin = TransformOrigin.Center

    val fadeIn = tween<Float>(durationMillis = 200, easing = LinearEasing)
    val fadeOut = tween<Float>(durationMillis = 160, easing = LinearEasing)

    val pressSpring = tween<Float>(durationMillis = 120, easing = LinearEasing)

    // Player controls auto-hide delay (paused while a menu is open).
    const val CONTROLS_AUTO_HIDE_MS = 4_000L
}
