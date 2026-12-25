package co.cloudtv.app.ui.mobile

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import co.cloudtv.app.R
import co.cloudtv.app.data.Catalog
import co.cloudtv.app.data.Category
import co.cloudtv.app.data.Channel
import co.cloudtv.app.ui.components.ChannelLogoTile
import co.cloudtv.app.ui.components.CloudTvButton
import co.cloudtv.app.ui.components.HeroFallbackArtwork
import co.cloudtv.app.ui.components.LiveBadge
import co.cloudtv.app.ui.components.SectionHeading
import co.cloudtv.app.ui.components.categoryIcon
import co.cloudtv.app.ui.components.categoryLabel
import co.cloudtv.app.ui.theme.CloudTvColors
import kotlinx.coroutines.delay

private data class HeroPage(
    val id: String,
    val title: String,
    val subtitle: String,
    val description: String,
    val imageUrl: String?,
    val buttonText: String,
)

@Composable
fun MobileHomeScreen(
    catalog: Catalog,
    favorites: Set<String>,
    onPlay: (Channel) -> Unit,
    onSelectCategory: (String) -> Unit,
    onSeeAllLive: () -> Unit,
    onSeeAllSports: () -> Unit,
) {
    val fallbackSubtitle = stringResource(R.string.home_hero_fallback_subtitle)
    val watchLive = stringResource(R.string.action_watch_live)
    val fallbackDescription = stringResource(R.string.sports_subtitle)
    val heroPages = remember(catalog.heroSlides, catalog.settings, fallbackSubtitle, watchLive, fallbackDescription) {
        if (catalog.heroSlides.isNotEmpty()) {
            catalog.heroSlides.map { slide ->
                HeroPage(
                    id = slide.id,
                    title = slide.title,
                    subtitle = slide.subtitle.ifBlank { fallbackSubtitle },
                    description = slide.description,
                    imageUrl = slide.imageUrl,
                    buttonText = slide.buttonText ?: watchLive,
                )
            }
        } else {
            listOf(
                HeroPage(
                    id = "brand-fallback",
                    title = catalog.settings.siteName,
                    subtitle = fallbackSubtitle,
                    description = catalog.settings.siteDescription.ifBlank { fallbackDescription },
                    imageUrl = null,
                    buttonText = watchLive,
                ),
            )
        }
    }

    val playableChannels = catalog.playableChannels
    val favoriteChannels = playableChannels.filter { it.id in favorites }
    val sportsChannels = catalog.playableSportsChannels

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item(key = "hero") {
            MobileHeroCarousel(
                pages = heroPages,
                onWatchLive = onSeeAllLive,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        if (playableChannels.isNotEmpty()) {
            item(key = "live-now") {
                Column {
                    SectionHeading(
                        title = stringResource(R.string.home_live_now),
                        subtitle = stringResource(R.string.home_live_now_subtitle),
                        actionLabel = stringResource(R.string.action_see_all),
                        onAction = onSeeAllLive,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    Box(Modifier.size(12.dp))
                    ChannelRow(
                        channels = playableChannels.take(12),
                        onPlay = onPlay,
                    )
                }
            }
        } else {
            item(key = "no-live") {
                Text(
                    text = stringResource(R.string.home_no_playable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CloudTvColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }

        if (favoriteChannels.isNotEmpty()) {
            item(key = "favorites") {
                Column {
                    SectionHeading(
                        title = stringResource(R.string.home_favorites_title),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    Box(Modifier.size(12.dp))
                    ChannelRow(
                        channels = favoriteChannels.take(12),
                        onPlay = onPlay,
                    )
                }
            }
        }

        if (catalog.categories.isNotEmpty()) {
            item(key = "categories") {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SectionHeading(
                        title = stringResource(R.string.home_categories_title),
                        subtitle = stringResource(R.string.home_categories_subtitle),
                    )
                    Box(Modifier.size(12.dp))
                    CategoryGrid(
                        categories = catalog.categories,
                        onSelectCategory = onSelectCategory,
                    )
                }
            }
        }

        if (sportsChannels.isNotEmpty()) {
            item(key = "sports-spotlight") {
                Column {
                    SectionHeading(
                        title = stringResource(R.string.home_sports_title),
                        subtitle = stringResource(R.string.home_sports_subtitle),
                        actionLabel = stringResource(R.string.action_see_all),
                        onAction = onSeeAllSports,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    Box(Modifier.size(12.dp))
                    ChannelRow(
                        channels = sportsChannels.take(12),
                        onPlay = onPlay,
                    )
                }
            }
        }
    }
}

@Composable
private fun MobileHeroCarousel(
    pages: List<HeroPage>,
    onWatchLive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (pages.isEmpty()) return
    val pagerState = rememberPagerState(pageCount = { pages.size })
    LaunchedEffect(pages.size) {
        if (pages.size > 1) {
            while (true) {
                delay(7_000)
                val next = (pagerState.currentPage + 1) % pages.size
                pagerState.animateScrollToPage(next)
            }
        }
    }
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val heroHeight = (maxWidth * 0.72f).coerceIn(224.dp, 370.dp)
        Box(modifier = Modifier.fillMaxWidth().height(heroHeight)) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
            ) { pageIndex ->
                HeroSlideCard(
                    page = pages[pageIndex],
                    buttonText = pages[pageIndex].buttonText,
                    onWatchLive = onWatchLive,
                )
            }
            if (pages.size > 1) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    pages.indices.forEach { index ->
                        Box(
                            Modifier
                                .size(if (index == pagerState.currentPage) 18.dp else 6.dp, 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (index == pagerState.currentPage) CloudTvColors.Red
                                    else Color.White.copy(alpha = 0.45f),
                                ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroSlideCard(
    page: HeroPage,
    buttonText: String,
    onWatchLive: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(shape)
            .background(CloudTvColors.Surface),
    ) {
        val imageUrl = page.imageUrl
        if (imageUrl.isNullOrBlank()) {
            HeroFallbackArtwork(modifier = Modifier.fillMaxSize())
        } else {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(imageUrl)
                    .crossfade(300)
                    .build(),
                contentDescription = stringResource(R.string.hero_image_description),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { HeroFallbackArtwork(modifier = Modifier.fillMaxSize()) },
                error = { HeroFallbackArtwork(modifier = Modifier.fillMaxSize()) },
                success = { SubcomposeAsyncImageContent(modifier = Modifier.fillMaxSize()) },
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to Color.Black.copy(alpha = 0.90f),
                        0.55f to Color.Black.copy(alpha = 0.42f),
                        1f to Color.Black.copy(alpha = 0.62f),
                    ),
                ),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.10f),
                        0.5f to Color.Black.copy(alpha = 0.25f),
                        1f to Color.Black.copy(alpha = 0.92f),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.88f)
                .padding(18.dp),
        ) {
            Text(
                text = page.subtitle.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = CloudTvColors.Red,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(Modifier.size(6.dp))
            Text(
                text = page.title,
                style = MaterialTheme.typography.displayMedium,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (page.description.isNotBlank()) {
                Box(Modifier.size(6.dp))
                Text(
                    text = page.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CloudTvColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(Modifier.size(13.dp))
            CloudTvButton(
                text = buttonText,
                onClick = onWatchLive,
                icon = Icons.Rounded.PlayArrow,
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .border(1.dp, Color.White.copy(alpha = 0.08f), shape),
        )
    }
}

@Composable
private fun ChannelRow(
    channels: List<Channel>,
    onPlay: (Channel) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(channels, key = { it.id }) { channel ->
            HomeChannelCard(channel = channel, onClick = { onPlay(channel) })
        }
    }
}

@Composable
private fun HomeChannelCard(
    channel: Channel,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.035f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "homeCardScale",
    )
    Column(
        modifier = Modifier
            .width(152.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .clip(RoundedCornerShape(14.dp))
                .background(CloudTvColors.Surface)
                .border(
                    width = if (focused) 2.dp else 1.dp,
                    color = if (focused) Color.White else CloudTvColors.BorderSoft,
                    shape = RoundedCornerShape(14.dp),
                ),
        ) {
            ChannelLogoTile(
                channel = channel,
                modifier = Modifier.fillMaxSize().padding(8.dp),
                cornerRadius = 10.dp,
                fallbackTextStyle = MaterialTheme.typography.headlineMedium,
                contentPadding = 8.dp,
            )
            if (channel.isPlayable) {
                LiveBadge(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                )
            }
        }
        Box(Modifier.size(8.dp))
        Text(
            text = channel.name,
            style = MaterialTheme.typography.titleSmall,
            color = CloudTvColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = categoryLabel(channel.category),
            style = MaterialTheme.typography.bodySmall,
            color = CloudTvColors.TextTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CategoryGrid(
    categories: List<Category>,
    onSelectCategory: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        categories.chunked(2).forEach { rowCategories ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowCategories.forEach { category ->
                    CategoryTile(
                        category = category,
                        onClick = { onSelectCategory(category.name) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowCategories.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CategoryTile(
    category: Category,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .testTag("category-${category.name}")
            .clip(shape)
            .background(CloudTvColors.Surface)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White else CloudTvColors.BorderSoft,
                shape = shape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(CloudTvColors.Red.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = categoryIcon(category.name),
                contentDescription = null,
                tint = CloudTvColors.Red,
                modifier = Modifier.size(21.dp),
            )
        }
        Box(Modifier.size(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = categoryLabel(category.name),
                style = MaterialTheme.typography.titleSmall,
                color = CloudTvColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (category.channelCount == 1) {
                    stringResource(R.string.home_categories_one, category.channelCount)
                } else {
                    stringResource(R.string.home_categories, category.channelCount)
                },
                style = MaterialTheme.typography.bodySmall,
                color = CloudTvColors.TextTertiary,
                maxLines = 1,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = CloudTvColors.TextTertiary,
            modifier = Modifier.size(17.dp),
        )
    }
}
