package co.cloudtv.app.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import co.cloudtv.app.R
import co.cloudtv.app.data.source.ChannelsCatalog
import co.cloudtv.app.player.PlaybackStatus
import co.cloudtv.app.player.PlayerManager
import co.cloudtv.app.ui.components.CloudErrorState
import co.cloudtv.app.ui.components.CloudIconButton
import co.cloudtv.app.ui.components.CloudPlayerSurface
import co.cloudtv.app.ui.focus.cloudFocus
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudDimensions
import co.cloudtv.app.ui.theme.CloudMotion
import co.cloudtv.app.ui.theme.CloudShapes
import co.cloudtv.app.ui.theme.CloudTypography

/**
 * Reference image 1 (controls) and image 2 (clean playback): landscape immersive player
 * with a custom Compose overlay — top channel bar, three center controls, side display
 * button, wide glass tool panel (قفل / معلومات / المسارات), 4-second auto-hide,
 * lock mode, real Media3 stream info and real track selection. The old Aspect tool is
 * gone: fullscreen scaling defaults to proportional ZOOM and is chosen in Settings.
 */
@Composable
fun FullscreenPlayerContent(
    manager: PlayerManager,
    onExit: () -> Unit,
    freezeControls: Boolean,
    autoHideMs: Long,
    onDisplayModeChanged: (co.cloudtv.app.player.DisplayMode) -> Unit = {},
) {
    val state by manager.state.collectAsStateWithLifecycle()
    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var infoOpen by remember { mutableStateOf(false) }
    var tracksOpen by remember { mutableStateOf(false) }
    var interactionKey by remember { mutableIntStateOf(0) }

    fun bump() {
        interactionKey++
    }

    // Auto-hide, paused whenever a menu is open or the QA pipeline freezes the overlay.
    LaunchedEffect(controlsVisible, locked, infoOpen, tracksOpen, interactionKey, freezeControls) {
        if (freezeControls) return@LaunchedEffect
        if (controlsVisible && !locked && !infoOpen && !tracksOpen) {
            kotlinx.coroutines.delay(autoHideMs)
            controlsVisible = false
        }
    }

    BackHandler {
        when {
            infoOpen || tracksOpen -> {
                infoOpen = false
                tracksOpen = false
            }
            locked -> {
                locked = false
                controlsVisible = true
                bump()
            }
            !controlsVisible -> {
                controlsVisible = true
                bump()
            }
            else -> onExit()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionCenter, Key.DirectionUp, Key.DirectionDown,
                    Key.DirectionLeft, Key.DirectionRight,
                    -> {
                        if (!controlsVisible && !locked) {
                            controlsVisible = true
                            bump()
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            }
            .pointerInput(Unit) {
                detectTapGestures {
                    if (!locked) {
                        controlsVisible = !controlsVisible
                        bump()
                    }
                }
            }
            // Swipe up on the video plays the next channel and swipe down the previous one
            // (cyclic over the catalog), the same actions as the next/previous controls.
            // Disabled while locked or a panel is open.
            .pointerInput(locked, infoOpen, tracksOpen) {
                if (locked || infoOpen || tracksOpen) return@pointerInput
                var dragged = 0f
                val threshold = 72.dp.toPx()
                detectVerticalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragCancel = { dragged = 0f },
                    onDragEnd = {
                        if (dragged <= -threshold) {
                            manager.state.value.channel?.let { current ->
                                manager.play(ChannelsCatalog.nextChannel(current.id))
                                bump()
                            }
                        } else if (dragged >= threshold) {
                            manager.state.value.channel?.let { current ->
                                manager.play(ChannelsCatalog.previousChannel(current.id))
                                bump()
                            }
                        }
                        dragged = 0f
                    },
                ) { change, dragAmount ->
                    change.consume()
                    dragged += dragAmount
                }
            },
    ) {
        CloudPlayerSurface(
            manager = manager,
            displayMode = state.displayMode,
            modifier = Modifier.fillMaxSize(),
            shape = RectangleShape,
            borderWidth = 0.dp,
        )

        val sourceHost = state.channel?.streamUrl
            ?.takeIf { it.isNotBlank() }
            ?.let { url -> runCatching { android.net.Uri.parse(url).host }.getOrNull() }
        val sourceDetail = sourceHost?.let { stringResource(R.string.error_source, it) }
        when {
            // Any failure ends on a clear, classified message with Retry — never on a
            // silent black player.
            state.status == PlaybackStatus.ERROR -> Box(
                Modifier
                    .fillMaxSize()
                    .background(CloudColors.PlayerOverlayTop)
                    .testTag("player_error"),
            ) {
                CloudErrorState(
                    message = state.errorKind?.let { stringResource(it.messageRes) }
                        ?: stringResource(R.string.error_playback),
                    onRetry = { manager.retry(); bump() },
                    detail = sourceDetail,
                )
            }
            // No video frame yet and the controls are hidden: show the spinner, never a
            // bare black screen.
            state.channel != null && !state.hasVideoFrame && !controlsVisible -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = CloudColors.ActiveRed)
                }
            }
            else -> Unit
        }

        if (locked) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = CloudDimensions.spaceL),
            ) {
                CloudIconButton(
                    icon = Icons.Rounded.LockOpen,
                    contentDescription = stringResource(R.string.a11y_unlock),
                    onClick = {
                        locked = false
                        controlsVisible = true
                        bump()
                    },
                    size = CloudDimensions.touchTarget,
                    testTag = "unlock_button",
                )
            }
        } else {
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(CloudMotion.fadeIn),
                exit = fadeOut(CloudMotion.fadeOut),
                modifier = Modifier.matchParentSize(),
            ) {
                ControlsOverlay(
                    manager = manager,
                    channelName = state.channel?.name.orEmpty(),
                    infoLine = infoLineOf(state.streamInfo),                    isPlaying = state.isPlaying,
                    onPlayPause = { manager.togglePlayPause(); bump() },
                    onPrevious = {
                        state.channel?.let { manager.play(co.cloudtv.app.data.source.ChannelsCatalog.previousChannel(it.id)); bump() }
                    },
                    onNext = {
                        state.channel?.let { manager.play(co.cloudtv.app.data.source.ChannelsCatalog.nextChannel(it.id)); bump() }
                    },
                    onDisplayMode = {
                        onDisplayModeChanged(manager.nextDisplayMode())
                        bump()
                    },
                    onLock = {
                        locked = true
                        controlsVisible = false
                    },
                    onInfo = { infoOpen = true; bump() },
                    onTracks = { tracksOpen = true; bump() },
                    onClose = onExit,
                )
            }
        }
    }

    if (infoOpen) {
        StreamInfoDialog(
            channelName = state.channel?.name.orEmpty(),
            status = state.status,
            streamInfo = state.streamInfo,
            displayMode = state.displayMode,
            sourceHost = state.channel?.streamUrl
                ?.takeIf { it.isNotBlank() }
                ?.let { url -> runCatching { android.net.Uri.parse(url).host }.getOrNull() },
            onClose = { infoOpen = false },
        )
    }

    if (tracksOpen) {
        TracksDialog(manager = manager, onClose = { tracksOpen = false })
    }
}

