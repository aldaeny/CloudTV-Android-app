package co.cloudtv.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.cloudtv.app.AppContainer
import co.cloudtv.app.data.AppTheme
import co.cloudtv.app.data.CatalogState
import co.cloudtv.app.data.LocalStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UiSettings(
    val theme: AppTheme = AppTheme.DARK,
    val language: String = LocalStore.LANGUAGE_ENGLISH,
    val notificationsEnabled: Boolean = false,
    val showQualityBadges: Boolean = true,
)

data class ChannelOpenRequest(val channelId: String, val nonce: Long)

data class AppUiState(
    val catalog: CatalogState = CatalogState.Loading,
    val favorites: Set<String> = emptySet(),
    val settings: UiSettings = UiSettings(),
    val lastPlayedChannelId: String? = null,
    val openChannelRequest: ChannelOpenRequest? = null,
)

enum class RefreshOutcome { IDLE, REFRESHING, SUCCESS, FAILED }

class AppViewModel(private val container: AppContainer) : ViewModel() {
    private val repository = container.repository
    private val localStore = container.localStore
    private val pushManager = container.pushManager

    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    private val _refreshOutcome = MutableStateFlow(RefreshOutcome.IDLE)
    val refreshOutcome: StateFlow<RefreshOutcome> = _refreshOutcome.asStateFlow()

    init {
        viewModelScope.launch {
            repository.state.collect { catalogState ->
                _state.update { it.copy(catalog = catalogState) }
            }
        }
        viewModelScope.launch {
            localStore.favorites.collect { favorites ->
                _state.update { it.copy(favorites = favorites) }
            }
        }
        viewModelScope.launch {
            localStore.theme.collect { theme ->
                _state.update { it.copy(settings = it.settings.copy(theme = theme)) }
            }
        }
        viewModelScope.launch {
            localStore.language.collect { language ->
                _state.update { it.copy(settings = it.settings.copy(language = language)) }
            }
        }
        viewModelScope.launch {
            localStore.notificationsEnabled.collect { enabled ->
                _state.update { it.copy(settings = it.settings.copy(notificationsEnabled = enabled)) }
            }
        }
        viewModelScope.launch {
            localStore.showQualityBadges.collect { show ->
                _state.update { it.copy(settings = it.settings.copy(showQualityBadges = show)) }
            }
        }
        viewModelScope.launch {
            repository.lastPlayedChannelId.collect { channelId ->
                _state.update { it.copy(lastPlayedChannelId = channelId) }
            }
        }
        loadCatalog(forceRefresh = false)
    }

    fun loadCatalog(forceRefresh: Boolean) {
        viewModelScope.launch {
            if (forceRefresh) _refreshOutcome.value = RefreshOutcome.REFRESHING
            val result = repository.loadCatalog(forceRefresh)
            if (forceRefresh) {
                _refreshOutcome.value = if (result.isSuccess) RefreshOutcome.SUCCESS else RefreshOutcome.FAILED
            }
        }
    }

    fun refreshCatalog() {
        if (_refreshOutcome.value == RefreshOutcome.REFRESHING) return
        loadCatalog(forceRefresh = true)
    }

    fun toggleFavorite(channelId: String) {
        localStore.toggleFavorite(channelId)
    }

    fun setTheme(theme: AppTheme) {
        localStore.setTheme(theme)
    }

    fun setLanguage(language: String) {
        localStore.setLanguage(language)
    }

    fun setShowQualityBadges(enabled: Boolean) {
        localStore.setShowQualityBadges(enabled)
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        pushManager.setEnabled(enabled)
    }

    fun firebaseConfigured(): Boolean = pushManager.isFirebaseConfigured()

    fun notificationsPermitted(): Boolean = pushManager.areNotificationsPermitted()

    fun refreshNotificationPermissionState() {
        pushManager.refreshPermissionState()
    }

    fun requestOpenChannel(channelId: String) {
        _state.update { it.copy(openChannelRequest = ChannelOpenRequest(channelId, System.nanoTime())) }
    }

    fun consumeOpenChannel() {
        _state.update { it.copy(openChannelRequest = null) }
    }
}
