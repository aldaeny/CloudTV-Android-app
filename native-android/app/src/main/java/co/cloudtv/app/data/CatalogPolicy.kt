package co.cloudtv.app.data

/** Pure live-TV catalog rules (channel ordering, categories, favourites, history, search). */
object CatalogPolicy {

    const val MAX_HISTORY = 100
    const val MAX_SEARCH_CHANNELS = 40

    fun allCategoriesOrdered(categories: List<Category>, prefs: UserPrefs): List<Category> {
        val order = prefs.categoryOrder
        if (order.isEmpty()) return categories
        val orderIndex = order.withIndex().associate { it.value to it.index }
        return categories.sortedWith(compareBy({ orderIndex[it.id] ?: Int.MAX_VALUE }, { categories.indexOf(it) }))
    }

    fun visibleCategories(categories: List<Category>, prefs: UserPrefs): List<Category> {
        val hidden = prefs.hiddenCategories.toSet()
        return allCategoriesOrdered(categories, prefs).filterNot { it.id in hidden }
    }

    fun isCategoryHidden(prefs: UserPrefs, categoryId: String): Boolean =
        prefs.hiddenCategories.contains(categoryId)

    fun setCategoryHidden(prefs: UserPrefs, categoryId: String, hidden: Boolean): UserPrefs {
        val updated = if (hidden) (prefs.hiddenCategories + categoryId).distinct()
        else prefs.hiddenCategories.filterNot { it == categoryId }
        return prefs.copy(hiddenCategories = updated)
    }

    fun setCategoryOrder(prefs: UserPrefs, orderedIds: List<String>): UserPrefs =
        prefs.copy(categoryOrder = orderedIds.distinct())

    fun moveCategory(prefs: UserPrefs, categories: List<Category>, categoryId: String, direction: Int): UserPrefs {
        val current = allCategoriesOrdered(categories, prefs).map { it.id }.toMutableList()
        val index = current.indexOf(categoryId)
        if (index < 0) return prefs
        val target = index + direction
        if (target < 0 || target >= current.size) return prefs
        val moved = current.removeAt(index)
        current.add(target, moved)
        val remaining = categories.map { it.id }.filterNot { it in current }
        return prefs.copy(categoryOrder = (current + remaining).distinct())
    }

    /** View-only channel sorting; the provider's original order is never modified. */
    fun sortChannels(channels: List<LiveChannel>, sort: ChannelSort, prefs: UserPrefs): List<LiveChannel> {
        return when (sort) {
            ChannelSort.DEFAULT -> channels
            ChannelSort.NAME_AZ -> channels.sortedBy { it.name.lowercase() }
            ChannelSort.FAVOURITES_FIRST -> {
                val favOrder = prefs.favorites.sortedByDescending { it.addedAt }.map { it.id }
                val favIndex = favOrder.withIndex().associate { it.value to it.index }
                val favSet = favIndex.keys
                val favourites = channels.filter { it.id in favSet }.sortedBy { favIndex[it.id] ?: Int.MAX_VALUE }
                val rest = channels.filterNot { it.id in favSet }
                favourites + rest
            }
            ChannelSort.RECENT_FIRST -> {
                val recentOrder = prefs.history.sortedByDescending { it.watchedAt }.map { it.id }
                val recentIndex = recentOrder.withIndex().associate { it.value to it.index }
                val recentSet = recentIndex.keys
                val recent = channels.filter { it.id in recentSet }.sortedBy { recentIndex[it.id] ?: Int.MAX_VALUE }
                val rest = channels.filterNot { it.id in recentSet }
                recent + rest
            }
        }
    }

    fun addFavorite(prefs: UserPrefs, channel: LiveChannel, now: Long): UserPrefs {
        val others = prefs.favorites.filterNot { it.id == channel.id }
        val item = FavoriteItem(id = channel.id, name = channel.name, image = channel.icon, addedAt = now)
        return prefs.copy(favorites = listOf(item) + others)
    }

    fun removeFavorite(prefs: UserPrefs, channelId: String): UserPrefs =
        prefs.copy(favorites = prefs.favorites.filterNot { it.id == channelId })

    fun addRecent(prefs: UserPrefs, channel: LiveChannel, now: Long): UserPrefs {
        val others = prefs.history.filterNot { it.id == channel.id }
        val entry = RecentChannel(id = channel.id, name = channel.name, image = channel.icon, watchedAt = now)
        return prefs.copy(history = (listOf(entry) + others).take(MAX_HISTORY))
    }

    fun removeRecent(prefs: UserPrefs, channelId: String): UserPrefs =
        prefs.copy(history = prefs.history.filterNot { it.id == channelId })

    fun clearHistory(prefs: UserPrefs): UserPrefs = prefs.copy(history = emptyList())

    fun search(library: LibraryCache, query: String, filter: SearchFilter): SearchResults {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return SearchResults.EMPTY
        val channels = if (filter == SearchFilter.ALL || filter == SearchFilter.LIVE) {
            library.channels.filter { it.name.lowercase().contains(q) }.take(MAX_SEARCH_CHANNELS)
        } else emptyList()
        val categories = if (filter == SearchFilter.ALL || filter == SearchFilter.CATEGORIES) {
            visibleCategories(library.categories, UserPrefs()).filter { it.name.lowercase().contains(q) }
        } else emptyList()
        return SearchResults(channels = channels, categories = categories)
    }

    fun searchWithPrefs(library: LibraryCache, query: String, filter: SearchFilter, prefs: UserPrefs): SearchResults {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return SearchResults.EMPTY
        val channels = if (filter == SearchFilter.ALL || filter == SearchFilter.LIVE) {
            library.channels.filter { it.name.lowercase().contains(q) }.take(MAX_SEARCH_CHANNELS)
        } else emptyList()
        val categories = if (filter == SearchFilter.ALL || filter == SearchFilter.CATEGORIES) {
            visibleCategories(library.categories, prefs).filter { it.name.lowercase().contains(q) }
        } else emptyList()
        return SearchResults(channels = channels, categories = categories)
    }
}

enum class SearchFilter { ALL, LIVE, CATEGORIES }

data class SearchResults(
    val channels: List<LiveChannel>,
    val categories: List<Category>,
) {
    val totalCount: Int get() = channels.size + categories.size

    companion object {
        val EMPTY = SearchResults(emptyList(), emptyList())
    }
}
