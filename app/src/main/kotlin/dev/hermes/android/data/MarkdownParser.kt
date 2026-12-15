package dev.hermes.android.data

import androidx.compose.runtime.Immutable

@Immutable
data class ImmutableMarkdownBlocks(
    val blocks: List<MarkdownBlock> = emptyList(),
)

@Immutable
sealed interface MarkdownBlock {
    @Immutable
    data class Heading(val level: Int, val spans: List<InlineSpan>) : MarkdownBlock
    @Immutable
    data class Paragraph(val spans: List<InlineSpan>) : MarkdownBlock
    @Immutable
    data class BulletList(
        val items: List<List<InlineSpan>>,
        val indentLevels: List<Int> = List(items.size) { 0 },
    ) : MarkdownBlock {
        fun itemIndent(index: Int): Int = indentLevels.getOrElse(index) { 0 }
    }
    @Immutable
    data class NumberedList(
        val items: List<Pair<Int, List<InlineSpan>>>,
        val indentLevels: List<Int> = List(items.size) { 0 },
    ) : MarkdownBlock {
        fun itemIndent(index: Int): Int = indentLevels.getOrElse(index) { 0 }
    }
    @Immutable
    data class CheckListItem(
        val checked: Boolean,
        val spans: List<InlineSpan>,
        val indentLevel: Int = 0,
    )
    @Immutable
    data class CheckList(val items: List<CheckListItem>) : MarkdownBlock
    @Immutable
    data object ThematicBreak : MarkdownBlock
    @Immutable
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock
    @Immutable
    data class Table(
        val headers: List<List<InlineSpan>>,
        val rows: List<List<List<InlineSpan>>>,
    ) : MarkdownBlock
    @Immutable
    data class Quote(val spans: List<InlineSpan>) : MarkdownBlock
    @Immutable
    data class ImageBlock(val alt: String, val url: String) : MarkdownBlock
    @Immutable
    data class PreviewWidget(
        val filePath: String,
        val title: String = "",
        val heightDp: Int? = null,
    ) : MarkdownBlock
    @Immutable
    data class MediaFile(val filePath: String) : MarkdownBlock
}

@Immutable
sealed interface InlineSpan {
    @Immutable
    data class Text(val text: String) : InlineSpan
    @Immutable
    data class Bold(val text: String) : InlineSpan
    @Immutable
    data class Italic(val text: String) : InlineSpan
    @Immutable
    data class Strikethrough(val text: String) : InlineSpan
    @Immutable
    data class Code(val text: String, val bold: Boolean = false) : InlineSpan
    @Immutable
    data class Link(val label: String, val url: String) : InlineSpan
}

object MarkdownParser {
    private val HEADING_REGEX = Regex("""^\s{0,3}(#{1,6})\s+(.+?)\s*#*\s*$""")
    private val IMAGE_LINE_REGEX = Regex("""^\s*!\[([^\]]*)\]\(([^)\s]+)\)\s*$""")
    private val PREVIEW_DIRECTIVE_REGEX = Regex("""[`"'*_]{0,3}::preview\{([^}]+)\}[`"'*_]{0,3}""")
    private val PREVIEW_ATTR_REGEX = Regex("""(\w+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s}]+))""")
    private val MEDIA_DIRECTIVE_REGEX = Regex("""[`"'*_]{0,3}MEDIA:\s*([^\s`"'*\]\)]+)[`"'*_]{0,3}""")
    private val CONTROL_TAG_REGEX = Regex("""\[\[(?:audio_as_voice|as_document)]]""", RegexOption.IGNORE_CASE)
    private val THEMATIC_BREAK_REGEX = Regex("""^\s{0,3}([-*_])(?:\s*\1){2,}\s*$""")
    private val CHECKLIST_REGEX = Regex("""^(\s*)[-*+•]\s+\[([ xX])]\s*(.*)$""")
    private val BULLET_REGEX = Regex("""^(\s*)[-*+•]\s+(.*)$""")
    private val NUMBERED_REGEX = Regex("""^(\s*)(\d+)[.)]\s+(.*)$""")
    private val QUOTE_REGEX = Regex("""^\s{0,3}>\s?(.*)$""")
    private val TABLE_SEPARATOR_REGEX = Regex("""^\s*\|?\s*:?-{3,}:?\s*(\|\s*:?-{3,}:?\s*)*\|?\s*$""")

