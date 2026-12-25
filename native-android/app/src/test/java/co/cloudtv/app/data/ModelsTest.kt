package co.cloudtv.app.data

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.decodeFromString
import org.junit.Test

class ModelsTest {

    private val json = CloudTvApi.defaultJson

    private fun channels(vararg channels: Channel) = Catalog(
        channels = channels.toList(),
        heroSlides = emptyList(),
        settings = SiteSettings(),
    )

    @Test
    fun channelDtoMapsToDomainWithTrimmedFieldsAndUnavailableEmptyStream() {
        val response = json.decodeFromString<ChannelsResponse>(
            """
            {
              "count": 4,
              "channels": [
                {"id": " a1 ", "name": "  Sports One HD  ", "logo_url": " https://cdn.example/a.png ", "stream_url": " https://stream.example/a.m3u8 ", "category": " Sports ", "sort_order": 3, "is_active": true},
                {"id": "a2", "name": "News 24", "logo_url": null, "stream_url": "   ", "category": null, "sort_order": 1, "is_active": true},
                {"id": "a3", "name": "", "logo_url": "", "stream_url": null, "category": "", "sort_order": 2, "is_active": true},
                {"id": "a4", "name": "Inactive", "stream_url": "https://stream.example/a4.m3u8", "category": "Sports", "sort_order": 0, "is_active": false}
              ]
            }
            """.trimIndent()
        )
        assertThat(response.count).isEqualTo(4)
        assertThat(response.channels).hasSize(4)

        val first = response.channels[0].toDomain()
        assertThat(first.id).isEqualTo("a1")
        assertThat(first.name).isEqualTo("Sports One HD")
        assertThat(first.logoUrl).isEqualTo("https://cdn.example/a.png")
        assertThat(first.streamUrl).isEqualTo("https://stream.example/a.m3u8")
        assertThat(first.category).isEqualTo("Sports")
        assertThat(first.sortOrder).isEqualTo(3)
        assertThat(first.isPlayable).isTrue()

        val emptyStream = response.channels[1].toDomain()
        assertThat(emptyStream.logoUrl).isNull()
        assertThat(emptyStream.streamUrl).isNull()
        assertThat(emptyStream.category).isEqualTo("General")
        assertThat(emptyStream.isPlayable).isFalse()

        val unnamed = response.channels[2].toDomain()
        assertThat(unnamed.name).isEqualTo("CLOUDTV Channel")
        assertThat(unnamed.isPlayable).isFalse()

        val inactive = response.channels[3].toDomain()
        assertThat(inactive.isActive).isFalse()
        assertThat(inactive.isPlayable).isFalse()
    }

    @Test
    fun catalogKeepsCmsOrderForChannelsCategoriesAndQueues() {
        val catalog = channels(
            Channel("s1", "Sports One HD", null, "https://x/s1.m3u8", "Sports", 1, true, true),
            Channel("n1", "News One", null, null, "News", 1, true, false),
            Channel("s2", "Sports Two FHD", null, "https://x/s2.m3u8", "Sports", 2, true, true),
            Channel("s3", "Arena Sports 4K", null, null, "Sports", 3, true, false),
        )

        assertThat(catalog.channels.map { it.id }).containsExactly("s1", "n1", "s2", "s3").inOrder()
        assertThat(catalog.categories.map { it.name }).containsExactly("Sports", "News").inOrder()

        val sports = catalog.categories.first { it.name == "Sports" }
        assertThat(sports.channelCount).isEqualTo(3)
        assertThat(sports.playableCount).isEqualTo(2)
        assertThat(sports.artworkLogoUrl).isNull()

        val news = catalog.categories.first { it.name == "News" }
        assertThat(news.channelCount).isEqualTo(1)
        assertThat(news.playableCount).isEqualTo(0)

        assertThat(catalog.channelsInCategory("Sports").map { it.id })
            .containsExactly("s1", "s2", "s3").inOrder()
        assertThat(catalog.playableQueue(catalog.channel("s1")!!).map { it.id })
            .containsExactly("s1", "s2").inOrder()
        assertThat(catalog.playableChannels.map { it.id }).containsExactly("s1", "s2").inOrder()
    }

    @Test
    fun categoryArtworkUsesFirstCmsLogoAndCategoryInitialsFallback() {
        val catalog = channels(
            Channel("a", "Alpha HD", null, "https://x/a.m3u8", "Sports", 1, true, true),
            Channel("b", "Beta HD", "https://cdn.example/b.png", "https://x/b.m3u8", "Sports", 2, true, true),
            Channel("c", "Gamma", "https://cdn.example/c.png", null, "Kids & Family", 3, true, false),
        )
        val sports = catalog.categories.first { it.name == "Sports" }
        assertThat(sports.artworkLogoUrl).isEqualTo("https://cdn.example/b.png")
        assertThat(sports.initials).isEqualTo("SP")
        val kids = catalog.categories.first { it.name == "Kids & Family" }
        assertThat(kids.initials).isEqualTo("K&")
    }

