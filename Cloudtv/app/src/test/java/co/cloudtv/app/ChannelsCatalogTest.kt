package co.cloudtv.app

import com.google.common.truth.Truth.assertThat
import co.cloudtv.app.data.model.Channel
import co.cloudtv.app.data.source.ChannelsCatalog
import co.cloudtv.app.data.source.FavoritesLogic
import co.cloudtv.app.data.source.SearchFilter
import org.junit.Test

/** Unit tests for the shipped catalog: the user-supplied 17 channels and their sections. */
class ChannelsCatalogTest {

    @Test
    fun `ships exactly the user channels in order`() {
        val channels = ChannelsCatalog.channels
        assertThat(channels).hasSize(17)
        assertThat(channels.map { it.id }).containsNoDuplicates()
        assertThat(channels.map { it.id }).containsExactly(
            "ch1", "ch2", "ch3", "ch4", "ch5", "ch6", "ch7", "ch8",
            "ch9", "ch10", "ch11", "ch12", "ch13", "ch14", "ch15", "ch16", "ch17",
        ).inOrder()
    }

    @Test
    fun `urls match the user list verbatim`() {
        val byId = ChannelsCatalog.channels.associateBy { it.id }
        assertThat(byId.getValue("ch1").streamUrl)
            .isEqualTo("https://stream.cloudtv.co/hls/ch1/index.m3u8")
        assertThat(byId.getValue("ch16").streamUrl)
            .isEqualTo("https://stream.cloudtv.co/hls/ch16/index.m3u8")
        assertThat(byId.getValue("ch17").name).isEqualTo("Al Jazeera")
        assertThat(byId.getValue("ch17").streamUrl)
            .isEqualTo("https://live-hls-apps-aja-fa.getaj.net/AJA/index.m3u8")
        ChannelsCatalog.channels.forEach { channel ->
            assertThat(channel.streamUrl).startsWith("https://")
        }
    }

    @Test
    fun `six real sections with real counts`() {
        val categories = ChannelsCatalog.categories
        assertThat(categories).hasSize(6)
        val counts = categories.associate { it.title to it.channelCount }
        assertThat(counts).containsExactlyEntriesIn(
            mapOf(
                "beIN SPORTS" to 8,
                "LaLiga" to 2,
                "Starzplay Sports" to 2,
                "Thamanyah" to 3,
                "AD SPORTS" to 1,
                "الأخبار" to 1,
            ),
        )
        assertThat(categories.sumOf { it.channelCount }).isEqualTo(17)
    }

    @Test
    fun `next and previous cycle through the full list`() {
        assertThat(ChannelsCatalog.nextChannel("ch1").id).isEqualTo("ch2")
        assertThat(ChannelsCatalog.previousChannel("ch1").id).isEqualTo("ch17")
        assertThat(ChannelsCatalog.nextChannel("ch17").id).isEqualTo("ch1")
        assertThat(ChannelsCatalog.previousChannel("ch17").id).isEqualTo("ch16")
        // Unknown ids fall back to the first channel, then the step applies.
        assertThat(ChannelsCatalog.nextChannel("missing").id).isEqualTo("ch2")
        assertThat(ChannelsCatalog.previousChannel("missing").id).isEqualTo("ch17")
    }

    @Test
    fun `categoryById and channelsOf work`() {
        val category = ChannelsCatalog.categoryById("bein-sports")
        assertThat(category).isNotNull()
        assertThat(category!!.channels).hasSize(8)
        assertThat(ChannelsCatalog.channelsOf("news")).hasSize(1)
        assertThat(ChannelsCatalog.channelsOf("unknown")).hasSize(17)
    }

    @Test
    fun `search filters by english case and section`() {
        val hits = SearchFilter.filter(ChannelsCatalog.channels, "bein sports 2")
        assertThat(hits.map { it.id }).containsExactly("ch2")
        assertThat(SearchFilter.filter(ChannelsCatalog.channels, "LALIGA").size).isEqualTo(2)
        assertThat(SearchFilter.filter(ChannelsCatalog.channels, "الأخبار").map { it.id })
            .containsExactly("ch17")
        assertThat(SearchFilter.filter(ChannelsCatalog.channels, "")).hasSize(17)
        assertThat(SearchFilter.filter(ChannelsCatalog.channels, "xyz")).isEmpty()
        // Section names filter too.
        assertThat(SearchFilter.filterCategories(ChannelsCatalog.categories, "starz")).hasSize(1)
    }

    @Test
    fun `section artwork is the first channel logo of the section, null when none`() {
        try {
            ChannelsCatalog.replaceAll(
                listOf(
                    Channel("a", "Alpha 1", "Sports", "https://example.com/a.m3u8", logoUrl = null),
                    Channel(
                        "b",
                        "Alpha 2",
                        "Sports",
                        "https://example.com/b.m3u8",
                        logoUrl = "https://example.com/b.png",
                    ),
                    Channel(
                        "c",
                        "Alpha 3",
                        "Sports",
                        "https://example.com/c.m3u8",
                        logoUrl = "https://example.com/c.png",
                    ),
                    Channel("d", "Beta 1", "News", "https://example.com/d.m3u8", logoUrl = null),
                ),
            )
            val sports = ChannelsCatalog.categories.first { it.title == "Sports" }
            val news = ChannelsCatalog.categories.first { it.title == "News" }
            assertThat(sports.artworkUrl).isEqualTo("https://example.com/b.png")
            assertThat(news.artworkUrl).isNull()
        } finally {
            ChannelsCatalog.reset()
        }
    }

    @Test
    fun `favorites logic toggles and keeps insertion order`() {
        val favorites = FavoritesLogic()
        assertThat(favorites.toggle("ch1")).isTrue()
        assertThat(favorites.toggle("ch2")).isTrue()
        assertThat(favorites.toggle("ch1")).isFalse()
        assertThat(favorites.all).containsExactly("ch2")
        assertThat(favorites.isFavorite("ch2")).isTrue()
        assertThat(favorites.isFavorite("ch1")).isFalse()
        favorites.replaceAll(listOf("ch3", "ch4"))
        assertThat(favorites.all).containsExactly("ch3", "ch4").inOrder()
    }
}
