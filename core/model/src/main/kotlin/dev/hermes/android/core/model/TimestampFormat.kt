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

    /**
     * Parses raw ISO / epoch timestamps or formatted smart labels (`HH:mm`, `Today`, `Yesterday`,
     * `Mon`, `Dec 4`, `Dec 4, 18:52`) into epoch milliseconds for unified chronological sorting.
     */
    fun parseEpochMillis(
        raw: String?,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return null
        if (clean.lowercase(Locale.US) in PLACEHOLDER_LABELS) return null

        parseZonedDateTime(clean, zoneId)?.let { zoned ->
            val millis = zoned.toInstant().toEpochMilli()
            return if (millis >= MIN_VALID_EPOCH_MILLIS) millis else null
        }
        parseDateOnly(clean)?.let { date ->
            return if (date.year >= 2000) date.atStartOfDay(zoneId).toInstant().toEpochMilli() else null
        }

        val nowZoned = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val today = nowZoned.toLocalDate()

        // Already-formatted HH:mm (today, or yesterday if >5m ahead of now)
        if (clean.length == 5 && clean[2] == ':') {
            val hh = clean.substring(0, 2).toIntOrNull()
            val mm = clean.substring(3, 5).toIntOrNull()
            if (hh != null && mm != null && hh in 0..23 && mm in 0..59) {
                var candidate = today.atTime(hh, mm).atZone(zoneId)
                if (candidate.toInstant().toEpochMilli() > nowMillis + 5 * 60_000L) {
                    candidate = candidate.minusDays(1)
                }
                return candidate.toInstant().toEpochMilli()
            }
        }

        if (clean.equals("Today", ignoreCase = true)) {
            return today.atStartOfDay(zoneId).toInstant().toEpochMilli()
        }
        if (clean.equals("Yesterday", ignoreCase = true)) {
            return today.minusDays(1).atTime(23, 59).atZone(zoneId).toInstant().toEpochMilli()
        }

        // Short weekday ("Mon" .. "Sun") -> most recent matching day within last 2..7 days
        for (daysAgo in 1L..7L) {
            val d = today.minusDays(daysAgo)
            if (WEEKDAY_FMT.format(d).equals(clean, ignoreCase = true)) {
                return d.atTime(23, 59).atZone(zoneId).toInstant().toEpochMilli()
            }
        }

        // "MMM d, HH:mm" or "MMM d"
        val monthMap = mapOf(
            "jan" to 1, "feb" to 2, "mar" to 3, "apr" to 4, "may" to 5, "jun" to 6,
            "jul" to 7, "aug" to 8, "sep" to 9, "oct" to 10, "nov" to 11, "dec" to 12,
        )
        val parts = clean.split(",", limit = 2)
        val dateTokens = parts[0].trim().split(" ").filter { it.isNotBlank() }
        if (dateTokens.size == 2) {
            val month = monthMap[dateTokens[0].lowercase(Locale.US)]
            val day = dateTokens[1].toIntOrNull()
            if (month != null && day != null && day in 1..31) {
                val timePart = parts.getOrNull(1)?.trim().orEmpty()
                val hh = timePart.takeIf { it.length == 5 && it[2] == ':' }?.substring(0, 2)?.toIntOrNull() ?: 12
                val mm = timePart.takeIf { it.length == 5 && it[2] == ':' }?.substring(3, 5)?.toIntOrNull() ?: 0
                val candidate = runCatching {
                    var dt = LocalDate.of(today.year, month, day).atTime(hh.coerceIn(0, 23), mm.coerceIn(0, 59)).atZone(zoneId)
                    if (dt.toInstant().toEpochMilli() > nowMillis + 24 * 60 * 60_000L) {
                        dt = LocalDate.of(today.year - 1, month, day).atTime(hh.coerceIn(0, 23), mm.coerceIn(0, 59)).atZone(zoneId)
                    }
                    dt.toInstant().toEpochMilli()
                }.getOrNull()
                if (candidate != null) return candidate
            }
        }
        return null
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
