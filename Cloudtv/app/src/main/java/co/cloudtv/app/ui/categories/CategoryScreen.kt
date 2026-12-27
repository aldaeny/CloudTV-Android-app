package co.cloudtv.app.ui.categories

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.cloudtv.app.AppContainer
import co.cloudtv.app.R
import co.cloudtv.app.data.CatalogLoad
import co.cloudtv.app.data.source.ChannelsCatalog
import co.cloudtv.app.ui.components.CloudBackground
import co.cloudtv.app.ui.components.CloudBrandHeader
import co.cloudtv.app.ui.components.CloudCatalogErrorBanner
import co.cloudtv.app.ui.components.CloudCategoryCard
import co.cloudtv.app.ui.components.CloudEmptyState
import co.cloudtv.app.ui.components.CloudHeroCarousel
import co.cloudtv.app.ui.components.CloudIconButton
import co.cloudtv.app.ui.components.HeroPage
import co.cloudtv.app.ui.components.channelCountLabel
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudDimensions
import co.cloudtv.app.ui.theme.CloudMotion
import co.cloudtv.app.ui.theme.CloudTypography
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Home, rebuilt to the owner's reference: the header bar (menu, centred CLOUDTV brand,
 * search), the full-bleed hero carousel (CMS slide first, then the owner posters under
 * assets/hero/, rotating quietly every 10 s), and the "الأقسام الأكثر زيارة" section — a
 * two-column grid of section cards backed by the section's real CMS artwork, ordered by
 * how often each section was actually opened locally (never-opened sections keep their
 * CMS order after the visited ones).
 */
