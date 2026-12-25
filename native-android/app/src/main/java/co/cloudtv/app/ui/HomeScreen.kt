package co.cloudtv.app.ui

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.cloudtv.app.R
import co.cloudtv.app.data.CatalogPolicy
import co.cloudtv.app.data.HistoryEntry
import co.cloudtv.app.data.LibraryState
import co.cloudtv.app.data.LiveChannel
import co.cloudtv.app.data.PlaybackItem
import co.cloudtv.app.ui.theme.AccentOrange
import co.cloudtv.app.ui.theme.SoftText
import co.cloudtv.app.util.formatRemaining

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    onOpen: (AppScreen) -> Unit,
    onAddPlaylist: () -> Unit,
) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    val libraryState = state.library
    val refreshing = (libraryState is LibraryState.Ready && libraryState.refreshing) || libraryState is LibraryState.Loading

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppBrandMark(modifier = Modifier.weight(1f))
            if (state.plusActive) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x33F58A2E))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text("PLUS", color = AccentOrange, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
                Spacer(Modifier.width(6.dp))
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.settings_accounts), tint = MaterialTheme.colorScheme.onBackground)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    val others = state.accounts.filter { it.id != state.activeAccount?.id }
                    if (others.isNotEmpty()) {
                        Text(
                            stringResource(R.string.menu_switch_account),
                            color = SoftText,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                        for (other in others) {
                            DropdownMenuItem(
                                text = { Text(other.name) },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    viewModel.selectAccount(other.id)
                                },
                            )
                        }
                        HorizontalDivider()
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_refresh)) },
                        leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            viewModel.refreshLibrary()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_add_account)) },
                        leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onAddPlaylist()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_plus)) },
                        leadingIcon = { Icon(Icons.Default.Star, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onOpen(AppScreen.Plus)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_manage_accounts)) },
                        leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onOpen(AppScreen.Settings)
                        },
                    )
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { viewModel.refreshLibrary() },
            modifier = Modifier.fillMaxSize(),
        ) {
            when (libraryState) {
                LibraryState.NoAccount -> StateMessage(
                    title = stringResource(R.string.state_select_account),
                    message = "",
                    actionLabel = stringResource(R.string.onboarding_add_playlist),
                    onAction = onAddPlaylist,
                    modifier = Modifier.fillMaxSize(),
                )
                LibraryState.Loading -> StateMessage(
                    title = stringResource(R.string.state_loading),
                    message = "",
                    loading = true,
                    modifier = Modifier.fillMaxSize(),
                )
                is LibraryState.Error -> StateMessage(
                    title = stringResource(R.string.state_error_title),
                    message = libraryState.message,
                    actionLabel = stringResource(R.string.action_retry),
                    onAction = { viewModel.refreshLibrary() },
                    modifier = Modifier.fillMaxSize(),
                )
                is LibraryState.Ready -> HomeReadyContent(
                    state = state,
                    viewModel = viewModel,
                    libraryState = libraryState,
                    onOpen = onOpen,
                )
            }
        }
    }
}

