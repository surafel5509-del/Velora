package com.velora.core.common

/** The string, or an empty string when null. */
fun String?.orEmptyString(): String = this ?: ""

/** A 0..1 progress value as a whole percentage (0–100). */
fun Float?.progressPercent(): Int = ((this ?: 0f) * 100).toInt().coerceIn(0, 100)

/** Seconds as "1h 23m", or "45m" when under an hour. */
fun Int.formatDuration(): String {
    val hours = this / 3600
    val minutes = (this % 3600) / 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}

/** Minutes as "2h 14m", or "45m" when under an hour. */
fun Int.formatMinutes(): String {
    val hours = this / 60
    val minutes = this % 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}

/** A 0–10 rating as "8.4". */
fun Double.formatRating(): String =
    String.format(java.util.Locale.US, "%.1f", this)
