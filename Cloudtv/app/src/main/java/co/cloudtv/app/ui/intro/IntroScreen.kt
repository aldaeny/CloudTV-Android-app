package co.cloudtv.app.ui.intro

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.cloudtv.app.R
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

/** Total length of the launch intro (matches the owner's intro preview: 5 seconds). */
private const val INTRO_MS = 5_000
private const val INTRO_SECONDS = 5f

/** Wordmark letters pop in one after another from 2.0 s, 0.14 s apart, 0.56 s each. */
private const val LETTER_START_S = 2.0f
private const val LETTER_STAGGER_S = 0.14f
private const val LETTER_DUR_S = 0.56f
private const val WORDMARK = "CLOUDTV"

/**
 * The launch intro, recreated natively from the owner's intro preview
 * (cloudtv-logo-intro-n1ql): on pure black, embers rise, the CLOUDTV logo flashes in with a
 * ring pulse and glow, a light sweep draws the silver CLOUDTV wordmark letter by letter with
 * an anamorphic flare, the lockup slides together, a thin progress bar fills, and the stage
 * fades to reveal the app underneath. Tapping or Back skips it. Geometry and timing follow
 * the preview's keyframes (5 s timeline, camera push, lockup shift, per-letter stagger).
 */
@Composable
fun CloudIntroScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    freezeProgress: Float? = null,
) {
    val progress = remember { Animatable(0f) }
    var done by remember { mutableStateOf(false) }

    fun finish() {
        if (!done) {
            done = true
            onFinished()
        }
    }

    LaunchedEffect(freezeProgress) {
        if (freezeProgress != null) {
            // Debug-only QA hook: hold the intro on one frame so it can be captured.
            progress.snapTo(freezeProgress.coerceIn(0f, 1f))
        } else {
            progress.animateTo(1f, tween(durationMillis = INTRO_MS, easing = LinearEasing))
            finish()
        }
    }
    BackHandler { finish() }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Ltr,
        LocalDensity provides Density(LocalDensity.current.density, fontScale = 1f),
    ) {
        val p = progress.value
        val density = LocalDensity.current
        val wordFont = remember { FontFamily(Font(R.font.michroma, weight = FontWeight.Normal)) }
        val embers = remember {
            val rnd = Random(17)
            List(16) {
                Ember(
                    x = rnd.nextFloat(),
                    dx = (rnd.nextFloat() - 0.5f) * 0.14f,
                    sizeDp = 2f + rnd.nextFloat() * 3.5f,
                    opacity = 0.25f + rnd.nextFloat() * 0.5f,
                    durationS = 2.6f + rnd.nextFloat() * 2.4f,
                    delayS = rnd.nextFloat() * 1.8f,
                )
            }
        }
        // Stage fades out over the last 8% (4.6 s → 5.0 s) to reveal the app underneath.
        val stageAlpha = keyframes(p, floatArrayOf(0f, 1f, 0.92f, 1f, 1f, 0f))

        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { finish() }
                .testTag("intro_screen"),
        ) {
            val side = min(maxWidth.value * 0.145f, maxHeight.value * 0.30f).dp
            val gap = side * 0.3f
            val gapPx = with(density) { gap.toPx() }
            val wordSize = (side * 0.66f).value.sp
            var wordWidthPx by remember { mutableIntStateOf(0) }

            Box(
                Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    // Pure black stage: the intro plays over black, like the owner's preview,
                    // and the final fade reveals the app.
                    .background(Color.Black)
                    .graphicsLayer { alpha = stageAlpha },
            ) {
                // Backdrop: embers, ambient red glow and vignette on pure black.
                Canvas(Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val seconds = p * INTRO_SECONDS
                    embers.forEach { ember ->
                        val t = ((seconds - ember.delayS) / ember.durationS)
                        if (t in 0f..1f) {
                            val fade = keyframes(
                                t,
                                floatArrayOf(0f, 0f, 0.15f, 1f, 0.78f, 1f, 1f, 0f),
                            ) * ember.opacity
                            val x = (ember.x + ember.dx * t) * w
                            val y = h * (1.06f - 1.06f * t)
                            val scale = 0.6f + 0.55f * t
                            val radius = ember.sizeDp.dp.toPx() * 0.5f * scale
                            drawCircle(
                                color = Color(0xFFFF3E1E).copy(alpha = 0.35f * fade),
                                radius = radius * 2.4f,
                                center = Offset(x, y),
                            )
                            drawCircle(
                                color = Color(0xFFFFCEBE).copy(alpha = 0.95f * fade),
                                radius = radius,
                                center = Offset(x, y),
                            )
                        }
                    }
                    val ambientAlpha = keyframes(
                        p,
                        floatArrayOf(0f, 0f, 0.14f, 0.9f, 0.32f, 0.7f, 0.5f, 0.5f, 1f, 0.45f),
                    )
                    val ambientScale = keyframes(
                        p,
                        floatArrayOf(0f, 0.35f, 0.14f, 0.95f, 0.32f, 1f, 0.5f, 1.04f, 1f, 1.04f),
                    )
                    val ambientShift = keyframes(
                        p,
                        floatArrayOf(0f, 0f, 0.5f, 0f, 1f, -0.07f),
                    ) * w
                    if (ambientAlpha > 0.001f) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                0f to Color(0xFFFF4022).copy(alpha = 0.30f * ambientAlpha),
                                0.5f to Color(0xFFFF1800).copy(alpha = 0.13f * ambientAlpha),
                                1f to Color(0xFFFF1800).copy(alpha = 0f),
                                center = Offset(w / 2f + ambientShift, h / 2f),
                                radius = 0.65f * min(w, h) * ambientScale,
                            ),
                            radius = 0.65f * min(w, h) * ambientScale,
                            center = Offset(w / 2f + ambientShift, h / 2f),
                        )
                    }
                    drawRect(
                        brush = Brush.radialGradient(
                            0f to Color.Transparent,
                            0.42f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.62f),
                            center = Offset(w / 2f, h / 2f),
                            radius = sqrt((w / 2f) * (w / 2f) + (h / 2f) * (h / 2f)),
                        ),
                    )
                }

                // Camera: slow cinematic push over the whole lockup.
                val cameraScale = keyframes(
                    p,
                    floatArrayOf(0f, 1.07f, 0.40f, 1f, 1f, 1.035f),
                )
                val lockMove = keyframes(
                    p,
                    floatArrayOf(0f, 0f, 0.40f, 0f, 0.57f, 1f, 1f, 1f),
                )
                val lockShiftPx = (wordWidthPx + gapPx) / 2f

                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = cameraScale
                            scaleY = cameraScale
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.graphicsLayer {
                            translationX = lockShiftPx * (1f - lockMove)
                        },
                    ) {
                        // ---- Logo: blurs in with a spin, settles with a bounce and glow.
                        val logoAlpha = keyframes(
                            p,
                            floatArrayOf(0f, 0f, 0.08f, 0f, 0.26f, 1f, 1f, 1f),
                        )
                        val logoScale = keyframes(
                            p,
                            floatArrayOf(
                                0f, 0.5f, 0.08f, 0.5f, 0.26f, 1.09f, 0.30f, 0.97f,
                                0.34f, 1f, 1f, 1f,
                            ),
                        )
                        val logoRotation = keyframes(
                            p,
                            floatArrayOf(0f, -12f, 0.08f, -12f, 0.26f, 0f, 1f, 0f),
                        )
                        val logoBlur = keyframes(
                            p,
                            floatArrayOf(0f, 1f, 0.08f, 1f, 0.26f, 0f, 1f, 0f),
                        ) * 12f
                        val bloomAlpha = keyframes(
                            p,
                            floatArrayOf(
                                0f, 0f, 0.08f, 0f, 0.26f, 0.85f, 0.32f, 0.5f, 0.39f, 0.45f,
                                0.42f, 1f, 0.50f, 0.45f, 0.66f, 0.45f, 0.70f, 0.8f,
                                0.80f, 0.45f, 1f, 0.5f,
                            ),
                        )
                        val ringAlpha = keyframes(
                            p,
                            floatArrayOf(
                                0f, 0f, 0.17f, 0f, 0.20f, 0.9f, 0.35f, 0f, 1f, 0f,
                            ),
                        )
                        val ringScale = keyframes(
                            p,
                            floatArrayOf(
                                0f, 0.25f, 0.17f, 0.25f, 0.20f, 0.25f, 0.35f, 1.85f, 1f, 1.85f,
                            ),
                        )
                        Box(Modifier.size(side), contentAlignment = Alignment.Center) {
                            Canvas(
                                Modifier
                                    .size(side * 1.36f)
                                    .graphicsLayer {
                                        alpha = ringAlpha
                                        scaleX = ringScale
                                        scaleY = ringScale
                                    },
                            ) {
                                val stroke = side.toPx() * 0.02f
                                drawCircle(
                                    color = Color(0xFFFF3C1E).copy(alpha = 0.35f),
                                    radius = size.minDimension / 2f * 0.94f,
                                    style = Stroke(stroke * 3f),
                                )
                                drawCircle(
                                    color = Color(0xFFFF6E58).copy(alpha = 0.9f),
                                    radius = size.minDimension / 2f * 0.94f,
                                    style = Stroke(stroke),
                                )
                            }
                            Image(
                                painter = painterResource(R.drawable.ic_launcher_square),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(side)
                                    .graphicsLayer {
                                        alpha = logoAlpha
                                        scaleX = logoScale
                                        scaleY = logoScale
                                        rotationZ = logoRotation
                                    }
                                    .blur(logoBlur.dp)
                                    .clip(RoundedCornerShape(percent = 26)),
                            )
                            // Bloom: a blurred, larger copy of the artwork glows on top.
                            Image(
                                painter = painterResource(R.drawable.ic_launcher_square),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(side * 1.12f)
                                    .graphicsLayer {
                                        alpha = bloomAlpha * 0.85f
                                        scaleX = logoScale
                                        scaleY = logoScale
                                    }
                                    .blur(side * 0.09f)
                                    .clip(RoundedCornerShape(percent = 26)),
                            )
                        }
                        Spacer(Modifier.width(gap))

                        // ---- Wordmark: letters pop in one by one; sweep, shine and flare.
                        val letterStyle = TextStyle(
                            fontFamily = wordFont,
                            fontWeight = FontWeight.Normal,
                            fontSize = wordSize,
                            letterSpacing = 0.sp,
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.8f),
                                offset = Offset(0f, with(density) { (side * 0.04f).toPx() }),
                                blurRadius = with(density) { (side * 0.06f).toPx() },
                            ),
                        ).copy(
                            brush = Brush.verticalGradient(
                                0f to Color(0xFFFFFFFF),
                                0.22f to Color(0xFFF5F7F9),
                                0.46f to Color(0xFFC2C8D0),
                                0.54f to Color(0xFFF0F2F5),
                                0.78f to Color(0xFF99A0AA),
                                1f to Color(0xFFD8DCE1),
                            ),
                        )
                        val shineAlpha = keyframes(
                            p,
                            floatArrayOf(0f, 0f, 0.69f, 0f, 0.71f, 1f, 0.85f, 0f, 1f, 0f),
                        )
                        val shinePos = keyframes(
                            p,
                            floatArrayOf(0f, 1.3f, 0.69f, 1.3f, 0.85f, -0.3f, 1f, -0.3f),
                        )
                        val sweepFrac = keyframes(
                            p,
                            floatArrayOf(0f, -0.03f, 41f / 100f, -0.03f, 0.68f, 1f, 1f, 1f),
                        )
                        val sweepAlpha = keyframes(
                            p,
                            floatArrayOf(
                                0f, 0f, 0.405f, 0f, 0.41f, 1f, 0.64f, 0.9f, 0.68f, 0f, 1f, 0f,
                            ),
                        )
                        val flareAlpha = keyframes(
                            p,
                            floatArrayOf(0f, 0f, 0.38f, 0f, 0.40f, 1f, 0.45f, 0.85f, 0.54f, 0f, 1f, 0f),
                        )
                        val flareScale = keyframes(
                            p,
                            floatArrayOf(
                                0f, 0.08f, 0.38f, 0.08f, 0.40f, 1.15f, 0.45f, 1.7f, 0.54f, 2.4f, 1f, 2.4f,
                            ),
                        )
                        Box(Modifier.onSizeChanged { wordWidthPx = it.width }) {
                            Row {
                                WORDMARK.forEachIndexed { index, letter ->
                                    val start = (LETTER_START_S + index * LETTER_STAGGER_S) / INTRO_SECONDS
                                    val duration = LETTER_DUR_S / INTRO_SECONDS
                                    val t = ((p - start) / duration).coerceIn(0f, 1f)
                                    val letterAlpha = keyframes(t, floatArrayOf(0f, 0f, 0.62f, 1f, 1f, 1f))
                                    val letterLift = keyframes(t, floatArrayOf(0f, 0.14f, 0.62f, -0.02f, 1f, 0f))
                                    val letterScale = keyframes(t, floatArrayOf(0f, 0.86f, 0.62f, 1.04f, 1f, 1f))
                                    Text(
                                        text = letter.toString(),
                                        style = letterStyle,
                                        maxLines = 1,
                                        modifier = Modifier.graphicsLayer {
                                            alpha = letterAlpha
                                            translationY = letterLift * size.height
                                            scaleX = letterScale
                                            scaleY = letterScale
                                        },
                                    )
                                }
                            }
                            // Overlay layer: matchParentSize keeps the wordmark Box sized by the
                            // letters alone — the sweep line can never stretch it (which used to
                            // push the wordmark to the top of the screen while it swept).
                            Box(Modifier.matchParentSize()) {
                            // Light shine sweeping across the finished wordmark.
                            if (shineAlpha > 0.001f) {
                                Text(
                                    text = WORDMARK,
                                    style = letterStyle.copy(
                                        brush = Brush.horizontalGradient(
                                            *shineStops(shinePos),
                                        ),
                                    ),
                                    maxLines = 1,
                                    modifier = Modifier.graphicsLayer { alpha = shineAlpha },
                                )
                            }
                            // Vertical light line that writes / merges the wordmark.
                            if (sweepAlpha > 0.001f) {
                                Box(
                                    Modifier
                                        .align(Alignment.CenterStart)
                                        .fillMaxHeight()
                                        .width(side * 0.055f)
                                        .graphicsLayer {
                                            translationX = sweepFrac * wordWidthPx
                                            alpha = sweepAlpha
                                        }
                                        .background(
                                            Brush.verticalGradient(
                                                0f to Color.Transparent,
                                                0.28f to Color(0xFFFFCEBE).copy(alpha = 0.95f),
                                                0.5f to Color.White,
                                                0.72f to Color(0xFFFF9678).copy(alpha = 0.95f),
                                                1f to Color.Transparent,
                                            ),
                                            RoundedCornerShape(percent = 50),
                                        ),
                                )
                            }
                            // Anamorphic flare at the merge point.
                            if (flareAlpha > 0.001f) {
                                Canvas(
                                    Modifier
                                        .align(Alignment.CenterStart)
                                        .width(side * 2.8f)
                                        .height(side * 0.085f)
                                        .graphicsLayer {
                                            translationX = -size.width / 2f
                                            scaleX = flareScale
                                            alpha = flareAlpha
                                        },
                                ) {
                                    drawOval(
                                        brush = Brush.radialGradient(
                                            0f to Color.White,
                                            0.14f to Color(0xFFFFB8A6).copy(alpha = 0.95f),
                                            0.38f to Color(0xFFFF4628).copy(alpha = 0.6f),
                                            0.72f to Color(0xFFFF1E00).copy(alpha = 0f),
                                            1f to Color.Transparent,
                                            center = center,
                                            radius = size.width / 2f,
                                        ),
                                    )
                                }
                            }
                            }
                        }
                    }
                }

                // Thin progress bar along the bottom, fading out with the stage.
                val barAlpha = keyframes(p, floatArrayOf(0f, 0.9f, 0.93f, 0.9f, 1f, 0f))
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(3.dp)
                        .graphicsLayer { alpha = barAlpha }
                        .background(Color.White.copy(alpha = 0.07f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = p
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            }
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFFFF7A5A), Color(0xFFFF1A08)),
                                ),
                            ),
                    )
                }
            }
        }
    }
}

