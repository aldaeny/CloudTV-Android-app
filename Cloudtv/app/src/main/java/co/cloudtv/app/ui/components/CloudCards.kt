package co.cloudtv.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import co.cloudtv.app.R
import co.cloudtv.app.data.model.Category
import co.cloudtv.app.data.model.Channel
import co.cloudtv.app.data.model.HeroSlide
import co.cloudtv.app.ui.focus.cloudFocus
import co.cloudtv.app.ui.focus.cloudPressClickable
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudDimensions
import co.cloudtv.app.ui.theme.CloudMotion
import co.cloudtv.app.ui.theme.CloudShapes
import co.cloudtv.app.ui.theme.CloudTypography
import co.cloudtv.app.ui.theme.OnCloudDark
import kotlinx.coroutines.delay

/**
 * Section card from the owner's home reference: a wide rounded tile backed by the
 * section's real CMS artwork (the media artwork of the first channel in the section that
 * has one), a dark scrim at the bottom for legibility, the broadcast marker in the top
 * corner, and the section name with a small play glyph above its real channel count.
 * Sections without any CMS artwork keep the dark gradient tile with a soft diagonal
 * sweep. Nothing is invented: artwork, name and count all come from the CMS catalog.
 */
@Composable
fun CloudCategoryCard(
    category: Category,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Section cards keep the dark brand palette in both themes: their artwork and bottom
    // scrim are always dark, so the overlay text stays white and readable.
    OnCloudDark {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .clip(CloudShapes.categoryCard)
                .background(CloudColors.CardPurpleDeep)
                .border(1.dp, CloudColors.BorderSoft, CloudShapes.categoryCard)
                .cloudFocus(CloudShapes.categoryCard, testTag = "category_${category.id}")
                .cloudPressClickable(onClick = onClick),
        ) {
            val artwork = category.artworkUrl
            if (artwork != null) {
                AsyncImage(
                    model = artwork,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                // No CMS artwork for this section: dark gradient tile with a soft sweep.
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    CloudColors.CardPurpleHighlight,
                                    CloudColors.CardPurpleBase,
                                    CloudColors.CardPurpleDeep,
                                ),
                                start = Offset(0f, 0f),
                                end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                            ),
                        ),
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    CloudColors.Sheen,
                                    Color.Transparent,
                                ),
                                start = Offset(0.9f, 0f),
                                end = Offset(0f, 1.1f),
                            ),
                        ),
                )
            }
            // Bottom scrim so the section name and count stay readable over any artwork.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.42f to Color.Black.copy(alpha = 0.2f),
                            0.72f to Color.Black.copy(alpha = 0.72f),
                            1f to Color.Black.copy(alpha = 0.94f),
                        ),
                    ),
            )
            // Broadcast marker in the top corner (top-right in the RTL identity), on a
            // small dark disc so it stays visible even over light artwork.
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(CloudDimensions.spaceS)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.WifiTethering,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(CloudDimensions.spaceM),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = CloudColors.TextPrimary,
                        modifier = Modifier.size(CloudDimensions.iconSmall),
                    )
                    Spacer(Modifier.width(CloudDimensions.spaceXs))
                    Text(
                        text = category.title,
                        style = CloudTypography.cardTitle,
                        fontWeight = FontWeight.Black,
                        color = CloudColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(CloudDimensions.spaceXs))
                Text(
                    text = channelCountLabel(category.channelCount),
                    style = CloudTypography.count,
                    color = CloudColors.TextSecondary,
                )
            }
        }
    }
}

/**
 * Channel card from reference image 3: dark purple gradient tile, neutral logo placeholder
 * slot, heavy English channel name and gray secondary info. Real logos are not shipped
 * (docs/assets-manifest.md); the placeholder keeps the logo position and size.
 */
@Composable
fun CloudChannelCard(
    channel: Channel,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    unavailable: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (unavailable) 0.72f else 1f }
            .height(CloudDimensions.channelCardHeight)
            .clip(CloudShapes.channelCard)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        CloudColors.CardPurpleHighlight.copy(alpha = 0.7f),
                        CloudColors.CardPurpleBase,
                        CloudColors.CardPurpleDeep,
                    ),
                    start = Offset(Float.POSITIVE_INFINITY, 0f),
                    end = Offset(0f, Float.POSITIVE_INFINITY),
                ),
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) CloudColors.BorderFocus else CloudColors.BorderSoft,
                shape = CloudShapes.channelCard,
            )
            .cloudFocus(CloudShapes.channelCard, testTag = "channel_${channel.id}")
            .cloudPressClickable(onClick = onClick)
            .padding(
                horizontal = CloudDimensions.spaceM,
                vertical = CloudDimensions.spaceM,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(CloudDimensions.channelLogoSize)
                .clip(CloudShapes.logoTile)
                .background(CloudColors.LogoPlaceholder)
                .testTag("logo_${channel.id}"),
            contentAlignment = Alignment.Center,
        ) {
            val logoUrl = channel.logoUrl
            if (logoUrl != null) {
                AsyncImage(
                    model = logoUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Tv,
                    contentDescription = null,
                    tint = CloudColors.TextSecondary,
                    modifier = Modifier.size(CloudDimensions.iconLarge),
                )
            }
        }
        Spacer(Modifier.width(CloudDimensions.spaceM))
        Column(Modifier.weight(1f)) {
            Text(
                text = channel.name,
                style = CloudTypography.cardTitleSmall,
                color = CloudColors.TextPrimary,
                maxLines = 2,
            )
            Spacer(Modifier.height(CloudDimensions.spaceXs))
            Text(
                // Honest source status: no stream row, a source that failed the live probe,
                // or plain "no information" when the source answered.
                text = when {
                    channel.streamUrl.isBlank() -> stringResource(R.string.no_stream)
                    unavailable -> stringResource(R.string.no_signal)
                    else -> stringResource(R.string.no_info)
                },
                style = CloudTypography.cardSubtitle,
                color = CloudColors.TextTertiary,
                maxLines = 1,
            )
        }
    }
}

