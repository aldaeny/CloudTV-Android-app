package co.cloudtv.app.ui.tv

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.cloudtv.app.R
import co.cloudtv.app.data.Catalog
import co.cloudtv.app.data.Channel
import co.cloudtv.app.data.filterChannels
import co.cloudtv.app.ui.components.ChannelLogoTile
import co.cloudtv.app.ui.components.EmptyState
import co.cloudtv.app.ui.components.LiveBadge
import co.cloudtv.app.ui.components.UnavailableBadge
import co.cloudtv.app.ui.components.categoryLabel
import co.cloudtv.app.ui.theme.CloudTvColors
import kotlinx.coroutines.delay

@Composable
fun TvLiveTvScreen(
    catalog: Catalog,
    favorites: Set<String>,
    liveCategory: String?,
    onLiveCategoryChange: (String?) -> Unit,
    favoritesOnly: Boolean,
    onFavoritesOnlyChange: (Boolean) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onPlay: (Channel) -> Unit,
    onOpenSearch: () -> Unit,
    onChannelFocused: (String) -> Unit,
    restoreChannelId: String?,
    focusRestoreTick: Int,
) {
    LaunchedEffect(catalog.categories, liveCategory) {
        if (liveCategory != null && catalog.categories.none { it.name.equals(liveCategory, ignoreCase = true) }) {
            onLiveCategoryChange(null)
        }
    }

    val filtered = remember(catalog.channels, liveCategory, favorites, favoritesOnly) {
        filterChannels(
            channels = catalog.channels,
            category = liveCategory,
            favorites = favorites,
            favoritesOnly = favoritesOnly,
        )
    }
    val favoriteCount = remember(catalog.channels, favorites) {
        catalog.channels.count { it.id in favorites }
    }
    val totalCount = catalog.channels.size
    val activeFilters = liveCategory != null || favoritesOnly

    var previewChannelId by rememberSaveable { mutableStateOf<String?>(null) }
    val rowFocusRequesters = remember { mutableStateMapOf<String, FocusRequester>() }
    val windowFocused by rememberWindowIsFocused()
    var initialFocusApplied by remember { mutableStateOf(false) }

    LaunchedEffect(filtered, previewChannelId) {
        if (previewChannelId == null || filtered.none { it.id == previewChannelId }) {
            previewChannelId = (filtered.firstOrNull { it.isPlayable } ?: filtered.firstOrNull())?.id
        }
    }

    LaunchedEffect(windowFocused) {
        if (!windowFocused) {
            initialFocusApplied = false
            return@LaunchedEffect
        }
        if (initialFocusApplied) return@LaunchedEffect
        delay(250)
        val initialId = restoreChannelId?.takeIf { id -> filtered.any { it.id == id } }
            ?: filtered.firstOrNull { it.isPlayable }?.id
            ?: filtered.firstOrNull()?.id
        if (initialId != null) {
            previewChannelId = initialId
            repeat(15) {
                val requester = rowFocusRequesters[initialId]
                if (requester != null && runCatching { requester.requestFocus() }.isSuccess) {
                    initialFocusApplied = true
                    return@LaunchedEffect
                }
                delay(80)
            }
        }
    }

    LaunchedEffect(focusRestoreTick) {
        if (focusRestoreTick > 0) {
            withFrameNanos { }
            val targetId = restoreChannelId?.takeIf { id -> filtered.any { it.id == id } }
                ?: filtered.firstOrNull { it.isPlayable }?.id
                ?: filtered.firstOrNull()?.id
            if (targetId != null) {
                previewChannelId = targetId
                repeat(10) {
                    val requester = rowFocusRequesters[targetId]
                    if (requester != null && runCatching { requester.requestFocus() }.isSuccess) {
                        return@LaunchedEffect
                    }
                    delay(60)
                }
            }
        }
    }

    val previewChannel = previewChannelId?.let { id -> catalog.channels.firstOrNull { it.id == id } }
        ?: filtered.firstOrNull { it.isPlayable }
        ?: filtered.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.live_title),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 34.sp,
                        lineHeight = 38.sp,
                        fontWeight = FontWeight.Black,
                    ),
                    color = CloudTvColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (totalCount == 1) {
                        stringResource(R.string.live_subtitle_channels_one, totalCount)
                    } else {
                        stringResource(R.string.live_subtitle_channels, totalCount)
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = CloudTvColors.TextTertiary,
                    maxLines = 1,
                )
            }
            TvActionButton(
                text = stringResource(R.string.action_search),
                onClick = onOpenSearch,
                icon = Icons.Rounded.Search,
                primary = false,
            )
        }

        Box(Modifier.size(10.dp))

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "all") {
                TvCategoryChip(
                    label = stringResource(R.string.live_category_all),
                    count = totalCount,
                    selected = liveCategory == null && !favoritesOnly,
                    onClick = {
                        onLiveCategoryChange(null)
                        onFavoritesOnlyChange(false)
                    },
                )
            }
            item(key = "favorites") {
                TvCategoryChip(
                    label = stringResource(R.string.live_filter_favorites),
                    count = favoriteCount,
                    selected = favoritesOnly,
                    onClick = { onFavoritesOnlyChange(!favoritesOnly) },
                )
            }
            catalog.categories.forEach { category ->
                item(key = "cat-${category.name}") {
                    TvCategoryChip(
                        label = categoryLabel(category.name),
                        count = category.channelCount,
                        selected = liveCategory.equals(category.name, ignoreCase = true),
                        onClick = {
                            onLiveCategoryChange(
                                if (liveCategory.equals(category.name, ignoreCase = true)) null else category.name,
                            )
                        },
                    )
                }
            }
        }

        Box(Modifier.size(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val listShape = RoundedCornerShape(18.dp)
            Box(
                modifier = Modifier
                    .weight(0.52f)
                    .fillMaxHeight()
                    .clip(listShape)
                    .background(CloudTvColors.Surface)
                    .border(1.dp, CloudTvColors.BorderSoft, listShape),
            ) {
                if (filtered.isEmpty()) {
                    val favoritesEmpty = favoritesOnly && favoriteCount == 0
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EmptyState(
                            title = stringResource(
                                when {
                                    totalCount == 0 -> R.string.state_empty_title
                                    favoritesEmpty -> R.string.state_favorites_empty_title
                                    else -> R.string.state_filtered_empty_title
                                },
                            ),
                            message = stringResource(
                                when {
                                    totalCount == 0 -> R.string.state_empty_message
                                    favoritesEmpty -> R.string.state_favorites_empty_message
                                    else -> R.string.state_filtered_empty_message
                                },
                            ),
                            actionLabel = if (activeFilters && totalCount > 0) {
                                stringResource(R.string.action_clear_filters)
                            } else {
                                null
                            },
                            onAction = if (activeFilters && totalCount > 0) {
                                {
                                    onLiveCategoryChange(null)
                                    onFavoritesOnlyChange(false)
                                }
                            } else {
                                null
                            },
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        items(filtered, key = { it.id }) { channel ->
                            TvLiveListRow(
                                channel = channel,
                                selected = previewChannel?.id == channel.id,
                                onClick = {
                                    previewChannelId = channel.id
                                    if (channel.isPlayable) onPlay(channel)
                                },
                                focusRequesters = rowFocusRequesters,
                                onFocused = {
                                    previewChannelId = channel.id
                                    onChannelFocused(channel.id)
                                },
                            )
                        }
                    }
                }
            }

            TvLivePreviewPanel(
                channel = previewChannel,
                isFavorite = previewChannel?.id in favorites,
                onWatch = {
                    previewChannel?.takeIf { it.isPlayable }?.let(onPlay)
                },
                onToggleFavorite = {
                    previewChannel?.let { onToggleFavorite(it.id) }
                },
                modifier = Modifier
                    .weight(0.48f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun TvLiveListRow(
    channel: Channel,
    selected: Boolean,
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
    TvChannelListRow(
        channel = channel,
        selected = selected,
        onClick = onClick,
        focusRequester = requester,
        onFocused = onFocused,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun TvLivePreviewPanel(
    channel: Channel?,
    isFavorite: Boolean,
    onWatch: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(CloudTvColors.Surface)
            .border(1.dp, CloudTvColors.BorderSoft, shape),
    ) {
        Image(
            painter = painterResource(R.drawable.sports_hero),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.20f,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.35f),
                        0.55f to Color.Black.copy(alpha = 0.72f),
                        1f to Color.Black.copy(alpha = 0.94f),
                    ),
                ),
        )
        if (channel == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState(
                    title = stringResource(R.string.tv_live_preview),
                    message = stringResource(R.string.state_filtered_empty_message),
                )
            }
            return@Box
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (channel.isPlayable) {
                    LiveBadge()
                } else {
                    UnavailableBadge()
                }
                Spacer(Modifier.weight(1f))
                TvFavoriteToggle(
                    isFavorite = isFavorite,
                    onClick = onToggleFavorite,
                    contentDescription = stringResource(
                        if (isFavorite) R.string.action_favorite_remove else R.string.action_favorite_add,
                    ),
                )
            }
            Box(Modifier.size(8.dp))
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                val tileHeight = (maxHeight * 0.84f).coerceAtMost(170.dp)
                val tileWidth = (tileHeight * (16f / 9f)).coerceAtMost(maxWidth * 0.84f)
                if (tileWidth > 0.dp && tileHeight > 0.dp) {
                    ChannelLogoTile(
                        channel = channel,
                        modifier = Modifier.size(tileWidth, tileHeight),
                        cornerRadius = 16.dp,
                        fallbackTextStyle = MaterialTheme.typography.headlineLarge.copy(fontSize = 34.sp),
                        contentPadding = 12.dp,
                    )
                }
            }
            Box(Modifier.size(10.dp))
            Text(
                text = channel.name,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 27.sp,
                    lineHeight = 31.sp,
                    fontWeight = FontWeight.ExtraBold,
                ),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Box(Modifier.size(4.dp))
            Text(
                text = categoryLabel(channel.category),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                color = CloudTvColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(Modifier.size(4.dp))
            Text(
                text = stringResource(
                    if (channel.isPlayable) R.string.tv_live_select_hint else R.string.tv_live_unavailable_hint,
                ),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = if (channel.isPlayable) CloudTvColors.TextTertiary else CloudTvColors.Warning,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Box(Modifier.size(12.dp))
            TvActionButton(
                text = stringResource(R.string.tv_live_watch),
                onClick = onWatch,
                icon = Icons.Rounded.PlayArrow,
                enabled = channel.isPlayable,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun TvFavoriteToggle(
    isFavorite: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.08f else 1f, label = "favScale")
    val shape = CircleShape
    Box(
        modifier = Modifier
            .size(50.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(if (focused) CloudTvColors.SurfaceHigh else Color.Black.copy(alpha = 0.35f))
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) Color.White else Color.White.copy(alpha = 0.18f),
                shape = shape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = null,
            tint = if (isFavorite) CloudTvColors.Red else Color.White,
            modifier = Modifier.size(25.dp),
        )
    }
}
