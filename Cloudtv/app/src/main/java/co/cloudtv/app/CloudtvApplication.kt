package co.cloudtv.app

import android.app.Application
import co.cloudtv.app.player.PlayerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class CloudtvApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val container: AppContainer by lazy { AppContainer(this, appScope) }

    override fun onLowMemory() {
        super.onLowMemory()
        // Free the decoder when the system is under pressure; the next play recreates it.
        container.playerManager.pause()
    }
}
