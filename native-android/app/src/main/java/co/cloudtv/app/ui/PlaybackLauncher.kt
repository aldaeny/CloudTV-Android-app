package co.cloudtv.app.ui

import android.content.Context
import co.cloudtv.app.data.Channel
import co.cloudtv.app.player.PlayerActivity

fun launchLive(
    context: Context,
    channel: Channel,
    streamUrlOverride: String? = null,
    qaLandscape: Boolean = false,
    keepControls: Boolean = false,
) {
    context.startActivity(
        PlayerActivity.intent(
            context = context,
            channelId = channel.id,
            streamUrlOverride = streamUrlOverride,
            qaLandscape = qaLandscape,
            keepControls = keepControls,
        )
    )
}
