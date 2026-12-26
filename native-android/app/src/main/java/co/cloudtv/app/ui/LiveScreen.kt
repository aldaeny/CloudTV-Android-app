package co.cloudtv.app.ui

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.cloudtv.app.R
import co.cloudtv.app.data.CatalogState
import co.cloudtv.app.data.Channel
import co.cloudtv.app.data.Category
import co.cloudtv.app.ui.theme.AppText
import co.cloudtv.app.ui.theme.CloudTvBurgundy
import co.cloudtv.app.ui.theme.CloudTvCardPurple
import co.cloudtv.app.ui.theme.CloudTvCardPurpleDeep
import co.cloudtv.app.ui.theme.CloudTvRed
import co.cloudtv.app.ui.theme.LocalIsTv
import co.cloudtv.app.util.gridColumnsForWidthDp
import kotlinx.coroutines.delay

@Composable
fun LiveScreen(
    state: AppUiState,
    onRefresh: () -> Unit,
    onOpenCategory: (String) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenSettings: () -> Unit,
    onQuickPlay: (Channel) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when (val catalogState = state.catalog) {
            CatalogState.Loading -> Box(Modifier.fillMaxSize().statusBarsPadding()) {
                LoadingState()
            }
            is CatalogState.Error -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(Modifier.height(8.dp))
                ErrorState(error = catalogState.error, onRetry = onRefresh)
            }
            is CatalogState.Ready -> LiveContent(
                state = state,
                catalogState = catalogState,
                query = query,
                onQueryChange = { query = it },
                onRefresh = onRefresh,
                onOpenCategory = onOpenCategory,
                onOpenFavorites = onOpenFavorites,
                onOpenSettings = onOpenSettings,
                onQuickPlay = onQuickPlay,
            )
        }
    }
}

