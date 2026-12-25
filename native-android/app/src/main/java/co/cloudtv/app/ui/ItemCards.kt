package co.cloudtv.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.cloudtv.app.data.LiveChannel
import co.cloudtv.app.ui.theme.AccentOrange
import co.cloudtv.app.ui.theme.SoftText

@Composable
fun PosterCard(
    title: String,
    image: String,
    modifier: Modifier = Modifier,
    showTitle: Boolean = true,
    shadow: Boolean = true,
    subtitle: String? = null,
    badge: String? = null,
    onClick: () -> Unit,
) {
    Column(modifier = modifier.clip(RoundedCornerShape(12.dp)).clickable { onClick() }) {
        Box {
            PosterImage(
                url = image,
                contentDescription = title,
                modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f),
            )
            if (!badge.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xCC000000))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(badge, color = AccentOrange, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (showTitle) {
            Spacer(Modifier.height(6.dp))
            Text(
                title,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = if (shadow) TextStyle(shadow = Shadow(Color.Black, blurRadius = 8f)) else TextStyle.Default,
            )
        }
        if (!subtitle.isNullOrBlank()) {
            Text(subtitle, color = SoftText, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun WideTitleRow(
    title: String,
    image: String,
    meta: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onClick() }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PosterImage(url = image, contentDescription = title, modifier = Modifier.width(64.dp).height(90.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (meta.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(meta, color = SoftText, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = AccentOrange.copy(alpha = 0.9f))
    }
}

@Composable
fun CompactTitleCard(
    title: String,
    image: String,
    meta: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onClick() },
    ) {
        PosterImage(url = image, contentDescription = title, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f), cornerRadius = 12)
        Column(modifier = Modifier.padding(8.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (meta.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(meta, color = SoftText, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun ChannelListRow(
    channel: LiveChannel,
    favorite: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onClick() }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PosterImage(url = channel.icon, contentDescription = channel.name, modifier = Modifier.size(52.dp), cornerRadius = 10)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(channel.name, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (channel.tvArchive) {
                    Text("● ", color = AccentOrange, fontSize = 10.sp)
                    Text("Catch-up", color = SoftText, fontSize = 11.sp)
                }
            }
        }
        IconButton(onClick = onFavorite) {
            Icon(
                if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = null,
                tint = if (favorite) AccentOrange else SoftText,
            )
        }
    }
}

@Composable
fun ChannelGridTile(
    channel: LiveChannel,
    favorite: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            PosterImage(url = channel.icon, contentDescription = channel.name, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f), cornerRadius = 12)
            IconButton(onClick = onFavorite, modifier = Modifier.align(Alignment.TopEnd).size(36.dp)) {
                Icon(
                    if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = null,
                    tint = if (favorite) AccentOrange else Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Text(
            channel.name,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
        )
    }
}

@Composable
fun HistoryProgressBar(progress: Float, modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        color = AccentOrange,
        trackColor = Color(0x44FFFFFF),
        modifier = modifier,
    )
}

@Composable
fun ContinueCard(
    title: String,
    subtitle: String,
    image: String,
    progress: Float,
    remaining: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .width(210.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onClick() },
    ) {
        Box {
            PosterImage(url = image, contentDescription = title, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f), cornerRadius = 12)
            Box(
                modifier = Modifier.align(Alignment.Center).size(40.dp).clip(RoundedCornerShape(50)).background(Color(0x99000000)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
            }
            HistoryProgressBar(
                progress = progress,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp),
            )
        }
        Column(modifier = Modifier.padding(8.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = SoftText, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(remaining, color = AccentOrange, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun FavoriteBadgeTile(title: String, image: String, typeLabel: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier = modifier.clip(RoundedCornerShape(12.dp)).clickable { onClick() }) {
        Box {
            PosterImage(url = image, contentDescription = title, modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f))
            if (typeLabel.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xCC000000))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(typeLabel, color = Color.White, fontSize = 10.sp)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(title, color = MaterialTheme.colorScheme.onBackground, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun TypeIcon(type: String) {
    Icon(
        if (type == "live") Icons.Default.Tv else Icons.Default.PlayArrow,
        contentDescription = null,
        tint = AccentOrange,
        modifier = Modifier.size(16.dp),
    )
}
