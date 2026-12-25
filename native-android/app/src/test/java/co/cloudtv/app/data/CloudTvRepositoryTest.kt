package co.cloudtv.app.data

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

class CloudTvRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var repository: CloudTvRepository

    private val channelsFixture = loadFixture("channels.json")
    private val heroFixture = loadFixture("hero.json")
    private val settingsFixture = loadFixture("site_settings.json")

    @Volatile
    private var channelsBody: String = channelsFixture
    @Volatile
    private var channelsResponse: MockResponse? = null
    @Volatile
    private var heroFails: Boolean = false
    @Volatile
    private var settingsFails: Boolean = false
    @Volatile
    private var pushFails: Boolean = false

    @Before
    fun setUp() {
        channelsBody = channelsFixture
        channelsResponse = null
        heroFails = false
        settingsFails = false
        pushFails = false

        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when (path) {
                    "/functions/v1/channels" -> channelsResponse ?: jsonResponse(channelsBody)
                    "/functions/v1/hero" -> if (heroFails) {
                        MockResponse().setResponseCode(500)
                    } else {
                        jsonResponse(heroFixture)
                    }

                    "/rest/v1/site_settings" -> if (settingsFails) {
                        MockResponse().setResponseCode(500)
                    } else {
                        jsonResponse(settingsFixture)
                    }

                    "/functions/v1/push-register" -> if (pushFails) {
                        MockResponse().setResponseCode(500)
                    } else {
                        jsonResponse("{}")
                    }

                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("apikey", "test-publishable-key")
                    .build()
                chain.proceed(request)
            }
            .build()
        val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            explicitNulls = false
        }
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(CloudTvApi::class.java)
        repository = CloudTvRepository(api)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `loads the verified production CMS fixtures and preserves channel order`() = runBlocking {
        val catalog = repository.loadCatalog().getOrThrow()

        assertThat(catalog.channels).hasSize(36)
        assertThat(catalog.playableChannels).hasSize(20)
        assertThat(catalog.channels.first().name).isEqualTo("beIN SPORTS 1")
        assertThat(catalog.channels[1].name).isEqualTo("beIN SPORTS 2")
        assertThat(catalog.channels[8].name).isEqualTo("AD SPORT 1 HD")
        assertThat(catalog.channels.last().name).isEqualTo("Dijlah TV")
        assertThat(catalog.channels.map { it.sortOrder }).isInOrder()

        val first = catalog.channel("515c33e3-fee5-4158-b676-4964ef61d4b3")!!
        assertThat(first.isPlayable).isTrue()
        assertThat(first.streamUrl).isEqualTo("https://stream.cloudtv.co/hls/ch1/index.m3u8")
        assertThat(first.logoUrl).contains("bein-sports-1.png")
        assertThat(first.isActive).isTrue()

        val emptyStream = catalog.channel("56041068-f73c-4136-b2c9-3e44c3220df6")!!
        assertThat(emptyStream.name).isEqualTo("Al Rabiaa Sports 1+")
        assertThat(emptyStream.streamUrl).isNull()
        assertThat(emptyStream.isPlayable).isFalse()
        assertThat(emptyStream.logoUrl).isNull()

        assertThat(catalog.heroSlides).hasSize(1)
        assertThat(catalog.heroSlides.first().title).isEqualTo("CloudTV")
        assertThat(catalog.heroSlides.first().subtitle).isEqualTo("Live Sports Streaming")
        assertThat(catalog.heroSlides.first().buttonUrl).isEqualTo("/live")
        assertThat(catalog.settings.siteName).isEqualTo("CLOUDTV")
        assertThat(catalog.settings.siteDescription).isEqualTo("Live Sports Streaming")
        assertThat(catalog.settings.supportUrl).isNull()

        assertThat(catalog.categories.map { it.name }).containsExactly("Sports", "News", "General").inOrder()
        assertThat(catalog.categories.first { it.name == "Sports" }.channelCount).isEqualTo(32)
        assertThat(catalog.categories.first { it.name == "Sports" }.playableCount).isEqualTo(18)
        assertThat(catalog.categories.first { it.name == "News" }.playableCount).isEqualTo(2)
        assertThat(catalog.categories.first { it.name == "General" }.playableCount).isEqualTo(0)
    }

    @Test
    fun `sends the publishable key and verified paths`() = runBlocking {
        repository.loadCatalog().getOrThrow()
        val requests = List(3) { server.takeRequest(2, TimeUnit.SECONDS)!! }
        val paths = requests.map { it.requestUrl!!.encodedPath }.toSet()
        assertThat(paths).containsExactly(
            "/functions/v1/channels",
            "/functions/v1/hero",
            "/rest/v1/site_settings",
        )
        assertThat(requests.all { it.getHeader("apikey") == "test-publishable-key" }).isTrue()
        val settingsRequest = requests.first { it.requestUrl!!.encodedPath == "/rest/v1/site_settings" }
        assertThat(settingsRequest.requestUrl!!.queryParameter("select")).isEqualTo("setting_key,setting_value")
        assertThat(requests.none { it.requestUrl!!.encodedPath.contains("/functions/v1/settings") }).isTrue()
        assertThat(requests.none { it.requestUrl!!.encodedPath.contains("/functions/v1/status") }).isTrue()
    }

    @Test
    fun `drops inactive rows, keeps unavailable rows and preserves CMS order`() = runBlocking {
        channelsBody = loadFixture("channels-edge-cases.json")
        val catalog = repository.loadCatalog().getOrThrow()

        assertThat(catalog.channels.map { it.name }).containsExactly("Beta Sports", "Empty Stream", "Alpha News").inOrder()
        assertThat(catalog.channels.none { it.name == "Hidden Channel" }).isTrue()
        assertThat(catalog.playableChannels.map { it.name }).containsExactly("Beta Sports", "Alpha News").inOrder()
        assertThat(catalog.channel("x3")!!.isPlayable).isFalse()
        assertThat(catalog.channel("x1")!!.isPlayable).isTrue()
        // Unknown JSON fields are ignored and categories are limited to the active catalog.
        assertThat(catalog.categories.map { it.name }).containsExactly("Sports", "News").inOrder()
    }

    @Test
    fun `caches the catalog in memory until a forced refresh`() = runBlocking {
        repository.loadCatalog().getOrThrow()
        assertThat(server.requestCount).isEqualTo(3)

        repository.loadCatalog().getOrThrow()
        assertThat(server.requestCount).isEqualTo(3)

        repository.loadCatalog(forceRefresh = true).getOrThrow()
        assertThat(server.requestCount).isEqualTo(6)
    }

    @Test
    fun `hero and settings failures do not take down the channel catalog`() = runBlocking {
        heroFails = true
        settingsFails = true
        val catalog = repository.loadCatalog().getOrThrow()

        assertThat(catalog.channels).hasSize(36)
        assertThat(catalog.heroSlides).isEmpty()
        assertThat(catalog.settings).isEqualTo(SiteSettings())
    }

    @Test
    fun `channel server failure maps to Server error and keeps nothing cached`() = runBlocking {
        channelsResponse = MockResponse().setResponseCode(503)
        val result = repository.loadCatalog()

        assertThat(result.isFailure).isTrue()
        val error = (result.exceptionOrNull() as CatalogException).error
        assertThat(error).isEqualTo(CatalogError.Server(503))
        assertThat(repository.peekCached()).isNull()
    }

    @Test
    fun `disconnected channel request maps to Offline error`() = runBlocking {
        channelsResponse = MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START)
        val result = repository.loadCatalog()

        assertThat(result.isFailure).isTrue()
        val error = (result.exceptionOrNull() as CatalogException).error
        assertThat(error).isEqualTo(CatalogError.Offline)
    }

    @Test
    fun `malformed channels JSON maps to InvalidResponse`() = runBlocking {
        channelsResponse = jsonResponse("{not-json")
        val result = repository.loadCatalog()

        assertThat(result.isFailure).isTrue()
        val error = (result.exceptionOrNull() as CatalogException).error
        assertThat(error).isEqualTo(CatalogError.InvalidResponse)
    }

    @Test
    fun `refreshChannel returns a refreshed stream URL from the verified channels endpoint`() = runBlocking {
        repository.loadCatalog().getOrThrow()
        val refreshedUrl = "https://stream.cloudtv.co/hls/ch1/refreshed.m3u8?token=fixture"
        channelsBody = channelsFixture.replace(
            "https://stream.cloudtv.co/hls/ch1/index.m3u8",
            refreshedUrl,
        )

        val refreshed = repository.refreshChannel("515c33e3-fee5-4158-b676-4964ef61d4b3")

        assertThat(refreshed).isNotNull()
        assertThat(refreshed!!.streamUrl).isEqualTo(refreshedUrl)
        assertThat(repository.peekCached()!!.channel("515c33e3-fee5-4158-b676-4964ef61d4b3")!!.streamUrl)
            .isEqualTo(refreshedUrl)
        // Hero and settings already cached; refreshChannels only calls the channels endpoint.
        val paths = List(server.requestCount) { server.takeRequest(1, TimeUnit.SECONDS)!!.requestUrl!!.encodedPath }
        assertThat(paths.count { it == "/functions/v1/channels" }).isEqualTo(2)
    }

    @Test
    fun `registerPushToken posts only the documented token field`() = runBlocking {
        val ok = repository.registerPushToken("fcm-test-token")

        assertThat(ok).isTrue()
        val request = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertThat(request.method).isEqualTo("POST")
        assertThat(request.requestUrl!!.encodedPath).isEqualTo("/functions/v1/push-register")
        assertThat(request.getHeader("apikey")).isEqualTo("test-publishable-key")
        assertThat(request.body.readUtf8()).isEqualTo("""{"token":"fcm-test-token"}""")
    }

    @Test
    fun `registerPushToken reports failure without throwing`() = runBlocking {
        pushFails = true
        assertThat(repository.registerPushToken("fcm-test-token")).isFalse()
    }

    private fun jsonResponse(body: String): MockResponse = MockResponse()
        .setResponseCode(200)
        .setHeader("Content-Type", "application/json")
        .setBody(body)

    private fun loadFixture(name: String): String =
        checkNotNull(javaClass.classLoader?.getResource("fixtures/$name")) {
            "Missing fixture $name"
        }.readText()
}
