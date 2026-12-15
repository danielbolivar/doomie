package dev.hermes.android.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hermes.android.DeepLinkTarget
import dev.hermes.android.PendingSharePayload
import dev.hermes.android.R
import dev.hermes.android.audio.VoiceNotePlayer
import dev.hermes.android.core.database.CachedMessageSearchHit
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.DEFAULT_BUDDY_VISOR_HEX
import dev.hermes.android.core.model.ChatAttachment
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.model.HomeFilter
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.KanbanStage
import dev.hermes.android.core.model.PinnedEntry
import dev.hermes.android.core.model.ProjectKanbanState
import dev.hermes.android.core.model.ProjectSessionSummary
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.core.model.TimeFormatMode
import dev.hermes.android.core.protocol.HermesQrParser
import dev.hermes.android.data.AppUiState
import dev.hermes.android.data.HermesRepository
import dev.hermes.android.shortcuts.DoomieShortcuts
import dev.hermes.android.toPendingSharePayloadOrNull
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.chat.StagedKanbanTask
import dev.hermes.android.ui.components.AgentAvatar
import dev.hermes.android.ui.components.GroupDuoBuddy
import dev.hermes.android.ui.components.LocalGlobalBuddyVisorColor
import dev.hermes.android.ui.components.LocalServerMediaBridge
import dev.hermes.android.ui.components.MidnightMintBuddy
import dev.hermes.android.ui.components.ProjectBuddyBadge
import dev.hermes.android.ui.components.ServerMediaBridge
import dev.hermes.android.ui.components.UpdateBottomSheet
import dev.hermes.android.ui.components.tintaMinTouchTarget
import dev.hermes.android.ui.connect.ConnectScreen
import dev.hermes.android.ui.home.HomeScreen
import dev.hermes.android.ui.home.UniversalSearchAction
import dev.hermes.android.ui.project.KanbanPickerScreen
import dev.hermes.android.ui.project.KanbanTaskDetailScreen
import dev.hermes.android.ui.project.ProjectScreen
import dev.hermes.android.ui.project.kanbanStageDotColor
import dev.hermes.android.ui.routines.RoutineDetailScreen
import dev.hermes.android.ui.routines.RoutineRunDetailScreen
import dev.hermes.android.ui.settings.ChangelogScreen
import dev.hermes.android.ui.settings.QrScannerScreen
import dev.hermes.android.ui.settings.SettingsConnectScreen
import dev.hermes.android.ui.settings.SettingsSection
import dev.hermes.android.ui.theme.LocalAnimatedVisibilityScope
import dev.hermes.android.ui.theme.LocalReducedMotion
import dev.hermes.android.ui.theme.LocalUse24HourClock
import dev.hermes.android.ui.theme.LocalSharedTransitionScope
import dev.hermes.android.ui.theme.MidnightMintTheme
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintMotion
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.Tinta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

sealed interface ScreenRoute {
    data object Connect : ScreenRoute
    data object Home : ScreenRoute
    data class Project(val projectId: String) : ScreenRoute
    data class RoutineDetail(val routineId: String) : ScreenRoute
    data class RoutineRunDetail(val routineId: String, val runId: String) : ScreenRoute
    data class KanbanTaskDetail(val projectId: String, val taskId: String) : ScreenRoute
    data class KanbanPicker(val returnSessionKey: String) : ScreenRoute
    data class Chat(
        val sessionKey: String,
        val focusMessageId: String? = null,
        val highlightQuery: String = "",
    ) : ScreenRoute
    data class Settings(val initialSection: SettingsSection = SettingsSection.ROOT) : ScreenRoute
    data object Changelog : ScreenRoute
    data object QrScanner : ScreenRoute
}

private fun encodeScreenRoute(route: ScreenRoute): String = when (route) {
    ScreenRoute.Connect -> "connect"
    ScreenRoute.Home -> "home"
    ScreenRoute.QrScanner -> "qr"
    is ScreenRoute.Project -> "project:${Uri.encode(route.projectId)}"
    is ScreenRoute.RoutineDetail -> "routine:${Uri.encode(route.routineId)}"
    is ScreenRoute.RoutineRunDetail -> "routine_run:${Uri.encode(route.routineId)}|${Uri.encode(route.runId)}"
    is ScreenRoute.KanbanTaskDetail -> "kanban:${Uri.encode(route.projectId)}|${Uri.encode(route.taskId)}"
    is ScreenRoute.KanbanPicker -> "kanban_picker:${Uri.encode(route.returnSessionKey)}"
    is ScreenRoute.Chat -> if (route.focusMessageId.isNullOrBlank() && route.highlightQuery.isBlank()) {
        "chat:${Uri.encode(route.sessionKey)}"
    } else {
        "chat:${Uri.encode(route.sessionKey)}|${Uri.encode(route.focusMessageId.orEmpty())}|${Uri.encode(route.highlightQuery)}"
    }
    is ScreenRoute.Settings -> "settings:${route.initialSection.name}"
    ScreenRoute.Changelog -> "changelog"
}

private fun decodeScreenRoute(encoded: String): ScreenRoute? = when {
    encoded == "connect" -> ScreenRoute.Connect
    encoded == "home" -> ScreenRoute.Home
    encoded == "qr" -> ScreenRoute.QrScanner
    encoded == "changelog" -> ScreenRoute.Changelog
    encoded.startsWith("project:") -> {
        val projectId = Uri.decode(encoded.removePrefix("project:"))
        projectId.takeIf { it.isNotEmpty() }?.let { ScreenRoute.Project(it) }
    }
    encoded.startsWith("routine:") -> {
        val routineId = Uri.decode(encoded.removePrefix("routine:"))
        routineId.takeIf { it.isNotEmpty() }?.let { ScreenRoute.RoutineDetail(it) }
    }
    encoded.startsWith("routine_run:") -> {
        val parts = encoded.removePrefix("routine_run:").split("|", limit = 2)
        if (parts.size == 2) {
            val routineId = Uri.decode(parts[0])
            val runId = Uri.decode(parts[1])
            if (routineId.isNotEmpty() && runId.isNotEmpty()) {
                ScreenRoute.RoutineRunDetail(routineId, runId)
            } else {
                null
            }
        } else {
            null
        }
    }
    encoded.startsWith("kanban_picker:") -> {
        val returnKey = Uri.decode(encoded.removePrefix("kanban_picker:"))
        returnKey.takeIf { it.isNotEmpty() }?.let { ScreenRoute.KanbanPicker(it) }
    }
    encoded.startsWith("kanban:") -> {
        val parts = encoded.removePrefix("kanban:").split("|", limit = 2)
        if (parts.size == 2) {
            val projectId = Uri.decode(parts[0])
            val taskId = Uri.decode(parts[1])
            if (projectId.isNotEmpty() && taskId.isNotEmpty()) {
                ScreenRoute.KanbanTaskDetail(projectId, taskId)
            } else {
                null
            }
        } else {
            null
        }
    }
    encoded.startsWith("chat:") -> {
        val parts = encoded.removePrefix("chat:").split("|", limit = 3)
        val sessionKey = Uri.decode(parts.getOrNull(0).orEmpty())
        val focusId = Uri.decode(parts.getOrNull(1).orEmpty()).ifBlank { null }
        val highlight = Uri.decode(parts.getOrNull(2).orEmpty())
        sessionKey.takeIf { it.isNotEmpty() }?.let {
            ScreenRoute.Chat(
                sessionKey = it,
                focusMessageId = focusId,
                highlightQuery = highlight,
            )
        }
    }
    encoded.startsWith("settings:") -> {
        val sectionName = encoded.removePrefix("settings:")
        val section = SettingsSection.entries.firstOrNull { it.name == sectionName }
            ?: SettingsSection.ROOT
        ScreenRoute.Settings(section)
    }
    else -> null
}

private data class ShareRecipient(
    val sessionKey: String,
    val title: String,
    val subtitle: String,
    val kind: HomeItemKind,
    val accentHex: Long,
    val buddyShape: BuddyShape,
    val avatarDataUrl: String? = null,
    val secondaryAccentHex: Long = 0xFFA78BFA,
    val secondaryBuddyShape: BuddyShape = BuddyShape.CIRCLE,
    val visorHex: Long = DEFAULT_BUDDY_VISOR_HEX,
    val secondaryVisorHex: Long = DEFAULT_BUDDY_VISOR_HEX,
    val projectId: String? = null,
    val projectSummary: ProjectSessionSummary? = null,
)