    private fun indentLevelFromWhitespace(ws: String): Int {
        if (ws.isEmpty()) return 0
        var columns = 0
        for (ch in ws) {
            columns += if (ch == '\t') 2 else 1
        }
        return (columns / 2).coerceIn(0, 6)
    }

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

    private data class CachedMarkdownEntry(
        val source: String,
        val parsed: ImmutableMarkdownBlocks,
    )

    private const val PARSE_CACHE_MAX_ENTRIES = 512
    private const val PARSE_CACHE_MAX_CHARS = 64_000

    private val parseCacheLock = Any()
    private val parseCache = object : LinkedHashMap<String, CachedMarkdownEntry>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedMarkdownEntry>?): Boolean =
            size > PARSE_CACHE_MAX_ENTRIES
    }

    @Volatile
    internal var cacheHitCount: Int = 0
        private set

    @Volatile
    internal var cacheMissCount: Int = 0
        private set

    @Volatile
    internal var parseExecutionCount: Int = 0
        private set

    internal fun clearCacheForTesting() {
        synchronized(parseCacheLock) {
            parseCache.clear()
        }
        cacheHitCount = 0
        cacheMissCount = 0
        parseExecutionCount = 0
    }

    internal fun cacheKeyFor(messageId: String?, markdown: String): String {
        val prefix = messageId?.takeIf { it.isNotBlank() } ?: "anon"
        return "$prefix:${markdown.length}:${markdown.hashCode()}"
    }

    /**
     * Parses [markdown] into an `@Immutable` [ImmutableMarkdownBlocks] wrapper backed by a
     * 512-entry LRU cache keyed by `"${messageId}:${markdown.length}:${markdown.hashCode()}"`.
     * Viewport resizes (IME open/close) and LazyColumn recycling hit this cache in O(1) with
     * zero re-parsing and return an identical object reference so Compose skips recomposition.
     */
    fun parseImmutable(markdown: String, messageId: String? = null): ImmutableMarkdownBlocks {
        if (markdown.isBlank()) return EMPTY_IMMUTABLE_BLOCKS
        val cacheable = markdown.length <= PARSE_CACHE_MAX_CHARS
        val key = if (cacheable) cacheKeyFor(messageId, markdown) else null
        if (key != null) {
            synchronized(parseCacheLock) {
                val entry = parseCache[key]
                if (entry != null && (entry.source === markdown || entry.source == markdown)) {
                    cacheHitCount++
                    return entry.parsed
                }
            }
        }
        cacheMissCount++
        parseExecutionCount++
        val parsed = ImmutableMarkdownBlocks(parseUncached(markdown))
        if (key != null) {
            synchronized(parseCacheLock) {
                parseCache[key] = CachedMarkdownEntry(source = markdown, parsed = parsed)
            }
        }
        return parsed
    }

    private val EMPTY_IMMUTABLE_BLOCKS = ImmutableMarkdownBlocks(emptyList())

    fun parse(markdown: String, messageId: String? = null): List<MarkdownBlock> {
        return parseImmutable(markdown = markdown, messageId = messageId).blocks
    }

    /**
     * Parses Markdown without touching the global LRU cache. Used for active streaming tails
     * so transient streaming prefixes never evict settled conversation history from [parseCache].
     */
    fun parseWithoutGlobalCache(markdown: String): List<MarkdownBlock> {
        if (markdown.isBlank()) return emptyList()
        return parseUncached(markdown)
    }

    /**
     * Finds the largest safe split index in a streaming Markdown string where all preceding
     * blocks are structurally complete (outside any open fenced code block and terminated by
     * a blank line followed by subsequent content).
     *
     * Runs in O(N) with zero regexes and zero line-list allocations.
     */
    fun splitStableStreamingPrefix(markdown: String): Int {
        val len = markdown.length
        if (len == 0) return 0

        var pos = 0
        var inFence = false
        var fenceChar = '\u0000'
        var fenceLen = 0
        var lastSafeSplitEnd = 0

        while (pos < len) {
            val nlIdx = markdown.indexOf('\n', pos)
            val lineEnd = if (nlIdx >= 0) nlIdx else len
            val nextPos = if (nlIdx >= 0) nlIdx + 1 else len
            val effectiveEnd = if (lineEnd > pos && markdown[lineEnd - 1] == '\r') lineEnd - 1 else lineEnd

            var trimmedStart = pos
            while (trimmedStart < effectiveEnd && (markdown[trimmedStart] == ' ' || markdown[trimmedStart] == '\t')) {
                trimmedStart++
            }
            val isBlank = trimmedStart >= effectiveEnd

            if (isBlank) {
                if (!inFence && nextPos < len) {
                    lastSafeSplitEnd = nextPos
                }
            } else {
                val first = markdown[trimmedStart]
                if (!inFence) {
                    if (first == '`' || first == '~') {
                        val trimmed = markdown.substring(trimmedStart, effectiveEnd)
                        val match = parseFenceStart(trimmed)
                        if (match != null) {
                            inFence = true
                            fenceChar = match.first
                            fenceLen = match.second
                        }
                    }
                } else if (first == fenceChar) {
                    var trimmedEnd = effectiveEnd
                    while (trimmedEnd > trimmedStart && (markdown[trimmedEnd - 1] == ' ' || markdown[trimmedEnd - 1] == '\t')) {
                        trimmedEnd--
                    }
                    val trimmed = markdown.substring(trimmedStart, trimmedEnd)
                    if (isFenceEnd(trimmed, fenceChar, fenceLen)) {
                        inFence = false
                    }
                }
            }

            pos = nextPos
        }

        return lastSafeSplitEnd
    }

    private fun parseUncached(markdown: String): List<MarkdownBlock> {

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

            // 5. Thematic break (---, ***, ___)
            if (THEMATIC_BREAK_REGEX.matches(line)) {
                blocks += MarkdownBlock.ThematicBreak
                i++
                continue
            }

            // 6. Blockquote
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

            // 7. Checklist (- [ ] / - [x])
            if (CHECKLIST_REGEX.matches(line)) {
                val items = mutableListOf<MarkdownBlock.CheckListItem>()
                while (i < lines.size) {
                    if (THEMATIC_BREAK_REGEX.matches(lines[i])) break
                    val cm = CHECKLIST_REGEX.matchEntire(lines[i]) ?: break
                    val indent = indentLevelFromWhitespace(cm.groupValues[1])
                    val checked = cm.groupValues[2].equals("x", ignoreCase = true)
                    val content = cm.groupValues[3].trim()
                    items += MarkdownBlock.CheckListItem(
                        checked = checked,
                        spans = parseInline(content),
                        indentLevel = indent,
                    )
                    i++
                }
                blocks += MarkdownBlock.CheckList(items = items)
                continue
            }

            // 8. Bullet list (supports nested indentation)
            if (BULLET_REGEX.matches(line)) {
                val items = mutableListOf<List<InlineSpan>>()
                val indents = mutableListOf<Int>()
                while (i < lines.size) {
                    val candidate = lines[i]
                    if (THEMATIC_BREAK_REGEX.matches(candidate) || CHECKLIST_REGEX.matches(candidate)) break
                    val bm = BULLET_REGEX.matchEntire(candidate) ?: break
                    indents += indentLevelFromWhitespace(bm.groupValues[1])
                    items += parseInline(bm.groupValues[2].trim())
                    i++
                }
                blocks += MarkdownBlock.BulletList(items = items, indentLevels = indents)
                continue
            }

            // 9. Numbered list (supports nested indentation)
            if (NUMBERED_REGEX.matches(line)) {
                val items = mutableListOf<Pair<Int, List<InlineSpan>>>()
                val indents = mutableListOf<Int>()
                while (i < lines.size) {
                    val nm = NUMBERED_REGEX.matchEntire(lines[i]) ?: break
                    val indent = indentLevelFromWhitespace(nm.groupValues[1])
                    val number = nm.groupValues[2].toIntOrNull() ?: (items.size + 1)
                    indents += indent
                    items += number to parseInline(nm.groupValues[3].trim())
                    i++
                }
                blocks += MarkdownBlock.NumberedList(items = items, indentLevels = indents)
                continue
            }

            // 10. Paragraph (collect until blank line or next block construct)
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
                    if (THEMATIC_BREAK_REGEX.matches(current)) break
                    if (QUOTE_REGEX.matches(current)) break
                    if (CHECKLIST_REGEX.matches(current)) break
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

            // Bare URL auto-linking (https:// or http://)
            if (ch == 'h') {
                val bareUrl = matchBareUrlAt(text, i)
                if (bareUrl != null) {
                    flushPlain()
                    spans += InlineSpan.Link(label = bareUrl, url = bareUrl)
                    i += bareUrl.length
                    continue
                }
            }

            // Strikethrough ~~...~~
            if (ch == '~' && i + 1 < text.length && text[i + 1] == '~') {
                val closeIdx = text.indexOf("~~", startIndex = i + 2)
                if (closeIdx > i + 2) {
                    flushPlain()
                    spans += InlineSpan.Strikethrough(text.substring(i + 2, closeIdx))
                    i = closeIdx + 2
                    continue
                }
            }

            // Bold **...** or __...__ (supporting inline `code` spans inside bold)
            if ((ch == '*' || ch == '_') && i + 1 < text.length && text[i + 1] == ch) {
                val delimiter = if (ch == '*') "**" else "__"
                val closeIdx = text.indexOf(delimiter, startIndex = i + 2)
                if (closeIdx > i + 2) {
                    flushPlain()
                    val inner = text.substring(i + 2, closeIdx)
                    if ('`' in inner) {
                        appendBoldWithInlineCode(inner, spans)
                    } else {
                        spans += InlineSpan.Bold(inner)
                    }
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
                        val inner = text.substring(i + 1, closeIdx)
                        if ('`' in inner) {
                            appendStyledWithInlineCode(inner, spans) { InlineSpan.Italic(it) }
                        } else {
                            spans += InlineSpan.Italic(inner)
                        }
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

    private fun appendBoldWithInlineCode(
        inner: String,
        out: MutableList<InlineSpan>,
    ) {
        appendStyledWithInlineCode(inner, out, boldCode = true) { InlineSpan.Bold(it) }
    }

    private fun appendStyledWithInlineCode(
        inner: String,
        out: MutableList<InlineSpan>,
        boldCode: Boolean = false,
        wrapText: (String) -> InlineSpan,
    ) {
        var cursor = 0
        while (cursor < inner.length) {
            val tick = inner.indexOf('`', startIndex = cursor)
            if (tick < 0) {
                if (cursor < inner.length) out += wrapText(inner.substring(cursor))
                return
            }
            val closeTick = inner.indexOf('`', startIndex = tick + 1)
            if (closeTick <= tick + 1) {
                out += wrapText(inner.substring(cursor))
                return
            }
            if (tick > cursor) {
                out += wrapText(inner.substring(cursor, tick))
            }
            out += InlineSpan.Code(inner.substring(tick + 1, closeTick), bold = boldCode)
            cursor = closeTick + 1
        }
    }

    /**
     * Parses plain text (such as user chat bubbles) for bare `http://` / `https://` URLs
     * without interpreting Markdown emphasis or heading syntax.
     */
    fun parsePlainTextWithLinks(text: String): List<InlineSpan> {
        if (text.isEmpty()) return emptyList()
        if (!text.contains("http://") && !text.contains("https://")) {
            return listOf(InlineSpan.Text(text))
        }
        val spans = mutableListOf<InlineSpan>()
        val plainBuffer = StringBuilder()

        fun flushPlain() {
            if (plainBuffer.isNotEmpty()) {
                spans += InlineSpan.Text(plainBuffer.toString())
                plainBuffer.clear()
            }
        }

        var i = 0
        while (i < text.length) {
            if (text[i] == 'h') {
                val url = matchBareUrlAt(text, i)
                if (url != null) {
                    flushPlain()
                    spans += InlineSpan.Link(label = url, url = url)
                    i += url.length
                    continue
                }
            }
            plainBuffer.append(text[i])
            i++
        }
        flushPlain()
        return spans
    }

    private fun matchBareUrlAt(text: String, startIndex: Int): String? {
        val scheme = when {
            text.regionMatches(startIndex, "https://", 0, 8, ignoreCase = false) -> "https://"
            text.regionMatches(startIndex, "http://", 0, 7, ignoreCase = false) -> "http://"
            else -> return null
        }
        if (startIndex > 0) {
            val prev = text[startIndex - 1]
            if (prev.isLetterOrDigit() || prev == ':' || prev == '/') return null
        }
        var end = startIndex + scheme.length
        while (end < text.length) {
            val c = text[end]
            if (c.isWhitespace() || c in "<>\"'`") break
            end++
        }
        if (end <= startIndex + scheme.length) return null
        var raw = text.substring(startIndex, end)
        while (raw.isNotEmpty()) {
            val last = raw.last()
            val shouldTrim = when (last) {
                '.', ',', ';', ':', '!', '?' -> true
                ')' -> raw.count { it == ')' } > raw.count { it == '(' }
                ']' -> raw.count { it == ']' } > raw.count { it == '[' }
                '}' -> raw.count { it == '}' } > raw.count { it == '{' }
                else -> false
            }
            if (!shouldTrim) break
            raw = raw.dropLast(1)
        }
        val hostPart = raw.removePrefix(scheme)
        if (hostPart.isEmpty() || hostPart.startsWith("/")) return null
        return raw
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

/**
 * Stateful incremental Markdown parser for live streaming assistant replies.
 *
 * Completed paragraphs, headings, lists, tables, and closed code blocks before the last safe
 * blank-line boundary are parsed once and memoized in [ImmutableMarkdownBlocks] so Compose can
 * skip them completely while only the active tail block re-parses on each coalesced tick.
 */
class IncrementalMarkdownParser {
    private var cachedStablePrefix: String = ""
    private var cachedStableBlocks: ImmutableMarkdownBlocks = ImmutableMarkdownBlocks()
    private var lastInput: String = ""
    private var lastTailBlocks: ImmutableMarkdownBlocks = ImmutableMarkdownBlocks()

    internal var stableParseCount: Int = 0
        private set
    internal var tailParseCount: Int = 0
        private set

    fun parse(markdown: String): Pair<ImmutableMarkdownBlocks, ImmutableMarkdownBlocks> {
        if (markdown == lastInput) {
            return cachedStableBlocks to lastTailBlocks
        }
        if (markdown.isBlank()) {
            cachedStablePrefix = ""
            cachedStableBlocks = ImmutableMarkdownBlocks()
            lastInput = markdown
            lastTailBlocks = ImmutableMarkdownBlocks()
            return cachedStableBlocks to lastTailBlocks
        }

        val splitEnd = MarkdownParser.splitStableStreamingPrefix(markdown)
        val nextStableBlocks = when {
            splitEnd == 0 -> {
                if (cachedStablePrefix.isNotEmpty()) {
                    cachedStablePrefix = ""
                    ImmutableMarkdownBlocks()
                } else {
                    cachedStableBlocks
                }
            }
            cachedStablePrefix.isNotEmpty() &&
                splitEnd == cachedStablePrefix.length &&
                markdown.startsWith(cachedStablePrefix) -> {
                // Exact same completed prefix — reuse identical ImmutableMarkdownBlocks reference.
                cachedStableBlocks
            }
            cachedStablePrefix.isNotEmpty() &&
                splitEnd > cachedStablePrefix.length &&
                markdown.startsWith(cachedStablePrefix) -> {
                // Prefix advanced across a new blank-line boundary — parse only the newly completed slice.
                val newlyCompletedSlice = markdown.substring(cachedStablePrefix.length, splitEnd)
                val addedBlocks = MarkdownParser.parseWithoutGlobalCache(newlyCompletedSlice)
                stableParseCount++
                cachedStablePrefix = markdown.substring(0, splitEnd)
                ImmutableMarkdownBlocks(cachedStableBlocks.blocks + addedBlocks)
            }
            else -> {
                val fullStable = markdown.substring(0, splitEnd)
                stableParseCount++
                cachedStablePrefix = fullStable
                ImmutableMarkdownBlocks(MarkdownParser.parseWithoutGlobalCache(fullStable))
            }
        }
        cachedStableBlocks = nextStableBlocks

        val tailText = if (splitEnd == 0) markdown else markdown.substring(splitEnd)
        val nextTailBlocks = if (tailText.isBlank()) {
            ImmutableMarkdownBlocks()
        } else {
            tailParseCount++
            ImmutableMarkdownBlocks(MarkdownParser.parseWithoutGlobalCache(tailText))
        }
        lastInput = markdown
        lastTailBlocks = nextTailBlocks
        return cachedStableBlocks to lastTailBlocks
    }
}
