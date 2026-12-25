package co.cloudtv.app.push

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import co.cloudtv.app.CloudTvApp
import co.cloudtv.app.MainActivity
import co.cloudtv.app.R
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class CloudTvMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        val app = application as? CloudTvApp ?: return
        if (app.container.localStore.notificationsEnabled.value) {
            app.container.pushManager.registerToken(token, force = true)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val app = application as? CloudTvApp ?: return
        if (!app.container.localStore.notificationsEnabled.value) return
        if (!app.container.pushManager.areNotificationsPermitted()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val data = message.data
        val title = message.notification?.title
            ?: data["title"]
            ?: getString(R.string.app_name)
        val body = message.notification?.body
            ?: data["body"]
            ?: data["message"]
            ?: return
        val channelId = data["channel_id"] ?: data["channelId"] ?: data["channel"]

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!channelId.isNullOrBlank()) {
                putExtra(MainActivity.EXTRA_OPEN_CHANNEL_ID, channelId)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            channelId.hashCode().let { if (it == 0) 1 else it },
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(this, CloudTvApp.NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_cloudtv)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setColor(ContextCompat.getColor(this, R.color.cloudtv_red))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .build()

        NotificationManagerCompat.from(this).notify(System.currentTimeMillis().toInt(), notification)
    }
}
