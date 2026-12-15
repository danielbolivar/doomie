package dev.hermes.android.ui.project

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hermes.android.R
import dev.hermes.android.core.model.HermesProject
import dev.hermes.android.core.model.KanbanStage
import dev.hermes.android.core.model.KanbanTask
import dev.hermes.android.core.model.ProjectKanbanState
import dev.hermes.android.ui.components.HorizontalEdgeFadeBox
import dev.hermes.android.ui.components.tintaMinTouchTarget
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.Tinta
import dev.hermes.android.ui.theme.tactilePress

data class KanbanPickerItem(
    val projectId: String,
    val projectLabel: String,
    val task: KanbanTask,
)

private val PickerFilterStages: List<KanbanStage> = listOf(
    KanbanStage.RUNNING,
    KanbanStage.BLOCKED,
    KanbanStage.READY,
    KanbanStage.TODO,
    KanbanStage.REVIEW,
    KanbanStage.DONE,
)

/**
 * Full-screen divider-free Kanban picker launched from chat `/kanban` (K1) or `+ -> Kanban task`.
 * Supports instant search plus Board/Project and Stage filtering in flat borderless Tinta style.
 */
@Composable
fun KanbanPickerScreen(
    projects: List<HermesProject>,
    projectKanbanByProjectId: Map<String, ProjectKanbanState>,
    onBack: () -> Unit,
    onSelectTask: (KanbanPickerItem) -> Unit,
) {
    val view = LocalView.current
    val colors = Tinta.colors
    var query by rememberSaveable { mutableStateOf("") }
    var selectedProjectId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedStageName by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler(onBack = onBack)

    val selectedStage = remember(selectedStageName) {
        selectedStageName?.let { name -> runCatching { KanbanStage.valueOf(name) }.getOrNull() }
    }

    val allItems = remember(projects, projectKanbanByProjectId) {
        val projectLookup = projects.associateBy { it.id }
        buildList {
            projects.forEach { project ->
                val state = projectKanbanByProjectId[project.id] ?: return@forEach
                state.tasks.forEach { task ->
                    add(
                        KanbanPickerItem(
                            projectId = project.id,
                            projectLabel = project.label,
                            task = task,
                        ),
                    )
                }
            }
            projectKanbanByProjectId.forEach { (projectId, state) ->
                if (projectId !in projectLookup) {
                    val label = state.boardName.ifBlank { state.boardSlug.ifBlank { projectId } }
                    state.tasks.forEach { task ->
                        add(
                            KanbanPickerItem(
                                projectId = projectId,
                                projectLabel = label,
                                task = task,
                            ),
                        )
                    }
                }
            }
        }
    }

    val availableBoards = remember(allItems) {
        allItems.map { it.projectId to it.projectLabel }.distinctBy { it.first }
    }

    val filteredItems = remember(allItems, query, selectedProjectId, selectedStage) {
        val q = query.trim().lowercase()
        allItems.filter { item ->
            val boardOk = selectedProjectId == null || item.projectId == selectedProjectId
            val stageOk = selectedStage == null || item.task.stage == selectedStage
            val queryOk = q.isEmpty() ||
                item.task.title.lowercase().contains(q) ||
                item.task.description.lowercase().contains(q) ||
                item.task.branch.lowercase().contains(q) ||
                item.projectLabel.lowercase().contains(q) ||
                item.task.agentProfileId.lowercase().contains(q)
            boardOk && stageOk && queryOk
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("kanban_picker_screen"),
        containerColor = colors.bg,
        contentWindowInsets = WindowInsets.systemBars
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg)
                    .windowInsetsPadding(
                        WindowInsets.statusBars.union(
                            WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                        ),
                    ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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
                            contentDescription = stringResource(R.string.action_back),
                            tint = colors.ink,
                        )
                    }
                    Text(
                        text = stringResource(R.string.kanban_picker_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                    )
                }

                // Flat borderless search pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surface)
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = colors.inkMuted,
                        modifier = Modifier.size(18.dp),
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = stringResource(R.string.kanban_picker_search_placeholder),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("kanban_picker_search_input"),
                        )
                    }
                    if (query.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_clear),
                            tint = colors.inkMuted,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable {
                                    MintHaptics.tick(view)
                                    query = ""
                                },
                        )
                    }
                }

                // Board filter chips (shown when 2+ boards have tasks)
                if (availableBoards.size > 1) {
                    val boardFilterState = rememberLazyListState()
                    HorizontalEdgeFadeBox(
                        showStartFade = boardFilterState.canScrollBackward,
                        showEndFade = boardFilterState.canScrollForward,
                        color = colors.bg,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        LazyRow(
                            state = boardFilterState,
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            item(key = "board_all") {
                                PickerFilterChip(
                                    label = stringResource(R.string.kanban_picker_all_boards),
                                    selected = selectedProjectId == null,
                                    onClick = {
                                        MintHaptics.tick(view)
                                        selectedProjectId = null
                                    },
                                    testTag = "kanban_picker_board_all",
                                )
                            }
                            items(availableBoards, key = { it.first }) { (projectId, projectLabel) ->
                                PickerFilterChip(
                                    label = projectLabel,
                                    selected = selectedProjectId == projectId,
                                    onClick = {
                                        MintHaptics.tick(view)
                                        selectedProjectId = if (selectedProjectId == projectId) null else projectId
                                    },
                                    testTag = "kanban_picker_board_$projectId",
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }

                // Stage filter chips
                val stageFilterState = rememberLazyListState()
                HorizontalEdgeFadeBox(
                    showStartFade = stageFilterState.canScrollBackward,
                    showEndFade = stageFilterState.canScrollForward,
                    color = colors.bg,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    LazyRow(
                        state = stageFilterState,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        item(key = "stage_all") {
                            PickerFilterChip(
                                label = stringResource(R.string.kanban_picker_all_stages),
                                selected = selectedStage == null,
                                onClick = {
                                    MintHaptics.tick(view)
                                    selectedStageName = null
                                },
                                testTag = "kanban_picker_stage_all",
                            )
                        }
                        items(PickerFilterStages, key = { it.name }) { stage ->
                            PickerFilterChip(
                                label = kanbanStageLabel(stage),
                                selected = selectedStage == stage,
                                dotColor = kanbanStageDotColor(stage),
                                onClick = {
                                    MintHaptics.tick(view)
                                    selectedStageName = if (selectedStage == stage) null else stage.name
                                },
                                testTag = "kanban_picker_stage_${stage.wireValue}",
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (filteredItems.isEmpty()) {
                val isLoadingAnyBoard = projectKanbanByProjectId.values.any { it.isLoading } ||
                    (projects.isNotEmpty() && projectKanbanByProjectId.isEmpty())
                item(key = "empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 64.dp, horizontal = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isLoadingAnyBoard && allItems.isEmpty()) {
                            androidx.compose.material3.CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp,
                                color = colors.inkMuted,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.kanban_picker_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkMuted,
                            )
                        }
                    }
                }
            } else {
                items(filteredItems, key = { "${it.projectId}:${it.task.id}" }) { item ->
                    val interaction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = MintTouch.row)
                            .tactilePress(interaction, 0.985f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(interactionSource = interaction, indication = null) {
                                MintHaptics.confirm(view)
                                onSelectTask(item)
                            }
                            .padding(horizontal = 10.dp, vertical = 12.dp)
                            .testTag("kanban_picker_item_${item.task.id}"),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(kanbanStageDotColor(item.task.stage)),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = item.task.title,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = colors.ink,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = item.projectLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "·",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkMuted,
                                )
                                Text(
                                    text = kanbanStageLabel(item.task.stage),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSecondary,
                                    maxLines = 1,
                                )
                                if (item.task.branch.isNotBlank()) {
                                    Text(
                                        text = item.task.branch,
                                        style = HermesMonoStyle.copy(fontSize = 10.5.sp, lineHeight = 14.sp),
                                        color = colors.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(colors.surface)
                                            .padding(horizontal = 6.dp, vertical = 1.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerFilterChip(
    label: String,
    selected: Boolean,
    dotColor: androidx.compose.ui.graphics.Color? = null,
    onClick: () -> Unit,
    testTag: String,
) {
    val colors = Tinta.colors
    val interaction = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) colors.surface3 else colors.surface,
        animationSpec = tween(150),
        label = "picker-chip-bg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) colors.ink else colors.inkMuted,
        animationSpec = tween(150),
        label = "picker-chip-fg",
    )
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = MintTouch.chip)
            .tactilePress(interaction, 0.96f)
            .clip(CircleShape)
            .background(bg)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = fg,
            maxLines = 1,
        )
    }
}
