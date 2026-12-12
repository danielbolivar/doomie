package dev.hermes.android.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.hermes.android.DeepLinkTarget
import dev.hermes.android.audio.ParakeetModelState
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.PinnedEntry
import dev.hermes.android.data.HermesRepository
import dev.hermes.android.shortcuts.DoomieShortcuts
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.components.UpdateBottomSheet
import dev.hermes.android.ui.connect.ConnectScreen
import dev.hermes.android.ui.home.HomeScreen
import dev.hermes.android.ui.project.ProjectScreen
import dev.hermes.android.ui.settings.QrScannerScreen
import dev.hermes.android.ui.settings.SettingsConnectScreen
import dev.hermes.android.ui.theme.LocalReducedMotion
import dev.hermes.android.ui.theme.MidnightMintTheme
import dev.hermes.android.ui.theme.MintMotion
import dev.hermes.android.ui.theme.Tinta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

sealed interface ScreenRoute {
    data object Connect : ScreenRoute
    data object Home : ScreenRoute
    data class Project(val projectId: String) : ScreenRoute
    data class Chat(val sessionKey: String) : ScreenRoute
    data object Settings : ScreenRoute
    data object QrScanner : ScreenRoute
}

@Composable
fun HermesApp(
    repository: HermesRepository,
    deepLinkTarget: DeepLinkTarget? = null,
    onConsumeDeepLink: () -> Unit = {},
) {
    val state by repository.state.collectAsState()
    val context = LocalContext.current
    var showUpdateSheet by remember { mutableStateOf(false) }
    var pendingQrAuthUrl by remember { mutableStateOf<String?>(null) }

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

        var backSwipeProgress by remember { mutableFloatStateOf(0f) }
        var poppedViaPredictiveBack by remember { mutableStateOf(false) }
        var lastBackStackSize by remember { mutableIntStateOf(backStack.size) }

        PredictiveBackHandler(enabled = backStack.size > 1) { progress ->
            try {
                progress.collect { event ->
                    backSwipeProgress = event.progress
                }
                if (backStack.size > 1) {
                    poppedViaPredictiveBack = true
                    backStack.removeAt(backStack.lastIndex)
                }
            } finally {
                backSwipeProgress = 0f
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
            AnimatedContent(
                targetState = currentRoute,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (backSwipeProgress > 0f) {
                            translationX = backSwipeProgress * size.width * 0.12f
                            val scale = 1f - (backSwipeProgress * 0.04f)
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
                            (slideInHorizontally(tween(320, easing = easing)) { -it / 5 } + fadeIn(tween(220))) togetherWith
                                (slideOutHorizontally(tween(320, easing = easing)) { it / 4 } + fadeOut(tween(200)))
                        }
                        else -> {
                            (slideInHorizontally(tween(320, easing = easing)) { it / 4 } + fadeIn(tween(220))) togetherWith
                                (slideOutHorizontally(tween(320, easing = easing)) { -it / 5 } + fadeOut(tween(200)))
                        }
                    }
                },
                label = "hermesRouteTransition",
            ) { route ->
                when (route) {
                    ScreenRoute.Connect -> {
                        ConnectScreen(
                            settings = state.settings,
                            connectionState = state.connectionState,
                            connectionTestStatus = state.connectionTestStatus,
                            discoveredServers = state.discoveredServers,
                            authProviders = state.authProviders,
                            isConnectingFlow = state.isConnectingFlow,
                            connectSteps = state.connectSteps,
                            connectorAvailable = state.connectorAvailable,
                            canNavigateBack = backStack.size > 1,
                            initialAuthServerUrl = pendingQrAuthUrl,
                            onConsumeInitialAuthUrl = { pendingQrAuthUrl = null },
                            onStartDiscovery = repository::startLanDiscovery,
                            onStopDiscovery = repository::stopLanDiscovery,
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
                            state.sessions,
                            state.settings.pinnedKeys,
                        ) {
                            state.buildHomeItems()
                        }
                        val canPinShortcuts = remember(context) {
                            DoomieShortcuts.isPinShortcutSupported(context)
                        }
                        HomeScreen(
                            items = homeItems,
                            agents = state.agents,
                            availableUpdate = state.availableUpdate,
                            isOfflineBannerVisible = state.isOfflineBannerVisible,
                            canPinShortcuts = canPinShortcuts,
                            onOpenItem = { item ->
                                if (item.kind == HomeItemKind.PROJECT) {
                                    repository.openProject(item.targetId)
                                    pushRoute(ScreenRoute.Project(item.targetId))
                                } else {
                                    repository.getOrCreateSession(item)
                                    pushRoute(ScreenRoute.Chat(item.key))
                                }
                            },
                            onTogglePin = repository::togglePin,
                            onMarkAsRead = repository::markAsRead,
                            onPinToHomeScreen = { item ->
                                DoomieShortcuts.requestPinHomeItemShortcut(context, item)
                            },
                            onCreateGroup = repository::createGroup,
                            onCreateProject = repository::createProject,
                            onCreateAgent = repository::createAgentProfile,
                            onOpenSettings = { pushRoute(ScreenRoute.Settings) },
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
                                onBack = ::popRoute,
                                onOpenSession = { summary ->
                                    repository.openProjectSession(project.id, summary)
                                    val key = HermesRepository.projectSessionKey(project.id, summary.id)
                                    pushRoute(ScreenRoute.Chat(key))
                                },
                                onUpdateProject = { name, desc ->
                                    repository.updateProject(project.id, name, desc)
                                },
                                onOpenSettings = { pushRoute(ScreenRoute.Settings) },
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
                                onCancelDictation = repository::cancelChatDictation,
                                agentSessions = state.agentSessions[session.agentProfileId].orEmpty(),
                                isLoadingAgentSessions = state.isLoadingAgentSessions,
                                onLoadAgentSessions = {
                                    repository.loadAgentSessions(session.agentProfileId)
                                },
                                onSelectAgentSession = { summary ->
                                    repository.openAgentHistoricalSession(session.agentProfileId, summary)
                                },
                            )
                        }
                    }

                    ScreenRoute.Settings -> {
                        SettingsConnectScreen(
                            settings = state.settings,
                            connectionState = state.connectionState,
                            availableUpdate = state.availableUpdate,
                            updateStatusMessage = state.updateStatusMessage,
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

            // Floating Tinta Toast pill
            val toast = state.toastMessage
            if (!toast.isNullOrBlank()) {
                LaunchedEffect(toast) {
                    delay(2500)
                    repository.clearToast()
                }
                Surface(
                    shape = CircleShape,
                    color = colors.primary,
                    contentColor = colors.onPrimary,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 96.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = colors.onPrimary,
                            modifier = Modifier
                                .size(18.dp)
                                .padding(end = 4.dp),
                        )
                        Text(
                            text = toast,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onPrimary,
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
