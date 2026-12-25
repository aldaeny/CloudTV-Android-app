package co.cloudtv.app.data

import java.util.Locale

/**
 * Quality badge that can be read truthfully from the CMS channel name. When the name has no
 * quality token the badge is omitted instead of inventing one.
 */
enum class ChannelQuality(val label: String) {
    HD("HD"),
    FHD("FHD"),
    UHD("4K"),
}

fun qualityFromName(name: String): ChannelQuality? {
    val tokens = Regex("[A-Za-z0-9]+").findAll(name)
        .map { it.value.uppercase(Locale.ROOT) }
        .toSet()
    return when {
        "4K" in tokens || "UHD" in tokens || "2160P" in tokens -> ChannelQuality.UHD
        "FHD" in tokens || "1080P" in tokens -> ChannelQuality.FHD
        "HD" in tokens || "720P" in tokens -> ChannelQuality.HD
        else -> null
    }
}
