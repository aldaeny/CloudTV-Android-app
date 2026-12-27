package co.cloudtv.app.ui.theme

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.TransformOrigin

/**
 * Motion tokens shared by every animated surface. The vocabulary follows the motion
 * reference (calm entrances, spring-driven press/focus, slow cinematic pushes on the
 * hero): springs settle quickly and never bounce loudly, and ambient motion is made of
 * finite animations separated by pauses so the UI settles and the system's battery and
 * accessibility settings stay respected.
 */
object CloudMotion {
    const val PRESS_SCALE = 0.96f
    const val FOCUS_SCALE = 1.04f
    val focusTransformOrigin = TransformOrigin.Center

    val fadeIn = tween<Float>(durationMillis = 220, easing = FastOutSlowInEasing)
    val fadeOut = tween<Float>(durationMillis = 180, easing = FastOutLinearInEasing)

    /** Tap feedback: a quick, slightly under-damped squash. */
    val pressSpring = spring<Float>(dampingRatio = 0.55f, stiffness = 700f)

    /** Entrances: soft lift with a calm settle. */
    val revealSpring = spring<Float>(dampingRatio = 0.82f, stiffness = 220f)

    /** Selection and indicator changes (tab bar, hero dots). */
    val settleSpring = spring<Float>(dampingRatio = 0.68f, stiffness = 360f)

    /** Staggered entrances on the Home's cards. */
    const val REVEAL_STAGGER_MS = 70L
    const val REVEAL_MAX_DELAY_MS = 360L
    const val REVEAL_FADE_MS = 360

    /** The hero artwork's slow cinematic push, restarted for each page. */
    const val HERO_PUSH_MS = 9_000
    const val HERO_PUSH_SCALE = 1.08f

    /** Ambient glow breathing: finite animation, then a pause, so the UI settles. */
    const val AMBIENT_BREATH_MS = 1_400
    const val AMBIENT_REST_MS = 6_000L

    /** Channel count count-up. */
    const val COUNT_UP_MS = 900

    /** Player controls auto-hide delay (paused while a menu is open). */
    const val CONTROLS_AUTO_HIDE_MS = 4_000L
}
