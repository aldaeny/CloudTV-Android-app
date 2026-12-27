package co.cloudtv.app.data

import co.cloudtv.app.data.model.Channel
import co.cloudtv.app.data.remote.CmsParsers
import co.cloudtv.app.data.source.ChannelOrder
import co.cloudtv.app.data.source.ChannelsCatalog
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.SerializationException
import org.junit.Test

/**
 * Parsing tests against recorded samples of the verified CLOUDTV CMS contract
 * (/functions/v1/channels, /functions/v1/hero, /rest/v1/site_settings).
 */
class CmsParsingTest {

    @Test
    fun `channels keeps active rows in sort order and trims values`() {
        val raw = """
            {"count":4,"channels":[
              {"id":"a","name":"Alpha","logo_url":"https://cdn/a.png","stream_url":"https://s/a.m3u8","category":"Sports","sort_order":2,"is_active":true},
              {"id":"b","name":"Beta","logo_url":null,"stream_url":"","category":"News","sort_order":1,"is_active":true},
              {"id":"c","name":"Ghost","logo_url":null,"stream_url":"https://s/c.m3u8","category":"Sports","sort_order":3,"is_active":false},
              {"id":"d","name":"Gamma  ","logo_url":"   ","stream_url":"  https://s/d.m3u8  ","category":"   ","sort_order":1,"is_active":true}
            ]}
        """.trimIndent()

        val channels = CmsParsers.channels(raw)

        // Inactive rows are dropped; equal sort_order keeps the CMS order (b before d).
        assertThat(channels.map { it.id }).containsExactly("b", "d", "a").inOrder()
        val alpha = channels.first { it.id == "a" }
        assertThat(alpha.name).isEqualTo("Alpha")
        assertThat(alpha.category).isEqualTo("Sports")
        assertThat(alpha.streamUrl).isEqualTo("https://s/a.m3u8")
        assertThat(alpha.logoUrl).isEqualTo("https://cdn/a.png")
        val gamma = channels.first { it.id == "d" }
        assertThat(gamma.name).isEqualTo("Gamma")
        assertThat(gamma.category).isEqualTo("General")
        assertThat(gamma.logoUrl).isNull()
        assertThat(gamma.streamUrl).isEqualTo("https://s/d.m3u8")
        val beta = channels.first { it.id == "b" }
        assertThat(beta.streamUrl).isEmpty()
        assertThat(beta.logoUrl).isNull()
    }

    @Test
    fun `hero keeps active slides with their cms artwork`() {
        val raw = """
            {"count":2,"slides":[
              {"id":"s1","title":"Every Match","subtitle":"Live","image_url":"https://cdn/hero.jpg","button_text":"Watch","button_url":"https://cloudtv.co/live","sort_order":2,"is_active":true},
              {"id":"s2","title":"Off","image_url":null,"sort_order":1,"is_active":false}
            ]}
        """.trimIndent()

        val slides = CmsParsers.hero(raw)

        assertThat(slides).hasSize(1)
        with(slides.single()) {
            assertThat(id).isEqualTo("s1")
            assertThat(title).isEqualTo("Every Match")
            assertThat(subtitle).isEqualTo("Live")
            assertThat(imageUrl).isEqualTo("https://cdn/hero.jpg")
            assertThat(buttonText).isEqualTo("Watch")
        }
    }

    @Test
    fun `settings maps the known keys`() {
        val raw = """
            [
              {"setting_key":"site_name","setting_value":" CLOUDTV "},
              {"setting_key":"site_description","setting_value":"Live sports"},
              {"setting_key":"support_url","setting_value":"https://cloudtv.co/support"},
              {"setting_key":"site_logo_url","setting_value":"https://cdn/logo.png"}
            ]
        """.trimIndent()

        val settings = CmsParsers.settings(raw)

        assertThat(settings.siteName).isEqualTo("CLOUDTV")
        assertThat(settings.siteDescription).isEqualTo("Live sports")
        assertThat(settings.supportUrl).isEqualTo("https://cloudtv.co/support")
    }

    @Test
    fun `channels with unknown keys still parse`() {
        val raw = """
            {"count":1,"channels":[
              {"id":"a","name":"Alpha","category":"Sports","sort_order":1,"is_active":true,"future_field":42}
            ]}
        """.trimIndent()

        assertThat(CmsParsers.channels(raw)).hasSize(1)
    }

    @Test
    fun `a body that is not the contract fails parsing`() {
        val failed = runCatching { CmsParsers.channels("<html>gateway error</html>") }
        assertThat(failed.exceptionOrNull()).isInstanceOf(SerializationException::class.java)
    }
}

/** Seed-identity preservation when the CMS catalog is applied. */
class ChannelsCatalogMergeTest {

    private fun cmsChannel(id: String, name: String, url: String, category: String = "Sports") =
        Channel(id = id, name = name, category = category, streamUrl = url, logoUrl = "https://cdn/l.png")

