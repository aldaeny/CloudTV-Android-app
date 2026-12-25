package co.cloudtv.app.data

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class XtreamApiTest {

    private lateinit var server: MockWebServer
    private lateinit var api: XtreamApi
    private lateinit var base: String

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        base = server.url("/").toString().trimEnd('/')
        val client = OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS)
            .build()
        api = XtreamApi(client)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun authenticate_parsesFlexibleUserAndServerInfo() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "user_info": {
                    "username": "demo",
                    "password": "secret",
                    "auth": 1,
                    "status": "Active",
                    "exp_date": "${(System.currentTimeMillis() / 1000) + 86400}",
                    "max_connections": "2",
                    "allowed_output_formats": ["m3u8", "ts"],
                    "message": "Welcome"
                  },
                  "server_info": { "url": "provider.example", "port": "8080", "timezone": "Europe/London", "https_port": "8443" }
                }
                """.trimIndent()
            )
        )
        val result = api.authenticate(base, "demo", "secret")
        assertThat(result.isSuccess).isTrue()
        val auth = result.getOrThrow()
        assertThat(auth.baseUrl).isEqualTo(base)
        assertThat(auth.profile.user.auth).isTrue()
        assertThat(auth.profile.user.status).isEqualTo("Active")
        assertThat(auth.profile.user.maxConnections).isEqualTo(2)
        assertThat(auth.profile.user.allowedFormats).containsExactly("m3u8", "ts")
        assertThat(auth.profile.server.timezone).isEqualTo("Europe/London")
        val request = server.takeRequest()
        assertThat(request.path).startsWith("/player_api.php?username=demo&password=secret")
    }

    @Test
    fun authenticate_authZeroShowsProviderMessage() = runTest {
        server.enqueue(MockResponse().setBody("""{"user_info":{"auth":0,"message":"Subscription expired"}}"""))
        val result = api.authenticate(base, "demo", "bad")
        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()?.message).isEqualTo("Subscription expired")
    }

    @Test
    fun authenticate_reportsHttpAndNonJsonErrors() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))
        val http = api.fetchCategories(base, "u", "p", "get_live_categories")
        assertThat(http.isFailure).isTrue()
        assertThat(http.exceptionOrNull()?.message).contains("HTTP 500")

        server.enqueue(MockResponse().setBody("<html>not json</html>"))
        val html = api.fetchMovies(base, "u", "p")
        assertThat(html.isFailure).isTrue()
        assertThat(html.exceptionOrNull()?.message).contains("JSON")
    }

    @Test
    fun fetchCategories_parsesAndDeduplicates() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """[
                  {"category_id":"1","category_name":"News","parent_id":0},
                  {"category_id":2,"category_name":"Sports","parent_id":null},
                  {"category_id":"1","category_name":"News duplicate"},
                  {"category_id":null,"category_name":"Broken"},
                  {"category_id":"4","category_name":null}
                ]"""
            )
        )
        val categories = api.fetchCategories(base, "u", "p", "get_live_categories").getOrThrow()
        assertThat(categories.map { it.id }).containsExactly("1", "2", "4").inOrder()
        assertThat(categories.first().name).isEqualTo("News")
        assertThat(categories[1].name).isEqualTo("Sports")
        assertThat(categories[2].name).isEqualTo("Category 4")
        assertThat(server.takeRequest().path).contains("action=get_live_categories")
    }

    @Test
    fun fetchLiveChannels_parsesArchiveFlagsAndNulls() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """[
                  {"num":1,"name":"News HD","stream_type":"live","stream_id":101,"stream_icon":null,
                   "epg_channel_id":"news.hd","added":"1700000000","category_id":"1","tv_archive":1,"tv_archive_duration":"7"},
                  {"name":"No id"},
                  {"name":"No archive","stream_id":"102","tv_archive":0,"tv_archive_duration":0,"category_id":2}
                ]"""
            )
        )
        val channels = api.fetchLiveChannels(base, "u", "p").getOrThrow()
        assertThat(channels).hasSize(2)
        assertThat(channels[0].id).isEqualTo("101")
        assertThat(channels[0].icon).isEmpty()
        assertThat(channels[0].epgChannelId).isEqualTo("news.hd")
        assertThat(channels[0].tvArchive).isTrue()
        assertThat(channels[0].tvArchiveDuration).isEqualTo(7)
        assertThat(channels[0].added).isEqualTo(1_700_000_000L)
        assertThat(channels[1].tvArchive).isFalse()
        assertThat(channels[1].categoryId).isEqualTo("2")
    }

    @Test
    fun fetchMovies_parsesNumericRatingsAndContainers() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """[
                  {"stream_id":55,"name":"Film","stream_icon":"http://img/p.jpg","rating":"7.5","rating_5based":3.7,
                   "container_extension":"mkv","category_id":"7","added":"1700000000","year":"2021","genre":"Drama"},
                  {"stream_id":"56","name":"No container","category_id":"7"}
                ]"""
            )
        )
        val movies = api.fetchMovies(base, "u", "p").getOrThrow()
        assertThat(movies).hasSize(2)
        assertThat(movies[0].id).isEqualTo("55")
        assertThat(movies[0].containerExtension).isEqualTo("mkv")
        assertThat(movies[0].rating).isEqualTo("7.5")
        assertThat(movies[0].year).isEqualTo("2021")
        assertThat(movies[1].containerExtension).isEqualTo("mp4")
    }

    @Test
    fun fetchMovieInfo_mergesInfoAndMovieData() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{
                  "info": {"movie_image":"http://img/poster.jpg","plot":"A long plot","cast":"Actor A, Actor B",
                           "director":"Director D","duration":"120","genre":"Action","releaseDate":"2020-05-01",
                           "rating":"8.2","youtube_trailer":"abc123","backdrop_path":"http://img/b.jpg"},
                  "movie_data": {"stream_id":55,"name":"Film","container_extension":"mkv","added":"1700000000"}
                }"""
            )
        )
        val baseMovie = Movie(id = "55", name = "Film")
        val movie = api.fetchMovieInfo(base, "u", "p", baseMovie).getOrThrow()
        assertThat(movie.icon).isEqualTo("http://img/poster.jpg")
        assertThat(movie.plot).isEqualTo("A long plot")
        assertThat(movie.cast).isEqualTo("Actor A, Actor B")
        assertThat(movie.director).isEqualTo("Director D")
        assertThat(movie.containerExtension).isEqualTo("mkv")
        assertThat(movie.year).isEqualTo("2020-05-01")
        assertThat(movie.youtubeTrailer).isEqualTo("abc123")
        assertThat(movie.backdrop).isEqualTo("http://img/b.jpg")
        assertThat(server.takeRequest().path).contains("action=get_vod_info")
    }

    @Test
    fun fetchSeriesInfo_parsesSeasonsEpisodesAndOrdersThem() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{
                  "seasons": [{"season_number": 2, "name": "Season 2"}, {"season_number": 1, "name": "Season 1"}],
                  "info": {"name": "Show","plot":"Full plot","cover":"http://img/cover.jpg","cast":"Lead","genre":"Drama","rating":"8.0"},
                  "episodes": {
                    "1": [
                      {"id":"e12","episode_num":2,"title":"Second","container_extension":"mkv","info":{"duration":"50","movie_image":"http://img/e12.jpg","plot":"Ep2"}},
                      {"id":"e11","episode_num":1,"title":"First","container_extension":"mp4","info":{"duration":"48","movie_image":"http://img/e11.jpg"}}
                    ],
                    "2": [ {"id":"e21","episode_num":1,"title":"","container_extension":"mp4","info":{}} ]
                  }
                }"""
            )
        )
        val detail = api.fetchSeriesInfo(base, "u", "p", Series(id = "90", name = "Show")).getOrThrow()
        assertThat(detail.series.plot).isEqualTo("Full plot")
        assertThat(detail.seasons.map { it.season }).containsExactly(1, 2).inOrder()
        assertThat(detail.seasons[0].episodes.map { it.id }).containsExactly("e11", "e12").inOrder()
        assertThat(detail.seasons[0].episodes[1].containerExtension).isEqualTo("mkv")
        assertThat(detail.seasons[0].episodes[0].thumbnail).isEqualTo("http://img/e11.jpg")
        assertThat(detail.seasons[1].episodes[0].title).isEqualTo("Episode 1")
        assertThat(server.takeRequest().path).contains("action=get_series_info")
    }

    @Test
    fun fetchShortEpg_decodesBase64AndOrdersProgrammes() = runTest {
        val now = System.currentTimeMillis() / 1000
        val title = android.util.Base64.encodeToString("Evening News".toByteArray(), android.util.Base64.NO_WRAP)
        val desc = android.util.Base64.encodeToString("Headlines and analysis".toByteArray(), android.util.Base64.NO_WRAP)
        val plain = android.util.Base64.encodeToString("Sport Live".toByteArray(), android.util.Base64.NO_WRAP)
        server.enqueue(
            MockResponse().setBody(
                """{"epg_listings":[
                  {"id":"2","title":"$plain","description":"","start_timestamp":${now + 3600},"stop_timestamp":${now + 7200},"has_archive":1,"now_playing":0},
                  {"id":"1","title":"$title","description":"$desc","start_timestamp":$now,"stop_timestamp":${now + 3600},"has_archive":0,"now_playing":1}
                ]}"""
            )
        )
        val programmes = api.fetchShortEpg(base, "u", "p", "101", 12, "UTC").getOrThrow()
        assertThat(programmes).hasSize(2)
        assertThat(programmes[0].title).isEqualTo("Evening News")
        assertThat(programmes[0].description).isEqualTo("Headlines and analysis")
        assertThat(programmes[0].startMs).isEqualTo(now * 1000)
        assertThat(programmes[1].title).isEqualTo("Sport Live")
        assertThat(programmes[1].hasArchive).isTrue()
        val requestPath = server.takeRequest().path ?: ""
        assertThat(requestPath).contains("action=get_short_epg")
        assertThat(requestPath).contains("stream_id=101")
        assertThat(requestPath).contains("limit=12")
    }

    @Test
    fun actionErrorPayloadBecomesFailure() = runTest {
        server.enqueue(MockResponse().setBody("""{"message":"Invalid username or password"}"""))
        val result = api.fetchMovies(base, "u", "p")
        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()?.message).isEqualTo("Invalid username or password")
    }
}
