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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import co.cloudtv.app.data.Category
import co.cloudtv.app.data.ChannelLayout
import co.cloudtv.app.data.LibraryCache
import co.cloudtv.app.data.LibraryState
import co.cloudtv.app.data.LiveChannel
import co.cloudtv.app.data.Movie
import co.cloudtv.app.data.PlaybackItem
import co.cloudtv.app.data.SearchFilter
import co.cloudtv.app.data.Series
import co.cloudtv.app.data.TitleLayout
import co.cloudtv.app.player.MultiViewActivity
import co.cloudtv.app.ui.theme.AccentOrange
import co.cloudtv.app.ui.theme.SoftText

private fun categoryTitleRes(type: String): Int = when (type) {
    CatalogPolicy.CATEGORY_LIVE -> R.string.catalog_live_title
    CatalogPolicy.CATEGORY_MOVIES -> R.string.catalog_movies_title
    else -> R.string.catalog_series_title
}

private fun categoriesOf(cache: LibraryCache, type: String): List<Category> = when (type) {
    CatalogPolicy.CATEGORY_LIVE -> cache.liveCategories
    CatalogPolicy.CATEGORY_MOVIES -> cache.vodCategories
    else -> cache.seriesCategories
}

private fun categoryCount(cache: LibraryCache, type: String, categoryId: String?): Int = when (type) {
    CatalogPolicy.CATEGORY_LIVE -> if (categoryId == null) cache.liveChannels.size else cache.liveChannels.count { it.categoryId == categoryId }
    CatalogPolicy.CATEGORY_MOVIES -> if (categoryId == null) cache.movies.size else cache.movies.count { it.categoryId == categoryId }
    else -> if (categoryId == null) cache.series.size else cache.series.count { it.categoryId == categoryId }
}

private fun LibraryCache.readyCache(state: AppUiState): LibraryCache? = (state.library as? LibraryState.Ready)?.cache

