@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package co.cloudtv.app.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import co.cloudtv.app.R
import co.cloudtv.app.ui.PrimaryButton
import co.cloudtv.app.ui.theme.AppText
import co.cloudtv.app.ui.theme.CloudTvOutline
import co.cloudtv.app.ui.theme.CloudTvRed
import co.cloudtv.app.ui.theme.CloudTvSurface
import co.cloudtv.app.ui.theme.CloudTvSurfaceHigh
import co.cloudtv.app.ui.theme.CloudTvTextSecondary
import kotlinx.coroutines.delay

private enum class PlayerPanel { TRACKS, FIT, INFO }

@Composable
fun PlayerScreen(
    state: PlayerUiState,
    player: ExoPlayer?,
    keepControlsVisible: Boolean = false,
    onClose: () -> Unit = {},
    onRetry: () -> Unit = {},
    onPlayPause: () -> Unit = {},
    onPrevious: () -> Unit = {},
    onNext: () -> Unit = {},
    onToggleLock: () -> Unit = {},
    onUnlock: () -> Unit = {},
    onFitModeChange: (FitMode) -> Unit = {},
    onSelectAudio: (TrackChoice) -> Unit = {},
    onSelectText: (TrackChoice?) -> Unit = {},
    onShowControls: () -> Unit = {},
    onHideControls: () -> Unit = {},
    onRotate: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var landscape by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf<PlayerPanel?>(null) }
    val liveLabel = stringResource(R.string.player_live)

    if (!keepControlsVisible && state.controlsVisible && state.isPlaying && !state.locked && state.error == null) {
        LaunchedEffect(state.isPlaying, state.controlsVisible, state.locked, state.channelId) {
            delay(4500)
            onHideControls()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { landscape = it.width > it.height }
            .testTag(if (landscape) "player_landscape" else "player_portrait"),
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                PlayerView(context).apply {
                    useController = false
                    keepScreenOn = true
                }
            },
            update = { view ->
                if (view.player !== player) view.player = player
                view.resizeMode = when (state.fitMode) {
                    FitMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    FitMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    FitMode.STRETCH -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                }
            },
        )

        // Tap surface: toggles the controls when unlocked, never when locked or while a panel is open.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(state.locked, state.controlsVisible, panel) {
                    detectTapGestures {
                        if (state.locked || panel != null) return@detectTapGestures
                        if (state.controlsVisible) onHideControls() else onShowControls()
                    }
                },
        )

        if (state.isBuffering && state.error == null && !state.locked) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(40.dp),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(if (state.reconnecting) R.string.player_reconnecting else R.string.player_buffering),
                    style = AppText.footnote,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
        }

        val currentError = state.error
        if (currentError != null && !state.locked) {
            PlayerErrorCard(
                error = currentError,
                onRetry = onRetry,
                onClose = onClose,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        if (panel == null) {
            if (state.locked) {
                LockedUnlockChip(
                    onUnlock = onUnlock,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            } else if (state.controlsVisible) {
                PlayerTopBar(
                    state = state,
                    landscape = landscape,
                    liveLabel = liveLabel,
                    onClose = onClose,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                if (state.error == null && !state.isBuffering) {
                    PlayerCenterControls(
                        state = state,
                        landscape = landscape,
                        onPrevious = onPrevious,
                        onPlayPause = onPlayPause,
                        onNext = onNext,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                PlayerBottomBar(
                    onTracks = { panel = PlayerPanel.TRACKS },
                    onFit = { panel = PlayerPanel.FIT },
                    onInfo = { panel = PlayerPanel.INFO },
                    onLock = onToggleLock,
                    landscape = landscape,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
                if (landscape) {
                    PlayerCircleButton(
                        icon = Icons.Default.ScreenRotation,
                        contentDescription = stringResource(R.string.player_rotate),
                        onClick = onRotate,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 12.dp),
                        size = 42.dp,
                        iconSize = 22.dp,
                        background = Color.Black.copy(alpha = 0.45f),
                    )
                }
            }
        }

        when (panel) {
            PlayerPanel.TRACKS -> PlayerTracksPanel(
                state = state,
                onDismiss = { panel = null },
                onSelectAudio = { choice ->
                    panel = null
                    onSelectAudio(choice)
                },
                onSelectText = { choice ->
                    panel = null
                    onSelectText(choice)
                },
            )
            PlayerPanel.FIT -> PlayerFitPanel(
                current = state.fitMode,
                onDismiss = { panel = null },
                onSelect = { mode ->
                    panel = null
                    onFitModeChange(mode)
                },
            )
            PlayerPanel.INFO -> PlayerInfoPanel(
                state = state,
                onDismiss = { panel = null },
            )
            null -> Unit
        }
    }
}

@Composable
private fun PlayerTopBar(
    state: PlayerUiState,
    landscape: Boolean,
    liveLabel: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val badgeText: AnnotatedString = buildAnnotatedString {
        withStyle(SpanStyle(color = CloudTvRed, fontWeight = FontWeight.Bold)) { append(liveLabel) }
        val extra = listOfNotNull(state.video.resolutionLabel, state.video.fpsToken).joinToString(" • ")
        if (extra.isNotEmpty()) {
            withStyle(SpanStyle(color = Color.White.copy(alpha = 0.8f))) {
                append(" • ")
                append(extra)
            }
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (landscape) {
                    Modifier.background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color.Black.copy(alpha = 0.78f),
                                1f to Color.Transparent,
                            )
                        )
                    )
                } else {
                    Modifier.background(Color(0xFF08090B))
                }
            )
            .statusBarsPadding()
            .padding(
                horizontal = if (landscape) 16.dp else 10.dp,
                vertical = if (landscape) 8.dp else 10.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (landscape) {
            // Reference layout: centered channel name with the measured technical badge
            // underneath and the circular close button on the far side.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
            ) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = state.channelName,
                        style = AppText.rowTitle.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = badgeText,
                        style = AppText.caption2Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                PlayerCircleButton(
                    icon = Icons.Default.Close,
                    contentDescription = stringResource(R.string.cd_close_player),
                    onClick = onClose,
                    modifier = Modifier.align(Alignment.TopEnd),
                    size = 40.dp,
                    iconSize = 20.dp,
                    background = Color.Black.copy(alpha = 0.55f),
                )
            }
        } else {
            PlayerCircleButton(
                icon = Icons.Default.Close,
                contentDescription = stringResource(R.string.cd_close_player),
                onClick = onClose,
                size = 38.dp,
                iconSize = 20.dp,
                background = Color.White.copy(alpha = 0.12f),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.channelName,
                    style = AppText.playerTitle,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = badgeText,
                    style = AppText.caption2Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PlayerCenterControls(
    state: PlayerUiState,
    landscape: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (landscape) 42.dp else 30.dp),
    ) {
        PlayerCircleButton(
            icon = Icons.Default.SkipPrevious,
            contentDescription = stringResource(R.string.cd_previous_channel),
            onClick = onPrevious,
            enabled = state.canPrevious,
            size = if (landscape) 46.dp else 54.dp,
            iconSize = 26.dp,
            background = Color.Black.copy(alpha = 0.5f),
        )
        PlayerCircleButton(
            icon = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = stringResource(if (state.isPlaying) R.string.player_pause else R.string.player_play),
            onClick = onPlayPause,
            size = if (landscape) 72.dp else 78.dp,
            iconSize = if (landscape) 34.dp else 40.dp,
            // Reference control: large white translucent circle with the dark glyph.
            background = if (landscape) Color.White.copy(alpha = 0.9f) else CloudTvRed,
            tint = if (landscape) Color(0xFF15161A) else Color.White,
        )
        PlayerCircleButton(
            icon = Icons.Default.SkipNext,
            contentDescription = stringResource(R.string.cd_next_channel),
            onClick = onNext,
            enabled = state.canNext,
            size = if (landscape) 46.dp else 54.dp,
            iconSize = 26.dp,
            background = Color.Black.copy(alpha = 0.5f),
        )
    }
}

@Composable
private fun PlayerCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 48.dp,
    iconSize: Dp = 24.dp,
    background: Color = Color.Black.copy(alpha = 0.5f),
    tint: Color = Color.White,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (enabled) background else background.copy(alpha = 0.25f))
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
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint.copy(alpha = if (enabled) tint.alpha else 0.4f),
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun PlayerBottomBar(
    onTracks: () -> Unit,
    onFit: () -> Unit,
    onInfo: () -> Unit,
    onLock: () -> Unit,
    landscape: Boolean,
    modifier: Modifier = Modifier,
) {
    if (landscape) {
        // Reference control panel: a wide rounded translucent bar floating above the video.
        Row(
            modifier = modifier
                .padding(start = 56.dp, end = 56.dp, bottom = 24.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(Color.Black.copy(alpha = 0.62f))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(30.dp))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerBarAction(
                icon = Icons.Default.Subtitles,
                label = stringResource(R.string.player_tracks),
                onClick = onTracks,
                modifier = Modifier.weight(1f),
            )
            PlayerBarAction(
                icon = Icons.Default.AspectRatio,
                label = stringResource(R.string.player_fit),
                onClick = onFit,
                modifier = Modifier.weight(1f),
            )
            PlayerBarAction(
                icon = Icons.Default.Info,
                label = stringResource(R.string.player_info),
                onClick = onInfo,
                modifier = Modifier.weight(1f),
            )
            PlayerBarAction(
                icon = Icons.Default.Lock,
                label = stringResource(R.string.player_lock),
                onClick = onLock,
                modifier = Modifier.weight(1f),
            )
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .background(Color(0xFF08090B))
                .navigationBarsPadding()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerBarAction(
                icon = Icons.Default.Subtitles,
                label = stringResource(R.string.player_tracks),
                onClick = onTracks,
                modifier = Modifier.weight(1f),
            )
            PlayerBarAction(
                icon = Icons.Default.AspectRatio,
                label = stringResource(R.string.player_fit),
                onClick = onFit,
                modifier = Modifier.weight(1f),
            )
            PlayerBarAction(
                icon = Icons.Default.Info,
                label = stringResource(R.string.player_info),
                onClick = onInfo,
                modifier = Modifier.weight(1f),
            )
            PlayerBarAction(
                icon = Icons.Default.Lock,
                label = stringResource(R.string.player_lock),
                onClick = onLock,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PlayerBarAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (focused) Color.White.copy(alpha = 0.12f) else Color.Transparent)
            .border(
                width = if (focused) 1.5.dp else 0.dp,
                color = if (focused) CloudTvRed else Color.Transparent,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(vertical = 6.dp, horizontal = 4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = AppText.caption2,
            color = Color.White.copy(alpha = 0.9f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LockedUnlockChip(onUnlock: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier = modifier.navigationBarsPadding().padding(bottom = 44.dp)) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.72f))
                .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                .clickable(role = Role.Button, onClick = onUnlock)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.LockOpen,
                contentDescription = null,
                tint = CloudTvRed,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.player_tap_to_unlock),
                style = AppText.rowTitle,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun PlayerErrorCard(
    error: PlayerError,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val messageRes = when (error) {
        PlayerError.UNAVAILABLE -> R.string.player_error_unavailable
        PlayerError.ENDED -> R.string.player_error_ended
        PlayerError.GENERIC -> R.string.player_error_message
    }
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .padding(horizontal = 24.dp)
            .widthIn(max = 340.dp)
            .clip(shape)
            .background(CloudTvSurface)
            .border(1.dp, CloudTvOutline, shape)
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            tint = CloudTvRed,
            modifier = Modifier.size(34.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.player_error_title),
            style = AppText.title3,
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(messageRes),
            style = AppText.footnote,
            color = Color.White.copy(alpha = 0.72f),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onClose) {
                Text(
                    text = stringResource(R.string.player_close),
                    style = AppText.rowTitle,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
            PrimaryButton(text = stringResource(R.string.player_retry), onClick = onRetry)
        }
    }
}

@Composable
private fun PlayerPanelDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(CloudTvSurface)
                .border(1.dp, CloudTvOutline, RoundedCornerShape(22.dp)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = AppText.title3,
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.player_dismiss),
                        tint = Color.White.copy(alpha = 0.8f),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 12.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun PlayerTracksPanel(
    state: PlayerUiState,
    onDismiss: () -> Unit,
    onSelectAudio: (TrackChoice) -> Unit,
    onSelectText: (TrackChoice?) -> Unit,
) {
    PlayerPanelDialog(title = stringResource(R.string.player_tracks_title), onDismiss = onDismiss) {
        PanelSectionLabel(stringResource(R.string.player_audio))
        if (state.audioTracks.isEmpty()) {
            PanelEmptyText(stringResource(R.string.player_no_audio))
        } else {
            for (choice in state.audioTracks) {
                PanelChoiceRow(
                    title = choice.label,
                    selected = choice.label == state.selectedAudioLabel,
                    onClick = { onSelectAudio(choice) },
                )
            }
        }
        PanelSectionLabel(stringResource(R.string.player_subtitles))
        if (state.textTracks.isEmpty()) {
            PanelEmptyText(stringResource(R.string.player_no_subtitles))
        } else {
            PanelChoiceRow(
                title = stringResource(R.string.player_subtitles_off),
                selected = state.selectedTextLabel.isBlank(),
                onClick = { onSelectText(null) },
            )
            for (choice in state.textTracks) {
                PanelChoiceRow(
                    title = choice.label,
                    selected = choice.label == state.selectedTextLabel,
                    onClick = { onSelectText(choice) },
                )
            }
        }
    }
}

@Composable
private fun PlayerFitPanel(
    current: FitMode,
    onDismiss: () -> Unit,
    onSelect: (FitMode) -> Unit,
) {
    PlayerPanelDialog(title = stringResource(R.string.player_fit_title), onDismiss = onDismiss) {
        for (mode in FitMode.entries) {
            val titleRes = when (mode) {
                FitMode.FIT -> R.string.player_fit_fit
                FitMode.FILL -> R.string.player_fit_fill
                FitMode.STRETCH -> R.string.player_fit_stretch
            }
            val subtitleRes = when (mode) {
                FitMode.FIT -> R.string.player_fit_fit_sub
                FitMode.FILL -> R.string.player_fit_fill_sub
                FitMode.STRETCH -> R.string.player_fit_stretch_sub
            }
            val interaction = remember { MutableInteractionSource() }
            val focused by interaction.collectIsFocusedAsState()
            val isSelected = mode == current
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (focused) CloudTvRed.copy(alpha = 0.10f) else Color.Transparent)
                    .semantics { selected = isSelected }
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.RadioButton,
                        onClick = { onSelect(mode) },
                    )
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(titleRes),
                        style = AppText.rowTitle,
                        color = if (isSelected) CloudTvRed else Color.White,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(subtitleRes),
                        style = AppText.footnote,
                        color = CloudTvTextSecondary,
                    )
                }
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = stringResource(R.string.cd_selected),
                        tint = CloudTvRed,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerInfoPanel(
    state: PlayerUiState,
    onDismiss: () -> Unit,
) {
    val notReported = stringResource(R.string.player_info_not_reported)
    val resolution = state.video.resolutionValue
        ?.let { stringResource(R.string.player_resolution_value, it.first, it.second) }
        ?: notReported
    val fps = state.video.fpsValue?.let { stringResource(R.string.player_fps_value, it) } ?: notReported
    val bitrate = state.video.bitrateValue ?: notReported
    val videoCodec = state.video.videoCodec ?: notReported
    val audioCodec = state.video.audioCodec ?: notReported
    val stream = when (state.streamKind) {
        StreamKind.HLS -> stringResource(R.string.player_info_stream_hls)
        StreamKind.DASH -> stringResource(R.string.player_info_stream_dash)
        StreamKind.PROGRESSIVE -> stringResource(R.string.player_info_stream_progressive)
        null -> notReported
    }
    PlayerPanelDialog(title = stringResource(R.string.player_info_title), onDismiss = onDismiss) {
        InfoRow(stringResource(R.string.player_info_channel), state.channelName.ifBlank { notReported })
        InfoRow(stringResource(R.string.player_info_category), state.categoryName.ifBlank { notReported })
        if (state.queueSize > 1 && state.position > 0) {
            InfoRow(
                stringResource(R.string.player_info_position_label),
                stringResource(R.string.player_info_position, state.position, state.queueSize),
            )
        }
        InfoRow(stringResource(R.string.player_info_resolution), resolution)
        InfoRow(stringResource(R.string.player_info_fps), fps)
        InfoRow(stringResource(R.string.player_info_bitrate), bitrate)
        InfoRow(stringResource(R.string.player_info_video_codec), videoCodec)
        InfoRow(stringResource(R.string.player_info_audio_codec), audioCodec)
        InfoRow(stringResource(R.string.player_info_stream), stream)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(
            text = label,
            style = AppText.caption,
            color = CloudTvTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = AppText.body.copy(fontWeight = FontWeight.Medium),
            color = Color.White,
        )
    }
}

@Composable
private fun PanelSectionLabel(text: String) {
    Text(
        text = text,
        style = AppText.sectionLabel,
        color = CloudTvRed,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 6.dp),
    )
}

@Composable
private fun PanelEmptyText(text: String) {
    Text(
        text = text,
        style = AppText.footnote,
        color = CloudTvTextSecondary,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
    )
}

@Composable
private fun PanelChoiceRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (focused) CloudTvRed.copy(alpha = 0.10f) else Color.Transparent)
            .semantics { this.selected = selected }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = AppText.body,
            color = if (selected) CloudTvRed else Color.White,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = stringResource(R.string.cd_selected),
                tint = CloudTvRed,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
