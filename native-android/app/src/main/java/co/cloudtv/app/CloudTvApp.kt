package co.cloudtv.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

class CloudTvApp : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createNotificationChannel()
        initializeFirebaseIfConfigured()
        container.pushManager.syncIfPermitted()
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient { container.okHttpClient }
        .crossfade(true)
        .memoryCache {
            MemoryCache.Builder(this)
                .maxSizePercent(0.20)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("cloudtv_images"))
                .maxSizeBytes(64L * 1024 * 1024)
                .build()
        }
        .diskCachePolicy(CachePolicy.ENABLED)
        .memoryCachePolicy(CachePolicy.ENABLED)
        .build()

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = getString(R.string.notification_channel_description)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    /**
     * FCM is initialized only when Firebase client options are supplied at build time
     * (see README). No Firebase project is invented and no google-services.json is required.
     */
    private fun initializeFirebaseIfConfigured() {
        val appId = BuildConfig.FIREBASE_APP_ID
        val projectId = BuildConfig.FIREBASE_PROJECT_ID
        val senderId = BuildConfig.FIREBASE_SENDER_ID
        if (appId.isBlank() || projectId.isBlank() || senderId.isBlank()) return
        if (FirebaseApp.getApps(this).isNotEmpty()) return
        val options = FirebaseOptions.Builder()
            .setApplicationId(appId)
            .setProjectId(projectId)
            .setGcmSenderId(senderId)
            .apply {
                if (BuildConfig.FIREBASE_API_KEY.isNotBlank()) setApiKey(BuildConfig.FIREBASE_API_KEY)
                if (BuildConfig.FIREBASE_STORAGE_BUCKET.isNotBlank()) {
                    setStorageBucket(BuildConfig.FIREBASE_STORAGE_BUCKET)
                }
            }
            .build()
        runCatching { FirebaseApp.initializeApp(this, options) }
    }

    companion object {
        const val NOTIFICATION_CHANNEL_ID = "cloudtv_alerts"
    }
}
