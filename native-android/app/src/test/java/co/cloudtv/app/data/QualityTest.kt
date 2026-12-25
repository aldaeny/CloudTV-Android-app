package co.cloudtv.app.data

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class QualityTest {

    @Test
    fun detectsQualityTokensFromChannelNames() {
        assertThat(qualityFromName("Sports One HD")).isEqualTo(ChannelQuality.HD)
        assertThat(qualityFromName("Sports Two FHD")).isEqualTo(ChannelQuality.FHD)
        assertThat(qualityFromName("Arena Sports 4K")).isEqualTo(ChannelQuality.UHD)
        assertThat(qualityFromName("Cinema UHD")).isEqualTo(ChannelQuality.UHD)
        assertThat(qualityFromName("News 1080p")).isEqualTo(ChannelQuality.FHD)
        assertThat(qualityFromName("News 720P")).isEqualTo(ChannelQuality.HD)
    }

    @Test
    fun omitsBadgeWhenNameHasNoQualityToken() {
        assertThat(qualityFromName("Al Jazeera")).isNull()
        assertThat(qualityFromName("beIN SPORTS 1 (G) - HEVC")).isNull()
        assertThat(qualityFromName("")).isNull()
    }

    @Test
    fun qualityLabelsMatchBadgeText() {
        assertThat(ChannelQuality.HD.label).isEqualTo("HD")
        assertThat(ChannelQuality.FHD.label).isEqualTo("FHD")
        assertThat(ChannelQuality.UHD.label).isEqualTo("4K")
    }
}
