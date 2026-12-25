package co.cloudtv.app.ui

import android.content.Context
import co.cloudtv.app.data.HistoryEntry
import co.cloudtv.app.data.LiveChannel
import co.cloudtv.app.data.PlaybackItem
import co.cloudtv.app.player.PlayerActivity

fun historyToPlaybackItem(entry: HistoryEntry): PlaybackItem = PlaybackItem(
    type = entry.type,
    id = entry.id,
    title = entry.title,
    parentTitle = entry.parentTitle,
    image = entry.image,
    containerExtension = entry.containerExtension,
    seriesId = entry.seriesId,
    season = entry.season,
    episodeNum = entry.episodeNum,
)

fun launchPlayback(
    context: Context,
    item: PlaybackItem,
    channel: LiveChannel? = null,
    nextEpisodes: List<PlaybackItem> = emptyList(),
    localPath: String? = null,
) {
    context.startActivity(PlayerActivity.intent(context, item, nextEpisodes, localPath, channel))
}
