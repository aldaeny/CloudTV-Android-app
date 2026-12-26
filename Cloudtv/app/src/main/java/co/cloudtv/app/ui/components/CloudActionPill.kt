package co.cloudtv.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import co.cloudtv.app.ui.focus.cloudFocus
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudDimensions
import co.cloudtv.app.ui.theme.CloudShapes
import co.cloudtv.app.ui.theme.CloudTypography

/** Shortcut pill: icon + label in a translucent rounded capsule, as in the reference. */
@Composable
fun CloudActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .height(CloudDimensions.actionPillHeight)
            .clip(CloudShapes.pill)
            .background(CloudColors.SearchFieldFill)
            .border(1.dp, CloudColors.BorderSoft, CloudShapes.pill)
            .cloudFocus(CloudShapes.pill)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = CloudDimensions.spaceL),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = CloudColors.TextSecondary,
            modifier = Modifier.size(CloudDimensions.iconSmall),
        )
        Spacer(Modifier.width(CloudDimensions.spaceS))
        Text(
            text = label,
            style = CloudTypography.pillLabel,
            color = CloudColors.TextPrimary.copy(alpha = if (enabled) 1f else 0.5f),
        )
    }
}
