package co.cloudtv.app.ui.focus

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudMotion

/**
 * Focus treatment shared by every focusable element, tuned for Android TV D-pad use:
 * a subtle, spring-animated scale plus a light border drawn on the element edge so it
 * never covers the card content.
 */
fun Modifier.cloudFocus(
    shape: Shape,
    scale: Float = CloudMotion.FOCUS_SCALE,
    testTag: String? = null,
): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val applied by animateFloatAsState(
        targetValue = if (focused) scale else 1f,
        animationSpec = CloudMotion.pressSpring,
        label = "focusScale",
    )
    this
        .onFocusEvent { focused = it.isFocused }
        .graphicsLayer {
            scaleX = applied
            scaleY = applied
        }
        .then(
            if (focused) {
                Modifier.border(2.dp, CloudColors.BorderFocus, shape)
            } else {
                Modifier
            },
        )
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
}

/**
 * Clickable with a spring press feedback: the element squashes slightly while the finger
 * is down and springs back on release (the tactile pattern used across the motion
 * reference). No ripple is drawn — the scale is the feedback.
 */
fun Modifier.cloudPressClickable(
    onClick: () -> Unit,
    enabled: Boolean = true,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) CloudMotion.PRESS_SCALE else 1f,
        animationSpec = CloudMotion.pressSpring,
        label = "pressScale",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onClick = onClick,
        )
}
