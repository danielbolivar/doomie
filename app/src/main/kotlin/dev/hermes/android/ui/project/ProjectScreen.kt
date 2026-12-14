package dev.hermes.android.ui.project

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hermes.android.R
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.DEFAULT_BUDDY_VISOR_HEX
import dev.hermes.android.core.model.HermesProject
import dev.hermes.android.core.model.KanbanStage
import dev.hermes.android.core.model.KanbanTask
import dev.hermes.android.core.model.ProjectKanbanState
import dev.hermes.android.core.model.ProjectSessionSummary
import dev.hermes.android.ui.components.AgentAvatar
import dev.hermes.android.ui.components.ProjectBuddyBadge
import dev.hermes.android.ui.components.TintaElasticOverscrollContainer
import dev.hermes.android.ui.components.rememberTintaElasticOverscrollState
import dev.hermes.android.ui.components.tintaMinTouchTarget
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.Tinta
import dev.hermes.android.ui.theme.tactilePress
import kotlinx.coroutines.launch

private enum class ProjectSection {
    CHATS,
    BOARD,
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProjectScreen(
    project: HermesProject,
    sessions: List<ProjectSessionSummary>,
    agents: List<AgentProfile>,
    kanbanState: ProjectKanbanState = ProjectKanbanState(),
    showKanban: Boolean = true,
    initialShowBoard: Boolean = false,
    onSectionChanged: (Boolean) -> Unit = {},
    initialBoardStage: KanbanStage? = null,
    onBoardStageChanged: (KanbanStage) -> Unit = {},
    onBack: () -> Unit,
    onOpenSession: (ProjectSessionSummary) -> Unit,
    onNewChat: (() -> Unit)? = null,
    onRefreshKanban: () -> Unit = {},
    onCreateKanbanBoard: (() -> Unit)? = null,
    onOpenTask: (KanbanTask) -> Unit = {},
    onCreateTask: (title: String, description: String, stage: KanbanStage, assignee: String, branch: String, priority: String) -> Unit = { _, _, _, _, _, _ -> },
    onDispatchKanban: () -> Unit = {},
    onUpdateProject: (name: String?, description: String?) -> Unit,
    onOpenSettings: () -> Unit = {},
    onNewChatWithAgent: ((String) -> Unit)? = null,
    onMoveTask: (taskId: String, targetStage: KanbanStage) -> Unit = { _, _ -> },
    onShareTaskToAgent: (KanbanTask) -> Unit = {},
    pinnedKeys: Set<String> = emptySet(),
    onTogglePinSession: (String) -> Unit = {},
    onEnterProject: (String) -> Unit = {},
) {
    val view = LocalView.current
    val colors = Tinta.colors
    val coroutineScope = rememberCoroutineScope()
    var showEditScreen by rememberSaveable(project.id) { mutableStateOf(false) }
    var showCreateTaskScreen by rememberSaveable(project.id) { mutableStateOf(false) }
    var activeBoardStageName by rememberSaveable(project.id) {
        mutableStateOf((initialBoardStage ?: KanbanStage.TODO).name)
    }
    val activeBoardStage = remember(activeBoardStageName) {
        runCatching { KanbanStage.valueOf(activeBoardStageName) }.getOrDefault(KanbanStage.TODO)
    }

    val startPage = if (showKanban && initialShowBoard) ProjectSection.BOARD.ordinal else ProjectSection.CHATS.ordinal
    val pagerState = rememberPagerState(initialPage = startPage, pageCount = { ProjectSection.entries.size })
    var lastProjectId by rememberSaveable { mutableStateOf(project.id) }
    var lastHapticPage by remember { mutableIntStateOf(startPage) }

    LaunchedEffect(project.id) {
        onEnterProject(project.id)
        if (lastProjectId != project.id) {
            lastProjectId = project.id
            val targetPage = if (showKanban && initialShowBoard) ProjectSection.BOARD.ordinal else ProjectSection.CHATS.ordinal
            lastHapticPage = targetPage
            pagerState.scrollToPage(targetPage)
        }
    }

    LaunchedEffect(pagerState.currentPage, showKanban) {
        if (showKanban) {
            val isBoard = pagerState.currentPage == ProjectSection.BOARD.ordinal
            onSectionChanged(isBoard)
            if (pagerState.currentPage != lastHapticPage) {
                lastHapticPage = pagerState.currentPage
                MintHaptics.segmentTick(view)
            }
            if (isBoard) {
                onRefreshKanban()
            }
        }
    }

    val effectiveSection = if (showKanban && pagerState.currentPage == ProjectSection.BOARD.ordinal) {
        ProjectSection.BOARD
    } else {
        ProjectSection.CHATS
    }
    val chatCountLabel = if (sessions.size == 1) {
        stringResource(R.string.project_chat_count_one)
    } else {
        stringResource(R.string.project_chat_count_many, sessions.size)
    }
    val taskCountLabel = if (kanbanState.tasks.size == 1) {
        stringResource(R.string.project_task_count_one)
    } else {
        stringResource(R.string.project_task_count_many, kanbanState.tasks.size)
    }
    val subtitleText = if (showKanban && kanbanState.tasks.isNotEmpty()) {
        "$chatCountLabel · $taskCountLabel"
    } else {
        "$chatCountLabel · ${stringResource(R.string.home_tab_projects)}"
    }
    val hasNewChatAction = onNewChatWithAgent != null || onNewChat != null

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Scaffold(
            containerColor = colors.bg,
            contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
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
                            .testTag("top_app_bar")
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
                                contentDescription = stringResource(R.string.project_back_to_chats),
                                tint = colors.ink,
                            )
                        }

