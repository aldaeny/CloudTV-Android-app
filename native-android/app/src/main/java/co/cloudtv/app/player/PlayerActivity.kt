@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package co.cloudtv.app.player

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import co.cloudtv.app.AppContainer
import co.cloudtv.app.BuildConfig
import co.cloudtv.app.CloudTvApp
import co.cloudtv.app.data.Channel
import co.cloudtv.app.ui.theme.CloudTvTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

class PlayerActivity : ComponentActivity() {

    private lateinit var container: AppContainer
    private var exoPlayer: ExoPlayer? = null
    private val playerFlow = MutableStateFlow<ExoPlayer?>(null)
    private val uiState = MutableStateFlow(PlayerUiState())
    private var currentChannel: Channel? = null
    private var currentQueue: List<Channel> = emptyList()
    private val retryGate = RetryGate()
    private var needsRestart = false
    private var qaKeepControls = false

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    uiState.update { it.copy(isBuffering = true) }
                    PlaybackProbe.update("buffering")
                }
                Player.STATE_READY -> {
                    uiState.update { it.copy(isBuffering = false, reconnecting = false, error = null) }
                    PlaybackProbe.update("ready")
                }
                Player.STATE_ENDED -> {
                    uiState.update { it.copy(isBuffering = false, isPlaying = false) }
                    if (uiState.value.error == null) showError(PlayerError.ENDED)
                }
                Player.STATE_IDLE -> uiState.update { it.copy(isBuffering = false, reconnecting = false) }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) PlaybackProbe.update("playing")
        }

        override fun onPlayerError(error: PlaybackException) {
            handlePlaybackError()
        }

        override fun onTracksChanged(tracks: Tracks) {
            rebuildTracks(tracks)
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                uiState.update {
                    it.copy(video = it.video.copy(width = videoSize.width, height = videoSize.height))
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container = (application as CloudTvApp).container
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()
        qaKeepControls = BuildConfig.DEBUG &&
            intent?.getBooleanExtra(EXTRA_KEEP_CONTROLS, false) == true
        setContent {
            BackHandler { handleBack() }
            val state by uiState.collectAsState()
            val player by playerFlow.collectAsState()
            CloudTvTheme(darkTheme = true) {
                PlayerScreen(
                    state = state,
                    player = player,
                    keepControlsVisible = qaKeepControls,
                    onClose = { finish() },
                    onRetry = { manualRetry() },
                    onPlayPause = { togglePlayPause() },
                    onPrevious = { switchChannel(-1) },
                    onNext = { switchChannel(1) },
                    onToggleLock = { toggleLock() },
                    onUnlock = { unlock() },
                    onFitModeChange = { mode -> uiState.update { it.copy(fitMode = mode) } },
                    onSelectAudio = { choice -> selectAudio(choice) },
                    onSelectText = { choice -> selectText(choice) },
                    onShowControls = { showControls() },
                    onHideControls = { hideControls() },
                    onRotate = { rotateScreen() },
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
        val extras = intent ?: return
        if (BuildConfig.DEBUG && extras.getBooleanExtra(EXTRA_QA_LANDSCAPE, false)) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        val channelId = extras.getStringExtra(EXTRA_CHANNEL_ID)
            ?: container.repository.lastPlayedChannelId.value
        if (channelId.isNullOrBlank()) {
            showError(PlayerError.UNAVAILABLE)
            return
        }
        openChannelById(channelId, extras.getStringExtra(EXTRA_STREAM_URL))
    }

    private fun openChannelById(channelId: String, urlOverride: String?) {
        lifecycleScope.launch {
            var catalog = container.repository.peekCached()
            if (catalog == null) {
                uiState.update { it.copy(isBuffering = true) }
                catalog = container.repository.loadCatalog().getOrNull()
            }
            val channel = catalog?.channel(channelId)
            if (channel == null) {
                showError(PlayerError.UNAVAILABLE)
                return@launch
            }
            currentQueue = container.repository.queueFor(channel)
                .ifEmpty { if (channel.isPlayable) listOf(channel) else emptyList() }
            retryGate.reset()
            playChannel(channel, urlOverride ?: channel.streamUrl)
        }
    }

    private fun playChannel(channel: Channel, urlOverride: String?) {
        currentChannel = channel
        container.repository.setLastPlayed(channel.id)
        if (currentQueue.none { it.id == channel.id }) {
            currentQueue = container.repository.queueFor(channel)
                .ifEmpty { if (channel.isPlayable) listOf(channel) else emptyList() }
        }
        val position = queuePosition(currentQueue, channel.id)
        val url = urlOverride?.takeIf { it.isNotBlank() } ?: channel.streamUrl
        uiState.update { state ->
            state.copy(
                channelId = channel.id,
                channelName = channel.name,
                categoryName = channel.category,
                streamKind = url?.let { StreamKind.fromUrl(it) },
                video = VideoInfo(),
                isBuffering = true,
                isPlaying = false,
                reconnecting = false,
                error = null,
                audioTracks = emptyList(),
                textTracks = emptyList(),
                selectedAudioLabel = "",
                selectedTextLabel = "",
                queueIndex = position.index,
                queueSize = position.count,
                controlsVisible = true,
            )
        }
        if (url.isNullOrBlank()) {
            exoPlayer?.let {
                it.stop()
                it.clearMediaItems()
            }
            uiState.update { it.copy(isBuffering = false, error = PlayerError.UNAVAILABLE) }
            PlaybackProbe.update("error")
            return
        }
        val player = ensurePlayer()
        player.stop()
        player.clearMediaItems()
        val builder = MediaItem.Builder().setUri(Uri.parse(url))
        when (StreamKind.fromUrl(url)) {
            StreamKind.HLS -> builder.setMimeType(MimeTypes.APPLICATION_M3U8)
            StreamKind.DASH -> builder.setMimeType(MimeTypes.APPLICATION_MPD)
            StreamKind.PROGRESSIVE -> Unit
        }
        player.setMediaItem(builder.build())
        player.prepare()
        player.playWhenReady = true
        PlaybackProbe.update("buffering")
    }

    private fun ensurePlayer(): ExoPlayer {
        exoPlayer?.let { return it }
        val player = ExoPlayer.Builder(this).build()
        player.addListener(playerListener)
        exoPlayer = player
        playerFlow.value = player
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        PlaybackProbe.playerCreated()
        return player
    }

    private fun releasePlayer() {
        val player = exoPlayer ?: return
        exoPlayer = null
        player.removeListener(playerListener)
        player.release()
        playerFlow.value = null
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        PlaybackProbe.playerReleased()
        uiState.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                reconnecting = false,
                audioTracks = emptyList(),
                textTracks = emptyList(),
                selectedAudioLabel = "",
                selectedTextLabel = "",
            )
        }
    }

    private fun showError(error: PlayerError) {
        exoPlayer?.let { if (it.isPlaying) it.pause() }
        uiState.update {
            it.copy(
                isBuffering = false,
                isPlaying = false,
                reconnecting = false,
                error = error,
                controlsVisible = true,
            )
        }
        PlaybackProbe.update("error")
    }

    private fun handlePlaybackError() {
        val channel = currentChannel
        if (channel != null && retryGate.takeAutomaticRefresh(channel.id)) {
            uiState.update { it.copy(isBuffering = true, reconnecting = true, error = null) }
            PlaybackProbe.update("retrying")
            lifecycleScope.launch {
                val fresh = container.repository.refreshChannel(channel.id)
                if (currentChannel?.id != channel.id) return@launch
                if (fresh == null) {
                    showError(PlayerError.GENERIC)
                } else {
                    playChannel(fresh, fresh.streamUrl)
                }
            }
        } else {
            showError(PlayerError.GENERIC)
        }
    }

    private fun manualRetry() {
        val channel = currentChannel ?: return
        uiState.update { it.copy(error = null, isBuffering = true, reconnecting = true) }
        lifecycleScope.launch {
            val fresh = container.repository.refreshChannel(channel.id)
            if (currentChannel?.id != channel.id) return@launch
            val target = fresh ?: channel
            retryGate.reset()
            playChannel(target, target.streamUrl)
        }
    }

    private fun switchChannel(delta: Int) {
        val channel = currentChannel ?: return
        val target = neighborChannel(currentQueue, channel.id, delta) ?: return
        retryGate.reset()
        playChannel(target, target.streamUrl)
    }

    private fun togglePlayPause() {
        val player = exoPlayer ?: return
        if (player.isPlaying) {
            player.pause()
        } else if (player.playbackState == Player.STATE_ENDED) {
            manualRetry()
        } else {
            player.play()
        }
    }

    private fun toggleLock() {
        uiState.update { it.copy(locked = !it.locked, controlsVisible = true) }
    }

    /** Side rotate control: toggles between the landscape reference layout and portrait. */
    private fun rotateScreen() {
        requestedOrientation = if (resources.configuration.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE
        ) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    private fun unlock() {
        uiState.update { it.copy(locked = false, controlsVisible = true) }
    }

    private fun showControls() {
        if (!uiState.value.locked) {
            uiState.update { it.copy(controlsVisible = true) }
        }
    }

    private fun hideControls() {
        val state = uiState.value
        if (!state.locked && state.error == null) {
            uiState.update { it.copy(controlsVisible = false) }
        }
    }

    private fun handleBack() {
        if (uiState.value.locked) {
            unlock()
        } else {
            finish()
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_MEDIA_NEXT -> {
                switchChannel(1)
                return true
            }
            KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                switchChannel(-1)
                return true
            }
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE,
            -> {
                togglePlayPause()
                return true
            }
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER,
            -> {
                val state = uiState.value
                if (!state.locked && !state.controlsVisible && state.error == null) {
                    showControls()
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun rebuildTracks(tracks: Tracks) {
        val audio = ArrayList<TrackChoice>()
        val text = ArrayList<TrackChoice>()
        var selectedAudio = ""
        var selectedText = ""
        var selectedVideo: Format? = null
        var firstVideo: Format? = null
        var selectedAudioFormat: Format? = null

        tracks.groups.forEachIndexed { groupIndex, group ->
            when (group.type) {
                C.TRACK_TYPE_VIDEO -> {
                    for (trackIndex in 0 until group.length) {
                        val format = group.getTrackFormat(trackIndex)
                        if (firstVideo == null) firstVideo = format
                        if (group.isTrackSelected(trackIndex)) selectedVideo = format
                    }
                }
                C.TRACK_TYPE_AUDIO, C.TRACK_TYPE_TEXT -> {
                    var groupSelectedLabel: String? = null
                    for (trackIndex in 0 until group.length) {
                        val format = group.getTrackFormat(trackIndex)
                        val label = trackLabel(format, trackIndex)
                        val choice = TrackChoice(groupIndex, trackIndex, label)
                        if (group.type == C.TRACK_TYPE_AUDIO) {
                            audio.add(choice)
                        } else {
                            text.add(choice)
                        }
                        if (group.isTrackSelected(trackIndex)) {
                            groupSelectedLabel = label
                            if (group.type == C.TRACK_TYPE_AUDIO) selectedAudioFormat = format
                        }
                    }
                    if (groupSelectedLabel != null) {
                        if (group.type == C.TRACK_TYPE_AUDIO) {
                            selectedAudio = groupSelectedLabel
                        } else {
                            selectedText = groupSelectedLabel
                        }
                    }
                }
            }
        }

        val videoFormat = selectedVideo ?: firstVideo
        uiState.update { state ->
            val mergedVideo = state.video.copy(
                width = state.video.width ?: videoFormat?.width?.takeIf { it > 0 },
                height = state.video.height ?: videoFormat?.height?.takeIf { it > 0 },
                frameRate = videoFormat?.frameRate?.takeIf { it > 0f },
                bitrate = videoFormat?.bitrate?.takeIf { it > 0 },
                videoCodec = codecLabel(videoFormat?.sampleMimeType, videoFormat?.codecs),
                audioCodec = codecLabel(selectedAudioFormat?.sampleMimeType, selectedAudioFormat?.codecs),
                mimeType = videoFormat?.sampleMimeType,
            )
            state.copy(
                video = mergedVideo,
                audioTracks = audio,
                textTracks = text,
                selectedAudioLabel = selectedAudio,
                selectedTextLabel = selectedText,
            )
        }
    }

    private fun trackLabel(format: Format, trackIndex: Int): String {
        format.label?.takeIf { it.isNotBlank() }?.let { return it }
        format.language?.takeIf { it.isNotBlank() && it != "und" }?.let { tag ->
            val display = Locale.forLanguageTag(tag).displayLanguage
            return display.takeIf { it.isNotBlank() && !it.equals(tag, ignoreCase = true) }
                ?: tag.uppercase(Locale.ROOT)
        }
        return format.id?.takeIf { it.isNotBlank() } ?: "Track ${trackIndex + 1}"
    }

    private fun selectAudio(choice: TrackChoice) {
        val player = exoPlayer ?: return
        val group = player.currentTracks.groups.getOrNull(choice.groupIndex) ?: return
        if (choice.trackIndex !in 0 until group.length) return
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, choice.trackIndex))
            .build()
    }

    private fun selectText(choice: TrackChoice?) {
        val player = exoPlayer ?: return
        val builder = player.trackSelectionParameters.buildUpon()
        if (choice == null) {
            builder.clearOverridesOfType(C.TRACK_TYPE_TEXT).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            val group = player.currentTracks.groups.getOrNull(choice.groupIndex) ?: return
            if (choice.trackIndex !in 0 until group.length) return
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, choice.trackIndex))
        }
        player.trackSelectionParameters = builder.build()
    }

    override fun onStart() {
        super.onStart()
        if (needsRestart) {
            needsRestart = false
            val channel = currentChannel
            if (channel != null) {
                if (currentQueue.none { it.id == channel.id }) {
                    currentQueue = container.repository.queueFor(channel)
                        .ifEmpty { if (channel.isPlayable) listOf(channel) else emptyList() }
                }
                retryGate.reset()
                playChannel(channel, channel.streamUrl)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            releasePlayer()
            needsRestart = !isFinishing
        }
    }

    override fun onDestroy() {
        needsRestart = false
        releasePlayer()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    companion object {
        const val EXTRA_CHANNEL_ID = "co.cloudtv.app.extra.CHANNEL_ID"
        const val EXTRA_STREAM_URL = "co.cloudtv.app.extra.STREAM_URL"
        const val EXTRA_KEEP_CONTROLS = "co.cloudtv.app.extra.KEEP_PLAYER_CONTROLS"
        const val EXTRA_QA_LANDSCAPE = "co.cloudtv.app.extra.QA_PLAYER_LANDSCAPE"

        fun intent(
            context: Context,
            channelId: String,
            streamUrlOverride: String? = null,
            qaLandscape: Boolean = false,
            keepControls: Boolean = false,
        ): Intent {
            val intent = Intent(context, PlayerActivity::class.java)
            intent.putExtra(EXTRA_CHANNEL_ID, channelId)
            if (!streamUrlOverride.isNullOrBlank()) intent.putExtra(EXTRA_STREAM_URL, streamUrlOverride)
            if (qaLandscape) intent.putExtra(EXTRA_QA_LANDSCAPE, true)
            if (keepControls) intent.putExtra(EXTRA_KEEP_CONTROLS, true)
            return intent
        }
    }
}
