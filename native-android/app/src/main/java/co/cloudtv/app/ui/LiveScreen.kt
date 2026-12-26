package co.cloudtv.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import co.cloudtv.app.R
import co.cloudtv.app.data.CatalogError
import co.cloudtv.app.data.CatalogState
import co.cloudtv.app.data.HeroSlide
import co.cloudtv.app.ui.theme.AppText
import co.cloudtv.app.ui.theme.CloudTvOutline
import co.cloudtv.app.ui.theme.CloudTvRed
import co.cloudtv.app.ui.theme.LocalIsTv
import co.cloudtv.app.util.formatCount
import co.cloudtv.app.util.gridColumnsForWidthDp
import kotlinx.coroutines.delay

@Composable
fun LiveScreen(
    state: AppUiState,
    onRefresh: () -> Unit,
    onOpenCategory: (String) -> Unit,
    onOpenFavorites: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when (val catalogState = state.catalog) {
            CatalogState.Loading -> Box(Modifier.fillMaxSize().statusBarsPadding()) {
                LoadingState()
            }
            is CatalogState.Error -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BrandMark()
                    Spacer(Modifier.weight(1f))
                    RefreshIconButton(refreshing = false, onClick = onRefresh)
                }
                ErrorState(error = catalogState.error, onRetry = onRefresh)
            }
            is CatalogState.Ready -> LiveContent(
                state = state,
                catalogState = catalogState,
                query = query,
                onQueryChange = { query = it },
                onRefresh = onRefresh,
                onOpenCategory = onOpenCategory,
                onOpenFavorites = onOpenFavorites,
            )
        }
    }
}

@Composable
private fun LiveContent(
    state: AppUiState,
    catalogState: CatalogState.Ready,
    query: String,
    onQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenCategory: (String) -> Unit,
    onOpenFavorites: () -> Unit,
) {
    val catalog = catalogState.catalog
    val isTv = LocalIsTv.current
    val categories = remember(catalog, query) { catalog.categoriesMatching(query) }
    val firstFocus = remember { FocusRequester() }
    var firstCardFocused by remember { mutableStateOf(false) }

    LaunchedEffect(isTv, categories.isNotEmpty()) {
        if (isTv && categories.isNotEmpty()) {
            repeat(40) {
                if (!firstCardFocused) {
                    runCatching { firstFocus.requestFocus() }
                }
                delay(150)
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        val widthDp = maxWidth.value.toInt()
        val landscape = isTv || maxWidth > maxHeight
        val columns = if (landscape) {
            when {
                widthDp >= 1400 -> 5
                widthDp >= 600 -> 4
                else -> 3
            }
        } else {
            gridColumnsForWidthDp(widthDp)
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            if (landscape) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BrandMark(markSize = 28.dp)
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = stringResource(R.string.live_title),
                            style = AppText.screenTitle,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(12.dp))
                        LiveCountRow(catalog.channels.size)
                        Spacer(Modifier.width(12.dp))
                        RefreshIconButton(refreshing = catalogState.refreshing, onClick = onRefresh)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SearchField(
                            value = query,
                            onValueChange = onQueryChange,
                            placeholder = stringResource(R.string.live_category_search_hint),
                            modifier = Modifier.weight(1f),
                        )
                        if (query.isBlank()) {
                            ShortcutPill(
                                icon = Icons.Default.Favorite,
                                label = stringResource(R.string.live_favorites_shortcut),
                                count = state.favorites.size,
                                onClick = onOpenFavorites,
                            )
                        }
                    }
                    if (catalogState.error != null) {
                        Spacer(Modifier.height(10.dp))
                        RefreshErrorBanner()
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BrandMark()
                        Spacer(Modifier.weight(1f))
                        RefreshIconButton(refreshing = catalogState.refreshing, onClick = onRefresh)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.live_title),
                        style = AppText.bigTitle,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    LiveCountRow(catalog.channels.size)
                    Spacer(Modifier.height(14.dp))
                    SearchField(
                        value = query,
                        onValueChange = onQueryChange,
                        placeholder = stringResource(R.string.live_category_search_hint),
                    )
                    if (catalogState.error != null) {
                        Spacer(Modifier.height(10.dp))
                        RefreshErrorBanner()
                    }
                }
            }
        }

        if (query.isBlank() && catalog.heroSlides.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    SectionHeader(
                        title = stringResource(R.string.live_featured),
                        modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
                    )
                    HeroRail(slides = catalog.heroSlides)
                }
            }
        }

        if (query.isBlank() && !landscape) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    ShortcutPill(
                        icon = Icons.Default.Favorite,
                        label = stringResource(R.string.live_favorites_shortcut),
                        count = state.favorites.size,
                        onClick = onOpenFavorites,
                    )
                }
            }
        }

        if (categories.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                if (query.isNotBlank()) {
                    EmptyState(
                        icon = Icons.Default.SearchOff,
                        title = stringResource(R.string.live_category_search_empty_title),
                        message = stringResource(R.string.live_category_search_empty_message, query.trim()),
                    )
                } else {
                    EmptyState(
                        icon = Icons.Default.LiveTv,
                        title = stringResource(R.string.live_categories_empty_title),
                        message = stringResource(R.string.live_categories_empty_message),
                    )
                }
            }
        } else {
            itemsIndexed(categories, key = { _, category -> category.name }) { index, category ->
                if (isTv && index == 0) {
                    LaunchedEffect(Unit) {
                        repeat(12) {
                            if (!firstCardFocused) {
                                runCatching { firstFocus.requestFocus() }
                            }
                            delay(120)
                        }
                    }
                }
                CategoryCard(
                    category = category,
                    countText = channelCountLabel(category.channelCount),
                    onClick = { onOpenCategory(category.name) },
                    modifier = if (isTv && index == 0) Modifier.focusRequester(firstFocus) else Modifier,
                    aspectRatio = if (landscape) 1.35f else 1.12f,
                    onFocusChanged = { focused ->
                        if (index == 0) firstCardFocused = focused
                    },
                )
            }
        }
        }
    }
}

