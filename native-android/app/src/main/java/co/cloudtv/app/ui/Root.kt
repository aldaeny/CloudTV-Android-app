package co.cloudtv.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import co.cloudtv.app.BuildConfig
import co.cloudtv.app.R
import co.cloudtv.app.data.CatalogState
import co.cloudtv.app.data.QaFixture
import co.cloudtv.app.ui.theme.AppText
import co.cloudtv.app.ui.theme.CloudTvRed

sealed interface AppScreen {
    data object Live : AppScreen
    data object Search : AppScreen
    data object Favorites : AppScreen
    data object Settings : AppScreen
    data class CategoryDetail(val categoryName: String) : AppScreen
}

private data class AppTab(val screen: AppScreen, val labelRes: Int, val icon: ImageVector)

@Composable
fun CloudTvRoot(
    viewModel: AppViewModel,
    onRecreateForLanguage: () -> Unit,
    initialRoute: String? = null,
) {
    val state by viewModel.state.collectAsState()
    val refreshOutcome by viewModel.refreshOutcome.collectAsState()
    val context = LocalContext.current
    val stack = remember(initialRoute) {
        mutableStateListOf<AppScreen>().apply { addAll(initialScreens(initialRoute, state)) }
    }
    val tabs = remember {
        listOf(
            AppTab(AppScreen.Live, R.string.nav_live, Icons.Default.LiveTv),
            AppTab(AppScreen.Search, R.string.nav_search, Icons.Default.Search),
            AppTab(AppScreen.Favorites, R.string.nav_favorites, Icons.Default.Favorite),
            AppTab(AppScreen.Settings, R.string.nav_settings, Icons.Default.Settings),
        )
    }
    val current = stack.lastOrNull() ?: AppScreen.Live
    val isRoot = tabs.any { it.screen == current }
    BackHandler(enabled = stack.size > 1) { stack.removeAt(stack.lastIndex) }

    // Opens a channel when the user taps a CLOUDTV notification; waits for the catalog if needed.
    val openRequest = state.openChannelRequest
    LaunchedEffect(openRequest, state.catalog) {
        if (openRequest == null) return@LaunchedEffect
        when (val catalogState = state.catalog) {
            is CatalogState.Ready -> {
                val channel = catalogState.catalog.channel(openRequest.channelId)
                viewModel.consumeOpenChannel()
                if (channel != null && channel.isPlayable) {
                    launchLive(context, channel)
                }
            }
            is CatalogState.Error -> viewModel.consumeOpenChannel()
            CatalogState.Loading -> Unit
        }
    }

    // Debug QA-only: launch the player directly for screenshot and playback verification runs.
    var qaPlayerLaunched by remember { mutableStateOf(false) }
    LaunchedEffect(initialRoute, state.catalog) {
        if (!BuildConfig.DEBUG || qaPlayerLaunched) return@LaunchedEffect
        if (initialRoute != "player" && initialRoute != "player-landscape") return@LaunchedEffect
        val ready = state.catalog as? CatalogState.Ready ?: return@LaunchedEffect
        val channel = ready.catalog.channel(QaFixture.ALJAZEERA_ID) ?: return@LaunchedEffect
        qaPlayerLaunched = true
        launchLive(
            context = context,
            channel = channel,
            qaLandscape = initialRoute == "player-landscape",
            keepControls = true,
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (isRoot) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                ) {
                    for (tab in tabs) {
                        NavigationBarItem(
                            selected = current == tab.screen,
                            onClick = {
                                if (current != tab.screen || stack.size > 1) {
                                    stack.clear()
                                    stack.add(tab.screen)
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = {
                                Text(
                                    text = stringResource(tab.labelRes),
                                    style = AppText.caption2,
                                    maxLines = 1,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = CloudTvRed,
                                selectedTextColor = CloudTvRed,
                                indicatorColor = CloudTvRed.copy(alpha = 0.14f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (current) {
                AppScreen.Live -> LiveScreen(
                    state = state,
                    onRefresh = { viewModel.refreshCatalog() },
                    onOpenCategory = { categoryName -> stack.add(AppScreen.CategoryDetail(categoryName)) },
                    onOpenFavorites = {
                        stack.clear()
                        stack.add(AppScreen.Favorites)
                    },
                    onOpenSettings = {
                        stack.clear()
                        stack.add(AppScreen.Settings)
                    },
                    onQuickPlay = { channel -> launchLive(context, channel) },
                )
                AppScreen.Search -> SearchScreen(
                    state = state,
                    onPlayChannel = { channel -> launchLive(context, channel) },
                    onToggleFavorite = { channelId -> viewModel.toggleFavorite(channelId) },
                )
                AppScreen.Favorites -> FavoritesScreen(
                    state = state,
                    onPlayChannel = { channel -> launchLive(context, channel) },
                    onToggleFavorite = { channelId -> viewModel.toggleFavorite(channelId) },
                )
                AppScreen.Settings -> SettingsScreen(
                    state = state,
                    refreshOutcome = refreshOutcome,
                    firebaseAvailable = viewModel.firebaseConfigured(),
                    onRefreshCatalog = { viewModel.refreshCatalog() },
                    onSetTheme = { theme -> viewModel.setTheme(theme) },
                    onSetLanguage = { language -> viewModel.setLanguage(language) },
                    onRecreateForLanguage = onRecreateForLanguage,
                    onSetNotifications = { enabled -> viewModel.setNotificationsEnabled(enabled) },
                    onSetShowQuality = { enabled -> viewModel.setShowQualityBadges(enabled) },
                    notificationsPermitted = { viewModel.notificationsPermitted() },
                )
                is AppScreen.CategoryDetail -> CategoryScreen(
                    state = state,
                    categoryName = current.categoryName,
                    onBack = { if (stack.size > 1) stack.removeAt(stack.lastIndex) },
                    onPlay = { channel -> launchLive(context, channel) },
                    onToggleFavorite = { channelId -> viewModel.toggleFavorite(channelId) },
                )
            }
        }
    }
}

private fun initialScreens(route: String?, state: AppUiState): List<AppScreen> {
    val catalog = (state.catalog as? CatalogState.Ready)?.catalog
    return when (route) {
        "category" -> {
            val first = catalog?.categories?.firstOrNull()?.name
            if (first != null) listOf(AppScreen.Live, AppScreen.CategoryDetail(first)) else listOf(AppScreen.Live)
        }
        "category-news" -> {
            val news = catalog?.categories?.firstOrNull { it.name.equals("News", ignoreCase = true) }?.name
            if (news != null) listOf(AppScreen.Live, AppScreen.CategoryDetail(news)) else listOf(AppScreen.Live)
        }
        "search" -> listOf(AppScreen.Search)
        "favorites" -> listOf(AppScreen.Favorites)
        "settings" -> listOf(AppScreen.Settings)
        "tv", "player", "player-landscape" -> listOf(AppScreen.Live)
        else -> listOf(AppScreen.Live)
    }
}
