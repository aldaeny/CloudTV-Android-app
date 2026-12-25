package co.cloudtv.app.data

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CatalogPolicyTest {

    private fun category(id: String, name: String) = Category(id, name)

    private fun channel(id: String, name: String, categoryId: String = "c1", number: Int = 0) =
        LiveChannel(id = id, name = name, categoryId = categoryId, number = number)

    private fun library(): LibraryCache {
        val channels = listOf(
            channel("1", "Zeta News", "news", number = 1),
            channel("2", "Alpha Sports", "sports", number = 2),
            channel("3", "Mid News", "news", number = 3),
            channel("4", "Beta Sports", "sports", number = 4),
        )
        val categories = listOf(
            category("news", "News"),
            category("sports", "Sports"),
            category("kids", "Kids"),
        )
        return LibraryCache(categories = categories, channels = channels)
    }

    @Test
    fun visibleCategories_keepsProviderOrderAndHidesSelected() {
        val categories = listOf(category("a", "A"), category("b", "B"), category("c", "C"))
        val prefs = UserPrefs(hiddenCategories = listOf("b"))
        assertThat(CatalogPolicy.visibleCategories(categories, prefs).map { it.id }).containsExactly("a", "c").inOrder()
        assertThat(CatalogPolicy.isCategoryHidden(prefs, "b")).isTrue()
        assertThat(CatalogPolicy.isCategoryHidden(prefs, "a")).isFalse()
    }

    @Test
    fun manualOrder_isAppliedAboveProviderOrder() {
        val categories = listOf(category("a", "A"), category("b", "B"), category("c", "C"))
        val prefs = CatalogPolicy.setCategoryOrder(UserPrefs(), listOf("c", "a", "b"))
        assertThat(CatalogPolicy.visibleCategories(categories, prefs).map { it.id }).containsExactly("c", "a", "b").inOrder()
        assertThat(CatalogPolicy.allCategoriesOrdered(categories, prefs).map { it.id }).containsExactly("c", "a", "b").inOrder()
    }

    @Test
    fun moveCategory_reordersAndNoOpsAtEdges() {
        val categories = listOf(category("a", "A"), category("b", "B"), category("c", "C"))
        val movedUp = CatalogPolicy.moveCategory(UserPrefs(), categories, "c", -1)
        assertThat(CatalogPolicy.visibleCategories(categories, movedUp).map { it.id }).containsExactly("a", "c", "b").inOrder()
        val movedDown = CatalogPolicy.moveCategory(movedUp, categories, "a", 1)
        assertThat(CatalogPolicy.visibleCategories(categories, movedDown).map { it.id }).containsExactly("c", "a", "b").inOrder()
        assertThat(CatalogPolicy.moveCategory(movedDown, categories, "c", -1)).isSameInstanceAs(movedDown)
    }

    @Test
    fun hiddenToggle_isReversibleAndScopedToAccountPrefs() {
        val hidden = CatalogPolicy.setCategoryHidden(UserPrefs(), "news", true)
        assertThat(hidden.hiddenCategories).containsExactly("news")
        val shown = CatalogPolicy.setCategoryHidden(hidden, "news", false)
        assertThat(shown.hiddenCategories).isEmpty()
    }

    @Test
    fun sortChannels_defaultPreservesProviderOrderAndNameSortsAlphabetically() {
        val lib = library()
        val prefs = UserPrefs()
        assertThat(CatalogPolicy.sortChannels(lib.channels, ChannelSort.DEFAULT, prefs).map { it.id })
            .containsExactly("1", "2", "3", "4").inOrder()
        assertThat(CatalogPolicy.sortChannels(lib.channels, ChannelSort.NAME_AZ, prefs).map { it.name })
            .containsExactly("Alpha Sports", "Beta Sports", "Mid News", "Zeta News").inOrder()
        // Numbers are never reassigned by sorting.
        assertThat(CatalogPolicy.sortChannels(lib.channels, ChannelSort.NAME_AZ, prefs).first { it.id == "1" }.number)
            .isEqualTo(1)
    }

    @Test
    fun sortChannels_favouritesAndRecentFirstPutChosenChannelsAhead() {
        val lib = library()
        var prefs = UserPrefs()
        prefs = CatalogPolicy.addFavorite(prefs, lib.channels[2], now = 1000)
        prefs = CatalogPolicy.addFavorite(prefs, lib.channels[3], now = 2000)
        // Favourites first: newest favourite first, then the rest in provider order.
        assertThat(CatalogPolicy.sortChannels(lib.channels, ChannelSort.FAVOURITES_FIRST, prefs).map { it.id })
            .containsExactly("4", "3", "1", "2").inOrder()

        prefs = CatalogPolicy.addRecent(prefs, lib.channels[1], now = 1000)
        prefs = CatalogPolicy.addRecent(prefs, lib.channels[3], now = 3000)
        assertThat(CatalogPolicy.sortChannels(lib.channels, ChannelSort.RECENT_FIRST, prefs).map { it.id })
            .containsExactly("4", "2", "1", "3").inOrder()
    }

    @Test
    fun favoritesAndRecent_areDeduplicatedAndRecentIsCappedAt100() {
        val lib = library()
        var prefs = UserPrefs()
        prefs = CatalogPolicy.addFavorite(prefs, lib.channels[0], now = 1)
        prefs = CatalogPolicy.addFavorite(prefs, lib.channels[0], now = 5)
        assertThat(prefs.favorites).hasSize(1)
        assertThat(prefs.favorites.first().addedAt).isEqualTo(5)

        prefs = CatalogPolicy.addRecent(prefs, lib.channels[1], now = 10)
        prefs = CatalogPolicy.addRecent(prefs, lib.channels[1], now = 20)
        assertThat(prefs.history).hasSize(1)
        assertThat(prefs.history.first().watchedAt).isEqualTo(20)

        var many = UserPrefs()
        for (i in 0 until 130) {
            many = CatalogPolicy.addRecent(many, channel("ch-$i", "Channel $i"), now = i.toLong())
        }
        assertThat(many.history).hasSize(CatalogPolicy.MAX_HISTORY)
        assertThat(many.history.first().id).isEqualTo("ch-129")
        assertThat(many.history.map { it.id }).doesNotContain("ch-0")

        assertThat(CatalogPolicy.removeRecent(many, "ch-129").history.map { it.id }).doesNotContain("ch-129")
        assertThat(CatalogPolicy.clearHistory(many).history).isEmpty()
        assertThat(CatalogPolicy.removeFavorite(prefs, "1").favorites).isEmpty()
    }

    @Test
    fun search_filtersChannelsAndCategoriesAndCapsResults() {
        val lib = library()
        val prefs = UserPrefs(hiddenCategories = listOf("kids"))
        val all = CatalogPolicy.searchWithPrefs(lib, "news", SearchFilter.ALL, prefs)
        assertThat(all.channels.map { it.id }).containsExactly("1", "3").inOrder()
        assertThat(all.categories.map { it.id }).containsExactly("news")

        val categoriesOnly = CatalogPolicy.searchWithPrefs(lib, "spo", SearchFilter.CATEGORIES, prefs)
        assertThat(categoriesOnly.channels).isEmpty()
        assertThat(categoriesOnly.categories.map { it.id }).containsExactly("sports")

        val liveOnly = CatalogPolicy.searchWithPrefs(lib, "news", SearchFilter.LIVE, prefs)
        assertThat(liveOnly.channels).hasSize(2)
        assertThat(liveOnly.categories).isEmpty()

        // Hidden categories are excluded from search results.
        assertThat(CatalogPolicy.searchWithPrefs(lib, "kids", SearchFilter.ALL, prefs).categories).isEmpty()
        assertThat(CatalogPolicy.searchWithPrefs(lib, "   ", SearchFilter.ALL, prefs)).isEqualTo(SearchResults.EMPTY)

        var big = LibraryCache(channels = (0 until 60).map { channel("c$it", "News $it") })
        assertThat(CatalogPolicy.search(big, "news", SearchFilter.LIVE).channels).hasSize(CatalogPolicy.MAX_SEARCH_CHANNELS)
    }

    @Test
    fun channelInitials_useFirstTwoWordsOrFirstTwoLetters() {
        assertThat(channel("1", "News 24 HD").initials).isEqualTo("N2")
        assertThat(channel("1", "CNN").initials).isEqualTo("CN")
        assertThat(channel("1", "  ").initials).isEqualTo("")
    }
}
