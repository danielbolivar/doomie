package dev.hermes.android.ui.components

import android.util.Base64
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.hermes.android.data.InlineSpan
import dev.hermes.android.data.MarkdownBlock
import dev.hermes.android.data.MarkdownParser
import dev.hermes.android.ui.theme.HermesMonoFamily
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.Tinta
import kotlinx.coroutines.delay

@Composable
fun RichMarkdown(
    markdown: String,
    modifier: Modifier = Modifier,
    textColor: Color = Tinta.colors.ink,
    onImageClick: ((String) -> Unit)? = null,
) {
    val colors = Tinta.colors
    val blocks = remember(markdown) { MarkdownParser.parse(markdown) }
    if (blocks.isEmpty()) return

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = buildInlineAnnotatedString(block.spans),
                        style = style,
                        color = textColor,
                    )
                }

                is MarkdownBlock.Paragraph -> {
                    Text(
                        text = buildInlineAnnotatedString(block.spans),
                        style = MaterialTheme.typography.bodyLarge,
                        color = textColor,
                    )
                }

                is MarkdownBlock.BulletList -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        block.items.forEach { itemSpans ->
                            val firstText = (itemSpans.firstOrNull() as? InlineSpan.Text)?.text.orEmpty()
                            val taskChecked = firstText.startsWith("[x] ", ignoreCase = true)
                            val taskUnchecked = firstText.startsWith("[ ] ")
                            val displaySpans = if (taskChecked || taskUnchecked) {
                                listOf(InlineSpan.Text(firstText.drop(4))) + itemSpans.drop(1)
                            } else {
                                itemSpans
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                DisableSelection {
                                    when {
                                        taskChecked -> Icon(
                                            imageVector = Icons.Rounded.CheckBox,
                                            contentDescription = "Checked",
                                            tint = colors.accent,
                                            modifier = Modifier
                                                .padding(top = 3.dp)
                                                .size(17.dp),
                                        )
                                        taskUnchecked -> Icon(
                                            imageVector = Icons.Rounded.CheckBoxOutlineBlank,
                                            contentDescription = "Unchecked",
                                            tint = colors.inkMuted,
                                            modifier = Modifier
                                                .padding(top = 3.dp)
                                                .size(17.dp),
                                        )
                                        else -> Text(
                                            text = "•",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = colors.inkMuted,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                                Text(
                                    text = buildInlineAnnotatedString(displaySpans),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (taskChecked) colors.inkMuted else textColor,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                is MarkdownBlock.NumberedList -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        block.items.forEach { (number, itemSpans) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                DisableSelection {
                                    Text(
                                        text = "$number.",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = colors.inkMuted,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                                Text(
                                    text = buildInlineAnnotatedString(itemSpans),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = textColor,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                is MarkdownBlock.Quote -> {
                    val firstSpanText = (block.spans.firstOrNull() as? InlineSpan.Text)?.text.orEmpty()
                    val calloutMatch = Regex("""^\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)]\s*\n?""", RegexOption.IGNORE_CASE)
                        .find(firstSpanText)
                    val calloutKind = calloutMatch?.groupValues?.get(1)?.uppercase()
                    val calloutBarColor = when (calloutKind) {
                        "NOTE", "TIP", "IMPORTANT" -> colors.accent
                        "WARNING" -> colors.amber
                        "CAUTION" -> Color(0xFFEF4444)
                        else -> colors.hairlineStrong
                    }
                    val displayQuoteSpans = if (calloutMatch != null) {
                        val rest = firstSpanText.removeRange(calloutMatch.range)
                        val head = if (rest.isNotEmpty()) listOf(InlineSpan.Text(rest)) else emptyList()
                        head + block.spans.drop(1)
                    } else {
                        block.spans
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .clip(RoundedCornerShape(MintShapes.sm))
                            .background(colors.surface),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .fillMaxHeight()
                                .background(calloutBarColor),
                        )
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (calloutKind != null) {
                                Text(
                                    text = calloutKind.lowercase().replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = calloutBarColor,
                                )
                            }
                            if (displayQuoteSpans.isNotEmpty()) {
                                Text(
                                    text = buildInlineAnnotatedString(displayQuoteSpans),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.inkSecondary,
                                )
                            }
                        }
                    }
                }

                is MarkdownBlock.CodeBlock -> {
                    val lang = block.language.trim().lowercase()
                    when {
                        lang == "svg" || (lang.isEmpty() && block.code.trimStart().startsWith("<svg", ignoreCase = true)) -> {
                            InlineSvgBlock(svgCode = block.code)
                        }
                        lang == "mermaid" -> {
                            InlineMermaidBlock(diagramSource = block.code)
                        }
                        else -> {
                            MarkdownCodeBlock(
                                language = block.language,
                                code = block.code,
                            )
                        }
                    }
                }

                is MarkdownBlock.Table -> {
                    MarkdownTable(block = block)
                }

                is MarkdownBlock.ImageBlock -> {
                    if (block.url.startsWith("/")) {
                        ServerMediaFileCard(
                            filePath = block.url,
                            onImageClick = onImageClick,
                        )
                    } else {
                        MarkdownImage(
                            url = block.url,
                            alt = block.alt,
                            onClick = onImageClick?.let { cb -> { cb(block.url) } },
                        )
                    }
                }

                is MarkdownBlock.PreviewWidget -> {
                    InlineHtmlPreviewWidget(
                        filePath = block.filePath,
                        title = block.title,
                        initialHeightDp = block.heightDp,
                    )
                }

                is MarkdownBlock.MediaFile -> {
                    ServerMediaFileCard(
                        filePath = block.filePath,
                        onImageClick = onImageClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun MarkdownCodeBlock(
    language: String,
    code: String,
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val view = LocalView.current
    val colors = Tinta.colors
    var copied by remember(code) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }

    val canPreviewHtml = remember(language, code) {
        language.trim().lowercase() in setOf("html", "htm") && isHtmlSnippetPreviewable(code)
    }
    var previewHtml by remember(code, canPreviewHtml) { mutableStateOf(false) }

    val shape = RoundedCornerShape(MintShapes.md)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface),
    ) {
        DisableSelection {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceElevated)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = language.ifBlank { "code" },
                    style = HermesMonoStyle.copy(fontSize = 12.sp),
                    color = colors.inkMuted,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (canPreviewHtml) {
                        Row(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 36.dp)
                                .clip(RoundedCornerShape(MintShapes.sm))
                                .clickable {
                                    MintHaptics.tap(view)
                                    previewHtml = !previewHtml
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = if (previewHtml) Icons.Rounded.Code else Icons.Rounded.Visibility,
                                contentDescription = if (previewHtml) "Show code" else "Preview HTML",
                                tint = colors.accent,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (previewHtml) "Code" else "Preview",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = colors.accent,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .clip(RoundedCornerShape(MintShapes.sm))
                            .clickable {
                                MintHaptics.confirm(view)
                                clipboard.setText(AnnotatedString(code))
                                copied = true
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("copy_code_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = if (copied) "Copied code" else "Copy code",
                            tint = if (copied) colors.accent else colors.inkSecondary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (copied) "Copied" else "Copy",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (copied) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (copied) colors.accent else colors.inkSecondary,
                        )
                    }
                }
            }
        }

        if (previewHtml) {
            InlineHtmlPreviewWidget(
                filePath = "inline-widget.html",
                title = "HTML preview",
                inlineHtmlOverride = code,
                modifier = Modifier.padding(4.dp),
            )
        } else {
        val codeScrollState = rememberScrollState()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(codeScrollState)
                    .padding(14.dp),
            ) {
                Text(
                    text = code,
                    style = HermesMonoStyle,
                    color = colors.ink,
                )
            }
            if (codeScrollState.canScrollForward) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(28.dp)
                        .height(48.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, colors.surface),
                            ),
                        ),
                )
            }
        }
        }
    }
}

