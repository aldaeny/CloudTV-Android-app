package co.cloudtv.app.data

/** Pure catalog helpers (resume/watched rules, ordering, hiding, search) covered by unit tests. */
object CatalogPolicy {

    const val CATEGORY_LIVE = "live"
    const val CATEGORY_MOVIES = "movies"
    const val CATEGORY_SERIES = "series"

    const val MIN_RESUME_MS = 10_000L
    const val END_GUARD_MS = 20_000L
    const val WATCHED_FRACTION = 0.9

    /** Resume only when the saved position is after 10s and before duration - 20s. */
    fun resumePositionMs(positionMs: Long, durationMs: Long): Long? {
        if (durationMs <= 0L) return null
        if (positionMs <= MIN_RESUME_MS) return null
        if (positionMs >= durationMs - END_GUARD_MS) return null
        return positionMs
    }

    fun shouldMarkWatched(positionMs: Long, durationMs: Long): Boolean {
        if (durationMs <= 0L) return false
        return positionMs >= (durationMs * WATCHED_FRACTION).toLong()
    }

    fun nextEpisode(detail: SeriesDetail, currentEpisodeId: String): Episode? {
        val all = detail.allEpisodes
        val index = all.indexOfFirst { it.id == currentEpisodeId }
        if (index < 0 || index + 1 >= all.size) return null
        return all[index + 1]
    }

    fun orderedCategories(
        categories: List<Category>,
        type: String,
        prefs: UserPrefs,
        allowReorder: Boolean,
    ): List<Category> {
        val hiddenPrefix = "$type:"
        val hidden = prefs.hiddenCategories.filter { it.startsWith(hiddenPrefix) }.map { it.removePrefix(hiddenPrefix) }.toSet()
        val visible = categories.filterNot { it.id in hidden }
        if (!allowReorder) return visible
        val order = prefs.categoryOrder[type].orEmpty()
        if (order.isEmpty()) return visible
        val orderIndex = order.withIndex().associate { it.value to it.index }
        return visible.sortedWith(compareBy({ orderIndex[it.id] ?: Int.MAX_VALUE }, { categories.indexOf(it) }))
    }

    fun allCategoriesOrdered(
        categories: List<Category>,
        type: String,
        prefs: UserPrefs,
    ): List<Category> {
        val order = prefs.categoryOrder[type].orEmpty()
        if (order.isEmpty()) return categories
        val orderIndex = order.withIndex().associate { it.value to it.index }
        return categories.sortedWith(compareBy({ orderIndex[it.id] ?: Int.MAX_VALUE }, { categories.indexOf(it) }))
    }

    fun isCategoryHidden(prefs: UserPrefs, type: String, categoryId: String): Boolean =
        prefs.hiddenCategories.contains("$type:$categoryId")

    fun setCategoryHidden(prefs: UserPrefs, type: String, categoryId: String, hidden: Boolean): UserPrefs {
        val key = "$type:$categoryId"
        val updated = if (hidden) (prefs.hiddenCategories + key).distinct() else prefs.hiddenCategories.filterNot { it == key }
        return prefs.copy(hiddenCategories = updated)
    }

    fun moveCategory(prefs: UserPrefs, type: String, categories: List<Category>, categoryId: String, direction: Int): UserPrefs {
        val current = allCategoriesOrdered(categories, type, prefs).map { it.id }.toMutableList()
        val index = current.indexOf(categoryId)
        if (index < 0) return prefs
        val target = index + direction
        if (target < 0 || target >= current.size) return prefs
        val moved = current.removeAt(index)
        current.add(target, moved)
        val sourceOrder = prefs.categoryOrder[type].orEmpty()
        val remaining = sourceOrder.filter { it !in current } + categories.map { it.id }.filter { it !in current && it !in sourceOrder }
        val merged = (current + remaining).distinct()
        return prefs.copy(categoryOrder = prefs.categoryOrder + (type to merged))
    }

    fun search(library: LibraryCache, query: String, filter: SearchFilter): SearchResults {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return SearchResults.EMPTY
        val channels = if (filter == SearchFilter.ALL || filter == SearchFilter.LIVE) {
            library.liveChannels.filter { it.name.lowercase().contains(q) }
        } else emptyList()
        val movies = if (filter == SearchFilter.ALL || filter == SearchFilter.MOVIES) {
            library.movies.filter { it.name.lowercase().contains(q) || it.genre.lowercase().contains(q) }
        } else emptyList()
        val series = if (filter == SearchFilter.ALL || filter == SearchFilter.SERIES) {
            library.series.filter { it.name.lowercase().contains(q) || it.genre.lowercase().contains(q) }
        } else emptyList()
        val categories = ArrayList<CategoryHit>()
        if (filter == SearchFilter.ALL || filter == SearchFilter.LIVE) {
            library.liveCategories.filter { it.name.lowercase().contains(q) }.forEach {
                categories.add(CategoryHit(CATEGORY_LIVE, it))
            }
        }
        if (filter == SearchFilter.ALL || filter == SearchFilter.MOVIES) {
            library.vodCategories.filter { it.name.lowercase().contains(q) }.forEach {
                categories.add(CategoryHit(CATEGORY_MOVIES, it))
            }
        }
        if (filter == SearchFilter.ALL || filter == SearchFilter.SERIES) {
            library.seriesCategories.filter { it.name.lowercase().contains(q) }.forEach {
                categories.add(CategoryHit(CATEGORY_SERIES, it))
            }
        }
        return SearchResults(channels, movies, series, categories)
    }
}

enum class SearchFilter { ALL, LIVE, MOVIES, SERIES }

data class CategoryHit(val type: String, val category: Category)

data class SearchResults(
    val channels: List<LiveChannel>,
    val movies: List<Movie>,
    val series: List<Series>,
    val categories: List<CategoryHit>,
) {
    val totalCount: Int get() = channels.size + movies.size + series.size

    companion object {
        val EMPTY = SearchResults(emptyList(), emptyList(), emptyList(), emptyList())
    }
}
