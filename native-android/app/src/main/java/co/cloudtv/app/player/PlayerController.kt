package co.cloudtv.app.player

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import co.cloudtv.app.data.Channel
import co.cloudtv.app.util.NetworkMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.Locale

/**
 * Owns the one and only ExoPlayer instance for the player screen.
 *
 * Lifecycle contract:
 *  - Channel switching calls stop(), clearMediaItems() and then prepares the new item on the same
 *    player, so there is never more than one active media request or audio renderer.
 *  - releasePlayer() stops audio, clears media items and releases the player.
 *  - The screen calls release() when it leaves composition (Back, tab change, navigation).
 *  - Backgrounding pauses and releases playback; returning recreates playback for the same channel.
 *  - No service or PiP playback is used, so nothing can keep streaming off-screen.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class PlayerController(
    context: Context,
    private val networkMonitor: NetworkMonitor,
    private val refreshChannel: suspend (String) -> Channel?,
    initialResizeMode: ResizeMode = ResizeMode.FIT,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var player: ExoPlayer? = null
    private var listenerAttached: Player.Listener? = null
    private var currentChannel: Channel? = null
    private var released = false
    private var backgroundSuspended = false
    private var resumeWithPlayWhenReady = true
    private var retryJob: Job? = null
    private var bufferWatchJob: Job? = null

    private val _state = MutableStateFlow<PlayerUiState?>(null)
    val state: StateFlow<PlayerUiState?> = _state.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    _state.update {
                        it?.copy(isBuffering = true, isSlowBuffering = false, error = null)
                    }
                    startBufferWatch()
                }

                Player.STATE_READY -> {
                    bufferWatchJob?.cancel()
                    val isLive = player?.isCurrentMediaItemLive == true ||
                        currentChannel?.streamUrl?.contains(".m3u8", ignoreCase = true) == true
                    _state.update {
                        it?.copy(
                            isBuffering = false,
                            isSlowBuffering = false,
                            error = null,
                            isLive = isLive,
                        )
                    }
                }

                Player.STATE_ENDED -> {
                    bufferWatchJob?.cancel()
                    _state.update {
                        it?.copy(
                            isBuffering = false,
                            isSlowBuffering = false,
                            isPlaying = false,
                            error = PlaybackError.Ended,
                        )
                    }
                }

                Player.STATE_IDLE -> Unit
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { state ->
                state?.copy(
                    isPlaying = isPlaying,
                    isBuffering = if (isPlaying) false else state.isBuffering,
                )
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            updateTracks(tracks)
        }

        override fun onPlayerError(error: PlaybackException) {
            handlePlayerError(error)
        }
    }

    init {
        scope.launch {
            networkMonitor.isOnline.collect { online ->
                _state.update { it?.copy(isOffline = !online) }
                if (online) {
                    val current = _state.value
                    if (current?.error == PlaybackError.Offline) {
                        if (current.retryAttempt < current.maxAutoRetries) {
                            retryInternal(auto = true)
                        } else {
                            // Automatic attempts are exhausted; report a connection failure so
                            // the manual Retry button is shown instead of a stale offline message.
                            _state.update { it?.copy(error = PlaybackError.Network) }
                        }
                    }
                }
            }
        }
    }

    fun playChannel(channel: Channel) {
        if (released) return
        if (!channel.isPlayable || channel.streamUrl.isNullOrBlank()) {
            currentChannel = channel
            _state.value = PlayerUiState(
                channel = channel,
                resizeMode = _state.value?.resizeMode ?: ResizeMode.FIT,
                isBuffering = false,
                isPlaying = false,
                error = PlaybackError.Unavailable,
            )
            return
        }
        val existing = _state.value
        if (existing != null &&
            existing.channel.id == channel.id &&
            existing.channel.streamUrl == channel.streamUrl &&
            existing.error == null &&
            player != null
        ) {
            return
        }
        retryJob?.cancel()
        currentChannel = channel
        resumeWithPlayWhenReady = true
        backgroundSuspended = false
        _state.value = PlayerUiState(
            channel = channel,
            resizeMode = existing?.resizeMode ?: ResizeMode.FIT,
            isOffline = !networkMonitor.isOnline.value,
        )
        if (!networkMonitor.isOnline.value) {
            _state.update {
                it?.copy(
                    isBuffering = false,
                    error = PlaybackError.Offline,
                )
            }
            return
        }
        prepareAndPlay(channel, playWhenReady = true)
    }

    fun switchChannel(channel: Channel) {
        playChannel(channel)
    }

    fun togglePlayPause() {
        val currentState = _state.value ?: return
        if (currentState.error != null) {
            manualRetry()
            return
        }
        val p = player
        if (p == null) {
            manualRetry()
            return
        }
        if (p.isPlaying) {
            p.pause()
        } else if (p.playbackState == Player.STATE_ENDED) {
            manualRetry()
        } else {
            p.play()
        }
    }

    fun pause() {
        player?.pause()
    }

    fun play() {
        val p = player ?: return
        if (_state.value?.error == null) p.play()
    }

    fun seekToLiveEdge() {
        val p = player ?: return
        if (_state.value?.isLive != true) return
        if (p.playbackState == Player.STATE_READY || p.playbackState == Player.STATE_BUFFERING) {
            p.seekToDefaultPosition()
            p.playWhenReady = true
        } else {
            manualRetry()
        }
    }

    fun toggleResizeMode() {
        _state.update {
            it?.copy(
                resizeMode = if (it.resizeMode == ResizeMode.FIT) ResizeMode.FILL else ResizeMode.FIT,
            )
        }
    }

    fun manualRetry() {
        retryJob?.cancel()
        val current = _state.value ?: return
        if (!networkMonitor.isOnline.value) {
            _state.update {
                it?.copy(
                    isBuffering = false,
                    error = PlaybackError.Offline,
                    retryAttempt = 0,
                )
            }
            return
        }
        _state.update {
            it?.copy(
                error = null,
                isBuffering = true,
                isSlowBuffering = false,
                retryAttempt = 0,
            )
        }
        retryJob = scope.launch {
            val channel = currentChannel ?: return@launch
            val fresh = runCatching { refreshChannel(channel.id) }.getOrNull()
            if (_state.value?.error != null) return@launch
            val target = fresh ?: channel
            currentChannel = target
            _state.update { it?.copy(channel = target) }
            prepareAndPlay(target, playWhenReady = true)
        }
    }

    fun selectQuality(option: QualityOption) {
        val p = player ?: return
        val builder = p.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
        if (option.id != QualityOption.AUTO_ID) {
            val groupIndex = option.groupIndex ?: return
            val trackIndex = option.trackIndex ?: return
            val tracks = p.currentTracks
            if (groupIndex !in tracks.groups.indices) return
            val group = tracks.groups[groupIndex]
            builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, trackIndex))
        }
        p.trackSelectionParameters = builder.build()
        _state.update { it?.copy(selectedQualityId = option.id) }
    }

    fun selectAudioTrack(option: AudioTrackOption?) {
        val p = player ?: return
        val builder = p.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
        if (option != null) {
            val tracks = p.currentTracks
            if (option.groupIndex !in tracks.groups.indices) return
            val group = tracks.groups[option.groupIndex]
            builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
        }
        p.trackSelectionParameters = builder.build()
        _state.update { it?.copy(selectedAudioId = option?.id) }
    }

    fun selectTextTrack(option: TextTrackOption?) {
        val p = player ?: return
        val builder = p.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        if (option == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            val tracks = p.currentTracks
            if (option.groupIndex !in tracks.groups.indices) return
            val group = tracks.groups[option.groupIndex]
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
        }
        p.trackSelectionParameters = builder.build()
        _state.update { it?.copy(selectedTextId = option?.id) }
    }

    /** Called by the screen when the app goes to the background. Stops and releases playback. */
    fun suspendForBackground() {
        if (released || backgroundSuspended) return
        backgroundSuspended = true
        resumeWithPlayWhenReady = _state.value?.let { it.isPlaying || it.isBuffering || it.error == null } ?: true
        retryJob?.cancel()
        bufferWatchJob?.cancel()
        releasePlayerOnly()
        _state.update {
            it?.copy(
                isPlaying = false,
                isBuffering = false,
                isSlowBuffering = false,
                error = null,
                isSuspended = true,
            )
        }
    }

    /** Called when the player screen returns to the foreground. Creates a fresh player. */
    fun resumeFromBackground() {
        if (released || !backgroundSuspended) return
        backgroundSuspended = false
        _state.update { it?.copy(isSuspended = false) }
        val channel = currentChannel ?: return
        if (!networkMonitor.isOnline.value) {
            _state.update {
                it?.copy(isBuffering = false, error = PlaybackError.Offline, retryAttempt = 0)
            }
            return
        }
        retryJob?.cancel()
        _state.update {
            it?.copy(
                error = null,
                isBuffering = true,
                isSlowBuffering = false,
                retryAttempt = 0,
                isPlaying = false,
            )
        }
        prepareAndPlay(channel, playWhenReady = resumeWithPlayWhenReady)
    }

    /** Final cleanup on leaving the player screen. No player, media item or network call remains. */
    fun release() {
        if (released) return
        released = true
        backgroundSuspended = true
        retryJob?.cancel()
        bufferWatchJob?.cancel()
        releasePlayerOnly()
        currentChannel = null
        scope.cancel()
    }

    /** Testing hook used by instrumented playback tests to prove a single player instance. */
    fun activePlayerForTesting(): ExoPlayer? = player

    private fun ensurePlayer(): ExoPlayer {
        player?.let { return it }
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        val loadControl = androidx.media3.exoplayer.DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 45_000, 1_500, 3_000)
            .build()
        val newPlayer = ExoPlayer.Builder(appContext)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        newPlayer.addListener(playerListener)
        listenerAttached = playerListener
        player = newPlayer
        return newPlayer
    }

    private fun prepareAndPlay(channel: Channel, playWhenReady: Boolean) {
        val url = channel.streamUrl?.takeIf { it.isNotBlank() } ?: return
        val p = ensurePlayer()
        // Single active playback session: stop the old media request and clear it before loading
        // the new channel on this same ExoPlayer instance.
        p.stop()
        p.clearMediaItems()
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
            .build()
        p.setMediaItem(MediaItem.fromUri(url))
        p.playWhenReady = playWhenReady
        p.prepare()
        _state.update {
            it?.copy(
                channel = channel,
                error = null,
                isBuffering = true,
                isSlowBuffering = false,
                isPlaying = false,
                videoQualities = listOf(QualityOption.Auto),
                selectedQualityId = QualityOption.AUTO_ID,
                audioTracks = emptyList(),
                selectedAudioId = null,
                textTracks = emptyList(),
                selectedTextId = null,
            )
        }
        startBufferWatch()
    }

    private fun handlePlayerError(error: PlaybackException) {
        if (released || backgroundSuspended) return
        bufferWatchJob?.cancel()
        val online = networkMonitor.isOnline.value
        val httpCode = error.httpStatusCodeInCause()
        val mapped = classifyPlaybackError(
            online = online,
            httpAccessError = httpCode != null && httpCode in SESSION_REFRESH_HTTP_CODES,
            ioFailure = error.hasIOExceptionInCause(),
        )
        val current = _state.value ?: return
        _state.update {
            it?.copy(
                error = mapped,
                isBuffering = false,
                isSlowBuffering = false,
                isPlaying = false,
            )
        }
        if (online && current.retryAttempt < current.maxAutoRetries) {
            retryInternal(auto = true, overrideError = mapped)
        }
    }

    private fun retryInternal(auto: Boolean, overrideError: PlaybackError? = null) {
        if (released || backgroundSuspended) return
        if (!networkMonitor.isOnline.value) {
            _state.update {
                it?.copy(
                    error = PlaybackError.Offline,
                    isBuffering = false,
                    isPlaying = false,
                )
            }
            return
        }
        val current = _state.value ?: return
        val nextAttempt = if (auto) current.retryAttempt + 1 else 0
        if (auto && nextAttempt > current.maxAutoRetries) {
            _state.update { state ->
                state?.let { copyState -> copyState.copy(error = overrideError ?: copyState.error) }
            }
            return
        }
        retryJob?.cancel()
        _state.update {
            it?.copy(
                error = null,
                isBuffering = true,
                isSlowBuffering = false,
                retryAttempt = nextAttempt,
            )
        }
        retryJob = scope.launch {
            delay(if (nextAttempt <= 1) 1_200L else 2_500L)
            if (released || backgroundSuspended) return@launch
            if (!networkMonitor.isOnline.value) {
                _state.update {
                    it?.copy(
                        error = PlaybackError.Offline,
                        isBuffering = false,
                        isPlaying = false,
                    )
                }
                return@launch
            }
            val channel = currentChannel ?: return@launch
            // No dedicated session endpoint exists in the CLOUDTV backend. Re-read the verified
            // channels endpoint to pick up a refreshed stream URL before retrying.
            val fresh = runCatching { refreshChannel(channel.id) }.getOrNull()
            if (released || backgroundSuspended) return@launch
            val target = fresh ?: channel
            currentChannel = target
            _state.update { it?.copy(channel = target) }
            prepareAndPlay(target, playWhenReady = true)
        }
    }

    private fun updateTracks(tracks: Tracks) {
        val qualities = mutableListOf(QualityOption.Auto)
        val audio = mutableListOf<AudioTrackOption>()
        val text = mutableListOf<TextTrackOption>()
        var selectedAudioId: String? = null
        var selectedTextId: String? = null

        tracks.groups.forEachIndexed { groupIndex, group ->
            when (group.type) {
                C.TRACK_TYPE_VIDEO -> {
                    val seenLabels = qualities.map { it.label }.toMutableSet()
                    for (trackIndex in 0 until group.length) {
                        val format = group.getTrackFormat(trackIndex)
                        val label = qualityLabel(format.height, format.bitrate) ?: continue
                        if (!seenLabels.add(label)) continue
                        qualities.add(
                            QualityOption(
                                id = "v:$groupIndex:$trackIndex",
                                label = label,
                                groupIndex = groupIndex,
                                trackIndex = trackIndex,
                                height = format.height.coerceAtLeast(0),
                                bitrate = format.bitrate.coerceAtLeast(0),
                            ),
                        )
                    }
                }

                C.TRACK_TYPE_AUDIO -> {
                    val seenLabels = audio.map { it.label }.toMutableSet()
                    for (trackIndex in 0 until group.length) {
                        val format = group.getTrackFormat(trackIndex)
                        val label = trackLabel(format.label, format.language, trackIndex, audio.size)
                        if (!seenLabels.add(label)) continue
                        val id = "a:$groupIndex:$trackIndex"
                        audio.add(AudioTrackOption(id, label, groupIndex, trackIndex))
                        if (group.isTrackSelected(trackIndex)) selectedAudioId = id
                    }
                }

                C.TRACK_TYPE_TEXT -> {
                    val seenLabels = text.map { it.label }.toMutableSet()
                    for (trackIndex in 0 until group.length) {
                        val format = group.getTrackFormat(trackIndex)
                        val label = trackLabel(format.label, format.language, trackIndex, text.size)
                        if (!seenLabels.add(label)) continue
                        val id = "t:$groupIndex:$trackIndex"
                        text.add(TextTrackOption(id, label, groupIndex, trackIndex))
                        if (group.isTrackSelected(trackIndex)) selectedTextId = id
                    }
                }
            }
        }

        val sortedQualities = listOf(QualityOption.Auto) + qualities
            .drop(1)
            .sortedWith(compareByDescending<QualityOption> { it.height }.thenByDescending { it.bitrate })

        _state.update { state ->
            if (state == null) return@update null
            val qualityId = if (state.selectedQualityId == QualityOption.AUTO_ID) {
                QualityOption.AUTO_ID
            } else {
                val stillExists = sortedQualities.any { it.id == state.selectedQualityId }
                if (stillExists) state.selectedQualityId else QualityOption.AUTO_ID
            }
            state.copy(
                videoQualities = sortedQualities,
                selectedQualityId = qualityId,
                audioTracks = audio,
                selectedAudioId = selectedAudioId,
                textTracks = text,
                selectedTextId = selectedTextId,
            )
        }
    }

    private fun qualityLabel(height: Int, bitrate: Int): String? = when {
        height >= 4320 -> "8K"
        height >= 2160 -> "4K"
        height >= 1440 -> "1440p"
        height >= 1080 -> "1080p"
        height >= 720 -> "720p"
        height >= 576 -> "576p"
        height >= 480 -> "480p"
        height >= 360 -> "360p"
        height > 0 -> "${height}p"
        bitrate > 0 -> "${bitrate / 1000} kbps"
        else -> null
    }

    private fun trackLabel(label: String?, language: String?, trackIndex: Int, existingCount: Int): String {
        val explicit = label?.trim()?.takeIf { it.isNotEmpty() }
        if (explicit != null) return explicit
        val lang = language?.trim()?.takeIf { it.isNotEmpty() && !it.equals("und", ignoreCase = true) }
        if (lang != null) {
            val display = Locale.forLanguageTag(lang).getDisplayLanguage(Locale.getDefault())
            if (display.isNotBlank() && !display.equals(lang, ignoreCase = true)) return display
            return lang.uppercase(Locale.ROOT)
        }
        return "#${existingCount + 1}"
    }

    private fun startBufferWatch() {
        bufferWatchJob?.cancel()
        bufferWatchJob = scope.launch {
            delay(SLOW_BUFFER_THRESHOLD_MS)
            _state.update {
                if (it != null && it.isBuffering && it.error == null) {
                    it.copy(isSlowBuffering = true)
                } else {
                    it
                }
            }
        }
    }

    private fun releasePlayerOnly() {
        val p = player ?: return
        listenerAttached?.let { p.removeListener(it) }
        listenerAttached = null
        p.stop()
        p.clearMediaItems()
        p.release()
        player = null
    }

    private fun PlaybackException.httpStatusCodeInCause(): Int? {
        var cause: Throwable? = this
        while (cause != null) {
            if (cause is HttpDataSource.InvalidResponseCodeException) return cause.responseCode
            cause = cause.cause
        }
        return null
    }

    private fun PlaybackException.hasIOExceptionInCause(): Boolean {
        var cause: Throwable? = this
        while (cause != null) {
            if (cause is IOException) return true
            cause = cause.cause
        }
        return false
    }

    companion object {
        const val MAX_AUTO_RETRIES = 2
        const val SLOW_BUFFER_THRESHOLD_MS = 9_000L
        private val SESSION_REFRESH_HTTP_CODES = setOf(401, 403, 404, 410)
    }
}
