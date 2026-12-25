package co.cloudtv.app.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import co.cloudtv.app.R
import co.cloudtv.app.data.Channel
import co.cloudtv.app.player.AudioTrackOption
import co.cloudtv.app.player.PlaybackError
import co.cloudtv.app.player.PlayerController
import co.cloudtv.app.player.PlayerUiState
import co.cloudtv.app.player.QualityOption
import co.cloudtv.app.player.ResizeMode
import co.cloudtv.app.player.TextTrackOption
import co.cloudtv.app.ui.components.ChannelLogoTile
import co.cloudtv.app.ui.components.CloudTvButton
import co.cloudtv.app.ui.components.CloudTvButtonStyle
import co.cloudtv.app.ui.components.CloudTvIconButton
import co.cloudtv.app.ui.components.LiveBadge
import co.cloudtv.app.ui.components.categoryLabel
import co.cloudtv.app.ui.theme.CloudTvColors
import co.cloudtv.app.util.NetworkMonitor
import kotlinx.coroutines.delay

private enum class PlayerMenu { QUALITY, AUDIO, SUBTITLES }

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    initialChannel: Channel,
    playableChannels: List<Channel>,
    favorites: Set<String>,
    isTv: Boolean,
    keepControlsVisible: Boolean = false,
    networkMonitor: NetworkMonitor,
    refreshChannel: suspend (String) -> Channel?,
    onToggleFavorite: (String) -> Unit,
    onActiveChannelChanged: (String) -> Unit,
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = remember(context) { context.findActivity() }

    val controller = remember(networkMonitor, refreshChannel) {
        PlayerController(
            context = context.applicationContext,
            networkMonitor = networkMonitor,
            refreshChannel = refreshChannel,
            initialResizeMode = ResizeMode.FIT,
        )
    }
    val uiState by controller.state.collectAsStateWithLifecycle()

    BackHandler { onExit() }

    LaunchedEffect(initialChannel.id) {
        controller.playChannel(initialChannel)
    }

    LaunchedEffect(uiState?.channel?.id) {
        uiState?.channel?.id?.let(onActiveChannelChanged)
    }

    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> controller.suspendForBackground()
                Lifecycle.Event.ON_RESUME -> controller.resumeFromBackground()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.release()
        }
    }

    DisposableEffect(activity, isTv) {
        val window = activity?.window
        val previousOrientation = activity?.requestedOrientation
        if (activity != null && !isTv) {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (activity != null && !isTv && !activity.isFinishing) {
                activity.requestedOrientation =
                    previousOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    var controlsVisible by rememberSaveable { mutableStateOf(true) }
    var railOpen by rememberSaveable { mutableStateOf(isTv) }
    var openMenu by remember { mutableStateOf<PlayerMenu?>(null) }
    var interactionTick by remember { mutableIntStateOf(0) }

    val rootFocusRequester = remember { FocusRequester() }
    val activeRowFocusRequester = remember { FocusRequester() }

    val bumpInteraction: () -> Unit = {
        interactionTick += 1
        if (!controlsVisible) controlsVisible = true
    }

    LaunchedEffect(uiState?.error) {
        if (uiState?.error != null) {
            controlsVisible = true
            interactionTick += 1
        }
    }

    LaunchedEffect(uiState?.channel?.id, railOpen, controlsVisible, isTv) {
        if (!isTv) return@LaunchedEffect
        withFrameNanos { }
        withFrameNanos { }
        if (controlsVisible && railOpen) {
            runCatching { activeRowFocusRequester.requestFocus() }
        } else {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(controlsVisible, interactionTick, openMenu, railOpen, uiState?.isPlaying, uiState?.error, uiState?.isBuffering, isTv, keepControlsVisible) {
        if (!controlsVisible || keepControlsVisible) return@LaunchedEffect
        delay(if (isTv) 9_000L else 4_500L)
        val state = uiState
        if (state != null &&
            state.error == null &&
            !state.isBuffering &&
            state.isPlaying &&
            openMenu == null &&
            (isTv || !railOpen)
        ) {
            controlsVisible = false
        }
    }

    val activeChannel = uiState?.channel ?: initialChannel
    val isFavorite = activeChannel.id in favorites
    val railWidth = if (isTv) 304.dp else 156.dp

    fun switchToOffset(offset: Int) {
        if (playableChannels.isEmpty()) return
        val currentIndex = playableChannels.indexOfFirst { it.id == activeChannel.id }
        val base = if (currentIndex >= 0) currentIndex else 0
        val nextIndex = ((base + offset) % playableChannels.size + playableChannels.size) % playableChannels.size
        val next = playableChannels[nextIndex]
        if (next.id != activeChannel.id) {
            controller.switchChannel(next)
            if (!isTv) railOpen = false
            controlsVisible = true
            interactionTick += 1
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .then(
                if (isTv) {
                    Modifier
                        .focusRequester(rootFocusRequester)
                        .focusable()
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (event.key) {
                                Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> {
                                    controller.togglePlayPause()
                                    bumpInteraction()
                                    true
                                }

                                Key.MediaStop -> {
                                    onExit()
                                    true
                                }

                                Key.MediaNext -> {
                                    switchToOffset(1)
                                    true
                                }

                                Key.MediaPrevious -> {
                                    switchToOffset(-1)
                                    true
                                }

                                Key.DirectionCenter, Key.Enter, Key.NumPadEnter,
                                Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight -> {
                                    if (!controlsVisible) {
                                        controlsVisible = true
                                        interactionTick += 1
                                        true
                                    } else {
                                        interactionTick += 1
                                        false
                                    }
                                }

                                else -> {
                                    if (controlsVisible) interactionTick += 1
                                    false
                                }
                            }
                        }
                } else {
                    Modifier
                },
            ),
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    setKeepContentOnPlayerReset(false)
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            update = { view ->
                val mediaPlayer = controller.activePlayerForTesting()
                if (view.player !== mediaPlayer) {
                    view.player = mediaPlayer
                }
                view.resizeMode = when (uiState?.resizeMode ?: ResizeMode.FIT) {
                    ResizeMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    ResizeMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                }
            },
            onRelease = { view ->
                view.player = null
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (!isTv) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures {
                            controlsVisible = !controlsVisible
                            interactionTick += 1
                        }
                    },
            )
        }

        val state = uiState
        if (state == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CloudTvColors.Red, strokeWidth = 3.dp)
            }
        } else {
            PlaybackStatusOverlay(
                state = state,
                onRetry = {
                    controller.manualRetry()
                    interactionTick += 1
                },
                modifier = Modifier.align(Alignment.Center),
            )

            if (controlsVisible) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = if (isTv) 0.18f else 0.22f)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                ) {
                    PlayerTopBar(
                        channel = activeChannel,
                        isFavorite = isFavorite,
                        isTv = isTv,
                        reservedEnd = if (railOpen) railWidth else 0.dp,
                        onBack = onExit,
                        onToggleFavorite = {
                            onToggleFavorite(activeChannel.id)
                            interactionTick += 1
                        },
                        modifier = Modifier.align(Alignment.TopStart),
                    )

                    if (!state.isBuffering && state.error == null && !state.isPlaying) {
                        val playDescription = stringResource(R.string.action_play)
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(if (isTv) 84.dp else 68.dp)
                                .clip(CircleShape)
                                .background(CloudTvColors.Red)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Button,
                                    onClick = {
                                        controller.togglePlayPause()
                                        interactionTick += 1
                                    },
                                )
                                .semantics { contentDescription = playDescription },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(if (isTv) 46.dp else 38.dp),
                            )
                        }
                    }

                    PlayerBottomBar(
                        state = state,
                        controller = controller,
                        openMenu = openMenu,
                        onOpenMenuChange = { menu ->
                            openMenu = menu
                            interactionTick += 1
                        },
                        railOpen = railOpen,
                        onToggleRail = {
                            railOpen = !railOpen
                            interactionTick += 1
                        },
                        isTv = isTv,
                        reservedEnd = if (railOpen) railWidth else 0.dp,
                        onInteraction = { interactionTick += 1 },
                        modifier = Modifier.align(Alignment.BottomStart),
                    )

                    if (railOpen) {
                        PlayerChannelRail(
                            channels = playableChannels,
                            activeChannelId = activeChannel.id,
                            isTv = isTv,
                            activeFocusRequester = activeRowFocusRequester,
                            onSelect = { channel ->
                                if (channel.id != activeChannel.id) {
                                    controller.switchChannel(channel)
                                    if (!isTv) railOpen = false
                                }
                                interactionTick += 1
                            },
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .width(railWidth)
                                .fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaybackStatusOverlay(
    state: PlayerUiState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val error = state.error
    if (error != null) {
        val (titleRes, messageRes) = when (error) {
            PlaybackError.Offline -> R.string.player_error_offline_title to R.string.player_error_offline_message
            PlaybackError.Network -> R.string.player_error_network_title to R.string.player_error_network_message
            PlaybackError.SessionExpired -> R.string.player_error_session_title to R.string.player_error_session_message
            PlaybackError.Unavailable -> R.string.player_error_unavailable_title to R.string.player_error_unavailable_message
            PlaybackError.Ended -> R.string.player_error_ended_title to R.string.player_error_ended_message
            PlaybackError.Unknown -> R.string.player_error_unknown_title to R.string.player_error_unknown_message
        }
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black.copy(alpha = 0.78f))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(20.dp))
                .padding(horizontal = 22.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(CloudTvColors.Red.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = when (error) {
                        PlaybackError.Offline, PlaybackError.Network -> Icons.Rounded.WifiOff
                        PlaybackError.Ended -> Icons.Rounded.Replay
                        else -> Icons.Rounded.ErrorOutline
                    },
                    contentDescription = null,
                    tint = CloudTvColors.Red,
                    modifier = Modifier.size(26.dp),
                )
            }
            Box(Modifier.size(10.dp))
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Box(Modifier.size(5.dp))
            Text(
                text = stringResource(messageRes),
                style = MaterialTheme.typography.bodyMedium,
                color = CloudTvColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
            Box(Modifier.size(14.dp))
            CloudTvButton(
                text = stringResource(R.string.player_retry),
                onClick = onRetry,
                icon = Icons.Rounded.Replay,
            )
        }
        return
    }

    if (state.isBuffering) {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator(
                color = CloudTvColors.Red,
                strokeWidth = 3.dp,
                modifier = Modifier.size(46.dp),
            )
            Box(Modifier.size(12.dp))
            Text(
                text = if (state.retryAttempt > 0) {
                    stringResource(R.string.player_retrying, state.retryAttempt, state.maxAutoRetries)
                } else if (state.isSlowBuffering) {
                    stringResource(R.string.player_slow_buffering)
                } else {
                    stringResource(R.string.player_buffering)
                },
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
            )
            if (state.isSlowBuffering && state.retryAttempt == 0) {
                Box(Modifier.size(4.dp))
                Text(
                    text = stringResource(R.string.player_slow_buffering_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = CloudTvColors.TextSecondary,
                    textAlign = TextAlign.Center,
                )
                Box(Modifier.size(10.dp))
                CloudTvButton(
                    text = stringResource(R.string.player_retry),
                    onClick = onRetry,
                    style = CloudTvButtonStyle.SECONDARY,
                    icon = Icons.Rounded.Replay,
                )
            }
        }
    }
}

