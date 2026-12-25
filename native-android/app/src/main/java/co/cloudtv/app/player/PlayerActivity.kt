package co.cloudtv.app.player

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import co.cloudtv.app.AppContainer
import co.cloudtv.app.CloudTvApp
import co.cloudtv.app.R
import co.cloudtv.app.data.AppJson
import co.cloudtv.app.data.LiveChannel
import co.cloudtv.app.ui.PrimaryButton
import co.cloudtv.app.ui.theme.AppText
import co.cloudtv.app.ui.theme.CloudTvTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TrackChoice(val groupIndex: Int, val trackIndex: Int, val label: String)

data class PlayerUiState(
    val title: String = "",
    val isBuffering: Boolean = true,
    val isPlaying: Boolean = false,
    val errorMessage: String? = null,
    val audioTracks: List<TrackChoice> = emptyList(),
    val textTracks: List<TrackChoice> = emptyList(),
    val selectedAudioLabel: String = "",
    val selectedTextLabel: String = "",
    val inPip: Boolean = false,
    val isReplay: Boolean = false,
)

class PlayerActivity : ComponentActivity() {

    private lateinit var container: AppContainer
    private var exoPlayer: ExoPlayer? = null
    private var channel: LiveChannel? = null
    private var streamUrlOverride: String? = null
    private var isReplay = false
    private var watchingRecorded = false
    private var pipMode = false
    private val uiState = MutableStateFlow(PlayerUiState())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container = (application as CloudTvApp).container
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()
        PlaybackBridge.onTogglePlay = {
            runOnUiThread {
                val player = exoPlayer ?: return@runOnUiThread
                if (player.isPlaying) player.pause() else player.play()
            }
        }
        PlaybackBridge.onStop = { runOnUiThread { finish() } }
        setContent {
            BackHandler { finish() }
            val state by uiState.collectAsState()
            CloudTvTheme(darkTheme = true) {
                PlayerScreen(
                    state = state,
                    player = exoPlayer,
                    onClose = { finish() },
                    onRetry = { retryPlayback() },
                    onPlayPause = { togglePlayPause() },
                    onEnterPip = { enterPipIfPossible() },
                    onSelectAudio = { choice -> applyTrack(C.TRACK_TYPE_AUDIO, choice.groupIndex, choice.trackIndex) },
                    onSelectText = { choice -> if (choice == null) clearTextTrack() else applyTrack(C.TRACK_TYPE_TEXT, choice.groupIndex, choice.trackIndex) },
                )
            }
        }
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val channelJson = intent?.getStringExtra(EXTRA_CHANNEL) ?: return
        val parsed = try {
            AppJson.decodeFromString(LiveChannel.serializer(), channelJson)
        } catch (_: Exception) {
            return
        }
        streamUrlOverride = intent.getStringExtra(EXTRA_STREAM_URL)
        isReplay = intent.getBooleanExtra(EXTRA_IS_REPLAY, false)
        startPlayback(parsed, streamUrlOverride, isReplay)
    }

    private fun startPlayback(channel: LiveChannel, overrideUrl: String?, replay: Boolean) {
        this.channel = channel
        this.streamUrlOverride = overrideUrl
        this.isReplay = replay
        watchingRecorded = false
        uiState.value = PlayerUiState(title = channel.name, isBuffering = true, isReplay = replay)
        val url = overrideUrl?.takeIf { it.isNotBlank() } ?: run {
            val account = container.repository.activeAccount.value
            val password = account?.let { container.repository.passwordFor(it.id) }
            if (account != null && password != null) container.repository.resolveStreamUrl(channel, account, password) else null
        }
        if (url.isNullOrBlank()) {
            uiState.update { it.copy(isBuffering = false, errorMessage = getString(R.string.player_error_message)) }
            return
        }
        val player = exoPlayer ?: ExoPlayer.Builder(this).build().also {
            exoPlayer = it
            it.addListener(playerListener)
        }
        player.setMediaItem(MediaItem.fromUri(Uri.parse(url)))
        player.prepare()
        player.playWhenReady = true
    }

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> uiState.update { it.copy(isBuffering = true, errorMessage = null) }
                Player.STATE_READY -> {
                    uiState.update { it.copy(isBuffering = false, errorMessage = null) }
                    recordWatched()
                }
                Player.STATE_IDLE -> uiState.update { it.copy(isBuffering = false) }
                Player.STATE_ENDED -> uiState.update { it.copy(isBuffering = false, isPlaying = false) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            uiState.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = getString(R.string.player_error_message),
                )
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                recordWatched()
                syncBackgroundService()
            } else {
                BackgroundPlaybackService.updateState(this@PlayerActivity, false)
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            rebuildTracks(tracks)
        }
    }

    private fun recordWatched() {
        if (watchingRecorded) return
        val current = channel ?: return
        watchingRecorded = true
        lifecycleScope.launch(Dispatchers.IO) { container.repository.recordWatched(current) }
    }

    private fun syncBackgroundService() {
        val current = channel ?: return
        BackgroundPlaybackService.sync(this, current.name, getString(R.string.player_live), exoPlayer?.isPlaying == true)
    }

    private fun rebuildTracks(tracks: Tracks) {
        val audio = ArrayList<TrackChoice>()
        val text = ArrayList<TrackChoice>()
        var selectedAudio = ""
        var selectedText = ""
        tracks.groups.forEachIndexed { groupIndex, group ->
            if (group.type != C.TRACK_TYPE_AUDIO && group.type != C.TRACK_TYPE_TEXT) return@forEachIndexed
            var groupSelectedLabel = ""
            for (trackIndex in 0 until group.length) {
                val format = group.getTrackFormat(trackIndex)
                val label = format.label?.takeIf { it.isNotBlank() }
                    ?: format.language?.takeIf { it.isNotBlank() && it != "und" }
                    ?: format.id
                    ?: "Track ${trackIndex + 1}"
                val choice = TrackChoice(groupIndex, trackIndex, label)
                if (group.type == C.TRACK_TYPE_AUDIO) audio.add(choice) else text.add(choice)
                if (group.isTrackSelected(trackIndex)) groupSelectedLabel = label
            }
            if (groupSelectedLabel.isNotBlank()) {
                if (group.type == C.TRACK_TYPE_AUDIO) selectedAudio = groupSelectedLabel else selectedText = groupSelectedLabel
            }
        }
        uiState.update {
            it.copy(
                audioTracks = audio.distinctBy { c -> c.label },
                textTracks = text,
                selectedAudioLabel = selectedAudio,
                selectedTextLabel = selectedText,
            )
        }
    }

    private fun applyTrack(type: Int, groupIndex: Int, trackIndex: Int) {
        val player = exoPlayer ?: return
        val group = player.currentTracks.groups.getOrNull(groupIndex) ?: return
        val builder = player.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, trackIndex))
        if (type == C.TRACK_TYPE_TEXT) builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
        player.trackSelectionParameters = builder.build()
        rebuildTracks(player.currentTracks)
    }

    private fun clearTextTrack() {
        val player = exoPlayer ?: return
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        rebuildTracks(player.currentTracks)
    }

    private fun togglePlayPause() {
        val player = exoPlayer ?: return
        if (player.isPlaying) player.pause() else player.play()
    }

    private fun retryPlayback() {
        val current = channel ?: return
        uiState.update { it.copy(errorMessage = null, isBuffering = true) }
        exoPlayer?.let { it.stop(); it.clearMediaItems() }
        startPlayback(current, streamUrlOverride, isReplay)
    }

    private fun enterPipIfPossible() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || pipMode) return
        try {
            enterPictureInPictureMode(
                PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
            )
        } catch (_: Exception) {
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!pipMode && exoPlayer?.isPlaying == true) enterPipIfPossible()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipMode = isInPictureInPictureMode
        uiState.update { it.copy(inPip = isInPictureInPictureMode) }
        if (!isInPictureInPictureMode) hideSystemBars()
    }

    override fun onDestroy() {
        captureWatcherSync()
        exoPlayer?.release()
        exoPlayer = null
        PlaybackBridge.onTogglePlay = null
        PlaybackBridge.onStop = null
        if (PlaybackBridge.isActive) BackgroundPlaybackService.stop(this)
        super.onDestroy()
    }

    private fun captureWatcherSync() {
        val current = channel ?: return
        container.repository.recordWatched(current)
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    companion object {
        const val EXTRA_CHANNEL = "co.cloudtv.app.extra.LIVE_CHANNEL"
        const val EXTRA_STREAM_URL = "co.cloudtv.app.extra.STREAM_URL"
        const val EXTRA_IS_REPLAY = "co.cloudtv.app.extra.IS_REPLAY"

        fun intent(
            context: Context,
            channel: LiveChannel,
            streamUrlOverride: String? = null,
            isReplay: Boolean = false,
        ): Intent {
            val intent = Intent(context, PlayerActivity::class.java)
            intent.putExtra(EXTRA_CHANNEL, AppJson.encodeToString(LiveChannel.serializer(), channel))
            if (!streamUrlOverride.isNullOrBlank()) intent.putExtra(EXTRA_STREAM_URL, streamUrlOverride)
            intent.putExtra(EXTRA_IS_REPLAY, isReplay)
            return intent
        }
    }
}

