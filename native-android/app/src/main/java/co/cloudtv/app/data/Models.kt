package co.cloudtv.app.data

import kotlinx.serialization.Serializable

// ---------- Persisted app state ----------

@Serializable
data class Account(
    val id: String,
    val name: String,
    val host: String,
    val username: String,
    val createdAt: Long = 0L,
)

@Serializable
data class UserInfo(
    val auth: Boolean = false,
    val status: String = "",
    val expDate: Long? = null,
    val maxConnections: Int = 1,
    val allowedFormats: List<String> = emptyList(),
    val message: String = "",
    val username: String = "",
) {
    val isExpired: Boolean
        get() {
            val exp = expDate ?: return false
            return exp > 0 && exp * 1000L < System.currentTimeMillis()
        }

    val expiresSoon: Boolean
        get() {
            val exp = expDate ?: return false
            if (exp <= 0) return false
            val now = System.currentTimeMillis()
            val end = exp * 1000L
            return end >= now && end - now <= 7L * 24 * 60 * 60 * 1000
        }
}

@Serializable
data class ServerInfo(
    val url: String = "",
    val port: String = "",
    val timezone: String = "",
    val httpsPort: String = "",
)

@Serializable
data class AccountProfile(
    val user: UserInfo = UserInfo(),
    val server: ServerInfo = ServerInfo(),
    val activeBaseUrl: String = "",
)

@Serializable
enum class TitleLayout { WIDE_ROWS, COMPACT_CARDS, POSTER_GRID }

@Serializable
enum class ChannelLayout { LIST, GRID }

@Serializable
enum class ThemeMode { SYSTEM, DARK, LIGHT }

@Serializable
data class AppSettings(
    val activeAccountId: String? = null,
    val titleLayout: TitleLayout = TitleLayout.WIDE_ROWS,
    val channelLayout: ChannelLayout = ChannelLayout.LIST,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val showPosterTitles: Boolean = true,
    val posterShadow: Boolean = true,
    val metadataEnabled: Boolean = true,
    val epgEnabled: Boolean = true,
    val batterySaver: Boolean = false,
    val autoplayNextEpisode: Boolean = true,
    val backgroundAudio: Boolean = false,
    val pipEnabled: Boolean = true,
    val pinEnabled: Boolean = false,
    val pinLockOnBackground: Boolean = true,
    val language: String = "en",
    // Optional services (hidden until configured)
    val providerCodeUrl: String = "",
    val providerCode: String = "",
    val relayUrl: String = "",
    val relayCode: String = "",
    val relayConsent: Boolean = false,
    val relayEnabledAccounts: List<String> = emptyList(),
    val footballApiUrl: String = "",
    val footballApiKey: String = "",
    val footballLeagueId: String = "",
    val footballSeason: String = "",
    val tmdbApiKey: String = "",
    val mdblistApiKey: String = "",
    val backupUrl: String = "",
    val backupApiKey: String = "",
    val xmltvUrl: String = "",
    // Plus fallback (used only when Play Billing products cannot be loaded)
    val plusLocalTrialStart: Long? = null,
    val prefillHost: String = "",
) {
    val localTrialActive: Boolean
        get() {
            val start = plusLocalTrialStart ?: return false
            return System.currentTimeMillis() - start < 7L * 24 * 60 * 60 * 1000
        }

    val localTrialExpired: Boolean
        get() {
            val start = plusLocalTrialStart ?: return false
            return !localTrialActive
        }
}

// ---------- Xtream content ----------

@Serializable
data class Category(
    val id: String,
    val name: String,
    val parentId: String = "",
)

@Serializable
data class LiveChannel(
    val id: String,
    val name: String,
    val icon: String = "",
    val categoryId: String = "",
    val epgChannelId: String = "",
    val tvArchive: Boolean = false,
    val tvArchiveDuration: Int = 0,
    val added: Long = 0L,
)