@Composable
private fun HomeReadyContent(
    state: AppUiState,
    viewModel: AppViewModel,
    libraryState: LibraryState.Ready,
    onOpen: (AppScreen) -> Unit,
) {
    val context = LocalContext.current
    val cache = libraryState.cache
    val showTitles = state.settings.showPosterTitles
    val shadow = state.settings.posterShadow
    val continueWatching = state.prefs.history.filter {
        it.type != HistoryEntry.TYPE_LIVE && !it.watched && it.positionMs > 0L && it.durationMs > 0L
    }.take(12)
    val recentMovies = remember(cache.movies) {
        cache.movies.sortedWith(compareByDescending<co.cloudtv.app.data.Movie> { it.added }.thenBy { it.name }).take(15)
    }
    val recentSeries = remember(cache.series) {
        cache.series.sortedWith(compareByDescending<co.cloudtv.app.data.Series> { it.added }.thenBy { it.name }).take(15)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        val user = state.profile?.user
        if (user != null && user.isExpired) {
            item {
                BannerCard(
                    text = stringResource(R.string.account_expired),
                    background = Color(0x33FF6B6B),
                    textColor = Color(0xFFFF9B9B),
                )
            }
        } else if (user != null && user.expiresSoon) {
            val daysLeft = (((user.expDate ?: 0L) * 1000L - System.currentTimeMillis()) / 86_400_000L).toInt()
            item {
                BannerCard(
                    text = if (daysLeft <= 0) stringResource(R.string.account_expires_today)
                    else stringResource(R.string.account_expires_soon, daysLeft.coerceAtLeast(1)),
                    background = Color(0x33F58A2E),
                    textColor = Color(0xFFFFC48A),
                )
            }
        }
        if (libraryState.error != null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(libraryState.error, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text(
                        stringResource(R.string.action_retry),
                        color = AccentOrange,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { viewModel.refreshLibrary() }.padding(start = 12.dp),
                    )
                }
            }
        }
        if (cache.isEmpty) {
            item {
                StateMessage(
                    title = stringResource(R.string.state_empty_title),
                    message = stringResource(R.string.state_empty_message),
                    modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
                )
            }
        }
        if (continueWatching.isNotEmpty()) {
            item {
                SectionHeader(title = stringResource(R.string.home_continue_watching))
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(continueWatching, key = { it.key }) { entry ->
                        val remainingMs = (entry.durationMs - entry.positionMs).coerceAtLeast(0L)
                        ContinueCard(
                            title = entry.title,
                            subtitle = if (entry.type == HistoryEntry.TYPE_EPISODE) "S${entry.season} · E${entry.episodeNum} · ${entry.parentTitle}" else "",
                            image = entry.image,
                            progress = entry.progress,
                            remaining = stringResource(R.string.continue_remaining, formatRemaining(remainingMs)),
                            onClick = {
                                val item = historyToPlaybackItem(entry)
                                val channel = if (entry.type == HistoryEntry.TYPE_LIVE) {
                                    cache.liveChannels.firstOrNull { it.id == entry.id } ?: LiveChannel(entry.id, entry.title, entry.image)
                                } else null
                                launchPlayback(context, item, channel = channel)
                            },
                        )
                    }
                }
            }
        }
        if (!cache.isEmpty) {
            item {
                SectionHeader(title = stringResource(R.string.home_quick_access))
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickCard(
                        icon = Icons.Default.LiveTv,
                        title = stringResource(R.string.home_live),
                        count = stringResource(R.string.home_count_channels, cache.liveChannels.size),
                        modifier = Modifier.weight(1f),
                        onClick = { onOpen(AppScreen.Categories(CatalogPolicy.CATEGORY_LIVE)) },
                    )
                    QuickCard(
                        icon = Icons.Default.Movie,
                        title = stringResource(R.string.home_movies),
                        count = stringResource(R.string.home_count_movies, cache.movies.size),
                        modifier = Modifier.weight(1f),
                        onClick = { onOpen(AppScreen.Categories(CatalogPolicy.CATEGORY_MOVIES)) },
                    )
                    QuickCard(
                        icon = Icons.Default.Tv,
                        title = stringResource(R.string.home_series),
                        count = stringResource(R.string.home_count_series, cache.series.size),
                        modifier = Modifier.weight(1f),
                        onClick = { onOpen(AppScreen.Categories(CatalogPolicy.CATEGORY_SERIES)) },
                    )
                }
            }
        }
        if (recentMovies.isNotEmpty()) {
            item {
                SectionHeader(
                    title = stringResource(R.string.home_recently_added_movies),
                    actionLabel = stringResource(R.string.action_see_all),
                    onAction = { onOpen(AppScreen.Categories(CatalogPolicy.CATEGORY_MOVIES)) },
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(recentMovies, key = { "m-${it.id}" }) { movie ->
                        PosterCard(
                            title = movie.name,
                            image = movie.icon,
                            showTitle = showTitles,
                            shadow = shadow,
                            subtitle = listOf(movie.year, movie.rating).filter { it.isNotBlank() }.joinToString(" · "),
                            modifier = Modifier.width(124.dp),
                            onClick = { onOpen(AppScreen.MovieDetails(movie)) },
                        )
                    }
                }
            }
        }
        if (recentSeries.isNotEmpty()) {
            item {
                SectionHeader(
                    title = stringResource(R.string.home_recently_added_series),
                    actionLabel = stringResource(R.string.action_see_all),
                    onAction = { onOpen(AppScreen.Categories(CatalogPolicy.CATEGORY_SERIES)) },
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(recentSeries, key = { "s-${it.id}" }) { series ->
                        PosterCard(
                            title = series.name,
                            image = series.cover,
                            showTitle = showTitles,
                            shadow = shadow,
                            subtitle = listOf(series.releaseDate, series.rating).filter { it.isNotBlank() }.joinToString(" · "),
                            modifier = Modifier.width(124.dp),
                            onClick = { onOpen(AppScreen.SeriesDetails(series)) },
                        )
                    }
                }
            }
        }
        if (state.settings.footballApiUrl.isNotBlank()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { onOpen(AppScreen.Football) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Color(0x22F58A2E)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.SportsSoccer, contentDescription = null, tint = AccentOrange)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.home_football_title), color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.home_football_body), color = SoftText, fontSize = 12.sp)
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.home_disclaimer),
                color = SoftText.copy(alpha = 0.75f),
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            )
        }
    }
}

@Composable
private fun BannerCard(text: String, background: Color, textColor: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .padding(12.dp),
    ) {
        Text(text, color = textColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun QuickCard(icon: ImageVector, title: String, count: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onClick() }
            .padding(12.dp),
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(Color(0x22F58A2E)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = AccentOrange, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(title, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text(count, color = SoftText, fontSize = 12.sp)
    }
}
