package dev.hermes.android.ui.project

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import dev.hermes.android.R
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.DEFAULT_BUDDY_VISOR_HEX
import dev.hermes.android.core.model.KanbanStage
import dev.hermes.android.core.model.KanbanTask
import dev.hermes.android.core.model.ProjectKanbanState
import dev.hermes.android.ui.components.AgentAvatar
import dev.hermes.android.ui.components.AgentPickerFieldRow
import dev.hermes.android.ui.components.HorizontalEdgeFadeBox
import dev.hermes.android.ui.components.SingleAgentPickerSheet
import dev.hermes.android.ui.components.tintaMinTouchTarget
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.LocalReducedMotion
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.Tinta
import dev.hermes.android.ui.theme.tactilePress
import kotlinx.coroutines.launch

private val AllWorkflowStages: List<KanbanStage> = listOf(
    KanbanStage.TRIAGE,
    KanbanStage.TODO,
    KanbanStage.READY,
    KanbanStage.RUNNING,
    KanbanStage.REVIEW,
    KanbanStage.BLOCKED,
    KanbanStage.DONE,
)

private val PriorityKeys: List<String> = listOf("low", "medium", "high", "urgent")

@Composable
fun kanbanStageLabel(stage: KanbanStage): String = when (stage) {
    KanbanStage.TRIAGE -> stringResource(R.string.kanban_stage_triage)
    KanbanStage.TODO -> stringResource(R.string.kanban_stage_todo)
    KanbanStage.READY -> stringResource(R.string.kanban_stage_ready)
    KanbanStage.RUNNING -> stringResource(R.string.kanban_stage_running)
    KanbanStage.REVIEW -> stringResource(R.string.kanban_stage_review)
    KanbanStage.BLOCKED -> stringResource(R.string.kanban_stage_blocked)
    KanbanStage.DONE -> stringResource(R.string.kanban_stage_done)
}

@Composable
private fun priorityLabel(priority: String): String = when (priority.trim().lowercase()) {
    "low" -> stringResource(R.string.kanban_priority_low)
    "high" -> stringResource(R.string.kanban_priority_high)
    "urgent" -> stringResource(R.string.kanban_priority_urgent)
    else -> stringResource(R.string.kanban_priority_medium)
}

@Composable
fun kanbanStageDotColor(stage: KanbanStage): Color {
    val colors = Tinta.colors
    return when (stage) {
        KanbanStage.RUNNING -> colors.accent
        KanbanStage.BLOCKED -> colors.amber
        KanbanStage.READY -> colors.inkSecondary
        KanbanStage.TODO, KanbanStage.TRIAGE -> colors.inkMuted
        KanbanStage.REVIEW -> colors.accent.copy(alpha = 0.78f)
        KanbanStage.DONE -> colors.success
    }
}

/**
 * S3 ("Tonal Suave") flat borderless stage selector pill — zero borders, flat `surface` inactive
 * and flat `surface3` active, matching Doomie's Tinta Morph Dock restraint.
 */
@Composable
fun KanbanS3StagePill(
    label: String,
    count: Int? = null,
    selected: Boolean,
    highlightAmber: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Tinta.colors
    val interaction = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) colors.surface3 else colors.surface,
        animationSpec = tween(160),
        label = "s3-pill-bg",
    )
    val textColor by animateColorAsState(
        targetValue = when {
            selected -> colors.ink
            highlightAmber -> colors.amber
            else -> colors.inkMuted
        },
        animationSpec = tween(160),
        label = "s3-pill-fg",
    )

    Row(
        modifier = modifier
            .tintaMinTouchTarget()
            .tactilePress(interaction, 0.95f)
            .clip(CircleShape)
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = textColor,
            maxLines = 1,
        )
        if (count != null) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = textColor.copy(alpha = if (selected) 0.84f else 0.72f),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun KanbanRunningDots(
    label: String,
    tint: Color,
) {
    val reducedMotion = LocalReducedMotion.current
    val pulse = if (reducedMotion) {
        0.7f
    } else {
        val transition = rememberInfiniteTransition(label = "kanban-running-dots")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 3f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "kanban-running-phase",
        )
        value
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        for (dot in 0..2) {
            val dist = kotlin.math.abs(pulse - dot)
            val alpha = if (reducedMotion) 0.7f else (1f - (dist.coerceAtMost(1.2f) / 1.2f) * 0.65f)
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = alpha)),
            )
        }
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Vista 1 Column Pager + S3 Flat Tonal Selector inside ProjectScreen.
 */
