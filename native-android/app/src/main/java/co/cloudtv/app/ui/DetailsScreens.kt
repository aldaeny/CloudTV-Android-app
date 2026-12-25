package co.cloudtv.app.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import co.cloudtv.app.R
import co.cloudtv.app.data.CatalogPolicy
import co.cloudtv.app.data.DownloadRecord
import co.cloudtv.app.data.Episode
import co.cloudtv.app.data.HistoryEntry
import co.cloudtv.app.data.Movie
import co.cloudtv.app.data.PlaybackItem
import co.cloudtv.app.data.SeasonEpisodes
import co.cloudtv.app.data.Series
import co.cloudtv.app.data.SeriesDetail
import co.cloudtv.app.ui.theme.AccentOrange
import co.cloudtv.app.ui.theme.SoftText
import co.cloudtv.app.util.formatClock
import co.cloudtv.app.util.formatXtreamDuration

@Composable
fun MovieDetailsScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    movie: Movie,
    onBack: () -> Unit,
    onOpenPlus: () -> Unit = {},
) {
    val context = LocalContext.current
    var detail by remember { mutableStateOf(movie) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(movie.id, reloadKey) {
        loading = true
        error = null
        viewModel.loadMovieDetail(movie).onSuccess { detail = it }.onFailure { error = it.message }
        loading = false
    }

    val favorite = state.prefs.favorites.any { it.type == PlaybackItem.TYPE_MOVIE && it.id == detail.id }
    val history = state.prefs.history.firstOrNull { it.type == HistoryEntry.TYPE_MOVIE && it.id == detail.id }
    val resumeMs = if (history != null && !history.watched) CatalogPolicy.resumePositionMs(history.positionMs, history.durationMs) else null
    val download = state.downloads.firstOrNull { it.type == PlaybackItem.TYPE_MOVIE && it.movieId == detail.id && it.status != DownloadRecord.STATUS_FAILED }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(
            title = detail.name,
            onBack = onBack,
            actions = {
                IconButton(onClick = { viewModel.toggleFavorite(PlaybackItem.TYPE_MOVIE, detail.id, detail.name, detail.icon) }) {
                    Icon(
                        if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = stringResource(if (favorite) R.string.details_favourite_remove else R.string.details_favourite_add),
                        tint = if (favorite) AccentOrange else MaterialTheme.colorScheme.onBackground,
                    )
                }
                IconButton(onClick = {
                    when {
                        download?.status == DownloadRecord.STATUS_COMPLETED -> Toast.makeText(context, context.getString(R.string.details_downloaded), Toast.LENGTH_SHORT).show()
                        download != null -> Toast.makeText(context, context.getString(R.string.details_downloading), Toast.LENGTH_SHORT).show()
                        !state.plusActive -> {
                            Toast.makeText(context, context.getString(R.string.plus_requires_message, context.getString(R.string.details_download)), Toast.LENGTH_SHORT).show()
                            onOpenPlus()
                        }
                        else -> viewModel.downloadMovie(detail).fold(
                            onSuccess = { Toast.makeText(context, context.getString(R.string.downloads_started), Toast.LENGTH_SHORT).show() },
                            onFailure = { Toast.makeText(context, it.message ?: context.getString(R.string.unknown_error), Toast.LENGTH_SHORT).show() },
                        )
                    }
                }) {
                    Icon(
                        Icons.Default.Download,
                        contentDescription = stringResource(R.string.details_download),
                        tint = if (download != null) AccentOrange else MaterialTheme.colorScheme.onBackground,
                    )
                }
            },
        )
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            val backdrop = detail.backdrop.ifBlank { detail.icon }
            Box(modifier = Modifier.fillMaxWidth().height(210.dp)) {
                if (backdrop.isNotBlank()) {
                    AsyncImage(
                        model = backdrop,
                        contentDescription = detail.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant))
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.background))),
                )
            }
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(detail.name, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)
                Spacer(Modifier.height(6.dp))
                val metaParts = buildList {
                    if (detail.year.isNotBlank()) add(detail.year)
                    val runtime = formatXtreamDuration(detail.duration)
                    if (runtime.isNotBlank()) add(runtime)
                    if (detail.rating.isNotBlank()) add("★ ${detail.rating}")
                    if (detail.extraRating.isNotBlank()) add("MDB ${detail.extraRating}")
                }
                if (metaParts.isNotEmpty()) {
                    Text(metaParts.joinToString(" · "), color = AccentOrange, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                if (detail.genre.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(detail.genre, color = SoftText, fontSize = 13.sp)
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { launchPlayback(context, PlaybackItem.movie(detail)) },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentOrange, contentColor = Color(0xFF1D0F02)),
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (resumeMs != null) "${stringResource(R.string.details_resume)} · ${formatClock(resumeMs)}" else stringResource(R.string.details_play),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (detail.youtubeTrailer.isNotBlank()) {
                        OutlinedButton(
                            onClick = { openTrailer(context, detail.youtubeTrailer) },
                            modifier = Modifier.height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text(stringResource(R.string.details_trailer), color = MaterialTheme.colorScheme.onBackground)
                        }
                    }
                }
                if (loading) {
                    Row(modifier = Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = AccentOrange, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.loading), color = SoftText, fontSize = 12.sp)
                    }
                }
                if (error != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surface).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.details_error), color = SoftText, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { reloadKey++ }) { Text(stringResource(R.string.action_retry), color = AccentOrange) }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.details_about), color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    detail.plot.ifBlank { stringResource(R.string.details_plot_missing) },
                    color = SoftText,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
                Spacer(Modifier.height(14.dp))
                LabeledValue(stringResource(R.string.details_cast), detail.cast)
                LabeledValue(stringResource(R.string.details_director), detail.director)
                LabeledValue(stringResource(R.string.details_genre), detail.genre)
                LabeledValue(stringResource(R.string.details_year), detail.year)
                LabeledValue(stringResource(R.string.details_runtime), formatXtreamDuration(detail.duration))
                LabeledValue(stringResource(R.string.details_rating), listOf(detail.rating, detail.extraRating).filter { it.isNotBlank() }.joinToString(" · "))
            }
        }
    }
}