@Composable
private fun MarkdownTable(block: MarkdownBlock.Table) {
    val colors = Tinta.colors
    val shape = RoundedCornerShape(MintShapes.md)
    val tableScrollState = rememberScrollState()
    val columnCount = maxOf(block.headers.size, block.rows.maxOfOrNull { it.size } ?: 0)
    val columnWidths = remember(block) {
        List(columnCount) { colIdx ->
            val headerLen = block.headers.getOrNull(colIdx)?.sumOf { spanTextLength(it) } ?: 0
            val maxRowLen = block.rows.maxOfOrNull { r ->
                r.getOrNull(colIdx)?.sumOf { spanTextLength(it) } ?: 0
            } ?: 0
            val chars = maxOf(headerLen, maxRowLen).coerceIn(8, 28)
            (chars * 8 + 28).dp.coerceIn(96.dp, 224.dp)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface),
    ) {
        Column(
            modifier = Modifier
                .horizontalScroll(tableScrollState)
                .width(IntrinsicSize.Max),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceElevated),
            ) {
                for (colIdx in 0 until columnCount) {
                    val cell = block.headers.getOrNull(colIdx).orEmpty()
                    TableCell(
                        spans = cell,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.ink,
                        columnWidth = columnWidths[colIdx],
                        codeBackground = colors.bg,
                    )
                }
            }
            block.rows.forEach { row ->
                HorizontalDivider(
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.hairline,
                    thickness = 0.75.dp,
                )
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (colIdx in 0 until columnCount) {
                        val cell = row.getOrNull(colIdx).orEmpty()
                        TableCell(
                            spans = cell,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSecondary,
                            columnWidth = columnWidths[colIdx],
                            codeBackground = colors.surfaceElevated,
                        )
                    }
                }
            }
        }
        if (tableScrollState.canScrollForward) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(26.dp)
                    .height(64.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, colors.surface),
                        ),
                    ),
            )
        }
    }
}

