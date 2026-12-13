package dev.hermes.android.data

sealed interface MarkdownBlock {
    data class Heading(val level: Int, val spans: List<InlineSpan>) : MarkdownBlock
    data class Paragraph(val spans: List<InlineSpan>) : MarkdownBlock
    data class BulletList(val items: List<List<InlineSpan>>) : MarkdownBlock
    data class NumberedList(val items: List<Pair<Int, List<InlineSpan>>>) : MarkdownBlock
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock
    data class Table(
        val headers: List<List<InlineSpan>>,
        val rows: List<List<List<InlineSpan>>>,
    ) : MarkdownBlock
    data class Quote(val spans: List<InlineSpan>) : MarkdownBlock
    data class ImageBlock(val alt: String, val url: String) : MarkdownBlock
    data class PreviewWidget(
        val filePath: String,
        val title: String = "",
        val heightDp: Int? = null,
    ) : MarkdownBlock
    data class MediaFile(val filePath: String) : MarkdownBlock
}

sealed interface InlineSpan {
    data class Text(val text: String) : InlineSpan
    data class Bold(val text: String) : InlineSpan
    data class Italic(val text: String) : InlineSpan
    data class Code(val text: String) : InlineSpan
    data class Link(val label: String, val url: String) : InlineSpan
}

object MarkdownParser {
    private val HEADING_REGEX = Regex("""^\s{0,3}(#{1,6})\s+(.+?)\s*#*\s*$""")
    private val IMAGE_LINE_REGEX = Regex("""^\s*!\[([^\]]*)\]\(([^)\s]+)\)\s*$""")
    private val PREVIEW_DIRECTIVE_REGEX = Regex("""[`"'*_]{0,3}::preview\{([^}]+)\}[`"'*_]{0,3}""")
    private val PREVIEW_ATTR_REGEX = Regex("""(\w+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s}]+))""")
    private val MEDIA_DIRECTIVE_REGEX = Regex("""[`"'*_]{0,3}MEDIA:\s*([^\s`"'*\]\)]+)[`"'*_]{0,3}""")
    private val CONTROL_TAG_REGEX = Regex("""\[\[(?:audio_as_voice|as_document)]]""", RegexOption.IGNORE_CASE)
    private val BULLET_REGEX = Regex("""^\s{0,3}[-*+•]\s+(.*)$""")
    private val NUMBERED_REGEX = Regex("""^\s{0,3}(\d+)[.)]\s+(.*)$""")
    private val QUOTE_REGEX = Regex("""^\s{0,3}>\s?(.*)$""")
    private val TABLE_SEPARATOR_REGEX = Regex("""^\s*\|?\s*:?-{3,}:?\s*(\|\s*:?-{3,}:?\s*)*\|?\s*$""")

    private fun parsePreviewDirective(rawLine: String): MarkdownBlock.PreviewWidget? {
        val m = PREVIEW_DIRECTIVE_REGEX.matchEntire(rawLine.trim()) ?: return null
        val attrs = mutableMapOf<String, String>()
        PREVIEW_ATTR_REGEX.findAll(m.groupValues[1]).forEach { am ->
            val key = am.groupValues[1].lowercase()
            val value = am.groupValues[2].ifEmpty { am.groupValues[3].ifEmpty { am.groupValues[4] } }
            attrs[key] = value.trim()
        }
        val file = attrs["file"] ?: attrs["src"] ?: attrs["path"] ?: return null
        if (file.isBlank()) return null
        val title = attrs["title"].orEmpty()
        val heightDp = attrs["height"]?.toIntOrNull()?.coerceIn(120, 1200)
        return MarkdownBlock.PreviewWidget(filePath = file, title = title, heightDp = heightDp)
    }

