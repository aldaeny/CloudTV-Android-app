package co.cloudtv.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import co.cloudtv.app.R
import co.cloudtv.app.data.CatalogError
import co.cloudtv.app.data.Category
import co.cloudtv.app.data.Channel
import co.cloudtv.app.ui.theme.AppText
import co.cloudtv.app.ui.theme.CloudTvOutline
import co.cloudtv.app.ui.theme.CloudTvRed
import co.cloudtv.app.ui.theme.CloudTvSurface
import co.cloudtv.app.ui.theme.CloudTvSurfaceHigh
import co.cloudtv.app.ui.theme.CloudTvTextSecondary
import co.cloudtv.app.util.formatCount

@Composable
fun channelCountLabel(count: Int): String =
    if (count == 1) {
        stringResource(R.string.live_channel_count_one, formatCount(count))
    } else {
        stringResource(R.string.live_channel_count, formatCount(count))
    }

/**
 * TV/remote-friendly card click handling: one explicit focus target for D-pad/remote navigation,
 * tap handling for touch, center/enter key activation and an accessibility onClick action.
 */
private fun Modifier.cardClickable(
    interactionSource: MutableInteractionSource,
    onClickAction: () -> Unit,
): Modifier = this
    .pointerInput(onClickAction) {
        detectTapGestures(onTap = { onClickAction() })
    }
    .onKeyEvent { event ->
        if (event.type == KeyEventType.KeyUp &&
            (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter)
        ) {
            onClickAction()
            true
        } else {
            false
        }
    }
    .semantics {
        role = Role.Button
        onClick {
            onClickAction()
            true
        }
    }
    .focusable(interactionSource = interactionSource, indication = null)

@Composable
fun BrandMark(
    modifier: Modifier = Modifier,
    markSize: Dp = 32.dp,
    showWordmark: Boolean = true,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(R.drawable.ic_cloudtv_mark),
            contentDescription = stringResource(R.string.cd_cloudtv_logo),
            modifier = Modifier.size(markSize),
            contentScale = ContentScale.Fit,
        )
        if (showWordmark) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun ChannelLogo(
    logoUrl: String?,
    name: String,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(12.dp),
    logoPadding: Dp = 6.dp,
    fallbackStyle: TextStyle = AppText.title2,
    backgroundColor: Color = CloudTvSurfaceHigh,
) {
    Box(
        modifier = modifier.clip(shape).background(backgroundColor),
        contentAlignment = Alignment.Center,
    ) {
        if (logoUrl.isNullOrBlank()) {
            LogoMonogram(name = name, style = fallbackStyle)
        } else {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(logoUrl).crossfade(true).build(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(logoPadding),
                loading = { LogoMonogram(name = name, style = fallbackStyle) },
                error = { LogoMonogram(name = name, style = fallbackStyle) },
                success = { SubcomposeAsyncImageContent() },
            )
        }
    }
}

@Composable
private fun LogoMonogram(name: String, style: TextStyle) {
    val initials = remember(name) {
        val words = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        when {
            words.isEmpty() -> name.trim().take(2).uppercase()
            words.size == 1 -> words[0].take(2).uppercase()
            else -> (words[0].take(1) + words[1].take(1)).uppercase()
        }
    }
    Text(
        text = initials,
        style = style,
        color = Color.White.copy(alpha = 0.82f),
        maxLines = 1,
        textAlign = TextAlign.Center,
    )
}

@Composable
fun QualityBadge(text: String, unavailable: Boolean = false, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(if (unavailable) CloudTvSurfaceHigh else CloudTvRed)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = AppText.badge,
            color = if (unavailable) MaterialTheme.colorScheme.onSurfaceVariant else Color.White,
            maxLines = 1,
        )
    }
}

