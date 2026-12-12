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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                DisableSelection {
                                    Text(
                                        text = "•",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = colors.inkMuted,
                                        fontWeight = FontWeight.SemiBold,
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
                                .background(colors.hairlineStrong),
                        )
                        Text(
                            text = buildInlineAnnotatedString(block.spans),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSecondary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }

                is MarkdownBlock.CodeBlock -> {
                    MarkdownCodeBlock(
                        language = block.language,
                        code = block.code,
                    )
                }

                is MarkdownBlock.Table -> {
                    MarkdownTable(block = block)
                }

                is MarkdownBlock.ImageBlock -> {
                    MarkdownImage(
                        url = block.url,
                        alt = block.alt,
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
                    modifier = Modifier
                        .clip(RoundedCornerShape(MintShapes.sm))
                        .clickable {
                            MintHaptics.tap(view)
                            clipboard.setText(AnnotatedString(code))
                            copied = true
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("copy_code_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = if (copied) "Copied code" else "Copy code",
                        tint = if (copied) colors.ink else colors.inkSecondary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (copied) "Copied" else "Copy",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (copied) colors.ink else colors.inkSecondary,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .horizontalScroll(rememberScrollState())
                .padding(14.dp),
        ) {
            Text(
                text = code,
                style = HermesMonoStyle,
                color = colors.ink,
            )
        }
    }
}

@Composable
private fun MarkdownTable(block: MarkdownBlock.Table) {
    val colors = Tinta.colors
    val shape = RoundedCornerShape(MintShapes.md)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .horizontalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier.background(colors.surfaceElevated),
        ) {
            block.headers.forEach { cell ->
                TableCell(
                    spans = cell,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ink,
                )
            }
        }
        block.rows.forEach { row ->
            HorizontalDivider(color = colors.hairline, thickness = 0.75.dp)
            Row {
                row.forEach { cell ->
                    TableCell(
                        spans = cell,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun TableCell(
    spans: List<InlineSpan>,
    style: TextStyle,
    color: Color,
) {
    Text(
        text = buildInlineAnnotatedString(spans),
        style = style,
        color = color,
        modifier = Modifier
            .widthIn(min = 96.dp, max = 220.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    )
}

@Composable
private fun MarkdownImage(
    url: String,
    alt: String,
) {
    val colors = Tinta.colors
    val model = rememberCoilImageModel(url)
    val shape = RoundedCornerShape(MintShapes.md)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(0.75.dp, colors.hairline, shape),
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

@Composable
fun buildInlineAnnotatedString(spans: List<InlineSpan>): AnnotatedString {
    val colors = Tinta.colors
    return remember(spans, colors) {
        buildAnnotatedString {
            spans.forEach { span ->
                when (span) {
                    is InlineSpan.Text -> append(span.text)
                    is InlineSpan.Bold -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                        append(span.text)
                    }
                    is InlineSpan.Italic -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(span.text)
                    }
                    is InlineSpan.Code -> withStyle(
                        SpanStyle(
                            fontFamily = HermesMonoFamily,
                            fontSize = 13.5.sp,
                            background = colors.surfaceElevated,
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
                                        color = colors.ink,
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