    @Test
    fun searchMatchesNameAndCategoryCaseInsensitivelyInCmsOrder() {
        val catalog = channels(
            Channel("s1", "Sports One HD", null, "https://x/s1.m3u8", "Sports", 1, true, true),
            Channel("n1", "Al Jazeera HD", null, "https://x/n1.m3u8", "News", 1, true, true),
            Channel("s2", "Arena Sports", null, null, "Sports", 2, true, false),
        )
        assertThat(catalog.searchChannels("sports").map { it.id }).containsExactly("s1", "s2").inOrder()
        assertThat(catalog.searchChannels("  JAZEERA ").map { it.id }).containsExactly("n1").inOrder()
        assertThat(catalog.searchChannels("news").map { it.id }).containsExactly("n1").inOrder()
        assertThat(catalog.searchChannels("missing")).isEmpty()
        assertThat(catalog.searchChannels("   ")).isEmpty()
    }

    @Test
    fun categoriesMatchingFiltersByCategoryName() {
        val catalog = channels(
            Channel("s1", "Sports One", null, "https://x/s1.m3u8", "Sports", 1, true, true),
            Channel("n1", "News One", null, "https://x/n1.m3u8", "News", 1, true, true),
        )
        assertThat(catalog.categoriesMatching("spo").map { it.name }).containsExactly("Sports")
        assertThat(catalog.categoriesMatching("").map { it.name }).containsExactly("Sports", "News").inOrder()
    }

    @Test
    fun heroSlidesAndSiteSettingsMapWithDefaults() {
        val hero = json.decodeFromString<HeroResponse>(
            """
            {"count":2,"slides":[
              {"id":"h1","title":" Match Day ","subtitle":"Live","description":"Now","image_url":"https://cdn.example/hero.jpg","button_text":"Watch","button_url":"https://cloudtv.co","sort_order":2,"is_active":true},
              {"id":"h2","title":"","image_url":"javascript:bad","sort_order":1,"is_active":true}
            ]}
            """.trimIndent()
        )
        assertThat(hero.slides).hasSize(2)
        val first = hero.slides[0].toDomain()
        assertThat(first.title).isEqualTo("Match Day")
        assertThat(first.imageUrl).isEqualTo("https://cdn.example/hero.jpg")
        assertThat(first.buttonUrl).isEqualTo("https://cloudtv.co")
        val second = hero.slides[1].toDomain()
        assertThat(second.title).isEqualTo("CLOUDTV")
        assertThat(second.imageUrl).isNull()

        val settings = json.decodeFromString<List<SettingDto>>(
            """
            [
              {"setting_key":"site_name","setting_value":" CLOUDTV "},
              {"setting_key":"site_description","setting_value":"Live Sports Streaming"},
              {"setting_key":"support_url","setting_value":"https://cloudtv.co/support"},
              {"setting_key":"contact_url","setting_value":"mailto:test@example.com"}
            ]
            """.trimIndent()
        ).toSiteSettings()
        assertThat(settings.siteName).isEqualTo("CLOUDTV")
        assertThat(settings.siteDescription).isEqualTo("Live Sports Streaming")
        assertThat(settings.supportUrl).isEqualTo("https://cloudtv.co/support")
        assertThat(settings.contactUrl).isNull()

        val defaults = emptyList<SettingDto>().toSiteSettings()
        assertThat(defaults.siteName).isEqualTo("CLOUDTV")
        assertThat(defaults.siteDescription).isEqualTo("Live Sports Streaming")
    }

    @Test
    fun channelInitialsFallbackHandlesSingleAndMultipleWords() {
        fun channel(name: String) = Channel("id", name, null, null, "General", 0, true, false)
        assertThat(channel("Sports One HD").initials).isEqualTo("SO")
        assertThat(channel("AlJazeera").initials).isEqualTo("AL")
        assertThat(channel("   ").initials).isEqualTo("")
        assertThat(channel("beIN SPORTS 1 (G) - HEVC").initials).isEqualTo("BS")
    }

    @Test
    fun emptyCatalogHasNoCategoriesOrChannels() {
        val catalog = Catalog(emptyList(), emptyList(), SiteSettings())
        assertThat(catalog.categories).isEmpty()
        assertThat(catalog.playableChannels).isEmpty()
        assertThat(catalog.channel("missing")).isNull()
        assertThat(catalog.searchChannels("x")).isEmpty()
    }
}