@Composable
private fun infoLineOf(streamInfo: co.cloudtv.app.data.model.StreamInfo?): String {
    val live = stringResource(R.string.live_badge)
    if (streamInfo == null) return live
    return listOfNotNull(streamInfo.resolutionText, streamInfo.fpsText, live)
        .joinToString(" • ")
}

@Composable
private fun ControlsOverlay(
    manager: PlayerManager,
    channelName: String,
    infoLine: String,
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onDisplayMode: () -> Unit,
    onLock: () -> Unit,
    onInfo: () -> Unit,
    onTracks: () -> Unit,
    onClose: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        // Scrim: translucent dark, never fully black, heavier at top and bottom.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        0f to CloudColors.PlayerOverlayTop,
                        0.35f to Color.Transparent,
                        0.7f to Color.Transparent,
                        1f to CloudColors.PlayerOverlayBottom,
                    ),
                ),
        )

        // Top bar: channel name + real stream info + close.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = CloudDimensions.spaceL, vertical = CloudDimensions.spaceL),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = channelName,
                    style = CloudTypography.playerTitle,
                    color = CloudColors.TextPrimary,
                    maxLines = 1,
                )
                Spacer(Modifier.height(CloudDimensions.spaceXs))
                Text(
                    text = infoLine,
                    style = CloudTypography.playerInfo,
                    color = CloudColors.TextSecondary,
                    maxLines = 1,
                )
            }
            CloudIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.a11y_close),
                onClick = onClose,
                size = 44.dp,
                background = CloudColors.GlassLight,
                testTag = "player_close",
            )
        }

        // Center controls: previous / big white play-pause / next.
        Row(
            modifier = Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CloudDimensions.spaceXl),
        ) {
            CloudIconButton(
                icon = Icons.Rounded.SkipPrevious,
                contentDescription = stringResource(R.string.a11y_previous),
                onClick = onPrevious,
                size = 64.dp,
                iconSize = CloudDimensions.iconPlayer,
                testTag = "player_previous",
            )
            Box(
                modifier = Modifier
                    .size(CloudDimensions.centerPlaySize)
                    .clip(CircleShape)
                    .background(CloudColors.WhiteCircle)
                    .cloudFocus(CircleShape)
                    .clickable(onClick = onPlayPause)
                    .testTag("player_play_pause"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) {
                        stringResource(R.string.a11y_pause)
                    } else {
                        stringResource(R.string.a11y_play)
                    },
                    tint = CloudColors.IconOnWhite,
                    modifier = Modifier.size(48.dp),
                )
            }
            CloudIconButton(
                icon = Icons.Rounded.SkipNext,
                contentDescription = stringResource(R.string.a11y_next),
                onClick = onNext,
                size = 64.dp,
                iconSize = CloudDimensions.iconPlayer,
                testTag = "player_next",
            )
        }

        // Side display-mode button.
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = CloudDimensions.spaceL),
        ) {
            CloudIconButton(
                icon = Icons.Rounded.ScreenRotation,
                contentDescription = stringResource(R.string.a11y_display_mode),
                onClick = onDisplayMode,
                size = 44.dp,
                background = Color.Transparent,
                testTag = "player_display_mode_side",
            )
        }

        // Bottom glass tool panel: قفل / معلومات / المسارات.
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    start = CloudDimensions.spaceXl,
                    end = CloudDimensions.spaceXl,
                    bottom = CloudDimensions.spaceL,
                )
                .fillMaxWidth()
                .clip(CloudShapes.bottomBar)
                .background(CloudColors.GlassDark)
                .border(1.dp, CloudColors.BorderSoft, CloudShapes.bottomBar)
                .height(64.dp)
                .testTag("player_tools"),
        ) {
            ToolItem(
                icon = Icons.Rounded.Lock,
                label = stringResource(R.string.lock_label),
                onClick = onLock,
                modifier = Modifier.weight(1f).testTag("tool_lock"),
            )
            ToolItem(
                icon = Icons.Rounded.Info,
                label = stringResource(R.string.info_label),
                onClick = onInfo,
                modifier = Modifier.weight(1f).testTag("tool_info"),
            )
            ToolItem(
                icon = Icons.Rounded.Subtitles,
                label = stringResource(R.string.tracks_label),
                onClick = onTracks,
                modifier = Modifier.weight(1f).testTag("tool_tracks"),
            )
        }
    }
}

