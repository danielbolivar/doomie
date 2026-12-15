package dev.hermes.android.ui.components

import android.util.Base64
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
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
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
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
import dev.hermes.android.R
import dev.hermes.android.data.ImmutableMarkdownBlocks
import dev.hermes.android.data.IncrementalMarkdownParser
import dev.hermes.android.data.InlineSpan
import dev.hermes.android.data.MarkdownBlock
import dev.hermes.android.data.MarkdownParser
import dev.hermes.android.ui.theme.DarkTintaColors
import dev.hermes.android.ui.theme.HermesMonoFamily
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.Tinta
import dev.hermes.android.ui.theme.TintaColors
import kotlin.math.abs
import kotlinx.coroutines.delay

private val CALLOUT_PREFIX_REGEX = Regex(
    pattern = """^\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)]\s*\n?""",
    option = RegexOption.IGNORE_CASE,
)

internal const val INLINE_CODE_BG_TAG = "doomie_inline_code_bg"

internal data class InlineCodeLineSlice(
    val line: Int,
    val startOffset: Int,
    val endOffset: Int,
)

private fun Char.isInvisibleInlineCodeSpace(): Boolean =
    isWhitespace() || this == '\u200A' || this == '\u2009' || this == '\u00A0' || this == '\u2060'

/**
 * Splits an inline code annotation range into strictly visible per-line character ranges.
 * Prevents detached vertical gray slivers at the end of a preceding line when an inline
 * code span wraps onto the next line or begins/ends with whitespace.
 */
internal fun computeVisibleInlineCodeLineSlices(
    rawText: CharSequence,
    rangeStart: Int,
    rangeEndExclusive: Int,
    lineForOffset: (Int) -> Int,
    lineStart: (Int) -> Int,
    lineVisibleEndExclusive: (Int) -> Int,
): List<InlineCodeLineSlice> {
    val totalLen = rawText.length
    if (totalLen == 0 || rangeEndExclusive <= rangeStart) return emptyList()
    var safeStart = rangeStart.coerceIn(0, totalLen - 1)
    var safeEnd = (rangeEndExclusive - 1).coerceIn(0, totalLen - 1)
    while (safeStart <= safeEnd && rawText[safeStart].isInvisibleInlineCodeSpace()) safeStart++
    while (safeEnd >= safeStart && rawText[safeEnd].isInvisibleInlineCodeSpace()) safeEnd--
    if (safeStart > safeEnd) return emptyList()

    val firstLine = lineForOffset(safeStart)
    val lastLine = lineForOffset(safeEnd)
    if (lastLine < firstLine) return emptyList()

    val slices = ArrayList<InlineCodeLineSlice>(lastLine - firstLine + 1)
    for (line in firstLine..lastLine) {
        val visibleEnd = lineVisibleEndExclusive(line) - 1
        var s = maxOf(safeStart, lineStart(line))
        var e = minOf(safeEnd, visibleEnd)
        if (e < s) continue
        while (s <= e && rawText[s].isInvisibleInlineCodeSpace()) s++
        while (e >= s && rawText[e].isInvisibleInlineCodeSpace()) e--
        if (s <= e) {
            slices.add(InlineCodeLineSlice(line = line, startOffset = s, endOffset = e))
        }
    }
    return slices
}

@Immutable
data class ImmutableInlineContent(
    val content: Map<String, InlineTextContent> = emptyMap(),
) {
    companion object {
        val Empty = ImmutableInlineContent(emptyMap())
    }
}

@Composable
private fun InlineCodeAwareText(
    text: AnnotatedString,
    style: TextStyle,
    color: Color,
    codeBackground: Color,
    modifier: Modifier = Modifier,
    inlineContent: ImmutableInlineContent = ImmutableInlineContent.Empty,
) {
    val codeRanges = remember(text) { text.getStringAnnotations(INLINE_CODE_BG_TAG, 0, text.length) }
    if (codeRanges.isEmpty()) {
        Text(
            text = text,
            inlineContent = inlineContent.content,
            style = style,
            color = color,
            modifier = modifier,
        )
        return
    }
    val cachedLayoutAndSlices = remember(text, codeRanges) {
        mutableStateOf<Pair<TextLayoutResult, List<InlineCodeLineSlice>>?>(null)
    }
    Text(
        text = text,
        inlineContent = inlineContent.content,
        style = style,
        color = color,
        onTextLayout = { layout ->
            val rawText = layout.layoutInput.text.text
            val allSlices = if (rawText.isEmpty()) {
                emptyList()
            } else {
                buildList(codeRanges.size) {
                    for (rIdx in codeRanges.indices) {
                        val range = codeRanges[rIdx]
                        addAll(
                            computeVisibleInlineCodeLineSlices(
                                rawText = rawText,
                                rangeStart = range.start,
                                rangeEndExclusive = range.end,
                                lineForOffset = layout::getLineForOffset,
                                lineStart = layout::getLineStart,
                                lineVisibleEndExclusive = { line -> layout.getLineEnd(line, visibleEnd = true) },
                            ),
                        )
                    }
                }
            }
            cachedLayoutAndSlices.value = layout to allSlices
        },
        modifier = modifier.drawBehind {
            val pair = cachedLayoutAndSlices.value ?: return@drawBehind
            val layout = pair.first
            val slices = pair.second
            if (slices.isEmpty()) return@drawBehind
            val padX = 2.5.dp.toPx()
            val insetY = 1.75.dp.toPx()
            val corner = CornerRadius(4.5.dp.toPx(), 4.5.dp.toPx())
            for (sIdx in slices.indices) {
                val slice = slices[sIdx]
                val startBox = layout.getBoundingBox(slice.startOffset)
                val endBox = layout.getBoundingBox(slice.endOffset)
                val rawLeft = minOf(startBox.left, endBox.left)
                val rawRight = maxOf(startBox.right, endBox.right)
                // Never paint a sliver for a zero-width / degenerate glyph box
                if (rawRight - rawLeft <= 0.5f) continue
                val left = (rawLeft - padX).coerceAtLeast(0f)
                val right = (rawRight + padX).coerceAtMost(size.width)
                val rawTop = layout.getLineTop(slice.line)
                val rawBottom = layout.getLineBottom(slice.line)
                val top = rawTop + insetY
                val bottom = (rawBottom - insetY).coerceAtLeast(top + 2f)
                if (right > left + 1f) {
                    drawRoundRect(
                        color = codeBackground,
                        topLeft = Offset(left, top),
                        size = Size(right - left, bottom - top),
                        cornerRadius = corner,
                    )
                }
            }
        },
    )
}

