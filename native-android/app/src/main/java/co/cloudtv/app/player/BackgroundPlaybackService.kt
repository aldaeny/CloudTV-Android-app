package co.cloudtv.app.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import co.cloudtv.app.MainActivity
import co.cloudtv.app.R

/** Keeps the process alive and exposes play/pause/stop while the app plays audio in background. */
object PlaybackBridge {
    @Volatile var isPlaying: Boolean = false
    @Volatile var title: String = ""
    @Volatile var subtitle: String = ""
    @Volatile var onTogglePlay: (() -> Unit)? = null
    @Volatile var onStop: (() -> Unit)? = null
    @Volatile var isActive: Boolean = false
}

class BackgroundPlaybackService : Service() {

    override fun onCreate() {
        super.onCreate()
        createChannel()
        PlaybackBridge.isActive = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> PlaybackBridge.onTogglePlay?.invoke()
            ACTION_STOP -> {
                PlaybackBridge.onStop?.invoke()
                PlaybackBridge.isActive = false
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
        }
        startForeground(NOTIFICATION_ID, buildNotification())
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        PlaybackBridge.isActive = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(): Notification {
        val contentIntent = packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        val toggleIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, BackgroundPlaybackService::class.java).setAction(ACTION_TOGGLE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, BackgroundPlaybackService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_play)
            .setContentTitle(PlaybackBridge.title.ifBlank { "CLOUDTV" })
            .setContentText(PlaybackBridge.subtitle)
            .setContentIntent(contentIntent)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setOngoing(PlaybackBridge.isPlaying)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(
                if (PlaybackBridge.isPlaying) R.drawable.ic_stat_pause else R.drawable.ic_stat_play,
                if (PlaybackBridge.isPlaying) getString(R.string.action_pause) else getString(R.string.action_play),
                toggleIntent,
            )
            .addAction(R.drawable.ic_stat_play, getString(R.string.action_close), stopIntent)
        return builder.build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(CHANNEL_ID, getString(R.string.playback_channel_name), NotificationManager.IMPORTANCE_LOW)
                channel.setShowBadge(false)
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    companion object {
        private const val CHANNEL_ID = "cloudtv_playback"
        private const val NOTIFICATION_ID = 4201
        private const val ACTION_TOGGLE = "co.cloudtv.app.action.PLAYBACK_TOGGLE"
        private const val ACTION_STOP = "co.cloudtv.app.action.PLAYBACK_STOP"

        fun sync(context: Context, title: String, subtitle: String, isPlaying: Boolean) {
            PlaybackBridge.title = title
            PlaybackBridge.subtitle = subtitle
            PlaybackBridge.isPlaying = isPlaying
            val intent = Intent(context, BackgroundPlaybackService::class.java)
            if (PlaybackBridge.isActive) {
                context.startService(intent)
            } else {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun updateState(context: Context, isPlaying: Boolean) {
            PlaybackBridge.isPlaying = isPlaying
            if (PlaybackBridge.isActive) {
                context.startService(Intent(context, BackgroundPlaybackService::class.java))
            }
        }

        fun stop(context: Context) {
            if (PlaybackBridge.isActive) {
                context.startService(Intent(context, BackgroundPlaybackService::class.java).setAction(ACTION_STOP))
            }
        }
    }
}
