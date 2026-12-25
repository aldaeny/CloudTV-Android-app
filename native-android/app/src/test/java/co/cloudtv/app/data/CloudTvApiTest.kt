package co.cloudtv.app.data

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationException
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test

class CloudTvApiTest {

    private lateinit var server: MockWebServer
    private lateinit var api: CloudTvApi

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api = CloudTvApi(
            client = OkHttpClient(),
            baseUrl = server.url("/").toString(),
            apiKey = "test-publishable-key",
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun getChannelsSendsPublishableKeyHeaderAndParsesResponse() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {"count":2,"channels":[
                  {"id":"1","name":"Sports One HD","logo_url":"https://cdn.example/1.png","stream_url":"https://stream.example/1.m3u8","category":"Sports","sort_order":1,"is_active":true},
                  {"id":"2","name":"News 24","category":"News","sort_order":2,"is_active":true}
                ]}
                """.trimIndent()
            )
        )
        val response = api.getChannels()
        assertThat(response.count).isEqualTo(2)
        assertThat(response.channels).hasSize(2)
        assertThat(response.channels[0].name).isEqualTo("Sports One HD")
        assertThat(response.channels[0].logoUrl).isEqualTo("https://cdn.example/1.png")
        assertThat(response.channels[1].streamUrl).isNull()

        val request = server.takeRequest()
        assertThat(request.method).isEqualTo("GET")
        assertThat(request.path).isEqualTo("/functions/v1/channels")
        assertThat(request.getHeader("apikey")).isEqualTo("test-publishable-key")
        assertThat(request.getHeader("Accept")).isEqualTo("application/json")
    }

    @Test
    fun getHeroAndGetSettingsUseVerifiedPaths() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"count":1,"slides":[{"id":"h1","title":"CLOUDTV","image_url":"https://cdn.example/hero.jpg","sort_order":1,"is_active":true}]}"""
            )
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """[{"setting_key":"site_name","setting_value":"CLOUDTV"}]"""
            )
        )
        val hero = api.getHero()
        assertThat(hero.slides).hasSize(1)
        assertThat(hero.slides[0].title).isEqualTo("CLOUDTV")
        val settings = api.getSettings()
        assertThat(settings).hasSize(1)
        assertThat(settings[0].key).isEqualTo("site_name")
        assertThat(settings[0].value).isEqualTo("CLOUDTV")

        assertThat(server.takeRequest().path).isEqualTo("/functions/v1/hero")
        assertThat(server.takeRequest().path)
            .isEqualTo("/rest/v1/site_settings?select=setting_key,setting_value")
    }

    @Test
    fun registerPushTokenPostsTokenJsonAndReportsSuccess() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true}"""))
        val ok = api.registerPushToken("fcm-token-123")
        assertThat(ok).isTrue()
        val request = server.takeRequest()
        assertThat(request.method).isEqualTo("POST")
        assertThat(request.path).isEqualTo("/functions/v1/push-register")
        assertThat(request.getHeader("apikey")).isEqualTo("test-publishable-key")
        assertThat(request.body.readUtf8()).isEqualTo("""{"token":"fcm-token-123"}""")

        server.enqueue(MockResponse().setResponseCode(500))
        assertThat(api.registerPushToken("fcm-token-456")).isFalse()
    }

    @Test
    fun nonSuccessfulStatusThrowsHttpExceptionWithCode() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503).setBody("unavailable"))
        val failure = runCatching { api.getChannels() }.exceptionOrNull()
        assertThat(failure).isInstanceOf(CloudTvHttpException::class.java)
        assertThat((failure as CloudTvHttpException).code).isEqualTo(503)
    }

    @Test
    fun malformedJsonThrowsSerializationException() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody("not json"))
        val failure = runCatching { api.getChannels() }.exceptionOrNull()
        assertThat(failure).isInstanceOf(SerializationException::class.java)
    }
}
