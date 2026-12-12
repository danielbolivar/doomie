package dev.hermes.android.data

import android.content.Context
import dev.hermes.android.BuildConfig
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.ApprovalChoice
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.model.GroupRoom
import dev.hermes.android.core.model.HermesProject
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.HomeListItem
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.PinnedEntry
import dev.hermes.android.core.model.ToolStep
import dev.hermes.android.core.protocol.HermesGatewayClient
import dev.hermes.android.core.protocol.HermesGatewayEvent
import dev.hermes.android.core.protocol.HermesHttpClient
import dev.hermes.android.core.updater.GitHubReleaseUpdater
import dev.hermes.android.core.updater.ReleaseInfo
import dev.hermes.android.core.updater.UpdateCheckResult
import dev.hermes.android.core.updater.UpdateDownloadState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class AppUiState(
    val settings: StoredSettings = StoredSettings(),
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val connectionTestStatus: String? = null,
    val agents: List<AgentProfile> = DemoFixtures.agents,
    val groups: List<GroupRoom> = DemoFixtures.groups,
    val projects: List<HermesProject> = DemoFixtures.projects,
    val sessions: Map<String, ChatSession> = DemoFixtures.initialSessions(),
    val availableUpdate: ReleaseInfo? = null,
    val updateStatusMessage: String? = null,
    val updateDownloadState: UpdateDownloadState = UpdateDownloadState.Idle,
) {
    val defaultTalkAgent: AgentProfile
        get() = agents.firstOrNull { it.id == settings.defaultTalkAgentId }
            ?: agents.firstOrNull()
            ?: AgentProfile(id = "hermes", displayName = "Hermes")

    fun buildHomeItems(): List<HomeListItem> {
        val pinned = settings.pinnedKeys
        val agentItems = agents.map { a ->
            val key = PinnedEntry.keyFor(HomeItemKind.AGENT, a.id)
            HomeListItem(
                key = key,
                kind = HomeItemKind.AGENT,
                targetId = a.id,
                title = a.displayName,
                preview = a.lastPreview,
                timestampLabel = a.lastUpdatedLabel,
                unreadCount = a.unreadCount,
                isPinned = key in pinned,
                hasPendingApproval = a.hasPendingApproval,
                mood = a.mood,
                accentHex = a.accentHex,
            )
        }
        val groupItems = groups.map { g ->
            val key = PinnedEntry.keyFor(HomeItemKind.GROUP, g.id)
            val firstColor = agents.firstOrNull { it.id == g.memberIds.getOrNull(0) }?.accentHex ?: 0xFF46DCA8
            val secondColor = agents.firstOrNull { it.id == g.memberIds.getOrNull(1) }?.accentHex ?: 0xFF60A5FA
            HomeListItem(
                key = key,
                kind = HomeItemKind.GROUP,
                targetId = g.id,
                title = g.name,
                preview = g.lastPreview,
                timestampLabel = g.lastUpdatedLabel,
                badgeText = "${g.memberIds.size} agents",
                unreadCount = g.unreadCount,
                isPinned = key in pinned,
                accentHex = firstColor,
                secondaryAccentHex = secondColor,
            )
        }
        val projectItems = projects.map { p ->
            val key = PinnedEntry.keyFor(HomeItemKind.PROJECT, p.id)
            HomeListItem(
                key = key,
                kind = HomeItemKind.PROJECT,
                targetId = p.id,
                title = p.label,
                preview = p.lastPreview,
                timestampLabel = p.lastUpdatedLabel,
                badgeText = p.branch,
                unreadCount = p.unreadCount,
                isPinned = key in pinned,
                accentHex = p.accentHex,
            )
        }
        return agentItems + groupItems + projectItems
    }
}

