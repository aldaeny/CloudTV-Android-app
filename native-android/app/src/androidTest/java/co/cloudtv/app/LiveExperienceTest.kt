package co.cloudtv.app

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.view.View
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LiveExperienceTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val scenarios = ArrayList<ActivityScenario<MainActivity>>()

    @After
    fun tearDown() {
        for (scenario in scenarios) {
            runCatching { scenario.close() }
        }
        scenarios.clear()
    }

    private fun launch(
        screen: String? = null,
        locale: String? = "en",
        forceTv: Boolean = false,
    ): ActivityScenario<MainActivity> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            putExtra(MainActivity.EXTRA_QA_SEED, true)
            if (locale != null) putExtra(MainActivity.EXTRA_FORCE_LOCALE, locale)
            if (screen != null) putExtra(MainActivity.EXTRA_QA_SCREEN, screen)
            if (forceTv) putExtra(MainActivity.EXTRA_FORCE_TV, true)
        }
        return ActivityScenario.launch<MainActivity>(intent).also { scenarios.add(it) }
    }

    private fun waitForText(text: String, substring: Boolean = false, timeoutMillis: Long = 20_000) {
        composeRule.waitUntil(timeoutMillis) {
            composeRule.onAllNodesWithText(text, substring = substring)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun textExists(text: String, substring: Boolean = false): Boolean =
        composeRule.onAllNodesWithText(text, substring = substring)
            .fetchSemanticsNodes().isNotEmpty()

    @Test
    fun liveScreenShowsBrandRealCountsAndOpensCategoryDetail() {
        launch(screen = "live")
        waitForText("Live Channels")
        assertThat(textExists("CLOUDTV")).isTrue()
        assertThat(textExists("6 Channels")).isTrue()
        assertThat(textExists("Sports")).isTrue()
        assertThat(textExists("News")).isTrue()
        assertThat(textExists("General")).isTrue()
        assertThat(textExists("3 Channels")).isTrue()
        assertThat(textExists("2 Channels")).isTrue()
        assertThat(textExists("1 Channel")).isTrue()

        composeRule.onNodeWithText("Sports").performClick()
        waitForText("SELECTED CHANNEL")
        assertThat(textExists("Search in Sports")).isTrue()
    }

    @Test
    fun categoryDetailShowsPreviewGridSearchFallbackAndSelection() {
        launch(screen = "category")
        waitForText("SELECTED CHANNEL")
        composeRule.onAllNodesWithText("Sports One HD").onFirst().assertIsDisplayed()
        composeRule.onAllNodesWithText("SO").fetchSemanticsNodes().isNotEmpty()
        assertThat(textExists("Watch Live")).isTrue()
        assertThat(textExists("Arena Sports 4K")).isTrue()
        assertThat(textExists("FHD")).isTrue()
        assertThat(textExists("Unavailable")).isTrue()
        composeRule.onNodeWithText("Search in Sports").assertExists()

        composeRule.onNode(hasSetTextAction()).performTextInput("Two")
        waitForText("Sports Two FHD")
        assertThat(textExists("Arena Sports 4K")).isFalse()

        composeRule.onNodeWithContentDescription("Clear search").performClick()
        waitForText("Arena Sports 4K")
        composeRule.onNodeWithText("Arena Sports 4K").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Watch Live").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onAllNodesWithText("Unavailable").onFirst().assertIsDisplayed()

        composeRule.onAllNodesWithContentDescription("Add Arena Sports 4K to favorites")
            .onFirst().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithContentDescription("Remove Arena Sports 4K from favorites")
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun searchFindsChannelsAndFavoritesUpdateFromSearchAndFavoritesTabs() {
        launch(screen = "search")
        waitForText("Search channels or categories")
        composeRule.onNode(hasSetTextAction()).performTextInput("Jazeera")
        waitForText("Al Jazeera HD")
        assertThat(textExists("1 result")).isTrue()

        composeRule.onNodeWithContentDescription("Remove Al Jazeera HD from favorites").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithContentDescription("Add Al Jazeera HD to favorites")
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("Favorites").performClick()
        waitForText("1 saved channel")
        assertThat(textExists("Sports One HD")).isTrue()
        assertThat(textExists("Al Jazeera HD")).isFalse()

        composeRule.onNodeWithContentDescription("Remove Sports One HD from favorites").performClick()
        waitForText("No favorites yet")
    }

    @Test
    fun settingsSectionsRenderAndLanguageSwitchesToArabicRtl() {
        val app = ApplicationProvider.getApplicationContext<CloudTvApp>()
        app.container.localStore.setLanguage("en")
        val scenario = launch(screen = "settings", locale = null)
        waitForText("Refresh catalog")
        assertThat(textExists("Show quality badges")).isTrue()
        assertThat(textExists("Dark")).isTrue()
        assertThat(textExists("Notifications")).isTrue()
        assertThat(textExists("cloudtv.co")).isTrue()

        composeRule.onNodeWithText("العربية").performClick()
        waitForText("تحديث الكتالوج", timeoutMillis = 25_000)
        assertThat(textExists("الإعدادات")).isTrue()
        scenario.onActivity { activity ->
            assertThat(activity.resources.configuration.layoutDirection)
                .isEqualTo(View.LAYOUT_DIRECTION_RTL)
        }
    }

    @Test
    fun arabicLocaleRendersLocalizedLiveScreenRtl() {
        val scenario = launch(screen = "live", locale = "ar")
        waitForText("القنوات المباشرة", timeoutMillis = 25_000)
        assertThat(textExists("قناة", substring = true)).isTrue()
        assertThat(textExists("المفضلة")).isTrue()
        scenario.onActivity { activity ->
            assertThat(activity.resources.configuration.layoutDirection)
                .isEqualTo(View.LAYOUT_DIRECTION_RTL)
        }
    }

    @Test
    fun tvModeRequestsLandscapeAndFocusesFirstCategory() {
        val scenario = launch(screen = "live", forceTv = true)
        waitForText("Live Channels")
        scenario.onActivity { activity ->
            assertThat(activity.requestedOrientation)
                .isEqualTo(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
        }
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Sports").fetchSemanticsNodes().any { node ->
                node.config.getOrNull(SemanticsProperties.Focused) == true
            }
        }
    }

    @Test
    fun settingsRefreshCatalogRunsAndKeepsScreenUsable() {
        launch(screen = "settings")
        waitForText("Refresh catalog")
        composeRule.onNodeWithText("Refresh catalog").performClick()
        composeRule.waitUntil(25_000) {
            textExists("Catalog updated.") || textExists("Could not refresh. Check your connection and try again.")
        }
        assertThat(textExists("Refresh catalog")).isTrue()
    }
}