@Serializable
data class Movie(
    val id: String,
    val name: String,
    val icon: String = "",
    val categoryId: String = "",
    val containerExtension: String = "mp4",
    val rating: String = "",
    val year: String = "",
    val genre: String = "",
    val added: Long = 0L,
    val plot: String = "",
    val cast: String = "",
    val director: String = "",
    val duration: String = "",
    val youtubeTrailer: String = "",
    val backdrop: String = "",
    val added: Long = 0L,
    val extraRating: String = "",
)

@Serializable
data class Series(
    val id: String,
    val name: String,
    val cover: String = "",
    val backdrop: String = "",
    val categoryId: String = "",
    val plot: String = "",
    val cast: String = "",
    val director: String = "",
    val genre: String = "",
    val releaseDate: String = "",
    val rating: String = "",
    val episodeRunTime: String = "",
    val added: Long = 0L,
    val extraRating: String = "",
)

@Serializable
data class Episode(
    val id: String,
    val title: String,
    val season: Int,
    val episodeNum: Int,
    val containerExtension: String = "mp4",
    val thumbnail: String = "",
    val plot: String = "",
    val duration: String = "",
    val rating: String = "",
    val added: Long = 0L,
)

@Serializable
data class SeasonEpisodes(
    val season: Int,
    val name: String = "",
    val episodes: List<Episode> = emptyList(),
)

@Serializable
data class SeriesDetail(
    val series: Series,
    val seasons: List<SeasonEpisodes> = emptyList(),
) {
    val allEpisodes: List<Episode> get() = seasons.sortedBy { it.season }.flatMap { it.episodes.sortedBy { ep -> ep.episodeNum } }
}

@Serializable
data class LibraryCache(
    val fetchedAt: Long = 0L,
    val liveCategories: List<Category> = emptyList(),
    val liveChannels: List<LiveChannel> = emptyList(),
    val vodCategories: List<Category> = emptyList(),
    val movies: List<Movie> = emptyList(),
    val seriesCategories: List<Category> = emptyList(),
    val series: List<Series> = emptyList(),
) {
    val isEmpty: Boolean
        get() = liveChannels.isEmpty() && movies.isEmpty() && series.isEmpty()

    companion object {
        const val MAX_AGE_MS = 6L * 60 * 60 * 1000
    }
}

// ---------- Per-account user data ----------

@Serializable
data class FavoriteItem(
    val type: String,
    val id: String,
    val title: String,
    val image: String = "",
    val addedAt: Long = 0L,
)

@Serializable
data class HistoryEntry(
    val type: String,
    val id: String,
    val seriesId: String = "",
    val season: Int = 0,
    val episodeNum: Int = 0,
    val title: String,
    val parentTitle: String = "",
    val image: String = "",
    val containerExtension: String = "mp4",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val watched: Boolean = false,
    val updatedAt: Long = 0L,
) {
    val progress: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    val key: String
        get() = when (type) {
            TYPE_EPISODE -> "series:$seriesId"
            else -> "$type:$id"
        }

    companion object {
        const val TYPE_LIVE = "live"
        const val TYPE_MOVIE = "movie"
        const val TYPE_EPISODE = "episode"
    }
}

@Serializable
data class UserPrefs(
    val favorites: List<FavoriteItem> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val watchedEpisodes: List<String> = emptyList(),
    val hiddenCategories: List<String> = emptyList(),
    val categoryOrder: Map<String, List<String>> = emptyMap(),
)

// ---------- Downloads ----------

