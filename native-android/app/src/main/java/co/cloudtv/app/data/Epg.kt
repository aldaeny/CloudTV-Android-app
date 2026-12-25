package co.cloudtv.app.data

import android.util.Base64
import kotlinx.serialization.json.JsonObject
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import javax.xml.parsers.DocumentBuilderFactory

/** Short-EPG + XMLTV parsing shared by the player guide and the repository. */
object Epg {

    /** Xtream short-EPG titles/descriptions are usually base64; some panels send plain text. */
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

    fun programmeFromListing(listing: JsonObject, timeZoneId: String, defaultHasArchive: Boolean = false): EpgProgramme? {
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

    fun parseShortEpg(listings: List<JsonObject>, timeZoneId: String): List<EpgProgramme> {
        return listings.mapNotNull { programmeFromListing(it, timeZoneId) }
            .sortedBy { it.startMs }
            .distinctBy { it.startMs to it.title }
    }

    fun parseXmltvTime(raw: String): Long {
        val text = raw.trim()
        if (text.length < 14) return 0L
        val zoneSuffix = text.substring(15).trim()
        val zone = when {
            zoneSuffix.isEmpty() -> TimeZone.getDefault()
            zoneSuffix.length >= 5 && (zoneSuffix[0] == '+' || zoneSuffix[0] == '-') -> {
                val sign = if (zoneSuffix[0] == '-') -1 else 1
                val hours = zoneSuffix.substring(1, 3).toIntOrNull() ?: 0
                val minutes = zoneSuffix.substring(3, 5).toIntOrNull() ?: 0
                val millis = sign * (hours * 60 + minutes) * 60 * 1000
                TimeZone.getTimeZone("GMT${if (millis >= 0) "+" else "-"}%02d:%02d".format(Locale.US, kotlin.math.abs(hours), minutes))
            }
            else -> TimeZone.getTimeZone(zoneSuffix)
        }
        return try {
            val format = SimpleDateFormat("yyyyMMddHHmmss", Locale.US)
            format.timeZone = zone
            format.isLenient = false
            format.parse(text.substring(0, 14))?.time ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    /** Parses an XMLTV document into a channel -> programmes map. Never fetches external DTDs. */
    fun parseXmltv(xml: String): Map<String, List<EpgProgramme>> {
        val result = LinkedHashMap<String, MutableList<EpgProgramme>>()
        try {
            val factory = DocumentBuilderFactory.newInstance()
            factory.isNamespaceAware = false
            try {
                factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            } catch (_: Exception) {
            }
            try {
                factory.setFeature("http://xml.org/sax/features/external-general-entities", false)
                factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false)
            } catch (_: Exception) {
            }
            val builder = factory.newDocumentBuilder()
            val document = builder.parse(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)))
            val nodes = document.getElementsByTagName("programme")
            for (i in 0 until nodes.length) {
                val element = nodes.item(i) as? Element ?: continue
                val channel = element.getAttribute("channel").trim()
                if (channel.isEmpty()) continue
                val start = parseXmltvTime(element.getAttribute("start"))
                val stop = parseXmltvTime(element.getAttribute("stop"))
                if (start <= 0L || stop <= start) continue
                val title = childText(element, "title").ifEmpty { "Programme" }
                val desc = childText(element, "desc")
                result.getOrPut(channel) { mutableListOf() }.add(
                    EpgProgramme(
                        title = title,
                        description = desc,
                        startMs = start,
                        stopMs = stop,
                        hasArchive = false,
                    )
                )
            }
        } catch (_: Exception) {
            return emptyMap()
        }
        return result.mapValues { (_, list) -> list.sortedBy { it.startMs }.distinctBy { it.startMs to it.title } }
    }

    private fun childText(parent: Element, tag: String): String {
        val nodes = parent.getElementsByTagName(tag)
        if (nodes.length == 0) return ""
        return nodes.item(0)?.textContent?.trim().orEmpty()
    }
}
