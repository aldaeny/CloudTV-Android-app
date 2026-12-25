package co.cloudtv.app.data

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

/**
 * Verified CLOUDTV API surface (checked against the live production backend):
 *
 *  - GET  functions/v1/channels  -> {"count": n, "channels": [...]}
 *  - GET  functions/v1/hero      -> {"count": n, "slides": [...]}
 *  - GET  rest/v1/site_settings  -> [{setting_key, setting_value}]
 *  - POST functions/v1/push-register with {"token": "..."} (token is the only required field)
 *
 * The older /functions/v1/settings, /functions/v1/status, /functions/v1/matches and
 * /functions/v1/sports routes returned 404 at the time of verification and are not called.
 */
interface CloudTvApi {
    @GET("functions/v1/channels")
    suspend fun getChannels(): ChannelsResponse

    @GET("functions/v1/hero")
    suspend fun getHero(): HeroResponse

    @GET("rest/v1/site_settings")
    suspend fun getSettings(
        @Query("select") select: String = "setting_key,setting_value",
    ): List<SettingDto>

    @POST("functions/v1/push-register")
    suspend fun registerPush(@Body body: PushRegisterRequest): Response<Unit>
}
