package co.cloudtv.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.cloudtv.app.data.local.AppLanguage
import co.cloudtv.app.data.local.ThemeMode
import co.cloudtv.app.player.FullscreenPlayerActivity
import co.cloudtv.app.ui.CloudRoot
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

        setContent {
            val language by container.appearance.language.collectAsStateWithLifecycle()
            val themeMode by container.appearance.themeMode.collectAsStateWithLifecycle()
            val dark = when (qaTheme) {
                Qa.THEME_LIGHT -> false
                Qa.THEME_DARK -> true
                else -> themeMode == ThemeMode.DARK
            }
            CloudTheme(
                language = qaLanguage ?: language,
                dark = dark,
            ) {
                CloudRoot(
                    container = container,
                    qaScreen = if (BuildConfig.DEBUG) intent.getStringExtra(Qa.EXTRA_SCREEN) else null,
                    qaChannelId = if (BuildConfig.DEBUG) intent.getStringExtra(Qa.EXTRA_CHANNEL) else null,
                )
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
