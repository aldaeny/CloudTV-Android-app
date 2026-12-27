package co.cloudtv.app.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import co.cloudtv.app.R

/**
 * The floating-bar tabs. All functions are Live-TV functions; category rails live on the
 * Home screen, so there is no separate Sections tab.
 */
enum class CloudDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    HOME("home", R.string.tab_home, Icons.Rounded.Home),
    LIVE("live", R.string.tab_live, Icons.Rounded.PlayCircle),
    FAVORITES("favorites", R.string.tab_favorites, Icons.Rounded.Favorite),
    SEARCH("search", R.string.tab_search, Icons.Rounded.Search),
    SETTINGS("settings", R.string.settings_title, Icons.Rounded.Settings);

    companion object {
        fun fromRoute(route: String?): CloudDestination? =
            entries.firstOrNull { candidate -> route != null && route.startsWith(candidate.route) }

        /** The tabs the floating bar shows. */
        val barItems: List<CloudDestination> =
            listOf(HOME, LIVE, FAVORITES, SEARCH)
    }
}
