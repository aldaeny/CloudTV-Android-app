package co.cloudtv.app.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.cloudtv.app.R
import co.cloudtv.app.data.Category
import co.cloudtv.app.data.LibraryState
import co.cloudtv.app.data.LiveChannel
import co.cloudtv.app.ui.theme.AccentOrange
import co.cloudtv.app.ui.theme.AppText
import co.cloudtv.app.ui.theme.BrandRed
import co.cloudtv.app.ui.theme.HeaderMaroon
import co.cloudtv.app.ui.theme.HeaderMaroonDark
import co.cloudtv.app.ui.theme.HeroYellow
import co.cloudtv.app.util.formatDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * New Home — the reference design, rebuilt with real provider data:
 * maroon header (search / CLOUDTV logo / menu + channel count), a hero
 * carousel with a centre stripe, player silhouettes, a red "Watch Now"
 * pill and page dots, then the "Most visited sections" two-column grid
 * of dark category cards. The old Explore / Favourites / Recently
 * Watched layout is gone; favourites and history live in the Library tab.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    onOpenCategories: () -> Unit,
    onOpenCategory: (Category) -> Unit,
    onAddPlaylist: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    val libraryState = state.library
    val refreshing = (libraryState is LibraryState.Ready && libraryState.refreshing) ||
        libraryState is LibraryState.Loading
    val channelCount = (libraryState as? LibraryState.Ready)?.cache?.channels?.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        HomeHeader(
            channelCount = channelCount,
            menuOpen = menuOpen,
            onMenuChange = { menuOpen = it },
            state = state,
            viewModel = viewModel,
            onOpenSearch = onOpenSearch,
            onAddPlaylist = onAddPlaylist,
        )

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
                    cache = libraryState.cache,
                    refreshError = libraryState.error,
                    onOpenCategories = onOpenCategories,
                    onOpenCategory = onOpenCategory,
                    context = context,
                )
            }
        }
    }
}

/** Maroon header: search (start), CLOUDTV logo (centre), menu (end), channel count below. */
@Composable
private fun HomeHeader(
    channelCount: Int?,
    menuOpen: Boolean,
    onMenuChange: (Boolean) -> Unit,
    state: AppUiState,
    viewModel: AppViewModel,
    onOpenSearch: () -> Unit,
    onAddPlaylist: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(HeaderMaroon, HeaderMaroonDark, Color(0xFF0A0A0A)),
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Search
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.35f))
                        .clickable { onOpenSearch() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = stringResource(R.string.home_search),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                // Logo
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "CLOUDTV",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp,
                        ),
                        color = Color.White,
                    )
                    Spacer(Modifier.width(7.dp))
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(BrandRed),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                // Menu
                Box {
                    IconButton(onClick = { onMenuChange(true) }) {
                        Icon(
                            Icons.Default.Menu,
                            contentDescription = stringResource(R.string.home_menu),
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { onMenuChange(false) },
                    ) {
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
                                    onMenuChange(false)
                                    if (account.id != state.activeAccount?.id) viewModel.selectAccount(account.id)
                                },
                            )
                        }
                        if (state.accounts.isNotEmpty()) HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.home_menu_refresh), style = AppText.body) },
                            leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                            onClick = {
                                onMenuChange(false)
                                viewModel.refreshLibrary()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.home_menu_add), style = AppText.body) },
                            leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                            onClick = {
                                onMenuChange(false)
                                onAddPlaylist()
                            },
                        )
                    }
                }
            }
            if (channelCount != null) {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        text = stringResource(R.string.home_channels_label, channelCount),
                        style = AppText.caption,
                        color = Color.White.copy(alpha = 0.75f),
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeContent(
    state: AppUiState,
    cache: co.cloudtv.app.data.LibraryCache,
    refreshError: String?,
    onOpenCategories: () -> Unit,
    onOpenCategory: (Category) -> Unit,
    context: Context,
) {
    val visibleCategories = co.cloudtv.app.data.CatalogPolicy.visibleCategories(cache.categories, state.prefs)
    val bannerText = accountBannerText(state)
    val counts = remember(cache.channels) { cache.channels.groupingBy { it.categoryId }.eachCount() }
    // Hero slides: the first channels of the provider, in provider order.
    val featured = remember(cache.channels) { cache.channels.take(5) }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp)) {
        if (bannerText != null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = AccentOrange,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = bannerText,
                        style = AppText.footnote.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        if (refreshError != null) {
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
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
        } else {
            // Hero carousel
            if (featured.isNotEmpty()) {
                item {
                    HeroCarousel(
                        channels = featured,
                        onOpenCategories = onOpenCategories,
                        context = context,
                    )
                }
            }
            // Most visited sections
            if (visibleCategories.isNotEmpty()) {
                item {
                    HomeSectionHeader(
                        title = stringResource(R.string.home_most_visited),
                        actionLabel = stringResource(R.string.home_see_all),
                        onAction = onOpenCategories,
                    )
                }
                item {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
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
}

/** Section title with the red bar on the start side, as in the reference. */
@Composable
private fun HomeSectionHeader(
    title: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 12.dp, top = 18.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(BrandRed),
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = title,
            style = AppText.title3.copy(fontSize = 18.sp),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = actionLabel,
            style = AppText.captionMedium,
            color = BrandRed,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { onAction() }
                .padding(horizontal = 8.dp, vertical = 6.dp),
        )
    }
}

/** Swipeable hero: one slide per featured channel, auto-advancing, with page dots. */
@Composable
private fun HeroCarousel(
    channels: List<LiveChannel>,
    onOpenCategories: () -> Unit,
    context: Context,
) {
    val pagerState = rememberPagerState(pageCount = { channels.size })
    val scope = rememberCoroutineScope()

    LaunchedEffect(channels.size) {
        if (channels.size <= 1) return@LaunchedEffect
        while (true) {
            delay(4500)
            val next = (pagerState.currentPage + 1) % channels.size
            runCatching { pagerState.animateScrollToPage(next) }
        }
    }

    Column(modifier = Modifier.fillMaxWidth().background(Color.Black)) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth().height(252.dp),
        ) { page ->
            HeroSlide(
                channel = channels[page],
                stripeColor = HERO_STRIPES[page % HERO_STRIPES.size],
                onWatchNow = { launchLive(context, channels[page]) },
                onMore = onOpenCategories,
            )
        }
        // Page dots
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (index in channels.indices) {
                val active = index == pagerState.currentPage
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .then(
                            if (active) Modifier.width(18.dp).height(6.dp)
                            else Modifier.size(6.dp)
                        )
                        .clip(CircleShape)
                        .background(if (active) BrandRed else Color(0xFF5A5A5E))
                        .clickable {
                            scope.launch { runCatching { pagerState.animateScrollToPage(index) } }
                        },
                )
            }
        }
    }
}

