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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import dev.hermes.android.R
import dev.hermes.android.core.model.ChatAttachment
import dev.hermes.android.core.model.ParsedSystemTagHeader
import dev.hermes.android.core.model.SystemEyebrowKind
import dev.hermes.android.core.model.SystemTagParser
import dev.hermes.android.ui.components.HorizontalEdgeFadeBox
import dev.hermes.android.ui.components.RichMarkdown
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
 * AND never overflow [maxContainerWidthPx] on narrow screens.
 */
internal fun computeNonOverlappingPillX(
    rawXs: List<Float>,
    pillWidthPx: Float,
    minGapPx: Float = 4f,
    maxContainerWidthPx: Float = Float.POSITIVE_INFINITY,
): List<Float> {
    if (rawXs.isEmpty()) return emptyList()
    val maxX = if (maxContainerWidthPx.isFinite()) {
        (maxContainerWidthPx - pillWidthPx).coerceAtLeast(0f)
    } else {
        Float.POSITIVE_INFINITY
    }
    if (rawXs.size == 1) {
        return listOf(rawXs[0].coerceIn(0f, maxX))
    }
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
    if (maxX.isFinite() && out.last() > maxX) {
        out[out.lastIndex] = maxX
        for (i in out.lastIndex - 1 downTo 0) {
            out[i] = minOf(out[i], (out[i + 1] - step).coerceAtLeast(0f))
        }
        for (i in out.indices) {
            out[i] = out[i].coerceIn(0f, maxX)
        }
    }
    return out
}

internal data class TokenBoxInput(
    val oneBasedIndex: Int,
    val start: Int,
    val end: Int,
    val leftPx: Float,
    val topPx: Float,
    val rightPx: Float,
    val bottomPx: Float,
    val wrapsAcrossLines: Boolean = false,
    val endLeftPx: Float = leftPx,
    val endTopPx: Float = topPx,
    val endRightPx: Float = rightPx,
    val endBottomPx: Float = bottomPx,
)

internal data class ResolvedPillPlacement(
    val oneBasedIndex: Int,
    val start: Int,
    val end: Int,
    val xPx: Float,
    val yPx: Float,
)

/**
 * Deterministic geometry solver for `A3` inline attachment micro-pills inside the composer.
 * Handles line wraps, adjacent tokens, narrow widths, and strict viewport clamping so pills
 * never overlap typed text, collide with each other, or escape the composer input bounds.
 */
internal fun computeInlinePillPlacements(
    inputs: List<TokenBoxInput>,
    pillWidthPx: Float,
    pillHeightPx: Float,
    minGapPx: Float,
    containerWidthPx: Float,
    containerHeightPx: Float,
): List<ResolvedPillPlacement> {
    if (inputs.isEmpty()) return emptyList()
    val maxX = if (containerWidthPx > 0f) (containerWidthPx - pillWidthPx).coerceAtLeast(0f) else Float.POSITIVE_INFINITY
    val maxY = if (containerHeightPx > 0f) (containerHeightPx - pillHeightPx).coerceAtLeast(0f) else Float.POSITIVE_INFINITY

    val anchored = inputs.map { box ->
        val left = if (box.wrapsAcrossLines) box.endLeftPx else box.leftPx
        val top = if (box.wrapsAcrossLines) box.endTopPx else box.topPx
        val right = if (box.wrapsAcrossLines) box.endRightPx else box.rightPx
        val bottom = if (box.wrapsAcrossLines) box.endBottomPx else box.bottomPx
        val rawX = ((left + right) * 0.5f - pillWidthPx * 0.5f).coerceIn(0f, maxX)
        val rawY = ((top + bottom) * 0.5f - pillHeightPx * 0.5f).coerceIn(0f, maxY)
        Triple(box, rawX, rawY)
    }

    val safeLineH = pillHeightPx.coerceAtLeast(1f)
    val resolvedX = HashMap<Int, Float>(anchored.size)
    anchored
        .groupBy { (_, _, y) -> (y / safeLineH).roundToInt() }
        .values
        .forEach { lineItems ->
            val sorted = lineItems.sortedBy { it.second }
            val adjusted = computeNonOverlappingPillX(
                rawXs = sorted.map { it.second },
                pillWidthPx = pillWidthPx,
                minGapPx = minGapPx,
                maxContainerWidthPx = if (containerWidthPx > 0f) containerWidthPx else Float.POSITIVE_INFINITY,
            )
            sorted.forEachIndexed { idx, entry ->
                resolvedX[entry.first.oneBasedIndex] = adjusted[idx]
            }
        }

    return anchored.map { (box, rawX, rawY) ->
        ResolvedPillPlacement(
            oneBasedIndex = box.oneBasedIndex,
            start = box.start,
            end = box.end,
            xPx = (resolvedX[box.oneBasedIndex] ?: rawX).coerceIn(0f, maxX),
            yPx = rawY.coerceIn(0f, maxY),
        )
    }
}

