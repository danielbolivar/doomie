package dev.hermes.android.ui.project

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.HermesProject
import dev.hermes.android.core.model.KanbanStage
import dev.hermes.android.core.model.KanbanTask
import dev.hermes.android.core.model.ProjectKanbanState
import dev.hermes.android.core.model.ProjectSessionSummary
import dev.hermes.android.ui.components.AgentAvatar
import dev.hermes.android.ui.components.ProjectBuddyBadge
import dev.hermes.android.ui.components.TintaElasticOverscrollContainer
import dev.hermes.android.ui.components.rememberTintaElasticOverscrollState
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

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ProjectScreen(
    project: HermesProject,
    sessions: List<ProjectSessionSummary>,
    agents: List<AgentProfile>,
    kanbanState: ProjectKanbanState = ProjectKanbanState(),
    showKanban: Boolean = true,
    onBack: () -> Unit,
    onOpenSession: (ProjectSessionSummary) -> Unit,
    onNewChat: (() -> Unit)? = null,
    onRefreshKanban: () -> Unit = {},
    onCreateKanbanBoard: (() -> Unit)? = null,
    onOpenTask: (KanbanTask) -> Unit = {},
    onCreateTask: (title: String, description: String, stage: KanbanStage, assignee: String, branch: String, priority: String) -> Unit = { _, _, _, _, _, _ -> },
    onDispatchKanban: () -> Unit = {},
    onUpdateProject: (name: String?, description: String?) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val view = LocalView.current
    val colors = Tinta.colors
    val coroutineScope = rememberCoroutineScope()
    var showEditSheet by remember { mutableStateOf(false) }
    var showCreateTaskScreen by remember { mutableStateOf(false) }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { ProjectSection.entries.size })
    var lastProjectId by rememberSaveable { mutableStateOf(project.id) }
    var lastHapticPage by remember { mutableIntStateOf(0) }

    LaunchedEffect(project.id) {
        if (lastProjectId != project.id) {
            lastProjectId = project.id
            lastHapticPage = 0
            pagerState.scrollToPage(0)
        }
    }

    LaunchedEffect(pagerState.currentPage, showKanban) {
        if (showKanban) {
            if (pagerState.currentPage != lastHapticPage) {
                lastHapticPage = pagerState.currentPage
                MintHaptics.segmentTick(view)
            }
            if (pagerState.currentPage == ProjectSection.BOARD.ordinal) {
                onRefreshKanban()
            }
        }
    }

    val effectiveSection = if (showKanban && pagerState.currentPage == ProjectSection.BOARD.ordinal) {
        ProjectSection.BOARD
    } else {
        ProjectSection.CHATS
    }
    val chatCountLabel = if (sessions.size == 1) "1 chat" else "${sessions.size} chats"
    val taskCountLabel = if (kanbanState.tasks.size == 1) "1 task" else "${kanbanState.tasks.size} tasks"
    val subtitleText = if (showKanban && kanbanState.tasks.isNotEmpty()) {
        "$chatCountLabel · $taskCountLabel"
    } else {
        "$chatCountLabel · Project"
    }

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
                    modifier = Modifier.size(MintTouch.icon),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to chats",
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
                                .size(MintTouch.icon)
                                .testTag("project_add_task_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "New task",
                                tint = colors.ink,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                } else if (onNewChat != null) {
                    IconButton(
                        onClick = {
                            MintHaptics.tap(view)
                            onNewChat()
                        },
                        modifier = Modifier
                            .size(MintTouch.icon)
                            .testTag("project_new_chat_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = "New project chat",
                            tint = colors.ink,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }

                IconButton(
                    onClick = {
                        MintHaptics.tap(view)
                        showEditSheet = true
                    },
                    modifier = Modifier
                        .size(MintTouch.icon)
                        .testTag("project_edit_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit project",
                        tint = colors.ink,
                        modifier = Modifier.size(20.dp),
                    )
                }

                IconButton(
                    onClick = {
                        MintHaptics.tap(view)
                        onOpenSettings()
                    },
                    modifier = Modifier.size(MintTouch.icon),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = colors.ink,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (showKanban) {
                // Flat borderless Tinta segmented switcher: Chats | Board
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 2.dp, bottom = 8.dp)
                        .clip(CircleShape)
                        .background(colors.surface)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    listOf(
                        Triple(ProjectSection.CHATS, "Chats", sessions.size),
                        Triple(ProjectSection.BOARD, "Board", kanbanState.tasks.size),
                    ).forEach { (section, label, count) ->
                        val selected = effectiveSection == section
                        val pillBg by animateColorAsState(
                            targetValue = if (selected) colors.surfaceElevated else Color.Transparent,
                            animationSpec = tween(160),
                            label = "proj-seg-bg",
                        )
                        val pillFg by animateColorAsState(
                            targetValue = if (selected) colors.ink else colors.inkSecondary,
                            animationSpec = tween(160),
                            label = "proj-seg-fg",
                        )
                        val interaction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .tactilePress(interaction, 0.96f)
                                .clip(CircleShape)
                                .background(pillBg)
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
                                    color = pillFg.copy(alpha = 0.65f),
                                )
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
                        onRefresh = onRefreshKanban,
                        onOpenTask = onOpenTask,
                        onDispatchBoard = onDispatchKanban,
                        onCreateBoard = onCreateKanbanBoard,
                        modifier = Modifier.fillMaxSize(),
                    )
                    else -> ProjectChatsList(
                        project = project,
                        sessions = sessions,
                        agents = agents,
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
                onOpenSession = onOpenSession,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            )
        }
    }

    if (showEditSheet) {
        var nameInput by remember(project.id) { mutableStateOf(project.label) }
        var descInput by remember(project.id) { mutableStateOf("") }

        ModalBottomSheet(
            onDismissRequest = { showEditSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surface,
            contentColor = colors.ink,
            shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Edit project",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.ink,
                )
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Project name", color = colors.inkMuted) },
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
                    label = { Text("Description", color = colors.inkMuted) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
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
                Button(
                    onClick = {
                        MintHaptics.confirm(view)
                        onUpdateProject(
                            nameInput.trim().ifBlank { null },
                            descInput.trim().ifBlank { null },
                        )
                        showEditSheet = false
                    },
                    enabled = nameInput.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(MintTouch.std),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                ) {
                    Text("Save changes", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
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
private fun ProjectChatsList(
    project: HermesProject,
    sessions: List<ProjectSessionSummary>,
    agents: List<AgentProfile>,
    onOpenSession: (ProjectSessionSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val colors = Tinta.colors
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
        if (sessions.isEmpty()) {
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
                        text = "No chats in this project yet.",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.ink,
                    )
                    Text(
                        text = "Sessions started in ${project.label} will appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkMuted,
                    )
                }
            }
        }

        itemsIndexed(sessions, key = { _, s -> s.id }) { index, summary ->
            if (index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 82.dp, end = 20.dp),
                    thickness = 0.75.dp,
                    color = colors.hairline,
                )
            }
            val matchingAgent = agents.firstOrNull { it.id == summary.agentProfileId }
            val agentName = matchingAgent?.displayName
                ?: summary.agentProfileId.replaceFirstChar { it.uppercase() }
            val agentAccent = Color(matchingAgent?.accentHex ?: project.accentHex)
            val rowInteraction = remember { MutableInteractionSource() }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = MintTouch.row)
                    .tactilePress(rowInteraction, 0.985f)
                    .clickable(interactionSource = rowInteraction, indication = null) {
                        MintHaptics.tap(view)
                        onOpenSession(summary)
                    }
                    .padding(horizontal = 20.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AgentAvatar(
                    mood = matchingAgent?.mood ?: BuddyMood.IDLE,
                    size = 48.dp,
                    accentColor = agentAccent,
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
                        if (summary.lastActiveLabel.isNotBlank()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = summary.lastActiveLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkMuted,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "$agentName: ${summary.preview.ifBlank { "Open session" }}",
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
