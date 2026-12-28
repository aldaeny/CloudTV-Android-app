package co.cloudtv.app.ui.components

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import co.cloudtv.app.player.DisplayMode
import co.cloudtv.app.player.PlayerManager
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudShapes

/**
 * The shared video surface. Both the embedded player (reference image 3) and the
 * fullscreen player (reference image 1) bind to the single app-wide ExoPlayer through
 * [PlayerManager.playerFlow]. Aspect is always preserved: proportional ZOOM is the
 * default and persisted choice, and it can be changed in Settings (FIT / FILL / ZOOM).
 */
@OptIn(UnstableApi::class)
@Composable
fun CloudPlayerSurface(
    manager: PlayerManager,
    displayMode: DisplayMode,
    modifier: Modifier = Modifier,
    shape: Shape = CloudShapes.player,
    borderWidth: Dp = 1.dp,
) {
    val player by manager.playerFlow.collectAsStateWithLifecycle()
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color.Black)
            .border(borderWidth, CloudColors.BorderSoft, shape),
    ) {
        AndroidView(
            factory = { context ->
                PlayerView(context).apply {
                    useController = false
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                }
            },
            update = { view ->
                view.player = player
                view.resizeMode = when (displayMode) {
                    DisplayMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    DisplayMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    DisplayMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                }
                view.keepScreenOn = true
            },
            modifier = Modifier.matchParentSize(),
        )
    }
}
