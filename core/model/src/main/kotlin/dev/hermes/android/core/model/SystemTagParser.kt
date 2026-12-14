package dev.hermes.android.core.model

enum class SystemEyebrowKind {
    URGENT,
    CRON_BRIEF,
    DOMAIN_ALERT,
}

data class ParsedSystemTagHeader(
    val kind: SystemEyebrowKind,
    val primaryLabel: String,
    val secondaryLabels: List<String> = emptyList(),
    val bodyMarkdown: String,
)

/**
 * Extracts leading human-facing bracketed prefixes/envelopes (`[URGENT]`, `[URGENT][Career]`,
 * `[Cronjob "Morning Executive Brief" output ...]`, `[Career]`, `[Ops]`, `[Finance]`, etc.) so
 * Doomie renders them with the clean flat-Tinta `D2` Editorial Eyebrow & Dot style instead of raw
 * bracket syntax.
 */
object SystemTagParser {

    // Matches: [Cronjob "Morning Executive Brief" output — delivered at 08:00]
    //          [Cronjob "Morning Executive Brief"]
    //          [Cronjob: Morning Executive Brief]
    private val CRONJOB_ENVELOPE_REGEX = Regex(
        pattern = """^\s*\[Cronjob\s+(?:"([^"\n]{1,96})"|'([^'\n]{1,96})'|:\s*([^\]\n]{1,96}))[^\]\n]*\]\s*:?\s*([\s\S]*)$""",
        option = RegexOption.IGNORE_CASE,
    )

    // Matches leading chained bracket tags like `[URGENT][Career]` or `[URGENT] [Ops]:`
    private val SINGLE_LEADING_TAG_REGEX = Regex(
        pattern = """\[([A-Za-z][A-Za-z0-9 _/-]{1,28})\](?!\()""",
    )

    private val KNOWN_DOMAIN_TAGS = setOf(
        "career",
        "finance",
        "health",
        "ops",
        "security",
        "winpos",
        "alert",
        "warning",
        "critical",
        "important",
        "info",
        "brief",
        "digest",
        "update",
        "routine",
        "calendar",
        "email",
        "mail",
        "monitor",
        "devops",
        "infra",
        "personal",
        "work",
        "family",
    )

    private val IGNORED_CONTROL_TAGS = setOf(
        "silent",
        "no_reply",
        "no reply",
        "no reply needed",
    )

    private val cacheLock = Any()
    private val cache = object : LinkedHashMap<String, ParsedSystemTagHeader?>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ParsedSystemTagHeader?>?): Boolean =
            size > 160
    }

    fun parse(rawText: String?): ParsedSystemTagHeader? {
        if (rawText.isNullOrBlank()) return null
        val trimmed = rawText.trimStart()
        if (!trimmed.startsWith("[") || trimmed.startsWith("[[")) return null
        if (rawText.length <= 24_000) {
            synchronized(cacheLock) {
                if (cache.containsKey(rawText)) return cache[rawText]
            }
        }
        val parsed = parseUncached(trimmed)
        if (rawText.length <= 24_000) {
            synchronized(cacheLock) {
                cache[rawText] = parsed
            }
        }
        return parsed
    }

    private fun parseUncached(trimmed: String): ParsedSystemTagHeader? {

        // 1. [Cronjob "<name>" output ...]
        CRONJOB_ENVELOPE_REGEX.matchEntire(trimmed)?.let { match ->
            val jobName = match.groupValues[1]
                .ifBlank { match.groupValues[2] }
                .ifBlank { match.groupValues[3] }
                .trim()
            val body = match.groupValues[4].trim()
            if (jobName.isNotEmpty() && body.isNotEmpty()) {
                return ParsedSystemTagHeader(
                    kind = SystemEyebrowKind.CRON_BRIEF,
                    primaryLabel = jobName,
                    bodyMarkdown = body,
                )
            }
        }

        // 2. Leading chained [Tag][Tag2] prefixes (e.g. [URGENT][Career] or [Ops] ...)
        val tags = mutableListOf<String>()
        var cursor = 0
        while (cursor < trimmed.length && tags.size < 4) {
            while (cursor < trimmed.length && trimmed[cursor] == ' ') cursor++
            if (cursor >= trimmed.length || trimmed[cursor] != '[' || trimmed.startsWith("[[", cursor)) break
            val match = SINGLE_LEADING_TAG_REGEX.matchAt(trimmed, cursor) ?: break
            val tagText = match.groupValues[1].trim()
            if (tagText.lowercase() in IGNORED_CONTROL_TAGS) return null
            tags += tagText
            cursor = match.range.last + 1
        }
        if (tags.isEmpty()) return null

        // Skip optional separator punctuation right after the last bracket tag (e.g. `:` or `-` or newline)
        var bodyStart = cursor
        while (bodyStart < trimmed.length && trimmed[bodyStart] in " \t:-–—") {
            bodyStart++
        }
        if (bodyStart < trimmed.length && trimmed[bodyStart] == '\n') {
            bodyStart++
        }
        val body = trimmed.substring(bodyStart).trim()
        if (body.isEmpty()) return null

        val urgentIdx = tags.indexOfFirst {
            it.equals("urgent", ignoreCase = true) || it.equals("critical", ignoreCase = true)
        }
        if (urgentIdx >= 0) {
            val others = tags.filterIndexed { idx, _ -> idx != urgentIdx }
            return ParsedSystemTagHeader(
                kind = SystemEyebrowKind.URGENT,
                primaryLabel = tags[urgentIdx],
                secondaryLabels = others,
                bodyMarkdown = body,
            )
        }

        // Standalone non-urgent tag(s): require either a known domain/alert keyword OR 2+ chained tags
        val hasKnownDomain = tags.any { it.lowercase() in KNOWN_DOMAIN_TAGS }
        if (!hasKnownDomain && tags.size < 2) return null

        return ParsedSystemTagHeader(
            kind = SystemEyebrowKind.DOMAIN_ALERT,
            primaryLabel = tags.first(),
            secondaryLabels = tags.drop(1),
            bodyMarkdown = body,
        )
    }
}
