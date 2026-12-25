package co.cloudtv.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.SocketTimeoutException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class OptionalServiceException(message: String) : Exception(message)

private fun OkHttpClient.getString(url: String, headers: Map<String, String> = emptyMap()): String {
    val builder = Request.Builder().url(url).header("Accept", "application/json").get()
    for ((k, v) in headers) builder.header(k, v)
    val response = try {
        newCall(builder.build()).execute()
    } catch (e: SocketTimeoutException) {
        throw OptionalServiceException("The service timed out.")
    } catch (e: IOException) {
        throw OptionalServiceException("Could not reach the service. Check the address and connection.")
    }
    response.use { res ->
        val body = try {
            res.body?.string().orEmpty()
        } catch (_: IOException) {
            ""
        }
        if (!res.isSuccessful) throw OptionalServiceException("Service returned HTTP ${res.code}.")
        if (body.isBlank()) throw OptionalServiceException("The service returned an empty response.")
        return body
    }
}

private fun parseJsonOrError(body: String): kotlinx.serialization.json.JsonElement {
    val trimmed = body.trim()
    if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) {
        throw OptionalServiceException("The service did not return JSON.")
    }
    return try {
        AppJson.parseToJsonElement(trimmed)
    } catch (_: Exception) {
        throw OptionalServiceException("The service returned invalid JSON.")
    }
}

/** Optional Provider Code profile lookup: only the code is sent, never the playlist credentials. */
class ProviderCodeClient(private val client: OkHttpClient) {

    suspend fun lookup(baseUrl: String, code: String): Result<ProviderCodeProfile> = withContext(Dispatchers.IO) {
        try {
            val trimmedBase = baseUrl.trim()
            val trimmedCode = code.trim()
            if (trimmedBase.isEmpty()) throw OptionalServiceException("Set the Provider Code service address first.")
            if (trimmedCode.isEmpty()) throw OptionalServiceException("Enter your provider code.")
            val url = if (trimmedBase.contains("{code}")) {
                trimmedBase.replace("{code}", UrlUtils.encode(trimmedCode))
            } else {
                val separator = if (trimmedBase.contains("?")) "&" else "?"
                "$trimmedBase${separator}code=${UrlUtils.encode(trimmedCode)}"
            }
            val body = client.getString(url)
            val root = parseJsonOrError(body) as? JsonObject
                ?: throw OptionalServiceException("Unexpected provider code response.")
            val profile = parseProfile(root)
            if (profile.providerName.isEmpty() && profile.host.isEmpty() && profile.message.isEmpty()) {
                throw OptionalServiceException("No provider profile was found for this code.")
            }
            Result.success(profile)
        } catch (e: OptionalServiceException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(OptionalServiceException(e.message ?: "Provider code lookup failed."))
        }
    }

    private fun parseProfile(root: JsonObject): ProviderCodeProfile {
        val nested = root.obj("provider") ?: root.obj("profile") ?: root.obj("data") ?: root
        val name = nested.strAny("provider_name", "providerName", "name", "title").ifEmpty {
            root.strAny("provider_name", "providerName", "name", "title")
        }
        val host = nested.strAny("host", "provider_url", "providerUrl", "url", "server").ifEmpty {
            root.strAny("host", "provider_url", "providerUrl", "server")
        }
        val message = nested.strAny("message", "note").ifEmpty { root.strAny("message", "note") }
        val plus = nested.bool("plus") || nested.bool("plus_included") || nested.bool("plusIncluded") ||
            root.bool("plus") || root.bool("plus_included") || root.bool("plusIncluded")
        return ProviderCodeProfile(providerName = name, host = host, message = message, plusIncluded = plus)
    }
}

/** TMDB (and optional MDBList score) enrichment. Any failure falls back to the Xtream metadata. */
class EnrichmentClient(private val client: OkHttpClient) {