private data class Ember(
    val x: Float,
    val dx: Float,
    val sizeDp: Float,
    val opacity: Float,
    val durationS: Float,
    val delayS: Float,
)

/** Piecewise-linear keyframes: `t0, v0, t1, v1, …`; clamps outside the range. */
private fun keyframes(p: Float, frames: FloatArray): Float {
    if (p <= frames[0]) return frames[1]
    var i = 2
    while (i < frames.size) {
        val t1 = frames[i]
        if (p <= t1) {
            val t0 = frames[i - 2]
            val v0 = frames[i - 1]
            val v1 = frames[i + 1]
            val f = if (t1 > t0) ((p - t0) / (t1 - t0)).coerceIn(0f, 1f) else 1f
            return v0 + (v1 - v0) * f
        }
        i += 2
    }
    return frames[frames.size - 1]
}

/** A moving white band for the wordmark shine, with strictly increasing stops. */
private fun shineStops(position: Float): Array<Pair<Float, Color>> {
    val from = (position - 0.09f).coerceIn(0f, 1f)
    val peak = position.coerceIn(from, 1f)
    val to = (position + 0.09f).coerceIn(peak, 1f)
    return listOf(
        0f to Color.Transparent,
        from to Color.Transparent,
        peak to Color.White,
        to to Color.Transparent,
        1f to Color.Transparent,
    ).distinctBy { it.first }.sortedBy { it.first }.toTypedArray()
}
