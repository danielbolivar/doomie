package dev.hermes.android.ui.chat

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import dev.hermes.android.R
import dev.hermes.android.core.model.ChatAttachment
import dev.hermes.android.ui.components.HorizontalEdgeFadeBox
import dev.hermes.android.ui.components.LocalMentionAccents
import dev.hermes.android.ui.components.LocalMentionAgentIds
import dev.hermes.android.ui.components.LocalOnMentionAgentClick
import dev.hermes.android.ui.components.LocalSearchHighlightQuery
import dev.hermes.android.ui.components.buildMentionAnnotatedString
import dev.hermes.android.ui.components.rememberCoilImageModel
import dev.hermes.android.ui.project.kanbanStageDotColor
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.Tinta
import dev.hermes.android.ui.theme.tactilePress
import kotlin.math.roundToInt

/**
 * Clean 1-line divider-free P1b option row inside the A1 expanding composer attach menu.
 */
@Composable
internal fun ComposerAttachOptionRow(
    label: String,
    icon: ImageVector,
    testTag: String,
    trailingHint: String? = null,
    onClick: () -> Unit,
) {
    val colors = Tinta.colors
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = MintTouch.chip)
            .tactilePress(interaction, 0.985f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.ink,
            modifier = Modifier.size(19.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
            color = colors.ink,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!trailingHint.isNullOrBlank()) {
            Text(
                text = trailingHint,
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkMuted,
                maxLines = 1,
            )
        }
    }
}

/**
 * Option 1 unified top shelf INSIDE the flat expanding composer capsule.
 * Displays 48 dp numbered photo/file thumbnails (with top-left index badge & top-right ×)
 * plus compact staged Kanban card pills.
 */
