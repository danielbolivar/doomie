package dev.hermes.android.ui.chat

import androidx.compose.runtime.Immutable

enum class KanbanNotificationStatus {
    COMPLETED,
    BLOCKED,
    FAILED,
    REVIEW,
    OTHER,
}

@Immutable
data class KanbanTaskNotification(
    val taskId: String,
    val status: KanbanNotificationStatus,
    val rawStatus: String,
    val title: String,
    val assignee: String,
    val board: String,
    val result: String,
) {
    /** Formatted assignee handle guaranteed to carry a single leading `@`, or empty if absent. */
    val displayAssignee: String
        get() {
            val trimmed = assignee.trim()
            if (trimmed.isEmpty()) return ""
            return if (trimmed.startsWith("@")) trimmed else "@$trimmed"
        }
}

/**
 * Parses automated Hermes `[kanban]` task-status notifications persisted in chat history
 * (e.g. `[kanban] Task t_67102db7 completed.\nTitle: ...\nAssignee: @winpos\nBoard: ...\nResult: ...`)
 * into structured UI data while stripping internal agent prompt boilerplate.
 *
 * Returns `null` for normal chat messages or malformed inputs so callers fall back cleanly
 * to standard message rendering.
 */
object KanbanNotificationParser {

    private val HEADER_REGEX = Regex(
        pattern = """^\[kanban\]\s+Task\s+(\S+)\s+(.+?)\s*\.?\s*$""",
        option = RegexOption.IGNORE_CASE,
    )

    private val TITLE_FIELD_REGEX = Regex("""^Title\s*:\s*(.*)$""", RegexOption.IGNORE_CASE)
    private val ASSIGNEE_FIELD_REGEX = Regex("""^Assignee\s*:\s*(.*)$""", RegexOption.IGNORE_CASE)
    private val BOARD_FIELD_REGEX = Regex("""^Board\s*:\s*(.*)$""", RegexOption.IGNORE_CASE)
    private val RESULT_FIELD_REGEX = Regex(
        """^(?:Result|Summary|Error|Reason|Blocker|Details)\s*:\s*(.*)$""",
        RegexOption.IGNORE_CASE,
    )

    private val CHECK_NEXT_STEP_REGEX = Regex(
        """^Check the (?:result|blocker|failure|output)\s+(?:or|and)\s+decide the next step\.?$""",
        RegexOption.IGNORE_CASE,
    )

    private const val AUTO_NOTIFICATION_PREFIX = "This is an automatic task-status notification"

    fun isKanbanNotification(raw: String?): Boolean = parse(raw) != null

