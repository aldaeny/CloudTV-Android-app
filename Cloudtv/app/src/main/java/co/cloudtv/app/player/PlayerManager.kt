package co.cloudtv.app.player

import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import co.cloudtv.app.BuildConfig
import co.cloudtv.app.data.model.Channel
import co.cloudtv.app.data.model.StreamInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PLAYER_LOG_TAG = "CLOUDTV/Player"

/** A channel that renders no first frame in this window surfaces a retryable timeout error. */
private const val FIRST_FRAME_TIMEOUT_MS = 10_000L

/**
 * Single shared ExoPlayer for the whole app: the embedded player on the Live screen and the
 * fullscreen player bind to the same instance, so a channel never plays twice in parallel
 * and switching channels cannot leak audio.
 */
@OptIn(UnstableApi::class)
class PlayerManager(
    context: Context,
    private val scope: CoroutineScope,
) {
    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val _playerFlow = MutableStateFlow<ExoPlayer?>(null)

    /** The shared ExoPlayer instance, or null before first use. Compose surfaces bind to this. */
    val playerFlow: StateFlow<ExoPlayer?> = _playerFlow.asStateFlow()

    private var player: ExoPlayer? = null

    /** Bounded automatic recovery for transient failures (see RetryPolicy). */
    private val retryPolicy = RetryPolicy()
    private var autoRetryAttempts = 0
    private var autoRetryJob: Job? = null

    /** Watchdog: a channel with no rendered first frame in time surfaces a retryable error. */
    private var firstFrameWatchJob: Job? = null
    private var firstFrameRendered = false

    private fun startFirstFrameWatch(channelId: String) {
        firstFrameWatchJob?.cancel()
        firstFrameRendered = false
        firstFrameWatchJob = scope.launch {
            delay(FIRST_FRAME_TIMEOUT_MS)
            val s = _state.value
            if (s.channel?.id != channelId || firstFrameRendered || s.status == PlaybackStatus.ERROR) return@launch
            val hasVideo = player?.videoFormat != null
            val audioOnly = !hasVideo && player?.audioFormat != null
            // READY with only an audio track is a radio stream, not a black screen.
            if (s.status == PlaybackStatus.READY && audioOnly) return@launch
            if (BuildConfig.DEBUG) {
                Log.d(PLAYER_LOG_TAG, "first-frame timeout ch=$channelId status=${s.status} video=$hasVideo -> TIMEOUT")
            }
            _state.update {
                it.copy(status = PlaybackStatus.ERROR, errorKind = PlayerErrorKind.TIMEOUT, isPlaying = false)
            }
            scheduleAutoRetry(PlayerErrorKind.TIMEOUT)
        }
    }

    /** Reports a channel with no playable URL without touching the network. */
    private fun failUnplayable(channel: Channel) {
        cancelFirstFrameWatch()
        cancelAutoRetry()
        player?.let { p ->
            p.stop()
            p.clearMediaItems()
        }
        _state.update {
            it.copy(
                channel = channel,
                status = PlaybackStatus.ERROR,
                errorKind = PlayerErrorKind.UNAVAILABLE,
                isPlaying = false,
                streamInfo = null,
                hasVideoFrame = false,
            )
        }
    }

    private fun cancelFirstFrameWatch() {
        firstFrameWatchJob?.cancel()
        firstFrameWatchJob = null
    }

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (BuildConfig.DEBUG) Log.d(PLAYER_LOG_TAG, "state=$playbackState ch=${_state.value.channel?.id}")
            // The first-frame watchdog stays armed through STATE_READY: a stream can report
            // READY while its surface still shows nothing. It is cancelled on the first
            // rendered frame (or on end/error/stop).
            if (playbackState == Player.STATE_ENDED) {
                cancelFirstFrameWatch()
            }
            _state.update { state ->
                when (playbackState) {
                    Player.STATE_BUFFERING -> state.copy(status = PlaybackStatus.BUFFERING)
                    Player.STATE_READY -> state.copy(
                        status = PlaybackStatus.READY,
                        errorKind = null,
                        streamInfo = currentStreamInfo(),
                        autoRetrying = false,
                    )
                    // A live channel that ends is unavailable: never leave it as a silent
                    // black player with no message and no Retry.
                    Player.STATE_ENDED -> state.copy(
                        status = PlaybackStatus.ERROR,
                        errorKind = PlayerErrorKind.UNAVAILABLE,
                        isPlaying = false,
                        hasVideoFrame = false,
                    )
                    // STATE_IDLE alone is not an error: onPlayerError reports failures.
                    else -> state
                }
            }
        }

        override fun onRenderedFirstFrame() {
            firstFrameRendered = true
            autoRetryAttempts = 0
            cancelFirstFrameWatch()
            _state.update { it.copy(hasVideoFrame = true) }
            if (BuildConfig.DEBUG) Log.d(PLAYER_LOG_TAG, "first frame rendered ch=${_state.value.channel?.id}")
        }

        override fun onPlayerError(error: PlaybackException) {
            cancelFirstFrameWatch()
            val kind = PlayerErrorKind.from(error.errorCode)
            if (BuildConfig.DEBUG) {
                Log.d(
                    PLAYER_LOG_TAG,
                    "error code=${error.errorCode} kind=$kind ch=${_state.value.channel?.id} " +
                        "msg=${error.message?.take(200)}",
                )
            }
            cancelAutoRetry()
            _state.update {
                it.copy(status = PlaybackStatus.ERROR, errorKind = kind, isPlaying = false)
            }
            scheduleAutoRetry(kind)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onTracksChanged(tracks: Tracks) {
            _state.update { state ->
                if (state.status == PlaybackStatus.READY) {
                    state.copy(streamInfo = currentStreamInfo())
                } else {
                    state
                }
            }
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            // No-op: playback speed is never changed in Live TV.
        }
    }

    fun play(channel: Channel) {
        cancelAutoRetry()
        autoRetryAttempts = 0
        if (channel.streamUrl.isBlank()) {
            // A CMS channel without a stream URL would prepare an empty URI and sit on a
            // black surface; report "unavailable" at once instead.
            if (BuildConfig.DEBUG) Log.d(PLAYER_LOG_TAG, "play ch=${channel.id} has blank stream URL -> UNAVAILABLE")
            failUnplayable(channel)
            return
        }
        val p = ensurePlayer()
        val current = _state.value
        if (current.channel?.id == channel.id &&
            current.status in setOf(PlaybackStatus.LOADING, PlaybackStatus.BUFFERING, PlaybackStatus.READY)
        ) {
            return
        }
        if (BuildConfig.DEBUG) Log.d(PLAYER_LOG_TAG, "play ch=${channel.id} url=${channel.streamUrl}")
        _state.update {
            it.copy(
                channel = channel,
                status = PlaybackStatus.LOADING,
                errorKind = null,
                streamInfo = null,
                autoRetrying = false,
                hasVideoFrame = false,
            )
        }
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .build()
        p.setMediaItem(
            MediaItem.Builder()
                .setUri(channel.streamUrl)
                .setMimeType(MimeTypes.APPLICATION_M3U8)
                .build(),
        )
        p.prepare()
        p.playWhenReady = true
        startFirstFrameWatch(channel.id)
    }

    fun togglePlayPause() {
        val p = player ?: return
        if (p.isPlaying) p.pause() else p.play()
    }

    fun pause() {
        player?.pause()
    }

    /**
     * Stops playback at once and clears the media item: audio and video end, buffered
     * network requests are dropped and the surface goes black. Used whenever the user
     * leaves the Live screen (tab change, Back), so nothing ever keeps streaming in the
     * background. The shared player instance stays alive for a fast restart.
     */
    fun stop() {
        cancelAutoRetry()
        cancelFirstFrameWatch()
        firstFrameRendered = false
        autoRetryAttempts = 0
        val p = player ?: run {
            _state.value = PlayerUiState(displayMode = _state.value.displayMode)
            return
        }
        p.stop()
        p.clearMediaItems()
        _state.value = PlayerUiState(displayMode = _state.value.displayMode)
    }

    /** Manual retry after an error. There is no unbounded automatic retry loop. */
    fun retry() {
        cancelAutoRetry()
        autoRetryAttempts = 0
        val channel = _state.value.channel ?: return
        _state.update { it.copy(status = PlaybackStatus.LOADING, errorKind = null, streamInfo = null, autoRetrying = false, hasVideoFrame = false) }
        prepare(channel)
    }

    /**
     * Automatic bounded recovery: transient failures are retried at most
     * [RetryPolicy.maxAutoRetries] times with exponential backoff. Cancelled by
     * [play]/[retry]/[release], and the counter resets on success.
     */
    private fun scheduleAutoRetry(kind: PlayerErrorKind) {
        if (!retryPolicy.shouldAutoRetry(kind, autoRetryAttempts)) return
        autoRetryAttempts++
        val delayMs = retryPolicy.delayMs(autoRetryAttempts - 1)
        val scheduledChannelId = _state.value.channel?.id
        autoRetryJob = scope.launch {
            delay(delayMs)
            // Re-check at fire time: the user may have switched channels or left.
            val state = _state.value
            if (state.status != PlaybackStatus.ERROR) return@launch
            if (state.channel?.id != scheduledChannelId) return@launch
            if (player == null) return@launch
            _state.update {
                it.copy(
                    status = PlaybackStatus.LOADING,
                    errorKind = null,
                    streamInfo = null,
                    autoRetrying = true,
                    hasVideoFrame = false,
                )
            }
            state.channel?.let { prepare(it) }
        }
    }

    private fun cancelAutoRetry() {
        autoRetryJob?.cancel()
        autoRetryJob = null
        _state.update { if (it.autoRetrying) it.copy(autoRetrying = false) else it }
    }

    private fun prepare(channel: Channel) {
        if (channel.streamUrl.isBlank()) {
            if (BuildConfig.DEBUG) Log.d(PLAYER_LOG_TAG, "prepare ch=${channel.id} has blank stream URL -> UNAVAILABLE")
            failUnplayable(channel)
            return
        }
        val p = ensurePlayer()
        if (BuildConfig.DEBUG) Log.d(PLAYER_LOG_TAG, "prepare ch=${channel.id} url=${channel.streamUrl}")
        p.setMediaItem(
            MediaItem.Builder()
                .setUri(channel.streamUrl)
                .setMimeType(MimeTypes.APPLICATION_M3U8)
                .build(),
        )
        p.prepare()
        p.playWhenReady = true
        startFirstFrameWatch(channel.id)
    }

    fun setDisplayMode(mode: DisplayMode) {
        _state.update { it.copy(displayMode = mode) }
    }

    fun nextDisplayMode(): DisplayMode {
        val next = when (_state.value.displayMode) {
            DisplayMode.FIT -> DisplayMode.FILL
            DisplayMode.FILL -> DisplayMode.ZOOM
            DisplayMode.ZOOM -> DisplayMode.FIT
        }
        setDisplayMode(next)
        return next
    }

    /**
     * Selectable tracks (audio / subtitle / video quality) built from what the player
     * actually reports. Returns an empty list when nothing is selectable.
     */
    fun trackOptions(): List<TrackOption> {
        val p = player ?: return emptyList()
        val options = mutableListOf<TrackOption>()
        p.currentTracks.groups.forEach { group ->
            val type = group.type
            if (type != C.TRACK_TYPE_VIDEO && type != C.TRACK_TYPE_AUDIO && type != C.TRACK_TYPE_TEXT) {
                return@forEach
            }
            for (index in 0 until group.length) {
                if (!group.isTrackSupported(index)) continue
                val format = group.getTrackFormat(index)
                val name = when (type) {
                    C.TRACK_TYPE_VIDEO -> format.height.takeIf { it > 0 }?.let { "${it}p" }
                        ?: format.codecs ?: "Video ${index + 1}"
                    C.TRACK_TYPE_AUDIO -> format.label ?: format.language ?: "Audio ${index + 1}"
                    else -> format.language ?: format.label ?: "Text ${index + 1}"
                }
                options += TrackOption(
                    trackType = type,
                    id = "$type-$index",
                    name = name,
                    isSelected = group.isTrackSelected(index),
                    group = group,
                    trackIndex = index,
                )
            }
        }
        return options
    }

    fun selectTrackOverride(option: TrackOption) {
        val group = option.group ?: return
        val p = ensurePlayer()
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
    }

    fun clearTrackOverrides(type: Int) {
        val p = player ?: return
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(type)
            .build()
    }

    fun isPlayerCreated(): Boolean = player != null

    /** Release everything. Called when the app is finishing or the memory is reclaimed. */
    fun release() {
        cancelAutoRetry()
        cancelFirstFrameWatch()
        scope.launch {
            withContext(Dispatchers.Main) {
                player?.release()
                player = null
                _playerFlow.value = null
                _state.value = PlayerUiState()
            }
        }
    }

    private fun ensurePlayer(): ExoPlayer {
        player?.let { return it }
        val p = ExoPlayer.Builder(appContext)
            .setLoadControl(
                androidx.media3.exoplayer.DefaultLoadControl.Builder()
                    .setBufferDurationsMs(30_000, 60_000, 1_500, 3_000)
                    .build(),
            )
            .build()
        p.addListener(listener)
        player = p
        _playerFlow.value = p
        return p
    }

    private fun currentStreamInfo(): StreamInfo? {
        val p = player ?: return null
        val video = p.videoFormat
        val audio = p.audioFormat
        if (video == null && audio == null) return null
        return StreamInfo(
            videoWidth = video?.width?.takeIf { it > 0 },
            videoHeight = video?.height?.takeIf { it > 0 },
            fps = video?.frameRate?.takeIf { it > 0f },
            videoCodec = video?.codecs,
            audioCodec = audio?.codecs ?: audio?.sampleMimeType,
            audioLanguage = audio?.language,
        )
    }
}
