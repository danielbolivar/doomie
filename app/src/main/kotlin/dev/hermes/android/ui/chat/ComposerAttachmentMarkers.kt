package dev.hermes.android.ui.chat

import androidx.compose.runtime.Immutable
import dev.hermes.android.core.model.KanbanStage

/**
 * Kanban card staged in a chat composer via `/kanban` (K1) or long-press `Share to agent`.
 * Held per session key in [dev.hermes.android.data.AppUiState.stagedKanbanTasksBySession] so
 * it never auto-sends and survives screen transitions cleanly.
 */
@Immutable
data class StagedKanbanTask(
    val projectId: String,
    val projectLabel: String,
    val taskId: String,
    val title: String,
    val stage: KanbanStage,
    val branch: String = "",
    val description: String = "",
)

@Immutable
data class ParsedKanbanCard(
    val projectId: String,
    val taskId: String,
    val stage: KanbanStage,
    val projectLabel: String,
    val branch: String,
    val title: String,
    val description: String = "",
)

@Immutable
data class ParsedKanbanMessage(
    val cards: List<ParsedKanbanCard>,
    val bodyText: String,
)

object KanbanMessageCodec {
    private val CARD_LINE_REGEX = Regex("""^\[\[kanban:([^|\]]*)\|([^|\]]*)\|([^|\]]*)\|([^|\]]*)\|([^|\]]*)\|([^\]]*)]]$""")
    private val DESC_LINE_REGEX = Regex("""^\[\[kanban-desc:([^\]]*)]]$""")

    private fun sanitizeField(raw: String): String = raw
        .replace("|", "/")
        .replace("[[", "(")
        .replace("]]", ")")
        .replace("\r", " ")
        .replace("\n", " ")
        .trim()

    fun encode(tasks: List<StagedKanbanTask>, userText: String): String {
        if (tasks.isEmpty()) return userText.trim()
        val lines = mutableListOf<String>()
        tasks.forEach { task ->
            val header = listOf(
                sanitizeField(task.projectId),
                sanitizeField(task.taskId),
                sanitizeField(task.stage.wireValue),
                sanitizeField(task.projectLabel),
                sanitizeField(task.branch),
                sanitizeField(task.title),
            ).joinToString("|")
            lines += "[[kanban:$header]]"
            val desc = sanitizeField(task.description).take(260)
            if (desc.isNotBlank()) {
                lines += "[[kanban-desc:$desc]]"
            }
        }
        val cleanBody = userText.trim()
        if (cleanBody.isNotEmpty()) {
            lines += cleanBody
        }
        return lines.joinToString("\n")
    }

    fun parse(rawText: String): ParsedKanbanMessage {
        if (!rawText.contains("[[kanban:")) {
            return ParsedKanbanMessage(cards = emptyList(), bodyText = rawText)
        }
        val cards = mutableListOf<ParsedKanbanCard>()
        val bodyLines = mutableListOf<String>()
        for (line in rawText.lines()) {
            val trimmed = line.trim()
            val cardMatch = CARD_LINE_REGEX.matchEntire(trimmed)
            if (cardMatch != null) {
                cards += ParsedKanbanCard(
                    projectId = cardMatch.groupValues[1].trim(),
                    taskId = cardMatch.groupValues[2].trim(),
                    stage = KanbanStage.fromWire(cardMatch.groupValues[3].trim()),
                    projectLabel = cardMatch.groupValues[4].trim(),
                    branch = cardMatch.groupValues[5].trim(),
                    title = cardMatch.groupValues[6].trim(),
                )
                continue
            }
            val descMatch = DESC_LINE_REGEX.matchEntire(trimmed)
            if (descMatch != null && cards.isNotEmpty()) {
                val last = cards.removeAt(cards.lastIndex)
                cards += last.copy(description = descMatch.groupValues[1].trim())
                continue
            }
            bodyLines += line
        }
        return ParsedKanbanMessage(
            cards = cards,
            bodyText = bodyLines.joinToString("\n").trim(),
        )
    }
}

/**
 * Pure helper for `A3` inline attachment tokens (`⟦1⟧`, `⟦2⟧`, ...) embedded directly inside
 * the composer and sent user bubbles so each photo/file stays anchored to the exact moment
 * in the sentence where the user referenced it, and can be smoothly long-press dragged.
 */
data class InlineAttachmentToken(
    val oneBasedIndex: Int,
    val start: Int,
    val end: Int,
)

object InlineAttachmentMarkers {
    private val TOKEN_REGEX = Regex("""⟦(\d+)⟧""")
    private val MULTI_SPACES = Regex(""" {2,}""")

    fun tokenFor(oneBasedIndex: Int): String = "⟦$oneBasedIndex⟧"

    fun findTokens(text: String): List<InlineAttachmentToken> {
        if (text.isEmpty() || '⟦' !in text) return emptyList()
        return TOKEN_REGEX.findAll(text).mapNotNull { match ->
            val idx = match.groupValues[1].toIntOrNull() ?: return@mapNotNull null
            if (idx <= 0) return@mapNotNull null
            InlineAttachmentToken(
                oneBasedIndex = idx,
                start = match.range.first,
                end = match.range.last + 1,
            )
        }.toList()
    }