@Composable
private fun ToolItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .cloudFocus(CloudShapes.bottomBar)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = CloudColors.TextPrimary,
            modifier = Modifier.size(CloudDimensions.iconPlayer),
        )
        Spacer(Modifier.height(CloudDimensions.spaceXs))
        Text(
            text = label,
            style = CloudTypography.tabLabel,
            color = CloudColors.TextPrimary,
        )
    }
}

@Composable
private fun StreamInfoDialog(
    channelName: String,
    status: PlaybackStatus,
    streamInfo: co.cloudtv.app.data.model.StreamInfo?,
    displayMode: co.cloudtv.app.player.DisplayMode,
    sourceHost: String?,
    onClose: () -> Unit,
) {
    val na = stringResource(R.string.info_not_available)
    val rows = listOf(
        stringResource(R.string.info_channel) to channelName.ifEmpty { na },
        stringResource(R.string.info_status) to stringResource(
            when (status) {
                PlaybackStatus.READY -> R.string.status_ready
                PlaybackStatus.BUFFERING -> R.string.status_buffering
                PlaybackStatus.ERROR -> R.string.status_error
                else -> R.string.status_idle
            },
        ),
        stringResource(R.string.info_source) to (sourceHost ?: na),
        stringResource(R.string.info_resolution) to (streamInfo?.resolutionText ?: na),
        stringResource(R.string.info_fps) to (streamInfo?.fpsText ?: na),
        stringResource(R.string.info_video_codec) to (streamInfo?.videoCodec ?: na),
        stringResource(R.string.info_audio_codec) to (streamInfo?.audioCodec ?: na),
        stringResource(R.string.info_audio_language) to (streamInfo?.audioLanguage ?: na),
        stringResource(R.string.info_mode) to stringResource(displayMode.labelRes),
    )

    CloudDialogCard(title = stringResource(R.string.a11y_player_info), onClose = onClose, testTag = "info_dialog") {
        rows.forEach { (label, value) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = CloudDimensions.spaceXs),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(label, style = CloudTypography.dialogRow, color = CloudColors.TextSecondary)
                Text(value, style = CloudTypography.dialogRow, color = CloudColors.TextPrimary)
            }
        }
    }
}