                        ProjectBuddyBadge(
                            accentColor = Color(project.accentHex),
                            size = 34.dp,
                            animationSeed = project.id,
                            modifier = Modifier.padding(end = 6.dp),
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp),
                        ) {
                            Text(
                                text = project.label,
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (effectiveSection == ProjectSection.BOARD) {
                            if (kanbanState.isAvailable && kanbanState.boardSlug.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        MintHaptics.tap(view)
                                        showCreateTaskScreen = true
                                    },
                                    modifier = Modifier
                                        .tintaMinTouchTarget()
                                        .testTag("project_add_task_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = stringResource(R.string.kanban_new_task),
                                        tint = colors.ink,
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
                            }
                        } else if (hasNewChatAction) {
                            IconButton(
                                onClick = {
                                    MintHaptics.tap(view)
                                    if (onNewChatWithAgent != null) {
                                        onNewChatWithAgent(project.agentProfileId)
                                    } else {
                                        onNewChat?.invoke()
                                    }
                                },
                                modifier = Modifier
                                    .tintaMinTouchTarget()
                                    .testTag("project_new_chat_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EditNote,
                                    contentDescription = stringResource(R.string.project_new_chat),
                                    tint = colors.ink,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                MintHaptics.tap(view)
                                showEditScreen = true
                            },
                            modifier = Modifier
                                .tintaMinTouchTarget()
                                .testTag("project_edit_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.project_edit),
                                tint = colors.ink,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    if (showKanban) {
                        val chatsTabLabel = stringResource(R.string.project_chats_tab)
                        val boardTabLabel = stringResource(R.string.project_board_tab)
                        val sections = listOf(
                            Triple(ProjectSection.CHATS, chatsTabLabel, sessions.size),
                            Triple(ProjectSection.BOARD, boardTabLabel, kanbanState.tasks.size),
                        )
                        val pagerFraction = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                            .coerceIn(0f, (sections.size - 1).toFloat())
                        // Flat borderless Tinta segmented switcher with continuous pager-synced sliding pill
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(top = 2.dp, bottom = 8.dp)
                                .clip(CircleShape)
                                .background(colors.surface)
                                .padding(3.dp),
                        ) {
                            val slotWidth = maxWidth / sections.size
                            Box(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = slotWidth * pagerFraction)
                                        .width(slotWidth)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(colors.surfaceElevated),
                                )
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    sections.forEach { (section, label, count) ->
                                        val selected = effectiveSection == section
                                        val pillFg by animateColorAsState(
                                            targetValue = if (selected) colors.ink else colors.inkSecondary,
                                            animationSpec = tween(160),
                                            label = "proj-seg-fg",
                                        )
                                        val interaction = remember { MutableInteractionSource() }
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = MintTouch.chip)
                                                .tactilePress(interaction, 0.96f)
                                                .clip(CircleShape)
                                                .clickable(
                                                    interactionSource = interaction,
                                                    indication = null,
                                                ) {
                                                    val targetPage = section.ordinal
                                                    if (pagerState.currentPage != targetPage) {
                                                        MintHaptics.segmentTick(view)
                                                        lastHapticPage = targetPage
                                                        coroutineScope.launch {
                                                            pagerState.animateScrollToPage(targetPage)
                                                        }
                                                    }
                                                }
                                                .testTag("project_tab_${section.name.lowercase()}"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                ),
                                                color = pillFg,
                                            )
                                            if (count > 0) {
                                                Text(
                                                    text = count.toString(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = pillFg.copy(alpha = 0.72f),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            if (showKanban) {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = true,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .testTag("project_pager"),
                ) { pageIndex ->
                    when (pageIndex) {
                        ProjectSection.BOARD.ordinal -> ProjectKanbanBoard(
                            kanbanState = kanbanState,
                            agents = agents,
                            projectAccentHex = project.accentHex,
                            initialStage = initialBoardStage ?: activeBoardStage,
                            onRefresh = onRefreshKanban,
                            onOpenTask = onOpenTask,
                            onDispatchBoard = onDispatchKanban,
                            onCreateBoard = onCreateKanbanBoard,
                            onMoveTask = onMoveTask,
                            onShareTaskToAgent = onShareTaskToAgent,
                            onActiveStageChanged = { stage ->
                                activeBoardStageName = stage.name
                                onBoardStageChanged(stage)
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                        else -> ProjectChatsList(
                            project = project,
                            sessions = sessions,
                            agents = agents,
                            pinnedKeys = pinnedKeys,
                            onTogglePinSession = onTogglePinSession,
                            onOpenSession = onOpenSession,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            } else {
                ProjectChatsList(
                    project = project,
                    sessions = sessions,
                    agents = agents,
                    pinnedKeys = pinnedKeys,
                    onTogglePinSession = onTogglePinSession,
                    onOpenSession = onOpenSession,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                )
            }
        }

        AnimatedVisibility(
            visible = showEditScreen,
            enter = fadeIn(tween(160)) + slideInVertically(tween(200)) { it / 12 },
            exit = fadeOut(tween(130)) + slideOutVertically(tween(150)) { it / 12 },
        ) {
            FullScreenEditProjectScreen(
                project = project,
                backHandlerEnabled = showEditScreen,
                onCancel = { showEditScreen = false },
                onConfirm = { name, desc ->
                    onUpdateProject(name, desc)
                    showEditScreen = false
                },
            )
        }

        AnimatedVisibility(
            visible = showCreateTaskScreen,
            enter = fadeIn(tween(160)) + slideInVertically(tween(200)) { it / 12 },
            exit = fadeOut(tween(130)) + slideOutVertically(tween(150)) { it / 12 },
        ) {
            CreateKanbanTaskScreen(
                projectLabel = project.label,
                agents = agents,
                defaultAgentId = project.agentProfileId,
                defaultBranch = project.branch,
                initialStage = activeBoardStage,
                backHandlerEnabled = showCreateTaskScreen,
                onCancel = { showCreateTaskScreen = false },
                onConfirm = { title, desc, stage, assignee, branch, priority ->
                    onCreateTask(title, desc, stage, assignee, branch, priority)
                    showCreateTaskScreen = false
                },
            )
        }
    }
}

@Composable
private fun FullScreenEditProjectScreen(
    project: HermesProject,
    backHandlerEnabled: Boolean = true,
    onCancel: () -> Unit,
    onConfirm: (name: String?, description: String?) -> Unit,
) {
    val view = LocalView.current
    val colors = Tinta.colors
    var nameInput by rememberSaveable(project.id) { mutableStateOf(project.label) }
    var descInput by rememberSaveable(project.id) { mutableStateOf("") }
    val canSubmit = nameInput.isNotBlank()

    BackHandler(enabled = backHandlerEnabled, onBack = onCancel)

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
            .testTag("edit_project_screen"),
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
            Text(
                text = stringResource(R.string.project_edit),
                style = MaterialTheme.typography.titleMedium,
                color = colors.ink,
            )
            Box(
                modifier = Modifier
                    .tintaMinTouchTarget()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = canSubmit) {
                        MintHaptics.confirm(view)
                        onConfirm(
                            nameInput.trim().ifBlank { null },
                            descInput.trim().ifBlank { null },
                        )
                    }
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.action_save),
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
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                label = {
                    Text(
                        text = stringResource(R.string.project_name_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted,
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_project_name_field"),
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
            OutlinedTextField(
                value = descInput,
                onValueChange = { descInput = it },
                label = {
                    Text(
                        text = stringResource(R.string.project_description_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted,
                    )
                },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_project_description_field"),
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
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = {
                    MintHaptics.confirm(view)
                    onConfirm(
                        nameInput.trim().ifBlank { null },
                        descInput.trim().ifBlank { null },
                    )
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
                Text(
                    text = stringResource(R.string.action_save_changes),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProjectChatsList(
    project: HermesProject,
    sessions: List<ProjectSessionSummary>,
    agents: List<AgentProfile>,
    pinnedKeys: Set<String> = emptySet(),
    onTogglePinSession: (String) -> Unit = {},
    onOpenSession: (ProjectSessionSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val colors = Tinta.colors
    val sortedSessions = remember(sessions, pinnedKeys, project.id) {
        sessions.sortedByDescending { summary ->
            "project:${project.id}:${summary.id}" in pinnedKeys
        }
    }
    val hasPinned = remember(sortedSessions, pinnedKeys, project.id) {
        sortedSessions.any { "project:${project.id}:${it.id}" in pinnedKeys }
    }
    val firstUnpinnedIdx = remember(sortedSessions, pinnedKeys, project.id) {
        sortedSessions.indexOfFirst { "project:${project.id}:${it.id}" !in pinnedKeys }
    }
    val elasticState = rememberTintaElasticOverscrollState(
        allowTop = true,
        allowBottom = true,
        maxTopDisp = 48.dp,
        maxBottomDisp = 48.dp,
    )
    TintaElasticOverscrollContainer(
        state = elasticState,
        modifier = modifier,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 84.dp),
        ) {
            if (sortedSessions.isEmpty()) {
                item(key = "empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 76.dp, horizontal = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ProjectBuddyBadge(
                            accentColor = Color(project.accentHex),
                            size = 68.dp,
                            animationSeed = project.id,
                        )
                        Text(
                            text = stringResource(R.string.project_empty_chats_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink,
                        )
                        Text(
                            text = stringResource(R.string.project_empty_chats_subtitle, project.label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkMuted,
                        )
                    }
                }
            }

            if (hasPinned) {
                item(key = "project_pinned_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = null,
                            tint = colors.inkMuted,
                            modifier = Modifier
                                .size(11.dp)
                                .graphicsLayer { rotationZ = 42f },
                        )
                        Text(
                            text = stringResource(R.string.home_pinned_section),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = colors.inkMuted,
                        )
                    }
                }
            }

            itemsIndexed(sortedSessions, key = { _, s -> s.id }) { index, summary ->
                val sessionPinKey = "project:${project.id}:${summary.id}"
                val isPinned = sessionPinKey in pinnedKeys
                val matchingAgent = agents.firstOrNull { it.id == summary.agentProfileId }
                val agentName = matchingAgent?.displayName
                    ?: summary.agentProfileId.replaceFirstChar { it.uppercase() }
                val agentAccent = Color(matchingAgent?.accentHex ?: project.accentHex)
                val rowInteraction = remember { MutableInteractionSource() }
                val topGap = if (hasPinned && index == firstUnpinnedIdx) 10.dp else 0.dp

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = topGap)
                        .animateItem(
                            placementSpec = spring(
                                dampingRatio = 0.82f,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        )
                        .defaultMinSize(minHeight = MintTouch.row)
                        .tactilePress(rowInteraction, 0.985f)
                        .combinedClickable(
                            interactionSource = rowInteraction,
                            indication = null,
                            onClick = {
                                MintHaptics.tap(view)
                                onOpenSession(summary)
                            },
                            onLongClick = {
                                MintHaptics.confirm(view)
                                onTogglePinSession(sessionPinKey)
                            },
                        )
                        .padding(horizontal = 20.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AgentAvatar(
                        mood = matchingAgent?.mood ?: BuddyMood.IDLE,
                        size = 48.dp,
                        accentColor = agentAccent,
                        visorColor = Color(matchingAgent?.visorHex ?: DEFAULT_BUDDY_VISOR_HEX),
                        avatarDataUrl = matchingAgent?.avatarDataUrl,
                        buddyShape = matchingAgent?.buddyShape ?: BuddyShape.defaultFor(summary.agentProfileId),
                        animationSeed = "${summary.id}:${summary.agentProfileId}",
                        showDisc = false,
                    )

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = summary.title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.5.sp,
                                    fontWeight = if (summary.unreadCount > 0) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (isPinned || summary.lastActiveLabel.isNotBlank()) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (isPinned) {
                                        Icon(
                                            imageVector = Icons.Rounded.PushPin,
                                            contentDescription = stringResource(R.string.cd_pinned),
                                            tint = colors.accent,
                                            modifier = Modifier
                                                .size(13.dp)
                                                .graphicsLayer { rotationZ = 42f },
                                        )
                                    }
                                    if (summary.lastActiveLabel.isNotBlank()) {
                                        Text(
                                            text = summary.lastActiveLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.inkMuted,
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            val cleanPreview = remember(summary.preview) {
                                dev.hermes.android.core.model.PreviewTextFormatter.stripMarkdown(summary.preview)
                            }
                            Text(
                                text = "$agentName: ${cleanPreview.ifBlank { stringResource(R.string.routines_open_session) }}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (summary.branch.isNotBlank()) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = summary.branch,
                                    style = HermesMonoStyle.copy(fontSize = 11.sp, lineHeight = 14.sp),
                                    color = colors.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .widthIn(max = 144.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(colors.surface)
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                            if (summary.unreadCount > 0) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent)
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = summary.unreadCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = colors.onAccent,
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