@Composable
private fun PlayerScreen(
    state: PlayerUiState,
    player: ExoPlayer?,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    onPlayPause: () -> Unit,
    onEnterPip: () -> Unit,
    onSelectAudio: (TrackChoice) -> Unit,
    onSelectText: (TrackChoice?) -> Unit,
) {
    val targetPlayer = player
    var showAudio by remember { mutableStateOf(false) }
    var showText by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    keepScreenOn = true
                    this.player = targetPlayer
                }
            },
            update = { view -> if (view.player !== targetPlayer) view.player = targetPlayer },
        )

        if (state.isBuffering && state.errorMessage == null && !state.inPip) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 3.dp,
                modifier = Modifier.align(Alignment.Center).size(40.dp),
            )
        }

        if (state.errorMessage != null && !state.inPip) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 320.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black.copy(alpha = 0.70f))
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = null,
                    tint = Color(0xFFFFCC00),
                    modifier = Modifier.size(38.dp),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.player_error_title),
                    style = AppText.title3,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = state.errorMessage,
                    style = AppText.footnote,
                    color = Color.White.copy(alpha = 0.70f),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onRetry) {
                        Text(stringResource(R.string.player_retry), style = AppText.rowTitle, color = Color.White.copy(alpha = 0.85f))
                    }
                    PrimaryButton(
                        text = stringResource(R.string.player_close),
                        onClick = onClose,
                        modifier = Modifier.height(44.dp),
                    )
                }
            }
        }

        if (!state.inPip) {
            // Top-center capsule: close, channel name and "Live TV".
            Box(modifier = Modifier.align(Alignment.TopCenter).padding(top = 18.dp)) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 220.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f))
                        .padding(start = 8.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable { onClose() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = stringResource(R.string.player_close),
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = state.title,
                            style = AppText.rowTitle,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.player_live),
                            style = AppText.caption2,
                            color = Color.White.copy(alpha = 0.75f),
                            maxLines = 1,
                        )
                    }
                }
            }

            // Bottom controls: play/pause, live badge, audio/subtitles and PiP.
            Box(modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp)) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onPlayPause) {
                        Icon(
                            if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = stringResource(if (state.isPlaying) R.string.action_pause else R.string.action_play),
                            tint = Color.White,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .clip(CircleShape)
                            .background(if (state.isReplay) Color.White.copy(alpha = 0.22f) else Color(0xFFE53935))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = stringResource(if (state.isReplay) R.string.player_replay else R.string.player_live_badge),
                            style = AppText.caption2Bold,
                            color = Color.White,
                        )
                    }
                    if (state.audioTracks.isNotEmpty()) {
                        IconButton(onClick = { showAudio = true }) {
                            Icon(Icons.Default.Audiotrack, contentDescription = stringResource(R.string.player_audio), tint = Color.White)
                        }
                    }
                    if (state.textTracks.isNotEmpty()) {
                        IconButton(onClick = { showText = true }) {
                            Icon(Icons.Default.Subtitles, contentDescription = stringResource(R.string.player_subtitles), tint = Color.White)
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        IconButton(onClick = onEnterPip) {
                            Icon(
                                Icons.Default.PictureInPictureAlt,
                                contentDescription = stringResource(R.string.player_pip),
                                tint = Color.White,
                            )
                        }
                    }
                }
            }
        }

        if (showAudio) {
            TrackDialog(
                title = stringResource(R.string.player_audio),
                choices = state.audioTracks,
                selectedLabel = state.selectedAudioLabel,
                includeOff = false,
                onDismiss = { showAudio = false },
                onSelect = { choice ->
                    showAudio = false
                    if (choice != null) onSelectAudio(choice)
                },
            )
        }
        if (showText) {
            TrackDialog(
                title = stringResource(R.string.player_subtitles),
                choices = state.textTracks,
                selectedLabel = state.selectedTextLabel,
                includeOff = true,
                onDismiss = { showText = false },
                onSelect = { choice ->
                    showText = false
                    onSelectText(choice)
                },
            )
        }
    }
}

@Composable
private fun TrackDialog(
    title: String,
    choices: List<TrackChoice>,
    selectedLabel: String,
    includeOff: Boolean,
    onDismiss: () -> Unit,
    onSelect: (TrackChoice?) -> Unit,
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                if (includeOff) {
                    Text(
                        text = context.getString(R.string.player_off),
                        style = AppText.body,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(null) }
                            .padding(vertical = 10.dp),
                        fontWeight = if (selectedLabel.isBlank()) FontWeight.Bold else FontWeight.Normal,
                        color = if (selectedLabel.isBlank()) co.cloudtv.app.ui.theme.AccentOrange else MaterialTheme.colorScheme.onSurface,
                    )
                }
                for (choice in choices) {
                    val selected = choice.label == selectedLabel
                    Text(
                        text = choice.label,
                        style = AppText.body,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(choice) }
                            .padding(vertical = 10.dp),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) co.cloudtv.app.ui.theme.AccentOrange else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(context.getString(R.string.action_close)) }
        },
    )
}
