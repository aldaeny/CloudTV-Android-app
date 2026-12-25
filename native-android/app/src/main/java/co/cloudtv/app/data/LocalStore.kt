package co.cloudtv.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Local, non-sensitive user preferences: favorites, language, theme and notification opt-in. */
class LocalStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _favorites = MutableStateFlow(readFavorites())
    val favorites: StateFlow<Set<String>> = _favorites.asStateFlow()

    private val _language = MutableStateFlow(resolveLanguage(prefs))
    val language: StateFlow<String> = _language.asStateFlow()

    private val _theme = MutableStateFlow(AppTheme.fromKey(prefs.getString(KEY_THEME, null)))
    val theme: StateFlow<AppTheme> = _theme.asStateFlow()

    private val _notificationsEnabled = MutableStateFlow(prefs.getBoolean(KEY_NOTIFICATIONS, false))
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    private val _showQualityBadges = MutableStateFlow(prefs.getBoolean(KEY_SHOW_QUALITY, true))
    val showQualityBadges: StateFlow<Boolean> = _showQualityBadges.asStateFlow()

    fun toggleFavorite(channelId: String): Boolean {
        val current = _favorites.value
        val updated = if (channelId in current) current - channelId else current + channelId
        _favorites.value = updated
        prefs.edit().putStringSet(KEY_FAVORITES, updated).apply()
        return channelId in updated
    }

    fun setLanguage(tag: String) {
        val normalized = if (tag == LANGUAGE_ARABIC) LANGUAGE_ARABIC else LANGUAGE_ENGLISH
        _language.value = normalized
        prefs.edit().putString(KEY_LANGUAGE, normalized).apply()
    }

    fun setTheme(theme: AppTheme) {
        _theme.value = theme
        prefs.edit().putString(KEY_THEME, theme.storageKey).apply()
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        _notificationsEnabled.value = enabled
        prefs.edit().putBoolean(KEY_NOTIFICATIONS, enabled).apply()
    }

    fun setShowQualityBadges(enabled: Boolean) {
        _showQualityBadges.value = enabled
        prefs.edit().putBoolean(KEY_SHOW_QUALITY, enabled).apply()
    }

    fun lastRegisteredPushToken(): String? = prefs.getString(KEY_PUSH_TOKEN, null)

    fun setLastRegisteredPushToken(token: String?) {
        prefs.edit().apply {
            if (token == null) remove(KEY_PUSH_TOKEN) else putString(KEY_PUSH_TOKEN, token)
        }.apply()
    }

    /** Used only by debug QA launches to show a populated favorites tab in screenshots. */
    fun seedFavoritesForQa(ids: Set<String>) {
        _favorites.value = ids
        prefs.edit().putStringSet(KEY_FAVORITES, ids).apply()
    }

    private fun readFavorites(): Set<String> =
        prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()

    companion object {
        const val PREFS_NAME = "cloudtv_prefs"
        const val KEY_FAVORITES = "favorites"
        const val KEY_LANGUAGE = "language"
        const val KEY_THEME = "theme"
        const val KEY_NOTIFICATIONS = "notifications_enabled"
        const val KEY_SHOW_QUALITY = "show_quality_badges"
        const val KEY_PUSH_TOKEN = "last_registered_push_token"
        const val LANGUAGE_ENGLISH = "en"
        const val LANGUAGE_ARABIC = "ar"

        fun savedLanguage(context: Context): String? =
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LANGUAGE, null)

        fun resolveLanguage(prefs: SharedPreferences): String {
            val saved = prefs.getString(KEY_LANGUAGE, null)
            if (saved == LANGUAGE_ARABIC || saved == LANGUAGE_ENGLISH) return saved
            return if (java.util.Locale.getDefault().language == LANGUAGE_ARABIC) LANGUAGE_ARABIC else LANGUAGE_ENGLISH
        }
    }
}
