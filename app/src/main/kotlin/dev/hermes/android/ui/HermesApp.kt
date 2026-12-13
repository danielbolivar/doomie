package dev.hermes.android.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hermes.android.DeepLinkTarget
import dev.hermes.android.audio.ParakeetModelState
import dev.hermes.android.audio.VoiceNotePlayer
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.model.HomeFilter
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.PinnedEntry
import dev.hermes.android.data.HermesRepository
import dev.hermes.android.shortcuts.DoomieShortcuts
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.components.LocalServerMediaBridge
import dev.hermes.android.ui.components.MidnightMintBuddy
import dev.hermes.android.ui.components.ServerMediaBridge
import dev.hermes.android.ui.components.UpdateBottomSheet
import dev.hermes.android.ui.connect.ConnectScreen
import dev.hermes.android.ui.home.HomeScreen
import dev.hermes.android.ui.home.UniversalSearchAction
import dev.hermes.android.ui.project.KanbanTaskDetailScreen
import dev.hermes.android.ui.project.ProjectScreen
import dev.hermes.android.ui.routines.RoutineDetailScreen
import dev.hermes.android.ui.settings.QrScannerScreen
import dev.hermes.android.ui.settings.SettingsConnectScreen
import dev.hermes.android.ui.settings.SettingsSection
import dev.hermes.android.ui.theme.LocalReducedMotion
import dev.hermes.android.ui.theme.LocalAnimatedVisibilityScope
import dev.hermes.android.ui.theme.LocalSharedTransitionScope
import dev.hermes.android.ui.theme.MidnightMintTheme
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintMotion
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.Tinta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

