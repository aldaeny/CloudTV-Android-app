package co.cloudtv.app.ui

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.cloudtv.app.AppContainer
import co.cloudtv.app.BuildConfig
import co.cloudtv.app.data.Account
import co.cloudtv.app.data.AccountProfile
import co.cloudtv.app.data.AppSettings
import co.cloudtv.app.data.Category
import co.cloudtv.app.data.EpgProgramme
import co.cloudtv.app.data.LibraryState
import co.cloudtv.app.data.LiveChannel
import co.cloudtv.app.data.UserPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

data class AppUiState(
    val accounts: List<Account> = emptyList(),
    val activeAccount: Account? = null,
    val profile: AccountProfile? = null,
    val library: LibraryState = LibraryState.NoAccount,
    val prefs: UserPrefs = UserPrefs(),
    val settings: AppSettings = AppSettings(),
    val authPrompt: Account? = null,
    val locked: Boolean = false,
    val programmeNames: Map<String, String> = emptyMap(),
)

class AppViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.repository
    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    private var wasBackgrounded = false
    private val epgSemaphore = Semaphore(4)

    init {
        val initialSettings = repo.settings.value
        _state.value = AppUiState(
            accounts = repo.accounts.value,
            activeAccount = repo.activeAccount.value,
            profile = repo.profile.value,
            library = repo.library.value,
            prefs = repo.prefs.value,
            settings = initialSettings,
            authPrompt = repo.authPrompt.value,
            locked = initialSettings.pinEnabled && container.store.getPin() != null,
        )
        viewModelScope.launch { repo.accounts.collect { v -> _state.update { it.copy(accounts = v) } } }
        viewModelScope.launch {
            repo.activeAccount.collect { v ->
                _state.update { it.copy(activeAccount = v, programmeNames = emptyMap()) }
            }
        }
        viewModelScope.launch { repo.profile.collect { v -> _state.update { it.copy(profile = v) } } }
        viewModelScope.launch { repo.library.collect { v -> _state.update { it.copy(library = v) } } }
        viewModelScope.launch { repo.prefs.collect { v -> _state.update { it.copy(prefs = v) } } }
        viewModelScope.launch {
            repo.settings.collect { v ->
                _state.update { current ->
                    val keepProgramme = current.settings.showCurrentProgramme == v.showCurrentProgramme
                    current.copy(settings = v, programmeNames = if (keepProgramme) current.programmeNames else emptyMap())
                }
            }
        }
        viewModelScope.launch { repo.authPrompt.collect { v -> _state.update { it.copy(authPrompt = v) } } }
    }

    // ---------- Accounts ----------

    fun addAccount(host: String, username: String, password: String, name: String, onResult: (Result<Account>) -> Unit) {
        viewModelScope.launch { onResult(repo.addAccount(host, username, password, name)) }
    }

    fun selectAccount(accountId: String) = repo.selectAccount(accountId)

    fun removeAccount(accountId: String) = repo.removeAccount(accountId)

    fun refreshLibrary() = repo.refreshLibrary(silent = false)

    fun setAccountPassword(accountId: String, password: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch { onResult(repo.setAccountPassword(accountId, password)) }
    }

    // ---------- Settings / language / PIN ----------

    fun updateSettings(transform: (AppSettings) -> AppSettings) = repo.updateSettings(transform)

    fun setLanguage(language: String) = repo.setLanguage(language)

    fun verifyPin(pin: String): Boolean {
        val stored = container.store.getPin() ?: return false
        return if (stored == pin) {
            _state.update { it.copy(locked = false) }
            true
        } else false
    }

    fun hasPin(): Boolean = container.store.getPin() != null

    fun setPin(pin: String) {
        container.store.savePin(pin)
        repo.updateSettings { it.copy(pinEnabled = true) }
        _state.update { it.copy(locked = false) }
    }

    fun removePin() {
        container.store.clearPin()
        repo.updateSettings { it.copy(pinEnabled = false) }
        _state.update { it.copy(locked = false) }
    }

    fun onAppBackgrounded() {
        wasBackgrounded = true
    }

    fun onAppForegrounded() {
        if (!wasBackgrounded) return
        wasBackgrounded = false
        val settings = repo.settings.value
        if (settings.pinEnabled && settings.pinLockOnBackground && container.store.getPin() != null) {
            _state.update { it.copy(locked = true) }
        }
    }

    // ---------- Live preferences ----------

    fun toggleFavorite(channel: LiveChannel) = repo.toggleFavorite(channel)

    fun removeFavorite(channelId: String) = repo.removeFavorite(channelId)

    fun isFavorite(channelId: String): Boolean = repo.isFavorite(channelId)

    fun removeHistory(channelId: String) = repo.removeHistory(channelId)

    fun clearHistory() = repo.clearHistory()

    fun setCategoryHidden(categoryId: String, hidden: Boolean) = repo.setCategoryHidden(categoryId, hidden)

    fun moveCategory(categories: List<Category>, categoryId: String, direction: Int) =
        repo.moveCategory(categories, categoryId, direction)

    fun setCategoryOrder(orderedIds: List<String>) = repo.setCategoryOrder(orderedIds)

    // ---------- Guide / EPG ----------

    suspend fun loadChannelGuide(channel: LiveChannel, force: Boolean = false): Result<List<EpgProgramme>> =
        repo.loadChannelGuide(channel, force)

    fun catchupUrl(channel: LiveChannel, programme: EpgProgramme): String? = repo.catchupUrl(channel, programme)

    fun loadProgrammeNames(channels: List<LiveChannel>) {
        val settings = _state.value.settings
        if (!settings.showCurrentProgramme || !settings.epgEnabled || settings.powerSaving) return
        val known = _state.value.programmeNames
        val missing = channels.filter { it.epgChannelId.isNotBlank() && !known.containsKey(it.id) }
        for (channel in missing) {
            _state.update { it.copy(programmeNames = it.programmeNames + (channel.id to "")) }
            viewModelScope.launch {
                val name = epgSemaphore.withPermit { repo.currentProgramme(channel)?.title.orEmpty() }
                _state.update { s -> s.copy(programmeNames = s.programmeNames + (channel.id to name)) }
            }
        }
    }

    fun seedQaIfNeeded(intent: Intent?) {
        if (!BuildConfig.DEBUG) return
        if (intent?.getBooleanExtra("co.cloudtv.app.extra.QA_SEED", false) != true) return
        repo.debugSeedDemo()
    }
}
