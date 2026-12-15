package dev.hermes.android.data

import android.content.Context
import dev.hermes.android.BuildConfig
import dev.hermes.android.R
import dev.hermes.android.audio.AndroidAudioInputSource
import dev.hermes.android.audio.AndroidAudioOutputSink
import dev.hermes.android.audio.GatewayVoiceStreamTransport
import dev.hermes.android.audio.ParakeetModelState
import dev.hermes.android.audio.ParakeetOnDeviceStt
import dev.hermes.android.audio.VoiceEngineState
import dev.hermes.android.audio.VoiceNotePlayer
import dev.hermes.android.audio.VoicePhase
import dev.hermes.android.audio.RecordedVoiceClip
import dev.hermes.android.audio.VoiceStreamEngine
import dev.hermes.android.capabilities.HttpDeviceConnectorClient
import dev.hermes.android.capabilities.PhoneCapabilitiesBridge
import dev.hermes.android.core.database.CachedMessageSearchHit
import dev.hermes.android.core.database.HermesLocalCache
import dev.hermes.android.core.database.OutboxMessage
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.AgentProfileDetails
import dev.hermes.android.core.model.AgentSessionSummary
import dev.hermes.android.core.model.ApprovalChoice
import dev.hermes.android.core.model.ApprovalRequest
import dev.hermes.android.core.model.AuthMode
import dev.hermes.android.core.model.AuthSession
import dev.hermes.android.core.model.BackgroundSyncMode
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.BusySendBehavior
import dev.hermes.android.core.model.ChatAttachment
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.model.ConnectionTestFeedback
import dev.hermes.android.core.model.GroupMemberStatus
import dev.hermes.android.core.model.GroupPendingRetryAction
import dev.hermes.android.core.model.GroupRoom
import dev.hermes.android.core.model.HermesProject
import dev.hermes.android.core.model.HermesRoutine
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.HomeListItem
import dev.hermes.android.core.model.KanbanBoardSummary
import dev.hermes.android.core.model.KanbanStage
import dev.hermes.android.core.model.KanbanTask
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.NotificationScope
import dev.hermes.android.core.model.OutboxStatus
import dev.hermes.android.core.model.PhoneCapabilityKind
import dev.hermes.android.core.model.PinnedEntry
import dev.hermes.android.core.model.ProjectKanbanState
import dev.hermes.android.core.model.ProjectSessionSummary
import dev.hermes.android.core.model.QueuedFollowUp
import dev.hermes.android.core.model.RiskLevel
import dev.hermes.android.core.model.RoutineRunRecord
import dev.hermes.android.core.model.RoutineStatus
import dev.hermes.android.core.model.SavedServerEntry
import dev.hermes.android.core.model.SttEngineMode
import dev.hermes.android.core.model.ToolStep
import dev.hermes.android.core.model.VoiceNoteData
import dev.hermes.android.core.protocol.AuthProviderDto
import dev.hermes.android.core.protocol.GroupPendingApprovalAction
import dev.hermes.android.core.protocol.HermesGatewayClient
import dev.hermes.android.core.protocol.HermesGatewayEvent
import dev.hermes.android.core.protocol.HermesHttpClient
import dev.hermes.android.core.protocol.HermesRoutinesKanbanParser
import dev.hermes.android.core.protocol.ResumedMessageDto
import dev.hermes.android.core.protocol.TokenProvider
import dev.hermes.android.core.protocol.parseGroupState
import dev.hermes.android.core.updater.GitHubReleaseUpdater
import dev.hermes.android.core.updater.ReleaseChangelogEntry
import dev.hermes.android.core.updater.ReleaseInfo
import dev.hermes.android.core.updater.UpdateCheckResult
import dev.hermes.android.core.updater.UpdateDownloadState
import dev.hermes.android.notifications.HermesSessionService
import dev.hermes.android.notifications.NotificationHandler
import dev.hermes.android.notifications.ParsedPushNotification
import dev.hermes.android.notifications.registerUnifiedPushIfAvailable
import dev.hermes.android.security.ConnectorKeyBundle
import dev.hermes.android.security.PkceAuthManager
import dev.hermes.android.security.TinkTokenVault
import dev.hermes.android.security.TokenVault
import dev.hermes.android.security.VaultTokenProvider
import dev.hermes.android.widget.DoomieTalkWidget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import org.unifiedpush.android.connector.UnifiedPush
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

data class ConnectProgressStep(
    val id: String,
    val label: String,
    val isDone: Boolean = false,
    val isActive: Boolean = false,
    val error: String? = null,
)

data class InAppAlertBanner(
    val id: String,
    val sessionKey: String,
    val agentId: String?,
    val title: String,
    val body: String,
    val accentHex: Long,
    val buddyShape: BuddyShape,
    val isApproval: Boolean = false,
)

/**
 * Isolated high-frequency live-streaming overlay for a single active agent turn.
 * Emitted on a coalesced ~40ms cadence via [HermesRepository.liveStreams] so only the active
 * streaming message leaf composable recomposes while unrelated [AppUiState] consumers stay idle.
 */
@androidx.compose.runtime.Immutable
data class LiveStreamSnapshot(
    val sessionId: String,
    val messageId: String,
    val text: String = "",
    val thinkingText: String = "",
    val isThinking: Boolean = true,
    val mood: BuddyMood = BuddyMood.THINKING,
    val activeToolLabel: String? = null,
)

typealias HermesUiState = AppUiState

data class AppUiState(
    val isHydrated: Boolean = false,
    val settings: StoredSettings = StoredSettings(),
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val isReconnecting: Boolean = false,
    val connectionTestStatus: String? = null,
    val connectionTestFeedback: ConnectionTestFeedback? = null,
    val isConnectingFlow: Boolean = false,
    val connectSteps: List<ConnectProgressStep> = emptyList(),
    val authProviders: List<AuthProviderDto> = emptyList(),
    val connectorAvailable: Boolean = false,
    val savedServers: List<SavedServerEntry> = emptyList(),
    val agents: List<AgentProfile> = emptyList(),
    val profileDetails: Map<String, AgentProfileDetails> = emptyMap(),
    val agentSessions: Map<String, List<AgentSessionSummary>> = emptyMap(),
    val isLoadingAgentSessions: Boolean = false,
    val isSavingProfile: Boolean = false,
    val profileSaveCounter: Int = 0,
    val groups: List<GroupRoom> = emptyList(),
    val projects: List<HermesProject> = emptyList(),
    val projectSessions: Map<String, List<ProjectSessionSummary>> = emptyMap(),
    val routines: List<HermesRoutine> = emptyList(),
    val isLoadingRoutines: Boolean = false,
    val isRefreshingHome: Boolean = false,
    val runningRoutineIds: Set<String> = emptySet(),
    val projectKanban: Map<String, ProjectKanbanState> = emptyMap(),
    val kanbanBoards: List<KanbanBoardSummary> = emptyList(),
    val sessions: Map<String, ChatSession> = emptyMap(),
    val stagedKanbanTasksBySession: Map<String, List<dev.hermes.android.ui.chat.StagedKanbanTask>> = emptyMap(),
    val voiceState: VoiceEngineState = VoiceEngineState(),
    val parakeetModelState: ParakeetModelState = ParakeetModelState.NotDownloaded,
    val isVoiceMuted: Boolean = false,
    val isLiveSttPreferred: Boolean = true,
    val activeVoiceAgentId: String? = null,
    val availableUpdate: ReleaseInfo? = null,
    val previewInstallRelease: ReleaseInfo? = null,
    val isCheckingPreviewRelease: Boolean = false,
    val previewInstallError: String? = null,
    val updateStatusMessage: String? = null,
    val updateDownloadState: UpdateDownloadState = UpdateDownloadState.Idle,
    val changelogEntries: List<ReleaseChangelogEntry> = emptyList(),
    val isLoadingChangelog: Boolean = false,
    val changelogError: String? = null,
    val toastMessage: String? = null,
    val inAppBanner: InAppAlertBanner? = null,
    val chatScrollPositions: Map<String, Pair<Int, Int>> = emptyMap(),
) {
    val isOfflineBannerVisible: Boolean
        get() = isHydrated &&
            settings.serverUrl.isNotBlank() &&
            !isConnectingFlow &&
            (connectionState is ConnectionState.Disconnected || connectionState is ConnectionState.Error)

    val defaultTalkAgent: AgentProfile
        get() = agents.firstOrNull { it.id == settings.defaultTalkAgentId }
            ?: agents.firstOrNull()
            ?: AgentProfile(
                id = settings.defaultTalkAgentId.ifBlank { "doomie" },
                displayName = settings.defaultTalkAgentName.ifBlank { "Doomie" },
            )

    fun buildHomeItems(): List<HomeListItem> {
        val pinned = settings.pinnedKeys
        val agentItems = agents.map { a ->
            val key = PinnedEntry.keyFor(HomeItemKind.AGENT, a.id)
            val live = sessions[key]
            val hasPending = a.hasPendingApproval ||
                live?.pendingApproval != null ||
                live?.pendingClarify != null ||
                live?.pendingSensitivePrompt != null
            val effectiveMood = when {
                hasPending -> BuddyMood.WAITING_APPROVAL
                live != null && live.activeMood != BuddyMood.IDLE -> live.activeMood
                else -> a.mood
            }
            val liveLastRealMsg = live?.messages?.lastOrNull { m ->
                m.text.isNotBlank() &&
                    !(m.author == MessageAuthor.USER && dev.hermes.android.core.model.SyntheticInternalEventClassifier.isSynthetic(m.text)) &&
                    !(m.author != MessageAuthor.USER && isIntentionalSilenceText(m.text)) &&
                    !(m.author == MessageAuthor.USER && (dev.hermes.android.core.model.InterAgentMessageParser.parse(m.text) != null || isInterAgentTriggerText(m.text)))
            }
            val livePreview = liveLastRealMsg?.text?.takeIf { it.isNotBlank() }
            val liveTailIsSilentOrRelay = live?.messages?.lastOrNull()?.let { tail ->
                (tail.author != MessageAuthor.USER && isIntentionalSilenceText(tail.text)) ||
                    (tail.author == MessageAuthor.USER && (dev.hermes.android.core.model.InterAgentMessageParser.parse(tail.text) != null || isInterAgentTriggerText(tail.text)))
            } == true
            val liveTimestamp = liveLastRealMsg?.timestampLabel?.takeIf { it.isNotBlank() }
            val hasConversation = a.lastSessionId != null ||
                a.canonicalSessionId != null ||
                !a.lastActiveIso.isNullOrBlank() ||
                !live?.messages.isNullOrEmpty()
            val resolvedTimestamp = if (hasConversation) {
                dev.hermes.android.core.model.TimestampFormat.formatSmartTimestamp(
                    liveTimestamp ?: if (liveTailIsSilentOrRelay) "" else (a.lastActiveIso ?: a.lastUpdatedLabel),
                )
            } else {
                dev.hermes.android.core.model.TimestampFormat.formatSmartTimestamp(a.lastUpdatedLabel)
            }
            val isMuted = !settings.isAgentNotificationsAllowed(a.id, defaultTalkAgent.id)
            val draft = settings.sessionDrafts[key]?.takeIf { it.isNotBlank() }
                ?.let { dev.hermes.android.core.model.PreviewTextFormatter.stripMarkdown(it) }
                ?.takeIf { it.isNotBlank() }
            val serverPreview = a.lastPreview.takeUnless { raw ->
                dev.hermes.android.core.model.SyntheticInternalEventClassifier.isSynthetic(raw) ||
                    isIntentionalSilenceText(raw) ||
                    isInterAgentTriggerText(raw) ||
                    dev.hermes.android.core.model.InterAgentMessageParser.parse(raw) != null ||
                    raw.trim().startsWith("Note from ", ignoreCase = true)
            }.orEmpty()
            val directPreview = (livePreview ?: serverPreview)
                .let { formatHomePreviewText(it, settings.showSilentAcknowledgements) }
            // Option 3: if an agent only has internal bot-to-bot notes and no direct conversation yet,
            // fall back cleanly to the agent's short role description instead of repeating "Note from ...".
            val cleanPreview = directPreview.ifBlank {
                dev.hermes.android.core.model.PreviewTextFormatter.stripMarkdown(a.description).trim()
            }
            val agentActivityMillis = if (liveTailIsSilentOrRelay) {
                dev.hermes.android.core.model.TimestampFormat.parseEpochMillis(liveTimestamp) ?: 0L
            } else {
                listOfNotNull(
                    dev.hermes.android.core.model.TimestampFormat.parseEpochMillis(a.lastActiveIso),
                    dev.hermes.android.core.model.TimestampFormat.parseEpochMillis(liveTimestamp),
                    dev.hermes.android.core.model.TimestampFormat.parseEpochMillis(a.lastUpdatedLabel),
                ).maxOrNull() ?: 0L
            }
            HomeListItem(
                key = key,
                kind = HomeItemKind.AGENT,
                targetId = a.id,
                title = a.displayName,
                preview = cleanPreview,
                timestampLabel = resolvedTimestamp,
                unreadCount = a.unreadCount,
                isPinned = key in pinned,
                hasPendingApproval = hasPending,
                mood = effectiveMood,
                accentHex = a.accentHex,
                visorHex = a.visorHex,
                buddyShape = a.buddyShape,
                isMuted = isMuted,
                draftPreview = draft,
                lastActivityEpochMillis = agentActivityMillis,
            )
        }
        val groupItems = groups.map { g ->
            val key = PinnedEntry.keyFor(HomeItemKind.GROUP, g.id)
            val live = sessions[key]
            val duo = dev.hermes.android.core.model.resolveGroupDuo(
                groupTitle = g.name,
                memberIds = g.memberIds,
                memberStatuses = live?.groupMembers.orEmpty().ifEmpty { g.memberStatuses },
                allAgents = agents,
                seedId = g.id,
            )
            val firstColor = duo.primaryAccentHex
            val secondColor = duo.secondaryAccentHex
            val firstVisor = duo.primaryVisorHex
            val secondVisor = duo.secondaryVisorHex
            val firstShape = duo.primaryShape
            val secondShape = duo.secondaryShape
            val hasApproval = live?.pendingApproval != null ||
                live?.pendingClarify != null ||
                live?.pendingSensitivePrompt != null ||
                g.memberStatuses.any { it.mood == BuddyMood.WAITING_APPROVAL }
            val effectiveMood = when {
                hasApproval -> BuddyMood.WAITING_APPROVAL
                g.isActive || live?.isStreaming == true -> BuddyMood.SPEAKING
                else -> BuddyMood.IDLE
            }
            val livePreview = live?.messages
                ?.lastOrNull { m ->
                    m.text.isNotBlank() &&
                        !(m.author == MessageAuthor.USER && dev.hermes.android.core.model.SyntheticInternalEventClassifier.isSynthetic(m.text)) &&
                        (settings.showSilentAcknowledgements || !(m.author != MessageAuthor.USER && isIntentionalSilenceText(m.text)))
                }
                ?.text
                ?.takeIf { it.isNotBlank() }
            val liveLastRealGroupMsg = live?.messages?.lastOrNull { m ->
                m.text.isNotBlank() &&
                    !(m.author == MessageAuthor.USER && dev.hermes.android.core.model.SyntheticInternalEventClassifier.isSynthetic(m.text)) &&
                    !(m.author != MessageAuthor.USER && isIntentionalSilenceText(m.text)) &&
                    !(m.author == MessageAuthor.USER && dev.hermes.android.core.model.InterAgentMessageParser.parse(m.text)?.noReplyNeeded == true)
            }
            val liveGroupTailIsSilent = live?.messages?.lastOrNull()?.let { tail ->
                (tail.author != MessageAuthor.USER && isIntentionalSilenceText(tail.text)) ||
                    (tail.author == MessageAuthor.USER && dev.hermes.android.core.model.InterAgentMessageParser.parse(tail.text)?.noReplyNeeded == true)
            } == true
            val liveTimestamp = liveLastRealGroupMsg?.timestampLabel?.takeIf { it.isNotBlank() }
            val groupDraft = settings.sessionDrafts[key]?.takeIf { it.isNotBlank() }
                ?.let { dev.hermes.android.core.model.PreviewTextFormatter.stripMarkdown(it) }
                ?.takeIf { it.isNotBlank() }
            val serverGroupPreview = g.lastPreview.takeUnless {
                dev.hermes.android.core.model.SyntheticInternalEventClassifier.isSynthetic(it)
            }.orEmpty()
            val rawGroupPreview = livePreview ?: serverGroupPreview
            val cleanGroupPreview = formatHomePreviewText(rawGroupPreview, settings.showSilentAcknowledgements)
            val groupActivityMillis = if (liveGroupTailIsSilent) {
                dev.hermes.android.core.model.TimestampFormat.parseEpochMillis(liveTimestamp) ?: 0L
            } else {
                listOfNotNull(
                    dev.hermes.android.core.model.TimestampFormat.parseEpochMillis(g.lastActiveIso),
                    dev.hermes.android.core.model.TimestampFormat.parseEpochMillis(liveTimestamp),
                    dev.hermes.android.core.model.TimestampFormat.parseEpochMillis(g.lastUpdatedLabel),
                ).maxOrNull() ?: 0L
            }
            HomeListItem(
                key = key,
                kind = HomeItemKind.GROUP,
                targetId = g.id,
                title = g.name,
                preview = cleanGroupPreview,
                timestampLabel = dev.hermes.android.core.model.TimestampFormat.formatSmartTimestamp(
                    liveTimestamp ?: g.lastActiveIso ?: g.lastUpdatedLabel,
                ),
                badgeText = "${g.memberIds.size} agents",
                unreadCount = g.unreadCount,
                isPinned = key in pinned,
                hasPendingApproval = hasApproval,
                mood = effectiveMood,
                accentHex = firstColor,
                secondaryAccentHex = secondColor,
                visorHex = firstVisor,
                secondaryVisorHex = secondVisor,
                buddyShape = firstShape,
                secondaryBuddyShape = secondShape,
                draftPreview = groupDraft,
                lastActivityEpochMillis = groupActivityMillis,
            )
        }
        val projectItems = projects.map { p ->
            val key = PinnedEntry.keyFor(HomeItemKind.PROJECT, p.id)
            val projAgent = agents.firstOrNull { it.id == p.agentProfileId }
            val kanban = if (settings.showKanban) projectKanban[p.id] else null
            val running = kanban?.runningCount ?: 0
            val blocked = kanban?.blockedCount ?: 0
            val cleanProjLast = dev.hermes.android.core.model.PreviewTextFormatter.stripMarkdown(p.lastPreview)
            val preview = buildString {
                if (p.sessionCount > 0) {
                    append("${p.sessionCount} ${if (p.sessionCount == 1) "chat" else "chats"}")
                }
                if (running > 0) {
                    if (isNotEmpty()) append(" · ")
                    append("$running running")
                }
                if (blocked > 0) {
                    if (isNotEmpty()) append(" · ")
                    append("$blocked blocked")
                }
                if (isEmpty()) {
                    append(cleanProjLast.ifBlank { "Workspace" })
                } else if (running == 0 && blocked == 0 && cleanProjLast.isNotBlank()) {
                    append(" · $cleanProjLast")
                }
            }
            val projectSessionMillis = sessions.values
                .asSequence()
                .filter { it.projectId == p.id }
                .mapNotNull { sess ->
                    dev.hermes.android.core.model.TimestampFormat.parseEpochMillis(
                        sess.messages.lastOrNull()?.timestampLabel,
                    )
                }
                .maxOrNull()
            val projectActivityMillis = listOfNotNull(
                dev.hermes.android.core.model.TimestampFormat.parseEpochMillis(p.lastActiveIso),
                projectSessionMillis,
                dev.hermes.android.core.model.TimestampFormat.parseEpochMillis(p.lastUpdatedLabel),
            ).maxOrNull() ?: 0L
            HomeListItem(
                key = key,
                kind = HomeItemKind.PROJECT,
                targetId = p.id,
                title = p.label,
                preview = preview,
                timestampLabel = dev.hermes.android.core.model.TimestampFormat.formatSmartTimestamp(
                    p.lastActiveIso ?: p.lastUpdatedLabel,
                ),
                badgeText = p.branch,
                unreadCount = p.unreadCount,
                isPinned = key in pinned,
                accentHex = p.accentHex,
                visorHex = projAgent?.visorHex ?: dev.hermes.android.core.model.DEFAULT_BUDDY_VISOR_HEX,
                buddyShape = projAgent?.buddyShape ?: BuddyShape.defaultFor(p.agentProfileId),
                lastActivityEpochMillis = projectActivityMillis,
            )
        }
        return agentItems + groupItems + projectItems
    }
}

class HermesRepository(
    private val context: Context,
    private val prefs: PreferencesStore = PreferencesStore(context),
    private val localCache: HermesLocalCache = HermesLocalCache(context),
    private val tokenVault: TokenVault = TinkTokenVault(context),
    httpClient: HermesHttpClient? = null,
    pkceAuthManager: PkceAuthManager? = null,
    gateway: HermesGatewayClient? = null,
    voiceEngine: VoiceStreamEngine? = null,
    parakeetStt: ParakeetOnDeviceStt? = null,
    capabilitiesBridge: PhoneCapabilitiesBridge? = null,
    private val updater: GitHubReleaseUpdater = GitHubReleaseUpdater(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    notificationHandler: NotificationHandler? = null,
) {
    private lateinit var resolvedPkceAuthManager: PkceAuthManager

    private val httpClient: HermesHttpClient = httpClient ?: HermesHttpClient(
        tokenProvider = VaultTokenProvider(tokenVault) {
            if (::resolvedPkceAuthManager.isInitialized) resolvedPkceAuthManager else null
        },
    )

    private val pkceAuthManager: PkceAuthManager = (pkceAuthManager ?: PkceAuthManager(this.httpClient, tokenVault))
        .also { resolvedPkceAuthManager = it }

    private val gateway: HermesGatewayClient = gateway ?: HermesGatewayClient(
        httpClient = this.httpClient,
        appVersion = BuildConfig.VERSION_NAME,
        tokenProvider = VaultTokenProvider(tokenVault) { this.pkceAuthManager },
    )

    private val parakeetStt: ParakeetOnDeviceStt = parakeetStt ?: ParakeetOnDeviceStt(
        context = context,
        ioDispatcher = ioDispatcher,
    )

    private val voiceEngine: VoiceStreamEngine = voiceEngine ?: VoiceStreamEngine(
        audioInput = AndroidAudioInputSource(context),
        audioOutput = AndroidAudioOutputSink(context),
        transport = GatewayVoiceStreamTransport(
            httpClient = this.httpClient,
            gatewayClient = this.gateway,
            tokenProvider = VaultTokenProvider(tokenVault) { this.pkceAuthManager },
        ),
        ioDispatcher = ioDispatcher,
        onDeviceTranscriber = this.parakeetStt::transcribePcm16,
        context = context,
    )

    private val capabilitiesBridge: PhoneCapabilitiesBridge = capabilitiesBridge ?: PhoneCapabilitiesBridge(
        context = context,
        preferencesStore = prefs,
        tokenVault = tokenVault,
        connectorClient = HttpDeviceConnectorClient(this.httpClient),
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val ttsDispatcher = ioDispatcher.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    /**
     * High-frequency live voice metering flow (micRms & amplitudeBars at ~30–60Hz).
     * Consumed strictly by isolated leaf composables (recording bar waveform & active header
     * avatar) so recording NEVER triggers full-app or Chat LazyColumn recompositions.
     */
    val voiceMeterState: StateFlow<VoiceEngineState> get() = voiceEngine.state

    /**
     * Isolated coalesced live-streaming flow keyed by server `sessionId`.
     * Consumed strictly by the active streaming agent message row (and auto-scroll collector)
     * so rapid 1-token WebSocket deltas never copy [AppUiState] or recompose settled history.
     */
    private val _liveStreams = MutableStateFlow<Map<String, LiveStreamSnapshot>>(emptyMap())
    val liveStreams: StateFlow<Map<String, LiveStreamSnapshot>> = _liveStreams.asStateFlow()

    private class ActiveStreamBuffer(
        val sessionId: String,
        var messageId: String,
        val textBuilder: StringBuilder = StringBuilder(256),
        val thinkingBuilder: StringBuilder = StringBuilder(128),
        var hasVisibleText: Boolean = false,
        var hasHandedOffTextToUi: Boolean = false,
        var hasDirtyUi: Boolean = false,
        var hasDirtyState: Boolean = false,
        var lastUiEmitMonoMs: Long = 0L,
        var lastStateSyncMonoMs: Long = 0L,
        var lastSeq: Long? = null,
        var mood: BuddyMood = BuddyMood.THINKING,
        var activeToolLabel: String? = null,
        var uiFlushJob: Job? = null,
        var stateSyncJob: Job? = null,
    )

    private data class DrainedStreamBuffer(
        val messageId: String,
        val text: String,
        val thinkingText: String,
        val lastSeq: Long?,
    )

    private val streamLock = Any()
    private val activeStreamBuffers = HashMap<String, ActiveStreamBuffer>()

    private fun monotonicNowMs(): Long = System.nanoTime() / 1_000_000L

    private val stagedAttachmentBytes = ConcurrentHashMap<String, ByteArray>()
    private val outboxFlushMutex = Mutex()
    private val chatScrollPositionsMap = ConcurrentHashMap<String, Pair<Int, Int>>()
    private val liveSessionDrafts = ConcurrentHashMap<String, String>()
    private val _sessionDrafts = MutableStateFlow<Map<String, String>>(emptyMap())
    val sessionDrafts: StateFlow<Map<String, String>> = _sessionDrafts.asStateFlow()
    private val pendingDraftWrites = ConcurrentHashMap<String, Pair<Long, String>>()
    private val draftPersistJobs = ConcurrentHashMap<String, Job>()
    private val draftWriteGeneration = java.util.concurrent.atomic.AtomicLong(0L)
    private val lastBackgroundServiceTarget = java.util.concurrent.atomic.AtomicReference<Pair<Boolean, String?>?>(null)
    private val pendingPushPairAfterUnifiedPush = AtomicBoolean(false)
    private val appInForeground = AtomicBoolean(false)
    private val initialCanonicalSyncComplete = AtomicBoolean(false)
    private val explicitlySelectedSessionIds = ConcurrentHashMap<String, String>()
    private val lastNotifiedSignatures = ConcurrentHashMap<String, String>()
    private val activeGroupPollJobs = ConcurrentHashMap<String, Job>()
    private val groupRefreshMutexes = ConcurrentHashMap<String, Mutex>()
    private val pendingGroupApprovalsByRoom = ConcurrentHashMap<String, List<GroupPendingApprovalAction>>()
    private val staleRefreshTimestamps = ConcurrentHashMap<String, Long>()
    private val directNotificationHandler: NotificationHandler by lazy {
        notificationHandler ?: NotificationHandler(context.applicationContext, tokenVault = tokenVault)
    }

    @Volatile
    private var activeChatSessionKey: String? = null

    @Volatile
    private var lastConnectedServerUrl: String? = null

    @Volatile
    private var explicitConnectStarted: Boolean = false

    @Volatile
    private var manualDisconnectRequested: Boolean = false

    @Volatile
    private var hasConnectedOnce: Boolean = false

    @Volatile
    private var connectJob: Job? = null

    @Volatile
    private var inspectJob: Job? = null

    @Volatile
    private var updateDownloadJob: Job? = null

    @Volatile
    private var activeVoiceSpeakSessionId: String? = null

    @Volatile
    private var activeVoiceSubmitJob: Job? = null

    init {
        this.gateway.configureSyncHooks(
            watermarkProvider = { runCatching { localCache.getWatermarksMap() }.getOrDefault(emptyMap()) },
            cachedReplayEpochProvider = { runCatching { localCache.getCachedReplayEpoch() }.getOrNull() },
            onReplayEpochChanged = { _ -> runCatching { localCache.clearWatermarks() } },
            onWatermarkUpdated = { sessionId, seq, replayEpoch ->
                runCatching { localCache.updateWatermark(sessionId, seq, replayEpoch) }
            },
            onReconnectRehydrate = { _ ->
                refreshCatalogInternal()
                refreshOpenGroupSessionsInternal()
                refreshActiveProjectsInternal()
                flushOfflineOutbox()
            },
        )

        scope.launch {
            var hydratedSettingsOnce = false
            prefs.settingsFlow.collect { stored ->
                dev.hermes.android.core.model.TimestampFormat.use24HourClock =
                    stored.timeFormatMode == dev.hermes.android.core.model.TimeFormatMode.TWENTY_FOUR_HOUR
                dev.hermes.android.ui.theme.MintHaptics.isEnabled = stored.hapticFeedbackEnabled
                stored.lastNotifiedSignatures.forEach { (k, v) ->
                    lastNotifiedSignatures.putIfAbsent(k, v)
                }
                val mergedDrafts = stored.sessionDrafts.toMutableMap()
                // Preserve in-memory live drafts and pending off-thread writes so DataStore echoes
                // never overwrite newer keystrokes or trigger redundant AppUiState updates.
                liveSessionDrafts.forEach { (key, liveText) ->
                    if (liveText.isBlank()) {
                        mergedDrafts.remove(key)
                    } else {
                        mergedDrafts[key] = liveText
                    }
                }
                pendingDraftWrites.forEach { (key, entry) ->
                    val pendingText = entry.second
                    if (pendingText.isBlank()) {
                        mergedDrafts.remove(key)
                    } else {
                        mergedDrafts[key] = pendingText
                    }
                }
                stored.sessionDrafts.forEach { (key, text) ->
                    if (!pendingDraftWrites.containsKey(key) && !liveSessionDrafts.containsKey(key) && text.isNotBlank()) {
                        liveSessionDrafts[key] = text
                    }
                }
                _sessionDrafts.value = mergedDrafts.toMap()

                var nonDraftSettingsChanged = !hydratedSettingsOnce
                _state.update { current ->
                    val activeKey = activeChatSessionKey
                    val uiDrafts = if (hydratedSettingsOnce && !activeKey.isNullOrBlank()) {
                        val existingActive = current.settings.sessionDrafts[activeKey]
                        if (existingActive == null) {
                            mergedDrafts - activeKey
                        } else {
                            mergedDrafts + (activeKey to existingActive)
                        }
                    } else {
                        mergedDrafts.toMap()
                    }
                    val effectiveStored = stored.copy(sessionDrafts = uiDrafts)
                    if (current.settings == effectiveStored && current.savedServers == effectiveStored.savedServers) {
                        current
                    } else {
                        if (current.settings.copy(sessionDrafts = emptyMap()) !=
                            effectiveStored.copy(sessionDrafts = emptyMap()) ||
                            current.savedServers != effectiveStored.savedServers
                        ) {
                            nonDraftSettingsChanged = true
                        }
                        current.copy(
                            settings = effectiveStored,
                            savedServers = effectiveStored.savedServers,
                        )
                    }
                }
                hydratedSettingsOnce = true
                if (nonDraftSettingsChanged) {
                    syncBackgroundServiceState()
                }
                if (pendingPushPairAfterUnifiedPush.get() && isValidPushRelayUrl(stored.pushRelayUrl)) {
                    if (pendingPushPairAfterUnifiedPush.compareAndSet(true, false)) {
                        togglePrivateNotifications(enabled = true, relayUrl = stored.pushRelayUrl)
                    }
                }
            }
        }
        scope.launch {
            this@HermesRepository.gateway.connectionState.collect { conn ->
                val current = _state.value
                val hasServer = current.settings.serverUrl.isNotBlank()
                val reconnecting = when (conn) {
                    is ConnectionState.Connected -> {
                        hasConnectedOnce = true
                        manualDisconnectRequested = false
                        false
                    }
                    is ConnectionState.Disconnected -> false
                    is ConnectionState.Connecting -> !current.isConnectingFlow && hasServer && hasConnectedOnce
                    is ConnectionState.Error -> !current.isConnectingFlow && hasServer && hasConnectedOnce && !manualDisconnectRequested
                }
                _state.update {
                    it.copy(
                        connectionState = conn,
                        isReconnecting = reconnecting,
                    )
                }
                syncBackgroundServiceState()
                if (conn is ConnectionState.Connected) {
                    scope.launch(ioDispatcher) {
                        flushOfflineOutbox()
                    }
                }
            }
        }
        scope.launch {
            this@HermesRepository.gateway.events.collect(::handleGatewayEvent)
        }
        scope.launch {
            this@HermesRepository.voiceEngine.state.collect { vState ->
                // Strip high-frequency metering fields (micRms / amplitudeBars) from root AppUiState
                // so active recording only emits on lifecycle phase/transcript/error transitions.
                val structural = vState.copy(micRms = 0f, amplitudeBars = emptyList())
                if (_state.value.voiceState != structural) {
                    _state.update { it.copy(voiceState = structural) }
                }
            }
        }
        scope.launch {
            this@HermesRepository.parakeetStt.modelState.collect { pState ->
                _state.update { it.copy(parakeetModelState = pState) }
            }
        }

        // Hydrate Room + TokenVault + DataStore on init, then auto-reconnect & check updates if paired
        scope.launch(ioDispatcher) {
            runCatching { prefs.stripLegacyKeys() }
            val initialPrefs = runCatching { prefs.settingsFlow.first() }.getOrDefault(StoredSettings())
            dev.hermes.android.core.model.TimestampFormat.use24HourClock =
                initialPrefs.timeFormatMode == dev.hermes.android.core.model.TimeFormatMode.TWENTY_FOUR_HOUR
            dev.hermes.android.ui.theme.MintHaptics.isEnabled = initialPrefs.hapticFeedbackEnabled
            val authSession = runCatching { tokenVault.getAuthSession() }.getOrNull()
            val snapshot = runCatching { localCache.loadSnapshot() }.getOrNull()
            val shouldAutoConnect = initialPrefs.serverUrl.isNotBlank() &&
                !explicitConnectStarted &&
                lastConnectedServerUrl == null
            if (lastConnectedServerUrl == null) {
                lastConnectedServerUrl = initialPrefs.serverUrl.takeIf { it.isNotBlank() }
            }

            val hydratedSessions = snapshot?.sessions.orEmpty().mapValues { (_, sess) ->
                // Clean any legacy zombie steer-*, vn-*, or u-* messages left behind by older versions
                // (e.g., old silent-failed 0:21 voice notes with empty text and no active outbox status)
                val cleanedMsgs = sess.messages.mapNotNull { m ->
                    val isZombieSteer = m.isSteer && m.id.startsWith("steer-") && m.seq == 0L &&
                        (sess.kind == HomeItemKind.GROUP || !sess.isStreaming)
                    if (isZombieSteer) return@mapNotNull null

                    val hasActiveOutbox = m.outboxStatus == OutboxStatus.PENDING ||
                        m.outboxStatus == OutboxStatus.FAILED ||
                        m.isPendingSend
                    val isOrphanedVoiceNote = m.author == MessageAuthor.USER &&
                        m.voiceNote != null &&
                        m.id.startsWith("vn-") &&
                        m.seq == 0L &&
                        !hasActiveOutbox &&
                        m.text.isBlank() &&
                        m.voiceNote?.transcript.isNullOrBlank()
                    if (isOrphanedVoiceNote) return@mapNotNull null

                    // Never leave a dead isTranscribing spinner across cold restarts
                    if (m.voiceNote?.isTranscribing == true) {
                        val vn = m.voiceNote!!
                        if (!hasActiveOutbox && m.text.isBlank() && vn.transcript.isNullOrBlank()) {
                            return@mapNotNull null
                        }
                        m.copy(voiceNote = vn.copy(isTranscribing = false))
                    } else {
                        m
                    }
                }
                val normalizedMood = if (sess.activeMood == BuddyMood.HAPPY ||
                    sess.activeMood == BuddyMood.THINKING ||
                    sess.activeMood == BuddyMood.SPEAKING ||
                    sess.activeMood == BuddyMood.USING_TOOL
                ) {
                    BuddyMood.IDLE
                } else {
                    sess.activeMood
                }
                if (cleanedMsgs != sess.messages || sess.isStreaming || normalizedMood != sess.activeMood) {
                    sess.copy(messages = cleanedMsgs, isStreaming = false, activeMood = normalizedMood)
                } else {
                    sess
                }
            }
            hydratedSessions.values.forEach { s ->
                this@HermesRepository.gateway.trackSession(s.id, s.agentProfileId)
            }

            // Clean up orphaned voice-note WAV files and stale SENT outbox records
            val activeVoicePaths = hydratedSessions.values
                .flatMap { it.messages }
                .mapNotNull { it.voiceNote?.localAudioPath?.takeIf { p -> p.isNotBlank() } }
                .toSet()
            runCatching {
                VoiceNotePlayer.cleanupOrphanedWavFiles(
                    cacheOrFilesDir = File(context.filesDir, "voice_notes"),
                    activePaths = activeVoicePaths,
                    nowMillis = nowMillis(),
                )
            }
            runCatching {
                localCache.pruneSentOutbox(nowMillis() - 7L * 24L * 60L * 60L * 1000L)
            }

            _state.update { st ->
                val currentSettings = if (st.settings.serverUrl.isNotBlank()) st.settings else initialPrefs
                val mergedPins = snapshot?.pinnedKeys?.ifEmpty { currentSettings.pinnedKeys } ?: currentSettings.pinnedKeys
                val hydratedAgents = snapshot?.agents.orEmpty().map { agent ->
                    val savedShape = currentSettings.agentBuddyShapes[agent.id]
                    val savedVisor = currentSettings.agentBuddyVisors[agent.id]
                    val normalizedMood = if (agent.mood == BuddyMood.HAPPY) {
                        BuddyMood.IDLE
                    } else {
                        agent.mood
                    }
                    agent.copy(
                        mood = normalizedMood,
                        buddyShape = savedShape ?: agent.buddyShape,
                        visorHex = savedVisor ?: agent.visorHex,
                    )
                }
                val hydratedGroups = snapshot?.groups.orEmpty().map { grp ->
                    grp.copy(
                        memberStatuses = recomputeGroupMemberStatuses(
                            memberIds = grp.memberIds,
                            agents = hydratedAgents,
                            existingStatuses = grp.memberStatuses,
                        ),
                    )
                }
                val hydratedKanban = snapshot?.projectKanbanTasks.orEmpty().mapValues { (projId, tasks) ->
                    val proj = snapshot?.projects?.firstOrNull { it.id == projId }
                    val slug = proj?.boardSlug.orEmpty()
                    ProjectKanbanState(
                        boardSlug = slug,
                        boardName = proj?.label.orEmpty(),
                        tasks = tasks,
                        isAvailable = slug.isNotBlank() || tasks.isNotEmpty(),
                        isLoading = false,
                    )
                }
                st.copy(
                    isHydrated = true,
                    settings = currentSettings.copy(pinnedKeys = mergedPins),
                    savedServers = currentSettings.savedServers,
                    agents = if (st.agents.isNotEmpty()) st.agents else hydratedAgents,
                    groups = if (st.groups.isNotEmpty()) st.groups else hydratedGroups,
                    projects = if (st.projects.isNotEmpty()) st.projects else snapshot?.projects.orEmpty(),
                    routines = if (st.routines.isNotEmpty()) st.routines else snapshot?.routines.orEmpty(),
                    projectKanban = if (st.projectKanban.isNotEmpty()) st.projectKanban else hydratedKanban,
                    sessions = if (st.sessions.isNotEmpty()) st.sessions else hydratedSessions,
                )
            }

            if (shouldAutoConnect) {
                val effectiveToken = authSession?.accessToken?.takeIf { it.isNotBlank() }
                silentConnectInternal(
                    serverUrl = initialPrefs.serverUrl,
                    bearerToken = effectiveToken,
                )
                checkForUpdatesInternal(force = false)
            }
        }
    }

    // -------------------------------------------------------------------------
    // Connect & Auth
    // -------------------------------------------------------------------------

    fun inspectServer(url: String) {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) {
            val feedback = ConnectionTestFeedback("Enter a server address", isError = true)
            _state.update {
                it.copy(
                    connectionTestStatus = feedback.message,
                    connectionTestFeedback = feedback,
                )
            }
            return
        }
        inspectJob?.cancel()
        inspectJob = scope.launch(ioDispatcher) {
            val candidates = buildCandidateServerUrls(trimmed)
            val primaryUrl = candidates.first()
            val checkingFeedback = ConnectionTestFeedback("Checking $primaryUrl...", isError = false)
            _state.update {
                it.copy(
                    connectionTestStatus = checkingFeedback.message,
                    connectionTestFeedback = checkingFeedback,
                )
            }
            var lastError: Throwable? = null
            var resolved: Triple<List<AuthProviderDto>, Boolean, String>? = null
            for (candidateUrl in candidates) {
                val attempt = runCatching {
                    val health = httpClient.fetchHealth(candidateUrl)
                    val providers = runCatching { httpClient.fetchAuthProviders(candidateUrl).providers }
                        .getOrDefault(emptyList())
                    val connectorOk = runCatching { httpClient.fetchConnectorSetup(candidateUrl) }.isSuccess
                    val version = health.displayVersion.ifBlank { health.version.ifBlank { "1.0.x" } }
                    val providerSummary = providers.joinToString(", ") { it.displayName }
                        .ifBlank { if (health.authRequired) "Session token" else "Open" }
                    Triple(providers, connectorOk, "Reachable: Hermes $version ($providerSummary)")
                }
                if (attempt.isSuccess) {
                    resolved = attempt.getOrNull()
                    break
                } else {
                    lastError = attempt.exceptionOrNull()
                }
            }
            if (resolved != null) {
                val (providers, connectorOk, message) = resolved
                val feedback = ConnectionTestFeedback(message, isError = false)
                _state.update {
                    it.copy(
                        authProviders = providers,
                        connectorAvailable = connectorOk,
                        connectionTestStatus = message,
                        connectionTestFeedback = feedback,
                    )
                }
            } else {
                // Never clear existing credentials or authProviders on transient test failure
                val mapped = lastError?.let { UserErrorMapper.map(it, context).message }
                    ?: "Could not reach server"
                val feedback = ConnectionTestFeedback(mapped, isError = true)
                _state.update {
                    it.copy(
                        connectionTestStatus = mapped,
                        connectionTestFeedback = feedback,
                    )
                }
            }
        }
    }

    fun connectWithToken(url: String, token: String) {
        val trimmedUrl = url.trim()
        val trimmedToken = token.trim()
        if (trimmedUrl.isEmpty()) {
            val feedback = ConnectionTestFeedback("Enter a server address", isError = true)
            _state.update {
                it.copy(
                    connectionTestStatus = feedback.message,
                    connectionTestFeedback = feedback,
                )
            }
            return
        }
        explicitConnectStarted = true
        manualDisconnectRequested = false
        connectJob?.cancel()
        connectJob = scope.launch(ioDispatcher) {
            val cleanUrl = resolveReachableServerUrl(trimmedUrl)
            beginConnectSteps("Server responds", "Signed in", "Catalog synced")
            try {
                httpClient.fetchHealth(cleanUrl)
                markConnectStepDone(stepIndex = 0)

                val mode = if (trimmedToken.isNotBlank()) AuthMode.SESSION_TOKEN else AuthMode.NONE
                if (trimmedToken.isNotBlank()) {
                    tokenVault.saveAuthSession(
                        AuthSession(
                            serverUrl = cleanUrl,
                            mode = mode,
                            accessToken = trimmedToken,
                        ),
                    )
                } else {
                    tokenVault.clearAuthSession()
                }
                prefs.saveServerConnection(cleanUrl, mode)
                _state.update { it.copy(settings = it.settings.copy(serverUrl = cleanUrl, authMode = mode)) }

                connectGatewayAndSyncCatalog(
                    cleanUrl = cleanUrl,
                    bearerToken = trimmedToken.takeIf { it.isNotBlank() },
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Throwable) {
                failConnectFlow(UserErrorMapper.map(err, context).message)
            }
        }
    }

    fun connectWithPassword(url: String, username: String, password: String) {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isEmpty()) {
            val feedback = ConnectionTestFeedback("Enter a server address", isError = true)
            _state.update {
                it.copy(
                    connectionTestStatus = feedback.message,
                    connectionTestFeedback = feedback,
                )
            }
            return
        }
        explicitConnectStarted = true
        manualDisconnectRequested = false
        connectJob?.cancel()
        connectJob = scope.launch(ioDispatcher) {
            val cleanUrl = resolveReachableServerUrl(trimmedUrl)
            beginConnectSteps("Server responds", "Signed in", "Catalog synced")
            try {
                httpClient.fetchHealth(cleanUrl)
                markConnectStepDone(stepIndex = 0)

                val passwordProvider = _state.value.authProviders
                    .firstOrNull { it.supportsPassword }
                    ?.name
                    ?.takeIf { it.isNotBlank() }
                val tokenResp = httpClient.passwordLogin(
                    baseUrl = cleanUrl,
                    username = username.trim(),
                    password = password,
                    provider = passwordProvider,
                )
                val session = AuthSession(
                    serverUrl = cleanUrl,
                    mode = AuthMode.BASIC_PASSWORD,
                    accessToken = tokenResp.accessToken,
                    refreshToken = tokenResp.refreshToken,
                    providerName = tokenResp.provider ?: "basic",
                    expiresAtEpochSec = tokenResp.expiresAt,
                )
                tokenVault.saveAuthSession(session)
                prefs.saveServerConnection(cleanUrl, AuthMode.BASIC_PASSWORD)
                _state.update { it.copy(settings = it.settings.copy(serverUrl = cleanUrl, authMode = AuthMode.BASIC_PASSWORD)) }

                connectGatewayAndSyncCatalog(
                    cleanUrl = cleanUrl,
                    bearerToken = session.accessToken,
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Throwable) {
                failConnectFlow(UserErrorMapper.map(err, context).message)
            }
        }
    }

    fun startPkceSignIn(context: Context, url: String, provider: String) {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isEmpty()) {
            val feedback = ConnectionTestFeedback("Enter a server address", isError = true)
            _state.update {
                it.copy(
                    connectionTestStatus = feedback.message,
                    connectionTestFeedback = feedback,
                )
            }
            return
        }
        explicitConnectStarted = true
        manualDisconnectRequested = false
        connectJob?.cancel()
        connectJob = scope.launch(ioDispatcher) {
            val cleanUrl = resolveReachableServerUrl(trimmedUrl)
            beginConnectSteps("Server responds", "Signed in", "Catalog synced")
            try {
                httpClient.fetchHealth(cleanUrl)
                markConnectStepDone(stepIndex = 0)

                val session = pkceAuthManager.authorizeWithCustomTab(
                    context = context,
                    serverUrl = cleanUrl,
                    provider = provider,
                ).getOrThrow()
                prefs.saveServerConnection(cleanUrl, AuthMode.OAUTH_PKCE)
                _state.update { it.copy(settings = it.settings.copy(serverUrl = cleanUrl, authMode = AuthMode.OAUTH_PKCE)) }

                connectGatewayAndSyncCatalog(
                    cleanUrl = cleanUrl,
                    bearerToken = session.accessToken,
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Throwable) {
                failConnectFlow(UserErrorMapper.map(err, context).message)
            }
        }
    }

    fun cancelConnecting() {
        manualDisconnectRequested = true
        connectJob?.cancel()
        connectJob = null
        pkceAuthManager.cancelPendingAuth()
        scope.launch(ioDispatcher) {
            runCatching { gateway.disconnect() }
        }
        val feedback = ConnectionTestFeedback("Sign-in cancelled", isError = false)
        _state.update {
            it.copy(
                isConnectingFlow = false,
                isReconnecting = false,
                connectSteps = emptyList(),
                connectionTestStatus = feedback.message,
                connectionTestFeedback = feedback,
            )
        }
    }

    fun cancelPkceSignIn() {
        cancelConnecting()
    }

    fun clearConnectProgress() {
        _state.update { it.copy(isConnectingFlow = false, connectSteps = emptyList()) }
    }

    fun switchSavedServer(entry: SavedServerEntry) {
        val rawUrl = entry.serverUrl.trim()
        if (rawUrl.isBlank()) return
        explicitConnectStarted = true
        manualDisconnectRequested = false
        connectJob?.cancel()
        connectJob = scope.launch(ioDispatcher) {
            val cleanUrl = resolveReachableServerUrl(rawUrl)
            // Validate reachability BEFORE clearing authProviders, credentials, or local cache
            val health = try {
                httpClient.fetchHealth(cleanUrl)
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Throwable) {
                val mapped = UserErrorMapper.map(err, context).message
                val feedback = ConnectionTestFeedback(mapped, isError = true)
                _state.update {
                    it.copy(
                        connectionTestStatus = mapped,
                        connectionTestFeedback = feedback,
                    )
                }
                showToast(mapped)
                return@launch
            }

            val providers = runCatching { httpClient.fetchAuthProviders(cleanUrl).providers }
                .getOrDefault(emptyList())
            val connectorOk = runCatching { httpClient.fetchConnectorSetup(cleanUrl) }.isSuccess
            val storedAuth = runCatching { tokenVault.getAuthSession() }.getOrNull()
            val hasMatchingToken = storedAuth != null &&
                HermesHttpClient.normalizeBaseUrl(storedAuth.serverUrl).equals(cleanUrl, ignoreCase = true) &&
                storedAuth.accessToken.isNotBlank()

            if (!hasMatchingToken && health.authRequired) {
                val version = health.displayVersion.ifBlank { health.version.ifBlank { "1.0.x" } }
                val feedback = ConnectionTestFeedback("Reachable: Hermes $version", isError = false)
                _state.update {
                    it.copy(
                        authProviders = providers,
                        connectorAvailable = connectorOk,
                        connectionTestStatus = feedback.message,
                        connectionTestFeedback = feedback,
                    )
                }
                return@launch
            }

            beginConnectSteps("Server responds", "Signed in", "Catalog synced")
            markConnectStepDone(stepIndex = 0)
            try {
                val mode = if (hasMatchingToken) storedAuth!!.mode else AuthMode.NONE
                val token = if (hasMatchingToken) storedAuth!!.accessToken else null
                prefs.saveServerConnection(cleanUrl, mode)
                _state.update {
                    it.copy(
                        settings = it.settings.copy(serverUrl = cleanUrl, authMode = mode),
                        authProviders = providers,
                        connectorAvailable = connectorOk,
                    )
                }
                connectGatewayAndSyncCatalog(cleanUrl = cleanUrl, bearerToken = token)
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Throwable) {
                failConnectFlow(UserErrorMapper.map(err, context).message)
            }
        }
    }

    fun reauthenticateServer(url: String, token: String) {
        val trimmedUrl = url.trim()
        val trimmedToken = token.trim()
        if (trimmedUrl.isEmpty()) {
            val feedback = ConnectionTestFeedback("Enter a server address", isError = true)
            _state.update {
                it.copy(
                    connectionTestStatus = feedback.message,
                    connectionTestFeedback = feedback,
                )
            }
            return
        }
        explicitConnectStarted = true
        manualDisconnectRequested = false
        connectJob?.cancel()
        connectJob = scope.launch(ioDispatcher) {
            val cleanUrl = resolveReachableServerUrl(trimmedUrl)
            beginConnectSteps("Server responds", "Signed in", "Catalog synced")
            // Validate reachability BEFORE clearing or overwriting credentials
            val health = try {
                httpClient.fetchHealth(cleanUrl)
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Throwable) {
                failConnectFlow(UserErrorMapper.map(err, context).message)
                return@launch
            }
            markConnectStepDone(stepIndex = 0)

            try {
                if (trimmedToken.isNotBlank()) {
                    tokenVault.saveAuthSession(
                        AuthSession(
                            serverUrl = cleanUrl,
                            mode = AuthMode.SESSION_TOKEN,
                            accessToken = trimmedToken,
                        ),
                    )
                    prefs.saveServerConnection(cleanUrl, AuthMode.SESSION_TOKEN)
                    _state.update { it.copy(settings = it.settings.copy(serverUrl = cleanUrl, authMode = AuthMode.SESSION_TOKEN)) }
                    connectGatewayAndSyncCatalog(cleanUrl = cleanUrl, bearerToken = trimmedToken)
                } else if (!health.authRequired) {
                    tokenVault.clearAuthSession()
                    prefs.saveServerConnection(cleanUrl, AuthMode.NONE)
                    _state.update { it.copy(settings = it.settings.copy(serverUrl = cleanUrl, authMode = AuthMode.NONE)) }
                    connectGatewayAndSyncCatalog(cleanUrl = cleanUrl, bearerToken = null)
                } else {
                    failConnectFlow("Enter a valid session token")
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Throwable) {
                failConnectFlow(UserErrorMapper.map(err, context).message)
            }
        }
    }

    fun removeSavedServer(serverUrl: String) {
        scope.launch(ioDispatcher) {
            prefs.removeSavedServer(serverUrl)
        }
    }

    fun disconnectServer() {
        explicitConnectStarted = true
        manualDisconnectRequested = true
        connectJob?.cancel()
        connectJob = null
        scope.launch(ioDispatcher) {
            runCatching { gateway.disconnect() }
            runCatching { tokenVault.clearAuthSession() }
            runCatching { tokenVault.clearConnectorKeys() }
            runCatching { prefs.clearConnectionSettings() }
            runCatching { localCache.clearForServerSwitch() }
            lastConnectedServerUrl = null
            hasConnectedOnce = false
            activeVoiceSpeakSessionId = null
            initialCanonicalSyncComplete.set(false)
            explicitlySelectedSessionIds.clear()
            lastNotifiedSignatures.clear()
            pendingGroupApprovalsByRoom.clear()
            stagedAttachmentBytes.clear()
            clearAllStreamBuffers()
            _state.update { st ->
                st.copy(
                    connectionState = ConnectionState.Disconnected,
                    isReconnecting = false,
                    connectionTestStatus = null,
                    connectionTestFeedback = null,
                    isConnectingFlow = false,
                    connectSteps = emptyList(),
                    authProviders = emptyList(),
                    connectorAvailable = false,
                    agents = emptyList(),
                    agentSessions = emptyMap(),
                    groups = emptyList(),
                    projects = emptyList(),
                    projectSessions = emptyMap(),
                    routines = emptyList(),
                    projectKanban = emptyMap(),
                    kanbanBoards = emptyList(),
                    sessions = emptyMap(),
                )
            }
        }
    }

    private suspend fun silentConnectInternal(
        serverUrl: String,
        bearerToken: String?,
    ) {
        val cleanUrl = HermesHttpClient.normalizeBaseUrl(serverUrl)
        val result = gateway.connect(cleanUrl, bearerToken)
        result.onSuccess {
            val providers = runCatching { httpClient.fetchAuthProviders(cleanUrl).providers }.getOrDefault(emptyList())
            val connectorOk = runCatching { httpClient.fetchConnectorSetup(cleanUrl, bearerToken) }.isSuccess
            runCatching {
                prefs.saveServerEntry(
                    SavedServerEntry(
                        serverUrl = cleanUrl,
                        displayLabel = deriveServerDisplayLabel(cleanUrl),
                        lastConnectedAtMillis = nowMillis(),
                    ),
                )
            }
            _state.update {
                it.copy(
                    authProviders = providers,
                    connectorAvailable = connectorOk,
                )
            }
            refreshCatalogInternal()
        }
    }

    private suspend fun connectGatewayAndSyncCatalog(
        cleanUrl: String,
        bearerToken: String?,
    ) {
        val normalizedPrev = lastConnectedServerUrl?.let { HermesHttpClient.normalizeBaseUrl(it) }
        val switchedServer = normalizedPrev != null && !normalizedPrev.equals(cleanUrl, ignoreCase = true)
        if (switchedServer) {
            runCatching { localCache.clearForServerSwitch() }
            _state.update {
                it.copy(
                    agents = emptyList(),
                    groups = emptyList(),
                    projects = emptyList(),
                    projectSessions = emptyMap(),
                    routines = emptyList(),
                    projectKanban = emptyMap(),
                    kanbanBoards = emptyList(),
                    sessions = emptyMap(),
                )
            }
        }
        lastConnectedServerUrl = cleanUrl

        val health = gateway.connect(cleanUrl, bearerToken).getOrThrow()
        markConnectStepDone(stepIndex = 1)

        val providers = runCatching { httpClient.fetchAuthProviders(cleanUrl).providers }.getOrDefault(emptyList())
        val connectorOk = runCatching { httpClient.fetchConnectorSetup(cleanUrl, bearerToken) }.isSuccess
        runCatching {
            prefs.saveServerEntry(
                SavedServerEntry(
                    serverUrl = cleanUrl,
                    displayLabel = deriveServerDisplayLabel(cleanUrl),
                    lastConnectedAtMillis = nowMillis(),
                ),
            )
        }
        refreshCatalogInternal()
        markConnectStepDone(stepIndex = 2)

        val version = health.displayVersion.ifBlank { health.version.ifBlank { "1.0.x" } }
        val feedback = ConnectionTestFeedback("Connected to Hermes $version", isError = false)
        _state.update {
            it.copy(
                isConnectingFlow = false,
                authProviders = providers,
                connectorAvailable = connectorOk,
                connectionTestStatus = feedback.message,
                connectionTestFeedback = feedback,
            )
        }
    }

    private fun deriveServerDisplayLabel(serverUrl: String): String =
        runCatching { java.net.URI(serverUrl).host?.takeIf { it.isNotBlank() } }.getOrNull() ?: serverUrl

    private fun beginConnectSteps(vararg labels: String) {
        val feedback = ConnectionTestFeedback("Connecting...", isError = false)
        _state.update {
            it.copy(
                isConnectingFlow = true,
                connectionTestStatus = feedback.message,
                connectionTestFeedback = feedback,
                connectSteps = labels.mapIndexed { idx, label ->
                    ConnectProgressStep(
                        id = "step-$idx",
                        label = label,
                        isDone = false,
                        isActive = idx == 0,
                    )
                },
            )
        }
    }

    private fun markConnectStepDone(stepIndex: Int) {
        _state.update { st ->
            val updated = st.connectSteps.mapIndexed { idx, step ->
                when {
                    idx < stepIndex -> step.copy(isDone = true, isActive = false, error = null)
                    idx == stepIndex -> step.copy(isDone = true, isActive = false, error = null)
                    idx == stepIndex + 1 -> step.copy(isActive = true, error = null)
                    else -> step
                }
            }
            st.copy(connectSteps = updated)
        }
    }

    private fun failConnectFlow(message: String) {
        val feedback = ConnectionTestFeedback(message, isError = true)
        _state.update { st ->
            val updated = st.connectSteps.map { step ->
                if (step.isActive) step.copy(isActive = false, error = message) else step
            }
            st.copy(
                isConnectingFlow = false,
                connectSteps = updated,
                connectionTestStatus = message,
                connectionTestFeedback = feedback,
            )
        }
    }

    // -------------------------------------------------------------------------
    // Catalog & Sessions
    // -------------------------------------------------------------------------

    private val homeRefreshInFlight = AtomicBoolean(false)

    fun refreshCatalog() {
        scope.launch(ioDispatcher) {
            refreshCatalogInternal()
        }
    }

    /**
     * Explicit user-initiated pull-to-refresh from Home: resyncs conversations, agents,
     * groups, projects, kanban boards, and routines from the gateway.
     */
    fun refreshHome() {
        if (!homeRefreshInFlight.compareAndSet(false, true)) return
        scope.launch(ioDispatcher) {
            _state.update { it.copy(isRefreshingHome = true) }
            try {
                val st = _state.value
                val serverUrl = st.settings.serverUrl.trim()
                if (st.connectionState !is ConnectionState.Connected && serverUrl.isNotBlank()) {
                    val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
                    val cleanUrl = HermesHttpClient.normalizeBaseUrl(serverUrl)
                    runCatching { gateway.connect(cleanUrl, token) }
                }
                refreshCatalogInternal(
                    changedProfilesFilter = emptySet(),
                    includeBackgroundExtras = false,
                )
                kotlinx.coroutines.coroutineScope {
                    launch { runCatching { refreshOpenGroupSessionsInternal() } }
                    launch { runCatching { refreshActiveProjectsInternal() } }
                    launch { runCatching { refreshRoutinesInternal() } }
                    launch { runCatching { refreshKanbanBoardsInternal() } }
                }
            } finally {
                _state.update { it.copy(isRefreshingHome = false) }
                homeRefreshInFlight.set(false)
            }
        }
    }

    /**
     * Ensures the gateway WebSocket is connected (used by [HermesSessionService], [BootCompletedReceiver],
     * and [BackgroundSyncWorker] when Android restarts the process or wakes from Doze).
     */
    fun ensureBackgroundConnected() {
        scope.launch(ioDispatcher) {
            val st = _state.value
            val serverUrl = st.settings.serverUrl.ifBlank {
                runCatching { prefs.settingsFlow.first().serverUrl }.getOrDefault("")
            }
            if (serverUrl.isBlank()) return@launch
            when (st.connectionState) {
                is ConnectionState.Connected -> {
                    performBackgroundCatchUpSyncInternal()
                }
                is ConnectionState.Connecting -> Unit
                else -> {
                    val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
                    silentConnectInternal(serverUrl = serverUrl, bearerToken = token)
                }
            }
        }
    }

    /**
     * Triggered by [android.net.ConnectivityManager.NetworkCallback] when Wi-Fi, cellular,
     * or Tailscale VPN becomes available.
     */
    fun onNetworkAvailable() {
        gateway.notifyNetworkAvailable()
        val st = _state.value
        if (st.connectionState is ConnectionState.Disconnected && st.settings.serverUrl.isNotBlank()) {
            ensureBackgroundConnected()
        }
    }

    /**
     * Synchronous-friendly catch-up sync invoked by WorkManager when waking periodically
     * or after an OS kill: refreshes profiles, pulls any updated Bot Chats, and posts alerts.
     */
    suspend fun performBackgroundCatchUpSync(): Boolean = withContext(ioDispatcher) {
        val initialSettings = runCatching { prefs.settingsFlow.first() }.getOrDefault(_state.value.settings)
        val serverUrl = initialSettings.serverUrl
        if (serverUrl.isBlank()) return@withContext false

        if (_state.value.connectionState !is ConnectionState.Connected) {
            val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
            val connected = gateway.connect(HermesHttpClient.normalizeBaseUrl(serverUrl), token).isSuccess
            if (!connected) return@withContext false
        }
        performBackgroundCatchUpSyncInternal()
        true
    }

    private suspend fun performBackgroundCatchUpSyncInternal() {
        refreshCatalogInternal(notifyOnDetectedUpdates = true)
    }

    private suspend fun refreshCatalogInternal(
        changedProfilesFilter: Set<String>? = null,
        notifyOnDetectedUpdates: Boolean = false,
        includeBackgroundExtras: Boolean = true,
    ) {
        val currentState = _state.value
        val prevAgentsById = currentState.agents.associateBy { it.id }
        val pinnedIds = currentState.settings.pinnedKeys.toList()
        val profiles = runCatching { gateway.listProfiles() }.getOrElse { currentState.agents }
        val groups = runCatching { gateway.listGroups() }.getOrElse { currentState.groups }
        val projects = runCatching { gateway.getProjectsTree(pinnedIds = pinnedIds) }.getOrElse { currentState.projects }

        val sessionsToRebind = linkedMapOf<String, ChatSession>()
        val profilesNeedingSync = linkedSetOf<String>()

        val mergedProfiles = profiles.map { prof ->
            val key = PinnedEntry.keyFor(HomeItemKind.AGENT, prof.id)
            val existing = prevAgentsById[prof.id]
            val existingSession = currentState.sessions[key]
            val hasPending = existingSession?.pendingApproval != null ||
                existingSession?.pendingClarify != null ||
                existingSession?.pendingSensitivePrompt != null ||
                existing?.hasPendingApproval == true
            val avatar = prof.avatarDataUrl ?: existing?.avatarDataUrl
            val savedLocalShape = currentState.settings.agentBuddyShapes[prof.id]
            val resolvedShape = savedLocalShape ?: prof.buddyShape
            val savedLocalVisor = currentState.settings.agentBuddyVisors[prof.id]
            val resolvedVisor = savedLocalVisor ?: prof.visorHex

            // Always bind agent:<id> to the canonical "Bot Chat" session unless the user
            // explicitly opened a different historical session from the session picker.
            val canonicalId = prof.canonicalSessionId?.takeIf { it.isNotBlank() }
            val preferredSessionId = canonicalId ?: prof.lastSessionId?.takeIf { it.isNotBlank() }
            val userSelectedOther = explicitlySelectedSessionIds[key]

            if (preferredSessionId != null) {
                gateway.trackSession(preferredSessionId, prof.id)
                val shouldBind = userSelectedOther == null && (
                    existingSession == null ||
                        existingSession.id.isBlank() ||
                        existingSession.id.startsWith("sess-") ||
                        (canonicalId != null && existingSession.id != canonicalId)
                    )
                if (shouldBind) {
                    val keepMessages = existingSession?.takeIf { it.id == preferredSessionId }?.messages.orEmpty()
                    val rebound = ChatSession(
                        id = preferredSessionId,
                        kind = HomeItemKind.AGENT,
                        targetId = prof.id,
                        title = prof.displayName,
                        subtitle = prof.model.ifBlank { "Ready to chat" },
                        agentProfileId = prof.id,
                        messages = keepMessages,
                        pendingApproval = existingSession?.takeIf { it.id == preferredSessionId }?.pendingApproval,
                        pendingClarify = existingSession?.takeIf { it.id == preferredSessionId }?.pendingClarify,
                        pendingSensitivePrompt = existingSession?.takeIf { it.id == preferredSessionId }?.pendingSensitivePrompt,
                        lastSeq = existingSession?.takeIf { it.id == preferredSessionId }?.lastSeq ?: 0L,
                    )
                    sessionsToRebind[key] = rebound
                    profilesNeedingSync += prof.id
                } else {
                    val activityMoved = (prof.lastActiveIso != null && prof.lastActiveIso != existing?.lastActiveIso) ||
                        (prof.canonicalMessageCount > 0 && prof.canonicalMessageCount != (existing?.canonicalMessageCount ?: 0)) ||
                        (prof.lastPreview.isNotBlank() && existing != null && prof.lastPreview != existing.lastPreview)
                    val notYetSubscribed = !gateway.isSessionSubscribed(preferredSessionId)
                    val emptyLocalHistory = existingSession?.messages.isNullOrEmpty() && prof.canonicalMessageCount > 0
                    val explicitlyChanged = changedProfilesFilter != null &&
                        (changedProfilesFilter.isEmpty() || prof.id in changedProfilesFilter)
                    if (activityMoved || notYetSubscribed || emptyLocalHistory || explicitlyChanged) {
                        profilesNeedingSync += prof.id
                    }
                }
            }

            prof.copy(
                hasPendingApproval = hasPending,
                mood = if (hasPending) BuddyMood.WAITING_APPROVAL else prof.mood,
                unreadCount = existing?.unreadCount ?: prof.unreadCount,
                avatarDataUrl = avatar,
                buddyShape = resolvedShape,
                visorHex = resolvedVisor,
            )
        }

        val mergedGroups = groups.map { grp ->
            val existing = currentState.groups.firstOrNull { it.id == grp.id }
            val recomputedStatuses = recomputeGroupMemberStatuses(
                memberIds = grp.memberIds,
                agents = mergedProfiles,
                existingStatuses = existing?.memberStatuses.orEmpty().ifEmpty { grp.memberStatuses },
            )
            grp.copy(
                unreadCount = existing?.unreadCount ?: grp.unreadCount,
                memberNames = recomputedStatuses.map { it.displayName }.ifEmpty { grp.memberNames },
                memberStatuses = recomputedStatuses,
                pausedDiscussionEventId = existing?.pausedDiscussionEventId ?: grp.pausedDiscussionEventId,
                pendingGroupRetries = existing?.pendingGroupRetries ?: grp.pendingGroupRetries,
                groupLastError = existing?.groupLastError ?: grp.groupLastError,
            )
        }

        runCatching {
            localCache.replaceCatalog(mergedProfiles, mergedGroups, projects)
        }

        val updatedGroupSessionsToPersist = linkedMapOf<String, ChatSession>()
        val reboundSessionsToPersist = linkedMapOf<String, ChatSession>()
        _state.update { st ->
            // Merge group metadata into LIVE sessions inside _state.update so we NEVER
            // clobber newly received group messages, lastSeq, or live member moods with a stale snapshot.
            val liveGroupUpdates = linkedMapOf<String, ChatSession>()
            mergedGroups.forEach { grp ->
                val gKey = PinnedEntry.keyFor(HomeItemKind.GROUP, grp.id)
                val liveSession = st.sessions[gKey] ?: return@forEach
                val refreshedMembers = recomputeGroupMemberStatuses(
                    memberIds = grp.memberIds.ifEmpty { liveSession.groupMembers.map { it.agentId } },
                    agents = mergedProfiles,
                    existingStatuses = liveSession.groupMembers.ifEmpty { grp.memberStatuses },
                )
                val updated = liveSession.copy(
                    title = grp.name,
                    subtitle = "${refreshedMembers.size} agents",
                    groupMembers = refreshedMembers,
                )
                liveGroupUpdates[gKey] = updated
                updatedGroupSessionsToPersist[gKey] = updated
            }
            val safeRebinds = linkedMapOf<String, ChatSession>()
            sessionsToRebind.forEach { (key, rebound) ->
                val live = st.sessions[key]
                val mergedRebind = if (live != null && live.id == rebound.id) {
                    live.copy(title = rebound.title, subtitle = rebound.subtitle)
                } else if (live != null && live.messages.isNotEmpty() && rebound.messages.isEmpty()) {
                    rebound.copy(
                        messages = live.messages,
                        lastSeq = live.lastSeq,
                        stagedAttachments = live.stagedAttachments,
                        queuedMessages = live.queuedMessages,
                    )
                } else if (live != null) {
                    rebound.copy(
                        stagedAttachments = live.stagedAttachments,
                        queuedMessages = live.queuedMessages,
                    )
                } else {
                    rebound
                }
                safeRebinds[key] = mergedRebind
                reboundSessionsToPersist[key] = mergedRebind
            }
            val nextSessions = st.sessions + liveGroupUpdates + safeRebinds
            st.copy(
                agents = mergedProfiles,
                groups = mergedGroups,
                projects = projects,
                sessions = nextSessions,
            )
        }
        reboundSessionsToPersist.forEach { (k, s) -> persistSessionAsync(k, s) }
        updatedGroupSessionsToPersist.forEach { (k, s) -> persistSessionAsync(k, s) }

        // Proactively subscribe to and hydrate canonical Bot Chats so full history is loaded
        // and the gateway streams new routines, briefs, and cross-device replies live.
        val allowNotifications = notifyOnDetectedUpdates || initialCanonicalSyncComplete.get()
        syncCanonicalAgentSessions(
            profiles = mergedProfiles,
            targetProfileIds = profilesNeedingSync,
            notifyOnNewMessage = allowNotifications,
        )
        if (mergedProfiles.isNotEmpty()) {
            initialCanonicalSyncComplete.set(true)
        }

        // Fetch profile avatars lazily if advertised and missing
        mergedProfiles.filter { it.hasAvatar && it.avatarDataUrl.isNullOrBlank() }.forEach { prof ->
            val dataUrl = runCatching { gateway.fetchProfileAsset(prof.id) }.getOrNull()
            if (!dataUrl.isNullOrBlank()) {
                _state.update { st ->
                    st.copy(
                        agents = st.agents.map {
                            if (it.id == prof.id) it.copy(avatarDataUrl = dataUrl) else it
                        },
                    )
                }
            }
        }

        // Refresh Routines & available Kanban boards in background without blocking chat catalog
        if (includeBackgroundExtras) {
            scope.launch(ioDispatcher) {
                refreshRoutinesInternal()
                refreshKanbanBoardsInternal()
            }
        }
    }

    private suspend fun syncCanonicalAgentSessions(
        profiles: List<AgentProfile>,
        targetProfileIds: Set<String>,
        notifyOnNewMessage: Boolean,
    ) {
        if (_state.value.connectionState !is ConnectionState.Connected) return
        for (prof in profiles) {
            if (targetProfileIds.isNotEmpty() && prof.id !in targetProfileIds) continue
            val key = PinnedEntry.keyFor(HomeItemKind.AGENT, prof.id)
            if (explicitlySelectedSessionIds.containsKey(key)) continue
            val targetSessionId = prof.canonicalSessionId?.takeIf { it.isNotBlank() }
                ?: prof.lastSessionId?.takeIf { it.isNotBlank() }
                ?: continue
            resumeSessionInternal(
                sessionKey = key,
                sessionId = targetSessionId,
                profile = prof.id,
                notifyOnNewMessage = notifyOnNewMessage,
            )
        }
    }

    fun openProject(projectId: String) {
        scope.launch(ioDispatcher) {
            refreshProjectInternal(projectId)
        }
    }

    fun refreshProjectIfStale(
        projectId: String,
        force: Boolean = false,
        staleThresholdMs: Long = SCREEN_ENTRY_STALE_MS,
    ) {
        if (_state.value.connectionState !is ConnectionState.Connected) return
        val key = "project:$projectId"
        val now = nowMillis()
        val last = staleRefreshTimestamps[key] ?: 0L
        if (!force && (now - last) < staleThresholdMs) return
        staleRefreshTimestamps[key] = now
        scope.launch(ioDispatcher) {
            refreshProjectInternal(projectId)
        }
    }

    fun refreshRoutineDetail(routineId: String, force: Boolean = false) {
        if (_state.value.connectionState !is ConnectionState.Connected) return
        val key = "routine:$routineId"
        val now = nowMillis()
        val last = staleRefreshTimestamps[key] ?: 0L
        if (!force && (now - last) < SCREEN_ENTRY_STALE_MS) return
        staleRefreshTimestamps[key] = now
        scope.launch(ioDispatcher) {
            refreshRoutinesInternal()
            val serverUrl = _state.value.settings.serverUrl
            if (serverUrl.isNotBlank()) {
                val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
                val runs = runCatching {
                    httpClient.fetchRoutineRuns(baseUrl = serverUrl, jobId = routineId, bearerToken = token)
                }.getOrNull()
                if (runs != null) {
                    _state.update { st ->
                        st.copy(routines = st.routines.map { r -> if (r.id == routineId) r.copy(recentRuns = runs) else r })
                    }
                    runCatching { localCache.replaceRoutines(_state.value.routines) }
                }
            }
        }
    }

    fun refreshSessionIfStale(
        sessionKey: String,
        force: Boolean = false,
        staleThresholdMs: Long = SCREEN_ENTRY_STALE_MS,
    ) {
        if (_state.value.connectionState !is ConnectionState.Connected) return
        val session = _state.value.sessions[sessionKey] ?: return
        val key = "session:$sessionKey"
        val now = nowMillis()
        val last = staleRefreshTimestamps[key] ?: 0L
        if (!force && (now - last) < staleThresholdMs) return
        staleRefreshTimestamps[key] = now
        scope.launch(ioDispatcher) {
            val groupId = session.groupId
            if (session.kind == HomeItemKind.GROUP && !groupId.isNullOrBlank()) {
                refreshGroupSessionInternal(groupId)
            } else if (!session.id.startsWith("sess-")) {
                resumeSessionInternal(sessionKey, session.id, session.agentProfileId)
            }
        }
    }

    suspend fun searchCachedMessages(query: String): List<CachedMessageSearchHit> = withContext(ioDispatcher) {
        runCatching { localCache.searchMessages(query) }
            .getOrDefault(emptyList())
            .filterNot { hit ->
                hit.message.author == MessageAuthor.USER &&
                    dev.hermes.android.core.model.SyntheticInternalEventClassifier.isSynthetic(hit.message.text)
            }
    }

    private suspend fun refreshProjectInternal(projectId: String) {
        val project = _state.value.projects.firstOrNull { it.id == projectId }
        val pinnedIds = _state.value.settings.pinnedKeys.toList()
        val sessionsDeferred = runCatching {
            gateway.getProjectSessionsList(
                projectId = projectId,
                profile = project?.agentProfileId,
                pinnedIds = pinnedIds,
            )
        }.getOrNull()
        if (sessionsDeferred != null) {
            _state.update { st ->
                st.copy(projectSessions = st.projectSessions + (projectId to sessionsDeferred))
            }
        }
        refreshProjectKanbanInternal(projectId)
    }

    private suspend fun refreshOpenGroupSessionsInternal() {
        val openGroupIds = _state.value.sessions.values
            .filter { it.kind == HomeItemKind.GROUP && !it.groupId.isNullOrBlank() }
            .mapNotNull { it.groupId }
            .distinct()
        openGroupIds.forEach { roomId ->
            val isWorking = refreshGroupSessionInternal(roomId)
            if (isWorking) {
                ensureGroupBackstopPolling(roomId, justSent = false)
            }
        }
    }

    private suspend fun refreshActiveProjectsInternal() {
        val activeProjectIds = (_state.value.projectSessions.keys + _state.value.projectKanban.keys).distinct()
        activeProjectIds.forEach { projectId ->
            refreshProjectInternal(projectId)
        }
    }

    fun openProjectSession(projectId: String, summary: ProjectSessionSummary): ChatSession {
        val key = projectSessionKey(projectId, summary.id)
        val existing = _state.value.sessions[key]
        if (existing != null) {
            if (_state.value.connectionState is ConnectionState.Connected) {
                scope.launch(ioDispatcher) {
                    resumeSessionInternal(key, summary.id, summary.agentProfileId)
                }
            }
            return existing
        }

        val created = ChatSession(
            id = summary.id,
            kind = HomeItemKind.PROJECT,
            targetId = projectId,
            title = summary.title,
            subtitle = "Project · ${summary.branch}",
            agentProfileId = summary.agentProfileId,
            projectId = projectId,
        )
        _state.update { it.copy(sessions = it.sessions + (key to created)) }
        persistSessionAsync(key, created)
        if (_state.value.connectionState is ConnectionState.Connected) {
            scope.launch(ioDispatcher) {
                resumeSessionInternal(key, summary.id, summary.agentProfileId)
            }
        }
        return created
    }

    fun loadAgentSessions(agentId: String) {
        if (_state.value.connectionState !is ConnectionState.Connected) return
        scope.launch(ioDispatcher) {
            _state.update { it.copy(isLoadingAgentSessions = true) }
            val agent = _state.value.agents.firstOrNull { it.id == agentId }
            val canonicalId = agent?.canonicalSessionId
            val listed = runCatching {
                gateway.listSessions(
                    profile = agentId,
                    scope = "stored",
                    limit = 30,
                    includeHidden = true,
                    canonicalSessionId = canonicalId,
                )
            }.getOrDefault(emptyList())

            val combined = buildList {
                val hasCanonicalInList = listed.any { it.isCanonical }
                if (!hasCanonicalInList && !canonicalId.isNullOrBlank()) {
                    add(
                        AgentSessionSummary(
                            id = canonicalId,
                            resolvedId = canonicalId,
                            title = "Bot Chat",
                            preview = agent.lastPreview,
                            source = "bot-chat",
                            lastActiveLabel = agent.lastUpdatedLabel,
                            messageCount = agent.canonicalMessageCount,
                            isCanonical = true,
                        ),
                    )
                }
                addAll(listed)
            }.sortedWith(
                compareByDescending<AgentSessionSummary> { it.isCanonical },
            )

            _state.update { st ->
                st.copy(
                    agentSessions = st.agentSessions + (agentId to combined),
                    isLoadingAgentSessions = false,
                )
            }
        }
    }

    fun openAgentHistoricalSession(agentId: String, summary: AgentSessionSummary) {
        val key = PinnedEntry.keyFor(HomeItemKind.AGENT, agentId)
        val agent = _state.value.agents.firstOrNull { it.id == agentId }
        val targetId = summary.resolvedId.ifBlank { summary.id }
        if (summary.isCanonical) {
            explicitlySelectedSessionIds.remove(key)
        } else {
            explicitlySelectedSessionIds[key] = targetId
        }
        val subtitle = when {
            summary.isCanonical -> agent?.model?.ifBlank { "Bot Chat" } ?: "Bot Chat"
            summary.source.isNotBlank() -> "${summary.source.replaceFirstChar { it.uppercase() }} · ${summary.title}"
            else -> summary.title
        }
        val existing = _state.value.sessions[key]
        val next = ChatSession(
            id = targetId,
            kind = HomeItemKind.AGENT,
            targetId = agentId,
            title = agent?.displayName ?: existing?.title ?: agentId.replaceFirstChar { it.uppercase() },
            subtitle = subtitle,
            agentProfileId = agentId,
            messages = if (existing?.id == targetId) existing.messages else emptyList(),
        )
        _state.update { st -> st.copy(sessions = st.sessions + (key to next)) }
        persistSessionAsync(key, next)
        markAsRead(key)
        if (_state.value.connectionState is ConnectionState.Connected) {
            scope.launch(ioDispatcher) {
                resumeSessionInternal(key, targetId, agentId, notifyOnNewMessage = false)
            }
        }
    }

    fun getOrCreateSession(item: HomeListItem): ChatSession {
        markAsRead(item.key)
        val agent = if (item.kind == HomeItemKind.AGENT) {
            _state.value.agents.firstOrNull { it.id == item.targetId }
        } else {
            null
        }
        val existing = _state.value.sessions[item.key]
        if (existing != null) {
            // If user taps an agent from Home and it has a canonical Bot Chat, always land
            // in the canonical Bot Chat (matching Hermes Desktop/Webapp) unless already on it.
            val canonicalId = agent?.canonicalSessionId?.takeIf { it.isNotBlank() }
            val userSelected = explicitlySelectedSessionIds[item.key]
            val resolvedSession = if (item.kind == HomeItemKind.AGENT &&
                canonicalId != null &&
                userSelected == null &&
                existing.id != canonicalId
            ) {
                val switched = existing.copy(id = canonicalId, messages = emptyList())
                _state.update { st -> st.copy(sessions = st.sessions + (item.key to switched)) }
                persistSessionAsync(item.key, switched)
                switched
            } else {
                existing
            }

            if (_state.value.connectionState is ConnectionState.Connected) {
                if (item.kind == HomeItemKind.GROUP) {
                    openGroupSession(item.targetId)
                } else if (!resolvedSession.id.startsWith("sess-${item.targetId}")) {
                    scope.launch(ioDispatcher) {
                        resumeSessionInternal(item.key, resolvedSession.id, resolvedSession.agentProfileId)
                    }
                } else if (item.kind == HomeItemKind.AGENT) {
                    scope.launch(ioDispatcher) {
                        resumeCanonicalByTitleIfPresent(item.key, resolvedSession.agentProfileId)
                    }
                }
            }
            return resolvedSession
        }

        val group = if (item.kind == HomeItemKind.GROUP) {
            _state.value.groups.firstOrNull { it.id == item.targetId }
        } else {
            null
        }
        val project = if (item.kind == HomeItemKind.PROJECT) {
            _state.value.projects.firstOrNull { it.id == item.targetId }
        } else {
            null
        }

        val initialSessionId = when (item.kind) {
            HomeItemKind.AGENT -> agent?.canonicalSessionId ?: agent?.lastSessionId ?: "sess-${item.targetId}"
            HomeItemKind.GROUP -> item.targetId
            HomeItemKind.PROJECT -> project?.lastSessionId ?: "sess-${item.targetId}"
        }
        val profileId = when (item.kind) {
            HomeItemKind.AGENT -> item.targetId
            HomeItemKind.GROUP -> group?.memberIds?.firstOrNull() ?: "default"
            HomeItemKind.PROJECT -> project?.agentProfileId ?: "default"
        }

        val created = ChatSession(
            id = initialSessionId,
            kind = item.kind,
            targetId = item.targetId,
            title = item.title,
            subtitle = when (item.kind) {
                HomeItemKind.AGENT -> agent?.model?.ifBlank { "Ready to chat" } ?: "Ready to chat"
                HomeItemKind.GROUP -> item.badgeText ?: "Group room"
                HomeItemKind.PROJECT -> "Project · ${item.badgeText ?: "main"}"
            },
            agentProfileId = profileId,
            groupId = if (item.kind == HomeItemKind.GROUP) item.targetId else null,
            projectId = if (item.kind == HomeItemKind.PROJECT) item.targetId else null,
            groupMembers = group?.memberStatuses.orEmpty(),
        )
        _state.update { it.copy(sessions = it.sessions + (item.key to created)) }
        persistSessionAsync(item.key, created)

        if (_state.value.connectionState is ConnectionState.Connected) {
            when (item.kind) {
                HomeItemKind.GROUP -> openGroupSession(item.targetId)
                HomeItemKind.AGENT -> {
                    val resumeId = agent?.canonicalSessionId ?: agent?.lastSessionId
                    if (!resumeId.isNullOrBlank()) {
                        scope.launch(ioDispatcher) {
                            resumeSessionInternal(item.key, resumeId, profileId)
                        }
                    } else {
                        scope.launch(ioDispatcher) {
                            resumeCanonicalByTitleIfPresent(item.key, profileId)
                        }
                    }
                }
                HomeItemKind.PROJECT -> {
                    val resumeId = project?.lastSessionId
                    if (!resumeId.isNullOrBlank()) {
                        scope.launch(ioDispatcher) {
                            resumeSessionInternal(item.key, resumeId, profileId)
                        }
                    }
                }
            }
        }
        return created
    }

    fun openAgentSession(agentId: String): ChatSession {
        val agent = _state.value.agents.firstOrNull { it.id == agentId }
            ?: AgentProfile(id = agentId, displayName = agentId.replaceFirstChar { it.uppercase() })
        val key = PinnedEntry.keyFor(HomeItemKind.AGENT, agent.id)
        val item = HomeListItem(
            key = key,
            kind = HomeItemKind.AGENT,
            targetId = agent.id,
            title = agent.displayName,
            preview = agent.lastPreview,
            timestampLabel = agent.lastUpdatedLabel,
            unreadCount = agent.unreadCount,
            hasPendingApproval = agent.hasPendingApproval,
            mood = agent.mood,
            accentHex = agent.accentHex,
        )
        return getOrCreateSession(item)
    }

    fun createNewSession(sessionKey: String) {
        scope.launch(ioDispatcher) {
            val existing = _state.value.sessions[sessionKey]
            existing?.id?.takeIf { it.isNotBlank() }?.let { clearStreamBuffer(it) }
            existing?.stagedAttachments?.forEach { stagedAttachmentBytes.remove(it.id) }
            val targetId = existing?.targetId ?: sessionKey.substringAfter(':', "default")
            val profile = existing?.agentProfileId ?: targetId
            val kind = existing?.kind ?: HomeItemKind.AGENT

            val newSessionId = if (_state.value.connectionState is ConnectionState.Connected) {
                runCatching { gateway.createSession(profile = profile) }
                    .getOrElse { "sess-${nowMillis()}" }
            } else {
                "sess-${nowMillis()}"
            }

            if (kind == HomeItemKind.AGENT) {
                explicitlySelectedSessionIds[sessionKey] = newSessionId
            }

            val fresh = ChatSession(
                id = newSessionId,
                kind = kind,
                targetId = targetId,
                title = existing?.title ?: profile.replaceFirstChar { it.uppercase() },
                subtitle = "New conversation",
                agentProfileId = profile,
                projectId = existing?.projectId,
                groupId = existing?.groupId,
            )
            _state.update { st -> st.copy(sessions = st.sessions + (sessionKey to fresh)) }
            persistSessionAsync(sessionKey, fresh)
        }
    }

    fun markAsRead(itemKey: String) {
        val kindPrefix = itemKey.substringBefore(':', "")
        val targetId = itemKey.substringAfter(':', itemKey)
        val currentSession = _state.value.sessions[itemKey]
        val latestAgentMsg = currentSession?.messages?.lastOrNull {
            it.author == MessageAuthor.AGENT && it.text.isNotBlank()
        }
        if (currentSession != null && latestAgentMsg != null && targetId.isNotBlank()) {
            recordNotifiedSignature(targetId, buildMessageSignature(currentSession.id, latestAgentMsg))
        }
        // Cancel any lingering Android system notifications for this chat/session
        runCatching {
            val nm = context.getSystemService(android.app.NotificationManager::class.java)
            if (nm != null && currentSession != null) {
                nm.cancel(currentSession.id.hashCode())
                currentSession.pendingApproval?.requestId?.let { nm.cancel(it.hashCode()) }
                currentSession.pendingClarify?.requestId?.let { nm.cancel(it.hashCode()) }
            }
        }
        _state.update { st ->
            st.copy(
                agents = if (kindPrefix == "agent") {
                    st.agents.map { if (it.id == targetId) it.copy(unreadCount = 0) else it }
                } else {
                    st.agents
                },
                groups = if (kindPrefix == "group") {
                    st.groups.map { if (it.id == targetId) it.copy(unreadCount = 0) else it }
                } else {
                    st.groups
                },
                projects = if (kindPrefix == "project") {
                    st.projects.map { if (it.id == targetId) it.copy(unreadCount = 0) else it }
                } else {
                    st.projects
                },
                inAppBanner = if (st.inAppBanner?.sessionKey == itemKey || st.inAppBanner?.agentId == targetId) {
                    null
                } else {
                    st.inAppBanner
                },
            )
        }
        persistCatalogAsync()
    }

    private suspend fun resumeCanonicalByTitleIfPresent(
        sessionKey: String,
        profile: String,
    ) {
        val resumed = runCatching {
            gateway.resumeSession(sessionId = "", profile = profile, title = "Bot Chat", displayProjection = true)
        }.getOrNull() ?: return
        val resolvedId = resumed.storedSessionId.ifBlank { resumed.sessionId }
        if (resolvedId.isBlank()) return
        applyResumedSession(
            sessionKey = sessionKey,
            resumed = resumed,
            profile = profile,
            notifyOnNewMessage = false,
        )
    }

    private suspend fun resumeSessionInternal(
        sessionKey: String,
        sessionId: String,
        profile: String,
        notifyOnNewMessage: Boolean = false,
    ) {
        val resumed = runCatching {
            gateway.resumeSession(sessionId = sessionId, profile = profile, displayProjection = true)
        }.getOrNull() ?: return
        applyResumedSession(
            sessionKey = sessionKey,
            resumed = resumed,
            profile = profile,
            notifyOnNewMessage = notifyOnNewMessage,
        )
    }

    private suspend fun applyResumedSession(
        sessionKey: String,
        resumed: dev.hermes.android.core.protocol.SessionResumeResult,
        profile: String,
        notifyOnNewMessage: Boolean,
    ) {
        val effectiveId = resumed.storedSessionId.ifBlank { resumed.sessionId }
        val epoch = (_state.value.connectionState as? ConnectionState.Connected)?.replayEpoch
        if (resumed.lastSeq > 0L && effectiveId.isNotBlank()) {
            runCatching { localCache.updateWatermark(effectiveId, resumed.lastSeq, epoch) }
        }

        val mappedMessages = mapResumedMessages(resumed.messages)
        val openApproval = resumed.openApprovals.firstOrNull()
        val openClarify = resumed.openClarifies.firstOrNull()
        val openSensitive = resumed.openSensitivePrompts.firstOrNull()
        val hasOpenRequest = openApproval != null || openClarify != null || openSensitive != null

        val previousSession = _state.value.sessions[sessionKey]
        val previousLastAgentMsg = previousSession?.messages?.lastOrNull {
            it.author == MessageAuthor.AGENT && it.text.isNotBlank()
        }
        val newLastAgentMsg = mappedMessages.lastOrNull {
            it.author == MessageAuthor.AGENT && it.text.isNotBlank()
        }
        val precedingUserDtoForLastAgent = run {
            val lastAssistantDtoIdx = resumed.messages.indexOfLast {
                it.role.equals("assistant", ignoreCase = true) && it.text.isNotBlank()
            }
            if (lastAssistantDtoIdx > 0) {
                resumed.messages.subList(0, lastAssistantDtoIdx).lastOrNull {
                    it.role.equals("user", ignoreCase = true)
                }
            } else {
                null
            }
        }
        val isLastTurnInterAgentOrInternal = isInterAgentOrInternalTurn(
            precedingUserText = precedingUserDtoForLastAgent?.text,
            precedingDisplayKind = precedingUserDtoForLastAgent?.displayKind,
        )

        var updatedSession: ChatSession? = null
        var newlyArrivedPreview: String? = null
        var newlyArrivedSignature: String? = null

        var reconciledOutboxIds: List<String> = emptyList()
        if (!resumed.running && effectiveId.isNotBlank()) {
            clearStreamBuffer(effectiveId)
        }
        val activeBufferedText = if (resumed.running && effectiveId.isNotBlank()) {
            synchronized(streamLock) { activeStreamBuffers[effectiveId]?.textBuilder?.toString() }.orEmpty()
        } else {
            ""
        }
        _state.update { st ->
            val current = st.sessions[sessionKey] ?: return@update st
            val mergedMessages = mergeServerMessagesWithLocal(
                local = current.messages,
                server = mappedMessages,
                serverIsRunning = resumed.running,
            )
            val keptIds = mergedMessages.mapTo(HashSet()) { it.id }
            reconciledOutboxIds = current.messages
                .filter { m ->
                    (m.outboxStatus != null || m.isPendingSend || m.id.startsWith("u-") || m.id.startsWith("vn-")) &&
                        m.id !in keptIds
                }
                .map { it.id }
            val nextId = effectiveId.ifBlank { current.id }
            val hasLiveAgentStream = mergedMessages.any { it.author == MessageAuthor.AGENT && it.isStreaming }
            val effectiveStreaming = resumed.running
            val hasStreamedVisibleText = activeBufferedText.isNotBlank() ||
                mergedMessages.any { it.author == MessageAuthor.AGENT && it.isStreaming && it.text.isNotBlank() }
            val next = current.copy(
                id = nextId,
                messages = mergedMessages,
                isStreaming = effectiveStreaming,
                pendingApproval = openApproval,
                pendingClarify = openClarify,
                pendingSensitivePrompt = openSensitive,
                activeThinkingText = if (effectiveStreaming) current.activeThinkingText else "",
                activeToolLabel = if (effectiveStreaming) current.activeToolLabel else null,
                activeMood = when {
                    hasOpenRequest -> BuddyMood.WAITING_APPROVAL
                    effectiveStreaming -> when {
                        hasStreamedVisibleText || current.activeMood == BuddyMood.SPEAKING -> BuddyMood.SPEAKING
                        current.activeMood == BuddyMood.USING_TOOL && hasLiveAgentStream -> BuddyMood.USING_TOOL
                        else -> BuddyMood.THINKING
                    }
                    else -> if (current.activeMood == BuddyMood.WAITING_APPROVAL ||
                        current.activeMood == BuddyMood.THINKING ||
                        current.activeMood == BuddyMood.SPEAKING ||
                        current.activeMood == BuddyMood.USING_TOOL ||
                        current.activeMood == BuddyMood.HAPPY
                    ) {
                        BuddyMood.IDLE
                    } else {
                        current.activeMood
                    }
                },
                lastSeq = maxOf(current.lastSeq, resumed.lastSeq),
            )
            updatedSession = next

            val agentLastText = newLastAgentMsg?.text?.trim().orEmpty()
            val prevLastText = previousLastAgentMsg?.text?.trim().orEmpty()
            val isSilentReplyText = isIntentionalSilenceText(agentLastText)
            val mentionsUser = !isSilentReplyText && dev.hermes.android.core.model.UserMentionMatcher.containsUserMention(agentLastText)
            val suppressNoiseAlert = isSilentReplyText || (isLastTurnInterAgentOrInternal && !mentionsUser)
            val hasNewAssistantMessage = newLastAgentMsg != null &&
                agentLastText.isNotEmpty() &&
                agentLastText != prevLastText

            val isViewingThisChat = appInForeground.get() && activeChatSessionKey == sessionKey
            val sig = newLastAgentMsg?.let { buildMessageSignature(nextId, it) }
            if ((isViewingThisChat || suppressNoiseAlert) && sig != null) {
                lastNotifiedSignatures[current.targetId] = sig
            } else if (notifyOnNewMessage && hasNewAssistantMessage && sig != null) {
                val alreadyNotified = lastNotifiedSignatures[current.targetId] == sig
                if (!alreadyNotified) {
                    newlyArrivedPreview = agentLastText
                    newlyArrivedSignature = sig
                }
            } else if (!notifyOnNewMessage && sig != null && lastNotifiedSignatures[current.targetId].isNullOrBlank()) {
                // Record baseline signature on initial sync so we don't fire stale notifications later
                lastNotifiedSignatures[current.targetId] = sig
            }

            val nextAgents = if (current.kind == HomeItemKind.AGENT) {
                st.agents.map { ag ->
                    if (ag.id == current.targetId) {
                        val shouldIncrementUnread = !suppressNoiseAlert &&
                            notifyOnNewMessage &&
                            hasNewAssistantMessage &&
                            !isViewingThisChat &&
                            newlyArrivedSignature != null
                        ag.copy(
                            lastSessionId = if (explicitlySelectedSessionIds.containsKey(sessionKey)) ag.lastSessionId else nextId,
                            canonicalSessionId = ag.canonicalSessionId ?: if (resumed.title.equals("Bot Chat", ignoreCase = true)) nextId else null,
                            lastPreview = when {
                                isSilentReplyText -> ag.lastPreview.ifBlank { agentLastText }
                                agentLastText.isNotBlank() -> agentLastText
                                else -> ag.lastPreview
                            },
                            lastUpdatedLabel = newLastAgentMsg?.timestampLabel?.takeIf { it.isNotBlank() } ?: ag.lastUpdatedLabel,
                            unreadCount = when {
                                isViewingThisChat -> 0
                                shouldIncrementUnread -> ag.unreadCount + 1
                                else -> ag.unreadCount
                            },
                            hasPendingApproval = hasOpenRequest,
                            mood = if (hasOpenRequest) BuddyMood.WAITING_APPROVAL else ag.mood,
                        )
                    } else {
                        ag
                    }
                }
            } else {
                st.agents
            }

            st.copy(
                agents = nextAgents,
                sessions = st.sessions + (sessionKey to next),
            )
        }

        if (reconciledOutboxIds.isNotEmpty()) {
            reconciledOutboxIds.forEach { id ->
                runCatching { localCache.deleteOutbox(id) }
            }
        }
        // Note: HermesCacheMappers never persists pendingSensitivePrompt to Room
        updatedSession?.let { persistSessionAsync(sessionKey, it) }

        val preview = newlyArrivedPreview
        val sig = newlyArrivedSignature
        val targetId = updatedSession?.targetId
        if (preview != null && sig != null && targetId != null) {
            recordNotifiedSignature(targetId, sig)
            persistCatalogAsync()
            val agentName = _state.value.agents.firstOrNull { it.id == targetId }?.displayName ?: "Doomie"
            notifyIfBackground(
                ParsedPushNotification(
                    type = "reply",
                    title = agentName,
                    body = preview.take(280),
                    sessionId = effectiveId.ifBlank { updatedSession?.id },
                    agentId = targetId,
                ),
            )
        }
    }

    // -------------------------------------------------------------------------
    // Chat, Attachments, Steer, Approvals, Clarify, Sensitive Prompts
    // -------------------------------------------------------------------------

    private fun persistStagedPreviewCopy(
        attId: String,
        name: String,
        bytes: ByteArray,
        fallbackUri: String?,
    ): Pair<String?, String?> {
        if (bytes.isEmpty()) return null to fallbackUri
        return runCatching {
            val sharedDir = File(context.cacheDir, "shared_media").apply { mkdirs() }
            val safeFileName = name.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "attachment" }
            val localCopy = File(sharedDir, "${attId}_$safeFileName")
            localCopy.writeBytes(bytes)
            localCopy.absolutePath to android.net.Uri.fromFile(localCopy).toString()
        }.getOrElse { null to fallbackUri }
    }

    fun stageImageAttachment(
        sessionKey: String,
        name: String,
        mimeType: String,
        bytes: ByteArray,
        previewUri: String? = null,
    ) {
        val attId = "att-${UUID.randomUUID()}"
        val resolvedName = name.ifBlank { "image.jpg" }
        val (localPath, stablePreviewUri) = persistStagedPreviewCopy(attId, resolvedName, bytes, previewUri)
        val att = ChatAttachment(
            id = attId,
            name = resolvedName,
            mimeType = mimeType.ifBlank { "image/jpeg" },
            sizeBytes = bytes.size.toLong(),
            isImage = true,
            previewUri = stablePreviewUri,
            localFilePath = localPath,
        )
        stagedAttachmentBytes[att.id] = bytes
        _state.update { st ->
            val session = st.sessions[sessionKey] ?: return@update st
            st.copy(
                sessions = st.sessions + (
                    sessionKey to session.copy(stagedAttachments = session.stagedAttachments + att)
                ),
            )
        }
    }

    fun stageFileAttachment(
        sessionKey: String,
        name: String,
        mimeType: String,
        bytes: ByteArray,
        previewUri: String? = null,
    ) {
        val attId = "att-${UUID.randomUUID()}"
        val resolvedName = name.ifBlank { "document.bin" }
        val resolvedMime = mimeType.ifBlank { "application/octet-stream" }
        val isImageFile = resolvedMime.startsWith("image/", ignoreCase = true)
        val (localPath, stablePreviewUri) = if (isImageFile) {
            persistStagedPreviewCopy(attId, resolvedName, bytes, previewUri)
        } else {
            null to previewUri
        }
        val att = ChatAttachment(
            id = attId,
            name = resolvedName,
            mimeType = resolvedMime,
            sizeBytes = bytes.size.toLong(),
            isImage = isImageFile,
            previewUri = stablePreviewUri,
            localFilePath = localPath,
        )
        stagedAttachmentBytes[att.id] = bytes
        _state.update { st ->
            val session = st.sessions[sessionKey] ?: return@update st
            st.copy(
                sessions = st.sessions + (
                    sessionKey to session.copy(stagedAttachments = session.stagedAttachments + att)
                ),
            )
        }
    }

    fun removeStagedAttachment(sessionKey: String, attachmentId: String) {
        val removed = _state.value.sessions[sessionKey]?.stagedAttachments?.firstOrNull { it.id == attachmentId }
        stagedAttachmentBytes.remove(attachmentId)
        removed?.localFilePath?.let { path -> runCatching { File(path).delete() } }
        _state.update { st ->
            val session = st.sessions[sessionKey] ?: return@update st
            st.copy(
                sessions = st.sessions + (
                    sessionKey to session.copy(
                        stagedAttachments = session.stagedAttachments.filterNot { it.id == attachmentId },
                    )
                ),
            )
        }
    }

    /**
     * Stages inbound Share-to-Doomie / `ACTION_PROCESS_TEXT` content into the target conversation's
     * draft and `stagedAttachments` WITHOUT ever auto-sending (`prompt.submit` / `groups.send`).
     */
    fun stageSharedContent(
        sessionKey: String,
        sharedText: String? = null,
        sharedAttachments: List<ChatAttachment> = emptyList(),
        attachmentBytes: Map<String, ByteArray> = emptyMap(),
    ) {
        if (sessionKey.isBlank()) return
        attachmentBytes.forEach { (id, bytes) ->
            stagedAttachmentBytes[id] = bytes
        }
        val cleanShared = sharedText?.trim()?.takeIf { it.isNotEmpty() }

        // Ensure target session exists in state without dispatching any turn
        if (_state.value.sessions[sessionKey] == null) {
            when {
                sessionKey.startsWith("agent:") -> {
                    val agentId = sessionKey.removePrefix("agent:")
                    if (agentId.isNotBlank()) {
                        openAgentSession(agentId)
                    }
                }
                sessionKey.startsWith("group:") -> {
                    val groupId = sessionKey.removePrefix("group:")
                    val grp = _state.value.groups.firstOrNull { it.id == groupId }
                    if (groupId.isNotBlank()) {
                        val created = ChatSession(
                            id = groupId,
                            kind = HomeItemKind.GROUP,
                            targetId = groupId,
                            title = grp?.name ?: groupId,
                            subtitle = "${grp?.memberIds?.size ?: 0} agents",
                            agentProfileId = grp?.memberIds?.firstOrNull() ?: "default",
                            groupId = groupId,
                            groupMembers = grp?.memberStatuses.orEmpty(),
                        )
                        _state.update { st -> st.copy(sessions = st.sessions + (sessionKey to created)) }
                        persistSessionAsync(sessionKey, created)
                    }
                }
            }
        }

        var draftToPersist: String? = null
        _state.update { st ->
            val nextSettings = if (cleanShared != null) {
                val existingDraft = liveSessionDrafts[sessionKey]
                    ?: st.settings.sessionDrafts[sessionKey].orEmpty()
                val merged = if (existingDraft.isBlank()) {
                    cleanShared
                } else {
                    "$existingDraft\n$cleanShared"
                }.take(4000)
                draftToPersist = merged
                st.settings.copy(sessionDrafts = st.settings.sessionDrafts + (sessionKey to merged))
            } else {
                st.settings
            }
            val currentSession = st.sessions[sessionKey]
            val nextSessions = if (currentSession != null && sharedAttachments.isNotEmpty()) {
                val existingIds = currentSession.stagedAttachments.mapTo(HashSet()) { it.id }
                val toAdd = sharedAttachments.filter { it.id !in existingIds }
                st.sessions + (
                    sessionKey to currentSession.copy(
                        stagedAttachments = currentSession.stagedAttachments + toAdd,
                    )
                )
            } else {
                st.sessions
            }
            st.copy(settings = nextSettings, sessions = nextSessions)
        }
        draftToPersist?.let { draft ->
            liveSessionDrafts[sessionKey] = draft
            _sessionDrafts.update { it + (sessionKey to draft) }
            persistSessionDraftSerialized(sessionKey, draft, debounceMs = 0L)
        }
    }

    fun stageKanbanTask(sessionKey: String, task: dev.hermes.android.ui.chat.StagedKanbanTask) {
        _state.update { st ->
            val current = st.stagedKanbanTasksBySession[sessionKey].orEmpty()
            if (current.any { it.projectId == task.projectId && it.taskId == task.taskId }) {
                st
            } else {
                st.copy(
                    stagedKanbanTasksBySession = st.stagedKanbanTasksBySession + (sessionKey to (current + task)),
                )
            }
        }
    }

    fun removeStagedKanbanTask(sessionKey: String, taskId: String) {
        _state.update { st ->
            val current = st.stagedKanbanTasksBySession[sessionKey].orEmpty()
            val next = current.filterNot { it.taskId == taskId }
            val nextMap = if (next.isEmpty()) {
                st.stagedKanbanTasksBySession - sessionKey
            } else {
                st.stagedKanbanTasksBySession + (sessionKey to next)
            }
            st.copy(stagedKanbanTasksBySession = nextMap)
        }
    }

    fun sendMessage(
        sessionKey: String,
        text: String,
        mentions: List<String> = emptyList(),
        voiceTurn: Boolean = false,
        overrideAttachments: List<ChatAttachment>? = null,
    ) {
        val rawClean = text.trim()
        val session = _state.value.sessions[sessionKey] ?: return
        val attachmentsToSend = overrideAttachments ?: session.stagedAttachments
        val stagedKanban = _state.value.stagedKanbanTasksBySession[sessionKey].orEmpty()
        if (rawClean.isEmpty() && attachmentsToSend.isEmpty() && stagedKanban.isEmpty()) return
        val effectiveBody = if (attachmentsToSend.isEmpty()) {
            dev.hermes.android.ui.chat.InlineAttachmentMarkers.stripAllTokens(rawClean)
        } else {
            rawClean
        }
        val clean = if (stagedKanban.isNotEmpty()) {
            dev.hermes.android.ui.chat.KanbanMessageCodec.encode(stagedKanban, effectiveBody)
        } else {
            effectiveBody
        }

        val eventId = "u-${nowMillis()}-${UUID.randomUUID().toString().take(6)}"
        val isGroup = session.kind == HomeItemKind.GROUP && session.groupId != null
        val isCurrentlyOffline = _state.value.connectionState !is ConnectionState.Connected &&
            _state.value.settings.serverUrl.isNotBlank()

        val persistedAttachments = persistOutboxAttachmentFiles(attachmentsToSend)
        val userMsg = ChatMessage(
            id = eventId,
            author = MessageAuthor.USER,
            text = clean,
            timestampLabel = dev.hermes.android.core.model.TimestampFormat.formatClockTime(nowMillis()),
            attachments = persistedAttachments,
            seq = if (isGroup) 0L else session.lastSeq + 1L,
            isPendingSend = isCurrentlyOffline,
            outboxStatus = if (isCurrentlyOffline) OutboxStatus.PENDING else null,
        )

        val updated = session.copy(
            messages = session.messages + userMsg,
            stagedAttachments = emptyList(),
            isStreaming = !isCurrentlyOffline,
            activeMood = if (isCurrentlyOffline) session.activeMood else BuddyMood.THINKING,
        )
        val sentNowMs = nowMillis()
        val sentNowIso = java.time.Instant.ofEpochMilli(sentNowMs).toString()
        val sentNowClock = dev.hermes.android.core.model.TimestampFormat.formatClockTime(sentNowMs)
        chatScrollPositionsMap.remove(sessionKey)
        liveSessionDrafts.remove(sessionKey)
        _sessionDrafts.update { it - sessionKey }
        _state.update { st ->
            val nextSettings = if (sessionKey in st.settings.sessionDrafts) {
                st.settings.copy(sessionDrafts = st.settings.sessionDrafts - sessionKey)
            } else {
                st.settings
            }
            val nextAgents = if (session.kind == HomeItemKind.AGENT) {
                st.agents.map { ag ->
                    if (ag.id == session.targetId) {
                        ag.copy(lastActiveIso = sentNowIso, lastUpdatedLabel = sentNowClock)
                    } else {
                        ag
                    }
                }
            } else {
                st.agents
            }
            val nextGroups = if (session.kind == HomeItemKind.GROUP) {
                val gid = session.groupId ?: session.targetId
                st.groups.map { g ->
                    if (g.id == gid) {
                        g.copy(lastActiveIso = sentNowIso, lastUpdatedLabel = sentNowClock)
                    } else {
                        g
                    }
                }
            } else {
                st.groups
            }
            val nextProjects = if (!session.projectId.isNullOrBlank()) {
                st.projects.map { p ->
                    if (p.id == session.projectId) {
                        p.copy(lastActiveIso = sentNowIso, lastUpdatedLabel = sentNowClock)
                    } else {
                        p
                    }
                }
            } else {
                st.projects
            }
            st.copy(
                settings = nextSettings,
                agents = nextAgents,
                groups = nextGroups,
                projects = nextProjects,
                sessions = st.sessions + (sessionKey to updated),
                stagedKanbanTasksBySession = st.stagedKanbanTasksBySession - sessionKey,
            )
        }
        syncBackgroundServiceState()

        val outboxEntry = OutboxMessage(
            messageId = eventId,
            sessionKey = sessionKey,
            text = clean,
            mentions = mentions,
            voiceTurn = voiceTurn,
            attachments = persistedAttachments,
            status = OutboxStatus.PENDING,
            createdAtMillis = nowMillis(),
            attemptCount = 0,
        )

        if (isCurrentlyOffline) {
            persistSessionDraftSerialized(sessionKey, "")
            scope.launch(ioDispatcher) {
                runCatching { localCache.saveSession(sessionKey, updated) }
                runCatching { localCache.upsertOutbox(outboxEntry) }
            }
            ensureBackgroundConnected()
            return
        }

        persistSessionDraftSerialized(sessionKey, "")
        scope.launch(ioDispatcher) {
            runCatching { localCache.saveSession(sessionKey, updated) }
            runCatching { localCache.upsertOutbox(outboxEntry) }
            dispatchOutboxEntry(outboxEntry, isInitialOnlineSend = true)
        }
    }

    fun retryOutboxMessage(sessionKey: String, messageId: String) {
        _state.update { st ->
            val cur = st.sessions[sessionKey] ?: return@update st
            val nextMsgs = cur.messages.map { m ->
                if (m.id == messageId) {
                    m.copy(
                        isPendingSend = true,
                        outboxStatus = OutboxStatus.PENDING,
                        outboxError = null,
                    )
                } else {
                    m
                }
            }
            st.copy(sessions = st.sessions + (sessionKey to cur.copy(messages = nextMsgs)))
        }
        scope.launch(ioDispatcher) {
            val existingOutbox = runCatching { localCache.getOutboxMessage(messageId) }.getOrNull()
            val msgInState = _state.value.sessions[sessionKey]?.messages?.firstOrNull { it.id == messageId }
            if (existingOutbox != null) {
                runCatching { localCache.markOutboxPending(messageId, existingOutbox.attemptCount) }
            } else if (msgInState != null) {
                val persistedAtts = persistOutboxAttachmentFiles(msgInState.attachments)
                runCatching {
                    localCache.upsertOutbox(
                        OutboxMessage(
                            messageId = messageId,
                            sessionKey = sessionKey,
                            text = msgInState.text,
                            localAudioPath = msgInState.voiceNote?.localAudioPath,
                            attachments = persistedAtts,
                            status = OutboxStatus.PENDING,
                            createdAtMillis = nowMillis(),
                        ),
                    )
                }
            }
            _state.value.sessions[sessionKey]?.let { runCatching { localCache.saveSession(sessionKey, it) } }

            if (_state.value.connectionState is ConnectionState.Connected) {
                flushOfflineOutbox(targetMessageId = messageId)
            } else {
                ensureBackgroundConnected()
            }
        }
    }

    fun editFailedOutboxMessage(sessionKey: String, messageId: String): String {
        val currentSession = _state.value.sessions[sessionKey] ?: return ""
        val targetMsg = currentSession.messages.firstOrNull { it.id == messageId } ?: return ""
        val recoveredText = targetMsg.text
        val attachmentsToRestore = targetMsg.attachments
        val cleanRecovered = recoveredText.take(4000)
        if (cleanRecovered.isBlank()) {
            liveSessionDrafts.remove(sessionKey)
            _sessionDrafts.update { it - sessionKey }
        } else {
            liveSessionDrafts[sessionKey] = cleanRecovered
            _sessionDrafts.update { it + (sessionKey to cleanRecovered) }
        }

        _state.update { st ->
            val cur = st.sessions[sessionKey] ?: return@update st
            val nextMsgs = cur.messages.filterNot { it.id == messageId }
            val existingAttIds = cur.stagedAttachments.mapTo(HashSet()) { it.id }
            val restoredAtts = attachmentsToRestore.filter { it.id !in existingAttIds }
            val nextDrafts = if (recoveredText.isBlank()) {
                st.settings.sessionDrafts - sessionKey
            } else {
                st.settings.sessionDrafts + (sessionKey to recoveredText.take(4000))
            }
            st.copy(
                settings = st.settings.copy(sessionDrafts = nextDrafts),
                sessions = st.sessions + (
                    sessionKey to cur.copy(
                        messages = nextMsgs,
                        stagedAttachments = cur.stagedAttachments + restoredAtts,
                    )
                ),
            )
        }

        scope.launch(ioDispatcher) {
            attachmentsToRestore.forEach { att ->
                val path = att.localFilePath
                if (!path.isNullOrBlank() && !stagedAttachmentBytes.containsKey(att.id)) {
                    runCatching {
                        val file = File(path)
                        if (file.isFile) {
                            stagedAttachmentBytes[att.id] = file.readBytes()
                        }
                    }
                }
            }
            runCatching { localCache.deleteOutbox(messageId) }
            _state.value.sessions[sessionKey]?.let { runCatching { localCache.saveSession(sessionKey, it) } }
        }
        persistSessionDraftSerialized(sessionKey, recoveredText)
        return recoveredText
    }

    fun cancelOutboxMessage(sessionKey: String, messageId: String) {
        val targetMsg = _state.value.sessions[sessionKey]?.messages?.firstOrNull { it.id == messageId }
        _state.update { st ->
            val cur = st.sessions[sessionKey] ?: return@update st
            val remaining = cur.messages.filterNot { it.id == messageId }
            // Collapse any duplicate empty streaming agent placeholders left behind after removing an outbox item
            val streamingIndices = remaining.indices.filter {
                remaining[it].author == MessageAuthor.AGENT && remaining[it].isStreaming
            }
            val nextMsgs = if (streamingIndices.size > 1) {
                val keepIdx = streamingIndices.lastOrNull { idx ->
                    val m = remaining[idx]
                    m.text.isNotBlank() || m.toolSteps.isNotEmpty() || !m.thinkingText.isNullOrBlank()
                } ?: streamingIndices.last()
                remaining.filterIndexed { idx, _ -> idx !in streamingIndices || idx == keepIdx }
            } else {
                remaining
            }
            st.copy(sessions = st.sessions + (sessionKey to cur.copy(messages = nextMsgs)))
        }
        scope.launch(ioDispatcher) {
            val outboxEntry = runCatching { localCache.getOutboxMessage(messageId) }.getOrNull()
            cleanupOutboxAttachmentFiles(targetMsg?.attachments.orEmpty() + outboxEntry?.attachments.orEmpty())
            runCatching { localCache.deleteOutbox(messageId) }
            _state.value.sessions[sessionKey]?.let { runCatching { localCache.saveSession(sessionKey, it) } }
        }
    }

    private suspend fun flushOfflineOutbox(targetMessageId: String? = null) {
        outboxFlushMutex.withLock {
            val allEntries = runCatching { localCache.loadPendingOutbox() }.getOrDefault(emptyList())
            val pending = allEntries.filter { entry ->
                entry.status == OutboxStatus.PENDING ||
                    (targetMessageId == null && entry.status == OutboxStatus.FAILED && entry.attemptCount < 3) ||
                    (targetMessageId != null && entry.messageId == targetMessageId)
            }
            if (pending.isEmpty()) return
            for (queued in pending) {
                if (_state.value.connectionState !is ConnectionState.Connected) break
                val dispatched = dispatchOutboxEntry(queued, isInitialOnlineSend = false)
                if (!dispatched && _state.value.connectionState !is ConnectionState.Connected) {
                    break
                }
            }
        }
    }

    private suspend fun dispatchOutboxEntry(
        queued: OutboxMessage,
        isInitialOnlineSend: Boolean,
    ): Boolean {
        val session = _state.value.sessions[queued.sessionKey]
        if (session == null) {
            runCatching { localCache.deleteOutbox(queued.messageId) }
            cleanupOutboxAttachmentFiles(queued.attachments)
            return false
        }

        val result = runCatching {
            val activeSession = if (session.kind == HomeItemKind.GROUP && session.groupId != null) {
                session
            } else {
                ensureSubscribedSession(queued.sessionKey, session)
            }

            // If this is a queued/failed voice note whose transcription didn't finish yet,
            // re-transcribe the saved local WAV clip before submitting.
            var effectiveText = queued.text
            if (queued.voiceTurn && effectiveText.isBlank()) {
                val voiceMsg = activeSession.messages.firstOrNull { it.id == queued.messageId }
                val vn = voiceMsg?.voiceNote
                val wavPath = queued.localAudioPath?.takeIf { it.isNotBlank() }
                    ?: vn?.localAudioPath?.takeIf { it.isNotBlank() }
                val wavFile = wavPath?.let { File(it) }
                if (wavFile == null || !wavFile.isFile) {
                    throw IllegalStateException("Voice note audio file unavailable")
                }
                val wavBytes = wavFile.readBytes()
                val pcmBytes = if (wavBytes.size > 44) wavBytes.copyOfRange(44, wavBytes.size) else ByteArray(0)
                val settingsNow = _state.value.settings
                val useLocalStt = settingsNow.sttEngineMode == SttEngineMode.ON_DEVICE_PARAKEET &&
                    parakeetStt.modelState.value is ParakeetModelState.Ready
                val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
                val clip = RecordedVoiceClip(
                    pcmBytes = pcmBytes,
                    wavBytes = wavBytes,
                    durationSeconds = vn?.durationSeconds ?: 0,
                    waveformBars = vn?.waveformBars ?: emptyList(),
                    useOnDeviceStt = useLocalStt,
                    baseUrl = settingsNow.serverUrl,
                    profile = activeSession.agentProfileId,
                    bearerToken = token,
                )
                val transcribed = voiceEngine.transcribeVoiceClip(clip).getOrThrow().trim()
                if (transcribed.isEmpty()) {
                    throw IllegalStateException("No speech detected in voice note")
                }
                effectiveText = transcribed
                runCatching { localCache.upsertOutbox(queued.copy(text = transcribed)) }
                _state.update { st ->
                    val cur = st.sessions[queued.sessionKey] ?: return@update st
                    val updatedMsgs = cur.messages.map { m ->
                        if (m.id == queued.messageId) {
                            m.copy(
                                text = transcribed,
                                voiceNote = m.voiceNote?.copy(
                                    isTranscribing = false,
                                    transcript = transcribed,
                                ),
                            )
                        } else {
                            m
                        }
                    }
                    st.copy(sessions = st.sessions + (queued.sessionKey to cur.copy(messages = updatedMsgs)))
                }
            }

            val baseUrl = _state.value.settings.serverUrl
            val targetGroupId = activeSession.groupId
            val isGroupSend = activeSession.kind == HomeItemKind.GROUP && targetGroupId != null
            val backendPromptText = dev.hermes.android.ui.chat.InlineAttachmentMarkers.formatForBackendPrompt(
                text = effectiveText,
                attachmentCount = queued.attachments.size,
            )

            if (isGroupSend) {
                val groupManifest = mutableListOf<dev.hermes.android.core.protocol.GroupAttachmentManifestDto>()
                for (att in queued.attachments) {
                    val rawBytes = stagedAttachmentBytes[att.id]
                        ?: att.localFilePath?.let { path ->
                            runCatching { File(path).takeIf { it.isFile }?.readBytes() }.getOrNull()
                        }
                    if (rawBytes != null) {
                        if (rawBytes.size > 15_000_000) {
                            throw IllegalArgumentException("File exceeds the 15 MB group chat attachment limit")
                        }
                        groupManifest += gateway.uploadGroupAttachment(
                            roomId = targetGroupId!!,
                            uploadId = "${queued.messageId}_${att.id}",
                            name = att.name,
                            declaredMime = att.mimeType,
                            isImageHint = att.isImage,
                            bytes = rawBytes,
                        )
                    }
                }
                markGroupOptimisticallyWorking(targetGroupId!!, backendPromptText, queued.mentions)
                val sendRes = gateway.sendGroupMessage(
                    roomId = targetGroupId,
                    text = backendPromptText,
                    mentions = queued.mentions,
                    eventId = queued.messageId,
                    attachments = groupManifest,
                )
                val assignedSeq = (sendRes as? JsonObject)?.let { obj ->
                    (obj["seq"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
                        ?: ((obj["event"] as? JsonObject)?.get("seq") as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
                }
                if (assignedSeq != null && assignedSeq > 0L) {
                    _state.update { st ->
                        val cur = st.sessions[queued.sessionKey] ?: return@update st
                        val stampedMsgs = cur.messages.map { m ->
                            if (m.id == queued.messageId && m.seq <= 0L) {
                                m.copy(seq = assignedSeq)
                            } else {
                                m
                            }
                        }
                        st.copy(sessions = st.sessions + (queued.sessionKey to cur.copy(messages = stampedMsgs)))
                    }
                }
                ensureGroupBackstopPolling(targetGroupId, justSent = true)
            } else {
                for (att in queued.attachments) {
                    val rawBytes = stagedAttachmentBytes[att.id]
                        ?: att.localFilePath?.let { path ->
                            runCatching { File(path).takeIf { it.isFile }?.readBytes() }.getOrNull()
                        }
                    if (rawBytes != null) {
                        if (att.isImage) {
                            gateway.attachImageBytes(
                                sessionId = activeSession.id,
                                profile = activeSession.agentProfileId,
                                bytes = rawBytes,
                                mimeType = att.mimeType,
                                filename = att.name,
                            )
                        } else if (baseUrl.isNotBlank()) {
                            val uploaded = httpClient.uploadChatFile(
                                baseUrl = baseUrl,
                                fileName = att.name,
                                mimeType = att.mimeType,
                                bytes = rawBytes,
                                profile = activeSession.agentProfileId,
                            )
                            gateway.attachFile(
                                sessionId = activeSession.id,
                                profile = activeSession.agentProfileId,
                                stagedPath = uploaded.path,
                                name = att.name,
                                mimeType = att.mimeType,
                            )
                        }
                    }
                }
                try {
                    gateway.submitPrompt(
                        sessionId = activeSession.id,
                        profile = activeSession.agentProfileId,
                        text = backendPromptText,
                        voiceTurn = queued.voiceTurn,
                        submissionId = queued.messageId,
                    )
                } catch (submitErr: Throwable) {
                    val msg = submitErr.message.orEmpty()
                    if (msg.contains("permission_denied", ignoreCase = true) ||
                        msg.contains("resume", ignoreCase = true) ||
                        msg.contains("not_found", ignoreCase = true)
                    ) {
                        val recovered = ensureSubscribedSession(queued.sessionKey, activeSession, forceResubscribe = true)
                        gateway.submitPrompt(
                            sessionId = recovered.id,
                            profile = recovered.agentProfileId,
                            text = backendPromptText,
                            voiceTurn = queued.voiceTurn,
                            submissionId = queued.messageId,
                        )
                    } else {
                        throw submitErr
                    }
                }
            }
        }

        if (result.isSuccess) {
            runCatching { localCache.markOutboxSent(queued.messageId) }
            cleanupOutboxAttachmentFiles(queued.attachments)
            var updatedSession: ChatSession? = null
            _state.update { st ->
                val cur = st.sessions[queued.sessionKey] ?: return@update st
                val nextMsgs = cur.messages.map { m ->
                    if (m.id == queued.messageId) {
                        m.copy(
                            isPendingSend = false,
                            outboxStatus = null,
                            outboxError = null,
                        )
                    } else {
                        m
                    }
                }
                val shouldKickStreaming = !isInitialOnlineSend && cur.kind != HomeItemKind.GROUP
                val next = cur.copy(
                    messages = nextMsgs,
                    isStreaming = if (shouldKickStreaming) true else cur.isStreaming,
                    activeMood = if (shouldKickStreaming) BuddyMood.THINKING else cur.activeMood,
                )
                updatedSession = next
                st.copy(sessions = st.sessions + (queued.sessionKey to next))
            }
            updatedSession?.let { runCatching { localCache.saveSession(queued.sessionKey, it) } }
            return true
        }

        val err = result.exceptionOrNull()!!
        if (err is CancellationException) throw err

        val isOfflineOrTransient = _state.value.connectionState !is ConnectionState.Connected ||
            isTransientTransportError(err)

        if (isOfflineOrTransient) {
            runCatching { localCache.markOutboxPending(queued.messageId, queued.attemptCount + 1) }
            var updatedSession: ChatSession? = null
            _state.update { st ->
                val cur = st.sessions[queued.sessionKey] ?: return@update st
                val nextMsgs = cur.messages.map { m ->
                    if (m.id == queued.messageId) {
                        m.copy(
                            isPendingSend = true,
                            outboxStatus = OutboxStatus.PENDING,
                            outboxError = null,
                        )
                    } else {
                        m
                    }
                }
                val next = cur.copy(
                    messages = nextMsgs,
                    isStreaming = false,
                    activeMood = BuddyMood.IDLE,
                )
                updatedSession = next
                st.copy(sessions = st.sessions + (queued.sessionKey to next))
            }
            updatedSession?.let { runCatching { localCache.saveSession(queued.sessionKey, it) } }
            if (isInitialOnlineSend) {
                ensureBackgroundConnected()
            }
        } else {
            val mappedErr = UserErrorMapper.map(err, context).message
            runCatching { localCache.markOutboxFailed(queued.messageId, mappedErr, queued.attemptCount + 1) }
            var updatedSession: ChatSession? = null
            _state.update { st ->
                val cur = st.sessions[queued.sessionKey] ?: return@update st
                val nextMsgs = cur.messages.map { m ->
                    if (m.id == queued.messageId) {
                        m.copy(
                            isPendingSend = false,
                            outboxStatus = OutboxStatus.FAILED,
                            outboxError = mappedErr,
                        )
                    } else {
                        m
                    }
                }
                val next = cur.copy(
                    messages = nextMsgs,
                    isStreaming = false,
                    activeMood = BuddyMood.IDLE,
                )
                updatedSession = next
                st.copy(sessions = st.sessions + (queued.sessionKey to next))
            }
            updatedSession?.let { runCatching { localCache.saveSession(queued.sessionKey, it) } }
            showToast(mappedErr)
        }
        return false
    }

    private fun outboxAttachmentsDir(): File =
        File(context.filesDir, "outbox_attachments").apply { mkdirs() }

    private fun persistOutboxAttachmentFiles(attachments: List<ChatAttachment>): List<ChatAttachment> {
        if (attachments.isEmpty()) return emptyList()
        val dir = outboxAttachmentsDir()
        return attachments.map { att ->
            val existingPath = att.localFilePath
            if (!existingPath.isNullOrBlank() && File(existingPath).isFile) {
                att
            } else {
                val bytes = stagedAttachmentBytes[att.id]
                if (bytes != null) {
                    val file = File(dir, att.id)
                    val written = runCatching {
                        file.writeBytes(bytes)
                        file.absolutePath
                    }.getOrNull()
                    if (written != null) att.copy(localFilePath = written) else att
                } else {
                    att
                }
            }
        }
    }

    private fun cleanupOutboxAttachmentFiles(attachments: List<ChatAttachment>) {
        val outboxDirPath = runCatching { outboxAttachmentsDir().canonicalPath }.getOrNull()
        attachments.forEach { att ->
            stagedAttachmentBytes.remove(att.id)
            att.localFilePath?.let { path ->
                val file = File(path)
                val isTempOutboxCopy = outboxDirPath != null &&
                    runCatching { file.parentFile?.canonicalPath == outboxDirPath }.getOrDefault(false)
                val previewMatchesLocal = att.previewUri?.contains(file.name) == true
                if (isTempOutboxCopy && !previewMatchesLocal) {
                    runCatching { file.delete() }
                }
            }
        }
    }

    private fun isTransientTransportError(err: Throwable): Boolean {
        val msg = err.message.orEmpty().lowercase()
        return err is java.io.IOException ||
            "not connected" in msg ||
            "connection closed" in msg ||
            "broken pipe" in msg ||
            "reset by peer" in msg ||
            "timed out" in msg ||
            "timeout" in msg
    }

    private suspend fun ensureSubscribedSession(
        sessionKey: String,
        session: ChatSession,
        forceResubscribe: Boolean = false,
    ): ChatSession {
        val profile = session.agentProfileId.ifBlank { "default" }
        val agent = if (session.kind == HomeItemKind.AGENT) {
            _state.value.agents.firstOrNull { it.id == session.targetId }
        } else {
            null
        }
        val canonicalId = agent?.canonicalSessionId?.takeIf { it.isNotBlank() }
        val isLocalPlaceholder = session.id.isBlank() || session.id.startsWith("sess-")
        val effectiveTargetId = if (isLocalPlaceholder && session.kind == HomeItemKind.AGENT && canonicalId != null) {
            canonicalId
        } else {
            session.id
        }
        val targetIsPlaceholder = effectiveTargetId.isBlank() || effectiveTargetId.startsWith("sess-")

        if (!forceResubscribe && !targetIsPlaceholder && gateway.isSessionSubscribed(effectiveTargetId)) {
            return session
        }

        var resumedResult: dev.hermes.android.core.protocol.SessionResumeResult? = null
        val resolvedSessionId = if (targetIsPlaceholder) {
            if (session.kind == HomeItemKind.AGENT && !explicitlySelectedSessionIds.containsKey(sessionKey)) {
                val existingBotChat = runCatching {
                    gateway.resumeSession(
                        sessionId = "",
                        profile = profile,
                        title = "Bot Chat",
                        displayProjection = true,
                    )
                }.getOrNull()
                val existingId = existingBotChat?.storedSessionId?.ifBlank { existingBotChat.sessionId }
                    ?.takeIf { it.isNotBlank() }
                if (existingId != null) {
                    resumedResult = existingBotChat
                    existingId
                } else {
                    gateway.createSession(profile = profile, title = "Bot Chat", hidden = true)
                }
            } else {
                gateway.createSession(profile = profile)
            }
        } else {
            val resumed = runCatching {
                gateway.resumeSession(
                    sessionId = effectiveTargetId,
                    profile = profile,
                    displayProjection = true,
                )
            }.getOrNull()
            val resumedId = resumed?.storedSessionId?.ifBlank { resumed.sessionId }?.takeIf { it.isNotBlank() }
            if (resumed != null && resumedId != null) {
                resumedResult = resumed
                resumedId
            } else if (session.kind == HomeItemKind.AGENT && !explicitlySelectedSessionIds.containsKey(sessionKey)) {
                gateway.createSession(profile = profile, title = "Bot Chat", hidden = true)
            } else {
                gateway.createSession(profile = profile)
            }
        }

        val currentLatest = _state.value.sessions[sessionKey] ?: session
        val hydratedHistory = resumedResult?.let { mapResumedMessages(it.messages) }.orEmpty()
        val mergedMessages = if (hydratedHistory.isNotEmpty()) {
            mergeServerMessagesWithLocal(local = currentLatest.messages, server = hydratedHistory)
        } else {
            currentLatest.messages
        }

        if (resolvedSessionId == currentLatest.id && mergedMessages == currentLatest.messages) {
            return currentLatest
        }

        val updatedSession = currentLatest.copy(
            id = resolvedSessionId,
            messages = mergedMessages,
            lastSeq = maxOf(currentLatest.lastSeq, resumedResult?.lastSeq ?: 0L),
        )
        _state.update { st ->
            val nextAgents = if (updatedSession.kind == HomeItemKind.AGENT && !explicitlySelectedSessionIds.containsKey(sessionKey)) {
                st.agents.map { ag ->
                    if (ag.id == updatedSession.targetId) {
                        ag.copy(
                            lastSessionId = resolvedSessionId,
                            canonicalSessionId = ag.canonicalSessionId ?: resolvedSessionId,
                        )
                    } else {
                        ag
                    }
                }
            } else {
                st.agents
            }
            st.copy(
                agents = nextAgents,
                sessions = st.sessions + (sessionKey to updatedSession),
            )
        }
        persistSessionAsync(sessionKey, updatedSession)
        return updatedSession
    }

    fun steerSession(sessionKey: String, text: String) {
        val rawClean = text.trim()
        val session = _state.value.sessions[sessionKey] ?: return
        val attachmentsToSend = session.stagedAttachments
        val stagedKanban = _state.value.stagedKanbanTasksBySession[sessionKey].orEmpty()
        if (rawClean.isEmpty() && attachmentsToSend.isEmpty() && stagedKanban.isEmpty()) return

        // Group rooms don't support sessions.steer; route follow-ups cleanly as group messages
        if (session.kind == HomeItemKind.GROUP && session.groupId != null) {
            sendMessage(sessionKey, rawClean)
            return
        }

        val persistedAttachments = persistOutboxAttachmentFiles(attachmentsToSend)
        val bubbleBody = if (persistedAttachments.isEmpty()) {
            dev.hermes.android.ui.chat.InlineAttachmentMarkers.stripAllTokens(rawClean)
        } else {
            rawClean
        }
        val bubbleText = if (stagedKanban.isNotEmpty()) {
            dev.hermes.android.ui.chat.KanbanMessageCodec.encode(stagedKanban, bubbleBody)
        } else {
            bubbleBody
        }
        val backendText = dev.hermes.android.ui.chat.InlineAttachmentMarkers.formatForBackendPrompt(
            text = bubbleText,
            attachmentCount = persistedAttachments.size,
        )

        val steerMsg = ChatMessage(
            id = "steer-${nowMillis()}-${UUID.randomUUID().toString().take(4)}",
            author = MessageAuthor.USER,
            text = bubbleText,
            timestampLabel = dev.hermes.android.core.model.TimestampFormat.formatClockTime(nowMillis()),
            attachments = persistedAttachments,
            isSteer = true,
            isPendingSend = true,
        )
        val updated = session.copy(
            messages = session.messages + steerMsg,
            stagedAttachments = emptyList(),
        )
        liveSessionDrafts.remove(sessionKey)
        _sessionDrafts.update { it - sessionKey }
        _state.update { st ->
            val nextSettings = if (sessionKey in st.settings.sessionDrafts) {
                st.settings.copy(sessionDrafts = st.settings.sessionDrafts - sessionKey)
            } else {
                st.settings
            }
            st.copy(
                settings = nextSettings,
                sessions = st.sessions + (sessionKey to updated),
                stagedKanbanTasksBySession = st.stagedKanbanTasksBySession - sessionKey,
            )
        }
        persistSessionAsync(sessionKey, updated)
        persistSessionDraftSerialized(sessionKey, "", debounceMs = 0L)

        val baseUrl = _state.value.settings.serverUrl
        scope.launch(ioDispatcher) {
            runCatching {
                val uploadedPathsByAttId = mutableMapOf<String, String>()
                for (att in persistedAttachments) {
                    val rawBytes = stagedAttachmentBytes[att.id]
                        ?: att.localFilePath?.let { path ->
                            runCatching { File(path).takeIf { it.isFile }?.readBytes() }.getOrNull()
                        }
                    if (rawBytes != null) {
                        if (att.isImage) {
                            val attachRes = gateway.attachImageBytes(
                                sessionId = session.id,
                                profile = session.agentProfileId,
                                bytes = rawBytes,
                                mimeType = att.mimeType,
                                filename = att.name,
                            )
                            val srvPath = (attachRes as? JsonObject)?.let { obj ->
                                (obj["staged_path"] as? JsonPrimitive)?.contentOrNull
                                    ?: (obj["path"] as? JsonPrimitive)?.contentOrNull
                            }
                            if (!srvPath.isNullOrBlank()) {
                                uploadedPathsByAttId[att.id] = srvPath
                            }
                        } else if (baseUrl.isNotBlank()) {
                            val uploaded = httpClient.uploadChatFile(
                                baseUrl = baseUrl,
                                fileName = att.name,
                                mimeType = att.mimeType,
                                bytes = rawBytes,
                                profile = session.agentProfileId,
                            )
                            gateway.attachFile(
                                sessionId = session.id,
                                profile = session.agentProfileId,
                                stagedPath = uploaded.path,
                                name = att.name,
                                mimeType = att.mimeType,
                            )
                            if (uploaded.path.isNotBlank()) {
                                uploadedPathsByAttId[att.id] = uploaded.path
                            }
                        }
                    }
                }
                gateway.steerSession(session.id, backendText, profile = session.agentProfileId)
                uploadedPathsByAttId
            }
                .onSuccess { uploadedPathsByAttId ->
                    cleanupOutboxAttachmentFiles(persistedAttachments)
                    var settledSession: ChatSession? = null
                    _state.update { st ->
                        val cur = st.sessions[sessionKey] ?: return@update st
                        val settled = cur.copy(
                            messages = cur.messages.map { m ->
                                if (m.id == steerMsg.id) {
                                    val updatedAtts = if (uploadedPathsByAttId.isEmpty()) {
                                        m.attachments
                                    } else {
                                        m.attachments.map { a ->
                                            val sp = uploadedPathsByAttId[a.id]
                                            if (!sp.isNullOrBlank() && a.stagedServerPath.isNullOrBlank()) {
                                                a.copy(stagedServerPath = sp)
                                            } else {
                                                a
                                            }
                                        }
                                    }
                                    m.copy(isPendingSend = false, attachments = updatedAtts)
                                } else {
                                    m
                                }
                            },
                        )
                        settledSession = settled
                        st.copy(sessions = st.sessions + (sessionKey to settled))
                    }
                    settledSession?.let { persistSessionAsync(sessionKey, it) }
                }
                .onFailure { err ->
                    _state.update { st ->
                        val cur = st.sessions[sessionKey] ?: return@update st
                        st.copy(
                            sessions = st.sessions + (
                                sessionKey to cur.copy(
                                    messages = cur.messages.filterNot { it.id == steerMsg.id },
                                    stagedAttachments = if (cur.stagedAttachments.isEmpty()) persistedAttachments else cur.stagedAttachments,
                                )
                                ),
                        )
                    }
                    showToast(err.message ?: "Unable to steer session")
                }
        }
    }

    fun enqueueFollowUp(
        sessionKey: String,
        text: String,
        mentions: List<String> = emptyList(),
    ) {
        val rawClean = text.trim()
        val session = _state.value.sessions[sessionKey] ?: return
        val attachmentsToQueue = session.stagedAttachments
        val stagedKanban = _state.value.stagedKanbanTasksBySession[sessionKey].orEmpty()
        if (rawClean.isEmpty() && attachmentsToQueue.isEmpty() && stagedKanban.isEmpty()) return
        val isBusy = session.isStreaming ||
            (session.kind == HomeItemKind.GROUP && session.groupMembers.any {
                it.mood == BuddyMood.THINKING || it.mood == BuddyMood.SPEAKING || it.mood == BuddyMood.USING_TOOL
            })
        if (!isBusy) {
            sendMessage(sessionKey, rawClean, mentions)
            return
        }
        val persistedAttachments = persistOutboxAttachmentFiles(attachmentsToQueue)
        val cleanBody = if (persistedAttachments.isEmpty()) {
            dev.hermes.android.ui.chat.InlineAttachmentMarkers.stripAllTokens(rawClean)
        } else {
            rawClean
        }
        val clean = if (stagedKanban.isNotEmpty()) {
            dev.hermes.android.ui.chat.KanbanMessageCodec.encode(stagedKanban, cleanBody)
        } else {
            cleanBody
        }
        val item = QueuedFollowUp(
            id = "q-${nowMillis()}-${UUID.randomUUID().toString().take(5)}",
            text = clean,
            mentions = mentions,
            timestampLabel = dev.hermes.android.core.model.TimestampFormat.formatClockTime(nowMillis()),
            attachments = persistedAttachments,
        )
        var updatedSession: ChatSession? = null
        _state.update { st ->
            val cur = st.sessions[sessionKey] ?: return@update st
            val next = cur.copy(
                queuedMessages = cur.queuedMessages + item,
                stagedAttachments = emptyList(),
            )
            updatedSession = next
            val nextSettings = if (sessionKey in st.settings.sessionDrafts) {
                st.settings.copy(sessionDrafts = st.settings.sessionDrafts - sessionKey)
            } else {
                st.settings
            }
            st.copy(
                settings = nextSettings,
                sessions = st.sessions + (sessionKey to next),
                stagedKanbanTasksBySession = st.stagedKanbanTasksBySession - sessionKey,
            )
        }
        liveSessionDrafts.remove(sessionKey)
        _sessionDrafts.update { it - sessionKey }
        updatedSession?.let { persistSessionAsync(sessionKey, it) }
        persistSessionDraftSerialized(sessionKey, "", debounceMs = 0L)
    }

    fun editQueuedFollowUp(sessionKey: String, followUpId: String): String {
        val session = _state.value.sessions[sessionKey] ?: return ""
        val target = session.queuedMessages.firstOrNull { it.id == followUpId } ?: return ""
        removeQueuedFollowUp(sessionKey, followUpId)
        if (target.attachments.isNotEmpty()) {
            _state.update { st ->
                val cur = st.sessions[sessionKey] ?: return@update st
                st.copy(
                    sessions = st.sessions + (
                        sessionKey to cur.copy(stagedAttachments = cur.stagedAttachments + target.attachments)
                        ),
                )
            }
        }
        return target.text
    }

    fun removeQueuedFollowUp(sessionKey: String, followUpId: String) {
        var updatedSession: ChatSession? = null
        _state.update { st ->
            val cur = st.sessions[sessionKey] ?: return@update st
            val next = cur.copy(queuedMessages = cur.queuedMessages.filterNot { it.id == followUpId })
            updatedSession = next
            st.copy(sessions = st.sessions + (sessionKey to next))
        }
        updatedSession?.let { persistSessionAsync(sessionKey, it) }
    }

    fun sendQueuedFollowUpNow(sessionKey: String, followUpId: String) {
        val session = _state.value.sessions[sessionKey] ?: return
        val target = session.queuedMessages.firstOrNull { it.id == followUpId } ?: return
        val text = target.text.trim()
        removeQueuedFollowUp(sessionKey, followUpId)
        if (text.isEmpty() && target.attachments.isEmpty()) return
        if (session.kind == HomeItemKind.GROUP && session.groupId != null) {
            stopGroup(session.groupId!!)
        } else {
            stopStreaming(sessionKey)
        }
        sendMessage(
            sessionKey = sessionKey,
            text = text,
            mentions = target.mentions,
            overrideAttachments = target.attachments.takeIf { it.isNotEmpty() },
        )
    }

    private fun drainNextQueuedFollowUpIfIdle(sessionKey: String) {
        var popped: QueuedFollowUp? = null
        var updatedSession: ChatSession? = null
        _state.update { st ->
            val cur = st.sessions[sessionKey] ?: return@update st
            val isBusy = cur.isStreaming ||
                (cur.kind == HomeItemKind.GROUP && cur.groupMembers.any {
                    it.mood == BuddyMood.THINKING || it.mood == BuddyMood.SPEAKING || it.mood == BuddyMood.USING_TOOL
                })
            if (isBusy || cur.queuedMessages.isEmpty()) return@update st
            popped = cur.queuedMessages.first()
            val next = cur.copy(queuedMessages = cur.queuedMessages.drop(1))
            updatedSession = next
            st.copy(sessions = st.sessions + (sessionKey to next))
        }
        val nextItem = popped ?: return
        updatedSession?.let { persistSessionAsync(sessionKey, it) }
        sendMessage(
            sessionKey = sessionKey,
            text = nextItem.text,
            mentions = nextItem.mentions,
            overrideAttachments = nextItem.attachments.takeIf { it.isNotEmpty() },
        )
    }

    fun editQueuedSteer(sessionKey: String, messageId: String): String {
        val session = _state.value.sessions[sessionKey] ?: return ""
        val target = session.messages.firstOrNull { it.id == messageId } ?: return ""
        val text = target.text
        cancelQueuedSteer(sessionKey, messageId)
        return text
    }

    fun cancelQueuedSteer(sessionKey: String, messageId: String) {
        var updatedSession: ChatSession? = null
        _state.update { st ->
            val cur = st.sessions[sessionKey] ?: return@update st
            val next = cur.copy(messages = cur.messages.filterNot { it.id == messageId })
            updatedSession = next
            st.copy(sessions = st.sessions + (sessionKey to next))
        }
        updatedSession?.let { persistSessionAsync(sessionKey, it) }
    }

    fun sendQueuedSteerNow(sessionKey: String, messageId: String) {
        val session = _state.value.sessions[sessionKey] ?: return
        val target = session.messages.firstOrNull { it.id == messageId } ?: return
        val text = target.text.trim()
        if (text.isEmpty()) {
            cancelQueuedSteer(sessionKey, messageId)
            return
        }
        // Interrupt current turn and send immediately as a fresh turn
        cancelQueuedSteer(sessionKey, messageId)
        stopStreaming(sessionKey)
        sendMessage(sessionKey, text)
    }

    fun stopStreaming(sessionKey: String) {
        val session = _state.value.sessions[sessionKey] ?: return
        val streamLive = _state.value.settings.streamRepliesLive
        val drained = clearStreamBuffer(session.id)
        scope.launch(ioDispatcher) {
            runCatching { gateway.interruptSession(session.id) }
        }

        val cleanedMessages = session.messages.mapNotNull { msg ->
            val settledTools = if (msg.toolSteps.any { it.isRunning }) {
                msg.toolSteps.map { it.copy(isRunning = false) }
            } else {
                msg.toolSteps
            }
            if (msg.isStreaming) {
                val mergedText = if (drained != null && drained.text.length > msg.text.length) {
                    drained.text
                } else {
                    msg.text
                }
                val visibleText = if (streamLive) mergedText else ""
                if (visibleText.isBlank() && msg.attachments.isEmpty() && settledTools.isEmpty()) {
                    null
                } else {
                    msg.copy(
                        text = visibleText,
                        isStreaming = false,
                        toolSteps = settledTools,
                    )
                }
            } else if (settledTools !== msg.toolSteps) {
                msg.copy(toolSteps = settledTools)
            } else {
                msg
            }
        }

        val updated = session.copy(
            messages = cleanedMessages,
            isStreaming = false,
            activeMood = BuddyMood.IDLE,
            activeToolLabel = null,
            activeThinkingText = "",
            pendingApproval = null,
            pendingClarify = null,
            pendingSensitivePrompt = null,
        )
        _state.update { st -> st.copy(sessions = st.sessions + (sessionKey to updated)) }
        persistSessionAsync(sessionKey, updated)
        syncBackgroundServiceState()
    }

    fun respondApproval(sessionKey: String, choice: ApprovalChoice) {
        if (_state.value.connectionState !is ConnectionState.Connected) {
            showToast("Connect to your server before responding to approvals")
            return
        }
        val session = _state.value.sessions[sessionKey] ?: return
        val approval = session.pendingApproval ?: return

        // High-risk safety guardrail: never send SESSION or ALWAYS for HIGH risk
        val effectiveChoice = if (approval.risk == RiskLevel.HIGH &&
            (choice == ApprovalChoice.SESSION || choice == ApprovalChoice.ALWAYS)
        ) {
            ApprovalChoice.ONCE
        } else {
            choice
        }

        scope.launch(ioDispatcher) {
            runCatching {
                val groupId = session.groupId
                val memberId = approval.memberId
                if (memberId != null && groupId != null) {
                    var pendingList = pendingGroupApprovalsByRoom[groupId].orEmpty()
                    var matchedApproval = findMatchingGroupApproval(pendingList, approval, memberId)
                    if (matchedApproval == null) {
                        val freshSnapshot = runCatching { gateway.getGroupStateSnapshot(groupId) }.getOrNull()
                        if (freshSnapshot != null) {
                            pendingList = freshSnapshot.pendingApprovals
                            if (pendingList.isNotEmpty()) {
                                pendingGroupApprovalsByRoom[groupId] = pendingList
                            } else {
                                pendingGroupApprovalsByRoom.remove(groupId)
                            }
                            matchedApproval = findMatchingGroupApproval(pendingList, approval, memberId)
                        }
                    }
                    val resolvedTaskId = matchedApproval?.taskId?.takeIf { it.isNotBlank() } ?: approval.requestId
                    val rawGen = matchedApproval?.executionGeneration ?: 1L
                    val resolvedExecutionGen = if (rawGen < 1L) 1L else rawGen
                    val resolvedRequestId = matchedApproval?.requestId?.takeIf { it.isNotBlank() } ?: approval.requestId
                    val groupChoice = if (effectiveChoice == ApprovalChoice.DENY) {
                        ApprovalChoice.DENY
                    } else {
                        ApprovalChoice.ONCE
                    }
                    gateway.approveGroupMember(
                        roomId = groupId,
                        memberId = memberId,
                        taskId = resolvedTaskId,
                        executionGeneration = resolvedExecutionGen,
                        choice = groupChoice,
                        requestId = resolvedRequestId,
                    )
                } else {
                    gateway.respondApproval(
                        requestId = approval.requestId,
                        choice = effectiveChoice,
                        rpcId = approval.rpcId,
                    )
                }
            }.onSuccess {
                val summaryLabel = when (effectiveChoice) {
                    ApprovalChoice.ONCE -> "Approved once: ${approval.command}"
                    ApprovalChoice.SESSION -> "Approved for this session: ${approval.command}"
                    ApprovalChoice.ALWAYS -> "Always allowed: ${approval.command}"
                    ApprovalChoice.DENY -> "Denied: ${approval.command}"
                }
                val resolutionMessage = ChatMessage(
                    id = "ap-${nowMillis()}",
                    author = MessageAuthor.SYSTEM,
                    text = summaryLabel,
                    timestampLabel = dev.hermes.android.core.model.TimestampFormat.formatClockTime(nowMillis()),
                    resolvedApprovalSummary = summaryLabel,
                )

                var persistedSession: ChatSession? = null
                _state.update { st ->
                    val current = st.sessions[sessionKey] ?: return@update st
                    val updatedSession = current.copy(
                        pendingApproval = null,
                        activeMood = if (effectiveChoice == ApprovalChoice.DENY) BuddyMood.IDLE else BuddyMood.THINKING,
                        messages = current.messages + resolutionMessage,
                    )
                    persistedSession = updatedSession
                    val updatedAgents = st.agents.map { agent ->
                        if (agent.id == current.targetId || agent.id == approval.memberId) {
                            agent.copy(
                                hasPendingApproval = false,
                                mood = BuddyMood.IDLE,
                            )
                        } else {
                            agent
                        }
                    }
                    st.copy(
                        agents = updatedAgents,
                        sessions = st.sessions + (sessionKey to updatedSession),
                    )
                }
                persistedSession?.let { persistSessionAsync(sessionKey, it) }
                persistCatalogAsync()
            }.onFailure { err ->
                showToast(err.message ?: "Approval response failed")
            }
        }
    }

    fun lockClarifyAnswer(
        sessionKey: String,
        requestId: String,
        questionId: String,
        answer: String,
    ) {
        val session = _state.value.sessions[sessionKey] ?: return
        val clarify = session.pendingClarify ?: return
        if (clarify.requestId != requestId) return

        val updatedQuestions = clarify.questions.map { q ->
            if (q.id == questionId) q.copy(lockedAnswer = answer) else q
        }
        val updatedSession = session.copy(
            pendingClarify = clarify.copy(questions = updatedQuestions),
        )
        _state.update { st -> st.copy(sessions = st.sessions + (sessionKey to updatedSession)) }

        if (!clarify.rpcId.isNullOrBlank() && clarify.questions.size > 1) {
            scope.launch(ioDispatcher) {
                runCatching {
                    gateway.lockClarifyAnswer(
                        requestId = requestId,
                        questionId = questionId,
                        answer = answer,
                        sessionId = session.id,
                        profile = session.agentProfileId,
                    )
                }
            }
        }
    }

    fun respondClarify(
        sessionKey: String,
        requestId: String,
        answers: Map<String, String>,
    ) {
        val session = _state.value.sessions[sessionKey] ?: return
        val clarify = session.pendingClarify ?: return
        if (clarify.requestId != requestId) return

        val updatedSession = session.copy(
            pendingClarify = null,
            activeMood = BuddyMood.THINKING,
        )
        _state.update { st ->
            val updatedAgents = st.agents.map { agent ->
                if (agent.id == session.targetId) {
                    agent.copy(hasPendingApproval = false, mood = BuddyMood.THINKING)
                } else {
                    agent
                }
            }
            st.copy(
                agents = updatedAgents,
                sessions = st.sessions + (sessionKey to updatedSession),
            )
        }
        persistSessionAsync(sessionKey, updatedSession)

        scope.launch(ioDispatcher) {
            runCatching {
                gateway.respondClarify(
                    requestId = requestId,
                    answers = answers,
                    rpcId = clarify.rpcId,
                    sessionId = session.id,
                    profile = session.agentProfileId,
                )
            }.onFailure { err ->
                showToast(err.message ?: "Clarify submission failed")
            }
        }
    }

    fun respondSensitivePrompt(
        sessionKey: String,
        requestId: String,
        value: String,
        cancelled: Boolean = false,
    ) {
        val session = _state.value.sessions[sessionKey] ?: return
        val prompt = session.pendingSensitivePrompt ?: return
        if (prompt.requestId != requestId) return

        // Clear immediately from state and NEVER persist secret/sudo values to Room
        val updatedSession = session.copy(
            pendingSensitivePrompt = null,
            activeMood = if (cancelled) BuddyMood.IDLE else BuddyMood.THINKING,
        )
        _state.update { st ->
            val updatedAgents = st.agents.map { agent ->
                if (agent.id == session.targetId) {
                    agent.copy(hasPendingApproval = false, mood = BuddyMood.IDLE)
                } else {
                    agent
                }
            }
            st.copy(
                agents = updatedAgents,
                sessions = st.sessions + (sessionKey to updatedSession),
            )
        }

        scope.launch(ioDispatcher) {
            runCatching {
                gateway.respondSensitivePrompt(
                    requestId = requestId,
                    value = if (cancelled) "" else value,
                    cancelled = cancelled,
                    rpcId = prompt.rpcId,
                )
            }.onFailure { err ->
                showToast(err.message ?: "Prompt response failed")
            }
        }
    }

    // -------------------------------------------------------------------------
    // Groups & Projects Management
    // -------------------------------------------------------------------------

    fun openGroupSession(groupId: String) {
        scope.launch(ioDispatcher) {
            val isWorking = refreshGroupSessionInternal(groupId)
            if (isWorking) {
                ensureGroupBackstopPolling(groupId, justSent = false)
            }
        }
    }

    private fun markGroupOptimisticallyWorking(
        groupId: String,
        text: String,
        explicitMentions: List<String>,
    ) {
        val sessionKey = PinnedEntry.keyFor(HomeItemKind.GROUP, groupId)
        val mentionRegex = Regex("@([A-Za-z0-9][A-Za-z0-9._:-]*)")
        val extractedHandles = mentionRegex.findAll(text)
            .map { it.groupValues[1].lowercase() }
            .toSet()
        val hasEveryone = "all" in extractedHandles || "everyone" in extractedHandles
        val explicitLower = explicitMentions.map { it.lowercase() }.toSet()

        _state.update { st ->
            val cur = st.sessions[sessionKey] ?: return@update st
            // Only mark specific @mentioned members optimistically; for unmentioned / @all messages,
            // wait for the server's real member_activity so we don't falsely claim every member is
            // writing at once before the orchestrator schedules them one by one.
            val targeted = if (hasEveryone || (extractedHandles.isEmpty() && explicitLower.isEmpty())) {
                emptySet()
            } else {
                cur.groupMembers
                    .filter { m ->
                        val idL = m.agentId.lowercase()
                        val nameL = m.displayName.lowercase()
                        idL in extractedHandles ||
                            idL in explicitLower ||
                            nameL in extractedHandles ||
                            text.contains("@${m.displayName}", ignoreCase = true)
                    }
                    .map { it.agentId.lowercase() }
                    .toSet()
            }
            val nextMembers = if (targeted.isEmpty()) {
                cur.groupMembers
            } else {
                cur.groupMembers.map { m ->
                    if (m.agentId.lowercase() in targeted && m.mood == BuddyMood.IDLE) {
                        m.copy(mood = BuddyMood.THINKING)
                    } else {
                        m
                    }
                }
            }
            st.copy(
                groups = st.groups.map { g ->
                    if (g.id == groupId) {
                        g.copy(pausedDiscussionEventId = null)
                    } else {
                        g
                    }
                },
                sessions = st.sessions + (
                    sessionKey to cur.copy(
                        isStreaming = true,
                        activeMood = BuddyMood.THINKING,
                        groupMembers = nextMembers,
                        pausedDiscussionEventId = null,
                    )
                ),
            )
        }
    }

    private fun ensureGroupBackstopPolling(groupId: String, justSent: Boolean = false) {
        val existing = activeGroupPollJobs[groupId]
        if (existing != null && existing.isActive) {
            if (!justSent) return
            existing.cancel()
        }
        val sessionKey = PinnedEntry.keyFor(HomeItemKind.GROUP, groupId)
        val baselineSeq = _state.value.sessions[sessionKey]?.lastSeq ?: 0L
        val job = scope.launch(ioDispatcher) {
            try {
                if (justSent) {
                    delay(350L)
                }
                var seenWorking = false
                var idleStreak = 0
                repeat(110) { attempt ->
                    if (attempt > 0) delay(850L)
                    if (_state.value.connectionState !is ConnectionState.Connected) return@launch
                    val curSeqBefore = _state.value.sessions[sessionKey]?.lastSeq ?: baselineSeq
                    val preserveGrace = justSent && !seenWorking && attempt < 3 && curSeqBefore <= baselineSeq
                    val stillWorking = refreshGroupSessionInternal(
                        groupId = groupId,
                        preserveOptimisticIfEmpty = preserveGrace,
                    )
                    if (stillWorking) {
                        seenWorking = true
                        idleStreak = 0
                    } else if (!preserveGrace) {
                        idleStreak++
                        // Require 3 consecutive idle polls (~2.5s) so brief handoffs between
                        // sequential/parallel member turns never stop polling prematurely.
                        if (idleStreak >= 3) return@launch
                    }
                }
                // Safety timeout: never leave a group stuck streaming indefinitely
                _state.update { st ->
                    val cur = st.sessions[sessionKey] ?: return@update st
                    if (!cur.isStreaming && cur.groupMembers.none { it.mood != BuddyMood.IDLE }) return@update st
                    st.copy(
                        sessions = st.sessions + (
                            sessionKey to cur.copy(
                                isStreaming = false,
                                activeMood = BuddyMood.IDLE,
                                activeToolLabel = null,
                                groupMembers = cur.groupMembers.map { it.copy(mood = BuddyMood.IDLE) },
                            )
                        ),
                    )
                }
            } finally {
                if (activeGroupPollJobs[groupId] === coroutineContext[Job]) {
                    activeGroupPollJobs.remove(groupId)
                }
            }
        }
        activeGroupPollJobs[groupId] = job
    }

    private suspend fun refreshGroupSessionInternal(
        groupId: String,
        preserveOptimisticIfEmpty: Boolean = false,
    ): Boolean = groupRefreshMutexes.computeIfAbsent(groupId) { Mutex() }.withLock {
        val sessionKey = PinnedEntry.keyFor(HomeItemKind.GROUP, groupId)
        val existing = _state.value.sessions[sessionKey]
        val existingGroup = _state.value.groups.firstOrNull { it.id == groupId }
        // Only use incremental sinceSeq if we already hold server-synced messages;
        // self-heals automatically if an earlier fetch couldn't decode events.
        val hasSyncedMessages = existing?.messages?.any { it.seq > 0L } == true
        val sinceSeq = if (hasSyncedMessages) existing?.lastSeq?.takeIf { it > 0L } else null

        val groupStateEl = runCatching { gateway.getGroupState(groupId) }.getOrNull()
        val groupSnapshot = groupStateEl?.let { runCatching { parseGroupState(it) }.getOrNull() }
        val logEvents = runCatching { gateway.getGroupLog(groupId, sinceSeq = sinceSeq) }
            .getOrDefault(emptyList())

        val stateObj = groupStateEl as? JsonObject
        val roomObj = (stateObj?.get("room") as? JsonObject) ?: stateObj
        val isWorking = groupSnapshot?.working ?: false
        val isBlocked = groupSnapshot?.blocked ?: false
        val pendingRetries = groupSnapshot?.pendingRetries.orEmpty()
        val groupLastError = groupSnapshot?.lastError

        val memberActivity = mutableMapOf<String, Pair<String, String?>>()
        groupSnapshot?.memberActivity?.forEach { act ->
            memberActivity[act.memberId.lowercase()] = act.status to act.tool
        }
        val pendingApprovals = groupSnapshot?.pendingApprovals.orEmpty()
        if (pendingApprovals.isNotEmpty()) {
            pendingGroupApprovalsByRoom[groupId] = pendingApprovals
        } else if (groupSnapshot != null) {
            pendingGroupApprovalsByRoom.remove(groupId)
        }
        pendingApprovals.forEach { ap ->
            memberActivity[ap.memberId.lowercase()] = "waiting_approval" to null
        }
        val activeToolLabel = memberActivity.values.firstNotNullOfOrNull { it.second }

        val parsedMembers = parseGroupMembersFromState(roomObj, memberActivity)
        val resolvedPausedDiscussionId = resolvePausedDiscussionEventId(
            events = logEvents,
            initialPausedId = if (sinceSeq == null) {
                null
            } else {
                existing?.pausedDiscussionEventId ?: existingGroup?.pausedDiscussionEventId
            },
        )

        val currentAgents = _state.value.agents
        val incomingMsgs = logEvents.mapNotNull { ev ->
            val kindLower = ev.kind.trim().lowercase()
            if (kindLower.startsWith("room.") && kindLower != "room.system") return@mapNotNull null
            if (kindLower == "turn.tools" || kindLower == "authority.claimed") return@mapNotNull null

            val isPassedSilent = kindLower == "turn.settled" && ev.passed && ev.actor.isNotBlank()
            if (kindLower == "turn.settled" && !isPassedSilent) return@mapNotNull null

            val resolvedText = if (isPassedSilent) "[SILENT]" else ev.text
            if (resolvedText.isBlank() && ev.attachments.isEmpty()) return@mapNotNull null

            val matchedAgent = currentAgents.firstOrNull {
                it.id.equals(ev.actor, ignoreCase = true) ||
                    it.displayName.equals(ev.actor, ignoreCase = true) ||
                    (ev.actorDisplayName.isNotBlank() && it.displayName.equals(ev.actorDisplayName, ignoreCase = true))
            }
            val isUser = kindLower == "message.user" ||
                ev.actorKind.equals("user", ignoreCase = true) ||
                ev.actor.equals("user", ignoreCase = true) ||
                ev.actor.equals("human", ignoreCase = true) ||
                ev.actor.equals("desktop", ignoreCase = true)
            val isSystem = kindLower == "system" || kindLower == "room.system" ||
                ev.actorKind.equals("system", ignoreCase = true)
            val resolvedSenderName = matchedAgent?.displayName
                ?: ev.actorDisplayName.takeIf { it.isNotBlank() }
                ?: ev.actor.replaceFirstChar { it.uppercase() }
            ChatMessage(
                id = ev.eventId.ifBlank { "ge-${ev.seq}" },
                author = when {
                    isUser -> MessageAuthor.USER
                    isSystem -> MessageAuthor.SYSTEM
                    else -> MessageAuthor.AGENT
                },
                senderId = matchedAgent?.id ?: ev.actor,
                senderName = resolvedSenderName,
                senderAccentHex = matchedAgent?.accentHex ?: 0xFF60A5FA,
                text = resolvedText,
                timestampLabel = dev.hermes.android.core.model.TimestampFormat.formatMessageTimestamp(ev.createdAt)
                    .ifBlank { dev.hermes.android.core.model.TimestampFormat.formatClockTime(nowMillis()) },
                seq = ev.seq,
                attachments = ev.attachments,
            )
        }

        val groupObj = _state.value.groups.firstOrNull { it.id == groupId }
        val serverMembers = parsedMembers.ifEmpty {
            groupObj?.memberStatuses.orEmpty().map { m ->
                val ag = currentAgents.firstOrNull { it.id.equals(m.agentId, ignoreCase = true) }
                val act = memberActivity[m.agentId.lowercase()]
                val liveMood = moodFromGroupActivity(act?.first, act?.second)
                m.copy(
                    displayName = ag?.displayName ?: m.displayName,
                    accentHex = ag?.accentHex ?: m.accentHex,
                    buddyShape = ag?.buddyShape ?: m.buddyShape,
                    mood = liveMood,
                )
            }.ifEmpty {
                groupObj?.memberIds.orEmpty().mapIndexed { idx, id ->
                    val ag = currentAgents.firstOrNull { it.id.equals(id, ignoreCase = true) }
                    val accents = listOf(0xFF60A5FA, 0xFFA78BFA, 0xFFF0B45A, 0xFFF472B6)
                    val act = memberActivity[id.lowercase()]
                    GroupMemberStatus(
                        agentId = ag?.id ?: id,
                        displayName = ag?.displayName ?: id.replaceFirstChar { it.uppercase() },
                        accentHex = ag?.accentHex ?: accents[idx % accents.size],
                        mood = moodFromGroupActivity(act?.first, act?.second),
                        buddyShape = ag?.buddyShape ?: BuddyShape.defaultFor(id),
                    )
                }
            }
        }
        val serverWorking = isWorking || serverMembers.any {
            it.mood == BuddyMood.THINKING || it.mood == BuddyMood.SPEAKING || it.mood == BuddyMood.USING_TOOL
        }
        val keepOptimistic = preserveOptimisticIfEmpty && !serverWorking &&
            incomingMsgs.none { it.author == MessageAuthor.AGENT }
        val resolvedMembers = if (keepOptimistic && existing != null && existing.groupMembers.any { it.mood != BuddyMood.IDLE }) {
            val prevMoods = existing.groupMembers.associateBy({ it.agentId.lowercase() }, { it.mood })
            serverMembers.map { m ->
                val prev = prevMoods[m.agentId.lowercase()]
                if (prev != null && prev != BuddyMood.IDLE) m.copy(mood = prev) else m
            }
        } else {
            serverMembers
        }
        val effectiveWorking = serverWorking || keepOptimistic

        var toPersist: ChatSession? = null
        var newGroupUserMentionMsg: ChatMessage? = null
        var resolvedGroupTitleForNotify = groupObj?.name ?: groupId
        _state.update { st ->
            val base = st.sessions[sessionKey] ?: ChatSession(
                id = groupId,
                kind = HomeItemKind.GROUP,
                targetId = groupId,
                title = groupObj?.name ?: groupId,
                subtitle = "${resolvedMembers.size} agents",
                groupId = groupId,
            )
            val localVoiceCandidates = base.messages.filter { it.author == MessageAuthor.USER && it.voiceNote != null }
            val matchedLocalVoiceIds = mutableSetOf<String>()
            val localAttCandidates = base.messages.filter { it.author == MessageAuthor.USER && it.attachments.isNotEmpty() }
            val matchedLocalAttIds = mutableSetOf<String>()
            val enrichedIncoming = incomingMsgs.map { inc ->
                if (inc.author != MessageAuthor.USER) {
                    inc
                } else {
                    val incNorm = normalizeMergeText(inc.text)
                    val matchedVoice = localVoiceCandidates.firstOrNull { candidate ->
                        candidate.id !in matchedLocalVoiceIds && (
                            candidate.id == inc.id ||
                                (incNorm.isNotEmpty() && (
                                    normalizeMergeText(candidate.text) == incNorm ||
                                        normalizeMergeText(candidate.voiceNote?.transcript.orEmpty()) == incNorm
                                    ))
                            )
                    }
                    var enriched = if (matchedVoice != null) {
                        matchedLocalVoiceIds += matchedVoice.id
                        val vn = matchedVoice.voiceNote!!
                        inc.copy(
                            voiceNote = vn.copy(
                                isTranscribing = false,
                                transcript = vn.transcript?.takeIf { it.isNotBlank() } ?: inc.text,
                            ),
                        )
                    } else {
                        inc
                    }
                    val matchedAttMsg = localAttCandidates.firstOrNull { candidate ->
                        candidate.id !in matchedLocalAttIds && (
                            candidate.id == inc.id ||
                                (incNorm.isNotEmpty() && normalizeMergeText(candidate.text) == incNorm) ||
                                (inc.attachments.isNotEmpty() && candidate.attachments.any { la ->
                                    inc.attachments.any { sa -> sa.name.equals(la.name, ignoreCase = true) }
                                })
                            )
                    }
                    if (matchedAttMsg != null) {
                        matchedLocalAttIds += matchedAttMsg.id
                        val mergedAtts = if (enriched.attachments.isEmpty()) {
                            matchedAttMsg.attachments
                        } else {
                            enriched.attachments.map { sa ->
                                val la = matchedAttMsg.attachments.firstOrNull {
                                    it.name.equals(sa.name, ignoreCase = true)
                                }
                                if (la != null && sa.previewUri == null && la.previewUri != null) {
                                    sa.copy(previewUri = la.previewUri)
                                } else {
                                    sa
                                }
                            }
                        }
                        enriched = enriched.copy(attachments = mergedAtts)
                    }
                    enriched
                }
            }
            val incomingUserIds = enrichedIncoming.filter { it.author == MessageAuthor.USER }.mapTo(HashSet()) { it.id }
            val incomingUserNorms = enrichedIncoming
                .filter { it.author == MessageAuthor.USER }
                .mapNotNull { normalizeMergeText(it.text).takeIf { s -> s.isNotEmpty() } }
                .toMutableList()

            val filteredBase = base.messages.filterNot { local ->
                if (local.id in matchedLocalVoiceIds || local.id in matchedLocalAttIds) return@filterNot true
                // Drop legacy zombie steer-* messages in group rooms (groups don't support sessions.steer)
                if (local.isSteer && local.seq == 0L) return@filterNot true
                if (local.author == MessageAuthor.USER && local.seq == 0L) {
                    if (local.id in incomingUserIds) return@filterNot true
                    val localNorm = normalizeMergeText(local.text)
                    val idx = if (localNorm.isNotEmpty()) incomingUserNorms.indexOf(localNorm) else -1
                    if (idx >= 0) {
                        incomingUserNorms.removeAt(idx)
                        return@filterNot true
                    }
                }
                false
            }
            val keptIds = filteredBase.mapTo(HashSet()) { it.id }
            val keptSeqs = filteredBase.mapNotNullTo(HashSet()) { m -> m.seq.takeIf { it > 0L } }
            val newUnique = enrichedIncoming.filter { inc ->
                inc.id !in keptIds && (inc.seq <= 0L || inc.seq !in keptSeqs)
            }
            val combined = filteredBase + newUnique
            val syncedSorted = combined.filter { it.seq > 0L }.sortedBy { it.seq }
            val pendingLocal = combined.filter { it.seq <= 0L }
            val mergedMsgs = syncedSorted + pendingLocal
            val maxSeq = maxOf(base.lastSeq, logEvents.maxOfOrNull { it.seq } ?: 0L)
            val resolvedSubtitle = "${resolvedMembers.size} agents"
            val latestPreviewMsg = mergedMsgs.lastOrNull { msg ->
                val trimmed = msg.text.trim()
                trimmed.isNotEmpty() &&
                    !trimmed.equals("[SILENT]", ignoreCase = true) &&
                    !trimmed.equals("NO_REPLY", ignoreCase = true)
            }
            val resolvedTitle = (roomObj?.get("name") as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                ?: groupObj?.name?.takeIf { it.isNotBlank() }
                ?: base.title
            resolvedGroupTitleForNotify = resolvedTitle
            if (existing != null) {
                newGroupUserMentionMsg = newUnique.lastOrNull { msg ->
                    msg.author == MessageAuthor.AGENT &&
                        !isIntentionalSilenceText(msg.text) &&
                        dev.hermes.android.core.model.UserMentionMatcher.containsUserMention(msg.text)
                }
            }
            val next = base.copy(
                title = resolvedTitle,
                messages = mergedMsgs,
                groupMembers = resolvedMembers,
                lastSeq = maxSeq,
                subtitle = resolvedSubtitle,
                isStreaming = effectiveWorking,
                activeMood = when {
                    isBlocked -> BuddyMood.WAITING_APPROVAL
                    effectiveWorking -> BuddyMood.THINKING
                    else -> BuddyMood.IDLE
                },
                activeToolLabel = if (effectiveWorking) activeToolLabel else null,
                pausedDiscussionEventId = resolvedPausedDiscussionId,
                pendingGroupRetries = pendingRetries,
                groupLastError = groupLastError,
            )
            toPersist = next
            st.copy(
                groups = st.groups.map { g ->
                    if (g.id == groupId) {
                        g.copy(
                            name = resolvedTitle,
                            driverStatus = if (effectiveWorking) "working" else "idle",
                            isActive = effectiveWorking,
                            memberIds = if (resolvedMembers.isNotEmpty()) resolvedMembers.map { it.agentId } else g.memberIds,
                            memberNames = if (resolvedMembers.isNotEmpty()) resolvedMembers.map { it.displayName } else g.memberNames,
                            memberStatuses = resolvedMembers.ifEmpty { g.memberStatuses },
                            latestSeq = maxOf(g.latestSeq, maxSeq),
                            lastPreview = latestPreviewMsg?.let { m ->
                                if (m.author == MessageAuthor.AGENT) "${m.senderName}: ${m.text.take(80)}"
                                else m.text.take(80)
                            } ?: g.lastPreview,
                            lastUpdatedLabel = latestPreviewMsg?.timestampLabel?.takeIf { it.isNotBlank() }
                                ?: g.lastUpdatedLabel,
                            lastActiveIso = logEvents.lastOrNull { ev ->
                                ev.createdAt.isNotBlank() &&
                                    !ev.passed &&
                                    ev.text.isNotBlank() &&
                                    !isIntentionalSilenceText(ev.text)
                            }?.createdAt ?: g.lastActiveIso,
                            pausedDiscussionEventId = resolvedPausedDiscussionId,
                            pendingGroupRetries = pendingRetries,
                            groupLastError = groupLastError,
                        )
                    } else {
                        g
                    }
                },
                sessions = st.sessions + (sessionKey to next),
            )
        }
        val wasWorkingBefore = existing?.isStreaming == true ||
            existing?.groupMembers?.any {
                it.mood == BuddyMood.THINKING || it.mood == BuddyMood.SPEAKING || it.mood == BuddyMood.USING_TOOL
            } == true
        toPersist?.let { persistSessionAsync(sessionKey, it) }
        persistCatalogAsync()
        newGroupUserMentionMsg?.let { pingMsg ->
            val groupSigKey = "group:$groupId"
            val pingSig = buildMessageSignature(groupId, pingMsg)
            val isViewingGroup = appInForeground.get() && activeChatSessionKey == sessionKey
            if (isViewingGroup) {
                lastNotifiedSignatures[groupSigKey] = pingSig
            } else if (lastNotifiedSignatures[groupSigKey] != pingSig) {
                recordNotifiedSignature(groupSigKey, pingSig)
                val senderTitle = pingMsg.senderName?.takeIf { it.isNotBlank() }
                    ?.let { "$it · $resolvedGroupTitleForNotify" }
                    ?: resolvedGroupTitleForNotify
                val senderAgentId = pingMsg.senderId.takeIf { it.isNotBlank() }
                notifyIfBackground(
                    ParsedPushNotification(
                        type = "reply",
                        title = senderTitle,
                        body = pingMsg.text.take(280),
                        sessionId = groupId,
                        agentId = senderAgentId,
                        memberId = senderAgentId,
                        silent = false,
                    ),
                )
            }
        }
        if (wasWorkingBefore && !effectiveWorking) {
            drainNextQueuedFollowUpIfIdle(sessionKey)
        }
        serverWorking
    }

    private fun resolvePausedDiscussionEventId(
        events: List<dev.hermes.android.core.model.GroupRoomEvent>,
        initialPausedId: String? = null,
    ): String? {
        var pausedId: String? = initialPausedId?.takeIf { it.isNotBlank() }
        var lastUserEventId: String? = null
        for (ev in events.sortedBy { it.seq }) {
            val kindLower = ev.kind.trim().lowercase()
            when {
                kindLower == "message.user" -> {
                    lastUserEventId = ev.eventId.takeIf { it.isNotBlank() } ?: lastUserEventId
                    pausedId = null
                }
                kindLower == "room.continued" ||
                    kindLower == "room.stop_requested" ||
                    kindLower == "room.members_changed" -> {
                    pausedId = null
                }
                kindLower == "room.activity" -> {
                    val statusLower = ev.activityStatus?.trim()?.lowercase().orEmpty()
                    val reasonLower = ev.reasonCode?.trim()?.lowercase().orEmpty()
                    if (statusLower == "bounded" || reasonLower == "bounded") {
                        pausedId = ev.discussionEventId?.takeIf { it.isNotBlank() }
                            ?: lastUserEventId
                            ?: pausedId
                    } else if (statusLower == "settled" || statusLower == "idle" || statusLower == "running") {
                        pausedId = null
                    }
                }
            }
        }
        return pausedId
    }

    fun createGroup(name: String, memberIds: List<String>, context: String? = null) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val uniqueMembers = linkedMapOf<String, String>()
        memberIds.forEach { raw ->
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty()) {
                uniqueMembers.putIfAbsent(trimmed.lowercase(), trimmed)
            }
        }
        val cleanMembers = uniqueMembers.values.toList()
        if (cleanMembers.size < HermesGatewayClient.MIN_GROUP_MEMBERS) {
            showToast("Select at least ${HermesGatewayClient.MIN_GROUP_MEMBERS} agents to create a group")
            return
        }
        if (cleanMembers.size > HermesGatewayClient.MAX_GROUP_MEMBERS) {
            showToast("Groups support up to ${HermesGatewayClient.MAX_GROUP_MEMBERS} agents")
            return
        }
        val displayNames = _state.value.agents.associate { it.id to it.displayName }
        scope.launch(ioDispatcher) {
            runCatching {
                val created = gateway.createGroup(
                    name = cleanName,
                    members = cleanMembers,
                    context = context,
                    memberDisplayNames = displayNames,
                )
                val enrichedStatuses = recomputeGroupMemberStatuses(
                    memberIds = created.memberIds.ifEmpty { cleanMembers },
                    agents = _state.value.agents,
                    existingStatuses = created.memberStatuses,
                )
                val enrichedGroup = created.copy(
                    memberIds = enrichedStatuses.map { it.agentId },
                    memberNames = enrichedStatuses.map { it.displayName },
                    memberStatuses = enrichedStatuses,
                )
                val sessionKey = PinnedEntry.keyFor(HomeItemKind.GROUP, enrichedGroup.id)
                _state.update { st ->
                    val nextGroups = listOf(enrichedGroup) + st.groups.filterNot { it.id == enrichedGroup.id }
                    val existingSession = st.sessions[sessionKey]
                    val nextSessions = if (existingSession != null) {
                        st.sessions + (
                            sessionKey to existingSession.copy(
                                title = enrichedGroup.name,
                                subtitle = "${enrichedStatuses.size} agents",
                                groupMembers = enrichedStatuses,
                            )
                        )
                    } else {
                        st.sessions
                    }
                    st.copy(groups = nextGroups, sessions = nextSessions)
                }
                persistCatalogAsync()
                refreshCatalogInternal()
                refreshGroupSessionInternal(enrichedGroup.id)
            }.onFailure { err ->
                showToast(UserErrorMapper.map(err, this@HermesRepository.context).message)
            }
        }
    }

    fun renameGroup(roomId: String, name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val sessionKey = PinnedEntry.keyFor(HomeItemKind.GROUP, roomId)
        val prevGroups = _state.value.groups
        val prevSession = _state.value.sessions[sessionKey]
        _state.update { st ->
            st.copy(
                groups = st.groups.map { if (it.id == roomId) it.copy(name = clean) else it },
                sessions = st.sessions[sessionKey]?.let { s ->
                    st.sessions + (sessionKey to s.copy(title = clean))
                } ?: st.sessions,
            )
        }
        scope.launch(ioDispatcher) {
            runCatching {
                gateway.renameGroup(roomId, clean)
                persistCatalogAsync()
                _state.value.sessions[sessionKey]?.let { persistSessionAsync(sessionKey, it) }
                refreshCatalogInternal()
                refreshGroupSessionInternal(roomId)
            }.onFailure { err ->
                _state.update { st ->
                    st.copy(
                        groups = prevGroups,
                        sessions = if (prevSession != null) st.sessions + (sessionKey to prevSession) else st.sessions,
                    )
                }
                showToast(UserErrorMapper.map(err, context).message)
            }
        }
    }

    fun updateGroupMembers(roomId: String, memberIds: List<String>) {
        val uniqueMembers = linkedMapOf<String, String>()
        memberIds.forEach { raw ->
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty()) {
                uniqueMembers.putIfAbsent(trimmed.lowercase(), trimmed)
            }
        }
        val cleanMembers = uniqueMembers.values.toList()
        if (cleanMembers.size < HermesGatewayClient.MIN_GROUP_MEMBERS) {
            showToast("Select at least ${HermesGatewayClient.MIN_GROUP_MEMBERS} agents for a group")
            return
        }
        if (cleanMembers.size > HermesGatewayClient.MAX_GROUP_MEMBERS) {
            showToast("Groups support up to ${HermesGatewayClient.MAX_GROUP_MEMBERS} agents")
            return
        }

        val sessionKey = PinnedEntry.keyFor(HomeItemKind.GROUP, roomId)
        val prevGroups = _state.value.groups
        val prevSession = _state.value.sessions[sessionKey]
        val existingStatuses = prevSession?.groupMembers.orEmpty()
            .ifEmpty { prevGroups.firstOrNull { it.id == roomId }?.memberStatuses.orEmpty() }
        val optimisticStatuses = recomputeGroupMemberStatuses(
            memberIds = cleanMembers,
            agents = _state.value.agents,
            existingStatuses = existingStatuses,
        )
        val optimisticSubtitle = "${optimisticStatuses.size} agents"
        var updatedSessionToPersist: ChatSession? = null

        _state.update { st ->
            val nextGroups = st.groups.map { g ->
                if (g.id == roomId) {
                    g.copy(
                        memberIds = optimisticStatuses.map { it.agentId },
                        memberNames = optimisticStatuses.map { it.displayName },
                        memberStatuses = optimisticStatuses,
                    )
                } else {
                    g
                }
            }
            val nextSessions = st.sessions[sessionKey]?.let { s ->
                val updated = s.copy(
                    groupMembers = optimisticStatuses,
                    subtitle = optimisticSubtitle,
                )
                updatedSessionToPersist = updated
                st.sessions + (sessionKey to updated)
            } ?: st.sessions
            st.copy(groups = nextGroups, sessions = nextSessions)
        }

        val displayNames = _state.value.agents.associate { it.id to it.displayName }
        scope.launch(ioDispatcher) {
            runCatching {
                localCache.replaceCatalog(_state.value.agents, _state.value.groups, _state.value.projects)
                updatedSessionToPersist?.let { localCache.saveSession(sessionKey, it) }
            }
            runCatching {
                gateway.updateGroupMembers(
                    roomId = roomId,
                    members = cleanMembers,
                    memberDisplayNames = displayNames,
                )
                val serverGroups = runCatching { gateway.listGroups() }.getOrNull()
                if (serverGroups != null) {
                    val agentsNow = _state.value.agents
                    val merged = serverGroups.map { grp ->
                        val prev = _state.value.groups.firstOrNull { it.id == grp.id }
                        val ids = if (grp.id == roomId && grp.memberIds.isEmpty()) cleanMembers else grp.memberIds
                        val statuses = recomputeGroupMemberStatuses(
                            memberIds = ids,
                            agents = agentsNow,
                            existingStatuses = prev?.memberStatuses.orEmpty().ifEmpty { grp.memberStatuses },
                        )
                        grp.copy(
                            unreadCount = prev?.unreadCount ?: grp.unreadCount,
                            memberIds = statuses.map { it.agentId },
                            memberNames = statuses.map { it.displayName },
                            memberStatuses = statuses,
                            pausedDiscussionEventId = prev?.pausedDiscussionEventId,
                            pendingGroupRetries = prev?.pendingGroupRetries.orEmpty(),
                            groupLastError = prev?.groupLastError,
                        )
                    }
                    _state.update { st ->
                        val refreshedGroup = merged.firstOrNull { it.id == roomId }
                        val curSession = st.sessions[sessionKey]
                        val nextSessions = if (curSession != null && refreshedGroup != null) {
                            st.sessions + (
                                sessionKey to curSession.copy(
                                    title = refreshedGroup.name,
                                    subtitle = "${refreshedGroup.memberStatuses.size} agents",
                                    groupMembers = refreshedGroup.memberStatuses,
                                )
                            )
                        } else {
                            st.sessions
                        }
                        st.copy(groups = merged, sessions = nextSessions)
                    }
                    runCatching { localCache.replaceCatalog(_state.value.agents, _state.value.groups, _state.value.projects) }
                    _state.value.sessions[sessionKey]?.let { runCatching { localCache.saveSession(sessionKey, it) } }
                }
                refreshGroupSessionInternal(roomId)
            }.onFailure { err ->
                _state.update { st ->
                    st.copy(
                        groups = prevGroups,
                        sessions = if (prevSession != null) st.sessions + (sessionKey to prevSession) else st.sessions,
                    )
                }
                showToast(UserErrorMapper.map(err, context).message)
            }
        }
    }

    fun disbandGroup(roomId: String) {
        activeGroupPollJobs.remove(roomId)?.cancel()
        val sessionKey = PinnedEntry.keyFor(HomeItemKind.GROUP, roomId)
        val prevGroups = _state.value.groups
        val prevSession = _state.value.sessions[sessionKey]
        _state.update { st ->
            st.copy(
                groups = st.groups.filterNot { it.id == roomId },
                sessions = st.sessions - sessionKey,
            )
        }
        scope.launch(ioDispatcher) {
            runCatching {
                localCache.replaceCatalog(_state.value.agents, _state.value.groups, _state.value.projects)
            }
            if (_state.value.connectionState is ConnectionState.Connected) {
                runCatching {
                    gateway.callRpc(
                        method = "groups.disband",
                        params = buildJsonObject { put("room_id", roomId) },
                    )
                    refreshCatalogInternal()
                }.onFailure { err ->
                    _state.update { st ->
                        st.copy(
                            groups = prevGroups,
                            sessions = if (prevSession != null) st.sessions + (sessionKey to prevSession) else st.sessions,
                        )
                    }
                    showToast(UserErrorMapper.map(err, context).message)
                }
            }
        }
    }

    fun stopGroup(roomId: String) {
        activeGroupPollJobs.remove(roomId)?.cancel()
        val sessionKey = PinnedEntry.keyFor(HomeItemKind.GROUP, roomId)
        _state.update { st ->
            val cur = st.sessions[sessionKey]
            st.copy(
                groups = st.groups.map { g ->
                    if (g.id == roomId) {
                        g.copy(
                            driverStatus = "idle",
                            isActive = false,
                            memberStatuses = g.memberStatuses.map { it.copy(mood = BuddyMood.IDLE) },
                            pausedDiscussionEventId = null,
                        )
                    } else {
                        g
                    }
                },
                sessions = if (cur != null) {
                    st.sessions + (
                        sessionKey to cur.copy(
                            isStreaming = false,
                            activeMood = BuddyMood.IDLE,
                            activeToolLabel = null,
                            groupMembers = cur.groupMembers.map { it.copy(mood = BuddyMood.IDLE) },
                            pausedDiscussionEventId = null,
                        )
                    )
                } else {
                    st.sessions
                },
            )
        }
        scope.launch(ioDispatcher) {
            runCatching { gateway.stopGroup(roomId) }
                .onFailure { err -> showToast(UserErrorMapper.map(err, context).message) }
            refreshGroupSessionInternal(roomId)
        }
    }

    fun continueGroup(roomId: String) {
        scope.launch(ioDispatcher) {
            val sessionKey = PinnedEntry.keyFor(HomeItemKind.GROUP, roomId)
            var discussionEventId = _state.value.sessions[sessionKey]?.pausedDiscussionEventId
                ?.takeIf { it.isNotBlank() }
                ?: _state.value.groups.firstOrNull { it.id == roomId }?.pausedDiscussionEventId
                    ?.takeIf { it.isNotBlank() }

            if (discussionEventId == null) {
                runCatching { gateway.getGroupStateSnapshot(roomId) }
                val fullLog = runCatching { gateway.getGroupLog(roomId, sinceSeq = null) }.getOrDefault(emptyList())
                discussionEventId = resolvePausedDiscussionEventId(fullLog, initialPausedId = null)
            }

            if (discussionEventId.isNullOrBlank()) {
                showToast(context.getString(R.string.group_no_paused_discussion))
                return@launch
            }

            runCatching {
                gateway.continueGroup(roomId = roomId, discussionEventId = discussionEventId)
                _state.update { st ->
                    val cur = st.sessions[sessionKey]
                    st.copy(
                        groups = st.groups.map { g ->
                            if (g.id == roomId) g.copy(pausedDiscussionEventId = null) else g
                        },
                        sessions = if (cur != null) {
                            st.sessions + (sessionKey to cur.copy(pausedDiscussionEventId = null))
                        } else {
                            st.sessions
                        },
                    )
                }
                refreshGroupSessionInternal(roomId)
                ensureGroupBackstopPolling(roomId)
            }.onFailure { err ->
                showToast(UserErrorMapper.map(err, context).message)
            }
        }
    }

    fun retryGroup(roomId: String, action: GroupPendingRetryAction? = null) {
        scope.launch(ioDispatcher) {
            val sessionKey = PinnedEntry.keyFor(HomeItemKind.GROUP, roomId)
            var targetAction = action
                ?: _state.value.sessions[sessionKey]?.pendingGroupRetries?.firstOrNull()
                ?: _state.value.groups.firstOrNull { it.id == roomId }?.pendingGroupRetries?.firstOrNull()

            if (targetAction == null) {
                val snapshot = runCatching { gateway.getGroupStateSnapshot(roomId) }.getOrNull()
                if (snapshot != null) {
                    _state.update { st ->
                        val cur = st.sessions[sessionKey]
                        st.copy(
                            groups = st.groups.map { g ->
                                if (g.id == roomId) {
                                    g.copy(
                                        pendingGroupRetries = snapshot.pendingRetries,
                                        groupLastError = snapshot.lastError,
                                    )
                                } else {
                                    g
                                }
                            },
                            sessions = if (cur != null) {
                                st.sessions + (
                                    sessionKey to cur.copy(
                                        pendingGroupRetries = snapshot.pendingRetries,
                                        groupLastError = snapshot.lastError,
                                    )
                                )
                            } else {
                                st.sessions
                            },
                        )
                    }
                    targetAction = snapshot.pendingRetries.firstOrNull()
                }
            }

            if (targetAction == null || targetAction.memberId.isBlank() || targetAction.taskId.isBlank()) {
                showToast(context.getString(R.string.group_nothing_pending_retry))
                return@launch
            }

            runCatching {
                gateway.retryGroup(
                    roomId = roomId,
                    memberId = targetAction.memberId,
                    taskId = targetAction.taskId,
                    executionGeneration = targetAction.executionGeneration.coerceAtLeast(1L),
                )
                refreshGroupSessionInternal(roomId)
                ensureGroupBackstopPolling(roomId)
            }.onFailure { err ->
                showToast(UserErrorMapper.map(err, context).message)
            }
        }
    }

    fun createProject(
        name: String,
        path: String? = null,
        profile: String? = null,
        description: String? = null,
    ) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        scope.launch(ioDispatcher) {
            runCatching {
                val created = gateway.createProject(
                    name = clean,
                    path = path?.takeIf { it.isNotBlank() },
                    profile = profile?.takeIf { it.isNotBlank() },
                    description = description?.takeIf { it.isNotBlank() },
                )
                _state.update { st ->
                    val nextProjects = listOf(created) + st.projects.filterNot { it.id == created.id }
                    st.copy(projects = nextProjects)
                }
                persistCatalogAsync()
                refreshCatalogInternal()
                refreshProjectKanbanInternal(created.id)
            }.onFailure { err ->
                showToast(UserErrorMapper.map(err, context).message)
            }
        }
    }

    fun updateProject(
        projectId: String,
        name: String? = null,
        description: String? = null,
    ) {
        val cleanName = name?.trim()?.takeIf { it.isNotEmpty() }
        val prevProjects = _state.value.projects
        if (cleanName != null) {
            _state.update { st ->
                st.copy(
                    projects = st.projects.map {
                        if (it.id == projectId) it.copy(label = cleanName) else it
                    },
                )
            }
        }
        scope.launch(ioDispatcher) {
            runCatching {
                gateway.updateProject(
                    projectId = projectId,
                    name = cleanName,
                    description = description,
                )
                persistCatalogAsync()
                refreshCatalogInternal()
                refreshProjectKanbanInternal(projectId)
            }.onFailure { err ->
                _state.update { it.copy(projects = prevProjects) }
                showToast(UserErrorMapper.map(err, context).message)
            }
        }
    }

    private val serverTextFileCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val serverBinaryFileCache = java.util.concurrent.ConcurrentHashMap<String, Pair<ByteArray, String>>()

    suspend fun fetchServerFileText(
        path: String,
        profile: String? = null,
        sessionId: String? = null,
        forceRefresh: Boolean = false,
    ): Result<String> = withContext(ioDispatcher) {
        val cleanPath = path.trim()
        if (cleanPath.isBlank()) return@withContext Result.failure(IllegalArgumentException("Empty file path"))
        val cacheKey = "${profile.orEmpty()}|$cleanPath"
        if (!forceRefresh) {
            serverTextFileCache[cacheKey]?.let { return@withContext Result.success(it) }
        }
        val serverUrl = _state.value.settings.serverUrl
        if (serverUrl.isBlank()) return@withContext Result.failure(IllegalStateException("Not connected"))
        val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
        runCatching {
            val text = httpClient.readServerFileText(
                baseUrl = serverUrl,
                path = cleanPath,
                profile = profile,
                sessionId = sessionId,
                bearerToken = token,
            )
            if (serverTextFileCache.size >= 32) serverTextFileCache.clear()
            serverTextFileCache[cacheKey] = text
            text
        }
    }

    suspend fun fetchServerFileBytes(
        path: String,
        profile: String? = null,
        sessionId: String? = null,
        forceRefresh: Boolean = false,
    ): Result<Pair<ByteArray, String>> = withContext(ioDispatcher) {
        val cleanPath = path.trim()
        if (cleanPath.isBlank()) return@withContext Result.failure(IllegalArgumentException("Empty file path"))
        val cacheKey = "${profile.orEmpty()}|$cleanPath"
        if (!forceRefresh) {
            serverBinaryFileCache[cacheKey]?.let { return@withContext Result.success(it) }
        }
        val serverUrl = _state.value.settings.serverUrl
        if (serverUrl.isBlank()) return@withContext Result.failure(IllegalStateException("Not connected"))
        val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
        runCatching {
            val data = httpClient.downloadServerFileBytes(
                baseUrl = serverUrl,
                path = cleanPath,
                profile = profile,
                sessionId = sessionId,
                bearerToken = token,
            )
            if (serverBinaryFileCache.size >= 24) serverBinaryFileCache.clear()
            serverBinaryFileCache[cacheKey] = data
            data
        }
    }

    // -------------------------------------------------------------------------
    // Routines (Hermes Cron /api/cron/*)
    // -------------------------------------------------------------------------

    fun refreshRoutines() {
        scope.launch(ioDispatcher) {
            refreshRoutinesInternal()
        }
    }

    private suspend fun refreshRoutinesInternal() {
        val serverUrl = _state.value.settings.serverUrl
        if (serverUrl.isBlank()) return
        _state.update { it.copy(isLoadingRoutines = true) }
        val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
        val fetched = runCatching {
            httpClient.fetchRoutines(baseUrl = serverUrl, bearerToken = token)
        }.getOrNull()

        if (fetched != null) {
            val existingRuns = _state.value.routines.associate { it.id to it.recentRuns }
            val merged = fetched.map { r ->
                if (r.recentRuns.isEmpty() && existingRuns[r.id]?.isNotEmpty() == true) {
                    r.copy(recentRuns = existingRuns[r.id].orEmpty())
                } else {
                    r
                }
            }
            runCatching { localCache.replaceRoutines(merged) }
            _state.update { it.copy(routines = merged, isLoadingRoutines = false) }
        } else {
            _state.update { it.copy(isLoadingRoutines = false) }
        }
    }

    fun loadRoutineRuns(routineId: String) {
        val serverUrl = _state.value.settings.serverUrl
        if (serverUrl.isBlank()) return
        scope.launch(ioDispatcher) {
            val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
            val runs = runCatching {
                httpClient.fetchRoutineRuns(baseUrl = serverUrl, jobId = routineId, bearerToken = token)
            }.getOrNull() ?: return@launch
            _state.update { st ->
                val updated = st.routines.map { r ->
                    if (r.id == routineId) r.copy(recentRuns = runs) else r
                }
                st.copy(routines = updated)
            }
            runCatching { localCache.replaceRoutines(_state.value.routines) }
        }
    }

    fun runRoutineNow(routineId: String) {
        val serverUrl = _state.value.settings.serverUrl
        if (serverUrl.isBlank()) {
            showToast("Connect to a server first")
            return
        }
        val prev = _state.value.routines
        _state.update { st ->
            st.copy(
                runningRoutineIds = st.runningRoutineIds + routineId,
                routines = st.routines.map { r ->
                    if (r.id == routineId) {
                        r.copy(
                            enabled = true,
                            status = RoutineStatus.RUNNING,
                            nextRunLabel = "now",
                        )
                    } else {
                        r
                    }
                },
            )
        }
        scope.launch(ioDispatcher) {
            val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
            try {
                httpClient.runRoutineNow(baseUrl = serverUrl, jobId = routineId, bearerToken = token)
                showToast("Routine triggered")
                refreshRoutinesInternal()
                loadRoutineRuns(routineId)
                // Follow-up refresh after ~2s to capture newly recorded run history
                scope.launch(ioDispatcher) {
                    delay(2_000L)
                    refreshRoutinesInternal()
                    loadRoutineRuns(routineId)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Throwable) {
                _state.update { it.copy(routines = prev) }
                showToast(UserErrorMapper.map(err, context).message)
            } finally {
                _state.update { st -> st.copy(runningRoutineIds = st.runningRoutineIds - routineId) }
            }
        }
    }

    fun toggleRoutinePaused(routineId: String) {
        val serverUrl = _state.value.settings.serverUrl
        val target = _state.value.routines.firstOrNull { it.id == routineId } ?: return
        if (serverUrl.isBlank()) {
            showToast("Connect to a server first")
            return
        }
        val nextEnabled = !target.enabled
        val prev = _state.value.routines
        _state.update { st ->
            st.copy(
                routines = st.routines.map { r ->
                    if (r.id == routineId) {
                        r.copy(
                            enabled = nextEnabled,
                            status = if (nextEnabled) RoutineStatus.ACTIVE else RoutineStatus.PAUSED,
                            nextRunLabel = if (nextEnabled) r.nextRunLabel.takeIf { it != "Paused" }.orEmpty() else "Paused",
                        )
                    } else {
                        r
                    }
                },
            )
        }
        scope.launch(ioDispatcher) {
            val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
            runCatching {
                if (nextEnabled) {
                    httpClient.resumeRoutine(baseUrl = serverUrl, jobId = routineId, bearerToken = token)
                    showToast("Resumed ${target.name}")
                } else {
                    httpClient.pauseRoutine(baseUrl = serverUrl, jobId = routineId, bearerToken = token)
                    showToast("Paused ${target.name}")
                }
                refreshRoutinesInternal()
            }.onFailure { err ->
                _state.update { it.copy(routines = prev) }
                showToast(err.message ?: "Failed to update routine")
            }
        }
    }

    fun createRoutine(
        name: String,
        schedule: String,
        prompt: String,
        agentProfileId: String,
        deliver: String?,
        isScriptOnly: Boolean,
    ) {
        val serverUrl = _state.value.settings.serverUrl
        if (serverUrl.isBlank()) {
            showToast("Connect to a server first")
            return
        }
        scope.launch(ioDispatcher) {
            val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
            runCatching {
                val created = httpClient.createRoutine(
                    baseUrl = serverUrl,
                    name = name.trim(),
                    schedule = schedule.trim(),
                    prompt = prompt.trim(),
                    profile = agentProfileId.ifBlank { "default" },
                    deliver = deliver?.trim()?.takeIf { it.isNotEmpty() },
                    isScriptOnly = isScriptOnly,
                    bearerToken = token,
                )
                if (created != null) {
                    _state.update { st ->
                        val next = listOf(created) + st.routines.filterNot { it.id == created.id }
                        st.copy(routines = next)
                    }
                    runCatching { localCache.replaceRoutines(_state.value.routines) }
                }
                showToast("Created ${name.trim()}")
                refreshRoutinesInternal()
            }.onFailure { err ->
                showToast(err.message ?: "Failed to create routine")
            }
        }
    }

    fun updateRoutine(
        routineId: String,
        name: String,
        schedule: String,
        prompt: String,
        deliver: String?,
    ) {
        val serverUrl = _state.value.settings.serverUrl
        if (serverUrl.isBlank()) return
        val prev = _state.value.routines
        _state.update { st ->
            st.copy(
                routines = st.routines.map { r ->
                    if (r.id == routineId) {
                        r.copy(
                            name = name.trim(),
                            schedule = schedule.trim(),
                            scheduleDisplay = HermesRoutinesKanbanParser.formatScheduleDisplay(schedule.trim()),
                            prompt = prompt.trim(),
                            deliver = deliver?.trim().orEmpty(),
                        )
                    } else {
                        r
                    }
                },
            )
        }
        scope.launch(ioDispatcher) {
            val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
            runCatching {
                httpClient.updateRoutine(
                    baseUrl = serverUrl,
                    jobId = routineId,
                    name = name.trim(),
                    schedule = schedule.trim(),
                    prompt = prompt.trim(),
                    deliver = deliver?.trim(),
                    bearerToken = token,
                )
                runCatching { localCache.replaceRoutines(_state.value.routines) }
                showToast("Saved routine")
                refreshRoutinesInternal()
            }.onFailure { err ->
                _state.update { it.copy(routines = prev) }
                showToast(err.message ?: "Failed to update routine")
            }
        }
    }

    fun deleteRoutine(routineId: String) {
        val serverUrl = _state.value.settings.serverUrl
        if (serverUrl.isBlank()) return
        val prev = _state.value.routines
        _state.update { st -> st.copy(routines = st.routines.filterNot { it.id == routineId }) }
        scope.launch(ioDispatcher) {
            val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
            runCatching {
                httpClient.deleteRoutine(baseUrl = serverUrl, jobId = routineId, bearerToken = token)
                runCatching { localCache.replaceRoutines(_state.value.routines) }
                showToast("Deleted routine")
            }.onFailure { err ->
                _state.update { it.copy(routines = prev) }
                showToast(err.message ?: "Failed to delete routine")
            }
        }
    }

    fun openRoutineRunSession(routine: HermesRoutine, sessionId: String): String {
        val profile = routine.agentProfileId.ifBlank { "default" }
        val key = "routine:${routine.id}:$sessionId"
        val existing = _state.value.sessions[key]
        if (existing == null) {
            val created = ChatSession(
                id = sessionId,
                kind = HomeItemKind.AGENT,
                targetId = profile,
                title = routine.name,
                subtitle = routine.scheduleDisplay.ifBlank { "Routine run" },
                agentProfileId = profile,
            )
            _state.update { it.copy(sessions = it.sessions + (key to created)) }
        }
        if (_state.value.connectionState is ConnectionState.Connected) {
            scope.launch(ioDispatcher) {
                resumeSessionInternal(key, sessionId, profile)
            }
        }
        return key
    }

    // -------------------------------------------------------------------------
    // Project Kanban (/api/plugins/kanban/*)
    // -------------------------------------------------------------------------

    private suspend fun refreshKanbanBoardsInternal() {
        val serverUrl = _state.value.settings.serverUrl
        if (serverUrl.isBlank()) return
        val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
        val boards = runCatching {
            httpClient.fetchKanbanBoards(baseUrl = serverUrl, bearerToken = token)
        }.getOrNull() ?: return
        _state.update { it.copy(kanbanBoards = boards) }

        // Prefetch & cache tasks for linked project boards so opening Kanban is instant & offline-first
        val projectsSnapshot = _state.value.projects.filterNot { it.isNoProject }
        if (projectsSnapshot.isNotEmpty() && _state.value.settings.showKanban) {
            projectsSnapshot.take(8).forEach { project ->
                val resolved = resolveBoardForProject(project) ?: return@forEach
                val tasks = runCatching {
                    httpClient.fetchKanbanBoard(
                        baseUrl = serverUrl,
                        boardSlug = resolved.slug,
                        bearerToken = token,
                    )
                }.getOrNull() ?: return@forEach
                runCatching { localCache.replaceProjectKanbanTasks(project.id, tasks) }
                _state.update { st ->
                    st.copy(
                        projectKanban = st.projectKanban + (
                            project.id to ProjectKanbanState(
                                boardSlug = resolved.slug,
                                boardName = resolved.name.ifBlank { resolved.slug },
                                tasks = tasks,
                                isLoading = false,
                                isAvailable = true,
                                errorMessage = null,
                            )
                        ),
                    )
                }
            }
        }
    }

    private fun resolveBoardForProject(project: HermesProject?): KanbanBoardSummary? {
        if (project == null) return null
        val knownBoards = _state.value.kanbanBoards
        val explicitSlug = project.boardSlug?.trim()?.takeIf { it.isNotEmpty() }
        if (explicitSlug != null) {
            return knownBoards.firstOrNull { it.slug.equals(explicitSlug, ignoreCase = true) }
                ?: KanbanBoardSummary(slug = explicitSlug, name = explicitSlug)
        }
        if (knownBoards.isEmpty()) return null

        val idNorm = project.id.trim()
        val labelNorm = project.label.trim()
        val labelSlug = labelNorm.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
        val pathNorm = project.path.trim().trimEnd('/')

        // 1. Exact server-side project_id binding
        knownBoards.firstOrNull { b ->
            !b.projectId.isNullOrBlank() && b.projectId.equals(idNorm, ignoreCase = true)
        }?.let { return it }

        // 2. Exact repo/workdir path binding
        if (pathNorm.isNotEmpty()) {
            knownBoards.firstOrNull { b ->
                val boardPath = b.defaultWorkdir?.trim()?.trimEnd('/').orEmpty()
                boardPath.isNotEmpty() && boardPath.equals(pathNorm, ignoreCase = true)
            }?.let { return it }
        }

        // 3. Exact slug or name match (never accidentally matching "default" unless project itself is "default")
        return knownBoards.firstOrNull { b ->
            val isDefaultBoard = b.slug.equals("default", ignoreCase = true)
            if (isDefaultBoard && !labelNorm.equals("default", ignoreCase = true) && !idNorm.equals("default", ignoreCase = true)) {
                false
            } else {
                b.slug.equals(idNorm, ignoreCase = true) ||
                    b.slug.equals(labelNorm, ignoreCase = true) ||
                    (labelSlug.isNotEmpty() && b.slug.equals(labelSlug, ignoreCase = true)) ||
                    b.name.equals(labelNorm, ignoreCase = true) ||
                    (!b.projectName.isNullOrBlank() && b.projectName.equals(labelNorm, ignoreCase = true))
            }
        }
    }

    private fun resolveBoardSlugForProject(project: HermesProject?): String? =
        resolveBoardForProject(project)?.slug

    fun refreshProjectKanban(projectId: String) {
        scope.launch(ioDispatcher) {
            refreshProjectKanbanInternal(projectId)
        }
    }

    fun createProjectKanbanBoard(projectId: String) {
        val serverUrl = _state.value.settings.serverUrl
        if (serverUrl.isBlank()) {
            showToast("Connect to a server first")
            return
        }
        val project = _state.value.projects.firstOrNull { it.id == projectId } ?: return
        scope.launch(ioDispatcher) {
            _state.update { st ->
                val cur = st.projectKanban[projectId] ?: ProjectKanbanState(isAvailable = false)
                st.copy(projectKanban = st.projectKanban + (projectId to cur.copy(isLoading = true, errorMessage = null)))
            }
            if (_state.value.kanbanBoards.isEmpty()) {
                refreshKanbanBoardsInternal()
            }
            val existingSlugs = _state.value.kanbanBoards.mapTo(HashSet()) { it.slug.lowercase() }
            val rawSlug = project.label.trim().lowercase()
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
                .ifBlank { project.id.trim().lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-') }
                .ifBlank { "board" }
            val candidateSlug = when {
                rawSlug !in existingSlugs && rawSlug != "default" -> rawSlug
                "$rawSlug-board" !in existingSlugs -> "$rawSlug-board"
                else -> "$rawSlug-${(nowMillis() % 10_000L)}"
            }
            val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
            runCatching {
                httpClient.createKanbanBoard(
                    baseUrl = serverUrl,
                    slug = candidateSlug,
                    name = project.label.ifBlank { candidateSlug },
                    projectId = project.id,
                    bearerToken = token,
                )
            }.onSuccess { created ->
                _state.update { st ->
                    val nextBoards = (st.kanbanBoards.filterNot { it.slug.equals(created.slug, ignoreCase = true) } + created)
                    st.copy(
                        kanbanBoards = nextBoards,
                        projectKanban = st.projectKanban + (
                            projectId to ProjectKanbanState(
                                boardSlug = created.slug,
                                boardName = created.name.ifBlank { created.slug },
                                tasks = emptyList(),
                                isLoading = false,
                                isAvailable = true,
                                errorMessage = null,
                            )
                        ),
                    )
                }
                showToast("Kanban board created")
                refreshProjectKanbanInternal(projectId)
            }.onFailure { err ->
                _state.update { st ->
                    val cur = st.projectKanban[projectId] ?: ProjectKanbanState(isAvailable = false)
                    st.copy(projectKanban = st.projectKanban + (projectId to cur.copy(isLoading = false)))
                }
                showToast(err.message ?: "Failed to create Kanban board")
            }
        }
    }

    private suspend fun refreshProjectKanbanInternal(projectId: String) {
        val serverUrl = _state.value.settings.serverUrl
        if (serverUrl.isBlank()) return
        if (_state.value.kanbanBoards.isEmpty()) {
            refreshKanbanBoardsInternal()
        }
        val project = _state.value.projects.firstOrNull { it.id == projectId }
        val resolvedBoard = resolveBoardForProject(project)
        val slug = resolvedBoard?.slug
        if (slug.isNullOrBlank()) {
            // Never fall back to fetching the server's global default board (e.g. "second-brain")
            // for projects that have no linked Kanban board!
            runCatching { localCache.replaceProjectKanbanTasks(projectId, emptyList()) }
            _state.update { st ->
                st.copy(
                    projectKanban = st.projectKanban + (
                        projectId to ProjectKanbanState(
                            boardSlug = "",
                            boardName = "",
                            tasks = emptyList(),
                            isLoading = false,
                            isAvailable = false,
                            errorMessage = null,
                        )
                    ),
                )
            }
            return
        }
        _state.update { st ->
            val current = st.projectKanban[projectId] ?: ProjectKanbanState(
                boardSlug = slug,
                boardName = resolvedBoard.name,
            )
            st.copy(projectKanban = st.projectKanban + (projectId to current.copy(isLoading = true, errorMessage = null)))
        }
        val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
        val result = runCatching {
            httpClient.fetchKanbanBoard(baseUrl = serverUrl, boardSlug = slug, bearerToken = token)
        }
        result.onSuccess { tasks ->
            runCatching { localCache.replaceProjectKanbanTasks(projectId, tasks) }
            _state.update { st ->
                st.copy(
                    projectKanban = st.projectKanban + (
                        projectId to ProjectKanbanState(
                            boardSlug = slug,
                            boardName = resolvedBoard.name.ifBlank { slug },
                            tasks = tasks,
                            isLoading = false,
                            isAvailable = true,
                            errorMessage = null,
                        )
                    ),
                )
            }
        }.onFailure { err ->
            val isNotFound = err.message.orEmpty().contains("HTTP 404")
            _state.update { st ->
                val current = st.projectKanban[projectId] ?: ProjectKanbanState(
                    boardSlug = slug,
                    boardName = resolvedBoard.name,
                )
                st.copy(
                    projectKanban = st.projectKanban + (
                        projectId to current.copy(
                            isLoading = false,
                            isAvailable = !isNotFound,
                            errorMessage = if (isNotFound) null else err.message,
                        )
                    ),
                )
            }
        }
    }

    fun createKanbanTask(
        projectId: String,
        title: String,
        description: String,
        stage: KanbanStage,
        assignee: String,
        branch: String,
        priority: String,
    ) {
        val serverUrl = _state.value.settings.serverUrl
        if (serverUrl.isBlank()) {
            showToast("Connect to a server first")
            return
        }
        val project = _state.value.projects.firstOrNull { it.id == projectId }
        val slug = _state.value.projectKanban[projectId]?.boardSlug?.takeIf { it.isNotBlank() }
            ?: resolveBoardSlugForProject(project)
        if (slug.isNullOrBlank()) {
            showToast("No Kanban board linked to this project")
            return
        }
        scope.launch(ioDispatcher) {
            val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
            runCatching {
                val created = httpClient.createKanbanTask(
                    baseUrl = serverUrl,
                    boardSlug = slug,
                    title = title.trim(),
                    description = description.trim(),
                    stage = stage,
                    assignee = assignee.trim().ifBlank { null },
                    branch = branch.trim().ifBlank { null },
                    priority = priority.trim().ifBlank { null },
                    bearerToken = token,
                )
                if (created != null) {
                    _state.update { st ->
                        val cur = st.projectKanban[projectId] ?: ProjectKanbanState(boardSlug = slug.orEmpty())
                        val nextTasks = listOf(created) + cur.tasks.filterNot { it.id == created.id }
                        st.copy(projectKanban = st.projectKanban + (projectId to cur.copy(tasks = nextTasks)))
                    }
                    runCatching {
                        localCache.replaceProjectKanbanTasks(projectId, _state.value.projectKanban[projectId]?.tasks.orEmpty())
                    }
                }
                showToast("Added task")
                refreshProjectKanbanInternal(projectId)
            }.onFailure { err ->
                showToast(err.message ?: "Failed to create task")
            }
        }
    }

    fun moveKanbanTask(
        projectId: String,
        taskId: String,
        targetStage: KanbanStage,
    ) {
        val serverUrl = _state.value.settings.serverUrl
        if (serverUrl.isBlank()) return
        val prevState = _state.value.projectKanban[projectId] ?: return
        val slug = prevState.boardSlug.takeIf { it.isNotBlank() }
            ?: resolveBoardSlugForProject(_state.value.projects.firstOrNull { it.id == projectId })
        val optimisticTasks = prevState.tasks.map { t ->
            if (t.id == taskId) t.copy(stage = targetStage) else t
        }
        _state.update { st ->
            st.copy(projectKanban = st.projectKanban + (projectId to prevState.copy(tasks = optimisticTasks)))
        }
        scope.launch(ioDispatcher) {
            val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
            runCatching {
                httpClient.updateKanbanTask(
                    baseUrl = serverUrl,
                    taskId = taskId,
                    boardSlug = slug,
                    stage = targetStage,
                    bearerToken = token,
                )
                runCatching { localCache.replaceProjectKanbanTasks(projectId, optimisticTasks) }
                showToast("Moved to ${targetStage.label}")
                refreshProjectKanbanInternal(projectId)
            }.onFailure { err ->
                _state.update { st ->
                    st.copy(projectKanban = st.projectKanban + (projectId to prevState))
                }
                showToast(UserErrorMapper.map(err, context).message)
            }
        }
    }

    fun updateKanbanTask(
        projectId: String,
        taskId: String,
        title: String? = null,
        description: String? = null,
        stage: KanbanStage? = null,
        assignee: String? = null,
        branch: String? = null,
        priority: String? = null,
    ) {
        val serverUrl = _state.value.settings.serverUrl
        if (serverUrl.isBlank()) return
        val prevState = _state.value.projectKanban[projectId] ?: return
        val slug = prevState.boardSlug.takeIf { it.isNotBlank() }
            ?: resolveBoardSlugForProject(_state.value.projects.firstOrNull { it.id == projectId })
        val optimisticTasks = prevState.tasks.map { t ->
            if (t.id == taskId) {
                t.copy(
                    title = title?.trim()?.takeIf { it.isNotEmpty() } ?: t.title,
                    description = description?.trim() ?: t.description,
                    stage = stage ?: t.stage,
                    agentProfileId = assignee?.trim()?.takeIf { it.isNotEmpty() } ?: t.agentProfileId,
                    branch = branch?.trim() ?: t.branch,
                    priority = priority?.trim() ?: t.priority,
                )
            } else {
                t
            }
        }
        _state.update { st ->
            st.copy(projectKanban = st.projectKanban + (projectId to prevState.copy(tasks = optimisticTasks)))
        }
        scope.launch(ioDispatcher) {
            val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
            runCatching {
                httpClient.updateKanbanTask(
                    baseUrl = serverUrl,
                    taskId = taskId,
                    boardSlug = slug,
                    stage = stage,
                    title = title?.trim()?.takeIf { it.isNotEmpty() },
                    description = description?.trim(),
                    assignee = assignee?.trim(),
                    branch = branch?.trim(),
                    priority = priority?.trim(),
                    bearerToken = token,
                )
                runCatching { localCache.replaceProjectKanbanTasks(projectId, optimisticTasks) }
                showToast("Updated task")
                refreshProjectKanbanInternal(projectId)
            }.onFailure { err ->
                _state.update { st ->
                    st.copy(projectKanban = st.projectKanban + (projectId to prevState))
                }
                showToast(UserErrorMapper.map(err, context).message)
            }
        }
    }

    fun deleteKanbanTask(
        projectId: String,
        taskId: String,
    ) {
        val serverUrl = _state.value.settings.serverUrl
        if (serverUrl.isBlank()) return
        val prevState = _state.value.projectKanban[projectId] ?: return
        val slug = prevState.boardSlug.takeIf { it.isNotBlank() }
            ?: resolveBoardSlugForProject(_state.value.projects.firstOrNull { it.id == projectId })
        val nextTasks = prevState.tasks.filterNot { it.id == taskId }
        _state.update { st ->
            st.copy(projectKanban = st.projectKanban + (projectId to prevState.copy(tasks = nextTasks)))
        }
        scope.launch(ioDispatcher) {
            val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
            runCatching {
                httpClient.deleteKanbanTask(
                    baseUrl = serverUrl,
                    taskId = taskId,
                    boardSlug = slug,
                    bearerToken = token,
                )
                runCatching { localCache.replaceProjectKanbanTasks(projectId, nextTasks) }
                showToast("Deleted task")
                refreshProjectKanbanInternal(projectId)
            }.onFailure { err ->
                _state.update { st ->
                    st.copy(projectKanban = st.projectKanban + (projectId to prevState))
                }
                showToast(UserErrorMapper.map(err, context).message)
            }
        }
    }

    fun dispatchKanbanTask(projectId: String, taskId: String? = null) {
        if (taskId != null) {
            val currentTask = _state.value.projectKanban[projectId]?.tasks?.firstOrNull { it.id == taskId }
            if (currentTask != null && currentTask.stage == KanbanStage.TODO) {
                moveKanbanTask(projectId, taskId, KanbanStage.READY)
            }
        }
        dispatchProjectKanban(projectId)
    }

    fun dispatchProjectKanban(projectId: String) {
        val serverUrl = _state.value.settings.serverUrl
        if (serverUrl.isBlank()) return
        val project = _state.value.projects.firstOrNull { it.id == projectId }
        val slug = _state.value.projectKanban[projectId]?.boardSlug?.takeIf { it.isNotBlank() }
            ?: resolveBoardSlugForProject(project)
        scope.launch(ioDispatcher) {
            val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
            runCatching {
                httpClient.dispatchKanbanBoard(baseUrl = serverUrl, boardSlug = slug, bearerToken = token)
                showToast("Dispatcher triggered")
                refreshProjectKanbanInternal(projectId)
            }.onFailure { err ->
                showToast(UserErrorMapper.map(err, context).message)
            }
        }
    }

    fun openKanbanTaskSession(projectId: String, task: KanbanTask): String? {
        val sessionId = task.sessionId?.takeIf { it.isNotBlank() } ?: return null
        val summary = ProjectSessionSummary(
            id = sessionId,
            title = task.title,
            preview = task.statusNote,
            agentProfileId = task.agentProfileId.ifBlank { "default" },
            branch = task.branch.ifBlank { "main" },
        )
        openProjectSession(projectId, summary)
        return projectSessionKey(projectId, sessionId)
    }

    // -------------------------------------------------------------------------
    // Voice Pipeline
    // -------------------------------------------------------------------------

    fun warmUpVoice(agentId: String) {
        _state.update { it.copy(activeVoiceAgentId = agentId) }
        val serverUrl = _state.value.settings.serverUrl
        if (serverUrl.isBlank()) return
        scope.launch(ioDispatcher) {
            val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
            voiceEngine.warmUpLeases(baseUrl = serverUrl, bearerToken = token)
        }
    }

    fun releaseVoice() {
        val serverUrl = _state.value.settings.serverUrl
        activeVoiceSpeakSessionId = null
        activeVoiceSubmitJob?.cancel()
        activeVoiceSubmitJob = null
        voiceEngine.stopActiveAudio()
        _state.update { it.copy(activeVoiceAgentId = null) }
        if (serverUrl.isBlank()) return
        scope.launch(ioDispatcher) {
            val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
            voiceEngine.releaseLeases(baseUrl = serverUrl, bearerToken = token)
        }
    }

    fun cancelVoiceTranscription() {
        activeVoiceSubmitJob?.cancel()
        activeVoiceSubmitJob = null
        voiceEngine.cancelTranscription()
    }

    private fun resolveOnDeviceSttUsage(requireServerFallback: Boolean): Boolean? {
        val st = _state.value
        val wantsOnDevice = st.settings.sttEngineMode == SttEngineMode.ON_DEVICE_PARAKEET
        if (wantsOnDevice) {
            if (parakeetStt.isModelReady()) {
                return true
            }
            if (st.settings.serverUrl.isNotBlank()) {
                showToast("Parakeet model not downloaded yet — using Hermes server")
                return false
            }
            showToast("Download Parakeet in Settings or connect a Hermes server")
            return null
        }
        if (requireServerFallback && st.settings.serverUrl.isBlank()) {
            showToast("Connect a Hermes server before starting voice")
            return null
        }
        return false
    }

    fun startVoiceListening(agentId: String) {
        val serverUrl = _state.value.settings.serverUrl
        if (serverUrl.isBlank()) {
            showToast("Connect a Hermes server before starting voice")
            return
        }
        val useOnDevice = resolveOnDeviceSttUsage(requireServerFallback = true) ?: return
        _state.update { it.copy(activeVoiceAgentId = agentId) }
        scope.launch(ioDispatcher) {
            val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
            voiceEngine.startListening(
                baseUrl = serverUrl,
                profile = agentId,
                bearerToken = token,
                forceBatchMode = !_state.value.isLiveSttPreferred,
                useOnDeviceStt = useOnDevice,
            )
        }
    }

    fun stopVoiceAndSubmit(agentId: String) {
        activeVoiceSubmitJob?.cancel()
        activeVoiceSubmitJob = scope.launch(ioDispatcher) {
            try {
                val result = voiceEngine.stopListeningAndTranscribe()
                val err = result.exceptionOrNull()
                if (err != null) {
                    if (err is CancellationException || !isActive) {
                        val phase = voiceEngine.state.value.phase
                        if (phase == VoicePhase.ERROR || phase == VoicePhase.TRANSCRIBING) {
                            voiceEngine.cancelTranscription()
                        }
                    } else {
                        showToast(err.message ?: "Voice transcription failed")
                    }
                    return@launch
                }
                if (!isActive) return@launch
                val clean = result.getOrNull()?.trim().orEmpty()
                if (clean.isEmpty()) return@launch

                val session = openAgentSession(agentId)
                val key = PinnedEntry.keyFor(HomeItemKind.AGENT, agentId)
                val subscribedSession = runCatching { ensureSubscribedSession(key, session) }.getOrDefault(session)
                val serverUrl = _state.value.settings.serverUrl
                val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()

                if (!_state.value.isVoiceMuted && serverUrl.isNotBlank()) {
                    activeVoiceSpeakSessionId = subscribedSession.id
                    runCatching {
                        voiceEngine.startSpeakingSession(
                            baseUrl = serverUrl,
                            profile = agentId,
                            sessionId = subscribedSession.id,
                            bearerToken = token,
                        )
                    }.onFailure { speakErr ->
                        activeVoiceSpeakSessionId = null
                        if (speakErr is CancellationException) throw speakErr
                    }
                } else {
                    activeVoiceSpeakSessionId = null
                }

                if (!isActive) return@launch
                sendMessage(
                    sessionKey = key,
                    text = clean,
                    voiceTurn = true,
                )
            } catch (ce: CancellationException) {
                activeVoiceSpeakSessionId = null
                val phase = voiceEngine.state.value.phase
                if (phase == VoicePhase.ERROR || phase == VoicePhase.TRANSCRIBING) {
                    voiceEngine.cancelTranscription()
                }
                throw ce
            }
        }
    }

    fun startChatDictation(agentId: String) {
        val useOnDevice = resolveOnDeviceSttUsage(requireServerFallback = true) ?: return
        val serverUrl = _state.value.settings.serverUrl
        scope.launch(ioDispatcher) {
            val token = runCatching { tokenVault.getAuthSession()?.accessToken }.getOrNull()
            voiceEngine.startListening(
                baseUrl = serverUrl,
                profile = agentId.ifBlank { "default" },
                bearerToken = token,
                forceBatchMode = !_state.value.isLiveSttPreferred,
                useOnDeviceStt = useOnDevice,
            )
        }
    }

    fun setSttEngineMode(mode: SttEngineMode) {
        scope.launch(ioDispatcher) {
            prefs.setSttEngineMode(mode)
            if (mode == SttEngineMode.ON_DEVICE_PARAKEET && !parakeetStt.isModelReady()) {
                val state = parakeetStt.modelState.value
                if (state !is ParakeetModelState.Downloading) {
                    showToast("Download the Parakeet model below to transcribe on your phone")
                }
            }
        }
    }

    fun setThemeMode(mode: dev.hermes.android.core.model.ThemeMode) {
        scope.launch(ioDispatcher) {
            prefs.setThemeMode(mode)
        }
    }

    fun setShowGroups(enabled: Boolean) {
        scope.launch(ioDispatcher) { prefs.setShowGroups(enabled) }
    }

    fun setShowProjects(enabled: Boolean) {
        scope.launch(ioDispatcher) { prefs.setShowProjects(enabled) }
    }

    fun setShowKanban(enabled: Boolean) {
        scope.launch(ioDispatcher) { prefs.setShowKanban(enabled) }
    }

    fun setShowKanbanInAttachMenu(enabled: Boolean) {
        scope.launch(ioDispatcher) { prefs.setShowKanbanInAttachMenu(enabled) }
    }

    fun setShowRoutines(enabled: Boolean) {
        scope.launch(ioDispatcher) { prefs.setShowRoutines(enabled) }
    }

    fun setShowAgentTechnicalTags(enabled: Boolean) {
        scope.launch(ioDispatcher) { prefs.setShowAgentTechnicalTags(enabled) }
    }

    fun setUniversalSearchEnabled(enabled: Boolean) {
        scope.launch(ioDispatcher) { prefs.setUniversalSearchEnabled(enabled) }
    }

    fun setShowUsageMetrics(enabled: Boolean) {
        _state.update { st -> st.copy(settings = st.settings.copy(showUsageMetrics = enabled)) }
        scope.launch(ioDispatcher) { prefs.setShowUsageMetrics(enabled) }
    }

    fun setStreamRepliesLive(enabled: Boolean) {
        _state.update { st -> st.copy(settings = st.settings.copy(streamRepliesLive = enabled)) }
        if (enabled) {
            flushAllActiveStreamsToLiveFlow()
        }
        scope.launch(ioDispatcher) { prefs.setStreamRepliesLive(enabled) }
    }

    fun setShowSilentAcknowledgements(enabled: Boolean) {
        _state.update { st -> st.copy(settings = st.settings.copy(showSilentAcknowledgements = enabled)) }
        scope.launch(ioDispatcher) { prefs.setShowSilentAcknowledgements(enabled) }
    }

    fun setHapticFeedbackEnabled(enabled: Boolean) {
        dev.hermes.android.ui.theme.MintHaptics.isEnabled = enabled
        _state.update { st -> st.copy(settings = st.settings.copy(hapticFeedbackEnabled = enabled)) }
        scope.launch(ioDispatcher) { prefs.setHapticFeedbackEnabled(enabled) }
    }

    fun setTimeFormatMode(mode: dev.hermes.android.core.model.TimeFormatMode) {
        dev.hermes.android.core.model.TimestampFormat.use24HourClock =
            mode == dev.hermes.android.core.model.TimeFormatMode.TWENTY_FOUR_HOUR
        _state.update { st -> st.copy(settings = st.settings.copy(timeFormatMode = mode)) }
        scope.launch(ioDispatcher) {
            prefs.setTimeFormatMode(mode)
            runCatching { DoomieTalkWidget.refreshAll(context) }
        }
    }

    fun loadChangelog(force: Boolean = false) {
        val current = _state.value
        if (current.isLoadingChangelog) return
        if (!force && current.changelogEntries.isNotEmpty()) return
        _state.update { it.copy(isLoadingChangelog = true, changelogError = null) }
        scope.launch(ioDispatcher) {
            val result = updater.fetchReleaseHistory(
                currentVersionName = BuildConfig.VERSION_NAME,
                limit = 20,
                includePrereleases = BuildConfig.IS_PREVIEW_BUILD,
            )
            result.fold(
                onSuccess = { entries ->
                    _state.update {
                        it.copy(
                            changelogEntries = entries,
                            isLoadingChangelog = false,
                            changelogError = null,
                        )
                    }
                },
                onFailure = { err ->
                    _state.update {
                        it.copy(
                            isLoadingChangelog = false,
                            changelogError = err.message ?: "Could not load changelog",
                        )
                    }
                },
            )
        }
    }

    fun setGlobalBuddyVisorHex(visorHex: Long) {
        _state.update { st ->
            val nextAgents = st.agents.map { it.copy(visorHex = visorHex) }
            val nextGroups = st.groups.map { grp ->
                grp.copy(memberStatuses = grp.memberStatuses.map { it.copy(visorHex = visorHex) })
            }
            val nextSessions = st.sessions.mapValues { (_, sess) ->
                if (sess.groupMembers.isEmpty()) {
                    sess
                } else {
                    sess.copy(groupMembers = sess.groupMembers.map { it.copy(visorHex = visorHex) })
                }
            }
            st.copy(
                settings = st.settings.copy(globalBuddyVisorHex = visorHex),
                agents = nextAgents,
                groups = nextGroups,
                sessions = nextSessions,
            )
        }
        scope.launch(ioDispatcher) { prefs.setGlobalBuddyVisorHex(visorHex) }
    }

    fun setBusySendBehavior(behavior: BusySendBehavior) {
        _state.update { st -> st.copy(settings = st.settings.copy(busySendBehavior = behavior)) }
        scope.launch(ioDispatcher) { prefs.setBusySendBehavior(behavior) }
    }

    fun setNotificationScope(scopeMode: NotificationScope) {
        scope.launch(ioDispatcher) {
            prefs.setNotificationScope(scopeMode)
        }
    }

    fun toggleAgentNotification(agentId: String) {
        val current = _state.value
        val settings = current.settings
        val defaultId = current.defaultTalkAgent.id
        val allAgentIds = current.agents.map { it.id }.ifEmpty { listOf(agentId) }.toSet()
        val currentlyAllowed = when (settings.notificationScope) {
            NotificationScope.ALL -> allAgentIds
            NotificationScope.DEFAULT_ONLY -> setOf(defaultId)
            NotificationScope.CUSTOM -> settings.notifiedAgentIds
        }
        val nextSet = if (agentId in currentlyAllowed) {
            currentlyAllowed - agentId
        } else {
            currentlyAllowed + agentId
        }
        scope.launch(ioDispatcher) {
            prefs.setNotificationScope(NotificationScope.CUSTOM)
            prefs.setNotifiedAgentIds(nextSet)
        }
    }

    fun setBackgroundSyncMode(mode: BackgroundSyncMode) {
        scope.launch(ioDispatcher) {
            prefs.setBackgroundSyncMode(mode)
            _state.update { it.copy(settings = it.settings.copy(backgroundSyncMode = mode)) }
            syncBackgroundServiceState()
        }
    }

    private fun persistSessionDraftSerialized(
        sessionKey: String,
        text: String,
        debounceMs: Long = 0L,
    ) {
        val cleanKey = sessionKey.trim()
        if (cleanKey.isBlank()) return
        val clean = text.take(4000)
        val gen = draftWriteGeneration.incrementAndGet()
        pendingDraftWrites[cleanKey] = gen to clean
        draftPersistJobs.remove(cleanKey)?.cancel()
        val job = scope.launch(ioDispatcher) {
            try {
                if (debounceMs > 0L) {
                    delay(debounceMs)
                }
                runCatching { prefs.saveSessionDraft(cleanKey, clean) }
            } finally {
                pendingDraftWrites.compute(cleanKey) { _, existing ->
                    if (existing?.first == gen) null else existing
                }
            }
        }
        draftPersistJobs[cleanKey] = job
    }

    fun getSessionDraft(sessionKey: String): String {
        val cleanKey = sessionKey.trim()
        if (cleanKey.isBlank()) return ""
        return liveSessionDrafts[cleanKey]
            ?: _state.value.settings.sessionDrafts[cleanKey].orEmpty()
    }

    private fun syncLiveDraftToUiState(sessionKey: String) {
        val cleanKey = sessionKey.trim()
        if (cleanKey.isBlank()) return
        val liveText = liveSessionDrafts[cleanKey].orEmpty()
        _state.update { st ->
            val currentUiDraft = st.settings.sessionDrafts[cleanKey].orEmpty()
            if (currentUiDraft == liveText) return@update st
            val nextDrafts = if (liveText.isBlank()) {
                st.settings.sessionDrafts - cleanKey
            } else {
                st.settings.sessionDrafts + (cleanKey to liveText)
            }
            st.copy(settings = st.settings.copy(sessionDrafts = nextDrafts))
        }
    }

    /**
     * Records a chat composer draft in-memory and schedules a debounced off-main-thread
     * DataStore write WITHOUT emitting a new [AppUiState] copy while the user is typing.
     */
    fun saveDraft(sessionKey: String, text: String) {
        val cleanKey = sessionKey.trim()
        if (cleanKey.isBlank()) return
        val clean = text.take(4000)
        val currentLive = liveSessionDrafts[cleanKey]
            ?: _state.value.settings.sessionDrafts[cleanKey].orEmpty()
        val pendingDraft = pendingDraftWrites[cleanKey]?.second
        if (currentLive == clean && (pendingDraft == null || pendingDraft == clean)) return
        if (clean.isBlank()) {
            liveSessionDrafts.remove(cleanKey)
        } else {
            liveSessionDrafts[cleanKey] = clean
        }
        _sessionDrafts.update { cur ->
            if (clean.isBlank()) cur - cleanKey else cur + (cleanKey to clean)
        }
        persistSessionDraftSerialized(
            sessionKey = cleanKey,
            text = clean,
            debounceMs = if (clean.isBlank()) 0L else DRAFT_PERSIST_DEBOUNCE_MS,
        )
    }

    fun getChatScrollPosition(sessionKey: String): Pair<Int, Int>? =
        chatScrollPositionsMap[sessionKey]

    fun saveChatScrollPosition(sessionKey: String, index: Int, offset: Int) {
        if (index < 0) {
            chatScrollPositionsMap.remove(sessionKey)
        } else {
            chatScrollPositionsMap[sessionKey] = index to offset
        }
    }

    fun dismissInAppBanner() {
        _state.update { it.copy(inAppBanner = null) }
    }

    /**
     * WhatsApp/Telegram-style instant voice note send:
     * immediately unlocks the composer, drops a playable Voice Note bubble into the chat,
     * and transcribes + dispatches to Hermes asynchronously in the background.
     */
    fun sendVoiceNote(sessionKey: String) {
        scope.launch(ioDispatcher) {
            val clip = voiceEngine.stopListeningToVoiceClip() ?: return@launch
            val session = _state.value.sessions[sessionKey] ?: return@launch
            val msgId = "vn-${nowMillis()}-${UUID.randomUUID().toString().take(6)}"
            val voiceDir = java.io.File(context.filesDir, "voice_notes").apply { mkdirs() }
            val wavFile = java.io.File(voiceDir, "$msgId.wav")
            runCatching { wavFile.writeBytes(clip.wavBytes) }

            val voiceData = VoiceNoteData(
                localAudioPath = wavFile.absolutePath,
                durationSeconds = clip.durationSeconds,
                waveformBars = clip.waveformBars,
                isTranscribing = true,
                transcript = null,
            )
            val isGroup = session.kind == HomeItemKind.GROUP && session.groupId != null
            val wasStreamingAtRecord = session.isStreaming && !isGroup
            val voiceMsg = ChatMessage(
                id = msgId,
                author = MessageAuthor.USER,
                text = "",
                timestampLabel = dev.hermes.android.core.model.TimestampFormat.formatClockTime(nowMillis()),
                seq = if (isGroup) 0L else session.lastSeq + 1L,
                isSteer = wasStreamingAtRecord,
                voiceNote = voiceData,
            )

            var persistedVoiceSession: ChatSession? = null
            _state.update { st ->
                val cur = st.sessions[sessionKey] ?: return@update st
                val updated = cur.copy(
                    messages = cur.messages + voiceMsg,
                )
                persistedVoiceSession = updated
                st.copy(sessions = st.sessions + (sessionKey to updated))
            }
            persistedVoiceSession?.let { persistSessionAsync(sessionKey, it) }

            val transcriptResult = voiceEngine.transcribeVoiceClip(clip)
            val transcript = transcriptResult.getOrNull()?.trim().orEmpty()
            if (transcript.isEmpty()) {
                val err = transcriptResult.exceptionOrNull()
                val isOfflineOrTransient = err != null && (
                    _state.value.connectionState !is ConnectionState.Connected ||
                        isTransientTransportError(err)
                    )
                val mappedErr = if (err != null) {
                    UserErrorMapper.map(err, context).message
                } else {
                    "No speech detected in voice note"
                }
                val nextStatus = if (isOfflineOrTransient) OutboxStatus.PENDING else OutboxStatus.FAILED
                val outboxEntry = OutboxMessage(
                    messageId = msgId,
                    sessionKey = sessionKey,
                    text = "",
                    mentions = emptyList(),
                    voiceTurn = true,
                    localAudioPath = wavFile.absolutePath,
                    attachments = emptyList(),
                    status = nextStatus,
                    errorMessage = if (nextStatus == OutboxStatus.FAILED) mappedErr else null,
                    createdAtMillis = nowMillis(),
                    attemptCount = if (nextStatus == OutboxStatus.FAILED) 1 else 0,
                )
                runCatching { localCache.upsertOutbox(outboxEntry) }
                var persistedFailedSession: ChatSession? = null
                _state.update { st ->
                    val cur = st.sessions[sessionKey] ?: return@update st
                    val updatedMsgs = cur.messages.map { m ->
                        if (m.id == msgId) {
                            m.copy(
                                isPendingSend = nextStatus == OutboxStatus.PENDING,
                                outboxStatus = nextStatus,
                                outboxError = if (nextStatus == OutboxStatus.FAILED) mappedErr else null,
                                voiceNote = m.voiceNote?.copy(
                                    isTranscribing = false,
                                    transcript = null,
                                ),
                            )
                        } else {
                            m
                        }
                    }
                    val updated = cur.copy(messages = updatedMsgs)
                    persistedFailedSession = updated
                    st.copy(sessions = st.sessions + (sessionKey to updated))
                }
                persistedFailedSession?.let { persistSessionAsync(sessionKey, it) }
                if (isOfflineOrTransient) {
                    ensureBackgroundConnected()
                } else {
                    showToast(mappedErr)
                }
                return@launch
            }

            val isCurrentlyOffline = _state.value.connectionState !is ConnectionState.Connected
            val stillStreamingNow = _state.value.sessions[sessionKey]?.isStreaming == true && !isGroup
            val shouldDispatchAsSteer = wasStreamingAtRecord && stillStreamingNow
            var sessionToDispatch: ChatSession? = null
            _state.update { st ->
                val cur = st.sessions[sessionKey] ?: return@update st
                val updatedMsgs = cur.messages.map { m ->
                    if (m.id == msgId) {
                        m.copy(
                            text = transcript,
                            isSteer = shouldDispatchAsSteer,
                            isPendingSend = isCurrentlyOffline && !shouldDispatchAsSteer,
                            outboxStatus = if (isCurrentlyOffline && !shouldDispatchAsSteer) OutboxStatus.PENDING else null,
                            outboxError = null,
                            voiceNote = m.voiceNote?.copy(
                                isTranscribing = false,
                                transcript = transcript,
                            ),
                        )
                    } else {
                        m
                    }
                }
                val updated = cur.copy(
                    messages = updatedMsgs,
                    isStreaming = !isCurrentlyOffline,
                    activeMood = when {
                        isCurrentlyOffline -> BuddyMood.IDLE
                        shouldDispatchAsSteer -> cur.activeMood
                        else -> BuddyMood.THINKING
                    },
                )
                sessionToDispatch = updated
                st.copy(sessions = st.sessions + (sessionKey to updated))
            }
            val dispatchSession = sessionToDispatch ?: return@launch
            persistSessionAsync(sessionKey, dispatchSession)
            syncBackgroundServiceState()

            if (shouldDispatchAsSteer) {
                runCatching {
                    val activeSession = ensureSubscribedSession(sessionKey, dispatchSession)
                    gateway.steerSession(activeSession.id, transcript)
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    val outboxEntry = OutboxMessage(
                        messageId = msgId,
                        sessionKey = sessionKey,
                        text = transcript,
                        mentions = emptyList(),
                        voiceTurn = true,
                        attachments = emptyList(),
                        status = OutboxStatus.PENDING,
                        createdAtMillis = nowMillis(),
                        attemptCount = 0,
                    )
                    runCatching { localCache.upsertOutbox(outboxEntry) }
                    val isTransient = _state.value.connectionState !is ConnectionState.Connected ||
                        isTransientTransportError(err)
                    if (isTransient) {
                        runCatching { localCache.markOutboxPending(msgId, 1) }
                        _state.update { st ->
                            val cur = st.sessions[sessionKey] ?: return@update st
                            val next = cur.copy(
                                messages = cur.messages.map { m ->
                                    if (m.id == msgId) {
                                        m.copy(isPendingSend = true, outboxStatus = OutboxStatus.PENDING, outboxError = null)
                                    } else {
                                        m
                                    }
                                },
                                isStreaming = false,
                                activeMood = BuddyMood.IDLE,
                            )
                            st.copy(sessions = st.sessions + (sessionKey to next))
                        }
                        ensureBackgroundConnected()
                    } else {
                        val mappedErr = UserErrorMapper.map(err, context).message
                        runCatching { localCache.markOutboxFailed(msgId, mappedErr, 1) }
                        _state.update { st ->
                            val cur = st.sessions[sessionKey] ?: return@update st
                            val next = cur.copy(
                                messages = cur.messages.map { m ->
                                    if (m.id == msgId) {
                                        m.copy(isPendingSend = false, outboxStatus = OutboxStatus.FAILED, outboxError = mappedErr)
                                    } else {
                                        m
                                    }
                                },
                                isStreaming = false,
                                activeMood = BuddyMood.IDLE,
                            )
                            st.copy(sessions = st.sessions + (sessionKey to next))
                        }
                        showToast(mappedErr)
                    }
                }
                return@launch
            }

            val outboxEntry = OutboxMessage(
                messageId = msgId,
                sessionKey = sessionKey,
                text = transcript,
                mentions = emptyList(),
                voiceTurn = true,
                attachments = emptyList(),
                status = OutboxStatus.PENDING,
                createdAtMillis = nowMillis(),
                attemptCount = 0,
            )
            runCatching { localCache.upsertOutbox(outboxEntry) }
            if (isCurrentlyOffline) {
                ensureBackgroundConnected()
                return@launch
            }
            dispatchOutboxEntry(outboxEntry, isInitialOnlineSend = true)
        }
    }

    fun isParakeetMeteredNetwork(): Boolean = parakeetStt.isMeteredNetwork()

    fun downloadParakeetModel(allowMetered: Boolean = false) {
        parakeetStt.startDownload(allowMetered = allowMetered)
    }

    fun cancelParakeetDownload() {
        parakeetStt.cancelDownload()
    }

    fun deleteParakeetModel() {
        scope.launch(ioDispatcher) {
            parakeetStt.deleteModel()
            showToast("Parakeet on-device model removed")
        }
    }

    fun finishChatDictation(onTranscript: (String) -> Unit) {
        activeVoiceSubmitJob?.cancel()
        activeVoiceSubmitJob = scope.launch(ioDispatcher) {
            try {
                val result = voiceEngine.stopListeningAndTranscribe()
                val err = result.exceptionOrNull()
                if (err != null) {
                    if (err !is CancellationException && isActive) {
                        showToast(err.message ?: "Transcription failed")
                    }
                    return@launch
                }
                val clean = result.getOrNull()?.trim().orEmpty()
                if (clean.isNotEmpty() && isActive) {
                    withContext(mainDispatcher) {
                        onTranscript(clean)
                    }
                }
            } catch (ce: CancellationException) {
                voiceEngine.cancelTranscription()
                throw ce
            }
        }
    }

    fun cancelChatDictation() {
        cancelVoiceTranscription()
    }

    fun bargeInVoice() {
        val sessionId = activeVoiceSpeakSessionId ?: ""
        activeVoiceSpeakSessionId = null
        voiceEngine.bargeIn(sessionId = sessionId)
    }

    fun toggleVoiceMute() {
        val nowMuted = !_state.value.isVoiceMuted
        _state.update { it.copy(isVoiceMuted = nowMuted) }
        if (nowMuted && _state.value.voiceState.phase == VoicePhase.SPEAKING) {
            bargeInVoice()
        }
    }

    fun toggleLiveStt() {
        _state.update { it.copy(isLiveSttPreferred = !it.isLiveSttPreferred) }
    }

    // -------------------------------------------------------------------------
    // Settings, Notifications, Capabilities, Widget, Updates
    // -------------------------------------------------------------------------

    fun togglePin(itemKey: String) {
        var nextPinned = false
        _state.update { st ->
            val currentPins = st.settings.pinnedKeys
            nextPinned = itemKey !in currentPins
            val updatedPins = if (nextPinned) currentPins + itemKey else currentPins - itemKey
            st.copy(settings = st.settings.copy(pinnedKeys = updatedPins))
        }
        scope.launch(ioDispatcher) {
            prefs.togglePin(itemKey)
            runCatching { localCache.setPinned(itemKey, nextPinned) }
            runCatching { DoomieTalkWidget.refreshAll(context) }
        }
    }

    fun setDefaultTalkAgent(agentId: String, displayName: String? = null) {
        scope.launch(ioDispatcher) {
            val resolvedName = displayName?.trim()?.takeIf { it.isNotEmpty() }
                ?: _state.value.agents.firstOrNull { it.id == agentId }?.displayName.orEmpty()
            prefs.setDefaultTalkAgent(agentId, resolvedName)
            runCatching { DoomieTalkWidget.refreshAll(context) }
        }
    }

    fun setAppInForeground(inForeground: Boolean) {
        val wasInForeground = appInForeground.getAndSet(inForeground)
        syncBackgroundServiceState()
        if (inForeground && !wasInForeground) {
            if (_state.value.connectionState is ConnectionState.Connected) {
                scope.launch(ioDispatcher) {
                    refreshCatalogInternal(notifyOnDetectedUpdates = false)
                    refreshRoutinesInternal()
                    refreshOpenGroupSessionsInternal()
                    refreshActiveProjectsInternal()
                    flushOfflineOutbox()
                }
            } else if (_state.value.settings.serverUrl.isNotBlank()) {
                ensureBackgroundConnected()
            }
        }
    }

    fun setActiveChatSessionKey(sessionKey: String?) {
        val previousKey = activeChatSessionKey
        activeChatSessionKey = sessionKey
        if (!previousKey.isNullOrBlank() && previousKey != sessionKey) {
            syncLiveDraftToUiState(previousKey)
            markAsRead(previousKey)
        }
        if (!sessionKey.isNullOrBlank()) {
            markAsRead(sessionKey)
        }
    }

    private fun syncBackgroundServiceState() {
        val current = _state.value
        val connected = current.settings.serverUrl.isNotBlank() &&
            current.connectionState is ConnectionState.Connected
        val hasActiveStream = current.sessions.values.any { it.isStreaming }
        val inForeground = appInForeground.get()
        val shouldRun = when (current.settings.backgroundSyncMode) {
            BackgroundSyncMode.QUIET -> !inForeground && connected && hasActiveStream
            BackgroundSyncMode.LIVE -> connected && current.settings.privateNotificationsEnabled
        }
        val status = if (shouldRun) {
            if (hasActiveStream) "Streaming reply from Hermes" else "Live alerts active"
        } else {
            null
        }
        val target = shouldRun to status
        if (lastBackgroundServiceTarget.getAndSet(target) == target) return

        scope.launch(ioDispatcher) {
            runCatching {
                if (shouldRun) {
                    HermesSessionService.startSync(
                        context = context.applicationContext,
                        statusText = status ?: "Live alerts active",
                    )
                } else {
                    HermesSessionService.stop(context.applicationContext)
                }
            }
        }
    }

    internal fun shouldDeliverNotification(
        settings: dev.hermes.android.data.StoredSettings,
        parsed: ParsedPushNotification,
        defaultAgentId: String,
    ): Boolean {
        if (!settings.privateNotificationsEnabled) return false
        val mentionsUser = dev.hermes.android.core.model.UserMentionMatcher.containsUserMention(parsed.body)
        if (parsed.type == "reply" && (isIntentionalSilenceText(parsed.body) || (!mentionsUser && isInterAgentTriggerText(parsed.body)))) {
            return false
        }
        if (mentionsUser) return true
        return settings.isAgentNotificationsAllowed(
            agentId = parsed.agentId,
            defaultAgentId = defaultAgentId,
        )
    }

    private fun notifyIfBackground(parsed: ParsedPushNotification) {
        val current = _state.value
        val mentionsUser = dev.hermes.android.core.model.UserMentionMatcher.containsUserMention(parsed.body)
        if (!shouldDeliverNotification(current.settings, parsed, current.defaultTalkAgent.id)) return

        // Never interrupt with floating in-app banners while Doomie is in the foreground.
        if (appInForeground.get()) {
            return
        }

        val lookupId = parsed.memberId?.takeIf { it.isNotBlank() }
            ?: parsed.agentId?.takeIf { it.isNotBlank() }
        val matchedAgent = current.agents.firstOrNull { ag ->
            (!lookupId.isNullOrBlank() && ag.id.equals(lookupId, ignoreCase = true)) ||
                ag.displayName.equals(parsed.title.trim(), ignoreCase = true)
        }
        val enriched = parsed.copy(
            avatarDataUrl = parsed.avatarDataUrl ?: matchedAgent?.avatarDataUrl,
            accentHex = parsed.accentHex ?: matchedAgent?.accentHex,
            visorHex = parsed.visorHex ?: current.settings.globalBuddyVisorHex,
            buddyShape = parsed.buddyShape
                ?: matchedAgent?.let { current.settings.agentBuddyShapes[it.id] ?: it.buddyShape }
                ?: lookupId?.let { BuddyShape.defaultFor(it) },
            silent = if (mentionsUser) false else parsed.silent,
        )

        runCatching {
            directNotificationHandler.postDirectNotification(enriched)
        }
    }

    fun hasUnifiedPushDistributor(): Boolean =
        runCatching { UnifiedPush.getDistributors(context).isNotEmpty() }.getOrDefault(false)

    fun savePushRelayAndEnable(relayUrl: String) {
        val trimmed = relayUrl.trim()
        if (!isValidPushRelayUrl(trimmed)) {
            showToast("Push relay URL must start with https:// (no query or spaces)")
            return
        }
        _state.update { it.copy(settings = it.settings.copy(pushRelayUrl = trimmed, pushEnabled = true)) }
        scope.launch(ioDispatcher) {
            prefs.savePushRelayUrl(trimmed)
            prefs.setPushEnabled(true)
        }
        runCatching { registerUnifiedPushIfAvailable(context) }
        togglePrivateNotifications(enabled = true, relayUrl = trimmed)
    }

    fun togglePrivateNotifications(
        enabled: Boolean,
        relayUrl: String = _state.value.settings.pushRelayUrl,
    ) {
        scope.launch(ioDispatcher) {
            if (!enabled) {
                pendingPushPairAfterUnifiedPush.set(false)
                runCatching { UnifiedPush.unregister(context) }
                prefs.setPrivateNotificationsEnabled(false)
                prefs.setPushEnabled(false)
                runCatching { HermesSessionService.stop(context.applicationContext) }
                return@launch
            }
            val serverUrl = _state.value.settings.serverUrl
            if (serverUrl.isBlank()) {
                showToast("Connect a server before enabling notifications")
                return@launch
            }

            // Enable native direct background notifications over the Hermes ↔ Doomie connection by default.
            prefs.setPrivateNotificationsEnabled(true)
            prefs.setPushEnabled(true)
            _state.update {
                it.copy(settings = it.settings.copy(privateNotificationsEnabled = true, pushEnabled = true))
            }
            syncBackgroundServiceState()
            runCatching { registerUnifiedPushIfAvailable(context) }

            // Optional: if a valid UnifiedPush relay URL is configured, also pair the connector plugin.
            val cleanRelay = relayUrl.trim()
            if (isValidPushRelayUrl(cleanRelay)) {
                runCatching {
                    val token = tokenVault.getAuthSession()?.accessToken
                    httpClient.fetchConnectorSetup(serverUrl, bearerToken = token)
                    val paired = httpClient.pairConnector(
                        baseUrl = serverUrl,
                        relayUrl = cleanRelay,
                        bearerToken = token,
                    )
                    val existingBundle = tokenVault.getConnectorKeys()
                    val deviceId = existingBundle?.deviceId?.takeIf { it.isNotBlank() }
                        ?: "android-${UUID.randomUUID().toString().take(12)}"
                    tokenVault.saveConnectorKeys(
                        ConnectorKeyBundle(
                            installKey = paired.installKey,
                            installId = paired.installId,
                            previewKeyBase64 = paired.previewKey,
                            relayUrl = paired.relayUrl.ifBlank { cleanRelay },
                            deviceId = deviceId,
                            deviceToken = paired.deviceToken ?: existingBundle?.deviceToken,
                        ),
                    )
                    val savedRelay = paired.relayUrl.ifBlank { cleanRelay }
                    if (savedRelay.isNotBlank()) {
                        prefs.savePushRelayUrl(savedRelay)
                    }
                    _state.update { it.copy(connectorAvailable = true) }
                }
            }
            showToast("Background notifications enabled")
        }
    }

    fun loadAgentProfileDetails(profileId: String) {
        scope.launch(ioDispatcher) {
            runCatching { gateway.describeProfile(profileId) }
                .onSuccess { details ->
                    _state.update { st ->
                        st.copy(profileDetails = st.profileDetails + (profileId to details))
                    }
                }
            val agent = _state.value.agents.firstOrNull { it.id == profileId }
            if (agent != null && agent.hasAvatar && agent.avatarDataUrl.isNullOrBlank()) {
                val dataUrl = runCatching { gateway.fetchProfileAsset(profileId) }.getOrNull()
                if (!dataUrl.isNullOrBlank()) {
                    _state.update { st ->
                        st.copy(
                            agents = st.agents.map {
                                if (it.id == profileId) it.copy(avatarDataUrl = dataUrl) else it
                            },
                        )
                    }
                }
            }
        }
    }

    fun updateAgentProfile(
        profileId: String,
        displayName: String,
        accentHex: Long,
        description: String,
        soul: String? = null,
        buddyShape: BuddyShape? = null,
        visorHex: Long? = null,
    ) {
        val cleanName = displayName.trim().ifBlank {
            if (profileId.equals("default", ignoreCase = true)) "Hermes" else profileId.replaceFirstChar { it.uppercase() }
        }
        val cleanDesc = description.trim()
        scope.launch(ioDispatcher) {
            _state.update { it.copy(isSavingProfile = true) }
            if (buddyShape != null) {
                runCatching { prefs.saveAgentBuddyShape(profileId, buddyShape) }
            }
            if (visorHex != null) {
                runCatching { prefs.saveAgentBuddyVisor(profileId, visorHex) }
            }
            runCatching {
                gateway.configureProfile(
                    name = profileId,
                    displayName = cleanName,
                    accentHex = accentHex,
                    description = cleanDesc,
                    soul = soul,
                    buddyShape = buddyShape,
                    visorHex = visorHex,
                )
            }.onSuccess {
                val agentKey = PinnedEntry.keyFor(HomeItemKind.AGENT, profileId)
                val updatedSessionsToPersist = mutableListOf<Pair<String, ChatSession>>()
                _state.update { st ->
                    val updatedAgents = st.agents.map { agent ->
                        if (agent.id == profileId) {
                            agent.copy(
                                displayName = cleanName,
                                accentHex = accentHex,
                                visorHex = visorHex ?: agent.visorHex,
                                description = cleanDesc,
                                buddyShape = buddyShape ?: agent.buddyShape,
                            )
                        } else {
                            agent
                        }
                    }
                    val updatedGroups = st.groups.map { group ->
                        if (group.memberIds.any { it.equals(profileId, ignoreCase = true) } ||
                            group.memberStatuses.any { it.agentId.equals(profileId, ignoreCase = true) }
                        ) {
                            val memberStatuses = recomputeGroupMemberStatuses(
                                memberIds = group.memberIds,
                                existingStatuses = group.memberStatuses,
                                agents = updatedAgents,
                            )
                            group.copy(
                                memberNames = memberStatuses.map { it.displayName },
                                memberStatuses = memberStatuses,
                            )
                        } else {
                            group
                        }
                    }
                    val updatedSessions = st.sessions.mapValues { (sKey, existing) ->
                        when {
                            sKey == agentKey || (existing.kind == HomeItemKind.AGENT && existing.agentProfileId == profileId) -> {
                                existing.copy(title = cleanName).also {
                                    updatedSessionsToPersist += sKey to it
                                }
                            }
                            existing.kind == HomeItemKind.GROUP -> {
                                val matchingGroup = updatedGroups.firstOrNull { it.id == existing.groupId }
                                val existingIds = existing.groupMembers.map { it.agentId }.ifEmpty {
                                    matchingGroup?.memberIds.orEmpty()
                                }
                                val touchesMember = existingIds.any { it.equals(profileId, ignoreCase = true) } ||
                                    existing.messages.any { it.senderId.equals(profileId, ignoreCase = true) }
                                if (touchesMember) {
                                    val memberStatuses = recomputeGroupMemberStatuses(
                                        memberIds = existingIds,
                                        existingStatuses = existing.groupMembers.ifEmpty { matchingGroup?.memberStatuses.orEmpty() },
                                        agents = updatedAgents,
                                    )
                                    val updatedMsgs = existing.messages.map { msg ->
                                        if (msg.senderId.equals(profileId, ignoreCase = true)) {
                                            msg.copy(senderName = cleanName, senderAccentHex = accentHex)
                                        } else {
                                            msg
                                        }
                                    }
                                    existing.copy(
                                        groupMembers = memberStatuses,
                                        messages = updatedMsgs,
                                    ).also {
                                        updatedSessionsToPersist += sKey to it
                                    }
                                } else {
                                    existing
                                }
                            }
                            else -> existing
                        }
                    }
                    val updatedProjects = st.projects.map { proj ->
                        if (proj.agentProfileId.equals(profileId, ignoreCase = true)) {
                            proj.copy(accentHex = accentHex)
                        } else {
                            proj
                        }
                    }
                    val updatedDetails = st.profileDetails[profileId]?.let { det ->
                        st.profileDetails + (
                            profileId to det.copy(
                                description = cleanDesc,
                                soul = soul ?: det.soul,
                            )
                        )
                    } ?: st.profileDetails
                    val updatedShapes = if (buddyShape != null) {
                        st.settings.agentBuddyShapes + (profileId to buddyShape)
                    } else {
                        st.settings.agentBuddyShapes
                    }
                    val updatedVisors = if (visorHex != null) {
                        st.settings.agentBuddyVisors + (profileId to visorHex)
                    } else {
                        st.settings.agentBuddyVisors
                    }
                    st.copy(
                        settings = st.settings.copy(
                            agentBuddyShapes = updatedShapes,
                            agentBuddyVisors = updatedVisors,
                        ),
                        agents = updatedAgents,
                        groups = updatedGroups,
                        projects = updatedProjects,
                        sessions = updatedSessions,
                        profileDetails = updatedDetails,
                        isSavingProfile = false,
                        profileSaveCounter = st.profileSaveCounter + 1,
                    )
                }
                if (_state.value.settings.defaultTalkAgentId == profileId) {
                    runCatching { prefs.setDefaultTalkAgent(profileId, cleanName) }
                }
                runCatching { DoomieTalkWidget.refreshAll(context) }
                runCatching {
                    localCache.replaceCatalog(
                        _state.value.agents,
                        _state.value.groups,
                        _state.value.projects,
                    )
                }
                updatedSessionsToPersist.forEach { (sKey, session) ->
                    runCatching { localCache.saveSession(sKey, session) }
                }
                refreshCatalogInternal(notifyOnDetectedUpdates = false)
                showToast("Saved $cleanName")
            }.onFailure { err ->
                _state.update { it.copy(isSavingProfile = false) }
                showToast(UserErrorMapper.map(err, context).message)
            }
        }
    }

    fun updateAgentAvatar(
        profileId: String,
        dataUrl: String? = null,
        clear: Boolean = false,
    ) {
        scope.launch(ioDispatcher) {
            _state.update { it.copy(isSavingProfile = true) }
            runCatching {
                gateway.setProfileAvatar(name = profileId, dataUrl = dataUrl, clear = clear)
            }.onSuccess {
                _state.update { st ->
                    val updatedAgents = st.agents.map { agent ->
                        if (agent.id == profileId) {
                            agent.copy(
                                hasAvatar = !clear && !dataUrl.isNullOrBlank(),
                                avatarDataUrl = if (clear) null else dataUrl,
                            )
                        } else {
                            agent
                        }
                    }
                    st.copy(
                        agents = updatedAgents,
                        isSavingProfile = false,
                        profileSaveCounter = st.profileSaveCounter + 1,
                    )
                }
                runCatching { DoomieTalkWidget.refreshAll(context) }
                runCatching {
                    localCache.replaceCatalog(
                        _state.value.agents,
                        _state.value.groups,
                        _state.value.projects,
                    )
                }
                refreshCatalogInternal(notifyOnDetectedUpdates = false)
                showToast(if (clear) "Reset to buddy icon" else "Updated avatar")
            }.onFailure { err ->
                _state.update { it.copy(isSavingProfile = false) }
                showToast(UserErrorMapper.map(err, context).message)
            }
        }
    }

    fun createAgentProfile(
        name: String,
        description: String? = null,
        soul: String? = null,
        buddyShape: BuddyShape? = null,
        accentHex: Long? = null,
        visorHex: Long? = null,
    ) {
        val slug = name.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9_-]+"), "-")
            .trim('-', '_')
            .take(40)
        if (slug.isEmpty()) {
            showToast("Enter a valid agent name")
            return
        }
        scope.launch(ioDispatcher) {
            _state.update { it.copy(isSavingProfile = true) }
            if (buddyShape != null) {
                runCatching { prefs.saveAgentBuddyShape(slug, buddyShape) }
            }
            if (visorHex != null) {
                runCatching { prefs.saveAgentBuddyVisor(slug, visorHex) }
            }
            runCatching {
                gateway.createProfile(
                    name = slug,
                    description = description?.trim()?.takeIf { it.isNotEmpty() },
                    soul = soul?.trim()?.takeIf { it.isNotEmpty() },
                )
                val trimmedDisplay = name.trim()
                val needsConfigure = !trimmedDisplay.equals(slug, ignoreCase = true) ||
                    buddyShape != null ||
                    accentHex != null ||
                    visorHex != null
                if (needsConfigure) {
                    runCatching {
                        gateway.configureProfile(
                            name = slug,
                            displayName = trimmedDisplay,
                            accentHex = accentHex,
                            buddyShape = buddyShape,
                            visorHex = visorHex,
                        )
                    }
                }
            }.onSuccess {
                _state.update { st ->
                    val updatedVisors = if (visorHex != null) {
                        st.settings.agentBuddyVisors + (slug to visorHex)
                    } else {
                        st.settings.agentBuddyVisors
                    }
                    val optimistic = if (st.agents.none { it.id == slug }) {
                        st.agents + AgentProfile(
                            id = slug,
                            displayName = name.trim().ifBlank { slug },
                            accentHex = accentHex ?: 0xFF60A5FA,
                            visorHex = visorHex ?: dev.hermes.android.core.model.DEFAULT_BUDDY_VISOR_HEX,
                            buddyShape = buddyShape ?: BuddyShape.defaultFor(slug),
                            description = description?.trim().orEmpty(),
                        )
                    } else {
                        st.agents
                    }
                    st.copy(
                        settings = st.settings.copy(agentBuddyVisors = updatedVisors),
                        agents = optimistic,
                        isSavingProfile = false,
                        profileSaveCounter = st.profileSaveCounter + 1,
                    )
                }
                refreshCatalogInternal(notifyOnDetectedUpdates = false)
                runCatching { DoomieTalkWidget.refreshAll(context) }
                showToast("Created $name")
            }.onFailure { err ->
                _state.update { it.copy(isSavingProfile = false) }
                showToast(UserErrorMapper.map(err, context).message)
            }
        }
    }

    private fun isValidPushRelayUrl(url: String): Boolean {
        if (url.isBlank() || url.any { it.isWhitespace() } || url.contains('?') || url.contains('#')) {
            return false
        }
        val lower = url.lowercase()
        return lower.startsWith("https://") ||
            lower.startsWith("http://localhost") ||
            lower.startsWith("http://127.0.0.1") ||
            lower.startsWith("http://[::1]")
    }

    fun setCapabilityEnabled(kind: PhoneCapabilityKind, enabled: Boolean) {
        scope.launch(ioDispatcher) {
            prefs.setCapabilityEnabled(kind, enabled)
            runCatching { capabilitiesBridge.syncEnabledCapabilities() }
        }
    }

    fun checkForUpdates(force: Boolean = true) {
        scope.launch(ioDispatcher) {
            checkForUpdatesInternal(force = force)
        }
    }

    private suspend fun checkForUpdatesInternal(force: Boolean) {
        val currentSettings = _state.value.settings
        val now = nowMillis()
        if (!force && currentSettings.lastUpdateCheckAtMillis > 0L) {
            val elapsed = now - currentSettings.lastUpdateCheckAtMillis
            if (elapsed in 0 until UPDATE_CHECK_THROTTLE_MS) {
                return
            }
        }

        _state.update { it.copy(updateStatusMessage = "Checking GitHub Releases...") }
        val result = updater.checkLatestRelease(
            currentVersionName = BuildConfig.VERSION_NAME,
            previousEtag = if (force) null else currentSettings.lastReleaseEtag,
            previewChannel = BuildConfig.IS_PREVIEW_BUILD,
        )
        prefs.saveLastUpdateCheckAt(now)

        when (result) {
            is UpdateCheckResult.UpdateAvailable -> {
                prefs.saveReleaseEtag(result.release.etag)
                _state.update {
                    it.copy(
                        availableUpdate = result.release,
                        updateStatusMessage = "Update ${result.release.versionTag} is ready",
                    )
                }
            }

            is UpdateCheckResult.UpToDate -> {
                prefs.saveReleaseEtag(result.etag)
                _state.update {
                    it.copy(
                        availableUpdate = null,
                        updateStatusMessage = "Up to date (v${BuildConfig.VERSION_NAME})",
                    )
                }
            }

            is UpdateCheckResult.NotModified -> {
                _state.update {
                    it.copy(updateStatusMessage = "Up to date (cached v${BuildConfig.VERSION_NAME})")
                }
            }

            is UpdateCheckResult.Failed -> {
                _state.update {
                    it.copy(updateStatusMessage = "Update check unavailable: ${result.message}")
                }
            }
        }
    }

    fun downloadUpdate(release: ReleaseInfo) {
        updateDownloadJob?.cancel()
        updateDownloadJob = scope.launch(ioDispatcher) {
            _state.update { it.copy(updateDownloadState = UpdateDownloadState.Downloading(0f)) }
            val updatesDir = java.io.File(context.cacheDir, "updates")
            try {
                val result = updater.downloadAndVerify(
                    release = release,
                    updatesDir = updatesDir,
                    onProgress = { pct ->
                        _state.update { it.copy(updateDownloadState = UpdateDownloadState.Downloading(pct)) }
                    },
                    onVerifying = {
                        _state.update { it.copy(updateDownloadState = UpdateDownloadState.VerifyingChecksum) }
                    },
                )
                result.onSuccess { (file, sha) ->
                    _state.update {
                        it.copy(
                            updateDownloadState = UpdateDownloadState.ReadyToInstall(
                                apkPath = file.absolutePath,
                                verifiedSha256 = sha,
                            ),
                        )
                    }
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    _state.update {
                        it.copy(
                            updateDownloadState = UpdateDownloadState.Failed(
                                err.message ?: "Download or verification failed",
                            ),
                        )
                    }
                }
            } catch (_: CancellationException) {
                _state.update { it.copy(updateDownloadState = UpdateDownloadState.Idle) }
            }
        }
    }

    fun cancelUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        _state.update { it.copy(updateDownloadState = UpdateDownloadState.Idle) }
    }

    fun fetchPreviewReleaseForInstall(onReady: () -> Unit = {}) {
        if (_state.value.isCheckingPreviewRelease) return
        _state.update {
            it.copy(
                isCheckingPreviewRelease = true,
                previewInstallError = null,
            )
        }
        scope.launch(ioDispatcher) {
            when (val result = updater.fetchLatestPreviewRelease(BuildConfig.VERSION_NAME)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _state.update {
                        it.copy(
                            previewInstallRelease = result.release,
                            isCheckingPreviewRelease = false,
                            previewInstallError = null,
                        )
                    }
                    withContext(Dispatchers.Main) { onReady() }
                }
                is UpdateCheckResult.Failed -> {
                    _state.update {
                        it.copy(
                            isCheckingPreviewRelease = false,
                            previewInstallError = result.message,
                        )
                    }
                }
                else -> {
                    _state.update {
                        it.copy(
                            isCheckingPreviewRelease = false,
                            previewInstallError = "No Doomie Preview release is published yet.",
                        )
                    }
                }
            }
        }
    }

    fun clearPreviewInstallRelease() {
        _state.update {
            it.copy(
                previewInstallRelease = null,
                previewInstallError = null,
            )
        }
    }

    fun resetUpdateDownloadState() {
        cancelUpdateDownload()
    }

    fun clearToast() {
        _state.update { it.copy(toastMessage = null) }
    }

    private fun showToast(message: String) {
        _state.update { it.copy(toastMessage = message) }
    }

    // -------------------------------------------------------------------------
    // Gateway Event Handling
    // -------------------------------------------------------------------------

    private fun handleGatewayEvent(event: HermesGatewayEvent) {
        when (event) {
            is HermesGatewayEvent.GatewayReady -> Unit

            is HermesGatewayEvent.MessageStart -> {
                var resolvedMsgId: String? = null
                updateSessionById(event.sessionId, persist = false) { session ->
                    val existingStreaming = session.messages.lastOrNull {
                        it.author == MessageAuthor.AGENT && it.isStreaming
                    }
                    val nextMsgs = if (existingStreaming != null) {
                        resolvedMsgId = existingStreaming.id
                        session.messages
                    } else {
                        val newId = "live-${nowMillis()}"
                        resolvedMsgId = newId
                        session.messages + ChatMessage(
                            id = newId,
                            author = MessageAuthor.AGENT,
                            senderName = session.title,
                            text = "",
                            timestampLabel = dev.hermes.android.core.model.TimestampFormat.formatClockTime(nowMillis()),
                            isStreaming = true,
                        )
                    }
                    session.copy(
                        messages = nextMsgs,
                        isStreaming = true,
                        activeMood = BuddyMood.THINKING,
                        activeToolLabel = null,
                        lastSeq = maxSeq(session.lastSeq, event.seq),
                    )
                }
                resolvedMsgId?.let { msgId ->
                    synchronized(streamLock) {
                        val existing = activeStreamBuffers[event.sessionId]
                        if (existing == null || existing.messageId != msgId) {
                            existing?.uiFlushJob?.cancel()
                            existing?.stateSyncJob?.cancel()
                            val buf = ActiveStreamBuffer(
                                sessionId = event.sessionId,
                                messageId = msgId,
                                lastSeq = event.seq,
                                mood = BuddyMood.THINKING,
                            )
                            activeStreamBuffers[event.sessionId] = buf
                            emitLiveStreamSnapshotLocked(buf)
                        } else {
                            val evtSeq = event.seq
                            if (evtSeq != null && (existing.lastSeq == null || evtSeq > existing.lastSeq!!)) {
                                existing.lastSeq = evtSeq
                            }
                            emitLiveStreamSnapshotLocked(existing)
                        }
                    }
                }
            }

            is HermesGatewayEvent.ReasoningDelta -> {
                if (event.delta.isEmpty()) return
                val sessionSnapshot = _state.value.sessions.values.firstOrNull { it.id == event.sessionId } ?: return
                val existingStreaming = sessionSnapshot.messages.lastOrNull {
                    it.author == MessageAuthor.AGENT && it.isStreaming
                }
                val msgId = existingStreaming?.id ?: run {
                    var createdId = "live-${nowMillis()}"
                    updateSessionById(event.sessionId, persist = false) { session ->
                        val curStreaming = session.messages.lastOrNull {
                            it.author == MessageAuthor.AGENT && it.isStreaming
                        }
                        val nextMsgs = if (curStreaming != null) {
                            createdId = curStreaming.id
                            session.messages
                        } else {
                            session.messages + ChatMessage(
                                id = createdId,
                                author = MessageAuthor.AGENT,
                                senderName = session.title,
                                text = "",
                                timestampLabel = dev.hermes.android.core.model.TimestampFormat.formatClockTime(nowMillis()),
                                isStreaming = true,
                            )
                        }
                        session.copy(
                            messages = nextMsgs,
                            activeMood = if (session.activeMood == BuddyMood.SPEAKING) BuddyMood.SPEAKING else BuddyMood.THINKING,
                            isStreaming = true,
                            lastSeq = maxSeq(session.lastSeq, event.seq),
                        )
                    }
                    createdId
                }
                synchronized(streamLock) {
                    val buf = getOrCreateStreamBufferLocked(
                        sessionId = event.sessionId,
                        messageId = msgId,
                        seedText = existingStreaming?.text.orEmpty(),
                        seedThinking = sessionSnapshot.activeThinkingText,
                        seedToolLabel = sessionSnapshot.activeToolLabel,
                    )
                    buf.thinkingBuilder.append(event.delta)
                    val evtSeq = event.seq
                    if (evtSeq != null && (buf.lastSeq == null || evtSeq > buf.lastSeq!!)) {
                        buf.lastSeq = evtSeq
                    }
                    if (!buf.hasVisibleText) {
                        buf.mood = BuddyMood.THINKING
                    }
                    buf.hasDirtyUi = true
                    buf.hasDirtyState = true
                    scheduleCoalescedUiFlushLocked(buf)
                    scheduleDebouncedStateSyncLocked(buf)
                }
            }

            is HermesGatewayEvent.MessageDelta -> {
                if (event.sessionId == activeVoiceSpeakSessionId && !_state.value.isVoiceMuted) {
                    scope.launch(ttsDispatcher) {
                        runCatching { voiceEngine.streamTtsText(event.delta) }
                    }
                }
                if (event.delta.isEmpty()) return
                val sessionSnapshot = _state.value.sessions.values.firstOrNull { it.id == event.sessionId } ?: return
                val existingStreaming = sessionSnapshot.messages.lastOrNull {
                    it.author == MessageAuthor.AGENT && it.isStreaming
                }
                val hasRunningTool = existingStreaming?.toolSteps?.any { it.isRunning } == true
                val streamLive = _state.value.settings.streamRepliesLive
                val monoNow = monotonicNowMs()

                var needsFirstHandoffStateSync = false
                var needsPlaceholderCreation = existingStreaming == null
                var handoffMsgId = existingStreaming?.id ?: "live-${nowMillis()}"
                var handoffText = ""
                var handoffThinking = ""
                var handoffSeq = event.seq

                synchronized(streamLock) {
                    val buf = getOrCreateStreamBufferLocked(
                        sessionId = event.sessionId,
                        messageId = handoffMsgId,
                        seedText = existingStreaming?.text.orEmpty(),
                        seedThinking = sessionSnapshot.activeThinkingText,
                        seedToolLabel = sessionSnapshot.activeToolLabel,
                    )
                    handoffMsgId = buf.messageId
                    buf.textBuilder.append(event.delta)
                    val evtSeq = event.seq
                    if (evtSeq != null && (buf.lastSeq == null || evtSeq > buf.lastSeq!!)) {
                        buf.lastSeq = evtSeq
                    }
                    if (!buf.hasVisibleText && event.delta.any { !it.isWhitespace() }) {
                        buf.hasVisibleText = true
                    }
                    if (buf.hasVisibleText) {
                        buf.mood = BuddyMood.SPEAKING
                        if (!hasRunningTool) {
                            buf.activeToolLabel = null
                        }
                    }

                    if (buf.hasVisibleText && !buf.hasHandedOffTextToUi) {
                        // First visible text delta: hand off from 3-dot Thinking… to response text IMMEDIATELY (0ms)!
                        buf.hasHandedOffTextToUi = true
                        buf.hasDirtyUi = false
                        buf.hasDirtyState = false
                        buf.lastUiEmitMonoMs = monoNow
                        buf.lastStateSyncMonoMs = monoNow
                        buf.uiFlushJob?.cancel()
                        buf.uiFlushJob = null
                        buf.stateSyncJob?.cancel()
                        buf.stateSyncJob = null
                        handoffText = buf.textBuilder.toString()
                        handoffThinking = buf.thinkingBuilder.toString()
                        handoffSeq = buf.lastSeq
                        needsFirstHandoffStateSync = true
                        needsPlaceholderCreation = false
                        emitLiveStreamSnapshotLocked(buf)
                    } else {
                        buf.hasDirtyState = true
                        if (streamLive) {
                            buf.hasDirtyUi = true
                            scheduleCoalescedUiFlushLocked(buf)
                        }
                        scheduleDebouncedStateSyncLocked(buf)
                    }
                }

                if (needsFirstHandoffStateSync) {
                    updateSessionById(event.sessionId, persist = false) { session ->
                        val hasPendingSteer = session.messages.any { it.isSteer && it.isPendingSend }
                        val baseMsgs = if (hasPendingSteer) {
                            session.messages.map { m ->
                                if (m.isSteer && m.isPendingSend) m.copy(isPendingSend = false) else m
                            }
                        } else {
                            session.messages
                        }
                        val streamingIdx = baseMsgs.indexOfLast {
                            it.author == MessageAuthor.AGENT && it.isStreaming
                        }
                        val updatedMsgs = if (streamingIdx >= 0) {
                            baseMsgs.mapIndexed { idx, m ->
                                if (idx == streamingIdx) {
                                    val resolvedText = if (handoffText.length >= m.text.length) handoffText else m.text
                                    m.copy(text = resolvedText)
                                } else {
                                    m
                                }
                            }
                        } else {
                            baseMsgs + ChatMessage(
                                id = handoffMsgId,
                                author = MessageAuthor.AGENT,
                                senderName = session.title,
                                text = handoffText,
                                timestampLabel = dev.hermes.android.core.model.TimestampFormat.formatClockTime(nowMillis()),
                                isStreaming = true,
                            )
                        }
                        val stillRunningTool = updatedMsgs.lastOrNull { it.author == MessageAuthor.AGENT && it.isStreaming }
                            ?.toolSteps?.any { it.isRunning } == true
                        session.copy(
                            messages = updatedMsgs,
                            isStreaming = true,
                            activeMood = BuddyMood.SPEAKING,
                            activeThinkingText = handoffThinking.ifEmpty { session.activeThinkingText },
                            activeToolLabel = if (stillRunningTool) session.activeToolLabel else null,
                            lastSeq = maxSeq(session.lastSeq, handoffSeq),
                        )
                    }
                } else if (needsPlaceholderCreation) {
                    updateSessionById(event.sessionId, persist = false) { session ->
                        val hasStreaming = session.messages.any { it.author == MessageAuthor.AGENT && it.isStreaming }
                        if (hasStreaming) {
                            session
                        } else {
                            session.copy(
                                messages = session.messages + ChatMessage(
                                    id = handoffMsgId,
                                    author = MessageAuthor.AGENT,
                                    senderName = session.title,
                                    text = "",
                                    timestampLabel = dev.hermes.android.core.model.TimestampFormat.formatClockTime(nowMillis()),
                                    isStreaming = true,
                                ),
                                isStreaming = true,
                                activeMood = BuddyMood.THINKING,
                                lastSeq = maxSeq(session.lastSeq, event.seq),
                            )
                        }
                    }
                }
            }

            is HermesGatewayEvent.MessageInterim -> {
                var interimMsgId: String? = null
                var interimCombinedText = event.text
                updateSessionById(event.sessionId, persist = false) { session ->
                    val bufferedText = synchronized(streamLock) {
                        activeStreamBuffers[event.sessionId]?.textBuilder?.toString()
                    }.orEmpty()
                    val last = session.messages.lastOrNull()
                    val updatedMsgs = if (last != null && last.author == MessageAuthor.AGENT && last.isStreaming) {
                        interimMsgId = last.id
                        val existingText = if (bufferedText.length >= last.text.length) bufferedText else last.text
                        val combined = if (existingText.isBlank()) event.text else "$existingText\n${event.text}"
                        interimCombinedText = combined
                        session.messages.dropLast(1) + last.copy(text = combined)
                    } else {
                        val newId = "interim-${nowMillis()}"
                        interimMsgId = newId
                        interimCombinedText = event.text
                        session.messages + ChatMessage(
                            id = newId,
                            author = MessageAuthor.AGENT,
                            senderName = session.title,
                            text = event.text,
                            timestampLabel = dev.hermes.android.core.model.TimestampFormat.formatClockTime(nowMillis()),
                            isStreaming = true,
                        )
                    }
                    session.copy(
                        messages = updatedMsgs,
                        isStreaming = true,
                        activeMood = BuddyMood.SPEAKING,
                        lastSeq = maxSeq(session.lastSeq, event.seq),
                    )
                }
                interimMsgId?.let { msgId ->
                    synchronized(streamLock) {
                        val buf = getOrCreateStreamBufferLocked(
                            sessionId = event.sessionId,
                            messageId = msgId,
                            seedText = interimCombinedText,
                            seedThinking = "",
                            seedToolLabel = null,
                        )
                        buf.textBuilder.setLength(0)
                        buf.textBuilder.append(interimCombinedText)
                        buf.hasVisibleText = interimCombinedText.isNotBlank()
                        buf.hasHandedOffTextToUi = buf.hasVisibleText
                        buf.mood = BuddyMood.SPEAKING
                        buf.hasDirtyUi = false
                        buf.hasDirtyState = false
                        emitLiveStreamSnapshotLocked(buf)
                    }
                }
            }

            is HermesGatewayEvent.MessageComplete -> {
                if (event.sessionId == activeVoiceSpeakSessionId) {
                    activeVoiceSpeakSessionId = null
                    scope.launch(ttsDispatcher) {
                        runCatching { voiceEngine.finishTtsText() }
                    }
                }
                val drained = clearStreamBuffer(event.sessionId)
                var finalPreviewText = event.text
                var completedTargetId: String? = null
                var completedSessionKey: String? = null
                var completedFinalMessage: ChatMessage? = null
                updateSessionById(event.sessionId, persist = true) { session ->
                    completedTargetId = session.targetId
                    val errorSuffix = event.error?.takeIf { it.isNotBlank() }
                    val lastStreamingIdx = session.messages.indexOfLast {
                        it.author == MessageAuthor.AGENT && it.isStreaming
                    }
                    val bufferedText = drained?.text.orEmpty()
                    val bufferedThinking = drained?.thinkingText.orEmpty()
                    val finalized = if (lastStreamingIdx >= 0) {
                        session.messages.mapIndexedNotNull { idx, msg ->
                            if (!msg.isStreaming) {
                                msg
                            } else if (idx != lastStreamingIdx) {
                                // Drop any stray duplicate streaming placeholder
                                null
                            } else {
                                val accumulatedText = if (bufferedText.length >= msg.text.length) bufferedText else msg.text
                                val resolvedText = event.text.ifBlank { accumulatedText }.let { base ->
                                    if (errorSuffix != null && base.isBlank()) "Error: $errorSuffix" else base
                                }
                                finalPreviewText = resolvedText
                                val resolvedThinking = bufferedThinking.takeIf { it.isNotBlank() }
                                    ?: session.activeThinkingText.takeIf { it.isNotBlank() }
                                    ?: event.reasoning?.takeIf { it.isNotBlank() }
                                    ?: msg.thinkingText
                                val settledTools = msg.toolSteps.map { it.copy(isRunning = false) }
                                if (resolvedText.isBlank() &&
                                    settledTools.isEmpty() &&
                                    msg.attachments.isEmpty() &&
                                    resolvedThinking.isNullOrBlank()
                                ) {
                                    // Never leave a blank zombie placeholder message on an empty complete event
                                    null
                                } else {
                                    val doneMsg = msg.copy(
                                        text = resolvedText,
                                        thinkingText = resolvedThinking,
                                        toolSteps = settledTools,
                                        isStreaming = false,
                                        seq = event.seq ?: drained?.lastSeq ?: msg.seq,
                                        usage = event.usage ?: msg.usage,
                                    )
                                    completedFinalMessage = doneMsg
                                    doneMsg
                                }
                            }
                        }
                    } else {
                        val fallbackText = event.text.ifBlank { bufferedText }
                        if (fallbackText.isNotBlank() || errorSuffix != null) {
                            val resolvedText = fallbackText.ifBlank { "Error: $errorSuffix" }
                            finalPreviewText = resolvedText
                            val resolvedThinking = bufferedThinking.takeIf { it.isNotBlank() }
                                ?: session.activeThinkingText.takeIf { it.isNotBlank() }
                                ?: event.reasoning?.takeIf { it.isNotBlank() }
                            val doneMsg = ChatMessage(
                                id = drained?.messageId ?: "done-${nowMillis()}",
                                author = MessageAuthor.AGENT,
                                senderName = session.title,
                                text = resolvedText,
                                timestampLabel = dev.hermes.android.core.model.TimestampFormat.formatClockTime(nowMillis()),
                                thinkingText = resolvedThinking,
                                isStreaming = false,
                                seq = event.seq ?: drained?.lastSeq ?: 0L,
                                usage = event.usage,
                            )
                            completedFinalMessage = doneMsg
                            session.messages + doneMsg
                        } else {
                            session.messages
                        }
                    }
                    val hasPendingSteer = finalized.any { it.isSteer && it.isPendingSend }
                    val settledFinalized = if (hasPendingSteer) {
                        finalized.map { m ->
                            if (m.isSteer && m.isPendingSend) m.copy(isPendingSend = false) else m
                        }
                    } else {
                        finalized
                    }
                    session.copy(
                        messages = settledFinalized,
                        isStreaming = false,
                        activeMood = if (errorSuffix != null || isIntentionalSilenceText(finalPreviewText)) {
                            BuddyMood.IDLE
                        } else {
                            BuddyMood.HAPPY
                        },
                        activeThinkingText = "",
                        activeToolLabel = null,
                        lastSeq = maxSeq(session.lastSeq, event.seq ?: drained?.lastSeq),
                    )
                }
                completedTargetId?.let { targetId ->
                    val completedEntry = _state.value.sessions.entries
                        .firstOrNull { it.value.id == event.sessionId }
                    completedSessionKey = completedEntry?.key
                    val precedingUserMsg = completedEntry?.value?.messages
                        ?.dropLast(if (completedFinalMessage != null) 1 else 0)
                        ?.lastOrNull { it.author == MessageAuthor.USER }
                    val isSilentReplyText = isIntentionalSilenceText(finalPreviewText)
                    val mentionsUser = !isSilentReplyText && dev.hermes.android.core.model.UserMentionMatcher.containsUserMention(finalPreviewText)
                    val suppressNoiseAlert = isSilentReplyText ||
                        (isInterAgentTriggerText(precedingUserMsg?.text.orEmpty()) && !mentionsUser)
                    val shouldCelebrateHappy = event.error.isNullOrBlank() &&
                        !suppressNoiseAlert &&
                        finalPreviewText.isNotBlank()
                    val isViewingChat = appInForeground.get() && activeChatSessionKey == completedSessionKey
                    val msgSig = completedFinalMessage?.let { buildMessageSignature(event.sessionId, it) }
                    if (msgSig != null) {
                        recordNotifiedSignature(targetId, msgSig)
                    }
                    _state.update { st ->
                        val nextSessions = if (!shouldCelebrateHappy && completedSessionKey != null) {
                            val sess = st.sessions[completedSessionKey!!]
                            if (sess != null && sess.activeMood == BuddyMood.HAPPY) {
                                st.sessions + (completedSessionKey!! to sess.copy(activeMood = BuddyMood.IDLE))
                            } else {
                                st.sessions
                            }
                        } else {
                            st.sessions
                        }
                        st.copy(
                            sessions = nextSessions,
                            agents = st.agents.map { ag ->
                                if (ag.id == targetId) {
                                    ag.copy(
                                        mood = if (shouldCelebrateHappy) BuddyMood.HAPPY else BuddyMood.IDLE,
                                        lastPreview = when {
                                            suppressNoiseAlert -> ag.lastPreview
                                            finalPreviewText.isNotBlank() -> finalPreviewText
                                            else -> ag.lastPreview
                                        },
                                        lastUpdatedLabel = if (suppressNoiseAlert) {
                                            ag.lastUpdatedLabel
                                        } else {
                                            dev.hermes.android.core.model.TimestampFormat.formatClockTime(nowMillis())
                                        },
                                        lastActiveIso = if (suppressNoiseAlert) {
                                            ag.lastActiveIso
                                        } else {
                                            java.time.Instant.ofEpochMilli(nowMillis()).toString()
                                        },
                                        unreadCount = if (!isViewingChat && !suppressNoiseAlert && finalPreviewText.isNotBlank()) ag.unreadCount + 1 else ag.unreadCount,
                                    )
                                } else {
                                    ag
                                }
                            },
                        )
                    }
                    if (shouldCelebrateHappy) {
                        scheduleHappyMoodDecay(completedSessionKey, targetId)
                    }
                    persistCatalogAsync()
                    syncBackgroundServiceState()
                    if (finalPreviewText.isNotBlank() && !suppressNoiseAlert) {
                        val agentName = _state.value.agents.firstOrNull { it.id == targetId }?.displayName ?: "Doomie"
                        notifyIfBackground(
                            ParsedPushNotification(
                                type = "reply",
                                title = agentName,
                                body = finalPreviewText.take(280),
                                sessionId = event.sessionId,
                                agentId = targetId,
                            ),
                        )
                    }
                    completedSessionKey?.let { key ->
                        drainNextQueuedFollowUpIfIdle(key)
                    }
                }
            }

            is HermesGatewayEvent.ToolStart -> {
                var toolMsgId: String? = null
                val toolLabel = "${event.name}: ${event.preview}".trimEnd(':', ' ')
                updateSessionById(event.sessionId, persist = false) { session ->
                    val newStep = ToolStep(
                        id = event.toolId,
                        name = event.name,
                        preview = event.preview,
                        isRunning = true,
                    )
                    val updatedMsgs = updateOrCreateStreamingMessage(session) { msg ->
                        toolMsgId = msg.id
                        val existingIdx = msg.toolSteps.indexOfFirst { it.id == event.toolId }
                        val nextSteps = if (existingIdx >= 0) {
                            msg.toolSteps.toMutableList().apply { set(existingIdx, newStep) }
                        } else {
                            msg.toolSteps + newStep
                        }
                        msg.copy(toolSteps = nextSteps)
                    }
                    session.copy(
                        messages = updatedMsgs,
                        isStreaming = true,
                        activeMood = BuddyMood.USING_TOOL,
                        activeToolLabel = toolLabel,
                        lastSeq = maxSeq(session.lastSeq, event.seq),
                    )
                }
                toolMsgId?.let { syncStreamBufferToolOverlay(event.sessionId, it, BuddyMood.USING_TOOL, toolLabel) }
            }

            is HermesGatewayEvent.ToolProgress -> {
                var toolMsgId: String? = null
                var resolvedToolLabel: String? = null
                updateSessionById(event.sessionId, persist = false) { session ->
                    val updatedMsgs = updateOrCreateStreamingMessage(session) { msg ->
                        toolMsgId = msg.id
                        msg.copy(
                            toolSteps = msg.toolSteps.map { step ->
                                if (step.id == event.toolId) {
                                    step.copy(summary = event.progressText)
                                } else {
                                    step
                                }
                            },
                        )
                    }
                    resolvedToolLabel = event.progressText.ifBlank { session.activeToolLabel }
                    session.copy(
                        messages = updatedMsgs,
                        activeMood = BuddyMood.USING_TOOL,
                        activeToolLabel = resolvedToolLabel,
                        lastSeq = maxSeq(session.lastSeq, event.seq),
                    )
                }
                toolMsgId?.let { syncStreamBufferToolOverlay(event.sessionId, it, BuddyMood.USING_TOOL, resolvedToolLabel) }
            }

            is HermesGatewayEvent.ToolComplete -> {
                var toolMsgId: String? = null
                var nextMoodAfterTool = BuddyMood.THINKING
                var nextToolLabel: String? = null
                updateSessionById(event.sessionId, persist = false) { session ->
                    val updatedMsgs = updateOrCreateStreamingMessage(session) { msg ->
                        toolMsgId = msg.id
                        msg.copy(
                            toolSteps = msg.toolSteps.map { step ->
                                if (step.id == event.toolId) {
                                    step.copy(
                                        isRunning = false,
                                        summary = event.summary.ifBlank { step.summary },
                                        durationSeconds = event.durationSeconds,
                                        inlineDiff = event.inlineDiff ?: step.inlineDiff,
                                        imagePath = event.imagePath ?: step.imagePath,
                                    )
                                } else {
                                    step
                                }
                            },
                        )
                    }
                    val streamingMsg = updatedMsgs.lastOrNull { it.author == MessageAuthor.AGENT && it.isStreaming }
                    val stillRunning = streamingMsg?.toolSteps?.any { it.isRunning } == true
                    val hasBufferedOrMsgText = streamingMsg?.text?.isNotBlank() == true ||
                        synchronized(streamLock) { activeStreamBuffers[event.sessionId]?.hasVisibleText == true }
                    nextToolLabel = if (stillRunning) session.activeToolLabel else null
                    nextMoodAfterTool = when {
                        stillRunning -> BuddyMood.USING_TOOL
                        hasBufferedOrMsgText -> BuddyMood.SPEAKING
                        else -> BuddyMood.THINKING
                    }
                    session.copy(
                        messages = updatedMsgs,
                        activeMood = nextMoodAfterTool,
                        activeToolLabel = nextToolLabel,
                        lastSeq = maxSeq(session.lastSeq, event.seq),
                    )
                }
                toolMsgId?.let { syncStreamBufferToolOverlay(event.sessionId, it, nextMoodAfterTool, nextToolLabel) }
            }

            is HermesGatewayEvent.ToolOutputRisk -> {
                updateSessionById(event.sessionId, persist = false) { session ->
                    val updatedMsgs = updateOrCreateStreamingMessage(session) { msg ->
                        msg.copy(
                            toolSteps = msg.toolSteps.map { step ->
                                if (step.id == event.toolId) {
                                    step.copy(
                                        riskFlagged = true,
                                        summary = step.summary.ifBlank { event.reason },
                                    )
                                } else {
                                    step
                                }
                            },
                        )
                    }
                    session.copy(
                        messages = updatedMsgs,
                        lastSeq = maxSeq(session.lastSeq, event.seq),
                    )
                }
            }

            is HermesGatewayEvent.SubagentStart -> {
                val toolId = "sub-${event.subagentId}"
                updateSessionById(event.sessionId, persist = false) { session ->
                    val step = ToolStep(
                        id = toolId,
                        name = event.title.ifBlank { "Subagent ${event.subagentId}" },
                        preview = "Working in background",
                        isRunning = true,
                    )
                    val updatedMsgs = updateOrCreateStreamingMessage(session) { msg ->
                        msg.copy(toolSteps = msg.toolSteps.filterNot { it.id == toolId } + step)
                    }
                    session.copy(
                        messages = updatedMsgs,
                        activeMood = BuddyMood.USING_TOOL,
                        activeToolLabel = step.name,
                        lastSeq = maxSeq(session.lastSeq, event.seq),
                    )
                }
            }

            is HermesGatewayEvent.SubagentProgress -> {
                val toolId = "sub-${event.subagentId}"
                updateSessionById(event.sessionId, persist = false) { session ->
                    val updatedMsgs = updateOrCreateStreamingMessage(session) { msg ->
                        msg.copy(
                            toolSteps = msg.toolSteps.map {
                                if (it.id == toolId) it.copy(summary = event.message) else it
                            },
                        )
                    }
                    session.copy(
                        messages = updatedMsgs,
                        activeToolLabel = event.message.ifBlank { session.activeToolLabel },
                        lastSeq = maxSeq(session.lastSeq, event.seq),
                    )
                }
            }

            is HermesGatewayEvent.SubagentComplete -> {
                val toolId = "sub-${event.subagentId}"
                var toolMsgId: String? = null
                var nextMoodAfterSub = BuddyMood.THINKING
                var nextToolLabel: String? = null
                updateSessionById(event.sessionId, persist = false) { session ->
                    val updatedMsgs = updateOrCreateStreamingMessage(session) { msg ->
                        toolMsgId = msg.id
                        msg.copy(
                            toolSteps = msg.toolSteps.map {
                                if (it.id == toolId) it.copy(isRunning = false, summary = event.summary) else it
                            },
                        )
                    }
                    val streamingMsg = updatedMsgs.lastOrNull { it.author == MessageAuthor.AGENT && it.isStreaming }
                    val stillRunning = streamingMsg?.toolSteps?.any { it.isRunning } == true
                    val hasBufferedOrMsgText = streamingMsg?.text?.isNotBlank() == true ||
                        synchronized(streamLock) { activeStreamBuffers[event.sessionId]?.hasVisibleText == true }
                    nextToolLabel = if (stillRunning) session.activeToolLabel else null
                    nextMoodAfterSub = when {
                        stillRunning -> BuddyMood.USING_TOOL
                        hasBufferedOrMsgText -> BuddyMood.SPEAKING
                        else -> BuddyMood.THINKING
                    }
                    session.copy(
                        messages = updatedMsgs,
                        activeMood = nextMoodAfterSub,
                        activeToolLabel = nextToolLabel,
                        lastSeq = maxSeq(session.lastSeq, event.seq),
                    )
                }
                toolMsgId?.let { syncStreamBufferToolOverlay(event.sessionId, it, nextMoodAfterSub, nextToolLabel) }
            }

            is HermesGatewayEvent.ApprovalRequested -> {
                var persistedPair: Pair<String, ChatSession>? = null
                _state.update { st ->
                    val match = st.sessions.entries.firstOrNull { it.value.id == event.request.sessionId }
                        ?: st.sessions.entries.firstOrNull { entry ->
                            val gid = entry.value.groupId ?: return@firstOrNull false
                            pendingGroupApprovalsByRoom[gid]?.any { ap ->
                                (event.request.sessionId.isNotBlank() && ap.sessionId == event.request.sessionId) ||
                                    (event.request.requestId.isNotBlank() && ap.requestId == event.request.requestId)
                            } == true
                        }
                    val targetId = match?.value?.targetId ?: event.request.memberId
                    val nextSessions = if (match != null) {
                        val next = match.value.copy(
                            pendingApproval = event.request,
                            activeMood = BuddyMood.WAITING_APPROVAL,
                            lastSeq = maxSeq(match.value.lastSeq, event.seq),
                        )
                        persistedPair = match.key to next
                        st.sessions + (match.key to next)
                    } else {
                        st.sessions
                    }
                    val nextAgents = if (!targetId.isNullOrBlank()) {
                        st.agents.map { ag ->
                            if (ag.id == targetId) {
                                ag.copy(hasPendingApproval = true, mood = BuddyMood.WAITING_APPROVAL)
                            } else {
                                ag
                            }
                        }
                    } else {
                        st.agents
                    }
                    st.copy(agents = nextAgents, sessions = nextSessions)
                }
                persistedPair?.let { (key, session) -> persistSessionAsync(key, session) }
                persistCatalogAsync()
                val approvalAgent = _state.value.agents.firstOrNull {
                    it.id == (persistedPair?.second?.targetId ?: event.request.memberId)
                }
                notifyIfBackground(
                    ParsedPushNotification(
                        type = "approval",
                        title = "${approvalAgent?.displayName ?: "Doomie"} needs your OK",
                        body = event.request.description.ifBlank { event.request.command },
                        sessionId = event.request.sessionId,
                        agentId = approvalAgent?.id,
                        requestId = event.request.requestId,
                        rpcId = event.request.rpcId,
                        risk = event.request.risk,
                    ),
                )
            }

            is HermesGatewayEvent.ClarifyRequested -> {
                var persistedPair: Pair<String, ChatSession>? = null
                _state.update { st ->
                    val match = st.sessions.entries.firstOrNull { it.value.id == event.request.sessionId }
                        ?: st.sessions.entries.firstOrNull { entry ->
                            val gid = entry.value.groupId ?: return@firstOrNull false
                            pendingGroupApprovalsByRoom[gid]?.any { ap ->
                                (event.request.sessionId.isNotBlank() && ap.sessionId == event.request.sessionId) ||
                                    (event.request.requestId.isNotBlank() && ap.requestId == event.request.requestId)
                            } == true
                        }
                    val targetId = match?.value?.targetId
                    val nextSessions = if (match != null) {
                        val next = match.value.copy(
                            pendingClarify = event.request,
                            activeMood = BuddyMood.WAITING_APPROVAL,
                            lastSeq = maxSeq(match.value.lastSeq, event.seq),
                        )
                        persistedPair = match.key to next
                        st.sessions + (match.key to next)
                    } else {
                        st.sessions
                    }
                    val nextAgents = if (!targetId.isNullOrBlank()) {
                        st.agents.map { ag ->
                            if (ag.id == targetId) {
                                ag.copy(hasPendingApproval = true, mood = BuddyMood.WAITING_APPROVAL)
                            } else {
                                ag
                            }
                        }
                    } else {
                        st.agents
                    }
                    st.copy(agents = nextAgents, sessions = nextSessions)
                }
                persistedPair?.let { (key, session) -> persistSessionAsync(key, session) }
                persistCatalogAsync()
                val clarifyAgent = _state.value.agents.firstOrNull { it.id == persistedPair?.second?.targetId }
                notifyIfBackground(
                    ParsedPushNotification(
                        type = "clarify",
                        title = "${clarifyAgent?.displayName ?: "Doomie"} has a question",
                        body = event.request.questions.firstOrNull()?.prompt ?: "Tap to answer",
                        sessionId = event.request.sessionId,
                        agentId = clarifyAgent?.id,
                        requestId = event.request.requestId,
                        rpcId = event.request.rpcId,
                    ),
                )
            }

            is HermesGatewayEvent.SensitivePromptRequested -> {
                // NEVER persist pendingSensitivePrompt to Room
                updateSessionById(event.request.sessionId, persist = false) { session ->
                    session.copy(
                        pendingSensitivePrompt = event.request,
                        activeMood = BuddyMood.WAITING_APPROVAL,
                        lastSeq = maxSeq(session.lastSeq, event.seq),
                    )
                }
                notifyIfBackground(
                    ParsedPushNotification(
                        type = "secret",
                        title = event.request.title.ifBlank { "Input needed" },
                        body = "Tap to open Doomie and respond securely.",
                        sessionId = event.request.sessionId,
                        requestId = event.request.requestId,
                        rpcId = event.request.rpcId,
                    ),
                )
            }

            is HermesGatewayEvent.RequestCancelled -> {
                _state.update { st ->
                    var clearedTargetId: String? = null
                    val updated = st.sessions.mapValues { (key, s) ->
                        val matchesApproval = s.pendingApproval?.requestId == event.requestId
                        val matchesClarify = s.pendingClarify?.requestId == event.requestId
                        val matchesSensitive = s.pendingSensitivePrompt?.requestId == event.requestId
                        if (matchesApproval || matchesClarify || matchesSensitive) {
                            clearedTargetId = s.targetId
                            val cleared = s.copy(
                                pendingApproval = if (matchesApproval) null else s.pendingApproval,
                                pendingClarify = if (matchesClarify) null else s.pendingClarify,
                                pendingSensitivePrompt = if (matchesSensitive) null else s.pendingSensitivePrompt,
                                activeMood = BuddyMood.IDLE,
                            )
                            if (matchesApproval || matchesClarify) {
                                persistSessionAsync(key, cleared)
                            }
                            cleared
                        } else {
                            s
                        }
                    }
                    val updatedAgents = if (clearedTargetId != null) {
                        st.agents.map { ag ->
                            if (ag.id == clearedTargetId) ag.copy(hasPendingApproval = false, mood = BuddyMood.IDLE) else ag
                        }
                    } else {
                        st.agents
                    }
                    st.copy(agents = updatedAgents, sessions = updated)
                }
            }

            is HermesGatewayEvent.SessionTitle -> {
                if (event.title.isNotBlank()) {
                    updateSessionById(event.sessionId, persist = true) { session ->
                        session.copy(
                            title = event.title,
                            lastSeq = maxSeq(session.lastSeq, event.seq),
                        )
                    }
                }
            }

            is HermesGatewayEvent.StatusUpdate -> {
                updateSessionById(event.sessionId, persist = false) { session ->
                    val hasStreamingText = synchronized(streamLock) {
                        activeStreamBuffers[event.sessionId]?.hasVisibleText == true
                    } || session.messages.any { it.author == MessageAuthor.AGENT && it.isStreaming && it.text.isNotBlank() }
                    val statusMood = when (event.status.trim().lowercase()) {
                        "thinking", "reasoning" -> if (hasStreamingText) BuddyMood.SPEAKING else BuddyMood.THINKING
                        "speaking", "streaming" -> BuddyMood.SPEAKING
                        "tool", "using_tool" -> BuddyMood.USING_TOOL
                        "waiting_approval", "approval" -> BuddyMood.WAITING_APPROVAL
                        "idle", "ready" -> BuddyMood.IDLE
                        else -> session.activeMood
                    }
                    session.copy(
                        subtitle = event.status.ifBlank { session.subtitle },
                        activeMood = statusMood,
                        lastSeq = maxSeq(session.lastSeq, event.seq),
                    )
                }
            }

            is HermesGatewayEvent.SessionsChanged -> {
                val affected = if (event.fullRefresh) emptySet() else event.affectedProfiles()
                scope.launch(ioDispatcher) {
                    refreshCatalogInternal(
                        changedProfilesFilter = affected,
                        notifyOnDetectedUpdates = true,
                    )
                }
            }

            is HermesGatewayEvent.SessionResumed -> {
                val resumed = event.result
                val sessionId = resumed.storedSessionId.ifBlank { resumed.sessionId }
                if (sessionId.isNotBlank()) {
                    val epoch = (_state.value.connectionState as? ConnectionState.Connected)?.replayEpoch
                    if (resumed.lastSeq > 0L) {
                        scope.launch(ioDispatcher) {
                            runCatching { localCache.updateWatermark(sessionId, resumed.lastSeq, epoch) }
                        }
                    }
                    val mappedMessages = mapResumedMessages(resumed.messages)
                    val openApproval = resumed.openApprovals.firstOrNull()
                    val openClarify = resumed.openClarifies.firstOrNull()
                    val openSensitive = resumed.openSensitivePrompts.firstOrNull()
                    val hasOpenRequest = openApproval != null || openClarify != null || openSensitive != null
                    var targetId: String? = null
                    if (!resumed.running) {
                        clearStreamBuffer(sessionId)
                    }
                    val activeBufferedText = if (resumed.running) {
                        synchronized(streamLock) { activeStreamBuffers[sessionId]?.textBuilder?.toString() }.orEmpty()
                    } else {
                        ""
                    }
                    updateSessionById(sessionId, persist = true) { current ->
                        targetId = current.targetId
                        val mergedMessages = mergeServerMessagesWithLocal(
                            local = current.messages,
                            server = mappedMessages,
                            serverIsRunning = resumed.running,
                        )
                        val effectiveStreaming = resumed.running
                        val hasStreamedVisibleText = activeBufferedText.isNotBlank() ||
                            mergedMessages.any { it.author == MessageAuthor.AGENT && it.isStreaming && it.text.isNotBlank() }
                        current.copy(
                            id = sessionId.ifBlank { current.id },
                            messages = mergedMessages,
                            isStreaming = effectiveStreaming,
                            pendingApproval = openApproval,
                            pendingClarify = openClarify,
                            pendingSensitivePrompt = openSensitive,
                            activeThinkingText = if (effectiveStreaming) current.activeThinkingText else "",
                            activeToolLabel = if (effectiveStreaming) current.activeToolLabel else null,
                            activeMood = when {
                                hasOpenRequest -> BuddyMood.WAITING_APPROVAL
                                effectiveStreaming -> if (hasStreamedVisibleText || current.activeMood == BuddyMood.SPEAKING) {
                                    BuddyMood.SPEAKING
                                } else {
                                    BuddyMood.THINKING
                                }
                                current.activeMood == BuddyMood.WAITING_APPROVAL ||
                                    current.activeMood == BuddyMood.THINKING ||
                                    current.activeMood == BuddyMood.SPEAKING ||
                                    current.activeMood == BuddyMood.USING_TOOL -> BuddyMood.IDLE
                                else -> current.activeMood
                            },
                            lastSeq = maxOf(current.lastSeq, resumed.lastSeq),
                        )
                    }
                    if (hasOpenRequest) {
                        markAgentPending(targetId ?: openApproval?.memberId, pending = true)
                    } else if (targetId != null) {
                        _state.update { st ->
                            st.copy(
                                agents = st.agents.map { ag ->
                                    if (ag.id == targetId && ag.hasPendingApproval) {
                                        ag.copy(hasPendingApproval = false, mood = BuddyMood.IDLE)
                                    } else {
                                        ag
                                    }
                                },
                            )
                        }
                    }
                }
            }

            is HermesGatewayEvent.ProjectsChanged -> {
                scope.launch(ioDispatcher) {
                    val pinnedIds = _state.value.settings.pinnedKeys.toList()
                    val projects = runCatching { gateway.getProjectsTree(pinnedIds = pinnedIds) }.getOrNull()
                    if (projects != null) {
                        _state.update { it.copy(projects = projects) }
                        persistCatalogAsync()
                    }
                    refreshKanbanBoardsInternal()
                    refreshActiveProjectsInternal()
                }
            }

            is HermesGatewayEvent.GroupsChanged -> {
                scope.launch(ioDispatcher) {
                    val groups = runCatching { gateway.listGroups() }.getOrNull()
                    if (groups != null) {
                        _state.update { st ->
                            val existingAgents = st.agents
                            val prevById = st.groups.associateBy { it.id }
                            val enrichedGroups = groups.map { g ->
                                val prev = prevById[g.id]
                                val statuses = recomputeGroupMemberStatuses(
                                    memberIds = g.memberIds.ifEmpty { prev?.memberIds.orEmpty() },
                                    existingStatuses = prev?.memberStatuses.orEmpty().ifEmpty { g.memberStatuses },
                                    agents = existingAgents,
                                )
                                g.copy(
                                    unreadCount = prev?.unreadCount ?: g.unreadCount,
                                    memberIds = statuses.map { it.agentId }.ifEmpty { g.memberIds },
                                    memberNames = statuses.map { it.displayName }.ifEmpty { g.memberNames },
                                    memberStatuses = statuses,
                                    pausedDiscussionEventId = prev?.pausedDiscussionEventId ?: g.pausedDiscussionEventId,
                                    pendingGroupRetries = prev?.pendingGroupRetries?.takeIf { it.isNotEmpty() } ?: g.pendingGroupRetries,
                                    groupLastError = prev?.groupLastError ?: g.groupLastError,
                                )
                            }
                            st.copy(groups = enrichedGroups)
                        }
                        persistCatalogAsync()
                    }
                    val openGroupIds = _state.value.sessions.values
                        .filter { it.kind == HomeItemKind.GROUP && !it.groupId.isNullOrBlank() }
                        .mapNotNull { it.groupId }
                        .distinct()
                    val targetRoomIds = if (event.roomIds.isEmpty()) {
                        openGroupIds
                    } else {
                        event.roomIds.filter { roomId ->
                            _state.value.sessions.containsKey(PinnedEntry.keyFor(HomeItemKind.GROUP, roomId))
                        }
                    }
                    targetRoomIds.forEach { roomId ->
                        refreshGroupSessionInternal(roomId)
                    }
                }
            }

            is HermesGatewayEvent.CronChanged -> {
                scope.launch(ioDispatcher) {
                    refreshRoutinesInternal()
                    val profileFilter = event.profile?.trim()?.takeIf { it.isNotEmpty() }
                    val targetJobIds = _state.value.routines
                        .filter { r ->
                            r.recentRuns.isNotEmpty() ||
                                (profileFilter != null && r.agentProfileId.equals(profileFilter, ignoreCase = true))
                        }
                        .map { it.id }
                    targetJobIds.forEach { jobId ->
                        loadRoutineRuns(jobId)
                    }
                }
            }

            is HermesGatewayEvent.SkillsChanged -> {
                scope.launch(ioDispatcher) {
                    refreshCatalogInternal(notifyOnDetectedUpdates = false)
                }
            }

            is HermesGatewayEvent.SkinChanged -> {
                // Handled gracefully as a reconcile/no-op so active state remains consistent
                Unit
            }

            is HermesGatewayEvent.Unknown -> Unit
        }
    }

    // -------------------------------------------------------------------------
    // Coalesced Live-Stream Buffer Helpers
    // -------------------------------------------------------------------------

    private fun getOrCreateStreamBufferLocked(
        sessionId: String,
        messageId: String,
        seedText: String,
        seedThinking: String,
        seedToolLabel: String?,
    ): ActiveStreamBuffer {
        val existing = activeStreamBuffers[sessionId]
        if (existing != null) {
            if (existing.messageId.isBlank()) {
                existing.messageId = messageId
            }
            return existing
        }
        val created = ActiveStreamBuffer(
            sessionId = sessionId,
            messageId = messageId,
            hasVisibleText = seedText.isNotBlank(),
            hasHandedOffTextToUi = seedText.isNotBlank(),
            mood = if (seedText.isNotBlank()) BuddyMood.SPEAKING else BuddyMood.THINKING,
            activeToolLabel = seedToolLabel,
        ).apply {
            if (seedText.isNotEmpty()) textBuilder.append(seedText)
            if (seedThinking.isNotEmpty()) thinkingBuilder.append(seedThinking)
        }
        activeStreamBuffers[sessionId] = created
        return created
    }

    private fun emitLiveStreamSnapshotLocked(buf: ActiveStreamBuffer) {
        val snapshot = LiveStreamSnapshot(
            sessionId = buf.sessionId,
            messageId = buf.messageId,
            text = buf.textBuilder.toString(),
            thinkingText = buf.thinkingBuilder.toString(),
            isThinking = !buf.hasVisibleText,
            mood = buf.mood,
            activeToolLabel = buf.activeToolLabel,
        )
        _liveStreams.update { current ->
            if (current[buf.sessionId] == snapshot) current else current + (buf.sessionId to snapshot)
        }
    }

    private fun scheduleCoalescedUiFlushLocked(buf: ActiveStreamBuffer) {
        val now = monotonicNowMs()
        val elapsed = now - buf.lastUiEmitMonoMs
        if (elapsed >= STREAM_COALESCE_INTERVAL_MS && buf.uiFlushJob?.isActive != true) {
            buf.hasDirtyUi = false
            buf.lastUiEmitMonoMs = now
            emitLiveStreamSnapshotLocked(buf)
            return
        }
        if (buf.uiFlushJob?.isActive == true) return
        val waitMs = (STREAM_COALESCE_INTERVAL_MS - elapsed).coerceIn(16L, STREAM_COALESCE_INTERVAL_MS)
        val sid = buf.sessionId
        buf.uiFlushJob = scope.launch {
            delay(waitMs)
            synchronized(streamLock) {
                val active = activeStreamBuffers[sid] ?: return@synchronized
                active.uiFlushJob = null
                if (active.hasDirtyUi) {
                    active.hasDirtyUi = false
                    active.lastUiEmitMonoMs = monotonicNowMs()
                    emitLiveStreamSnapshotLocked(active)
                }
            }
        }
    }

    private fun scheduleDebouncedStateSyncLocked(buf: ActiveStreamBuffer) {
        val now = monotonicNowMs()
        val sid = buf.sessionId
        val forceCheckpoint = buf.lastStateSyncMonoMs > 0L &&
            (now - buf.lastStateSyncMonoMs) >= STREAM_STATE_SYNC_MAX_INTERVAL_MS
        if (forceCheckpoint) {
            buf.stateSyncJob?.cancel()
            buf.stateSyncJob = null
            buf.lastStateSyncMonoMs = now
            buf.hasDirtyState = false
            val textSnap = buf.textBuilder.toString()
            val thinkingSnap = buf.thinkingBuilder.toString()
            val seqSnap = buf.lastSeq
            val msgIdSnap = buf.messageId
            val moodSnap = buf.mood
            scope.launch {
                applyStreamSnapshotToState(sid, msgIdSnap, textSnap, thinkingSnap, seqSnap, moodSnap)
            }
            return
        }
        buf.stateSyncJob?.cancel()
        buf.stateSyncJob = scope.launch {
            delay(STREAM_STATE_SYNC_DEBOUNCE_MS)
            val snap = synchronized(streamLock) {
                val active = activeStreamBuffers[sid] ?: return@synchronized null
                active.stateSyncJob = null
                if (!active.hasDirtyState) return@synchronized null
                active.hasDirtyState = false
                active.lastStateSyncMonoMs = monotonicNowMs()
                StreamStateSyncPayload(
                    messageId = active.messageId,
                    text = active.textBuilder.toString(),
                    thinkingText = active.thinkingBuilder.toString(),
                    lastSeq = active.lastSeq,
                    mood = active.mood,
                )
            } ?: return@launch
            applyStreamSnapshotToState(
                sessionId = sid,
                messageId = snap.messageId,
                text = snap.text,
                thinkingText = snap.thinkingText,
                seq = snap.lastSeq,
                mood = snap.mood,
            )
        }
    }

    private data class StreamStateSyncPayload(
        val messageId: String,
        val text: String,
        val thinkingText: String,
        val lastSeq: Long?,
        val mood: BuddyMood,
    )

    private fun applyStreamSnapshotToState(
        sessionId: String,
        messageId: String,
        text: String,
        thinkingText: String,
        seq: Long?,
        mood: BuddyMood,
    ) {
        updateSessionById(sessionId, persist = false) { session ->
            if (!session.isStreaming) return@updateSessionById session
            val streamingIdx = session.messages.indexOfLast {
                it.author == MessageAuthor.AGENT && it.isStreaming
            }
            val updatedMsgs = if (streamingIdx >= 0) {
                val cur = session.messages[streamingIdx]
                if (text.length > cur.text.length) {
                    session.messages.mapIndexed { idx, m ->
                        if (idx == streamingIdx) m.copy(text = text) else m
                    }
                } else {
                    session.messages
                }
            } else if (text.isNotEmpty()) {
                session.messages + ChatMessage(
                    id = messageId,
                    author = MessageAuthor.AGENT,
                    senderName = session.title,
                    text = text,
                    timestampLabel = dev.hermes.android.core.model.TimestampFormat.formatClockTime(nowMillis()),
                    isStreaming = true,
                )
            } else {
                session.messages
            }
            val nextThinking = if (thinkingText.length > session.activeThinkingText.length) {
                thinkingText
            } else {
                session.activeThinkingText
            }
            val nextMood = if (session.activeMood == BuddyMood.USING_TOOL) {
                BuddyMood.USING_TOOL
            } else if (text.isNotBlank()) {
                BuddyMood.SPEAKING
            } else {
                mood
            }
            val nextSeq = maxSeq(session.lastSeq, seq)
            if (updatedMsgs === session.messages &&
                nextThinking == session.activeThinkingText &&
                nextMood == session.activeMood &&
                nextSeq == session.lastSeq
            ) {
                session
            } else {
                session.copy(
                    messages = updatedMsgs,
                    activeThinkingText = nextThinking,
                    activeMood = nextMood,
                    lastSeq = nextSeq,
                )
            }
        }
    }

    private fun syncStreamBufferToolOverlay(
        sessionId: String,
        messageId: String,
        mood: BuddyMood,
        toolLabel: String?,
    ) {
        synchronized(streamLock) {
            val buf = activeStreamBuffers[sessionId] ?: ActiveStreamBuffer(
                sessionId = sessionId,
                messageId = messageId,
                mood = mood,
                activeToolLabel = toolLabel,
            ).also { activeStreamBuffers[sessionId] = it }
            buf.messageId = messageId
            buf.mood = mood
            buf.activeToolLabel = toolLabel
            buf.hasDirtyUi = false
            buf.lastUiEmitMonoMs = monotonicNowMs()
            emitLiveStreamSnapshotLocked(buf)
        }
    }

    private fun flushAllActiveStreamsToLiveFlow() {
        synchronized(streamLock) {
            val now = monotonicNowMs()
            activeStreamBuffers.values.forEach { buf ->
                buf.hasDirtyUi = false
                buf.lastUiEmitMonoMs = now
                emitLiveStreamSnapshotLocked(buf)
            }
        }
    }

    private fun clearStreamBuffer(sessionId: String): DrainedStreamBuffer? {
        val drained = synchronized(streamLock) {
            val removed = activeStreamBuffers.remove(sessionId) ?: return@synchronized null
            removed.uiFlushJob?.cancel()
            removed.stateSyncJob?.cancel()
            DrainedStreamBuffer(
                messageId = removed.messageId,
                text = removed.textBuilder.toString(),
                thinkingText = removed.thinkingBuilder.toString(),
                lastSeq = removed.lastSeq,
            )
        }
        _liveStreams.update { current ->
            if (sessionId in current) current - sessionId else current
        }
        return drained
    }

    private fun clearAllStreamBuffers() {
        synchronized(streamLock) {
            activeStreamBuffers.values.forEach { buf ->
                buf.uiFlushJob?.cancel()
                buf.stateSyncJob?.cancel()
            }
            activeStreamBuffers.clear()
        }
        _liveStreams.value = emptyMap()
    }

    // -------------------------------------------------------------------------
    // Helpers & Persistence
    // -------------------------------------------------------------------------

    private fun markAgentPending(agentId: String?, pending: Boolean) {
        if (agentId.isNullOrBlank()) return
        _state.update { st ->
            st.copy(
                agents = st.agents.map { ag ->
                    if (ag.id == agentId) {
                        ag.copy(
                            hasPendingApproval = pending,
                            mood = if (pending) BuddyMood.WAITING_APPROVAL else BuddyMood.IDLE,
                        )
                    } else {
                        ag
                    }
                },
            )
        }
        persistCatalogAsync()
    }

    private fun updateOrCreateStreamingMessage(
        session: ChatSession,
        transform: (ChatMessage) -> ChatMessage,
    ): List<ChatMessage> {
        val existingIdx = session.messages.indexOfLast {
            it.author == MessageAuthor.AGENT && it.isStreaming
        }
        return if (existingIdx >= 0) {
            session.messages.mapIndexed { idx, msg ->
                if (idx == existingIdx) transform(msg) else msg
            }
        } else {
            val base = ChatMessage(
                id = "live-${nowMillis()}",
                author = MessageAuthor.AGENT,
                senderName = session.title,
                text = "",
                timestampLabel = dev.hermes.android.core.model.TimestampFormat.formatClockTime(nowMillis()),
                isStreaming = true,
            )
            session.messages + transform(base)
        }
    }

    private fun updateSessionById(
        sessionId: String,
        persist: Boolean,
        transform: (ChatSession) -> ChatSession,
    ) {
        var persistedPair: Pair<String, ChatSession>? = null
        _state.update { st ->
            val match = st.sessions.entries.firstOrNull { it.value.id == sessionId } ?: return@update st
            val next = transform(match.value)
            if (persist) {
                persistedPair = match.key to next
            }
            st.copy(sessions = st.sessions + (match.key to next))
        }
        persistedPair?.let { (key, session) -> persistSessionAsync(key, session) }
    }

    private fun appendAgentMessage(sessionKey: String, text: String) {
        var updatedSession: ChatSession? = null
        _state.update { st ->
            val current = st.sessions[sessionKey] ?: return@update st
            val msg = ChatMessage(
                id = "err-${nowMillis()}",
                author = MessageAuthor.AGENT,
                senderName = current.title,
                text = text,
                timestampLabel = dev.hermes.android.core.model.TimestampFormat.formatClockTime(nowMillis()),
            )
            val next = current.copy(
                messages = current.messages + msg,
                isStreaming = false,
                activeMood = BuddyMood.IDLE,
            )
            updatedSession = next
            st.copy(sessions = st.sessions + (sessionKey to next))
        }
        updatedSession?.let { persistSessionAsync(sessionKey, it) }
    }

    private fun persistSessionAsync(sessionKey: String, session: ChatSession) {
        scope.launch(ioDispatcher) {
            runCatching { localCache.saveSession(sessionKey, session) }
        }
    }

    private val happyMoodDecayJobs = ConcurrentHashMap<String, Job>()

    private fun scheduleHappyMoodDecay(sessionKey: String?, agentId: String) {
        happyMoodDecayJobs.remove(agentId)?.cancel()
        happyMoodDecayJobs[agentId] = scope.launch {
            delay(3_500L)
            _state.update { st ->
                val nextAgents = st.agents.map { ag ->
                    if (ag.id == agentId && ag.mood == BuddyMood.HAPPY) {
                        ag.copy(mood = BuddyMood.IDLE)
                    } else {
                        ag
                    }
                }
                val nextSessions = if (sessionKey != null) {
                    val sess = st.sessions[sessionKey]
                    if (sess != null && sess.activeMood == BuddyMood.HAPPY) {
                        st.sessions + (sessionKey to sess.copy(activeMood = BuddyMood.IDLE))
                    } else {
                        st.sessions
                    }
                } else {
                    st.sessions
                }
                st.copy(agents = nextAgents, sessions = nextSessions)
            }
            happyMoodDecayJobs.remove(agentId)
        }
    }

    private fun persistCatalogAsync() {
        val current = _state.value
        val persistedAgents = current.agents.map { ag ->
            if (ag.mood == BuddyMood.HAPPY) ag.copy(mood = BuddyMood.IDLE) else ag
        }
        scope.launch(ioDispatcher) {
            runCatching {
                localCache.replaceCatalog(persistedAgents, current.groups, current.projects)
            }
        }
    }

    private fun moodFromGroupActivity(status: String?, tool: String?): BuddyMood {
        return when (status?.trim()?.lowercase()) {
            "waiting_approval", "approval" -> BuddyMood.WAITING_APPROVAL
            "running", "speaking", "streaming" -> if (!tool.isNullOrBlank()) BuddyMood.USING_TOOL else BuddyMood.SPEAKING
            "queued", "thinking", "busy" -> BuddyMood.THINKING
            "using_tool", "tool" -> BuddyMood.USING_TOOL
            "sleeping", "offline" -> BuddyMood.SLEEPING
            else -> BuddyMood.IDLE
        }
    }

    private fun findMatchingGroupApproval(
        pendingList: List<GroupPendingApprovalAction>,
        approval: ApprovalRequest,
        memberId: String,
    ): GroupPendingApprovalAction? =
        pendingList.firstOrNull { ap ->
            (approval.requestId.isNotBlank() && ap.requestId == approval.requestId)
        } ?: pendingList.firstOrNull { ap ->
            (approval.sessionId.isNotBlank() && ap.sessionId == approval.sessionId)
        } ?: pendingList.firstOrNull { ap ->
            ap.memberId.equals(memberId, ignoreCase = true)
        }

    private fun recomputeGroupMemberStatuses(
        memberIds: List<String>,
        existingStatuses: List<GroupMemberStatus> = emptyList(),
        agents: List<AgentProfile> = _state.value.agents,
    ): List<GroupMemberStatus> {
        val accents = listOf(0xFF60A5FA, 0xFFA78BFA, 0xFFF0B45A, 0xFFF472B6)
        val priorById = existingStatuses.associateBy { it.agentId.lowercase() }
        return memberIds.distinct().mapIndexed { idx, id ->
            val ag = agents.firstOrNull { it.id.equals(id, ignoreCase = true) }
            val prior = priorById[id.lowercase()]
            val resolvedId = ag?.id ?: prior?.agentId ?: id
            GroupMemberStatus(
                agentId = resolvedId,
                displayName = ag?.displayName ?: prior?.displayName ?: id.replaceFirstChar { it.uppercase() },
                accentHex = ag?.accentHex ?: prior?.accentHex ?: accents[idx % accents.size],
                visorHex = ag?.visorHex ?: prior?.visorHex ?: dev.hermes.android.core.model.DEFAULT_BUDDY_VISOR_HEX,
                mood = prior?.mood ?: ag?.mood ?: BuddyMood.IDLE,
                buddyShape = ag?.buddyShape ?: prior?.buddyShape ?: BuddyShape.defaultFor(resolvedId),
            )
        }
    }

    private fun parseGroupMembersFromState(
        obj: JsonObject?,
        memberActivity: Map<String, Pair<String, String?>> = emptyMap(),
    ): List<GroupMemberStatus> {
        if (obj == null) return emptyList()
        val arr = obj["members"] as? JsonArray ?: return emptyList()
        val accents = listOf(0xFF60A5FA, 0xFFA78BFA, 0xFFF0B45A, 0xFFF472B6)
        val currentAgents = _state.value.agents
        return arr.mapIndexedNotNull { idx, elem ->
            when (elem) {
                is JsonPrimitive -> {
                    val id = elem.contentOrNull?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapIndexedNotNull null
                    val ag = currentAgents.firstOrNull { it.id == id }
                    val act = memberActivity[id.lowercase()]
                    GroupMemberStatus(
                        agentId = id,
                        displayName = ag?.displayName ?: id.replaceFirstChar { it.uppercase() },
                        accentHex = ag?.accentHex ?: accents[idx % accents.size],
                        visorHex = ag?.visorHex ?: dev.hermes.android.core.model.DEFAULT_BUDDY_VISOR_HEX,
                        mood = moodFromGroupActivity(act?.first, act?.second),
                        buddyShape = ag?.buddyShape ?: BuddyShape.defaultFor(id),
                    )
                }
                is JsonObject -> {
                    val profileId = listOf("profile", "agent_id", "id", "member_id", "name")
                        .firstNotNullOfOrNull { k -> (elem[k] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() } }
                        ?: return@mapIndexedNotNull null
                    val memberKey = (elem["member_id"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                        ?: profileId
                    val ag = currentAgents.firstOrNull {
                        it.id.equals(profileId, ignoreCase = true) || it.id.equals(memberKey, ignoreCase = true)
                    }
                    val displayName = ag?.displayName?.takeIf { it.isNotBlank() }
                        ?: listOf("display_name", "displayName", "name")
                            .firstNotNullOfOrNull { k -> (elem[k] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() } }
                        ?: profileId.replaceFirstChar { it.uppercase() }
                    val act = memberActivity[memberKey.lowercase()] ?: memberActivity[profileId.lowercase()]
                    val fallbackMoodRaw = (elem["mood"] as? JsonPrimitive)?.contentOrNull
                        ?: (elem["status"] as? JsonPrimitive)?.contentOrNull
                    val mood = if (act != null) {
                        moodFromGroupActivity(act.first, act.second)
                    } else if (!fallbackMoodRaw.isNullOrBlank()) {
                        moodFromGroupActivity(fallbackMoodRaw, null)
                    } else {
                        BuddyMood.IDLE
                    }
                    val resolvedId = ag?.id ?: profileId
                    GroupMemberStatus(
                        agentId = resolvedId,
                        displayName = displayName,
                        accentHex = ag?.accentHex ?: accents[idx % accents.size],
                        visorHex = ag?.visorHex ?: dev.hermes.android.core.model.DEFAULT_BUDDY_VISOR_HEX,
                        mood = mood,
                        buddyShape = ag?.buddyShape ?: BuddyShape.defaultFor(resolvedId),
                    )
                }
                else -> null
            }
        }
    }

    private fun buildMessageSignature(sessionId: String, message: ChatMessage): String {
        val textNorm = message.text.trim().take(120)
        return "$sessionId|${textNorm.hashCode()}|${message.text.length}"
    }

    private fun recordNotifiedSignature(agentId: String, signature: String) {
        val previous = lastNotifiedSignatures.put(agentId, signature)
        if (previous != signature) {
            scope.launch(ioDispatcher) {
                runCatching { prefs.saveLastNotifiedSignature(agentId, signature) }
            }
        }
    }

    private fun mapResumedMessages(dtos: List<ResumedMessageDto>): List<ChatMessage> {
        val out = mutableListOf<ChatMessage>()
        val pendingToolSteps = mutableListOf<ToolStep>()
        var pendingReasoning: String? = null

        dtos.forEachIndexed { idx, dto ->
            if (dto.displayKind.equals("hidden", ignoreCase = true)) {
                return@forEachIndexed
            }
            val roleLower = (dto.author ?: dto.role).trim().lowercase()
            if (roleLower == "tool") {
                val toolName = dto.name?.takeIf { it.isNotBlank() } ?: "tool"
                val preview = dto.context?.takeIf { it.isNotBlank() }
                    ?: dto.text.takeIf { it.isNotBlank() }?.take(80)
                    ?: ""
                pendingToolSteps += ToolStep(
                    id = dto.id.ifBlank { "tool-$idx-${dto.seq}" },
                    name = toolName,
                    preview = preview,
                    isRunning = false,
                )
                return@forEachIndexed
            }

            val body = dto.text.ifBlank { dto.content.orEmpty() }.trim()
            val reasoning = dto.reasoning?.trim()?.takeIf { it.isNotEmpty() }
            if (roleLower == "assistant" && body.isEmpty() && dto.attachments.isEmpty()) {
                if (reasoning != null) {
                    pendingReasoning = if (pendingReasoning.isNullOrBlank()) reasoning else "$pendingReasoning\n$reasoning"
                }
                return@forEachIndexed
            }
            if (body.isEmpty() && dto.attachments.isEmpty()) {
                return@forEachIndexed
            }

            val msgAuthor = when (roleLower) {
                "user", "human" -> MessageAuthor.USER
                "system" -> MessageAuthor.SYSTEM
                else -> MessageAuthor.AGENT
            }
            val ag = _state.value.agents.firstOrNull { it.id == dto.senderId || it.displayName == dto.senderName }
            val attachedTools = if (msgAuthor == MessageAuthor.AGENT && pendingToolSteps.isNotEmpty()) {
                pendingToolSteps.toList().also { pendingToolSteps.clear() }
            } else {
                emptyList()
            }
            val attachedThinking = if (msgAuthor == MessageAuthor.AGENT) {
                val combined = listOfNotNull(pendingReasoning, reasoning).joinToString("\n").takeIf { it.isNotBlank() }
                pendingReasoning = null
                combined
            } else {
                null
            }

            val msgId = dto.id.ifBlank { "res-$idx-${dto.seq}" }
            val (parsedBody, inlineAttachments) = extractServerInlineAttachments(body, msgId)
            val mergedAttachments = if (inlineAttachments.isEmpty()) {
                dto.attachments
            } else {
                val existingPaths = dto.attachments.mapNotNullTo(HashSet()) { it.stagedServerPath }
                dto.attachments + inlineAttachments.filter { it.stagedServerPath !in existingPaths }
            }
            if (parsedBody.isEmpty() && mergedAttachments.isEmpty() && attachedTools.isEmpty()) {
                return@forEachIndexed
            }

            out += ChatMessage(
                id = msgId,
                author = msgAuthor,
                senderName = dto.senderName.ifBlank { ag?.displayName.orEmpty() },
                senderAccentHex = ag?.accentHex ?: 0xFF60A5FA,
                text = parsedBody,
                timestampLabel = formatMessageTimestamp(dto.createdAt),
                thinkingText = attachedThinking,
                toolSteps = attachedTools,
                attachments = mergedAttachments,
                senderId = dto.senderId,
                seq = dto.seq,
            )
        }
        return out
    }

    private fun formatMessageTimestamp(raw: String?): String =
        dev.hermes.android.core.model.TimestampFormat.formatMessageTimestamp(raw, nowMillis())

    private fun maxSeq(current: Long, incoming: Long?): Long =
        if (incoming != null && incoming > current) incoming else current

    private fun buildCandidateServerUrls(raw: String): List<String> {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            return listOf(HermesHttpClient.normalizeBaseUrl(trimmed))
        }
        val isLocal = trimmed.startsWith("192.168.") ||
            trimmed.startsWith("10.") ||
            trimmed.startsWith("172.") ||
            trimmed.startsWith("127.") ||
            trimmed.startsWith("localhost", ignoreCase = true)
        val hasPort = trimmed.substringAfterLast(']').contains(':')
        val isTailnetDomain = trimmed.contains(".ts.net", ignoreCase = true)
        return buildList {
            if (hasPort) {
                val primaryScheme = if (isLocal) "http" else "https"
                val secondaryScheme = if (isLocal) "https" else "http"
                add(HermesHttpClient.normalizeBaseUrl("$primaryScheme://$trimmed"))
                add(HermesHttpClient.normalizeBaseUrl("$secondaryScheme://$trimmed"))
            } else if (isTailnetDomain) {
                add(HermesHttpClient.normalizeBaseUrl("https://$trimmed"))
                add(HermesHttpClient.normalizeBaseUrl("https://$trimmed:9120"))
            } else if (isLocal) {
                add(HermesHttpClient.normalizeBaseUrl("http://$trimmed:9120"))
                add(HermesHttpClient.normalizeBaseUrl("http://$trimmed"))
            } else {
                add(HermesHttpClient.normalizeBaseUrl("https://$trimmed:9120"))
                add(HermesHttpClient.normalizeBaseUrl("https://$trimmed"))
                add(HermesHttpClient.normalizeBaseUrl("http://$trimmed:9120"))
            }
        }.distinct()
    }

    private suspend fun resolveReachableServerUrl(raw: String): String {
        val candidates = buildCandidateServerUrls(raw)
        if (candidates.size == 1) return candidates.first()
        for (candidate in candidates) {
            if (runCatching { httpClient.fetchHealth(candidate) }.isSuccess) {
                return candidate
            }
        }
        return candidates.first()
    }

    fun close() {
        clearAllStreamBuffers()
        stagedAttachmentBytes.clear()
        voiceEngine.release()
        parakeetStt.release()
        gateway.close()
        httpClient.close()
        updater.close()
        scope.cancel()
    }

    companion object {
        const val UPDATE_CHECK_THROTTLE_MS = 43_200_000L // 12 hours
        const val SCREEN_ENTRY_STALE_MS = 10_000L
        const val STREAM_COALESCE_INTERVAL_MS = 40L
        const val STREAM_STATE_SYNC_DEBOUNCE_MS = 120L
        const val STREAM_STATE_SYNC_MAX_INTERVAL_MS = 1_500L
        internal const val DRAFT_PERSIST_DEBOUNCE_MS = 350L

        fun projectSessionKey(projectId: String, sessionId: String): String =
            "project:$projectId:$sessionId"

        /**
         * Offline-first optimistic merger:
         * 1. Enriches server messages with locally persisted VoiceNoteData (playable audio + waveform)
         *    and attachment previews so server snapshots NEVER strip audio bubbles.
         * 2. Preserves optimistic in-flight user messages (text, voice notes, steers) until the server
         *    snapshot catches up — preventing sent messages from disappearing and reappearing.
         * 3. Preserves active live-streaming assistant turns while [serverIsRunning] is true, and
         *    cleanly drops stale streaming placeholders when the server reports the turn has settled.
         */
        internal fun normalizeMergeText(raw: String): String =
            raw.trim().replace(MULTI_WS_REGEX, " ")

        private fun matchesNormalizedLocalUserMessage(cand: ChatMessage, srvNorm: String): Boolean {
            if (srvNorm.isEmpty()) return false
            if (normalizeMergeText(cand.text) == srvNorm) return true
            val stripped = normalizeMergeText(
                dev.hermes.android.ui.chat.InlineAttachmentMarkers.stripAllTokens(cand.text),
            )
            if (stripped.isNotEmpty() && stripped == srvNorm) return true
            if (cand.attachments.isNotEmpty()) {
                val formatted = normalizeMergeText(
                    dev.hermes.android.ui.chat.InlineAttachmentMarkers.formatForBackendPrompt(
                        text = cand.text,
                        attachmentCount = cand.attachments.size,
                    ),
                )
                if (formatted.isNotEmpty() && formatted == srvNorm) return true
            }
            return false
        }

        internal fun mergeServerMessagesWithLocal(
            local: List<ChatMessage>,
            server: List<ChatMessage>,
            serverIsRunning: Boolean = true,
        ): List<ChatMessage> {
            if (server.isEmpty()) {
                return if (serverIsRunning) {
                    local
                } else {
                    local.filterNot { it.author == MessageAuthor.AGENT && it.isStreaming }
                }
            }
            if (local.isEmpty()) return server

            val localVoiceById = local.mapNotNull { m -> m.voiceNote?.let { m.id to m } }.toMap()
            val localVoiceCandidates = local.filter { it.author == MessageAuthor.USER && it.voiceNote != null }
            val localSteerCandidates = local
                .filter { it.author == MessageAuthor.USER && it.isSteer }
                .toMutableList()
            val localAttachmentCandidates = local
                .filter { it.author == MessageAuthor.USER && it.attachments.isNotEmpty() }
                .toMutableList()
            val matchedLocalVoiceIds = mutableSetOf<String>()
            val matchedLocalAttachmentIds = mutableSetOf<String>()

            val enrichedServer = server.map { srv ->
                if (srv.author != MessageAuthor.USER) {
                    srv
                } else {
                    val srvNorm = normalizeMergeText(srv.text)
                    val matchedVoice = localVoiceById[srv.id] ?: localVoiceCandidates.firstOrNull { candidate ->
                        candidate.id !in matchedLocalVoiceIds &&
                            srvNorm.isNotEmpty() && (
                            normalizeMergeText(candidate.text) == srvNorm ||
                                normalizeMergeText(candidate.voiceNote?.transcript.orEmpty()) == srvNorm
                            )
                    }
                    var enriched = if (matchedVoice != null) {
                        matchedLocalVoiceIds += matchedVoice.id
                        val vn = matchedVoice.voiceNote!!
                        srv.copy(
                            voiceNote = vn.copy(
                                isTranscribing = false,
                                transcript = vn.transcript?.takeIf { it.isNotBlank() } ?: srv.text,
                            ),
                        )
                    } else {
                        srv
                    }
                    if (!enriched.isSteer && srvNorm.isNotEmpty()) {
                        val steerIdx = localSteerCandidates.indexOfFirst { cand ->
                            matchesNormalizedLocalUserMessage(cand, srvNorm)
                        }
                        if (steerIdx >= 0) {
                            localSteerCandidates.removeAt(steerIdx)
                            enriched = enriched.copy(isSteer = true)
                        }
                    }
                    if (enriched.attachments.isNotEmpty()) {
                        // Match local photo/file turn (including captionless photo-only turns & inline ⟦N⟧ turns) to preserve instant previewUri
                        val localMatch = localAttachmentCandidates.firstOrNull { cand ->
                            cand.id !in matchedLocalAttachmentIds &&
                                (matchesNormalizedLocalUserMessage(cand, srvNorm) ||
                                    (srvNorm.isEmpty() && normalizeMergeText(cand.text).isEmpty()) ||
                                    cand.attachments.any { la ->
                                        !la.stagedServerPath.isNullOrBlank() &&
                                            enriched.attachments.any { sa -> sa.stagedServerPath == la.stagedServerPath }
                                    })
                        }
                        if (localMatch != null) {
                            matchedLocalAttachmentIds += localMatch.id
                            val mergedAtts = enriched.attachments.mapIndexed { idx, sa ->
                                val la = localMatch.attachments.firstOrNull {
                                    !it.stagedServerPath.isNullOrBlank() && it.stagedServerPath == sa.stagedServerPath
                                } ?: localMatch.attachments.getOrNull(idx)
                                if (la != null) {
                                    sa.copy(
                                        previewUri = sa.previewUri ?: la.previewUri,
                                        localFilePath = sa.localFilePath ?: la.localFilePath,
                                    )
                                } else {
                                    sa
                                }
                            }
                            val preservedText = if (
                                localMatch.text.contains('⟦') &&
                                !enriched.text.contains('⟦') &&
                                matchesNormalizedLocalUserMessage(localMatch, srvNorm)
                            ) {
                                localMatch.text
                            } else {
                                enriched.text
                            }
                            enriched = enriched.copy(
                                text = preservedText,
                                attachments = mergedAtts,
                                isSteer = enriched.isSteer || localMatch.isSteer,
                            )
                        }
                    } else if (srvNorm.isNotEmpty()) {
                        // Server reconciled copy omitted attachment metadata (e.g. Steer or text-only history sync):
                        // match against both exact text AND stripped/formatted inline ⟦N⟧ backend text so images never vanish.
                        val localMatch = localAttachmentCandidates.firstOrNull { cand ->
                            cand.id !in matchedLocalAttachmentIds &&
                                matchesNormalizedLocalUserMessage(cand, srvNorm)
                        }
                        if (localMatch != null) {
                            matchedLocalAttachmentIds += localMatch.id
                            val preservedText = if (localMatch.text.contains('⟦') && !enriched.text.contains('⟦')) {
                                localMatch.text
                            } else {
                                enriched.text
                            }
                            enriched = enriched.copy(
                                text = preservedText,
                                attachments = localMatch.attachments,
                                isSteer = enriched.isSteer || localMatch.isSteer,
                            )
                        }
                    }
                    enriched
                }
            }.toMutableList()

            val serverIds = enrichedServer.mapTo(HashSet()) { it.id }
            val recentServerUserTexts = enrichedServer
                .takeLast(24)
                .filter { it.author == MessageAuthor.USER }
                .map { normalizeMergeText(it.text) }
                .toMutableList()
            val recentServerAttachmentCount = enrichedServer
                .takeLast(24)
                .count { it.author == MessageAuthor.USER && it.attachments.isNotEmpty() }
            var remainingServerAttachmentMatches = recentServerAttachmentCount

            val localHasStreamingAgent = local.any { it.author == MessageAuthor.AGENT && it.isStreaming }
            val optimisticTail = mutableListOf<ChatMessage>()
            for (msg in local) {
                val hasActiveOutbox = msg.outboxStatus == OutboxStatus.PENDING ||
                    msg.outboxStatus == OutboxStatus.FAILED ||
                    msg.isPendingSend
                val isQueuedSteer = msg.isSteer && msg.isPendingSend
                val isActivelyTranscribing = msg.voiceNote?.isTranscribing == true
                val norm = normalizeMergeText(msg.text)
                val voiceNorm = normalizeMergeText(msg.voiceNote?.transcript.orEmpty())
                val effectiveNorm = norm.ifEmpty { voiceNorm }
                // Preserve genuinely in-flight/failed outbox items, queued steers, actively transcribing
                // voice notes, or a freshly submitted text turn paired with an active streaming reply.
                // Settled captionless photo/attachment u-* turns (outboxStatus == null) are authoritative
                // on the server and must NEVER resurrect as zombies at the bottom of the chat.
                val isOptimisticUser = msg.author == MessageAuthor.USER && (
                    hasActiveOutbox ||
                        isQueuedSteer ||
                        isActivelyTranscribing ||
                        ((msg.id.startsWith("u-") || msg.id.startsWith("vn-")) && effectiveNorm.isNotEmpty() && localHasStreamingAgent)
                    )
                val isLiveAgent = msg.author == MessageAuthor.AGENT && (
                    msg.isStreaming || msg.id.startsWith("live-") || msg.id.startsWith("interim-")
                    )
                if (isOptimisticUser) {
                    if (msg.id in serverIds || msg.id in matchedLocalVoiceIds || msg.id in matchedLocalAttachmentIds) continue
                    if (effectiveNorm.isNotEmpty() && !isActivelyTranscribing) {
                        val matchIdx = recentServerUserTexts.indexOf(effectiveNorm)
                        if (matchIdx >= 0) {
                            recentServerUserTexts.removeAt(matchIdx)
                            continue
                        }
                    } else if (msg.attachments.isNotEmpty() && !hasActiveOutbox && remainingServerAttachmentMatches > 0) {
                        remainingServerAttachmentMatches--
                        continue
                    }
                    optimisticTail += msg
                } else if (isLiveAgent && msg.isStreaming) {
                    if (!serverIsRunning) {
                        // Server explicitly reports the turn is no longer running: NEVER preserve a
                        // zombie isStreaming placeholder that would leave the 3-dot Thinking wave stuck.
                        continue
                    }
                    val lastSrv = enrichedServer.lastOrNull()
                    val msgNorm = normalizeMergeText(msg.text)
                    val srvNorm = lastSrv?.let { normalizeMergeText(it.text) }.orEmpty()
                    val serverAlreadyHasThisReply = lastSrv != null &&
                        lastSrv.author == MessageAuthor.AGENT &&
                        optimisticTail.isEmpty() &&
                        msgNorm.isNotEmpty() &&
                        srvNorm.startsWith(msgNorm.take(40))
                    if (!serverAlreadyHasThisReply) {
                        optimisticTail += msg
                    }
                }
            }

            if (optimisticTail.isNotEmpty()) {
                enrichedServer += optimisticTail
            }
            return enrichedServer
        }
    }
}

private val SILENT_EXACT_MARKERS = setOf(
    "[SILENT]",
    "SILENT",
    "NO_REPLY",
    "NO REPLY",
    "[NO_REPLY]",
    "[NO REPLY]",
    "[静默]",
    "静默",
    "[沉默]",
    "沉默",
    "[审核]",
    "审核",
)

private val SILENT_PREFIX_MARKERS = listOf("[SILENT]", "[NO_REPLY]", "[NO REPLY]")

private val INTERNAL_TURN_DISPLAY_KINDS = setOf(
    "internal_notification",
    "process_complete",
    "async_delegation_complete",
    "plugin_card",
    "bot_dm",
    "hidden",
)

private val INTER_AGENT_STAMP_REGEX = Regex("""^Message from .+\(@[A-Za-z0-9_-]+\):""")
private val BRACKET_OPEN_WS_REGEX = Regex("""\[\s+""")
private val BRACKET_CLOSE_WS_REGEX = Regex("""\s+]""")
private val MULTI_WS_REGEX = Regex("""\s+""")
private val INLINE_SERVER_ATTACHMENT_TOKEN_REGEX = Regex("""@(image|file):([^\s]+)""", RegexOption.IGNORE_CASE)
private val TRIPLE_NEWLINE_REGEX = Regex("""\n{3,}""")

internal fun isIntentionalSilenceText(text: String): Boolean {
    val cleaned = buildString(text.length) {
        for (ch in text) {
            if (Character.getType(ch) != Character.FORMAT.toInt()) {
                append(ch)
            }
        }
    }.trim()
    if (cleaned.isEmpty()) return false
    val normalized = cleaned
        .replace(BRACKET_OPEN_WS_REGEX, "[")
        .replace(BRACKET_CLOSE_WS_REGEX, "]")
        .replace(MULTI_WS_REGEX, " ")
        .uppercase()
    if (normalized in SILENT_EXACT_MARKERS) return true
    val depunctuated = normalized.trim { ch ->
        ch != '[' && ch != ']' && (ch in ".,!?;:*`'\"~-_")
    }.trim()
    if (depunctuated in SILENT_EXACT_MARKERS) return true
    return SILENT_PREFIX_MARKERS.any { prefix ->
        normalized.startsWith("$prefix ") || depunctuated.startsWith("$prefix ")
    }
}

internal fun extractServerInlineAttachments(
    rawText: String,
    messageId: String,
): Pair<String, List<ChatAttachment>> {
    if (!rawText.contains("@image:", ignoreCase = true) && !rawText.contains("@file:", ignoreCase = true)) {
        return rawText to emptyList()
    }
    val attachments = mutableListOf<ChatAttachment>()
    val cleaned = INLINE_SERVER_ATTACHMENT_TOKEN_REGEX.replace(rawText) { match ->
        val kind = match.groupValues[1].lowercase()
        val path = match.groupValues[2].trim().trimEnd(',', ';', ')')
        if (path.isNotBlank()) {
            val isImage = kind == "image"
            val name = path.substringAfterLast('/').ifBlank { if (isImage) "image.jpg" else "file" }
            val ext = name.substringAfterLast('.', "").lowercase()
            val mime = when (ext) {
                "jpg", "jpeg" -> "image/jpeg"
                "png" -> "image/png"
                "webp" -> "image/webp"
                "gif" -> "image/gif"
                "heic", "heif" -> "image/heic"
                "pdf" -> "application/pdf"
                "txt", "md" -> "text/plain"
                else -> if (isImage) "image/jpeg" else "application/octet-stream"
            }
            attachments += ChatAttachment(
                id = "$messageId-inline-${attachments.size}",
                name = name,
                mimeType = mime,
                sizeBytes = 0L,
                isImage = isImage,
                stagedServerPath = path,
            )
            ""
        } else {
            match.value
        }
    }.replace(TRIPLE_NEWLINE_REGEX, "\n\n").trim()
    return cleaned to attachments
}

internal fun formatHomePreviewText(raw: String, showSilent: Boolean): String {
    if (isIntentionalSilenceText(raw)) {
        return if (showSilent) "Acknowledged silently" else ""
    }
    dev.hermes.android.core.model.InterAgentMessageParser.parse(raw)?.let { relay ->
        return if (relay.previewLine.isNotBlank()) {
            "Note from ${relay.senderName}: ${relay.previewLine}"
        } else {
            "Note from ${relay.senderName}"
        }
    }
    return dev.hermes.android.core.model.PreviewTextFormatter.stripMarkdown(raw)
}

internal fun isInterAgentTriggerText(text: String): Boolean {
    val trimmed = text.trimStart()
    if (trimmed.isEmpty()) return false
    return trimmed.startsWith("Message from 🤖") || INTER_AGENT_STAMP_REGEX.containsMatchIn(trimmed)
}

internal fun isInterAgentOrInternalTurn(
    precedingUserText: String?,
    precedingDisplayKind: String?,
): Boolean {
    if (!precedingDisplayKind.isNullOrBlank() &&
        precedingDisplayKind.trim().lowercase() in INTERNAL_TURN_DISPLAY_KINDS
    ) {
        return true
    }
    return !precedingUserText.isNullOrBlank() && isInterAgentTriggerText(precedingUserText)
}
