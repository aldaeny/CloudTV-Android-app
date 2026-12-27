package co.cloudtv.app.ui.categories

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.cloudtv.app.AppContainer
import co.cloudtv.app.R
import co.cloudtv.app.data.CatalogLoad
import co.cloudtv.app.data.model.HeroSlide
import co.cloudtv.app.data.source.ChannelsCatalog
import co.cloudtv.app.data.source.SearchFilter
import co.cloudtv.app.ui.components.CloudBackground
import co.cloudtv.app.ui.components.CloudBrandHeader
import co.cloudtv.app.ui.components.CloudCatalogErrorBanner
import co.cloudtv.app.ui.components.CloudCategoryCard
import co.cloudtv.app.ui.components.CloudEmptyState
import co.cloudtv.app.ui.components.CloudHeroCarousel
import co.cloudtv.app.ui.components.CloudIconButton
import co.cloudtv.app.ui.components.HeroPage
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudDimensions
import co.cloudtv.app.ui.theme.CloudTypography
import co.cloudtv.app.util.Layout

/**
 * Home screen, TOD-style: a header bar with the menu, the centred CLOUDTV brand and
 * search; a full-bleed CMS hero with the primary Watch Now action; and the CMS category
 * grid below. Nothing from the hero or the header is drawn when the CMS provides
 * nothing — the working catalog and its error banner stay honest and visible.
 */
@Composable
fun CategoryScreen(
    container: AppContainer,
    onOpenCategory: (String) -> Unit,
    onOpenLastWatched: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    val columns = Layout.gridColumns(LocalConfiguration.current.screenWidthDp)
    var query by remember { mutableStateOf("") }
    val allChannels by ChannelsCatalog.channelsState.collectAsStateWithLifecycle()
    val catalogLoad by container.catalog.load.collectAsStateWithLifecycle()
    val heroSlides by container.catalog.hero.collectAsStateWithLifecycle()
    val categories = remember(allChannels, query) {
        SearchFilter.filterCategories(ChannelsCatalog.categories, query)
    }
    val totalCount = allChannels.size
    val hero: HeroSlide? = heroSlides.firstOrNull()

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
    val heroPages = remember(hero, posterAssets) {
        buildList {
            hero?.let { add(HeroPage(model = it.imageUrl, title = it.title, subtitle = it.subtitle)) }
            posterAssets.forEach { asset ->
                add(HeroPage(model = "file:///android_asset/hero/$asset"))
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        CloudBackground()
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .testTag("category_grid"),
            contentPadding = PaddingValues(bottom = CloudDimensions.spaceL),
            horizontalArrangement = Arrangement.spacedBy(CloudDimensions.gridGap),
            verticalArrangement = Arrangement.spacedBy(CloudDimensions.gridGap),
        ) {
            item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
                Column(
                    Modifier.padding(horizontal = CloudDimensions.screenPaddingH),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = CloudDimensions.spaceS, bottom = CloudDimensions.spaceM),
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
                        text = stringResource(R.string.channel_count, totalCount),
                        style = CloudTypography.count,
                        color = CloudColors.TextSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = CloudDimensions.spaceM),
                    )
                }
            }
            val load = catalogLoad
            if (load is CatalogLoad.Error) {
                item(key = "catalog_error", span = { GridItemSpan(maxLineSpan) }) {
                    Box(Modifier.padding(horizontal = CloudDimensions.screenPaddingH)) {
                        CloudCatalogErrorBanner(
                            kind = load.kind,
                            onRetry = { container.catalog.refresh() },
                        )
                    }
                }
            }
            if (heroPages.isNotEmpty()) {
                item(key = "hero_carousel", span = { GridItemSpan(maxLineSpan) }) {
                    CloudHeroCarousel(
                        pages = heroPages,
                        watchLabel = stringResource(R.string.home_watch_now),
                        onWatch = {
                            allChannels.firstOrNull()?.let { onOpenLastWatched(it.id) }
                        },
                        onMore = onOpenSettings,
                    )
                }
            }
            items(categories, key = { it.id }) { category ->
                CloudCategoryCard(
                    category = category,
                    onClick = { onOpenCategory(category.id) },
                    modifier = Modifier.padding(horizontal = CloudDimensions.screenPaddingH),
                )
            }
            if (categories.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    Box(Modifier.padding(horizontal = CloudDimensions.screenPaddingH)) {
                        CloudEmptyState(text = stringResource(R.string.search_no_results))
                    }
                }
            }
        }
    }
}
