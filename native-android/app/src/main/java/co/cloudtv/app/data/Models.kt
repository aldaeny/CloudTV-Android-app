package co.cloudtv.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Wire models for the verified CLOUDTV CMS endpoints. Field names match the live JSON. */
@Serializable
data class ChannelDto(
    val id: String,
    val name: String = "",
    @SerialName("logo_url") val logoUrl: String? = null,
    @SerialName("stream_url") val streamUrl: String? = null,
    val category: String? = null,
    @SerialName("sort_order") val sortOrder: Int = 0,
    @SerialName("is_active") val isActive: Boolean = true,
)

@Serializable
data class ChannelsResponse(
    val count: Int = 0,
    val channels: List<ChannelDto> = emptyList(),
)

@Serializable
data class HeroSlideDto(
    val id: String,
    val title: String = "",
    val subtitle: String = "",
    val description: String = "",
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("button_text") val buttonText: String? = null,
    @SerialName("button_url") val buttonUrl: String? = null,
    @SerialName("sort_order") val sortOrder: Int = 0,
    @SerialName("is_active") val isActive: Boolean = true,
)

@Serializable
data class HeroResponse(
    val count: Int = 0,
    val slides: List<HeroSlideDto> = emptyList(),
)

@Serializable
data class SettingDto(
    @SerialName("setting_key") val key: String,
    @SerialName("setting_value") val value: String? = null,
)

@Serializable
data class PushRegisterRequest(val token: String)

data class Channel(
    val id: String,
    val name: String,
    val logoUrl: String?,
    val streamUrl: String?,
    val category: String,
    val sortOrder: Int,
    val isActive: Boolean,
    val isPlayable: Boolean,
)

data class HeroSlide(
    val id: String,
    val title: String,
    val subtitle: String,
    val description: String,
    val imageUrl: String?,
    val buttonText: String?,
    val buttonUrl: String?,
    val sortOrder: Int,
)

data class SiteSettings(
    val siteName: String = DEFAULT_NAME,
    val siteDescription: String = DEFAULT_DESCRIPTION,
    val supportUrl: String? = null,
    val contactUrl: String? = null,
) {
    companion object {
        const val DEFAULT_NAME = "CLOUDTV"
        const val DEFAULT_DESCRIPTION = "Live Sports Streaming"
    }
}

data class Category(
    val name: String,
    val channelCount: Int,
    val playableCount: Int,
)

data class Catalog(
    val channels: List<Channel>,
    val heroSlides: List<HeroSlide>,
    val settings: SiteSettings,
) {
    /**
     * Channels stay in the order returned by the CLOUDTV CMS. Disabled rows are removed in the
     * repository; empty-stream rows stay visible but are marked unavailable (not playable).
     */
    val playableChannels: List<Channel> get() = channels.filter { it.isPlayable }

    val categories: List<Category>
        get() {
            val grouped = channels.groupBy { it.category }
            return grouped.entries
                .map { (name, list) ->
                    Category(
                        name = name,
                        channelCount = list.size,
                        playableCount = list.count { it.isPlayable },
                    )
                }
                .sortedWith(compareBy<Category> { preferredCategoryIndex(it.name) }.thenBy { it.name.lowercase() })
        }

    val sportsChannels: List<Channel>
        get() = channels.filter { it.category.equals(CATEGORY_SPORTS, ignoreCase = true) }

    val playableSportsChannels: List<Channel>
        get() = playableChannels.filter { it.category.equals(CATEGORY_SPORTS, ignoreCase = true) }

    fun channel(id: String): Channel? = channels.firstOrNull { it.id == id }

    companion object {
        const val CATEGORY_SPORTS = "Sports"
        const val CATEGORY_NEWS = "News"
        const val CATEGORY_GENERAL = "General"

        private val preferredOrder = listOf(
            "sports",
            "news",
            "movies",
            "series",
            "entertainment",
            "kids & family",
            "kids",
            "general",
            "documentary",
            "lifestyle",
            "music",
        )

        private fun preferredCategoryIndex(name: String): Int {
            val normalized = name.trim().lowercase()
            val index = preferredOrder.indexOf(normalized)
            return if (index >= 0) index else preferredOrder.size
        }
    }
}

fun ChannelDto.toDomain(): Channel {
    val cleanName = name.trim().ifEmpty { "CLOUDTV Channel" }
    val cleanStream = streamUrl?.trim()?.takeIf { it.isNotEmpty() }
    val cleanCategory = category?.trim()?.takeIf { it.isNotEmpty() } ?: Catalog.CATEGORY_GENERAL
    return Channel(
        id = id.trim(),
        name = cleanName,
        logoUrl = logoUrl?.trim()?.takeIf { it.isNotEmpty() },
        streamUrl = cleanStream,
        category = cleanCategory,
        sortOrder = sortOrder,
        isActive = isActive,
        isPlayable = isActive && cleanStream != null,
    )
}

fun HeroSlideDto.toDomain(): HeroSlide = HeroSlide(
    id = id,
    title = title.trim().ifEmpty { SiteSettings.DEFAULT_NAME },
    subtitle = subtitle.trim(),
    description = description.trim(),
    imageUrl = imageUrl?.trim()?.takeIf { it.startsWith("https://") || it.startsWith("http://") },
    buttonText = buttonText?.trim()?.takeIf { it.isNotEmpty() },
    buttonUrl = buttonUrl?.trim()?.takeIf { it.isNotEmpty() },
    sortOrder = sortOrder,
)

fun List<SettingDto>.toSiteSettings(): SiteSettings {
    val values = filter { it.value != null }.associate { it.key to it.value.orEmpty().trim() }
    fun webUrl(key: String): String? = values[key]?.takeIf {
        it.startsWith("https://") || it.startsWith("http://")
    }
    return SiteSettings(
        siteName = values["site_name"]?.takeIf { it.isNotEmpty() } ?: SiteSettings.DEFAULT_NAME,
        siteDescription = values["site_description"]?.takeIf { it.isNotEmpty() }
            ?: SiteSettings.DEFAULT_DESCRIPTION,
        supportUrl = webUrl("support_url"),
        contactUrl = webUrl("contact_url"),
    )
}
