package co.cloudtv.app.player

import androidx.annotation.StringRes
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import co.cloudtv.app.R
import co.cloudtv.app.data.model.Channel
import co.cloudtv.app.data.model.StreamInfo
import kotlin.math.pow

enum class PlaybackStatus { IDLE, LOADING, BUFFERING, READY, ERROR }

enum class DisplayMode(@StringRes val labelRes: Int) {
    FIT(R.string.mode_fit),
    FILL(R.string.mode_fill),
    ZOOM(R.string.mode_zoom);
}

/** Mapped, user-facing playback errors. Raw stack traces are never shown to the user. */
enum class PlayerErrorKind(@StringRes val messageRes: Int) {
    NETWORK(R.string.error_network),
    TIMEOUT(R.string.error_timeout),
    BAD_PLAYLIST(R.string.error_bad_stream),
    HTTP(R.string.error_unavailable),
    UNSUPPORTED_CODEC(R.string.error_codec),
    UNAVAILABLE(R.string.error_unavailable),
    UNKNOWN(R.string.error_playback);

    companion object {
        /** Kinds worth an automatic, bounded recovery attempt. */
        val TRANSIENT: Set<PlayerErrorKind> = setOf(NETWORK, TIMEOUT)

        fun from(errorCode: Int): PlayerErrorKind = when (errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            -> NETWORK

            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_TIMEOUT,
            -> TIMEOUT

            PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW,
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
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
    val displayMode: DisplayMode = DisplayMode.ZOOM,
    val isPlaying: Boolean = false,
    val autoRetrying: Boolean = false,
    /** True once the video renderer has produced its first frame for the current channel. */
    val hasVideoFrame: Boolean = false,
)

/**
 * Bounded, lifecycle-aware recovery policy (pure logic, unit-tested).
 *
 * Rationale for the values: live TV users wait, so the first automatic attempt
 * comes after 2 s and backs off by ×2.5 per attempt (2 s → 5 s → 12.5 s, capped
 * at 8 s so a stuck UI never waits longer than that between attempts). Only
 * transient error kinds are retried; permanent kinds (bad playlist, unsupported
 * codec, unavailable source) surface immediately with their own message. The
 * counter resets after successful playback, and leaving the player cancels
 * everything.
 */
data class RetryPolicy(
    val maxAutoRetries: Int = 2,
    val baseDelayMs: Long = 2_000,
    val backoffFactor: Double = 2.5,
    val maxDelayMs: Long = 8_000,
) {
    fun shouldAutoRetry(kind: PlayerErrorKind, attempt: Int): Boolean =
        kind in PlayerErrorKind.TRANSIENT && attempt < maxAutoRetries

    fun delayMs(attempt: Int): Long {
        val raw = baseDelayMs * backoffFactor.pow(attempt.coerceAtLeast(0))
        return raw.toLong().coerceIn(0, maxDelayMs)
    }
}

/**
 * A selectable track shown in the track selector. [group] is null only for the
 * "automatic" option, which clears overrides. Options are built only from tracks the
 * player actually reports — nothing is invented.
 */
data class TrackOption(
    val trackType: Int,
    val id: String,
    val name: String,
    val isSelected: Boolean,
    val group: androidx.media3.common.Tracks.Group?,
    val trackIndex: Int,
)