@Composable
internal fun ComposerAttachmentShelf(
    attachments: List<ChatAttachment>,
    stagedKanbanTasks: List<StagedKanbanTask>,
    onTapAttachmentIndex: (Int) -> Unit,
    onRemoveAttachment: (attachmentId: String, oneBasedIndex: Int) -> Unit,
    onRemoveKanbanTask: (taskId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val colors = Tinta.colors
    val shelfScroll = rememberScrollState()
    HorizontalEdgeFadeBox(
        showStartFade = shelfScroll.canScrollBackward,
        showEndFade = shelfScroll.canScrollForward,
        color = colors.surface,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(shelfScroll)
                .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 4.dp)
                .testTag("composer_attachment_shelf"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
        attachments.forEachIndexed { idx, att ->
            val oneBased = idx + 1
            val interaction = remember(att.id) { MutableInteractionSource() }
            if (att.isImage && !(att.previewUri ?: att.stagedServerPath).isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .tactilePress(interaction, 0.94f)
                        .clickable(interactionSource = interaction, indication = null) {
                            MintHaptics.tick(view)
                            onTapAttachmentIndex(oneBased)
                        }
                        .testTag("staged_attachment_thumb_$oneBased"),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceElevated),
                        contentAlignment = Alignment.Center,
                    ) {
                        AsyncImage(
                            model = rememberCoilImageModel((att.previewUri ?: att.stagedServerPath)!!),
                            contentDescription = att.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )

                        // Top-left index badge linking shelf item to inline A3 micro-thumb
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(3.dp)
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(Color(0xCC111111)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = oneBased.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    lineHeight = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = Color.White,
                            )
                        }
                    }

                    // Top-right remove badge
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(19.dp)
                            .clip(CircleShape)
                            .background(colors.ink)
                            .clickable {
                                MintHaptics.tap(view)
                                onRemoveAttachment(att.id, oneBased)
                            }
                            .testTag("remove_staged_att_${att.id}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_remove_attachment, att.name),
                            tint = colors.bg,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .widthIn(max = 200.dp)
                        .tactilePress(interaction, 0.96f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceElevated)
                        .clickable(interactionSource = interaction, indication = null) {
                            MintHaptics.tick(view)
                            onTapAttachmentIndex(oneBased)
                        }
                        .padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                        .testTag("staged_attachment_thumb_$oneBased"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(colors.ink.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = oneBased.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = colors.ink,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = colors.inkSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = att.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .clickable {
                                MintHaptics.tap(view)
                                onRemoveAttachment(att.id, oneBased)
                            }
                            .testTag("remove_staged_att_${att.id}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_remove_attachment, att.name),
                            tint = colors.inkMuted,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
        }

        stagedKanbanTasks.forEach { task ->
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 40.dp)
                    .widthIn(max = 228.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceElevated)
                    .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                    .testTag("staged_kanban_chip_${task.taskId}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(kanbanStageDotColor(task.stage)),
                )
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (task.projectLabel.isNotBlank()) {
                        Text(
                            text = task.projectLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = colors.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable {
                            MintHaptics.tap(view)
                            onRemoveKanbanTask(task.taskId)
                        }
                        .testTag("remove_staged_kanban_${task.taskId}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_remove_attachment, task.title),
                        tint = colors.inkMuted,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
        }
    }
}

/**
 * Ensures adjacent inline attachment micro-pills on the same line never overlap horizontally
 * when two or more images are staged side by side in the composer.
 */
internal fun computeNonOverlappingPillX(
    rawXs: List<Float>,
    pillWidthPx: Float,
    minGapPx: Float = 4f,
): List<Float> {
    if (rawXs.size <= 1) return rawXs
    val step = pillWidthPx + minGapPx
    val out = ArrayList<Float>(rawXs.size)
    rawXs.forEachIndexed { idx, x ->
        val adjusted = if (idx == 0) {
            x.coerceAtLeast(0f)
        } else {
            maxOf(x, out[idx - 1] + step)
        }
        out.add(adjusted)
    }
    return out
}

/**
 * `A3` Inline Micro-Thumbnail Overlay synced 1:1 with `TextLayoutResult` inside `BasicTextField`.
 * Long-pressing any micro-thumbnail lifts it smoothly and lets the user drag it anywhere in the
 * sentence with a live Electric Sky Blue drop caret before snapping into place on release.
 */
@Composable
internal fun DraggableInlineAttachmentOverlay(
    text: String,
    attachments: List<ChatAttachment>,
    textLayoutResult: TextLayoutResult?,
    onMoveToken: (oneBasedIndex: Int, targetCharOffset: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val layout = textLayoutResult ?: return
    val tokens = remember(text) { InlineAttachmentMarkers.findTokens(text) }
    if (tokens.isEmpty() || attachments.isEmpty()) return

    val view = LocalView.current
    val colors = Tinta.colors
    val density = LocalDensity.current
    val pillW = 28.dp
    val pillH = 18.dp
    val pillWPx = with(density) { pillW.toPx() }
    val pillHPx = with(density) { pillH.toPx() }

    var activeDropOffset by remember(text) { mutableIntStateOf(-1) }

    Box(modifier = modifier) {
        // Live Electric Sky Blue drop caret while dragging a micro-thumbnail
        if (activeDropOffset in 0..text.length && layout.layoutInput.text.length == text.length) {
            val caretRect = runCatching { layout.getCursorRect(activeDropOffset) }.getOrNull()
            if (caretRect != null) {
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (caretRect.left - 1.dp.toPx()).roundToInt(),
                                y = caretRect.top.roundToInt(),
                            )
                        }
                        .width(2.5.dp)
                        .height(with(density) { (caretRect.bottom - caretRect.top).coerceAtLeast(16.dp.toPx()).toDp() })
                        .clip(CircleShape)
                        .background(colors.accent)
                        .zIndex(5f)
                        .testTag("inline_attachment_drop_caret"),
                )
            }
        }

        val validTokens = tokens.mapNotNull { token ->
            val att = attachments.getOrNull(token.oneBasedIndex - 1) ?: return@mapNotNull null
            if (layout.layoutInput.text.length != text.length || token.end > text.length) return@mapNotNull null
            val startBox = runCatching { layout.getBoundingBox(token.start) }.getOrNull() ?: return@mapNotNull null
            val endBox = runCatching { layout.getBoundingBox((token.end - 1).coerceAtLeast(token.start)) }
                .getOrNull() ?: startBox
            val rawX = ((startBox.left + endBox.right) * 0.5f - pillWPx * 0.5f).coerceAtLeast(0f)
            val rawY = ((startBox.top + startBox.bottom) * 0.5f - pillHPx * 0.5f).coerceAtLeast(0f)
            Triple(token, att, Offset(rawX, rawY))
        }
        // Prevent horizontal collision when 2+ image pills sit side-by-side on the same line
        val minGapPx = with(density) { 4.dp.toPx() }
        val resolvedXsByTokenIndex = HashMap<Int, Float>(validTokens.size)
        validTokens
            .groupBy { (_, _, pos) -> (pos.y / pillHPx).roundToInt() }
            .values
            .forEach { lineItems ->
                val sorted = lineItems.sortedBy { it.third.x }
                val adjusted = computeNonOverlappingPillX(
                    rawXs = sorted.map { it.third.x },
                    pillWidthPx = pillWPx,
                    minGapPx = minGapPx,
                )
                sorted.forEachIndexed { idx, entry ->
                    resolvedXsByTokenIndex[entry.first.oneBasedIndex] = adjusted[idx]
                }
            }

        validTokens.forEach { (token, att, rawPos) ->
            val baseX = resolvedXsByTokenIndex[token.oneBasedIndex] ?: rawPos.x
            val baseY = rawPos.y

            var isDragging by remember(token.oneBasedIndex, text) { mutableStateOf(false) }
            var dragDelta by remember(token.oneBasedIndex, text) { mutableStateOf(Offset.Zero) }
            val liftScale by animateFloatAsState(
                targetValue = if (isDragging) 1.16f else 1f,
                animationSpec = spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessMedium),
                label = "inline-thumb-lift",
            )

            Surface(
                color = colors.surfaceElevated,
                shape = RoundedCornerShape(6.dp),
                shadowElevation = if (isDragging) 8.dp else 0.dp,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (baseX + dragDelta.x).roundToInt(),
                            y = (baseY + dragDelta.y).roundToInt(),
                        )
                    }
                    .size(width = pillW, height = pillH)
                    .zIndex(if (isDragging) 12f else 2f)
                    .graphicsLayer {
                        scaleX = liftScale
                        scaleY = liftScale
                    }
                    .pointerInput(token.oneBasedIndex, text, layout) {
                        var currentDrop = token.start
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                isDragging = true
                                dragDelta = Offset.Zero
                                currentDrop = token.start
                                activeDropOffset = token.start
                                MintHaptics.longPress(view)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragDelta += dragAmount
                                val pointerInText = Offset(
                                    x = (baseX + pillWPx * 0.5f + dragDelta.x).coerceAtLeast(0f),
                                    y = (baseY + pillHPx * 0.5f + dragDelta.y).coerceAtLeast(0f),
                                )
                                val nextDrop = runCatching {
                                    layout.getOffsetForPosition(pointerInText).coerceIn(0, text.length)
                                }.getOrDefault(currentDrop)
                                if (nextDrop != currentDrop) {
                                    currentDrop = nextDrop
                                    activeDropOffset = nextDrop
                                    MintHaptics.tick(view)
                                }
                            },
                            onDragEnd = {
                                val finalDrop = currentDrop
                                isDragging = false
                                dragDelta = Offset.Zero
                                activeDropOffset = -1
                                if (finalDrop !in token.start..token.end) {
                                    MintHaptics.confirm(view)
                                    onMoveToken(token.oneBasedIndex, finalDrop)
                                }
                            },
                            onDragCancel = {
                                isDragging = false
                                dragDelta = Offset.Zero
                                activeDropOffset = -1
                            },
                        )
                    }
                    .testTag("composer_inline_thumb_${token.oneBasedIndex}"),
            ) {
                InlineAttachmentMicroPillContent(
                    attachment = att,
                    oneBasedIndex = token.oneBasedIndex,
                    textColor = colors.ink,
                )
            }
        }
    }
}

