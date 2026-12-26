package co.cloudtv.app.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import co.cloudtv.app.R

/**
 * The five floating-bar tabs. All functions are Live-TV functions; the reference geometry
 * is kept exactly.
 */
enum class CloudDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    HOME("home", R.string.tab_home, Icons.Rounded.Home),
    LIVE("live", R.string.tab_live, Icons.Rounded.PlayCircle),
    SECTIONS("sections", R.string.tab_sections, Icons.Rounded.Apps),
    FAVORITES("favorites", R.string.tab_favorites, Icons.Rounded.Favorite),
    SEARCH("search", R.string.tab_search, Icons.Rounded.Search),
    SETTINGS("settings", R.string.settings_title, Icons.Rounded.Settings);

    companion object {
        fun fromRoute(route: String?): CloudDestination? =
            entries.firstOrNull { candidate -> route != null && route.startsWith(candidate.route) }

        /** The five tabs the floating bar shows, matching the reference geometry. */
        val barItems: List<CloudDestination> =
            listOf(HOME, LIVE, SECTIONS, FAVORITES, SEARCH)
    }
}