@Composable
fun ProjectKanbanBoard(
    kanbanState: ProjectKanbanState,
    agents: List<AgentProfile>,
    projectAccentHex: Long,
    initialStage: KanbanStage? = null,
    onRefresh: () -> Unit = {},
    onOpenTask: (KanbanTask) -> Unit,
    onDispatchBoard: () -> Unit,
    onCreateBoard: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onMoveTask: (taskId: String, stage: KanbanStage) -> Unit = { _, _ -> },
    onShareTaskToAgent: (KanbanTask) -> Unit = {},
    onActiveStageChanged: (KanbanStage) -> Unit = {},
) {
    val view = LocalView.current
    val colors = Tinta.colors
    val coroutineScope = rememberCoroutineScope()

    val stages = remember(kanbanState.tasks) {
        KanbanStage.visibleStagesFor(kanbanState.tasks)
    }
    val initialStageIndex = remember(stages, initialStage) {
        initialStage?.let { target -> stages.indexOf(target).takeIf { it >= 0 } } ?: 0
    }
    val pagerState = rememberPagerState(initialPage = initialStageIndex, pageCount = { stages.size })
    val pillListState = rememberLazyListState()
    var lastHapticPage by remember { mutableIntStateOf(initialStageIndex) }

    LaunchedEffect(Unit) {
        onRefresh()
    }

    LaunchedEffect(pagerState.currentPage, stages) {
        if (pagerState.currentPage in stages.indices) {
            onActiveStageChanged(stages[pagerState.currentPage])
            pillListState.animateScrollToItem(pagerState.currentPage)
        }
        if (pagerState.currentPage != lastHapticPage) {
            lastHapticPage = pagerState.currentPage
            MintHaptics.tick(view)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (!kanbanState.isAvailable && kanbanState.isLoading && kanbanState.tasks.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 2.dp,
                    color = colors.inkMuted,
                )
            }
        } else if (!kanbanState.isAvailable && kanbanState.tasks.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp, vertical = 72.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(colors.surface),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ViewColumn,
                        contentDescription = null,
                        tint = colors.inkMuted,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.kanban_no_board_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                )
                Text(
                    text = stringResource(R.string.kanban_no_board_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkMuted,
                    textAlign = TextAlign.Center,
                )
                if (onCreateBoard != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            MintHaptics.tap(view)
                            onCreateBoard()
                        },
                        enabled = !kanbanState.isLoading,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                        modifier = Modifier
                            .height(MintTouch.std)
                            .testTag("create_kanban_board_button"),
                    ) {
                        if (kanbanState.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = colors.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_creating),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.kanban_create_board),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
            return@Box
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag("project_kanban_board"),
        ) {
            val linkedBoardLabel = kanbanState.boardName.ifBlank { kanbanState.boardSlug }
            if (linkedBoardLabel.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.kanban_board_title),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted,
                    )
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted,
                    )
                    Text(
                        text = linkedBoardLabel,
                        style = HermesMonoStyle.copy(fontSize = 11.5.sp),
                        color = colors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // UX-08: S3 Flat Tonal Stage Selector Rail with dynamic left & right edge fade
            HorizontalEdgeFadeBox(
                showStartFade = pillListState.canScrollBackward,
                showEndFade = pillListState.canScrollForward,
                color = colors.bg,
                modifier = Modifier.fillMaxWidth(),
            ) {
                LazyRow(
                    state = pillListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("kanban_stage_pill_rail"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    itemsIndexed(stages, key = { _, stage -> stage.wireValue }) { idx, stage ->
                        val count = kanbanState.tasks.count { it.stage == stage }
                        KanbanS3StagePill(
                            label = kanbanStageLabel(stage),
                            count = count,
                            selected = pagerState.currentPage == idx,
                            highlightAmber = stage == KanbanStage.BLOCKED && count > 0,
                            onClick = {
                                if (pagerState.currentPage != idx) {
                                    MintHaptics.tap(view)
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(idx)
                                    }
                                }
                            },
                            modifier = Modifier.testTag("kanban_stage_pill_${stage.wireValue}"),
                        )
                    }
                }
            }

            val errMsg = kanbanState.errorMessage
            if (!errMsg.isNullOrBlank()) {
                Text(
                    text = errMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.amber,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }

            // UX-08: Clean full-width column pager (zero left sliver bleed from previous column)
            HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(0.dp),
                pageSpacing = 12.dp,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 16.dp)
                    .testTag("kanban_column_pager"),
            ) { pageIndex ->
                val stage = stages[pageIndex]
                val columnTasks = remember(kanbanState.tasks, stage) {
                    kanbanState.tasks.filter { it.stage == stage }
                }
                val stageName = kanbanStageLabel(stage)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(MintShapes.lg))
                        .background(colors.surface)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(kanbanStageDotColor(stage)),
                            )
                            Text(
                                text = stageName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (stage == KanbanStage.BLOCKED && columnTasks.isNotEmpty()) {
                                    colors.amber
                                } else {
                                    colors.ink
                                },
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (stage == KanbanStage.READY && columnTasks.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .tintaMinTouchTarget()
                                        .clip(CircleShape)
                                        .background(colors.surfaceElevated)
                                        .clickable {
                                            MintHaptics.confirm(view)
                                            onDispatchBoard()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(R.string.kanban_dispatch_ready),
                                        tint = colors.ink,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.kanban_dispatch),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = colors.ink,
                                    )
                                }
                            }
                            Text(
                                text = columnTasks.size.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkMuted,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (columnTasks.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 42.dp, horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.kanban_stage_empty, stageName.lowercase()),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkMuted,
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 12.dp),
                        ) {
                            items(columnTasks, key = { it.id }) { task ->
                                KanbanTaskCard(
                                    task = task,
                                    agent = agents.firstOrNull { it.id == task.agentProfileId },
                                    fallbackAccentHex = projectAccentHex,
                                    onClick = {
                                        MintHaptics.tap(view)
                                        onOpenTask(task)
                                    },
                                    onMoveStage = { targetStage ->
                                        onMoveTask(task.id, targetStage)
                                    },
                                    onShareToAgent = {
                                        MintHaptics.tap(view)
                                        onShareTaskToAgent(task)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KanbanTaskCard(
    task: KanbanTask,
    agent: AgentProfile?,
    fallbackAccentHex: Long,
    onClick: () -> Unit,
    onMoveStage: (KanbanStage) -> Unit,
    onShareToAgent: () -> Unit = {},
) {
    val view = LocalView.current
    val colors = Tinta.colors
    val interaction = remember { MutableInteractionSource() }
    val agentName = agent?.displayName ?: task.agentProfileId.replaceFirstChar { it.uppercase() }
    val isBlocked = task.stage == KanbanStage.BLOCKED
    val isRunning = task.stage == KanbanStage.RUNNING
    var showQuickMoveMenu by remember(task.id) { mutableStateOf(false) }

    val shareToAgentLabel = stringResource(R.string.kanban_share_to_agent)
    val quickMoveLabel = stringResource(R.string.kanban_quick_move)
    val moveToTodoLabel = "${stringResource(R.string.kanban_quick_move)}: ${kanbanStageLabel(KanbanStage.TODO)}"
    val moveToReadyLabel = "${stringResource(R.string.kanban_quick_move)}: ${kanbanStageLabel(KanbanStage.READY)}"
    val moveToReviewLabel = "${stringResource(R.string.kanban_quick_move)}: ${kanbanStageLabel(KanbanStage.REVIEW)}"
    val moveToDoneLabel = "${stringResource(R.string.kanban_quick_move)}: ${kanbanStageLabel(KanbanStage.DONE)}"

    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = MintTouch.std)
                .tactilePress(interaction, 0.985f)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.bg)
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction(shareToAgentLabel) {
                            onShareToAgent()
                            true
                        },
                        CustomAccessibilityAction(quickMoveLabel) {
                            showQuickMoveMenu = true
                            true
                        },
                        CustomAccessibilityAction(moveToTodoLabel) {
                            onMoveStage(KanbanStage.TODO)
                            true
                        },
                        CustomAccessibilityAction(moveToReadyLabel) {
                            onMoveStage(KanbanStage.READY)
                            true
                        },
                        CustomAccessibilityAction(moveToReviewLabel) {
                            onMoveStage(KanbanStage.REVIEW)
                            true
                        },
                        CustomAccessibilityAction(moveToDoneLabel) {
                            onMoveStage(KanbanStage.DONE)
                            true
                        },
                    )
                }
                .combinedClickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick,
                    onLongClick = {
                        MintHaptics.longPress(view)
                        showQuickMoveMenu = true
                    },
                )
                .padding(horizontal = 13.dp, vertical = 12.dp)
                .testTag("kanban_task_${task.id}"),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = colors.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (task.statusNote.isNotBlank()) {
                if (isRunning) {
                    KanbanRunningDots(
                        label = task.statusNote,
                        tint = colors.inkSecondary,
                    )
                } else {
                    Text(
                        text = task.statusNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isBlocked) colors.amber else colors.inkMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    AgentAvatar(
                        mood = when {
                            isBlocked -> BuddyMood.WAITING_APPROVAL
                            isRunning -> BuddyMood.USING_TOOL
                            else -> BuddyMood.IDLE
                        },
                        size = 20.dp,
                        accentColor = Color(agent?.accentHex ?: fallbackAccentHex),
                        visorColor = Color(agent?.visorHex ?: DEFAULT_BUDDY_VISOR_HEX),
                        avatarDataUrl = agent?.avatarDataUrl,
                        buddyShape = agent?.buddyShape ?: BuddyShape.defaultFor(task.agentProfileId),
                        animationSeed = "task:${task.id}",
                        showDisc = false,
                    )
                    Text(
                        text = agentName,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (task.branch.isNotBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = task.branch,
                        style = HermesMonoStyle.copy(fontSize = 10.5.sp, lineHeight = 14.sp),
                        color = colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.surface)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }

        KanbanQuickMovePopup(
            expanded = showQuickMoveMenu,
            task = task,
            onDismiss = { showQuickMoveMenu = false },
            onShareToAgent = {
                showQuickMoveMenu = false
                onShareToAgent()
            },
            onSelectStage = { targetStage ->
                showQuickMoveMenu = false
                if (targetStage != task.stage) {
                    MintHaptics.confirm(view)
                    onMoveStage(targetStage)
                }
            },
        )
    }
}

