package co.cloudtv.app

import android.content.Context
import co.cloudtv.app.data.CloudTvApi
import co.cloudtv.app.data.CloudTvRepository
import co.cloudtv.app.data.LocalStore
import co.cloudtv.app.push.PushManager
import co.cloudtv.app.util.AndroidNetworkMonitor
import co.cloudtv.app.util.NetworkMonitor
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(35, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
        isLenient = true
    }

    private val apiKeyInterceptor = okhttp3.Interceptor { chain ->
        val original = chain.request()
        val builder = original.newBuilder()
            .header("Accept", "application/json")
        if (original.header("apikey") == null) {
            builder.header("apikey", BuildConfig.CLOUDTV_PUBLISHABLE_KEY)
        }
        chain.proceed(builder.build())
    }

    private val apiClient: OkHttpClient = okHttpClient.newBuilder()
        .addInterceptor(apiKeyInterceptor)
        .build()

    val api: CloudTvApi = Retrofit.Builder()
        .baseUrl(BuildConfig.CLOUDTV_API_BASE_URL)
        .client(apiClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(CloudTvApi::class.java)

    val repository = CloudTvRepository(api)
    val localStore = LocalStore(appContext)
    val networkMonitor: NetworkMonitor = AndroidNetworkMonitor(appContext)
    val pushManager = PushManager(appContext, repository, localStore)
}
