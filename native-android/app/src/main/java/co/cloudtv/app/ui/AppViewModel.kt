package co.cloudtv.app.ui

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.cloudtv.app.AppContainer
import co.cloudtv.app.BuildConfig
import co.cloudtv.app.data.Account
import co.cloudtv.app.data.AccountProfile
import co.cloudtv.app.data.AppBackup
import co.cloudtv.app.data.AppSettings
import co.cloudtv.app.data.BackupCodec
import co.cloudtv.app.data.Category
import co.cloudtv.app.data.DownloadRecord
import co.cloudtv.app.data.Episode
import co.cloudtv.app.data.FootballFixture
import co.cloudtv.app.data.FootballLeagueStandings
import co.cloudtv.app.data.LibraryState
import co.cloudtv.app.data.Movie
import co.cloudtv.app.data.ProviderCodeProfile
import co.cloudtv.app.data.Series
import co.cloudtv.app.data.UserPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class AppUiState(
    val accounts: List<Account> = emptyList(),
    val activeAccount: Account? = null,
    val profile: AccountProfile? = null,
    val library: LibraryState = LibraryState.NoAccount,
    val prefs: UserPrefs = UserPrefs(),
    val settings: AppSettings = AppSettings(),
    val downloads: List<DownloadRecord> = emptyList(),
    val plusPurchased: Boolean = false,
    val plusProductPrice: String? = null,
    val productsUnavailable: Boolean = false,
    val billingMessage: String? = null,
    val authPrompt: Account? = null,
    val providerCodeProfile: ProviderCodeProfile? = null,
    val locked: Boolean = false,
) {
    val plusActive: Boolean get() = plusPurchased || settings.localTrialActive
}

class AppViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.repository
    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    private var wasBackgrounded = false

    init {
        val initialSettings = repo.settings.value
        _state.value = AppUiState(
            accounts = repo.accounts.value,
            activeAccount = repo.activeAccount.value,
            profile = repo.profile.value,
            library = repo.library.value,
            prefs = repo.prefs.value,
            settings = initialSettings,
            downloads = repo.downloads.records.value,
            plusPurchased = container.billing.plus.value,
            plusProductPrice = container.billing.productPrice.value,
            productsUnavailable = container.billing.productsUnavailable.value,
            billingMessage = container.billing.statusMessage.value,
            authPrompt = repo.authPrompt.value,
            providerCodeProfile = repo.providerCodeProfile.value,
            locked = initialSettings.pinEnabled && container.store.getPin() != null,
        )
        viewModelScope.launch { repo.accounts.collect { v -> _state.update { it.copy(accounts = v) } } }
        viewModelScope.launch { repo.activeAccount.collect { v -> _state.update { it.copy(activeAccount = v) } } }
        viewModelScope.launch { repo.profile.collect { v -> _state.update { it.copy(profile = v) } } }
        viewModelScope.launch { repo.library.collect { v -> _state.update { it.copy(library = v) } } }
        viewModelScope.launch { repo.prefs.collect { v -> _state.update { it.copy(prefs = v) } } }
        viewModelScope.launch { repo.settings.collect { v -> _state.update { it.copy(settings = v) } } }
        viewModelScope.launch { repo.authPrompt.collect { v -> _state.update { it.copy(authPrompt = v) } } }
        viewModelScope.launch { repo.providerCodeProfile.collect { v -> _state.update { it.copy(providerCodeProfile = v) } } }
        viewModelScope.launch {
            repo.downloads.records.collect { v -> _state.update { it.copy(downloads = v) } }
        }
        viewModelScope.launch {
            container.billing.plus.collect { v -> _state.update { it.copy(plusPurchased = v) } }
        }
        viewModelScope.launch {
            container.billing.productPrice.collect { v -> _state.update { it.copy(plusProductPrice = v) } }
        }
        viewModelScope.launch {
            container.billing.productsUnavailable.collect { v -> _state.update { it.copy(productsUnavailable = v) } }
        }
        viewModelScope.launch {
            container.billing.statusMessage.collect { v -> _state.update { it.copy(billingMessage = v) } }
        }
    }

    // ---------- Accounts ----------

    fun addAccount(host: String, username: String, password: String, name: String, onResult: (Result<Account>) -> Unit) {
        viewModelScope.launch {
            onResult(repo.addAccount(host, username, password, name))
        }
    }

    fun selectAccount(accountId: String) = repo.selectAccount(accountId)

    fun removeAccount(accountId: String) = repo.removeAccount(accountId)

    fun refreshLibrary() = repo.refreshLibrary(silent = false)

    fun setAccountPassword(accountId: String, password: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(repo.setAccountPassword(accountId, password))
        }
    }

    fun accountHasPassword(accountId: String): Boolean = repo.hasPassword(accountId)

    // ---------- Settings & prefs ----------

    fun updateSettings(transform: (AppSettings) -> AppSettings) = repo.updateSettings(transform)

    fun setLanguage(language: String) = repo.setLanguage(language)

    fun toggleFavorite(type: String, id: String, title: String, image: String) = repo.toggleFavorite(type, id, title, image)

    fun isFavorite(type: String, id: String): Boolean = repo.isFavorite(type, id)

    fun setCategoryHidden(type: String, categoryId: String, hidden: Boolean) = repo.setCategoryHidden(type, categoryId, hidden)

    fun moveCategory(type: String, categories: List<Category>, categoryId: String, direction: Int) =
        repo.moveCategory(type, categories, categoryId, direction)

    fun deleteHistory(key: String) = repo.deleteHistory(key)

    fun clearHistory() = repo.clearHistory()

    fun markHistoryWatched(key: String, watched: Boolean) = repo.markHistoryWatched(key, watched)

    fun markEpisodeWatched(seriesId: String, episode: Episode, watched: Boolean) = repo.markEpisodeWatched(seriesId, episode, watched)

    // ---------- Details ----------

    suspend fun loadMovieDetail(movie: Movie): Result<Movie> = repo.loadMovieDetail(movie)

    suspend fun loadSeriesDetail(series: Series): Result<co.cloudtv.app.data.SeriesDetail> = repo.loadSeriesDetail(series)

    // ---------- Plus & billing ----------

    fun subscribe(activity: Activity): Boolean = container.billing.purchase(activity)

    fun restorePurchases() {
        container.billing.restore()
    }

    fun refreshBilling() = container.billing.refresh()

    fun clearBillingMessage() = container.billing.clearMessage()

    fun startLocalTrial() {
        repo.updateSettings { it.copy(plusLocalTrialStart = System.currentTimeMillis()) }
    }

    // ---------- Downloads ----------

    fun downloadMovie(movie: Movie): Result<DownloadRecord> = repo.enqueueMovieDownload(movie)

    fun downloadEpisode(series: Series, episode: Episode): Result<DownloadRecord> = repo.enqueueEpisodeDownload(series, episode)

    fun pauseDownload(id: String) = container.downloadManager.pause(id)

    fun resumeDownload(id: String) = container.downloadManager.resume(id)

    fun retryDownload(id: String) = container.downloadManager.retry(id)

    fun deleteDownload(id: String) = container.downloadManager.delete(id)

    // ---------- PIN lock ----------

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

    // ---------- Optional services ----------

    fun lookupProviderCode(code: String, onResult: (Result<ProviderCodeProfile>) -> Unit) {
        viewModelScope.launch {
            onResult(repo.lookupProviderCode(code))
        }
    }

    suspend fun loadFootballFixtures(date: String): Result<List<FootballFixture>> = repo.loadFootballFixtures(date)

    suspend fun loadFootballStandings(): Result<FootballLeagueStandings?> = repo.loadFootballStandings()

    fun footballConfigured(): Boolean = repo.footballConfigured()

    // ---------- Backup ----------

    fun exportBackup(): File = repo.exportBackupToFile()

    fun uploadBackup(onResult: (Result<Unit>) -> Unit) {
        val json = BackupCodec.encode(repo.createBackup())
        viewModelScope.launch { onResult(repo.uploadBackup(json)) }
    }

    fun fetchRemoteBackup(onResult: (Result<AppBackup>) -> Unit) {
        viewModelScope.launch { onResult(repo.fetchRemoteBackup()) }
    }

    fun importBackup(backup: AppBackup, mode: BackupCodec.MergeMode) = repo.importBackup(backup, mode)

    fun decodeBackup(json: String): AppBackup? = BackupCodec.decode(json)

    fun seedQaIfNeeded(intent: android.content.Intent?) {
        if (!co.cloudtv.app.BuildConfig.DEBUG) return
        if (intent?.getBooleanExtra("co.cloudtv.app.extra.QA_SEED", false) != true) return
        repo.debugSeedDemo()
    }
}
