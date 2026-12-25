package co.cloudtv.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.cloudtv.app.R
import co.cloudtv.app.data.CatalogPolicy
import co.cloudtv.app.data.DownloadRecord
import co.cloudtv.app.data.FavoriteItem
import co.cloudtv.app.data.HistoryEntry
import co.cloudtv.app.data.LiveChannel
import co.cloudtv.app.data.LibraryState
import co.cloudtv.app.data.Movie
import co.cloudtv.app.data.PlaybackItem
import co.cloudtv.app.data.Series
import co.cloudtv.app.ui.theme.AccentOrange
import co.cloudtv.app.ui.theme.SoftText
import co.cloudtv.app.util.formatBytes
import co.cloudtv.app.util.formatRelativeTime
import java.io.File

@Composable
fun LibraryScreenHost(
    state: AppUiState,
    viewModel: AppViewModel,
    onOpen: (AppScreen) -> Unit,
    initialTab: Int = 0,
) {
    val context = LocalContext.current
    var tab by remember(initialTab) { mutableStateOf(initialTab) }
    var confirmClear by remember { mutableStateOf(false) }
    val cache = (state.library as? LibraryState.Ready)?.cache

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(title = stringResource(R.string.library_title))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterPill(stringResource(R.string.library_favorites), tab == 0, { tab = 0 })
            FilterPill(stringResource(R.string.library_history), tab == 1, { tab = 1 })
        }
        if (tab == 0) {
            val favorites = state.prefs.favorites
            if (favorites.isEmpty()) {
                StateMessage(
                    title = stringResource(R.string.library_favorites),
                    message = stringResource(R.string.library_favorites_empty),
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    gridItems(favorites, key = { "${it.type}-${it.id}" }) { favorite ->
                        val typeLabel = when (favorite.type) {
                            CatalogPolicy.CATEGORY_LIVE -> stringResource(R.string.home_live)
                            PlaybackItem.TYPE_MOVIE -> stringResource(R.string.home_movies)
                            else -> stringResource(R.string.home_series)
                        }
                        FavoriteBadgeTile(
                            title = favorite.title,
                            image = favorite.image,
                            typeLabel = typeLabel,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { openFavorite(context, favorite, cache, onOpen) },
                        )
                    }
                }
            }
        } else {
            val history = state.prefs.history
            if (history.isEmpty()) {
                StateMessage(
                    title = stringResource(R.string.library_history),
                    message = stringResource(R.string.library_history_empty),
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = { confirmClear = true }) {
                        Text(stringResource(R.string.library_clear_history), color = AccentOrange)
                    }
                }
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
                    items(history, key = { it.key }) { entry ->
                        HistoryRow(
                            entry = entry,
                            onClick = {
                                val item = historyToPlaybackItem(entry)
                                val channel = if (entry.type == HistoryEntry.TYPE_LIVE) {
                                    cache?.liveChannels?.firstOrNull { it.id == entry.id } ?: LiveChannel(entry.id, entry.title, entry.image)
                                } else null
                                launchPlayback(context, item, channel = channel)
                            },
                            onDelete = { viewModel.deleteHistory(entry.key) },
                        )
                    }
                }
            }
        }
    }
    if (confirmClear) {
        ConfirmDialog(
            title = stringResource(R.string.library_clear_history),
            message = stringResource(R.string.library_clear_history_confirm),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = { viewModel.clearHistory() },
            onDismiss = { confirmClear = false },
        )
    }
}

private fun openFavorite(
    context: android.content.Context,
    favorite: FavoriteItem,
    cache: co.cloudtv.app.data.LibraryCache?,
    onOpen: (AppScreen) -> Unit,
) {
    when (favorite.type) {
        CatalogPolicy.CATEGORY_LIVE -> {
            val channel = cache?.liveChannels?.firstOrNull { it.id == favorite.id }
                ?: LiveChannel(favorite.id, favorite.title, favorite.image)
            launchPlayback(context, PlaybackItem.live(channel), channel = channel)
        }
        PlaybackItem.TYPE_MOVIE -> {
            val movie = cache?.movies?.firstOrNull { it.id == favorite.id }
                ?: Movie(favorite.id, favorite.title, icon = favorite.image)
            onOpen(AppScreen.MovieDetails(movie))
        }
        else -> {
            val series = cache?.series?.firstOrNull { it.id == favorite.id }
                ?: Series(favorite.id, favorite.title, cover = favorite.image)
            onOpen(AppScreen.SeriesDetails(series))
        }
    }
}

