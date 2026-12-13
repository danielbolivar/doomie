package dev.hermes.android.core.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Honest timestamp formatting for Doomie Home rows, session lists, and chat messages.
 *
 * Rules:
 * - Never fabricates "Now" or "Recent" when there is no real timestamp.
 * - Today -> `HH:mm` (e.g. `18:52`)
 * - Yesterday -> `Yesterday`
 * - Last 2..6 days -> short weekday (e.g. `Mon`)
 * - Older -> short month + day (e.g. `Dec 4`)
 * - Missing / untouched -> `""` (UI hides the timestamp slot completely)
 */
object TimestampFormat {
    private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
    private val WEEKDAY_FMT = DateTimeFormatter.ofPattern("EEE", Locale.US)
    private val MONTH_DAY_FMT = DateTimeFormatter.ofPattern("MMM d", Locale.US)
    private val MONTH_DAY_TIME_FMT = DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.US)

    private const val MIN_VALID_EPOCH_MILLIS = 946_684_800_000L // 2000-01-01T00:00:00Z

    private val PLACEHOLDER_LABELS = setOf("now", "recent", "just now", "n/a", "none", "null", "0", "0.0")

    fun formatClockTime(
        epochMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val zoned = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
        return TIME_FMT.format(zoned)
    }

    fun formatSmartTimestamp(
        raw: String?,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return ""
        if (clean.lowercase(Locale.US) in PLACEHOLDER_LABELS) return ""
        clean.toDoubleOrNull()?.let { num ->
            if (num < 1_000_000_000.0) return ""
        }

        val nowZoned = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val today = nowZoned.toLocalDate()

        parseZonedDateTime(clean, zoneId)?.let { zoned ->
            if (zoned.toInstant().toEpochMilli() < MIN_VALID_EPOCH_MILLIS) return ""
            return formatZonedRelative(zoned, today)
        }

        parseDateOnly(clean)?.let { date ->
            if (date.year < 2000) return ""
            return formatDateOnlyRelative(date, today)
        }

        // Preserve already-formatted human timestamps (e.g. "18:52", "Yesterday", "Dec 4")
        return clean
    }

    fun formatMessageTimestamp(
        raw: String?,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return ""
        if (clean.lowercase(Locale.US) in PLACEHOLDER_LABELS) return ""
        clean.toDoubleOrNull()?.let { num ->
            if (num < 1_000_000_000.0) return ""
        }

        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        parseZonedDateTime(clean, zoneId)?.let { zoned ->
            if (zoned.toInstant().toEpochMilli() < MIN_VALID_EPOCH_MILLIS) return ""
            return if (zoned.toLocalDate() == today) {
                TIME_FMT.format(zoned)
            } else {
                MONTH_DAY_TIME_FMT.format(zoned)
            }
        }
        parseDateOnly(clean)?.let { date ->
            if (date.year < 2000) return ""
            return formatDateOnlyRelative(date, today)
        }
        return clean.take(16)
    }

    private fun formatZonedRelative(zoned: ZonedDateTime, today: LocalDate): String {
        val date = zoned.toLocalDate()
        val daysAgo = ChronoUnit.DAYS.between(date, today)
        return when {
            daysAgo == 0L -> TIME_FMT.format(zoned)
            daysAgo == 1L -> "Yesterday"
            daysAgo in 2L..6L -> WEEKDAY_FMT.format(zoned)
            else -> MONTH_DAY_FMT.format(zoned)
        }
    }

    private fun formatDateOnlyRelative(date: LocalDate, today: LocalDate): String {
        val daysAgo = ChronoUnit.DAYS.between(date, today)
        return when {
            daysAgo == 0L -> "Today"
            daysAgo == 1L -> "Yesterday"
            daysAgo in 2L..6L -> WEEKDAY_FMT.format(date)
            else -> MONTH_DAY_FMT.format(date)
        }
    }

    private fun parseZonedDateTime(raw: String, zoneId: ZoneId): ZonedDateTime? {
        // Numeric epoch seconds or milliseconds (including decimal seconds like 1733938200.5)
        raw.toDoubleOrNull()?.let { num ->
            if (num <= 0.0) return null
            if (num > 1_000_000_000.0) {
                val millis = if (num > 100_000_000_000.0) num.toLong() else (num * 1000.0).toLong()
                return Instant.ofEpochMilli(millis).atZone(zoneId)
            }
            return null
        }

        // ISO instant / offset datetime (e.g. 2026-12-12T18:52:10Z or 2026-12-12T18:52:10+00:00)
        runCatching { Instant.parse(raw).atZone(zoneId) }.getOrNull()?.let { return it }
        runCatching { OffsetDateTime.parse(raw).atZoneSameInstant(zoneId) }.getOrNull()?.let { return it }
        runCatching { ZonedDateTime.parse(raw).withZoneSameInstant(zoneId) }.getOrNull()?.let { return it }

        // ISO local datetime without zone (e.g. "2026-12-12T18:52:10" or "2026-12-12 18:52:10")
        val normalized = if (raw.length >= 16 && raw[10] == ' ') {
            raw.substring(0, 10) + "T" + raw.substring(11)
        } else {
            raw
        }
        return runCatching { LocalDateTime.parse(normalized).atZone(zoneId) }.getOrNull()
    }

    private fun parseDateOnly(raw: String): LocalDate? {
        if (raw.length == 10 && raw[4] == '-' && raw[7] == '-') {
            return runCatching { LocalDate.parse(raw) }.getOrNull()
        }
        return null
    }
}
