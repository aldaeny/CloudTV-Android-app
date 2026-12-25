package co.cloudtv.app.player

import co.cloudtv.app.data.Channel

enum class ResizeMode { FIT, FILL }

data class QualityOption(
    val id: String,
    val label: String,
    val groupIndex: Int? = null,
    val trackIndex: Int? = null,
    val height: Int = 0,
    val bitrate: Int = 0,
) {
    companion object {
        const val AUTO_ID = "auto"
        val Auto = QualityOption(id = AUTO_ID, label = "Auto")
    }
}

data class AudioTrackOption(
    val id: String,
    val label: String,
    val groupIndex: Int,
    val trackIndex: Int,
)

data class TextTrackOption(
    val id: String,
    val label: String,
    val groupIndex: Int,
    val trackIndex: Int,
)

sealed interface PlaybackError {
    data object Offline : PlaybackError
    data object Network : PlaybackError
    data object SessionExpired : PlaybackError
    data object Unavailable : PlaybackError
    data object Ended : PlaybackError
    data object Unknown : PlaybackError
}

/**
 * Maps a playback failure onto the small set of user-facing states. Kept pure so offline,
 * expired-link and generic network failures are covered by JVM tests.
 */
internal fun classifyPlaybackError(
    online: Boolean,
    httpAccessError: Boolean,
    ioFailure: Boolean,
): PlaybackError = when {
    !online -> PlaybackError.Offline
    httpAccessError -> PlaybackError.SessionExpired
    ioFailure -> PlaybackError.Network
    else -> PlaybackError.Unknown
}

data class PlayerUiState(
    val channel: Channel,
    val resizeMode: ResizeMode = ResizeMode.FIT,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val isSlowBuffering: Boolean = false,
    val isLive: Boolean = true,
    val isOffline: Boolean = false,
    val isSuspended: Boolean = false,
    val error: PlaybackError? = null,
    val retryAttempt: Int = 0,
    val maxAutoRetries: Int = 2,
    val videoQualities: List<QualityOption> = listOf(QualityOption.Auto),
    val selectedQualityId: String = QualityOption.AUTO_ID,
    val audioTracks: List<AudioTrackOption> = emptyList(),
    val selectedAudioId: String? = null,
    val textTracks: List<TextTrackOption> = emptyList(),
    val selectedTextId: String? = null,
)
