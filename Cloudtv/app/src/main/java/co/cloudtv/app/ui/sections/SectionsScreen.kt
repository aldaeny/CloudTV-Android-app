package co.cloudtv.app.ui.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.cloudtv.app.AppContainer
import co.cloudtv.app.R
import co.cloudtv.app.data.source.ChannelsCatalog
import co.cloudtv.app.ui.components.CloudChannelCard
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudDimensions
import co.cloudtv.app.ui.theme.CloudTypography

/**
 * "الأقسام" tab: every channel grouped under its section, horizontally scrollable per
 * section. Real groupings derived from the shipped channel list only.
 */
@Composable
fun SectionsScreen(
    container: AppContainer,
    onOpenCategory: (String) -> Unit,
    onOpenChannel: (String) -> Unit,
) {
    val allChannels by ChannelsCatalog.channelsState.collectAsStateWithLifecycle()
    val categories = remember(allChannels) { ChannelsCatalog.categories }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CloudColors.ScreenBackground)
            .statusBarsPadding()
            .testTag("sections_list"),
        contentPadding = PaddingValues(
            start = CloudDimensions.screenPaddingH,
            end = CloudDimensions.screenPaddingH,
            top = CloudDimensions.spaceL,
            bottom = CloudDimensions.spaceL,
        ),
        verticalArrangement = Arrangement.spacedBy(CloudDimensions.spaceL),
    ) {
        item(key = "header") {
            Text(
                text = stringResource(R.string.sections_title),
                style = CloudTypography.displayTitle,
                color = CloudColors.TextPrimary,
            )
        }
        items(categories, key = { it.id }) { category ->
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("section_${category.id}")
                        .clickable { onOpenCategory(category.id) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = category.title,
                            style = CloudTypography.title,
                            color = CloudColors.TextPrimary,
                        )
                        Spacer(Modifier.height(CloudDimensions.spaceXs))
                        Text(
                            text = stringResource(R.string.channel_count, category.channelCount),
                            style = CloudTypography.count,
                            color = CloudColors.TextSecondary,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = null,
                        tint = CloudColors.TextSecondary,
                    )
                }
                Spacer(Modifier.height(CloudDimensions.spaceM))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(CloudDimensions.gridGap),
                ) {
                    items(category.channels, key = { it.id }) { channel ->
                        CloudChannelCard(
                            channel = channel,
                            selected = false,
                            onClick = { onOpenChannel(channel.id) },
                            modifier = Modifier.width(280.dp),
                        )
                    }
                }
            }
        }
    }
}
