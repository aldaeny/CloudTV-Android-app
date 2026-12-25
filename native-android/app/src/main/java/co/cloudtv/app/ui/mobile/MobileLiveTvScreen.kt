package co.cloudtv.app.ui.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.cloudtv.app.R
import co.cloudtv.app.data.Catalog
import co.cloudtv.app.data.Channel
import co.cloudtv.app.data.filterChannels
import co.cloudtv.app.ui.components.ChannelCard
import co.cloudtv.app.ui.components.CloudTvIconButton
import co.cloudtv.app.ui.components.EmptyState
import co.cloudtv.app.ui.components.categoryLabel
import co.cloudtv.app.ui.theme.CloudTvColors

@Composable
fun MobileLiveTvScreen(
    catalog: Catalog,
    favorites: Set<String>,
    liveCategory: String?,
    onLiveCategoryChange: (String?) -> Unit,
    favoritesOnly: Boolean,
    onFavoritesOnlyChange: (Boolean) -> Unit,
    onPlay: (Channel) -> Unit,
    onToggleFavorite: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(catalog.categories, liveCategory) {
        if (liveCategory != null && catalog.categories.none { it.name.equals(liveCategory, ignoreCase = true) }) {
            onLiveCategoryChange(null)
        }
    }

    val filtered = remember(catalog.channels, liveCategory, favorites, favoritesOnly, query) {
        filterChannels(
            channels = catalog.channels,
            category = liveCategory,
            favorites = favorites,
            favoritesOnly = favoritesOnly,
            query = query,
        )
    }
    val favoriteCount = remember(catalog.channels, favorites) {
        catalog.channels.count { it.id in favorites }
    }
    val activeFilters = query.isNotBlank() || liveCategory != null || favoritesOnly
    val totalCount = catalog.channels.size

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 330.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Text(
                    text = stringResource(R.string.live_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = CloudTvColors.TextPrimary,
                )
                Box(Modifier.size(4.dp))
                Text(
                    text = if (totalCount == 1) {
                        stringResource(R.string.live_subtitle_channels_one, totalCount)
                    } else {
                        stringResource(R.string.live_subtitle_channels, totalCount)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = CloudTvColors.TextTertiary,
                )
                Box(Modifier.size(14.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.live_search_placeholder),
                            color = CloudTvColors.TextTertiary,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = CloudTvColors.TextTertiary,
                            modifier = Modifier.size(21.dp),
                        )
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            CloudTvIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_clear),
                                onClick = { query = "" },
                                tint = CloudTvColors.TextSecondary,
                                size = 40.dp,
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = CloudTvColors.TextPrimary,
                        unfocusedTextColor = CloudTvColors.TextPrimary,
                        cursorColor = CloudTvColors.Red,
                        focusedBorderColor = CloudTvColors.Red.copy(alpha = 0.75f),
                        unfocusedBorderColor = CloudTvColors.Border,
                        focusedContainerColor = CloudTvColors.Surface,
                        unfocusedContainerColor = CloudTvColors.Surface,
                    ),
                )
            }
        }

        item(key = "filters", span = { GridItemSpan(maxLineSpan) }) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "all") {
                    LiveFilterChip(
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
                    LiveFilterChip(
                        label = stringResource(R.string.live_filter_favorites),
                        count = favoriteCount,
                        selected = favoritesOnly,
                        onClick = { onFavoritesOnlyChange(!favoritesOnly) },
                        leadingFavorite = true,
                    )
                }
                catalog.categories.forEach { category ->
                    item(key = "category-${category.name}") {
                        LiveFilterChip(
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
        }

        if (filtered.isEmpty()) {
            item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                val favoritesEmpty = favoritesOnly && favoriteCount == 0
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
                            query = ""
                            onLiveCategoryChange(null)
                            onFavoritesOnlyChange(false)
                        }
                    } else {
                        null
                    },
                )
            }
        } else {
            items(filtered, key = { it.id }) { channel ->
                ChannelCard(
                    channel = channel,
                    isFavorite = channel.id in favorites,
                    onClick = { if (channel.isPlayable) onPlay(channel) },
                    onToggleFavorite = { onToggleFavorite(channel.id) },
                )
            }
        }
    }
}

@Composable
fun LiveFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int? = null,
    leadingFavorite: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(if (selected) CloudTvColors.Red else CloudTvColors.Surface)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = when {
                    focused -> Color.White
                    selected -> CloudTvColors.Red
                    else -> CloudTvColors.Border
                },
                shape = shape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics { this.selected = selected }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingFavorite) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = if (selected) Color.White else CloudTvColors.TextSecondary,
                modifier = Modifier.size(14.dp),
            )
            Box(Modifier.size(5.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) Color.White else CloudTvColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (count != null) {
            Box(Modifier.size(6.dp))
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) Color.White.copy(alpha = 0.82f) else CloudTvColors.TextTertiary,
                maxLines = 1,
            )
        }
    }
}