/**
 * `A3` Inline Micro-Thumbnail Overlay synced 1:1 with `TextLayoutResult` inside `BasicTextField`.
 *
 * Key invariants:
 * - Reads token geometry from `layout.layoutInput.text.text` (the exact measured layout) filtered
 *   by active indices in `text`, so keystrokes NEVER blank/flicker pills during the 1-frame gap
 *   before `onTextLayout` recomputes.
 * - Clips strictly to bounds and shares the parent vertical scroll container with `BasicTextField`
 *   so pills stay locked to their lines and NEVER overflow the input box.
 * - Long-pressing any micro-thumbnail lifts it smoothly and lets the user drag it anywhere in the
 *   sentence with a live Electric Sky Blue drop caret before snapping into place on release.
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
    if (attachments.isEmpty()) return

    val currentTokenIndices = remember(text) {
        InlineAttachmentMarkers.findTokens(text).mapTo(HashSet()) { it.oneBasedIndex }
    }
    if (currentTokenIndices.isEmpty()) return

    val layoutText = layout.layoutInput.text.text
    val layoutTokens = remember(layoutText) { InlineAttachmentMarkers.findTokens(layoutText) }
    if (layoutTokens.isEmpty()) return

    val view = LocalView.current
    val colors = Tinta.colors
    val density = LocalDensity.current
    val pillW = 28.dp
    val pillH = 18.dp
    val pillWPx = with(density) { pillW.toPx() }
    val pillHPx = with(density) { pillH.toPx() }
    val minGapPx = with(density) { 4.dp.toPx() }

    val latestText by rememberUpdatedState(text)
    val latestLayout by rememberUpdatedState(layout)
    val latestOnMoveToken by rememberUpdatedState(onMoveToken)

    var activeDropOffset by remember { mutableIntStateOf(-1) }

    val placements = remember(layout, layoutText, currentTokenIndices, attachments.size, pillWPx, pillHPx, minGapPx) {
        val inputs = layoutTokens.mapNotNull { token ->
            if (token.oneBasedIndex !in currentTokenIndices) return@mapNotNull null
            if (token.oneBasedIndex !in 1..attachments.size) return@mapNotNull null
            if (token.start < 0 || token.end > layoutText.length || token.start >= token.end) return@mapNotNull null
            val startBox = runCatching { layout.getBoundingBox(token.start) }.getOrNull() ?: return@mapNotNull null
            val endBox = runCatching { layout.getBoundingBox((token.end - 1).coerceAtLeast(token.start)) }
                .getOrNull() ?: startBox
            TokenBoxInput(
                oneBasedIndex = token.oneBasedIndex,
                start = token.start,
                end = token.end,
                leftPx = startBox.left,
                topPx = startBox.top,
                rightPx = endBox.right,
                bottomPx = startBox.bottom,
                wrapsAcrossLines = kotlin.math.abs(startBox.top - endBox.top) > 1f,
                endLeftPx = endBox.left,
                endTopPx = endBox.top,
                endRightPx = endBox.right,
                endBottomPx = endBox.bottom,
            )
        }
        computeInlinePillPlacements(
            inputs = inputs,
            pillWidthPx = pillWPx,
            pillHeightPx = pillHPx,
            minGapPx = minGapPx,
            containerWidthPx = layout.size.width.toFloat(),
            containerHeightPx = layout.size.height.toFloat(),
        )
    }

    Box(modifier = modifier.clipToBounds()) {
        // Live Electric Sky Blue drop caret while dragging a micro-thumbnail
        if (activeDropOffset in 0..layoutText.length) {
            val caretRect = runCatching { layout.getCursorRect(activeDropOffset) }.getOrNull()
            if (caretRect != null) {
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (caretRect.left - 1.dp.toPx()).roundToInt().coerceAtLeast(0),
                                y = caretRect.top.roundToInt().coerceAtLeast(0),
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

        placements.forEach { placement ->
            val att = attachments.getOrNull(placement.oneBasedIndex - 1) ?: return@forEach
            val baseX = placement.xPx
            val baseY = placement.yPx
            val latestPlacement by rememberUpdatedState(placement)

            var isDragging by remember(placement.oneBasedIndex) { mutableStateOf(false) }
            var dragDelta by remember(placement.oneBasedIndex) { mutableStateOf(Offset.Zero) }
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
                    .pointerInput(placement.oneBasedIndex) {
                        var currentDrop = latestPlacement.start
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                isDragging = true
                                dragDelta = Offset.Zero
                                currentDrop = latestPlacement.start
                                activeDropOffset = latestPlacement.start
                                MintHaptics.longPress(view)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragDelta += dragAmount
                                val curLayout = latestLayout
                                val curPlacement = latestPlacement
                                val pointerInText = Offset(
                                    x = (curPlacement.xPx + pillWPx * 0.5f + dragDelta.x).coerceAtLeast(0f),
                                    y = (curPlacement.yPx + pillHPx * 0.5f + dragDelta.y).coerceAtLeast(0f),
                                )
                                val maxLen = curLayout.layoutInput.text.length
                                val nextDrop = runCatching {
                                    curLayout.getOffsetForPosition(pointerInText).coerceIn(0, maxLen)
                                }.getOrDefault(currentDrop)
                                if (nextDrop != currentDrop) {
                                    currentDrop = nextDrop
                                    activeDropOffset = nextDrop
                                    MintHaptics.tick(view)
                                }
                            },
                            onDragEnd = {
                                val finalDrop = currentDrop.coerceIn(0, latestText.length)
                                val curPlacement = latestPlacement
                                isDragging = false
                                dragDelta = Offset.Zero
                                activeDropOffset = -1
                                if (finalDrop !in curPlacement.start..curPlacement.end) {
                                    MintHaptics.confirm(view)
                                    latestOnMoveToken(curPlacement.oneBasedIndex, finalDrop)
                                }
                            },
                            onDragCancel = {
                                isDragging = false
                                dragDelta = Offset.Zero
                                activeDropOffset = -1
                            },
                        )
                    }
                    .testTag("composer_inline_thumb_${placement.oneBasedIndex}"),
            ) {
                InlineAttachmentMicroPillContent(
                    attachment = att,
                    oneBasedIndex = placement.oneBasedIndex,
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
 * `D2` Editorial Eyebrow & Dot (zero containers, pure flat-Tinta typographic hierarchy):
 * renders `[URGENT][Career]`, `[Cronjob "Morning Executive Brief"]`, and domain prefixes as a
 * crisp 6dp semantic dot + 11sp uppercase tracked eyebrow directly above the message content.
 */
