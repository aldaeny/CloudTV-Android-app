package co.cloudtv.app.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import co.cloudtv.app.AppContainer
import co.cloudtv.app.data.Channel
import co.cloudtv.app.ui.mobile.MobileShell
import co.cloudtv.app.ui.player.PlayerScreen
import co.cloudtv.app.ui.theme.CloudTvColors
import co.cloudtv.app.ui.tv.TvShell
import kotlinx.coroutines.flow.StateFlow

@Composable
fun CloudTvRoot(
    container: AppContainer,
    isTv: Boolean,
    startTab: AppTab?,
    debugStartChannelName: String?,
    keepPlayerControls: Boolean = false,
    pendingChannelId: StateFlow<String?>,
    onPendingChannelConsumed: () -> Unit,
    onRecreateForLanguage: () -> Unit,
    onImmersiveChange: (Boolean) -> Unit,
) {
    val viewModelFactory = remember(container) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                CatalogViewModel(
                    repository = container.repository,
                    localStore = container.localStore,
                    networkMonitor = container.networkMonitor,
                ) as T
        }
    }
    val viewModel: CatalogViewModel = viewModel(factory = viewModelFactory)
    val catalogState by viewModel.state.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val pendingChannel by pendingChannelId.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var selectedTab by rememberSaveable { mutableStateOf(startTab ?: AppTab.HOME) }
    var lastTabForPlayer by rememberSaveable { mutableStateOf(selectedTab) }
    var liveCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var liveFavoritesOnly by rememberSaveable { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var playerChannelId by rememberSaveable { mutableStateOf<String?>(null) }
    var debugStartPending by rememberSaveable { mutableStateOf(debugStartChannelName != null) }

    var lastFocusedChannelId by remember { mutableStateOf<String?>(null) }
    var lastFocusedTab by remember { mutableStateOf<AppTab?>(null) }
    var focusRestoreTick by remember { mutableIntStateOf(0) }

    val refreshChannel: suspend (String) -> Channel? = remember(viewModel) {
        { channelId -> viewModel.refreshChannelForPlayback(channelId) }
    }
    val pushAvailable = remember(container) { container.pushManager.isFirebaseConfigured() }
    val catalog = (catalogState as? CatalogUiState.Ready)?.catalog

    val launchPlayer: (Channel) -> Unit = { channel ->
        if (channel.isPlayable) {
            searchOpen = false
            playerChannelId = channel.id
        }
    }

    val closeSearch = {
        searchOpen = false
        focusRestoreTick += 1
    }

    val switchLanguage: (String) -> Unit = { tag ->
        if (tag != viewModel.language.value) {
            viewModel.setLanguage(tag)
            onRecreateForLanguage()
        }
    }

    val changeImmersive: (Boolean) -> Unit = { enabled ->
        viewModel.setImmersiveEnabled(enabled)
        onImmersiveChange(enabled)
    }

    val openUrl: (String) -> Unit = { url ->
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    val selectCategory: (String) -> Unit = { category ->
        liveCategory = category
        liveFavoritesOnly = false
        selectedTab = AppTab.LIVE
    }

    val onChannelFocused: (AppTab, String) -> Unit = { tab, channelId ->
        lastFocusedTab = tab
        lastFocusedChannelId = channelId
    }

    // Debug-only start channel (used by screenshot/QA tooling). Resolved once the CMS catalog loads.
    LaunchedEffect(catalogState, debugStartChannelName) {
        if (!debugStartPending) return@LaunchedEffect
        val loaded = (catalogState as? CatalogUiState.Ready)?.catalog ?: return@LaunchedEffect
        val wanted = debugStartChannelName?.trim().orEmpty()
        val channel = loaded.playableChannels.firstOrNull {
            it.id == wanted || it.name.equals(wanted, ignoreCase = true)
        } ?: loaded.playableChannels.firstOrNull()
        if (channel != null) {
            debugStartPending = false
            playerChannelId = channel.id
        } else if (loaded.channels.isNotEmpty()) {
            debugStartPending = false
        }
    }

    // Native push deep link: open the channel carried by the notification, when it still exists.
    LaunchedEffect(pendingChannel, catalogState) {
        val id = pendingChannel ?: return@LaunchedEffect
        val loaded = (catalogState as? CatalogUiState.Ready)?.catalog ?: return@LaunchedEffect
        val channel = loaded.channel(id)?.takeIf { it.isPlayable }
        if (channel != null) {
            searchOpen = false
            playerChannelId = channel.id
        } else {
            selectedTab = AppTab.LIVE
        }
        onPendingChannelConsumed()
    }

    // Leaving or changing the current tab always dismisses the player; its DisposableEffect
    // then stops, clears and releases ExoPlayer. The saved previous tab prevents an Activity
    // recreation while the player is open from being mistaken for a tab change.
    LaunchedEffect(selectedTab) {
        if (selectedTab != lastTabForPlayer) {
            lastTabForPlayer = selectedTab
            if (playerChannelId != null) {
                playerChannelId = null
            }
        }
    }

    // If a catalog refresh removes the playing channel (or marks it unplayable), exit cleanly.
    LaunchedEffect(catalog, playerChannelId) {
        val id = playerChannelId ?: return@LaunchedEffect
        val loaded = catalog ?: return@LaunchedEffect
        if (loaded.channel(id)?.isPlayable != true) {
            playerChannelId = null
        }
    }

    BackHandler(enabled = searchOpen && playerChannelId == null) {
        closeSearch()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CloudTvColors.Background),
    ) {
        if (isTv) {
            TvShell(
                viewModel = viewModel,
                catalogState = catalogState,
                favorites = favorites,
                selectedTab = selectedTab,
                onSelectTab = { tab ->
                    if (tab != selectedTab) {
                        selectedTab = tab
                        focusRestoreTick += 1
                    }
                },
                liveCategory = liveCategory,
                onLiveCategoryChange = { liveCategory = it },
                liveFavoritesOnly = liveFavoritesOnly,
                onLiveFavoritesOnlyChange = { liveFavoritesOnly = it },
                onOpenSearch = { searchOpen = true },
                onPlay = launchPlayer,
                onSelectCategory = selectCategory,
                onLanguageSelected = switchLanguage,
                onImmersiveChange = changeImmersive,
                onNotificationsChange = { enabled -> container.pushManager.setEnabled(enabled) },
                pushAvailable = pushAvailable,
                onOpenUrl = openUrl,
                onChannelFocused = onChannelFocused,
                restoreChannelId = if (lastFocusedTab == selectedTab) lastFocusedChannelId else null,
                focusRestoreTick = focusRestoreTick,
            )
        } else {
            MobileShell(
                viewModel = viewModel,
                catalogState = catalogState,
                favorites = favorites,
                selectedTab = selectedTab,
                onSelectTab = { tab ->
                    if (tab != selectedTab) selectedTab = tab
                },
                liveCategory = liveCategory,
                onLiveCategoryChange = { liveCategory = it },
                liveFavoritesOnly = liveFavoritesOnly,
                onLiveFavoritesOnlyChange = { liveFavoritesOnly = it },
                onOpenSearch = { searchOpen = true },
                onPlay = launchPlayer,
                onSelectCategory = selectCategory,
                onLanguageSelected = switchLanguage,
                onImmersiveChange = changeImmersive,
                onNotificationsChange = { enabled -> container.pushManager.setEnabled(enabled) },
                pushAvailable = pushAvailable,
                onOpenUrl = openUrl,
            )
        }

        if (searchOpen) {
            SearchScreen(
                catalogState = catalogState,
                favorites = favorites,
                isTv = isTv,
                onClose = closeSearch,
                onPlay = launchPlayer,
                onToggleFavorite = viewModel::toggleFavorite,
                onRetry = viewModel::retry,
            )
        }

        val activeChannel = playerChannelId?.let { id ->
            catalog?.channels?.firstOrNull { it.id == id && it.isPlayable }
        }
        if (activeChannel != null && catalog != null) {
            PlayerScreen(
                initialChannel = activeChannel,
                playableChannels = catalog.playableChannels,
                favorites = favorites,
                isTv = isTv,
                keepControlsVisible = keepPlayerControls,
                networkMonitor = container.networkMonitor,
                refreshChannel = refreshChannel,
                onToggleFavorite = viewModel::toggleFavorite,
                onActiveChannelChanged = { id -> playerChannelId = id },
                onExit = {
                    playerChannelId = null
                    focusRestoreTick += 1
                },
            )
        }
    }
}
