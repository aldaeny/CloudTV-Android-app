package co.cloudtv.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import co.cloudtv.app.ui.focus.cloudFocus
import co.cloudtv.app.ui.focus.cloudPressClickable
import co.cloudtv.app.ui.navigation.CloudDestination
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudDimensions
import co.cloudtv.app.ui.theme.CloudMotion
import co.cloudtv.app.ui.theme.CloudShapes
import co.cloudtv.app.ui.theme.CloudTypography

/**
 * Floating bottom navigation from the reference: a rounded capsule with a translucent
 * background (dark glass in the dark theme, frosted white in the light theme), a soft
 * border, white icons and a red active label. The selected item's circular backdrop
 * springs in, the icon pops and the label colour crossfades, so switching tabs reads as
 * one smooth gesture.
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
                val selection by animateFloatAsState(
                    targetValue = if (selected) 1f else 0f,
                    animationSpec = CloudMotion.settleSpring,
                    label = "tabSelection",
                )
                val iconTint by animateColorAsState(
                    targetValue = if (selected) CloudColors.TextPrimary else CloudColors.TextSecondary,
                    animationSpec = tween(durationMillis = 220),
                    label = "tabIconTint",
                )
                val labelColor by animateColorAsState(
                    targetValue = if (selected) CloudColors.ActiveRed else CloudColors.TextSecondary,
                    animationSpec = tween(durationMillis = 220),
                    label = "tabLabelColor",
                )
                Column(
                    modifier = Modifier
                        .testTag("tab_${destination.route}")
                        .cloudFocus(CircleShape)
                        .cloudPressClickable(onClick = { onSelect(destination) })
                        .padding(horizontal = CloudDimensions.spaceM, vertical = CloudDimensions.spaceXs),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(CloudDimensions.tabCircleSize)
                            .graphicsLayer {
                                val s = 0.72f + 0.28f * selection
                                scaleX = s
                                scaleY = s
                            }
                            .clip(CircleShape)
                            .background(CloudColors.TabCircle.copy(alpha = CloudColors.TabCircle.alpha * selection)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier
                                .size(CloudDimensions.iconMedium)
                                .graphicsLayer {
                                    val s = 0.92f + 0.08f * selection
                                    scaleX = s
                                    scaleY = s
                                },
                        )
                    }
                    Spacer(Modifier.height(CloudDimensions.spaceXs))
                    Text(
                        text = stringResource(destination.labelRes),
                        style = CloudTypography.tabLabel,
                        color = labelColor,
                    )
                }
            }
        }
    }
}