    fun insertTokenAt(text: String, cursor: Int, oneBasedIndex: Int): Pair<String, Int> {
        val safeCursor = cursor.coerceIn(0, text.length)
        val before = text.substring(0, safeCursor)
        val after = text.substring(safeCursor)
        val needsLeadingSpace = before.isNotEmpty() && !before.last().isWhitespace()
        val needsTrailingSpace = after.isEmpty() || !after.first().isWhitespace()
        val token = tokenFor(oneBasedIndex)
        val inserted = buildString {
            if (needsLeadingSpace) append(' ')
            append(token)
            if (needsTrailingSpace) append(' ')
        }
        val nextText = before + inserted + after
        return nextText to (safeCursor + inserted.length)
    }

    fun removeTokenAndRenumber(text: String, removedOneBasedIndex: Int): String {
        if (!text.contains("⟦")) return text
        val replaced = TOKEN_REGEX.replace(text) { match ->
            val idx = match.groupValues[1].toIntOrNull() ?: return@replace match.value
            when {
                idx == removedOneBasedIndex -> ""
                idx > removedOneBasedIndex -> tokenFor(idx - 1)
                else -> match.value
            }
        }
        return normalizeSpacing(replaced)
    }

    /**
     * Strips all inline `⟦N⟧` attachment markers from [text] and normalizes surrounding spaces
     * so raw Unicode bracket tokens never leak into backend prompts or attachment-less bubbles.
     */
    fun stripAllTokens(text: String): String {
        if (!text.contains("⟦")) return text.trim()
        val stripped = TOKEN_REGEX.replace(text, "")
        return normalizeSpacing(stripped).trim()
    }

    /**
     * Formats composer text for backend submission (`submitPrompt`, `steerSession`, `sendGroupMessage`):
     * removes raw `⟦N⟧` UI markers cleanly while preserving the user's actual message text.
     */
    fun formatForBackendPrompt(text: String, attachmentCount: Int): String {
        val cleaned = stripAllTokens(text)
        if (cleaned.isNotEmpty() || attachmentCount <= 0) return cleaned
        return if (attachmentCount == 1) {
            "Please review the attached file."
        } else {
            "Please review the $attachmentCount attached files."
        }
    }

    /**
     * Smoothly repositions `⟦oneBasedIndex⟧` from its current offset to the nearest natural word
     * boundary around [targetCharOffset] (computed from `TextLayoutResult.getOffsetForPosition`).
     */
    fun moveTokenToOffset(text: String, oneBasedIndex: Int, targetCharOffset: Int): String {
        val tokens = findTokens(text)
        val moving = tokens.firstOrNull { it.oneBasedIndex == oneBasedIndex } ?: return text
        val clampedTarget = targetCharOffset.coerceIn(0, text.length)
        if (clampedTarget in moving.start..moving.end) return text

        // Strip moving token first and compute equivalent insertion offset in stripped string.
        val rawBefore = text.substring(0, moving.start)
        val rawAfter = text.substring(moving.end)
        val removedLen = moving.end - moving.start
        val adjustedRawTarget = if (clampedTarget > moving.end) {
            (clampedTarget - removedLen).coerceIn(0, rawBefore.length + rawAfter.length)
        } else {
            clampedTarget.coerceIn(0, rawBefore.length)
        }
        val stripped = rawBefore + rawAfter

        // Snap to a clean word boundary if target lands mid-word so tokens never split words in half.
        val snapped = snapToWordBoundary(stripped, adjustedRawTarget)
        val (rebuilt, _) = insertTokenAt(stripped, snapped, oneBasedIndex)
        return normalizeSpacing(rebuilt)
    }

    private fun snapToWordBoundary(text: String, offset: Int): Int {
        val pos = offset.coerceIn(0, text.length)
        if (pos == 0 || pos == text.length) return pos
        if (text[pos].isWhitespace() || text[pos - 1].isWhitespace()) return pos
        var left = pos
        while (left > 0 && !text[left - 1].isWhitespace()) left--
        var right = pos
        while (right < text.length && !text[right].isWhitespace()) right++
        return if (pos - left <= right - pos) left else right
    }

    private fun normalizeSpacing(input: String): String {
        val lines = input.split('\n').map { line ->
            MULTI_SPACES.replace(line, " ").trimStart()
        }
        return lines.joinToString("\n")
    }
}

/**
 * Returns the start index of an active `/kanban` (or prefix `/k`..`/kanban`) slash trigger
 * immediately preceding [cursor] in [text], or null if not active.
 */
fun findActiveKanbanSlashTriggerStart(text: String, cursor: Int): Int? {
    val safeCursor = cursor.coerceIn(0, text.length)
    if (safeCursor == 0 || '/' !in text) return null
    val slashIdx = text.lastIndexOf('/', startIndex = safeCursor - 1)
    if (slashIdx < 0) return null
    if (slashIdx > 0 && !text[slashIdx - 1].isWhitespace()) return null
    val cmdLen = safeCursor - (slashIdx + 1)
    if (cmdLen <= 0 || cmdLen > 6) return null
    for (i in slashIdx + 1 until safeCursor) {
        if (text[i].isWhitespace()) return null
    }
    return if ("kanban".regionMatches(0, text, slashIdx + 1, cmdLen, ignoreCase = true)) slashIdx else null
}
