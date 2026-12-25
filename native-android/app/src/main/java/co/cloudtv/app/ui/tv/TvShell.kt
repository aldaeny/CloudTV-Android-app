package co.cloudtv.app.ui.tv

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import co.cloudtv.app.ui.components.CloudTvMark
import co.cloudtv.app.ui.mobile.CatalogStatusView
import co.cloudtv.app.ui.theme.CloudTvColors

@Composable
fun TvShell(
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
    onChannelFocused: (AppTab, String) -> Unit,
    restoreChannelId: String?,
    focusRestoreTick: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(CloudTvColors.Background),
    ) {
        TvNavRail(
            selectedTab = selectedTab,
            onSelectTab = onSelectTab,
            onOpenSearch = onOpenSearch,
            modifier = Modifier
                .width(208.dp)
                .fillMaxHeight(),
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            CloudTvColors.Red.copy(alpha = 0.10f),
                            Color.Transparent,
                        ),
                        radius = 900f,
                    ),
                ),
        ) {
            if (selectedTab != AppTab.SETTINGS && catalogState !is CatalogUiState.Ready) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CatalogStatusView(
                        state = catalogState,
                        onRetry = viewModel::retry,
                        isTv = true,
                    )
                }
            } else {
                Crossfade(
                    targetState = selectedTab,
                    animationSpec = tween(200),
                    label = "tvTab",
                ) { tab ->
                    when (tab) {
                        AppTab.HOME -> {
                            val catalog = (catalogState as? CatalogUiState.Ready)?.catalog
                            if (catalog != null) {
                                TvHomeScreen(
                                    catalog = catalog,
                                    favorites = favorites,
                                    onPlay = onPlay,
                                    onSelectTab = onSelectTab,
                                    onSelectCategory = onSelectCategory,
                                    onChannelFocused = { id -> onChannelFocused(AppTab.HOME, id) },
                                    restoreChannelId = restoreChannelId,
                                    focusRestoreTick = focusRestoreTick,
                                )
                            }
                        }

                        AppTab.LIVE -> {
                            val catalog = (catalogState as? CatalogUiState.Ready)?.catalog
                            if (catalog != null) {
                                TvLiveTvScreen(
                                    catalog = catalog,
                                    favorites = favorites,
                                    liveCategory = liveCategory,
                                    onLiveCategoryChange = onLiveCategoryChange,
                                    favoritesOnly = liveFavoritesOnly,
                                    onFavoritesOnlyChange = onLiveFavoritesOnlyChange,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onPlay = onPlay,
                                    onOpenSearch = onOpenSearch,
                                    onChannelFocused = { id -> onChannelFocused(AppTab.LIVE, id) },
                                    restoreChannelId = restoreChannelId,
                                    focusRestoreTick = focusRestoreTick,
                                )
                            }
                        }

                        AppTab.SPORTS -> {
                            val catalog = (catalogState as? CatalogUiState.Ready)?.catalog
                            if (catalog != null) {
                                TvSportsScreen(
                                    catalog = catalog,
                                    onPlay = onPlay,
                                    onChannelFocused = { id -> onChannelFocused(AppTab.SPORTS, id) },
                                    restoreChannelId = restoreChannelId,
                                    focusRestoreTick = focusRestoreTick,
                                )
                            }
                        }

                        AppTab.SETTINGS -> {
                            TvSettingsScreen(
                                viewModel = viewModel,
                                pushAvailable = pushAvailable,
                                onLanguageSelected = onLanguageSelected,
                                onImmersiveChange = onImmersiveChange,
                                onNotificationsChange = onNotificationsChange,
                                onOpenUrl = onOpenUrl,
                                focusRestoreTick = focusRestoreTick,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvNavRail(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(CloudTvColors.Surface)
            .border(
                width = 0.dp,
                color = Color.Transparent,
                shape = RoundedCornerShape(0.dp),
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, end = 18.dp, top = 26.dp, bottom = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CloudTvMark(modifier = Modifier.size(36.dp))
            Box(Modifier.size(10.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = 22.sp,
                    letterSpacing = 1.sp,
                ),
                color = CloudTvColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        TvNavItem(
            icon = Icons.Rounded.Search,
            label = stringResource(R.string.action_search),
            selected = false,
            onClick = onOpenSearch,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
        )

        Box(Modifier.height(10.dp))

        TvNavItem(
            icon = Icons.Rounded.Home,
            label = stringResource(R.string.nav_home),
            selected = selectedTab == AppTab.HOME,
            onClick = { onSelectTab(AppTab.HOME) },
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
        )
        TvNavItem(
            icon = Icons.Rounded.LiveTv,
            label = stringResource(R.string.nav_live),
            selected = selectedTab == AppTab.LIVE,
            onClick = { onSelectTab(AppTab.LIVE) },
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
        )
        TvNavItem(
            icon = Icons.Rounded.SportsSoccer,
            label = stringResource(R.string.nav_sports),
            selected = selectedTab == AppTab.SPORTS,
            onClick = { onSelectTab(AppTab.SPORTS) },
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
        )

        Spacer(Modifier.weight(1f))

        TvNavItem(
            icon = Icons.Rounded.Settings,
            label = stringResource(R.string.nav_settings),
            selected = selectedTab == AppTab.SETTINGS,
            onClick = { onSelectTab(AppTab.SETTINGS) },
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 22.dp, top = 4.dp),
        )
    }
}

@Composable
private fun TvNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.035f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "navScale",
    )
    val background by animateColorAsState(
        targetValue = when {
            focused -> CloudTvColors.SurfaceHigh
            selected -> CloudTvColors.Red.copy(alpha = 0.16f)
            else -> Color.Transparent
        },
        label = "navBackground",
    )
    val contentColor = when {
        selected -> Color.White
        focused -> Color.White
        else -> CloudTvColors.TextSecondary
    }
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(56.dp)
            .clip(shape)
            .background(background)
            .border(
                width = if (focused) 2.5.dp else 0.dp,
                color = if (focused) Color.White else Color.Transparent,
                shape = shape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics { this.selected = selected }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(24.dp)
                .clip(RoundedCornerShape(50))
                .background(if (selected) CloudTvColors.Red else Color.Transparent),
        )
        Box(Modifier.size(12.dp))
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) CloudTvColors.Red else contentColor,
            modifier = Modifier.size(25.dp),
        )
        Box(Modifier.size(13.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 18.sp,
                fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.SemiBold,
            ),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
