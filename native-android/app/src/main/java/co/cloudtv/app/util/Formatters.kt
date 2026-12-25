package co.cloudtv.app.util

import android.content.Context
import co.cloudtv.app.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatClock(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    else String.format(Locale.US, "%d:%02d", minutes, seconds)
}

fun formatRemaining(ms: Long): String {
    val totalMinutes = (ms.coerceAtLeast(0L) / 60000L)
    if (totalMinutes < 60L) return "${totalMinutes.coerceAtLeast(1L)}m"
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (minutes == 0L) "${hours}h" else "${hours}h ${minutes}m"
}

/** Formats a numeric or "HH:MM" Xtream duration string from the player API. */
fun formatXtreamDuration(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val numeric = trimmed.toIntOrNull()
    if (numeric != null) {
        val minutes = numeric / 60
        val hours = minutes / 60
        val mins = minutes % 60
        return when {
            hours > 0 -> "${hours}h ${mins}m"
            minutes > 0 -> "${minutes}m"
            else -> "${numeric}s"
        }
    }
    return trimmed
}

fun formatClockTime(epochMs: Long, locale: Locale = Locale.getDefault()): String =
    SimpleDateFormat("HH:mm", locale).format(Date(epochMs))

fun formatDate(epochSeconds: Long?, locale: Locale = Locale.getDefault()): String {
    if (epochSeconds == null || epochSeconds <= 0L) return ""
    return SimpleDateFormat("d MMM yyyy", locale).format(Date(epochSeconds * 1000L))
}

fun formatDateTime(epochMs: Long, locale: Locale = Locale.getDefault()): String =
    SimpleDateFormat("d MMM · HH:mm", locale).format(Date(epochMs))

fun formatRelativeTime(context: Context, timestampMs: Long, now: Long = System.currentTimeMillis()): String {
    val diff = (now - timestampMs).coerceAtLeast(0L)
    val minutes = diff / 60000L
    return when {
        minutes < 1L -> context.getString(R.string.time_just_now)
        minutes < 60L -> context.getString(R.string.time_minutes_ago, minutes.toInt())
        minutes < 24L * 60L -> context.getString(R.string.time_hours_ago, (minutes / 60L).toInt())
        else -> context.getString(R.string.time_days_ago, (minutes / (24L * 60L)).toInt())
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) String.format(Locale.US, "%.2f GB", mb / 1024.0) else String.format(Locale.US, "%.1f MB", mb)
}
