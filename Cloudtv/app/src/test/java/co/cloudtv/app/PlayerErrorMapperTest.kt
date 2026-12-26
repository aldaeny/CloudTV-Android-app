package co.cloudtv.app

import androidx.media3.common.PlaybackException
import com.google.common.truth.Truth.assertThat
import co.cloudtv.app.player.PlayerErrorKind
import org.junit.Test

/** Playback errors map to user-facing kinds; raw details never reach the UI. */
class PlayerErrorMapperTest {

    @Test
    fun `network failures map to network`() {
        assertThat(PlayerErrorKind.from(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED))
            .isEqualTo(PlayerErrorKind.NETWORK)
    }

    @Test
    fun `timeouts map to timeout`() {
        assertThat(PlayerErrorKind.from(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT))
            .isEqualTo(PlayerErrorKind.TIMEOUT)
        assertThat(PlayerErrorKind.from(PlaybackException.ERROR_CODE_TIMEOUT))
            .isEqualTo(PlayerErrorKind.TIMEOUT)
    }

    @Test
    fun `http and live window errors map to http`() {
        assertThat(PlayerErrorKind.from(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS))
            .isEqualTo(PlayerErrorKind.HTTP)
        assertThat(PlayerErrorKind.from(PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW))
            .isEqualTo(PlayerErrorKind.HTTP)
    }

    @Test
    fun `malformed playlists map to bad playlist`() {
        assertThat(PlayerErrorKind.from(PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED))
            .isEqualTo(PlayerErrorKind.BAD_PLAYLIST)
        assertThat(PlayerErrorKind.from(PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED))
            .isEqualTo(PlayerErrorKind.BAD_PLAYLIST)
    }

    @Test
    fun `codec problems map to unsupported codec`() {
        assertThat(PlayerErrorKind.from(PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED))
            .isEqualTo(PlayerErrorKind.UNSUPPORTED_CODEC)
        assertThat(PlayerErrorKind.from(PlaybackException.ERROR_CODE_DECODING_FAILED))
            .isEqualTo(PlayerErrorKind.UNSUPPORTED_CODEC)
    }

    @Test
    fun `unknown codes fall back to unknown without crashing`() {
        assertThat(PlayerErrorKind.from(-999)).isEqualTo(PlayerErrorKind.UNKNOWN)
        assertThat(PlayerErrorKind.from(PlaybackException.ERROR_CODE_UNSPECIFIED))
            .isEqualTo(PlayerErrorKind.UNKNOWN)
    }
}
