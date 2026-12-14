package dev.hermes.android.core.model

/**
 * Strips Markdown formatting syntax (`**`, `*`, `__`, `_`, `~~`, `` ` ``, `#`, `>`, lists,
 * links, images, fenced code blocks, and Hermes `:::preview` / `MEDIA:` directives) so chat
 * previews, session rows, Home rows, routines summaries, and home-screen widgets show clean,
 * human-readable plain text with zero leaked formatting punctuation.
 */
object PreviewTextFormatter {
    private val DIRECTIVE_BLOCK = Regex("""(?ms)^:{3,}\s*\w+[^\n]*\n.*?^:{3,}\s*$""")
    private val MEDIA_DIRECTIVE_LINE = Regex("""(?m)^\s*MEDIA:\S+.*$""")
    private val KANBAN_CARD_LINE = Regex("""(?m)^\s*\[\[kanban:[^|\]]*\|[^|\]]*\|[^|\]]*\|[^|\]]*\|[^|\]]*\|([^\]]*)]]\s*$""")
    private val KANBAN_DESC_LINE = Regex("""(?m)^\s*\[\[kanban-desc:[^\]]*]]\s*$""")
    private val INLINE_ATTACHMENT_MARKER = Regex("""⟦\d+⟧""")
    private val CODE_FENCE_LINE = Regex("""^\s*(?:```|~~~).*$""")
    private val HORIZONTAL_RULE = Regex("""^\s*([-*_])(?:\s*\1){2,}\s*$""")
    private val HEADING_PREFIX = Regex("""^\s{0,3}#{1,6}\s+""")
    private val QUOTE_PREFIX = Regex("""^\s*(?:>\s?)+""")
    private val TASK_LIST_PREFIX = Regex("""^\s*[-*+]\s+\[[xX ]]\s+""")
    private val BULLET_PREFIX = Regex("""^\s*[-*+•]\s+""")
    private val IMAGE_SYNTAX = Regex("""!\[([^\]]*)]\((?:[^)\s]+)\)""")
    private val LINK_SYNTAX = Regex("""\[([^\]]+)]\((?:[^)\s]+)\)""")
    private val INLINE_TOKEN = Regex(
        """`([^`\n]+)`|\*\*\*(.+?)\*\*\*|___(.+?)___|\*\*(.+?)\*\*|__(.+?)__|~~(.+?)~~|(?<!\*)\*([^*\n]+?)\*(?!\*)|(?<!\w)_([^_\n]+?)_(?!\w)""",
    )
    private val MULTI_WHITESPACE = Regex("""\s+""")

    fun stripMarkdown(raw: String, maxChars: Int = 0): String {
        if (raw.isBlank()) return ""

        var cleaned = raw
            .replace("\r\n", "\n")
            .replace('\r', '\n')
        cleaned = DIRECTIVE_BLOCK.replace(cleaned, " ")
        cleaned = MEDIA_DIRECTIVE_LINE.replace(cleaned, " ")
        cleaned = KANBAN_DESC_LINE.replace(cleaned, " ")
        cleaned = KANBAN_CARD_LINE.replace(cleaned) { m -> m.groupValues[1].trim() }
        cleaned = INLINE_ATTACHMENT_MARKER.replace(cleaned, " ")

        val pieces = mutableListOf<String>()
        for (rawLine in cleaned.lines()) {
            if (CODE_FENCE_LINE.matches(rawLine) || HORIZONTAL_RULE.matches(rawLine)) continue
            var line = rawLine.trim()
            if (line.isEmpty()) continue
            line = HEADING_PREFIX.replaceFirst(line, "")
            line = QUOTE_PREFIX.replaceFirst(line, "")
            line = TASK_LIST_PREFIX.replaceFirst(line, "")
            line = BULLET_PREFIX.replaceFirst(line, "")
            line = IMAGE_SYNTAX.replace(line) { m -> m.groupValues[1].trim() }
            line = LINK_SYNTAX.replace(line) { m -> m.groupValues[1] }
            line = stripInlineRepeated(line)
            line = line
                .replace("**", "")
                .replace("__", "")
                .replace("~~", "")
                .replace("`", "")
                .trim()
            if (line.isNotEmpty()) {
                pieces += line
            }
        }

        val joined = MULTI_WHITESPACE.replace(pieces.joinToString(" "), " ").trim()
        return if (maxChars > 0 && joined.length > maxChars) {
            joined.take(maxChars).trimEnd()
        } else {
            joined
        }
    }

    private fun stripInlineRepeated(input: String): String {
        var current = input
        repeat(3) {
            val next = INLINE_TOKEN.replace(current) { match ->
                (1..8).firstNotNullOfOrNull { idx -> match.groups[idx]?.value } ?: ""
            }
            if (next == current) return current
            current = next
        }
        return current
    }
}
