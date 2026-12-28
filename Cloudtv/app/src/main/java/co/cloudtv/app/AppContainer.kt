package co.cloudtv.app

import android.content.Context
import co.cloudtv.app.BuildConfig
import co.cloudtv.app.data.CatalogRepository
import co.cloudtv.app.data.local.AppLanguage
import co.cloudtv.app.data.local.PreferencesRepository
import co.cloudtv.app.data.local.ThemeMode
import co.cloudtv.app.data.remote.CmsApi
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

/** Category visit counts, persisted so Home can order "الأقسام الأكثر زيارة" honestly. */
class CategoryVisitsState(
    private val prefs: PreferencesRepository,
    private val scope: CoroutineScope,
) {
    private val _visits = MutableStateFlow<Map<String, Int>>(emptyMap())
    val visits: StateFlow<Map<String, Int>> = _visits.asStateFlow()

    init {
        scope.launch {
            prefs.categoryVisitsFlow.collect { persisted -> _visits.value = persisted }
        }
    }

    fun recordVisit(id: String) {
        scope.launch { prefs.recordCategoryVisit(id) }
    }

    /** In-memory reset only; the persisted value arrives again through the flow. */
    fun clearLocal() {
        _visits.value = emptyMap()
    }
}

/** Last watched channel id, persisted so "recently watched" and the default selection work. */
class LastWatchedState(    private val prefs: PreferencesRepository,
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

/**
 * App-wide appearance preferences (language and light/dark theme), persisted through
 * DataStore so both survive a restart and apply immediately without rebuilding screens.
 */
class AppearanceState(
    private val prefs: PreferencesRepository,
    private val scope: CoroutineScope,
) {
    private val _language = MutableStateFlow(AppLanguage.ENGLISH)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _themeMode = MutableStateFlow(ThemeMode.DARK)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    init {
        scope.launch {
            prefs.languageFlow.collect { persisted -> _language.value = persisted }
        }
        scope.launch {
            prefs.themeModeFlow.collect { persisted -> _themeMode.value = persisted }
        }
    }

    fun setLanguage(language: AppLanguage) {
        _language.value = language
        scope.launch { prefs.setLanguage(language) }
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        scope.launch { prefs.setThemeMode(mode) }
    }

    /** In-memory defaults (English, dark); persisted values arrive again through the flows. */
    fun clearLocal() {
        _language.value = AppLanguage.ENGLISH
        _themeMode.value = ThemeMode.DARK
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
    val categoryVisits = CategoryVisitsState(prefs, scope)
    val appearance = AppearanceState(prefs, scope)
    val cms = CmsApi(BuildConfig.CLOUDTV_API_BASE_URL, BuildConfig.CLOUDTV_PUBLISHABLE_KEY)
    val catalog = CatalogRepository(cms, scope)

    init {
        scope.launch {
            prefs.displayModeFlow.collect { persisted ->
                persisted?.let { playerManager.setDisplayMode(it) }
            }
        }
        // Channels, hero and settings come from the existing CLOUDTV CMS at launch.
        scope.launch { catalog.refresh() }
    }

    suspend fun resetPreferences() {
        prefs.reset()
        favorites.clearLocal()
        lastWatched.clearLocal()
        categoryVisits.clearLocal()
        appearance.clearLocal()
        playerManager.setDisplayMode(DisplayMode.ZOOM)
    }
}
