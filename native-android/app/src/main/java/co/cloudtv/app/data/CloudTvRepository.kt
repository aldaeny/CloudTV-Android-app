package co.cloudtv.app.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import java.io.IOException

sealed interface CatalogError {
    data object Offline : CatalogError
    data class Server(val code: Int?) : CatalogError
    data object InvalidResponse : CatalogError
    data class Unknown(val message: String?) : CatalogError
}

class CatalogException(val error: CatalogError) : Exception()

sealed interface CatalogState {
    data object Loading : CatalogState
    data class Ready(
        val catalog: Catalog,
        val refreshing: Boolean = false,
        val error: CatalogError? = null,
    ) : CatalogState

    data class Error(val error: CatalogError) : CatalogState
}

/**
 * Single source of catalog state for the app process. The CLOUDTV CMS is the only source of
 * truth: channels, hero slides and site settings are fetched from the verified endpoints and
 * kept in memory so navigation, rotation and locale changes never re-download the catalog.
 */
class CloudTvRepository(
    private val api: CloudTvApi,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutex = Mutex()

    private val _state = MutableStateFlow<CatalogState>(CatalogState.Loading)
    val state: StateFlow<CatalogState> = _state.asStateFlow()

    private val _lastPlayedChannelId = MutableStateFlow<String?>(null)
    val lastPlayedChannelId: StateFlow<String?> = _lastPlayedChannelId.asStateFlow()

    @Volatile
    private var cached: Catalog? = null

    @Volatile
    private var qaMode: Boolean = false

    fun peekCached(): Catalog? = cached

    fun setLastPlayed(channelId: String?) {
        _lastPlayedChannelId.value = channelId
    }

    suspend fun loadCatalog(forceRefresh: Boolean = false): Result<Catalog> = withContext(ioDispatcher) {
        if (qaMode) {
            val catalog = cached
            return@withContext if (catalog != null) Result.success(catalog)
            else Result.failure(CatalogException(CatalogError.Unknown(null)))
        }
        if (!forceRefresh) {
            cached?.let { return@withContext Result.success(it) }
        }
        mutex.withLock {
            if (qaMode) {
                val catalog = cached
                return@withLock if (catalog != null) Result.success(catalog)
                else Result.failure(CatalogException(CatalogError.Unknown(null)))
            }
            if (!forceRefresh) {
                cached?.let { return@withLock Result.success(it) }
            }
            val previous = cached
            _state.value = if (previous != null) {
                CatalogState.Ready(previous, refreshing = true, error = null)
            } else {
                CatalogState.Loading
            }
            try {
                val catalog = fetchFullCatalog()
                if (qaMode) {
                    val fixture = cached
                    if (fixture != null) {
                        _state.value = CatalogState.Ready(fixture)
                        return@withLock Result.success(fixture)
                    }
                    return@withLock Result.success(catalog)
                }
                cached = catalog
                _state.value = CatalogState.Ready(catalog)
                Result.success(catalog)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                if (qaMode) {
                    val fixture = cached
                    if (fixture != null) {
                        _state.value = CatalogState.Ready(fixture)
                        return@withLock Result.success(fixture)
                    }
                }
                val error = throwable.toCatalogError()
                if (previous != null) {
                    _state.value = CatalogState.Ready(previous, refreshing = false, error = error)
                } else {
                    _state.value = CatalogState.Error(error)
                }
                Result.failure(CatalogException(error))
            }
        }
    }

    /**
     * Re-reads the channel list. Hero slides and settings already held in memory are preserved.
     * Used by the manual refresh action and by playback recovery when a stream link expires.
     */
    suspend fun refreshChannels(): Result<Catalog> = withContext(ioDispatcher) {
        if (qaMode) {
            val catalog = cached
            return@withContext if (catalog != null) Result.success(catalog)
            else Result.failure(CatalogException(CatalogError.Unknown(null)))
        }
        mutex.withLock {
            val previous = cached
            try {
                val channels = fetchChannels()
                val updated = previous?.copy(channels = channels) ?: fetchFullCatalog(channelsOverride = channels)
                cached = updated
                _state.value = CatalogState.Ready(updated)
                Result.success(updated)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                val error = throwable.toCatalogError()
                if (previous != null) {
                    _state.value = CatalogState.Ready(previous, refreshing = false, error = error)
                } else {
                    _state.value = CatalogState.Error(error)
                }
                Result.failure(CatalogException(error))
            }
        }
    }

    suspend fun refreshChannel(channelId: String): Channel? = withContext(ioDispatcher) {
        if (qaMode) return@withContext cached?.channel(channelId)?.takeIf { it.isPlayable }
        val freshChannels = try {
            fetchChannels()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Throwable) {
            return@withContext null
        }
        mutex.withLock {
            val current = cached
            val updated = if (current != null) {
                current.copy(channels = freshChannels)
            } else {
                Catalog(
                    channels = freshChannels,
                    heroSlides = emptyList(),
                    settings = SiteSettings(),
                )
            }
            cached = updated
            _state.value = CatalogState.Ready(updated)
            updated.channel(channelId)?.takeIf { it.isPlayable }
        }
    }

    /** Playable channels of the channel's category in CMS order for previous/next playback. */
    fun queueFor(channel: Channel): List<Channel> {
        val catalog = cached
        val queue = catalog?.playableQueue(channel).orEmpty()
        if (queue.isNotEmpty()) return queue
        return if (channel.isPlayable) listOf(channel) else emptyList()
    }

    suspend fun registerPushToken(token: String): Boolean = withContext(ioDispatcher) {
        runCatching { api.registerPushToken(token) }.getOrDefault(false)
    }

    /** Debug/QA-only fixture injection; never used by normal launches or persisted to disk. */
    fun applyQaCatalog(catalog: Catalog) {
        qaMode = true
        cached = catalog
        _lastPlayedChannelId.value = null
        _state.value = CatalogState.Ready(catalog)
    }

    fun exitQaMode() {
        qaMode = false
    }

    private suspend fun fetchFullCatalog(channelsOverride: List<Channel>? = null): Catalog = coroutineScope {
        val channelsDeferred = async { channelsOverride ?: fetchChannels() }
        val heroDeferred = async {
            runCatching {
                api.getHero().slides
                    .filter { it.isActive }
                    .sortedBy { it.sortOrder }
                    .map { it.toDomain() }
            }.getOrDefault(emptyList())
        }
        val settingsDeferred = async {
            runCatching { api.getSettings().toSiteSettings() }.getOrDefault(SiteSettings())
        }
        Catalog(
            channels = channelsDeferred.await(),
            heroSlides = heroDeferred.await(),
            settings = settingsDeferred.await(),
        )
    }

    private suspend fun fetchChannels(): List<Channel> =
        api.getChannels().channels
            .filter { it.isActive }
            .map { it.toDomain() }
            .sortedBy { it.sortOrder }
}

internal fun Throwable.toCatalogError(): CatalogError = when (this) {
    is CatalogException -> error
    is CloudTvHttpException -> CatalogError.Server(code)
    is IOException -> CatalogError.Offline
    is SerializationException -> CatalogError.InvalidResponse
    else -> CatalogError.Unknown(message)
}
