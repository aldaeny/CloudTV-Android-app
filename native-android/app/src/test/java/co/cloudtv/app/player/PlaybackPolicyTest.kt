package co.cloudtv.app.player

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PlaybackPolicyTest {

    @Test
    fun `offline wins over every other failure classification`() {
        assertThat(classifyPlaybackError(online = false, httpAccessError = false, ioFailure = false))
            .isEqualTo(PlaybackError.Offline)
        assertThat(classifyPlaybackError(online = false, httpAccessError = true, ioFailure = true))
            .isEqualTo(PlaybackError.Offline)
    }

    @Test
    fun `http access failures request a refreshed stream link`() {
        assertThat(classifyPlaybackError(online = true, httpAccessError = true, ioFailure = false))
            .isEqualTo(PlaybackError.SessionExpired)
    }

    @Test
    fun `io failures while online map to connection interrupted`() {
        assertThat(classifyPlaybackError(online = true, httpAccessError = false, ioFailure = true))
            .isEqualTo(PlaybackError.Network)
    }

    @Test
    fun `everything else is unknown playback problem`() {
        assertThat(classifyPlaybackError(online = true, httpAccessError = false, ioFailure = false))
            .isEqualTo(PlaybackError.Unknown)
    }

    @Test
    fun `automatic retries are bounded to two attempts`() {
        assertThat(PlayerController.MAX_AUTO_RETRIES).isEqualTo(2)
        assertThat(PlaybackError.values().toList()).contains(PlaybackError.Ended)
        assertThat(ResizeMode.values().toList()).containsExactly(ResizeMode.FIT, ResizeMode.FILL).inOrder()
    }
}