/**
 * Top-banner lockup matching the owner's horizontal CLOUDTV logo image: the official
 * glossy rounded-square icon (the owner's icon artwork) at 40dp (ContentScale.Fit, never
 * stretched). Tapping the logo plays a short animation — the silver metallic CLOUDTV
 * wordmark springs out to the right of the icon (metallic vertical gradient with a soft
 * drop shadow), the logo gives a small press bounce, and tapping again folds it back.
 * The lockup itself is laid out LTR so the word always emerges on the right of the icon,
 * exactly like the owner's logo, in Arabic (RTL) and English alike.
 */
@Composable
fun CloudBrandHeader(modifier: Modifier = Modifier) {
    var wordShown by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val logoScale by animateFloatAsState(
        targetValue = when {
            pressed -> CloudMotion.PRESS_SCALE
            wordShown -> 1.06f
            else -> 1f
        },
        animationSpec = CloudMotion.pressSpring,
        label = "brandLogoScale",
    )
    val wordEnter = fadeIn(animationSpec = CloudMotion.fadeIn) +
        expandHorizontally(
            animationSpec = spring(dampingRatio = 0.68f, stiffness = 360f),
            expandFrom = Alignment.Start,
        ) +
        slideInHorizontally(
            animationSpec = spring(dampingRatio = 0.68f, stiffness = 360f),
            initialOffsetX = { full -> -full / 2 },
        )
    val wordExit = fadeOut(animationSpec = CloudMotion.fadeOut) +
        shrinkHorizontally(
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 440f),
            shrinkTowards = Alignment.Start,
        )
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .cloudFocus(CircleShape, testTag = "brand_logo")
                    .clickable(interactionSource = interaction, indication = null) {
                        wordShown = !wordShown
                    },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_square),
                    contentDescription = stringResource(R.string.a11y_brand_logo),
                    // Fit keeps the icon artwork's square aspect intact — never stretched.
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(40.dp)
                        .graphicsLayer {
                            scaleX = logoScale
                            scaleY = logoScale
                        }
                        // Rounded clip drops the artwork file's black square corners so the
                        // icon sits on the hero like the logo's rounded tile.
                        .clip(RoundedCornerShape(percent = 26)),
                )
            }
            Spacer(Modifier.width(CloudDimensions.spaceXs))
            AnimatedVisibility(
                visible = wordShown,
                enter = wordEnter,
                exit = wordExit,
                modifier = Modifier.testTag("brand_word"),
            ) {
                Text(
                    text = "CLOUDTV",
                    style = CloudTypography.displayTitle.copy(
                        fontWeight = FontWeight.Black,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFFFFFFFF),
                                Color(0xFFE6EAF0),
                                Color(0xFFAEB6C4),
                                Color(0xFFF4F6FA),
                                Color(0xFF8F97A6),
                            ),
                        ),
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.55f),
                            offset = Offset(0f, 3f),
                            blurRadius = 10f,
                        ),
                    ),
                    letterSpacing = 1.5.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

/** One carousel page: an image model (CMS URL or `file:///android_asset/…`) plus text. */
data class HeroPage(
    val model: Any? = null,
    val title: String? = null,
    val subtitle: String? = null,
)

/** The hero rotates its artwork every 10 seconds with a slow, quiet crossfade. */
private const val HERO_ROTATE_MS = 10_000L
private const val HERO_FADE_MS = 1500

/**
 * Featured hero as a full-screen cinematic carousel: the owner's full-bleed artwork
 * pages (assets/hero, the players poster first) crossfade every 10 seconds and fill the
 * whole page (ContentScale.Crop, no letterboxing). Every page gets a slow Ken Burns
 * push, the dots morph to mark the current page and the primary action squashes on
 * press with a coloured glow. An optional [header] is overlaid at the top under a dark
 * scrim; the text and controls sit on the dark palette so they stay readable over the
 * artwork in the light theme too.
 */
