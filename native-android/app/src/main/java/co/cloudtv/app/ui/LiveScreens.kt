package co.cloudtv.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import co.cloudtv.app.R
import co.cloudtv.app.data.CatalogPolicy
import co.cloudtv.app.data.Category
import co.cloudtv.app.data.ChannelSort
import co.cloudtv.app.data.EpgProgramme
import co.cloudtv.app.data.LibraryCache
import co.cloudtv.app.data.LibraryState
import co.cloudtv.app.data.LiveChannel
import co.cloudtv.app.ui.theme.AccentOrange
import co.cloudtv.app.ui.theme.AppText
import co.cloudtv.app.util.formatClockTime
import kotlin.math.roundToInt

@Composable
fun CategoriesScreen(
    state: AppUiState,
    onManage: () -> Unit,
    onOpenCategory: (Category) -> Unit,
) {
    val cache = (state.library as? LibraryState.Ready)?.cache
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.categories_title),
                style = AppText.screenTitle,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onManage) {
                Icon(
                    Icons.Default.Tune,
                    contentDescription = stringResource(R.string.categories_manage),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
        if (cache == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                LoadingState(title = stringResource(R.string.common_loading), subtitle = "")
            }
            return@Column
        }
        val categories = CatalogPolicy.visibleCategories(cache.categories, state.prefs)
        val counts = remember(cache.channels) { cache.channels.groupingBy { it.categoryId }.eachCount() }
        if (categories.isEmpty()) {
            EmptyState(
                icon = Icons.Default.Tv,
                title = stringResource(R.string.categories_title),
                message = stringResource(R.string.home_empty_message),
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                gridItems(categories, key = { it.id }) { category ->
                    CategoryTile(
                        category = category,
                        channelCount = counts[category.id] ?: 0,
                        onClick = { onOpenCategory(category) },
                    )
                }
            }
        }
    }
}

