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
        api = XtreamApi(
            OkHttpClient.Builder()
                .connectTimeout(3, TimeUnit.SECONDS)
                .readTimeout(3, TimeUnit.SECONDS)
                .build()
        )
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
        assertThat(server.takeRequest().path).startsWith("/player_api.php?username=demo&password=secret")
    }

    @Test
    fun authenticate_authZeroShowsProviderMessage() = runTest {
        server.enqueue(MockResponse().setBody("""{"user_info":{"auth":0,"message":"Subscription expired"}}"""))
        val result = api.authenticate(base, "demo", "bad")
        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()?.message).isEqualTo("Subscription expired")
    }

    @Test
    fun fetch_reportsHttpAndNonJsonErrors() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))
        val http = api.fetchLiveCategories(base, "u", "p")
        assertThat(http.isFailure).isTrue()
        assertThat(http.exceptionOrNull()?.message).contains("HTTP 500")

        server.enqueue(MockResponse().setBody("<html>not json</html>"))
        val html = api.fetchLiveChannels(base, "u", "p")
        assertThat(html.isFailure).isTrue()
        assertThat(html.exceptionOrNull()?.message).contains("JSON")
    }

    @Test
    fun fetchLiveCategories_preservesOrderAndDeduplicates() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """[
                  {"category_id":"3","category_name":"Sports"},
                  {"category_id":"1","category_name":"News"},
                  {"category_id":"3","category_name":"Sports duplicate"},
                  {"category_id":null,"category_name":"Broken"},
                  {"category_id":"4","category_name":null}
                ]"""
            )
        )
        val categories = api.fetchLiveCategories(base, "u", "p").getOrThrow()
        assertThat(categories.map { it.id }).containsExactly("3", "1", "4").inOrder()
        assertThat(categories[0].name).isEqualTo("Sports")
        assertThat(categories[2].name).isEqualTo("Category 4")
        val path = server.takeRequest().path ?: ""
        assertThat(path).contains("action=get_live_categories")
    }

    @Test
    fun fetchLiveChannels_preservesProviderOrderAndParsesNumbersAndArchive() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """[
                  {"num":2,"name":"Zeta News","stream_id":101,"stream_icon":null,
                   "epg_channel_id":"zeta.hd","added":"1700000000","category_id":"1","tv_archive":1,"tv_archive_duration":"7"},
                  {"num":"1","name":"Alpha Sports","stream_id":"102","stream_icon":"http://img/a.png","tv_archive":0,"tv_archive_duration":0,"category_id":2},
                  {"name":"No id"}
                ]"""
            )
        )
        val channels = api.fetchLiveChannels(base, "u", "p").getOrThrow()
        assertThat(channels).hasSize(2)
        // Provider order is preserved (Zeta before Alpha), no alphabetical sorting.
        assertThat(channels.map { it.id }).containsExactly("101", "102").inOrder()
        assertThat(channels[0].name).isEqualTo("Zeta News")
        assertThat(channels[0].number).isEqualTo(2)
        assertThat(channels[0].icon).isEmpty()
        assertThat(channels[0].epgChannelId).isEqualTo("zeta.hd")
        assertThat(channels[0].tvArchive).isTrue()
        assertThat(channels[0].tvArchiveDuration).isEqualTo(7)
        assertThat(channels[1].number).isEqualTo(1)
        assertThat(channels[1].tvArchive).isFalse()
        assertThat(channels[1].categoryId).isEqualTo("2")
        assertThat(channels[0].initials).isEqualTo("ZN")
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
                  {"id":"2","title":"$plain","description":"","start_timestamp":${now + 3600},"stop_timestamp":${now + 7200},"has_archive":1},
                  {"id":"1","title":"$title","description":"$desc","start_timestamp":$now,"stop_timestamp":${now + 3600},"has_archive":0}
                ]}"""
            )
        )
        val programmes = api.fetchShortEpg(base, "u", "p", "101", 12, "UTC").getOrThrow()
        assertThat(programmes).hasSize(2)
        assertThat(programmes[0].title).isEqualTo("Evening News")
        assertThat(programmes[0].description).isEqualTo("Headlines and analysis")
        assertThat(programmes[0].startMs).isEqualTo(now * 1000)
        assertThat(programmes[0].hasArchive).isFalse()
        assertThat(programmes[1].title).isEqualTo("Sport Live")
        assertThat(programmes[1].hasArchive).isTrue()
        val requestPath = server.takeRequest().path ?: ""
        assertThat(requestPath).contains("action=get_short_epg")
        assertThat(requestPath).contains("stream_id=101")
        assertThat(requestPath).contains("limit=12")
    }

    @Test
    fun fetchShortEpg_missingArchiveFlagDefaultsToAvailable() = runTest {
        val now = System.currentTimeMillis() / 1000
        server.enqueue(
            MockResponse().setBody(
                """{"epg_listings":[{"title":"Plain Title","description":"Plain description","start_timestamp":$now,"stop_timestamp":${now + 1800}}]}"""
            )
        )
        val programmes = api.fetchShortEpg(base, "u", "p", "5", 12, "UTC").getOrThrow()
        assertThat(programmes).hasSize(1)
        assertThat(programmes[0].title).isEqualTo("Plain Title")
        assertThat(programmes[0].description).isEqualTo("Plain description")
        assertThat(programmes[0].hasArchive).isTrue()
    }

    @Test
    fun actionErrorPayloadBecomesFailure() = runTest {
        server.enqueue(MockResponse().setBody("""{"message":"Invalid username or password"}"""))
        val result = api.fetchLiveChannels(base, "u", "p")
        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()?.message).isEqualTo("Invalid username or password")
    }
}
