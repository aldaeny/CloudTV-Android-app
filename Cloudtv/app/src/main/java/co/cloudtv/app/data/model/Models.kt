package co.cloudtv.app.data.model

/**
 * Core Live TV model. The catalog ships exactly the user-supplied channels; nothing is
 * invented, and there is no VOD or EPG data anywhere in the app.
 */
data class Channel(
    val id: String,
    val name: String,
    val category: String,
    val streamUrl: String,
    val logoAsset: String? = null,
)

data class Category(
    val id: String,
    val title: String,
    val channels: List<Channel>,
) {
    val channelCount: Int get() = channels.size
}
