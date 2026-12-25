package co.cloudtv.app.data

import android.util.Base64
import kotlinx.serialization.json.JsonObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** Xtream short-EPG parsing. */
object Epg {

    /** Short-EPG titles/descriptions are usually base64; some panels send plain text. */
    fun decodeBase64(raw: String): String {
        val value = raw.trim()
        if (value.isEmpty()) return ""
        // Base64 payloads never contain spaces; plain titles usually do.
        if (value.any { it.isWhitespace() }) return value
        return try {
            val bytes = Base64.decode(value, Base64.DEFAULT)
            if (bytes.isEmpty()) return raw
            val text = String(bytes, Charsets.UTF_8)
            val looksBroken = text.contains('\uFFFD') || text.any { it.code < 9 || (it.code in 14..31) }
            if (looksBroken) raw else text.trim()
        } catch (_: Exception) {
            raw
        }
    }

    fun parseTimestamp(raw: String, timestampSeconds: Long, timeZoneId: String): Long {
        if (timestampSeconds > 0L) return timestampSeconds * 1000L
        val text = raw.trim()
        if (text.isEmpty()) return 0L
        text.toLongOrNull()?.let { if (it > 0) return it * 1000L }
        val zone = UrlUtils.safeTimeZone(timeZoneId)
        val patterns = listOf(
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "yyyy-MM-dd:HH-mm",
            "yyyy-MM-dd hh:mm:ss a",
        )
        for (pattern in patterns) {
            try {
                val format = SimpleDateFormat(pattern, Locale.US)
                format.timeZone = zone
                format.isLenient = false
                val date = format.parse(text)
                if (date != null) return date.time
            } catch (_: Exception) {
                // try next format
            }
        }
        return 0L
    }

    fun programmeFromListing(
        listing: JsonObject,
        timeZoneId: String,
        defaultHasArchive: Boolean = false,
    ): EpgProgramme? {
        val start = parseTimestamp(listing.str("start"), listing.long("start_timestamp"), timeZoneId)
        val stop = parseTimestamp(listing.str("stop"), listing.long("stop_timestamp"), timeZoneId)
        if (start <= 0L || stop <= start) return null
        val title = decodeBase64(listing.str("title")).ifEmpty { listing.str("title") }
        val description = decodeBase64(listing.str("description")).ifEmpty { listing.str("description") }
        return EpgProgramme(
            title = title.ifEmpty { "Programme" },
            description = description,
            startMs = start,
            stopMs = stop,
            hasArchive = listing.bool("has_archive", defaultHasArchive),
        )
    }

    fun parseShortEpg(listings: List<JsonObject>, timeZoneId: String, defaultHasArchive: Boolean = true): List<EpgProgramme> {
        return listings.mapNotNull { programmeFromListing(it, timeZoneId, defaultHasArchive) }
            .sortedBy { it.startMs }
            .distinctBy { it.startMs to it.title }
    }
}
