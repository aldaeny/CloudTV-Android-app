package co.cloudtv.app.ui.mobile

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import co.cloudtv.app.R
import co.cloudtv.app.data.Catalog
import co.cloudtv.app.data.Channel
import co.cloudtv.app.ui.components.ChannelCard
import co.cloudtv.app.ui.components.EmptyState
import co.cloudtv.app.ui.components.LiveBadge
import co.cloudtv.app.ui.components.SectionHeading
import co.cloudtv.app.ui.theme.CloudTvColors

@Composable
fun MobileSportsScreen(
    catalog: Catalog,
    favorites: Set<String>,
    onPlay: (Channel) -> Unit,
    onToggleFavorite: (String) -> Unit,
) {
    val sportsChannels = catalog.sportsChannels
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 330.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "sports-hero", span = { GridItemSpan(maxLineSpan) }) {
            SportsHeroCard()
        }

        item(key = "sports-heading", span = { GridItemSpan(maxLineSpan) }) {
            SectionHeading(
                title = stringResource(R.string.sports_live_now),
                subtitle = if (sportsChannels.isEmpty()) {
                    stringResource(R.string.sports_no_channels)
                } else {
                    stringResource(R.string.sports_live_status)
                },
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        if (sportsChannels.isEmpty()) {
            item(key = "sports-empty", span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(
                    title = stringResource(R.string.sports_schedule_empty_title),
                    message = stringResource(R.string.sports_no_channels),
                )
            }
        } else {
            items(sportsChannels, key = { it.id }) { channel ->
                ChannelCard(
                    channel = channel,
                    isFavorite = channel.id in favorites,
                    onClick = { if (channel.isPlayable) onPlay(channel) },
                    onToggleFavorite = { onToggleFavorite(channel.id) },
                )
            }
        }

        item(key = "schedule", span = { GridItemSpan(maxLineSpan) }) {
            ScheduleCard(modifier = Modifier.padding(top = 10.dp))
        }
    }
}

@Composable
private fun SportsHeroCard() {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(230.dp)
            .clip(shape)
            .background(CloudTvColors.Surface),
    ) {
        Image(
            painter = painterResource(R.drawable.sports_hero),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.25f),
                        0.45f to Color.Black.copy(alpha = 0.55f),
                        1f to Color.Black.copy(alpha = 0.95f),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(18.dp),
        ) {
            LiveBadge()
            Box(Modifier.size(7.dp))
            Text(
                text = stringResource(R.string.sports_title),
                style = MaterialTheme.typography.displayMedium,
                color = Color.White,
            )
            Box(Modifier.size(4.dp))
            Text(
                text = stringResource(R.string.sports_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = CloudTvColors.TextSecondary,
                modifier = Modifier.fillMaxWidth(0.9f),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .border(1.dp, Color.White.copy(alpha = 0.08f), shape),
        )
    }
}

@Composable
fun ScheduleCard(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CloudTvColors.Surface)
            .border(1.dp, CloudTvColors.BorderSoft, shape)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(CloudTvColors.Red.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = CloudTvColors.Red,
                    modifier = Modifier.size(21.dp),
                )
            }
            Box(Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.sports_schedule_badge).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = CloudTvColors.Red,
                )
                Text(
                    text = stringResource(R.string.sports_schedule_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = CloudTvColors.TextPrimary,
                )
            }
        }
        Box(Modifier.size(14.dp))
        Text(
            text = stringResource(R.string.sports_schedule_empty_title),
            style = MaterialTheme.typography.titleMedium,
            color = CloudTvColors.TextPrimary,
        )
        Box(Modifier.size(5.dp))
        Text(
            text = stringResource(R.string.sports_schedule_empty_message),
            style = MaterialTheme.typography.bodyMedium,
            color = CloudTvColors.TextSecondary,
        )
    }
}