@Composable
fun CategoryCard(
    category: Category,
    countText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    aspectRatio: Float = 1.12f,
    onFocusChanged: (Boolean) -> Unit = {},
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.03f else 1f, label = "categoryFocus")
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .onFocusChanged { onFocusChanged(it.isFocused) }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .aspectRatio(aspectRatio)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF20242C), Color(0xFF0D0F13)),
                )
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) CloudTvRed else CloudTvOutline,
                shape = shape,
            )
            .cardClickable(interaction, onClick),
    ) {
        Box(
            modifier = Modifier
                .size(132.dp)
                .align(Alignment.TopEnd)
                .background(
                    Brush.radialGradient(
                        colors = listOf(CloudTvRed.copy(alpha = 0.38f), Color.Transparent),
                    ),
                    CircleShape,
                ),
        )
        if (!category.artworkLogoUrl.isNullOrBlank()) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(category.artworkLogoUrl).crossfade(true).build(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(88.dp)
                    .padding(4.dp),
                loading = { CategoryGlyph() },
                error = { CategoryGlyph() },
                success = { SubcomposeAsyncImageContent() },
            )
        } else {
            CategoryGlyph(modifier = Modifier.align(Alignment.Center))
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Transparent,
                            0.45f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.90f),
                        )
                    )
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Text(
                text = category.name,
                style = AppText.rowTitle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = countText,
                style = AppText.caption,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CategoryGlyph(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(CloudTvRed.copy(alpha = 0.16f))
            .border(1.dp, CloudTvRed.copy(alpha = 0.35f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.LiveTv,
            contentDescription = null,
            tint = CloudTvRed,
            modifier = Modifier.size(36.dp),
        )
    }
}

@Composable
fun ChannelCard(
    channel: Channel,
    selected: Boolean,
    favorite: Boolean,
    showQuality: Boolean,
    unavailableText: String,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    onFocusChanged: (Boolean) -> Unit = {},
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.04f else 1f, label = "channelFocus")
    val shape = RoundedCornerShape(16.dp)
    val borderColor = when {
        focused -> CloudTvRed
        selected -> CloudTvRed.copy(alpha = 0.85f)
        else -> CloudTvOutline
    }
    val borderWidth = if (focused || selected) 2.dp else 1.dp
    Box(
        modifier = modifier
            .onFocusChanged { onFocusChanged(it.isFocused) }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .aspectRatio(0.92f)
            .clip(shape)
            .background(if (selected) Color(0xFF231015) else MaterialTheme.colorScheme.surface)
            .border(borderWidth, borderColor, shape)
            .semantics { this.selected = selected }
            .cardClickable(interaction, onClick),
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                ChannelLogo(
                    logoUrl = channel.logoUrl,
                    name = channel.name,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(12.dp),
                    logoPadding = 8.dp,
                    fallbackStyle = AppText.title2,
                    backgroundColor = Color(0xFF0D0F13),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = channel.name,
                style = AppText.rowTitle.copy(fontSize = 13.sp, lineHeight = 17.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val quality = if (showQuality) channel.quality?.label else null
                when {
                    !channel.isPlayable -> QualityBadge(unavailableText, unavailable = true)
                    quality != null -> QualityBadge(quality)
                    else -> Text(
                        text = channel.category,
                        style = AppText.caption2,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(CloudTvRed),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = stringResource(R.string.cd_selected),
                    tint = Color.White,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(32.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(role = Role.Button, onClick = onToggleFavorite),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = stringResource(
                    if (favorite) R.string.cd_favorite_remove else R.string.cd_favorite_add,
                    channel.name,
                ),
                tint = if (favorite) CloudTvRed else Color.White,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@Composable
fun ChannelRow(
    channel: Channel,
    favorite: Boolean,
    showQuality: Boolean,
    unavailableText: String,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) CloudTvRed else CloudTvOutline,
                shape = shape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChannelLogo(
            logoUrl = channel.logoUrl,
            name = channel.name,
            modifier = Modifier.size(54.dp),
            logoPadding = 5.dp,
            fallbackStyle = AppText.rowTitle,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = channel.name,
                style = AppText.rowTitle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = channel.category,
                    style = AppText.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!channel.isPlayable) {
                    Spacer(Modifier.width(8.dp))
                    QualityBadge(unavailableText, unavailable = true)
                } else {
                    val quality = if (showQuality) channel.quality?.label else null
                    if (quality != null) {
                        Spacer(Modifier.width(8.dp))
                        QualityBadge(quality)
                    }
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onToggleFavorite),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = stringResource(
                    if (favorite) R.string.cd_favorite_remove else R.string.cd_favorite_add,
                    channel.name,
                ),
                tint = if (favorite) CloudTvRed else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = {
            Text(
                text = placeholder,
                style = AppText.body,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.cd_clear_search),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        textStyle = AppText.body.copy(color = MaterialTheme.colorScheme.onSurface),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            focusedBorderColor = CloudTvRed,
            unfocusedBorderColor = CloudTvOutline,
            cursorColor = CloudTvRed,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        ),
    )
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = CloudTvRed,
            contentColor = Color.White,
            disabledContainerColor = CloudTvRed.copy(alpha = 0.35f),
            disabledContentColor = Color.White.copy(alpha = 0.6f),
        ),
    ) {
        Text(text = text, style = AppText.rowTitle, maxLines = 1)
    }
}

@Composable
fun BorderedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onBackground),
    ) {
        Text(text = text, style = AppText.rowTitle, maxLines = 1)
    }
}

