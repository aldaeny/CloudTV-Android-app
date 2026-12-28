package co.cloudtv.app.util

/**
 * Debug-only QA hooks used by the emulator screenshot pipeline
 * (.github/scripts/qa-cloudtv-screens.sh). Release builds and normal launches ignore
 * these extras entirely; they never change app behaviour.
 */
object Qa {
    const val EXTRA_SCREEN = "co.cloudtv.app.qa.screen"
    const val EXTRA_LOCALE = "co.cloudtv.app.qa.locale"
    const val EXTRA_CHANNEL = "co.cloudtv.app.qa.channel"
    const val EXTRA_FREEZE = "co.cloudtv.app.qa.freeze"
    const val EXTRA_THEME = "co.cloudtv.app.qa.theme"

    /** Debug-only: pins the launch intro at this progress (0..1) so QA can capture it. */
    const val EXTRA_INTRO = "co.cloudtv.app.qa.intro"

    const val THEME_LIGHT = "light"
    const val THEME_DARK = "dark"

    const val SCREEN_HOME = "home"
    const val SCREEN_LIVE = "live"
    const val SCREEN_FAVORITES = "favorites"
    const val SCREEN_SEARCH = "search"
    const val SCREEN_SETTINGS = "settings"
    const val SCREEN_PLAYER = "player"
    const val SCREEN_PLAYER_CLEAN = "player-clean"
}
