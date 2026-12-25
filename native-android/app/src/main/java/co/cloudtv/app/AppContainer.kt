package co.cloudtv.app

import android.content.Context
import co.cloudtv.app.billing.BillingManager
import co.cloudtv.app.data.AppRepository
import co.cloudtv.app.data.AppStore
import co.cloudtv.app.data.DownloadManager
import co.cloudtv.app.data.SecureStore
import co.cloudtv.app.data.XtreamApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val secureStore = SecureStore(appContext)
    val store = AppStore(appContext, secureStore)
    val api = XtreamApi(okHttpClient)
    val downloadManager = DownloadManager(appContext.filesDir, store, okHttpClient, appScope)
    val repository = AppRepository(store, api, okHttpClient, downloadManager, appScope)
    val billing = BillingManager(appContext)
}