@Composable
private fun PlayerTopBar(
    channel: Channel,
    isFavorite: Boolean,
    isTv: Boolean,
    reservedEnd: Dp,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.88f), Color.Black.copy(alpha = 0.0f)),
                ),
            )
            .padding(end = reservedEnd)
            .padding(
                start = if (isTv) 26.dp else 10.dp,
                end = if (isTv) 26.dp else 10.dp,
                top = if (isTv) 20.dp else 8.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CloudTvIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = stringResource(R.string.action_back),
            onClick = onBack,
            tint = Color.White,
            size = if (isTv) 56.dp else 46.dp,
        )
        Box(Modifier.size(if (isTv) 12.dp else 6.dp))
        ChannelLogoTile(
            channel = channel,
            modifier = Modifier.size(if (isTv) 88.dp else 62.dp, if (isTv) 54.dp else 38.dp),
            cornerRadius = 9.dp,
            contentPadding = 4.dp,
            fallbackTextStyle = MaterialTheme.typography.labelMedium,
        )
        Box(Modifier.size(if (isTv) 14.dp else 8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = channel.name,
                style = if (isTv) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(Modifier.size(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                LiveBadge()
                Box(Modifier.size(7.dp))
                Text(
                    text = categoryLabel(channel.category),
                    style = MaterialTheme.typography.bodySmall,
                    color = CloudTvColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        CloudTvIconButton(
            icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = stringResource(
                if (isFavorite) R.string.action_favorite_remove else R.string.action_favorite_add,
            ),
            onClick = onToggleFavorite,
            tint = if (isFavorite) CloudTvColors.Red else Color.White,
            size = if (isTv) 56.dp else 46.dp,
        )
    }
}

@Composable
private fun PlayerBottomBar(
    state: PlayerUiState,
    controller: PlayerController,
    openMenu: PlayerMenu?,
    onOpenMenuChange: (PlayerMenu?) -> Unit,
    railOpen: Boolean,
    onToggleRail: () -> Unit,
    isTv: Boolean,
    reservedEnd: Dp,
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val autoQuality = stringResource(R.string.player_quality_auto)
    val fitLabel = stringResource(R.string.player_ratio_fit)
    val fillLabel = stringResource(R.string.player_ratio_fill)
    val selectedQuality = state.videoQualities.firstOrNull { it.id == state.selectedQualityId }
    val selectedAudio = state.audioTracks.firstOrNull { it.id == state.selectedAudioId }
    val selectedText = state.textTracks.firstOrNull { it.id == state.selectedTextId }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.0f), Color.Black.copy(alpha = 0.92f)),
                ),
            )
            .padding(end = reservedEnd)
            .padding(
                start = if (isTv) 26.dp else 10.dp,
                end = if (isTv) 26.dp else 10.dp,
                top = if (isTv) 34.dp else 22.dp,
                bottom = if (isTv) 18.dp else 8.dp,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isTv) 12.dp else 7.dp),
        ) {
            PlayerControlButton(
                icon = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                text = stringResource(if (state.isPlaying) R.string.action_pause else R.string.action_play),
                onClick = {
                    controller.togglePlayPause()
                    onInteraction()
                },
                highlighted = true,
                isTv = isTv,
            )

            PlayerControlButton(
                icon = Icons.Rounded.LiveTv,
                text = stringResource(R.string.player_live),
                onClick = {
                    controller.seekToLiveEdge()
                    onInteraction()
                },
                enabled = state.isLive,
                isTv = isTv,
            )

            Box {
                PlayerControlButton(
                    icon = Icons.Rounded.HighQuality,
                    text = if (state.selectedQualityId == QualityOption.AUTO_ID) {
                        autoQuality
                    } else {
                        selectedQuality?.label ?: autoQuality
                    },
                    onClick = { onOpenMenuChange(PlayerMenu.QUALITY) },
                    enabled = state.videoQualities.size > 1,
                    isTv = isTv,
                    contentDescription = stringResource(R.string.player_quality_menu),
                )
                DropdownMenu(
                    expanded = openMenu == PlayerMenu.QUALITY,
                    onDismissRequest = { onOpenMenuChange(null) },
                    containerColor = CloudTvColors.SurfaceHigh,
                ) {
                    state.videoQualities.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (option.id == QualityOption.AUTO_ID) autoQuality else option.label,
                                    color = CloudTvColors.TextPrimary,
                                )
                            },
                            onClick = {
                                controller.selectQuality(option)
                                onOpenMenuChange(null)
                                onInteraction()
                            },
                            leadingIcon = {
                                if (option.id == state.selectedQualityId) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = CloudTvColors.Red,
                                    )
                                }
                            },
                        )
                    }
                }
            }

            if (state.audioTracks.size > 1) {
                Box {
                    PlayerControlButton(
                        icon = Icons.Rounded.Audiotrack,
                        text = selectedAudio?.label ?: stringResource(R.string.player_audio),
                        onClick = { onOpenMenuChange(PlayerMenu.AUDIO) },
                        isTv = isTv,
                        contentDescription = stringResource(R.string.player_audio_menu),
                    )
                    DropdownMenu(
                        expanded = openMenu == PlayerMenu.AUDIO,
                        onDismissRequest = { onOpenMenuChange(null) },
                        containerColor = CloudTvColors.SurfaceHigh,
                    ) {
                        state.audioTracks.forEach { option: AudioTrackOption ->
                            DropdownMenuItem(
                                text = { Text(option.label, color = CloudTvColors.TextPrimary) },
                                onClick = {
                                    controller.selectAudioTrack(option)
                                    onOpenMenuChange(null)
                                    onInteraction()
                                },
                                leadingIcon = {
                                    if (option.id == state.selectedAudioId) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = CloudTvColors.Red,
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }

            if (state.textTracks.isNotEmpty()) {
                Box {
                    PlayerControlButton(
                        icon = Icons.Rounded.Subtitles,
                        text = selectedText?.label ?: stringResource(R.string.player_subtitles),
                        onClick = { onOpenMenuChange(PlayerMenu.SUBTITLES) },
                        isTv = isTv,
                        contentDescription = stringResource(R.string.player_subtitles_menu),
                    )
                    DropdownMenu(
                        expanded = openMenu == PlayerMenu.SUBTITLES,
                        onDismissRequest = { onOpenMenuChange(null) },
                        containerColor = CloudTvColors.SurfaceHigh,
                    ) {
                        val offLabel = stringResource(R.string.player_subtitles_off)
                        DropdownMenuItem(
                            text = { Text(offLabel, color = CloudTvColors.TextPrimary) },
                            onClick = {
                                controller.selectTextTrack(null)
                                onOpenMenuChange(null)
                                onInteraction()
                            },
                            leadingIcon = {
                                if (state.selectedTextId == null) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = CloudTvColors.Red,
                                    )
                                }
                            },
                        )
                        state.textTracks.forEach { option: TextTrackOption ->
                            DropdownMenuItem(
                                text = { Text(option.label, color = CloudTvColors.TextPrimary) },
                                onClick = {
                                    controller.selectTextTrack(option)
                                    onOpenMenuChange(null)
                                    onInteraction()
                                },
                                leadingIcon = {
                                    if (option.id == state.selectedTextId) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = CloudTvColors.Red,
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }

            PlayerControlButton(
                icon = if (state.resizeMode == ResizeMode.FIT) {
                    Icons.Rounded.Fullscreen
                } else {
                    Icons.Rounded.FullscreenExit
                },
                text = if (state.resizeMode == ResizeMode.FIT) fitLabel else fillLabel,
                onClick = {
                    controller.toggleResizeMode()
                    onInteraction()
                },
                isTv = isTv,
                contentDescription = if (state.resizeMode == ResizeMode.FIT) {
                    stringResource(R.string.player_aspect_fill)
                } else {
                    stringResource(R.string.player_aspect_fit)
                },
            )

            PlayerControlButton(
                icon = Icons.Rounded.Tv,
                text = stringResource(R.string.player_channels),
                onClick = onToggleRail,
                highlighted = railOpen,
                isTv = isTv,
                contentDescription = stringResource(R.string.action_channels),
            )
        }
    }
}

@Composable
private fun PlayerControlButton(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    enabled: Boolean = true,
    isTv: Boolean = false,
    contentDescription: String? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, label = "controlScale")
    val shape = RoundedCornerShape(if (isTv) 14.dp else 11.dp)
    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.42f
            }
            .heightIn(min = if (isTv) 54.dp else 44.dp)
            .clip(shape)
            .background(
                when {
                    highlighted -> CloudTvColors.Red
                    else -> Color.White.copy(alpha = 0.14f)
                },
            )
            .border(
                width = if (focused) 2.dp else if (highlighted) 0.dp else 1.dp,
                color = when {
                    focused -> Color.White
                    highlighted -> Color.Transparent
                    else -> Color.White.copy(alpha = 0.14f)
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
            .padding(horizontal = if (isTv) 16.dp else 11.dp, vertical = if (isTv) 11.dp else 8.dp)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(if (isTv) 24.dp else 19.dp),
        )
        Box(Modifier.size(if (isTv) 9.dp else 6.dp))
        Text(
            text = text,
            style = if (isTv) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelMedium,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PlayerChannelRail(
    channels: List<Channel>,
    activeChannelId: String,
    isTv: Boolean,
    activeFocusRequester: FocusRequester,
    onSelect: (Channel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeIndex = channels.indexOfFirst { it.id == activeChannelId }.coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (activeIndex - 2).coerceAtLeast(0))
    LaunchedEffect(activeChannelId, channels.size) {
        val index = channels.indexOfFirst { it.id == activeChannelId }
        if (index >= 0) {
            listState.animateScrollToItem((index - 1).coerceAtLeast(0))
        }
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (isTv) CloudTvColors.Surface.copy(alpha = 0.95f) else Color.Black.copy(alpha = 0.88f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (isTv) 18.dp else 11.dp,
                    end = if (isTv) 18.dp else 11.dp,
                    top = if (isTv) 16.dp else 12.dp,
                    bottom = if (isTv) 10.dp else 8.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = CloudTvColors.Red,
                modifier = Modifier.size(if (isTv) 22.dp else 16.dp),
            )
            Box(Modifier.size(if (isTv) 10.dp else 6.dp))
            Text(
                text = stringResource(R.string.player_channels_title),
                style = if (isTv) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall,
                color = Color.White,
                maxLines = 1,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = channels.size.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = CloudTvColors.TextTertiary,
            )
        }
        if (channels.isEmpty()) {
            Text(
                text = stringResource(R.string.player_no_selector),
                style = MaterialTheme.typography.bodySmall,
                color = CloudTvColors.TextSecondary,
                modifier = Modifier.padding(if (isTv) 18.dp else 12.dp),
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = if (isTv) 12.dp else 7.dp,
                    end = if (isTv) 12.dp else 7.dp,
                    bottom = if (isTv) 16.dp else 10.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(if (isTv) 8.dp else 5.dp),
            ) {
                items(channels, key = { it.id }) { channel ->
                    PlayerRailChannelRow(
                        channel = channel,
                        selected = channel.id == activeChannelId,
                        isTv = isTv,
                        onClick = { onSelect(channel) },
                        modifier = if (channel.id == activeChannelId) {
                            Modifier.focusRequester(activeFocusRequester)
                        } else {
                            Modifier
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerRailChannelRow(
    channel: Channel,
    selected: Boolean,
    isTv: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(if (isTv) 14.dp else 10.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (isTv) 74.dp else 54.dp)
            .clip(shape)
            .background(
                when {
                    selected -> CloudTvColors.Red.copy(alpha = 0.20f)
                    focused -> CloudTvColors.SurfaceHigh
                    else -> Color.Transparent
                },
            )
            .border(
                width = when {
                    focused -> 2.dp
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
            .padding(horizontal = if (isTv) 10.dp else 6.dp, vertical = if (isTv) 8.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChannelLogoTile(
            channel = channel,
            modifier = Modifier.size(if (isTv) 78.dp else 42.dp, if (isTv) 48.dp else 32.dp),
            cornerRadius = if (isTv) 10.dp else 7.dp,
            contentPadding = 3.dp,
            fallbackTextStyle = MaterialTheme.typography.labelSmall,
        )
        Box(Modifier.size(if (isTv) 12.dp else 7.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = channel.name,
                style = if (isTv) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (selected) Color.White else CloudTvColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (isTv) {
                Box(Modifier.size(2.dp))
                Text(
                    text = categoryLabel(channel.category),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) Color.White.copy(alpha = 0.72f) else CloudTvColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (selected) {
            Box(
                Modifier
                    .size(if (isTv) 8.dp else 6.dp)
                    .clip(CircleShape)
                    .background(CloudTvColors.Red),
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
