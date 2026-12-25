package co.cloudtv.app.ui.tv

import android.view.ViewTreeObserver
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.cloudtv.app.data.Channel
import co.cloudtv.app.ui.components.ChannelLogoTile
import co.cloudtv.app.ui.components.LiveBadge
import co.cloudtv.app.ui.components.UnavailableBadge
import co.cloudtv.app.ui.components.categoryLabel
import co.cloudtv.app.ui.theme.CloudTvColors

/**
 * Tracks whether the Activity window currently has focus (for example after a TV app starts,
 * after a density/display change, or when returning from a system dialog). TV screens wait for
 * this before applying their initial D-pad focus so the first focus request is not lost while
 * the window is still unfocused.
 */
@Composable
fun rememberWindowIsFocused(): State<Boolean> {
    val view = LocalView.current
    val focused = remember(view) { mutableStateOf(view.hasWindowFocus()) }
    DisposableEffect(view) {
        val listener = ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
            focused.value = hasFocus
        }
        view.viewTreeObserver.addOnWindowFocusChangeListener(listener)
        onDispose {
            view.viewTreeObserver.removeOnWindowFocusChangeListener(listener)
        }
    }
    return focused
}

@Composable
fun TvActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = true,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.05f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tvActionScale",
    )
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(
                when {
                    primary -> if (enabled) CloudTvColors.Red else CloudTvColors.Red.copy(alpha = 0.35f)
                    else -> if (focused) CloudTvColors.SurfaceHigh else CloudTvColors.SurfaceElevated
                },
            )
            .border(
                width = if (focused) 2.5.dp else if (primary) 0.dp else 1.dp,
                color = when {
                    focused -> Color.White
                    primary -> Color.Transparent
                    else -> CloudTvColors.Border
                },
                shape = shape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(23.dp),
            )
            Box(Modifier.size(9.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 17.sp),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun TvSectionHeading(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
            color = CloudTvColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
            Box(Modifier.size(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                color = CloudTvColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun TvCategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int? = null,
    focusRequester: FocusRequester? = null,
    onFocused: (() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, label = "tvChipScale")
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { if (it.isFocused) onFocused?.invoke() }
            .heightIn(min = 46.dp)
            .clip(shape)
            .background(
                when {
                    selected -> CloudTvColors.Red
                    focused -> CloudTvColors.SurfaceHigh
                    else -> CloudTvColors.SurfaceElevated
                },
            )
            .border(
                width = when {
                    focused -> 2.5.dp
                    selected -> 0.dp
                    else -> 1.dp
                },
                color = when {
                    focused -> Color.White
                    selected -> Color.Transparent
                    else -> CloudTvColors.Border
                },
                shape = shape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics { this.selected = selected }
            .padding(horizontal = 20.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
            color = if (selected) Color.White else CloudTvColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (count != null) {
            Box(Modifier.size(8.dp))
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) Color.White.copy(alpha = 0.82f) else CloudTvColors.TextTertiary,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun TvPosterChannelCard(
    channel: Channel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onFocused: (() -> Unit)? = null,
    unavailable: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.055f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tvCardScale",
    )
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .width(224.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { if (it.isFocused) onFocused?.invoke() }
            .clip(shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .alpha(if (unavailable) 0.65f else 1f),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(shape)
                .background(if (focused) CloudTvColors.SurfaceHigh else CloudTvColors.Surface)
                .border(
                    width = if (focused) 2.5.dp else 1.dp,
                    color = if (focused) Color.White else CloudTvColors.Border,
                    shape = shape,
                ),
        ) {
            ChannelLogoTile(
                channel = channel,
                modifier = Modifier.fillMaxSize().padding(10.dp),
                cornerRadius = 12.dp,
                fallbackTextStyle = MaterialTheme.typography.headlineMedium,
                contentPadding = 10.dp,
            )
            if (unavailable) {
                UnavailableBadge(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(9.dp),
                )
            } else {
                LiveBadge(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(9.dp),
                )
            }
        }
        Box(Modifier.size(9.dp))
        Text(
            text = channel.name,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 21.sp,
            ),
            color = if (focused) Color.White else CloudTvColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        Text(
            text = categoryLabel(channel.category),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = CloudTvColors.TextTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

@Composable
fun TvChannelListRow(
    channel: Channel,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onFocused: (() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { if (it.isFocused) onFocused?.invoke() }
            .clip(shape)
            .background(
                when {
                    focused -> CloudTvColors.SurfaceHigh
                    selected -> CloudTvColors.Red.copy(alpha = 0.16f)
                    else -> Color.Transparent
                },
            )
            .border(
                width = when {
                    focused -> 2.5.dp
                    selected -> 1.dp
                    else -> 0.dp
                },
                color = when {
                    focused -> Color.White
                    selected -> CloudTvColors.Red
                    else -> Color.Transparent
                },
                shape = shape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { this.selected = selected }
            .alpha(if (channel.isPlayable) 1f else 0.66f)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChannelLogoTile(
            channel = channel,
            modifier = Modifier.size(68.dp, 42.dp),
            cornerRadius = 9.dp,
            contentPadding = 4.dp,
            fallbackTextStyle = MaterialTheme.typography.labelMedium,
        )
        Box(Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = channel.name,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                color = CloudTvColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(Modifier.size(2.dp))
            Text(
                text = categoryLabel(channel.category),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = CloudTvColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(Modifier.size(8.dp))
        if (channel.isPlayable) LiveBadge() else UnavailableBadge()
    }
}

@Composable
fun TvStatusPill(text: String, modifier: Modifier = Modifier, tint: Color = CloudTvColors.Red) {
    Text(
        text = text.uppercase(),
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 1.sp),
        color = tint,
        maxLines = 1,
    )
}

@Composable
fun TvRoundIconBadge(icon: ImageVector, modifier: Modifier = Modifier, size: Int = 44) {
    Box(
        modifier = modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(CloudTvColors.Red.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = CloudTvColors.Red,
            modifier = Modifier.size((size * 0.5f).dp),
        )
    }
}

fun tvTextStyle(): TextStyle = TextStyle(fontSize = 16.sp)
