package co.cloudtv.app.ui.focus

import androidx.compose.foundation.border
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
 * a subtle scale plus a light border drawn on the element edge so it never covers the
 * card content.
 */
fun Modifier.cloudFocus(
    shape: Shape,
    scale: Float = CloudMotion.FOCUS_SCALE,
    testTag: String? = null,
): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    this
        .onFocusEvent { focused = it.isFocused }
        .graphicsLayer {
            val target = if (focused) scale else 1f
            scaleX = target
            scaleY = target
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
