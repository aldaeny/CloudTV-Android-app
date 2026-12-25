package co.cloudtv.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import co.cloudtv.app.R
import co.cloudtv.app.data.CatalogState
import co.cloudtv.app.data.Channel
import co.cloudtv.app.util.formatCount
import co.cloudtv.app.util.gridColumnsForWidthDp

@Composable
fun FavoritesScreen(
    state: AppUiState,
    onPlayChannel: (Channel) -> Unit,
    onToggleFavorite: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val catalog = (state.catalog as? CatalogState.Ready)?.catalog
    val favorites = remember(catalog, state.favorites) {
        catalog?.channels?.filter { it.id in state.favorites }.orEmpty()
    }
    val columns = gridColumnsForWidthDp(LocalConfiguration.current.screenWidthDp)

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        ScreenTitle(
            title = stringResource(R.string.favorites_title),
            subtitle = if (favorites.isNotEmpty()) {
                if (favorites.size == 1) {
                    stringResource(R.string.favorites_count_one, formatCount(favorites.size))
                } else {
                    stringResource(R.string.favorites_count, formatCount(favorites.size))
                }
            } else {
                null
            },
        )
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            if (favorites.isEmpty()) {
                EmptyState(
                    icon = Icons.Default.FavoriteBorder,
                    title = stringResource(R.string.favorites_empty_title),
                    message = stringResource(R.string.favorites_empty_message),
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(favorites, key = { it.id }) { channel ->
                        ChannelCard(
                            channel = channel,
                            selected = channel.id == state.lastPlayedChannelId,
                            favorite = true,
                            showQuality = state.settings.showQualityBadges,
                            unavailableText = stringResource(R.string.channel_unavailable),
                            onClick = { if (channel.isPlayable) onPlayChannel(channel) },
                            onToggleFavorite = { onToggleFavorite(channel.id) },
                        )
                    }
                }
            }
        }
    }
}