private fun spanTextLength(span: InlineSpan): Int = when (span) {
    is InlineSpan.Text -> span.text.length
    is InlineSpan.Bold -> span.text.length
    is InlineSpan.Italic -> span.text.length
    is InlineSpan.Code -> span.text.length + 2
    is InlineSpan.Link -> span.label.length
}

@Composable
private fun TableCell(
    spans: List<InlineSpan>,
    style: TextStyle,
    color: Color,
    columnWidth: androidx.compose.ui.unit.Dp,
    codeBackground: Color = Tinta.colors.surfaceElevated,
) {
    Text(
        text = buildInlineAnnotatedString(spans, codeBackground = codeBackground),
        style = style,
        color = color,
        modifier = Modifier
            .width(columnWidth)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    )
}

@Composable
private fun MarkdownImage(
    url: String,
    alt: String,
    onClick: (() -> Unit)? = null,
) {
    val colors = Tinta.colors
    val view = LocalView.current
    val model = rememberCoilImageModel(url)
    val shape = RoundedCornerShape(MintShapes.md)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .then(
                if (onClick != null) {
                    Modifier.clickable {
                        MintHaptics.tap(view)
                        onClick()
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        AsyncImage(
            model = model,
            contentDescription = alt.ifBlank { "Image attachment" },
            contentScale = ContentScale.FillWidth,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 80.dp, max = 280.dp),
        )
        if (alt.isNotBlank()) {
            Text(
                text = alt,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
fun rememberCoilImageModel(source: String): Any {
    return remember(source) {
        if (source.startsWith("data:image/", ignoreCase = true) && source.contains(";base64,")) {
            val base64Part = source.substringAfter(";base64,")
            runCatching { Base64.decode(base64Part, Base64.DEFAULT) }.getOrElse { source }
        } else {
            source
        }
    }
}

val LocalMentionAccents = compositionLocalOf<Map<String, Color>> { emptyMap() }

private val MENTION_TOKEN_REGEX = Regex("@([A-Za-z0-9][A-Za-z0-9._:-]*)")

internal data class MentionMatch(
    val start: Int,
    val end: Int,
    val key: String,
)

internal fun findMentionMatches(
    text: String,
    knownKeys: Set<String>,
): List<MentionMatch> {
    if (text.isEmpty() || '@' !in text) return emptyList()
    val sortedMultiWord = knownKeys
        .filter { it.contains(' ') && it.length >= 2 }
        .sortedByDescending { it.length }
    val results = mutableListOf<MentionMatch>()
    var i = 0
    while (i < text.length) {
        if (text[i] == '@') {
            val validBoundaryBefore = i == 0 || text[i - 1].isWhitespace() || text[i - 1] in "([{\"'`,"
            if (validBoundaryBefore) {
                var matched: MentionMatch? = null
                // 1) Try multi-word agent display names (e.g. @Chief of Staff)
                for (name in sortedMultiWord) {
                    val end = i + 1 + name.length
                    if (end <= text.length &&
                        text.regionMatches(i + 1, name, 0, name.length, ignoreCase = true)
                    ) {
                        val validAfter = end == text.length || !text[end].isLetterOrDigit()
                        if (validAfter) {
                            matched = MentionMatch(i, end, name)
                            break
                        }
                    }
                }
                // 2) Try canonical @handle or @all / @everyone
                if (matched == null) {
                    val m = MENTION_TOKEN_REGEX.matchAt(text, i)
                    if (m != null) {
                        val handle = m.groupValues[1].lowercase()
                        if (handle in knownKeys || handle == "all" || handle == "everyone") {
                            matched = MentionMatch(m.range.first, m.range.last + 1, handle)
                        }
                    }
                }
                if (matched != null) {
                    results += matched
                    i = matched.end
                    continue
                }
            }
        }
        i++
    }
    return results
}

fun AnnotatedString.Builder.appendTextWithMentions(
    text: String,
    mentionAccents: Map<String, Color>,
    defaultAccent: Color,
    isDark: Boolean,
) {
    val matches = findMentionMatches(text, mentionAccents.keys)
    if (matches.isEmpty()) {
        append(text)
        return
    }
    var cursor = 0
    matches.forEach { match ->
        if (match.start > cursor) {
            append(text.substring(cursor, match.start))
        }
        val tint = mentionAccents[match.key] ?: defaultAccent
        withStyle(
            SpanStyle(
                color = tint,
                fontWeight = FontWeight.SemiBold,
                background = tint.copy(alpha = if (isDark) 0.18f else 0.14f),
            ),
        ) {
            append(text.substring(match.start, match.end))
        }
        cursor = match.end
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}

fun buildMentionAnnotatedString(
    text: String,
    mentionAccents: Map<String, Color>,
    defaultAccent: Color,
    isDark: Boolean,
): AnnotatedString = buildAnnotatedString {
    appendTextWithMentions(
        text = text,
        mentionAccents = mentionAccents,
        defaultAccent = defaultAccent,
        isDark = isDark,
    )
}

class MentionHighlightTransformation(
    private val mentionAccents: Map<String, Color>,
    private val defaultAccent: Color,
    private val isDark: Boolean,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.isEmpty() || '@' !in raw) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        return TransformedText(
            buildMentionAnnotatedString(
                text = raw,
                mentionAccents = mentionAccents,
                defaultAccent = defaultAccent,
                isDark = isDark,
            ),
            OffsetMapping.Identity,
        )
    }
}

@Composable
fun buildInlineAnnotatedString(
    spans: List<InlineSpan>,
    codeBackground: Color = Tinta.colors.surfaceElevated,
): AnnotatedString {
    val colors = Tinta.colors
    val mentionAccents = LocalMentionAccents.current
    return remember(spans, colors, codeBackground, mentionAccents) {
        buildAnnotatedString {
            spans.forEach { span ->
                when (span) {
                    is InlineSpan.Text -> appendTextWithMentions(
                        text = span.text,
                        mentionAccents = mentionAccents,
                        defaultAccent = colors.accent,
                        isDark = colors.isDark,
                    )
                    is InlineSpan.Bold -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                        appendTextWithMentions(
                            text = span.text,
                            mentionAccents = mentionAccents,
                            defaultAccent = colors.accent,
                            isDark = colors.isDark,
                        )
                    }
                    is InlineSpan.Italic -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        appendTextWithMentions(
                            text = span.text,
                            mentionAccents = mentionAccents,
                            defaultAccent = colors.accent,
                            isDark = colors.isDark,
                        )
                    }
                    is InlineSpan.Code -> withStyle(
                        SpanStyle(
                            fontFamily = HermesMonoFamily,
                            fontSize = 13.5.sp,
                            background = codeBackground,
                            color = colors.ink,
                        ),
                    ) {
                        append(" ${span.text} ")
                    }
                    is InlineSpan.Link -> {
                        withLink(
                            LinkAnnotation.Url(
                                url = span.url,
                                styles = TextLinkStyles(
                                    style = SpanStyle(
                                        color = colors.accent,
                                        textDecoration = TextDecoration.Underline,
                                    ),
                                ),
                            ),
                        ) {
                            append(span.label)
                        }
                    }
                }
            }
        }
    }
}
