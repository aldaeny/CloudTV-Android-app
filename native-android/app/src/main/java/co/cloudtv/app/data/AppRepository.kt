package co.cloudtv.app.data

import co.cloudtv.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.net.SocketTimeoutException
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

class AppRepository(
    private val store: AppStore,
    private val api: XtreamService,
    private val client: OkHttpClient,
    val downloads: DownloadManager,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val providerCodeClient = ProviderCodeClient(client)
    private val enrichmentClient = EnrichmentClient(client)
    private val footballClient = FootballClient(client)

    val settings = MutableStateFlow(store.loadSettings().let { s ->
        if (s.providerCodeUrl.isBlank() && BuildConfig.DEFAULT_PROVIDER_CODE_URL.isNotBlank()) s.copy(providerCodeUrl = BuildConfig.DEFAULT_PROVIDER_CODE_URL) else s
    })
    val accounts = MutableStateFlow(store.loadAccounts())
    val activeAccount = MutableStateFlow<Account?>(null)
    val profile = MutableStateFlow<AccountProfile?>(null)
    val library = MutableStateFlow<LibraryState>(LibraryState.NoAccount)
    val prefs = MutableStateFlow(UserPrefs())
    val authPrompt = MutableStateFlow<Account?>(null)
    val providerCodeProfile = MutableStateFlow<ProviderCodeProfile?>(null)

    private var xmltvCache: XmltvData? = store.loadXmltv()
    @Volatile
    private var qaSeedActive: Boolean = false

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
        updateSettings { it.copy(activeAccountId = account.id) }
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
            if (System.currentTimeMillis() - cache.fetchedAt > LibraryCache.MAX_AGE_MS && !settings.value.batterySaver) {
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
                val message = error.message ?: "Could not load the playlist."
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
            val liveCats = async { api.fetchCategories(base, account.username, password, "get_live_categories").getOrThrow() }
            val live = async { api.fetchLiveChannels(base, account.username, password).getOrThrow() }
            val vodCats = async { api.fetchCategories(base, account.username, password, "get_vod_categories").getOrThrow() }
            val movies = async { api.fetchMovies(base, account.username, password).getOrThrow() }
            val seriesCats = async { api.fetchCategories(base, account.username, password, "get_series_categories").getOrThrow() }
            val series = async { api.fetchSeriesList(base, account.username, password).getOrThrow() }
            val cache = LibraryCache(
                fetchedAt = System.currentTimeMillis(),
                liveCategories = liveCats.await(),
                liveChannels = live.await(),
                vodCategories = vodCats.await(),
                movies = movies.await(),
                seriesCategories = seriesCats.await(),
                series = series.await(),
            )
            Result.success(cache)
        } catch (e: Exception) {
            Result.failure(XtreamException(e.message ?: "Could not load the playlist from the provider."))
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

    // ---------- Favourites / history ----------

    private fun updateActivePrefs(transform: (UserPrefs) -> UserPrefs) {
        val account = activeAccount.value ?: return
        val updated = transform(prefs.value)
        prefs.value = updated
        store.savePrefs(account.id, updated)
    }

    fun toggleFavorite(type: String, id: String, title: String, image: String) {
        updateActivePrefs { p ->
            val exists = p.favorites.any { it.type == type && it.id == id }
            if (exists) {
                p.copy(favorites = p.favorites.filterNot { it.type == type && it.id == id })
            } else {
                p.copy(favorites = listOf(FavoriteItem(type, id, title, image, System.currentTimeMillis())) + p.favorites)
            }
        }
    }

    fun isFavorite(type: String, id: String): Boolean = prefs.value.favorites.any { it.type == type && it.id == id }

    fun historyKeyFor(type: String, id: String, seriesId: String = ""): String =
        if (type == HistoryEntry.TYPE_EPISODE) "series:$seriesId" else "$type:$id"

    fun findHistory(item: PlaybackItem): HistoryEntry? {
        val key = historyKeyFor(item.type, item.id, item.seriesId)
        return prefs.value.history.firstOrNull { it.key == key }
    }

    fun recordProgress(item: PlaybackItem, positionMs: Long, durationMs: Long) {
        val account = activeAccount.value ?: return
        val now = System.currentTimeMillis()
        val isLive = item.type == PlaybackItem.TYPE_LIVE
        val safePosition = if (isLive) 0L else positionMs.coerceAtLeast(0L)
        val safeDuration = if (isLive) 0L else durationMs.coerceAtLeast(0L)
        val watched = !isLive && CatalogPolicy.shouldMarkWatched(safePosition, safeDuration)
        val key = historyKeyFor(item.type, item.id, item.seriesId)
        val entry = HistoryEntry(
            type = item.type,
            id = item.id,
            seriesId = item.seriesId,
            season = item.season,
            episodeNum = item.episodeNum,
            title = item.title,
            parentTitle = item.parentTitle,
            image = item.image,
            containerExtension = item.containerExtension,
            positionMs = safePosition,
            durationMs = safeDuration,
            watched = watched,
            updatedAt = now,
        )
        updateActivePrefs { p ->
            val filtered = p.history.filterNot { it.key == key }
            val watchedList = if (watched && item.type == PlaybackItem.TYPE_EPISODE) {
                (p.watchedEpisodes + "$item.seriesId:${item.id}").distinct()
            } else p.watchedEpisodes
            p.copy(history = (listOf(entry) + filtered).take(200), watchedEpisodes = watchedList)
        }
        // Touch account for clarity; credentials stay in secure storage.
        account.id
    }

    fun markHistoryWatched(key: String, watched: Boolean) {
        updateActivePrefs { p ->
            val updatedHistory = p.history.map { entry ->
                if (entry.key == key) {
                    entry.copy(
                        watched = watched,
                        positionMs = if (watched) entry.durationMs else 0L,
                        updatedAt = System.currentTimeMillis(),
                    )
                } else entry
            }
            val matched = p.history.firstOrNull { it.key == key }
            val watchedEpisodes = if (matched != null && matched.type == HistoryEntry.TYPE_EPISODE) {
                val id = "${matched.seriesId}:${matched.id}"
                if (watched) (p.watchedEpisodes + id).distinct() else p.watchedEpisodes.filterNot { it == id }
            } else p.watchedEpisodes
            p.copy(history = updatedHistory, watchedEpisodes = watchedEpisodes)
        }
    }

    fun isEpisodeWatched(seriesId: String, episodeId: String): Boolean =
        prefs.value.watchedEpisodes.contains("$seriesId:$episodeId")

    fun markEpisodeWatched(seriesId: String, episode: Episode, watched: Boolean) {
        updateActivePrefs { p ->
            val id = "$seriesId:${episode.id}"
            val list = if (watched) (p.watchedEpisodes + id).distinct() else p.watchedEpisodes.filterNot { it == id }
            val history = p.history.map { entry ->
                if (entry.type == HistoryEntry.TYPE_EPISODE && entry.seriesId == seriesId && entry.id == episode.id) {
                    entry.copy(watched = watched, positionMs = if (watched) entry.durationMs else 0L, updatedAt = System.currentTimeMillis())
                } else entry
            }
            p.copy(watchedEpisodes = list, history = history)
        }
    }

    fun deleteHistory(key: String) {
        updateActivePrefs { p -> p.copy(history = p.history.filterNot { it.key == key }) }
    }

    fun clearHistory() {
        updateActivePrefs { p -> p.copy(history = emptyList()) }
    }

    // ---------- Categories ----------

    fun setCategoryHidden(type: String, categoryId: String, hidden: Boolean) {
        updateActivePrefs { p -> CatalogPolicy.setCategoryHidden(p, type, categoryId, hidden) }
    }

    fun moveCategory(type: String, categories: List<Category>, categoryId: String, direction: Int) {
        updateActivePrefs { p -> CatalogPolicy.moveCategory(p, type, categories, categoryId, direction) }
    }

    // ---------- Details ----------

    private suspend fun enrich(type: String, title: String, year: String): ExtraMetadata? {
        val s = settings.value
        if (!s.metadataEnabled || s.tmdbApiKey.isBlank()) return null
        return enrichmentClient.enrich(type, title, year, s.tmdbApiKey, s.mdblistApiKey)
    }

    suspend fun loadMovieDetail(movie: Movie): Result<Movie> {
        val creds = activeCredentials() ?: return Result.failure(XtreamException("Your session is not ready. Refresh the playlist."))
        val infoResult = api.fetchMovieInfo(creds.third, creds.first.username, creds.second, movie)
        val fromXtream = infoResult.getOrElse { return Result.failure(it) }
        val extra = enrich("movie", fromXtream.name, fromXtream.year)
        val merged = if (extra == null) fromXtream else fromXtream.copy(
            plot = fromXtream.plot.ifBlank { extra.overview },
            cast = fromXtream.cast.ifBlank { extra.cast },
            director = fromXtream.director.ifBlank { extra.director },
            duration = fromXtream.duration.ifBlank { extra.runtime },
            genre = fromXtream.genre.ifBlank { extra.genres },
            rating = fromXtream.rating.ifBlank { extra.rating },
            icon = fromXtream.icon.ifBlank { extra.poster },
            backdrop = fromXtream.backdrop.ifBlank { extra.backdrop },
            youtubeTrailer = fromXtream.youtubeTrailer.ifBlank { extra.trailer },
            extraRating = extra.mdblistScore,
        )
        return Result.success(merged)
    }

    suspend fun loadSeriesDetail(series: Series): Result<SeriesDetail> {
        val creds = activeCredentials() ?: return Result.failure(XtreamException("Your session is not ready. Refresh the playlist."))
        val detailResult = api.fetchSeriesInfo(creds.third, creds.first.username, creds.second, series)
        val detail = detailResult.getOrElse { return Result.failure(it) }
        val extra = enrich("series", detail.series.name, detail.series.releaseDate)
        val mergedSeries = if (extra == null) detail.series else detail.series.copy(
            plot = detail.series.plot.ifBlank { extra.overview },
            cast = detail.series.cast.ifBlank { extra.cast },
            director = detail.series.director.ifBlank { extra.director },
            genre = detail.series.genre.ifBlank { extra.genres },
            rating = detail.series.rating.ifBlank { extra.rating },
            cover = detail.series.cover.ifBlank { extra.poster },
            backdrop = detail.series.backdrop.ifBlank { extra.backdrop },
            extraRating = extra.mdblistScore,
        )
        return Result.success(detail.copy(series = mergedSeries))
    }

    // ---------- Playback resolution ----------

    fun resolveStreamUrl(item: PlaybackItem, account: Account, password: String): String? {
        if (!item.streamUrlOverride.isNullOrBlank()) return item.streamUrlOverride
        val session = profile.value ?: store.loadProfile(account.id) ?: return null
        val base = session.activeBaseUrl.ifBlank { return null }
        val direct = when (item.type) {
            PlaybackItem.TYPE_LIVE -> UrlUtils.buildLiveUrl(
                base, account.username, password, item.id, UrlUtils.liveExtension(session.user.allowedFormats)
            )
            PlaybackItem.TYPE_MOVIE -> UrlUtils.buildMovieUrl(base, account.username, password, item.id, item.containerExtension)
            PlaybackItem.TYPE_EPISODE -> UrlUtils.buildEpisodeUrl(base, account.username, password, item.id, item.containerExtension)
            else -> null
        } ?: return null
        return applyRelay(direct)
    }

    private fun applyRelay(direct: String): String {
        val s = settings.value
        val accountId = activeAccount.value?.id
        val relayActive = s.relayUrl.isNotBlank() && s.relayConsent && s.relayCode.isNotBlank() &&
            accountId != null && s.relayEnabledAccounts.contains(accountId)
        if (!relayActive) return direct
        return "${s.relayUrl.trim().trimEnd('/')}/play?code=${UrlUtils.encode(s.relayCode)}&url=${UrlUtils.encode(direct)}"
    }

    // ---------- EPG ----------

    fun channelTimezone(): String {
        val account = activeAccount.value ?: return "UTC"
        val session = profile.value ?: store.loadProfile(account.id)
        return session?.server?.timezone?.takeIf { it.isNotBlank() } ?: "UTC"
    }

    suspend fun loadChannelGuide(channel: LiveChannel): Result<List<EpgProgramme>> {
        if (!settings.value.epgEnabled) return Result.success(emptyList())
        val creds = activeCredentials() ?: return Result.failure(XtreamException("Your session is not ready."))
        val timezone = channelTimezone()
        val apiResult = api.fetchShortEpg(creds.third, creds.first.username, creds.second, channel.id, 12, timezone)
        val fromApi = apiResult.getOrNull().orEmpty()
        if (fromApi.isNotEmpty()) return Result.success(fromApi)
        if (channel.epgChannelId.isNotBlank()) {
            val xmltv = loadXmltv().getOrNull()
            val fromXml = xmltv?.get(channel.epgChannelId).orEmpty()
            if (fromXml.isNotEmpty()) return Result.success(fromXml)
        }
        val failure = apiResult.exceptionOrNull()?.message
        return Result.failure(XtreamException(failure ?: "No programme guide is available for this channel."))
    }

    suspend fun loadXmltv(force: Boolean = false): Result<Map<String, List<EpgProgramme>>> = withContext(Dispatchers.IO) {
        val url = settings.value.xmltvUrl.trim()
        if (url.isEmpty()) return@withContext Result.success(emptyMap())
        val cached = xmltvCache
        if (!force && cached != null && cached.programmesByChannel.isNotEmpty() &&
            System.currentTimeMillis() - cached.fetchedAt < 30L * 60 * 1000
        ) {
            return@withContext Result.success(cached.programmesByChannel)
        }
        try {
            val request = Request.Builder().url(url).header("User-Agent", "CLOUDTV-Android/3.0").get().build()
            client.newCall(request).execute().use { res ->
                if (!res.isSuccessful) return@withContext Result.failure(XtreamException("XMLTV returned HTTP ${res.code}."))
                val xml = res.body?.string().orEmpty()
                val parsed = Epg.parseXmltv(xml)
                if (parsed.isEmpty()) {
                    Result.failure(XtreamException("No programmes were found in the XMLTV guide."))
                } else {
                    val data = XmltvData(System.currentTimeMillis(), parsed)
                    xmltvCache = data
                    store.saveXmltv(data)
                    Result.success(parsed)
                }
            }
        } catch (e: SocketTimeoutException) {
            Result.failure(XtreamException("The XMLTV guide timed out."))
        } catch (e: Exception) {
            Result.failure(XtreamException("Could not download the XMLTV guide."))
        }
    }

    fun catchupUrl(channel: LiveChannel, programme: EpgProgramme): String? {
        if (!channel.tvArchive) return null
        val creds = activeCredentials() ?: return null
        val url = UrlUtils.buildCatchupUrl(
            base = creds.third,
            username = creds.first.username,
            password = creds.second,
            durationMinutes = programme.durationMinutes,
            programmeStartMs = programme.startMs,
            streamId = channel.id,
            timeZoneId = channelTimezone(),
        )
        return applyRelay(url)
    }

    // ---------- Downloads (Plus-gated by the UI) ----------

    fun enqueueMovieDownload(movie: Movie): Result<DownloadRecord> {
        val account = activeAccount.value ?: return Result.failure(XtreamException("No active playlist."))
        val item = PlaybackItem.movie(movie)
        val url = resolveStreamUrl(item, account, store.getPassword(account.id).orEmpty())
            ?: return Result.failure(XtreamException("Could not build the download link."))
        val record = downloads.enqueue(
            accountId = account.id,
            type = PlaybackItem.TYPE_MOVIE,
            movieId = movie.id,
            title = movie.name,
            image = movie.icon,
            url = url,
            containerExtension = movie.containerExtension,
        )
        return Result.success(record)
    }

    fun enqueueEpisodeDownload(series: Series, episode: Episode): Result<DownloadRecord> {
        val account = activeAccount.value ?: return Result.failure(XtreamException("No active playlist."))
        val item = PlaybackItem.episode(series, episode)
        val url = resolveStreamUrl(item, account, store.getPassword(account.id).orEmpty())
            ?: return Result.failure(XtreamException("Could not build the download link."))
        val record = downloads.enqueue(
            accountId = account.id,
            type = PlaybackItem.TYPE_EPISODE,
            seriesId = series.id,
            season = episode.season,
            episodeNum = episode.episodeNum,
            title = series.name,
            parentTitle = episode.title,
            image = item.image,
            url = url,
            containerExtension = episode.containerExtension,
        )
        return Result.success(record)
    }

    // ---------- Optional services ----------

    suspend fun lookupProviderCode(code: String): Result<ProviderCodeProfile> {
        val url = settings.value.providerCodeUrl.trim().ifEmpty { BuildConfig.DEFAULT_PROVIDER_CODE_URL }
        val result = providerCodeClient.lookup(url, code)
        result.onSuccess { providerCodeProfile.value = it }
        return result
    }

    fun footballConfigured(): Boolean = settings.value.footballApiUrl.trim().isNotEmpty()

    suspend fun loadFootballFixtures(date: String): Result<List<FootballFixture>> {
        val s = settings.value
        return footballClient.loadFixtures(s.footballApiUrl, s.footballApiKey, date)
    }

    suspend fun loadFootballStandings(): Result<FootballLeagueStandings?> {
        val s = settings.value
        return footballClient.loadStandings(s.footballApiUrl, s.footballApiKey, s.footballLeagueId, s.footballSeason)
    }

    // ---------- Backup ----------

    fun createBackup(): AppBackup {
        val prefsByAccount = HashMap<String, UserPrefs>()
        val activeId = activeAccount.value?.id
        for (account in accounts.value) {
            prefsByAccount[account.id] = if (account.id == activeId) prefs.value else store.loadPrefs(account.id)
        }
        return BackupCodec.build(accounts.value, prefsByAccount, settings.value)
    }

    fun exportBackupToFile(): File {
        val json = BackupCodec.encode(createBackup())
        return store.writeBackupFile("cloudtv-backup-${System.currentTimeMillis()}.json", json)
    }

    suspend fun uploadBackup(json: String): Result<Unit> = withContext(Dispatchers.IO) {
        val s = settings.value
        val url = s.backupUrl.trim()
        if (url.isEmpty()) return@withContext Result.failure(XtreamException("Set a backup server address first."))
        try {
            val builder = Request.Builder().url(url).post(json.toRequestBody("application/json".toMediaType()))
            if (s.backupApiKey.isNotBlank()) builder.header("x-api-key", s.backupApiKey.trim())
            client.newCall(builder.build()).execute().use { res ->
                if (!res.isSuccessful) Result.failure(XtreamException("Backup server returned HTTP ${res.code}."))
                else Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(XtreamException("Could not upload the backup. Check the address and connection."))
        }
    }

    suspend fun fetchRemoteBackup(): Result<AppBackup> = withContext(Dispatchers.IO) {
        val s = settings.value
        val url = s.backupUrl.trim()
        if (url.isEmpty()) return@withContext Result.failure(XtreamException("Set a backup server address first."))
        try {
            val builder = Request.Builder().url(url).header("Accept", "application/json").get()
            if (s.backupApiKey.isNotBlank()) builder.header("x-api-key", s.backupApiKey.trim())
            client.newCall(builder.build()).execute().use { res ->
                if (!res.isSuccessful) return@withContext Result.failure(XtreamException("Backup server returned HTTP ${res.code}."))
                val body = res.body?.string().orEmpty()
                val backup = BackupCodec.decode(body)
                    ?: return@withContext Result.failure(XtreamException("The backup file is not valid."))
                Result.success(backup)
            }
        } catch (e: Exception) {
            Result.failure(XtreamException("Could not download the backup."))
        }
    }

    fun importBackup(backup: AppBackup, mode: BackupCodec.MergeMode) {
        val mergedAccounts = BackupCodec.mergeAccounts(accounts.value, backup.accounts)
        accounts.value = mergedAccounts
        store.saveAccounts(mergedAccounts)
        val activeId = activeAccount.value?.id
        for ((accountId, backupPrefs) in backup.prefs) {
            val local = if (accountId == activeId) prefs.value else store.loadPrefs(accountId)
            val merged = BackupCodec.mergePrefs(local, backupPrefs, mode)
            store.savePrefs(accountId, merged)
            if (accountId == activeId) prefs.value = merged
        }
        updateSettings { current -> BackupCodec.mergeSettings(current, backup.settings, mode) }
        // If the active account vanished (not possible with union merge), pick a valid one.
        if (activeAccount.value == null && mergedAccounts.isNotEmpty()) {
            selectAccount(mergedAccounts.first().id)
        }
    }

    /** Applies the active account after a backup restore without reloading from scratch. */
    fun reloadActiveAccount() {
        activeAccount.value?.let { activate(it) }
    }

    /**
     * Debug/QA-only fixture used by emulator screenshot runs (triggered explicitly by a debug
     * intent extra). It never runs in normal launches and is never persisted to disk.
     */
    fun debugSeedDemo() {
        qaSeedActive = true
        val now = System.currentTimeMillis()
        val liveCategories = listOf(
            Category("1", "News"), Category("2", "Sports"), Category("3", "Entertainment"),
            Category("4", "Movies"), Category("5", "Kids"), Category("6", "Music"),
        )
        val channelSeed = listOf(
            "News 24 HD" to "1", "World News" to "1", "Sports One HD" to "2", "Sports Two" to "2",
            "Arena Sports" to "2", "Cinema One" to "4", "Cinema Classics" to "4", "Family TV" to "3",
            "Kids Planet" to "5", "Cartoon World" to "5", "Music Hits" to "6", "Concert Hall" to "6",
        )
        val channels = channelSeed.mapIndexed { index, (name, cat) ->
            LiveChannel(
                id = "10${index + 1}",
                name = name,
                categoryId = cat,
                epgChannelId = "epg$index",
                tvArchive = index % 4 == 0,
                tvArchiveDuration = 7,
                added = now - index * 86_400_000L,
            )
        }
        val vodCategories = listOf("Action", "Drama", "Comedy", "Sci-Fi", "Documentary").mapIndexed { i, n -> Category("v${i + 1}", n) }
        val seriesCategories = listOf("Crime", "Drama", "Comedy", "Sci-Fi", "Fantasy").mapIndexed { i, n -> Category("s${i + 1}", n) }
        val movieTitles = listOf(
            "The Last Horizon", "Midnight Signal", "Desert Run", "Northern Lights", "Silent Harbor",
            "Glass Kingdom", "Paper Planes", "Copper Sky", "Hidden Current", "Echoes of Winter",
            "The Long Road", "Velvet Night",
        )
        val movies = movieTitles.mapIndexed { index, title ->
            val cat = vodCategories[index % vodCategories.size]
            Movie(
                id = "20${index + 1}",
                name = title,
                categoryId = cat.id,
                containerExtension = "mp4",
                rating = listOf("7.8", "8.1", "6.9", "7.4")[index % 4],
                year = "${2018 + index % 7}",
                genre = cat.name,
                added = now - index * 86_400_000L,
                plot = "A cinematic story told with sweeping visuals and a memorable score.",
                duration = "${90 + index * 5}",
            )
        }
        val seriesTitles = listOf(
            "Northern Precinct", "The Quiet Office", "Star Harbor", "Silver Line", "Crown of Ashes", "Signal Lost",
        )
        val series = seriesTitles.mapIndexed { index, title ->
            val cat = seriesCategories[index % seriesCategories.size]
            Series(
                id = "30${index + 1}",
                name = title,
                categoryId = cat.id,
                plot = "An original series with mysterious turns and richly drawn characters.",
                cast = "Lead Actor, Supporting Actor, Guest Star",
                director = "Series Director",
                genre = cat.name,
                releaseDate = "20${20 + index % 5}",
                rating = listOf("8.4", "7.6", "8.0")[index % 3],
                added = now - index * 86_400_000L,
            )
        }
        val account = Account("qa-account", "QA Playlist", "demo.provider", "demo", now)
        val prefs = UserPrefs(
            favorites = listOf(
                FavoriteItem(PlaybackItem.TYPE_MOVIE, "201", movies[0].name, addedAt = now),
                FavoriteItem(CatalogPolicy.CATEGORY_SERIES, "301", series[0].name, addedAt = now),
                FavoriteItem(CatalogPolicy.CATEGORY_LIVE, "101", channels[0].name, addedAt = now),
            ),
            history = listOf(
                HistoryEntry(
                    type = PlaybackItem.TYPE_EPISODE, id = "ep-301-2", seriesId = "301", season = 1, episodeNum = 2,
                    title = series[0].name, parentTitle = "The Signal", positionMs = 1_200_000L, durationMs = 2_700_000L,
                    updatedAt = now - 3_600_000L,
                ),
                HistoryEntry(
                    type = PlaybackItem.TYPE_MOVIE, id = "202", title = movies[1].name,
                    positionMs = 2_000_000L, durationMs = 5_400_000L, updatedAt = now - 7_200_000L,
                ),
                HistoryEntry(
                    type = PlaybackItem.TYPE_MOVIE, id = "203", title = movies[2].name,
                    positionMs = 5_000_000L, durationMs = 5_200_000L, watched = true, updatedAt = now - 86_400_000L,
                ),
                HistoryEntry(
                    type = HistoryEntry.TYPE_LIVE, id = "102", title = channels[1].name,
                    updatedAt = now - 120_000L,
                ),
            ),
            watchedEpisodes = listOf("301:ep-301-1"),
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
        library.value = LibraryState.Ready(
            LibraryCache(
                fetchedAt = now,
                liveCategories = liveCategories,
                liveChannels = channels,
                vodCategories = vodCategories,
                movies = movies,
                seriesCategories = seriesCategories,
                series = series,
            )
        )
        settings.update { it.copy(activeAccountId = account.id, plusLocalTrialStart = now) }
    }
}
