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
    private val TIME_24H_FMT = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
    private val TIME_12H_FMT = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    private val WEEKDAY_FMT = DateTimeFormatter.ofPattern("EEE", Locale.US)
    private val MONTH_DAY_FMT = DateTimeFormatter.ofPattern("MMM d", Locale.US)
    private val MONTH_DAY_TIME_24H_FMT = DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.US)
    private val MONTH_DAY_TIME_12H_FMT = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.US)

    private val STANDALONE_24H_REGEX = Regex("""^(\d{1,2}):(\d{2})$""")
    private val STANDALONE_12H_REGEX = Regex("""^(\d{1,2}):(\d{2})\s*([AP]M)$""", RegexOption.IGNORE_CASE)
    private val EMBEDDED_12H_REGEX = Regex("""\b(\d{1,2}):(\d{2})\s*([AP]M)\b""", RegexOption.IGNORE_CASE)
    private val EMBEDDED_24H_REGEX = Regex("""\b(\d{1,2}):(\d{2})\b""")

    private const val MIN_VALID_EPOCH_MILLIS = 946_684_800_000L // 2000-01-01T00:00:00Z

    private val PLACEHOLDER_LABELS = setOf("now", "recent", "just now", "n/a", "none", "null", "0", "0.0")

    @Volatile
    var use24HourClock: Boolean = true

    private fun timeFmt(use24Hour: Boolean): DateTimeFormatter =
        if (use24Hour) TIME_24H_FMT else TIME_12H_FMT

    private fun monthDayTimeFmt(use24Hour: Boolean): DateTimeFormatter =
        if (use24Hour) MONTH_DAY_TIME_24H_FMT else MONTH_DAY_TIME_12H_FMT

    fun formatClockTime(
        epochMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        use24Hour: Boolean = use24HourClock,
    ): String {
        val zoned = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
        return timeFmt(use24Hour).format(zoned)
    }

    fun formatSmartTimestamp(
        raw: String?,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        use24Hour: Boolean = use24HourClock,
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
            return formatZonedRelative(zoned, today, use24Hour)
        }

        parseDateOnly(clean)?.let { date ->
            if (date.year < 2000) return ""
            return formatDateOnlyRelative(date, today)
        }

        // Preserve already-formatted human timestamps, adapting 12h/24h clock parts dynamically
        return formatForDisplay(clean, use24Hour)
    }

    fun formatMessageTimestamp(
        raw: String?,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        use24Hour: Boolean = use24HourClock,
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
                timeFmt(use24Hour).format(zoned)
            } else {
                monthDayTimeFmt(use24Hour).format(zoned)
            }
        }
        parseDateOnly(clean)?.let { date ->
            if (date.year < 2000) return ""
            return formatDateOnlyRelative(date, today)
        }
        return formatForDisplay(clean.take(20), use24Hour)
    }

    /**
     * Always includes calendar date alongside clock time (e.g. `Dec 14, 03:47` or `Dec 14, 3:47 AM`)
     * for release changelogs and audit logs where a bare clock time (`03:47`) is ambiguous.
     */
    fun formatDateAndTime(
        raw: String?,
        zoneId: ZoneId = ZoneId.systemDefault(),
        use24Hour: Boolean = use24HourClock,
    ): String {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return ""
        if (clean.lowercase(Locale.US) in PLACEHOLDER_LABELS) return ""
        clean.toDoubleOrNull()?.let { num ->
            if (num < 1_000_000_000.0) return ""
        }

        parseZonedDateTime(clean, zoneId)?.let { zoned ->
            if (zoned.toInstant().toEpochMilli() < MIN_VALID_EPOCH_MILLIS) return ""
            return monthDayTimeFmt(use24Hour).format(zoned)
        }
        parseDateOnly(clean)?.let { date ->
            if (date.year < 2000) return ""
            return MONTH_DAY_FMT.format(date)
        }
        return formatForDisplay(clean.take(24), use24Hour)
    }

    /**
     * Converts any already-formatted timestamp label (e.g. `14:35`, `2:35 PM`,
     * `Dec 13, 18:03`, `Dec 13, 6:03 PM`) into the user's active 12-hour or 24-hour style
     * so switching time format in Settings updates every visible screen immediately.
     */
    fun formatForDisplay(
        label: String,
        use24Hour: Boolean = use24HourClock,
    ): String {
        val trimmed = label.trim()
        if (trimmed.isEmpty() || ':' !in trimmed) return trimmed
        // First match explicit 12-hour tokens (e.g. "2:35 PM") so we don't partially rewrite them
        val match12 = EMBEDDED_12H_REGEX.find(trimmed)
        if (match12 != null) {
            val parsed = parse12HourPair(
                match12.groupValues[1],
                match12.groupValues[2],
                match12.groupValues[3],
            ) ?: return trimmed
            val replacement = formatHourMinute(parsed.first, parsed.second, use24Hour)
            return trimmed.replaceRange(match12.range, replacement)
        }
        val match24 = EMBEDDED_24H_REGEX.find(trimmed)
        if (match24 != null) {
            val hh = match24.groupValues[1].toIntOrNull()
            val mm = match24.groupValues[2].toIntOrNull()
            if (hh != null && mm != null && hh in 0..23 && mm in 0..59) {
                val replacement = formatHourMinute(hh, mm, use24Hour)
                return trimmed.replaceRange(match24.range, replacement)
            }
        }
        return trimmed
    }

    /**
     * Extracts just the clock time from a message timestamp label (e.g. `Dec 13, 18:03` -> `18:03` or `6:03 PM`).
     */
    fun extractDisplayClockTime(
        timestampLabel: String,
        use24Hour: Boolean = use24HourClock,
    ): String {
        val trimmed = timestampLabel.trim()
        if (trimmed.isEmpty() || ':' !in trimmed) return ""
        val match12 = EMBEDDED_12H_REGEX.find(trimmed)
        if (match12 != null) {
            val parsed = parse12HourPair(
                match12.groupValues[1],
                match12.groupValues[2],
                match12.groupValues[3],
            )
            if (parsed != null) return formatHourMinute(parsed.first, parsed.second, use24Hour)
        }
        val match24 = EMBEDDED_24H_REGEX.find(trimmed)
        if (match24 != null) {
            val hh = match24.groupValues[1].toIntOrNull()
            val mm = match24.groupValues[2].toIntOrNull()
            if (hh != null && mm != null && hh in 0..23 && mm in 0..59) {
                return formatHourMinute(hh, mm, use24Hour)
            }
        }
        return ""
    }

    private fun parse12HourPair(hourStr: String, minStr: String, amPm: String): Pair<Int, Int>? {
        val rawH = hourStr.toIntOrNull() ?: return null
        val mm = minStr.toIntOrNull() ?: return null
        if (rawH !in 1..12 || mm !in 0..59) return null
        val isPm = amPm.equals("PM", ignoreCase = true)
        val hh24 = when {
            isPm && rawH < 12 -> rawH + 12
            !isPm && rawH == 12 -> 0
            else -> rawH
        }
        return hh24 to mm
    }

    private fun parseClockTimeToken(token: String): Pair<Int, Int>? {
        val trimmed = token.trim()
        STANDALONE_12H_REGEX.matchEntire(trimmed)?.let { m ->
            return parse12HourPair(m.groupValues[1], m.groupValues[2], m.groupValues[3])
        }
        STANDALONE_24H_REGEX.matchEntire(trimmed)?.let { m ->
            val hh = m.groupValues[1].toIntOrNull() ?: return null
            val mm = m.groupValues[2].toIntOrNull() ?: return null
            if (hh in 0..23 && mm in 0..59) return hh to mm
        }
        return null
    }

    private fun formatHourMinute(hour24: Int, minute: Int, use24Hour: Boolean): String {
        val h = hour24.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        return if (use24Hour) {
            "%02d:%02d".format(Locale.US, h, m)
        } else {
            val suffix = if (h >= 12) "PM" else "AM"
            val h12 = when {
                h == 0 -> 12
                h > 12 -> h - 12
                else -> h
            }
            "%d:%02d %s".format(Locale.US, h12, m, suffix)
        }
    }

    /**
     * Parses raw ISO / epoch timestamps or formatted smart labels (`HH:mm`, `h:mm AM/PM`, `Today`,
     * `Yesterday`, `Mon`, `Dec 4`, `Dec 4, 18:52`, `Dec 4, 6:52 PM`) into epoch milliseconds
     * for unified chronological sorting.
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

        // Already-formatted HH:mm or h:mm AM/PM (today, or yesterday if >5m ahead of now)
        parseClockTimeToken(clean)?.let { (hh, mm) ->
            var candidate = today.atTime(hh, mm).atZone(zoneId)
            if (candidate.toInstant().toEpochMilli() > nowMillis + 5 * 60_000L) {
                candidate = candidate.minusDays(1)
            }
            return candidate.toInstant().toEpochMilli()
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

        // "MMM d, HH:mm", "MMM d, h:mm AM/PM", or "MMM d"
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
                val (hh, mm) = parseClockTimeToken(timePart) ?: (12 to 0)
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

    private fun formatZonedRelative(
        zoned: ZonedDateTime,
        today: LocalDate,
        use24Hour: Boolean,
    ): String {
        val date = zoned.toLocalDate()
        val daysAgo = ChronoUnit.DAYS.between(date, today)
        return when {
            daysAgo == 0L -> timeFmt(use24Hour).format(zoned)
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
