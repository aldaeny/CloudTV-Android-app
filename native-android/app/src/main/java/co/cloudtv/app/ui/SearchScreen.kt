package co.cloudtv.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import co.cloudtv.app.R
import co.cloudtv.app.data.Catalog
import co.cloudtv.app.data.Channel
import co.cloudtv.app.data.filterChannels
import co.cloudtv.app.ui.components.ChannelCard
import co.cloudtv.app.ui.components.CloudTvIconButton
import co.cloudtv.app.ui.components.EmptyState
import co.cloudtv.app.ui.mobile.CatalogStatusView
import co.cloudtv.app.ui.theme.CloudTvColors
import kotlinx.coroutines.delay

@Composable
fun SearchScreen(
    catalogState: CatalogUiState,
    favorites: Set<String>,
    isTv: Boolean,
    onClose: () -> Unit,
    onPlay: (Channel) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onRetry: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        delay(180)
        runCatching { focusRequester.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CloudTvColors.Background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(horizontal = if (isTv) 36.dp else 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CloudTvIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                onClick = onClose,
                tint = CloudTvColors.TextPrimary,
                size = if (isTv) 52.dp else 44.dp,
            )
            Box(Modifier.size(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                placeholder = {
                    Text(
                        text = stringResource(R.string.search_hint),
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

        when (catalogState) {
            is CatalogUiState.Loading,
            is CatalogUiState.Error -> CatalogStatusView(
                state = catalogState,
                onRetry = onRetry,
                isTv = isTv,
            )

            is CatalogUiState.Ready -> SearchResults(
                catalog = catalogState.catalog,
                favorites = favorites,
                query = query,
                isTv = isTv,
                onPlay = { channel ->
                    keyboard?.hide()
                    onPlay(channel)
                },
                onToggleFavorite = onToggleFavorite,
            )
        }
    }
}

@Composable
private fun SearchResults(
    catalog: Catalog,
    favorites: Set<String>,
    query: String,
    isTv: Boolean,
    onPlay: (Channel) -> Unit,
    onToggleFavorite: (String) -> Unit,
) {
    val results = remember(catalog.channels, query) {
        filterChannels(channels = catalog.channels, query = query)
    }
    if (query.isBlank()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 80.dp),
            contentAlignment = Alignment.Center,
        ) {
            EmptyState(
                title = stringResource(R.string.search_title),
                message = stringResource(R.string.search_empty_prompt),
            )
        }
        return
    }
    if (results.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 80.dp),
            contentAlignment = Alignment.Center,
        ) {
            EmptyState(
                title = stringResource(R.string.search_no_results, query.trim()),
                message = stringResource(R.string.search_no_results_hint),
            )
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = if (isTv) 32.dp else 76.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(results, key = { it.id }) { channel ->
            ChannelCard(
                channel = channel,
                isFavorite = channel.id in favorites,
                onClick = { if (channel.isPlayable) onPlay(channel) },
                onToggleFavorite = { onToggleFavorite(channel.id) },
            )
        }
    }
}
