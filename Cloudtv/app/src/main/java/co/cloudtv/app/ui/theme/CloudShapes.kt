package co.cloudtv.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape

/** Corner shapes used across the design system, matching the reference radii. */
object CloudShapes {
    val pill: Shape = RoundedCornerShape(50)
    val categoryCard = RoundedCornerShape(CloudDimensions.cornerCategoryCard)
    val channelCard = RoundedCornerShape(CloudDimensions.cornerChannelCard)
    val player = RoundedCornerShape(CloudDimensions.cornerPlayer)
    val bottomBar = RoundedCornerShape(CloudDimensions.cornerBottomBar)
    val dialog = RoundedCornerShape(CloudDimensions.cornerDialog)
    val logoTile = RoundedCornerShape(12)
}