    private fun extractStandaloneMediaDirectives(rawLine: String): List<MarkdownBlock.MediaFile>? {
        val trimmed = rawLine.trim()
        if (!trimmed.contains("MEDIA:")) return null
        val matches = MEDIA_DIRECTIVE_REGEX.findAll(trimmed).toList()
        if (matches.isEmpty()) return null
        val remainder = MEDIA_DIRECTIVE_REGEX.replace(trimmed, "")
            .replace(CONTROL_TAG_REGEX, "")
            .trim()
        if (remainder.isNotEmpty()) return null
        return matches.mapNotNull { m ->
            val path = m.groupValues[1].trim().trimEnd('.', ',', ';')
            path.takeIf { it.isNotBlank() }?.let { MarkdownBlock.MediaFile(it) }
        }.takeIf { it.isNotEmpty() }
    }

    private fun isDirectiveLine(rawLine: String): Boolean {
        return parsePreviewDirective(rawLine) != null || extractStandaloneMediaDirectives(rawLine) != null
    }

    fun parse(markdown: String): List<MarkdownBlock> {
        if (markdown.isBlank()) return emptyList()

        val lines = markdown.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val blocks = mutableListOf<MarkdownBlock>()
        var i = 0

        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trimStart()

            // Blank line
            if (trimmed.isEmpty()) {
                i++
                continue
            }

            // 1. Fenced code block (``` or ~~~) — supports unclosed streaming blocks
            val fenceMatch = parseFenceStart(trimmed)
            if (fenceMatch != null) {
                val (fenceChar, fenceLen, language) = fenceMatch
                i++
                val codeLines = mutableListOf<String>()
                while (i < lines.size) {
                    val candidate = lines[i].trim()
                    if (isFenceEnd(candidate, fenceChar, fenceLen)) {
                        i++
                        break
                    }
                    codeLines += lines[i]
                    i++
                }
                blocks += MarkdownBlock.CodeBlock(
                    language = language,
                    code = codeLines.joinToString("\n"),
                )
                continue
            }

            // 2. Standalone image block ![alt](url)
            val imageMatch = IMAGE_LINE_REGEX.matchEntire(line)
            if (imageMatch != null) {
                blocks += MarkdownBlock.ImageBlock(
                    alt = imageMatch.groupValues[1].trim(),
                    url = imageMatch.groupValues[2].trim(),
                )
                i++
                continue
            }

            // 2b. Hermes inline HTML widget directive ::preview{file="..."}
            val previewWidget = parsePreviewDirective(line)
            if (previewWidget != null) {
                blocks += previewWidget
                i++
                continue
            }

            // 2c. Hermes file/image directive MEDIA:/path/to/file
            val mediaFiles = extractStandaloneMediaDirectives(line)
            if (mediaFiles != null) {
                blocks += mediaFiles
                i++
                continue
            }

            // 3. Heading
            val headingMatch = HEADING_REGEX.matchEntire(line)
            if (headingMatch != null) {
                val level = headingMatch.groupValues[1].length.coerceIn(1, 6)
                val text = headingMatch.groupValues[2].trim()
                blocks += MarkdownBlock.Heading(level = level, spans = parseInline(text))
                i++
                continue
            }

            // 4. Table (header line with '|', followed by separator row)
            if (line.contains('|') && i + 1 < lines.size && isTableSeparator(lines[i + 1])) {
                val rawHeaders = splitTableRow(line)
                val headers = rawHeaders.map(::parseInline)
                i += 2
                val rows = mutableListOf<List<List<InlineSpan>>>()
                while (i < lines.size) {
                    val rowLine = lines[i]
                    if (rowLine.isBlank() || !rowLine.contains('|')) break
                    val rawCells = splitTableRow(rowLine)
                    val normalizedCells = List(headers.size) { colIdx ->
                        parseInline(rawCells.getOrNull(colIdx).orEmpty())
                    }
                    rows += normalizedCells
                    i++
                }
                blocks += MarkdownBlock.Table(headers = headers, rows = rows)
                continue
            }

            // 5. Blockquote
            if (QUOTE_REGEX.matches(line)) {
                val quoteLines = mutableListOf<String>()
                while (i < lines.size) {
                    val qm = QUOTE_REGEX.matchEntire(lines[i]) ?: break
                    quoteLines += qm.groupValues[1]
                    i++
                }
                blocks += MarkdownBlock.Quote(spans = parseInline(quoteLines.joinToString("\n")))
                continue
            }

            // 6. Bullet list
            if (BULLET_REGEX.matches(line)) {
                val items = mutableListOf<List<InlineSpan>>()
                while (i < lines.size) {
                    val bm = BULLET_REGEX.matchEntire(lines[i]) ?: break
                    items += parseInline(bm.groupValues[1].trim())
                    i++
                }
                blocks += MarkdownBlock.BulletList(items = items)
                continue
            }

            // 7. Numbered list
            if (NUMBERED_REGEX.matches(line)) {
                val items = mutableListOf<Pair<Int, List<InlineSpan>>>()
                while (i < lines.size) {
                    val nm = NUMBERED_REGEX.matchEntire(lines[i]) ?: break
                    val number = nm.groupValues[1].toIntOrNull() ?: (items.size + 1)
                    items += number to parseInline(nm.groupValues[2].trim())
                    i++
                }
                blocks += MarkdownBlock.NumberedList(items = items)
                continue
            }

            // 8. Paragraph (collect until blank line or next block construct)
            val paragraphLines = mutableListOf<String>()
            while (i < lines.size) {
                val current = lines[i]
                val currentTrimmed = current.trimStart()
                if (currentTrimmed.isEmpty()) break
                if (paragraphLines.isNotEmpty()) {
                    if (parseFenceStart(currentTrimmed) != null) break
                    if (IMAGE_LINE_REGEX.matches(current)) break
                    if (isDirectiveLine(current)) break
                    if (HEADING_REGEX.matches(current)) break
                    if (QUOTE_REGEX.matches(current)) break
                    if (BULLET_REGEX.matches(current)) break
                    if (NUMBERED_REGEX.matches(current)) break
                    if (current.contains('|') && i + 1 < lines.size && isTableSeparator(lines[i + 1])) break
                }
                paragraphLines += current
                i++
            }
            if (paragraphLines.isNotEmpty()) {
                val rawParagraph = paragraphLines.joinToString("\n")
                val inlineDirectives = mutableListOf<MarkdownBlock>()
                var cleanedParagraph = CONTROL_TAG_REGEX.replace(rawParagraph, "")
                PREVIEW_DIRECTIVE_REGEX.findAll(cleanedParagraph).forEach { pm ->
                    parsePreviewDirective(pm.value)?.let { inlineDirectives += it }
                }
                if (inlineDirectives.isNotEmpty()) {
                    cleanedParagraph = PREVIEW_DIRECTIVE_REGEX.replace(cleanedParagraph, "")
                }
                MEDIA_DIRECTIVE_REGEX.findAll(cleanedParagraph).forEach { mm ->
                    val path = mm.groupValues[1].trim().trimEnd('.', ',', ';')
                    if (path.isNotBlank()) inlineDirectives += MarkdownBlock.MediaFile(path)
                }
                if (cleanedParagraph.contains("MEDIA:")) {
                    cleanedParagraph = MEDIA_DIRECTIVE_REGEX.replace(cleanedParagraph, "")
                }
                val finalParagraph = cleanedParagraph.trim()
                if (finalParagraph.isNotEmpty()) {
                    blocks += MarkdownBlock.Paragraph(
                        spans = parseInline(finalParagraph),
                    )
                }
                blocks += inlineDirectives
            }
        }

