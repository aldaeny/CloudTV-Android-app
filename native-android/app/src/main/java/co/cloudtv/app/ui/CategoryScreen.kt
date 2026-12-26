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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import co.cloudtv.app.R
import co.cloudtv.app.data.CatalogState
import co.cloudtv.app.data.Channel
import co.cloudtv.app.ui.theme.AppText
import co.cloudtv.app.ui.theme.CloudTvCardPurple
import co.cloudtv.app.ui.theme.CloudTvCardPurpleDeep
import co.cloudtv.app.ui.theme.CloudTvRed
import co.cloudtv.app.ui.theme.LocalIsTv
import co.cloudtv.app.util.gridColumnsForWidthDp
import kotlinx.coroutines.delay

/**
 * The channel screen of the reference design: an embedded live player for the selected
 * channel on top, the current-channel action row, the search field and the two-column
 * channel grid. Selecting a channel plays it in the embedded player and keeps the grid
 * visible; the fullscreen button opens the fullscreen player activity.
 */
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
        // Embedded player for the selected channel.
        EmbeddedLivePlayer(
            channel = selectedChannel,
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )

        // Current-channel row: favorite, name, fullscreen, next channel.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FavoriteButton(
                favorite = selectedChannel != null && selectedChannel.id in state.favorites,
                channelName = selectedChannel?.name ?: "",
                onToggle = { selectedChannel?.let { onToggleFavorite(it.id) } },
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = selectedChannel?.name ?: categoryName,
                style = AppText.title3.copy(fontSize = 19.sp),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            PlayerCircleAction(
                icon = Icons.Default.Fullscreen,
                contentDescription = stringResource(R.string.cd_open_fullscreen),
                onClick = { selectedChannel?.let(onPlay) },
                size = 40.dp,
            )
            Spacer(Modifier.width(8.dp))
            PlayerCircleAction(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(R.string.cd_next_channel),
                onClick = {
                    val playable = allChannels.filter { it.isPlayable }
                    if (playable.size > 1 && selectedChannel != null) {
                        val index = playable.indexOfFirst { it.id == selectedChannel.id }
                        if (index >= 0) {
                            localSelectedId = playable[(index + 1) % playable.size].id
                        }
                    }
                },
                size = 40.dp,
            )
        }

        Spacer(Modifier.height(10.dp))
        SearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = stringResource(R.string.category_search_channels_hint),
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f)) {
            val widthDp = maxWidth.value.toInt()
            val columns = gridColumnsForWidthDp(widthDp)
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
            } else if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyState(
                        icon = Icons.Default.SearchOff,
                        title = stringResource(R.string.category_search_empty_title),
                        message = stringResource(R.string.category_search_empty_message, query.trim()),
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(filtered, key = { it.id }) { channel ->
                        val isSelected = selectedChannel?.id == channel.id
                        ChannelTile(
                            channel = channel,
                            selected = isSelected,
                            unavailableText = stringResource(R.string.channel_unavailable),
                            noInfoText = stringResource(R.string.channel_no_info),
                            onClick = { localSelectedId = channel.id },
                            modifier = if (isTv && isSelected) Modifier.focusRequester(selectedFocus) else Modifier,
                            onFocusChanged = { focused ->
                                if (isSelected) selectedFocused = focused
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteButton(
    favorite: Boolean,
    channelName: String,
    onToggle: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier = Modifier
            .size(40.dp)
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
                onClick = onToggle,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
            contentDescription = stringResource(
                if (favorite) R.string.cd_favorite_remove else R.string.cd_favorite_add,
                channelName,
            ),
            tint = if (favorite) CloudTvRed else MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun PlayerCircleAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    size: Dp,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier = Modifier
            .size(size)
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
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * Reference-screen channel tile: dark purple card with the channel logo on one side and
 * the channel name with its metadata line on the other. The selected channel keeps a clear
 * red highlight.
 */
@Composable
private fun ChannelTile(
    channel: Channel,
    selected: Boolean,
    unavailableText: String,
    noInfoText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocusChanged: (Boolean) -> Unit = {},
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(16.dp)
    val borderColor = when {
        focused -> CloudTvRed
        selected -> CloudTvRed.copy(alpha = 0.85f)
        else -> Color.White.copy(alpha = 0.14f)
    }
    Box(
        modifier = modifier
            .onFocusChanged { onFocusChanged(it.isFocused) }
            .aspectRatio(1.7f)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        if (selected) Color(0xFF3A1630) else CloudTvCardPurple,
                        if (selected) Color(0xFF200B1A) else CloudTvCardPurpleDeep,
                    )
                )
            )
            .border(
                width = if (focused || selected) 2.dp else 1.dp,
                color = borderColor,
                shape = shape,
            )
            .semantics { this.selected = selected }
            .cardClickable(interaction, onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = AppText.rowTitle.copy(fontSize = 13.sp, lineHeight = 17.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(5.dp))
                if (!channel.isPlayable) {
                    QualityBadge(unavailableText, unavailable = true)
                } else {
                    Text(
                        text = noInfoText,
                        style = AppText.caption2,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            ChannelLogo(
                logoUrl = channel.logoUrl,
                name = channel.name,
                modifier = Modifier.size(56.dp),
                shape = RoundedCornerShape(12.dp),
                logoPadding = 5.dp,
                fallbackStyle = AppText.rowTitle,
                backgroundColor = Color(0xFF231527),
            )
        }
    }
}
