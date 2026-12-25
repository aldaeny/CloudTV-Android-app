package co.cloudtv.app.data

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CatalogPolicyTest {

    private fun category(id: String, name: String) = Category(id, name)

    private fun cache(): LibraryCache {
        val channel = LiveChannel(id = "1", name = "News One", categoryId = "live-news")
        val channel2 = LiveChannel(id = "2", name = "Sports One", categoryId = "live-sport")
        val movie = Movie(id = "10", name = "Desert Run", categoryId = "vod-action", genre = "Action")
        val movie2 = Movie(id = "11", name = "Quiet Drama", categoryId = "vod-drama", genre = "Drama")
        val series = Series(id = "20", name = "Newsroom Nights", categoryId = "series-drama", genre = "Drama")
        return LibraryCache(
            liveCategories = listOf(category("live-news", "News"), category("live-sport", "Sports")),
            liveChannels = listOf(channel, channel2),
            vodCategories = listOf(category("vod-action", "Action"), category("vod-drama", "Drama")),
            movies = listOf(movie, movie2),
            seriesCategories = listOf(category("series-drama", "Drama")),
            series = listOf(series),
        )
    }

    @Test
    fun resumePosition_appliesTenSecondAndEndGuardRules() {
        assertThat(CatalogPolicy.resumePositionMs(0, 100_000)).isNull()
        assertThat(CatalogPolicy.resumePositionMs(10_000, 100_000)).isNull()
        assertThat(CatalogPolicy.resumePositionMs(10_001, 100_000)).isEqualTo(10_001)
        assertThat(CatalogPolicy.resumePositionMs(79_999, 100_000)).isEqualTo(79_999)
        assertThat(CatalogPolicy.resumePositionMs(80_000, 100_000)).isNull()
        assertThat(CatalogPolicy.resumePositionMs(50_000, 0)).isNull()
    }

    @Test
    fun watched_marksAtNinetyPercent() {
        assertThat(CatalogPolicy.shouldMarkWatched(90_000, 100_000)).isTrue()
        assertThat(CatalogPolicy.shouldMarkWatched(89_999, 100_000)).isFalse()
        assertThat(CatalogPolicy.shouldMarkWatched(0, 0)).isFalse()
    }

    @Test
    fun nextEpisode_followsSeasonAndEpisodeOrder() {
        val series = Series(id = "s1", name = "Show")
        val e1 = Episode(id = "e1", title = "One", season = 1, episodeNum = 1)
        val e2 = Episode(id = "e2", title = "Two", season = 1, episodeNum = 2)
        val e3 = Episode(id = "e3", title = "Three", season = 2, episodeNum = 1)
        val detail = SeriesDetail(
            series = series,
            seasons = listOf(
                SeasonEpisodes(season = 2, episodes = listOf(e3)),
                SeasonEpisodes(season = 1, episodes = listOf(e2, e1)),
            ),
        )
        assertThat(detail.allEpisodes.map { it.id }).containsExactly("e1", "e2", "e3").inOrder()
        assertThat(CatalogPolicy.nextEpisode(detail, "e1")?.id).isEqualTo("e2")
        assertThat(CatalogPolicy.nextEpisode(detail, "e2")?.id).isEqualTo("e3")
        assertThat(CatalogPolicy.nextEpisode(detail, "e3")).isNull()
        assertThat(CatalogPolicy.nextEpisode(detail, "missing")).isNull()
    }

    @Test
    fun orderedCategories_hidesAndOnlyReordersWithPlus() {
        val categories = listOf(category("a", "A"), category("b", "B"), category("c", "C"))
        val prefs = UserPrefs(hiddenCategories = listOf("live:b"), categoryOrder = mapOf("live" to listOf("c", "a", "b")))
        assertThat(CatalogPolicy.orderedCategories(categories, "live", prefs, allowReorder = false).map { it.id })
            .containsExactly("a", "c").inOrder()
        assertThat(CatalogPolicy.orderedCategories(categories, "live", prefs, allowReorder = true).map { it.id })
            .containsExactly("c", "a").inOrder()
        // Hidden state for a different type is independent.
        assertThat(CatalogPolicy.isCategoryHidden(prefs, "movies", "b")).isFalse()
    }

    @Test
    fun moveCategory_reordersAndPersistsOnlyThatType() {
        val categories = listOf(category("a", "A"), category("b", "B"), category("c", "C"))
        val movedUp = CatalogPolicy.moveCategory(UserPrefs(), "live", categories, "c", -1)
        assertThat(CatalogPolicy.orderedCategories(categories, "live", movedUp, true).map { it.id })
            .containsExactly("a", "c", "b").inOrder()
        val movedDown = CatalogPolicy.moveCategory(movedUp, "live", categories, "a", 1)
        assertThat(CatalogPolicy.orderedCategories(categories, "live", movedDown, true).map { it.id })
            .containsExactly("c", "a", "b").inOrder()
        // No-op at the edges.
        val noChange = CatalogPolicy.moveCategory(movedDown, "live", categories, "c", -1)
        assertThat(noChange).isSameInstanceAs(movedDown)
    }

    @Test
    fun search_matchesChannelsMoviesSeriesAndCategories() {
        val library = cache()
        val all = CatalogPolicy.search(library, "news", SearchFilter.ALL)
        assertThat(all.channels.map { it.id }).containsExactly("1")
        assertThat(all.categories.map { it.category.id }).containsExactly("live-news")
        assertThat(all.totalCount).isEqualTo(2)

        val moviesOnly = CatalogPolicy.search(library, "news", SearchFilter.MOVIES)
        assertThat(moviesOnly.channels).isEmpty()
        assertThat(moviesOnly.categories).isEmpty()

        val drama = CatalogPolicy.search(library, "drama", SearchFilter.ALL)
        assertThat(drama.movies.map { it.id }).containsExactly("11")
        assertThat(drama.series.map { it.id }).containsExactly("20")
        assertThat(drama.categories.map { it.category.id }).containsExactly("vod-drama", "series-drama")

        assertThat(CatalogPolicy.search(library, "   ", SearchFilter.ALL)).isEqualTo(SearchResults.EMPTY)
        val none = CatalogPolicy.search(library, "zzz", SearchFilter.ALL)
        assertThat(none.totalCount).isEqualTo(0)
        assertThat(none.categories).isEmpty()
    }

    @Test
    fun hiddenCategoryKeys_useTypePrefix() {
        val updated = CatalogPolicy.setCategoryHidden(UserPrefs(), "movies", "5", true)
        assertThat(updated.hiddenCategories).containsExactly("movies:5")
        val shown = CatalogPolicy.setCategoryHidden(updated, "movies", "5", false)
        assertThat(shown.hiddenCategories).isEmpty()
    }
}
