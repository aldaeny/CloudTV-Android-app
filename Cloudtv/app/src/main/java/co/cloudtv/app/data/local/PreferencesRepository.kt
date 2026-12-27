package co.cloudtv.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import co.cloudtv.app.player.DisplayMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.cloudtvDataStore: DataStore<Preferences> by preferencesDataStore(name = "cloudtv_prefs")

/**
 * Local preferences: favorite channels, last watched channel and the display mode
 * preference. Nothing sensitive is stored here.
 */
class PreferencesRepository(private val context: Context) {

    private object Keys {
        val FAVORITES = stringSetPreferencesKey("favorites")
        val LAST_CHANNEL = stringPreferencesKey("last_channel")
        val DISPLAY_MODE = stringPreferencesKey("display_mode")
        val CATEGORY_VISITS = stringPreferencesKey("category_visits")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    /** Chosen UI language; Arabic (the identity default) until the user picks English. */
    val languageFlow: Flow<AppLanguage> = context.cloudtvDataStore.data
        .catch { throwable -> if (throwable is IOException) emit(emptyPreferences()) else throw throwable }
        .map { prefs -> AppLanguage.fromTag(prefs[Keys.APP_LANGUAGE]) ?: AppLanguage.ARABIC }

    /** Chosen appearance; dark (the identity default) until the user picks light. */
    val themeModeFlow: Flow<ThemeMode> = context.cloudtvDataStore.data
        .catch { throwable -> if (throwable is IOException) emit(emptyPreferences()) else throw throwable }
        .map { prefs -> ThemeMode.fromName(prefs[Keys.THEME_MODE]) ?: ThemeMode.DARK }

    suspend fun setLanguage(language: AppLanguage) {
        context.cloudtvDataStore.edit { prefs -> prefs[Keys.APP_LANGUAGE] = language.tag }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.cloudtvDataStore.edit { prefs -> prefs[Keys.THEME_MODE] = mode.name }
    }

    /**
     * How many times each category was opened, stored as `id:count|id:count`. Drives the
     * "most visited sections" ordering on Home; categories never opened keep their CMS
     * order after the visited ones.
     */
    val categoryVisitsFlow: Flow<Map<String, Int>> = context.cloudtvDataStore.data
        .catch { throwable -> if (throwable is IOException) emit(emptyPreferences()) else throw throwable }
        .map { prefs ->
            (prefs[Keys.CATEGORY_VISITS] ?: "").split('|')
                .filter { it.contains(':') }
                .mapNotNull { entry ->
                    val parts = entry.split(':', limit = 2)
                    val count = parts[1].toIntOrNull() ?: return@mapNotNull null
                    if (parts[0].isBlank()) null else parts[0] to count
                }
                .toMap()
        }

    val favoritesFlow: Flow<Set<String>> = context.cloudtvDataStore.data
        .catch { throwable -> if (throwable is IOException) emit(emptyPreferences()) else throw throwable }
        .map { prefs -> prefs[Keys.FAVORITES] ?: emptySet() }

    val lastChannelIdFlow: Flow<String?> = context.cloudtvDataStore.data
        .catch { throwable -> if (throwable is IOException) emit(emptyPreferences()) else throw throwable }
        .map { prefs -> prefs[Keys.LAST_CHANNEL] }

    val displayModeFlow: Flow<DisplayMode?> = context.cloudtvDataStore.data
        .catch { throwable -> if (throwable is IOException) emit(emptyPreferences()) else throw throwable }
        .map { prefs ->
            when (prefs[Keys.DISPLAY_MODE]) {
                DisplayMode.FILL.name -> DisplayMode.FILL
                DisplayMode.ZOOM.name -> DisplayMode.ZOOM
                DisplayMode.FIT.name -> DisplayMode.FIT
                else -> null
            }
        }

    suspend fun setFavoriteIds(ids: Set<String>) {
        context.cloudtvDataStore.edit { prefs -> prefs[Keys.FAVORITES] = ids }
    }

    suspend fun setLastChannelId(id: String) {
        context.cloudtvDataStore.edit { prefs -> prefs[Keys.LAST_CHANNEL] = id }
    }

    suspend fun setDisplayMode(mode: DisplayMode) {
        context.cloudtvDataStore.edit { prefs -> prefs[Keys.DISPLAY_MODE] = mode.name }
    }

    suspend fun recordCategoryVisit(id: String) {
        context.cloudtvDataStore.edit { prefs ->
            val current = (prefs[Keys.CATEGORY_VISITS] ?: "")
                .split('|')
                .filter { it.contains(':') }
                .mapNotNull { entry ->
                    val parts = entry.split(':', limit = 2)
                    val count = parts[1].toIntOrNull() ?: return@mapNotNull null
                    parts[0] to count
                }
                .toMap()
            val updated = (current[id] ?: 0) + 1
            prefs[Keys.CATEGORY_VISITS] =
                (current + (id to updated)).entries.joinToString("|") { "${it.key}:${it.value}" }
        }
    }

    suspend fun reset() {
        context.cloudtvDataStore.edit { it.clear() }
    }
}
