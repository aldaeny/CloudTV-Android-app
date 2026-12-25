package co.cloudtv.app

import android.content.Context
import co.cloudtv.app.data.CloudTvApi
import co.cloudtv.app.data.CloudTvRepository
import co.cloudtv.app.data.LocalStore
import co.cloudtv.app.push.PushManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val localStore = LocalStore(appContext)
    val api = CloudTvApi(okHttpClient)
    val repository = CloudTvRepository(api)
    val pushManager = PushManager(appContext, repository, localStore)
}
