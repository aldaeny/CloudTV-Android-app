package co.cloudtv.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import co.cloudtv.app.AppContainer
import co.cloudtv.app.data.source.ChannelsCatalog
import co.cloudtv.app.player.FullscreenPlayerActivity
import co.cloudtv.app.ui.components.CloudFloatingBottomBar
import co.cloudtv.app.ui.favorites.FavoritesScreen
import co.cloudtv.app.ui.navigation.CloudDestination
import co.cloudtv.app.ui.categories.CategoryScreen
import co.cloudtv.app.ui.channels.LiveScreen
import co.cloudtv.app.ui.search.SearchScreen
import co.cloudtv.app.ui.settings.SettingsScreen
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.util.Qa

/**
 * Root shell: a single-activity app where the floating bottom bar switches between the
 * five Live-TV destinations. Sub-navigation (open a category or a channel) is carried by
 * seed arguments instead of a navigation library, keeping one level of navigation and
 * simple Back behaviour.
 */
@Composable
fun CloudRoot(
    container: AppContainer,
    qaScreen: String?,
    qaChannelId: String?,
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(CloudDestination.HOME) }
    var liveCategoryArg by remember { mutableStateOf<String?>(null) }
    var liveChannelArg by remember { mutableStateOf<String?>(null) }
    var liveSeed by remember { mutableIntStateOf(0) }

    fun openLiveWithChannel(channelId: String?) {
        liveChannelArg = channelId
        liveCategoryArg = null
        liveSeed++
        selectedTab = CloudDestination.LIVE
    }

    fun openLiveWithCategory(categoryId: String?) {
        liveCategoryArg = categoryId
        liveChannelArg = null
        liveSeed++
        selectedTab = CloudDestination.LIVE
    }

    // Debug-only QA hooks: jump straight to a screen for the screenshot pipeline.
    LaunchedEffect(qaScreen, qaChannelId) {
        if (qaScreen == null) return@LaunchedEffect
        when (qaScreen) {
            Qa.SCREEN_LIVE -> openLiveWithChannel(qaChannelId)
            Qa.SCREEN_FAVORITES -> selectedTab = CloudDestination.FAVORITES
            Qa.SCREEN_SEARCH -> selectedTab = CloudDestination.SEARCH
            Qa.SCREEN_SETTINGS -> selectedTab = CloudDestination.SETTINGS
            Qa.SCREEN_PLAYER -> {
                val channelId = qaChannelId ?: "ch17"
                ChannelsCatalog.channelById(channelId)?.let { container.playerManager.play(it) }
                context.startActivity(
                    FullscreenPlayerActivity.intent(context, channelId, freezeControls = true),
                )
            }
            Qa.SCREEN_PLAYER_CLEAN -> {
                // Controls auto-hide after 4s; the QA script waits, then captures.
                val channelId = qaChannelId ?: "ch17"
                ChannelsCatalog.channelById(channelId)?.let { container.playerManager.play(it) }
                context.startActivity(
                    FullscreenPlayerActivity.intent(context, channelId, freezeControls = false),
                )
            }
            else -> selectedTab = CloudDestination.HOME
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CloudColors.ScreenBackground)
            .testTag("root"),
    ) {
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                (fadeIn(tween(durationMillis = 260)) + slideInHorizontally(tween(durationMillis = 320)) { it / 16 }) togetherWith
                    fadeOut(tween(durationMillis = 160))
            },
            modifier = Modifier.weight(1f),
            label = "tab_content",
        ) { tab ->
            when (tab) {
                CloudDestination.HOME -> CategoryScreen(
                    container = container,
                    onOpenCategory = ::openLiveWithCategory,
                    onOpenChannel = ::openLiveWithChannel,
                    onOpenSettings = { selectedTab = CloudDestination.SETTINGS },
                    onOpenSearch = { selectedTab = CloudDestination.SEARCH },
                )
                CloudDestination.LIVE -> LiveScreen(
                    container = container,
                    initialCategoryId = liveCategoryArg,
                    initialChannelId = liveChannelArg,
                    seed = liveSeed,
                )
                CloudDestination.FAVORITES -> FavoritesScreen(
                    container = container,
                    onOpenChannel = ::openLiveWithChannel,
                )
                CloudDestination.SEARCH -> SearchScreen(
                    container = container,
                    onOpenChannel = ::openLiveWithChannel,
                )
                CloudDestination.SETTINGS -> SettingsScreen(container = container)
            }
        }
        CloudFloatingBottomBar(
            currentRoute = selectedTab.route,
            onSelect = { destination ->
                // Switching away from Live stops the stream immediately, before the
                // animated transition even finishes.
                if (selectedTab == CloudDestination.LIVE && destination != CloudDestination.LIVE) {
                    container.playerManager.stop()
                }
                selectedTab = destination
            },
        )
    }
}
