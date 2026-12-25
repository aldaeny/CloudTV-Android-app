package co.cloudtv.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.cloudtv.app.data.Catalog
import co.cloudtv.app.data.CatalogError
import co.cloudtv.app.data.Channel
import co.cloudtv.app.data.CloudTvRepository
import co.cloudtv.app.data.LocalStore
import co.cloudtv.app.data.toCatalogError
import co.cloudtv.app.util.NetworkMonitor
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

sealed interface CatalogUiState {
    data object Loading : CatalogUiState
    data class Error(val error: CatalogError, val isOffline: Boolean) : CatalogUiState
    data class Ready(val catalog: Catalog) : CatalogUiState
}

class CatalogViewModel(
    private val repository: CloudTvRepository,
    val localStore: LocalStore,
    private val networkMonitor: NetworkMonitor,
) : ViewModel() {

    private val _state = MutableStateFlow<CatalogUiState>(
        repository.peekCached()?.let { CatalogUiState.Ready(it) } ?: CatalogUiState.Loading,
    )
    val state: StateFlow<CatalogUiState> = _state.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private val _refreshFailed = MutableStateFlow(false)
    val refreshFailed: StateFlow<Boolean> = _refreshFailed.asStateFlow()

    val favorites: StateFlow<Set<String>> = localStore.favorites
    val language: StateFlow<String> = localStore.language
    val immersiveEnabled: StateFlow<Boolean> = localStore.immersiveEnabled
    val notificationsEnabled: StateFlow<Boolean> = localStore.notificationsEnabled
    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    private var loadJob: Job? = null

    init {
        if (_state.value is CatalogUiState.Loading) {
            loadCatalog(force = false)
        }
        viewModelScope.launch {
            networkMonitor.isOnline.drop(1).collect { online ->
                if (online && _state.value is CatalogUiState.Error) {
                    loadCatalog(force = true)
                }
            }
        }
    }

    fun loadCatalog(force: Boolean) {
        if (loadJob?.isActive == true) return
        val hasContent = _state.value is CatalogUiState.Ready
        loadJob = viewModelScope.launch {
            if (force && hasContent) {
                _refreshing.value = true
                _refreshFailed.value = false
            } else {
                _state.value = CatalogUiState.Loading
            }
            val result = repository.loadCatalog(forceRefresh = force)
            result.fold(
                onSuccess = { catalog ->
                    _state.value = CatalogUiState.Ready(catalog)
                    _refreshFailed.value = false
                },
                onFailure = { throwable ->
                    val error = (throwable as? co.cloudtv.app.data.CatalogException)?.error
                        ?: throwable.toCatalogError()
                    if (hasContent && _state.value is CatalogUiState.Ready) {
                        _refreshFailed.value = true
                    } else {
                        _state.value = CatalogUiState.Error(
                            error = error,
                            isOffline = error == CatalogError.Offline || !networkMonitor.isOnline.value,
                        )
                    }
                },
            )
            _refreshing.value = false
        }
    }

    fun retry() = loadCatalog(force = true)

    fun refreshCatalog() = loadCatalog(force = true)

    fun clearRefreshFailure() {
        _refreshFailed.value = false
    }

    fun toggleFavorite(channelId: String) {
        localStore.toggleFavorite(channelId)
    }

    /**
     * Playback session recovery. The CMS has no dedicated session endpoint, so the verified
     * channels endpoint is re-read and the freshest stream_url for [channelId] is returned.
     */
    suspend fun refreshChannelForPlayback(channelId: String): Channel? {
        val result = repository.refreshChannels()
        val catalog = result.getOrNull() ?: return null
        if (_state.value is CatalogUiState.Ready) {
            _state.value = CatalogUiState.Ready(catalog)
        }
        return catalog.channel(channelId)?.takeIf { it.isPlayable }
    }

    fun setLanguage(tag: String) = localStore.setLanguage(tag)

    fun setImmersiveEnabled(enabled: Boolean) = localStore.setImmersiveEnabled(enabled)
}
