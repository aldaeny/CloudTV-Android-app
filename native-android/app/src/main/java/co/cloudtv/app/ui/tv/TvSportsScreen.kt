package co.cloudtv.app.ui.tv

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.cloudtv.app.R
import co.cloudtv.app.data.Catalog
import co.cloudtv.app.data.Channel
import co.cloudtv.app.ui.components.EmptyState
import co.cloudtv.app.ui.theme.CloudTvColors
import kotlinx.coroutines.delay

@Composable
fun TvSportsScreen(
    catalog: Catalog,
    onPlay: (Channel) -> Unit,
    onChannelFocused: (String) -> Unit,
    restoreChannelId: String?,
    focusRestoreTick: Int,
) {
    val sportsChannels = catalog.sportsChannels
    val playableSports = catalog.playableSportsChannels
    val rowFocusRequesters = remember { mutableStateMapOf<String, FocusRequester>() }
    val windowFocused by rememberWindowIsFocused()
    var initialFocusApplied by remember { mutableStateOf(false) }

    LaunchedEffect(windowFocused) {
        if (!windowFocused) {
            initialFocusApplied = false
            return@LaunchedEffect
        }
        if (initialFocusApplied) return@LaunchedEffect
        delay(250)
        val initialId = restoreChannelId?.takeIf { id -> sportsChannels.any { it.id == id } }
            ?: sportsChannels.firstOrNull { it.isPlayable }?.id
            ?: sportsChannels.firstOrNull()?.id
        if (initialId != null) {
            repeat(15) {
                val requester = rowFocusRequesters[initialId]
                if (requester != null && runCatching { requester.requestFocus() }.isSuccess) {
                    initialFocusApplied = true
                    return@LaunchedEffect
                }
                delay(80)
            }
        }
    }

    LaunchedEffect(focusRestoreTick) {
        if (focusRestoreTick > 0) {
            withFrameNanos { }
            val targetId = restoreChannelId?.takeIf { id -> sportsChannels.any { it.id == id } }
                ?: sportsChannels.firstOrNull { it.isPlayable }?.id
                ?: sportsChannels.firstOrNull()?.id
            if (targetId != null) {
                repeat(10) {
                    val requester = rowFocusRequesters[targetId]
                    if (requester != null && runCatching { requester.requestFocus() }.isSuccess) {
                        return@LaunchedEffect
                    }
                    delay(60)
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 18.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
                .clip(RoundedCornerShape(22.dp))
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
                            0f to Color.Black.copy(alpha = 0.20f),
                            0.45f to Color.Black.copy(alpha = 0.55f),
                            1f to Color.Black.copy(alpha = 0.95f),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 24.dp, vertical = 18.dp),
            ) {
                TvStatusPill(text = stringResource(R.string.live_badge))
                Box(Modifier.size(6.dp))
                Text(
                    text = stringResource(R.string.sports_title),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 36.sp,
                        lineHeight = 40.sp,
                        fontWeight = FontWeight.Black,
                    ),
                    color = Color.White,
                    maxLines = 1,
                )
                Text(
                    text = stringResource(R.string.sports_subtitle),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = CloudTvColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp)),
            )
        }

        Box(Modifier.size(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(0.54f)
                    .fillMaxHeight(),
            ) {
                TvSectionHeading(
                    title = stringResource(R.string.sports_live_now),
                    subtitle = if (sportsChannels.isEmpty()) {
                        stringResource(R.string.sports_no_channels)
                    } else {
                        stringResource(R.string.sports_live_status) + " • " + playableSports.size
                    },
                )
                Box(Modifier.size(8.dp))
                val listShape = RoundedCornerShape(18.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(listShape)
                        .background(CloudTvColors.Surface)
                        .border(1.dp, CloudTvColors.BorderSoft, listShape),
                ) {
                    if (sportsChannels.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            EmptyState(
                                title = stringResource(R.string.sports_no_channels),
                                message = stringResource(R.string.sports_schedule_empty_title),
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            items(sportsChannels, key = { it.id }) { channel ->
                                TvSportsRow(
                                    channel = channel,
                                    onClick = { if (channel.isPlayable) onPlay(channel) },
                                    focusRequesters = rowFocusRequesters,
                                    onFocused = { onChannelFocused(channel.id) },
                                )
                            }
                        }
                    }
                }
            }

            TvSchedulePanel(
                playableSportsCount = playableSports.size,
                totalSportsCount = sportsChannels.size,
                modifier = Modifier
                    .weight(0.46f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun TvSportsRow(
    channel: Channel,
    onClick: () -> Unit,
    focusRequesters: MutableMap<String, FocusRequester>,
    onFocused: () -> Unit,
) {
    val requester = remember(channel.id) { FocusRequester() }
    DisposableEffect(channel.id) {
        focusRequesters[channel.id] = requester
        onDispose {
            if (focusRequesters[channel.id] === requester) {
                focusRequesters.remove(channel.id)
            }
        }
    }
    TvChannelListRow(
        channel = channel,
        selected = false,
        onClick = onClick,
        focusRequester = requester,
        onFocused = onFocused,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun TvSchedulePanel(
    playableSportsCount: Int,
    totalSportsCount: Int,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(CloudTvColors.Surface)
            .border(1.dp, CloudTvColors.BorderSoft, shape)
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TvRoundIconBadge(icon = Icons.Rounded.CalendarMonth, size = 50)
            Box(Modifier.size(13.dp))
            Column {
                Text(
                    text = stringResource(R.string.sports_schedule_badge).uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 12.sp,
                        letterSpacing = 1.2.sp,
                    ),
                    color = CloudTvColors.Red,
                )
                Text(
                    text = stringResource(R.string.sports_schedule_title),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    color = CloudTvColors.TextPrimary,
                )
            }
        }
        Box(Modifier.size(16.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(CloudTvColors.BorderSoft),
        )
        Box(Modifier.size(16.dp))
        Text(
            text = stringResource(R.string.sports_schedule_empty_title),
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = CloudTvColors.TextPrimary,
        )
        Box(Modifier.size(6.dp))
        Text(
            text = stringResource(R.string.sports_schedule_empty_message),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 22.sp),
            color = CloudTvColors.TextSecondary,
        )
        Box(Modifier.weight(1f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(CloudTvColors.SurfaceElevated)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.sports_live_status),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                color = CloudTvColors.TextSecondary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$playableSportsCount / $totalSportsCount",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = CloudTvColors.TextPrimary,
                maxLines = 1,
            )
        }
    }
}
