package co.cloudtv.app.data

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CatalogFiltersTest {

    private fun channel(
        id: String,
        name: String,
        category: String = "Sports",
        streamUrl: String? = "https://example.test/$id.m3u8",
        active: Boolean = true,
    ) = Channel(
        id = id,
        name = name,
        logoUrl = null,
        streamUrl = streamUrl,
        category = category,
        sortOrder = id.hashCode(),
        isActive = active,
        isPlayable = active && !streamUrl.isNullOrBlank(),
    )

    private val channels = listOf(
        channel("1", "beIN SPORTS 1"),
        channel("2", "beIN SPORTS 2"),
        channel("3", "Al Jazeera", category = "News"),
        channel("4", "Al Rabiaa Sports 1+", streamUrl = ""),
        channel("5", "Al Sharqiya News", category = "News", streamUrl = null),
        channel("6", "Dijlah TV", category = "General"),
        channel("7", "Disabled Channel", active = false),
    )

    @Test
    fun `category filter preserves original CMS order`() {
        val result = filterChannels(channels, category = "Sports")
        assertThat(result.map { it.id }).containsExactly("1", "2", "4").inOrder()
    }

    @Test
    fun `favorites filter preserves original CMS order and ignores disabled rows`() {
        val result = filterChannels(
            channels,
            favorites = setOf("5", "1", "7", "4"),
            favoritesOnly = true,
        )
        assertThat(result.map { it.id }).containsExactly("1", "4", "5").inOrder()
    }

    @Test
    fun `playableOnly excludes empty stream channels but default list keeps them visible`() {
        val visible = filterChannels(channels)
        assertThat(visible.map { it.id }).containsExactly("1", "2", "3", "4", "5", "6").inOrder()
        assertThat(visible.first { it.id == "4" }.isPlayable).isFalse()

        val playable = filterChannels(channels, playableOnly = true)
        assertThat(playable.map { it.id }).containsExactly("1", "2", "3", "6").inOrder()
    }

    @Test
    fun `disabled channels are never returned`() {
        assertThat(filterChannels(channels).none { it.id == "7" }).isTrue()
        assertThat(filterChannels(channels, category = "Sports").none { it.id == "7" }).isTrue()
        assertThat(filterChannels(channels, query = "disabled").none { it.id == "7" }).isTrue()
    }

    @Test
    fun `search is case insensitive and matches name and category`() {
        assertThat(filterChannels(channels, query = "bein sports 2").map { it.id }).containsExactly("2")
        assertThat(filterChannels(channels, query = "NEWS").map { it.id }).containsExactly("3", "5").inOrder()
        assertThat(filterChannels(channels, query = "jazeera").map { it.id }).containsExactly("3")
        assertThat(filterChannels(channels, query = "  ").map { it.id }).hasSize(6)
        assertThat(filterChannels(channels, query = "does not exist")).isEmpty()
    }

    @Test
    fun `multi word search requires every token`() {
        assertThat(filterChannels(channels, query = "al jazeera").map { it.id }).containsExactly("3")
        assertThat(filterChannels(channels, query = "al bein").map { it.id }).isEmpty()
    }

    @Test
    fun `arabic search folds alef, ya, ta marbuta and diacritics`() {
        val arabic = listOf(
            channel("a", "الجزيرة", category = "News"),
            channel("b", "قناة أخبار", category = "News"),
            channel("c", "مكتبة الرياضة", category = "Sports"),
        )
        assertThat(filterChannels(arabic, query = "الجزيره").map { it.id }).containsExactly("a")
        assertThat(filterChannels(arabic, query = "اخبار").map { it.id }).containsExactly("b")
        assertThat(filterChannels(arabic, query = "الرياضه").map { it.id }).containsExactly("c")
        assertThat(filterChannels(arabic, query = "قَنَاة").map { it.id }).containsExactly("b")
    }

    @Test
    fun `categories are derived only from the active catalog in preferred order`() {
        val catalog = Catalog(
            channels = listOf(
                channel("a", "Unknown One", category = "Lifestyle"),
                channel("b", "Kids Show", category = "Kids & Family"),
                channel("c", "General One", category = "General"),
                channel("d", "News One", category = "News"),
                channel("e", "Sports One", category = "Sports"),
                channel("f", "Sports Two", category = "Sports", streamUrl = ""),
                channel("g", "Zero Category Channel", category = "Custom"),
            ),
            heroSlides = emptyList(),
            settings = SiteSettings(),
        )

        assertThat(catalog.categories.map { it.name }).containsExactly(
            "Sports",
            "News",
            "Kids & Family",
            "General",
            "Lifestyle",
            "Custom",
        ).inOrder()
        assertThat(catalog.categories.first { it.name == "Sports" }.channelCount).isEqualTo(2)
        assertThat(catalog.categories.first { it.name == "Sports" }.playableCount).isEqualTo(1)
        assertThat(catalog.categories.none { it.channelCount == 0 }).isTrue()
    }

    @Test
    fun `dto mapping trims values and keeps empty stream unplayable`() {
        val domain = ChannelDto(
            id = " id ",
            name = "  Channel  ",
            logoUrl = "  ",
            streamUrl = "   ",
            category = " ",
            sortOrder = 4,
            isActive = true,
        ).toDomain()

        assertThat(domain.id).isEqualTo("id")
        assertThat(domain.name).isEqualTo("Channel")
        assertThat(domain.logoUrl).isNull()
        assertThat(domain.streamUrl).isNull()
        assertThat(domain.category).isEqualTo("General")
        assertThat(domain.isPlayable).isFalse()
    }

    @Test
    fun `site settings only accept http and https links and fall back cleanly`() {
        val parsed = listOf(
            SettingDto("site_name", " CLOUDTV "),
            SettingDto("site_description", ""),
            SettingDto("support_url", "javascript:alert(1)"),
            SettingDto("contact_url", "https://cloudtv.co/contact"),
        ).toSiteSettings()

        assertThat(parsed.siteName).isEqualTo("CLOUDTV")
        assertThat(parsed.siteDescription).isEqualTo(SiteSettings.DEFAULT_DESCRIPTION)
        assertThat(parsed.supportUrl).isNull()
        assertThat(parsed.contactUrl).isEqualTo("https://cloudtv.co/contact")
    }
}