        return blocks
    }

    fun parseInline(text: String): List<InlineSpan> {
        if (text.isEmpty()) return emptyList()
        val spans = mutableListOf<InlineSpan>()
        val plainBuffer = StringBuilder()

        fun flushPlain() {
            if (plainBuffer.isNotEmpty()) {
                val str = plainBuffer.toString()
                val last = spans.lastOrNull()
                if (last is InlineSpan.Text) {
                    spans[spans.lastIndex] = InlineSpan.Text(last.text + str)
                } else {
                    spans += InlineSpan.Text(str)
                }
                plainBuffer.clear()
            }
        }

        var i = 0
        while (i < text.length) {
            val ch = text[i]

            // Backslash escape
            if (ch == '\\' && i + 1 < text.length) {
                plainBuffer.append(text[i + 1])
                i += 2
                continue
            }

            // Inline code `...`
            if (ch == '`') {
                val closeIdx = text.indexOf('`', startIndex = i + 1)
                if (closeIdx > i + 1) {
                    flushPlain()
                    spans += InlineSpan.Code(text.substring(i + 1, closeIdx))
                    i = closeIdx + 1
                    continue
                }
            }

            // Link [label](url)
            if (ch == '[') {
                val closeBracket = text.indexOf(']', startIndex = i + 1)
                if (closeBracket > i && closeBracket + 1 < text.length && text[closeBracket + 1] == '(') {
                    val closeParen = text.indexOf(')', startIndex = closeBracket + 2)
                    if (closeParen > closeBracket + 2) {
                        val label = text.substring(i + 1, closeBracket)
                        val url = text.substring(closeBracket + 2, closeParen).trim()
                        if (url.isNotEmpty()) {
                            flushPlain()
                            spans += InlineSpan.Link(label = label, url = url)
                            i = closeParen + 1
                            continue
                        }
                    }
                }
            }

            // Bold **...** or __...__
            if ((ch == '*' || ch == '_') && i + 1 < text.length && text[i + 1] == ch) {
                val delimiter = if (ch == '*') "**" else "__"
                val closeIdx = text.indexOf(delimiter, startIndex = i + 2)
                if (closeIdx > i + 2) {
                    flushPlain()
                    spans += InlineSpan.Bold(text.substring(i + 2, closeIdx))
                    i = closeIdx + 2
                    continue
                }
            }

            // Italic *...* or _..._
            if (ch == '*' || ch == '_') {
                val validBoundaryBefore = if (ch == '_') {
                    i == 0 || !text[i - 1].isLetterOrDigit()
                } else {
                    true
                }
                if (validBoundaryBefore) {
                    val closeIdx = findClosingSingleDelimiter(text, ch, startIndex = i + 1)
                    if (closeIdx > i + 1) {
                        flushPlain()
                        spans += InlineSpan.Italic(text.substring(i + 1, closeIdx))
                        i = closeIdx + 1
                        continue
                    }
                }
            }

            plainBuffer.append(ch)
            i++
        }

        flushPlain()
        return spans
    }

    private fun findClosingSingleDelimiter(
        text: String,
        delimiter: Char,
        startIndex: Int,
    ): Int {
        var idx = startIndex
        while (idx < text.length) {
            if (text[idx] == '\\') {
                idx += 2
                continue
            }
            if (text[idx] == delimiter) {
                val notDoubled = (idx + 1 >= text.length || text[idx + 1] != delimiter) &&
                    (idx == 0 || text[idx - 1] != delimiter)
                val validBoundaryAfter = if (delimiter == '_') {
                    idx + 1 >= text.length || !text[idx + 1].isLetterOrDigit()
                } else {
                    true
                }
                if (notDoubled && validBoundaryAfter && text[idx - 1] != ' ') {
                    return idx
                }
            }
            idx++
        }
        return -1
    }

    private fun parseFenceStart(trimmedLine: String): Triple<Char, Int, String>? {
        val first = trimmedLine.firstOrNull() ?: return null
        if (first != '`' && first != '~') return null
        var count = 0
        while (count < trimmedLine.length && trimmedLine[count] == first) {
            count++
        }
        if (count < 3) return null
        val info = trimmedLine.substring(count).trim()
        // CommonMark rule: backtick info string cannot contain backticks
        if (first == '`' && info.contains('`')) return null
        val language = info.substringBefore(' ').trim()
        return Triple(first, count, language)
    }

    private fun isFenceEnd(trimmedLine: String, fenceChar: Char, minLen: Int): Boolean {
        if (trimmedLine.length < minLen) return false
        var count = 0
        while (count < trimmedLine.length && trimmedLine[count] == fenceChar) {
            count++
        }
        return count >= minLen && count == trimmedLine.length
    }

    private fun isTableSeparator(line: String): Boolean =
        line.contains('|') && TABLE_SEPARATOR_REGEX.matches(line)

    private fun splitTableRow(line: String): List<String> {
        val trimmed = line.trim()
        val inner = trimmed.removePrefix("|").removeSuffix("|")
        return inner.split('|').map { it.trim() }
    }
}
