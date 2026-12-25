package co.cloudtv.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.cloudtv.app.R
import co.cloudtv.app.data.LibraryCache
import co.cloudtv.app.data.LibraryState
import co.cloudtv.app.data.LiveChannel
import co.cloudtv.app.data.RecentChannel
import co.cloudtv.app.ui.theme.AccentOrange
import co.cloudtv.app.ui.theme.AppText
import co.cloudtv.app.util.formatRelativeTime

@Composable
fun LibraryScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    initialTab: Int = 0,
) {
    val context = LocalContext.current
    var tab by remember(initialTab) { mutableStateOf(initialTab) }
    var confirmClear by remember { mutableStateOf(false) }
    val cache = (state.library as? LibraryState.Ready)?.cache
    val channelById = remember(cache?.channels) { cache?.channels.orEmpty().associateBy { it.id } }
    val showClear = tab == 1 && state.prefs.history.isNotEmpty()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.library_title),
                style = AppText.screenTitle,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            if (showClear) {
                TextButton(onClick = { confirmClear = true }) {
                    Text(stringResource(R.string.library_history_clear), style = AppText.body, color = AccentOrange)
                }
            }
        }
        SegmentedControl(
            options = listOf(stringResource(R.string.library_favourites), stringResource(R.string.library_history)),
            selectedIndex = tab,
            onSelect = { tab = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
        )
        if (tab == 0) {
            val favourites = state.prefs.favorites
            if (favourites.isEmpty()) {
                EmptyState(
                    icon = Icons.Default.FavoriteBorder,
                    title = stringResource(R.string.library_favourites_empty),
                    message = stringResource(R.string.library_favourites_empty_message),
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                val channels = favourites.map { favorite ->
                    channelById[favorite.id] ?: LiveChannel(
                        id = favorite.id,
                        name = favorite.name,
                        icon = favorite.image,
                    )
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 104.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    gridItems(channels, key = { it.id }) { channel ->
                        ChannelTile(
                            channel = channel,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { launchLive(context, channel) },
                            onLongClick = { viewModel.removeFavorite(channel.id) },
                        )
                    }
                }
            }
        } else {
            val history = state.prefs.history.sortedByDescending { it.watchedAt }
            if (history.isEmpty()) {
                EmptyState(
                    icon = Icons.Default.History,
                    title = stringResource(R.string.library_history_empty),
                    message = stringResource(R.string.library_history_empty_message),
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(history, key = { it.id }) { entry ->
                        val channel = channelById[entry.id] ?: LiveChannel(id = entry.id, name = entry.name, icon = entry.image)
                        HistoryRow(
                            entry = entry,
                            channel = channel,
                            onClick = { launchLive(context, channel) },
                            onRemove = { viewModel.removeHistory(entry.id) },
                        )
                    }
                }
            }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.library_history_clear_title)) },
            text = { Text(stringResource(R.string.library_history_clear_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    viewModel.clearHistory()
                }) { Text(stringResource(R.string.library_history_clear), color = AccentOrange) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HistoryRow(
    entry: RecentChannel,
    channel: LiveChannel,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface)
                .combinedClickable(onClick = onClick, onLongClick = { menuOpen = true })
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(108.dp)
                    .height(60.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                ChannelLogo(url = channel.icon, initials = channel.initials, size = 40.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = AppText.rowTitle,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.library_history_live),
                    style = AppText.caption2,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = formatRelativeTime(context, entry.watchedAt),
                    style = AppText.caption2,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                Icons.Default.PlayCircle,
                contentDescription = stringResource(R.string.channels_menu_play),
                tint = AccentOrange,
                modifier = Modifier.size(28.dp),
            )
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.channels_menu_play), style = AppText.body) },
                leadingIcon = { Icon(Icons.Default.PlayCircle, contentDescription = null) },
                onClick = {
                    menuOpen = false
                    onClick()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.library_history_remove), style = AppText.body) },
                onClick = {
                    menuOpen = false
                    onRemove()
                },
            )
        }
    }
}
