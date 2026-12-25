package co.cloudtv.app.ui.tv

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import co.cloudtv.app.R
import co.cloudtv.app.data.Catalog
import co.cloudtv.app.data.Category
import co.cloudtv.app.data.Channel
import co.cloudtv.app.ui.AppTab
import co.cloudtv.app.ui.components.HeroFallbackArtwork
import co.cloudtv.app.ui.components.categoryIcon
import co.cloudtv.app.ui.components.categoryLabel
import co.cloudtv.app.ui.theme.CloudTvColors
import kotlinx.coroutines.delay

private data class TvHeroPage(
    val id: String,
    val title: String,
    val subtitle: String,
    val description: String,
    val imageUrl: String?,
    val buttonText: String,
)

@Composable
fun TvHomeScreen(
    catalog: Catalog,
    favorites: Set<String>,
    onPlay: (Channel) -> Unit,
    onSelectTab: (AppTab) -> Unit,
    onSelectCategory: (String) -> Unit,
    onChannelFocused: (String) -> Unit,
    restoreChannelId: String?,
    focusRestoreTick: Int,
) {
    val fallbackSubtitle = stringResource(R.string.home_hero_fallback_subtitle)
    val watchLive = stringResource(R.string.action_watch_live)
    val fallbackDescription = stringResource(R.string.sports_subtitle)
    val pages = remember(catalog.heroSlides, catalog.settings, fallbackSubtitle, watchLive, fallbackDescription) {
        if (catalog.heroSlides.isNotEmpty()) {
            catalog.heroSlides.map { slide ->
                TvHeroPage(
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
                TvHeroPage(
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

    val heroCtaFocus = remember { FocusRequester() }
    val cardFocusRequesters = remember { mutableStateMapOf<String, FocusRequester>() }
    val windowFocused by rememberWindowIsFocused()
    var initialFocusApplied by remember { mutableStateOf(false) }

    LaunchedEffect(windowFocused) {
        if (!windowFocused) {
            initialFocusApplied = false
            return@LaunchedEffect
        }
        if (initialFocusApplied) return@LaunchedEffect
        delay(250)
        repeat(15) {
            if (runCatching { heroCtaFocus.requestFocus() }.isSuccess) {
                initialFocusApplied = true
                return@LaunchedEffect
            }
            delay(80)
        }
    }

    LaunchedEffect(focusRestoreTick) {
        if (focusRestoreTick > 0) {
            withFrameNanos { }
            withFrameNanos { }
            val target = restoreChannelId?.let { cardFocusRequesters[it] } ?: heroCtaFocus
            runCatching { target.requestFocus() }
        }
    }

    val playable = catalog.playableChannels

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item(key = "tv-hero") {
            TvHeroCarousel(
                pages = pages,
                ctaFocusRequester = heroCtaFocus,
                onWatchLive = { onSelectTab(AppTab.LIVE) },
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }

        item(key = "tv-live-now") {
            Column {
                TvSectionHeading(
                    title = stringResource(R.string.home_live_now),
                    subtitle = stringResource(R.string.home_live_now_subtitle),
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
                Box(Modifier.size(10.dp))
                if (playable.isEmpty()) {
                    Text(
                        text = stringResource(R.string.home_no_playable),
                        style = MaterialTheme.typography.bodyLarge,
                        color = CloudTvColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(playable.take(14), key = { it.id }) { channel ->
                            TvHomePosterCard(
                                channel = channel,
                                onClick = { onPlay(channel) },
                                focusRequesters = cardFocusRequesters,
                                onFocused = { onChannelFocused(channel.id) },
                            )
                        }
                    }
                }
            }
        }

        val favoriteChannels = catalog.playableChannels.filter { it.id in favorites }
        if (favoriteChannels.isNotEmpty()) {
            item(key = "tv-favorites") {
                Column {
                    TvSectionHeading(
                        title = stringResource(R.string.home_favorites_title),
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                    Box(Modifier.size(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(favoriteChannels.take(14), key = { it.id }) { channel ->
                            TvHomePosterCard(
                                channel = channel,
                                onClick = { onPlay(channel) },
                                focusRequesters = cardFocusRequesters,
                                onFocused = { onChannelFocused(channel.id) },
                            )
                        }
                    }
                }
            }
        }

        if (catalog.categories.isNotEmpty()) {
            item(key = "tv-categories") {
                Column {
                    TvSectionHeading(
                        title = stringResource(R.string.home_categories_title),
                        subtitle = stringResource(R.string.home_categories_subtitle),
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                    Box(Modifier.size(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(catalog.categories, key = { it.name }) { category ->
                            TvCategoryTile(
                                category = category,
                                onClick = { onSelectCategory(category.name) },
                            )
                        }
                    }
                }
            }
        }

        val sports = catalog.playableSportsChannels
        if (sports.isNotEmpty()) {
            item(key = "tv-sports") {
                Column {
                    TvSectionHeading(
                        title = stringResource(R.string.home_sports_title),
                        subtitle = stringResource(R.string.home_sports_subtitle),
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                    Box(Modifier.size(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(sports.take(14), key = { it.id }) { channel ->
                            TvHomePosterCard(
                                channel = channel,
                                onClick = { onPlay(channel) },
                                focusRequesters = cardFocusRequesters,
                                onFocused = { onChannelFocused(channel.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvHomePosterCard(
    channel: Channel,
    onClick: () -> Unit,
    focusRequesters: MutableMap<String, FocusRequester>,
    onFocused: () -> Unit,
) {
    val requester = remember(channel.id) { FocusRequester() }
    DisposableEffect(channel.id) {
        focusRequesters[channel.id] = requester
        onDispose {
            if (focusRequesters[channel.id] === requester) {
                focusRequesters.remove(channel.id)
            }
        }
    }
    TvPosterChannelCard(
        channel = channel,
        onClick = onClick,
        focusRequester = requester,
        onFocused = onFocused,
    )
}

@Composable
private fun TvHeroCarousel(
    pages: List<TvHeroPage>,
    ctaFocusRequester: FocusRequester,
    onWatchLive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (pages.isEmpty()) return
    val pagerState = rememberPagerState(pageCount = { pages.size })
    LaunchedEffect(pages.size) {
        if (pages.size > 1) {
            while (true) {
                delay(8_000)
                pagerState.animateScrollToPage((pagerState.currentPage + 1) % pages.size)
            }
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(258.dp),
    ) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { index ->
            val page = pages[index]
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(24.dp))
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
                                0f to Color.Black.copy(alpha = 0.92f),
                                0.52f to Color.Black.copy(alpha = 0.48f),
                                1f to Color.Black.copy(alpha = 0.68f),
                            ),
                        ),
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.10f),
                                0.5f to Color.Black.copy(alpha = 0.28f),
                                1f to Color.Black.copy(alpha = 0.93f),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth(0.74f)
                        .padding(horizontal = 28.dp, vertical = 24.dp),
                ) {
                    TvStatusPill(text = page.subtitle)
                    Box(Modifier.size(8.dp))
                    Text(
                        text = page.title,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 42.sp,
                            lineHeight = 46.sp,
                            fontWeight = FontWeight.Black,
                        ),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (page.description.isNotBlank()) {
                        Box(Modifier.size(5.dp))
                        Text(
                            text = page.description,
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                            color = CloudTvColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(Modifier.size(14.dp))
                    TvActionButton(
                        text = page.buttonText,
                        onClick = onWatchLive,
                        icon = Icons.Rounded.PlayArrow,
                        modifier = Modifier.focusRequester(ctaFocusRequester),
                    )
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp)),
                )
            }
        }
        if (pages.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(22.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                pages.indices.forEach { index ->
                    Box(
                        Modifier
                            .size(if (index == pagerState.currentPage) 22.dp else 7.dp, 7.dp)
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

@Composable
private fun TvCategoryTile(
    category: Category,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.05f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "categoryTileScale",
    )
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .width(192.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(76.dp)
            .clip(shape)
            .background(if (focused) CloudTvColors.SurfaceHigh else CloudTvColors.Surface)
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) Color.White else CloudTvColors.Border,
                shape = shape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvRoundIconBadge(icon = categoryIcon(category.name), size = 42)
        Box(Modifier.size(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = categoryLabel(category.name),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                ),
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
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = CloudTvColors.TextTertiary,
                maxLines = 1,
            )
        }
    }
}
