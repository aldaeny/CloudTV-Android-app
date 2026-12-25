@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package co.cloudtv.app.player

import android.app.Activity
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
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import androidx.mediarouter.app.MediaRouteButton
import co.cloudtv.app.AppContainer
import co.cloudtv.app.CloudTvApp
import co.cloudtv.app.R
import co.cloudtv.app.cast.CastController
import com.google.android.gms.cast.framework.CastButtonFactory
import com.google.android.gms.cast.framework.CastSession
import co.cloudtv.app.data.AppJson
import co.cloudtv.app.data.CatalogPolicy
import co.cloudtv.app.data.EpgProgramme
import co.cloudtv.app.data.LiveChannel
import co.cloudtv.app.data.PlaybackItem
import co.cloudtv.app.ui.theme.CloudTvTheme
import co.cloudtv.app.util.formatClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TrackChoice(val groupIndex: Int, val trackIndex: Int, val label: String)

data class PlayerUiState(
    val title: String = "",
    val subtitle: String = "",
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val hasEnded: Boolean = false,
    val errorMessage: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val hasNext: Boolean = false,
    val controlsVisible: Boolean = true,
    val audioTracks: List<TrackChoice> = emptyList(),
    val textTracks: List<TrackChoice> = emptyList(),
    val selectedAudioLabel: String = "",
    val selectedTextLabel: String = "",
    val inPip: Boolean = false,
    val canPictureInPicture: Boolean = false,
    val canGuide: Boolean = false,
    val castAvailable: Boolean = false,
)

class PlayerActivity : ComponentActivity() {

