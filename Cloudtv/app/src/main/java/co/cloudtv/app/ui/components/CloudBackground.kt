package co.cloudtv.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudMotion
import kotlinx.coroutines.delay

/**
 * The CLOUDTV backdrop, made richer after the motion reference: the burgundy top wash,
 * two crimson/rose glow orbs that slowly breathe apart and together, and a soft dot
 * matrix fading down the screen (the dot-field motif). Everything adapts to the light and
 * dark palettes; the breathing glow is a finite animation followed by a pause, so the
 * screen settles instead of burning frames forever.
 */
@Composable
fun CloudBackground(
    modifier: Modifier = Modifier,
    withBurgundyTop: Boolean = true,
    animated: Boolean = true,
) {
    val breath = remember { Animatable(0f) }
    if (animated && withBurgundyTop) {
        LaunchedEffect(Unit) {
            while (true) {
                breath.animateTo(1f, tween(durationMillis = CloudMotion.AMBIENT_BREATH_MS, easing = LinearEasing))
                delay(CloudMotion.AMBIENT_REST_MS)
                breath.animateTo(0f, tween(durationMillis = CloudMotion.AMBIENT_BREATH_MS, easing = LinearEasing))
                delay(CloudMotion.AMBIENT_REST_MS)
            }
        }
    }
    val glowA = CloudColors.GlowA
    val glowB = CloudColors.GlowB
    val dotBase = CloudColors.DotField
    val topTint = CloudColors.BurgundyTop
    val midTint = CloudColors.BurgundyMid
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CloudColors.ScreenBackground),
    ) {
        if (withBurgundyTop) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.48f)
                    .background(
                        Brush.verticalGradient(
                            0f to topTint,
                            0.55f to midTint,
                            1f to Color.Transparent,
                        ),
                    ),
            )
            Canvas(Modifier.fillMaxSize()) {
                val t = breath.value
                val w = size.width
                val h = size.height

                // Glow A — top start, drifts outward while breathing in.
                val centerA = Offset(w * (0.26f - 0.10f * t), h * (0.05f + 0.03f * t))
                val radiusA = w * 0.66f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowA.copy(alpha = 0.30f + 0.16f * t), Color.Transparent),
                        center = centerA,
                        radius = radiusA,
                    ),
                    radius = radiusA,
                    center = centerA,
                )

                // Glow B — top end, the softer rose counterweight.
                val centerB = Offset(w * (0.84f + 0.08f * t), h * (0.16f - 0.03f * t))
                val radiusB = w * 0.52f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowB.copy(alpha = 0.22f + 0.12f * (1f - t)), Color.Transparent),
                        center = centerB,
                        radius = radiusB,
                    ),
                    radius = radiusB,
                    center = centerB,
                )

                // Dot matrix fading down the screen, like a quiet field of pixels.
                val step = 26.dp.toPx()
                val dot = 1.7.dp.toPx()
                val rows = ((h * 0.62f) / step).toInt()
                val cols = (w / step).toInt().coerceAtLeast(1)
                if (rows > 0) {
                    for (row in 0 until rows) {
                        val fade = (1f - row / rows.toFloat()).coerceIn(0f, 1f)
                        if (fade <= 0.02f) continue
                        val y = (row + 0.5f) * step
                        val offsetX = if (row % 2 == 0) 0f else step / 2f
                        val points = ArrayList<Offset>(cols)
                        for (col in 0 until cols) {
                            val x = (col + 0.5f) * step + offsetX
                            if (x < w) points.add(Offset(x, y))
                        }
                        if (points.isNotEmpty()) {
                            drawPoints(
                                points = points,
                                pointMode = PointMode.Points,
                                color = dotBase.copy(alpha = dotBase.alpha * fade * 0.9f),
                                strokeWidth = dot,
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                }
            }
        }
    }
}
