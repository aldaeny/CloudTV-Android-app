package co.cloudtv.app.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import co.cloudtv.app.R
import co.cloudtv.app.data.Channel
import co.cloudtv.app.ui.theme.CloudTvColors

enum class CloudTvButtonStyle { PRIMARY, SECONDARY, GHOST, DANGER }

@Composable
fun CloudTvButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: CloudTvButtonStyle = CloudTvButtonStyle.PRIMARY,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.04f else 1f, label = "buttonScale")
    val background = when (style) {
        CloudTvButtonStyle.PRIMARY -> if (enabled) CloudTvColors.Red else CloudTvColors.Red.copy(alpha = 0.35f)
        CloudTvButtonStyle.SECONDARY -> CloudTvColors.SurfaceHigh
        CloudTvButtonStyle.GHOST -> Color.Transparent
        CloudTvButtonStyle.DANGER -> CloudTvColors.Error.copy(alpha = 0.18f)
    }
    val contentColor = when (style) {
        CloudTvButtonStyle.PRIMARY -> Color.White
        CloudTvButtonStyle.SECONDARY -> CloudTvColors.TextPrimary
        CloudTvButtonStyle.GHOST -> CloudTvColors.TextSecondary
        CloudTvButtonStyle.DANGER -> CloudTvColors.Error
    }
    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.55f
            }
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .border(
                width = if (focused) 2.dp else if (style == CloudTvButtonStyle.SECONDARY) 1.dp else 0.dp,
                color = if (focused) Color.White else CloudTvColors.Border,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
            Box(Modifier.size(8.dp))
        }
        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun CloudTvIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = CloudTvColors.TextPrimary,
    background: Color = Color.Transparent,
    size: Dp = 44.dp,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (focused) CloudTvColors.SurfaceHigh else background)
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) Color.White else Color.Transparent,
                shape = CircleShape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) tint else tint.copy(alpha = 0.4f),
            modifier = Modifier.size(size * 0.5f),
        )
    }
}

@Composable
fun CloudTvMark(modifier: Modifier = Modifier) {
    androidx.compose.foundation.Image(
        painter = painterResource(R.drawable.ic_cloudtv_mark),
        contentDescription = null,
        modifier = modifier,
    )
}

@Composable
fun categoryIcon(category: String): ImageVector {
    val normalized = category.lowercase()
    return when {
        normalized.contains("sport") -> Icons.Rounded.SportsSoccer
        normalized.contains("news") -> Icons.Rounded.Newspaper
        normalized.contains("movie") -> Icons.Rounded.Movie
        normalized.contains("series") -> Icons.Rounded.LiveTv
        normalized.contains("kid") || normalized.contains("family") -> Icons.Rounded.ChildCare
        normalized.contains("music") -> Icons.Rounded.MusicNote
        normalized.contains("doc") -> Icons.Rounded.Public
        normalized.contains("life") -> Icons.Rounded.Spa
        normalized.contains("entertain") -> Icons.Rounded.Theaters
        else -> Icons.Rounded.Tv
    }
}

@Composable
fun categoryLabel(category: String): String {
    val normalized = category.trim().lowercase()
    return when (normalized) {
        "sports" -> stringResource(R.string.category_sports)
        "news" -> stringResource(R.string.category_news)
        "general" -> stringResource(R.string.category_general)
        "movies", "movie" -> stringResource(R.string.category_movies)
        "entertainment" -> stringResource(R.string.category_entertainment)
        "kids & family", "kids", "family" -> stringResource(R.string.category_kids_family)
        "series" -> stringResource(R.string.category_series)
        "music" -> stringResource(R.string.category_music)
        "documentary" -> stringResource(R.string.category_documentary)
        "lifestyle" -> stringResource(R.string.category_lifestyle)
        else -> category
    }
}

private fun channelInitials(name: String): String {
    val skip = setOf("HD", "TV", "SPORTS", "SPORT", "LIVE", "CHANNEL", "THE", "&")
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    val significant = words.filter { it.uppercase() !in skip }
    val picked = (if (significant.isNotEmpty()) significant else words).take(2)
    val initials = picked.joinToString("") { it.first().uppercase() }
    return initials.ifBlank { name.take(2).uppercase().ifBlank { "CT" } }
}

@Composable
fun ChannelLogoTile(
    channel: Channel,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    fallbackTextStyle: TextStyle? = null,
    contentPadding: Dp = 6.dp,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val baseModifier = modifier
        .clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(CloudTvColors.SurfaceHigh, CloudTvColors.SurfaceElevated),
            ),
        )
    val logoUrl = channel.logoUrl
    if (logoUrl.isNullOrBlank()) {
        ChannelLogoFallback(
            channel = channel,
            modifier = baseModifier,
            textStyle = fallbackTextStyle ?: MaterialTheme.typography.titleMedium,
        )
    } else {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(logoUrl)
                .crossfade(180)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = baseModifier,
            loading = {
                ChannelLogoFallback(
                    channel = channel,
                    modifier = Modifier.fillMaxSize(),
                    textStyle = fallbackTextStyle ?: MaterialTheme.typography.titleMedium,
                )
            },
            error = {
                ChannelLogoFallback(
                    channel = channel,
                    modifier = Modifier.fillMaxSize(),
                    textStyle = fallbackTextStyle ?: MaterialTheme.typography.titleMedium,
                )
            },
            success = {
                SubcomposeAsyncImageContent(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding),
                )
            },
        )
    }
}

