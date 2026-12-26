package co.cloudtv.app

import android.content.Context
import co.cloudtv.app.data.local.PreferencesRepository
import co.cloudtv.app.data.source.FavoritesLogic
import co.cloudtv.app.player.DisplayMode
import co.cloudtv.app.player.PlayerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Favorites state shared by every screen: kept in memory as a StateFlow and persisted
 * through DataStore.
 */
class FavoritesState(
    private val prefs: PreferencesRepository,
    private val scope: CoroutineScope,
) {
    private val _ids = MutableStateFlow<Set<String>>(emptySet())
    val ids: StateFlow<Set<String>> = _ids.asStateFlow()

    init {
        scope.launch {
            prefs.favoritesFlow.collect { persisted -> _ids.value = persisted }
        }
    }

    fun isFavorite(id: String): Boolean = _ids.value.contains(id)

    fun toggle(id: String) {
        val logic = FavoritesLogic(_ids.value)
        logic.toggle(id)
        val updated = logic.all
        _ids.value = updated
        scope.launch { prefs.setFavoriteIds(updated) }
    }

    /** In-memory reset only; the persisted value arrives again through the flow. */
    fun clearLocal() {
        _ids.value = emptySet()
    }
}

/** Last watched channel id, persisted so "recently watched" and the default selection work. */
class LastWatchedState(
    private val prefs: PreferencesRepository,
    private val scope: CoroutineScope,
) {
    private val _channelId = MutableStateFlow<String?>(null)
    val channelId: StateFlow<String?> = _channelId.asStateFlow()

    init {
        scope.launch {
            prefs.lastChannelIdFlow.collect { persisted -> _channelId.value = persisted }
        }
    }

    fun set(id: String) {
        _channelId.value = id
        scope.launch { prefs.setLastChannelId(id) }
    }

    fun clearLocal() {
        _channelId.value = null
    }
}

/** Hand-rolled dependency container; the app is small enough not to need a DI framework. */
class AppContainer(
    context: Context,
    private val scope: CoroutineScope,
) {
    val prefs = PreferencesRepository(context)
    val playerManager = PlayerManager(context, scope)
    val favorites = FavoritesState(prefs, scope)
    val lastWatched = LastWatchedState(prefs, scope)

    init {
        scope.launch {
            prefs.displayModeFlow.collect { persisted ->
                persisted?.let { playerManager.setDisplayMode(it) }
            }
        }
    }

    suspend fun resetPreferences() {
        prefs.reset()
        favorites.clearLocal()
        lastWatched.clearLocal()
        playerManager.setDisplayMode(DisplayMode.FIT)
    }
}
