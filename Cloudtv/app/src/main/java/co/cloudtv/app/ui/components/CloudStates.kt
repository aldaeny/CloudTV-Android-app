package co.cloudtv.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import co.cloudtv.app.R
import co.cloudtv.app.data.CatalogErrorKind
import co.cloudtv.app.ui.focus.cloudFocus
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudDimensions
import co.cloudtv.app.ui.theme.CloudShapes
import co.cloudtv.app.ui.theme.CloudTypography

@Composable
fun CloudLoadingState(
    modifier: Modifier = Modifier,
    text: String = stringResource(R.string.loading_stream),
    detail: String? = null,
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
        if (!detail.isNullOrBlank()) {
            Spacer(Modifier.height(CloudDimensions.spaceXs))
            Text(
                text = detail,
                style = CloudTypography.cardSubtitle,
                color = CloudColors.TextTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = CloudDimensions.spaceL),
            )
        }
    }
}

@Composable
fun CloudErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    retryLabel: String = stringResource(R.string.retry),
    detail: String? = null,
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
            textAlign = TextAlign.Center,
        )
        if (!detail.isNullOrBlank()) {
            Spacer(Modifier.height(CloudDimensions.spaceXs))
            Text(
                text = detail,
                style = CloudTypography.cardSubtitle,
                color = CloudColors.TextTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = CloudDimensions.spaceL),
            )
        }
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

/**
 * Inline banner shown when the CLOUDTV CMS cannot be reached: the working catalog
 * stays visible, and the reason plus a D-pad focusable retry control are shown
 * honestly instead of pretending everything is live.
 */
@Composable
fun CloudCatalogErrorBanner(
    kind: CatalogErrorKind,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CloudShapes.pill)
            .background(CloudColors.CardPurpleDeep)
            .border(1.dp, CloudColors.BorderSoft, CloudShapes.pill)
            .padding(horizontal = CloudDimensions.spaceM, vertical = CloudDimensions.spaceS),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(
                when (kind) {
                    CatalogErrorKind.OFFLINE -> R.string.cms_error_offline
                    CatalogErrorKind.SERVER -> R.string.cms_error_server
                    CatalogErrorKind.INVALID_RESPONSE -> R.string.cms_error_invalid
                },
            ),
            style = CloudTypography.cardSubtitle,
            color = CloudColors.TextSecondary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.retry),
            style = CloudTypography.pillLabel,
            color = CloudColors.ActiveRed,
            modifier = Modifier
                .clip(CloudShapes.pill)
                .cloudFocus(CloudShapes.pill, testTag = "catalog_retry")
                .clickable(onClick = onRetry)
                .padding(horizontal = CloudDimensions.spaceM, vertical = CloudDimensions.spaceXs),
        )
    }
}