@Composable
fun CloudHeroCarousel(
    pages: List<HeroPage>,
    watchLabel: String,
    onWatch: () -> Unit,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
) {
    if (pages.isEmpty()) return
    var index by remember(pages) { mutableStateOf(0) }
    LaunchedEffect(pages) {
        while (pages.size > 1) {
            delay(HERO_ROTATE_MS)
            index = (index + 1) % pages.size
        }
    }
    // Slow Ken Burns push on the current artwork: restarts for each page and settles.
    val push = remember { Animatable(1f) }
    LaunchedEffect(index, pages) {
        push.snapTo(1f)
        push.animateTo(
            targetValue = CloudMotion.HERO_PUSH_SCALE,
            animationSpec = tween(durationMillis = CloudMotion.HERO_PUSH_MS, easing = LinearEasing),
        )
    }
    val pageIndex = index.coerceIn(0, pages.lastIndex)
    Box(
        modifier = modifier
            // The Ken Burns push scales the artwork up; clip it to the hero so the zoom
            // never paints outside the banner.
            .clipToBounds()
            .background(CloudColors.CardPurpleDeep)
            .testTag("hero_carousel"),
    ) {
        // Only the artwork crossfades, slowly, so the rotation stays quiet.
        Crossfade(
            targetState = pageIndex,
            animationSpec = tween(durationMillis = HERO_FADE_MS, easing = LinearEasing),
            label = "hero_carousel_artwork",
        ) { current ->
            val page = pages[current]
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = push.value
                        scaleY = push.value
                    },
            ) {
                if (page.model != null) {
                    AsyncImage(
                        model = page.model,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        // Anchor to the top so portrait posters show their artwork from the
                        // top edge — no dead space above the displayed image.
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        CloudColors.CardPurpleHighlight,
                                        CloudColors.CardPurpleBase,
                                        CloudColors.CardPurpleDeep,
                                    ),
                                    start = Offset(0f, 0f),
                                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                                ),
                            ),
                    )
                }
            }
        }
        // Dark scrim so the text and the action stay readable over any artwork.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)),
                        startY = 220f,
                    ),
                ),
        )
        OnCloudDark {
            Box(Modifier.fillMaxSize()) {
                // Top scrim so the overlaid header stays readable over any artwork.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.72f),
                                    Color.Black.copy(alpha = 0.24f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )
                if (header != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .statusBarsPadding(),
                    ) {
                        header()
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(CloudDimensions.screenPaddingH),
                ) {
                    Crossfade(
                        targetState = pageIndex,
                        animationSpec = tween(durationMillis = HERO_FADE_MS, easing = LinearEasing),
                        label = "hero_carousel_text",
                    ) { current ->
                        Column {
                            pages[current].subtitle?.let { eyebrow ->
                                Text(
                                    text = eyebrow,
                                    style = CloudTypography.count,
                                    color = CloudColors.TextSecondary,
                                    maxLines = 1,
                                )
                            }
                            pages[current].title?.let { title ->
                                Text(
                                    text = title,
                                    style = CloudTypography.displayTitle,
                                    color = CloudColors.TextPrimary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(CloudDimensions.spaceM))
                    // Primary action spans the full width: the old three-dot button beside
                    // Watch Now is gone, and its options now live in Settings.
                    HeroWatchButton(
                        label = watchLabel,
                        onClick = onWatch,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (pages.size > 1) {
                        Spacer(Modifier.height(CloudDimensions.spaceS))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        ) {
                            repeat(pages.size) { dot ->
                                val active = dot == pageIndex
                                val dotWidth by animateDpAsState(
                                    targetValue = if (active) 20.dp else 6.dp,
                                    animationSpec = spring(dampingRatio = 0.68f, stiffness = 360f),
                                    label = "heroDotWidth",
                                )
                                val dotAlpha by animateFloatAsState(
                                    targetValue = if (active) 1f else 0.55f,
                                    animationSpec = tween(durationMillis = 240),
                                    label = "heroDotAlpha",
                                )
                                Box(
                                    modifier = Modifier
                                        .height(6.dp)
                                        .width(dotWidth)
                                        .clip(CircleShape)
                                        .background(
                                            if (active) {
                                                CloudColors.ActiveRed
                                            } else {
                                                CloudColors.TextTertiary.copy(alpha = 0.55f * dotAlpha)
                                            },
                                        ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Primary hero action: spring press scale, a soft red glow and a white label. */
@Composable
private fun HeroWatchButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = CloudMotion.pressSpring,
        label = "heroWatchScale",
    )
    Box(
        modifier = modifier
            .height(52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = 14.dp,
                shape = CloudShapes.pill,
                ambientColor = CloudColors.ActiveRed,
                spotColor = CloudColors.ActiveRed,
            )
            .clip(CloudShapes.pill)
            .background(CloudColors.ActiveRed)
            .cloudFocus(CloudShapes.pill, testTag = "hero_watch")
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = CloudTypography.pillLabel,
            color = Color.White,
            maxLines = 1,
        )
    }
}