@Composable
fun CategoryScreen(
    container: AppContainer,
    onOpenCategory: (String) -> Unit,
    onOpenChannel: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    val allChannels by ChannelsCatalog.channelsState.collectAsStateWithLifecycle()
    val catalogLoad by container.catalog.load.collectAsStateWithLifecycle()
    val heroSlides by container.catalog.hero.collectAsStateWithLifecycle()
    val visits by container.categoryVisits.visits.collectAsStateWithLifecycle()

    // Owner-supplied posters under assets/hero/ join the CMS hero slide in the quiet
    // carousel; the folder is optional, so an empty or missing folder is not an error.
    val context = LocalContext.current
    val posterAssets = remember {
        runCatching {
            context.assets.list("hero")
                .orEmpty()
                .filter { it.endsWith(".jpg") || it.endsWith(".jpeg") || it.endsWith(".png") || it.endsWith(".webp") }
                .sorted()
        }.getOrDefault(emptyList())
    }
    val heroPages = remember(heroSlides, posterAssets) {
        buildList {
            heroSlides.firstOrNull()?.let {
                add(HeroPage(model = it.imageUrl, title = it.title, subtitle = it.subtitle))
            }
            posterAssets.forEach { asset ->
                add(HeroPage(model = "file:///android_asset/hero/$asset"))
            }
        }
    }
    val categories = remember(allChannels) { ChannelsCatalog.categories }
    val sortedCategories = categories
        .sortedByDescending { visits[it.id] ?: 0 }
        .chunked(2)

    // The real channel count counts up when the catalog arrives — the number is always
    // the CMS count, only the way it appears is animated.
    val counter = remember { Animatable(0f) }
    LaunchedEffect(allChannels.size) {
        counter.snapTo(0f)
        counter.animateTo(
            targetValue = allChannels.size.toFloat(),
            animationSpec = tween(durationMillis = CloudMotion.COUNT_UP_MS, easing = FastOutSlowInEasing),
        )
    }

    Box(Modifier.fillMaxSize()) {
        CloudBackground()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .testTag("home_list"),
            contentPadding = PaddingValues(bottom = CloudDimensions.spaceL),
        ) {
            item(key = "header", contentType = "header") {
                Column(
                    Modifier.padding(horizontal = CloudDimensions.screenPaddingH),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = CloudDimensions.spaceS, bottom = CloudDimensions.spaceS),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CloudIconButton(
                            icon = Icons.Rounded.Menu,
                            contentDescription = stringResource(R.string.a11y_menu),
                            onClick = onOpenSettings,
                            size = 40.dp,
                            testTag = "header_menu",
                        )
                        Box(
                            Modifier
                                .weight(1f)
                                .testTag("brand_header"),
                            contentAlignment = Alignment.Center,
                        ) {
                            CloudBrandHeader()
                        }
                        CloudIconButton(
                            icon = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.a11y_search),
                            onClick = onOpenSearch,
                            size = 40.dp,
                            testTag = "header_search",
                        )
                    }
                    Text(
                        text = channelCountLabel(counter.value.roundToInt()),
                        style = CloudTypography.count,
                        color = CloudColors.TextSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = CloudDimensions.spaceS),
                    )
                }
            }
            val load = catalogLoad
            if (load is CatalogLoad.Error) {
                item(key = "catalog_error", contentType = "error") {
                    Box(Modifier.padding(horizontal = CloudDimensions.screenPaddingH)) {
                        CloudCatalogErrorBanner(
                            kind = load.kind,
                            onRetry = { container.catalog.refresh() },
                        )
                    }
                }
            }
            if (heroPages.isNotEmpty()) {
                item(key = "hero_carousel", contentType = "hero") {
                    Reveal(index = 0) {
                        CloudHeroCarousel(
                            pages = heroPages,
                            watchLabel = stringResource(R.string.home_watch_now),
                            onWatch = { allChannels.firstOrNull()?.let { onOpenChannel(it.id) } },
                            onMore = onOpenSettings,
                        )
                    }
                }
            }
            item(key = "most_visited_header", contentType = "section") {
                Reveal(index = 1) {
                    Row(
                        modifier = Modifier
                            .padding(
                                horizontal = CloudDimensions.screenPaddingH,
                                vertical = CloudDimensions.spaceM,
                            )
                            .testTag("section_most_visited"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .width(4.dp)
                                .height(18.dp)
                                .background(CloudColors.ActiveRed),
                        )
                        Spacer(Modifier.width(CloudDimensions.spaceS))
                        Text(
                            text = stringResource(R.string.section_most_visited),
                            style = CloudTypography.title,
                            color = CloudColors.TextPrimary,
                        )
                    }
                }
            }
            sortedCategories.forEachIndexed { rowIndex, rowCategories ->
                item(key = "category_row_$rowIndex", contentType = "category_row") {
                    Reveal(index = 2 + rowIndex) {
                        Row(
                            modifier = Modifier.padding(
                                start = CloudDimensions.screenPaddingH,
                                end = CloudDimensions.screenPaddingH,
                                bottom = CloudDimensions.gridGap,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(CloudDimensions.gridGap),
                        ) {
                            rowCategories.forEach { category ->
                                CloudCategoryCard(
                                    category = category,
                                    onClick = {
                                        container.categoryVisits.recordVisit(category.id)
                                        onOpenCategory(category.id)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (rowCategories.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            if (categories.isEmpty()) {
                item(key = "empty", contentType = "empty") {
                    Box(Modifier.padding(horizontal = CloudDimensions.screenPaddingH)) {
                        CloudEmptyState(text = stringResource(R.string.search_no_results))
                    }
                }
            }
        }
    }
}

/**
 * Staggered entrance for the Home blocks: each block fades in while lifting into place
 * and settles with a calm spring, delayed by its position so the feed assembles smoothly
 * instead of popping in all at once.
 */
@Composable
private fun Reveal(index: Int, content: @Composable () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(index) {
        val delayMs = (index * CloudMotion.REVEAL_STAGGER_MS).coerceAtMost(CloudMotion.REVEAL_MAX_DELAY_MS)
        if (delayMs > 0) delay(delayMs)
        shown = true
    }
    val revealAlpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(durationMillis = CloudMotion.REVEAL_FADE_MS),
        label = "revealAlpha",
    )
    val revealLift by animateFloatAsState(
        targetValue = if (shown) 0f else 30f,
        animationSpec = CloudMotion.revealSpring,
        label = "revealLift",
    )
    Box(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = revealAlpha
                translationY = revealLift
            },
    ) {
        content()
    }
}
