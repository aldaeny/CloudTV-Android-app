package co.cloudtv.app.ui.channels

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.cloudtv.app.AppContainer
import co.cloudtv.app.R
import co.cloudtv.app.data.CatalogLoad
import co.cloudtv.app.data.model.Channel
import co.cloudtv.app.data.source.ChannelsCatalog
import co.cloudtv.app.data.source.SearchFilter
import co.cloudtv.app.player.FullscreenPlayerActivity
import co.cloudtv.app.player.PlaybackStatus
import co.cloudtv.app.ui.components.CloudCatalogErrorBanner
import co.cloudtv.app.ui.components.CloudChannelCard
import co.cloudtv.app.ui.components.CloudEmptyState
import co.cloudtv.app.ui.components.CloudErrorState
import co.cloudtv.app.ui.components.CloudFavoriteButton
import co.cloudtv.app.ui.components.CloudIconButton
import co.cloudtv.app.ui.components.CloudLoadingState
import co.cloudtv.app.ui.components.CloudPlayerSurface
import co.cloudtv.app.ui.components.CloudSearchField
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudDimensions
import co.cloudtv.app.ui.theme.CloudShapes
import co.cloudtv.app.ui.theme.CloudTypography
import co.cloudtv.app.ui.theme.OnCloudDark
import co.cloudtv.app.util.Layout

/**
 * Reference image 3: the Live screen with the embedded player on top, the current channel
 * row (favorite, fullscreen, next), the channel search field and the two-column adaptive
 * channel grid. Channels come from the CLOUDTV CMS (collected from ChannelsCatalog), and
 * a CMS failure is reported inline while the working catalog stays visible.
 */
