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

interface XtreamService {
    suspend fun authenticate(host: String, username: String, password: String): Result<XtreamAuthResult>
    suspend fun fetchCategories(baseUrl: String, username: String, password: String, action: String): Result<List<Category>>
    suspend fun fetchLiveChannels(baseUrl: String, username: String, password: String): Result<List<LiveChannel>>
    suspend fun fetchMovies(baseUrl: String, username: String, password: String): Result<List<Movie>>
    suspend fun fetchSeriesList(baseUrl: String, username: String, password: String): Result<List<Series>>
    suspend fun fetchMovieInfo(baseUrl: String, username: String, password: String, movie: Movie): Result<Movie>
    suspend fun fetchSeriesInfo(baseUrl: String, username: String, password: String, series: Series): Result<SeriesDetail>
    suspend fun fetchShortEpg(
        baseUrl: String,
        username: String,
        password: String,
        streamId: String,
        limit: Int = 12,
        timeZoneId: String = "UTC",
    ): Result<List<EpgProgramme>>
}

/** Xtream Codes compatible player API client. All responses are parsed defensively. */
class XtreamApi(
    private val client: OkHttpClient,
) : XtreamService {

    override suspend fun authenticate(host: String, username: String, password: String): Result<XtreamAuthResult> =
        withContext(Dispatchers.IO) {
            val bases = UrlUtils.candidateBases(host)
            if (bases.isEmpty()) {
                return@withContext Result.failure(XtreamException("Enter a valid provider address, for example http://provider.com:8080"))
            }
            if (username.isBlank() || password.isBlank()) {
                return@withContext Result.failure(XtreamException("Enter your username and password."))
            }
            var lastError: String = "Could not connect to the provider."
            for (base in bases) {
                val response = try {
                    request(UrlUtils.playerApiUrl(base, username, password))
                } catch (e: XtreamException) {
                    lastError = e.message ?: lastError
                    continue
                }
                val parsed = try {
                    parseAuth(response, base, username)
                } catch (e: XtreamException) {
                    // A provider that answered but rejected the login should not be retried on
                    // the other scheme with the same result, unless it is an HTTP-level failure.
                    val message = e.message ?: "Authentication failed."
                    if (response.startsWith("HTTP ")) {
                        lastError = message
                        continue
                    }
                    return@withContext Result.failure(e)
                }
                return@withContext Result.success(parsed)
            }
            Result.failure(XtreamException(lastError))
        }

    override suspend fun fetchCategories(
        baseUrl: String,
        username: String,
        password: String,
        action: String,
    ): Result<List<Category>> = fetchJson(baseUrl, username, password, mapOf("action" to action)) { root ->
        val array = root as? JsonArray ?: throw XtreamException("Provider returned an unexpected response.")
        parseCategories(array)
    }

    override suspend fun fetchLiveChannels(baseUrl: String, username: String, password: String): Result<List<LiveChannel>> =
        fetchJson(baseUrl, username, password, mapOf("action" to "get_live_streams")) { root ->
            val array = root as? JsonArray ?: throw XtreamException("Provider returned an unexpected response.")
            parseLiveChannels(array)
        }

    override suspend fun fetchMovies(baseUrl: String, username: String, password: String): Result<List<Movie>> =
        fetchJson(baseUrl, username, password, mapOf("action" to "get_vod_streams")) { root ->
            val array = root as? JsonArray ?: throw XtreamException("Provider returned an unexpected response.")
            parseMovies(array)
        }

    override suspend fun fetchSeriesList(baseUrl: String, username: String, password: String): Result<List<Series>> =
        fetchJson(baseUrl, username, password, mapOf("action" to "get_series")) { root ->
            val array = root as? JsonArray ?: throw XtreamException("Provider returned an unexpected response.")
            parseSeriesList(array)
        }

    override suspend fun fetchMovieInfo(baseUrl: String, username: String, password: String, movie: Movie): Result<Movie> =
        fetchJson(
            baseUrl,
            username,
            password,
            mapOf("action" to "get_vod_info", "vod_id" to movie.id),
        ) { root ->
            val obj = root as? JsonObject ?: throw XtreamException("Movie details are not available.")
            parseMovieInfo(obj, movie)
        }

    override suspend fun fetchSeriesInfo(baseUrl: String, username: String, password: String, series: Series): Result<SeriesDetail> =
        fetchJson(
            baseUrl,
            username,
            password,
            mapOf("action" to "get_series_info", "series_id" to series.id),
        ) { root ->
            val obj = root as? JsonObject ?: throw XtreamException("Series details are not available.")
            parseSeriesInfo(obj, series)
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
                val hasDataKey = params["action"]?.let { action ->
                    when (action) {
                        "get_short_epg" -> element.containsKey("epg_listings")
                        else -> element.containsKey("info") || element.containsKey("episodes") || element.containsKey("seasons")
                    }
                } ?: false
                if (message.isNotEmpty() && !hasDataKey && !element.containsKey("user_info")) {
                    // Some panels return {"message": "..."} for errors; only treat it as an error
                    // when the expected payload keys are missing.
                    if (element.size == 1) throw XtreamException(message)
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
            .header("User-Agent", "CLOUDTV-Android/3.0")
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
        if (body.trim().startsWith("HTTP ")) throw XtreamException(body.trim())
        val element = try {
            parseJson(body)
        } catch (e: XtreamException) {
            throw XtreamException("The provider did not return JSON. Check the address.")
        }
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
            result.add(Category(id = id, name = name.ifBlank { "Category $id" }, parentId = obj.str("parent_id")))
        }
        return result.distinctBy { it.id }
    }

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

    private fun parseMovies(array: JsonArray): List<Movie> {
        val result = ArrayList<Movie>()
        for (item in array) {
            val obj = item as? JsonObject ?: continue
            val id = obj.strAny("stream_id", "id")
            val name = obj.strAny("name", "title")
            if (id.isBlank() || name.isBlank()) continue
            result.add(
                Movie(
                    id = id,
                    name = name,
                    icon = obj.strAny("stream_icon", "movie_image", "cover"),
                    categoryId = obj.str("category_id"),
                    containerExtension = obj.str("container_extension").ifEmpty { "mp4" }.removePrefix("."),
                    rating = obj.strAny("rating", "rating_5based"),
                    year = obj.strAny("year", "releaseDate", "release_date"),
                    genre = obj.str("genre"),
                    added = obj.long("added"),
                    plot = obj.str("plot"),
                    cast = obj.str("cast"),
                    director = obj.str("director"),
                    duration = obj.strAny("duration", "episode_run_time"),
                    youtubeTrailer = obj.strAny("youtube_trailer", "trailer"),
                    backdrop = obj.strAny("backdrop_path", "backdrop"),
                )
            )
        }
        return result.distinctBy { it.id }
    }

    private fun parseSeriesList(array: JsonArray): List<Series> {
        val result = ArrayList<Series>()
        for (item in array) {
            val obj = item as? JsonObject ?: continue
            val id = obj.strAny("series_id", "id")
            val name = obj.strAny("name", "title")
            if (id.isBlank() || name.isBlank()) continue
            result.add(
                Series(
                    id = id,
                    name = name,
                    cover = obj.strAny("cover", "stream_icon", "movie_image"),
                    backdrop = obj.strAny("backdrop_path", "backdrop"),
                    categoryId = obj.str("category_id"),
                    plot = obj.str("plot"),
                    cast = obj.str("cast"),
                    director = obj.str("director"),
                    genre = obj.str("genre"),
                    releaseDate = obj.strAny("releaseDate", "release_date", "year"),
                    rating = obj.strAny("rating", "rating_5based"),
                    episodeRunTime = obj.strAny("episode_run_time", "duration"),
                    added = obj.long("last_modified").let { if (it > 0) it else obj.long("added") },
                )
            )
        }
        return result.distinctBy { it.id }
    }

    private fun parseMovieInfo(root: JsonObject, base: Movie): Movie {
        val info = root.obj("info") ?: JsonObject(emptyMap())
        val data = root.obj("movie_data") ?: JsonObject(emptyMap())
        return base.copy(
            name = data.str("name").ifEmpty { base.name },
            icon = info.strAny("movie_image", "cover").ifEmpty { data.str("stream_icon").ifEmpty { base.icon } },
            containerExtension = data.str("container_extension").ifEmpty { base.containerExtension }.removePrefix("."),
            rating = info.strAny("rating", "rating_5based").ifEmpty { base.rating },
            year = info.strAny("releaseDate", "year", "releasedate").ifEmpty { base.year },
            genre = info.str("genre").ifEmpty { base.genre },
            plot = info.str("plot").ifEmpty { info.str("description").ifEmpty { base.plot } },
            cast = info.str("cast").ifEmpty { base.cast },
            director = info.str("director").ifEmpty { base.director },
            duration = info.strAny("duration", "runtime").ifEmpty { base.duration },
            youtubeTrailer = info.strAny("youtube_trailer", "trailer").ifEmpty { base.youtubeTrailer },
            backdrop = info.strAny("backdrop_path", "backdrop").ifEmpty { base.backdrop },
            added = data.long("added", base.added),
        )
    }

    private fun parseSeriesInfo(root: JsonObject, base: Series): SeriesDetail {
        val info = root.obj("info")
        val series = if (info != null) {
            base.copy(
                name = info.str("name").ifEmpty { base.name },
                cover = info.strAny("cover", "movie_image").ifEmpty { base.cover },
                backdrop = info.strAny("backdrop_path", "backdrop").ifEmpty { base.backdrop },
                plot = info.str("plot").ifEmpty { info.str("description").ifEmpty { base.plot } },
                cast = info.str("cast").ifEmpty { base.cast },
                director = info.str("director").ifEmpty { base.director },
                genre = info.str("genre").ifEmpty { base.genre },
                releaseDate = info.strAny("releaseDate", "release_date").ifEmpty { base.releaseDate },
                rating = info.str("rating").ifEmpty { base.rating },
                episodeRunTime = info.strAny("episode_run_time", "duration").ifEmpty { base.episodeRunTime },
            )
        } else base

        val seasonNames = HashMap<Int, String>()
        root.arr("seasons")?.forEach { element ->
            val obj = element as? JsonObject ?: return@forEach
            val number = obj.int("season_number", -1)
            if (number >= 0) {
                seasonNames[number] = obj.strAny("name", "season_name")
            }
        }

        val episodesMap = LinkedHashMap<Int, MutableList<Episode>>()
        root.obj("episodes")?.forEach { (seasonKey, value) ->
            val array = value as? JsonArray ?: return@forEach
            val fallbackSeason = seasonKey.toIntOrNull() ?: 1
            val list = episodesMap.getOrPut(fallbackSeason) { mutableListOf() }
            for (item in array) {
                val obj = item as? JsonObject ?: continue
                val epInfo = obj.obj("info") ?: JsonObject(emptyMap())
                val id = obj.strAny("id", "stream_id")
                if (id.isBlank()) continue
                val episodeNumber = obj.int("episode_num", obj.int("episode", list.size + 1))
                val seasonNumber = obj.int("season", fallbackSeason)
                val title = obj.strAny("title", "name").ifEmpty { "Episode $episodeNumber" }
                list.add(
                    Episode(
                        id = id,
                        title = title,
                        season = seasonNumber,
                        episodeNum = episodeNumber,
                        containerExtension = obj.str("container_extension").ifEmpty { "mp4" }.removePrefix("."),
                        thumbnail = epInfo.strAny("movie_image", "thumbnail", "cover").ifEmpty { obj.str("thumbnail") },
                        plot = epInfo.str("plot").ifEmpty { obj.str("plot") },
                        duration = epInfo.strAny("duration", "runtime").ifEmpty { obj.str("duration") },
                        rating = epInfo.str("rating").ifEmpty { obj.str("rating") },
                        added = obj.long("added", epInfo.long("added")),
                    )
                )
            }
        }

        val allSeasonNumbers = (episodesMap.keys + seasonNames.keys).toSortedSet()
        val seasons = allSeasonNumbers.map { number ->
            SeasonEpisodes(
                season = number,
                name = seasonNames[number]?.takeIf { it.isNotBlank() } ?: "Season $number",
                episodes = episodesMap[number].orEmpty().sortedBy { it.episodeNum },
            )
        }.filter { it.episodes.isNotEmpty() || seasonNames.containsKey(it.season) }

        return SeriesDetail(series = series, seasons = seasons)
    }
}