@Serializable
data class DownloadRecord(
    val id: String,
    val accountId: String,
    val type: String,
    val movieId: String = "",
    val seriesId: String = "",
    val season: Int = 0,
    val episodeNum: Int = 0,
    val title: String,
    val parentTitle: String = "",
    val image: String = "",
    val url: String = "",
    val containerExtension: String = "mp4",
    val status: String = STATUS_QUEUED,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val filePath: String = "",
    val error: String = "",
    val addedAt: Long = 0L,
) {
    val progress: Float
        get() = if (totalBytes > 0) (bytesDownloaded.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f

    companion object {
        const val STATUS_QUEUED = "queued"
        const val STATUS_DOWNLOADING = "downloading"
        const val STATUS_PAUSED = "paused"
        const val STATUS_COMPLETED = "completed"
        const val STATUS_FAILED = "failed"
    }
}

@Serializable
data class AppBackup(
    val version: Int = 1,
    val exportedAt: Long = 0L,
    val accounts: List<Account> = emptyList(),
    val prefs: Map<String, UserPrefs> = emptyMap(),
    val settings: BackupSettings = BackupSettings(),
)

@Serializable
data class BackupSettings(
    val titleLayout: TitleLayout = TitleLayout.WIDE_ROWS,
    val channelLayout: ChannelLayout = ChannelLayout.LIST,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val showPosterTitles: Boolean = true,
    val posterShadow: Boolean = true,
    val metadataEnabled: Boolean = true,
    val epgEnabled: Boolean = true,
    val batterySaver: Boolean = false,
    val autoplayNextEpisode: Boolean = true,
    val backgroundAudio: Boolean = false,
    val pipEnabled: Boolean = true,
    val xmltvUrl: String = "",
)

@Serializable
data class EpgProgramme(
    val title: String,
    val description: String = "",
    val startMs: Long,
    val stopMs: Long,
    val hasArchive: Boolean = false,
) {
    val durationMinutes: Int
        get() = ((stopMs - startMs) / 60000L).toInt().coerceAtLeast(1)

    fun isOnNow(now: Long = System.currentTimeMillis()): Boolean = now in startMs until stopMs

    fun isEnded(now: Long = System.currentTimeMillis()): Boolean = stopMs <= now

    fun progress(now: Long = System.currentTimeMillis()): Float {
        if (stopMs <= startMs) return 0f
        return ((now - startMs).toFloat() / (stopMs - startMs).toFloat()).coerceIn(0f, 1f)
    }
}

@Serializable
data class XmltvChannel(val id: String, val name: String = "", val icon: String = "")

@Serializable
data class XmltvData(
    val fetchedAt: Long = 0L,
    val programmesByChannel: Map<String, List<EpgProgramme>> = emptyMap(),
)

@Serializable
data class ExtraMetadata(
    val overview: String = "",
    val cast: String = "",
    val director: String = "",
    val runtime: String = "",
    val genres: String = "",
    val rating: String = "",
    val poster: String = "",
    val backdrop: String = "",
    val trailer: String = "",
    val mdblistScore: String = "",
)

@Serializable
data class ProviderCodeProfile(
    val providerName: String = "",
    val host: String = "",
    val message: String = "",
    val plusIncluded: Boolean = false,
)

@Serializable
data class FootballTeam(val name: String, val logo: String = "")

@Serializable
data class FootballFixture(
    val id: String,
    val dateMs: Long,
    val statusShort: String,
    val statusLong: String,
    val elapsed: Int? = null,
    val league: String = "",
    val leagueLogo: String = "",
    val home: FootballTeam = FootballTeam(""),
    val away: FootballTeam = FootballTeam(""),
    val homeGoals: Int? = null,
    val awayGoals: Int? = null,
    val venue: String = "",
) {
    val isLive: Boolean get() = statusShort in setOf("1H", "HT", "2H", "ET", "BT", "P", "LIVE", "INT")
    val isFinished: Boolean get() = statusShort in setOf("FT", "AET", "PEN")
    val isUpcoming: Boolean get() = statusShort in setOf("TBD", "NS")
}

@Serializable
data class FootballStandingRow(
    val rank: Int,
    val teamName: String,
    val teamLogo: String = "",
    val played: Int = 0,
    val wins: Int = 0,
    val draws: Int = 0,
    val losses: Int = 0,
    val goalsDiff: Int = 0,
    val points: Int = 0,
)

@Serializable
data class FootballLeagueStandings(val leagueName: String = "", val rows: List<FootballStandingRow> = emptyList())
