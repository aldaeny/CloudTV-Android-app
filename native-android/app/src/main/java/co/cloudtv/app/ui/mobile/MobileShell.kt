package co.cloudtv.app.ui.mobile

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.cloudtv.app.R
import co.cloudtv.app.data.Catalog
import co.cloudtv.app.data.Channel
import co.cloudtv.app.ui.AppTab
import co.cloudtv.app.ui.CatalogUiState
import co.cloudtv.app.ui.CatalogViewModel
import co.cloudtv.app.ui.components.CloudTvIconButton
import co.cloudtv.app.ui.components.CloudTvMark
import co.cloudtv.app.ui.components.ErrorState
import co.cloudtv.app.ui.components.LoadingCatalogState
import co.cloudtv.app.ui.theme.CloudTvColors

@Composable
fun MobileShell(
    viewModel: CatalogViewModel,
    catalogState: CatalogUiState,
    favorites: Set<String>,
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    liveCategory: String?,
    onLiveCategoryChange: (String?) -> Unit,
    liveFavoritesOnly: Boolean,
    onLiveFavoritesOnlyChange: (Boolean) -> Unit,
    onOpenSearch: () -> Unit,
    onPlay: (Channel) -> Unit,
    onSelectCategory: (String) -> Unit,
    onLanguageSelected: (String) -> Unit,
    onImmersiveChange: (Boolean) -> Unit,
    onNotificationsChange: (Boolean) -> Unit,
    pushAvailable: Boolean,
    onOpenUrl: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CloudTvColors.Background),
    ) {
        MobileTopBar(
            onOpenSearch = onOpenSearch,
            onToggleLanguage = {
                val next = if (viewModel.language.value == "ar") "en" else "ar"
                onLanguageSelected(next)
            },
            modifier = Modifier.windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            ),
        )

        Box(modifier = Modifier.weight(1f)) {
            if (selectedTab != AppTab.SETTINGS && catalogState !is CatalogUiState.Ready) {
                CatalogStatusView(
                    state = catalogState,
                    onRetry = viewModel::retry,
                )
            } else {
                Crossfade(
                    targetState = selectedTab,
                    animationSpec = tween(180),
                    label = "mobileTab",
                ) { tab ->
                    when (tab) {
                        AppTab.HOME -> {
                            val catalog = (catalogState as? CatalogUiState.Ready)?.catalog
                            if (catalog != null) {
                                MobileHomeScreen(
                                    catalog = catalog,
                                    favorites = favorites,
                                    onPlay = onPlay,
                                    onSelectCategory = onSelectCategory,
                                    onSeeAllLive = { onSelectTab(AppTab.LIVE) },
                                    onSeeAllSports = { onSelectTab(AppTab.SPORTS) },
                                )
                            }
                        }

                        AppTab.LIVE -> {
                            val catalog = (catalogState as? CatalogUiState.Ready)?.catalog
                            if (catalog != null) {
                                MobileLiveTvScreen(
                                    catalog = catalog,
                                    favorites = favorites,
                                    liveCategory = liveCategory,
                                    onLiveCategoryChange = onLiveCategoryChange,
                                    favoritesOnly = liveFavoritesOnly,
                                    onFavoritesOnlyChange = onLiveFavoritesOnlyChange,
                                    onPlay = onPlay,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                )
                            }
                        }

                        AppTab.SPORTS -> {
                            val catalog = (catalogState as? CatalogUiState.Ready)?.catalog
                            if (catalog != null) {
                                MobileSportsScreen(
                                    catalog = catalog,
                                    favorites = favorites,
                                    onPlay = onPlay,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                )
                            }
                        }

                        AppTab.SETTINGS -> {
                            MobileSettingsScreen(
                                viewModel = viewModel,
                                pushAvailable = pushAvailable,
                                onLanguageSelected = onLanguageSelected,
                                onImmersiveChange = onImmersiveChange,
                                onNotificationsChange = onNotificationsChange,
                                onOpenUrl = onOpenUrl,
                            )
                        }
                    }
                }
            }
        }

        MobileBottomBar(
            selectedTab = selectedTab,
            onSelectTab = onSelectTab,
            modifier = Modifier.windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
            ),
        )
    }
}

@Composable
fun CatalogStatusView(
    state: CatalogUiState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    isTv: Boolean = false,
) {
    when (state) {
        is CatalogUiState.Loading -> LoadingCatalogState(modifier = modifier, isTv = isTv)
        is CatalogUiState.Error -> ErrorState(
            title = stringResource(
                if (state.isOffline) R.string.state_offline_title else R.string.state_error_title,
            ),
            message = stringResource(
                if (state.isOffline) R.string.state_offline_message else R.string.state_error_message,
            ),
            retryLabel = stringResource(R.string.state_retry),
            onRetry = onRetry,
            modifier = modifier,
            offline = state.isOffline,
        )

        is CatalogUiState.Ready -> Unit
    }
}

@Composable
private fun MobileTopBar(
    onOpenSearch: () -> Unit,
    onToggleLanguage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp)
            .background(CloudTvColors.Background)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CloudTvMark(modifier = Modifier.size(30.dp))
        Box(Modifier.size(9.dp))
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Black,
                letterSpacing = 0.6.sp,
            ),
            color = CloudTvColors.TextPrimary,
            maxLines = 1,
        )
        Box(Modifier.size(6.dp))
        Box(
            Modifier
                .size(6.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(CloudTvColors.Red),
        )
        Box(Modifier.weight(1f))
        CloudTvIconButton(
            icon = Icons.Rounded.Search,
            contentDescription = stringResource(R.string.action_search),
            onClick = onOpenSearch,
            tint = CloudTvColors.TextPrimary,
        )
        Box(Modifier.size(2.dp))
        CloudTvIconButton(
            icon = Icons.Rounded.Language,
            contentDescription = stringResource(R.string.action_switch_language),
            onClick = onToggleLanguage,
            tint = CloudTvColors.TextSecondary,
        )
    }
}

@Composable
private fun MobileBottomBar(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(62.dp)
            .background(CloudTvColors.Surface)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        BottomNavItem(
            icon = Icons.Rounded.Home,
            label = stringResource(R.string.nav_home),
            selected = selectedTab == AppTab.HOME,
            onClick = { onSelectTab(AppTab.HOME) },
            modifier = Modifier.weight(1f),
        )
        BottomNavItem(
            icon = Icons.Rounded.LiveTv,
            label = stringResource(R.string.nav_live),
            selected = selectedTab == AppTab.LIVE,
            onClick = { onSelectTab(AppTab.LIVE) },
            modifier = Modifier.weight(1f),
        )
        BottomNavItem(
            icon = Icons.Rounded.SportsSoccer,
            label = stringResource(R.string.nav_sports),
            selected = selectedTab == AppTab.SPORTS,
            onClick = { onSelectTab(AppTab.SPORTS) },
            modifier = Modifier.weight(1f),
        )
        BottomNavItem(
            icon = Icons.Rounded.Settings,
            label = stringResource(R.string.nav_settings),
            selected = selectedTab == AppTab.SETTINGS,
            onClick = { onSelectTab(AppTab.SETTINGS) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun BottomNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val tint = if (selected) CloudTvColors.Red else CloudTvColors.TextTertiary
    Column(
        modifier = modifier
            .height(56.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics { this.selected = selected },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(23.dp),
        )
        Box(Modifier.size(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
