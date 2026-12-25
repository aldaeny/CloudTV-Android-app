package co.cloudtv.app.data

import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Normalizes user-entered provider hosts and builds every Xtream stream/API URL.
 * All methods are pure JVM so they can be covered by unit tests.
 */
object UrlUtils {

    /** Strips scheme, trailing slash, query and a pasted `/player_api.php` suffix. */
    fun extractHost(raw: String): String? {
        var value = raw.trim()
        if (value.isEmpty()) return null
        val lower = value.lowercase()
        if (lower.startsWith("http://")) value = value.substring(7)
        if (value.lowercase().startsWith("https://")) value = value.substring(8)
        value = value.substringBefore("?").substringBefore("#")
        val apiIndex = value.indexOf("/player_api.php", ignoreCase = true)
        if (apiIndex >= 0) value = value.substring(0, apiIndex)
        value = value.trim().trimEnd('/')
        if (value.isEmpty()) return null
        val hostPart = value.substringBefore("/")
        if (hostPart.isBlank()) return null
        if (!hostPart.contains(".") && !hostPart.contains(":") && !hostPart.equals("localhost", ignoreCase = true)) {
            return null
        }
        return value
    }

    fun explicitHttps(raw: String): Boolean = raw.trim().lowercase().startsWith("https://")

    /**
     * Returns the base URLs to try in order. Hosts typed without a protocol are tried over HTTP
     * first and then HTTPS, as most Xtream panels still run plain HTTP on a custom port.
     */
    fun candidateBases(raw: String): List<String> {
        val host = extractHost(raw) ?: return emptyList()
        val httpsFirst = explicitHttps(raw)
        return if (httpsFirst) {
            listOf("https://$host", "http://$host")
        } else {
            listOf("http://$host", "https://$host")
        }
    }

    fun cleanBase(base: String): String = base.trimEnd('/')

    fun encode(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    fun playerApiUrl(base: String, username: String, password: String, params: Map<String, String> = emptyMap()): String {
        val sb = StringBuilder(cleanBase(base))
        sb.append("/player_api.php?username=").append(encode(username))
        sb.append("&password=").append(encode(password))
        for ((key, value) in params) {
            sb.append('&').append(encode(key)).append('=').append(encode(value))
        }
        return sb.toString()
    }

    fun buildLiveUrl(base: String, username: String, password: String, streamId: String, extension: String = "m3u8"): String {
        val ext = extension.trim().removePrefix(".").ifEmpty { "m3u8" }
        return "${cleanBase(base)}/live/${encode(username)}/${encode(password)}/$streamId.$ext"
    }

    fun buildMovieUrl(base: String, username: String, password: String, vodId: String, containerExtension: String = "mp4"): String {
        val ext = containerExtension.trim().removePrefix(".").ifEmpty { "mp4" }
        return "${cleanBase(base)}/movie/${encode(username)}/${encode(password)}/$vodId.$ext"
    }

    fun buildEpisodeUrl(base: String, username: String, password: String, episodeId: String, containerExtension: String = "mp4"): String {
        val ext = containerExtension.trim().removePrefix(".").ifEmpty { "mp4" }
        return "${cleanBase(base)}/series/${encode(username)}/${encode(password)}/$episodeId.$ext"
    }

    fun formatArchiveStart(epochMs: Long, timeZoneId: String): String {
        val zone = safeTimeZone(timeZoneId)
        val format = SimpleDateFormat("yyyy-MM-dd:HH-mm", Locale.US)
        format.timeZone = zone
        return format.format(Date(epochMs))
    }

    fun buildCatchupUrl(
        base: String,
        username: String,
        password: String,
        durationMinutes: Int,
        programmeStartMs: Long,
        streamId: String,
        timeZoneId: String,
    ): String {
        val minutes = durationMinutes.coerceAtLeast(1)
        val start = formatArchiveStart(programmeStartMs, timeZoneId)
        return "${cleanBase(base)}/timeshift/${encode(username)}/${encode(password)}/$minutes/$start/$streamId.ts"
    }

    fun safeTimeZone(id: String): TimeZone {
        if (id.isBlank()) return TimeZone.getDefault()
        return TimeZone.getTimeZone(id)
    }

    fun isHlsUrl(url: String): Boolean = url.substringBefore('?').endsWith(".m3u8", ignoreCase = true)

    /** Default live container from the provider's allowed_output_formats. */
    fun liveExtension(allowedFormats: List<String>): String {
        val formats = allowedFormats.map { it.trim().lowercase() }
        return if (formats.contains("m3u8")) "m3u8" else if (formats.contains("ts")) "ts" else "m3u8"
    }
}
