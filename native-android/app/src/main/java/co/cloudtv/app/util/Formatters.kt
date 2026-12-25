package co.cloudtv.app.util

import android.content.Context
import co.cloudtv.app.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatClockTime(epochMs: Long, locale: Locale = Locale.getDefault()): String =
    SimpleDateFormat("HH:mm", locale).format(Date(epochMs))

fun formatDate(epochSeconds: Long?, locale: Locale = Locale.getDefault()): String {
    if (epochSeconds == null || epochSeconds <= 0L) return ""
    return SimpleDateFormat("d MMM yyyy", locale).format(Date(epochSeconds * 1000L))
}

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
