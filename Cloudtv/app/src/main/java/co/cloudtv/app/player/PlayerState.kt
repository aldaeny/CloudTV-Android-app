package co.cloudtv.app.player

import androidx.annotation.StringRes
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import co.cloudtv.app.R
import co.cloudtv.app.data.model.Channel
import co.cloudtv.app.data.model.StreamInfo

enum class PlaybackStatus { IDLE, LOADING, BUFFERING, READY, ERROR }

enum class DisplayMode(@StringRes val labelRes: Int) {
    FIT(R.string.mode_fit),
    FILL(R.string.mode_fill),
    ZOOM(R.string.mode_zoom);
}

/** Mapped, user-facing playback errors. Raw stack traces are never shown to the user. */
enum class PlayerErrorKind(@StringRes val messageRes: Int) {
    NETWORK(R.string.error_playback),
    TIMEOUT(R.string.error_playback),
    BAD_PLAYLIST(R.string.error_playback),
    HTTP(R.string.error_playback),
    UNSUPPORTED_CODEC(R.string.error_playback),
    UNAVAILABLE(R.string.error_playback),
    UNKNOWN(R.string.error_playback);

    companion object {
        fun from(errorCode: Int): PlayerErrorKind = when (errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            -> NETWORK

            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_TIMEOUT,
            -> TIMEOUT

            PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW,
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            PlaybackException.ERROR_CODE_IO_HTTP_NO_DATA,
            -> HTTP

            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED,
            PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
            -> UNAVAILABLE

            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_EXOPLAYER_NO_SUITABLE_RENDERER,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_EXOPLAYER_NO_SUITABLE_RENDERER,
            -> BAD_PLAYLIST

            PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            -> UNSUPPORTED_CODEC

            else -> UNKNOWN
        }
    }
}

data class PlayerUiState(
    val channel: Channel? = null,
    val status: PlaybackStatus = PlaybackStatus.IDLE,
    val errorKind: PlayerErrorKind? = null,
    val streamInfo: StreamInfo? = null,
    val displayMode: DisplayMode = DisplayMode.FIT,
    val isPlaying: Boolean = false,
)

/**
 * A selectable track shown in the track selector. [group] is null only for the
 * "automatic" option, which clears overrides. Options are built only from tracks the
 * player actually reports — nothing is invented.
 */
data class TrackOption(
    @C.TrackType val trackType: Int,
    val id: String,
    val name: String,
    val isSelected: Boolean,
    val group: androidx.media3.common.Tracks.Group?,
    val trackIndex: Int,
)
