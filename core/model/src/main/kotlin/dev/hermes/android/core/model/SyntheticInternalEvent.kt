package dev.hermes.android.core.model

enum class SyntheticEventKind {
    ASYNC_DELEGATION,
    BACKGROUND_PROCESS,
    CONTEXT_COMPACTION,
    CRON_OR_OUT_OF_BAND,
    SYSTEM_NOTICE,
}

data class SyntheticInternalEvent(
    val kind: SyntheticEventKind,
    val headerTag: String,
    val durationHint: String? = null,
    val countHint: Int? = null,
    val isFailure: Boolean = false,
    val detailBody: String = "",
)

/**
 * Classifies machine-authored scaffolding messages persisted by Hermes Agent with `role = "user"`
 * (async delegation callbacks, background process watchers, context compaction handoffs,
 * model-switch notices, out-of-band/cron wakes, internal notifications, and skill pruning markers)
 * so Doomie never renders them as raw user chat bubbles or leaks them into Home previews/search.
 */
object SyntheticInternalEventClassifier {

    private val ASYNC_DELEGATION_PREFIXES = listOf(
        "[ASYNC DELEGATION",
    )

    private val ASYNC_DELEGATION_COUNT_REGEX = Regex(
        """^\s*\[\s*IMPORTANT:\s*(\d+)\s+background\s+subagent\s+delegation""",
        RegexOption.IGNORE_CASE,
    )

    private val ASYNC_PROSE_REGEX = Regex(
        """^\s*A background (?:fan-out of (\d+) subagent\(s\)|subagent) you dispatched earlier has finished\.""",
        RegexOption.IGNORE_CASE,
    )

    private val BACKGROUND_PROCESS_PREFIXES = listOf(
        "[IMPORTANT: Background",
        "[SYSTEM: Background process",
    )

    private val BACKGROUND_PROCESS_COUNT_REGEX = Regex(
        """^\s*\[\s*IMPORTANT:\s*(\d+)\s+background\s+process""",
        RegexOption.IGNORE_CASE,
    )

    private val CONTEXT_COMPACTION_PREFIXES = listOf(
        "[CONTEXT COMPACTION",
        "[CONTEXT SUMMARY]:",
        "[CONTEXT ",
        "[PRIOR CONTEXT",
        "[Planning state preserved",
        "[Your active task list",
        "[SUMMARY TRUNCATED",
    )

    private val CRON_OR_OOB_PREFIXES = listOf(
        "[OUT-OF-BAND",
        "Cronjob Response:",
        "[CRON_FAILURE]",
        "[CRON_",
        "[CRON ",
    )

    private val SYSTEM_NOTICE_PREFIXES = listOf(
        "[SYSTEM]",
        "[SYSTEM:",
        "[System:",
        "[System note:",
        "[SYSTEM NOTICE",
        "[Runtime note:",
        "[SKILL_PRUNED:",
        "[INTERNAL NOTIFICATION",
        "[IMPORTANT: The user has invoked",
        "[IMPORTANT: The \"",
        "[IMPORTANT: The following skill",
        "[IMPORTANT: You are running as a scheduled cron job",
        "[IMPORTANT: this is a one-shot run",
    )

    private val DURATION_AGO_REGEX = Regex("""\((\d+\s*(?:ms|s|m|h)(?:\s*\d+\s*s)?)\s+ago\)""", RegexOption.IGNORE_CASE)
    private val LEADING_BRACKET_HEADER_REGEX = Regex("""^\[([^\]]{2,140})\]""")

    fun isSynthetic(text: String?): Boolean = classify(text) != null

    fun classify(text: String?): SyntheticInternalEvent? {
        if (text.isNullOrBlank()) return null
        val trimmed = text.trimStart()

        val asyncCountMatch = ASYNC_DELEGATION_COUNT_REGEX.find(trimmed)
        val asyncProseMatch = ASYNC_PROSE_REGEX.find(trimmed)
        val bgCountMatch = BACKGROUND_PROCESS_COUNT_REGEX.find(trimmed)

        val kind = when {
            ASYNC_DELEGATION_PREFIXES.any { trimmed.startsWith(it, ignoreCase = true) } ||
                asyncCountMatch != null ||
                asyncProseMatch != null -> SyntheticEventKind.ASYNC_DELEGATION

            BACKGROUND_PROCESS_PREFIXES.any { trimmed.startsWith(it, ignoreCase = true) } ||
                bgCountMatch != null -> SyntheticEventKind.BACKGROUND_PROCESS

            CONTEXT_COMPACTION_PREFIXES.any { trimmed.startsWith(it, ignoreCase = true) } ->
                SyntheticEventKind.CONTEXT_COMPACTION

            CRON_OR_OOB_PREFIXES.any { trimmed.startsWith(it, ignoreCase = true) } ->
                SyntheticEventKind.CRON_OR_OUT_OF_BAND

            SYSTEM_NOTICE_PREFIXES.any { trimmed.startsWith(it, ignoreCase = true) } ->
                SyntheticEventKind.SYSTEM_NOTICE

            else -> return null
        }

        val countHint = asyncCountMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: asyncProseMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: bgCountMatch?.groupValues?.getOrNull(1)?.toIntOrNull()

        val firstLine = trimmed.lineSequence().firstOrNull().orEmpty().trim()
        val headerTag = LEADING_BRACKET_HEADER_REGEX.find(firstLine)?.groupValues?.getOrNull(1)?.trim()
            ?: firstLine.take(72)
        val durationHint = DURATION_AGO_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.trim()
        val isFailure = firstLine.contains("FAILED", ignoreCase = true) ||
            firstLine.contains("FAILURE", ignoreCase = true) ||
            firstLine.contains("ERROR", ignoreCase = true)

        val detailBody = trimmed.lines()
            .drop(if (firstLine.startsWith("[")) 1 else 0)
            .joinToString("\n")
            .trim()
            .ifBlank { trimmed }

        return SyntheticInternalEvent(
            kind = kind,
            headerTag = headerTag,
            durationHint = durationHint,
            countHint = countHint,
            isFailure = isFailure,
            detailBody = detailBody,
        )
    }
}