@Composable
fun ChannelListScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    category: Category,
    onBack: () -> Unit,
    onOpenGuide: (LiveChannel) -> Unit,
) {
    val context = LocalContext.current
    val cache = (state.library as? LibraryState.Ready)?.cache
    var query by remember { mutableStateOf("") }
    var sortMenu by remember { mutableStateOf(false) }
    val settings = state.settings
    val channels = remember(cache?.channels, category.id) {
        cache?.channels?.filter { it.categoryId == category.id }.orEmpty()
    }
    val sorted = remember(channels, settings.channelSort, state.prefs) {
        CatalogPolicy.sortChannels(channels, settings.channelSort, state.prefs)
    }
    val filtered = remember(sorted, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) sorted else sorted.filter { it.name.lowercase().contains(q) }
    }

    LaunchedEffect(sorted, settings.showCurrentProgramme, settings.epgEnabled, settings.powerSaving) {
        viewModel.loadProgrammeNames(sorted)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopBar(
            title = category.name,
            onBack = onBack,
            actions = {
                Box {
                    IconButton(onClick = { sortMenu = true }) {
                        Icon(
                            Icons.Default.Sort,
                            contentDescription = stringResource(R.string.channels_sort),
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        SortMenuItem(
                            label = stringResource(R.string.channels_sort_default),
                            selected = settings.channelSort == ChannelSort.DEFAULT,
                        ) {
                            sortMenu = false
                            viewModel.updateSettings { it.copy(channelSort = ChannelSort.DEFAULT) }
                        }
                        SortMenuItem(
                            label = stringResource(R.string.channels_sort_name),
                            selected = settings.channelSort == ChannelSort.NAME_AZ,
                        ) {
                            sortMenu = false
                            viewModel.updateSettings { it.copy(channelSort = ChannelSort.NAME_AZ) }
                        }
                        SortMenuItem(
                            label = stringResource(R.string.channels_sort_favourites),
                            selected = settings.channelSort == ChannelSort.FAVOURITES_FIRST,
                        ) {
                            sortMenu = false
                            viewModel.updateSettings { it.copy(channelSort = ChannelSort.FAVOURITES_FIRST) }
                        }
                        SortMenuItem(
                            label = stringResource(R.string.channels_sort_recent),
                            selected = settings.channelSort == ChannelSort.RECENT_FIRST,
                        ) {
                            sortMenu = false
                            viewModel.updateSettings { it.copy(channelSort = ChannelSort.RECENT_FIRST) }
                        }
                    }
                }
                IconButton(onClick = {
                    viewModel.updateSettings {
                        it.copy(
                            channelLayout = if (it.channelLayout == co.cloudtv.app.data.ChannelLayout.LIST)
                                co.cloudtv.app.data.ChannelLayout.GRID else co.cloudtv.app.data.ChannelLayout.LIST
                        )
                    }
                }) {
                    Icon(
                        if (settings.channelLayout == co.cloudtv.app.data.ChannelLayout.LIST) Icons.Default.GridView
                        else Icons.Default.FormatListBulleted,
                        contentDescription = if (settings.channelLayout == co.cloudtv.app.data.ChannelLayout.LIST)
                            stringResource(R.string.channels_layout_grid) else stringResource(R.string.channels_layout_list),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            },
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.channels_search_hint, category.name)) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AccentOrange,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                cursorColor = AccentOrange,
                focusedTextColor = MaterialTheme.colorScheme.onBackground,
                unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
        )
        if (channels.isEmpty()) {
            EmptyState(
                icon = Icons.Default.Tv,
                title = stringResource(R.string.channels_empty),
                message = stringResource(R.string.channels_empty_message),
                modifier = Modifier.fillMaxSize(),
            )
            return@Column
        }
        if (filtered.isEmpty()) {
            EmptyState(
                icon = Icons.Default.Search,
                title = stringResource(R.string.channels_no_results),
                message = stringResource(R.string.channels_no_results_message, query.trim(), category.name),
                modifier = Modifier.fillMaxSize(),
            )
            return@Column
        }
        val showProgramme = settings.showCurrentProgramme && settings.epgEnabled && !settings.powerSaving
        if (settings.channelLayout == co.cloudtv.app.data.ChannelLayout.GRID) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 104.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                gridItems(filtered, key = { it.id }) { channel ->
                    ChannelTile(
                        channel = channel,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { launchLive(context, channel) },
                        onLongClick = { viewModel.toggleFavorite(channel) },
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(filtered, key = { it.id }) { channel ->
                    val secondary = if (showProgramme) {
                        state.programmeNames[channel.id]?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.channels_secondary_live)
                    } else stringResource(R.string.channels_secondary_live)
                    ChannelRow(
                        channel = channel,
                        secondaryText = secondary,
                        showNumber = settings.showChannelNumbers,
                        showGuideButton = settings.epgEnabled,
                        isFavorite = state.prefs.favorites.any { it.id == channel.id },
                        onClick = { launchLive(context, channel) },
                        onGuide = { onOpenGuide(channel) },
                        onToggleFavorite = { viewModel.toggleFavorite(channel) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SortMenuItem(label: String, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label, style = AppText.body) },
        trailingIcon = {
            if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = AccentOrange)
        },
        onClick = onClick,
    )
}

@Composable
fun ManageCategoriesOverlay(
    state: AppUiState,
    viewModel: AppViewModel,
    onDismiss: () -> Unit,
) {
    BackHandler(enabled = true) { onDismiss() }
    val cache = (state.library as? LibraryState.Ready)?.cache
    val ordered = remember(cache?.categories, state.prefs.categoryOrder) {
        CatalogPolicy.allCategoriesOrdered(cache?.categories.orEmpty(), state.prefs)
    }
    val counts = remember(cache?.channels) { cache?.channels.orEmpty().groupingBy { it.categoryId }.eachCount() }
    var editing by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 6.dp)) {
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterStart)) {
                    Text(stringResource(R.string.action_done), style = AppText.body, color = AccentOrange)
                }
                Text(
                    text = stringResource(R.string.manage_categories_title),
                    style = AppText.rowTitle,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.align(Alignment.Center),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (ordered.isNotEmpty()) {
                    TextButton(
                        onClick = { editing = !editing },
                        modifier = Modifier.align(Alignment.CenterEnd),
                    ) {
                        Text(
                            text = stringResource(if (editing) R.string.action_done else R.string.manage_categories_reorder),
                            style = AppText.body,
                            color = AccentOrange,
                        )
                    }
                }
            }
            if (ordered.isEmpty()) {
                EmptyState(
                    icon = Icons.Default.Tv,
                    title = stringResource(R.string.manage_categories_title),
                    message = stringResource(R.string.manage_categories_empty),
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (editing) {
                DraggableCategoryList(
                    categories = ordered,
                    counts = counts,
                    onOrderChanged = { ids -> viewModel.setCategoryOrder(ids) },
                )
                Text(
                    text = stringResource(R.string.manage_categories_footnote),
                    style = AppText.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 20.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface),
                    ) {
                        ordered.forEachIndexed { index, category ->
                            val hidden = CatalogPolicy.isCategoryHidden(state.prefs, category.id)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(category.name, style = AppText.body, color = MaterialTheme.colorScheme.onBackground, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = if ((counts[category.id] ?: 0) == 1) stringResource(R.string.channel_count_one)
                                        else stringResource(R.string.channel_count, counts[category.id] ?: 0),
                                        style = AppText.caption,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = hidden,
                                    onCheckedChange = { value -> viewModel.setCategoryHidden(category.id, value) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = AccentOrange,
                                        uncheckedThumbColor = Color.White,
                                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        uncheckedBorderColor = Color.Transparent,
                                    ),
                                )
                            }
                            if (index < ordered.lastIndex) SettingsDivider()
                        }
                    }
                    Text(
                        text = stringResource(R.string.manage_categories_footnote),
                        style = AppText.caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

private val ReorderRowHeight = 74.dp

@Composable
private fun DraggableCategoryList(
    categories: List<Category>,
    counts: Map<String, Int>,
    onOrderChanged: (List<String>) -> Unit,
) {
    var local by remember(categories) { mutableStateOf(categories) }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(0f) }
    val rowHeightPx = with(LocalDensity.current) { ReorderRowHeight.toPx() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        for (category in local) {
            val isDragging = draggingId == category.id
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ReorderRowHeight)
                    .zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer { translationY = if (isDragging) dragOffset else 0f }
                    .padding(vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isDragging) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface)
                    .border(
                        width = if (isDragging) 1.5.dp else 0.dp,
                        color = if (isDragging) AccentOrange else Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                    )
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(category.name, style = AppText.body, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = if ((counts[category.id] ?: 0) == 1) stringResource(R.string.channel_count_one)
                        else stringResource(R.string.channel_count, counts[category.id] ?: 0),
                        style = AppText.caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    Icons.Default.DragHandle,
                    contentDescription = stringResource(R.string.manage_categories_drag),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .pointerInput(category.id) {
                            detectDragGestures(
                                onDragStart = {
                                    draggingId = category.id
                                    dragOffset = 0f
                                },
                                onDragEnd = {
                                    draggingId = null
                                    dragOffset = 0f
                                    onOrderChanged(local.map { it.id })
                                },
                                onDragCancel = {
                                    draggingId = null
                                    dragOffset = 0f
                                    onOrderChanged(local.map { it.id })
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    if (draggingId != category.id) return@detectDragGestures
                                    dragOffset += dragAmount.y
                                    val currentIndex = local.indexOfFirst { it.id == category.id }
                                    if (currentIndex < 0) return@detectDragGestures
                                    val delta = (dragOffset / rowHeightPx).roundToInt()
                                    if (delta != 0) {
                                        val target = (currentIndex + delta).coerceIn(0, local.lastIndex)
                                        if (target != currentIndex) {
                                            val mutable = local.toMutableList()
                                            val moved = mutable.removeAt(currentIndex)
                                            mutable.add(target, moved)
                                            local = mutable
                                            dragOffset -= (target - currentIndex) * rowHeightPx
                                        }
                                    }
                                },
                            )
                        },
                )
            }
        }
    }
}

