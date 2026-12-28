package co.cloudtv.app.ui.intro

import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Rect as AndroidRect
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.content.res.ResourcesCompat
import co.cloudtv.app.R
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Total length of the launch intro (matches the owner's intro preview: 5.24 seconds). */
private const val INTRO_MS = 5_240
private const val INTRO_S = 5.24f

// Reference design space of the preview: 360 x 640, scaled to the screen height and centred.
private const val REF_W = 360f
private const val REF_H = 640f
private const val REF_CX = 180f
private const val REF_CY = 320f

private val RED = Color(0xFFE33B42)
private val INK = Color(0xFF151A24)
private val PAPER = Color(0xFFFFFFFF)
private val BRAND_ORANGE = Color(0xFFFF7A35)

private const val WORD = "CLOUDTV"
private const val WORDMARK_TONE_FROM = 5 // "CLOUD" white, "TV" orange
private const val LETTERS_START = 3.22f
private const val LETTER_STAG = 0.075f
private const val BASELINE = 331f
private const val TEXT_LEFT = 127f
private const val CAP_TARGET = 40f
private const val TEXT_TRACK_EM = 0.04f
private const val TEXT_MAX_W = 195f
private const val CROSS_IN = 1.78f
private const val CROSS_OUT = 1.90f

/**
 * The launch intro, recreated natively from the owner's intro preview
 * (cloudtv-intro-pbji): a red wedge wipes down over white while two dark dots appear, the
 * dots / curve / block assemble the icon in the centre, the tile settles, drifts right,
 * then slides left while the CLOUDTV wordmark ("CLOUD" white, "TV" orange, Poppins Bold —
 * SIL OFL) flies in letter by letter, with soft drop shadows over the stadium backdrop the
 * wedge reveals (assets/intro/bg_stadium.jpg), and the lockup holds. The first frame draws
 * immediately on launch; tapping or Back skips it. Keyframes, easing and timing are taken
 * from the preview's measured 5.24 s timeline.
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

    val context = LocalContext.current
    val icon = remember {
        BitmapFactory.decodeResource(context.resources, R.drawable.ic_launcher_square)
            .asImageBitmap()
    }
    val backdrop = remember {
        runCatching {
            context.assets.open("intro/bg_stadium.jpg").use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()
    }
    val textPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = ResourcesCompat.getFont(context, R.font.poppins_bold)
                ?: android.graphics.Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
    }
    val word = remember { buildWordLayout(textPaint) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { finish() }
            .testTag("intro_screen"),
    ) {
        drawIntroFrame(progress.value * INTRO_S, icon, backdrop, textPaint, word)
    }
}

private fun DrawScope.drawIntroFrame(
    t: Float,
    icon: ImageBitmap,
    backdrop: ImageBitmap?,
    paint: Paint,
    word: WordLayout,
) {
    val w = size.width
    val h = size.height
    // Ground: white, wiped over by the red wedge that reveals the stadium backdrop (or red
    // when the backdrop is unavailable), exactly like the preview.
    drawRect(PAPER, topLeft = Offset.Zero, size = Size(w, h))
    if (backdrop != null) {
        if (t >= 0.66f) {
            drawBackdropCover(backdrop, w, h)
        } else if (t >= WEDGE_KEYS.first()[0]) {
            clipPath(wedgePath(w, h, track(WEDGE_KEYS, t))) {
                drawBackdropCover(backdrop, w, h)
            }
        }
    } else if (t >= 0.66f) {
        drawRect(RED, topLeft = Offset.Zero, size = Size(w, h))
    } else if (t >= WEDGE_KEYS.first()[0]) {
        drawPath(wedgePath(w, h, track(WEDGE_KEYS, t)), RED)
    }

    // Everything else lives in the 360x640 reference space, scaled to fit the screen and
    // centred, so the whole lockup stays visible on tall phones, tablets and TV (landscape).
    val s = min(w / REF_W, h / REF_H)
    withTransform({
        translate(w / 2f, h / 2f)
        scale(s, s, pivot = Offset.Zero)
        translate(-REF_CX, -REF_CY)
    }) {
        drawDot(INK, DOT_A_KEYS, t)
        drawDot(INK, DOT_B_KEYS, t)
        drawCurve(t)
        drawBlock(t)
        drawCircleShape(t)
        drawIconGroup(t, icon)
        drawLetters(t, paint, word)
    }
}

/** Wedge polygon in screen coordinates (the preview's reference vertices over the frame). */
private fun wedgePath(w: Float, h: Float, poly: FloatArray): Path {
    val path = Path()
    path.moveTo(poly[0] / REF_W * w, poly[1] / REF_H * h)
    for (i in 1 until 6) {
        path.lineTo(poly[i * 2] / REF_W * w, poly[i * 2 + 1] / REF_H * h)
    }
    path.close()
    return path
}

/** Draws the backdrop covering the whole frame, centre-cropped (CSS cover). */
private fun DrawScope.drawBackdropCover(image: ImageBitmap, w: Float, h: Float) {
    val bw = image.width.toFloat()
    val bh = image.height.toFloat()
    val scale = max(w / bw, h / bh)
    val dw = bw * scale
    val dh = bh * scale
    withTransform({
        translate((w - dw) / 2f, (h - dh) / 2f)
        scale(dw / bw, dh / bh, pivot = Offset.Zero)
    }) {
        drawImage(image, topLeft = Offset.Zero)
    }
}

private fun DrawScope.drawDot(color: Color, keys: List<FloatArray>, t: Float) {
    if (t < keys.first()[0]) return
    val v = track(keys, t)
    if (v[4] <= 0.01f) return
    val rx = max(0.1f, v[2])
    val ry = max(0.1f, v[3])
    drawOval(
        color = color.copy(alpha = v[4].coerceIn(0f, 1f)),
        topLeft = Offset(v[0] - rx, v[1] - ry),
        size = Size(rx * 2f, ry * 2f),
    )
}

private fun DrawScope.drawCurve(t: Float) {
    if (t < CURVE_KEYS.first()[0]) return
    val v = track(CURVE_KEYS, t)
    val width = v[16]
    val draw = v[17]
    if (width <= 0.2f || draw <= 0.01f) return
    val segments = arrayOf(
        floatArrayOf(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7]),
        floatArrayOf(v[6], v[7], v[8], v[9], v[10], v[11], v[12], v[13]),
    )
    val pts = ArrayList<Offset>(30)
    val steps = 14
    for (seg in segments) {
        val p0 = Offset(seg[0], seg[1])
        val c1 = Offset(seg[2], seg[3])
        val c2 = Offset(seg[4], seg[5])
        val p1 = Offset(seg[6], seg[7])
        for (i in 0..steps) {
            pts.add(cubicPoint(p0, c1, c2, p1, i / steps.toFloat()))
        }
    }
    val count = max(2, (draw * pts.size).roundToInt()).coerceAtMost(pts.size)
    val path = Path()
    path.moveTo(pts[0].x, pts[0].y)
    for (i in 1 until count) path.lineTo(pts[i].x, pts[i].y)
    drawPath(
        path = path,
        color = INK,
        style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun cubicPoint(p0: Offset, c1: Offset, c2: Offset, p1: Offset, u: Float): Offset {
    val iu = 1f - u
    val a = iu * iu * iu
    val b = 3f * iu * iu * u
    val c = 3f * iu * u * u
    val d = u * u * u
    return Offset(
        a * p0.x + b * c1.x + c * c2.x + d * p1.x,
        a * p0.y + b * c1.y + c * c2.y + d * p1.y,
    )
}

private fun DrawScope.drawBlock(t: Float) {
    if (t < BLOCK_KEYS.first()[0] || t >= 1.65f) return
    val v = track(BLOCK_KEYS, t)
    val pop = v[5]
    if (pop <= 0.01f) return
    val scale = lerp(0.35f, 1f, pop)
    withTransform({ scale(scale, scale, pivot = Offset(v[0], v[1])) }) {
        drawRoundRect(
            color = INK,
            topLeft = Offset(v[0] - v[2] / 2f, v[1] - v[3] / 2f),
            size = Size(v[2], v[3]),
            cornerRadius = CornerRadius(min(v[4], min(v[2] / 2f, v[3] / 2f))),
        )
    }
}

private fun DrawScope.drawCircleShape(t: Float) {
    if (t < CIRCLE_KEYS.first()[0] || t >= 1.65f) return
    val v = track(CIRCLE_KEYS, t)
    val rx = max(0.2f, v[2] * v[4])
    val ry = max(0.2f, v[3] * v[4])
    drawOval(
        color = PAPER,
        topLeft = Offset(v[0] - rx, v[1] - ry),
        size = Size(rx * 2f, ry * 2f),
    )
}

private fun DrawScope.drawIconGroup(t: Float, icon: ImageBitmap) {
    if (t < 1.65f) return
    val gx = track(GROUP_X_KEYS, t)[0]
    val gy = track(GROUP_Y_KEYS, t)[0]
    val fade = smoothstep(CROSS_IN, CROSS_OUT, t)

    if (fade < 1f) {
        val a = 1f - fade
        drawRoundRect(
            color = INK.copy(alpha = a),
            topLeft = Offset(gx - 30f, gy + 30f - 30f),
            size = Size(60f, 60f),
            cornerRadius = CornerRadius(14f),
        )
        drawCircle(
            color = PAPER.copy(alpha = a),
            radius = 16f,
            center = Offset(gx, gy + 19f),
        )
    }
    if (fade > 0f) {
        // Official CLOUDTV icon (same resource as the launcher), kept at the preview size.
        val h = 62f
        val w = h * (icon.width.toFloat() / icon.height.toFloat())
        val left = gx - w / 2f
        val top = gy + 30f - h / 2f
        val radius = 0.26f * min(w, h)
        // Soft drop shadow under the icon (preview: black 50%, blur 16, offsetY 5 at 1080p).
        drawSoftShadow(left, top + 1.7f, w, h, radius, blur = 5.5f, alpha = 0.5f * fade)
        val clip = Path().apply {
            addRoundRect(
                RoundRect(
                    left = left,
                    top = top,
                    right = left + w,
                    bottom = top + h,
                    cornerRadius = CornerRadius(radius),
                ),
            )
        }
        clipPath(clip) {
            withTransform({
                translate(left, top)
                scale(w / icon.width, h / icon.height, pivot = Offset.Zero)
            }) {
                drawImage(icon, topLeft = Offset.Zero, alpha = fade.coerceIn(0f, 1f))
            }
        }
    }
}

private fun DrawScope.drawLetters(t: Float, paint: Paint, word: WordLayout) {
    if (t < LETTERS_START || word.letters.isEmpty()) return
    val canvas = drawContext.canvas.nativeCanvas
    val cyBase = BASELINE - word.cap / 2f
    paint.textSize = word.size
    for (i in word.letters.indices) {
        val letter = word.letters[i]
        val start = LETTERS_START + i * LETTER_STAG
        val dur = 0.45f - i * 0.035f
        val raw = (t - start) / dur
        if (raw <= 0f) continue
        val a = smoothstep(0f, 0.22f, raw)
        if (a <= 0.002f) continue
        val p = easeOutCubic(clamp01(raw))
        val s0 = 0.28f + i * 0.085f
        val dx0 = 60f - i * 8f
        val dy0 = 32f - i * 4f
        val s = lerp(s0, 1f, p)
        val dx = lerp(dx0, 0f, p)
        val dy = lerp(dy0, 0f, p)
        val text = letter.ch.toString()
        // Soft shadow under the letter (preview: black 55%, blur 9, offsetY 3 at 1080p),
        // approximated with a few offset copies; the solid letter is drawn on top.
        paint.color = android.graphics.Color.BLACK
        paint.alpha = (a * 0.55f * 0.24f * 255f).roundToInt().coerceIn(0, 255)
        for (k in 0 until 5) {
            val shadowDy = 0.4f + k * 0.3f
            canvas.save()
            canvas.translate(letter.cx + dx, cyBase + dy + shadowDy)
            canvas.scale(s, s)
            canvas.drawText(text, 0f, word.cap / 2f, paint)
            canvas.restore()
        }
        paint.color = (if (i < WORDMARK_TONE_FROM) PAPER else BRAND_ORANGE).toArgb()
        paint.alpha = (a * 255f).roundToInt().coerceIn(0, 255)
        canvas.save()
        canvas.translate(letter.cx + dx, cyBase + dy)
        canvas.scale(s, s)
        canvas.drawText(text, 0f, word.cap / 2f, paint)
        canvas.restore()
    }
}

/** Soft drop shadow for a rounded rect, built from stacked translucent rounded rects. */
private fun DrawScope.drawSoftShadow(
    left: Float,
    top: Float,
    w: Float,
    h: Float,
    radius: Float,
    blur: Float,
    alpha: Float,
) {
    if (alpha <= 0.002f) return
    val layers = 6
    val perLayer = (alpha * 0.24f).coerceIn(0f, 1f)
    for (i in layers - 1 downTo 0) {
        val grow = blur * i / (layers - 1f)
        drawRoundRect(
            color = Color.Black.copy(alpha = perLayer),
            topLeft = Offset(left - grow, top - grow),
            size = Size(w + grow * 2f, h + grow * 2f),
            cornerRadius = CornerRadius(radius + grow),
        )
    }
}

private data class WordLetter(val ch: Char, val cx: Float)

private data class WordLayout(val size: Float, val cap: Float, val letters: List<WordLetter>)

/** Lays the wordmark out exactly like the preview: 40 unit cap height, max 195 wide. */
private fun buildWordLayout(paint: Paint): WordLayout {
    paint.textSize = 100f
    val bounds = AndroidRect()
    paint.getTextBounds("H", 0, 1, bounds)
    val capRatio = (if (bounds.height() > 0) bounds.height().toFloat() else 72f) / 100f
    var size = CAP_TARGET / capRatio
    var cap = CAP_TARGET
    var letters: List<WordLetter> = emptyList()
    for (pass in 0..1) {
        paint.textSize = size
        val advs = FloatArray(WORD.length)
        var total = 0f
        for (i in WORD.indices) {
            val a = paint.measureText(WORD[i].toString())
            advs[i] = a
            total += a
        }
        total += TEXT_TRACK_EM * size * (WORD.length - 1)
        if (total <= TEXT_MAX_W || pass == 1) {
            val track = TEXT_TRACK_EM * size
            var x = TEXT_LEFT
            val list = ArrayList<WordLetter>(WORD.length)
            for (i in WORD.indices) {
                list.add(WordLetter(WORD[i], x + advs[i] / 2f))
                x += advs[i] + track
            }
            letters = list
            break
        }
        val k = TEXT_MAX_W / total
        size *= k
        cap *= k
    }
    return WordLayout(size, cap, letters)
}

private fun clamp01(x: Float): Float = x.coerceIn(0f, 1f)

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun smoothstep(a: Float, b: Float, x: Float): Float {
    val t = clamp01((x - a) / (b - a))
    return t * t * (3f - 2f * t)
}

private fun easeOutCubic(t: Float): Float {
    val u = 1f - clamp01(t)
    return 1f - u * u * u
}

/** Piecewise-linear keyframe track: every row is `[time, value, …]`; returns the values. */
private fun track(keys: List<FloatArray>, t: Float): FloatArray {
    if (t <= keys[0][0]) return keys[0].copyOfRange(1, keys[0].size)
    for (i in 1 until keys.size) {
        val k1 = keys[i]
        if (t <= k1[0]) {
            val k0 = keys[i - 1]
            val u = ((t - k0[0]) / (k1[0] - k0[0])).coerceIn(0f, 1f)
            return FloatArray(k0.size - 1) { j -> k0[j + 1] + (k1[j + 1] - k0[j + 1]) * u }
        }
    }
    val last = keys.last()
    return last.copyOfRange(1, last.size)
}

// ---- Measured timeline of the preview (reference coordinates, seconds) ----

// Red wedge over white: six vertices.
private val WEDGE_KEYS = listOf(
    floatArrayOf(0.09f, 180f, 0f, 181f, 0f, 181f, 4f, 180f, 4f, 180f, 4f, 180f, 0f),
    floatArrayOf(0.10f, 180f, 0f, 184f, 0f, 184f, 270f, 180f, 270f, 180f, 270f, 180f, 0f),
    floatArrayOf(0.15f, 180f, 0f, 190f, 0f, 185f, 310f, 180f, 310f, 180f, 310f, 180f, 0f),
    floatArrayOf(0.20f, 180f, 0f, 216f, 0f, 181f, 310f, 180f, 310f, 180f, 310f, 180f, 0f),
    floatArrayOf(0.25f, 180f, 0f, 236f, 0f, 183f, 312f, 180f, 312f, 180f, 312f, 180f, 0f),
    floatArrayOf(0.30f, 180f, 0f, 305f, 0f, 186f, 318f, 180f, 318f, 180f, 318f, 180f, 0f),
    floatArrayOf(0.35f, 180f, 0f, 359f, 0f, 190f, 315f, 180f, 315f, 180f, 315f, 180f, 0f),
    floatArrayOf(0.40f, 180f, 0f, 359f, 0f, 359f, 220f, 180f, 322f, 180f, 322f, 180f, 0f),
    floatArrayOf(0.45f, 180f, 0f, 359f, 0f, 359f, 332f, 180f, 328f, 180f, 328f, 180f, 0f),
    floatArrayOf(0.50f, 180f, 0f, 359f, 0f, 359f, 640f, 0f, 640f, 0f, 338f, 180f, 338f),
    floatArrayOf(0.55f, 180f, 0f, 359f, 0f, 359f, 640f, 0f, 640f, 0f, 252f, 180f, 252f),
    floatArrayOf(0.60f, 120f, 0f, 359f, 0f, 359f, 640f, 0f, 640f, 0f, 112f, 120f, 112f),
    floatArrayOf(0.66f, 0f, 0f, 360f, 0f, 360f, 640f, 0f, 640f, 0f, 0f, 0f, 0f),
)

// The dark block: dot-blob -> rounded square -> vertical pill -> wide bar -> tile.
// [cx, cy, w, h, radius, pop]
private val BLOCK_KEYS = listOf(
    floatArrayOf(0.56f, 118.5f, 256f, 37f, 36f, 12f, 0.12f),
    floatArrayOf(0.61f, 118.5f, 256f, 37f, 36f, 12f, 1f),
    floatArrayOf(0.70f, 145f, 223.5f, 44f, 33f, 12f, 1f),
    floatArrayOf(0.75f, 156f, 217f, 50f, 38f, 14f, 1f),
    floatArrayOf(0.80f, 176f, 216f, 58f, 52f, 16f, 1f),
    floatArrayOf(0.90f, 180f, 215.5f, 58f, 59f, 16f, 1f),
    floatArrayOf(0.95f, 180f, 219.5f, 52f, 67f, 18f, 1f),
    floatArrayOf(1.05f, 180f, 245f, 52f, 106f, 26f, 1f),
    floatArrayOf(1.10f, 180f, 313.5f, 96f, 35f, 17.5f, 1f),
    floatArrayOf(1.15f, 180f, 312.5f, 140f, 27f, 13.5f, 1f),
    floatArrayOf(1.20f, 180.5f, 309.5f, 81f, 27f, 13.5f, 1f),
    floatArrayOf(1.30f, 180.5f, 307f, 53f, 64f, 20f, 1f),
    floatArrayOf(1.40f, 180f, 310.5f, 50f, 71f, 20f, 1f),
    floatArrayOf(1.50f, 180f, 311f, 60f, 60f, 14f, 1f),
)

// The dark curved stroke: tiny arc -> S-curve -> vertical line, then it retracts.
// Two cubic segments + width + draw-on (the 8th point pair is padding).
private val CURVE_KEYS = listOf(
    floatArrayOf(
        0.48f,
        170f, 405f, 166f, 415f, 172f, 423f, 185f, 420f,
        185f, 420f, 185f, 420f, 185f, 420f, 185f, 420f,
        8f, 0.55f,
    ),
    floatArrayOf(
        0.55f,
        170f, 405f, 166f, 415f, 172f, 423f, 185f, 420f,
        185f, 420f, 185f, 420f, 185f, 420f, 185f, 420f,
        8f, 0.55f,
    ),
    floatArrayOf(
        0.60f,
        172f, 293f, 128f, 320f, 106f, 366f, 126f, 398f,
        150f, 428f, 186f, 418f, 206f, 404f, 206f, 404f,
        11f, 1f,
    ),
    floatArrayOf(
        0.70f,
        168f, 293f, 158f, 340f, 156f, 380f, 163f, 405f,
        163f, 405f, 163f, 405f, 163f, 405f, 163f, 405f,
        12f, 1f,
    ),
    floatArrayOf(
        0.80f,
        181f, 296f, 178f, 350f, 178f, 405f, 181f, 455f,
        181f, 455f, 181f, 455f, 181f, 455f, 181f, 455f,
        13f, 1f,
    ),
    floatArrayOf(
        0.90f,
        181.5f, 298f, 180f, 350f, 180f, 410f, 181.5f, 455f,
        181.5f, 455f, 181.5f, 455f, 181.5f, 455f, 181.5f, 455f,
        10f, 1f,
    ),
    floatArrayOf(
        0.95f,
        181f, 332f, 180f, 372f, 180f, 412f, 181f, 455f,
        181f, 455f, 181f, 455f, 181f, 455f, 181f, 455f,
        7f, 1f,
    ),
    floatArrayOf(
        1.06f,
        180f, 262f, 180f, 272f, 180f, 285f, 180f, 296f,
        180f, 296f, 180f, 296f, 180f, 296f, 180f, 296f,
        0f, 1f,
    ),
)

// First dark dot under the wedge tip: grows into a blob, then merges into the curve.
// [cx, cy, rx, ry, alpha]
private val DOT_A_KEYS = listOf(
    floatArrayOf(0.27f, 181.5f, 337f, 4.5f, 6f, 0.15f),
    floatArrayOf(0.30f, 181.5f, 337f, 4.5f, 6f, 1f),
    floatArrayOf(0.35f, 186f, 337f, 9f, 9f, 1f),
    floatArrayOf(0.40f, 190f, 338f, 13f, 10f, 1f),
    floatArrayOf(0.45f, 204.5f, 349f, 27.5f, 9f, 1f),
    floatArrayOf(0.50f, 167f, 375f, 16f, 18f, 1f),
    floatArrayOf(0.55f, 167f, 375f, 16f, 18f, 1f),
    floatArrayOf(0.62f, 167f, 375f, 16f, 18f, 0f),
)

// Second dot trailing the wedge tip.
private val DOT_B_KEYS = listOf(
    floatArrayOf(0.27f, 191.5f, 310.5f, 2.5f, 2.5f, 0.15f),
    floatArrayOf(0.30f, 191.5f, 310.5f, 2.5f, 2.5f, 1f),
    floatArrayOf(0.35f, 209.5f, 312.5f, 6.5f, 6.5f, 1f),
    floatArrayOf(0.40f, 223.5f, 315.5f, 7.5f, 7.5f, 1f),
    floatArrayOf(0.45f, 259.5f, 339f, 7.5f, 7f, 1f),
    floatArrayOf(0.50f, 254.5f, 351.5f, 4.5f, 12.5f, 1f),
    floatArrayOf(0.55f, 254.5f, 351.5f, 4.5f, 12.5f, 1f),
    floatArrayOf(0.62f, 254.5f, 351.5f, 4.5f, 12.5f, 0f),
)

// White circle: drops from above the bar, bounces, settles as the mark's dome.
// [cx, cy, rx, ry, pop]
private val CIRCLE_KEYS = listOf(
    floatArrayOf(1.08f, 180f, 207f, 17f, 17f, 0.15f),
    floatArrayOf(1.12f, 180f, 207f, 17f, 17f, 1f),
    floatArrayOf(1.15f, 180f, 254.5f, 14f, 20.5f, 1f),
    floatArrayOf(1.22f, 180f, 216.5f, 18f, 21.5f, 1f),
    floatArrayOf(1.30f, 180f, 199f, 17f, 19f, 1f),
    floatArrayOf(1.40f, 180f, 197f, 17f, 15f, 1f),
    floatArrayOf(1.50f, 180f, 207f, 17f, 18f, 1f),
    floatArrayOf(1.55f, 180f, 215.5f, 17f, 20.5f, 1f),
    floatArrayOf(1.60f, 180f, 252f, 17f, 24f, 1f),
    floatArrayOf(1.65f, 180f, 299.5f, 16f, 16f, 1f),
)

// Formed icon drift: right, then the slide left to the final x=90, with a settle bounce.
private val GROUP_X_KEYS = listOf(
    floatArrayOf(1.65f, 180f),
    floatArrayOf(2.40f, 180f),
    floatArrayOf(2.80f, 191f),
    floatArrayOf(3.00f, 193f),
    floatArrayOf(3.20f, 158f),
    floatArrayOf(3.40f, 108f),
    floatArrayOf(3.60f, 93f),
    floatArrayOf(3.80f, 90f),
)
private val GROUP_Y_KEYS = listOf(
    floatArrayOf(1.65f, 281f),
    floatArrayOf(1.80f, 296f),
    floatArrayOf(2.00f, 282f),
    floatArrayOf(2.20f, 281f),
)