@Composable
fun CategoriesScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    type: String,
    onBack: () -> Unit,
    onOpenCategory: (Category) -> Unit,
    onManage: () -> Unit,
) {
    val cache = state.library.readyCache(state)
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(
            title = stringResource(categoryTitleRes(type)),
            onBack = onBack,
            actions = {
                IconButton(onClick = onManage) {
                    Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.catalog_manage_categories_title), tint = MaterialTheme.colorScheme.onBackground)
                }
            },
        )
        when (cache) {
            null -> StateMessage(
                title = stringResource(if (state.library is LibraryState.Error) R.string.state_error_title else R.string.state_loading),
                message = (state.library as? LibraryState.Error)?.message ?: "",
                loading = state.library is LibraryState.Loading,
                actionLabel = if (state.library is LibraryState.Error) stringResource(R.string.action_retry) else null,
                onAction = if (state.library is LibraryState.Error) ({ viewModel.refreshLibrary() }) else null,
                modifier = Modifier.fillMaxSize(),
            )
            else -> {
                val allCategories = categoriesOf(cache, type)
                val visible = CatalogPolicy.orderedCategories(allCategories, type, state.prefs, state.plusActive)
                if (allCategories.isEmpty() && categoryCount(cache, type, null) == 0) {
                    StateMessage(
                        title = stringResource(R.string.state_empty_title),
                        message = stringResource(R.string.state_empty_message),
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (allCategories.isEmpty()) {
                            gridItems(listOf(Category("", stringResource(R.string.catalog_all_items))), key = { "all" }) { category ->
                                CategoryCard(
                                    name = stringResource(R.string.catalog_all_items),
                                    count = categoryCount(cache, type, null),
                                    icon = if (type == CatalogPolicy.CATEGORY_LIVE) Icons.Default.LiveTv else if (type == CatalogPolicy.CATEGORY_MOVIES) Icons.Default.Movie else Icons.Default.Tv,
                                    onClick = { onOpenCategory(category) },
                                )
                            }
                        } else {
                            gridItems(listOf(Category("__all__", stringResource(R.string.catalog_all_items))) + visible, key = { it.id }) { category ->
                                val isAll = category.id == "__all__"
                                CategoryCard(
                                    name = category.name,
                                    count = categoryCount(cache, type, if (isAll) null else category.id),
                                    icon = if (type == CatalogPolicy.CATEGORY_LIVE) Icons.Default.LiveTv else if (type == CatalogPolicy.CATEGORY_MOVIES) Icons.Default.Movie else Icons.Default.Tv,
                                    onClick = { onOpenCategory(if (isAll) Category("", category.name) else category) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryCard(
    name: String,
    count: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onClick() }
            .padding(14.dp),
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(Color(0x22F58A2E)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = AccentOrange, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(name, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text(stringResource(R.string.catalog_items_count, count), color = SoftText, fontSize = 12.sp)
    }
}

private fun libraryItems(cache: LibraryCache, type: String, categoryId: String?): List<Any> {
    return when (type) {
        CatalogPolicy.CATEGORY_LIVE -> cache.liveChannels.filter { categoryId == null || it.categoryId == categoryId }
        CatalogPolicy.CATEGORY_MOVIES -> cache.movies.filter { categoryId == null || it.categoryId == categoryId }
        else -> cache.series.filter { categoryId == null || it.categoryId == categoryId }
    }
}

private fun itemKey(item: Any): String = when (item) {
    is LiveChannel -> "l-${item.id}"
    is Movie -> "m-${item.id}"
    is Series -> "s-${item.id}"
    else -> item.toString()
}

private fun itemMatches(item: Any, query: String): Boolean {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return true
    return when (item) {
        is LiveChannel -> item.name.lowercase().contains(q)
        is Movie -> item.name.lowercase().contains(q) || item.genre.lowercase().contains(q)
        is Series -> item.name.lowercase().contains(q) || item.genre.lowercase().contains(q)
        else -> false
    }
}

@Composable
fun CategoryItemsScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    type: String,
    categoryId: String?,
    categoryName: String?,
    onBack: () -> Unit,
    onOpen: (AppScreen) -> Unit,
    onOpenPlus: () -> Unit = {},
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var layoutMenu by remember { mutableStateOf(false) }
    val cache = state.library.readyCache(state)
    val title = categoryName?.takeIf { it.isNotBlank() } ?: categoryNameOf(cache, type, categoryId) ?: stringResource(categoryTitleRes(type))
    val isLive = type == CatalogPolicy.CATEGORY_LIVE
    val useGrid = if (isLive) state.settings.channelLayout == ChannelLayout.GRID else state.settings.titleLayout != TitleLayout.WIDE_ROWS
    val columns = if (isLive) 2 else if (state.settings.titleLayout == TitleLayout.POSTER_GRID) 3 else 2

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(
            title = title,
            onBack = onBack,
            actions = {
                if (isLive) {
                    IconButton(onClick = {
                        if (state.plusActive) {
                            context.startActivity(MultiViewActivity.intent(context))
                        } else {
                            Toast.makeText(context, context.getString(R.string.plus_requires_message, context.getString(R.string.multiview_open)), Toast.LENGTH_SHORT).show()
                            onOpenPlus()
                        }
                    }) {
                        Icon(Icons.Default.GridView, contentDescription = stringResource(R.string.multiview_open), tint = if (state.plusActive) AccentOrange else SoftText)
                    }
                }
                Box {
                    IconButton(onClick = { layoutMenu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.catalog_layout_title), tint = MaterialTheme.colorScheme.onBackground)
                    }
                    DropdownMenu(expanded = layoutMenu, onDismissRequest = { layoutMenu = false }) {
                        if (isLive) {
                            LayoutMenuItem(stringResource(R.string.layout_channel_list), state.settings.channelLayout == ChannelLayout.LIST) {
                                layoutMenu = false
                                viewModel.updateSettings { it.copy(channelLayout = ChannelLayout.LIST) }
                            }
                            LayoutMenuItem(stringResource(R.string.layout_channel_grid), state.settings.channelLayout == ChannelLayout.GRID) {
                                layoutMenu = false
                                viewModel.updateSettings { it.copy(channelLayout = ChannelLayout.GRID) }
                            }
                        } else {
                            LayoutMenuItem(stringResource(R.string.layout_wide_rows), state.settings.titleLayout == TitleLayout.WIDE_ROWS) {
                                layoutMenu = false
                                viewModel.updateSettings { it.copy(titleLayout = TitleLayout.WIDE_ROWS) }
                            }
                            LayoutMenuItem(stringResource(R.string.layout_compact_cards), state.settings.titleLayout == TitleLayout.COMPACT_CARDS) {
                                layoutMenu = false
                                viewModel.updateSettings { it.copy(titleLayout = TitleLayout.COMPACT_CARDS) }
                            }
                            LayoutMenuItem(stringResource(R.string.layout_poster_grid), state.settings.titleLayout == TitleLayout.POSTER_GRID) {
                                layoutMenu = false
                                viewModel.updateSettings { it.copy(titleLayout = TitleLayout.POSTER_GRID) }
                            }
                        }
                    }
                }
            },
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.catalog_search_placeholder)) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        )
        if (cache == null) {
            StateMessage(
                title = stringResource(R.string.state_loading),
                message = "",
                loading = true,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val all = libraryItems(cache, type, categoryId?.takeIf { it.isNotBlank() })
            val filtered = all.filter { itemMatches(it, query) }
            if (filtered.isEmpty()) {
                StateMessage(
                    title = stringResource(R.string.state_no_results),
                    message = if (query.isBlank()) stringResource(R.string.state_empty_message) else "",
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (useGrid) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    gridItems(filtered, key = { itemKey(it) }) { item ->
                        when (item) {
                            is LiveChannel -> ChannelGridTile(
                                channel = item,
                                favorite = viewModel.isFavorite(CatalogPolicy.CATEGORY_LIVE, item.id),
                                onClick = { launchPlayback(context, PlaybackItem.live(item), channel = item) },
                                onFavorite = { viewModel.toggleFavorite(CatalogPolicy.CATEGORY_LIVE, item.id, item.name, item.icon) },
                            )
                            is Movie -> PosterCard(
                                title = item.name,
                                image = item.icon,
                                showTitle = state.settings.showPosterTitles,
                                shadow = state.settings.posterShadow,
                                subtitle = listOf(item.year, item.rating).filter { it.isNotBlank() }.joinToString(" · "),
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { onOpen(AppScreen.MovieDetails(item)) },
                            )
                            is Series -> PosterCard(
                                title = item.name,
                                image = item.cover,
                                showTitle = state.settings.showPosterTitles,
                                shadow = state.settings.posterShadow,
                                subtitle = listOf(item.releaseDate, item.rating).filter { it.isNotBlank() }.joinToString(" · "),
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { onOpen(AppScreen.SeriesDetails(item)) },
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp),
                ) {
                    items(filtered, key = { itemKey(it) }) { item ->
                        when (item) {
                            is LiveChannel -> ChannelListRow(
                                channel = item,
                                favorite = viewModel.isFavorite(CatalogPolicy.CATEGORY_LIVE, item.id),
                                onClick = { launchPlayback(context, PlaybackItem.live(item), channel = item) },
                                onFavorite = { viewModel.toggleFavorite(CatalogPolicy.CATEGORY_LIVE, item.id, item.name, item.icon) },
                            )
                            is Movie -> WideTitleRow(
                                title = item.name,
                                image = item.icon,
                                meta = listOf(item.year, item.genre, item.rating).filter { it.isNotBlank() }.joinToString(" · "),
                                onClick = { onOpen(AppScreen.MovieDetails(item)) },
                            )
                            is Series -> WideTitleRow(
                                title = item.name,
                                image = item.cover,
                                meta = listOf(item.releaseDate, item.genre, item.rating).filter { it.isNotBlank() }.joinToString(" · "),
                                onClick = { onOpen(AppScreen.SeriesDetails(item)) },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun categoryNameOf(cache: LibraryCache?, type: String, categoryId: String?): String? {
    if (cache == null || categoryId.isNullOrBlank()) return null
    return categoriesOf(cache, type).firstOrNull { it.id == categoryId }?.name
}

@Composable
private fun LayoutMenuItem(label: String, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        trailingIcon = { if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = AccentOrange) },
        onClick = onClick,
    )
}

@Composable
fun ManageCategoriesScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    type: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val cache = state.library.readyCache(state)
    val categories = cache?.let { categoriesOf(it, type) }.orEmpty()
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(title = stringResource(R.string.catalog_manage_categories_title), onBack = onBack)
        Text(
            stringResource(R.string.catalog_manage_categories_hint),
            color = SoftText,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        if (!state.plusActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x22F58A2E))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = AccentOrange, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.catalog_plus_required), color = Color(0xFFFFC48A), fontSize = 12.sp)
            }
        }
        if (categories.isEmpty()) {
            StateMessage(
                title = stringResource(R.string.state_empty_title),
                message = stringResource(R.string.state_empty_message),
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val ordered = CatalogPolicy.allCategoriesOrdered(categories, type, state.prefs)
            val canReorder = state.plusActive
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp)) {
                items(ordered, key = { it.id }) { category ->
                    val hidden = CatalogPolicy.isCategoryHidden(state.prefs, type, category.id)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(category.name, color = MaterialTheme.colorScheme.onBackground, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (hidden) {
                                Text(stringResource(R.string.catalog_category_hidden), color = AccentOrange, fontSize = 11.sp)
                            }
                        }
                        IconButton(
                            onClick = {
                                if (canReorder) {
                                    viewModel.moveCategory(type, categories, category.id, -1)
                                } else {
                                    Toast.makeText(context, context.getString(R.string.catalog_plus_required), Toast.LENGTH_SHORT).show()
                                }
                            },
                        ) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = stringResource(R.string.catalog_move_up), tint = if (canReorder) MaterialTheme.colorScheme.onSurface else SoftText.copy(alpha = 0.4f))
                        }
                        IconButton(
                            onClick = {
                                if (canReorder) {
                                    viewModel.moveCategory(type, categories, category.id, 1)
                                } else {
                                    Toast.makeText(context, context.getString(R.string.catalog_plus_required), Toast.LENGTH_SHORT).show()
                                }
                            },
                        ) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = stringResource(R.string.catalog_move_down), tint = if (canReorder) MaterialTheme.colorScheme.onSurface else SoftText.copy(alpha = 0.4f))
                        }
                        Switch(
                            checked = !hidden,
                            onCheckedChange = { visible -> viewModel.setCategoryHidden(type, category.id, !visible) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF1D0F02), checkedTrackColor = AccentOrange),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SearchScreenHost(
    state: AppUiState,
    viewModel: AppViewModel,
    onOpen: (AppScreen) -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(SearchFilter.ALL) }
    val cache = state.library.readyCache(state)
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(title = stringResource(R.string.search_title))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterPill(stringResource(R.string.search_filter_all), filter == SearchFilter.ALL, { filter = SearchFilter.ALL })
            FilterPill(stringResource(R.string.home_live), filter == SearchFilter.LIVE, { filter = SearchFilter.LIVE })
            FilterPill(stringResource(R.string.home_movies), filter == SearchFilter.MOVIES, { filter = SearchFilter.MOVIES })
            FilterPill(stringResource(R.string.home_series), filter == SearchFilter.SERIES, { filter = SearchFilter.SERIES })
        }
        if (cache == null) {
            StateMessage(
                title = stringResource(if (state.library is LibraryState.Error) R.string.state_error_title else R.string.state_loading),
                message = (state.library as? LibraryState.Error)?.message ?: "",
                loading = state.library is LibraryState.Loading,
                modifier = Modifier.fillMaxSize(),
            )
            return@Column
        }
        val results = remember(query, filter, cache) { CatalogPolicy.search(cache, query, filter) }
        if (query.isBlank()) {
            StateMessage(
                title = stringResource(R.string.search_title),
                message = stringResource(R.string.search_empty_prompt),
                modifier = Modifier.fillMaxSize(),
            )
        } else if (results.totalCount == 0 && results.categories.isEmpty()) {
            StateMessage(
                title = stringResource(R.string.state_no_results),
                message = "",
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                item {
                    Text(
                        stringResource(R.string.search_results_count, results.totalCount),
                        color = SoftText,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }
                if (results.categories.isNotEmpty()) {
                    item { SectionHeader(title = stringResource(R.string.search_section_categories)) }
                    items(results.categories, key = { "c-${it.type}-${it.category.id}" }) { hit ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 3.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { onOpen(AppScreen.CategoryItems(hit.type, hit.category.id, hit.category.name)) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                when (hit.type) {
                                    CatalogPolicy.CATEGORY_LIVE -> Icons.Default.LiveTv
                                    CatalogPolicy.CATEGORY_MOVIES -> Icons.Default.Movie
                                    else -> Icons.Default.Tv
                                },
                                contentDescription = null,
                                tint = AccentOrange,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(hit.category.name, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            Text(stringResource(R.string.action_see_all), color = AccentOrange, fontSize = 12.sp)
                        }
                    }
                }
                if (results.channels.isNotEmpty()) {
                    item { SectionHeader(title = stringResource(R.string.search_section_channels, results.channels.size)) }
                    items(results.channels, key = { "l-${it.id}" }) { channel ->
                        ChannelListRow(
                            channel = channel,
                            favorite = viewModel.isFavorite(CatalogPolicy.CATEGORY_LIVE, channel.id),
                            onClick = { launchPlayback(context, PlaybackItem.live(channel), channel = channel) },
                            onFavorite = { viewModel.toggleFavorite(CatalogPolicy.CATEGORY_LIVE, channel.id, channel.name, channel.icon) },
                        )
                    }
                }
                if (results.movies.isNotEmpty()) {
                    item { SectionHeader(title = stringResource(R.string.search_section_movies, results.movies.size)) }
                    items(results.movies, key = { "m-${it.id}" }) { movie ->
                        WideTitleRow(
                            title = movie.name,
                            image = movie.icon,
                            meta = listOf(movie.year, movie.genre, movie.rating).filter { it.isNotBlank() }.joinToString(" · "),
                            onClick = { onOpen(AppScreen.MovieDetails(movie)) },
                        )
                    }
                }
                if (results.series.isNotEmpty()) {
                    item { SectionHeader(title = stringResource(R.string.search_section_series, results.series.size)) }
                    items(results.series, key = { "s-${it.id}" }) { series ->
                        WideTitleRow(
                            title = series.name,
                            image = series.cover,
                            meta = listOf(series.releaseDate, series.genre, series.rating).filter { it.isNotBlank() }.joinToString(" · "),
                            onClick = { onOpen(AppScreen.SeriesDetails(series)) },
                        )
                    }
                }
            }
        }
    }
}