@Composable
fun RichMarkdown(
    markdown: String,
    modifier: Modifier = Modifier,
    textColor: Color = Tinta.colors.ink,
    onImageClick: ((String) -> Unit)? = null,
    mutedTextColor: Color = Tinta.colors.inkMuted,
    secondaryTextColor: Color = Tinta.colors.inkSecondary,
    linkColor: Color = Tinta.colors.accent,
    inlineCodeBackground: Color = Tinta.colors.surfaceElevated,
    inlineCodeColor: Color = Tinta.colors.ink,
    surfaceBackground: Color = Tinta.colors.surface,
    surfaceElevatedBackground: Color = Tinta.colors.surfaceElevated,
    dividerColor: Color = Tinta.colors.hairlineStrong,
    autoLinkUrls: Boolean = false,
    compactBlockSpacing: Boolean = false,
    inlineContent: Map<String, InlineTextContent> = emptyMap(),
    inlineAttachmentCount: Int = 0,
    isStreaming: Boolean = false,
    cacheMessageId: String? = null,
) {
    val stableInlineContent = remember(inlineContent) {
        if (inlineContent.isEmpty()) ImmutableInlineContent.Empty else ImmutableInlineContent(inlineContent)
    }
    val spacing = if (compactBlockSpacing) 7.dp else 10.dp
    if (isStreaming) {
        val incrementalParser = remember { IncrementalMarkdownParser() }
        val (stableBlocks, tailBlocks) = remember(markdown, incrementalParser) {
            incrementalParser.parse(markdown)
        }
        if (stableBlocks.blocks.isEmpty() && tailBlocks.blocks.isEmpty()) return

        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            if (stableBlocks.blocks.isNotEmpty()) {
                // Completed prefix blocks stay reference-equal across streaming ticks so Compose
                // skips recomposing all earlier paragraphs, headings, lists, tables, and code blocks.
                MarkdownBlocksColumn(
                    blocks = stableBlocks,
                    textColor = textColor,
                    onImageClick = onImageClick,
                    mutedTextColor = mutedTextColor,
                    secondaryTextColor = secondaryTextColor,
                    linkColor = linkColor,
                    inlineCodeBackground = inlineCodeBackground,
                    inlineCodeColor = inlineCodeColor,
                    surfaceBackground = surfaceBackground,
                    surfaceElevatedBackground = surfaceElevatedBackground,
                    dividerColor = dividerColor,
                    autoLinkUrls = autoLinkUrls,
                    compactBlockSpacing = compactBlockSpacing,
                    inlineContent = stableInlineContent,
                    inlineAttachmentCount = inlineAttachmentCount,
                )
            }
            if (tailBlocks.blocks.isNotEmpty()) {
                MarkdownBlocksColumn(
                    blocks = tailBlocks,
                    textColor = textColor,
                    onImageClick = onImageClick,
                    mutedTextColor = mutedTextColor,
                    secondaryTextColor = secondaryTextColor,
                    linkColor = linkColor,
                    inlineCodeBackground = inlineCodeBackground,
                    inlineCodeColor = inlineCodeColor,
                    surfaceBackground = surfaceBackground,
                    surfaceElevatedBackground = surfaceElevatedBackground,
                    dividerColor = dividerColor,
                    autoLinkUrls = autoLinkUrls,
                    compactBlockSpacing = compactBlockSpacing,
                    inlineContent = stableInlineContent,
                    inlineAttachmentCount = inlineAttachmentCount,
                )
            }
        }
        return
    }

    val blocks = remember(cacheMessageId, markdown) {
        MarkdownParser.parseImmutable(markdown = markdown, messageId = cacheMessageId)
    }
    if (blocks.blocks.isEmpty()) return

    MarkdownBlocksColumn(
        blocks = blocks,
        modifier = modifier,
        textColor = textColor,
        onImageClick = onImageClick,
        mutedTextColor = mutedTextColor,
        secondaryTextColor = secondaryTextColor,
        linkColor = linkColor,
        inlineCodeBackground = inlineCodeBackground,
        inlineCodeColor = inlineCodeColor,
        surfaceBackground = surfaceBackground,
        surfaceElevatedBackground = surfaceElevatedBackground,
        dividerColor = dividerColor,
        autoLinkUrls = autoLinkUrls,
        compactBlockSpacing = compactBlockSpacing,
        inlineContent = stableInlineContent,
        inlineAttachmentCount = inlineAttachmentCount,
    )
}

