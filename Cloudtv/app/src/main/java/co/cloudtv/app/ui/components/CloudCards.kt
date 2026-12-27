package co.cloudtv.app.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import co.cloudtv.app.R
import co.cloudtv.app.data.model.Category
import co.cloudtv.app.data.model.Channel
import co.cloudtv.app.data.model.HeroSlide
import co.cloudtv.app.ui.focus.cloudFocus
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudDimensions
import co.cloudtv.app.ui.theme.CloudShapes
import co.cloudtv.app.ui.theme.CloudTypography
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
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10f)
            .clip(CloudShapes.categoryCard)
            .background(CloudColors.CardPurpleDeep)
            .border(1.dp, CloudColors.BorderSoft, CloudShapes.categoryCard)
            .cloudFocus(CloudShapes.categoryCard, testTag = "category_${category.id}")
            .clickable(onClick = onClick),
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
                                Color(0x2BFFFFFF),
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
        // Broadcast marker in the top corner (top-right in the RTL identity), on a small
        // dark disc so it stays visible even over light artwork.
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
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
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
            .clickable(onClick = onClick)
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
                    tint = Color.White.copy(alpha = 0.55f),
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
                text = stringResource(R.string.no_info),
                style = CloudTypography.cardSubtitle,
                color = CloudColors.TextTertiary,
                maxLines = 1,
            )
        }
    }
}

/**
 * Official in-app header: the CLOUDTV mark (owner asset from cloudtv.co, drawn as-is)
 * beside the CLOUDTV wordmark. Shown at the top of the main screens; nothing is redrawn.
 */
@Composable
fun CloudBrandHeader(modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(R.drawable.cloudtv_mark),
            contentDescription = null,
            modifier = Modifier.size(28.dp),
        )
        Spacer(Modifier.width(CloudDimensions.spaceS))
        Text(
            text = "CLOUDTV",
            style = CloudTypography.displayTitle,
            color = CloudColors.TextPrimary,
            letterSpacing = 2.sp,
            maxLines = 1,
        )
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
 * TOD-style featured hero as a quiet carousel: full-bleed artwork pages (the CMS hero
 * slide first, then any owner-supplied posters under assets/hero/) that crossfade every
 * 10 seconds, under a persistent dark scrim with the page eyebrow/title, a full-width
 * primary action and a circular options button, plus small dots. Nothing is invented:
 * pages without text simply show the artwork.
 */
@Composable
fun CloudHeroCarousel(
    pages: List<HeroPage>,
    watchLabel: String,
    onWatch: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (pages.isEmpty()) return
    var index by remember(pages) { mutableStateOf(0) }
    LaunchedEffect(pages) {
        while (pages.size > 1) {
            delay(HERO_ROTATE_MS)
            index = (index + 1) % pages.size
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(400.dp)
            .background(CloudColors.CardPurpleDeep)
            .testTag("hero_carousel"),
    ) {
        // Only the artwork crossfades, slowly, so the rotation stays quiet.
        Crossfade(
            targetState = index.coerceIn(0, pages.lastIndex),
            animationSpec = tween(durationMillis = HERO_FADE_MS, easing = LinearEasing),
            label = "hero_carousel_artwork",
        ) { current ->
            val page = pages[current]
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
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(CloudDimensions.screenPaddingH),
        ) {
            Crossfade(
                targetState = index.coerceIn(0, pages.lastIndex),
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CloudDimensions.spaceS),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(CloudShapes.pill)
                        .background(CloudColors.ActiveRed)
                        .cloudFocus(CloudShapes.pill, testTag = "hero_watch")
                        .clickable(onClick = onWatch),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = watchLabel,
                        style = CloudTypography.pillLabel,
                        color = CloudColors.TextPrimary,
                        maxLines = 1,
                    )
                }
                CloudIconButton(
                    icon = Icons.Rounded.MoreHoriz,
                    contentDescription = stringResource(R.string.a11y_more),
                    onClick = onMore,
                    size = 52.dp,
                    testTag = "hero_more",
                )
            }
            if (pages.size > 1) {
                Spacer(Modifier.height(CloudDimensions.spaceS))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    repeat(pages.size) { dot ->
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (dot == index) CloudColors.ActiveRed else CloudColors.TextTertiary),
                        )
                    }
                }
            }
        }
    }
}