sealed interface ScreenRoute {
    data object Connect : ScreenRoute
    data object Home : ScreenRoute
    data class Project(val projectId: String) : ScreenRoute
    data class RoutineDetail(val routineId: String) : ScreenRoute
    data class KanbanTaskDetail(val projectId: String, val taskId: String) : ScreenRoute
    data class Chat(val sessionKey: String) : ScreenRoute
    data class Settings(val initialSection: SettingsSection = SettingsSection.ROOT) : ScreenRoute
    data object QrScanner : ScreenRoute
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun HermesApp(
    repository: HermesRepository,
    deepLinkTarget: DeepLinkTarget? = null,
    onConsumeDeepLink: () -> Unit = {},
) {
    val state by repository.state.collectAsState()
    val context = LocalContext.current
    val view = LocalView.current
    var showUpdateSheet by remember { mutableStateOf(false) }
    var pendingQrAuthUrl by remember { mutableStateOf<String?>(null) }
    val voiceNotePlayer = remember { VoiceNotePlayer() }
    val voicePlaybackState by voiceNotePlayer.state.collectAsState()
    DisposableEffect(voiceNotePlayer) {
        onDispose { voiceNotePlayer.stop() }
    }

    MidnightMintTheme(themeMode = state.settings.themeMode) {
        val colors = Tinta.colors
        if (!state.isHydrated) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.bg)
                    .testTag("hydration_gate"),
            )
            return@MidnightMintTheme
        }

        val initialRoute = remember {
            if (state.settings.serverUrl.isBlank() && state.agents.isEmpty()) {
                ScreenRoute.Connect
            } else {
                ScreenRoute.Home
            }
        }
        val backStack = remember { mutableStateListOf<ScreenRoute>(initialRoute) }
        var activeHomeFilter by remember { mutableStateOf(HomeFilter.ALL) }
        val homeListStates = remember {
            HomeFilter.entries.associateWith { LazyListState() }
        }

        fun pushRoute(target: ScreenRoute) {
            if (backStack.lastOrNull() != target) {
                backStack.add(target)
            }
        }

        fun popRoute() {
            if (backStack.size > 1) {
                backStack.removeAt(backStack.lastIndex)
            }
        }

        LaunchedEffect(
            state.isHydrated,
            state.settings.pinnedKeys,
            state.agents,
            state.groups,
            state.projects,
        ) {
            if (!state.isHydrated) return@LaunchedEffect
            val shortcutItems = state.buildHomeItems()
            withContext(Dispatchers.Default) {
                DoomieShortcuts.syncDynamicShortcuts(
                    context = context,
                    items = shortcutItems,
                )
            }
        }

        LaunchedEffect(deepLinkTarget, state.isHydrated) {
            if (!state.isHydrated) return@LaunchedEffect
            when (val target = deepLinkTarget) {
                is DeepLinkTarget.NewChat -> {
                    val agentId = target.agentId ?: state.defaultTalkAgent.id
                    repository.openAgentSession(agentId)
                    val sessionKey = PinnedEntry.keyFor(HomeItemKind.AGENT, agentId)
                    repository.createNewSession(sessionKey)
                    if (backStack.isEmpty()) backStack.add(ScreenRoute.Home)
                    pushRoute(ScreenRoute.Chat(sessionKey))
                    onConsumeDeepLink()
                }
                is DeepLinkTarget.Project -> {
                    repository.openProject(target.projectId)
                    if (backStack.isEmpty()) backStack.add(ScreenRoute.Home)
                    pushRoute(ScreenRoute.Project(target.projectId))
                    onConsumeDeepLink()
                }
                is DeepLinkTarget.Chat -> {
                    val resolvedKey = target.sessionKey?.let { raw ->
                        state.sessions.entries.firstOrNull { it.key == raw || it.value.id == raw }?.key
                            ?: when {
                                raw.startsWith("group:") -> {
                                    val groupId = raw.removePrefix("group:")
                                    if (groupId.isNotBlank()) {
                                        repository.openGroupSession(groupId)
                                        raw
                                    } else {
                                        null
                                    }
                                }
                                raw.startsWith("agent:") -> {
                                    val agentId = raw.removePrefix("agent:")
                                    if (agentId.isNotBlank()) {
                                        repository.openAgentSession(agentId)
                                        raw
                                    } else {
                                        null
                                    }
                                }
                                else -> null
                            }
                    } ?: target.agentId?.takeIf { it.isNotBlank() }?.let { agentId ->
                        repository.openAgentSession(agentId)
                        PinnedEntry.keyFor(HomeItemKind.AGENT, agentId)
                    }
                    if (resolvedKey != null) {
                        if (backStack.isEmpty()) backStack.add(ScreenRoute.Home)
                        pushRoute(ScreenRoute.Chat(resolvedKey))
                    } else {
                        repository.refreshCatalog()
                    }
                    onConsumeDeepLink()
                }
                null -> Unit
            }
        }

        val backSwipeAnim = remember { Animatable(0f) }
        var poppedViaPredictiveBack by remember { mutableStateOf(false) }
        var lastBackStackSize by remember { mutableIntStateOf(backStack.size) }

        PredictiveBackHandler(enabled = backStack.size > 1) { progress ->
            var committed = false
            try {
                progress.collect { event ->
                    backSwipeAnim.snapTo(event.progress)
                }
                if (backStack.size > 1) {
                    committed = true
                    poppedViaPredictiveBack = true
                    backStack.removeAt(backStack.lastIndex)
                }
            } finally {
                if (committed) {
                    backSwipeAnim.snapTo(0f)
                } else {
                    backSwipeAnim.animateTo(
                        0f,
                        spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium),
                    )
                }
            }
        }

        val currentRoute = backStack.lastOrNull() ?: ScreenRoute.Home
        val reducedMotion = LocalReducedMotion.current
        val isPop = backStack.size < lastBackStackSize
        val skipDoublePopAnim = poppedViaPredictiveBack

        LaunchedEffect(currentRoute) {
            val activeKey = (currentRoute as? ScreenRoute.Chat)?.sessionKey
            repository.setActiveChatSessionKey(activeKey)
        }

        SideEffect {
            lastBackStackSize = backStack.size
            if (poppedViaPredictiveBack) {
                poppedViaPredictiveBack = false
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bg),
        ) {
            SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = currentRoute,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = backSwipeAnim.value
                        if (p > 0f) {
                            translationX = p * size.width * 0.12f
                            val scale = 1f - (p * 0.04f)
                            scaleX = scale
                            scaleY = scale
                        }
                    },
                transitionSpec = {
                    val easing = MintMotion.SheetEasing
                    when {
                        skipDoublePopAnim -> {
                            fadeIn(tween(60)) togetherWith fadeOut(tween(60))
                        }
                        reducedMotion -> {
                            fadeIn(tween(150)) togetherWith fadeOut(tween(150))
                        }
                        isPop -> {
                            (scaleIn(tween(300, easing = easing), initialScale = 0.96f) +
                                slideInHorizontally(tween(300, easing = easing)) { -it / 10 } +
                                fadeIn(tween(220))) togetherWith
                                (slideOutHorizontally(tween(300, easing = easing)) { it / 3 } + fadeOut(tween(180)))
                        }
                        else -> {
                            (slideInHorizontally(tween(320, easing = easing)) { it / 3 } + fadeIn(tween(220))) togetherWith
                                (scaleOut(tween(320, easing = easing), targetScale = 0.96f) +
                                    slideOutHorizontally(tween(320, easing = easing)) { -it / 10 } +
                                    fadeOut(tween(200)))
                        }
                    }
                },
                label = "hermesRouteTransition",
            ) { route ->
                CompositionLocalProvider(
                    LocalSharedTransitionScope provides this@SharedTransitionLayout,
                    LocalAnimatedVisibilityScope provides this@AnimatedContent,
                ) {
                when (route) {
                    ScreenRoute.Connect -> {
                        ConnectScreen(
                            settings = state.settings,
                            connectionState = state.connectionState,
                            connectionTestStatus = state.connectionTestStatus,
                            authProviders = state.authProviders,
                            isConnectingFlow = state.isConnectingFlow,
                            connectSteps = state.connectSteps,
                            connectorAvailable = state.connectorAvailable,
                            canNavigateBack = backStack.size > 1,
                            agents = state.agents,
                            initialAuthServerUrl = pendingQrAuthUrl,
                            onConsumeInitialAuthUrl = { pendingQrAuthUrl = null },
                            onBack = ::popRoute,
                            onOpenQrScanner = { pushRoute(ScreenRoute.QrScanner) },
                            onInspectServer = repository::inspectServer,
                            onConnectWithToken = repository::connectWithToken,
                            onConnectWithPassword = repository::connectWithPassword,
                            onStartPkceSignIn = { url, provider ->
                                repository.startPkceSignIn(context, url, provider)
                            },
                            onCancelConnect = repository::cancelPkceSignIn,
                            onTogglePrivateNotifications = { enabled ->
                                repository.togglePrivateNotifications(enabled)
                            },
                            onSetThemeMode = repository::setThemeMode,
                            onSetNotificationScope = repository::setNotificationScope,
                            onDisconnect = {
                                repository.disconnectServer()
                                backStack.clear()
                                backStack.add(ScreenRoute.Connect)
                            },
                            onSeeChats = {
                                repository.clearConnectProgress()
                                backStack.clear()
                                backStack.add(ScreenRoute.Home)
                            },
                        )
                    }

                    ScreenRoute.Home -> {
                        val homeItems = remember(
                            state.agents,
                            state.groups,
                            state.projects,
                            state.projectKanban,
                            state.sessions,
                            state.settings.pinnedKeys,
                            state.settings.notificationScope,
                            state.settings.notifiedAgentIds,
                            state.settings.sessionDrafts,
                            state.settings.showKanban,
                        ) {
                            state.buildHomeItems()
                        }
                        val canPinShortcuts = remember(context) {
                            DoomieShortcuts.isPinShortcutSupported(context)
                        }
                        val universalSearchActions = remember(
                            state.settings,
                            state.connectionState,
                            state.availableUpdate,
                        ) {
                            if (!state.settings.universalSearchEnabled) {
                                emptyList()
                            } else {
                                val s = state.settings
                                val themeLabel = when (s.themeMode) {
                                    dev.hermes.android.core.model.ThemeMode.SYSTEM -> "Auto"
                                    dev.hermes.android.core.model.ThemeMode.DARK -> "Dark"
                                    dev.hermes.android.core.model.ThemeMode.LIGHT -> "Light"
                                }
                                listOf(
                                    UniversalSearchAction(
                                        id = "appearance",
                                        title = "Appearance",
                                        subtitle = "Tap to cycle Auto / Dark / Light",
                                        keywords = "theme dark light auto appearance tema oscuro claro modo",
                                        badge = themeLabel,
                                        dismissOnInvoke = false,
                                        onInvoke = {
                                            val next = when (s.themeMode) {
                                                dev.hermes.android.core.model.ThemeMode.SYSTEM -> dev.hermes.android.core.model.ThemeMode.DARK
                                                dev.hermes.android.core.model.ThemeMode.DARK -> dev.hermes.android.core.model.ThemeMode.LIGHT
                                                dev.hermes.android.core.model.ThemeMode.LIGHT -> dev.hermes.android.core.model.ThemeMode.SYSTEM
                                            }
                                            repository.setThemeMode(next)
                                        },
                                    ),
                                    UniversalSearchAction(
                                        id = "notifications_toggle",
                                        title = "Private notifications",
                                        subtitle = if (s.privateNotificationsEnabled) "Enabled · Tap to mute" else "Muted · Tap to enable",
                                        keywords = "notifications alerts mute notificaciones alertas silencio",
                                        isToggle = true,
                                        checked = s.privateNotificationsEnabled,
                                        dismissOnInvoke = false,
                                        onInvoke = { repository.togglePrivateNotifications(!s.privateNotificationsEnabled) },
                                    ),
                                    UniversalSearchAction(
                                        id = "notifications_sync",
                                        title = "Notifications & sync",
                                        subtitle = "Agent filters, Quiet or Live background sync",
                                        keywords = "notifications sync quiet live background agents notificaciones sincronizar",
                                        onInvoke = { pushRoute(ScreenRoute.Settings(SettingsSection.NOTIFICATIONS)) },
                                    ),
                                    UniversalSearchAction(
                                        id = "voice_stt",
                                        title = "Voice & Parakeet v3",
                                        subtitle = if (s.sttEngineMode == dev.hermes.android.core.model.SttEngineMode.ON_DEVICE_PARAKEET) {
                                            "On-device Parakeet v3"
                                        } else {
                                            "Hermes server transcription"
                                        },
                                        keywords = "voice speech stt parakeet offline audio transcripcion voz microfono",
                                        onInvoke = { pushRoute(ScreenRoute.Settings(SettingsSection.VOICE)) },
                                    ),
                                    UniversalSearchAction(
                                        id = "universal_search",
                                        title = "Universal search",
                                        subtitle = "Include settings & actions in Search",
                                        keywords = "universal search spotlight buscar configuracion ajustes",
                                        isToggle = true,
                                        checked = s.universalSearchEnabled,
                                        dismissOnInvoke = false,
                                        onInvoke = { repository.setUniversalSearchEnabled(!s.universalSearchEnabled) },
                                    ),
                                    UniversalSearchAction(
                                        id = "module_groups",
                                        title = "Group chats module",
                                        subtitle = "Show Groups tab and multi-agent rooms",
                                        keywords = "groups group chats workspace grupos salas",
                                        isToggle = true,
                                        checked = s.showGroups,
                                        dismissOnInvoke = false,
                                        onInvoke = { repository.setShowGroups(!s.showGroups) },
                                    ),
                                    UniversalSearchAction(
                                        id = "module_projects",
                                        title = "Projects module",
                                        subtitle = "Show Projects tab and workspace chats",
                                        keywords = "projects workspace proyectos",
                                        isToggle = true,
                                        checked = s.showProjects,
                                        dismissOnInvoke = false,
                                        onInvoke = { repository.setShowProjects(!s.showProjects) },
                                    ),
                                    UniversalSearchAction(
                                        id = "module_kanban",
                                        title = "Kanban boards",
                                        subtitle = "Show Board view inside projects",
                                        keywords = "kanban board tablero tareas projects",
                                        isToggle = true,
                                        checked = s.showKanban,
                                        dismissOnInvoke = false,
                                        onInvoke = { repository.setShowKanban(!s.showKanban) },
                                    ),
                                    UniversalSearchAction(
                                        id = "module_routines",
                                        title = "Routines module",
                                        subtitle = "Show Routines tab and scheduled jobs",
                                        keywords = "routines cron schedule rutinas programadas",
                                        isToggle = true,
                                        checked = s.showRoutines,
                                        dismissOnInvoke = false,
                                        onInvoke = { repository.setShowRoutines(!s.showRoutines) },
                                    ),
                                    UniversalSearchAction(
                                        id = "module_agent_tags",
                                        title = "Agent technical tags",
                                        subtitle = "Show @id, model and skill count in profiles",
                                        keywords = "agent technical tags model skills etiquetas modelo",
                                        isToggle = true,
                                        checked = s.showAgentTechnicalTags,
                                        dismissOnInvoke = false,
                                        onInvoke = { repository.setShowAgentTechnicalTags(!s.showAgentTechnicalTags) },
                                    ),
                                    UniversalSearchAction(
                                        id = "phone_capabilities",
                                        title = "Phone capabilities",
                                        subtitle = "${s.enabledCapabilities.size} of 4 active · Alarms, timers, reminders, calendar",
                                        keywords = "phone capabilities alarms timers reminders calendar alarmas temporizador calendario",
                                        onInvoke = { pushRoute(ScreenRoute.Settings(SettingsSection.CAPABILITIES)) },
                                    ),
                                    UniversalSearchAction(
                                        id = "connection",
                                        title = "Server connection",
                                        subtitle = s.serverUrl.ifBlank { "Pair a Hermes server" },
                                        keywords = "server connection connect qr host disconnect servidor conectar",
                                        onInvoke = { pushRoute(ScreenRoute.Connect) },
                                    ),
                                    UniversalSearchAction(
                                        id = "updates",
                                        title = if (state.availableUpdate != null) "Install update ${state.availableUpdate!!.versionTag}" else "Check for updates",
                                        subtitle = "Doomie v${dev.hermes.android.BuildConfig.VERSION_NAME}",
                                        keywords = "update version changelog upgrade actualizar",
                                        onInvoke = {
                                            if (state.availableUpdate != null) {
                                                showUpdateSheet = true
                                            } else {
                                                repository.checkForUpdates(force = true)
                                                pushRoute(ScreenRoute.Settings())
                                            }
                                        },
                                    ),
                                    UniversalSearchAction(
                                        id = "open_settings",
                                        title = "Open Settings",
                                        subtitle = "Connection, appearance, voice, workspace",
                                        keywords = "settings preferences configuracion ajustes",
                                        onInvoke = { pushRoute(ScreenRoute.Settings()) },
                                    ),
                                )
                            }
                        }
                        HomeScreen(
                            items = homeItems,
                            agents = state.agents,
                            routines = state.routines,
                            isLoadingRoutines = state.isLoadingRoutines,
                            availableUpdate = state.availableUpdate,
                            isOfflineBannerVisible = state.isOfflineBannerVisible,
                            canPinShortcuts = canPinShortcuts,
                            showGroups = state.settings.showGroups,
                            showProjects = state.settings.showProjects,
                            showRoutines = state.settings.showRoutines,
                            universalSearchEnabled = state.settings.universalSearchEnabled,
                            universalSearchActions = universalSearchActions,
                            initialFilter = activeHomeFilter,
                            onFilterChanged = { activeHomeFilter = it },
                            listStates = homeListStates,
                            onOpenItem = { item ->
                                if (item.kind == HomeItemKind.PROJECT) {
                                    repository.openProject(item.targetId)
                                    pushRoute(ScreenRoute.Project(item.targetId))
                                } else {
                                    repository.getOrCreateSession(item)
                                    pushRoute(ScreenRoute.Chat(item.key))
                                }
                            },
                            onOpenRoutine = { routine ->
                                pushRoute(ScreenRoute.RoutineDetail(routine.id))
                            },
                            onRefreshRoutines = repository::refreshRoutines,
                            onRunRoutine = repository::runRoutineNow,
                            onTogglePauseRoutine = repository::toggleRoutinePaused,
                            onDeleteRoutine = repository::deleteRoutine,
                            onCreateRoutine = repository::createRoutine,
                            onTogglePin = repository::togglePin,
                            onMarkAsRead = repository::markAsRead,
                            onToggleAgentMute = repository::toggleAgentNotification,
                            onRefreshCatalog = repository::refreshCatalog,
                            onPinToHomeScreen = { item ->
                                DoomieShortcuts.requestPinHomeItemShortcut(context, item)
                            },
                            onCreateGroup = repository::createGroup,
                            onCreateProject = repository::createProject,
                            onCreateAgent = repository::createAgentProfile,
                            onOpenSettings = { pushRoute(ScreenRoute.Settings()) },
                            onOpenUpdateSheet = { showUpdateSheet = true },
                        )
                    }

                    is ScreenRoute.Project -> {
                        val project = state.projects.firstOrNull { it.id == route.projectId }
                        if (project == null) {
                            LaunchedEffect(route.projectId) {
                                popRoute()
                            }
                        } else {
                            ProjectScreen(
                                project = project,
                                sessions = state.projectSessions[project.id].orEmpty(),
                                agents = state.agents,
                                kanbanState = state.projectKanban[project.id]
                                    ?: dev.hermes.android.core.model.ProjectKanbanState(boardSlug = project.boardSlug.orEmpty()),
                                showKanban = state.settings.showKanban,
                                onBack = ::popRoute,
                                onOpenSession = { summary ->
                                    repository.openProjectSession(project.id, summary)
                                    val key = HermesRepository.projectSessionKey(project.id, summary.id)
                                    pushRoute(ScreenRoute.Chat(key))
                                },
                                onNewChat = {
                                    val defaultAgent = state.defaultTalkAgent
                                    val newSummary = dev.hermes.android.core.model.ProjectSessionSummary(
                                        id = "project-${project.id}-${System.currentTimeMillis()}",
                                        title = project.label,
                                        agentProfileId = defaultAgent.id,
                                        preview = "",
                                        lastActiveLabel = "now",
                                    )
                                    repository.openProjectSession(project.id, newSummary)
                                    val key = HermesRepository.projectSessionKey(project.id, newSummary.id)
                                    repository.createNewSession(key)
                                    pushRoute(ScreenRoute.Chat(key))
                                },
                                onRefreshKanban = { repository.refreshProjectKanban(project.id) },
                                onCreateKanbanBoard = { repository.createProjectKanbanBoard(project.id) },
                                onOpenTask = { task ->
                                    pushRoute(ScreenRoute.KanbanTaskDetail(project.id, task.id))
                                },
                                onCreateTask = { title, desc, stage, assignee, branch, priority ->
                                    repository.createKanbanTask(
                                        projectId = project.id,
                                        title = title,
                                        description = desc,
                                        stage = stage,
                                        assignee = assignee,
                                        branch = branch,
                                        priority = priority,
                                    )
                                },
                                onDispatchKanban = { repository.dispatchProjectKanban(project.id) },
                                onUpdateProject = { name, desc ->
                                    repository.updateProject(project.id, name, desc)
                                },
                                onOpenSettings = { pushRoute(ScreenRoute.Settings()) },
                            )
                        }
                    }

                    is ScreenRoute.RoutineDetail -> {
                        val routine = state.routines.firstOrNull { it.id == route.routineId }
                        if (routine == null) {
                            LaunchedEffect(route.routineId) {
                                popRoute()
                            }
                        } else {
                            RoutineDetailScreen(
                                routine = routine,
                                agents = state.agents,
                                onBack = ::popRoute,
                                onLoadRuns = { repository.loadRoutineRuns(routine.id) },
                                onRunNow = { repository.runRoutineNow(routine.id) },
                                onTogglePause = { repository.toggleRoutinePaused(routine.id) },
                                onUpdateRoutine = { name, schedule, prompt, deliver ->
                                    repository.updateRoutine(routine.id, name, schedule, prompt, deliver)
                                },
                                onDeleteRoutine = { repository.deleteRoutine(routine.id) },
                                onOpenRunSession = { sid ->
                                    val key = repository.openRoutineRunSession(routine, sid)
                                    pushRoute(ScreenRoute.Chat(key))
                                },
                            )
                        }
                    }

                    is ScreenRoute.KanbanTaskDetail -> {
                        val project = state.projects.firstOrNull { it.id == route.projectId }
                        val task = state.projectKanban[route.projectId]?.tasks?.firstOrNull { it.id == route.taskId }
                        if (project == null || task == null) {
                            LaunchedEffect(route.projectId, route.taskId) {
                                popRoute()
                            }
                        } else {
                            KanbanTaskDetailScreen(
                                projectLabel = project.label,
                                task = task,
                                agents = state.agents,
                                fallbackAccentHex = project.accentHex,
                                onBack = ::popRoute,
                                onMoveStage = { targetStage ->
                                    repository.moveKanbanTask(project.id, task.id, targetStage)
                                },
                                onOpenWorkerSession = task.sessionId?.takeIf { it.isNotBlank() }?.let {
                                    {
                                        val key = repository.openKanbanTaskSession(project.id, task)
                                        if (key != null) {
                                            pushRoute(ScreenRoute.Chat(key))
                                        }
                                    }
                                },
                                onDeleteTask = {
                                    repository.deleteKanbanTask(project.id, task.id)
                                },
                            )
                        }
                    }

                    is ScreenRoute.Chat -> {
                        val session = state.sessions[route.sessionKey]
                        if (session == null) {
                            LaunchedEffect(route.sessionKey) {
                                popRoute()
                            }
                        } else {
                            val serverMediaBridge = remember(route.sessionKey, session.id, session.agentProfileId) {
                                ServerMediaBridge(
                                    fetchText = { path, forceRefresh ->
                                        repository.fetchServerFileText(
                                            path = path,
                                            profile = session.agentProfileId,
                                            sessionId = session.id,
                                            forceRefresh = forceRefresh,
                                        )
                                    },
                                    fetchBytes = { path, forceRefresh ->
                                        repository.fetchServerFileBytes(
                                            path = path,
                                            profile = session.agentProfileId,
                                            sessionId = session.id,
                                            forceRefresh = forceRefresh,
                                        )
                                    },
                                    onWidgetPrompt = { prompt ->
                                        repository.sendMessage(route.sessionKey, prompt)
                                    },
                                )
                            }
                            CompositionLocalProvider(LocalServerMediaBridge provides serverMediaBridge) {
                            ChatScreen(
                                session = session,
                                allAgents = state.agents,
                                onBack = ::popRoute,
                                onNewSession = {
                                    repository.createNewSession(route.sessionKey)
                                },
                                onSendMessage = { text, mentions ->
                                    repository.sendMessage(route.sessionKey, text, mentions)
                                },
                                onSteer = { text ->
                                    repository.steerSession(route.sessionKey, text)
                                },
                                onStop = {
                                    repository.stopStreaming(route.sessionKey)
                                },
                                onRespondApproval = { choice ->
                                    repository.respondApproval(route.sessionKey, choice)
                                },
                                onLockClarifyAnswer = { reqId, qId, ans ->
                                    repository.lockClarifyAnswer(route.sessionKey, reqId, qId, ans)
                                },
                                onRespondClarify = { reqId, answers ->
                                    repository.respondClarify(route.sessionKey, reqId, answers)
                                },
                                onRespondSensitivePrompt = { reqId, value, cancelled ->
                                    repository.respondSensitivePrompt(route.sessionKey, reqId, value, cancelled)
                                },
                                onStageImage = { name, mime, bytes, previewUri ->
                                    repository.stageImageAttachment(route.sessionKey, name, mime, bytes, previewUri)
                                },
                                onStageFile = { name, mime, bytes, previewUri ->
                                    repository.stageFileAttachment(route.sessionKey, name, mime, bytes, previewUri)
                                },
                                onRemoveStagedAttachment = { attId ->
                                    repository.removeStagedAttachment(route.sessionKey, attId)
                                },
                                onRenameGroup = repository::renameGroup,
                                onUpdateGroupMembers = repository::updateGroupMembers,
                                onStopGroup = repository::stopGroup,
                                onContinueGroup = repository::continueGroup,
                                onRetryGroup = repository::retryGroup,
                                profileDetails = state.profileDetails[session.agentProfileId],
                                isSavingProfile = state.isSavingProfile,
                                onLoadProfileDetails = repository::loadAgentProfileDetails,
                                onUpdateAgentProfile = repository::updateAgentProfile,
                                onUploadAgentAvatar = { pid, dataUrl ->
                                    repository.updateAgentAvatar(pid, dataUrl = dataUrl, clear = false)
                                },
                                onClearAgentAvatar = { pid ->
                                    repository.updateAgentAvatar(pid, dataUrl = null, clear = true)
                                },
                                voiceState = state.voiceState,
                                onStartDictation = {
                                    repository.startChatDictation(session.agentProfileId)
                                },
                                onFinishDictation = { onTranscript ->
                                    repository.finishChatDictation(onTranscript)
                                },
                                onSendVoiceNote = {
                                    repository.sendVoiceNote(route.sessionKey)
                                },
                                onCancelDictation = repository::cancelChatDictation,
                                voicePlaybackState = voicePlaybackState,
                                onToggleVoiceNotePlay = voiceNotePlayer::togglePlay,
                                onSeekVoiceNote = voiceNotePlayer::seekToFraction,
                                onCycleVoiceNoteSpeed = voiceNotePlayer::cycleSpeed,
                                initialDraft = state.settings.sessionDrafts[route.sessionKey].orEmpty(),
                                onDraftChanged = { text ->
                                    repository.saveDraft(route.sessionKey, text)
                                },
                                savedScrollPosition = remember(route.sessionKey) {
                                    repository.getChatScrollPosition(route.sessionKey)
                                },
                                onSaveScrollPosition = { index, offset ->
                                    repository.saveChatScrollPosition(route.sessionKey, index, offset)
                                },
                                isReconnecting = state.connectionState is ConnectionState.Connecting,
                                agentSessions = state.agentSessions[session.agentProfileId].orEmpty(),
                                isLoadingAgentSessions = state.isLoadingAgentSessions,
                                onLoadAgentSessions = {
                                    repository.loadAgentSessions(session.agentProfileId)
                                },
                                onSelectAgentSession = { summary ->
                                    repository.openAgentHistoricalSession(session.agentProfileId, summary)
                                },
                                showAgentTechnicalTags = state.settings.showAgentTechnicalTags,
                            )
                            }
                        }
                    }

                    is ScreenRoute.Settings -> {
                        SettingsConnectScreen(
                            settings = state.settings,
                            connectionState = state.connectionState,
                            availableUpdate = state.availableUpdate,
                            updateStatusMessage = state.updateStatusMessage,
                            agents = state.agents,
                            defaultAgentId = state.defaultTalkAgent.id,
                            initialSection = route.initialSection,
                            onBack = ::popRoute,
                            onOpenConnect = { pushRoute(ScreenRoute.Connect) },
                            onOpenQrScanner = { pushRoute(ScreenRoute.QrScanner) },
                            onDisconnect = {
                                repository.disconnectServer()
                                backStack.clear()
                                backStack.add(ScreenRoute.Connect)
                            },
                            onTogglePrivateNotifications = { enabled ->
                                repository.togglePrivateNotifications(enabled)
                            },
                            onSetNotificationScope = repository::setNotificationScope,
                            onToggleAgentNotification = repository::toggleAgentNotification,
                            onSetBackgroundSyncMode = repository::setBackgroundSyncMode,
                            hasUnifiedPushDistributor = remember(context) {
                                repository.hasUnifiedPushDistributor()
                            },
                            onSavePushRelayAndEnable = repository::savePushRelayAndEnable,
                            onSetCapabilityEnabled = repository::setCapabilityEnabled,
                            parakeetModelState = state.parakeetModelState,
                            onSetSttEngineMode = repository::setSttEngineMode,
                            onDownloadParakeetModel = repository::downloadParakeetModel,
                            onCancelParakeetDownload = repository::cancelParakeetDownload,
                            onDeleteParakeetModel = repository::deleteParakeetModel,
                            onSetThemeMode = repository::setThemeMode,
                            onSetShowGroups = repository::setShowGroups,
                            onSetShowProjects = repository::setShowProjects,
                            onSetShowKanban = repository::setShowKanban,
                            onSetShowRoutines = repository::setShowRoutines,
                            onSetShowAgentTechnicalTags = repository::setShowAgentTechnicalTags,
                            onSetUniversalSearchEnabled = repository::setUniversalSearchEnabled,
                            onCheckUpdates = { repository.checkForUpdates(force = true) },
                            onOpenUpdateSheet = { showUpdateSheet = true },
                        )
                    }

                    ScreenRoute.QrScanner -> {
                        QrScannerScreen(
                            onCancel = ::popRoute,
                            onQrPaired = { payload ->
                                if (backStack.size > 1) {
                                    backStack.removeAt(backStack.lastIndex)
                                }
                                if (backStack.lastOrNull() != ScreenRoute.Connect) {
                                    backStack.add(ScreenRoute.Connect)
                                }
                                val token = payload.bearerToken
                                if (!token.isNullOrBlank()) {
                                    repository.connectWithToken(payload.serverUrl, token)
                                } else {
                                    pendingQrAuthUrl = payload.serverUrl
                                }
                            },
                        )
                    }
                }
                }
            }
            }

            // Floating Tinta Toast pill (smooth enter/exit + IME-aware)
            val toast = state.toastMessage
            var renderedToast by remember { mutableStateOf("") }
            if (!toast.isNullOrBlank()) {
                renderedToast = toast
            }
            LaunchedEffect(toast) {
                if (!toast.isNullOrBlank()) {
                    delay(2500)
                    repository.clearToast()
                }
            }
            AnimatedVisibility(
                visible = !toast.isNullOrBlank(),
                enter = fadeIn(tween(160)) + slideInVertically(tween(200)) { it / 2 },
                exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 24.dp, vertical = 92.dp),
            ) {
                val isError = isErrorToast(renderedToast)
                val containerColor = if (isError) colors.surfaceElevated else colors.primary
                val contentColor = if (isError) colors.ink else colors.onPrimary
                val iconTint = if (isError) colors.amber else colors.onPrimary
                Surface(
                    shape = CircleShape,
                    color = containerColor,
                    contentColor = contentColor,
                    shadowElevation = 6.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (isError) Icons.Rounded.ErrorOutline else Icons.Rounded.Check,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = renderedToast,
                            style = MaterialTheme.typography.labelLarge,
                            color = contentColor,
                        )
                    }
                }
            }

            val release = state.availableUpdate
            if (showUpdateSheet && release != null) {
                UpdateBottomSheet(
                    release = release,
                    downloadState = state.updateDownloadState,
                    onDismiss = {
                        showUpdateSheet = false
                        repository.resetUpdateDownloadState()
                    },
                    onDownload = { repository.downloadUpdate(release) },
                )
            }
        }
    }
}

private val ERROR_TOAST_KEYWORDS = listOf(
    "failed",
    "error",
    "invalid",
    "unable",
    "could not",
    "couldn't",
    "can't",
    "cannot",
    "denied",
    "timeout",
    "timed out",
    "unauthorized",
    "forbidden",
    "not found",
    "no speech",
    "must start",
    "connect to",
    "connect a",
    "enter a valid",
)

private fun isErrorToast(message: String): Boolean {
    val lower = message.lowercase()
    return ERROR_TOAST_KEYWORDS.any { keyword -> lower.contains(keyword) }
}