    private lateinit var container: AppContainer
    private var exoPlayer: ExoPlayer? = null
    private var currentItem: PlaybackItem? = null
    private val nextEpisodes = ArrayList<PlaybackItem>()
    private var currentChannel: LiveChannel? = null
    private var localFilePath: String? = null
    private var pendingSeekMs: Long? = null
    private var appliedInitialSeek = false
    private var pipMode = false
    private var liveRecordedFor: String? = null
    private var progressJob: Job? = null
    private var positionJob: Job? = null
    private var castController: CastController? = null
    private var castSession: CastSession? = null
    private var currentStreamUrl: String? = null
    private val uiState = MutableStateFlow(PlayerUiState())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container = (application as CloudTvApp).container
        castController = CastController(
            context = this,
            onCastStarted = { session ->
                runOnUiThread {
                    castSession = session
                    loadCurrentOnCast(session)
                }
            },
            onCastEnded = {
                runOnUiThread {
                    castSession = null
                    exoPlayer?.play()
                }
            },
        )
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()
        lifecycleScope.launch {
            while (isActive) {
                delay(500)
                val p = exoPlayer ?: continue
                val d = p.duration
                uiState.update {
                    it.copy(
                        positionMs = p.currentPosition.coerceAtLeast(0L),
                        durationMs = if (d > 0L && d != C.TIME_UNSET) d else 0L,
                    )
                }
            }
        }
        lifecycleScope.launch {
            while (isActive) {
                delay(5000)
                saveProgressNow()
            }
        }
        PlaybackBridge.onTogglePlay = {
            runOnUiThread {
                val p = exoPlayer ?: return@runOnUiThread
                if (p.isPlaying) {
                    p.pause()
                } else {
                    if (p.playbackState == Player.STATE_ENDED) p.seekTo(0)
                    p.play()
                }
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
                    guideChannel = currentChannel,
                    guideContainer = container,
                    onToggleControls = { uiState.update { it.copy(controlsVisible = !it.controlsVisible) } },
                    onHideControls = { uiState.update { if (it.isPlaying) it.copy(controlsVisible = false) else it } },
                    onPlayPause = { togglePlayPause() },
                    onClose = { finish() },
                    onRetry = { retryPlayback() },
                    onNext = { playNextEpisode() },
                    onSeek = { ms -> exoPlayer?.seekTo(ms) },
                    onEnterPip = { enterPipIfPossible(manual = true) },
                    onSelectAudio = { choice -> applyTrack(C.TRACK_TYPE_AUDIO, choice.groupIndex, choice.trackIndex) },
                    onSelectText = { choice -> if (choice == null) clearTextTrack() else applyTrack(C.TRACK_TYPE_TEXT, choice.groupIndex, choice.trackIndex) },
                    onReplayCatchup = { programme -> playCatchup(programme) },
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
        val itemJson = intent?.getStringExtra(EXTRA_ITEM) ?: return
        val item = try {
            AppJson.decodeFromString(PlaybackItem.serializer(), itemJson)
        } catch (_: Exception) {
            return
        }
        val next = try {
            intent.getStringExtra(EXTRA_NEXT)?.let {
                AppJson.decodeFromString(kotlinx.serialization.builtins.ListSerializer(PlaybackItem.serializer()), it)
            } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
        val channel = try {
            intent.getStringExtra(EXTRA_CHANNEL)?.let { AppJson.decodeFromString(LiveChannel.serializer(), it) }
        } catch (_: Exception) {
            null
        }
        startPlayback(item, next, intent.getStringExtra(EXTRA_LOCAL_PATH), channel)
    }

    private fun startPlayback(item: PlaybackItem, next: List<PlaybackItem>, localPath: String?, channel: LiveChannel?) {
        currentItem = item
        nextEpisodes.clear()
        nextEpisodes.addAll(next)
        localFilePath = localPath
        currentChannel = channel
        pendingSeekMs = null
        appliedInitialSeek = false
        val canPip = container.repository.settings.value.pipEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
        val canGuide = item.type == PlaybackItem.TYPE_LIVE && channel != null && !item.isCatchup
        uiState.value = PlayerUiState(
            title = item.title,
            subtitle = item.subtitleLabel(),
            isBuffering = true,
            controlsVisible = true,
            hasNext = nextEpisodes.isNotEmpty(),
            canPictureInPicture = canPip,
            canGuide = canGuide,
            inPip = pipMode,
        )
        val uri: Uri
        val streamUrl: String?
        if (!localPath.isNullOrBlank() && File(localPath).exists()) {
            uri = Uri.fromFile(File(localPath))
            streamUrl = null
        } else {
            val account = container.repository.activeAccount.value
            val password = account?.let { container.repository.passwordFor(it.id) }
            val url = if (account != null && password != null) {
                container.repository.resolveStreamUrl(item, account, password)
            } else null
            if (url.isNullOrBlank()) {
                uiState.update { it.copy(isBuffering = false, errorMessage = getString(R.string.player_error_no_url)) }
                return
            }
            uri = Uri.parse(url)
            streamUrl = url
        }
        currentStreamUrl = streamUrl
        if (streamUrl != null && castController?.isAvailable == true) {
            uiState.update { it.copy(castAvailable = true) }
        }
        val history = container.repository.findHistory(item)
        if (item.type != PlaybackItem.TYPE_LIVE && history != null && history.id == item.id && !history.watched) {
            pendingSeekMs = CatalogPolicy.resumePositionMs(history.positionMs, history.durationMs)
        }
        val player = exoPlayer ?: ExoPlayer.Builder(this).build().also {
            exoPlayer = it
            it.addListener(playerListener)
        }
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        player.playWhenReady = true
        castSession?.let { loadCurrentOnCast(it) }
    }

    private fun loadCurrentOnCast(session: CastSession) {
        val item = currentItem ?: return
        val url = currentStreamUrl ?: return
        val isLive = item.type == PlaybackItem.TYPE_LIVE && !item.isCatchup
        val loaded = castController?.load(
            session = session,
            url = url,
            contentType = CastController.contentTypeFor(url),
            title = item.title,
            subtitle = item.subtitleLabel(),
            isLive = isLive,
        ) ?: false
        if (loaded) exoPlayer?.pause()
    }

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> uiState.update { it.copy(isBuffering = true, hasEnded = false) }
                Player.STATE_READY -> {
                    applyPendingSeek()
                    uiState.update { it.copy(isBuffering = false, hasEnded = false, errorMessage = null) }
                    recordLiveHistoryIfNeeded()
                }
                Player.STATE_ENDED -> {
                    uiState.update { it.copy(isPlaying = false, isBuffering = false, hasEnded = true, controlsVisible = true) }
                    saveProgressNow(ended = true)
                    maybeAutoNext()
                }
                Player.STATE_IDLE -> uiState.update { it.copy(isBuffering = false) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            uiState.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = getString(R.string.player_error_generic),
                    controlsVisible = true,
                )
            }
            saveProgressNow()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                recordLiveHistoryIfNeeded()
                if (container.repository.settings.value.backgroundAudio) syncBackgroundService()
            } else if (container.repository.settings.value.backgroundAudio) {
                BackgroundPlaybackService.updateState(this@PlayerActivity, false)
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            rebuildTracks(tracks)
        }
    }

    private fun applyPendingSeek() {
        if (appliedInitialSeek) return
        appliedInitialSeek = true
        val player = exoPlayer ?: return
        val seek = pendingSeekMs ?: return
        val duration = player.duration
        if (duration > 0 && seek > CatalogPolicy.MIN_RESUME_MS && seek < duration - CatalogPolicy.END_GUARD_MS) {
            player.seekTo(seek)
        }
        pendingSeekMs = null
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
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
            player.play()
        }
    }

    private fun retryPlayback() {
        val item = currentItem ?: return
        startPlayback(item, nextEpisodes.toList(), localFilePath, currentChannel)
    }

    private fun playNextEpisode() {
        if (nextEpisodes.isEmpty()) return
        val next = nextEpisodes.removeAt(0)
        val remaining = nextEpisodes.toList()
        startPlayback(next, remaining, null, null)
    }

    private fun maybeAutoNext() {
        val item = currentItem ?: return
        if (item.type != PlaybackItem.TYPE_EPISODE) return
        if (!container.repository.settings.value.autoplayNextEpisode) return
        if (nextEpisodes.isNotEmpty()) playNextEpisode()
    }

    private fun playCatchup(programme: EpgProgramme) {
        val channel = currentChannel ?: return
        val url = container.repository.catchupUrl(channel, programme) ?: return
        val item = PlaybackItem.live(channel).copy(
            title = "${channel.name} · ${programme.title}",
            streamUrlOverride = url,
            isCatchup = true,
        )
        startActivity(PlayerActivity.intent(this, item, channel = channel))
    }

    private fun recordLiveHistoryIfNeeded() {
        val item = currentItem ?: return
        if (item.type != PlaybackItem.TYPE_LIVE || item.isCatchup) return
        if (liveRecordedFor == item.id) return
        liveRecordedFor = item.id
        val repo = container.repository
        lifecycleScope.launch(Dispatchers.IO) { repo.recordProgress(item, 0L, 0L) }
    }

    private fun saveProgressNow(ended: Boolean = false) {
        val player = exoPlayer ?: return
        val item = currentItem ?: return
        if (item.type == PlaybackItem.TYPE_LIVE) return
        val duration = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
        var position = player.currentPosition
        if (ended && duration > 0L) position = duration
        if (position <= 0L) return
        if (player.playbackState == Player.STATE_IDLE) return
        val repo = container.repository
        lifecycleScope.launch(Dispatchers.IO) { repo.recordProgress(item, position, duration) }
    }

    private fun saveProgressBlocking() {
        val player = exoPlayer ?: return
        val item = currentItem ?: return
        if (item.type == PlaybackItem.TYPE_LIVE) return
        val duration = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
        val position = player.currentPosition
        if (position <= 0L) return
        container.repository.recordProgress(item, position, duration)
    }

    private fun syncBackgroundService() {
        val item = currentItem ?: return
        BackgroundPlaybackService.sync(this, item.title, item.subtitleLabel(), exoPlayer?.isPlaying == true)
    }

    private fun enterPipIfPossible(manual: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (pipMode) return
        val settings = container.repository.settings.value
        if (manual && !settings.pipEnabled) return
        if (exoPlayer?.isPlaying != true && manual.not()) return
        try {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        } catch (_: Exception) {
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val settings = container.repository.settings.value
        if (settings.pipEnabled && !pipMode && exoPlayer?.isPlaying == true) {
            enterPipIfPossible(manual = false)
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipMode = isInPictureInPictureMode
        uiState.update { it.copy(inPip = isInPictureInPictureMode) }
        if (!isInPictureInPictureMode) hideSystemBars()
    }

    override fun onStart() {
        super.onStart()
        castController?.start()
    }

    override fun onStop() {
        super.onStop()
        castController?.stop()
        saveProgressNow()
        val settings = container.repository.settings.value
        if (!pipMode && !settings.backgroundAudio && exoPlayer?.isPlaying == true) {
            exoPlayer?.pause()
        }
    }

    override fun onDestroy() {
        saveProgressBlocking()
        castController?.stop()
        exoPlayer?.release()
        exoPlayer = null
        PlaybackBridge.onTogglePlay = null
        PlaybackBridge.onStop = null
        if (PlaybackBridge.isActive) BackgroundPlaybackService.stop(this)
        super.onDestroy()
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    companion object {
        const val EXTRA_ITEM = "co.cloudtv.app.extra.PLAYBACK_ITEM"
        const val EXTRA_NEXT = "co.cloudtv.app.extra.NEXT_EPISODES"
        const val EXTRA_LOCAL_PATH = "co.cloudtv.app.extra.LOCAL_PATH"
        const val EXTRA_CHANNEL = "co.cloudtv.app.extra.LIVE_CHANNEL"

        fun intent(
            context: Context,
            item: PlaybackItem,
            nextEpisodes: List<PlaybackItem> = emptyList(),
            localPath: String? = null,
            channel: LiveChannel? = null,
        ): Intent {
            val intent = Intent(context, PlayerActivity::class.java)
            intent.putExtra(EXTRA_ITEM, AppJson.encodeToString(PlaybackItem.serializer(), item))
            if (nextEpisodes.isNotEmpty()) {
                intent.putExtra(
                    EXTRA_NEXT,
                    AppJson.encodeToString(kotlinx.serialization.builtins.ListSerializer(PlaybackItem.serializer()), nextEpisodes),
                )
            }
            if (localPath != null) intent.putExtra(EXTRA_LOCAL_PATH, localPath)
            if (channel != null) intent.putExtra(EXTRA_CHANNEL, AppJson.encodeToString(LiveChannel.serializer(), channel))
            return intent
        }

        fun subtitleLabel(item: PlaybackItem, episodeLabel: String): String = episodeLabel
    }
}

private fun PlaybackItem.subtitleLabel(): String = when (type) {
    PlaybackItem.TYPE_LIVE -> if (isCatchup) "Catch-up" else "Live TV"
    PlaybackItem.TYPE_MOVIE -> "Movie"
    else -> if (parentTitle.isNotBlank()) "S${season} · E${episodeNum} · $parentTitle" else "Episode $episodeNum"
}

@Composable
private fun PlayerScreen(
    state: PlayerUiState,
    player: ExoPlayer?,
    guideChannel: LiveChannel?,
    guideContainer: AppContainer,
    onToggleControls: () -> Unit,
    onHideControls: () -> Unit,
    onPlayPause: () -> Unit,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onEnterPip: () -> Unit,
    onSelectAudio: (TrackChoice) -> Unit,
    onSelectText: (TrackChoice?) -> Unit,
    onReplayCatchup: (EpgProgramme) -> Unit,
) {
    val context = LocalContext.current
    val targetPlayer = player
    var showAudio by remember { mutableStateOf(false) }
    var showText by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }

    LaunchedEffect(state.controlsVisible, state.isPlaying) {
        if (state.controlsVisible && state.isPlaying) {
            delay(3500)
            onHideControls()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    keepScreenOn = true
                    this.player = targetPlayer
                }
            },
            update = { view -> if (view.player !== targetPlayer) view.player = targetPlayer },
        )
        if (!state.inPip) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) { detectTapGestures { onToggleControls() } },
            )
        }
        if (state.isBuffering && state.errorMessage == null) {
            CircularProgressIndicator(color = Color(0xFFF58A2E), modifier = Modifier.align(Alignment.Center))
        }
        if (state.errorMessage != null) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    state.errorMessage,
                    color = Color.White,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(bottom = 16.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF58A2E)),
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(context.getString(R.string.action_retry))
                    }
                    Button(
                        onClick = onClose,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2A2F3A)),
                    ) {
                        Text(context.getString(R.string.action_close))
                    }
                }
            }
        }
        if (state.controlsVisible && !state.inPip) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)))
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.ArrowBack, contentDescription = context.getString(R.string.action_close), tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        state.title,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (state.subtitle.isNotBlank()) {
                        Text(state.subtitle, color = Color(0xFFB9C0CC), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (guideChannel != null && state.canGuide) {
                    IconButton(onClick = { showGuide = true }) {
                        Icon(Icons.Default.List, contentDescription = context.getString(R.string.player_guide), tint = Color.White)
                    }
                }
                if (state.canPictureInPicture) {
                    IconButton(onClick = onEnterPip) {
                        Icon(Icons.Default.PictureInPictureAlt, contentDescription = context.getString(R.string.player_pip), tint = Color.White)
                    }
                }
            }
            // Center controls
            Row(
                modifier = Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.hasEnded) {
                    IconButton(onClick = onPlayPause, modifier = Modifier.size(64.dp)) {
                        Icon(Icons.Default.Replay, contentDescription = context.getString(R.string.action_play), tint = Color.White, modifier = Modifier.size(40.dp))
                    }
                } else {
                    IconButton(
                        onClick = onPlayPause,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0x88000000)),
                    ) {
                        Icon(
                            if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = context.getString(if (state.isPlaying) R.string.action_pause else R.string.action_play),
                            tint = Color.White,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }
                if (state.hasNext) {
                    IconButton(
                        onClick = onNext,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0x88000000)),
                    ) {
                        Icon(Icons.Default.SkipNext, contentDescription = context.getString(R.string.player_next_episode), tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                }
            }
            // Bottom controls
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xDD000000))))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                if (state.durationMs > 0L) {
                    var scrub by remember { mutableStateOf<Float?>(null) }
                    val fraction = if (state.durationMs > 0L) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f
                    Slider(
                        value = scrub ?: fraction,
                        onValueChange = { scrub = it },
                        onValueChangeFinished = {
                            val target = scrub
                            scrub = null
                            if (target != null && state.durationMs > 0L) onSeek((target * state.durationMs).toLong())
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFFF58A2E),
                            activeTrackColor = Color(0xFFF58A2E),
                            inactiveTrackColor = Color(0x55FFFFFF),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(formatClock(state.positionMs), color = Color.White, fontSize = 12.sp)
                        Text(formatClock(state.durationMs), color = Color.White, fontSize = 12.sp)
                    }
                } else {
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFFE53935))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text("LIVE", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    if (state.castAvailable) {
                        AndroidView(
                            modifier = Modifier.size(44.dp),
                            factory = { ctx ->
                                MediaRouteButton(ctx).also { button ->
                                    try {
                                        CastButtonFactory.setUpMediaRouteButton(ctx, button)
                                    } catch (_: Exception) {
                                    }
                                }
                            },
                        )
                    }
                    if (state.audioTracks.isNotEmpty()) {
                        TextButton(onClick = { showAudio = true }) {
                            Icon(Icons.Default.Audiotrack, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(4.dp))
                            Text(state.selectedAudioLabel.ifBlank { context.getString(R.string.player_audio) }, color = Color.White)
                        }
                    }
                    if (state.textTracks.isNotEmpty()) {
                        TextButton(onClick = { showText = true }) {
                            Icon(Icons.Default.Subtitles, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(4.dp))
                            Text(state.selectedTextLabel.ifBlank { context.getString(R.string.player_subtitles) }, color = Color.White)
                        }
                    }
                }
            }
        }
        if (showAudio) {
            TrackDialog(
                title = context.getString(R.string.player_audio),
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
                title = context.getString(R.string.player_subtitles),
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
        if (showGuide && guideChannel != null) {
            Box(modifier = Modifier.fillMaxSize().background(Color(0xCC000000))) {
                GuideDialog(
                    channel = guideChannel,
                    container = guideContainer,
                    onDismiss = { showGuide = false },
                    onReplay = { programme ->
                        showGuide = false
                        onReplayCatchup(programme)
                    },
                )
            }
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(null) }
                            .padding(vertical = 10.dp),
                        fontWeight = if (selectedLabel.isBlank()) FontWeight.Bold else FontWeight.Normal,
                        color = if (selectedLabel.isBlank()) Color(0xFFF58A2E) else Color.Unspecified,
                    )
                }
                for (choice in choices) {
                    val selected = choice.label == selectedLabel
                    Text(
                        text = choice.label,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(choice) }
                            .padding(vertical = 10.dp),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) Color(0xFFF58A2E) else Color.Unspecified,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(context.getString(R.string.action_close)) }
        },
    )
}

