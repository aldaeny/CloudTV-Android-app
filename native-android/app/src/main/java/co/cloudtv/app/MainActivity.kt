package co.cloudtv.app

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import co.cloudtv.app.data.LocalStore
import co.cloudtv.app.ui.AppTab
import co.cloudtv.app.ui.CloudTvRoot
import co.cloudtv.app.ui.theme.CloudTvTheme
import co.cloudtv.app.ui.theme.LocalIsTv
import co.cloudtv.app.util.LocaleManager
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val pendingChannelId = MutableStateFlow<String?>(null)
    private var immersiveEnabled = true
    private var insetsController: WindowInsetsControllerCompat? = null

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleManager.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (BuildConfig.DEBUG) {
            val forcedLocale = intent?.getStringExtra(EXTRA_FORCE_LOCALE)
            if (forcedLocale == LocalStore.LANGUAGE_ENGLISH || forcedLocale == LocalStore.LANGUAGE_ARABIC) {
                val saved = LocalStore.savedLanguage(this)
                if (saved != forcedLocale) {
                    getSharedPreferences(LocalStore.PREFS_NAME, MODE_PRIVATE)
                        .edit()
                        .putString(LocalStore.KEY_LANGUAGE, forcedLocale)
                        .apply()
                    recreate()
                    return
                }
            }
        }

        val app = application as CloudTvApp
        val container = app.container
        immersiveEnabled = container.localStore.immersiveEnabled.value

        configureWindow()
        handleIntentExtras(intent)

        val isTv = detectTvMode()
        if (isTv) {
            requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }

        val startTab = if (BuildConfig.DEBUG) parseStartTab(intent?.getStringExtra(EXTRA_START_TAB)) else null
        val debugStartChannel = if (BuildConfig.DEBUG) intent?.getStringExtra(EXTRA_START_CHANNEL_NAME) else null
        val keepPlayerControls = BuildConfig.DEBUG &&
            intent?.getBooleanExtra(EXTRA_KEEP_PLAYER_CONTROLS, false) == true

        setContent {
            CloudTvTheme {
                CompositionLocalProvider(LocalIsTv provides isTv) {
                    CloudTvRoot(
                        container = container,
                        isTv = isTv,
                        startTab = startTab,
                        debugStartChannelName = debugStartChannel,
                        keepPlayerControls = keepPlayerControls,
                        pendingChannelId = pendingChannelId,
                        onPendingChannelConsumed = { pendingChannelId.value = null },
                        onRecreateForLanguage = { recreate() },
                        onImmersiveChange = { enabled ->
                            immersiveEnabled = enabled
                            applySystemBars()
                        },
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
        applySystemBars()
        (application as? CloudTvApp)?.container?.pushManager?.refreshPermissionState()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applySystemBars()
        }
    }

    private fun handleIntentExtras(intent: Intent?) {
        val channelId = intent?.getStringExtra(EXTRA_OPEN_CHANNEL_ID)
        if (!channelId.isNullOrBlank()) {
            pendingChannelId.value = channelId
        }
    }

    private fun configureWindow() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
        }
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController = controller
        applySystemBars()
    }

    private fun applySystemBars() {
        val controller = insetsController ?: WindowCompat.getInsetsController(window, window.decorView).also {
            insetsController = it
        }
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (immersiveEnabled) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun detectTvMode(): Boolean {
        if (BuildConfig.DEBUG && intent?.getBooleanExtra(EXTRA_FORCE_TV, false) == true) return true
        val uiMode = resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
        return packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
            packageManager.hasSystemFeature(PackageManager.FEATURE_TELEVISION) ||
            uiMode == Configuration.UI_MODE_TYPE_TELEVISION
    }

    private fun parseStartTab(raw: String?): AppTab? = when (raw?.trim()?.lowercase()) {
        "home" -> AppTab.HOME
        "live" -> AppTab.LIVE
        "sports" -> AppTab.SPORTS
        "settings" -> AppTab.SETTINGS
        else -> null
    }

    companion object {
        const val EXTRA_OPEN_CHANNEL_ID = "co.cloudtv.app.extra.OPEN_CHANNEL_ID"
        const val EXTRA_FORCE_TV = "co.cloudtv.app.extra.FORCE_TV"
        const val EXTRA_START_TAB = "co.cloudtv.app.extra.START_TAB"
        const val EXTRA_START_CHANNEL_NAME = "co.cloudtv.app.extra.START_CHANNEL_NAME"
        const val EXTRA_FORCE_LOCALE = "co.cloudtv.app.extra.FORCE_LOCALE"
        const val EXTRA_KEEP_PLAYER_CONTROLS = "co.cloudtv.app.extra.KEEP_PLAYER_CONTROLS"
    }
}