@Composable
private fun InlineAttachmentMicroPillContent(
    attachment: ChatAttachment,
    oneBasedIndex: Int,
    textColor: Color,
) {
    val colors = Tinta.colors
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
    ) {
        if (attachment.isImage && !(attachment.previewUri ?: attachment.stagedServerPath).isNullOrBlank()) {
            AsyncImage(
                model = rememberCoilImageModel((attachment.previewUri ?: attachment.stagedServerPath)!!),
                contentDescription = attachment.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(14.dp)
                    .clip(RoundedCornerShape(3.5.dp)),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Description,
                contentDescription = attachment.name,
                tint = colors.inkSecondary,
                modifier = Modifier.size(12.dp),
            )
        }
        Text(
            text = oneBasedIndex.toString(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = textColor,
            maxLines = 1,
        )
    }
}

/**
 * Clickable flat Kanban card chips rendered inside a sent user bubble.
 */
@Composable
internal fun SentKanbanCardsColumn(
    cards: List<ParsedKanbanCard>,
    onOpenKanbanTask: ((projectId: String, taskId: String) -> Unit)?,
) {
    val view = LocalView.current
    val colors = Tinta.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        cards.forEach { card ->
            val interaction = remember(card.taskId) { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = MintTouch.chip)
                    .tactilePress(interaction, 0.97f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.onUserBubble.copy(alpha = 0.08f))
                    .clickable(
                        enabled = onOpenKanbanTask != null && card.projectId.isNotBlank() && card.taskId.isNotBlank(),
                        interactionSource = interaction,
                        indication = null,
                    ) {
                        MintHaptics.tap(view)
                        onOpenKanbanTask?.invoke(card.projectId, card.taskId)
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("sent_kanban_card_${card.taskId}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(kanbanStageDotColor(card.stage)),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = card.title,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.onUserBubble,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = listOfNotNull(
                        card.projectLabel.takeIf { it.isNotBlank() },
                        card.branch.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onUserBubble.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (onOpenKanbanTask != null && card.projectId.isNotBlank() && card.taskId.isNotBlank()) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.onUserBubble.copy(alpha = 0.65f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

/**
 * Renders sent user-bubble text with native `InlineTextContent` A3 micro-thumbnails whenever
 * the sentence contains `⟦1⟧`..`⟦N⟧` attachment references. Tapping an inline thumbnail opens
 * the full image viewer cleanly.
 */
@Composable
internal fun UserBubbleTextWithInlineAttachments(
    text: String,
    attachments: List<ChatAttachment>,
    userBubbleLinkColor: Color,
    onImageClick: (String) -> Unit,
) {
    val colors = Tinta.colors
    val mentionAccents = LocalMentionAccents.current
    val mentionAgentIds = LocalMentionAgentIds.current
    val onMentionAgentClick = LocalOnMentionAgentClick.current
    val activeSearchHighlight = LocalSearchHighlightQuery.current
    val tokens = remember(text) { InlineAttachmentMarkers.findTokens(text) }

    if (tokens.isEmpty() || attachments.isEmpty()) {
        val styled = remember(
            text,
            mentionAccents,
            mentionAgentIds,
            onMentionAgentClick,
            colors.accent,
            colors.isDark,
            userBubbleLinkColor,
            activeSearchHighlight,
        ) {
            buildMentionAnnotatedString(
                text = text,
                mentionAccents = mentionAccents,
                defaultAccent = colors.accent,
                isDark = colors.isDark,
                autoLinkUrls = true,
                linkColor = userBubbleLinkColor,
                highlightQuery = activeSearchHighlight,
                mentionAgentIds = mentionAgentIds,
                onMentionAgentClick = onMentionAgentClick,
            )
        }
        Text(
            text = styled,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onUserBubble,
        )
        return
    }

    val annotated = remember(
        text,
        tokens,
        attachments,
        mentionAccents,
        mentionAgentIds,
        onMentionAgentClick,
        colors.accent,
        colors.isDark,
        userBubbleLinkColor,
        activeSearchHighlight,
    ) {
        buildAnnotatedString {
            var cursor = 0
            tokens.forEach { tok ->
                if (tok.start > cursor) {
                    val segment = text.substring(cursor, tok.start)
                    append(
                        buildMentionAnnotatedString(
                            text = segment,
                            mentionAccents = mentionAccents,
                            defaultAccent = colors.accent,
                            isDark = colors.isDark,
                            autoLinkUrls = true,
                            linkColor = userBubbleLinkColor,
                            highlightQuery = activeSearchHighlight,
                            mentionAgentIds = mentionAgentIds,
                            onMentionAgentClick = onMentionAgentClick,
                        ),
                    )
                }
                if (tok.oneBasedIndex in 1..attachments.size) {
                    appendInlineContent(
                        id = "att_inline_${tok.oneBasedIndex}",
                        alternateText = "⟦${tok.oneBasedIndex}⟧",
                    )
                }
                cursor = tok.end
            }
            if (cursor < text.length) {
                append(
                    buildMentionAnnotatedString(
                        text = text.substring(cursor),
                        mentionAccents = mentionAccents,
                        defaultAccent = colors.accent,
                        isDark = colors.isDark,
                        autoLinkUrls = true,
                        linkColor = userBubbleLinkColor,
                        highlightQuery = activeSearchHighlight,
                        mentionAgentIds = mentionAgentIds,
                        onMentionAgentClick = onMentionAgentClick,
                    ),
                )
            }
        }
    }

    val inlineContent = remember(attachments, colors.onUserBubble) {
        attachments.mapIndexed { idx, att ->
            val oneBased = idx + 1
            "att_inline_$oneBased" to InlineTextContent(
                placeholder = Placeholder(
                    width = 30.sp,
                    height = 18.sp,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
                ),
            ) {
                val modelSource = (att.previewUri ?: att.stagedServerPath).orEmpty()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.onUserBubble.copy(alpha = 0.14f))
                        .clickable(enabled = att.isImage && modelSource.isNotBlank()) {
                            onImageClick(modelSource)
                        }
                        .testTag("sent_inline_thumb_$oneBased"),
                    contentAlignment = Alignment.Center,
                ) {
                    InlineAttachmentMicroPillContent(
                        attachment = att,
                        oneBasedIndex = oneBased,
                        textColor = colors.onUserBubble,
                    )
                }
            }
        }.toMap()
    }

    Text(
        text = annotated,
        inlineContent = inlineContent,
        style = MaterialTheme.typography.bodyLarge,
        color = colors.onUserBubble,
    )
}