@Composable
private fun TracksDialog(
    manager: PlayerManager,
    onClose: () -> Unit,
) {
    val audio = manager.trackOptions().filter { it.trackType == C.TRACK_TYPE_AUDIO }
    val text = manager.trackOptions().filter { it.trackType == C.TRACK_TYPE_TEXT }
    val quality = manager.trackOptions().filter { it.trackType == C.TRACK_TYPE_VIDEO }

    CloudDialogCard(title = stringResource(R.string.tracks_label), onClose = onClose, testTag = "tracks_dialog") {
        if (audio.isEmpty() && text.isEmpty() && quality.isEmpty()) {
            Text(
                stringResource(R.string.tracks_empty),
                style = CloudTypography.dialogRow,
                color = CloudColors.TextSecondary,
            )
        }
        TrackSection(
            title = stringResource(R.string.tracks_audio),
            options = audio,
            trackType = C.TRACK_TYPE_AUDIO,
            manager = manager,
        )
        TrackSection(
            title = stringResource(R.string.tracks_subtitles),
            options = text,
            trackType = C.TRACK_TYPE_TEXT,
            manager = manager,
        )
        TrackSection(
            title = stringResource(R.string.tracks_quality),
            options = quality,
            trackType = C.TRACK_TYPE_VIDEO,
            manager = manager,
        )
    }
}

@Composable
private fun TrackSection(
    title: String,
    options: List<co.cloudtv.app.player.TrackOption>,
    trackType: Int,
    manager: PlayerManager,
) {
    if (options.isEmpty()) return
    Spacer(Modifier.height(CloudDimensions.spaceM))
    Text(title, style = CloudTypography.dialogTitle, color = CloudColors.TextPrimary)
    Spacer(Modifier.height(CloudDimensions.spaceXs))
    // Automatic (no override) option first, then the real selectable tracks.
    TrackOptionRow(
        name = stringResource(R.string.tracks_auto),
        selected = options.none { it.isSelected },
        onClick = { manager.clearTrackOverrides(trackType) },
        tag = "track_auto_$trackType",
    )
    options.forEach { option ->
        TrackOptionRow(
            name = option.name,
            selected = option.isSelected,
            onClick = { manager.selectTrackOverride(option) },
            tag = "track_${option.id}",
        )
    }
}

@Composable
private fun TrackOptionRow(
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = CloudDimensions.spaceXs)
            .clip(CloudShapes.pill)
            .background(
                if (selected) CloudColors.ActiveRed.copy(alpha = 0.25f) else CloudColors.SearchFieldFill,
            )
            .border(
                1.dp,
                if (selected) CloudColors.BorderFocus else CloudColors.BorderSoft,
                CloudShapes.pill,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = CloudDimensions.spaceL, vertical = CloudDimensions.spaceS)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(name, style = CloudTypography.dialogRow, color = CloudColors.TextPrimary)
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = CloudColors.ActiveRed,
                modifier = Modifier.size(CloudDimensions.iconSmall),
            )
        }
    }
}

@Composable
private fun CloudDialogCard(
    title: String,
    onClose: () -> Unit,
    testTag: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(CloudColors.PlayerOverlayTop)
            .pointerInput(Unit) { detectTapGestures { onClose() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth(0.86f)
                .clip(CloudShapes.dialog)
                .background(CloudColors.DialogSurface.copy(alpha = 0.97f))
                .border(1.dp, CloudColors.BorderSoft, CloudShapes.dialog)
                .verticalScroll(rememberScrollState())
                .pointerInput(Unit) { detectTapGestures { /* swallow taps inside the card */ } }
                .padding(CloudDimensions.spaceXl)
                .testTag(testTag),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(title, style = CloudTypography.dialogTitle, color = CloudColors.TextPrimary)
                CloudIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.a11y_close),
                    onClick = onClose,
                    size = 36.dp,
                    iconSize = CloudDimensions.iconSmall,
                    background = CloudColors.GlassLight,
                )
            }
            Spacer(Modifier.height(CloudDimensions.spaceM))
            content()
        }
    }
}
