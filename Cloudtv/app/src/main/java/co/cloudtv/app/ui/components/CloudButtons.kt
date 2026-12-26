package co.cloudtv.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import co.cloudtv.app.ui.focus.cloudFocus
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudDimensions

/** Circular translucent icon button used across the identity. */
@Composable
fun CloudIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = CloudDimensions.touchTarget,
    iconSize: Dp = CloudDimensions.iconMedium,
    background: Color = CloudColors.GlassLight,
    tint: Color = CloudColors.TextPrimary,
    testTag: String? = null,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .cloudFocus(CircleShape)
            .clickable(onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** Heart favorite button: filled red when the channel is a favorite. */
@Composable
fun CloudFavoriteButton(
    isFavorite: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = CloudDimensions.touchTarget,
) {
    CloudIconButton(
        icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
        contentDescription = if (isFavorite) {
            "remove_favorite"
        } else {
            "add_favorite"
        },
        onClick = onToggle,
        modifier = modifier.testTag("favorite_button"),
        size = size,
        background = if (isFavorite) CloudColors.ActiveRed.copy(alpha = 0.2f) else CloudColors.GlassLight,
        tint = if (isFavorite) CloudColors.ActiveRed else CloudColors.TextPrimary,
    )
}
