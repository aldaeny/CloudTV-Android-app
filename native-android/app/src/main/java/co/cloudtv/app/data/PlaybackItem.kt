package co.cloudtv.app.data

import kotlinx.serialization.Serializable

/** Everything the player needs to start playback for one live channel, movie or episode. */
@Serializable
data class PlaybackItem(
    val type: String,
    val id: String,
    val title: String,
    val parentTitle: String = "",
    val image: String = "",
    val containerExtension: String = "mp4",
    val seriesId: String = "",
    val season: Int = 0,
    val episodeNum: Int = 0,
    val epgChannelId: String = "",
    val tvArchive: Boolean = false,
    val tvArchiveDuration: Int = 0,
    val streamUrlOverride: String? = null,
    val isCatchup: Boolean = false,
) {
    companion object {
        const val TYPE_LIVE = "live"
        const val TYPE_MOVIE = "movie"
        const val TYPE_EPISODE = "episode"

        fun live(channel: LiveChannel) = PlaybackItem(
            type = TYPE_LIVE,
            id = channel.id,
            title = channel.name,
            image = channel.icon,
            epgChannelId = channel.epgChannelId,
            tvArchive = channel.tvArchive,
            tvArchiveDuration = channel.tvArchiveDuration,
        )

        fun movie(movie: Movie) = PlaybackItem(
            type = TYPE_MOVIE,
            id = movie.id,
            title = movie.name,
            image = movie.icon,
            containerExtension = movie.containerExtension,
        )

        fun episode(series: Series, episode: Episode) = PlaybackItem(
            type = TYPE_EPISODE,
            id = episode.id,
            title = series.name,
            parentTitle = episode.title,
            image = episode.thumbnail.ifEmpty { series.cover },
            containerExtension = episode.containerExtension,
            seriesId = series.id,
            season = episode.season,
            episodeNum = episode.episodeNum,
        )
    }
}
