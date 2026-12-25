package co.cloudtv.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface LibraryState {
    data object NoAccount : LibraryState
    data object Loading : LibraryState
    data class Ready(
        val cache: LibraryCache,
        val refreshing: Boolean = false,
        val error: String? = null,
    ) : LibraryState

    data class Error(val message: String) : LibraryState
}

/** Live-TV repository: live categories, live channels, favourites, recent channels and EPG. */
class AppRepository(
    private val store: AppStore,
    private val api: XtreamService,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    val settings = MutableStateFlow(store.loadSettings())
    val accounts = MutableStateFlow(store.loadAccounts())
    val activeAccount = MutableStateFlow<Account?>(null)
    val profile = MutableStateFlow<AccountProfile?>(null)
    val library = MutableStateFlow<LibraryState>(LibraryState.NoAccount)
    val prefs = MutableStateFlow(UserPrefs())
    val authPrompt = MutableStateFlow<Account?>(null)

    @Volatile
    private var qaSeedActive: Boolean = false
    private val guideCache = HashMap<String, Pair<Long, List<EpgProgramme>>>()

    init {
        syncLanguage(settings.value.language)
        scope.launch {
            if (qaSeedActive) return@launch
            val initial = accounts.value.firstOrNull { it.id == settings.value.activeAccountId } ?: accounts.value.firstOrNull()
            if (initial != null) activate(initial) else library.value = LibraryState.NoAccount
        }
    }

    private fun syncLanguage(language: String) {
        if (store.savedLanguage() != language) store.saveLanguage(language)
    }

    // ---------- Accounts ----------

    suspend fun addAccount(host: String, username: String, password: String, name: String): Result<Account> {
        val authResult = api.authenticate(host.trim(), username.trim(), password)
        val auth = authResult.getOrElse { return Result.failure(it) }
        val normalizedHost = UrlUtils.extractHost(host) ?: host.trim()
        val account = Account(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifEmpty { username.trim() },
            host = normalizedHost,
            username = username.trim(),
            createdAt = System.currentTimeMillis(),
        )
        store.setPassword(account.id, password)
        store.saveProfile(account.id, auth.profile)
        val updated = accounts.value + account
        accounts.value = updated
        store.saveAccounts(updated)
        updateSettings { it.copy(activeAccountId = account.id, prefillHost = "") }
        activate(account)
        return Result.success(account)
    }

    fun selectAccount(accountId: String) {
        val account = accounts.value.firstOrNull { it.id == accountId } ?: return
        updateSettings { it.copy(activeAccountId = accountId) }
        activate(account)
    }

    fun removeAccount(accountId: String) {
        val updated = accounts.value.filterNot { it.id == accountId }
        accounts.value = updated
        store.saveAccounts(updated)
        store.removePassword(accountId)
        store.deleteCache(accountId)
        store.deletePrefs(accountId)
        if (activeAccount.value?.id == accountId) {
            val next = updated.firstOrNull { it.id == settings.value.activeAccountId } ?: updated.firstOrNull()
            if (next != null) {
                updateSettings { it.copy(activeAccountId = next.id) }
                activate(next)
            } else {
                activeAccount.value = null
                profile.value = null
                prefs.value = UserPrefs()
                library.value = LibraryState.NoAccount
                authPrompt.value = null
                updateSettings { it.copy(activeAccountId = null) }
            }
        }
    }

    fun hasPassword(accountId: String): Boolean = store.getPassword(accountId) != null

    fun passwordFor(accountId: String): String? = store.getPassword(accountId)

    suspend fun setAccountPassword(accountId: String, password: String): Result<Unit> {
        val account = accounts.value.firstOrNull { it.id == accountId }
            ?: return Result.failure(XtreamException("Account not found."))
        val authResult = api.authenticate(account.host, account.username, password)
        val auth = authResult.getOrElse { return Result.failure(it) }
        store.setPassword(accountId, password)
        store.saveProfile(accountId, auth.profile)
        if (activeAccount.value?.id == accountId) {
            profile.value = auth.profile
            authPrompt.value = null
            library.value = LibraryState.Loading
            refreshLibraryInternal(silent = false)
        }
        return Result.success(Unit)
    }

    private fun activate(account: Account) {
        activeAccount.value = account
        profile.value = store.loadProfile(account.id)
        prefs.value = store.loadPrefs(account.id)
        guideCache.clear()
        val password = store.getPassword(account.id)
        if (password == null) {
            authPrompt.value = account
            library.value = LibraryState.Error("Enter the playlist password to continue.")
            return
        }
        authPrompt.value = null
        val cache = store.loadCache(account.id)
        if (cache != null) {
            library.value = LibraryState.Ready(cache)
            if (System.currentTimeMillis() - cache.fetchedAt > LibraryCache.MAX_AGE_MS && !settings.value.powerSaving) {
                refreshLibrary(silent = true)
            }
        } else {
            library.value = LibraryState.Loading
            refreshLibrary(silent = false)
        }
    }

    // ---------- Settings ----------

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(settings.value)
        settings.value = updated
        store.saveSettings(updated)
        syncLanguage(updated.language)
    }

    fun setLanguage(language: String) {
        updateSettings { it.copy(language = language) }
    }

    // ---------- Library ----------

    fun refreshLibrary(silent: Boolean = false) {
        scope.launch { refreshLibraryInternal(silent) }
    }

    private suspend fun refreshLibraryInternal(silent: Boolean) {
        val account = activeAccount.value ?: return
        val password = store.getPassword(account.id)
        if (password == null) {
            authPrompt.value = account
            return
        }
        val current = library.value
        if (!silent) {
            library.value = if (current is LibraryState.Ready) current.copy(refreshing = true, error = null) else LibraryState.Loading
        } else if (current is LibraryState.Ready) {
            library.value = current.copy(refreshing = true)
        }
        val result = fetchLibrary(account, password)
        if (activeAccount.value?.id != account.id) return
        result.fold(
            onSuccess = { cache ->
                store.saveCache(account.id, cache)
                library.value = LibraryState.Ready(cache)
            },
            onFailure = { error ->
                val message = error.message ?: "Could not load your library."
                val state = library.value
                library.value = if (state is LibraryState.Ready) state.copy(refreshing = false, error = message) else LibraryState.Error(message)
            }
        )
    }

    private suspend fun fetchLibrary(account: Account, password: String): Result<LibraryCache> = coroutineScope {
        val session = ensureSession(account, password)
            ?: return@coroutineScope Result.failure(XtreamException("Your provider session could not be renewed. Check the password and try again."))
        val base = session.activeBaseUrl
        try {
            val categories = async { api.fetchLiveCategories(base, account.username, password).getOrThrow() }
            val channels = async { api.fetchLiveChannels(base, account.username, password).getOrThrow() }
            val cache = LibraryCache(
                fetchedAt = System.currentTimeMillis(),
                categories = categories.await(),
                channels = channels.await(),
            )
            Result.success(cache)
        } catch (e: Exception) {
            Result.failure(XtreamException(e.message ?: "Could not load your library from the provider."))
        }
    }

    private suspend fun ensureSession(account: Account, password: String): AccountProfile? {
        val current = profile.value ?: store.loadProfile(account.id)
        if (current != null && current.activeBaseUrl.isNotBlank()) {
            if (profile.value == null) profile.value = current
            return current
        }
        val auth = api.authenticate(account.host, account.username, password).getOrNull() ?: return null
        store.saveProfile(account.id, auth.profile)
        profile.value = auth.profile
        return auth.profile
    }

    private fun activeCredentials(): Triple<Account, String, String>? {
        val account = activeAccount.value ?: return null
        val password = store.getPassword(account.id) ?: return null
        val base = (profile.value ?: store.loadProfile(account.id))?.activeBaseUrl?.takeIf { it.isNotBlank() } ?: return null
        return Triple(account, password, base)
    }

    // ---------- Favourites / recent / categories ----------

    private fun updateActivePrefs(transform: (UserPrefs) -> UserPrefs) {
        val account = activeAccount.value ?: return
        val updated = transform(prefs.value)
        prefs.value = updated
        store.savePrefs(account.id, updated)
    }

    fun toggleFavorite(channel: LiveChannel) {
        updateActivePrefs { p ->
            if (p.favorites.any { it.id == channel.id }) CatalogPolicy.removeFavorite(p, channel.id)
            else CatalogPolicy.addFavorite(p, channel, System.currentTimeMillis())
        }
    }

    fun removeFavorite(channelId: String) {
        updateActivePrefs { p -> CatalogPolicy.removeFavorite(p, channelId) }
    }

    fun isFavorite(channelId: String): Boolean = prefs.value.favorites.any { it.id == channelId }

    fun recordWatched(channel: LiveChannel) {
        updateActivePrefs { p -> CatalogPolicy.addRecent(p, channel, System.currentTimeMillis()) }
    }

    fun removeHistory(channelId: String) {
        updateActivePrefs { p -> CatalogPolicy.removeRecent(p, channelId) }
    }

    fun clearHistory() {
        updateActivePrefs { p -> CatalogPolicy.clearHistory(p) }
    }

    fun setCategoryHidden(categoryId: String, hidden: Boolean) {
        updateActivePrefs { p -> CatalogPolicy.setCategoryHidden(p, categoryId, hidden) }
    }

    fun setCategoryOrder(orderedIds: List<String>) {
        updateActivePrefs { p -> CatalogPolicy.setCategoryOrder(p, orderedIds) }
    }

    fun moveCategory(categories: List<Category>, categoryId: String, direction: Int) {
        updateActivePrefs { p -> CatalogPolicy.moveCategory(p, categories, categoryId, direction) }
    }

    // ---------- Playback resolution ----------

    fun resolveStreamUrl(channel: LiveChannel, account: Account, password: String): String? {
        val session = profile.value ?: store.loadProfile(account.id) ?: return null
        val base = session.activeBaseUrl.ifBlank { return null }
        return UrlUtils.buildLiveUrl(
            base = base,
            username = account.username,
            password = password,
            streamId = channel.id,
            extension = UrlUtils.liveExtension(session.user.allowedFormats),
        )
    }

    fun channelTimezone(): String {
        val account = activeAccount.value ?: return "UTC"
        val session = profile.value ?: store.loadProfile(account.id)
        return session?.server?.timezone?.takeIf { it.isNotBlank() } ?: "UTC"
    }

    fun catchupUrl(channel: LiveChannel, programme: EpgProgramme): String? {
        if (!channel.tvArchive) return null
        val creds = activeCredentials() ?: return null
        return UrlUtils.buildCatchupUrl(
            base = creds.third,
            username = creds.first.username,
            password = creds.second,
            durationMinutes = programme.durationMinutes,
            programmeStartMs = programme.startMs,
            streamId = channel.id,
            timeZoneId = channelTimezone(),
        )
    }

    // ---------- EPG ----------

    suspend fun loadChannelGuide(channel: LiveChannel, force: Boolean = false): Result<List<EpgProgramme>> {
        if (!settings.value.epgEnabled) return Result.success(emptyList())
        val key = "${activeAccount.value?.id}:${channel.id}"
        val cached = guideCache[key]
        if (!force && cached != null && System.currentTimeMillis() - cached.first < GUIDE_TTL_MS) {
            return Result.success(cached.second)
        }
        val creds = activeCredentials()
            ?: return Result.failure(XtreamException("Your session is not ready. Refresh your library."))
        val result = api.fetchShortEpg(
            baseUrl = creds.third,
            username = creds.first.username,
            password = creds.second,
            streamId = channel.id,
            limit = 12,
            timeZoneId = channelTimezone(),
        )
        result.onSuccess { guideCache[key] = System.currentTimeMillis() to it }
        return result
    }

    suspend fun currentProgramme(channel: LiveChannel): EpgProgramme? {
        if (!settings.value.showCurrentProgramme || !settings.value.epgEnabled) return null
        val programmes = loadChannelGuide(channel).getOrNull().orEmpty()
        val now = System.currentTimeMillis()
        return programmes.firstOrNull { it.isOnNow(now) }
    }

    // ---------- Debug/QA seed ----------

    /**
     * Debug/QA-only fixture used by emulator screenshot runs (triggered explicitly by a debug
     * intent extra). It never runs in normal launches and is never persisted to disk.
     */
    fun debugSeedDemo() {
        qaSeedActive = true
        val now = System.currentTimeMillis()
        val categoryNames = listOf("News", "Sports", "Entertainment", "Kids", "Music", "Documentary", "Lifestyle", "Science")
        val categories = categoryNames.mapIndexed { index, name -> Category("cat-${index + 1}", name) }
        val channelSeed = listOf(
            "News 24 HD" to 0, "World News" to 0, "News Wire" to 0,
            "Sports One HD" to 1, "Sports Two" to 1, "Arena Sports" to 1, "Fight Night TV" to 1,
            "Cinema Live" to 2, "Drama Live" to 2, "Variety TV" to 2,
            "Kids Planet" to 3, "Cartoon World" to 3,
            "Music Hits" to 4, "Concert Hall" to 4,
            "Documentary+" to 5, "Nature Channel" to 5,
            "Lifestyle TV" to 6, "Chef Live" to 6,
            "Science Now" to 7, "History Live" to 7,
        )
        val channels = channelSeed.mapIndexed { index, (name, catIndex) ->
            LiveChannel(
                id = "10${index + 1}",
                name = name,
                number = index + 1,
                categoryId = categories[catIndex].id,
                epgChannelId = "epg$index",
                tvArchive = index % 4 == 0,
                tvArchiveDuration = 7,
                added = now - index * 86_400_000L,
            )
        }
        val account = Account("qa-account", "QA Playlist", "demo.provider", "demo", now)
        val prefs = UserPrefs(
            favorites = listOf(
                FavoriteItem(channels[2].id, channels[2].name, addedAt = now - 1_000L),
                FavoriteItem(channels[0].id, channels[0].name, addedAt = now - 2_000L),
            ),
            history = listOf(
                RecentChannel(channels[3].id, channels[3].name, watchedAt = now - 60_000L),
                RecentChannel(channels[1].id, channels[1].name, watchedAt = now - 3_600_000L),
                RecentChannel(channels[5].id, channels[5].name, watchedAt = now - 7_200_000L),
            ),
        )
        val profile = AccountProfile(
            user = UserInfo(
                auth = true,
                status = "Active",
                expDate = now / 1000L + 5L * 86_400L,
                maxConnections = 2,
                allowedFormats = listOf("m3u8", "ts"),
                username = "demo",
            ),
            server = ServerInfo(url = "demo.provider", port = "8080", timezone = "UTC"),
            activeBaseUrl = "http://demo.provider:8080",
        )
        accounts.value = listOf(account)
        activeAccount.value = account
        this.profile.value = profile
        this.prefs.value = prefs
        library.value = LibraryState.Ready(LibraryCache(fetchedAt = now, categories = categories, channels = channels))
        settings.update { it.copy(activeAccountId = account.id, showCurrentProgramme = false, prefillHost = "") }
    }

    companion object {
        private const val GUIDE_TTL_MS = 5L * 60 * 1000
    }
}