    suspend fun enrich(type: String, title: String, year: String, tmdbKey: String, mdblistKey: String): ExtraMetadata? =
        withContext(Dispatchers.IO) {
            val key = tmdbKey.trim()
            if (key.isEmpty() || title.isBlank()) return@withContext null
            try {
                val isMovie = type == "movie"
                val searchUrl = (if (isMovie) "https://api.themoviedb.org/3/search/movie" else "https://api.themoviedb.org/3/search/tv")
                    .toHttpUrlOrNull()!!.newBuilder()
                    .addQueryParameter("api_key", key)
                    .addQueryParameter("query", title)
                    .addQueryParameter("include_adult", "false")
                    .apply {
                        val y = year.take(4).toIntOrNull()
                        if (y != null) {
                            if (isMovie) addQueryParameter("year", y.toString())
                            else addQueryParameter("first_air_date_year", y.toString())
                        }
                    }
                    .build().toString()
                val searchRoot = parseJsonOrError(client.getString(searchUrl)) as? JsonObject ?: return@withContext null
                val first = searchRoot.arr("results")?.firstOrNull() as? JsonObject ?: return@withContext null
                val tmdbId = first.str("id")
                if (tmdbId.isBlank()) return@withContext null
                val detailUrl = (if (isMovie) "https://api.themoviedb.org/3/movie/$tmdbId" else "https://api.themoviedb.org/3/tv/$tmdbId")
                    .toHttpUrlOrNull()!!.newBuilder()
                    .addQueryParameter("api_key", key)
                    .addQueryParameter("append_to_response", "credits,videos")
                    .build().toString()
                val detail = parseJsonOrError(client.getString(detailUrl)) as? JsonObject ?: return@withContext null
                val credits = detail.obj("credits")
                val cast = credits?.arr("cast")?.mapNotNull { it as? JsonObject }
                    ?.take(8)?.map { it.str("name") }?.filter { it.isNotBlank() }?.joinToString(", ").orEmpty()
                val crew = credits?.arr("crew")?.mapNotNull { it as? JsonObject }.orEmpty()
                val director = crew.filter { it.str("job").equals("Director", ignoreCase = true) }
                    .map { it.str("name") }.filter { it.isNotBlank() }.distinct().joinToString(", ")
                val runtime = if (isMovie) {
                    detail.int("runtime").takeIf { it > 0 }?.let { "${it} min" }.orEmpty()
                } else {
                    detail.arr("episode_run_time")?.firstOrNull()?.text()?.toIntOrNull()?.let { "$it min" }.orEmpty()
                }
                val genres = detail.arr("genre_ids")?.let { _ -> "" }.orEmpty() +
                    detail.arr("genres")?.mapNotNull { it as? JsonObject }?.map { it.str("name") }
                        ?.filter { it.isNotBlank() }?.joinToString(", ").orEmpty()
                val videos = detail.obj("videos")?.arr("results")?.mapNotNull { it as? JsonObject }.orEmpty()
                val trailerKey = videos.firstOrNull { it.str("site").equals("YouTube", ignoreCase = true) && it.str("key").isNotBlank() }?.str("key").orEmpty()
                val posterPath = detail.str("poster_path")
                val backdropPath = detail.str("backdrop_path")
                val rating = detail.str("vote_average").takeIf { it.isNotBlank() && it != "0" }
                    ?.toDoubleOrNull()?.let { String.format(Locale.US, "%.1f", it) }.orEmpty()

                var mdblistScore = ""
                val mdblist = mdblistKey.trim()
                if (mdblist.isNotEmpty()) {
                    try {
                        val mdblistUrl = "https://api.mdblist.com/mdblist/tmdb/$tmdbId".toHttpUrlOrNull()!!.newBuilder()
                            .addQueryParameter("apikey", mdblist)
                            .build().toString()
                        val mdRoot = parseJsonOrError(client.getString(mdblistUrl)) as? JsonObject
                        mdblistScore = mdRoot?.strAny("score", "score_average", "imdb_rating", "rating") ?: ""
                    } catch (_: Exception) {
                        mdblistScore = ""
                    }
                }

                ExtraMetadata(
                    overview = detail.str("overview"),
                    cast = cast,
                    director = director,
                    runtime = runtime,
                    genres = genres,
                    rating = rating,
                    poster = if (posterPath.isNotBlank()) "https://image.tmdb.org/t/p/w500$posterPath" else "",
                    backdrop = if (backdropPath.isNotBlank()) "https://image.tmdb.org/t/p/w780$backdropPath" else "",
                    trailer = if (trailerKey.isNotBlank()) "https://www.youtube.com/watch?v=$trailerKey" else "",
                    mdblistScore = mdblistScore,
                )
            } catch (_: Exception) {
                null
            }
        }
}

/** Football data from an API-Football compatible endpoint. Hidden while unconfigured. */
class FootballClient(private val client: OkHttpClient) {