@Composable
fun ScreenTitle(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = AppText.screenTitle,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = AppText.footnote,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = AppText.sectionLabel,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun RefreshIconButton(
    refreshing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (refreshing) {
            CircularProgressIndicator(
                color = CloudTvRed,
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp),
            )
        } else {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = stringResource(R.string.cd_refresh),
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BrandMark(markSize = 72.dp)
        Spacer(Modifier.height(28.dp))
        CircularProgressIndicator(color = CloudTvRed, strokeWidth = 3.dp)
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.state_loading),
            style = AppText.title3,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.state_loading_subtitle),
            style = AppText.footnote,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = CloudTvRed,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = AppText.title3,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        if (!message.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                style = AppText.footnote,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun ErrorState(
    error: CatalogError?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val titleRes = if (error is CatalogError.Offline) R.string.state_offline_title else R.string.state_error_title
    val messageRes = when (error) {
        is CatalogError.Offline -> R.string.state_offline_message
        is CatalogError.Server -> R.string.state_error_server_message
        is CatalogError.InvalidResponse -> R.string.state_error_invalid_message
        else -> R.string.state_error_unknown_message
    }
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(CloudTvRed.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = CloudTvRed,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(titleRes),
            style = AppText.title3,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(messageRes),
            style = AppText.footnote,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        PrimaryButton(text = stringResource(R.string.action_try_again), onClick = onRetry)
    }
}

@Composable
fun SettingsCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, CloudTvOutline, RoundedCornerShape(18.dp)),
    ) {
        content()
    }
}

@Composable
fun SettingsDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(1.dp)
            .background(CloudTvOutline.copy(alpha = 0.65f)),
    )
}

@Composable
fun SettingsToggleRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (focused) CloudTvRed.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AppText.rowTitle,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = AppText.footnote,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = CloudTvRed,
                uncheckedThumbColor = CloudTvTextSecondary,
                uncheckedTrackColor = CloudTvSurfaceHigh,
                uncheckedBorderColor = CloudTvOutline,
            ),
        )
    }
}

@Composable
fun SettingsActionRow(
    title: String,
    subtitle: String?,
    icon: ImageVector? = null,
    showSpinner: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (focused) CloudTvRed.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = CloudTvRed,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AppText.rowTitle,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = AppText.footnote,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (showSpinner) {
            Spacer(Modifier.width(12.dp))
            CircularProgressIndicator(color = CloudTvRed, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun SettingsChoiceRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (focused) CloudTvRed.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = AppText.body,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = stringResource(R.string.cd_selected),
                tint = CloudTvRed,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