@Composable
internal fun D2SystemTagEyebrow(
    header: ParsedSystemTagHeader,
    onDarkBubble: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = Tinta.colors
    val urgentLabel = stringResource(R.string.chat_tag_urgent)
    val routineLabel = stringResource(R.string.chat_tag_routine)
    val dotColor = when (header.kind) {
        SystemEyebrowKind.URGENT -> if (onDarkBubble) Color(0xFFF87171) else colors.danger
        SystemEyebrowKind.CRON_BRIEF -> if (onDarkBubble) Color(0xFF93C5FD) else colors.accent
        SystemEyebrowKind.DOMAIN_ALERT -> if (onDarkBubble) Color.White.copy(alpha = 0.62f) else colors.inkDim
    }
    val primaryColor = when (header.kind) {
        SystemEyebrowKind.URGENT -> if (onDarkBubble) Color(0xFFFCA5A5) else colors.danger
        SystemEyebrowKind.CRON_BRIEF -> if (onDarkBubble) Color(0xFF93C5FD) else colors.accent
        SystemEyebrowKind.DOMAIN_ALERT -> if (onDarkBubble) Color.White.copy(alpha = 0.78f) else colors.inkMuted
    }
    val secondaryColor = if (onDarkBubble) Color.White.copy(alpha = 0.68f) else colors.inkMuted
    val sepColor = if (onDarkBubble) Color.White.copy(alpha = 0.42f) else colors.inkDim
    val eyebrowStyle = MaterialTheme.typography.labelSmall.copy(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp,
    )

    Row(
        modifier = modifier.testTag("d2_system_tag_eyebrow"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        when (header.kind) {
            SystemEyebrowKind.CRON_BRIEF -> {
                Text(
                    text = "${routineLabel.uppercase()} · ${header.primaryLabel.uppercase()}",
                    style = eyebrowStyle,
                    color = primaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            SystemEyebrowKind.URGENT -> {
                val primaryDisplay = if (header.primaryLabel.equals("urgent", ignoreCase = true)) {
                    urgentLabel.uppercase()
                } else {
                    header.primaryLabel.uppercase()
                }
                Text(
                    text = primaryDisplay,
                    style = eyebrowStyle,
                    color = primaryColor,
                    maxLines = 1,
                )
                header.secondaryLabels.forEach { tag ->
                    Text(
                        text = "·",
                        style = eyebrowStyle.copy(fontWeight = FontWeight.Medium),
                        color = sepColor,
                    )
                    Text(
                        text = tag.uppercase(),
                        style = eyebrowStyle,
                        color = secondaryColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            SystemEyebrowKind.DOMAIN_ALERT -> {
                Text(
                    text = header.primaryLabel.uppercase(),
                    style = eyebrowStyle,
                    color = primaryColor,
                    maxLines = 1,
                )
                header.secondaryLabels.forEach { tag ->
                    Text(
                        text = "·",
                        style = eyebrowStyle.copy(fontWeight = FontWeight.Medium),
                        color = sepColor,
                    )
                    Text(
                        text = tag.uppercase(),
                        style = eyebrowStyle,
                        color = secondaryColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Renders sent user-bubble & cronjob text with `D2` Editorial Eyebrow & Dot headers (when present),
 * clean flat-Tinta Markdown (`**bold**`, `` `code` ``, lists, links, headings, code blocks), AND
 * native `InlineTextContent` A3 micro-thumbnails whenever the text contains `⟦1⟧`..`⟦N⟧` tokens.
 */
@Composable
internal fun UserBubbleTextWithInlineAttachments(
    text: String,
    attachments: List<ChatAttachment>,
    userBubbleLinkColor: Color,
    onImageClick: (String) -> Unit,
    messageId: String? = null,
) {
    val colors = Tinta.colors
    val parsedTagHeader = remember(text) { SystemTagParser.parse(text) }
    val effectiveText = parsedTagHeader?.bodyMarkdown ?: text
    val tokens = remember(effectiveText) { InlineAttachmentMarkers.findTokens(effectiveText) }
    val hasInlineTokens = tokens.isNotEmpty() && attachments.isNotEmpty()

    val inlineContent = remember(hasInlineTokens, attachments, colors.onUserBubble) {
        if (!hasInlineTokens) {
            emptyMap()
        } else {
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
    }

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (parsedTagHeader != null) {
            D2SystemTagEyebrow(
                header = parsedTagHeader,
                onDarkBubble = true,
            )
        }
        RichMarkdown(
            markdown = effectiveText,
            textColor = colors.onUserBubble,
            onImageClick = onImageClick,
            mutedTextColor = colors.onUserBubble.copy(alpha = 0.68f),
            secondaryTextColor = colors.onUserBubble.copy(alpha = 0.86f),
            linkColor = userBubbleLinkColor,
            inlineCodeBackground = colors.onUserBubble.copy(alpha = 0.14f),
            inlineCodeColor = colors.onUserBubble,
            surfaceBackground = colors.onUserBubble.copy(alpha = 0.08f),
            surfaceElevatedBackground = colors.onUserBubble.copy(alpha = 0.14f),
            dividerColor = colors.onUserBubble.copy(alpha = 0.18f),
            autoLinkUrls = true,
            compactBlockSpacing = true,
            inlineContent = inlineContent,
            inlineAttachmentCount = if (hasInlineTokens) attachments.size else 0,
            cacheMessageId = messageId,
        )
    }
}