private fun openTrailer(context: android.content.Context, raw: String) {
    val url = when {
        raw.startsWith("http://") || raw.startsWith("https://") -> raw
        else -> "https://www.youtube.com/watch?v=$raw"
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
        Toast.makeText(context, url, Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun SeriesDetailsScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    series: Series,
    onBack: () -> Unit,
    onOpenPlus: () -> Unit = {},
) {
    val context = LocalContext.current
    var detail by remember { mutableStateOf<SeriesDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }
    var selectedSeason by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(series.id, reloadKey) {
        loading = true
        error = null
        viewModel.loadSeriesDetail(series).onSuccess {
            detail = it
            if (selectedSeason == null) selectedSeason = it.seasons.firstOrNull { season -> season.episodes.isNotEmpty() }?.season
        }.onFailure { error = it.message }
        loading = false
    }

    val shown = detail?.series ?: series
    val favorite = state.prefs.favorites.any { it.type == CatalogPolicy.CATEGORY_SERIES && it.id == shown.id }
    val allEpisodes = detail?.allEpisodes.orEmpty()
    val resumeEntry = state.prefs.history.firstOrNull {
        it.type == HistoryEntry.TYPE_EPISODE && it.seriesId == shown.id && !it.watched && it.positionMs > 0L
    }
    val nextEpisode = detail?.let { d ->
        d.allEpisodes.firstOrNull { !state.prefs.watchedEpisodes.contains("${shown.id}:${it.id}") } ?: d.allEpisodes.firstOrNull()
    }
    val resumeEpisode = resumeEntry?.let { entry -> allEpisodes.firstOrNull { it.id == entry.id } }
    val seasons: List<SeasonEpisodes> = detail?.seasons.orEmpty()
    val activeSeason = seasons.firstOrNull { it.season == selectedSeason } ?: seasons.firstOrNull { it.episodes.isNotEmpty() }

    val playEpisode: (Episode, Boolean) -> Unit = { episode, fromStart ->
        val index = allEpisodes.indexOfFirst { it.id == episode.id }
        val next = if (index >= 0) allEpisodes.drop(index + 1).map { PlaybackItem.episode(shown, it) } else emptyList()
        val item = PlaybackItem.episode(shown, episode)
        if (fromStart) {
            state.prefs.history.firstOrNull { it.type == HistoryEntry.TYPE_EPISODE && it.seriesId == shown.id }?.let { }
        }
        launchPlayback(context, item, nextEpisodes = next)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(
            title = shown.name,
            onBack = onBack,
            actions = {
                IconButton(onClick = { viewModel.toggleFavorite(CatalogPolicy.CATEGORY_SERIES, shown.id, shown.name, shown.cover) }) {
                    Icon(
                        if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = stringResource(if (favorite) R.string.details_favourite_remove else R.string.details_favourite_add),
                        tint = if (favorite) AccentOrange else MaterialTheme.colorScheme.onBackground,
                    )
                }
            },
        )
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Column {
                    val backdrop = shown.backdrop.ifBlank { shown.cover }
                    Box(modifier = Modifier.fillMaxWidth().height(190.dp)) {
                        if (backdrop.isNotBlank()) {
                            AsyncImage(model = backdrop, contentDescription = shown.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant))
                        }
                        Box(
                            modifier = Modifier.fillMaxSize().background(
                                Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.background))
                            )
                        )
                    }
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text(shown.name, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)
                        val metaParts = buildList {
                            if (shown.releaseDate.isNotBlank()) add(shown.releaseDate)
                            if (shown.rating.isNotBlank()) add("★ ${shown.rating}")
                            if (shown.extraRating.isNotBlank()) add("MDB ${shown.extraRating}")
                        }
                        if (metaParts.isNotEmpty()) {
                            Text(metaParts.joinToString(" · "), color = AccentOrange, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
                        }
                        if (shown.genre.isNotBlank()) {
                            Text(shown.genre, color = SoftText, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                        Spacer(Modifier.height(12.dp))
                        val target = resumeEpisode ?: nextEpisode
                        if (target != null) {
                            Button(
                                onClick = { playEpisode(target, false) },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AccentOrange, contentColor = Color(0xFF1D0F02)),
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (resumeEpisode != null) stringResource(R.string.details_resume_episode, resumeEpisode.season, resumeEpisode.episodeNum)
                                    else stringResource(R.string.details_play_next),
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        if (loading) {
                            Row(modifier = Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(color = AccentOrange, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.loading), color = SoftText, fontSize = 12.sp)
                            }
                        }
                        if (error != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surface).padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(stringResource(R.string.details_error), color = SoftText, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                TextButton(onClick = { reloadKey++ }) { Text(stringResource(R.string.action_retry), color = AccentOrange) }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(stringResource(R.string.details_about), color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(shown.plot.ifBlank { stringResource(R.string.details_plot_missing) }, color = SoftText, fontSize = 14.sp, lineHeight = 20.sp)
                        Spacer(Modifier.height(10.dp))
                        LabeledValue(stringResource(R.string.details_cast), shown.cast)
                        LabeledValue(stringResource(R.string.details_director), shown.director)
                        LabeledValue(stringResource(R.string.details_genre), shown.genre)
                        if (seasons.isNotEmpty()) {
                            Spacer(Modifier.height(14.dp))
                            Text(stringResource(R.string.details_seasons), color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                for (season in seasons) {
                                    FilterPill(
                                        text = season.name.ifBlank { stringResource(R.string.details_season, season.season) },
                                        selected = season.season == activeSeason?.season,
                                        onClick = { selectedSeason = season.season },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (activeSeason != null) {
                item {
                    Text(
                        stringResource(R.string.details_episodes),
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
                items(activeSeason.episodes, key = { it.id }) { episode ->
                    val watched = state.prefs.watchedEpisodes.contains("${shown.id}:${episode.id}")
                    val history = state.prefs.history.firstOrNull { it.type == HistoryEntry.TYPE_EPISODE && it.seriesId == shown.id }
                    val inProgress = history != null && history.id == episode.id && !history.watched && history.positionMs > 0L && history.durationMs > 0L
                    val download = state.downloads.firstOrNull {
                        it.type == PlaybackItem.TYPE_EPISODE && it.seriesId == shown.id && it.season == episode.season && it.episodeNum == episode.episodeNum &&
                            it.status != DownloadRecord.STATUS_FAILED
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable { playEpisode(episode, true) }
                            .padding(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(width = 118.dp, height = 68.dp)) {
                                PosterImage(url = episode.thumbnail.ifBlank { shown.cover }, contentDescription = episode.title, modifier = Modifier.fillMaxSize(), cornerRadius = 10)
                                if (inProgress) {
                                    HistoryProgressBar(history.progress, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp))
                                }
                                Box(
                                    modifier = Modifier.align(Alignment.Center).size(30.dp).clip(RoundedCornerShape(50)).background(Color(0x99000000)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "S${episode.season} · E${episode.episodeNum}",
                                    color = AccentOrange,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    episode.title.ifBlank { stringResource(R.string.details_episode_title, episode.episodeNum) },
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val duration = formatXtreamDuration(episode.duration)
                                if (duration.isNotBlank()) {
                                    Text(duration, color = SoftText, fontSize = 11.sp)
                                }
                            }
                            IconButton(onClick = { viewModel.markEpisodeWatched(shown.id, episode, !watched) }) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = stringResource(if (watched) R.string.details_mark_unwatched else R.string.details_mark_watched),
                                    tint = if (watched) AccentOrange else SoftText.copy(alpha = 0.5f),
                                )
                            }
                        }
                        if (episode.plot.isNotBlank()) {
                            Text(
                                episode.plot,
                                color = SoftText,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (inProgress) {
                                Text(stringResource(R.string.details_resume), color = AccentOrange, fontSize = 11.sp)
                            }
                            TextButton(onClick = {
                                when {
                                    download?.status == DownloadRecord.STATUS_COMPLETED -> Toast.makeText(context, context.getString(R.string.details_downloaded), Toast.LENGTH_SHORT).show()
                                    download != null -> Toast.makeText(context, context.getString(R.string.details_downloading), Toast.LENGTH_SHORT).show()
                                    !state.plusActive -> {
                                        Toast.makeText(context, context.getString(R.string.plus_requires_message, context.getString(R.string.details_download)), Toast.LENGTH_SHORT).show()
                                        onOpenPlus()
                                    }
                                    else -> viewModel.downloadEpisode(shown, episode).fold(
                                        onSuccess = { Toast.makeText(context, context.getString(R.string.downloads_started), Toast.LENGTH_SHORT).show() },
                                        onFailure = { Toast.makeText(context, it.message ?: context.getString(R.string.unknown_error), Toast.LENGTH_SHORT).show() },
                                    )
                                }
                            }) {
                                Icon(
                                    Icons.Default.Download,
                                    contentDescription = null,
                                    tint = if (download != null) AccentOrange else SoftText,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    when (download?.status) {
                                        DownloadRecord.STATUS_COMPLETED -> stringResource(R.string.details_downloaded)
                                        DownloadRecord.STATUS_DOWNLOADING, DownloadRecord.STATUS_QUEUED, DownloadRecord.STATUS_PAUSED -> stringResource(R.string.details_downloading)
                                        else -> stringResource(R.string.details_download)
                                    },
                                    color = if (download != null) AccentOrange else SoftText,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
