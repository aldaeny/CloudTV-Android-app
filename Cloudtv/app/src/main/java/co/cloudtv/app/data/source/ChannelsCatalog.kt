package co.cloudtv.app.data.source

import co.cloudtv.app.data.model.Category
import co.cloudtv.app.data.model.Channel

/**
 * The single source of Live TV channels. Every URL below comes from the user-supplied list,
 * used verbatim. Sections are derived from these channels only, so the counts shown in the
 * UI are always the real counts.
 */
object ChannelsCatalog {

    private val all: List<Channel> = listOf(
        Channel("ch1", "beIN SPORTS 1", "beIN SPORTS", "https://stream.cloudtv.co/hls/ch1/index.m3u8"),
        Channel("ch2", "beIN SPORTS 2", "beIN SPORTS", "https://stream.cloudtv.co/hls/ch2/index.m3u8"),
        Channel("ch3", "beIN SPORTS 3", "beIN SPORTS", "https://stream.cloudtv.co/hls/ch3/index.m3u8"),
        Channel("ch4", "beIN SPORTS 4", "beIN SPORTS", "https://stream.cloudtv.co/hls/ch4/index.m3u8"),
        Channel("ch5", "beIN SPORTS 5", "beIN SPORTS", "https://stream.cloudtv.co/hls/ch5/index.m3u8"),
        Channel("ch6", "beIN SPORTS 6", "beIN SPORTS", "https://stream.cloudtv.co/hls/ch6/index.m3u8"),
        Channel("ch7", "beIN SPORTS 7", "beIN SPORTS", "https://stream.cloudtv.co/hls/ch7/index.m3u8"),
        Channel("ch8", "beIN SPORTS 8", "beIN SPORTS", "https://stream.cloudtv.co/hls/ch8/index.m3u8"),
        Channel("ch9", "LaLiga 1", "LaLiga", "https://stream.cloudtv.co/hls/ch9/index.m3u8"),
        Channel("ch10", "LaLiga 2", "LaLiga", "https://stream.cloudtv.co/hls/ch10/index.m3u8"),
        Channel("ch11", "Starzplay Sports 1", "Starzplay Sports", "https://stream.cloudtv.co/hls/ch11/index.m3u8"),
        Channel("ch12", "Starzplay Sports 2", "Starzplay Sports", "https://stream.cloudtv.co/hls/ch12/index.m3u8"),
        Channel("ch13", "Thamanyah 1", "Thamanyah", "https://stream.cloudtv.co/hls/ch13/index.m3u8"),
        Channel("ch14", "Thamanyah 2", "Thamanyah", "https://stream.cloudtv.co/hls/ch14/index.m3u8"),
        Channel("ch15", "Thamanyah 3", "Thamanyah", "https://stream.cloudtv.co/hls/ch15/index.m3u8"),
        Channel("ch16", "AD SPORT 1 HD", "AD SPORTS", "https://stream.cloudtv.co/hls/ch16/index.m3u8"),
        Channel("ch17", "Al Jazeera", "الأخبار", "https://live-hls-apps-aja-fa.getaj.net/AJA/index.m3u8"),
    )

    private val categoryOrder = listOf(
        "beIN SPORTS",
        "LaLiga",
        "Starzplay Sports",
        "Thamanyah",
        "AD SPORTS",
        "الأخبار",
    )

    private val categoryIdByTitle = mapOf(
        "beIN SPORTS" to "bein-sports",
        "LaLiga" to "laliga",
        "Starzplay Sports" to "starzplay-sports",
        "Thamanyah" to "thamanyah",
        "AD SPORTS" to "ad-sports",
        "الأخبار" to "news",
    )

    val channels: List<Channel> get() = all

    val categories: List<Category> =
        categoryOrder.map { title ->
            Category(
                id = requireNotNull(categoryIdByTitle[title]),
                title = title,
                channels = all.filter { it.category == title },
            )
        }

    fun categoryById(id: String): Category? = categories.firstOrNull { it.id == id }

    fun channelById(id: String): Channel? = all.firstOrNull { it.id == id }

    fun channelsOf(categoryId: String): List<Channel> =
        categories.firstOrNull { it.id == categoryId }?.channels ?: all

    /** Next channel in cyclic order over the full catalog. */
    fun nextChannel(currentId: String): Channel = step(currentId, 1)

    /** Previous channel in cyclic order over the full catalog. */
    fun previousChannel(currentId: String): Channel = step(currentId, -1)

    private fun step(currentId: String, delta: Int): Channel {
        val index = all.indexOfFirst { it.id == currentId }
        val safeIndex = if (index < 0) 0 else index
        val target = ((safeIndex + delta) % all.size + all.size) % all.size
        return all[target]
    }
}

/**
 * Case-insensitive search across channel names and section names, shared by the
 * global search screen and the inline filters.
 */
object SearchFilter {
    fun filter(channels: List<Channel>, query: String): List<Channel> {
        val q = query.trim()
        if (q.isEmpty()) return channels
        return channels.filter {
            it.name.contains(q, ignoreCase = true) || it.category.contains(q, ignoreCase = true)
        }
    }

    fun filterCategories(categories: List<Category>, query: String): List<Category> {
        val q = query.trim()
        if (q.isEmpty()) return categories
        return categories.filter { it.title.contains(q, ignoreCase = true) }
    }
}

/** Simple in-memory favorites model (persisted set is kept by PreferencesRepository). */
class FavoritesLogic(initial: Set<String> = emptySet()) {
    private val ids = LinkedHashSet(initial)

    /** @return true when the channel is a favorite after the toggle. */
    fun toggle(id: String): Boolean {
        if (!ids.remove(id)) {
            ids.add(id)
            return true
        }
        return false
    }

    fun isFavorite(id: String): Boolean = ids.contains(id)

    val all: Set<String> get() = LinkedHashSet(ids)

    fun replaceAll(newIds: Collection<String>) {
        ids.clear()
        ids.addAll(newIds)
    }
}
