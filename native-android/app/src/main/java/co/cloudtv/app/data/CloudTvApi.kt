package co.cloudtv.app.data

import co.cloudtv.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class CloudTvHttpException(val code: Int) : Exception("CLOUDTV HTTP $code")

/**
 * CLOUDTV CMS API client for the verified endpoints:
 *  - GET  functions/v1/channels
 *  - GET  functions/v1/hero
 *  - GET  rest/v1/site_settings?select=setting_key,setting_value
 *  - POST functions/v1/push-register  {"token": "..."}
 *
 * The publishable Supabase key is sent as the `apikey` header. No request or response body is
 * logged, so stream URLs and tokens stay out of logcat.
 */
class CloudTvApi(
    private val client: OkHttpClient,
    baseUrl: String = BuildConfig.CLOUDTV_API_BASE_URL,
    private val apiKey: String = BuildConfig.CLOUDTV_PUBLISHABLE_KEY,
    private val json: Json = defaultJson,
) {
    private val normalizedBase = baseUrl.trimEnd('/')

    suspend fun getChannels(): ChannelsResponse =
        json.decodeFromString(getBody("functions/v1/channels"))

    suspend fun getHero(): HeroResponse =
        json.decodeFromString(getBody("functions/v1/hero"))

    suspend fun getSettings(): List<SettingDto> =
        json.decodeFromString(getBody("rest/v1/site_settings?select=setting_key,setting_value"))

    suspend fun registerPushToken(token: String): Boolean = withContext(Dispatchers.IO) {
        val body = json.encodeToString(PushRegisterRequest(token)).toRequestBody(JSON_MEDIA)
        val request = Request.Builder()
            .url("$normalizedBase/functions/v1/push-register")
            .header("apikey", apiKey)
            .header("Accept", "application/json")
            .post(body)
            .build()
        client.newCall(request).execute().use { response -> response.isSuccessful }
    }

    private suspend fun getBody(pathWithQuery: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$normalizedBase/$pathWithQuery")
            .header("apikey", apiKey)
            .header("Accept", "application/json")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw CloudTvHttpException(response.code)
            response.body?.string() ?: throw CloudTvHttpException(response.code)
        }
    }

    companion object {
        val defaultJson: Json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            explicitNulls = false
            isLenient = true
        }
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}
