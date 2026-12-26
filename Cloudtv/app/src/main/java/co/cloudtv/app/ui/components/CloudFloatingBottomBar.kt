package co.cloudtv.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import co.cloudtv.app.ui.focus.cloudFocus
import co.cloudtv.app.ui.navigation.CloudDestination
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudDimensions
import co.cloudtv.app.ui.theme.CloudShapes
import co.cloudtv.app.ui.theme.CloudTypography

/**
 * Floating bottom navigation from the reference: a rounded capsule with a dark translucent
 * background, soft gray border, a circular backdrop on the selected item, white icons and
 * a red active label.
 */
@Composable
fun CloudFloatingBottomBar(
    currentRoute: String?,
    onSelect: (CloudDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = CloudDimensions.spaceM),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .clip(CloudShapes.bottomBar)
                .background(CloudColors.GlassDark)
                .border(1.dp, CloudColors.BorderSoft, CloudShapes.bottomBar)
                .padding(horizontal = CloudDimensions.spaceS, vertical = CloudDimensions.spaceS),
        ) {
            CloudDestination.barItems.forEach { destination ->
                val selected = currentRoute?.startsWith(destination.route) == true
                Column(
                    modifier = Modifier
                        .testTag("tab_${destination.route}")
                        .cloudFocus(CircleShape)
                        .clickable(onClick = { onSelect(destination) })
                        .padding(horizontal = CloudDimensions.spaceM, vertical = CloudDimensions.spaceXs),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(CloudDimensions.tabCircleSize)
                            .clip(CircleShape)
                            .background(if (selected) CloudColors.TabCircle else androidx.compose.ui.graphics.Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = null,
                            tint = if (selected) CloudColors.TextPrimary else CloudColors.TextSecondary,
                            modifier = Modifier.size(CloudDimensions.iconMedium),
                        )
                    }
                    Spacer(Modifier.height(CloudDimensions.spaceXs))
                    Text(
                        text = stringResource(destination.labelRes),
                        style = CloudTypography.tabLabel,
                        color = if (selected) CloudColors.ActiveRed else CloudColors.TextSecondary,
                    )
                }
            }
        }
    }
}
