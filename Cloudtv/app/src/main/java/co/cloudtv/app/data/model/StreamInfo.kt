package co.cloudtv.app.data.model

data class StreamInfo(
    val videoWidth: Int?,
    val videoHeight: Int?,
    val fps: Float?,
    val videoCodec: String?,
    val audioCodec: String?,
    val audioLanguage: String?,
) {
    val resolutionText: String?
        get() = if (videoWidth != null && videoHeight != null) "${videoWidth}×$videoHeight" else null

    val fpsText: String?
        get() = fps?.let { "${it.toInt()}fps" }
}