    fun parse(raw: String?): KanbanTaskNotification? {
        if (raw.isNullOrBlank()) return null

        val normalized = raw.replace("\r\n", "\n").replace('\r', '\n')
        val lines = normalized.split('\n')
        val headerIndex = lines.indexOfFirst { it.isNotBlank() }
        if (headerIndex < 0) return null

        val headerLine = lines[headerIndex].trim()
        val headerMatch = HEADER_REGEX.matchEntire(headerLine) ?: return null

        val taskId = headerMatch.groupValues[1].trim().trimEnd('.', ',', ':')
        val rawStatus = headerMatch.groupValues[2]
            .trim()
            .trimEnd('.', '!', ':')
            .replace(Regex("""\s+"""), " ")

        if (taskId.isEmpty() || rawStatus.isEmpty() || rawStatus.length > 40) return null

        var title = ""
        var assignee = ""
        var board = ""
        var hasStructuredField = false
        var inResultSection = false
        val resultLines = mutableListOf<String>()
        val fallbackBodyLines = mutableListOf<String>()

        for (i in (headerIndex + 1) until lines.size) {
            val line = lines[i]
            val trimmed = line.trim()

            // Stop at the trailing internal agent instruction paragraph
            if (trimmed.startsWith(AUTO_NOTIFICATION_PREFIX, ignoreCase = true)) {
                break
            }

            // Always strip the intermediate prompt boilerplate line
            if (CHECK_NEXT_STEP_REGEX.matches(trimmed)) {
                continue
            }

            if (!inResultSection) {
                if (trimmed.isEmpty()) continue

                val titleMatch = TITLE_FIELD_REGEX.matchEntire(trimmed)
                if (titleMatch != null && title.isEmpty()) {
                    title = titleMatch.groupValues[1].trim()
                    hasStructuredField = true
                    continue
                }

                val assigneeMatch = ASSIGNEE_FIELD_REGEX.matchEntire(trimmed)
                if (assigneeMatch != null && assignee.isEmpty()) {
                    assignee = assigneeMatch.groupValues[1].trim()
                    hasStructuredField = true
                    continue
                }

                val boardMatch = BOARD_FIELD_REGEX.matchEntire(trimmed)
                if (boardMatch != null && board.isEmpty()) {
                    board = boardMatch.groupValues[1].trim()
                    hasStructuredField = true
                    continue
                }

                val resultMatch = RESULT_FIELD_REGEX.matchEntire(trimmed)
                if (resultMatch != null) {
                    inResultSection = true
                    hasStructuredField = true
                    val firstChunk = resultMatch.groupValues[1].trim()
                    if (firstChunk.isNotEmpty() &&
                        !firstChunk.startsWith(AUTO_NOTIFICATION_PREFIX, ignoreCase = true)
                    ) {
                        resultLines += firstChunk
                    }
                    continue
                }

                fallbackBodyLines += line.trimEnd()
            } else {
                resultLines += line.trimEnd()
            }
        }

        if (!hasStructuredField) return null

        val chosenBody = if (inResultSection) resultLines else fallbackBodyLines
        val cleanResult = cleanBodyLines(chosenBody)

        return KanbanTaskNotification(
            taskId = taskId,
            status = classifyStatus(rawStatus),
            rawStatus = rawStatus,
            title = title,
            assignee = assignee,
            board = board,
            result = cleanResult,
        )
    }

    private fun cleanBodyLines(lines: List<String>): String {
        if (lines.isEmpty()) return ""
        var start = 0
        var end = lines.lastIndex
        while (start <= end && lines[start].isBlank()) start++
        while (end >= start && lines[end].isBlank()) end--
        if (start > end) return ""

        val compacted = ArrayList<String>(end - start + 1)
        var consecutiveBlanks = 0
        for (i in start..end) {
            val l = lines[i]
            if (l.isBlank()) {
                consecutiveBlanks++
                if (consecutiveBlanks <= 1) {
                    compacted += ""
                }
            } else {
                consecutiveBlanks = 0
                compacted += l
            }
        }
        return compacted.joinToString("\n").trim()
    }

    private fun classifyStatus(rawStatus: String): KanbanNotificationStatus {
        val normalized = rawStatus
            .trim()
            .lowercase()
            .replace('_', ' ')
            .replace('-', ' ')
            .replace(Regex("""\s+"""), " ")

        return when {
            normalized == "completed" ||
                normalized == "complete" ||
                normalized == "done" ||
                normalized == "finished" ||
                normalized == "succeeded" ||
                normalized == "passed" ||
                normalized.endsWith(" completed") ||
                normalized.endsWith(" done") -> KanbanNotificationStatus.COMPLETED

            normalized == "failed" ||
                normalized == "fail" ||
                normalized == "error" ||
                normalized == "errored" ||
                normalized == "crashed" ||
                normalized.contains("failed") ||
                normalized.contains("error") -> KanbanNotificationStatus.FAILED

            normalized == "blocked" ||
                normalized == "stuck" ||
                normalized == "waiting" ||
                normalized == "paused" ||
                normalized.contains("blocked") -> KanbanNotificationStatus.BLOCKED

            normalized == "review" ||
                normalized == "in review" ||
                normalized == "needs review" ||
                normalized == "ready for review" ||
                normalized.contains("review") -> KanbanNotificationStatus.REVIEW

            else -> KanbanNotificationStatus.OTHER
        }
    }
}
