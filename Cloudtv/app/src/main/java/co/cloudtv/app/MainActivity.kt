package co.cloudtv.app

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import co.cloudtv.app.player.FullscreenPlayerActivity
import co.cloudtv.app.ui.CloudRoot
import co.cloudtv.app.ui.theme.CloudTheme
import co.cloudtv.app.util.Qa
import java.util.Locale

class MainActivity : ComponentActivity() {

    private lateinit var container: AppContainer

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container = (application as CloudtvApplication).container

        // Debug-only QA locale override for the screenshot pipeline.
        if (BuildConfig.DEBUG) {
            intent.getStringExtra(Qa.EXTRA_LOCALE)?.let { language ->
                val locale = if (language == "ar") Locale("ar") else Locale("en")
                Locale.setDefault(locale)
                val config = Configuration(resources.configuration)
                config.setLocale(locale)
                val context = createConfigurationContext(config)
                resources.updateConfiguration(context.resources.configuration, resources.displayMetrics)
            }
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)

        setContent {
            CloudTheme {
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