@Composable
private fun MarkdownBlocksColumn(
    blocks: ImmutableMarkdownBlocks,
    modifier: Modifier = Modifier,
    textColor: Color = Tinta.colors.ink,
    onImageClick: ((String) -> Unit)? = null,
    mutedTextColor: Color = Tinta.colors.inkMuted,
    secondaryTextColor: Color = Tinta.colors.inkSecondary,
    linkColor: Color = Tinta.colors.accent,
    inlineCodeBackground: Color = Tinta.colors.surfaceElevated,
    inlineCodeColor: Color = Tinta.colors.ink,
    surfaceBackground: Color = Tinta.colors.surface,
    surfaceElevatedBackground: Color = Tinta.colors.surfaceElevated,
    dividerColor: Color = Tinta.colors.hairlineStrong,
    autoLinkUrls: Boolean = false,
    compactBlockSpacing: Boolean = false,
    inlineContent: ImmutableInlineContent = ImmutableInlineContent.Empty,
    inlineAttachmentCount: Int = 0,
) {
    val colors = Tinta.colors
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(if (compactBlockSpacing) 7.dp else 10.dp),
    ) {
        blocks.blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    }
                    InlineCodeAwareText(
                        text = buildInlineAnnotatedString(
                            spans = block.spans,
                            codeBackground = inlineCodeBackground,
                            codeColor = inlineCodeColor,
                            mutedColor = mutedTextColor,
                            linkColor = linkColor,
                            autoLinkUrls = autoLinkUrls,
                            inlineAttachmentCount = inlineAttachmentCount,
                        ),
                        inlineContent = inlineContent,
                        style = style,
                        color = textColor,
                        codeBackground = inlineCodeBackground,
                    )
                }

                is MarkdownBlock.Paragraph -> {
                    InlineCodeAwareText(
                        text = buildInlineAnnotatedString(
                            spans = block.spans,
                            codeBackground = inlineCodeBackground,
                            codeColor = inlineCodeColor,
                            mutedColor = mutedTextColor,
                            linkColor = linkColor,
                            autoLinkUrls = autoLinkUrls,
                            inlineAttachmentCount = inlineAttachmentCount,
                        ),
                        inlineContent = inlineContent,
                        style = MaterialTheme.typography.bodyLarge,
                        color = textColor,
                        codeBackground = inlineCodeBackground,
                    )
                }

                is MarkdownBlock.BulletList -> {
                    Column(verticalArrangement = Arrangement.spacedBy(if (compactBlockSpacing) 4.dp else 6.dp)) {
                        block.items.forEachIndexed { idx, itemSpans ->
                            val indent = block.itemIndent(idx)
                            val firstText = (itemSpans.firstOrNull() as? InlineSpan.Text)?.text.orEmpty()
                            val taskChecked = firstText.startsWith("[x] ", ignoreCase = true)
                            val taskUnchecked = firstText.startsWith("[ ] ")
                            val displaySpans = if (taskChecked || taskUnchecked) {
                                listOf(InlineSpan.Text(firstText.drop(4))) + itemSpans.drop(1)
                            } else {
                                itemSpans
                            }
                            val bulletGlyph = when (indent % 3) {
                                0 -> "•"
                                1 -> "◦"
                                else -> "▪"
                            }
                            Row(
                                modifier = Modifier
                                    .then(if (compactBlockSpacing) Modifier else Modifier.fillMaxWidth())
                                    .padding(start = (indent * 16).dp),
                                horizontalArrangement = Arrangement.spacedBy(if (compactBlockSpacing) 8.dp else 10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                DisableSelection {
                                    when {
                                        taskChecked -> Icon(
                                            imageVector = Icons.Rounded.CheckBox,
                                            contentDescription = stringResource(R.string.markdown_checked),
                                            tint = linkColor,
                                            modifier = Modifier
                                                .padding(top = 3.dp)
                                                .size(17.dp),
                                        )
                                        taskUnchecked -> Icon(
                                            imageVector = Icons.Rounded.CheckBoxOutlineBlank,
                                            contentDescription = stringResource(R.string.markdown_unchecked),
                                            tint = mutedTextColor,
                                            modifier = Modifier
                                                .padding(top = 3.dp)
                                                .size(17.dp),
                                        )
                                        else -> Text(
                                            text = bulletGlyph,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = mutedTextColor,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                                InlineCodeAwareText(
                                    text = buildInlineAnnotatedString(
                                        spans = displaySpans,
                                        codeBackground = inlineCodeBackground,
                                        codeColor = inlineCodeColor,
                                        mutedColor = mutedTextColor,
                                        linkColor = linkColor,
                                        autoLinkUrls = autoLinkUrls,
                                        inlineAttachmentCount = inlineAttachmentCount,
                                    ),
                                    inlineContent = inlineContent,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (taskChecked) mutedTextColor else textColor,
                                    codeBackground = inlineCodeBackground,
                                    modifier = Modifier.weight(1f, fill = !compactBlockSpacing),
                                )
                            }
                        }
                    }
                }

                is MarkdownBlock.CheckList -> {
                    Column(verticalArrangement = Arrangement.spacedBy(if (compactBlockSpacing) 4.dp else 6.dp)) {
                        block.items.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .then(if (compactBlockSpacing) Modifier else Modifier.fillMaxWidth())
                                    .padding(start = (item.indentLevel * 16).dp),
                                horizontalArrangement = Arrangement.spacedBy(if (compactBlockSpacing) 8.dp else 10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                DisableSelection {
                                    Icon(
                                        imageVector = if (item.checked) {
                                            Icons.Rounded.CheckBox
                                        } else {
                                            Icons.Rounded.CheckBoxOutlineBlank
                                        },
                                        contentDescription = stringResource(
                                            if (item.checked) R.string.markdown_checked else R.string.markdown_unchecked,
                                        ),
                                        tint = if (item.checked) linkColor else mutedTextColor,
                                        modifier = Modifier
                                            .padding(top = 3.dp)
                                            .size(17.dp),
                                    )
                                }
                                InlineCodeAwareText(
                                    text = buildInlineAnnotatedString(
                                        spans = item.spans,
                                        codeBackground = inlineCodeBackground,
                                        codeColor = inlineCodeColor,
                                        mutedColor = mutedTextColor,
                                        linkColor = linkColor,
                                        autoLinkUrls = autoLinkUrls,
                                        inlineAttachmentCount = inlineAttachmentCount,
                                    ),
                                    inlineContent = inlineContent,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                                    ),
                                    color = if (item.checked) mutedTextColor else textColor,
                                    codeBackground = inlineCodeBackground,
                                    modifier = Modifier.weight(1f, fill = !compactBlockSpacing),
                                )
                            }
                        }
                    }
                }

                MarkdownBlock.ThematicBreak -> {
                    HorizontalDivider(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        color = dividerColor,
                        thickness = 1.dp,
                    )
                }

                is MarkdownBlock.NumberedList -> {
                    Column(verticalArrangement = Arrangement.spacedBy(if (compactBlockSpacing) 4.dp else 6.dp)) {
                        block.items.forEachIndexed { idx, (number, itemSpans) ->
                            val indent = block.itemIndent(idx)
                            Row(
                                modifier = Modifier
                                    .then(if (compactBlockSpacing) Modifier else Modifier.fillMaxWidth())
                                    .padding(start = (indent * 16).dp),
                                horizontalArrangement = Arrangement.spacedBy(if (compactBlockSpacing) 8.dp else 10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                DisableSelection {
                                    Text(
                                        text = "$number.",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = mutedTextColor,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                                InlineCodeAwareText(
                                    text = buildInlineAnnotatedString(
                                        spans = itemSpans,
                                        codeBackground = inlineCodeBackground,
                                        codeColor = inlineCodeColor,
                                        mutedColor = mutedTextColor,
                                        linkColor = linkColor,
                                        autoLinkUrls = autoLinkUrls,
                                        inlineAttachmentCount = inlineAttachmentCount,
                                    ),
                                    inlineContent = inlineContent,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = textColor,
                                    codeBackground = inlineCodeBackground,
                                    modifier = Modifier.weight(1f, fill = !compactBlockSpacing),
                                )
                            }
                        }
                    }
                }

                is MarkdownBlock.Quote -> {
                    val firstSpanText = (block.spans.firstOrNull() as? InlineSpan.Text)?.text.orEmpty()
                    val calloutMatch = remember(firstSpanText) {
                        CALLOUT_PREFIX_REGEX.find(firstSpanText)
                    }
                    val calloutKind = calloutMatch?.groupValues?.get(1)?.uppercase()
                    val calloutBarColor = when (calloutKind) {
                        "NOTE", "TIP", "IMPORTANT" -> linkColor
                        "WARNING" -> colors.amber
                        "CAUTION" -> colors.danger
                        else -> dividerColor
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
                            .background(surfaceBackground),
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
                                val calloutLabel = when (calloutKind) {
                                    "NOTE" -> stringResource(R.string.markdown_callout_note)
                                    "TIP" -> stringResource(R.string.markdown_callout_tip)
                                    "IMPORTANT" -> stringResource(R.string.markdown_callout_important)
                                    "WARNING" -> stringResource(R.string.markdown_callout_warning)
                                    "CAUTION" -> stringResource(R.string.markdown_callout_caution)
                                    else -> calloutKind.lowercase().replaceFirstChar { it.uppercase() }
                                }
                                Text(
                                    text = calloutLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = calloutBarColor,
                                )
                            }
                            if (displayQuoteSpans.isNotEmpty()) {
                                InlineCodeAwareText(
                                    text = buildInlineAnnotatedString(
                                        spans = displayQuoteSpans,
                                        codeBackground = inlineCodeBackground,
                                        codeColor = inlineCodeColor,
                                        mutedColor = mutedTextColor,
                                        linkColor = linkColor,
                                        autoLinkUrls = autoLinkUrls,
                                        inlineAttachmentCount = inlineAttachmentCount,
                                    ),
                                    inlineContent = inlineContent,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = secondaryTextColor,
                                    codeBackground = inlineCodeBackground,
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
                                surfaceBackground = surfaceBackground,
                                headerBackground = surfaceElevatedBackground,
                                textColor = textColor,
                                mutedTextColor = mutedTextColor,
                                secondaryTextColor = secondaryTextColor,
                                accentColor = linkColor,
                            )
                        }
                    }
                }

                is MarkdownBlock.Table -> {
                    MarkdownTable(
                        block = block,
                        surfaceBackground = surfaceBackground,
                        headerBackground = surfaceElevatedBackground,
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        mutedTextColor = mutedTextColor,
                        linkColor = linkColor,
                        dividerColor = dividerColor,
                        inlineCodeBackground = inlineCodeBackground,
                        inlineCodeColor = inlineCodeColor,
                    )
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
    surfaceBackground: Color = Tinta.colors.surface,
    headerBackground: Color = Tinta.colors.surfaceElevated,
    textColor: Color = Tinta.colors.ink,
    mutedTextColor: Color = Tinta.colors.inkMuted,
    secondaryTextColor: Color = Tinta.colors.inkSecondary,
    accentColor: Color = Tinta.colors.accent,
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val view = LocalView.current
    val colors = Tinta.colors
    val syntaxPalette = if (!colors.isDark && textColor.luminance() > 0.5f) DarkTintaColors else colors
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
            .background(surfaceBackground),
    ) {
        DisableSelection {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBackground)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = language.ifBlank { stringResource(R.string.media_tab_code).lowercase() },
                    style = HermesMonoStyle.copy(fontSize = 12.sp),
                    color = mutedTextColor,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (canPreviewHtml) {
                        Row(
                            modifier = Modifier
                                .tintaMinTouchTarget()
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
                                contentDescription = stringResource(
                                    if (previewHtml) R.string.media_show_code else R.string.media_preview_html,
                                ),
                                tint = accentColor,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = stringResource(
                                    if (previewHtml) R.string.media_tab_code else R.string.media_tab_preview,
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = accentColor,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .tintaMinTouchTarget()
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
                            contentDescription = stringResource(
                                if (copied) R.string.media_copied_code else R.string.media_copy_code,
                            ),
                            tint = if (copied) accentColor else secondaryTextColor,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = stringResource(
                                if (copied) R.string.action_copied else R.string.action_copy,
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (copied) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (copied) accentColor else secondaryTextColor,
                        )
                    }
                }
            }
        }

        if (previewHtml) {
            InlineHtmlPreviewWidget(
                filePath = "inline-widget.html",
                title = stringResource(R.string.media_html_preview),
                inlineHtmlOverride = code,
                modifier = Modifier.padding(4.dp),
            )
        } else {
        val codeScrollState = rememberScrollState()
        val highlightedCode = remember(code, language, syntaxPalette) {
            highlightSyntaxCode(code = code, language = language, colors = syntaxPalette)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(surfaceBackground)
                .consumeHorizontalScrollDrag(codeScrollState),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(codeScrollState)
                    .padding(14.dp),
            ) {
                Text(
                    text = highlightedCode,
                    style = HermesMonoStyle,
                    color = textColor,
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
                                listOf(Color.Transparent, surfaceBackground),
                            ),
                        ),
                )
            }
        }
        }
    }
}

