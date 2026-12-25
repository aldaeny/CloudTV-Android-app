package co.cloudtv.app

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import co.cloudtv.app.data.LocalStore
import co.cloudtv.app.data.QaFixture
import co.cloudtv.app.ui.AppViewModel
import co.cloudtv.app.ui.CloudTvRoot
import co.cloudtv.app.ui.theme.CloudTvTheme
import co.cloudtv.app.ui.theme.LocalIsTv
import co.cloudtv.app.ui.theme.isDark
import co.cloudtv.app.util.LocaleManager

class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels {
        object : androidx.lifecycle.ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                return AppViewModel((application as CloudTvApp).container) as T
            }
        }
    }

    private var isTv = false

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleManager.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as CloudTvApp).container

        if (BuildConfig.DEBUG) {
            val forcedLocale = intent?.getStringExtra(EXTRA_FORCE_LOCALE)
            if (forcedLocale == LocalStore.LANGUAGE_ENGLISH || forcedLocale == LocalStore.LANGUAGE_ARABIC) {
                if (LocalStore.savedLanguage(this) != forcedLocale) {
                    container.localStore.setLanguage(forcedLocale)
                    recreate()
                    return
                }
            }
            if (intent?.getBooleanExtra(EXTRA_QA_SEED, false) == true) {
                container.repository.applyQaCatalog(QaFixture.catalog())
                container.localStore.seedFavoritesForQa(QaFixture.favoriteIds)
            }
        }

        isTv = detectTvMode()
        if (isTv) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        handleIntentExtras(intent)

        val initialRoute = if (BuildConfig.DEBUG) intent?.getStringExtra(EXTRA_QA_SCREEN) else null

        setContent {
            val state by viewModel.state.collectAsState()
            val dark = state.settings.theme.isDark()
            LaunchedEffect(dark) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
            }
            CloudTvTheme(darkTheme = dark) {
                CompositionLocalProvider(LocalIsTv provides isTv) {
                    CloudTvRoot(
                        viewModel = viewModel,
                        onRecreateForLanguage = { recreate() },
                        initialRoute = initialRoute,
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntentExtras(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshNotificationPermissionState()
    }

    private fun handleIntentExtras(intent: Intent?) {
        val channelId = intent?.getStringExtra(EXTRA_OPEN_CHANNEL_ID)
        if (!channelId.isNullOrBlank()) {
            viewModel.requestOpenChannel(channelId)
        }
    }

    private fun detectTvMode(): Boolean {
        if (BuildConfig.DEBUG && intent?.getBooleanExtra(EXTRA_FORCE_TV, false) == true) return true
        val uiMode = resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
        return packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
            packageManager.hasSystemFeature(PackageManager.FEATURE_TELEVISION) ||
            uiMode == Configuration.UI_MODE_TYPE_TELEVISION
    }

    companion object {
        const val EXTRA_OPEN_CHANNEL_ID = "co.cloudtv.app.extra.OPEN_CHANNEL_ID"
        const val EXTRA_QA_SEED = "co.cloudtv.app.extra.QA_SEED"
        const val EXTRA_QA_SCREEN = "co.cloudtv.app.extra.QA_SCREEN"
        const val EXTRA_FORCE_LOCALE = "co.cloudtv.app.extra.FORCE_LOCALE"
        const val EXTRA_FORCE_TV = "co.cloudtv.app.extra.FORCE_TV"
    }
}
