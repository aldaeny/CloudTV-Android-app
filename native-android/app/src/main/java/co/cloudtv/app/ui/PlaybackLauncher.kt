package co.cloudtv.app.ui

import android.content.Context
import co.cloudtv.app.data.LiveChannel
import co.cloudtv.app.player.PlayerActivity

fun launchLive(
    context: Context,
    channel: LiveChannel,
    streamUrlOverride: String? = null,
    isReplay: Boolean = false,
) {
    context.startActivity(PlayerActivity.intent(context, channel, streamUrlOverride, isReplay))
}