@Composable
private fun MarkdownTable(
    block: MarkdownBlock.Table,
    surfaceBackground: Color = Tinta.colors.surface,
    headerBackground: Color = Tinta.colors.surfaceElevated,
    textColor: Color = Tinta.colors.ink,
    secondaryTextColor: Color = Tinta.colors.inkSecondary,
    mutedTextColor: Color = Tinta.colors.inkMuted,
    linkColor: Color = Tinta.colors.accent,
    dividerColor: Color = Tinta.colors.hairline,
    inlineCodeBackground: Color = Tinta.colors.surfaceElevated,
    inlineCodeColor: Color = Tinta.colors.ink,
) {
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
            .background(surfaceBackground)
            .consumeHorizontalScrollDrag(tableScrollState),
    ) {
        Column(
            modifier = Modifier
                .horizontalScroll(tableScrollState)
                .width(IntrinsicSize.Max),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBackground),
            ) {
                for (colIdx in 0 until columnCount) {
                    val cell = block.headers.getOrNull(colIdx).orEmpty()
                    TableCell(
                        spans = cell,
                        style = MaterialTheme.typography.titleSmall,
                        color = textColor,
                        columnWidth = columnWidths[colIdx],
                        codeBackground = surfaceBackground,
                        codeColor = inlineCodeColor,
                        mutedColor = mutedTextColor,
                        linkColor = linkColor,
                    )
                }
            }
            block.rows.forEach { row ->
                HorizontalDivider(
                    modifier = Modifier.fillMaxWidth(),
                    color = dividerColor,
                    thickness = 0.75.dp,
                )
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (colIdx in 0 until columnCount) {
                        val cell = row.getOrNull(colIdx).orEmpty()
                        TableCell(
                            spans = cell,
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondaryTextColor,
                            columnWidth = columnWidths[colIdx],
                            codeBackground = inlineCodeBackground,
                            codeColor = inlineCodeColor,
                            mutedColor = mutedTextColor,
                            linkColor = linkColor,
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
                            listOf(Color.Transparent, surfaceBackground),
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
    is InlineSpan.Strikethrough -> span.text.length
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
    codeColor: Color = Tinta.colors.ink,
    mutedColor: Color = Tinta.colors.inkMuted,
    linkColor: Color = Tinta.colors.accent,
) {
    InlineCodeAwareText(
        text = buildInlineAnnotatedString(
            spans = spans,
            codeBackground = codeBackground,
            codeColor = codeColor,
            mutedColor = mutedColor,
            linkColor = linkColor,
        ),
        style = style,
        color = color,
        codeBackground = codeBackground,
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
            contentDescription = alt.ifBlank { stringResource(R.string.media_image_attachment) },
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
val LocalMentionAgentIds = compositionLocalOf<Map<String, String>> { emptyMap() }
val LocalOnMentionAgentClick = compositionLocalOf<((String) -> Unit)?> { null }
val LocalSearchHighlightQuery = compositionLocalOf { "" }

internal fun applySearchHighlight(
    base: AnnotatedString,
    query: String,
    accent: Color,
    isDark: Boolean,
): AnnotatedString {
    val cleanQuery = query.trim()
    if (cleanQuery.isEmpty() || base.text.isEmpty()) return base
    val lowerText = base.text.lowercase()
    val lowerQuery = cleanQuery.lowercase()
    var matchIdx = lowerText.indexOf(lowerQuery)
    if (matchIdx < 0) return base
    val highlightBg = accent.copy(alpha = if (isDark) 0.22f else 0.16f)
    val highlightFg = if (isDark) androidx.compose.ui.graphics.lerp(accent, Color.White, 0.28f) else accent
    val highlightStyle = SpanStyle(
        color = highlightFg,
        background = highlightBg,
        fontWeight = FontWeight.SemiBold,
    )
    return buildAnnotatedString {
        append(base)
        while (matchIdx >= 0) {
            addStyle(highlightStyle, matchIdx, matchIdx + cleanQuery.length)
            matchIdx = lowerText.indexOf(lowerQuery, startIndex = matchIdx + cleanQuery.length)
        }
    }
}

private val MENTION_TOKEN_REGEX = Regex("@([\\p{L}\\p{N}][\\p{L}\\p{N}._:-]*)")

internal data class MentionMatch(
    val start: Int,
    val end: Int,
    val key: String,
)

internal fun findMentionMatches(
    text: String,
    knownKeys: Set<String>,
): List<MentionMatch> {
    if (knownKeys.isEmpty() || text.isEmpty() || '@' !in text) return emptyList()
    var hasMultiWord = false
    for (k in knownKeys) {
        if (k.length >= 2 && ' ' in k) {
            hasMultiWord = true
            break
        }
    }
    val sortedMultiWord = if (hasMultiWord) {
        knownKeys
            .filter { it.length >= 2 && ' ' in it }
            .sortedByDescending { it.length }
    } else {
        emptyList()
    }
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
                // 2) Try canonical @handle (strictly must exist in knownKeys)
                if (matched == null) {
                    val m = MENTION_TOKEN_REGEX.matchAt(text, i)
                    if (m != null) {
                        val rawHandle = m.groupValues[1]
                        val handle = rawHandle.lowercase()
                        if (handle in knownKeys) {
                            matched = MentionMatch(m.range.first, m.range.last + 1, handle)
                        } else {
                            val trimmedRaw = rawHandle.trimEnd('.', ':')
                            val trimmedKey = trimmedRaw.lowercase()
                            if (trimmedRaw.isNotEmpty() && trimmedRaw.length < rawHandle.length && trimmedKey in knownKeys) {
                                matched = MentionMatch(m.range.first, m.range.first + 1 + trimmedRaw.length, trimmedKey)
                            }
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

private fun Modifier.consumeHorizontalScrollDrag(scrollState: ScrollState): Modifier =
    pointerInput(scrollState) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var prevPos = down.position
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                if (scrollState.maxValue > 0) {
                    val dx = change.position.x - prevPos.x
                    val dy = change.position.y - prevPos.y
                    if (abs(dx) > abs(dy) && abs(dx) > 0.5f) {
                        change.consume()
                    }
                }
                prevPos = change.position
            }
        }
    }

private val CODE_KEYWORDS = setOf(
    "fun", "val", "var", "class", "object", "interface", "sealed", "data", "enum", "override",
    "private", "internal", "public", "protected", "suspend", "inline", "return", "if", "else",
    "when", "for", "while", "do", "try", "catch", "finally", "throw", "import", "package", "as",
    "is", "in", "by", "companion", "lateinit", "const", "typealias",
    "def", "lambda", "async", "await", "yield", "from", "with", "pass", "raise", "except", "elif",
    "function", "const", "let", "export", "default", "extends", "implements", "typeof", "new",
    "fn", "mut", "pub", "struct", "impl", "trait", "match", "use", "mod", "crate", "self", "super",
    "func", "go", "defer", "chan", "select", "range", "type", "map",
    "SELECT", "FROM", "WHERE", "INSERT", "INTO", "UPDATE", "DELETE", "JOIN", "ON", "GROUP", "ORDER",
    "select", "from", "where", "insert", "into", "update", "delete", "join", "on", "group", "order",
    "true", "false", "null", "nil", "None", "True", "False",
)

private val HASH_COMMENT_LANGS = setOf(
    "python", "py", "bash", "sh", "zsh", "shell", "yaml", "yml", "toml", "ruby", "rb", "r", "perl", "dockerfile",
)

internal fun highlightSyntaxCode(
    code: String,
    language: String,
    colors: TintaColors,
): AnnotatedString {
    if (code.isEmpty()) return AnnotatedString("")
    val lang = language.trim().lowercase()
    val supportsHashComments = lang in HASH_COMMENT_LANGS
    val keywordStyle = SpanStyle(color = colors.accent, fontWeight = FontWeight.Medium)
    val stringStyle = SpanStyle(color = colors.success)
    val commentStyle = SpanStyle(color = colors.inkMuted, fontStyle = FontStyle.Italic)
    val numberStyle = SpanStyle(color = colors.amber)

    return buildAnnotatedString {
        append(code)
        var i = 0
        val n = code.length
        while (i < n) {
            val ch = code[i]
            // Line comment //
            if (ch == '/' && i + 1 < n && code[i + 1] == '/') {
                val lineEnd = code.indexOf('\n', i).let { if (it == -1) n else it }
                addStyle(commentStyle, i, lineEnd)
                i = lineEnd
                continue
            }
            // Block comment /* ... */
            if (ch == '/' && i + 1 < n && code[i + 1] == '*') {
                val close = code.indexOf("*/", i + 2).let { if (it == -1) n else it + 2 }
                addStyle(commentStyle, i, close)
                i = close
                continue
            }
            // Hash comment # ... (shell, python, yaml, etc.)
            if (supportsHashComments && ch == '#') {
                val lineEnd = code.indexOf('\n', i).let { if (it == -1) n else it }
                addStyle(commentStyle, i, lineEnd)
                i = lineEnd
                continue
            }
            // Strings "...", '...', `...`
            if (ch == '"' || ch == '\'' || ch == '`') {
                val quote = ch
                var end = i + 1
                while (end < n) {
                    if (code[end] == '\\' && end + 1 < n) {
                        end += 2
                        continue
                    }
                    if (code[end] == quote) {
                        end++
                        break
                    }
                    if (code[end] == '\n' && quote != '`') break
                    end++
                }
                addStyle(stringStyle, i, end)
                i = end
                continue
            }
            // Numbers
            if (ch.isDigit() && (i == 0 || !code[i - 1].isLetterOrDigit() && code[i - 1] != '_')) {
                var end = i + 1
                while (end < n && (code[end].isLetterOrDigit() || code[end] == '.' || code[end] == '_')) {
                    end++
                }
                addStyle(numberStyle, i, end)
                i = end
                continue
            }
            // Identifiers & keywords
            if (ch.isLetter() || ch == '_') {
                var end = i + 1
                while (end < n && (code[end].isLetterOrDigit() || code[end] == '_')) {
                    end++
                }
                val word = code.substring(i, end)
                if (word in CODE_KEYWORDS) {
                    addStyle(keywordStyle, i, end)
                }
                i = end
                continue
            }
            i++
        }
    }
}

fun AnnotatedString.Builder.appendTextWithMentions(
    text: String,
    mentionAccents: Map<String, Color>,
    defaultAccent: Color,
    isDark: Boolean,
    autoLinkUrls: Boolean = true,
    linkColor: Color = defaultAccent,
    mentionAgentIds: Map<String, String> = emptyMap(),
    onMentionAgentClick: ((String) -> Unit)? = null,
) {
    if (!autoLinkUrls || (!text.contains("http://") && !text.contains("https://"))) {
        appendMentionsOnly(
            text = text,
            mentionAccents = mentionAccents,
            defaultAccent = defaultAccent,
            isDark = isDark,
            mentionAgentIds = mentionAgentIds,
            onMentionAgentClick = onMentionAgentClick,
        )
        return
    }
    val segments = MarkdownParser.parsePlainTextWithLinks(text)
    segments.forEach { segment ->
        when (segment) {
            is InlineSpan.Link -> {
                withLink(
                    LinkAnnotation.Url(
                        url = segment.url,
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = linkColor,
                                textDecoration = TextDecoration.Underline,
                            ),
                        ),
                    ),
                ) {
                    append(segment.label)
                }
            }
            is InlineSpan.Text -> appendMentionsOnly(
                text = segment.text,
                mentionAccents = mentionAccents,
                defaultAccent = defaultAccent,
                isDark = isDark,
                mentionAgentIds = mentionAgentIds,
                onMentionAgentClick = onMentionAgentClick,
            )
            else -> appendMentionsOnly(
                text = segment.toString(),
                mentionAccents = mentionAccents,
                defaultAccent = defaultAccent,
                isDark = isDark,
                mentionAgentIds = mentionAgentIds,
                onMentionAgentClick = onMentionAgentClick,
            )
        }
    }
}

private fun AnnotatedString.Builder.appendMentionsOnly(
    text: String,
    mentionAccents: Map<String, Color>,
    defaultAccent: Color,
    isDark: Boolean,
    mentionAgentIds: Map<String, String> = emptyMap(),
    onMentionAgentClick: ((String) -> Unit)? = null,
) {
    val matches = findMentionMatches(text, mentionAccents.keys)
    if (matches.isEmpty()) {
        append(text)
        return
    }
    var cursor = 0
    matches.forEach { match ->
        val hasFlankingBackticks = match.start > cursor &&
            text[match.start - 1] == '`' &&
            match.end < text.length &&
            text[match.end] == '`'
        val sliceEnd = if (hasFlankingBackticks) match.start - 1 else match.start
        if (sliceEnd > cursor) {
            append(text.substring(cursor, sliceEnd))
        }
        val tint = mentionAccents[match.key] ?: defaultAccent
        val isUserPing = match.key == "user"
        val mentionStyle = SpanStyle(
            color = tint,
            fontWeight = if (isUserPing) FontWeight.Bold else FontWeight.SemiBold,
            background = tint.copy(
                alpha = when {
                    isUserPing && isDark -> 0.24f
                    isUserPing -> 0.17f
                    isDark -> 0.18f
                    else -> 0.14f
                },
            ),
        )
        val targetAgentId = mentionAgentIds[match.key]
        val mentionText = text.substring(match.start, match.end)
        if (targetAgentId != null && onMentionAgentClick != null) {
            withLink(
                LinkAnnotation.Clickable(
                    tag = "agent_mention:$targetAgentId",
                    styles = TextLinkStyles(
                        style = mentionStyle,
                        pressedStyle = mentionStyle.copy(
                            background = tint.copy(alpha = if (isDark) 0.30f else 0.24f),
                        ),
                    ),
                    linkInteractionListener = { onMentionAgentClick(targetAgentId) },
                ),
            ) {
                append(mentionText)
            }
        } else {
            withStyle(mentionStyle) {
                append(mentionText)
            }
        }
        cursor = if (hasFlankingBackticks) match.end + 1 else match.end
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
    autoLinkUrls: Boolean = true,
    linkColor: Color = defaultAccent,
    highlightQuery: String = "",
    mentionAgentIds: Map<String, String> = emptyMap(),
    onMentionAgentClick: ((String) -> Unit)? = null,
): AnnotatedString {
    val base = buildAnnotatedString {
        appendTextWithMentions(
            text = text,
            mentionAccents = mentionAccents,
            defaultAccent = defaultAccent,
            isDark = isDark,
            autoLinkUrls = autoLinkUrls,
            linkColor = linkColor,
            mentionAgentIds = mentionAgentIds,
            onMentionAgentClick = onMentionAgentClick,
        )
    }
    return applySearchHighlight(
        base = base,
        query = highlightQuery,
        accent = defaultAccent,
        isDark = isDark,
    )
}

private val INLINE_ATTACHMENT_MARKER_REGEX = Regex("""⟦\d+⟧""")

@Immutable
class MentionHighlightTransformation(
    private val mentionAccents: Map<String, Color>,
    private val defaultAccent: Color,
    private val isDark: Boolean,
) : VisualTransformation {
    private var cachedInputText: String? = null
    private var cachedTransformed: TransformedText? = null

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val hasMention = '@' in raw
        val hasAttachmentToken = '⟦' in raw
        if (raw.isEmpty() || (!hasMention && !hasAttachmentToken)) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        if (raw == cachedInputText) {
            cachedTransformed?.let { return it }
        }
        val base = if (hasMention) {
            buildMentionAnnotatedString(
                text = raw,
                mentionAccents = mentionAccents,
                defaultAccent = defaultAccent,
                isDark = isDark,
                autoLinkUrls = false,
            )
        } else {
            text
        }
        val result = if (!hasAttachmentToken) {
            TransformedText(base, OffsetMapping.Identity)
        } else {
            val styled = buildAnnotatedString {
                append(base)
                INLINE_ATTACHMENT_MARKER_REGEX.findAll(raw).forEach { match ->
                    // Reserve exact horizontal width (>= 28dp pill width) inside BasicTextField's own
                    // layout while keeping OffsetMapping.Identity so IME/cursor/wrapping stay 100% stable
                    // and neighboring typed text can NEVER overlap the rendered micro-pill.
                    addStyle(
                        SpanStyle(
                            color = Color.Transparent,
                            fontFamily = HermesMonoFamily,
                            fontSize = 15.sp,
                            letterSpacing = 2.sp,
                        ),
                        start = match.range.first,
                        end = match.range.last + 1,
                    )
                }
            }
            TransformedText(styled, OffsetMapping.Identity)
        }
        cachedInputText = raw
        cachedTransformed = result
        return result
    }
}

@Composable
fun buildInlineAnnotatedString(
    spans: List<InlineSpan>,
    codeBackground: Color = Tinta.colors.surfaceElevated,
    codeColor: Color = Tinta.colors.ink,
    mutedColor: Color = Tinta.colors.inkMuted,
    linkColor: Color = Tinta.colors.accent,
    autoLinkUrls: Boolean = false,
    inlineAttachmentCount: Int = 0,
): AnnotatedString {
    val colors = Tinta.colors
    val mentionAccents = LocalMentionAccents.current
    val mentionAgentIds = LocalMentionAgentIds.current
    val onMentionAgentClick = LocalOnMentionAgentClick.current
    val highlightQuery = LocalSearchHighlightQuery.current
    return remember(
        spans,
        colors,
        codeBackground,
        codeColor,
        mutedColor,
        linkColor,
        autoLinkUrls,
        inlineAttachmentCount,
        mentionAccents,
        mentionAgentIds,
        onMentionAgentClick,
        highlightQuery,
    ) {
        fun AnnotatedString.Builder.appendSegmentWithMentionsAndAttachments(segment: String) {
            if (inlineAttachmentCount <= 0 || '⟦' !in segment) {
                appendTextWithMentions(
                    text = segment,
                    mentionAccents = mentionAccents,
                    defaultAccent = colors.accent,
                    isDark = colors.isDark,
                    autoLinkUrls = autoLinkUrls,
                    linkColor = linkColor,
                    mentionAgentIds = mentionAgentIds,
                    onMentionAgentClick = onMentionAgentClick,
                )
                return
            }
            var cursor = 0
            INLINE_ATTACHMENT_MARKER_REGEX.findAll(segment).forEach { match ->
                val start = match.range.first
                val end = match.range.last + 1
                val idx = match.value.removePrefix("⟦").removeSuffix("⟧").toIntOrNull()
                if (idx != null && idx in 1..inlineAttachmentCount) {
                    if (start > cursor) {
                        appendTextWithMentions(
                            text = segment.substring(cursor, start),
                            mentionAccents = mentionAccents,
                            defaultAccent = colors.accent,
                            isDark = colors.isDark,
                            autoLinkUrls = autoLinkUrls,
                            linkColor = linkColor,
                            mentionAgentIds = mentionAgentIds,
                            onMentionAgentClick = onMentionAgentClick,
                        )
                    }
                    appendInlineContent(
                        id = "att_inline_$idx",
                        alternateText = "⟦$idx⟧",
                    )
                    cursor = end
                }
            }
            if (cursor < segment.length) {
                appendTextWithMentions(
                    text = segment.substring(cursor),
                    mentionAccents = mentionAccents,
                    defaultAccent = colors.accent,
                    isDark = colors.isDark,
                    autoLinkUrls = autoLinkUrls,
                    linkColor = linkColor,
                    mentionAgentIds = mentionAgentIds,
                    onMentionAgentClick = onMentionAgentClick,
                )
            }
        }

        val base = buildAnnotatedString {
            spans.forEachIndexed { spanIndex, span ->
                when (span) {
                    is InlineSpan.Text -> appendSegmentWithMentionsAndAttachments(span.text)
                    is InlineSpan.Bold -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                        appendSegmentWithMentionsAndAttachments(span.text)
                    }
                    is InlineSpan.Italic -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        appendSegmentWithMentionsAndAttachments(span.text)
                    }
                    is InlineSpan.Strikethrough -> withStyle(
                        SpanStyle(
                            textDecoration = TextDecoration.LineThrough,
                            color = mutedColor,
                        ),
                    ) {
                        appendSegmentWithMentionsAndAttachments(span.text)
                    }
                    is InlineSpan.Code -> {
                        val trimmedCode = span.text.trim()
                        val codeMentions = if (trimmedCode.startsWith("@")) {
                            findMentionMatches(trimmedCode, mentionAccents.keys)
                        } else {
                            emptyList()
                        }
                        if (codeMentions.size == 1 && codeMentions[0].start == 0 && codeMentions[0].end == trimmedCode.length) {
                            appendMentionsOnly(
                                text = trimmedCode,
                                mentionAccents = mentionAccents,
                                defaultAccent = colors.accent,
                                isDark = colors.isDark,
                                mentionAgentIds = mentionAgentIds,
                                onMentionAgentClick = onMentionAgentClick,
                            )
                        } else {
                            val nextFirstChar = when (val nextSpan = spans.getOrNull(spanIndex + 1)) {
                                is InlineSpan.Text -> nextSpan.text.firstOrNull()
                                is InlineSpan.Bold -> nextSpan.text.firstOrNull()
                                is InlineSpan.Italic -> nextSpan.text.firstOrNull()
                                is InlineSpan.Strikethrough -> nextSpan.text.firstOrNull()
                                is InlineSpan.Link -> nextSpan.label.firstOrNull()
                                else -> null
                            }
                            val followedByPunctuation = nextFirstChar != null && nextFirstChar in ":.,;!?)]}"
                            val prevLastChar = when (val prevSpan = spans.getOrNull(spanIndex - 1)) {
                                is InlineSpan.Text -> prevSpan.text.lastOrNull()
                                is InlineSpan.Bold -> prevSpan.text.lastOrNull()
                                is InlineSpan.Italic -> prevSpan.text.lastOrNull()
                                is InlineSpan.Strikethrough -> prevSpan.text.lastOrNull()
                                is InlineSpan.Link -> prevSpan.label.lastOrNull()
                                else -> null
                            }
                            val precededByOpenDelim = prevLastChar != null && prevLastChar in "([{"
                            // Keep hair-space breathing room OUTSIDE the background tag so line wraps
                            // never paint a detached vertical gray sliver on the preceding line (REM-02).
                            if (!precededByOpenDelim) append("\u200A")
                            pushStringAnnotation(tag = INLINE_CODE_BG_TAG, annotation = "1")
                            withStyle(
                                SpanStyle(
                                    fontFamily = HermesMonoFamily,
                                    fontSize = 13.sp,
                                    fontWeight = if (span.bold) FontWeight.SemiBold else null,
                                    color = codeColor,
                                ),
                            ) {
                                append(span.text)
                            }
                            pop()
                            if (!followedByPunctuation) append("\u200A")
                        }
                    }
                    is InlineSpan.Link -> {
                        withLink(
                            LinkAnnotation.Url(
                                url = span.url,
                                styles = TextLinkStyles(
                                    style = SpanStyle(
                                        color = linkColor,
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
        applySearchHighlight(
            base = base,
            query = highlightQuery,
            accent = colors.accent,
            isDark = colors.isDark,
        )
    }
}