@Composable
fun LiveScreen(
    container: AppContainer,
    initialCategoryId: String?,
    initialChannelId: String?,
    seed: Int,
) {
    val context = LocalContext.current
    val manager = container.playerManager
    val playerState by manager.state.collectAsStateWithLifecycle()
    val favorites by container.favorites.ids.collectAsStateWithLifecycle()
    val allChannels by ChannelsCatalog.channelsState.collectAsStateWithLifecycle()
    val catalogLoad by container.catalog.load.collectAsStateWithLifecycle()
    val reachableIds by container.channelHealth.reachable.collectAsStateWithLifecycle()
    val unreachableIds by container.channelHealth.unreachable.collectAsStateWithLifecycle()

    // Probe every stream URL in the background whenever the catalog changes, so dead
    // sources can be labelled and skipped instead of showing a black player.
    LaunchedEffect(allChannels) {
        if (allChannels.isNotEmpty()) container.channelHealth.probe(allChannels)
    }

    var query by remember { mutableStateOf("") }
    var selectedCategoryId by remember(seed) { mutableStateOf(initialCategoryId) }
    var selectedChannelId by remember(seed) {
        mutableStateOf(
            initialChannelId
                ?: initialCategoryId?.let { ChannelsCatalog.categoryById(it) }
                    ?.channels?.firstOrNull()?.id
                ?: ChannelsCatalog.channelById(container.lastWatched.channelId.value.orEmpty())?.id
                ?: ChannelsCatalog.channels.firstOrNull()?.id,
        )
    }
    // Tapping a channel card is an explicit choice; only the automatic pick may move on its
    // own when its source turns out to be dead.
    var userPicked by remember(seed) { mutableStateOf(false) }

    val selectedCategory = selectedCategoryId?.let { ChannelsCatalog.categoryById(it) }
    val selectedChannel: Channel? =
        selectedChannelId?.let { ChannelsCatalog.channelById(it) }
            ?: selectedCategory?.channels?.firstOrNull()
            ?: allChannels.firstOrNull()

    // Entering Live from the bottom bar auto-selects the first channel whose source is
    // actually reachable, so the tab never opens straight onto a black player. Explicit
    // picks (Home, search, a card tap) are respected as they are.
    LaunchedEffect(reachableIds, unreachableIds, selectedChannelId, userPicked) {
        if (userPicked || initialChannelId != null || initialCategoryId != null) return@LaunchedEffect
        val current = selectedChannelId ?: return@LaunchedEffect
        if (current !in unreachableIds) return@LaunchedEffect
        val fallback = allChannels.firstOrNull { it.streamUrl.isNotBlank() && it.id in reachableIds }
            ?: return@LaunchedEffect
        selectedChannelId = fallback.id
    }

    LaunchedEffect(selectedChannel?.id) {
        selectedChannel?.let { channel ->
            manager.play(channel)
            container.lastWatched.set(channel.id)
        }
    }

    // Leaving the Live screen (tab change, Back, any navigation away) stops the stream at
    // once — no audio or video may keep playing in the background.
    DisposableEffect(Unit) {
        onDispose { manager.stop() }
    }

    val channelsInCategory = selectedCategory?.channels ?: allChannels
    val visibleChannels = SearchFilter.filter(channelsInCategory, query)
    val columns = Layout.gridColumns(LocalConfiguration.current.screenWidthDp)

    Column(
        Modifier
            .fillMaxSize()
            .background(CloudColors.ScreenBackground)
            .statusBarsPadding(),
    ) {
        // ---- Embedded player (always the shared app player, real HLS, useController=false)
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = CloudDimensions.screenPaddingH)
                .padding(top = CloudDimensions.spaceM)
                .aspectRatio(16f / 9f)
                .clip(CloudShapes.player)
                .testTag("embedded_player"),
        ) {
            CloudPlayerSurface(
                manager = manager,
                displayMode = playerState.displayMode,
                modifier = Modifier.fillMaxSize(),
            )
            // Tap toggles play/pause without opening the default ExoPlayer controller.
            Box(
                Modifier
                    .matchParentSize()
                    .pointerInput(Unit) { detectTapGestures { manager.togglePlayPause() } },
            )
            // Loading, buffering and error overlays sit on the black player, so they use
            // the dark palette in both app themes (white text on the dark scrim).
            val sourceHost = remember(playerState.channel?.streamUrl) {
                playerState.channel?.streamUrl
                    ?.takeIf { it.isNotBlank() }
                    ?.let { url -> runCatching { android.net.Uri.parse(url).host }.getOrNull() }
            }
            val sourceDetail = sourceHost?.let { stringResource(R.string.error_source, it) }
            OnCloudDark {
                when {
                    // Any failure ends on a clear, classified message with Retry — never on
                    // a silent black player.
                    playerState.status == PlaybackStatus.ERROR -> Box(
                        Modifier
                            .fillMaxSize()
                            .background(CloudColors.PlayerOverlayTop)
                            .testTag("embedded_error"),
                    ) {
                        CloudErrorState(
                            message = playerState.errorKind?.let { stringResource(it.messageRes) }
                                ?: stringResource(R.string.error_playback),
                            onRetry = { manager.retry() },
                            detail = sourceDetail,
                        )
                    }
                    // Until the first video frame is actually rendered (loading, buffering or
                    // READY with nothing on screen yet) the player always shows its state.
                    playerState.channel != null && !playerState.hasVideoFrame -> CloudLoadingState(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(CloudColors.PlayerOverlayTop),
                        text = if (playerState.autoRetrying) {
                            stringResource(R.string.error_retrying)
                        } else {
                            stringResource(R.string.loading_stream)
                        },
                        detail = sourceDetail,
                    )
                }
            }
        }

        // ---- Current channel row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = CloudDimensions.screenPaddingH,
                    vertical = CloudDimensions.spaceM,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CloudFavoriteButton(
                isFavorite = favorites.contains(selectedChannel?.id),
                onToggle = { selectedChannel?.let { container.favorites.toggle(it.id) } },
            )
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = CloudDimensions.spaceM),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(
                        R.string.section_channel_count,
                        selectedChannel?.category.orEmpty(),
                        channelsInCategory.size.toString(),
                    ),
                    style = CloudTypography.count,
                    color = CloudColors.TextTertiary,
                )
                Crossfade(
                    targetState = selectedChannel?.name.orEmpty(),
                    label = "channel_name",
                ) { name ->
                    Text(
                        text = name,
                        style = CloudTypography.displayTitle,
                        color = CloudColors.TextPrimary,
                        maxLines = 1,
                    )
                }
            }
            CloudIconButton(
                icon = Icons.Rounded.Fullscreen,
                contentDescription = stringResource(R.string.a11y_fullscreen),
                onClick = {
                    selectedChannel?.let {
                        context.startActivity(FullscreenPlayerActivity.intent(context, it.id))
                    }
                },
                size = 44.dp,
                testTag = "open_fullscreen",
            )
            Spacer(Modifier.width(CloudDimensions.spaceS))
            CloudIconButton(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.a11y_next),
                onClick = {
                    selectedChannel?.let {
                        selectedChannelId = ChannelsCatalog.nextChannel(it.id).id
                    }
                },
                size = 44.dp,
                testTag = "next_channel",
            )
        }

        // ---- Search field
        Box(
            Modifier.padding(
                horizontal = CloudDimensions.screenPaddingH,
                vertical = CloudDimensions.spaceS,
            ),
        ) {
            CloudSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.search_hint_channel),
                testTag = "channel_search",
            )
        }

        // ---- Channel grid
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("channel_grid"),
            contentPadding = PaddingValues(
                start = CloudDimensions.screenPaddingH,
                end = CloudDimensions.screenPaddingH,
                bottom = CloudDimensions.spaceL,
            ),
            horizontalArrangement = Arrangement.spacedBy(CloudDimensions.gridGap),
            verticalArrangement = Arrangement.spacedBy(CloudDimensions.gridGap),
        ) {
            val load = catalogLoad
            if (load is CatalogLoad.Error) {
                item(key = "catalog_error", span = { GridItemSpan(maxLineSpan) }) {
                    CloudCatalogErrorBanner(
                        kind = load.kind,
                        onRetry = { container.catalog.refresh() },
                    )
                }
            }
            items(visibleChannels, key = { it.id }) { channel ->
                CloudChannelCard(
                    channel = channel,
                    selected = channel.id == selectedChannel?.id,
                    unavailable = channel.streamUrl.isNotBlank() && channel.id in unreachableIds,
                    onClick = {
                        userPicked = true
                        selectedChannelId = channel.id
                    },
                )
            }
            if (visibleChannels.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    CloudEmptyState(text = stringResource(R.string.search_no_results))
                }
            }
        }
    }
}
