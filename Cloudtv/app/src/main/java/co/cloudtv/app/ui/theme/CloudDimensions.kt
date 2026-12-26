package co.cloudtv.app.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Dimensions derived from the normalized proportions in the reference screenshots and made
 * density-independent. The screens are responsive: grids adapt their column count, and no
 * card or panel is pinned to a fixed pixel width.
 */
object CloudDimensions {
    // Corner radii.
    val cornerCategoryCard = 24.dp
    val cornerChannelCard = 22.dp
    val cornerPlayer = 20.dp
    val cornerPill = 100.dp
    val cornerBottomBar = 32.dp
    val cornerDialog = 24.dp

    // Spacing scale.
    val spaceXs = 4.dp
    val spaceS = 8.dp
    val spaceM = 12.dp
    val spaceL = 16.dp
    val spaceXl = 24.dp
    val spaceXxl = 32.dp

    // Screen and grid.
    val screenPaddingH = 16.dp
    val gridGap = 12.dp
    val overscanPadding = 16.dp

    // Components.
    val searchFieldHeight = 48.dp
    val actionPillHeight = 40.dp
    val playCircleSize = 56.dp
    val centerPlaySize = 112.dp
    val channelLogoSize = 52.dp
    val channelCardHeight = 92.dp
    val bottomBarHeight = 72.dp
    val tabCircleSize = 38.dp
    val touchTarget = 48.dp
    val playerTopBarHeight: Dp = 96.dp

    // Icons.
    val iconSmall = 18.dp
    val iconMedium = 22.dp
    val iconLarge = 26.dp
    val iconPlayer = 28.dp
}
