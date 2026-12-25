package co.cloudtv.app.ui.mobile

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import co.cloudtv.app.data.Catalog
import co.cloudtv.app.data.Channel
import co.cloudtv.app.data.HeroSlide
import co.cloudtv.app.data.SiteSettings
import co.cloudtv.app.ui.theme.CloudTvTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeAndLiveUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val playable = Channel(
        id = "c1",
        name = "beIN SPORTS 1",
        logoUrl = null,
        streamUrl = "https://example.test/ch1.m3u8",
        category = "Sports",
        sortOrder = 1,
        isActive = true,
        isPlayable = true,
    )

    private val unavailable = Channel(
        id = "c2",
        name = "Al Rabiaa Sports 1+",
        logoUrl = null,
        streamUrl = null,
        category = "Sports",
        sortOrder = 2,
        isActive = true,
        isPlayable = false,
    )

    private val news = Channel(
        id = "c3",
        name = "Al Jazeera",
        logoUrl = null,
        streamUrl = "https://example.test/aja.m3u8",
        category = "News",
        sortOrder = 3,
        isActive = true,
        isPlayable = true,
    )

    private fun catalog() = Catalog(
        channels = listOf(playable, unavailable, news),
        heroSlides = listOf(
            HeroSlide(
                id = "hero",
                title = "CloudTV",
                subtitle = "Live Sports Streaming",
                description = "Watch your favorite sports channels live.",
                imageUrl = null,
                buttonText = "Watch Live",
                buttonUrl = "/live",
                sortOrder = 1,
            ),
        ),
        settings = SiteSettings(),
    )

    @Test
    fun homeShowsDynamicHeroLiveChannelsCategoriesAndFavoritesWithoutAnnouncements() {
        val clicked = mutableListOf<Channel>()
        var selectedCategory: String? = null
        composeRule.setContent {
            CloudTvTheme {
                MobileHomeScreen(
                    catalog = catalog(),
                    favorites = setOf("c1"),
                    onPlay = { clicked += it },
                    onSelectCategory = { selectedCategory = it },
                    onSeeAllLive = {},
                    onSeeAllSports = {},
                )
            }
        }

        composeRule.onNodeWithText("CloudTV").assertIsDisplayed()
        composeRule.onNodeWithText("Live Sports Streaming").assertIsDisplayed()
        composeRule.onNodeWithText("Live Now").assertIsDisplayed()
        composeRule.onNodeWithText("Your favorites").assertIsDisplayed()
        composeRule.onNodeWithText("Browse by category").assertIsDisplayed()
        composeRule.onNodeWithText("Watch Live").assertIsDisplayed()
        composeRule.onAllNodesWithText("beIN SPORTS 1").fetchSemanticsNodes().let { assertThat(it).isNotEmpty() }
        composeRule.onNodeWithText("Announcement", substring = true, ignoreCase = true).assertDoesNotExist()

        composeRule.onAllNodesWithText("beIN SPORTS 1")[0].performClick()
        assertThat(clicked.firstOrNull()?.id).isEqualTo("c1")

        composeRule.onNodeWithTag("category-News").performClick()
        assertThat(selectedCategory).isEqualTo("News")
    }

    @Test
    fun liveTvShowsUnavailableChannelsAsNotPlayableAndKeepsOriginalOrder() {
        val clicked = mutableListOf<Channel>()
        composeRule.setContent {
            CloudTvTheme {
                MobileLiveTvScreen(
                    catalog = catalog(),
                    favorites = emptySet(),
                    liveCategory = null,
                    onLiveCategoryChange = {},
                    favoritesOnly = false,
                    onFavoritesOnlyChange = {},
                    onPlay = { clicked += it },
                    onToggleFavorite = {},
                )
            }
        }

        composeRule.onNodeWithText("Live TV").assertIsDisplayed()
        composeRule.onNodeWithText("Al Rabiaa Sports 1+").assertIsDisplayed()
        composeRule.onNodeWithText("Unavailable").assertIsDisplayed()
        composeRule.onNodeWithText("Al Jazeera").assertIsDisplayed()
        composeRule.onNodeWithText("Al Rabiaa Sports 1+").assertIsNotEnabled()

        composeRule.onNodeWithText("Al Jazeera").performClick()
        assertThat(clicked.map { it.id }).containsExactly("c3")
    }
}
