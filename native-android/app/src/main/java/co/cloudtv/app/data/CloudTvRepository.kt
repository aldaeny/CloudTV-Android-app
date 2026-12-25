package co.cloudtv.app.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException

sealed interface CatalogError {
    data object Offline : CatalogError
    data class Server(val code: Int?) : CatalogError
    data object InvalidResponse : CatalogError
    data class Unknown(val message: String?) : CatalogError
}

class CatalogException(val error: CatalogError) : Exception()

/**
 * Single source of catalog state for the app process. The catalog is fetched once and kept in
 * memory; UI recreation (rotation, locale switch) does not re-download it. Explicit refresh and
 * playback session recovery reuse the same verified channels endpoint.
 */
class CloudTvRepository(
    private val api: CloudTvApi,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutex = Mutex()

    @Volatile
    private var cached: Catalog? = null

    fun peekCached(): Catalog? = cached

    suspend fun loadCatalog(forceRefresh: Boolean = false): Result<Catalog> = withContext(ioDispatcher) {
        cached?.takeIf { !forceRefresh }?.let { return@withContext Result.success(it) }
        mutex.withLock {
            cached?.takeIf { !forceRefresh }?.let { return@withLock Result.success(it) }
            val result = runCatching { fetchFullCatalog() }
            result.fold(
                onSuccess = { catalog ->
                    cached = catalog
                    Result.success(catalog)
                },
                onFailure = { throwable ->
                    Result.failure(CatalogException(throwable.toCatalogError()))
                },
            )
        }
    }

    /**
     * Re-reads the channel list (for manual refresh and for recovering an expired stream URL).
     * Hero slides and settings already held in memory are preserved.
     */
    suspend fun refreshChannels(): Result<Catalog> = withContext(ioDispatcher) {
        mutex.withLock {
            val result = runCatching {
                val channels = fetchChannels()
                val current = cached
                val updated = current?.copy(channels = channels) ?: fetchFullCatalog(channelsOverride = channels)
                cached = updated
                updated
            }
            result.fold(
                onSuccess = { Result.success(it) },
                onFailure = { throwable -> Result.failure(CatalogException(throwable.toCatalogError())) },
            )
        }
    }

    /** Refreshes the channel entry so a changed stream URL (expired session) can be retried. */
    suspend fun refreshChannel(channelId: String): Channel? {
        val result = refreshChannels()
        val catalog = result.getOrNull() ?: return null
        return catalog.channel(channelId)?.takeIf { it.isPlayable }
    }

    suspend fun registerPushToken(token: String): Boolean = withContext(ioDispatcher) {
        runCatching { api.registerPush(PushRegisterRequest(token)).isSuccessful }.getOrDefault(false)
    }

    private suspend fun fetchFullCatalog(channelsOverride: List<Channel>? = null): Catalog = coroutineScope {
        val channelsDeferred = async { channelsOverride ?: fetchChannels() }
        val heroDeferred = async {
            runCatching { api.getHero().slides.filter { it.isActive }.sortedBy { it.sortOrder }.map { it.toDomain() } }
                .getOrDefault(emptyList())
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
}

internal fun Throwable.toCatalogError(): CatalogError = when (this) {
    is CatalogException -> error
    is IOException -> CatalogError.Offline
    is HttpException -> CatalogError.Server(code())
    is SerializationException -> CatalogError.InvalidResponse
    else -> CatalogError.Unknown(message)
}
