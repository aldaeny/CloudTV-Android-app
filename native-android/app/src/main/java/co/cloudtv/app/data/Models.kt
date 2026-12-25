package co.cloudtv.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.Locale

// ---------- CLOUDTV CMS wire models (verified CLOUDTV backend contract) ----------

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

// ---------- Domain models ----------

data class Channel(
    val id: String,
    val name: String,
    val logoUrl: String?,
    val streamUrl: String?,
    val category: String,
    val sortOrder: Int,
    val isActive: Boolean,
    val isPlayable: Boolean,
) {
    val quality: ChannelQuality? get() = qualityFromName(name)

    /** First letters used when the CMS has no logo, or the logo cannot be loaded. */
    val initials: String
        get() {
            val words = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            if (words.isEmpty()) return name.trim().take(2).uppercase(Locale.ROOT)
            if (words.size == 1) return words[0].take(2).uppercase(Locale.ROOT)
            return (words[0].take(1) + words[1].take(1)).uppercase(Locale.ROOT)
        }
}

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
    val artworkLogoUrl: String? = null,
) {
    val initials: String
        get() {
            val words = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            if (words.isEmpty()) return name.trim().take(2).uppercase(Locale.ROOT)
            if (words.size == 1) return words[0].take(2).uppercase(Locale.ROOT)
            return (words[0].take(1) + words[1].take(1)).uppercase(Locale.ROOT)
        }
}

/**
 * CLOUDTV catalog in the order delivered by the CMS. Channels stay in CMS sort order and
 * categories follow the first appearance of each category in that same order: nothing is
 * alphabetised, merged or duplicated locally.
 */
data class Catalog(
    val channels: List<Channel>,
    val heroSlides: List<HeroSlide>,
    val settings: SiteSettings,
) {
    val playableChannels: List<Channel> by lazy { channels.filter { it.isPlayable } }

    val categories: List<Category> by lazy {
        val grouped = channels.groupBy { it.category }
        val order = LinkedHashSet<String>()
        for (channel in channels) order.add(channel.category)
        order.map { name ->
            val list = grouped[name].orEmpty()
            Category(
                name = name,
                channelCount = list.size,
                playableCount = list.count { it.isPlayable },
                artworkLogoUrl = list.firstNotNullOfOrNull { it.logoUrl?.takeIf { url -> url.isNotBlank() } },
            )
        }
    }

    fun channel(id: String): Channel? = channels.firstOrNull { it.id == id }

    fun channelsInCategory(categoryName: String): List<Channel> =
        channels.filter { it.category == categoryName }

    /** Playable channels of the same category in CMS order, used for previous/next playback. */
    fun playableQueue(channel: Channel): List<Channel> =
        channelsInCategory(channel.category).filter { it.isPlayable }

    fun searchChannels(query: String): List<Channel> {
        val needle = query.trim().lowercase(Locale.ROOT)
        if (needle.isEmpty()) return emptyList()
        return channels.filter { channel ->
            channel.name.lowercase(Locale.ROOT).contains(needle) ||
                channel.category.lowercase(Locale.ROOT).contains(needle)
        }
    }

    fun categoriesMatching(query: String): List<Category> {
        val needle = query.trim().lowercase(Locale.ROOT)
        if (needle.isEmpty()) return categories
        return categories.filter { it.name.lowercase(Locale.ROOT).contains(needle) }
    }
}

enum class AppTheme(val storageKey: String) {
    DARK("dark"),
    LIGHT("light"),
    SYSTEM("system");

    companion object {
        fun fromKey(key: String?): AppTheme = entries.firstOrNull { it.storageKey == key } ?: DARK
    }
}

fun ChannelDto.toDomain(): Channel {
    val cleanName = name.trim().ifEmpty { "CLOUDTV Channel" }
    val cleanStream = streamUrl?.trim()?.takeIf { it.isNotEmpty() }
    val cleanCategory = category?.trim()?.takeIf { it.isNotEmpty() } ?: "General"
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
