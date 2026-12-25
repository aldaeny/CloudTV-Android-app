package co.cloudtv.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class XtreamException(message: String) : Exception(message)

data class XtreamAuthResult(
    val baseUrl: String,
    val profile: AccountProfile,
)

/** Minimal Xtream player API for live TV only. */
interface XtreamService {
    suspend fun authenticate(host: String, username: String, password: String): Result<XtreamAuthResult>
    suspend fun fetchLiveCategories(baseUrl: String, username: String, password: String): Result<List<Category>>
    suspend fun fetchLiveChannels(baseUrl: String, username: String, password: String): Result<List<LiveChannel>>
    suspend fun fetchShortEpg(
        baseUrl: String,
        username: String,
        password: String,
        streamId: String,
        limit: Int = 12,
        timeZoneId: String = "UTC",
    ): Result<List<EpgProgramme>>
}

class XtreamApi(
    private val client: OkHttpClient,
) : XtreamService {

    override suspend fun authenticate(host: String, username: String, password: String): Result<XtreamAuthResult> =
        withContext(Dispatchers.IO) {
            val bases = UrlUtils.candidateBases(host)
            if (bases.isEmpty()) {
                return@withContext Result.failure(XtreamException("Enter a valid server address, for example http://provider.com:8080"))
            }
            if (username.isBlank() || password.isBlank()) {
                return@withContext Result.failure(XtreamException("Enter your username and password."))
            }
            var lastError: String = "Could not connect to the provider."
            for (base in bases) {
                val body = try {
                    request(UrlUtils.playerApiUrl(base, username, password))
                } catch (e: XtreamException) {
                    lastError = e.message ?: lastError
                    continue
                }
                val parsed = try {
                    parseAuth(body, base, username)
                } catch (e: XtreamException) {
                    return@withContext Result.failure(e)
                }
                return@withContext Result.success(parsed)
            }
            Result.failure(XtreamException(lastError))
        }

    override suspend fun fetchLiveCategories(baseUrl: String, username: String, password: String): Result<List<Category>> =
        fetchJson(baseUrl, username, password, mapOf("action" to "get_live_categories")) { root ->
            val array = root as? JsonArray ?: throw XtreamException("Provider returned an unexpected response.")
            parseCategories(array)
        }

    override suspend fun fetchLiveChannels(baseUrl: String, username: String, password: String): Result<List<LiveChannel>> =
        fetchJson(baseUrl, username, password, mapOf("action" to "get_live_streams")) { root ->
            val array = root as? JsonArray ?: throw XtreamException("Provider returned an unexpected response.")
            parseLiveChannels(array)
        }

    override suspend fun fetchShortEpg(
        baseUrl: String,
        username: String,
        password: String,
        streamId: String,
        limit: Int,
        timeZoneId: String,
    ): Result<List<EpgProgramme>> = fetchJson(
        baseUrl,
        username,
        password,
        mapOf("action" to "get_short_epg", "stream_id" to streamId, "limit" to limit.toString()),
    ) { root ->
        val obj = root as? JsonObject
        val listings = obj?.objects("epg_listings") ?: (root as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        listings.mapNotNull { listing ->
            Epg.programmeFromListing(listing, timeZoneId, defaultHasArchive = true)
        }.sortedBy { it.startMs }.distinctBy { it.startMs to it.title }
    }

    private suspend fun <T> fetchJson(
        baseUrl: String,
        username: String,
        password: String,
        params: Map<String, String>,
        parser: (JsonElement) -> T,
    ): Result<T> = withContext(Dispatchers.IO) {
        try {
            val body = request(UrlUtils.playerApiUrl(baseUrl, username, password, params))
            val element = parseJson(body)
            if (element is JsonObject) {
                val message = element.strAny("message", "error")
                val hasListings = element.containsKey("epg_listings")
                if (message.isNotEmpty() && !hasListings && element.size == 1) {
                    throw XtreamException(message)
                }
            }
            Result.success(parser(element))
        } catch (e: XtreamException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(XtreamException(describeError(e)))
        }
    }

    private fun request(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json, text/plain, */*")
            .header("User-Agent", "CLOUDTV-Android/3.1")
            .get()
            .build()
        val response = try {
            client.newCall(request).execute()
        } catch (e: SocketTimeoutException) {
            throw XtreamException("The provider took too long to respond. Check the address and try again.")
        } catch (e: UnknownHostException) {
            throw XtreamException("Could not find the provider server. Check the address.")
        } catch (e: ConnectException) {
            throw XtreamException("Could not connect to the provider server. Check the address and port.")
        } catch (e: IOException) {
            throw XtreamException("Network error while contacting the provider. Check your connection and try again.")
        }
        response.use { res ->
            val body = try {
                res.body?.string().orEmpty()
            } catch (_: IOException) {
                ""
            }
            if (!res.isSuccessful) {
                throw XtreamException("HTTP ${res.code}: the provider rejected the request.")
            }
            if (body.isBlank()) {
                throw XtreamException("The provider returned an empty response.")
            }
            return body
        }
    }

    private fun describeError(e: Exception): String = when (e) {
        is XtreamException -> e.message ?: "Something went wrong."
        is SocketTimeoutException -> "The provider took too long to respond."
        is UnknownHostException -> "Could not find the provider server."
        is IOException -> "Network error. Check your connection."
        else -> e.message ?: "Something went wrong."
    }

    private fun parseJson(body: String): JsonElement {
        val trimmed = body.trim()
        if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) {
            throw XtreamException("The provider did not return JSON. Check the address.")
        }
        return try {
            AppJson.parseToJsonElement(trimmed)
        } catch (_: Exception) {
            throw XtreamException("The provider did not return valid JSON. Check the address.")
        }
    }

    private fun parseAuth(body: String, base: String, typedUsername: String): XtreamAuthResult {
        val element = parseJson(body)
        val root = element as? JsonObject ?: throw XtreamException("The provider returned an unexpected response.")
        val userObj = root.obj("user_info")
            ?: throw XtreamException("The provider did not return account information. Check the address.")
        val auth = userObj.bool("auth") || userObj.int("auth") == 1
        val providerMessage = root.str("message").ifEmpty { userObj.str("message") }
        if (!auth) {
            throw XtreamException(providerMessage.ifEmpty { "Login failed. Check your username, password and provider status." })
        }
        val serverObj = root.obj("server_info") ?: JsonObject(emptyMap())
        val rawExpiry = userObj.str("exp_date")
        val expDate = parseExpiry(rawExpiry, serverObj.str("timezone"))
        val formats = parseFormats(userObj["allowed_output_formats"])
        val status = userObj.str("status").ifEmpty { "Active" }
        val user = UserInfo(
            auth = true,
            status = status,
            expDate = expDate,
            maxConnections = userObj.int("max_connections", 1).coerceAtLeast(1),
            allowedFormats = formats,
            message = providerMessage,
            username = userObj.str("username").ifEmpty { typedUsername },
        )
        val server = ServerInfo(
            url = serverObj.str("url"),
            port = serverObj.str("port"),
            timezone = serverObj.str("timezone"),
            httpsPort = serverObj.str("https_port"),
        )
        return XtreamAuthResult(baseUrl = base, profile = AccountProfile(user = user, server = server, activeBaseUrl = base))
    }

    private fun parseExpiry(raw: String, timezone: String): Long? {
        val value = raw.trim()
        if (value.isEmpty() || value == "null") return null
        value.toLongOrNull()?.let { return it }
        val patterns = listOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd")
        for (pattern in patterns) {
            try {
                val format = SimpleDateFormat(pattern, Locale.US)
                format.timeZone = if (timezone.isBlank()) TimeZone.getDefault() else UrlUtils.safeTimeZone(timezone)
                val date = format.parse(value)
                if (date != null) return date.time / 1000L
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun parseFormats(element: JsonElement?): List<String> = when (element) {
        is JsonArray -> element.map { it.text() }.filter { it.isNotBlank() }
        null -> emptyList()
        else -> element.text().split(',').map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun parseCategories(array: JsonArray): List<Category> {
        val result = ArrayList<Category>()
        for (item in array) {
            val obj = item as? JsonObject ?: continue
            val id = obj.strAny("category_id", "id")
            val name = obj.strAny("category_name", "name")
            if (id.isBlank()) continue
            result.add(Category(id = id, name = name.ifBlank { "Category $id" }))
        }
        return result.distinctBy { it.id }
    }

    /** Preserves the provider's original stream order (no alphabetical sorting). */
    private fun parseLiveChannels(array: JsonArray): List<LiveChannel> {
        val result = ArrayList<LiveChannel>()
        for (item in array) {
            val obj = item as? JsonObject ?: continue
            val id = obj.strAny("stream_id", "id")
            val name = obj.strAny("name", "stream_display_name")
            if (id.isBlank() || name.isBlank()) continue
            result.add(
                LiveChannel(
                    id = id,
                    name = name,
                    icon = obj.strAny("stream_icon", "cover"),
                    number = obj.strAny("num", "number").trim().toIntOrNull() ?: 0,
                    categoryId = obj.str("category_id"),
                    epgChannelId = obj.str("epg_channel_id"),
                    tvArchive = obj.bool("tv_archive"),
                    tvArchiveDuration = obj.int("tv_archive_duration"),
                    added = obj.long("added"),
                )
            )
        }
        return result.distinctBy { it.id }
    }
}
