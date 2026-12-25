package co.cloudtv.app

import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end UI flow on the Android runtime: onboarding -> Add Playlist against a local Xtream
 * MockWebServer (including Keystore password storage) -> Home -> category -> channel list.
 */
@RunWith(AndroidJUnit4::class)
class AddPlaylistFlowInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                val body = when {
                    path.contains("action=get_live_categories") ->
                        """[{"category_id":"1","category_name":"News"}]"""
                    path.contains("action=get_live_streams") ->
                        """[{"stream_id":"101","num":1,"name":"Test News HD","category_id":"1","epg_channel_id":"epg1","tv_archive":1}]"""
                    path.contains("action=get_short_epg") ->
                        """{"epg_listings":[{"title":"Test Programme","description":"","start_timestamp":${System.currentTimeMillis() / 1000},"stop_timestamp":${System.currentTimeMillis() / 1000 + 3600},"has_archive":1}]}"""
                    else ->
                        """{"user_info":{"username":"demo","auth":1,"status":"Active","exp_date":"${System.currentTimeMillis() / 1000 + 86_400 * 30}","max_connections":2,"allowed_output_formats":["m3u8","ts"]},"server_info":{"url":"localhost","port":"8080","timezone":"UTC"}}"""
                }
                return MockResponse().setResponseCode(200).setBody(body)
            }
        }
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun signInWithMockXtreamProviderShowsChannels() {
        // Onboarding -> Add Playlist.
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithText("Add Playlist").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Add Playlist").performClick()

        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size >= 4
        }
        val fields = composeRule.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("QA Mock")
        fields[1].performTextInput(server.url("/").toString().trimEnd('/'))
        fields[2].performTextInput("demo")
        fields[3].performTextInput("secret123")
        composeRule.onNodeWithText("Sign In").performClick()

        // Home loads one channel and the News category from the provider.
        composeRule.waitUntil(timeoutMillis = 25_000) {
            composeRule.onAllNodesWithText("1 channel").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText("News").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("News").performClick()

        // Channel list shows the provider channel with its number.
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithText("Test News HD").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Test News HD").assertExists()
    }
}
