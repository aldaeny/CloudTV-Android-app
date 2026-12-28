package co.cloudtv.app

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import co.cloudtv.app.data.source.ChannelsCatalog
import co.cloudtv.app.ui.categories.CategoryScreen
import co.cloudtv.app.ui.channels.LiveScreen
import co.cloudtv.app.ui.intro.CloudIntroScreen
import co.cloudtv.app.ui.search.SearchScreen
import co.cloudtv.app.ui.settings.SettingsScreen
import co.cloudtv.app.ui.theme.CloudTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Compose UI tests (instrumented): categories, inline search and the global search
 * screen. Player behaviour is covered by unit tests and the emulator QA screenshots.
 */
@RunWith(AndroidJUnit4::class)
class CloudUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val container: AppContainer by lazy {
        (ApplicationProvider.getApplicationContext<CloudtvApplication>()).container
    }

    @Test
    fun categoryScreenShowsRealTitleCountAndSections() {
        composeRule.setContent {
            CloudTheme {
                CategoryScreen(
                    container = container,
                    onOpenCategory = {},
                    onOpenChannel = {},
                    onOpenSettings = {},
                    onOpenSearch = {},
                )
            }
        }
        composeRule.onNodeWithTag("home_list").assertExists()
        // The grid renders whatever catalog is current (seed or the live CMS catalog,
        // which may land asynchronously): the first CMS/seed category must be on screen.
        // The full-screen hero fills the first viewport, so scroll to the sections.
        assertThat(ChannelsCatalog.channels).isNotEmpty()
        val firstCategory = ChannelsCatalog.categories.first().title
        composeRule.onNodeWithTag("home_list").performScrollToNode(hasText(firstCategory))
        composeRule.onNodeWithText(firstCategory).assertExists()
    }

    @Test
    fun categoryScreenShowsTodHeaderWithBrandMenuAndSearch() {
        composeRule.setContent {
            CloudTheme {
                CategoryScreen(
                    container = container,
                    onOpenCategory = {},
                    onOpenChannel = {},
                    onOpenSettings = {},
                    onOpenSearch = {},
                )
            }
        }
        composeRule.onNodeWithTag("brand_header").assertExists()
        composeRule.onNodeWithTag("header_menu").assertExists()
        composeRule.onNodeWithTag("header_search").assertExists()
        composeRule.onNodeWithTag("home_list").assertExists()
        // The brand wordmark starts collapsed and animates out to the right of the logo
        // when the logo is tapped.
        composeRule.onNodeWithTag("brand_logo").assertExists()
        composeRule.onNodeWithText("CLOUDTV").assertDoesNotExist()
        composeRule.onNodeWithTag("brand_logo").performClick()
        composeRule.onNodeWithTag("brand_word").assertExists()
        composeRule.onNodeWithText("CLOUDTV").assertExists()
    }

    @Test
    fun liveScreenChannelSearchFiltersGrid() {
        composeRule.setContent {
            CloudTheme {
                LiveScreen(
                    container = container,
                    initialCategoryId = null,
                    initialChannelId = null,
                    seed = 0,
                )
            }
        }
        composeRule.onNodeWithTag("channel_grid").assertExists()
        composeRule.onNodeWithTag("channel_search").performTextInput("Al Jazeera")
        // Assert on the card itself; the typed text also matches the search field.
        composeRule.onNodeWithTag("channel_ch17").assertExists()
        composeRule.onNodeWithText("beIN SPORTS 8").assertDoesNotExist()
    }

    @Test
    fun introScreenPlaysForItsTimelineThenFinishes() {
        composeRule.mainClock.autoAdvance = false
        val finished = java.util.concurrent.atomic.AtomicBoolean(false)
        composeRule.setContent {
            CloudTheme {
                CloudIntroScreen(onFinished = { finished.set(true) })
            }
        }
        composeRule.onNodeWithTag("intro_screen").assertExists()
        composeRule.mainClock.advanceTimeBy(1_000)
        assertThat(finished.get()).isFalse()
        composeRule.mainClock.advanceTimeBy(4_500)
        assertThat(finished.get()).isTrue()
    }

    @Test
    fun defaultThemeIsEnglish() {
        // English is the app's default language (LTR); Arabic stays selectable in Settings.
        composeRule.setContent {
            CloudTheme {
                SettingsScreen(container = container)
            }
        }
        composeRule.onNodeWithText("Settings").assertExists()
        composeRule.onNodeWithText("More options").assertExists()
    }

    @Test
    fun globalSearchFiltersChannels() {
        composeRule.setContent {
            CloudTheme {
                SearchScreen(container = container, onOpenChannel = {})
            }
        }
        composeRule.onNodeWithTag("global_search").performTextInput("starz")
        composeRule.onNodeWithText("Starzplay Sports 1").assertExists()
        composeRule.onNodeWithText("beIN SPORTS 1").assertDoesNotExist()
    }
}