@Composable
fun ChannelGuideOverlay(
    channel: LiveChannel,
    state: AppUiState,
    viewModel: AppViewModel,
    onDismiss: () -> Unit,
) {
    BackHandler(enabled = true) { onDismiss() }
    val context = LocalContext.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var programmes by remember { mutableStateOf<List<EpgProgramme>>(emptyList()) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(channel.id, reloadKey) {
        loading = true
        error = null
        val result = if (state.settings.epgEnabled) viewModel.loadChannelGuide(channel, force = reloadKey > 0)
        else Result.success(emptyList())
        programmes = result.getOrNull().orEmpty().sortedBy { it.startMs }
        error = result.exceptionOrNull()?.message
        loading = false
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopBar(
                title = stringResource(R.string.guide_title),
                actions = {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_done), style = AppText.body, color = AccentOrange)
                    }
                },
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChannelLogo(url = channel.icon, initials = channel.initials, size = 44.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = channel.name,
                        style = AppText.rowTitle.copy(fontSize = 17.sp),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (channel.tvArchive && state.settings.epgEnabled) {
                        Text(
                            text = stringResource(R.string.guide_replays_supported),
                            style = AppText.caption,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            when {
                loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingState(title = stringResource(R.string.common_loading), subtitle = "")
                }
                programmes.isEmpty() -> EmptyState(
                    icon = Icons.Default.CalendarMonth,
                    title = stringResource(R.string.guide_empty_title),
                    message = if (error != null) stringResource(R.string.guide_error_message) else stringResource(R.string.guide_empty_message),
                    actionLabel = if (error != null) stringResource(R.string.action_retry) else null,
                    onAction = if (error != null) ({ reloadKey++ }) else null,
                    modifier = Modifier.fillMaxSize(),
                )
                else -> {
                    Text(
                        text = stringResource(R.string.guide_whats_on),
                        style = AppText.title3,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    )
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
                    ) {
                        items(programmes, key = { "${it.startMs}-${it.title}" }) { programme ->
                            GuideProgrammeRow(
                                programme = programme,
                                channel = channel,
                                onWatchReplay = {
                                    val url = viewModel.catchupUrl(channel, programme)
                                    if (url != null) {
                                        onDismiss()
                                        launchLive(context, channel, streamUrlOverride = url, isReplay = true)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideProgrammeRow(
    programme: EpgProgramme,
    channel: LiveChannel,
    onWatchReplay: () -> Unit,
) {
    val now = System.currentTimeMillis()
    val onNow = programme.isOnNow(now)
    val ended = programme.isEnded(now)
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Column(modifier = Modifier.width(54.dp)) {
            Text(
                text = formatClockTime(programme.startMs),
                style = AppText.caption.copy(fontWeight = FontWeight.SemiBold),
                color = if (ended) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = formatClockTime(programme.stopMs),
                style = AppText.caption2,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = programme.title,
                    style = AppText.rowTitle,
                    color = if (ended) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (onNow) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(AccentOrange)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.guide_on_now),
                            style = AppText.caption2Bold,
                            color = Color.White,
                        )
                    }
                }
            }
            if (programme.description.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = programme.description,
                    style = AppText.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onNow) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { programme.progress(now) },
                    color = AccentOrange,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                )
            }
            if (ended && channel.tvArchive && programme.hasArchive) {
                Spacer(Modifier.height(8.dp))
                BorderedButton(
                    text = stringResource(R.string.guide_watch_replay),
                    onClick = onWatchReplay,
                    icon = Icons.Default.Replay,
                )
            }
        }
    }
}
