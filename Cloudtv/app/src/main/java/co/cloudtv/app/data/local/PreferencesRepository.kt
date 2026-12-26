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

    suspend fun reset() {
        context.cloudtvDataStore.edit { it.clear() }
    }
}
