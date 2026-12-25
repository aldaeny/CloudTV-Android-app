package co.cloudtv.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.cloudtv.app.R
import co.cloudtv.app.data.CatalogPolicy
import co.cloudtv.app.data.Category
import co.cloudtv.app.data.LibraryCache
import co.cloudtv.app.data.LibraryState
import co.cloudtv.app.data.LiveChannel
import co.cloudtv.app.data.SearchFilter
import co.cloudtv.app.ui.theme.AccentOrange
import co.cloudtv.app.ui.theme.AppText

@Composable
fun SearchScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    onOpenCategory: (Category) -> Unit,
    onOpenGuide: (LiveChannel) -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(SearchFilter.ALL) }
    val cache = (state.library as? LibraryState.Ready)?.cache

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTitle(title = stringResource(R.string.search_title))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AccentOrange,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                cursorColor = AccentOrange,
                focusedTextColor = MaterialTheme.colorScheme.onBackground,
                unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChipPill(stringResource(R.string.search_filter_all), filter == SearchFilter.ALL, { filter = SearchFilter.ALL })
            FilterChipPill(stringResource(R.string.search_filter_live), filter == SearchFilter.LIVE, { filter = SearchFilter.LIVE })
            FilterChipPill(stringResource(R.string.search_filter_categories), filter == SearchFilter.CATEGORIES, { filter = SearchFilter.CATEGORIES })
        }
        if (cache == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                LoadingState(title = stringResource(R.string.common_loading), subtitle = "")
            }
            return@Column
        }
        val results = remember(query, filter, cache, state.prefs) {
            CatalogPolicy.searchWithPrefs(cache, query, filter, state.prefs)
        }
        val activeChannels = remember(results.channels, state.settings.showCurrentProgramme, state.settings.epgEnabled, state.settings.powerSaving) {
            if (state.settings.showCurrentProgramme && state.settings.epgEnabled && !state.settings.powerSaving) results.channels else emptyList()
        }
        LaunchedEffect(activeChannels) { viewModel.loadProgrammeNames(activeChannels) }
        val showProgramme = state.settings.showCurrentProgramme && state.settings.epgEnabled && !state.settings.powerSaving

        when {
            query.isBlank() -> EmptyState(
                icon = Icons.Default.Search,
                title = stringResource(R.string.search_empty_title),
                message = stringResource(R.string.search_empty_message),
                modifier = Modifier.fillMaxSize(),
            )
            results.totalCount == 0 -> EmptyState(
                icon = Icons.Default.Search,
                title = stringResource(R.string.search_no_results_title),
                message = stringResource(R.string.search_no_results_message, query.trim()),
                modifier = Modifier.fillMaxSize(),
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp),
            ) {
                if (results.categories.isNotEmpty()) {
                    item { SectionHeader(title = stringResource(R.string.search_section_categories)) }
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(results.categories, key = { "cat-${it.id}" }) { category ->
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surface)
                                        .clickable { onOpenCategory(category) }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Default.Tv, contentDescription = null, tint = AccentOrange, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = category.name,
                                        style = AppText.rowTitle,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(start = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                if (results.channels.isNotEmpty()) {
                    item { SectionHeader(title = stringResource(R.string.search_section_live, results.channels.size)) }
                    items(results.channels, key = { "ch-${it.id}" }) { channel ->
                        Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp)) {
                            val secondary = if (showProgramme) {
                                state.programmeNames[channel.id]?.takeIf { it.isNotBlank() }
                                    ?: stringResource(R.string.channels_secondary_live)
                            } else stringResource(R.string.channels_secondary_live)
                            ChannelRow(
                                channel = channel,
                                secondaryText = secondary,
                                showNumber = state.settings.showChannelNumbers,
                                showGuideButton = state.settings.epgEnabled,
                                isFavorite = state.prefs.favorites.any { it.id == channel.id },
                                onClick = { launchLive(context, channel) },
                                onGuide = { onOpenGuide(channel) },
                                onToggleFavorite = { viewModel.toggleFavorite(channel) },
                            )
                        }
                    }
                }
            }
        }
    }
}
