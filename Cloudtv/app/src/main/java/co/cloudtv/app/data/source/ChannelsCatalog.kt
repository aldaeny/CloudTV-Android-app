package co.cloudtv.app.data.source

import co.cloudtv.app.data.model.Category
import co.cloudtv.app.data.model.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The channel catalog. It starts from the verified user-supplied 17-channel seed so the
 * app is never empty, and is replaced at runtime by the CLOUDTV CMS catalog
 * (data/CatalogRepository): names, logos, categories, ordering and availability always
 * come from the CMS, so content updates appear without rebuilding the APK.
 *
 * Seed channel identities are preserved: a CMS channel whose (normalized) stream URL
 * matches a seed channel keeps the seed id (`ch1`…`ch17`), so persisted favorites,
 * push intents and QA hooks that use those ids keep working.
 */
object ChannelsCatalog {

    private val seed: List<Channel> = listOf(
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

    private val categoryIdByTitle = mapOf(
        "beIN SPORTS" to "bein-sports",
        "LaLiga" to "laliga",
        "Starzplay Sports" to "starzplay-sports",
        "Thamanyah" to "thamanyah",
        "AD SPORTS" to "ad-sports",
        "الأخبار" to "news",
    )

    private val _channels = MutableStateFlow(seed)

    /** Observable list, collected by the screens so CMS updates appear immediately. */
    val channelsState: StateFlow<List<Channel>> = _channels.asStateFlow()

    val channels: List<Channel> get() = _channels.value

    /** True once a CMS catalog has been applied in this session. */
    var isCmsDriven: Boolean = false
        private set

    val categories: List<Category> get() = buildCategories(_channels.value)

    /**
     * Applies a CMS-provided catalog: active channels in CMS order, categories rebuilt
     * from the CMS category names. An empty list is rejected so the catalog never goes
     * blank from a bad response.
     */
    fun replaceAll(replacement: List<Channel>) {
        if (replacement.isEmpty()) return
        val byNormalizedUrl = seed
            .filter { it.streamUrl.isNotBlank() }
            .associateBy { it.streamUrl.substringBefore('?') }
        val merged = replacement.map { channel ->
            val normalized = channel.streamUrl.substringBefore('?')
            val seedMatch = if (normalized.isEmpty()) null else byNormalizedUrl[normalized]
            if (seedMatch != null) channel.copy(id = seedMatch.id) else channel
        }
        _channels.value = applyDisplayOrder(merged)
        isCmsDriven = true
    }

    /**
     * Display order applied on top of the CMS data: channels stay grouped under their
     * CMS categories (first-appearance order), and inside each category they are
     * sorted naturally by name — numbers compare numerically and feed variants
     * (N/F/G …) group under the same channel — so line-ups read like the reference
     * app (beIN SPORTS 1 … 8) instead of the raw CMS row order (which can hold
     * provider-entry artefacts such as 8 before 7). Ties keep the CMS order.
     */
    private fun applyDisplayOrder(list: List<Channel>): List<Channel> {
        val categoryRank = LinkedHashMap<String, Int>()
        list.forEach { channel ->
            val category = channel.category.ifBlank { "General" }
            if (!categoryRank.containsKey(category)) categoryRank[category] = categoryRank.size
        }
        return list
            .mapIndexed { index, channel -> Triple(channel, categoryRank.getValue(channel.category.ifBlank { "General" }), index) }
            .sortedWith { x, y ->
                // beIN Sports channels lead the list; every other channel follows.
                val xBein = isBeinChannel(x.first.name)
                val yBein = isBeinChannel(y.first.name)
                if (xBein != yBein) return@sortedWith if (xBein) -1 else 1
                val byCategory = x.second.compareTo(y.second)
                if (byCategory != 0) return@sortedWith byCategory
                val byName = ChannelOrder.compareNatural(x.first.name, y.first.name)
                if (byName != 0) return@sortedWith byName
                x.third.compareTo(y.third)
            }
            .map { it.first }
    }

    /** True for the beIN Sports channels ("beIN SPORTS 1", "beIN SPORTS 8 HD", ...). */
    fun isBeinChannel(name: String): Boolean =
        name.trim().lowercase().startsWith("bein")

    /** Restores the seed catalog (unit tests and debug QA fixtures). */
    fun reset() {
        _channels.value = seed
        isCmsDriven = false
    }

    fun categoryById(id: String): Category? = categories.firstOrNull { it.id == id }

    fun channelById(id: String): Channel? = _channels.value.firstOrNull { it.id == id }

    fun channelsOf(categoryId: String): List<Channel> =
        categories.firstOrNull { it.id == categoryId }?.channels ?: _channels.value

    /** Next channel in cyclic order over the full catalog. */
    fun nextChannel(currentId: String): Channel = step(currentId, 1)

    /** Previous channel in cyclic order over the full catalog. */
    fun previousChannel(currentId: String): Channel = step(currentId, -1)

    private fun step(currentId: String, delta: Int): Channel {
        val all = _channels.value
        val index = all.indexOfFirst { it.id == currentId }
        val safeIndex = if (index < 0) 0 else index
        val target = ((safeIndex + delta) % all.size + all.size) % all.size
        return all[target]
    }

    /** Categories grouped by the channel category name, in order of first appearance. */
    private fun buildCategories(list: List<Channel>): List<Category> {
        val grouped = LinkedHashMap<String, MutableList<Channel>>()
        list.forEach { channel ->
            grouped.getOrPut(channel.category.ifBlank { "General" }) { mutableListOf() }
                .add(channel)
        }
        return grouped.map { (title, group) ->
            Category(
                id = categoryIdByTitle[title] ?: slug(title),
                title = title,
                channels = group,
                // Featured artwork: the section's earliest CMS channel that has a logo.
                artworkUrl = group
                    .filter { it.logoUrl != null }
                    .minByOrNull { it.sortOrder }
                    ?.logoUrl,
            )
        }
    }

    private fun slug(title: String): String =
        title.trim().lowercase().replace(Regex("[^a-z0-9\\p{L}]+"), "-").trim('-')
}

/**
 * Natural channel-name ordering: digit runs compare numerically ("beIN SPORTS 2" before
 * "beIN SPORTS 10"), text runs compare case-insensitively, so feed variants group under
 * the same channel ("beIN SPORTS 1 G" / "beIN SPORTS 1 N"). A channel whose name does
 * not parse keeps its relative position through stable sorting upstream.
 */
object ChannelOrder {

    /** Key chunks: numbers as [Long], text as lowercase [String]. */
    fun naturalKey(name: String): List<Any> =
        Regex("""\d+|\D+""").findAll(name.lowercase())
            .map { it.value.toLongOrNull() ?: it.value }
            .toList()

    fun compareNatural(a: String, b: String): Int {
        val at = naturalKey(a)
        val bt = naturalKey(b)
        for (i in 0 until minOf(at.size, bt.size)) {
            val av = at[i]
            val bv = bt[i]
            val result = when {
                av is Long && bv is Long -> av.compareTo(bv)
                else -> av.toString().compareTo(bv.toString())
            }
            if (result != 0) return result
        }
        return at.size.compareTo(bt.size)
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
