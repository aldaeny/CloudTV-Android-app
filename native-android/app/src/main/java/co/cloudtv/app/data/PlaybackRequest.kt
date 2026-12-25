package co.cloudtv.app.data

import kotlinx.serialization.Serializable

/** Playback request passed from the UI to the full-screen live player. */
@Serializable
data class PlaybackRequest(
    val channel: LiveChannel,
    val streamUrlOverride: String? = null,
    val isReplay: Boolean = false,
)