private data class StagedShareReadResult(
    val attachments: List<ChatAttachment>,
    val bytesMap: Map<String, ByteArray>,
)

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HermesApp(
    repository: HermesRepository,
    deepLinkTarget: DeepLinkTarget? = null,
    onConsumeDeepLink: () -> Unit = {},
) {
    val state by repository.state.collectAsState()
    val context = LocalContext.current
    val resources = LocalResources.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    var showUpdateSheet by rememberSaveable { mutableStateOf(false) }
    var pendingQrAuthUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingShare by remember { mutableStateOf<PendingSharePayload?>(null) }

    val voiceNotePlayer = remember(context) { VoiceNotePlayer(context) }
    val voicePlaybackState by voiceNotePlayer.state.collectAsState()
    DisposableEffect(voiceNotePlayer) {
        onDispose { voiceNotePlayer.release() }
    }

    var themeRevealSnapshot by remember { mutableStateOf<ImageBitmap?>(null) }
    var themeRevealOrigin by remember { mutableStateOf(Offset.Zero) }
    val themeRevealProgress = remember { Animatable(1f) }
    val themeCaptureLayer = rememberGraphicsLayer()

    CompositionLocalProvider(
        LocalGlobalBuddyVisorColor provides Color(state.settings.globalBuddyVisorHex),
        LocalUse24HourClock provides (state.settings.timeFormatMode == TimeFormatMode.TWENTY_FOUR_HOUR),
    ) {
    MidnightMintTheme(themeMode = state.settings.themeMode) {
        val colors = Tinta.colors
        val reducedMotionForTheme = LocalReducedMotion.current
        fun triggerThemeModeReveal(nextMode: ThemeMode, origin: Offset) {
            if (nextMode == state.settings.themeMode) return
            coroutineScope.launch {
                val captured = runCatching { themeCaptureLayer.toImageBitmap() }.getOrNull()
                if (captured != null) {
                    themeRevealSnapshot = captured
                    themeRevealOrigin = origin
                    themeRevealProgress.snapTo(0f)
                    repository.setThemeMode(nextMode)
                    themeRevealProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = if (reducedMotionForTheme) 160 else 480,
                            easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                        ),
                    )
                    themeRevealSnapshot = null
                } else {
                    repository.setThemeMode(nextMode)
                }
            }
        }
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
        val backStack = rememberSaveable(
            saver = listSaver<SnapshotStateList<ScreenRoute>, String>(
                save = { list -> list.map(::encodeScreenRoute) },
                restore = { saved ->
                    val decoded = saved.mapNotNull(::decodeScreenRoute)
                    mutableStateListOf<ScreenRoute>().apply {
                        addAll(decoded.ifEmpty { listOf(initialRoute) })
                    }
                },
            ),
        ) {
            mutableStateListOf(initialRoute)
        }

        var activeHomeFilterName by rememberSaveable { mutableStateOf(HomeFilter.ALL.name) }
        val activeHomeFilter = remember(activeHomeFilterName) {
            HomeFilter.entries.firstOrNull { it.name == activeHomeFilterName } ?: HomeFilter.ALL
        }
        val homeListStates = remember {
            HomeFilter.entries.associateWith { LazyListState() }
        }
        val projectSectionIsBoardByProjectId = remember { mutableStateMapOf<String, Boolean>() }
        val projectStageByProjectId = remember { mutableStateMapOf<String, KanbanStage>() }
        var pendingKanbanShareTask by remember { mutableStateOf<StagedKanbanTask?>(null) }

        var homeSearchQuery by rememberSaveable { mutableStateOf("") }
        var cachedMessageHits by remember { mutableStateOf<List<CachedMessageSearchHit>>(emptyList()) }
        LaunchedEffect(homeSearchQuery) {
            val trimmed = homeSearchQuery.trim()
            if (trimmed.isEmpty()) {
                cachedMessageHits = emptyList()
            } else {
                delay(120L)
                cachedMessageHits = repository.searchCachedMessages(trimmed)
            }
        }

        val configuration = LocalConfiguration.current
        val isTwoPane = configuration.screenWidthDp >= 840 ||
            (configuration.screenWidthDp >= 600 && configuration.screenHeightDp < configuration.screenWidthDp)

        fun pushRoute(target: ScreenRoute) {
            if (backStack.lastOrNull() != target) {
                backStack.add(target)
            }
        }

        fun openFromHome(target: ScreenRoute) {
            if (target is ScreenRoute.Chat) {
                DoomieShortcuts.reportChatUsed(context, target.sessionKey)
            }
            if (isTwoPane && target !is ScreenRoute.QrScanner) {
                val homeIdx = backStack.indexOf(ScreenRoute.Home)
                if (homeIdx >= 0) {
                    while (backStack.size > homeIdx + 1) {
                        backStack.removeAt(backStack.lastIndex)
                    }
                    if (target != ScreenRoute.Home) {
                        backStack.add(target)
                    }
                    return
                }
            }
            pushRoute(target)
        }

        fun openFromProject(projectId: String, target: ScreenRoute) {
            if (isTwoPane && target !is ScreenRoute.QrScanner) {
                val projIdx = backStack.indexOfLast { it == ScreenRoute.Project(projectId) }
                if (projIdx >= 0) {
                    while (backStack.size > projIdx + 1) {
                        backStack.removeAt(backStack.lastIndex)
                    }
                    backStack.add(target)
                    return
                }
            }
            pushRoute(target)
        }

        fun popRoute() {
            if (backStack.size > 1) {
                backStack.removeAt(backStack.lastIndex)
            }
        }

        fun openMessageHit(hit: CachedMessageSearchHit, query: String = "") {
            val key = hit.sessionKey
            when {
                key.startsWith("agent:") -> {
                    val agentId = key.removePrefix("agent:")
                    if (agentId.isNotBlank()) repository.openAgentSession(agentId)
                }
                key.startsWith("group:") -> {
                    val groupId = key.removePrefix("group:")
                    if (groupId.isNotBlank()) repository.openGroupSession(groupId)
                }
                key.startsWith("project:") -> {
                    val rest = key.removePrefix("project:")
                    val sep = rest.indexOf(':')
                    if (sep > 0) {
                        val projectId = rest.substring(0, sep)
                        val sessionId = rest.substring(sep + 1)
                        val summary = state.projectSessions[projectId]
                            ?.firstOrNull { it.id == sessionId }
                            ?: ProjectSessionSummary(
                                id = sessionId,
                                title = hit.message.senderName.ifBlank { sessionId },
                                agentProfileId = state.projects.firstOrNull { it.id == projectId }?.agentProfileId
                                    ?: state.defaultTalkAgent.id,
                            )
                        repository.openProjectSession(projectId, summary)
                    }
                }
            }
            openFromHome(
                ScreenRoute.Chat(
                    sessionKey = key,
                    focusMessageId = hit.message.id,
                    highlightQuery = query.trim(),
                ),
            )
        }

        val shareRecipients = remember(
            context,
            state.agents,
            state.groups,
            state.projects,
            state.projectSessions,
            state.settings.showGroups,
            state.settings.showProjects,
        ) {
            buildShareRecipients(context, state)
        }

        suspend fun stageAndOpenShare(payload: PendingSharePayload, recipient: ShareRecipient) {
            val readResult = withContext(Dispatchers.IO) {
                readSharedAttachments(context, payload.uris, payload.mimeType)
            }
            if (recipient.projectId != null && recipient.projectSummary != null) {
                repository.openProjectSession(recipient.projectId, recipient.projectSummary)
            }
            repository.stageSharedContent(
                sessionKey = recipient.sessionKey,
                sharedText = payload.text,
                sharedAttachments = readResult.attachments,
                attachmentBytes = readResult.bytesMap,
            )
            DoomieShortcuts.reportChatUsed(context, recipient.sessionKey)
            if (backStack.isEmpty()) backStack.add(ScreenRoute.Home)
            if ((backStack.lastOrNull() as? ScreenRoute.Chat)?.sessionKey != recipient.sessionKey) {
                openFromHome(ScreenRoute.Chat(recipient.sessionKey))
            }
            pendingShare = null
        }

        LaunchedEffect(
            state.isHydrated,
            state.settings.pinnedKeys,
            state.settings.globalBuddyVisorHex,
            state.agents,
            state.groups,
            state.projects,
        ) {
            if (!state.isHydrated) return@LaunchedEffect
            val shortcutItems = state.buildHomeItems()
            val visorColor = state.settings.globalBuddyVisorHex.toInt()
            withContext(Dispatchers.Default) {
                DoomieShortcuts.syncDynamicShortcuts(
                    context = context,
                    items = shortcutItems,
                    visorColor = visorColor,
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
                    val rawKey = target.sessionKey?.takeIf { it.isNotBlank() }
                    val fallbackAgentId = target.agentId?.takeIf { it.isNotBlank() }
                        ?: if (target.startDictation && rawKey == null) state.defaultTalkAgent.id else null

                    val resolvedKey = rawKey?.let { raw ->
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
                                raw.startsWith("project:") -> {
                                    val rest = raw.removePrefix("project:")
                                    val sep = rest.indexOf(':')
                                    if (sep > 0) {
                                        val projectId = rest.substring(0, sep)
                                        val sessionId = rest.substring(sep + 1)
                                        val summary = state.projectSessions[projectId]
                                            ?.firstOrNull { it.id == sessionId }
                                            ?: ProjectSessionSummary(
                                                id = sessionId,
                                                title = state.projects.firstOrNull { it.id == projectId }?.label ?: projectId,
                                                agentProfileId = state.projects.firstOrNull { it.id == projectId }?.agentProfileId
                                                    ?: state.defaultTalkAgent.id,
                                            )
                                        repository.openProjectSession(projectId, summary)
                                        raw
                                    } else {
                                        null
                                    }
                                }
                                else -> null
                            }
                    } ?: fallbackAgentId?.let { agentId ->
                        repository.openAgentSession(agentId)
                        PinnedEntry.keyFor(HomeItemKind.AGENT, agentId)
                    }

                    if (resolvedKey != null) {
                        if (backStack.isEmpty()) backStack.add(ScreenRoute.Home)
                        pushRoute(ScreenRoute.Chat(resolvedKey))
                        if (target.startDictation) {
                            val dictationAgentId = state.sessions[resolvedKey]?.agentProfileId
                                ?: fallbackAgentId
                                ?: state.defaultTalkAgent.id
                            repository.startChatDictation(dictationAgentId)
                        }
                    } else {
                        repository.refreshCatalog()
                    }
                    onConsumeDeepLink()
                }
                is DeepLinkTarget.ConnectPairing -> {
                    val payload = HermesQrParser.parse(target.rawUri)
                    if (payload != null) {
                        if (backStack.lastOrNull() != ScreenRoute.Connect) {
                            pushRoute(ScreenRoute.Connect)
                        }
                        val token = payload.bearerToken
                        if (!token.isNullOrBlank()) {
                            repository.connectWithToken(payload.serverUrl, token)
                        } else {
                            pendingQrAuthUrl = payload.serverUrl
                        }
                    } else {
                        Toast.makeText(
                            context,
                            resources.getString(R.string.deep_link_invalid),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                    onConsumeDeepLink()
                }
                is DeepLinkTarget.Share,
                is DeepLinkTarget.ProcessText,
                -> {
                    val payload = target.toPendingSharePayloadOrNull()
                    onConsumeDeepLink()
                    if (payload != null) {
                        val directSessionKey = DoomieShortcuts.sessionKeyFromShortcutId(payload.shortcutId)
                        val directRecipient = directSessionKey?.let { key ->
                            shareRecipients.firstOrNull { it.sessionKey == key }
                        }
                        val activeChatKey = (backStack.lastOrNull() as? ScreenRoute.Chat)?.sessionKey
                        val activeChatRecipient = activeChatKey?.let { key ->
                            shareRecipients.firstOrNull { it.sessionKey == key }
                                ?: state.sessions[key]?.let { sess ->
                                    val agent = state.agents.firstOrNull { it.id == sess.agentProfileId }
                                    ShareRecipient(
                                        sessionKey = key,
                                        title = sess.title,
                                        subtitle = sess.subtitle,
                                        kind = sess.kind,
                                        accentHex = agent?.accentHex ?: 0xFF60A5FA,
                                        buddyShape = agent?.buddyShape ?: BuddyShape.defaultFor(sess.agentProfileId),
                                        avatarDataUrl = agent?.avatarDataUrl,
                                        visorHex = agent?.visorHex ?: state.settings.globalBuddyVisorHex,
                                        projectId = sess.projectId,
                                        projectSummary = sess.projectId?.let { pid ->
                                            state.projectSessions[pid]?.firstOrNull { it.id == sess.id }
                                        },
                                    )
                                }
                        }
                        val isDirectActiveChatMediaPaste = activeChatRecipient != null &&
                            payload.uris.isNotEmpty() &&
                            (
                                payload.mimeType?.startsWith("image/", ignoreCase = true) == true ||
                                    payload.mimeType?.startsWith("video/", ignoreCase = true) == true ||
                                    payload.uris.any { uri ->
                                        val lower = uri.lowercase()
                                        lower.endsWith(".png") ||
                                            lower.endsWith(".jpg") ||
                                            lower.endsWith(".jpeg") ||
                                            lower.endsWith(".webp") ||
                                            lower.endsWith(".gif") ||
                                            lower.endsWith(".heic")
                                    }
                                )
                        when {
                            directRecipient != null -> coroutineScope.launch {
                                stageAndOpenShare(payload, directRecipient)
                            }
                            isDirectActiveChatMediaPaste -> coroutineScope.launch {
                                stageAndOpenShare(payload, activeChatRecipient)
                            }
                            shareRecipients.size == 1 -> coroutineScope.launch {
                                stageAndOpenShare(payload, shareRecipients.single())
                            }
                            else -> pendingShare = payload
                        }
                    }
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

        @Composable
        fun renderRoute(route: ScreenRoute) {
            when (route) {
                ScreenRoute.Connect -> {
                    ConnectScreen(
                        settings = state.settings,
                        connectionState = state.connectionState,
                        connectionTestStatus = state.connectionTestStatus,
                        connectionTestFeedback = state.connectionTestFeedback,
                        authProviders = state.authProviders,
                        isConnectingFlow = state.isConnectingFlow,
                        connectSteps = state.connectSteps,
                        connectorAvailable = state.connectorAvailable,
                        savedServers = state.savedServers,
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
                        onCancelConnect = repository::cancelConnecting,
                        onCancelConnecting = { repository.cancelConnecting() },
                        onSelectSavedServer = repository::switchSavedServer,
                        onRemoveSavedServer = repository::removeSavedServer,
                        onReauthenticate = { url, token ->
                            if (token != null) {
                                repository.reauthenticateServer(url, token)
                            } else {
                                repository.inspectServer(url)
                            }
                        },
                        onTogglePrivateNotifications = { enabled ->
                            repository.togglePrivateNotifications(enabled)
                        },
                        onSetThemeMode = repository::setThemeMode,
                        onSetGlobalBuddyVisorHex = repository::setGlobalBuddyVisorHex,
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
                        context,
                        state.settings,
                        state.connectionState,
                        state.availableUpdate,
                    ) {
                        buildUniversalSearchActions(
                            context = context,
                            state = state,
                            repository = repository,
                            onNavigate = ::openFromHome,
                            onOpenUpdateSheet = { showUpdateSheet = true },
                        )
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
                        onFilterChanged = { activeHomeFilterName = it.name },
                        listStates = homeListStates,
                        onOpenItem = { item ->
                            if (item.kind == HomeItemKind.PROJECT) {
                                repository.openProject(item.targetId)
                                openFromHome(ScreenRoute.Project(item.targetId))
                            } else {
                                repository.getOrCreateSession(item)
                                openFromHome(ScreenRoute.Chat(item.key))
                            }
                        },
                        onOpenRoutine = { routine ->
                            openFromHome(ScreenRoute.RoutineDetail(routine.id))
                        },
                        onRefreshRoutines = repository::refreshRoutines,
                        onRunRoutine = repository::runRoutineNow,
                        onTogglePauseRoutine = repository::toggleRoutinePaused,
                        onDeleteRoutine = repository::deleteRoutine,
                        onCreateRoutine = repository::createRoutine,
                        onTogglePin = repository::togglePin,
                        onMarkAsRead = repository::markAsRead,
                        onToggleAgentMute = repository::toggleAgentNotification,
                        isRefreshingHome = state.isRefreshingHome,
                        onRefreshHome = repository::refreshHome,
                        onRefreshCatalog = repository::refreshCatalog,
                        onPinToHomeScreen = { item ->
                            DoomieShortcuts.requestPinHomeItemShortcut(
                                context = context,
                                item = item,
                                visorColor = state.settings.globalBuddyVisorHex.toInt(),
                            )
                        },
                        onCreateGroup = repository::createGroup,
                        onCreateProject = repository::createProject,
                        onCreateAgent = repository::createAgentProfile,
                        onOpenSettings = { openFromHome(ScreenRoute.Settings()) },
                        onOpenUpdateSheet = { showUpdateSheet = true },
                        projects = state.projects,
                        projectSessions = state.projectSessions,
                        projectKanban = state.projectKanban,
                        cachedMessageHits = cachedMessageHits,
                        isServerConfigured = state.settings.serverUrl.isNotBlank(),
                        onSearchQueryChanged = { homeSearchQuery = it },
                        onOpenProjectSession = { projectId, summary ->
                            repository.openProjectSession(projectId, summary)
                            val key = HermesRepository.projectSessionKey(projectId, summary.id)
                            openFromHome(ScreenRoute.Chat(key))
                        },
                        onOpenKanbanTask = { projectId, taskId ->
                            repository.refreshProjectIfStale(projectId)
                            openFromHome(ScreenRoute.KanbanTaskDetail(projectId, taskId))
                        },
                        onOpenMessageHit = { hit -> openMessageHit(hit, homeSearchQuery) },
                        onOpenSearchMessageHit = { hit, query -> openMessageHit(hit, query) },
                        onOpenSearchItem = { item, query ->
                            if (item.kind == HomeItemKind.PROJECT) {
                                repository.openProject(item.targetId)
                                openFromHome(ScreenRoute.Project(item.targetId))
                            } else {
                                repository.getOrCreateSession(item)
                                openFromHome(
                                    ScreenRoute.Chat(
                                        sessionKey = item.key,
                                        highlightQuery = query.trim(),
                                    ),
                                )
                            }
                        },
                        onOpenConnect = { openFromHome(ScreenRoute.Connect) },
                        runningRoutineIds = state.runningRoutineIds,
                        onEnterRoutines = repository::refreshRoutines,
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
                                ?: ProjectKanbanState(boardSlug = project.boardSlug.orEmpty()),
                            showKanban = state.settings.showKanban,
                            initialShowBoard = projectSectionIsBoardByProjectId[project.id] == true,
                            onSectionChanged = { isBoard ->
                                projectSectionIsBoardByProjectId[project.id] = isBoard
                            },
                            initialBoardStage = projectStageByProjectId[project.id],
                            onBoardStageChanged = { stage ->
                                projectStageByProjectId[project.id] = stage
                            },
                            onBack = ::popRoute,
                            onOpenSession = { summary ->
                                repository.openProjectSession(project.id, summary)
                                val key = HermesRepository.projectSessionKey(project.id, summary.id)
                                openFromProject(project.id, ScreenRoute.Chat(key))
                            },
                            onNewChat = {
                                val resolvedAgentId = project.agentProfileId.takeIf { it.isNotBlank() }
                                    ?: state.defaultTalkAgent.id
                                val newSummary = ProjectSessionSummary(
                                    id = "project-${project.id}-${System.currentTimeMillis()}",
                                    title = project.label,
                                    agentProfileId = resolvedAgentId,
                                    preview = "",
                                    lastActiveLabel = resources.getString(R.string.chat_time_now),
                                )
                                repository.openProjectSession(project.id, newSummary)
                                val key = HermesRepository.projectSessionKey(project.id, newSummary.id)
                                repository.createNewSession(key)
                                openFromProject(project.id, ScreenRoute.Chat(key))
                            },
                            onNewChatWithAgent = { agentId ->
                                val resolvedAgentId = agentId.takeIf { it.isNotBlank() }
                                    ?: state.defaultTalkAgent.id
                                val newSummary = ProjectSessionSummary(
                                    id = "project-${project.id}-${System.currentTimeMillis()}",
                                    title = project.label,
                                    agentProfileId = resolvedAgentId,
                                    preview = "",
                                    lastActiveLabel = resources.getString(R.string.chat_time_now),
                                )
                                repository.openProjectSession(project.id, newSummary)
                                val key = HermesRepository.projectSessionKey(project.id, newSummary.id)
                                repository.createNewSession(key)
                                openFromProject(project.id, ScreenRoute.Chat(key))
                            },
                            onRefreshKanban = { repository.refreshProjectKanban(project.id) },
                            onCreateKanbanBoard = { repository.createProjectKanbanBoard(project.id) },
                            onOpenTask = { task ->
                                openFromProject(project.id, ScreenRoute.KanbanTaskDetail(project.id, task.id))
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
                            onMoveTask = { taskId, targetStage ->
                                repository.moveKanbanTask(project.id, taskId, targetStage)
                            },
                            onShareTaskToAgent = { task ->
                                pendingKanbanShareTask = StagedKanbanTask(
                                    projectId = project.id,
                                    projectLabel = project.label,
                                    taskId = task.id,
                                    title = task.title,
                                    stage = task.stage,
                                    branch = task.branch,
                                    description = task.description,
                                )
                            },
                            onDispatchKanban = { repository.dispatchProjectKanban(project.id) },
                            pinnedKeys = state.settings.pinnedKeys,
                            onTogglePinSession = repository::togglePin,
                            onUpdateProject = { name, desc ->
                                repository.updateProject(project.id, name, desc)
                            },
                            onOpenSettings = { pushRoute(ScreenRoute.Settings()) },
                            onEnterProject = { projectId ->
                                repository.refreshProjectIfStale(projectId)
                            },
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
                            onOpenRun = { run ->
                                pushRoute(ScreenRoute.RoutineRunDetail(routine.id, run.id))
                            },
                            runningRoutineIds = state.runningRoutineIds,
                            onEnterRoutineDetail = { routineId ->
                                repository.refreshRoutineDetail(routineId)
                            },
                        )
                    }
                }

                is ScreenRoute.RoutineRunDetail -> {
                    val routine = state.routines.firstOrNull { it.id == route.routineId }
                    val run = routine?.recentRuns?.firstOrNull { it.id == route.runId }
                    if (routine == null || run == null) {
                        LaunchedEffect(route.routineId, route.runId) {
                            popRoute()
                        }
                    } else {
                        RoutineRunDetailScreen(
                            routine = routine,
                            run = run,
                            onBack = ::popRoute,
                            onOpenSession = run.sessionId?.takeIf { it.isNotBlank() }?.let { sid ->
                                {
                                    val key = repository.openRoutineRunSession(routine, sid)
                                    pushRoute(ScreenRoute.Chat(key))
                                }
                            },
                        )
                    }
                }

                is ScreenRoute.KanbanTaskDetail -> {
                    val project = state.projects.firstOrNull { it.id == route.projectId }
                    val kanbanState = state.projectKanban[route.projectId]
                    val task = kanbanState?.tasks?.firstOrNull { it.id == route.taskId }
                    when {
                        project == null -> {
                            LaunchedEffect(route.projectId, route.taskId) {
                                popRoute()
                            }
                        }
                        task == null && (kanbanState == null || kanbanState.isLoading) -> {
                            LaunchedEffect(route.projectId) {
                                if (kanbanState == null) {
                                    repository.refreshProjectKanban(route.projectId)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(colors.bg),
                                contentAlignment = Alignment.Center,
                            ) {
                                androidx.compose.material3.CircularProgressIndicator(
                                    modifier = Modifier.size(26.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.inkMuted,
                                )
                            }
                        }
                        task == null -> {
                            LaunchedEffect(route.projectId, route.taskId) {
                                popRoute()
                            }
                        }
                        else -> {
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
                                onUpdateTask = { title, description, stage, assignee, branch, priority ->
                                    repository.updateKanbanTask(
                                        projectId = project.id,
                                        taskId = task.id,
                                        title = title,
                                        description = description,
                                        stage = stage,
                                        assignee = assignee,
                                        branch = branch,
                                        priority = priority,
                                    )
                                },
                            )
                        }
                    }
                }

                is ScreenRoute.KanbanPicker -> {
                    LaunchedEffect(state.projects) {
                        state.projects.forEach { proj ->
                            if (state.projectKanban[proj.id] == null) {
                                repository.refreshProjectKanban(proj.id)
                            }
                        }
                    }
                    KanbanPickerScreen(
                        projects = state.projects,
                        projectKanbanByProjectId = state.projectKanban,
                        onBack = ::popRoute,
                        onSelectTask = { item ->
                            repository.stageKanbanTask(
                                sessionKey = route.returnSessionKey,
                                task = StagedKanbanTask(
                                    projectId = item.projectId,
                                    projectLabel = item.projectLabel,
                                    taskId = item.task.id,
                                    title = item.task.title,
                                    stage = item.task.stage,
                                    branch = item.task.branch,
                                    description = item.task.description,
                                ),
                            )
                            popRoute()
                        },
                    )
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
                        val sessionKey = route.sessionKey
                        val onOpenAgentChatStable = remember(repository, sessionKey) {
                            { targetAgentId: String ->
                                val matched = repository.state.value.agents.firstOrNull {
                                    it.id.equals(targetAgentId, ignoreCase = true)
                                }
                                if (matched != null) {
                                    val targetKey = PinnedEntry.keyFor(HomeItemKind.AGENT, matched.id)
                                    if (targetKey != sessionKey) {
                                        repository.openAgentSession(matched.id)
                                        pushRoute(ScreenRoute.Chat(targetKey))
                                    }
                                }
                            }
                        }
                        val onNewSessionStable = remember(repository, sessionKey) {
                            { repository.createNewSession(sessionKey) }
                        }
                        val onSendMessageStable = remember(repository, sessionKey) {
                            { text: String, mentions: List<String> ->
                                repository.sendMessage(sessionKey, text, mentions)
                            }
                        }
                        val onSteerStable = remember(repository, sessionKey) {
                            { text: String -> repository.steerSession(sessionKey, text) }
                        }
                        val onStopStable = remember(repository, sessionKey) {
                            { repository.stopStreaming(sessionKey) }
                        }
                        val onRespondApprovalStable = remember(repository, sessionKey) {
                            { choice: dev.hermes.android.core.model.ApprovalChoice ->
                                repository.respondApproval(sessionKey, choice)
                            }
                        }
                        val onLockClarifyStable = remember(repository, sessionKey) {
                            { reqId: String, qId: String, ans: String ->
                                repository.lockClarifyAnswer(sessionKey, reqId, qId, ans)
                            }
                        }
                        val onRespondClarifyStable = remember(repository, sessionKey) {
                            { reqId: String, answers: Map<String, String> ->
                                repository.respondClarify(sessionKey, reqId, answers)
                            }
                        }
                        val onRespondSensitiveStable = remember(repository, sessionKey) {
                            { reqId: String, value: String, cancelled: Boolean ->
                                repository.respondSensitivePrompt(sessionKey, reqId, value, cancelled)
                            }
                        }
                        val onStageImageStable = remember(repository, sessionKey) {
                            { name: String, mime: String, bytes: ByteArray, previewUri: String? ->
                                repository.stageImageAttachment(sessionKey, name, mime, bytes, previewUri)
                            }
                        }
                        val onStageFileStable = remember(repository, sessionKey) {
                            { name: String, mime: String, bytes: ByteArray, previewUri: String? ->
                                repository.stageFileAttachment(sessionKey, name, mime, bytes, previewUri)
                            }
                        }
                        val onRemoveStagedAttStable = remember(repository, sessionKey) {
                            { attId: String -> repository.removeStagedAttachment(sessionKey, attId) }
                        }
                        val onUploadAgentAvatarStable = remember(repository) {
                            { pid: String, dataUrl: String ->
                                repository.updateAgentAvatar(pid, dataUrl = dataUrl, clear = false)
                            }
                        }
                        val onClearAgentAvatarStable = remember(repository) {
                            { pid: String ->
                                repository.updateAgentAvatar(pid, dataUrl = null, clear = true)
                            }
                        }
                        val onRefreshStaleStable = remember(repository, sessionKey) {
                            { repository.refreshSessionIfStale(sessionKey) }
                        }
                        val onRetryOutboxStable = remember(repository, sessionKey) {
                            { messageId: String -> repository.retryOutboxMessage(sessionKey, messageId) }
                        }
                        val onEditOutboxStable = remember(repository, sessionKey) {
                            { messageId: String -> repository.editFailedOutboxMessage(sessionKey, messageId) }
                        }
                        val onCancelOutboxStable = remember(repository, sessionKey) {
                            { messageId: String -> repository.cancelOutboxMessage(sessionKey, messageId) }
                        }
                        val onEditQueuedSteerStable = remember(repository, sessionKey) {
                            { messageId: String -> repository.editQueuedSteer(sessionKey, messageId) }
                        }
                        val onCancelQueuedSteerStable = remember(repository, sessionKey) {
                            { messageId: String -> repository.cancelQueuedSteer(sessionKey, messageId) }
                        }
                        val onSendQueuedSteerNowStable = remember(repository, sessionKey) {
                            { messageId: String -> repository.sendQueuedSteerNow(sessionKey, messageId) }
                        }
                        val onQueueFollowUpStable = remember(repository, sessionKey) {
                            { text: String, mentions: List<String> ->
                                repository.enqueueFollowUp(sessionKey, text, mentions)
                            }
                        }
                        val onEditQueuedFollowUpStable = remember(repository, sessionKey) {
                            { followUpId: String -> repository.editQueuedFollowUp(sessionKey, followUpId) }
                        }
                        val onRemoveQueuedFollowUpStable = remember(repository, sessionKey) {
                            { followUpId: String -> repository.removeQueuedFollowUp(sessionKey, followUpId) }
                        }
                        val onSendQueuedFollowUpNowStable = remember(repository, sessionKey) {
                            { followUpId: String -> repository.sendQueuedFollowUpNow(sessionKey, followUpId) }
                        }
                        val onStartDictationStable = remember(repository, session.agentProfileId) {
                            { repository.startChatDictation(session.agentProfileId) }
                        }
                        val onFinishDictationStable = remember(repository) {
                            { onTranscript: (String) -> Unit -> repository.finishChatDictation(onTranscript) }
                        }
                        val onSendVoiceNoteStable = remember(repository, sessionKey) {
                            { repository.sendVoiceNote(sessionKey) }
                        }
                        val onDraftChangedStable = remember(repository, sessionKey) {
                            { text: String -> repository.saveDraft(sessionKey, text) }
                        }
                        val onSaveScrollPositionStable = remember(repository, sessionKey) {
                            { index: Int, offset: Int ->
                                repository.saveChatScrollPosition(sessionKey, index, offset)
                            }
                        }
                        val onLoadAgentSessionsStable = remember(repository, session.agentProfileId) {
                            { repository.loadAgentSessions(session.agentProfileId) }
                        }
                        val onSelectAgentSessionStable = remember(repository, session.agentProfileId) {
                            { summary: dev.hermes.android.core.model.AgentSessionSummary ->
                                repository.openAgentHistoricalSession(session.agentProfileId, summary)
                            }
                        }
                        val onOpenKanbanPickerStable = remember(sessionKey, state.settings.showKanban) {
                            if (state.settings.showKanban) {
                                { pushRoute(ScreenRoute.KanbanPicker(sessionKey)) }
                            } else {
                                null
                            }
                        }
                        val onRemoveStagedKanbanStable = remember(repository, sessionKey) {
                            { taskId: String -> repository.removeStagedKanbanTask(sessionKey, taskId) }
                        }
                        val onOpenKanbanTaskStable = remember(repository) {
                            { projectId: String, taskId: String ->
                                if (repository.state.value.projectKanban[projectId] == null) {
                                    repository.refreshProjectKanban(projectId)
                                }
                                pushRoute(ScreenRoute.KanbanTaskDetail(projectId, taskId))
                            }
                        }
                        val resolvedInitialDraft = state.settings.sessionDrafts[sessionKey]
                            ?.takeIf { it.isNotBlank() }
                            ?: remember(sessionKey) { repository.getSessionDraft(sessionKey) }
                        CompositionLocalProvider(LocalServerMediaBridge provides serverMediaBridge) {
                            key(sessionKey) {
                                ChatScreen(
                                    session = session,
                                    allAgents = state.agents,
                                    onBack = ::popRoute,
                                    onOpenAgentChat = onOpenAgentChatStable,
                                    onNewSession = onNewSessionStable,
                                    onSendMessage = onSendMessageStable,
                                    onSteer = onSteerStable,
                                    onStop = onStopStable,
                                    onRespondApproval = onRespondApprovalStable,
                                    onLockClarifyAnswer = onLockClarifyStable,
                                    onRespondClarify = onRespondClarifyStable,
                                    onRespondSensitivePrompt = onRespondSensitiveStable,
                                    onStageImage = onStageImageStable,
                                    onStageFile = onStageFileStable,
                                    onRemoveStagedAttachment = onRemoveStagedAttStable,
                                    onRenameGroup = repository::renameGroup,
                                    onUpdateGroupMembers = repository::updateGroupMembers,
                                    onStopGroup = repository::stopGroup,
                                    onContinueGroup = repository::continueGroup,
                                    onRetryGroup = repository::retryGroup,
                                    profileDetails = state.profileDetails[session.agentProfileId],
                                    isSavingProfile = state.isSavingProfile,
                                    profileSaveCounter = state.profileSaveCounter,
                                    onLoadProfileDetails = repository::loadAgentProfileDetails,
                                    onUpdateAgentProfile = repository::updateAgentProfile,
                                    onUploadAgentAvatar = onUploadAgentAvatarStable,
                                    onClearAgentAvatar = onClearAgentAvatarStable,
                                    onRefreshSessionIfStale = onRefreshStaleStable,
                                    onRetryOutbox = onRetryOutboxStable,
                                    onEditOutbox = onEditOutboxStable,
                                    onCancelOutbox = onCancelOutboxStable,
                                    onEditQueuedSteer = onEditQueuedSteerStable,
                                    onCancelQueuedSteer = onCancelQueuedSteerStable,
                                    onSendQueuedSteerNow = onSendQueuedSteerNowStable,
                                    busySendBehavior = state.settings.busySendBehavior,
                                    onQueueFollowUp = onQueueFollowUpStable,
                                    onEditQueuedFollowUp = onEditQueuedFollowUpStable,
                                    onRemoveQueuedFollowUp = onRemoveQueuedFollowUpStable,
                                    onSendQueuedFollowUpNow = onSendQueuedFollowUpNowStable,
                                    showUsageMetrics = state.settings.showUsageMetrics,
                                    streamRepliesLive = state.settings.streamRepliesLive,
                                    showSilentAcknowledgements = state.settings.showSilentAcknowledgements,
                                    initialFocusMessageId = route.focusMessageId,
                                    initialHighlightQuery = route.highlightQuery,
                                    voiceState = state.voiceState,
                                    voiceMeterState = repository.voiceMeterState,
                                    liveStreams = repository.liveStreams,
                                    onStartDictation = onStartDictationStable,
                                    onFinishDictation = onFinishDictationStable,
                                    onSendVoiceNote = onSendVoiceNoteStable,
                                    onCancelDictation = repository::cancelChatDictation,
                                    voicePlaybackState = voicePlaybackState,
                                    onToggleVoiceNotePlay = voiceNotePlayer::togglePlay,
                                    onSeekVoiceNote = voiceNotePlayer::seekToFraction,
                                    onCycleVoiceNoteSpeed = voiceNotePlayer::cycleSpeed,
                                    initialDraft = resolvedInitialDraft,
                                    onDraftChanged = onDraftChangedStable,
                                    savedScrollPosition = remember(sessionKey) {
                                        repository.getChatScrollPosition(sessionKey)
                                    },
                                    onSaveScrollPosition = onSaveScrollPositionStable,
                                    isReconnecting = state.connectionState is ConnectionState.Connecting || state.isReconnecting,
                                    agentSessions = state.agentSessions[session.agentProfileId].orEmpty(),
                                    isLoadingAgentSessions = state.isLoadingAgentSessions,
                                    onLoadAgentSessions = onLoadAgentSessionsStable,
                                    onSelectAgentSession = onSelectAgentSessionStable,
                                    showAgentTechnicalTags = state.settings.showAgentTechnicalTags,
                                    stagedKanbanTasks = state.stagedKanbanTasksBySession[sessionKey].orEmpty(),
                                    showKanbanInAttachMenu = state.settings.showKanbanInAttachMenu,
                                    onOpenKanbanPicker = onOpenKanbanPickerStable,
                                    onRemoveStagedKanbanTask = onRemoveStagedKanbanStable,
                                    onOpenKanbanTask = onOpenKanbanTaskStable,
                                )
                            }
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
                        onDownloadParakeetModel = { repository.downloadParakeetModel(allowMetered = false) },
                        onCancelParakeetDownload = repository::cancelParakeetDownload,
                        onDeleteParakeetModel = repository::deleteParakeetModel,
                        onSetThemeMode = repository::setThemeMode,
                        onSetThemeModeWithOrigin = ::triggerThemeModeReveal,
                        onSetGlobalBuddyVisorHex = repository::setGlobalBuddyVisorHex,
                        onSetShowUsageMetrics = repository::setShowUsageMetrics,
                        onSetStreamRepliesLive = repository::setStreamRepliesLive,
                        onSetShowSilentAcknowledgements = repository::setShowSilentAcknowledgements,
                        onSetHapticFeedbackEnabled = repository::setHapticFeedbackEnabled,
                        onSetTimeFormatMode = repository::setTimeFormatMode,
                        onOpenChangelog = {
                            repository.loadChangelog(force = false)
                            pushRoute(ScreenRoute.Changelog)
                        },
                        onSetBusySendBehavior = repository::setBusySendBehavior,
                        onSetShowGroups = repository::setShowGroups,
                        onSetShowProjects = repository::setShowProjects,
                        onSetShowKanban = repository::setShowKanban,
                        onSetShowKanbanInAttachMenu = repository::setShowKanbanInAttachMenu,
                        onSetShowRoutines = repository::setShowRoutines,
                        onSetShowAgentTechnicalTags = repository::setShowAgentTechnicalTags,
                        onSetUniversalSearchEnabled = repository::setUniversalSearchEnabled,
                        onCheckUpdates = { repository.checkForUpdates(force = true) },
                        onOpenUpdateSheet = { showUpdateSheet = true },
                        onSelectDefaultTalkAgent = { agentId, displayName ->
                            repository.setDefaultTalkAgent(agentId, displayName)
                        },
                        isMeteredNetwork = { repository.isParakeetMeteredNetwork() },
                        onDownloadParakeet = { allowMetered ->
                            repository.downloadParakeetModel(allowMetered = allowMetered)
                        },
                    )
                }

                ScreenRoute.Changelog -> {
                    ChangelogScreen(
                        entries = state.changelogEntries,
                        isLoading = state.isLoadingChangelog,
                        errorMessage = state.changelogError,
                        availableUpdate = state.availableUpdate,
                        updateStatusMessage = state.updateStatusMessage,
                        isCheckingPreviewRelease = state.isCheckingPreviewRelease,
                        previewInstallError = state.previewInstallError,
                        onBack = ::popRoute,
                        onRefresh = { repository.loadChangelog(force = true) },
                        onCheckUpdates = { repository.checkForUpdates(force = true) },
                        onOpenUpdateSheet = { showUpdateSheet = true },
                        onInstallPreview = {
                            repository.fetchPreviewReleaseForInstall {
                                showUpdateSheet = true
                            }
                        },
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

        val showFullScreenSinglePane = !isTwoPane ||
            currentRoute is ScreenRoute.QrScanner ||
            (currentRoute is ScreenRoute.Connect && ScreenRoute.Home !in backStack)
        val recordThemeCapture = currentRoute is ScreenRoute.Settings && themeRevealSnapshot == null

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bg)
                .then(
                    if (recordThemeCapture) {
                        Modifier.drawWithContent {
                            themeCaptureLayer.record {
                                this@drawWithContent.drawContent()
                            }
                            drawLayer(themeCaptureLayer)
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
            if (showFullScreenSinglePane) {
                // Avoid wrapping the entire single-pane app in SharedTransitionLayout (LookaheadScope),
                // which forces a 2x full-tree measure/placement pass on every 120Hz IME animation frame
                // and every BasicTextField keystroke across all screens.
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
                        LocalSharedTransitionScope provides null,
                        LocalAnimatedVisibilityScope provides this@AnimatedContent,
                    ) {
                        renderRoute(route)
                    }
                }
            } else {
                val previousRoute = if (backStack.size >= 2) backStack[backStack.lastIndex - 1] else null
                val masterRoute: ScreenRoute = if (
                    previousRoute is ScreenRoute.Project &&
                    (currentRoute is ScreenRoute.Chat || currentRoute is ScreenRoute.KanbanTaskDetail)
                ) {
                    previousRoute
                } else {
                    ScreenRoute.Home
                }
                val detailRoute: ScreenRoute? = if (currentRoute == masterRoute) null else currentRoute

                CompositionLocalProvider(
                    LocalSharedTransitionScope provides null,
                    LocalAnimatedVisibilityScope provides null,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.bg)
                            .testTag("two_pane_layout"),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(380.dp)
                                .fillMaxHeight()
                                .testTag("two_pane_master"),
                        ) {
                            renderRoute(masterRoute)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(1.dp)
                                .background(colors.hairline),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .graphicsLayer {
                                    val p = backSwipeAnim.value
                                    if (p > 0f && detailRoute != null) {
                                        translationX = p * size.width * 0.10f
                                        val scale = 1f - (p * 0.03f)
                                        scaleX = scale
                                        scaleY = scale
                                    }
                                }
                                .testTag("two_pane_detail"),
                        ) {
                            AnimatedContent(
                                targetState = detailRoute,
                                transitionSpec = {
                                    fadeIn(tween(180)) togetherWith fadeOut(tween(150))
                                },
                                label = "twoPaneDetailTransition",
                            ) { targetDetail ->
                                if (targetDetail == null) {
                                    TwoPaneEmptyDetailPlaceholder()
                                } else {
                                    renderRoute(targetDetail)
                                }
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
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                val isError = isErrorToast(renderedToast)
                val containerColor = if (isError) colors.surfaceElevated else colors.primary
                val contentColor = if (isError) colors.ink else colors.onPrimary
                val iconTint = if (isError) colors.amber else colors.onPrimary
                Box(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 24.dp, vertical = 92.dp),
                ) {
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
            }

            val release = state.previewInstallRelease ?: state.availableUpdate
            if (showUpdateSheet && release != null) {
                UpdateBottomSheet(
                    release = release,
                    downloadState = state.updateDownloadState,
                    onDismiss = {
                        showUpdateSheet = false
                        repository.resetUpdateDownloadState()
                        repository.clearPreviewInstallRelease()
                    },
                    onDownload = { repository.downloadUpdate(release) },
                    onCancelDownload = { repository.cancelUpdateDownload() },
                )
            }

            val activeShare = pendingShare
            if (activeShare != null) {
                ShareRecipientPickerSheet(
                    payload = activeShare,
                    recipients = shareRecipients,
                    isServerConfigured = state.settings.serverUrl.isNotBlank(),
                    onSelectRecipient = { recipient ->
                        MintHaptics.tap(view)
                        coroutineScope.launch {
                            stageAndOpenShare(activeShare, recipient)
                        }
                    },
                    onOpenConnect = {
                        pendingShare = null
                        pushRoute(ScreenRoute.Connect)
                    },
                    onDismiss = { pendingShare = null },
                )
            }

            val activeKanbanShare = pendingKanbanShareTask
            if (activeKanbanShare != null) {
                ShareKanbanRecipientSheet(
                    task = activeKanbanShare,
                    recipients = shareRecipients.filter { it.kind != HomeItemKind.PROJECT },
                    onSelectRecipient = { recipient ->
                        MintHaptics.confirm(view)
                        pendingKanbanShareTask = null
                        val targetKey = when (recipient.kind) {
                            HomeItemKind.AGENT -> {
                                val agentId = recipient.sessionKey.removePrefix("agent:")
                                repository.openAgentSession(agentId)
                                recipient.sessionKey
                            }
                            HomeItemKind.GROUP -> {
                                val groupId = recipient.sessionKey.removePrefix("group:")
                                repository.openGroupSession(groupId)
                                recipient.sessionKey
                            }
                            HomeItemKind.PROJECT -> recipient.sessionKey
                        }
                        repository.stageKanbanTask(targetKey, activeKanbanShare)
                        pushRoute(ScreenRoute.Chat(targetKey))
                    },
                    onDismiss = { pendingKanbanShareTask = null },
                )
            }

            // Smooth Circular Reveal overlay expanding from the tapped theme button
            val snap = themeRevealSnapshot
            if (snap != null) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val p = themeRevealProgress.value.coerceIn(0f, 1f)
                    val dst = IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1))
                    if (reducedMotionForTheme) {
                        drawImage(
                            image = snap,
                            dstSize = dst,
                            alpha = (1f - p).coerceIn(0f, 1f),
                        )
                    } else {
                        val origin = if (themeRevealOrigin == Offset.Zero) {
                            Offset(size.width * 0.5f, size.height * 0.25f)
                        } else {
                            themeRevealOrigin
                        }
                        val maxRadius = kotlin.math.hypot(
                            maxOf(origin.x, size.width - origin.x),
                            maxOf(origin.y, size.height - origin.y),
                        )
                        val revealRadius = maxRadius * p
                        val fullRect = Path().apply {
                            addRect(Rect(0f, 0f, size.width, size.height))
                        }
                        val hole = Path().apply {
                            addOval(
                                Rect(
                                    left = origin.x - revealRadius,
                                    top = origin.y - revealRadius,
                                    right = origin.x + revealRadius,
                                    bottom = origin.y + revealRadius,
                                ),
                            )
                        }
                        val remaining = Path().apply {
                            op(fullRect, hole, PathOperation.Difference)
                        }
                        clipPath(remaining) {
                            drawImage(
                                image = snap,
                                dstSize = dst,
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
private fun TwoPaneEmptyDetailPlaceholder() {
    val colors = Tinta.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .padding(32.dp)
            .testTag("two_pane_empty_placeholder"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MidnightMintBuddy(
                mood = BuddyMood.IDLE,
                size = 76.dp,
                showDisc = false,
            )
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = colors.ink,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.home_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkMuted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareRecipientPickerSheet(
    payload: PendingSharePayload,
    recipients: List<ShareRecipient>,
    isServerConfigured: Boolean,
    onSelectRecipient: (ShareRecipient) -> Unit,
    onOpenConnect: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = Tinta.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    val filteredRecipients = remember(recipients, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            recipients
        } else {
            recipients.filter { r ->
                r.title.lowercase().contains(q) || r.subtitle.lowercase().contains(q)
            }
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.ink,
        shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
                .testTag("share_recipient_picker_sheet"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(
                        if (payload.isProcessText) R.string.ask_doomie_action else R.string.share_to_doomie_title,
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.ink,
                )
                Text(
                    text = stringResource(R.string.share_composer_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkMuted,
                )
                val isImageShare = payload.mimeType?.startsWith("image/", ignoreCase = true) == true
                val attachmentSummary = when {
                    payload.uris.isEmpty() -> ""
                    isImageShare && payload.uris.size == 1 -> stringResource(R.string.share_attachment_photo_one)
                    isImageShare -> stringResource(R.string.share_attachment_photo_many, payload.uris.size)
                    payload.uris.size == 1 -> stringResource(R.string.share_attachment_file_one)
                    else -> stringResource(R.string.share_attachment_file_many, payload.uris.size)
                }
                val preview = buildString {
                    payload.text?.trim()?.takeIf { it.isNotEmpty() }?.let { append(it) }
                    if (attachmentSummary.isNotEmpty()) {
                        if (isNotEmpty()) append(" · ")
                        append(attachmentSummary)
                    }
                }
                if (preview.isNotEmpty()) {
                    Text(
                        text = preview,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(MintShapes.sm))
                            .background(colors.surfaceElevated)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
                if (recipients.size > 4) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.agent_picker_search_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkMuted,
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .testTag("share_recipient_search"),
                        shape = CircleShape,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.surfaceElevated,
                            unfocusedContainerColor = colors.surfaceElevated,
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = colors.ink,
                            unfocusedTextColor = colors.ink,
                            cursorColor = colors.ink,
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (filteredRecipients.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(
                            if (recipients.isEmpty()) R.string.share_no_agents_available else R.string.agent_picker_empty,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkMuted,
                        textAlign = TextAlign.Center,
                    )
                    if (recipients.isEmpty() && !isServerConfigured) {
                        TextButton(onClick = onOpenConnect) {
                            Text(
                                text = stringResource(R.string.home_empty_cta_connect),
                                color = colors.accent,
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 120.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    itemsIndexed(
                        items = filteredRecipients,
                        key = { _, item -> item.sessionKey },
                    ) { _, recipient ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .tintaMinTouchTarget()
                                .clickable { onSelectRecipient(recipient) }
                                .padding(horizontal = 24.dp, vertical = 12.dp)
                                .testTag("share_recipient_${recipient.sessionKey}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            when (recipient.kind) {
                                HomeItemKind.AGENT -> {
                                    AgentAvatar(
                                        mood = BuddyMood.IDLE,
                                        size = 40.dp,
                                        accentColor = Color(recipient.accentHex),
                                        avatarDataUrl = recipient.avatarDataUrl,
                                        buddyShape = recipient.buddyShape,
                                        animationSeed = recipient.sessionKey,
                                        showDisc = false,
                                    )
                                }
                                HomeItemKind.GROUP -> {
                                    GroupDuoBuddy(
                                        primaryAccent = Color(recipient.accentHex),
                                        secondaryAccent = Color(recipient.secondaryAccentHex),
                                        size = 40.dp,
                                        primaryShape = recipient.buddyShape,
                                        secondaryShape = recipient.secondaryBuddyShape,
                                        animationSeed = recipient.sessionKey,
                                    )
                                }
                                HomeItemKind.PROJECT -> {
                                    ProjectBuddyBadge(
                                        accentColor = Color(recipient.accentHex),
                                        size = 40.dp,
                                        buddyShape = recipient.buddyShape,
                                        animationSeed = recipient.sessionKey,
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = recipient.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                    color = colors.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (recipient.subtitle.isNotBlank()) {
                                    Text(
                                        text = recipient.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareKanbanRecipientSheet(
    task: StagedKanbanTask,
    recipients: List<ShareRecipient>,
    onSelectRecipient: (ShareRecipient) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = Tinta.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    val filteredRecipients = remember(recipients, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            recipients
        } else {
            recipients.filter { r ->
                r.title.lowercase().contains(q) || r.subtitle.lowercase().contains(q)
            }
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.ink,
        shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
                .testTag("kanban_share_recipient_sheet"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.kanban_share_to_agent),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.ink,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceElevated)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(kanbanStageDotColor(task.stage)),
                    )
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (task.projectLabel.isNotBlank()) {
                        Text(
                            text = task.projectLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkMuted,
                            maxLines = 1,
                        )
                    }
                }
                if (recipients.size > 4) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.agent_picker_search_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkMuted,
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        shape = CircleShape,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.surfaceElevated,
                            unfocusedContainerColor = colors.surfaceElevated,
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = colors.ink,
                            unfocusedTextColor = colors.ink,
                            cursorColor = colors.ink,
                        ),
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 120.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                itemsIndexed(
                    items = filteredRecipients,
                    key = { _, item -> item.sessionKey },
                ) { _, recipient ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tintaMinTouchTarget()
                            .clickable { onSelectRecipient(recipient) }
                            .padding(horizontal = 24.dp, vertical = 12.dp)
                            .testTag("kanban_share_recipient_${recipient.sessionKey}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        when (recipient.kind) {
                            HomeItemKind.AGENT -> {
                                AgentAvatar(
                                    mood = BuddyMood.IDLE,
                                    size = 38.dp,
                                    accentColor = Color(recipient.accentHex),
                                    avatarDataUrl = recipient.avatarDataUrl,
                                    buddyShape = recipient.buddyShape,
                                    animationSeed = recipient.sessionKey,
                                    showDisc = false,
                                )
                            }
                            HomeItemKind.GROUP -> {
                                GroupDuoBuddy(
                                    primaryAccent = Color(recipient.accentHex),
                                    secondaryAccent = Color(recipient.secondaryAccentHex),
                                    size = 38.dp,
                                    primaryShape = recipient.buddyShape,
                                    secondaryShape = recipient.secondaryBuddyShape,
                                    animationSeed = recipient.sessionKey,
                                )
                            }
                            HomeItemKind.PROJECT -> {
                                ProjectBuddyBadge(
                                    accentColor = Color(recipient.accentHex),
                                    size = 38.dp,
                                    buddyShape = recipient.buddyShape,
                                    animationSeed = recipient.sessionKey,
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = recipient.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (recipient.subtitle.isNotBlank()) {
                                Text(
                                    text = recipient.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildShareRecipients(
    context: Context,
    state: AppUiState,
): List<ShareRecipient> = buildList {
    state.agents.forEach { agent ->
        add(
            ShareRecipient(
                sessionKey = PinnedEntry.keyFor(HomeItemKind.AGENT, agent.id),
                title = agent.displayName,
                subtitle = agent.description.ifBlank { agent.model },
                kind = HomeItemKind.AGENT,
                accentHex = agent.accentHex,
                buddyShape = agent.buddyShape,
                avatarDataUrl = agent.avatarDataUrl,
                visorHex = agent.visorHex,
            ),
        )
    }
    if (state.settings.showGroups) {
        state.groups.forEach { group ->
            val firstAgent = state.agents.firstOrNull { it.id == group.memberIds.getOrNull(0) }
            val secondAgent = state.agents.firstOrNull { it.id == group.memberIds.getOrNull(1) }
            add(
                ShareRecipient(
                    sessionKey = PinnedEntry.keyFor(HomeItemKind.GROUP, group.id),
                    title = group.name,
                    subtitle = context.getString(R.string.group_members_count, group.memberIds.size),
                    kind = HomeItemKind.GROUP,
                    accentHex = firstAgent?.accentHex ?: 0xFF60A5FA,
                    buddyShape = firstAgent?.buddyShape ?: BuddyShape.defaultFor(group.memberIds.getOrNull(0) ?: group.id),
                    secondaryAccentHex = secondAgent?.accentHex ?: 0xFFA78BFA,
                    secondaryBuddyShape = secondAgent?.buddyShape ?: BuddyShape.defaultFor(group.memberIds.getOrNull(1) ?: "${group.id}:2"),
                    visorHex = firstAgent?.visorHex ?: DEFAULT_BUDDY_VISOR_HEX,
                    secondaryVisorHex = secondAgent?.visorHex ?: DEFAULT_BUDDY_VISOR_HEX,
                ),
            )
        }
    }
    if (state.settings.showProjects) {
        val projectById = state.projects.associateBy { it.id }
        state.projectSessions.forEach { (projectId, summaries) ->
            val project = projectById[projectId]
            summaries.forEach { summary ->
                val projAgent = state.agents.firstOrNull { it.id == summary.agentProfileId }
                add(
                    ShareRecipient(
                        sessionKey = HermesRepository.projectSessionKey(projectId, summary.id),
                        title = summary.title,
                        subtitle = project?.label ?: projectId,
                        kind = HomeItemKind.PROJECT,
                        accentHex = project?.accentHex ?: projAgent?.accentHex ?: 0xFF60A5FA,
                        buddyShape = projAgent?.buddyShape ?: BuddyShape.defaultFor(summary.agentProfileId),
                        projectId = projectId,
                        projectSummary = summary,
                    ),
                )
            }
        }
    }
}

private fun readSharedAttachments(
    context: Context,
    uris: List<String>,
    fallbackMimeType: String?,
): StagedShareReadResult {
    if (uris.isEmpty()) return StagedShareReadResult(emptyList(), emptyMap())
    val resolver = context.contentResolver
    val sharedDir = File(context.cacheDir, "shared_media").apply { mkdirs() }
    val attachments = mutableListOf<ChatAttachment>()
    val bytesMap = linkedMapOf<String, ByteArray>()

    uris.forEachIndexed { index, rawUri ->
        val uri = runCatching { Uri.parse(rawUri) }.getOrNull() ?: return@forEachIndexed
        runCatching {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val resolvedMime = runCatching { resolver.getType(uri) }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: fallbackMimeType?.takeIf { it.isNotBlank() && it != "*/*" }
            ?: "application/octet-stream"
        val isImage = resolvedMime.startsWith("image/", ignoreCase = true)

        var displayName = uri.lastPathSegment
            ?.substringAfterLast('/')
            ?.takeIf { it.isNotBlank() }
            ?: if (isImage) "shared_image_${index + 1}.jpg" else "shared_file_${index + 1}"
        var queriedSize: Long? = null
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                    }
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        queriedSize = cursor.getLong(sizeIdx)
                    }
                }
            }
        }

        val bytes = runCatching {
            resolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()

        if (bytes != null) {
            val attId = "att-${UUID.randomUUID()}"
            val safeFileName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "shared_${index + 1}" }
            val localCopy = File(sharedDir, "${attId}_$safeFileName")
            val copiedOk = runCatching {
                localCopy.writeBytes(bytes)
                true
            }.getOrDefault(false)

            val localPath = if (copiedOk) localCopy.absolutePath else null
            val previewUri = if (copiedOk) Uri.fromFile(localCopy).toString() else rawUri
            attachments += ChatAttachment(
                id = attId,
                name = displayName,
                mimeType = resolvedMime,
                sizeBytes = queriedSize ?: bytes.size.toLong(),
                isImage = isImage,
                previewUri = previewUri,
                localFilePath = localPath,
            )
            bytesMap[attId] = bytes
        }
    }

    return StagedShareReadResult(attachments = attachments, bytesMap = bytesMap)
}

private fun buildUniversalSearchActions(
    context: Context,
    state: AppUiState,
    repository: HermesRepository,
    onNavigate: (ScreenRoute) -> Unit,
    onOpenUpdateSheet: () -> Unit,
): List<UniversalSearchAction> {
    if (!state.settings.universalSearchEnabled) return emptyList()
    val s = state.settings
    val themeLabel = when (s.themeMode) {
        ThemeMode.SYSTEM -> context.getString(R.string.settings_theme_auto)
        ThemeMode.DARK -> context.getString(R.string.settings_theme_dark)
        ThemeMode.LIGHT -> context.getString(R.string.settings_theme_light)
    }
    return listOf(
        UniversalSearchAction(
            id = "appearance",
            title = context.getString(R.string.settings_appearance),
            subtitle = context.getString(R.string.search_action_appearance_subtitle),
            keywords = "theme dark light auto appearance visor tokens cost metrics tema oscuro claro modo",
            badge = themeLabel,
            onInvoke = { onNavigate(ScreenRoute.Settings(SettingsSection.APPEARANCE)) },
        ),
        UniversalSearchAction(
            id = "notifications_toggle",
            title = context.getString(R.string.connect_private_notifications),
            subtitle = context.getString(
                if (s.privateNotificationsEnabled) {
                    R.string.search_action_notifications_enabled
                } else {
                    R.string.search_action_notifications_muted
                },
            ),
            keywords = "notifications alerts mute notificaciones alertas silencio",
            isToggle = true,
            checked = s.privateNotificationsEnabled,
            dismissOnInvoke = false,
            onInvoke = { repository.togglePrivateNotifications(!s.privateNotificationsEnabled) },
        ),
        UniversalSearchAction(
            id = "notifications_sync",
            title = context.getString(R.string.settings_notifications_sync),
            subtitle = context.getString(R.string.search_action_notifications_sync_subtitle),
            keywords = "notifications sync quiet live background agents notificaciones sincronizar",
            onInvoke = { onNavigate(ScreenRoute.Settings(SettingsSection.NOTIFICATIONS)) },
        ),
        UniversalSearchAction(
            id = "voice_stt",
            title = context.getString(R.string.search_action_voice_title),
            subtitle = context.getString(
                if (s.sttEngineMode == dev.hermes.android.core.model.SttEngineMode.ON_DEVICE_PARAKEET) {
                    R.string.search_action_voice_parakeet
                } else {
                    R.string.search_action_voice_server
                },
            ),
            keywords = "voice speech stt parakeet offline audio transcripcion voz microfono",
            onInvoke = { onNavigate(ScreenRoute.Settings(SettingsSection.VOICE)) },
        ),
        UniversalSearchAction(
            id = "universal_search",
            title = context.getString(R.string.settings_universal_search),
            subtitle = context.getString(R.string.search_action_universal_search_subtitle),
            keywords = "universal search spotlight buscar configuracion ajustes",
            isToggle = true,
            checked = s.universalSearchEnabled,
            dismissOnInvoke = false,
            onInvoke = { repository.setUniversalSearchEnabled(!s.universalSearchEnabled) },
        ),
        UniversalSearchAction(
            id = "module_groups",
            title = context.getString(R.string.search_action_module_groups_title),
            subtitle = context.getString(R.string.settings_module_groups_desc),
            keywords = "groups group chats workspace grupos salas",
            isToggle = true,
            checked = s.showGroups,
            dismissOnInvoke = false,
            onInvoke = { repository.setShowGroups(!s.showGroups) },
        ),
        UniversalSearchAction(
            id = "module_projects",
            title = context.getString(R.string.search_action_module_projects_title),
            subtitle = context.getString(R.string.search_action_module_projects_subtitle),
            keywords = "projects workspace proyectos",
            isToggle = true,
            checked = s.showProjects,
            dismissOnInvoke = false,
            onInvoke = { repository.setShowProjects(!s.showProjects) },
        ),
        UniversalSearchAction(
            id = "module_kanban",
            title = context.getString(R.string.settings_module_kanban),
            subtitle = context.getString(R.string.settings_module_kanban_desc),
            keywords = "kanban board tablero tareas projects",
            isToggle = true,
            checked = s.showKanban,
            dismissOnInvoke = false,
            onInvoke = { repository.setShowKanban(!s.showKanban) },
        ),
        UniversalSearchAction(
            id = "module_routines",
            title = context.getString(R.string.search_action_module_routines_title),
            subtitle = context.getString(R.string.settings_module_routines_desc),
            keywords = "routines cron schedule rutinas programadas",
            isToggle = true,
            checked = s.showRoutines,
            dismissOnInvoke = false,
            onInvoke = { repository.setShowRoutines(!s.showRoutines) },
        ),
        UniversalSearchAction(
            id = "module_agent_tags",
            title = context.getString(R.string.settings_module_agent_tags),
            subtitle = context.getString(R.string.settings_module_agent_tags_desc),
            keywords = "agent technical tags model skills etiquetas modelo",
            isToggle = true,
            checked = s.showAgentTechnicalTags,
            dismissOnInvoke = false,
            onInvoke = { repository.setShowAgentTechnicalTags(!s.showAgentTechnicalTags) },
        ),
        UniversalSearchAction(
            id = "phone_capabilities",
            title = context.getString(R.string.settings_phone_capabilities),
            subtitle = context.getString(R.string.search_action_capabilities_subtitle, s.enabledCapabilities.size),
            keywords = "phone capabilities alarms timers reminders calendar alarmas temporizador calendario",
            onInvoke = { onNavigate(ScreenRoute.Settings(SettingsSection.CAPABILITIES)) },
        ),
        UniversalSearchAction(
            id = "connection",
            title = context.getString(R.string.search_action_connection_title),
            subtitle = s.serverUrl.ifBlank { context.getString(R.string.search_action_connection_subtitle) },
            keywords = "server connection connect qr host disconnect servidor conectar",
            onInvoke = { onNavigate(ScreenRoute.Connect) },
        ),
        UniversalSearchAction(
            id = "updates",
            title = if (state.availableUpdate != null) {
                context.getString(R.string.search_action_install_update, state.availableUpdate!!.versionTag)
            } else {
                context.getString(R.string.search_action_check_updates)
            },
            subtitle = context.getString(R.string.settings_version_format, dev.hermes.android.BuildConfig.VERSION_NAME),
            keywords = "update version changelog upgrade actualizar",
            onInvoke = {
                if (state.availableUpdate != null) {
                    onOpenUpdateSheet()
                } else {
                    repository.checkForUpdates(force = true)
                    onNavigate(ScreenRoute.Settings())
                }
            },
        ),
        UniversalSearchAction(
            id = "open_settings",
            title = context.getString(R.string.action_open_settings),
            subtitle = context.getString(R.string.search_action_open_settings_subtitle),
            keywords = "settings preferences configuracion ajustes",
            onInvoke = { onNavigate(ScreenRoute.Settings()) },
        ),
    )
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
    "went wrong",
    "try again",
    "too large",
    "exceeds",
    "limit",
    "algo salió mal",
    "intenta de nuevo",
)

internal fun isErrorToast(message: String): Boolean {
    val lower = message.lowercase()
    return ERROR_TOAST_KEYWORDS.any { keyword -> lower.contains(keyword) }
}
