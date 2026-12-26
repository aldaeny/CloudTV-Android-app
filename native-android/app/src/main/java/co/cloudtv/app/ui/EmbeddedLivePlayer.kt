@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package co.cloudtv.app.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import co.cloudtv.app.R
import co.cloudtv.app.data.Channel
import co.cloudtv.app.ui.theme.AppText
import co.cloudtv.app.ui.theme.CloudTvOutline
import co.cloudtv.app.ui.theme.CloudTvRed
import co.cloudtv.app.ui.theme.CloudTvSurface

/**
 * The embedded live player of the channel screen. Exactly one ExoPlayer session is active at
 * a time: the decoder is created for the selected channel, released when the screen pauses
 * (fullscreen player, background) and recreated on resume, so the embedded player and
 * [co.cloudtv.app.player.PlayerActivity] never hold two live sessions together.
 */
@Composable
fun EmbeddedLivePlayer(
    channel: Channel?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var player by remember { mutableStateOf<ExoPlayer?>(null) }
    var buffering by remember { mutableStateOf(true) }
    var unavailable by remember { mutableStateOf(channel?.isPlayable == false) }
    val latestChannel by rememberUpdatedState(channel)

    val controller = remember {
        EmbeddedController(
            context = context,
            onBufferingChanged = { buffering = it },
            onUnavailable = { unavailable = it },
            onPlayerChanged = { player = it },
        )
    }

    LaunchedEffect(channel?.id, channel?.streamUrl) {
        controller.start(channel)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> controller.releasePlayer()
                Lifecycle.Event.ON_RESUME -> controller.start(latestChannel)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.dispose()
        }
    }

    Box(
        modifier = modifier
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black)
            .border(1.dp, CloudTvOutline, RoundedCornerShape(16.dp)),
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    useController = false
                    keepScreenOn = true
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                }
            },
            update = { view ->
                if (view.player !== player) view.player = player
                view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            },
        )
        if (unavailable) {
            UnavailableOverlay()
        } else if (buffering) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 3.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(36.dp),
            )
        }
    }
}

@Composable
private fun UnavailableOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.channel_unavailable),
            style = AppText.rowTitle,
            color = CloudTvRed,
            textAlign = TextAlign.Center,
        )
    }
}

private class EmbeddedController(
    context: Context,
    private val onBufferingChanged: (Boolean) -> Unit,
    private val onUnavailable: (Boolean) -> Unit,
    private val onPlayerChanged: (ExoPlayer?) -> Unit,
) {
    private val appContext = context.applicationContext
    var player: ExoPlayer? = null
        private set
    private var currentUrl: String? = null

    fun start(channel: Channel?) {
        val playable = channel != null && channel.isPlayable && !channel.streamUrl.isNullOrBlank()
        onUnavailable(!playable)
        if (!playable) {
            releasePlayer()
            onBufferingChanged(false)
            return
        }
        onBufferingChanged(true)
        val active = ensurePlayer()
        val url = channel!!.streamUrl!!
        if (url != currentUrl) {
            active.stop()
            active.clearMediaItems()
            val item = MediaItem.Builder()
                .setUri(url)
                .setMimeType(MimeTypes.APPLICATION_M3U8)
                .build()
            active.setMediaItem(item)
            active.prepare()
            currentUrl = url
        }
        active.playWhenReady = true
    }

    private fun ensurePlayer(): ExoPlayer {
        player?.let { return it }
        val created = ExoPlayer.Builder(appContext).build()
        created.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                onBufferingChanged(playbackState == Player.STATE_BUFFERING)
            }
        })
        player = created
        onPlayerChanged(created)
        return created
    }

    fun releasePlayer() {
        val existing = player ?: return
        existing.stop()
        existing.release()
        player = null
        currentUrl = null
        onPlayerChanged(null)
    }

    fun dispose() {
        releasePlayer()
    }
}
