package co.cloudtv.app.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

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
 * Single source of catalog state for the app process. The content source is the fixed
 * 17-channel CLOUDTV dataset ([BuiltInCatalog]): the catalog is available immediately,
 * never re-downloaded, and navigation, rotation and locale changes reuse it in memory.
 */
class CloudTvRepository(
    private val api: CloudTvApi,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _state = MutableStateFlow<CatalogState>(CatalogState.Ready(BuiltInCatalog.catalog))
    val state: StateFlow<CatalogState> = _state.asStateFlow()

    private val _lastPlayedChannelId = MutableStateFlow<String?>(null)
    val lastPlayedChannelId: StateFlow<String?> = _lastPlayedChannelId.asStateFlow()

    @Volatile
    private var cached: Catalog = BuiltInCatalog.catalog

    @Volatile
    private var qaMode: Boolean = false

    fun peekCached(): Catalog? = cached

    fun setLastPlayed(channelId: String?) {
        _lastPlayedChannelId.value = channelId
    }

    /** Always succeeds: the built-in lineup is the catalog. Refresh re-emits the same catalog. */
    suspend fun loadCatalog(forceRefresh: Boolean = false): Result<Catalog> = withContext(ioDispatcher) {
        emitCatalog()
        Result.success(cached)
    }

    /** Manual refresh action: re-emits the fixed lineup; there is no remote catalog to fetch. */
    suspend fun refreshChannels(): Result<Catalog> = withContext(ioDispatcher) {
        emitCatalog()
        Result.success(cached)
    }

    /**
     * Playback recovery looks the channel up in the fixed lineup. The dataset has no expiry
     * or rotating links, so the resolved channel is the same one that failed; the retry then
     * reconnects to the same stream URL.
     */
    suspend fun refreshChannel(channelId: String): Channel? = withContext(ioDispatcher) {
        cached.channel(channelId)?.takeIf { it.isPlayable }
    }

    /** Playable channels of the channel's category in dataset order for previous/next playback. */
    fun queueFor(channel: Channel): List<Channel> {
        val queue = cached.playableQueue(channel)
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
        cached = BuiltInCatalog.catalog
        _state.value = CatalogState.Ready(cached)
    }

    private fun emitCatalog() {
        _state.value = CatalogState.Ready(cached)
    }
}

internal fun Throwable.toCatalogError(): CatalogError = when (this) {
    is CatalogException -> error
    is CloudTvHttpException -> CatalogError.Server(code)
    is java.io.IOException -> CatalogError.Offline
    is kotlinx.serialization.SerializationException -> CatalogError.InvalidResponse
    else -> CatalogError.Unknown(message)
}