private val HERO_STRIPES = listOf(
    HeroYellow,
    Color(0xFFE53935),
    Color(0xFF42A5F5),
    Color(0xFFAB47BC),
    Color(0xFFFFA726),
)

@Composable
private fun HeroSlide(
    channel: LiveChannel,
    stripeColor: Color,
    onWatchNow: () -> Unit,
    onMore: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        HeroArtwork(stripeColor = stripeColor, modifier = Modifier.fillMaxSize())
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // "..." — all sections
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { onMore() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.MoreHoriz,
                    contentDescription = stringResource(R.string.home_more),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            // Watch Now
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(BrandRed)
                    .clickable { onWatchNow() }
                    .padding(horizontal = 38.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.home_watch_now),
                    style = AppText.rowTitle,
                    color = Color.White,
                )
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.size(38.dp))
        }
    }
}

/**
 * Drawn hero artwork (no bundled photos): dark stadium gradient, a bright
 * centre stripe, two large player silhouettes facing each other at the
 * edges and two small figures standing on the stripe — the composition of
 * the reference banner.
 */
@Composable
private fun HeroArtwork(stripeColor: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Stadium background
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF101018), Color(0xFF1E1E2E), Color(0xFF050508)),
                startY = 0f,
                endY = h,
            ),
        )
        // Centre stripe
        val bandW = w * 0.30f
        val bandX = (w - bandW) / 2f
        drawRect(
            color = stripeColor,
            topLeft = Offset(bandX, 0f),
            size = Size(bandW, h),
        )
        // Large side silhouettes (head + shoulders), cropped at the edges
        val sideColor = Color(0xFF2B2B36)
        // Left player
        drawCircle(color = sideColor, radius = w * 0.17f, center = Offset(w * 0.06f, h * 0.36f))
        drawRoundRect(
            color = sideColor,
            topLeft = Offset(-w * 0.10f, h * 0.58f),
            size = Size(w * 0.34f, h * 0.55f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
        )
        // Right player
        drawCircle(color = sideColor, radius = w * 0.17f, center = Offset(w * 0.94f, h * 0.36f))
        drawRoundRect(
            color = sideColor,
            topLeft = Offset(w * 0.76f, h * 0.58f),
            size = Size(w * 0.34f, h * 0.55f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
        )
        // Two small figures standing on the stripe
        val figureColor = Color.Black
        for (centerX in listOf(w * 0.44f, w * 0.56f)) {
            val figureH = h * 0.40f
            val top = h - figureH
            drawCircle(
                color = figureColor,
                radius = figureH * 0.16f,
                center = Offset(centerX, top + figureH * 0.16f),
            )
            drawRoundRect(
                color = figureColor,
                topLeft = Offset(centerX - figureH * 0.20f, top + figureH * 0.34f),
                size = Size(figureH * 0.40f, figureH * 0.66f),
                cornerRadius = CornerRadius(figureH * 0.10f, figureH * 0.10f),
            )
        }
        // Bottom gradient so the controls stay readable
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                startY = h * 0.55f,
                endY = h,
            ),
            topLeft = Offset(0f, h * 0.55f),
            size = Size(w, h * 0.45f),
        )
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