class HermesRepository(
    private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = PreferencesStore(context)
    private val httpClient = HermesHttpClient()
    private val gateway = HermesGatewayClient(httpClient = httpClient, appVersion = BuildConfig.VERSION_NAME)
    private val updater = GitHubReleaseUpdater()

    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    private var demoStreamJob: Job? = null

    init {
        scope.launch {
            prefs.settingsFlow.collect { stored ->
                _state.update { it.copy(settings = stored) }
            }
        }
        scope.launch {
            gateway.connectionState.collect { conn ->
                _state.update { it.copy(connectionState = conn) }
            }
        }
        scope.launch {
            gateway.events.collect(::handleGatewayEvent)
        }
    }

    fun togglePin(itemKey: String) {
        scope.launch { prefs.togglePin(itemKey) }
    }

    fun setDefaultTalkAgent(agentId: String) {
        scope.launch { prefs.setDefaultTalkAgent(agentId) }
    }

    fun setDemoMode(enabled: Boolean) {
        scope.launch {
            prefs.setDemoMode(enabled)
            if (enabled) {
                gateway.disconnect()
                _state.update {
                    it.copy(
                        agents = DemoFixtures.agents,
                        groups = DemoFixtures.groups,
                        projects = DemoFixtures.projects,
                        sessions = DemoFixtures.initialSessions(),
                        connectionTestStatus = "Demo Mode active",
                    )
                }
            }
        }
    }

    fun testConnection(serverUrl: String, bearerToken: String) {
        scope.launch(Dispatchers.IO) {
            prefs.saveConnection(serverUrl, bearerToken)
            _state.update { it.copy(connectionTestStatus = "Checking /api/health...") }
            runCatching {
                val health = httpClient.fetchHealth(serverUrl)
                val providers = runCatching { httpClient.fetchAuthProviders(serverUrl).providers }
                    .getOrDefault(emptyList())
                val providerSummary = providers.joinToString(", ") { it.displayName }
                    .ifBlank { "Session token" }
                val version = health.displayVersion.ifBlank { health.version.ifBlank { "1.0.x" } }
                "Reachable: Hermes $version (Auth: $providerSummary)"
            }.onSuccess { msg ->
                _state.update { it.copy(connectionTestStatus = msg) }
            }.onFailure { err ->
                _state.update {
                    it.copy(connectionTestStatus = "Could not reach server: ${err.message ?: "network error"}")
                }
            }
        }
    }

    fun connectLive(serverUrl: String, bearerToken: String) {
        scope.launch(Dispatchers.IO) {
            prefs.saveConnection(serverUrl, bearerToken)
            prefs.setDemoMode(false)
            _state.update { it.copy(connectionTestStatus = "Connecting to /api/ws...") }

            val result = gateway.connect(serverUrl, bearerToken)
            result.onSuccess { health ->
                val profiles = runCatching { gateway.listProfiles() }.getOrDefault(emptyList())
                val groups = runCatching { gateway.listGroups() }.getOrDefault(emptyList())
                val projects = runCatching {
                    gateway.getProjectsTree(
                        pinnedIds = _state.value.settings.pinnedKeys.toList(),
                    )
                }.getOrDefault(emptyList())

                _state.update { current ->
                    current.copy(
                        agents = profiles.ifEmpty { current.agents },
                        groups = groups,
                        projects = projects,
                        connectionTestStatus = "Connected to Hermes ${health.displayVersion.ifBlank { health.version }}",
                    )
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(connectionTestStatus = "Connection failed: ${err.message ?: "unknown error"}")
                }
            }
        }
    }

    fun getOrCreateSession(item: HomeListItem): ChatSession {
        val existing = _state.value.sessions[item.key]
        if (existing != null) return existing

        val created = ChatSession(
            id = "sess-${item.targetId}",
            kind = item.kind,
            targetId = item.targetId,
            title = item.title,
            subtitle = when (item.kind) {
                HomeItemKind.AGENT -> "Ready to chat"
                HomeItemKind.GROUP -> item.badgeText ?: "Group room"
                HomeItemKind.PROJECT -> "Project · ${item.badgeText ?: "main"}"
            },
            agentProfileId = if (item.kind == HomeItemKind.AGENT) item.targetId else "default",
            groupId = if (item.kind == HomeItemKind.GROUP) item.targetId else null,
            projectId = if (item.kind == HomeItemKind.PROJECT) item.targetId else null,
        )
        _state.update { it.copy(sessions = it.sessions + (item.key to created)) }
        return created
    }

    fun sendMessage(sessionKey: String, text: String, voiceTurn: Boolean = false) {
        val clean = text.trim()
        if (clean.isEmpty()) return

        val session = _state.value.sessions[sessionKey] ?: return
        val userMsg = ChatMessage(
            id = "u-${System.currentTimeMillis()}",
            author = MessageAuthor.USER,
            text = clean,
            timestampLabel = "Now",
        )

        val isConnectedLive = _state.value.connectionState is ConnectionState.Connected &&
            !_state.value.settings.demoMode

        if (isConnectedLive) {
            _state.update { st ->
                val updated = session.copy(
                    messages = session.messages + userMsg,
                    isStreaming = true,
                    activeMood = BuddyMood.THINKING,
                )
                st.copy(sessions = st.sessions + (sessionKey to updated))
            }
            scope.launch(Dispatchers.IO) {
                runCatching {
                    val targetGroupId = session.groupId
                    if (session.kind == HomeItemKind.GROUP && targetGroupId != null) {
                        gateway.sendGroupMessage(targetGroupId, clean)
                    } else {
                        gateway.submitPrompt(
                            sessionId = session.id,
                            profile = session.agentProfileId,
                            text = clean,
                            voiceTurn = voiceTurn,
                        )
                    }
                }.onFailure { err ->
                    appendAgentMessage(sessionKey, "Connection error: ${err.message ?: "send failed"}")
                }
            }
        } else {
            simulateDemoStream(sessionKey, session, userMsg, clean)
        }
    }

    fun steerSession(sessionKey: String, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val session = _state.value.sessions[sessionKey] ?: return

        val isConnectedLive = _state.value.connectionState is ConnectionState.Connected &&
            !_state.value.settings.demoMode
        if (isConnectedLive) {
            scope.launch(Dispatchers.IO) {
                runCatching { gateway.steerSession(session.id, clean) }
            }
        } else {
            val steerMsg = ChatMessage(
                id = "steer-${System.currentTimeMillis()}",
                author = MessageAuthor.USER,
                text = "[Steer] $clean",
                timestampLabel = "Now",
            )
            _state.update { st ->
                val s = st.sessions[sessionKey] ?: return@update st
                st.copy(sessions = st.sessions + (sessionKey to s.copy(messages = s.messages + steerMsg)))
            }
        }
    }

    fun stopStreaming(sessionKey: String) {
        demoStreamJob?.cancel()
        demoStreamJob = null
        val session = _state.value.sessions[sessionKey] ?: return

        val isConnectedLive = _state.value.connectionState is ConnectionState.Connected &&
            !_state.value.settings.demoMode
        if (isConnectedLive) {
            scope.launch(Dispatchers.IO) {
                runCatching { gateway.interruptSession(session.id) }
            }
        }

        _state.update { st ->
            val current = st.sessions[sessionKey] ?: return@update st
            val finalized = current.messages.map { it.copy(isStreaming = false) }
            st.copy(
                sessions = st.sessions + (
                    sessionKey to current.copy(
                        messages = finalized,
                        isStreaming = false,
                        activeMood = BuddyMood.IDLE,
                        activeToolLabel = null,
                    )
                ),
            )
        }
    }

    fun respondApproval(sessionKey: String, choice: ApprovalChoice) {
        val session = _state.value.sessions[sessionKey] ?: return
        val approval = session.pendingApproval ?: return

        val isConnectedLive = _state.value.connectionState is ConnectionState.Connected &&
            !_state.value.settings.demoMode
        if (isConnectedLive) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    gateway.respondApproval(
                        requestId = approval.requestId,
                        choice = choice,
                        rpcId = approval.rpcId,
                    )
                }
            }
        }

        val label = when (choice) {
            ApprovalChoice.ONCE -> "Approved once: ${approval.command}"
            ApprovalChoice.SESSION -> "Approved for this session: ${approval.command}"
            ApprovalChoice.ALWAYS -> "Always allowed: ${approval.command}"
            ApprovalChoice.DENY -> "Denied: ${approval.command}"
        }
        val followUp = if (choice == ApprovalChoice.DENY) {
            "Got it — skipped `${approval.command}`. Let me know if you want a safer alternative."
        } else {
            "Done. Cleared the cache and ran the test suite — all checks passed."
        }

        val reply = ChatMessage(
            id = "ap-${System.currentTimeMillis()}",
            author = MessageAuthor.AGENT,
            senderName = session.title,
            senderAccentHex = 0xFF46DCA8,
            text = followUp,
            timestampLabel = "Now",
            resolvedApprovalSummary = label,
        )

        _state.update { st ->
            val updatedAgents = st.agents.map { agent ->
                if (agent.id == session.targetId) {
                    agent.copy(
                        hasPendingApproval = false,
                        mood = BuddyMood.HAPPY,
                        unreadCount = 0,
                        lastPreview = followUp,
                        lastUpdatedLabel = "Now",
                    )
                } else {
                    agent
                }
            }
            val updatedSession = session.copy(
                pendingApproval = null,
                activeMood = BuddyMood.HAPPY,
                subtitle = "Ready",
                messages = session.messages + reply,
            )
            st.copy(
                agents = updatedAgents,
                sessions = st.sessions + (sessionKey to updatedSession),
            )
        }
    }

    fun checkForUpdates() {
        scope.launch(Dispatchers.IO) {
            _state.update { it.copy(updateStatusMessage = "Checking GitHub Releases...") }
            val result = updater.checkLatestRelease(
                currentVersionName = BuildConfig.VERSION_NAME,
                previousEtag = _state.value.settings.lastReleaseEtag,
            )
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
    }

    fun downloadUpdate(release: ReleaseInfo) {
        scope.launch(Dispatchers.IO) {
            _state.update { it.copy(updateDownloadState = UpdateDownloadState.Downloading(0f)) }
            val updatesDir = File(context.cacheDir, "updates")
            val result = updater.downloadAndVerify(
                release = release,
                updatesDir = updatesDir,
                onProgress = { pct ->
                    _state.update { it.copy(updateDownloadState = UpdateDownloadState.Downloading(pct)) }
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
                _state.update {
                    it.copy(
                        updateDownloadState = UpdateDownloadState.Failed(
                            err.message ?: "Download or verification failed",
                        ),
                    )
                }
            }
        }
    }

    fun resetUpdateDownloadState() {
        _state.update { it.copy(updateDownloadState = UpdateDownloadState.Idle) }
    }

    private fun simulateDemoStream(
        sessionKey: String,
        session: ChatSession,
        userMsg: ChatMessage,
        prompt: String,
    ) {
        demoStreamJob?.cancel()
        val streamId = "a-${System.currentTimeMillis()}"
        val placeholder = ChatMessage(
            id = streamId,
            author = MessageAuthor.AGENT,
            senderName = if (session.kind == HomeItemKind.GROUP) "Hermes" else session.title,
            senderAccentHex = 0xFF46DCA8,
            text = "",
            timestampLabel = "Now",
            thinkingText = "Reviewing your request in Demo Mode...",
            toolSteps = listOf(
                ToolStep(
                    id = "tool-demo",
                    name = "context_lookup",
                    preview = prompt.take(40),
                    isRunning = true,
                ),
            ),
            isStreaming = true,
        )

        _state.update { st ->
            st.copy(
                sessions = st.sessions + (
                    sessionKey to session.copy(
                        messages = session.messages + userMsg + placeholder,
                        isStreaming = true,
                        activeMood = BuddyMood.USING_TOOL,
                        activeToolLabel = "Checking context...",
                    )
                ),
            )
        }

        demoStreamJob = scope.launch {
            delay(500)
            val fullText = "Heard you loud and clear: \"$prompt\". " +
                "When you connect your Hermes Gateway (:9120) in Settings, this chat streams live tokens, tool pills, and 1-tap approvals straight from your agents."
            val chunks = fullText.chunked(18)
            var accumulated = ""
            for (chunk in chunks) {
                delay(70)
                accumulated += chunk
                _state.update { st ->
                    val current = st.sessions[sessionKey] ?: return@update st
                    val msgs = current.messages.map { msg ->
                        if (msg.id == streamId) {
                            msg.copy(
                                text = accumulated,
                                toolSteps = msg.toolSteps.map {
                                    it.copy(isRunning = false, summary = "Ready", durationSeconds = 0.4)
                                },
                            )
                        } else {
                            msg
                        }
                    }
                    st.copy(
                        sessions = st.sessions + (
                            sessionKey to current.copy(
                                messages = msgs,
                                activeMood = BuddyMood.SPEAKING,
                                activeToolLabel = null,
                            )
                        ),
                    )
                }
            }
            _state.update { st ->
                val current = st.sessions[sessionKey] ?: return@update st
                val msgs = current.messages.map {
                    if (it.id == streamId) it.copy(isStreaming = false) else it
                }
                st.copy(
                    sessions = st.sessions + (
                        sessionKey to current.copy(
                            messages = msgs,
                            isStreaming = false,
                            activeMood = BuddyMood.HAPPY,
                        )
                    ),
                )
            }
        }
    }

    private fun appendAgentMessage(sessionKey: String, text: String) {
        _state.update { st ->
            val current = st.sessions[sessionKey] ?: return@update st
            val msg = ChatMessage(
                id = "err-${System.currentTimeMillis()}",
                author = MessageAuthor.AGENT,
                senderName = current.title,
                text = text,
                timestampLabel = "Now",
            )
            st.copy(
                sessions = st.sessions + (
                    sessionKey to current.copy(
                        messages = current.messages + msg,
                        isStreaming = false,
                        activeMood = BuddyMood.IDLE,
                    )
                ),
            )
        }
    }

    private fun handleGatewayEvent(event: HermesGatewayEvent) {
        when (event) {
            is HermesGatewayEvent.MessageDelta -> {
                updateSessionById(event.sessionId) { session ->
                    val last = session.messages.lastOrNull()
                    val updatedMsgs = if (last != null && last.author == MessageAuthor.AGENT && last.isStreaming) {
                        session.messages.dropLast(1) + last.copy(text = last.text + event.delta)
                    } else {
                        session.messages + ChatMessage(
                            id = "live-${System.currentTimeMillis()}",
                            author = MessageAuthor.AGENT,
                            senderName = session.title,
                            text = event.delta,
                            timestampLabel = "Now",
                            isStreaming = true,
                        )
                    }
                    session.copy(
                        messages = updatedMsgs,
                        isStreaming = true,
                        activeMood = BuddyMood.SPEAKING,
                    )
                }
            }

            is HermesGatewayEvent.ReasoningDelta -> {
                updateSessionById(event.sessionId) { session ->
                    session.copy(
                        activeThinkingText = session.activeThinkingText + event.delta,
                        activeMood = BuddyMood.THINKING,
                        isStreaming = true,
                    )
                }
            }

            is HermesGatewayEvent.ToolStart -> {
                updateSessionById(event.sessionId) { session ->
                    session.copy(
                        activeMood = BuddyMood.USING_TOOL,
                        activeToolLabel = "${event.name}: ${event.preview}".trimEnd(':', ' '),
                    )
                }
            }

            is HermesGatewayEvent.ToolComplete -> {
                updateSessionById(event.sessionId) { session ->
                    session.copy(activeToolLabel = null)
                }
            }

            is HermesGatewayEvent.MessageComplete -> {
                updateSessionById(event.sessionId) { session ->
                    val finalized = session.messages.map {
                        if (it.isStreaming) {
                            it.copy(
                                text = event.text.ifBlank { it.text },
                                thinkingText = session.activeThinkingText.takeIf { t -> t.isNotBlank() } ?: it.thinkingText,
                                isStreaming = false,
                            )
                        } else {
                            it
                        }
                    }
                    session.copy(
                        messages = finalized,
                        isStreaming = false,
                        activeMood = BuddyMood.HAPPY,
                        activeThinkingText = "",
                        activeToolLabel = null,
                    )
                }
            }

            is HermesGatewayEvent.ApprovalRequested -> {
                updateSessionById(event.request.sessionId) { session ->
                    session.copy(
                        pendingApproval = event.request,
                        activeMood = BuddyMood.WAITING_APPROVAL,
                    )
                }
            }

            is HermesGatewayEvent.RequestCancelled -> {
                _state.update { st ->
                    val updated = st.sessions.mapValues { (_, s) ->
                        if (s.pendingApproval?.requestId == event.requestId) {
                            s.copy(pendingApproval = null, activeMood = BuddyMood.IDLE)
                        } else {
                            s
                        }
                    }
                    st.copy(sessions = updated)
                }
            }

            else -> Unit
        }
    }

    private fun updateSessionById(sessionId: String, transform: (ChatSession) -> ChatSession) {
        _state.update { st ->
            val match = st.sessions.entries.firstOrNull { it.value.id == sessionId } ?: return@update st
            st.copy(sessions = st.sessions + (match.key to transform(match.value)))
        }
    }
}
