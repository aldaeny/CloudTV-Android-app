package co.cloudtv.app.data

import co.cloudtv.app.data.model.Channel
import co.cloudtv.app.data.model.HeroSlide
import co.cloudtv.app.data.model.SiteSettings
import co.cloudtv.app.data.remote.CmsException
import co.cloudtv.app.data.source.ChannelsCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The three CMS read endpoints the app consumes, abstracted for tests. */
interface CmsEndpoints {
    fun loadChannels(): List<Channel>
    fun loadHero(): List<HeroSlide>
    fun loadSiteSettings(): SiteSettings
}

enum class CatalogErrorKind { OFFLINE, SERVER, INVALID_RESPONSE }

/** Load lifecycle of the CMS catalog. The built-in seed catalog is always available. */
sealed interface CatalogLoad {
    /** The first CMS load is in flight; the seed catalog is shown meanwhile. */
    data object Loading : CatalogLoad

    /** CMS data is applied. */
    data object Ready : CatalogLoad

    /**
     * The CMS could not be reached. [offlineCatalog] is true when a CMS catalog was
     * loaded earlier in this session and is still shown; false when only the seed
     * catalog is available.
     */
    data class Error(val kind: CatalogErrorKind, val offlineCatalog: Boolean) : CatalogLoad
}

/**
 * Keeps the CMS as the single source of truth for channels while degrading honestly:
 * channels, hero slides and site settings are fetched at launch and on manual refresh;
 * a channels failure surfaces a retryable error without ever hiding the working catalog.
 */
class CatalogRepository(
    private val endpoints: CmsEndpoints,
    private val scope: CoroutineScope,
) {
    private val _load = MutableStateFlow<CatalogLoad>(CatalogLoad.Loading)
    val load: StateFlow<CatalogLoad> = _load.asStateFlow()

    private val _hero = MutableStateFlow<List<HeroSlide>>(emptyList())
    val hero: StateFlow<List<HeroSlide>> = _hero.asStateFlow()

    private val _settings = MutableStateFlow<SiteSettings?>(null)
    val settings: StateFlow<SiteSettings?> = _settings.asStateFlow()

    private var job: Job? = null

    fun refresh() {
        if (job?.isActive == true) return
        _load.value = CatalogLoad.Loading
        job = scope.launch {
            try {
                val channels = withContext(Dispatchers.IO) { endpoints.loadChannels() }
                ChannelsCatalog.replaceAll(channels)
                _load.value = CatalogLoad.Ready
            } catch (error: CmsException) {
                _load.value = CatalogLoad.Error(kind(error), ChannelsCatalog.isCmsDriven)
            }
            // Best effort: a hero or settings hiccup never hides live channels.
            runCatching { withContext(Dispatchers.IO) { endpoints.loadHero() } }
                .onSuccess { _hero.value = it }
            runCatching { withContext(Dispatchers.IO) { endpoints.loadSiteSettings() } }
                .onSuccess { _settings.value = it }
        }
    }

    private fun kind(error: CmsException): CatalogErrorKind = when (error) {
        is CmsException.Offline -> CatalogErrorKind.OFFLINE
        is CmsException.Server -> CatalogErrorKind.SERVER
        is CmsException.InvalidResponse -> CatalogErrorKind.INVALID_RESPONSE
    }
}
