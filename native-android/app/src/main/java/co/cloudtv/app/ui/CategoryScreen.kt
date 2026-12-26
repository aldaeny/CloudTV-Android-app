package co.cloudtv.app.ui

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import co.cloudtv.app.R
import co.cloudtv.app.data.CatalogState
import co.cloudtv.app.data.Channel
import co.cloudtv.app.ui.theme.AppText
import co.cloudtv.app.ui.theme.CloudTvOutline
import co.cloudtv.app.ui.theme.CloudTvRed
import co.cloudtv.app.ui.theme.LocalIsTv
import co.cloudtv.app.util.formatCount
import co.cloudtv.app.util.gridColumnsForWidthDp
import kotlinx.coroutines.delay

@Composable
fun CategoryScreen(
    state: AppUiState,
    categoryName: String,
    onBack: () -> Unit,
    onPlay: (Channel) -> Unit,
    onToggleFavorite: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val catalog = (state.catalog as? CatalogState.Ready)?.catalog
    val category = remember(catalog, categoryName) { catalog?.categories?.firstOrNull { it.name == categoryName } }
    val allChannels = remember(catalog, categoryName) { catalog?.channelsInCategory(categoryName).orEmpty() }
    var query by rememberSaveable(categoryName) { mutableStateOf("") }
    val filtered = remember(allChannels, query) {
        if (query.isBlank()) {
            allChannels
        } else {
            val needle = query.trim()
            allChannels.filter { it.name.contains(needle, ignoreCase = true) }
        }
    }
    var localSelectedId by rememberSaveable(categoryName) { mutableStateOf("") }
    val lastPlayed = state.lastPlayedChannelId
    LaunchedEffect(lastPlayed, allChannels) {
        if (lastPlayed != null && allChannels.any { it.id == lastPlayed }) {
            localSelectedId = lastPlayed
        }
    }
    val selectedChannel = allChannels.firstOrNull { it.id == localSelectedId } ?: allChannels.firstOrNull()
    val isTv = LocalIsTv.current
    val selectedFocus = remember { FocusRequester() }
    val lifecycleOwner = LocalLifecycleOwner.current
    var focusNonce by remember { mutableStateOf(0) }
    var selectedFocused by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, isTv, selectedChannel?.id) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && isTv) {
                selectedFocused = false
                focusNonce++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(isTv, selectedChannel?.id, filtered.size, focusNonce) {
        if (isTv && selectedChannel != null && filtered.any { it.id == selectedChannel.id }) {
            repeat(40) {
                if (!selectedFocused) {
                    runCatching { selectedFocus.requestFocus() }
                }
                delay(150)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackButton(onBack)
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = categoryName,
                    style = AppText.title3,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val count = category?.channelCount ?: allChannels.size.takeIf { it > 0 }
                if (count != null) {
                    Text(
                        text = channelCountLabel(count),
                        style = AppText.caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f)) {
            val widthDp = maxWidth.value.toInt()
            val heightDp = maxHeight.value.toInt()
            val landscape = isTv || widthDp > heightDp
            val paneWidthDp = if (widthDp >= 900) 380 else 280
            val columns = if (landscape) {
                gridColumnsForWidthDp((widthDp - 32 - paneWidthDp - 14).coerceAtLeast(200))
            } else {
                gridColumnsForWidthDp(widthDp)
            }
            val previewHeight = if (landscape) {
                if (widthDp >= 900) 210.dp else 148.dp
            } else {
                minOf((widthDp - 32).coerceAtLeast(200) * 9f / 16f, 230f).dp
            }

            if (catalog == null) {
                LoadingState(modifier = Modifier.fillMaxSize())
            } else if (allChannels.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyState(
                        icon = Icons.Default.SearchOff,
                        title = stringResource(R.string.category_empty_title),
                        message = stringResource(R.string.category_empty_message),
                    )
                }
            } else if (landscape) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(modifier = Modifier.width(paneWidthDp.dp).fillMaxHeight()) {
                        CategoryPreview(
                            categoryName = categoryName,
                            channel = selectedChannel,
                            favorite = selectedChannel != null && selectedChannel.id in state.favorites,
                            showQuality = state.settings.showQualityBadges,
                            unavailableText = stringResource(R.string.channel_unavailable),
                            compact = true,
                            onToggleFavorite = { selectedChannel?.let { onToggleFavorite(it.id) } },
                            onPlay = { selectedChannel?.let(onPlay) },
                            modifier = Modifier.fillMaxWidth().height(previewHeight),
                        )
                        Spacer(Modifier.height(10.dp))
                        SearchField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = stringResource(R.string.category_search_hint, categoryName),
                        )
                    }
                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            contentAlignment = Alignment.Center,
                        ) {
                            EmptyState(
                                icon = Icons.Default.SearchOff,
                                title = stringResource(R.string.category_search_empty_title),
                                message = stringResource(R.string.category_search_empty_message, query.trim()),
                            )
                        }
                    } else {
                        CategoryChannelGrid(
                            channels = filtered,
                            selectedChannel = selectedChannel,
                            favorites = state.favorites,
                            showQuality = state.settings.showQualityBadges,
                            isTv = isTv,
                            selectedFocus = selectedFocus,
                            columns = columns,
                            contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                            onSelect = { channel ->
                                localSelectedId = channel.id
                                if (channel.isPlayable) onPlay(channel)
                            },
                            onToggleFavorite = onToggleFavorite,
                            onSelectedFocusChanged = { selectedFocused = it },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        CategoryPreview(
                            categoryName = categoryName,
                            channel = selectedChannel,
                            favorite = selectedChannel != null && selectedChannel.id in state.favorites,
                            showQuality = state.settings.showQualityBadges,
                            unavailableText = stringResource(R.string.channel_unavailable),
                            onToggleFavorite = { selectedChannel?.let { onToggleFavorite(it.id) } },
                            onPlay = { selectedChannel?.let(onPlay) },
                            modifier = Modifier.fillMaxWidth().height(previewHeight),
                        )
                        Spacer(Modifier.height(10.dp))
                        SearchField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = stringResource(R.string.category_search_hint, categoryName),
                        )
                    }
                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize().weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            EmptyState(
                                icon = Icons.Default.SearchOff,
                                title = stringResource(R.string.category_search_empty_title),
                                message = stringResource(R.string.category_search_empty_message, query.trim()),
                            )
                        }
                    } else {
                        CategoryChannelGrid(
                            channels = filtered,
                            selectedChannel = selectedChannel,
                            favorites = state.favorites,
                            showQuality = state.settings.showQualityBadges,
                            isTv = isTv,
                            selectedFocus = selectedFocus,
                            columns = columns,
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp),
                            onSelect = { channel ->
                                localSelectedId = channel.id
                                if (channel.isPlayable) onPlay(channel)
                            },
                            onToggleFavorite = onToggleFavorite,
                            onSelectedFocusChanged = { selectedFocused = it },
                            modifier = Modifier.fillMaxSize().weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryChannelGrid(
    channels: List<Channel>,
    selectedChannel: Channel?,
    favorites: Set<String>,
    showQuality: Boolean,
    isTv: Boolean,
    selectedFocus: FocusRequester,
    columns: Int,
    contentPadding: PaddingValues,
    onSelect: (Channel) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSelectedFocusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(channels, key = { it.id }) { channel ->
            val isSelected = selectedChannel?.id == channel.id
            ChannelCard(
                channel = channel,
                selected = isSelected,
                favorite = channel.id in favorites,
                showQuality = showQuality,
                unavailableText = stringResource(R.string.channel_unavailable),
                onClick = { onSelect(channel) },
                onToggleFavorite = { onToggleFavorite(channel.id) },
                modifier = if (isTv && isSelected) Modifier.focusRequester(selectedFocus) else Modifier,
                onFocusChanged = { focused ->
                    if (isSelected) onSelectedFocusChanged(focused)
                },
            )
        }
    }
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) CloudTvRed else Color.Transparent,
                shape = CircleShape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onBack,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.cd_back),
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun CategoryPreview(
    categoryName: String,
    channel: Channel?,
    favorite: Boolean,
    showQuality: Boolean,
    unavailableText: String,
    compact: Boolean = false,
    onToggleFavorite: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF20242C), Color(0xFF0B0D11))))
            .border(1.dp, CloudTvOutline, shape),
    ) {
        if (channel == null) return@Box
        Box(
            modifier = Modifier
                .size(if (compact) 140.dp else 190.dp)
                .align(Alignment.TopEnd)
                .background(
                    Brush.radialGradient(listOf(CloudTvRed.copy(alpha = 0.32f), Color.Transparent)),
                    CircleShape,
                ),
        )
        ChannelLogo(
            logoUrl = channel.logoUrl,
            name = channel.name,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = if (compact) (-8).dp else (-16).dp)
                .size(if (compact) 64.dp else 88.dp),
            shape = RoundedCornerShape(if (compact) 16.dp else 20.dp),
            logoPadding = if (compact) 5.dp else 7.dp,
            fallbackStyle = if (compact) AppText.title2 else AppText.bigTitle,
            backgroundColor = Color(0xFF0C0E12),
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (channel.isPlayable) CloudTvRed else Color(0xFF2B2F37))
                .padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Text(
                text = stringResource(if (channel.isPlayable) R.string.channel_live_badge else R.string.channel_unavailable),
                style = AppText.badge,
                color = if (channel.isPlayable) Color.White else Color.White.copy(alpha = 0.75f),
                maxLines = 1,
            )
        }
        val heartInteraction = remember { MutableInteractionSource() }
        val heartFocused by heartInteraction.collectIsFocusedAsState()
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(if (compact) 8.dp else 10.dp)
                .size(if (compact) 34.dp else 40.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.5f))
                .border(
                    width = if (heartFocused) 2.dp else 0.dp,
                    color = if (heartFocused) CloudTvRed else Color.Transparent,
                    shape = CircleShape,
                )
                .clickable(
                    interactionSource = heartInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onToggleFavorite,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = stringResource(
                    if (favorite) R.string.cd_favorite_remove else R.string.cd_favorite_add,
                    channel.name,
                ),
                tint = if (favorite) CloudTvRed else Color.White,
                modifier = Modifier.size(if (compact) 17.dp else 20.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Transparent,
                            0.42f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.92f),
                        )
                    )
                ),
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(if (compact) 10.dp else 14.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (!compact) {
                    Text(
                        text = stringResource(R.string.category_selected_channel).uppercase(),
                        style = AppText.caption2Bold,
                        color = Color.White.copy(alpha = 0.62f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    text = channel.name,
                    style = if (compact) AppText.playerTitle else AppText.title3,
                    color = Color.White,
                    maxLines = if (compact) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = categoryName,
                        style = AppText.caption,
                        color = Color.White.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val quality = if (showQuality) channel.quality?.label else null
                    if (!channel.isPlayable) {
                        Spacer(Modifier.width(8.dp))
                        QualityBadge(unavailableText, unavailable = true)
                    } else if (quality != null) {
                        Spacer(Modifier.width(8.dp))
                        QualityBadge(quality)
                    }
                }
            }
            if (channel.isPlayable) {
                Spacer(Modifier.width(10.dp))
                PreviewWatchButton(onClick = onPlay)
            }
        }
    }
}

@Composable
private fun PreviewWatchButton(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (focused) Color.White else CloudTvRed)
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) CloudTvRed else Color.Transparent,
                shape = shape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.PlayArrow,
            contentDescription = null,
            tint = if (focused) CloudTvRed else Color.White,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.action_watch_live),
            style = AppText.captionMedium.copy(fontWeight = FontWeight.Bold),
            color = if (focused) CloudTvRed else Color.White,
            maxLines = 1,
        )
    }
}
