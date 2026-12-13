package dev.hermes.android.ui.project

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.KanbanStage
import dev.hermes.android.core.model.KanbanTask
import dev.hermes.android.core.model.ProjectKanbanState
import dev.hermes.android.ui.components.AgentAvatar
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.LocalReducedMotion
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.Tinta
import dev.hermes.android.ui.theme.tactilePress
import kotlinx.coroutines.launch

@Composable
fun kanbanStageDotColor(stage: KanbanStage): Color {
    val colors = Tinta.colors
    return when (stage) {
        KanbanStage.RUNNING -> if (colors.isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)
        KanbanStage.BLOCKED -> colors.amber
        KanbanStage.READY -> colors.inkSecondary
        KanbanStage.TODO, KanbanStage.TRIAGE -> colors.inkMuted
        KanbanStage.REVIEW -> colors.inkSecondary
        KanbanStage.DONE -> if (colors.isDark) Color(0xFF7FE0B6) else Color(0xFF169868)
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
            .height(34.dp)
            .tactilePress(interaction, 0.95f)
            .clip(CircleShape)
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp),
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
                color = textColor.copy(alpha = if (selected) 0.78f else 0.65f),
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
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectKanbanBoard(
    kanbanState: ProjectKanbanState,
    agents: List<AgentProfile>,
    projectAccentHex: Long,
    onRefresh: () -> Unit,
    onOpenTask: (KanbanTask) -> Unit,
    onDispatchBoard: () -> Unit,
    onCreateBoard: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val colors = Tinta.colors
    val coroutineScope = rememberCoroutineScope()

    val stages = remember(kanbanState.tasks) {
        KanbanStage.visibleStagesFor(kanbanState.tasks)
    }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { stages.size })
    var lastHapticPage by remember { mutableIntStateOf(0) }

    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage != lastHapticPage) {
            lastHapticPage = pagerState.currentPage
            MintHaptics.tick(view)
        }
    }

    PullToRefreshBox(
        isRefreshing = kanbanState.isLoading,
        onRefresh = {
            MintHaptics.tick(view)
            onRefresh()
        },
        modifier = modifier.fillMaxSize(),
    ) {
        if (!kanbanState.isAvailable && kanbanState.tasks.isEmpty()) {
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
                    text = "No Kanban board linked.",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                )
                Text(
                    text = "Create a dedicated Kanban board for this project to track tasks here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkMuted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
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
                            androidx.compose.material3.CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = colors.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Creating…", style = MaterialTheme.typography.labelLarge)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Create Kanban board", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            return@PullToRefreshBox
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
                        text = "Board",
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
            // S3 Flat Tonal Stage Selector Rail (0 borders, flat surface -> surface3)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                stages.forEachIndexed { idx, stage ->
                    val count = kanbanState.tasks.count { it.stage == stage }
                    KanbanS3StagePill(
                        label = stage.label,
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

            val errMsg = kanbanState.errorMessage
            if (!errMsg.isNullOrBlank()) {
                Text(
                    text = errMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.amber,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }

            // Vista 1 Column Pager: active column ~86% width with next column peeking on the right
            HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(start = 16.dp, end = 44.dp),
                pageSpacing = 10.dp,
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

                Column(
                    modifier = Modifier
                        .fillMaxSize()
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
                                text = stage.label,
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
                                        .clip(CircleShape)
                                        .background(colors.surfaceElevated)
                                        .clickable {
                                            MintHaptics.confirm(view)
                                            onDispatchBoard()
                                        }
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Dispatch ready tasks",
                                        tint = colors.ink,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = "Dispatch",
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
                                text = "Nothing in ${stage.label.lowercase()}.",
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
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KanbanTaskCard(
    task: KanbanTask,
    agent: AgentProfile?,
    fallbackAccentHex: Long,
    onClick: () -> Unit,
) {
    val colors = Tinta.colors
    val interaction = remember { MutableInteractionSource() }
    val agentName = agent?.displayName ?: task.agentProfileId.replaceFirstChar { it.uppercase() }
    val isBlocked = task.stage == KanbanStage.BLOCKED
    val isRunning = task.stage == KanbanStage.RUNNING

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .tactilePress(interaction, 0.985f)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.bg)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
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
}

/**
 * Full-screen Kanban Task Detail (zero modal) — flat S3 tonal column mover + worker session jump.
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
) {
    val view = LocalView.current
    val colors = Tinta.colors
    val agent = agents.firstOrNull { it.id == task.agentProfileId }
    val agentName = agent?.displayName ?: task.agentProfileId.replaceFirstChar { it.uppercase() }
    val isBlocked = task.stage == KanbanStage.BLOCKED

    Scaffold(
        containerColor = colors.bg,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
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
                    modifier = Modifier.size(MintTouch.icon),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to board",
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
                        MintHaptics.reject(view)
                        onDeleteTask()
                        onBack()
                    },
                    modifier = Modifier.size(MintTouch.icon),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete task",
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

            // Column mover (flat S3 tonal pills)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Stage",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkMuted,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    KanbanStage.coreOrder.forEach { st ->
                        KanbanS3StagePill(
                            label = st.label,
                            selected = task.stage == st,
                            highlightAmber = st == KanbanStage.BLOCKED && task.stage != st,
                            onClick = {
                                if (task.stage != st) {
                                    MintHaptics.confirm(view)
                                    onMoveStage(st)
                                }
                            },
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
                        text = "Details",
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
                        text = if (isBlocked) "Open worker chat to unblock" else "Inspect worker session",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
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
) {
    val view = LocalView.current
    val colors = Tinta.colors
    val accentSky = if (colors.isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var stage by remember { mutableStateOf(KanbanStage.TODO) }
    var assignee by remember { mutableStateOf(defaultAgentId.ifBlank { agents.firstOrNull()?.id ?: "default" }) }
    var branch by remember { mutableStateOf(defaultBranch) }
    var priority by remember { mutableStateOf("medium") }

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
            .testTag("create_kanban_task_screen"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Cancel",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkMuted,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onCancel)
                    .padding(horizontal = 6.dp, vertical = 8.dp),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "New task",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                )
                Text(
                    text = projectLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted,
                )
            }
            Text(
                text = "Create",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (canSubmit) accentSky else colors.inkMuted.copy(alpha = 0.45f),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = canSubmit) {
                        MintHaptics.confirm(view)
                        onConfirm(title.trim(), description.trim(), stage, assignee, branch.trim(), priority)
                    }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
            )
        }
        HorizontalDivider(thickness = 0.75.dp, color = colors.hairline)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            KanbanTextField(
                value = title,
                onValueChange = { title = it },
                label = "Task title",
                placeholder = "e.g. Add offline cache for board tasks",
                modifier = Modifier.testTag("create_task_title_field"),
            )

            Text(
                text = "Column",
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkSecondary,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(KanbanStage.TODO, KanbanStage.READY, KanbanStage.RUNNING, KanbanStage.BLOCKED).forEach { st ->
                    KanbanS3StagePill(
                        label = st.label,
                        selected = stage == st,
                        onClick = {
                            MintHaptics.tap(view)
                            stage = st
                        },
                    )
                }
            }

            if (agents.isNotEmpty()) {
                Text(
                    text = "Assignee",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkSecondary,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    agents.forEach { agent ->
                        KanbanS3StagePill(
                            label = agent.displayName,
                            selected = assignee == agent.id,
                            onClick = {
                                MintHaptics.tap(view)
                                assignee = agent.id
                            },
                        )
                    }
                }
            }

            KanbanTextField(
                value = branch,
                onValueChange = { branch = it },
                label = "Branch (optional)",
                placeholder = "main",
            )

            KanbanTextField(
                value = description,
                onValueChange = { description = it },
                label = "Description (optional)",
                placeholder = "Acceptance criteria or context for the worker",
                singleLine = false,
                minLines = 3,
                maxLines = 6,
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
                    .height(MintTouch.std),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
            ) {
                Text("Create task", style = MaterialTheme.typography.labelLarge)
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