@Composable
private fun LiveContent(
    state: AppUiState,
    catalogState: CatalogState.Ready,
    query: String,
    onQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenCategory: (String) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenSettings: () -> Unit,
    onQuickPlay: (Channel) -> Unit,
) {
    val catalog = catalogState.catalog
    val isTv = LocalIsTv.current
    val categories = remember(catalog, query) { catalog.categoriesMatching(query) }
    val firstFocus = remember { FocusRequester() }
    var firstCardFocused by remember { mutableStateOf(false) }

    LaunchedEffect(isTv, categories.isNotEmpty()) {
        if (isTv && categories.isNotEmpty()) {
            repeat(40) {
                if (!firstCardFocused) {
                    runCatching { firstFocus.requestFocus() }
                }
                delay(150)
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val widthDp = maxWidth.value.toInt()
        val landscape = isTv || maxWidth > maxHeight
        val columns = if (landscape) {
            when {
                widthDp >= 1400 -> 5
                widthDp >= 600 -> 4
                else -> 3
            }
        } else {
            gridColumnsForWidthDp(widthDp)
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to CloudTvBurgundy,
                            0.42f to Color(0xFF1A0A0E),
                            1f to Color(0xFF08090B),
                        )
                    )
                ),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header: quick-play button, live title + real channel count, more menu.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        QuickPlayButton(
                            channels = catalog.playableChannels,
                            lastPlayedChannelId = state.lastPlayedChannelId,
                            onPlay = onQuickPlay,
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.Start,
                        ) {
                            Text(
                                text = channelCountLabel(catalog.channels.size),
                                style = AppText.footnote,
                                color = Color.White.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.live_title),
                                style = AppText.screenTitle,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        HeaderCircleButton(
                            icon = Icons.Default.MoreHoriz,
                            contentDescription = stringResource(R.string.cd_more),
                            onClick = onOpenSettings,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    SearchField(
                        value = query,
                        onValueChange = onQueryChange,
                        placeholder = stringResource(R.string.live_category_search_hint),
                    )
                    if (catalogState.error != null) {
                        Spacer(Modifier.height(10.dp))
                        RefreshErrorBanner()
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HeaderPill(
                            icon = Icons.Default.Favorite,
                            label = stringResource(R.string.live_favorites_shortcut),
                            onClick = onOpenFavorites,
                            modifier = Modifier.weight(1f),
                        )
                        HeaderPill(
                            icon = Icons.Default.Settings,
                            label = stringResource(R.string.nav_settings),
                            onClick = onOpenSettings,
                            modifier = Modifier.weight(1f),
                        )
                        HeaderPill(
                            icon = Icons.Default.Refresh,
                            label = stringResource(R.string.action_refresh),
                            onClick = onRefresh,
                            refreshing = catalogState.refreshing,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            if (categories.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    if (query.isNotBlank()) {
                        EmptyState(
                            icon = Icons.Default.SearchOff,
                            title = stringResource(R.string.live_category_search_empty_title),
                            message = stringResource(R.string.live_category_search_empty_message, query.trim()),
                        )
                    } else {
                        EmptyState(
                            icon = Icons.Default.LiveTv,
                            title = stringResource(R.string.live_categories_empty_title),
                            message = stringResource(R.string.live_categories_empty_message),
                        )
                    }
                }
            } else {
                itemsIndexed(categories, key = { _, category -> category.name }) { index, category ->
                    if (isTv && index == 0) {
                        LaunchedEffect(Unit) {
                            repeat(12) {
                                if (!firstCardFocused) {
                                    runCatching { firstFocus.requestFocus() }
                                }
                                delay(120)
                            }
                        }
                    }
                    CategoryTile(
                        category = category,
                        countText = channelCountLabel(category.channelCount),
                        onClick = { onOpenCategory(category.name) },
                        modifier = if (isTv && index == 0) Modifier.focusRequester(firstFocus) else Modifier,
                        aspectRatio = if (landscape) 1.75f else 1.55f,
                        onFocusChanged = { focused ->
                            if (index == 0) firstCardFocused = focused
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickPlayButton(
    channels: List<Channel>,
    lastPlayedChannelId: String?,
    onPlay: (Channel) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(CloudTvRed)
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) Color.White else Color.Transparent,
                shape = CircleShape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = {
                    val target = channels.firstOrNull { it.id == lastPlayedChannelId }
                        ?: channels.firstOrNull()
                    if (target != null) onPlay(target)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.PlayArrow,
            contentDescription = stringResource(R.string.cd_quick_play),
            tint = Color.White,
            modifier = Modifier.size(26.dp),
        )
    }
}

@Composable
private fun HeaderCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f))
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) CloudTvRed else Color.White.copy(alpha = 0.22f),
                shape = CircleShape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun HeaderPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    refreshing: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f))
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) CloudTvRed else Color.White.copy(alpha = 0.2f),
                shape = CircleShape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (refreshing) {
            androidx.compose.material3.CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.size(17.dp),
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(17.dp),
            )
        }
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            style = AppText.rowTitle,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Reference-screen category tile: dark purple artwork card with a monogram placeholder
 * when no authorized artwork exists, the category name and the real channel count from
 * the dataset.
 */
@Composable
private fun CategoryTile(
    category: Category,
    countText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    aspectRatio: Float,
    onFocusChanged: (Boolean) -> Unit = {},
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.03f else 1f, label = "categoryFocus")
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .onFocusChanged { onFocusChanged(it.isFocused) }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .aspectRatio(aspectRatio)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(CloudTvCardPurple, CloudTvCardPurpleDeep),
                )
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) CloudTvRed else Color.White.copy(alpha = 0.14f),
                shape = shape,
            )
            .cardClickable(interaction, onClick),
    ) {
        Box(
            modifier = Modifier
                .size(120.dp)
                .align(Alignment.TopEnd)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF6D3FA8).copy(alpha = 0.35f), Color.Transparent),
                    ),
                    CircleShape,
                ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(64.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF3A2445))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = category.initials,
                style = AppText.title3.copy(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold),
                color = Color.White.copy(alpha = 0.9f),
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Transparent,
                            0.45f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.82f),
                        )
                    )
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
        ) {
            Text(
                text = category.name,
                style = AppText.rowTitle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = countText,
                style = AppText.caption,
                color = Color.White.copy(alpha = 0.66f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RefreshErrorBanner() {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CloudTvRed.copy(alpha = 0.12f))
            .border(1.dp, CloudTvRed.copy(alpha = 0.35f), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            tint = CloudTvRed,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.live_refresh_failed),
            style = AppText.footnote,
            color = Color.White,
        )
    }
}
