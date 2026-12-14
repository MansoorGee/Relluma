package com.mmstudio.relluma.util

import com.mmstudio.relluma.i18n.I18n
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Fmt {
    // Month names follow the app language; created on use so a language change applies at once.
    private val full get() = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", I18n.locale)
    private val shortTime get() = DateTimeFormatter.ofPattern("d MMM yy · h:mm a", I18n.locale)
    private val short get() = DateTimeFormatter.ofPattern("d MMM yy", I18n.locale)
    private val day get() = DateTimeFormatter.ofPattern("d MMM", I18n.locale)
    private val month get() = DateTimeFormatter.ofPattern("MMMM yyyy", I18n.locale)

    private fun z(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())

    /** 13 Dec 2026, 10:29 PM */
    fun full(ms: Long): String = full.format(z(ms))

    /** 13 Dec 26 · 10:29 PM */
    fun shortTime(ms: Long): String = shortTime.format(z(ms))

    /** 13 Dec 26 */
    fun short(ms: Long): String = short.format(z(ms))

    /** 13 Dec */
    fun day(ms: Long): String = day.format(z(ms))

    /** December 2026 */
    fun month(ms: Long): String = month.format(z(ms))

    fun bytes(n: Long): String = when {
        n >= 1L shl 30 -> String.format(Locale.ENGLISH, "%.1f GB", n / (1L shl 30).toDouble())
        n >= 1L shl 20 -> String.format(Locale.ENGLISH, "%.1f MB", n / (1L shl 20).toDouble())
        n >= 1L shl 10 -> String.format(Locale.ENGLISH, "%.0f KB", n / (1L shl 10).toDouble())
        else -> "$n B"
    }
}
