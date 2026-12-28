package co.cloudtv.app.player

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import co.cloudtv.app.AppContainer
import co.cloudtv.app.BuildConfig
import co.cloudtv.app.CloudtvApplication
import co.cloudtv.app.data.source.ChannelsCatalog
import co.cloudtv.app.ui.player.FullscreenPlayerContent
import co.cloudtv.app.ui.theme.CloudTheme
import co.cloudtv.app.ui.theme.CloudMotion
import kotlinx.coroutines.launch

/**
 * The fullscreen player (reference image 1): landscape, immersive, pure black around a
 * video that keeps its true aspect, custom Compose controls, shared ExoPlayer.
 */
class FullscreenPlayerActivity : ComponentActivity() {

    private lateinit var container: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container = (application as CloudtvApplication).container
        isActive = true

        // Immersive fullscreen.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        val channelId = intent.getStringExtra(EXTRA_CHANNEL)
            ?: container.lastWatched.channelId.value
            ?: ChannelsCatalog.channels.firstOrNull()?.id
        val freezeControls = BuildConfig.DEBUG && intent.getBooleanExtra(EXTRA_FREEZE, false)

        channelId?.let { id ->
            ChannelsCatalog.channelById(id)?.let { container.playerManager.play(it) }
        }

        setContent {
            val language by container.appearance.language.collectAsStateWithLifecycle()
            // The player chrome is always dark (it sits over video), in both app themes.
            CloudTheme(language = language, dark = true) {
                FullscreenPlayerContent(
                    manager = container.playerManager,
                    onExit = { finish() },
                    freezeControls = freezeControls,
                    autoHideMs = CloudMotion.CONTROLS_AUTO_HIDE_MS,
                    // The display mode chosen in the player persists, like Settings does.
                    onDisplayModeChanged = { mode ->
                        lifecycleScope.launch { container.prefs.setDisplayMode(mode) }
                    },
                )
            }
        }
    }

    // Remote media keys and hardware media buttons.
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            -> {
                container.playerManager.togglePlayPause()
                return true
            }
            KeyEvent.KEYCODE_MEDIA_NEXT -> {
                currentChannelId()?.let { container.playerManager.play(ChannelsCatalog.nextChannel(it)) }
                return true
            }
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                currentChannelId()?.let { container.playerManager.play(ChannelsCatalog.previousChannel(it)) }
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun currentChannelId(): String? = container.playerManager.state.value.channel?.id

    override fun onStop() {
        super.onStop()
        // Backgrounding the app from the player never leaves audio running.
        if (!isFinishing && !isChangingConfigurations) {
            container.playerManager.pause()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        isActive = false
    }

    companion object {
        private const val EXTRA_CHANNEL = "co.cloudtv.app.player.CHANNEL_ID"
        private const val EXTRA_FREEZE = "co.cloudtv.app.player.FREEZE_CONTROLS"

        @Volatile
        var isActive: Boolean = false
            private set

        fun intent(context: Context, channelId: String, freezeControls: Boolean = false): Intent =
            Intent(context, FullscreenPlayerActivity::class.java)
                .putExtra(EXTRA_CHANNEL, channelId)
                .putExtra(EXTRA_FREEZE, freezeControls)
    }
}
