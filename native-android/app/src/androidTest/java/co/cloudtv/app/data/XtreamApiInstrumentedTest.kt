package co.cloudtv.app.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

/** Instrumented coverage for the real Xtream live-TV HTTP stack on an Android device/emulator. */
@RunWith(AndroidJUnit4::class)
class XtreamApiInstrumentedTest {

    private lateinit var server: MockWebServer
    private lateinit var api: XtreamApi
    private lateinit var base: String

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        base = server.url("/").toString().trimEnd('/')
        api = XtreamApi(OkHttpClient.Builder().connectTimeout(5, TimeUnit.SECONDS).readTimeout(5, TimeUnit.SECONDS).build())
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun authenticateAndLoadLiveLibraryOnDevice() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """{"user_info":{"auth":1,"status":"Active","exp_date":"1893456000","max_connections":2,
                "allowed_output_formats":["m3u8","ts"]},"server_info":{"url":"localhost","port":"8080","timezone":"UTC"}}"""
            )
        )
        val auth = api.authenticate(base, "user", "pass").getOrThrow()
        assertThat(auth.profile.user.auth).isTrue()
        assertThat(auth.profile.user.maxConnections).isEqualTo(2)

        server.enqueue(MockResponse().setBody("""[{"category_id":"1","category_name":"News"}]"""))
        val categories = api.fetchLiveCategories(base, "user", "pass").getOrThrow()
        assertThat(categories.first().name).isEqualTo("News")

        server.enqueue(MockResponse().setBody("""[{"stream_id":1,"num":7,"name":"News HD","category_id":"1","tv_archive":1,"tv_archive_duration":7}]"""))
        val channels = api.fetchLiveChannels(base, "user", "pass").getOrThrow()
        assertThat(channels.single().tvArchive).isTrue()
        assertThat(channels.single().number).isEqualTo(7)
    }

    @Test
    fun shortEpgBase64DecodesOnDevice() = runBlocking {
        val title = android.util.Base64.encodeToString("Evening News".toByteArray(), android.util.Base64.NO_WRAP)
        server.enqueue(
            MockResponse().setBody(
                """{"epg_listings":[{"title":"$title","description":"","start_timestamp":1700000000,"stop_timestamp":1700003600,"has_archive":1}]}"""
            )
        )
        val programmes = api.fetchShortEpg(base, "u", "p", "1", 12, "UTC").getOrThrow()
        assertThat(programmes.single().title).isEqualTo("Evening News")
        assertThat(programmes.single().hasArchive).isTrue()
    }
}