@Composable
private fun ChannelLogoFallback(
    channel: Channel,
    modifier: Modifier = Modifier,
    textStyle: TextStyle = MaterialTheme.typography.titleMedium,
) {
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                listOf(
                    CloudTvColors.Red.copy(alpha = 0.30f),
                    CloudTvColors.SurfaceHigh,
                    CloudTvColors.SurfaceElevated,
                ),
            ),
        ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = channelInitials(channel.name),
            style = textStyle.copy(fontWeight = FontWeight.Black, letterSpacing = 0.5.sp),
            color = Color.White,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun LiveBadge(
    modifier: Modifier = Modifier,
    text: String = stringResource(R.string.live_badge),
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(CloudTvColors.Red.copy(alpha = 0.16f))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(CloudTvColors.Red),
        )
        Box(Modifier.size(4.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = CloudTvColors.Red,
            maxLines = 1,
        )
    }
}

@Composable
fun UnavailableBadge(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.live_unavailable),
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(CloudTvColors.SurfaceHigh)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelSmall,
        color = CloudTvColors.TextSecondary,
        maxLines = 1,
    )
}

@Composable
fun SectionHeading(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = CloudTvColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = CloudTvColors.TextTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            CloudTvButton(
                text = actionLabel,
                onClick = onAction,
                style = CloudTvButtonStyle.GHOST,
            )
        }
    }
}

@Composable
fun ChannelCard(
    channel: Channel,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (channel.isPlayable) 1f else 0.72f)
            .clip(shape)
            .background(if (focused) CloudTvColors.SurfaceHigh else CloudTvColors.Surface)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White else CloudTvColors.BorderSoft,
                shape = shape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = channel.isPlayable,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChannelLogoTile(
            channel = channel,
            modifier = Modifier.size(width = 92.dp, height = 58.dp),
            cornerRadius = 10.dp,
            contentPadding = 5.dp,
        )
        Box(Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = channel.name,
                style = MaterialTheme.typography.titleMedium,
                color = CloudTvColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(Modifier.size(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = categoryLabel(channel.category),
                    style = MaterialTheme.typography.bodySmall,
                    color = CloudTvColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Box(Modifier.size(8.dp))
                if (channel.isPlayable) {
                    LiveBadge()
                } else {
                    UnavailableBadge()
                }
            }
        }
        CloudTvIconButton(
            icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = stringResource(
                if (isFavorite) R.string.action_favorite_remove else R.string.action_favorite_add,
            ),
            onClick = onToggleFavorite,
            tint = if (isFavorite) CloudTvColors.Red else CloudTvColors.TextSecondary,
        )
    }
}

@Composable
fun HeroFallbackArtwork(modifier: Modifier = Modifier) {
    androidx.compose.foundation.Image(
        painter = painterResource(R.drawable.sports_hero),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}

@Composable
fun Modifier.shimmer(): Modifier {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "shimmerAlpha",
    )
    return this.background(CloudTvColors.SurfaceElevated.copy(alpha = alpha))
}

@Composable
fun LoadingCatalogState(modifier: Modifier = Modifier, isTv: Boolean = false) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(if (isTv) 36.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (isTv) 22.dp else 14.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = if (isTv) 300.dp else 190.dp)
                .clip(RoundedCornerShape(20.dp))
                .shimmer(),
        )
        repeat(if (isTv) 3 else 5) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (isTv) 88.dp else 72.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .shimmer(),
            )
        }
    }
}

@Composable
fun ErrorState(
    title: String,
    message: String,
    retryLabel: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    offline: Boolean = false,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(CloudTvColors.Red.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (offline) Icons.Rounded.WifiOff else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = CloudTvColors.Red,
                modifier = Modifier.size(30.dp),
            )
        }
        Box(Modifier.size(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = CloudTvColors.TextPrimary,
            textAlign = TextAlign.Center,
        )
        Box(Modifier.size(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = CloudTvColors.TextSecondary,
            textAlign = TextAlign.Center,
        )
        Box(Modifier.size(18.dp))
        CloudTvButton(text = retryLabel, onClick = onRetry)
    }
}

@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(CloudTvColors.SurfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Tv,
                contentDescription = null,
                tint = CloudTvColors.TextSecondary,
                modifier = Modifier.size(26.dp),
            )
        }
        Box(Modifier.size(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = CloudTvColors.TextPrimary,
            textAlign = TextAlign.Center,
        )
        Box(Modifier.size(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = CloudTvColors.TextSecondary,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Box(Modifier.size(14.dp))
            CloudTvButton(text = actionLabel, onClick = onAction, style = CloudTvButtonStyle.SECONDARY)
        }
    }
}
