package co.cloudtv.app.data

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.IOException

class CloudTvRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var repository: CloudTvRepository

    private val channelsJson = """
        {"count":4,"channels":[
          {"id":"s2","name":"Sports Two FHD","stream_url":"https://stream.example/s2.m3u8","category":"Sports","sort_order":2,"is_active":true},
          {"id":"n1","name":"News One HD","stream_url":"","category":"News","sort_order":1,"is_active":true},
          {"id":"s1","name":"Sports One HD","stream_url":"https://stream.example/s1.m3u8","category":"Sports","sort_order":1,"is_active":true},
          {"id":"off","name":"Inactive","stream_url":"https://stream.example/off.m3u8","category":"Sports","sort_order":0,"is_active":false}
        ]}
    """.trimIndent()

    private val heroJson = """
        {"count":1,"slides":[{"id":"h1","title":"Match Day","subtitle":"Live","description":"","image_url":"https://cdn.example/h.jpg","sort_order":1,"is_active":true}]}
    """.trimIndent()

    private val settingsJson = """
        [{"setting_key":"site_name","setting_value":"CLOUDTV"},{"setting_key":"site_description","setting_value":"Live Sports Streaming"}]
    """.trimIndent()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.startsWith("/functions/v1/channels") -> MockResponse().setResponseCode(200).setBody(channelsJson)
                    path.startsWith("/functions/v1/hero") -> MockResponse().setResponseCode(200).setBody(heroJson)
                    path.startsWith("/rest/v1/site_settings") -> MockResponse().setResponseCode(200).setBody(settingsJson)
                    path.startsWith("/functions/v1/push-register") -> MockResponse().setResponseCode(200).setBody("{}")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()
        val api = CloudTvApi(OkHttpClient(), server.url("/").toString(), "test-key")
        repository = CloudTvRepository(api)
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
    }

    @Test
    fun loadCatalogSortsByCmsSortOrderKeepsStableTiesAndFiltersInactive() = runBlocking {
        val result = repository.loadCatalog()
        assertThat(result.isSuccess).isTrue()
        val catalog = result.getOrThrow()
        assertThat(catalog.channels.map { it.id }).containsExactly("n1", "s1", "s2").inOrder()
        assertThat(catalog.categories.map { it.name }).containsExactly("News", "Sports").inOrder()
        assertThat(catalog.heroSlides.map { it.id }).containsExactly("h1")
        assertThat(catalog.settings.siteName).isEqualTo("CLOUDTV")
        assertThat(catalog.channel("off")).isNull()
        assertThat(repository.peekCached()).isSameInstanceAs(catalog)
        val state = repository.state.value
        assertThat(state).isInstanceOf(CatalogState.Ready::class.java)
        assertThat((state as CatalogState.Ready).catalog).isSameInstanceAs(catalog)
    }

    @Test
    fun loadCatalogMapsServerErrorWithoutCache() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                MockResponse().setResponseCode(500).setBody("server error")
        }
        val result = repository.loadCatalog()
        assertThat(result.isFailure).isTrue()
        val error = result.exceptionOrNull() as CatalogException
        assertThat(error.error).isEqualTo(CatalogError.Server(500))
        assertThat(repository.state.value).isEqualTo(CatalogState.Error(CatalogError.Server(500)))
    }

    @Test
    fun loadCatalogMapsInvalidResponse() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.startsWith("/functions/v1/channels") -> MockResponse().setResponseCode(200).setBody("not json")
                    path.startsWith("/functions/v1/hero") -> MockResponse().setResponseCode(200).setBody(heroJson)
                    else -> MockResponse().setResponseCode(200).setBody(settingsJson)
                }
            }
        }
        val result = repository.loadCatalog()
        val error = result.exceptionOrNull() as CatalogException
        assertThat(error.error).isEqualTo(CatalogError.InvalidResponse)
    }

    @Test
    fun loadCatalogMapsOfflineWhenServerUnreachable() = runBlocking {
        val url = server.url("/").toString()
        server.shutdown()
        val api = CloudTvApi(OkHttpClient(), url, "test-key")
        val offlineRepository = CloudTvRepository(api)
        val result = offlineRepository.loadCatalog()
        val error = result.exceptionOrNull() as CatalogException
        assertThat(error.error).isEqualTo(CatalogError.Offline)
        assertThat(offlineRepository.state.value).isEqualTo(CatalogState.Error(CatalogError.Offline))
    }

    @Test
    fun successfulCachedCatalogSurvivesFailedRefresh() = runBlocking {
        val loaded = repository.loadCatalog().getOrThrow()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = MockResponse().setResponseCode(503)
        }
        val refresh = repository.loadCatalog(forceRefresh = true)
        assertThat(refresh.isFailure).isTrue()
        val state = repository.state.value as CatalogState.Ready
        assertThat(state.catalog).isSameInstanceAs(loaded)
        assertThat(state.refreshing).isFalse()
        assertThat(state.error).isEqualTo(CatalogError.Server(503))
        assertThat(repository.peekCached()).isSameInstanceAs(loaded)
    }

    @Test
    fun refreshChannelUpdatesStreamUrlAndKeepsOtherChannels(): Unit = runBlocking {
        repository.loadCatalog().getOrThrow()
        val updatedJson = channelsJson.replace("https://stream.example/s1.m3u8", "https://stream.example/s1-fresh.m3u8")
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                MockResponse().setResponseCode(200).setBody(updatedJson)
        }
        val fresh = repository.refreshChannel("s1")
        assertThat(fresh).isNotNull()
        assertThat(fresh!!.streamUrl).isEqualTo("https://stream.example/s1-fresh.m3u8")
        assertThat(repository.peekCached()?.channel("s1")?.streamUrl)
            .isEqualTo("https://stream.example/s1-fresh.m3u8")
        assertThat(repository.peekCached()?.channel("s2")?.streamUrl)
            .isEqualTo("https://stream.example/s2.m3u8")
        assertThat(repository.peekCached()?.heroSlides?.map { it.id }).containsExactly("h1")
    }

    @Test
    fun refreshChannelReturnsNullOnFailureWithoutLosingCatalog() = runBlocking {
        val loaded = repository.loadCatalog().getOrThrow()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = MockResponse().setResponseCode(500)
        }
        assertThat(repository.refreshChannel("s1")).isNull()
        assertThat(repository.peekCached()).isSameInstanceAs(loaded)
    }

    @Test
    fun queueForReturnsPlayableSameCategoryChannelsInCmsOrder() = runBlocking {
        val catalog = repository.loadCatalog().getOrThrow()
        val sportsOne = catalog.channel("s1")!!
        val queue = repository.queueFor(sportsOne)
        assertThat(queue.map { it.id }).containsExactly("s1", "s2").inOrder()
        assertThat(repository.queueFor(catalog.channel("n1")!!)).isEmpty()
    }

    @Test
    fun registerPushTokenReportsServerResult() = runBlocking {
        assertThat(repository.registerPushToken("token-1")).isTrue()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = MockResponse().setResponseCode(500)
        }
        assertThat(repository.registerPushToken("token-2")).isFalse()
    }

    @Test
    fun applyQaCatalogServesFixtureWithoutNetwork(): Unit = runBlocking {
        server.shutdown()
        val offlineRepository = CloudTvRepository(
            CloudTvApi(OkHttpClient(), "http://127.0.0.1:1/", "key")
        )
        offlineRepository.applyQaCatalog(QaFixture.catalog())
        val result = offlineRepository.loadCatalog(forceRefresh = true)
        assertThat(result.isSuccess).isTrue()
        assertThat(result.getOrThrow().channels.map { it.id })
            .containsExactlyElementsIn(QaFixture.catalog().channels.map { it.id }).inOrder()
    }
}
