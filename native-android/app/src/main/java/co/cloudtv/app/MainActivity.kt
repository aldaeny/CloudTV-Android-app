package co.cloudtv.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import co.cloudtv.app.data.ThemeMode
import co.cloudtv.app.ui.AppViewModel
import co.cloudtv.app.ui.CloudTvRoot
import co.cloudtv.app.ui.theme.CloudTvTheme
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

    private val processObserver = object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) {
            viewModel.onAppForegrounded()
        }

        override fun onStop(owner: LifecycleOwner) {
            viewModel.onAppBackgrounded()
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleManager.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (BuildConfig.DEBUG) {
            val forced = intent?.getStringExtra(EXTRA_FORCE_LOCALE)
            if (forced == "en" || forced == "ar") {
                val container = (application as CloudTvApp).container
                if (container.repository.settings.value.language != forced) {
                    container.repository.setLanguage(forced)
                    recreate()
                    return
                }
            }
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        viewModel.seedQaIfNeeded(intent)
        val initialRoute = if (BuildConfig.DEBUG) intent?.getStringExtra(EXTRA_QA_SCREEN) else null
        ProcessLifecycleOwner.get().lifecycle.addObserver(processObserver)
        setContent {
            val state by viewModel.state.collectAsState()
            CloudTvTheme(darkTheme = state.settings.themeMode.isDark()) {
                CloudTvRoot(
                    viewModel = viewModel,
                    onRecreateForLanguage = { recreate() },
                    initialRoute = initialRoute,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun onDestroy() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(processObserver)
        super.onDestroy()
    }

    companion object {
        const val EXTRA_QA_SEED = "co.cloudtv.app.extra.QA_SEED"
        const val EXTRA_QA_SCREEN = "co.cloudtv.app.extra.QA_SCREEN"
        const val EXTRA_FORCE_LOCALE = "co.cloudtv.app.extra.FORCE_LOCALE"
    }
}
