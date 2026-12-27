package co.cloudtv.app.data.remote

import co.cloudtv.app.data.model.Channel
import co.cloudtv.app.data.model.HeroSlide
import co.cloudtv.app.data.model.SiteSettings
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Raw rows exactly as the CLOUDTV CMS returns them (verified contract, see docs). */
@Serializable
data class CmsChannelDto(
    val id: String,
    val name: String,
    @SerialName("logo_url") val logoUrl: String? = null,
    @SerialName("stream_url") val streamUrl: String? = null,
    val category: String? = null,
    @SerialName("sort_order") val sortOrder: Int = 0,
    @SerialName("is_active") val isActive: Boolean = true,
)

@Serializable
data class CmsChannelsResponse(
    val count: Int = 0,
    val channels: List<CmsChannelDto> = emptyList(),
)

@Serializable
data class CmsHeroSlideDto(
    val id: String,
    val title: String? = null,
    val subtitle: String? = null,
    val description: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("button_text") val buttonText: String? = null,
    @SerialName("button_url") val buttonUrl: String? = null,
    @SerialName("sort_order") val sortOrder: Int = 0,
    @SerialName("is_active") val isActive: Boolean = true,
)

@Serializable
data class CmsHeroResponse(
    val count: Int = 0,
    val slides: List<CmsHeroSlideDto> = emptyList(),
)

@Serializable
data class CmsSettingRowDto(
    @SerialName("setting_key") val key: String,
    @SerialName("setting_value") val value: String? = null,
)

/** Failure kinds mapped one-to-one by [CatalogRepository] to user-facing states. */
sealed class CmsException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    /** No network, DNS failure or timeout. */
    class Offline(cause: Throwable) : CmsException("cms offline", cause)

    /** The gateway answered with a non-2xx status. */
    class Server(val code: Int) : CmsException("cms http $code")

    /** HTTP 2xx but the body was not the verified JSON contract. */
    class InvalidResponse(cause: Throwable? = null) : CmsException("cms invalid response", cause)
}

/**
 * Read-only client for the existing CLOUDTV CMS. Requests carry the public publishable
 * key header; no request or response body is ever logged, so stream URLs stay out of
 * logcat. TLS validation is unchanged and no credentials exist in this repository.
 */
class CmsApi(
    baseUrl: String,
    private val publishableKey: String,
) : co.cloudtv.app.data.CmsEndpoints {

    private val root = baseUrl.trimEnd('/') + "/"

    override fun loadChannels(): List<Channel> =
        parsed { CmsParsers.channels(get("functions/v1/channels")) }

    override fun loadHero(): List<HeroSlide> =
        parsed { CmsParsers.hero(get("functions/v1/hero")) }

    override fun loadSiteSettings(): SiteSettings =
        parsed { CmsParsers.settings(get("rest/v1/site_settings?select=setting_key,setting_value")) }

    /** Network failures surface as [CmsException]; anything else is a contract failure. */
    private fun <T> parsed(block: () -> T): T = try {
        block()
    } catch (error: CmsException) {
        throw error
    } catch (error: Exception) {
        throw CmsException.InvalidResponse(error)
    }

    private fun get(path: String): String = httpGet(root + path)

    private fun httpGet(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            setRequestProperty("apikey", publishableKey)
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw CmsException.Server(code)
            return connection.inputStream.bufferedReader().use { it.readText() }
        } catch (error: IOException) {
            throw CmsException.Offline(error)
        } finally {
            connection.disconnect()
        }
    }
}

/** Pure JSON-to-model mapping, unit tested against recorded CMS response samples. */
object CmsParsers {

    private val json = Json { ignoreUnknownKeys = true }

    /** Active channels only, in CMS `sort_order` (stable for ties), nothing invented. */
    fun channels(raw: String): List<Channel> {
        val response = json.decodeFromString<CmsChannelsResponse>(raw)
        return response.channels
            .filter { it.isActive }
            .sortedBy { it.sortOrder }
            .map { dto ->
                Channel(
                    id = dto.id,
                    name = dto.name.trim(),
                    category = dto.category?.trim().takeUnless { it.isNullOrEmpty() } ?: "General",
                    streamUrl = dto.streamUrl?.trim().orEmpty(),
                    logoUrl = dto.logoUrl?.trim()?.takeUnless { it.isEmpty() },
                    sortOrder = dto.sortOrder,
                )
            }
    }

    fun hero(raw: String): List<HeroSlide> {
        val response = json.decodeFromString<CmsHeroResponse>(raw)
        return response.slides
            .filter { it.isActive }
            .sortedBy { it.sortOrder }
            .map { dto ->
                HeroSlide(
                    id = dto.id,
                    title = dto.title?.trim().takeUnless { it.isNullOrEmpty() },
                    subtitle = dto.subtitle?.trim().takeUnless { it.isNullOrEmpty() },
                    imageUrl = dto.imageUrl?.trim()?.takeUnless { it.isEmpty() },
                    buttonText = dto.buttonText?.trim().takeUnless { it.isNullOrEmpty() },
                )
            }
    }

    fun settings(raw: String): SiteSettings {
        val rows = json.decodeFromString<List<CmsSettingRowDto>>(raw)
        fun value(key: String): String? = rows
            .firstOrNull { it.key == key }?.value?.trim()?.takeUnless { it.isEmpty() }
        return SiteSettings(
            siteName = value("site_name"),
            siteDescription = value("site_description"),
            supportUrl = value("support_url"),
        )
    }
}
