package co.cloudtv.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Local, non-sensitive user preferences: favorites, language, immersive toggle, notification opt-in. */
class LocalStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _favorites = MutableStateFlow(readFavorites())
    val favorites: StateFlow<Set<String>> = _favorites.asStateFlow()

    private val _language = MutableStateFlow(resolveLanguage(prefs))
    val language: StateFlow<String> = _language.asStateFlow()

    private val _immersiveEnabled = MutableStateFlow(prefs.getBoolean(KEY_IMMERSIVE, true))
    val immersiveEnabled: StateFlow<Boolean> = _immersiveEnabled.asStateFlow()

    private val _notificationsEnabled = MutableStateFlow(prefs.getBoolean(KEY_NOTIFICATIONS, false))
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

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

    fun setImmersiveEnabled(enabled: Boolean) {
        _immersiveEnabled.value = enabled
        prefs.edit().putBoolean(KEY_IMMERSIVE, enabled).apply()
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        _notificationsEnabled.value = enabled
        prefs.edit().putBoolean(KEY_NOTIFICATIONS, enabled).apply()
    }

    fun lastRegisteredPushToken(): String? = prefs.getString(KEY_PUSH_TOKEN, null)

    fun setLastRegisteredPushToken(token: String?) {
        prefs.edit().apply {
            if (token == null) remove(KEY_PUSH_TOKEN) else putString(KEY_PUSH_TOKEN, token)
        }.apply()
    }

    private fun readFavorites(): Set<String> =
        prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()

    companion object {
        const val PREFS_NAME = "cloudtv_prefs"
        const val KEY_FAVORITES = "favorites"
        const val KEY_LANGUAGE = "language"
        const val KEY_IMMERSIVE = "immersive_enabled"
        const val KEY_NOTIFICATIONS = "notifications_enabled"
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
