package co.cloudtv.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.cloudtv.app.data.local.AppLanguage
import co.cloudtv.app.data.local.ThemeMode
import co.cloudtv.app.player.FullscreenPlayerActivity
import co.cloudtv.app.ui.CloudRoot
import co.cloudtv.app.ui.intro.CloudIntroScreen
import co.cloudtv.app.ui.theme.CloudTheme
import co.cloudtv.app.util.Qa

class MainActivity : ComponentActivity() {

    private lateinit var container: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container = (application as CloudtvApplication).container

        WindowCompat.setDecorFitsSystemWindows(window, false)

        // Debug-only QA language override for the screenshot pipeline.
        val qaLanguage = if (BuildConfig.DEBUG) {
            AppLanguage.fromTag(intent.getStringExtra(Qa.EXTRA_LOCALE))
        } else {
            null
        }
        // Debug-only QA theme override so the light theme can be captured too.
        val qaTheme = if (BuildConfig.DEBUG) intent.getStringExtra(Qa.EXTRA_THEME) else null
        // Debug-only QA screen override. When it is set the launch intro is skipped so the
        // screenshot pipeline lands directly on the requested screen.
        val qaScreen = if (BuildConfig.DEBUG) intent.getStringExtra(Qa.EXTRA_SCREEN) else null
        val qaChannelId = if (BuildConfig.DEBUG) intent.getStringExtra(Qa.EXTRA_CHANNEL) else null
        val qaIntro = if (BuildConfig.DEBUG) {
            intent.getStringExtra(Qa.EXTRA_INTRO)?.toFloatOrNull()
        } else {
            null
        }

        setContent {
            val language by container.appearance.language.collectAsStateWithLifecycle()
            val themeMode by container.appearance.themeMode.collectAsStateWithLifecycle()
            val dark = when (qaTheme) {
                Qa.THEME_LIGHT -> false
                Qa.THEME_DARK -> true
                else -> themeMode == ThemeMode.DARK
            }
            // The intro plays on every normal launch and its final fade reveals the app,
            // which is composed once the intro is gone so nothing runs behind it.
            var showIntro by remember { mutableStateOf(qaScreen == null) }
            Box(Modifier.fillMaxSize()) {
                if (showIntro) {
                    CloudTheme(
                        language = qaLanguage ?: language,
                        dark = true,
                    ) {
                        CloudIntroScreen(
                            onFinished = { showIntro = false },
                            freezeProgress = qaIntro,
                        )
                    }
                } else {
                    CloudTheme(
                        language = qaLanguage ?: language,
                        dark = dark,
                    ) {
                        CloudRoot(
                            container = container,
                            qaScreen = qaScreen,
                            qaChannelId = qaChannelId,
                        )
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Never keep audio alive after the app leaves the foreground. Opening the
        // fullscreen activity also stops this activity, so that case is excluded.
        if (!FullscreenPlayerActivity.isActive) {
            container.playerManager.pause()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            container.playerManager.release()
        }
    }
}
