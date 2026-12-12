package dev.hermes.android.notifications

import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan

/**
 * Converts Markdown-formatted assistant replies into rich Android [CharSequence]
 * (`SpannableStringBuilder`) with real bold, italic, bold-italic, strikethrough, and monospace spans,
 * stripping raw `**`, `*`, `__`, `` ` ``, `#`, and link syntax so Android notifications never leak
 * raw Markdown punctuation.
 */
object NotificationTextFormatter {

    private val HEADING_PREFIX = Regex("""^\s{0,3}#{1,6}\s+""")
    private val QUOTE_PREFIX = Regex("""^\s*>\s?""")
    private val BULLET_PREFIX = Regex("""^\s*[-*+]\s+""")
    private val HORIZONTAL_RULE = Regex("""^\s*([-*_])(?:\s*\1){2,}\s*$""")
    private val CODE_FENCE = Regex("""^\s*```.*$""")
    private val EXCESSIVE_NEWLINES = Regex("""\n{3,}""")

    // Inline Markdown patterns in priority order
    private val INLINE_TOKEN = Regex(
        """`([^`\n]+)`|\[([^\]]+)]\((?:[^)\s]+)\)|\*\*\*(.+?)\*\*\*|___(.+?)___|\*\*(.+?)\*\*|__(.+?)__|~~(.+?)~~|(?<!\*)\*([^*\n]+?)\*(?!\*)|(?<!\w)_([^_\n]+?)_(?!\w)""",
    )

    fun formatBody(raw: String): CharSequence {
        val normalized = raw.replace("\r\n", "\n").replace('\r', '\n').trim()
        if (normalized.isEmpty()) return ""

        val builder = SpannableStringBuilder()
        val lines = normalized.lines()
        var inCodeFence = false
        var firstLineEmitted = false

        for (rawLine in lines) {
            if (CODE_FENCE.matches(rawLine)) {
                inCodeFence = !inCodeFence
                continue
            }
            if (!inCodeFence && HORIZONTAL_RULE.matches(rawLine)) {
                continue
            }
            val cleanedLine = rawLine.trimEnd()
            if (cleanedLine.isBlank()) {
                if (firstLineEmitted && !builder.endsWith("\n\n")) {
                    builder.append('\n')
                }
                continue
            }
            if (firstLineEmitted) {
                builder.append('\n')
            }
            firstLineEmitted = true

            if (inCodeFence) {
                val start = builder.length
                builder.append(cleanedLine.trim())
                builder.setSpan(
                    TypefaceSpan("monospace"),
                    start,
                    builder.length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
                continue
            }

            val isHeading = HEADING_PREFIX.containsMatchIn(cleanedLine)
            var working = cleanedLine
            if (isHeading) {
                working = HEADING_PREFIX.replaceFirst(working, "")
            } else {
                working = QUOTE_PREFIX.replaceFirst(working, "")
                if (BULLET_PREFIX.containsMatchIn(working)) {
                    working = "• " + BULLET_PREFIX.replaceFirst(working, "")
                }
            }

            val lineStart = builder.length
            appendInlineMarkdown(builder, working)
            if (isHeading && builder.length > lineStart) {
                builder.setSpan(
                    StyleSpan(Typeface.BOLD),
                    lineStart,
                    builder.length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
            }
        }

        // Trim any trailing newlines
        while (builder.isNotEmpty() && builder[builder.length - 1] == '\n') {
            builder.delete(builder.length - 1, builder.length)
        }
        return builder
    }

    fun formatTitle(raw: String): String {
        val collapsed = EXCESSIVE_NEWLINES.replace(raw.replace("\r\n", "\n"), "\n")
            .replace('\n', ' ')
            .trim()
        return formatBody(collapsed).toString().trim()
    }

    private fun appendInlineMarkdown(
        builder: SpannableStringBuilder,
        text: String,
    ) {
        var cursor = 0
        for (match in INLINE_TOKEN.findAll(text)) {
            if (match.range.first > cursor) {
                builder.append(stripStrayMarkers(text.substring(cursor, match.range.first)))
            }
            val codeGroup = match.groups[1]?.value
            val linkTextGroup = match.groups[2]?.value
            val boldItalicStar = match.groups[3]?.value
            val boldItalicUnder = match.groups[4]?.value
            val boldStar = match.groups[5]?.value
            val boldUnder = match.groups[6]?.value
            val strike = match.groups[7]?.value
            val italicStar = match.groups[8]?.value
            val italicUnder = match.groups[9]?.value

            val start = builder.length
            when {
                codeGroup != null -> {
                    builder.append(codeGroup)
                    builder.setSpan(
                        TypefaceSpan("monospace"),
                        start,
                        builder.length,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                    )
                }
                linkTextGroup != null -> {
                    appendInlineMarkdown(builder, linkTextGroup)
                }
                boldItalicStar != null || boldItalicUnder != null -> {
                    appendInlineMarkdown(builder, boldItalicStar ?: boldItalicUnder!!)
                    if (builder.length > start) {
                        builder.setSpan(
                            StyleSpan(Typeface.BOLD_ITALIC),
                            start,
                            builder.length,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                        )
                    }
                }
                boldStar != null || boldUnder != null -> {
                    appendInlineMarkdown(builder, boldStar ?: boldUnder!!)
                    if (builder.length > start) {
                        builder.setSpan(
                            StyleSpan(Typeface.BOLD),
                            start,
                            builder.length,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                        )
                    }
                }
                strike != null -> {
                    appendInlineMarkdown(builder, strike)
                    if (builder.length > start) {
                        builder.setSpan(
                            StrikethroughSpan(),
                            start,
                            builder.length,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                        )
                    }
                }
                italicStar != null || italicUnder != null -> {
                    appendInlineMarkdown(builder, italicStar ?: italicUnder!!)
                    if (builder.length > start) {
                        builder.setSpan(
                            StyleSpan(Typeface.ITALIC),
                            start,
                            builder.length,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                        )
                    }
                }
            }
            cursor = match.range.last + 1
        }
        if (cursor < text.length) {
            builder.append(stripStrayMarkers(text.substring(cursor)))
        }
    }

    private fun stripStrayMarkers(segment: String): String =
        segment
            .replace("**", "")
            .replace("__", "")
            .replace("~~", "")
            .replace("`", "")
}
