package co.cloudtv.app.player

import co.cloudtv.app.data.Catalog
import co.cloudtv.app.data.Channel
import co.cloudtv.app.data.SiteSettings
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PlayerLogicTest {

    private fun channel(id: String, sort: Int, playable: Boolean = true) = Channel(
        id = id,
        name = "Channel $id",
        logoUrl = null,
        streamUrl = if (playable) "https://stream.example/$id.m3u8" else null,
        category = "Sports",
        sortOrder = sort,
        isActive = true,
        isPlayable = playable,
    )

    @Test
    fun resolutionLabelUsesReportedHeightOnly() {
        assertThat(resolutionLabel(3840, 2160)).isEqualTo("4K")
        assertThat(resolutionLabel(1920, 1080)).isEqualTo("1080P")
        assertThat(resolutionLabel(1280, 720)).isEqualTo("720P")
        assertThat(resolutionLabel(1024, 576)).isEqualTo("576P")
        assertThat(resolutionLabel(640, 480)).isEqualTo("480P")
        assertThat(resolutionLabel(320, 240)).isEqualTo("240P")
        assertThat(resolutionLabel(null, null)).isNull()
        assertThat(resolutionLabel(1920, 0)).isNull()
    }

    @Test
    fun frameRateFormattingIsExactAndNeverInventsValues() {
        assertThat(fpsText(50f)).isEqualTo("50")
        assertThat(fpsText(25f)).isEqualTo("25")
        assertThat(fpsText(29.97f)).isEqualTo("29.97")
        assertThat(fpsText(null)).isNull()
        assertThat(fpsText(0f)).isNull()
        assertThat(fpsToken(50f)).isEqualTo("50FPS")
        assertThat(fpsToken(null)).isNull()
    }

    @Test
    fun bitrateFormattingUsesMbpsAndKbps() {
        assertThat(bitrateText(4_500_000)).isEqualTo("4.5 Mbps")
        assertThat(bitrateText(12_000_000)).isEqualTo("12.0 Mbps")
        assertThat(bitrateText(800_000)).isEqualTo("800 kbps")
        assertThat(bitrateText(null)).isNull()
        assertThat(bitrateText(0)).isNull()
        assertThat(bitrateText(-5)).isNull()
    }

    @Test
    fun codecLabelRecognisesCommonStreamCodecs() {
        assertThat(codecLabel("video/avc", "avc1.640028")).isEqualTo("H.264 (AVC)")
        assertThat(codecLabel("video/hevc", "hvc1.1.6.L93.B0")).isEqualTo("HEVC (H.265)")
        assertThat(codecLabel("audio/mp4a-latm", "mp4a.40.2")).isEqualTo("AAC")
        assertThat(codecLabel("video/webm", "vp09.00.10.08")).isEqualTo("VP9")
        assertThat(codecLabel("video/av01", "av01.0.05M.08")).isEqualTo("AV1")
        assertThat(codecLabel("audio/ogg", "opus")).isEqualTo("Opus")
        assertThat(codecLabel("audio/ac-3", "ac-3")).isEqualTo("AC-3")
        assertThat(codecLabel(null, null)).isNull()
    }

    @Test
    fun streamKindIsInferredFromStreamUrlOnly() {
        assertThat(StreamKind.fromUrl("https://stream.example/live/channel/index.m3u8?token=1")).isEqualTo(StreamKind.HLS)
        assertThat(StreamKind.fromUrl("https://stream.example/live/channel/manifest.mpd")).isEqualTo(StreamKind.DASH)
        assertThat(StreamKind.fromUrl("https://stream.example/live/channel.ts")).isEqualTo(StreamKind.PROGRESSIVE)
        assertThat(StreamKind.fromUrl(null)).isEqualTo(StreamKind.PROGRESSIVE)
    }

    @Test
    fun fitModeCyclesThroughFitFillStretch() {
        assertThat(FitMode.FIT.next()).isEqualTo(FitMode.FILL)
        assertThat(FitMode.FILL.next()).isEqualTo(FitMode.STRETCH)
        assertThat(FitMode.STRETCH.next()).isEqualTo(FitMode.FIT)
        assertThat(FitMode.fromKey("fill")).isEqualTo(FitMode.FILL)
        assertThat(FitMode.fromKey("unknown")).isEqualTo(FitMode.FIT)
        assertThat(FitMode.fromKey(null)).isEqualTo(FitMode.FIT)
    }

    @Test
    fun queuePositionAndNeighbourRespectCmsPlayableQueueOrder() {
        val catalog = Catalog(
            channels = listOf(
                channel("s1", 1),
                channel("s2", 2),
                channel("s3", 3, playable = false),
                channel("s4", 4),
            ),
            heroSlides = emptyList(),
            settings = SiteSettings(),
        )
        val queue = catalog.playableQueue(catalog.channel("s1")!!)
        assertThat(queue.map { it.id }).containsExactly("s1", "s2", "s4").inOrder()

        val first = queuePosition(queue, "s1")
        assertThat(first.position).isEqualTo(1)
        assertThat(first.canPrevious).isFalse()
        assertThat(first.canNext).isTrue()

        val middle = queuePosition(queue, "s2")
        assertThat(middle.position).isEqualTo(2)
        assertThat(middle.canPrevious).isTrue()
        assertThat(middle.canNext).isTrue()

        val last = queuePosition(queue, "s4")
        assertThat(last.position).isEqualTo(3)
        assertThat(last.canPrevious).isTrue()
        assertThat(last.canNext).isFalse()

        assertThat(neighborChannel(queue, "s1", -1)).isNull()
        assertThat(neighborChannel(queue, "s1", 1)?.id).isEqualTo("s2")
        assertThat(neighborChannel(queue, "s4", 1)).isNull()
        assertThat(neighborChannel(queue, "s4", -1)?.id).isEqualTo("s2")
        assertThat(neighborChannel(queue, "missing", 1)).isNull()
    }

    @Test
    fun videoInfoExposesOnlyReportedFacts() {
        val empty = VideoInfo()
        assertThat(empty.resolutionLabel).isNull()
        assertThat(empty.resolutionValue).isNull()
        assertThat(empty.fpsToken).isNull()
        assertThat(empty.bitrateValue).isNull()

        val reported = VideoInfo(width = 1920, height = 1080, frameRate = 50f, bitrate = 4_500_000)
        assertThat(reported.resolutionLabel).isEqualTo("1080P")
        assertThat(reported.resolutionValue).isEqualTo("1920" to "1080")
        assertThat(reported.fpsToken).isEqualTo("50FPS")
        assertThat(reported.fpsValue).isEqualTo("50")
        assertThat(reported.bitrateValue).isEqualTo("4.5 Mbps")
    }

    @Test
    fun playerUiStateDerivesQueueNavigationFlags() {
        val state = PlayerUiState(queueIndex = 1, queueSize = 3)
        assertThat(state.position).isEqualTo(2)
        assertThat(state.canPrevious).isTrue()
        assertThat(state.canNext).isTrue()

        val single = PlayerUiState(queueIndex = 0, queueSize = 1)
        assertThat(single.position).isEqualTo(1)
        assertThat(single.canPrevious).isFalse()
        assertThat(single.canNext).isFalse()

        val missing = PlayerUiState()
        assertThat(missing.position).isEqualTo(0)
        assertThat(missing.canPrevious).isFalse()
        assertThat(missing.canNext).isFalse()
    }

    @Test
    fun retryGateAllowsOneAutomaticRefreshPerChannelUntilReset() {
        val gate = RetryGate()
        assertThat(gate.takeAutomaticRefresh("s1")).isTrue()
        assertThat(gate.takeAutomaticRefresh("s1")).isFalse()
        assertThat(gate.takeAutomaticRefresh("s2")).isTrue()
        assertThat(gate.takeAutomaticRefresh("s2")).isFalse()
        gate.reset()
        assertThat(gate.takeAutomaticRefresh("s1")).isTrue()
    }
}