@Composable
private fun LiveCountRow(count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(CloudTvRed),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = channelCountLabel(count),
            style = AppText.footnote,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun RefreshErrorBanner() {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CloudTvRed.copy(alpha = 0.12f))
            .border(1.dp, CloudTvRed.copy(alpha = 0.35f), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            tint = CloudTvRed,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.live_refresh_failed),
            style = AppText.footnote,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ShortcutPill(
    icon: ImageVector,
    label: String,
    count: Int,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) CloudTvRed else CloudTvOutline,
                shape = CircleShape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = CloudTvRed,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = AppText.rowTitle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        if (count > 0) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(CloudTvRed)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text(
                    text = formatCount(count),
                    style = AppText.badge,
                    color = Color.White,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun HeroRail(slides: List<HeroSlide>) {
    val context = LocalContext.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(slides, key = { it.id }) { slide ->
            HeroCard(
                slide = slide,
                onOpenUrl = { url ->
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                },
            )
        }
    }
}

@Composable
private fun HeroCard(slide: HeroSlide, onOpenUrl: (String) -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val enabled = !slide.buttonUrl.isNullOrBlank()
    Box(
        modifier = Modifier
            .width(280.dp)
            .height(158.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF23262E), Color(0xFF0D0F13))))
            .border(1.dp, CloudTvOutline, shape)
            .clickable(enabled = enabled, role = Role.Button) {
                slide.buttonUrl?.let(onOpenUrl)
            },
    ) {
        slide.imageUrl?.let { imageUrl ->
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(imageUrl).crossfade(true).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {},
                error = {},
                success = { SubcomposeAsyncImageContent() },
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Transparent,
                            0.45f to Color.Black.copy(alpha = 0.35f),
                            1f to Color.Black.copy(alpha = 0.9f),
                        )
                    )
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(14.dp),
        ) {
            if (slide.subtitle.isNotBlank()) {
                Text(
                    text = slide.subtitle.uppercase(),
                    style = AppText.caption2Bold,
                    color = CloudTvRed,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
            }
            Text(
                text = slide.title,
                style = AppText.rowTitle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!slide.buttonText.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = slide.buttonText,
                    style = AppText.caption,
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