@Composable
private fun HistoryRow(entry: HistoryEntry, onClick: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onClick() }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(width = 86.dp, height = 56.dp)) {
            PosterImage(url = entry.image, contentDescription = entry.title, modifier = Modifier.fillMaxSize(), cornerRadius = 10)
            if (entry.type != HistoryEntry.TYPE_LIVE && entry.progress > 0f && !entry.watched) {
                HistoryProgressBar(entry.progress, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(entry.title, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val subtitle = when (entry.type) {
                HistoryEntry.TYPE_EPISODE -> "S${entry.season} E${entry.episodeNum} · ${entry.parentTitle}"
                HistoryEntry.TYPE_LIVE -> stringResource(R.string.history_live)
                else -> ""
            }
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = SoftText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(formatRelativeTime(context, entry.updatedAt), color = SoftText, fontSize = 11.sp)
                if (entry.watched) {
                    Text(" · ", color = SoftText, fontSize = 11.sp)
                    Text(stringResource(R.string.history_watched), color = AccentOrange, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete), tint = SoftText)
        }
    }
}

@Composable
fun DownloadsScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(title = stringResource(R.string.downloads_title), onBack = onBack)
        if (!state.plusActive) {
            Text(
                stringResource(R.string.downloads_plus_notice),
                color = Color(0xFFFFC48A),
                fontSize = 12.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x22F58A2E))
                    .padding(10.dp),
            )
        }
        val records = state.downloads
        if (records.isEmpty()) {
            StateMessage(
                title = stringResource(R.string.downloads_title),
                message = stringResource(R.string.downloads_empty),
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp)) {
                items(records, key = { it.id }) { record ->
                    DownloadRow(
                        record = record,
                        onPause = { viewModel.pauseDownload(record.id) },
                        onResume = { viewModel.resumeDownload(record.id) },
                        onRetry = { viewModel.retryDownload(record.id) },
                        onDelete = { viewModel.deleteDownload(record.id) },
                        onPlay = {
                            val file = File(record.filePath)
                            if (file.exists()) {
                                val item = PlaybackItem(
                                    type = if (record.type == PlaybackItem.TYPE_EPISODE) PlaybackItem.TYPE_EPISODE else PlaybackItem.TYPE_MOVIE,
                                    id = record.id,
                                    title = record.title,
                                    parentTitle = record.parentTitle,
                                    image = record.image,
                                    containerExtension = record.containerExtension,
                                    seriesId = record.seriesId,
                                    season = record.season,
                                    episodeNum = record.episodeNum,
                                )
                                launchPlayback(context, item, localPath = record.filePath)
                            } else {
                                Toast.makeText(context, context.getString(R.string.downloads_failed), Toast.LENGTH_SHORT).show()
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadRow(
    record: DownloadRecord,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
    onPlay: () -> Unit,
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PosterImage(url = record.image, contentDescription = record.title, modifier = Modifier.size(width = 86.dp, height = 56.dp), cornerRadius = 10)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(record.title, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (record.type == PlaybackItem.TYPE_EPISODE) {
                    Text(
                        "S${record.season} E${record.episodeNum} · ${record.parentTitle}",
                        color = SoftText,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val statusText = when (record.status) {
                    DownloadRecord.STATUS_QUEUED -> stringResource(R.string.downloads_queued)
                    DownloadRecord.STATUS_DOWNLOADING -> stringResource(R.string.downloads_downloading, "${(record.progress * 100).toInt()}%")
                    DownloadRecord.STATUS_PAUSED -> stringResource(R.string.downloads_paused)
                    DownloadRecord.STATUS_COMPLETED -> stringResource(R.string.downloads_completed)
                    else -> stringResource(R.string.downloads_failed)
                }
                Text(statusText, color = if (record.status == DownloadRecord.STATUS_COMPLETED) AccentOrange else SoftText, fontSize = 12.sp)
            }
        }
        if (record.status == DownloadRecord.STATUS_DOWNLOADING || record.status == DownloadRecord.STATUS_PAUSED) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { record.progress },
                color = AccentOrange,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().height(4.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "${formatBytes(record.bytesDownloaded)} / ${if (record.totalBytes > 0) formatBytes(record.totalBytes) else "?"}",
                color = SoftText,
                fontSize = 11.sp,
            )
        }
        if (record.error.isNotBlank() && record.status == DownloadRecord.STATUS_FAILED) {
            Text(record.error, color = MaterialTheme.colorScheme.error, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (record.status) {
                DownloadRecord.STATUS_DOWNLOADING -> TextButton(onClick = onPause) { Text(stringResource(R.string.downloads_pause), color = AccentOrange) }
                DownloadRecord.STATUS_PAUSED -> TextButton(onClick = onResume) { Text(stringResource(R.string.downloads_resume), color = AccentOrange) }
                DownloadRecord.STATUS_FAILED -> TextButton(onClick = onRetry) { Text(stringResource(R.string.downloads_retry), color = AccentOrange) }
                DownloadRecord.STATUS_COMPLETED -> TextButton(onClick = onPlay) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = AccentOrange, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(2.dp))
                    Text(stringResource(R.string.downloads_play), color = AccentOrange, fontWeight = FontWeight.Bold)
                }
            }
            TextButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = SoftText, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.downloads_delete), color = SoftText)
            }
        }
    }
}
