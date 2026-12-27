package co.cloudtv.app.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.cloudtv.app.AppContainer
import co.cloudtv.app.R
import co.cloudtv.app.data.source.ChannelsCatalog
import co.cloudtv.app.data.source.SearchFilter
import co.cloudtv.app.ui.components.CloudChannelCard
import co.cloudtv.app.ui.components.CloudEmptyState
import co.cloudtv.app.ui.components.CloudSearchField
import co.cloudtv.app.ui.components.channelCountLabel
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudDimensions
import co.cloudtv.app.ui.theme.CloudTypography
import co.cloudtv.app.util.Layout

/** Global search: channel and section names, Arabic and English, case-insensitive. */
@Composable
fun SearchScreen(
    container: AppContainer,
    onOpenChannel: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val allChannels by ChannelsCatalog.channelsState.collectAsStateWithLifecycle()
    val results = SearchFilter.filter(allChannels, query)
    val columns = Layout.gridColumns(LocalConfiguration.current.screenWidthDp)

    Column(
        Modifier
            .fillMaxSize()
            .background(CloudColors.ScreenBackground)
            .statusBarsPadding(),
    ) {
        Box(
            Modifier.padding(
                start = CloudDimensions.screenPaddingH,
                end = CloudDimensions.screenPaddingH,
                top = CloudDimensions.spaceL,
            ),
        ) {
            CloudSearchField(
                value = query,
                onValueChange = { query = it },
                testTag = "global_search",
            )
        }
        Spacer(Modifier.height(CloudDimensions.spaceM))
        Text(
            text = channelCountLabel(results.size),
            style = CloudTypography.count,
            color = CloudColors.TextTertiary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CloudDimensions.screenPaddingH),
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = CloudDimensions.spaceM)
                .testTag("search_results"),
            contentPadding = PaddingValues(
                start = CloudDimensions.screenPaddingH,
                end = CloudDimensions.screenPaddingH,
                bottom = CloudDimensions.spaceL,
            ),
            horizontalArrangement = Arrangement.spacedBy(CloudDimensions.gridGap),
            verticalArrangement = Arrangement.spacedBy(CloudDimensions.gridGap),
        ) {
            items(results, key = { it.id }) { channel ->
                CloudChannelCard(
                    channel = channel,
                    selected = false,
                    onClick = { onOpenChannel(channel.id) },
                )
            }
            if (results.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    CloudEmptyState(text = stringResource(R.string.search_no_results))
                }
            }
        }
    }
}
