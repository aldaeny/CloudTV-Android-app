package co.cloudtv.app.data

import java.util.Locale

/**
 * Pure channel filtering used by every screen. Input order (the CLOUDTV CMS order) is always
 * preserved; disabled channels are already removed by the repository.
 */
fun filterChannels(
    channels: List<Channel>,
    category: String? = null,
    favorites: Set<String> = emptySet(),
    favoritesOnly: Boolean = false,
    query: String = "",
    playableOnly: Boolean = false,
): List<Channel> {
    val normalizedQuery = normalizeSearchText(query)
    return channels.filter { channel ->
        if (!channel.isActive) return@filter false
        if (playableOnly && !channel.isPlayable) return@filter false
        if (category != null && !channel.category.equals(category, ignoreCase = true)) return@filter false
        if (favoritesOnly && channel.id !in favorites) return@filter false
        if (normalizedQuery.isNotEmpty() && !channelMatches(channel, normalizedQuery)) return@filter false
        true
    }
}

fun channelMatches(channel: Channel, normalizedQuery: String): Boolean {
    if (normalizedQuery.isEmpty()) return true
    val haystack = normalizeSearchText("${channel.name} ${channel.category}")
    return normalizedQuery.split(' ').all { it.isNotEmpty() && haystack.contains(it) }
}

/**
 * Case-insensitive search normalization with Arabic orthographic folding (alef variants, ya,
 * ta marbuta, diacritics and tatweel). This lets "الجزيرة" and "الجزيره" match the same channel.
 */
fun normalizeSearchText(input: String): String {
    val lowered = input.trim().lowercase(Locale.ROOT)
    val out = StringBuilder(lowered.length)
    for (ch in lowered) {
        when (ch) {
            'أ', 'إ', 'آ', 'ٱ' -> out.append('ا')
            'ى' -> out.append('ي')
            'ة' -> out.append('ه')
            'ؤ' -> out.append('و')
            'ئ' -> out.append('ي')
            '\u0640' -> Unit // tatweel
            in '\u064B'..'\u065F', '\u0670' -> Unit // Arabic diacritics
            else -> out.append(ch)
        }
    }
    return out.toString().replace(Regex("\\s+"), " ").trim()
}
