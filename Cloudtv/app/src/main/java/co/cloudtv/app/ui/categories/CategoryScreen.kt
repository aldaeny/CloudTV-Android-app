package co.cloudtv.app.ui.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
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
import co.cloudtv.app.ui.components.CloudActionPill
import co.cloudtv.app.ui.components.CloudBackground
import co.cloudtv.app.ui.components.CloudBrandHeader
import co.cloudtv.app.ui.components.CloudCatalogErrorBanner
import co.cloudtv.app.ui.components.CloudCategoryCard
import co.cloudtv.app.ui.components.CloudEmptyState
import co.cloudtv.app.ui.components.CloudHeroCard
import co.cloudtv.app.ui.components.CloudIconButton
import co.cloudtv.app.ui.components.CloudSearchField
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudDimensions
import co.cloudtv.app.ui.theme.CloudTypography
import co.cloudtv.app.util.Layout

/**
 * Reference image 4: the categories screen. Burgundy-to-black background, red circular
 * play button with the real live channel count, search pill, three shortcut pills, a
 * two-column (adaptive) grid of rounded category cards and the floating bottom bar.
 * The CMS hero slide, when the CMS provides one, is shown as the featured banner.
 */
@Composable
fun CategoryScreen(
    container: AppContainer,
    onOpenCategory: (String) -> Unit,
    onOpenLastWatched: (String) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val columns = Layout.gridColumns(LocalConfiguration.current.screenWidthDp)
    var query by remember { mutableStateOf("") }
    val allChannels by ChannelsCatalog.channelsState.collectAsStateWithLifecycle()
    val catalogLoad by container.catalog.load.collectAsStateWithLifecycle()
    val heroSlides by container.catalog.hero.collectAsStateWithLifecycle()
    val categories = remember(allChannels, query) {
        SearchFilter.filterCategories(ChannelsCatalog.categories, query)
    }
    val lastWatchedId by container.lastWatched.channelId.collectAsStateWithLifecycle()
    val totalCount = allChannels.size
    val hero: HeroSlide? = heroSlides.firstOrNull()

    Box(Modifier.fillMaxSize()) {
        CloudBackground()
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .testTag("category_grid"),
            contentPadding = PaddingValues(
                start = CloudDimensions.screenPaddingH,
                end = CloudDimensions.screenPaddingH,
                top = CloudDimensions.spaceM,
                bottom = CloudDimensions.spaceL,
            ),
            horizontalArrangement = Arrangement.spacedBy(CloudDimensions.gridGap),
            verticalArrangement = Arrangement.spacedBy(CloudDimensions.gridGap),
        ) {
            item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    CloudBrandHeader(modifier = Modifier.testTag("brand_header"))
                    Spacer(Modifier.height(CloudDimensions.spaceM))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CloudIconButton(
                            icon = Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.a11y_play),
                            onClick = {
                                allChannels.firstOrNull()?.let { onOpenLastWatched(it.id) }
                            },
                            size = CloudDimensions.playCircleSize,
                            iconSize = CloudDimensions.iconPlayer,
                            background = CloudColors.ActiveRed,
                            testTag = "header_play",
                        )
                        Spacer(Modifier.width(CloudDimensions.spaceM))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.channel_count, totalCount),
                                style = CloudTypography.count,
                                color = CloudColors.TextSecondary,
                            )
                            Text(
                                text = stringResource(R.string.live_title),
                                style = CloudTypography.displayTitle,
                                color = CloudColors.TextPrimary,
                            )
                        }
                        CloudIconButton(
                            icon = Icons.Rounded.MoreHoriz,
                            contentDescription = stringResource(R.string.a11y_more),
                            onClick = onOpenSettings,
                            size = 36.dp,
                            iconSize = CloudDimensions.iconSmall,
                            testTag = "header_options",
                        )
                    }
                    Spacer(Modifier.height(CloudDimensions.spaceXl))
                    CloudSearchField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = stringResource(R.string.search_hint_section),
                        testTag = "category_search",
                    )
                    Spacer(Modifier.height(CloudDimensions.spaceM))
                    Row(horizontalArrangement = Arrangement.spacedBy(CloudDimensions.spaceS)) {
                        CloudActionPill(
                            icon = Icons.Rounded.Favorite,
                            label = stringResource(R.string.pill_favorites),
                            onClick = onOpenFavorites,
                            modifier = Modifier.testTag("pill_favorites"),
                        )
                        CloudActionPill(
                            icon = Icons.Rounded.History,
                            label = stringResource(R.string.pill_recent),
                            onClick = { lastWatchedId?.let(onOpenLastWatched) },
                            enabled = lastWatchedId != null,
                            modifier = Modifier.testTag("pill_recent"),
                        )
                        CloudActionPill(
                            icon = Icons.Rounded.Settings,
                            label = stringResource(R.string.pill_settings),
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("pill_settings"),
                        )
                    }
                    Spacer(Modifier.height(CloudDimensions.spaceS))
                }
            }
            val load = catalogLoad
            if (load is CatalogLoad.Error) {
                item(key = "catalog_error", span = { GridItemSpan(maxLineSpan) }) {
                    CloudCatalogErrorBanner(
                        kind = load.kind,
                        onRetry = { container.catalog.refresh() },
                    )
                }
            }
            if (hero != null) {
                item(key = "hero_${hero.id}", span = { GridItemSpan(maxLineSpan) }) {
                    CloudHeroCard(
                        slide = hero,
                        onClick = {
                            allChannels.firstOrNull()?.let { onOpenLastWatched(it.id) }
                        },
                    )
                }
            }
            items(categories, key = { it.id }) { category ->
                CloudCategoryCard(category = category, onClick = { onOpenCategory(category.id) })
            }
            if (categories.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    CloudEmptyState(text = stringResource(R.string.search_no_results))
                }
            }
        }
    }
}
