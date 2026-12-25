package co.cloudtv.app.player

import androidx.media3.common.Player
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import co.cloudtv.app.data.Channel
import co.cloudtv.app.util.AndroidNetworkMonitor
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicReference

/**
 * Plays a real, authorized CLOUDTV channel stream on an emulator/device through the production
 * PlayerController and proves that switching channels uses one ExoPlayer instance and that
 * release clears media.
 *
 * Stream reachability note (observed from GitHub-hosted CI on 2026-12-25):
 *  - stream.cloudtv.co (beIN, LaLiga, etc.) resolves to 192.168.254.2 and is unreachable from
 *    the public CI network.
 *  - vlue.tv (Starzplay, Al Rabiaa, Alkass, Al Sharqiya) answers HTTP 403 from CI.
 *  - Al Jazeera's stream is reachable and is a real CLOUDTV catalog channel, so it is used for
 *    the live playback proof. The second media item is the first variant playlist from that
 *    same authorized Al Jazeera master playlist. It exercises the exact channel-switch path
 *    on the same player in an environment where only one CMS host is reachable.
 */
@RunWith(AndroidJUnit4::class)
class PlayerPlaybackInstrumentedTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var controller: PlayerController

    private val channelOne = Channel(
        id = "d37e7152-687d-4684-856e-3bd50bec05a5",
        name = "Al Jazeera",
        logoUrl = null,
        streamUrl = "https://live-hls-apps-aja-fa.getaj.net/AJA/index.m3u8?utm_source=chatgpt.com",
        category = "News",
        sortOrder = 34,
        isActive = true,
        isPlayable = true,
    )

    private val channelTwo = Channel(
        id = "al-jazeera-variant-test",
        name = "Al Jazeera HD variant",
        logoUrl = null,
        streamUrl = "https://live-hls-apps-aja-fa.getaj.net/AJA/01.m3u8",
        category = "News",
        sortOrder = 35,
        isActive = true,
        isPlayable = true,
    )

    @Before
    fun setUp() {
        val context = instrumentation.targetContext
        instrumentation.runOnMainSync {
            controller = PlayerController(
                context = context,
                networkMonitor = AndroidNetworkMonitor(context),
                refreshChannel = { null },
            )
            controller.playChannel(channelOne)
        }
    }

    @After
    fun tearDown() {
        instrumentation.runOnMainSync {
            runCatching { controller.release() }
        }
    }

    @Test
    fun realHlsStreamPlaysSwitchesOnTheSamePlayerAndReleasesCleanly() {
        val firstPlayer = onMain { controller.activePlayerForTesting() }
        assertThat(firstPlayer).isNotNull()

        awaitPlaying(channelOne.name, timeoutMs = 60_000)
        val firstState = controller.state.value!!
        assertThat(firstState.channel.id).isEqualTo(channelOne.id)
        assertThat(firstState.error).isNull()
        assertThat(firstState.isPlaying).isTrue()
        assertThat(onMain { firstPlayer!!.currentMediaItem?.localConfiguration?.uri.toString() })
            .isEqualTo(channelOne.streamUrl)
        assertThat(onMain { firstPlayer!!.currentTracks.groups.isNotEmpty() }).isTrue()

        instrumentation.runOnMainSync { controller.switchChannel(channelTwo) }
        val switchingState = controller.state.value!!
        assertThat(switchingState.channel.id).isEqualTo(channelTwo.id)
        // Still the exact same ExoPlayer instance: one playback session, no duplicate audio.
        assertThat(onMain { controller.activePlayerForTesting() }).isSameInstanceAs(firstPlayer)

        awaitPlaying(channelTwo.name, timeoutMs = 60_000)
        val secondState = controller.state.value!!
        assertThat(secondState.error).isNull()
        assertThat(secondState.isPlaying).isTrue()
        assertThat(onMain { firstPlayer!!.currentMediaItem?.localConfiguration?.uri.toString() })
            .isEqualTo(channelTwo.streamUrl)

        instrumentation.runOnMainSync { controller.release() }
        assertThat(onMain { controller.activePlayerForTesting() }).isNull()
        assertThat(onMain { firstPlayer!!.isPlaying }).isFalse()
        assertThat(onMain { firstPlayer!!.mediaItemCount }).isEqualTo(0)
        assertThat(onMain { firstPlayer!!.playbackState }).isEqualTo(Player.STATE_IDLE)
    }

    private fun awaitPlaying(channelName: String, timeoutMs: Long) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val state = controller.state.value
            if (state != null && state.channel.name == channelName) {
                if (state.error != null) {
                    fail("Playback of $channelName failed with ${state.error}")
                }
                if (state.isPlaying) return
            }
            Thread.sleep(250)
        }
        val state = controller.state.value
        fail("Timed out waiting for $channelName to play. Last state: channel=${state?.channel?.name}, buffering=${state?.isBuffering}, playing=${state?.isPlaying}, error=${state?.error}, offline=${state?.isOffline}")
    }

    private fun <T> onMain(block: () -> T): T {
        val result = AtomicReference<T>()
        val error = AtomicReference<Throwable>()
        instrumentation.runOnMainSync {
            try {
                result.set(block())
            } catch (t: Throwable) {
                error.set(t)
            }
        }
        error.get()?.let { throw it }
        return result.get()
    }
}