@Composable
private fun GuideDialog(
    channel: LiveChannel,
    container: AppContainer,
    onDismiss: () -> Unit,
    onReplay: (EpgProgramme) -> Unit,
) {
    val context = LocalContext.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var programmes by remember { mutableStateOf<List<EpgProgramme>>(emptyList()) }
    LaunchedEffect(channel.id) {
        loading = true
        val result = container.repository.loadChannelGuide(channel)
        programmes = result.getOrNull().orEmpty()
        error = result.exceptionOrNull()?.message
        loading = false
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF12151C))
            .padding(16.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                channel.name,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = context.getString(R.string.action_close), tint = Color.White)
            }
        }
        if (loading) {
            Box(modifier = Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFFF58A2E))
            }
        } else if (programmes.isEmpty()) {
            Text(
                error ?: context.getString(R.string.guide_empty),
                color = Color(0xFFB9C0CC),
                modifier = Modifier.padding(vertical = 16.dp),
            )
        } else {
            Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                val now = System.currentTimeMillis()
                for (programme in programmes) {
                    val onNow = programme.isOnNow(now)
                    val ended = programme.isEnded(now)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (onNow) Color(0xFF2A1E12) else Color(0xFF181C25))
                            .padding(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                programme.title,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            if (onNow) {
                                Text(
                                    "ON NOW",
                                    color = Color(0xFFF58A2E),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Text(
                            "${formatTime(programme.startMs)} – ${formatTime(programme.stopMs)}",
                            color = Color(0xFF98A2B3),
                            fontSize = 12.sp,
                        )
                        if (programme.description.isNotBlank()) {
                            Text(
                                programme.description,
                                color = Color(0xFFB9C0CC),
                                fontSize = 13.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        if (onNow) {
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { programme.progress(now) },
                                color = Color(0xFFF58A2E),
                                trackColor = Color(0x33FFFFFF),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (ended && channel.tvArchive && programme.hasArchive) {
                            Spacer(Modifier.height(6.dp))
                            TextButton(onClick = { onReplay(programme) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                                Text(context.getString(R.string.guide_watch_replay), color = Color(0xFFF58A2E))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatTime(epochMs: Long): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochMs))
