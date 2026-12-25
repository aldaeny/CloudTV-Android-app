package co.cloudtv.app.push

import android.content.Context
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import co.cloudtv.app.data.CloudTvRepository
import co.cloudtv.app.data.LocalStore
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Native push registration. The verified CLOUDTV endpoint is POST functions/v1/push-register
 * with {"token": "<fcm-token>"} (token is the only required field). Registration is attempted
 * only when the user opted in, notifications are permitted, and Firebase is configured.
 */
class PushManager(
    context: Context,
    private val repository: CloudTvRepository,
    private val localStore: LocalStore,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun isFirebaseConfigured(): Boolean = FirebaseApp.getApps(appContext).isNotEmpty()

    fun areNotificationsPermitted(): Boolean =
        NotificationManagerCompat.from(appContext).areNotificationsEnabled()

    fun syncIfPermitted() {
        if (!localStore.notificationsEnabled.value) return
        if (!areNotificationsPermitted()) return
        if (!isFirebaseConfigured()) return
        runCatching {
            FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    registerToken(task.result, force = true)
                }
            }
        }
    }

    /** Called by [co.cloudtv.app.push.CloudTvMessagingService] on new or rotated FCM tokens. */
    fun registerToken(token: String, force: Boolean = false) {
        if (token.isBlank()) return
        if (!localStore.notificationsEnabled.value) return
        if (!force && localStore.lastRegisteredPushToken() == token) return
        scope.launch {
            val ok = repository.registerPushToken(token)
            if (ok) {
                localStore.setLastRegisteredPushToken(token)
            }
        }
    }

    fun setEnabled(enabled: Boolean) {
        localStore.setNotificationsEnabled(enabled)
        if (enabled) {
            syncIfPermitted()
        } else {
            localStore.setLastRegisteredPushToken(null)
        }
    }

    fun refreshPermissionState() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (!areNotificationsPermitted() && localStore.notificationsEnabled.value) {
            localStore.setNotificationsEnabled(false)
        }
    }
}
