package co.cloudtv.app.ui.components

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

/**
 * Category card from reference image 4: wide rounded tile, dark purple gradient with a
 * soft diagonal sweep, condensed white title with a small play glyph, channel count below
 * and a very faint border. No artwork is drawn: the original per-category artwork is not
 * available as an asset (see docs/assets-manifest.md), so only the gradient sweep is used.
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
            )
            .border(1.dp, CloudColors.BorderSoft, CloudShapes.categoryCard)
            .cloudFocus(CloudShapes.categoryCard, testTag = "category_${category.id}")
            .clickable(onClick = onClick),
    ) {
        // Soft diagonal light sweep, standing in for the missing artwork.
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
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(CloudDimensions.spaceL),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = category.title,
                    style = CloudTypography.cardTitle,
                    color = CloudColors.TextPrimary,
                    maxLines = 1,
                )
                Spacer(Modifier.width(CloudDimensions.spaceS))
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = CloudColors.TextPrimary,
                    modifier = Modifier.size(CloudDimensions.iconSmall),
                )
            }
            Spacer(Modifier.height(CloudDimensions.spaceXs))
            Text(
                text = stringResource(R.string.channel_count, category.channelCount),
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

/**
 * TOD-style featured hero: full-bleed CMS artwork on the brand black with a dark bottom
 * scrim, the slide eyebrow (subtitle) and title, a full-width primary action and a
 * circular options button. The artwork, eyebrow and title come from the CMS only.
 */
@Composable
fun CloudHero(
    slide: HeroSlide,
    watchLabel: String,
    onWatch: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(400.dp)
            .background(CloudColors.CardPurpleDeep)
            .testTag("hero_${slide.id}"),
    ) {
        val imageUrl = slide.imageUrl
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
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
        // Dark scrim so the CMS text and the action stay readable over any artwork.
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
            slide.subtitle?.let { eyebrow ->
                Text(
                    text = eyebrow,
                    style = CloudTypography.count,
                    color = CloudColors.TextSecondary,
                    maxLines = 1,
                )
            }
            slide.title?.let { title ->
                Text(
                    text = title,
                    style = CloudTypography.displayTitle,
                    color = CloudColors.TextPrimary,
                    maxLines = 1,
                )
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
        }
    }
}

/**
 * Featured banner from the CMS hero slides (the cinematic dynamic hero): the CMS
 * artwork on brand black with a dark scrim, the slide title and subtitle. Nothing is
 * drawn when the CMS provides no active slide, and no artwork is invented.
 */
@Composable
fun CloudHeroCard(
    slide: HeroSlide,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(CloudShapes.categoryCard)
            .background(CloudColors.CardPurpleDeep)
            .border(1.dp, CloudColors.BorderSoft, CloudShapes.categoryCard)
            .cloudFocus(CloudShapes.categoryCard, testTag = "hero_${slide.id}")
            .clickable(onClick = onClick),
    ) {
        val imageUrl = slide.imageUrl
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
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
        // Dark scrim so the CMS text stays readable over any artwork.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f)),
                        startY = 220f,
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(CloudDimensions.spaceL),
        ) {
            slide.title?.let { title ->
                Text(
                    text = title,
                    style = CloudTypography.displayTitle,
                    color = CloudColors.TextPrimary,
                    maxLines = 1,
                )
            }
            slide.subtitle?.let { subtitle ->
                Spacer(Modifier.height(CloudDimensions.spaceXs))
                Text(
                    text = subtitle,
                    style = CloudTypography.cardSubtitle,
                    color = CloudColors.TextSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}
