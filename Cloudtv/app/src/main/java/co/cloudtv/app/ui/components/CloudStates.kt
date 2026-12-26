package co.cloudtv.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import co.cloudtv.app.R
import co.cloudtv.app.ui.focus.cloudFocus
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudDimensions
import co.cloudtv.app.ui.theme.CloudShapes
import co.cloudtv.app.ui.theme.CloudTypography

@Composable
fun CloudLoadingState(
    modifier: Modifier = Modifier,
    text: String = stringResource(R.string.loading_stream),
) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        CircularProgressIndicator(
            color = CloudColors.ActiveRed,
            modifier = Modifier.height(CloudDimensions.iconLarge),
        )
        Spacer(Modifier.height(CloudDimensions.spaceM))
        Text(text, style = CloudTypography.cardSubtitle, color = CloudColors.TextSecondary)
    }
}

@Composable
fun CloudErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    retryLabel: String = stringResource(R.string.retry),
) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = CloudColors.TextSecondary,
            modifier = Modifier.height(CloudDimensions.iconLarge),
        )
        Spacer(Modifier.height(CloudDimensions.spaceM))
        Text(
            message,
            style = CloudTypography.title,
            color = CloudColors.TextPrimary,
        )
        Spacer(Modifier.height(CloudDimensions.spaceL))
        Box(
            modifier = Modifier
                .clip(CloudShapes.pill)
                .background(CloudColors.ActiveRed)
                .cloudFocus(CloudShapes.pill, testTag = "retry_button")
                .clickable(onClick = onRetry)
                .padding(horizontal = CloudDimensions.spaceXl, vertical = CloudDimensions.spaceS),
        ) {
            Text(
                retryLabel,
                style = CloudTypography.pillLabel,
                color = CloudColors.TextPrimary,
            )
        }
    }
}

@Composable
fun CloudEmptyState(
    text: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Inbox,
            contentDescription = null,
            tint = CloudColors.TextTertiary,
            modifier = Modifier.height(CloudDimensions.iconLarge),
        )
        Spacer(Modifier.height(CloudDimensions.spaceM))
        Text(text, style = CloudTypography.cardSubtitle, color = CloudColors.TextTertiary)
    }
}