    @Test
    fun `cms channels matching a seed stream url keep the seed id`() {
        try {
            ChannelsCatalog.replaceAll(
                listOf(
                    cmsChannel("uuid-1", "beIN SPORTS 1", "https://stream.cloudtv.co/hls/ch1/index.m3u8?token=1"),
                    cmsChannel("uuid-2", "Brand New", "https://new.example/x.m3u8"),
                ),
            )
            assertThat(ChannelsCatalog.channels.map { it.id }).containsExactly("ch1", "uuid-2").inOrder()
            assertThat(ChannelsCatalog.isCmsDriven).isTrue()
            // Categories are rebuilt from the CMS category names.
            assertThat(ChannelsCatalog.categories.map { it.title }).containsExactly("Sports")
            assertThat(ChannelsCatalog.categories.single().channelCount).isEqualTo(2)
            // Seed lookups keep working for favorites, push intents and QA hooks.
            assertThat(ChannelsCatalog.channelById("ch1")!!.name).isEqualTo("beIN SPORTS 1")
        } finally {
            ChannelsCatalog.reset()
        }
        assertThat(ChannelsCatalog.isCmsDriven).isFalse()
        assertThat(ChannelsCatalog.channels).hasSize(17)
    }

    @Test
    fun `an empty cms response never clears the catalog`() {
        ChannelsCatalog.replaceAll(emptyList())
        assertThat(ChannelsCatalog.channels).hasSize(17)
        assertThat(ChannelsCatalog.isCmsDriven).isFalse()
    }

    @Test
    fun `next and previous follow the applied cms order`() {
        try {
            ChannelsCatalog.replaceAll(
                listOf(
                    cmsChannel("uuid-2", "Brand New", "https://new.example/x.m3u8"),
                    cmsChannel("uuid-1", "beIN SPORTS 1", "https://stream.cloudtv.co/hls/ch1/index.m3u8"),
                ),
            )
            assertThat(ChannelsCatalog.nextChannel("uuid-2").id).isEqualTo("ch1")
            assertThat(ChannelsCatalog.previousChannel("ch1").id).isEqualTo("uuid-2")
        } finally {
            ChannelsCatalog.reset()
        }
    }

    @Test
    fun `cms channels are ordered naturally within their categories`() {
        try {
            ChannelsCatalog.replaceAll(
                listOf(
                    cmsChannel("u1", "beIN SPORTS 2", "https://x/2.m3u8"),
                    cmsChannel("u2", "beIN SPORTS 10", "https://x/10.m3u8"),
                    cmsChannel("u3", "beIN SPORTS 1 N - HEVC", "https://x/1n.m3u8"),
                    cmsChannel("u4", "beIN SPORTS 1 G - HEVC", "https://x/1g.m3u8"),
                    cmsChannel("u5", "Al Jazeera", "https://x/aj.m3u8", category = "News"),
                ),
            )
            assertThat(ChannelsCatalog.channels.map { it.name }).containsExactly(
                "beIN SPORTS 1 G - HEVC",
                "beIN SPORTS 1 N - HEVC",
                "beIN SPORTS 2",
                "beIN SPORTS 10",
                "Al Jazeera",
            ).inOrder()
        } finally {
            ChannelsCatalog.reset()
        }
    }

    @Test
    fun `bein sports channels lead the ordered cms list`() {
        try {
            ChannelsCatalog.replaceAll(
                listOf(
                    cmsChannel("u1", "AD SPORT 1 HD", "https://x/ad.m3u8"),
                    cmsChannel("u2", "beIN SPORTS 2", "https://x/2.m3u8"),
                    cmsChannel("u3", "beIN SPORTS 1", "https://x/1.m3u8"),
                    cmsChannel("u4", "Al Jazeera", "https://x/aj.m3u8", category = "News"),
                ),
            )
            assertThat(ChannelsCatalog.channels.map { it.name }).containsExactly(
                "beIN SPORTS 1",
                "beIN SPORTS 2",
                "AD SPORT 1 HD",
                "Al Jazeera",
            ).inOrder()
        } finally {
            ChannelsCatalog.reset()
        }
    }

    @Test
    fun `natural comparison orders numbers numerically and groups variants`() {
        assertThat(ChannelOrder.compareNatural("beIN SPORTS 2", "beIN SPORTS 10")).isLessThan(0)
        assertThat(ChannelOrder.compareNatural("beIN SPORTS 1 G - HEVC", "beIN SPORTS 1 N - HEVC")).isLessThan(0)
        assertThat(ChannelOrder.compareNatural("beIN SPORTS 1", "beIN SPORTS 1 N - HEVC")).isLessThan(0)
        assertThat(ChannelOrder.compareNatural("beIN SPORTS 1", "beIN SPORTS 1")).isEqualTo(0)
    }
}
