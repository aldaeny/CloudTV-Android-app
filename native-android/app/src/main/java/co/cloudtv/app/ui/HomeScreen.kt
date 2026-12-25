package co.cloudtv.app.ui

import android.content.Context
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
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WifiOff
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import co.cloudtv.app.R
import co.cloudtv.app.data.Category
import co.cloudtv.app.data.LibraryState
import co.cloudtv.app.data.LiveChannel
import co.cloudtv.app.ui.theme.AccentOrange
import co.cloudtv.app.ui.theme.AppText
import co.cloudtv.app.util.formatDate
import co.cloudtv.app.util.formatRelativeTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    onOpenCategories: () -> Unit,
    onOpenCategory: (Category) -> Unit,
    onOpenLibrary: () -> Unit,
    onAddPlaylist: () -> Unit,
) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    val libraryState = state.library
    val refreshing = (libraryState is LibraryState.Ready && libraryState.refreshing) || libraryState is LibraryState.Loading

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.home_title),
                style = AppText.screenTitle,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        Icons.Default.AccountCircle,
                        contentDescription = stringResource(R.string.home_account_menu),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(28.dp),
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    for (account in state.accounts) {
                        DropdownMenuItem(
                            text = { Text(account.name, style = AppText.body) },
                            leadingIcon = {
                                if (account.id == state.activeAccount?.id) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = AccentOrange)
                                } else {
                                    Spacer(Modifier.size(24.dp))
                                }
                            },
                            onClick = {
                                menuOpen = false
                                if (account.id != state.activeAccount?.id) viewModel.selectAccount(account.id)
                            },
                        )
                    }
                    if (state.accounts.isNotEmpty()) HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.home_menu_refresh), style = AppText.body) },
                        leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            viewModel.refreshLibrary()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.home_menu_add), style = AppText.body) },
                        leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onAddPlaylist()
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
                LibraryState.NoAccount -> EmptyState(
                    icon = Icons.Default.Tv,
                    title = stringResource(R.string.onboarding_title),
                    message = stringResource(R.string.onboarding_disclaimer),
                    actionLabel = stringResource(R.string.onboarding_add_playlist),
                    onAction = onAddPlaylist,
                    modifier = Modifier.fillMaxSize(),
                )
                LibraryState.Loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingState(
                        title = stringResource(R.string.home_loading, state.activeAccount?.name ?: ""),
                        subtitle = stringResource(R.string.home_loading_subtitle),
                    )
                }
                is LibraryState.Error -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(
                        icon = Icons.Default.WifiOff,
                        title = stringResource(R.string.home_error_title),
                        message = libraryState.message,
                        actionLabel = stringResource(R.string.home_try_again),
                        onAction = { viewModel.refreshLibrary() },
                    )
                }
                is LibraryState.Ready -> HomeContent(
                    state = state,
                    viewModel = viewModel,
                    cache = libraryState.cache,
                    refreshError = libraryState.error,
                    onOpenCategories = onOpenCategories,
                    onOpenCategory = onOpenCategory,
                    onOpenLibrary = onOpenLibrary,
                    context = context,
                )
            }
        }
    }
}

@Composable
private fun HomeContent(
    state: AppUiState,
    viewModel: AppViewModel,
    cache: co.cloudtv.app.data.LibraryCache,
    refreshError: String?,
    onOpenCategories: () -> Unit,
    onOpenCategory: (Category) -> Unit,
    onOpenLibrary: () -> Unit,
    context: Context,
) {
    val channelById = remember(cache.channels) { cache.channels.associateBy { it.id } }
    val favouriteChannels = state.prefs.favorites.mapNotNull { channelById[it.id] }
    val recentChannels = state.prefs.history.mapNotNull { entry -> channelById[entry.id]?.let { entry to it } }
    val visibleCategories = co.cloudtv.app.data.CatalogPolicy.visibleCategories(cache.categories, state.prefs)
    val user = state.profile?.user
    val bannerText = accountBannerText(state)
    val counts = remember(cache.channels) { cache.channels.groupingBy { it.categoryId }.eachCount() }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp)) {
        // 1. Account banner
        if (bannerText != null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (user?.isExpired == true) MaterialTheme.colorScheme.error else AccentOrange,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = bannerText,
                        style = AppText.footnote.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        if (refreshError != null) {
            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                    ErrorBanner(text = refreshError)
                }
            }
        }
        if (cache.isEmpty) {
            item {
                EmptyState(
                    icon = Icons.Default.Tv,
                    title = stringResource(R.string.home_empty_title),
                    message = stringResource(R.string.home_empty_message),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        // 2. Explore
        item { SectionHeader(title = stringResource(R.string.home_explore)) }
        item {
            val countText = if (cache.channels.size == 1) stringResource(R.string.channel_count_one)
            else stringResource(R.string.channel_count, cache.channels.size)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable { onOpenCategories() }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AccentOrange.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Tv, contentDescription = null, tint = AccentOrange, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.home_live_tv), style = AppText.rowTitle, color = MaterialTheme.colorScheme.onBackground)
                    Text(countText, style = AppText.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
        // 3. Favourites
        if (favouriteChannels.isNotEmpty()) {
            item {
                SectionHeader(
                    title = stringResource(R.string.home_favourites),
                    actionLabel = stringResource(R.string.home_see_all),
                    onAction = onOpenLibrary,
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(favouriteChannels, key = { "fav-${it.id}" }) { channel ->
                        ChannelCompactCard(
                            channel = channel,
                            subtitle = stringResource(R.string.home_live_tv),
                            onClick = { launchLive(context, channel) },
                        )
                    }
                }
            }
        }
        // 4. Recently Watched
        if (recentChannels.isNotEmpty()) {
            item { SectionHeader(title = stringResource(R.string.home_recently_watched)) }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(recentChannels, key = { "recent-${it.second.id}" }) { (entry, channel) ->
                        ChannelCompactCard(
                            channel = channel,
                            subtitle = formatRelativeTime(context, entry.watchedAt),
                            onClick = { launchLive(context, channel) },
                        )
                    }
                }
            }
        }
        // 5. Categories
        if (visibleCategories.isNotEmpty()) {
            item { SectionHeader(title = stringResource(R.string.home_categories)) }
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    for (row in visibleCategories.chunked(2)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            for (category in row) {
                                CategoryTile(
                                    category = category,
                                    channelCount = counts[category.id] ?: 0,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onOpenCategory(category) },
                                )
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        // 6. Footer
        item {
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.home_disclaimer),
                style = AppText.caption2,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            )
        }
    }
}

@Composable
private fun accountBannerText(state: AppUiState): String? {
    val user = state.profile?.user ?: return null
    val now = System.currentTimeMillis()
    if (user.isExpired) {
        val date = formatDate(user.expDate, java.util.Locale.getDefault())
        return if (date.isNotBlank()) stringResource(R.string.home_banner_expired, date)
        else stringResource(R.string.home_banner_expired_no_date)
    }
    val days = user.daysUntilExpiry(now)
    if (days != null && days <= 7) {
        return if (days <= 0) stringResource(R.string.home_banner_expires_today)
        else stringResource(R.string.home_banner_expires_soon, days.toInt())
    }
    val status = user.status
    if (status.isNotBlank() && !status.equals("Active", ignoreCase = true)) {
        return stringResource(R.string.home_banner_status, status)
    }
    return null
}
