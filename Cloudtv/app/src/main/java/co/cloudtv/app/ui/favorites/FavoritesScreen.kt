package co.cloudtv.app.ui.favorites

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.cloudtv.app.AppContainer
import co.cloudtv.app.R
import co.cloudtv.app.data.source.ChannelsCatalog
import co.cloudtv.app.ui.components.CloudChannelCard
import co.cloudtv.app.ui.components.CloudEmptyState
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudDimensions
import co.cloudtv.app.ui.theme.CloudTypography
import co.cloudtv.app.util.Layout

/** Favorites persisted through DataStore, presented with the same channel cards. */
@Composable
fun FavoritesScreen(
    container: AppContainer,
    onOpenChannel: (String) -> Unit,
) {
    val favoriteIds by container.favorites.ids.collectAsStateWithLifecycle()
    val allChannels by ChannelsCatalog.channelsState.collectAsStateWithLifecycle()
    val favoriteChannels = allChannels.filter { favoriteIds.contains(it.id) }
    val columns = Layout.gridColumns(LocalConfiguration.current.screenWidthDp)

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = Modifier
            .fillMaxSize()
            .background(CloudColors.ScreenBackground)
            .statusBarsPadding()
            .testTag("favorites_grid"),
        contentPadding = PaddingValues(
            start = CloudDimensions.screenPaddingH,
            end = CloudDimensions.screenPaddingH,
            top = CloudDimensions.spaceL,
            bottom = CloudDimensions.spaceL,
        ),
        horizontalArrangement = Arrangement.spacedBy(CloudDimensions.gridGap),
        verticalArrangement = Arrangement.spacedBy(CloudDimensions.gridGap),
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Text(
                    text = stringResource(R.string.favorites_title),
                    style = CloudTypography.displayTitle,
                    color = CloudColors.TextPrimary,
                )
                Spacer(Modifier.height(CloudDimensions.spaceM))
            }
        }
        items(favoriteChannels, key = { it.id }) { channel ->
            CloudChannelCard(
                channel = channel,
                selected = false,
                onClick = { onOpenChannel(channel.id) },
            )
        }
        if (favoriteChannels.isEmpty()) {
            item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                CloudEmptyState(text = stringResource(R.string.favorites_empty))
            }
        }
    }
}
