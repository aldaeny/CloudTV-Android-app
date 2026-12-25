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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import co.cloudtv.app.R
import co.cloudtv.app.data.CatalogState
import co.cloudtv.app.data.Channel
import co.cloudtv.app.ui.theme.AppText
import co.cloudtv.app.util.formatCount

@Composable
fun SearchScreen(
    state: AppUiState,
    onPlayChannel: (Channel) -> Unit,
    onToggleFavorite: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val catalog = (state.catalog as? CatalogState.Ready)?.catalog
    val results = remember(catalog, query) { catalog?.searchChannels(query).orEmpty() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        ScreenTitle(title = stringResource(R.string.search_title))
        Spacer(Modifier.height(14.dp))
        SearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = stringResource(R.string.search_hint),
        )
        Spacer(Modifier.height(12.dp))
        when {
            catalog == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                LoadingState()
            }
            query.isBlank() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                EmptyState(
                    icon = Icons.Default.Search,
                    title = stringResource(R.string.search_empty_prompt),
                )
            }
            results.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                EmptyState(
                    icon = Icons.Default.SearchOff,
                    title = stringResource(R.string.search_no_results_title),
                    message = stringResource(R.string.search_no_results_message, query.trim()),
                )
            }
            else -> Column(modifier = Modifier.fillMaxSize()) {
                Text(
                    text = if (results.size == 1) {
                        stringResource(R.string.search_results_count_one, formatCount(results.size))
                    } else {
                        stringResource(R.string.search_results_count, formatCount(results.size))
                    },
                    style = AppText.footnote,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(results, key = { it.id }) { channel ->
                        ChannelRow(
                            channel = channel,
                            favorite = channel.id in state.favorites,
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