@Composable
private fun KanbanQuickMovePopup(
    expanded: Boolean,
    task: KanbanTask,
    onDismiss: () -> Unit,
    onShareToAgent: () -> Unit,
    onSelectStage: (KanbanStage) -> Unit,
) {
    var mounted by remember { mutableStateOf(expanded) }
    val enterAnim = remember { Animatable(0f) }

    LaunchedEffect(expanded) {
        if (expanded) {
            mounted = true
            enterAnim.animateTo(
                1f,
                spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
            )
        } else if (mounted) {
            enterAnim.animateTo(0f, tween(durationMillis = 120))
            mounted = false
        }
    }
    if (!mounted) return

    val colors = Tinta.colors
    val density = LocalDensity.current
    val marginPx = with(density) { 14.dp.roundToPx() }
    val gapPx = with(density) { 8.dp.roundToPx() }
    val topSafePx = with(density) { 56.dp.roundToPx() }

    val positionProvider = remember(marginPx, gapPx, topSafePx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val maxX = (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx)
                val x = (anchorBounds.right - popupContentSize.width - marginPx).coerceIn(marginPx, maxX)
                val belowY = anchorBounds.bottom + gapPx
                val maxY = (windowSize.height - popupContentSize.height - marginPx).coerceAtLeast(topSafePx)
                val y = if (belowY <= maxY) {
                    belowY
                } else {
                    (anchorBounds.top - popupContentSize.height - gapPx).coerceIn(topSafePx, maxY)
                }
                return IntOffset(x, y)
            }
        }
    }

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Surface(
            color = colors.surfaceElevated,
            shape = RoundedCornerShape(18.dp),
            shadowElevation = 10.dp,
            tonalElevation = 0.dp,
            modifier = Modifier
                .width(224.dp)
                .graphicsLayer {
                    val p = enterAnim.value
                    alpha = p.coerceIn(0f, 1f)
                    val s = 0.91f + 0.09f * p
                    scaleX = s
                    scaleY = s
                    translationY = (1f - p) * -10f
                    transformOrigin = TransformOrigin(0.85f, 0f)
                }
                .testTag("kanban_quick_move_menu_${task.id}"),
        ) {
            Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                val shareInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = MintTouch.icon)
                        .tactilePress(shareInteraction, 0.97f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface)
                        .clickable(interactionSource = shareInteraction, indication = null) {
                            onShareToAgent()
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("kanban_share_to_agent_action"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        tint = colors.ink,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.kanban_share_to_agent),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = stringResource(R.string.kanban_quick_move),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
                AllWorkflowStages.forEach { st ->
                    val isCurrent = st == task.stage
                    val interaction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = MintTouch.icon)
                            .tactilePress(interaction, 0.97f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(interactionSource = interaction, indication = null) {
                                onSelectStage(st)
                            }
                            .padding(horizontal = 10.dp, vertical = 9.dp)
                            .testTag("kanban_quick_move_${st.wireValue}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(kanbanStageDotColor(st)),
                        )
                        Text(
                            text = kanbanStageLabel(st),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (isCurrent) colors.ink else colors.inkSecondary,
                            modifier = Modifier.weight(1f),
                        )
                        if (isCurrent) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-screen Kanban Task Detail (zero modal) — flat S3 tonal column mover, full task editing,
 * delete confirmation dialog, and worker session jump.
 */
@Composable
fun KanbanTaskDetailScreen(
    projectLabel: String,
    task: KanbanTask,
    agents: List<AgentProfile>,
    fallbackAccentHex: Long,
    onBack: () -> Unit,
    onMoveStage: (KanbanStage) -> Unit,
    onOpenWorkerSession: (() -> Unit)?,
    onDeleteTask: () -> Unit,
    onUpdateTask: (
        title: String?,
        description: String?,
        stage: KanbanStage?,
        assignee: String?,
        branch: String?,
        priority: String?,
    ) -> Unit = { _, _, _, _, _, _ -> },
) {
    val view = LocalView.current
    val colors = Tinta.colors
    var isEditing by rememberSaveable(task.id) { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable(task.id) { mutableStateOf(false) }

    BackHandler(enabled = isEditing) {
        isEditing = false
    }

    if (isEditing) {
        KanbanTaskFormScreen(
            headerTitle = stringResource(R.string.kanban_edit_task),
            confirmLabel = stringResource(R.string.action_save),
            submitLabel = stringResource(R.string.action_save_changes),
            projectLabel = projectLabel,
            agents = agents,
            initialTitle = task.title,
            initialDescription = task.description,
            initialStage = task.stage,
            initialAssignee = task.agentProfileId,
            initialBranch = task.branch,
            initialPriority = task.priority.ifBlank { "medium" },
            testTag = "edit_kanban_task_screen",
            onCancel = { isEditing = false },
            onConfirm = { title, desc, stage, assignee, branch, priority ->
                onUpdateTask(title, desc, stage, assignee, branch, priority)
                isEditing = false
            },
        )
        return
    }

    val agent = agents.firstOrNull { it.id == task.agentProfileId }
    val agentName = agent?.displayName ?: task.agentProfileId.replaceFirstChar { it.uppercase() }
    val isBlocked = task.stage == KanbanStage.BLOCKED

    Scaffold(
        containerColor = colors.bg,
        contentWindowInsets = WindowInsets.systemBars
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg)
                    .windowInsetsPadding(
                        WindowInsets.statusBars.union(
                            WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                        ),
                    )
                    .defaultMinSize(minHeight = 56.dp)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        MintHaptics.tap(view)
                        onBack()
                    },
                    modifier = Modifier.tintaMinTouchTarget(),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.kanban_back_to_board),
                        tint = colors.ink,
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                ) {
                    Text(
                        text = task.id,
                        style = HermesMonoStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                        color = colors.ink,
                        maxLines = 1,
                    )
                    Text(
                        text = projectLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = {
                        MintHaptics.tap(view)
                        isEditing = true
                    },
                    modifier = Modifier
                        .tintaMinTouchTarget()
                        .testTag("kanban_edit_task_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.kanban_edit_task),
                        tint = colors.ink,
                        modifier = Modifier.size(20.dp),
                    )
                }

                IconButton(
                    onClick = {
                        MintHaptics.tap(view)
                        showDeleteConfirm = true
                    },
                    modifier = Modifier
                        .tintaMinTouchTarget()
                        .testTag("kanban_delete_task_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.kanban_delete_task),
                        tint = colors.inkMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.ink,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AgentAvatar(
                    mood = when (task.stage) {
                        KanbanStage.BLOCKED -> BuddyMood.WAITING_APPROVAL
                        KanbanStage.RUNNING -> BuddyMood.USING_TOOL
                        else -> BuddyMood.IDLE
                    },
                    size = 38.dp,
                    accentColor = Color(agent?.accentHex ?: fallbackAccentHex),
                    visorColor = Color(agent?.visorHex ?: DEFAULT_BUDDY_VISOR_HEX),
                    avatarDataUrl = agent?.avatarDataUrl,
                    buddyShape = agent?.buddyShape ?: BuddyShape.defaultFor(task.agentProfileId),
                    animationSeed = "task-detail:${task.id}",
                    showDisc = false,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = agentName,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.ink,
                    )
                    if (task.statusNote.isNotBlank()) {
                        Text(
                            text = task.statusNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isBlocked) colors.amber else colors.inkMuted,
                        )
                    }
                }
                if (task.priority.isNotBlank()) {
                    val pNorm = task.priority.trim().lowercase()
                    val pColor = when (pNorm) {
                        "urgent" -> colors.danger
                        "high" -> colors.amber
                        else -> colors.inkSecondary
                    }
                    Text(
                        text = priorityLabel(pNorm),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = pColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surface)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                if (task.branch.isNotBlank()) {
                    Text(
                        text = task.branch,
                        style = HermesMonoStyle.copy(fontSize = 11.sp),
                        color = colors.inkSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surface)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            // Column mover (flat S3 tonal pills across all workflow stages including Triage & Review)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.kanban_stage_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkMuted,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AllWorkflowStages.forEach { st ->
                        KanbanS3StagePill(
                            label = kanbanStageLabel(st),
                            selected = task.stage == st,
                            highlightAmber = st == KanbanStage.BLOCKED && task.stage != st,
                            onClick = {
                                if (task.stage != st) {
                                    MintHaptics.confirm(view)
                                    onMoveStage(st)
                                }
                            },
                            modifier = Modifier.testTag("kanban_detail_stage_${st.wireValue}"),
                        )
                    }
                }
            }

            if (task.description.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(MintShapes.lg))
                        .background(colors.surface)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.kanban_details_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkMuted,
                    )
                    Text(
                        text = task.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary,
                    )
                }
            }

            if (onOpenWorkerSession != null) {
                Button(
                    onClick = {
                        MintHaptics.tap(view)
                        onOpenWorkerSession()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(MintTouch.std),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                ) {
                    Text(
                        text = if (isBlocked) {
                            stringResource(R.string.kanban_unblock_worker_cta)
                        } else {
                            stringResource(R.string.kanban_inspect_worker_cta)
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colors.surfaceElevated,
            titleContentColor = colors.ink,
            textContentColor = colors.inkSecondary,
            title = {
                Text(
                    text = stringResource(R.string.kanban_delete_task_confirm_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.kanban_delete_task_confirm_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        MintHaptics.reject(view)
                        showDeleteConfirm = false
                        onDeleteTask()
                        onBack()
                    },
                    modifier = Modifier
                        .tintaMinTouchTarget()
                        .testTag("kanban_delete_confirm_button"),
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = colors.danger,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirm = false },
                    modifier = Modifier.tintaMinTouchTarget(),
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = colors.inkSecondary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            },
        )
    }
}

/**
 * Full-screen Create Kanban Task screen (zero modal).
 */
@Composable
fun CreateKanbanTaskScreen(
    projectLabel: String,
    agents: List<AgentProfile>,
    defaultAgentId: String,
    defaultBranch: String,
    onCancel: () -> Unit,
    onConfirm: (
        title: String,
        description: String,
        stage: KanbanStage,
        assignee: String,
        branch: String,
        priority: String,
    ) -> Unit,
    initialStage: KanbanStage = KanbanStage.TODO,
    backHandlerEnabled: Boolean = true,
) {
    BackHandler(enabled = backHandlerEnabled, onBack = onCancel)

    KanbanTaskFormScreen(
        headerTitle = stringResource(R.string.kanban_new_task),
        confirmLabel = stringResource(R.string.action_create),
        submitLabel = stringResource(R.string.kanban_create_task),
        projectLabel = projectLabel,
        agents = agents,
        initialTitle = "",
        initialDescription = "",
        initialStage = initialStage,
        initialAssignee = defaultAgentId.ifBlank { agents.firstOrNull()?.id ?: "default" },
        initialBranch = defaultBranch,
        initialPriority = "medium",
        testTag = "create_kanban_task_screen",
        onCancel = onCancel,
        onConfirm = onConfirm,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KanbanTaskFormScreen(
    headerTitle: String,
    confirmLabel: String,
    submitLabel: String,
    projectLabel: String,
    agents: List<AgentProfile>,
    initialTitle: String,
    initialDescription: String,
    initialStage: KanbanStage,
    initialAssignee: String,
    initialBranch: String,
    initialPriority: String,
    testTag: String,
    onCancel: () -> Unit,
    onConfirm: (
        title: String,
        description: String,
        stage: KanbanStage,
        assignee: String,
        branch: String,
        priority: String,
    ) -> Unit,
) {
    val view = LocalView.current
    val colors = Tinta.colors

    var title by rememberSaveable(initialTitle) { mutableStateOf(initialTitle) }
    var description by rememberSaveable(initialDescription) { mutableStateOf(initialDescription) }
    var stageName by rememberSaveable(initialStage.name) { mutableStateOf(initialStage.name) }
    val stage = remember(stageName) {
        runCatching { KanbanStage.valueOf(stageName) }.getOrDefault(initialStage)
    }
    var assignee by rememberSaveable(initialAssignee) {
        mutableStateOf(initialAssignee.ifBlank { agents.firstOrNull()?.id ?: "default" })
    }
    var branch by rememberSaveable(initialBranch) { mutableStateOf(initialBranch) }
    var priority by rememberSaveable(initialPriority) { mutableStateOf(initialPriority.ifBlank { "medium" }) }

    val canSubmit = title.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .windowInsetsPadding(
                WindowInsets.statusBars.union(
                    WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                ),
            )
            .navigationBarsPadding()
            .imePadding()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .tintaMinTouchTarget()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        MintHaptics.tap(view)
                        onCancel()
                    }
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkMuted,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = headerTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                )
                Text(
                    text = projectLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted,
                )
            }
            Box(
                modifier = Modifier
                    .tintaMinTouchTarget()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = canSubmit) {
                        MintHaptics.confirm(view)
                        onConfirm(title.trim(), description.trim(), stage, assignee, branch.trim(), priority)
                    }
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = confirmLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (canSubmit) colors.accent else colors.inkDim,
                )
            }
        }
        HorizontalDivider(thickness = 0.75.dp, color = colors.hairline)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp)
                .testTag("task_form_scroll"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            KanbanTextField(
                value = title,
                onValueChange = { title = it },
                label = stringResource(R.string.kanban_task_title_label),
                placeholder = stringResource(R.string.kanban_task_title_hint),
                modifier = Modifier.testTag("create_task_title_field"),
            )

            Text(
                text = stringResource(R.string.kanban_column_label),
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkSecondary,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AllWorkflowStages.forEach { st ->
                    KanbanS3StagePill(
                        label = kanbanStageLabel(st),
                        selected = stage == st,
                        onClick = {
                            MintHaptics.tap(view)
                            stageName = st.name
                        },
                        modifier = Modifier.testTag("task_form_stage_${st.wireValue}"),
                    )
                }
            }

            if (agents.isNotEmpty()) {
                var showAssigneePicker by rememberSaveable { mutableStateOf(false) }
                val selectedAssignee = remember(agents, assignee) {
                    agents.firstOrNull { it.id == assignee } ?: agents.firstOrNull()
                }
                AgentPickerFieldRow(
                    label = stringResource(R.string.kanban_assignee_label),
                    selectedAgent = selectedAssignee,
                    fallbackLabel = selectedAssignee?.displayName ?: "",
                    testTag = "kanban_assignee_picker",
                    onClick = { showAssigneePicker = true },
                )
                if (showAssigneePicker) {
                    SingleAgentPickerSheet(
                        title = stringResource(R.string.kanban_assignee_label),
                        agents = agents,
                        selectedAgentId = selectedAssignee?.id.orEmpty(),
                        onSelect = { agent -> assignee = agent.id },
                        onDismiss = { showAssigneePicker = false },
                    )
                }
            }

            Text(
                text = stringResource(R.string.kanban_priority_label),
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkSecondary,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PriorityKeys.forEach { pKey ->
                    KanbanS3StagePill(
                        label = priorityLabel(pKey),
                        selected = priority.equals(pKey, ignoreCase = true),
                        highlightAmber = pKey == "urgent" && !priority.equals(pKey, ignoreCase = true),
                        onClick = {
                            MintHaptics.tap(view)
                            priority = pKey
                        },
                        modifier = Modifier.testTag("task_form_priority_$pKey"),
                    )
                }
            }

            KanbanTextField(
                value = branch,
                onValueChange = { branch = it },
                label = stringResource(R.string.kanban_branch_label),
                placeholder = stringResource(R.string.kanban_branch_hint),
                modifier = Modifier.testTag("task_form_branch_field"),
            )

            KanbanTextField(
                value = description,
                onValueChange = { description = it },
                label = stringResource(R.string.kanban_description_label),
                placeholder = stringResource(R.string.kanban_description_hint),
                singleLine = false,
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.testTag("task_form_description_field"),
            )

            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = {
                    MintHaptics.confirm(view)
                    onConfirm(title.trim(), description.trim(), stage, assignee, branch.trim(), priority)
                },
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(MintTouch.std)
                    .testTag("task_form_submit_button"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
            ) {
                Text(submitLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun KanbanTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = 1,
    modifier: Modifier = Modifier,
) {
    val colors = Tinta.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.bodySmall, color = colors.inkMuted) },
        placeholder = placeholder?.let {
            { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.inkMuted) }
        },
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(MintShapes.md),
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.surfaceElevated,
            unfocusedContainerColor = colors.surfaceElevated,
            focusedBorderColor = colors.hairlineStrong,
            unfocusedBorderColor = Color.Transparent,
            focusedTextColor = colors.ink,
            unfocusedTextColor = colors.ink,
            cursorColor = colors.primary,
        ),
    )
}
