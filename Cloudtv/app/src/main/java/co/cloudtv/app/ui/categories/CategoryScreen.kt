package co.cloudtv.app.ui.categories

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.cloudtv.app.AppContainer
import co.cloudtv.app.R
import co.cloudtv.app.data.CatalogLoad
import co.cloudtv.app.data.model.Category
import co.cloudtv.app.data.source.ChannelsCatalog
import co.cloudtv.app.ui.components.CloudBackground
import co.cloudtv.app.ui.components.CloudBrandHeader
import co.cloudtv.app.ui.components.CloudCatalogErrorBanner
import co.cloudtv.app.ui.components.CloudChannelCard
import co.cloudtv.app.ui.components.CloudEmptyState
import co.cloudtv.app.ui.components.CloudHeroCarousel
import co.cloudtv.app.ui.components.CloudIconButton
import co.cloudtv.app.ui.components.HeroPage
import co.cloudtv.app.ui.focus.cloudFocus
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudDimensions
import co.cloudtv.app.ui.theme.CloudShapes
import co.cloudtv.app.ui.theme.CloudTypography

/**
 * Home, redesigned end to end in the TOD style: a header bar (menu, centred CLOUDTV
 * brand, search), the full-bleed hero carousel (CMS slide first, then the owner posters
 * under assets/hero/, rotating quietly every 10 s), and then one horizontally scrolling
 * channel rail per CMS category — the catalog itself, not a grid of category tiles.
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
                        text = stringResource(R.string.channel_count, allChannels.size),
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
                    CloudHeroCarousel(
                        pages = heroPages,
                        watchLabel = stringResource(R.string.home_watch_now),
                        onWatch = { allChannels.firstOrNull()?.let { onOpenChannel(it.id) } },
                        onMore = onOpenSettings,
                    )
                }
            }
            items(categories, key = { "rail_${it.id}" }) { category ->
                CategoryRail(
                    category = category,
                    onOpenCategory = { onOpenCategory(category.id) },
                    onOpenChannel = onOpenChannel,
                )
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

/** One TOD-style rail: the category header row, then its channels in a horizontal row. */
@Composable
private fun CategoryRail(
    category: Category,
    onOpenCategory: () -> Unit,
    onOpenChannel: (String) -> Unit,
) {
    Column(Modifier.padding(top = CloudDimensions.spaceM)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("rail_${category.id}")
                .cloudFocus(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenCategory)
                .padding(
                    horizontal = CloudDimensions.screenPaddingH,
                    vertical = CloudDimensions.spaceS,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = category.title,
                    style = CloudTypography.title,
                    color = CloudColors.TextPrimary,
                )
                Text(
                    text = stringResource(R.string.channel_count, category.channelCount),
                    style = CloudTypography.count,
                    color = CloudColors.TextSecondary,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = null,
                tint = CloudColors.TextSecondary,
            )
        }
        Spacer(Modifier.height(CloudDimensions.spaceS))
        LazyRow(
            contentPadding = PaddingValues(horizontal = CloudDimensions.screenPaddingH),
            horizontalArrangement = Arrangement.spacedBy(CloudDimensions.gridGap),
        ) {
            items(category.channels, key = { it.id }) { channel ->
                CloudChannelCard(
                    channel = channel,
                    selected = false,
                    onClick = { onOpenChannel(channel.id) },
                    modifier = Modifier.width(280.dp),
                )
            }
        }
    }
}