    suspend fun loadFixtures(baseUrl: String, apiKey: String, date: String): Result<List<FootballFixture>> =
        withContext(Dispatchers.IO) {
            try {
                val base = baseUrl.trim().trimEnd('/')
                if (base.isEmpty()) throw OptionalServiceException("Football service is not configured.")
                val url = "$base/fixtures?date=$date"
                val root = callJson(url, apiKey)
                val response = root.arr("response") ?: JsonArray(emptyList())
                Result.success(response.mapNotNull { parseFixture(it as? JsonObject ?: return@mapNotNull null) })
            } catch (e: Exception) {
                Result.failure(OptionalServiceException(e.message ?: "Could not load football data."))
            }
        }

    suspend fun loadStandings(baseUrl: String, apiKey: String, leagueId: String, season: String): Result<FootballLeagueStandings?> =
        withContext(Dispatchers.IO) {
            try {
                val base = baseUrl.trim().trimEnd('/')
                if (base.isEmpty() || leagueId.isBlank() || season.isBlank()) return@withContext Result.success(null)
                val url = "$base/standings?league=${UrlUtils.encode(leagueId)}&season=${UrlUtils.encode(season)}"
                val root = callJson(url, apiKey)
                val first = root.arr("response")?.firstOrNull() as? JsonObject
                val league = first?.obj("league")
                val table = league?.arr("standings")?.firstOrNull() as? JsonArray
                if (table == null) return@withContext Result.success(null)
                val rows = table.mapNotNull { rowEl ->
                    val row = rowEl as? JsonObject ?: return@mapNotNull null
                    val team = row.obj("team")
                    val all = row.obj("all")
                    FootballStandingRow(
                        rank = row.int("rank"),
                        teamName = team?.str("name").orEmpty(),
                        teamLogo = team?.str("logo").orEmpty(),
                        played = all?.int("played") ?: 0,
                        wins = all?.int("win") ?: 0,
                        draws = all?.int("draw") ?: 0,
                        losses = all?.int("lose") ?: 0,
                        goalsDiff = row.int("goalsDiff"),
                        points = row.int("points"),
                    )
                }
                Result.success(FootballLeagueStandings(leagueName = league.str("name"), rows = rows))
            } catch (e: Exception) {
                Result.failure(OptionalServiceException(e.message ?: "Could not load standings."))
            }
        }

    private fun callJson(url: String, apiKey: String): JsonObject {
        val headers = if (apiKey.isNotBlank()) mapOf("x-apisports-key" to apiKey.trim()) else emptyMap()
        val root = parseJsonOrError(client.getString(url, headers)) as? JsonObject
            ?: throw OptionalServiceException("Unexpected football service response.")
        val errors = root["errors"]
        if (errors is JsonObject && errors.isNotEmpty()) {
            val message = errors.values.map { it.text() }.filter { it.isNotBlank() }.joinToString("; ")
            if (message.isNotBlank()) throw OptionalServiceException(message)
        }
        return root
    }

    private fun parseFixture(obj: JsonObject): FootballFixture? {
        val fixture = obj.obj("fixture") ?: return null
        val id = fixture.str("id")
        if (id.isBlank()) return null
        val status = fixture.obj("status")
        val league = obj.obj("league")
        val teams = obj.obj("teams")
        val home = teams?.obj("home")
        val away = teams?.obj("away")
        val goals = obj.obj("goals")
        val venue = fixture.obj("venue")
        return FootballFixture(
            id = id,
            dateMs = parseIsoDate(fixture.str("date")),
            statusShort = status?.str("short").orEmpty(),
            statusLong = status?.str("long").orEmpty(),
            elapsed = status?.intOrNull("elapsed"),
            league = league?.str("name").orEmpty(),
            leagueLogo = league?.str("logo").orEmpty(),
            home = FootballTeam(home?.str("name").orEmpty(), home?.str("logo").orEmpty()),
            away = FootballTeam(away?.str("name").orEmpty(), away?.str("logo").orEmpty()),
            homeGoals = goals?.intOrNull("home"),
            awayGoals = goals?.intOrNull("away"),
            venue = venue?.strAny("name", "city").orEmpty(),
        )
    }

    private fun parseIsoDate(raw: String): Long {
        if (raw.isBlank()) return 0L
        val patterns = listOf("yyyy-MM-dd'T'HH:mm:ssXXX", "yyyy-MM-dd'T'HH:mm:ss'Z'", "yyyy-MM-dd'T'HH:mm:ss.SSSXXX")
        for (pattern in patterns) {
            try {
                val format = SimpleDateFormat(pattern, Locale.US)
                format.timeZone = TimeZone.getTimeZone("UTC")
                val date = format.parse(raw)
                if (date != null) return date.time
            } catch (_: Exception) {
            }
        }
        return 0L
    }
}
