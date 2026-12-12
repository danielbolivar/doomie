package dev.hermes.android

import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.ApprovalChoice
import dev.hermes.android.core.model.ApprovalRequest
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.ChatAttachment
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.ClarifyOption
import dev.hermes.android.core.model.ClarifyQuestion
import dev.hermes.android.core.model.ClarifyQuestionKind
import dev.hermes.android.core.model.ClarifyRequest
import dev.hermes.android.core.model.GroupMemberStatus
import dev.hermes.android.core.model.GroupRoom
import dev.hermes.android.core.model.HermesProject
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.PinnedEntry
import dev.hermes.android.core.model.ProjectSessionSummary
import dev.hermes.android.core.model.RiskLevel
import dev.hermes.android.core.model.SensitivePromptKind
import dev.hermes.android.core.model.SensitivePromptRequest
import dev.hermes.android.core.model.ToolStep

/**
 * Shared test-only fixtures for Midnight Mint unit and Robolectric tests.
 */
object TestFixtures {

    val agentDoomie = AgentProfile(
        id = "doomie",
        displayName = "Doomie",
        description = "General coding and workspace assistant",
        model = "claude-sonnet-4",
        provider = "anthropic",
        skillCount = 12,
        accentHex = 0xFF46DCA8,
        mood = BuddyMood.IDLE,
        lastSessionId = "sess-doomie",
        lastPreview = "Ready when you are",
        lastUpdatedLabel = "2m",
        unreadCount = 1,
        hasPendingApproval = false,
        hasAvatar = false,
    )

    val agentSpark = AgentProfile(
        id = "spark",
        displayName = "Spark",
        description = "Fast research and triage companion",
        model = "gpt-4.1",
        provider = "openai",
        skillCount = 8,
        accentHex = 0xFF60A5FA,
        mood = BuddyMood.THINKING,
        lastSessionId = "sess-spark",
        lastPreview = "Inspecting recent commits",
        lastUpdatedLabel = "5m",
        unreadCount = 0,
        hasPendingApproval = false,
        hasAvatar = false,
    )

    val agentCoder = AgentProfile(
        id = "coder",
        displayName = "Coder",
        description = "Build and deployment specialist",
        model = "claude-opus-4",
        provider = "anthropic",
        skillCount = 16,
        accentHex = 0xFFF0B45A,
        mood = BuddyMood.WAITING_APPROVAL,
        lastSessionId = "sess-coder",
        lastPreview = "Needs command approval",
        lastUpdatedLabel = "1m",
        unreadCount = 2,
        hasPendingApproval = true,
        hasAvatar = false,
    )

    val sampleAgents: List<AgentProfile> = listOf(agentDoomie, agentSpark, agentCoder)

    val groupMemberStatuses: List<GroupMemberStatus> = listOf(
        GroupMemberStatus(
            agentId = "doomie",
            displayName = "Doomie",
            accentHex = 0xFF46DCA8,
            mood = BuddyMood.SPEAKING,
        ),
        GroupMemberStatus(
            agentId = "spark",
            displayName = "Spark",
            accentHex = 0xFF60A5FA,
            mood = BuddyMood.THINKING,
        ),
        GroupMemberStatus(
            agentId = "coder",
            displayName = "Coder",
            accentHex = 0xFFF0B45A,
            mood = BuddyMood.IDLE,
        ),
    )

    val groupDesignSquad = GroupRoom(
        id = "room-squad",
        name = "Core Squad",
        memberIds = listOf("doomie", "spark", "coder"),
        memberNames = listOf("Doomie", "Spark", "Coder"),
        lastPreview = "Tests are green on main",
        lastUpdatedLabel = "4m",
        unreadCount = 3,
        isActive = true,
        latestSeq = 24L,
        authorityEpoch = "auth-epoch-1",
        driverStatus = "active",
        memberStatuses = groupMemberStatuses,
    )

    val sampleGroups: List<GroupRoom> = listOf(groupDesignSquad)

    val projectHermesAndroid = HermesProject(
        id = "proj-hermes-android",
        label = "hermes-android",
        agentProfileId = "coder",
        branch = "main",
        sessionCount = 3,
        lastSessionId = "sess-proj-1",
        lastPreview = "Added repository test suite",
        lastUpdatedLabel = "10m",
        accentHex = 0xFF46DCA8,
        unreadCount = 1,
        path = "/home/user/hermes-android",
        isAuto = false,
        isNoProject = false,
        totalTokens = 18_400L,
        totalCostUsd = 0.27,
    )

    val sampleProjects: List<HermesProject> = listOf(projectHermesAndroid)

    val sampleProjectSessions: List<ProjectSessionSummary> = listOf(
        ProjectSessionSummary(
            id = "sess-proj-1",
            title = "Offline cache wiring",
            preview = "Added repository test suite",
            agentProfileId = "coder",
            lastActiveLabel = "10m",
            branch = "main",
            unreadCount = 1,
            isPinned = true,
        ),
    )

    fun highRiskApproval(
        requestId: String = "req-high-1",
        rpcId: String? = "srq-high-1",
        sessionId: String = "sess-coder",
        memberId: String? = null,
    ): ApprovalRequest = ApprovalRequest(
        requestId = requestId,
        rpcId = rpcId,
        sessionId = sessionId,
        toolName = "terminal",
        command = "rm -rf /var/tmp/hermes-build-cache",
        description = "Delete build cache directory recursively",
        path = "/var/tmp/hermes-build-cache",
        host = "workstation",
        risk = RiskLevel.HIGH,
        choices = listOf(
            ApprovalChoice.ONCE,
            ApprovalChoice.SESSION,
            ApprovalChoice.ALWAYS,
            ApprovalChoice.DENY,
        ),
        memberId = memberId,
        riskReason = "Recursive directory deletion cannot be undone",
    )

    fun lowRiskApproval(
        requestId: String = "req-low-1",
        rpcId: String? = "srq-low-1",
        sessionId: String = "sess-doomie",
    ): ApprovalRequest = ApprovalRequest(
        requestId = requestId,
        rpcId = rpcId,
        sessionId = sessionId,
        toolName = "terminal",
        command = "git status --short",
        description = "Inspect working tree status",
        risk = RiskLevel.LOW,
        choices = listOf(
            ApprovalChoice.ONCE,
            ApprovalChoice.SESSION,
            ApprovalChoice.ALWAYS,
            ApprovalChoice.DENY,
        ),
    )

    fun sampleClarifyRequest(
        requestId: String = "clr-1",
        rpcId: String? = "srq-clr-1",
        sessionId: String = "sess-doomie",
    ): ClarifyRequest = ClarifyRequest(
        requestId = requestId,
        rpcId = rpcId,
        sessionId = sessionId,
        questions = listOf(
            ClarifyQuestion(
                id = "q-env",
                prompt = "Which target environment should we deploy to?",
                kind = ClarifyQuestionKind.SINGLE_CHOICE,
                options = listOf(
                    ClarifyOption(id = "staging", label = "Staging", description = "Pre-release cluster"),
                    ClarifyOption(id = "prod", label = "Production", description = "Live traffic"),
                ),
            ),
            ClarifyQuestion(
                id = "q-notes",
                prompt = "Any release notes to include?",
                kind = ClarifyQuestionKind.FREE_TEXT,
            ),
        ),
    )

    fun sampleSensitivePrompt(
        requestId: String = "sec-1",
        rpcId: String? = "srq-sec-1",
        sessionId: String = "sess-doomie",
        kind: SensitivePromptKind = SensitivePromptKind.SUDO,
    ): SensitivePromptRequest = SensitivePromptRequest(
        requestId = requestId,
        rpcId = rpcId,
        sessionId = sessionId,
        kind = kind,
        title = if (kind == SensitivePromptKind.SUDO) "Administrator password" else "API Secret",
        prompt = if (kind == SensitivePromptKind.SUDO) {
            "Enter sudo password to restart hermes-gateway"
        } else {
            "Enter deployment API key"
        },
        fieldLabel = if (kind == SensitivePromptKind.SUDO) "Password" else "API Key",
    )

    fun agentSessionKey(agentId: String): String = PinnedEntry.keyFor(HomeItemKind.AGENT, agentId)
    fun groupSessionKey(groupId: String): String = PinnedEntry.keyFor(HomeItemKind.GROUP, groupId)

    fun highRiskApprovalSession(): ChatSession = ChatSession(
        id = "sess-coder",
        kind = HomeItemKind.AGENT,
        targetId = "coder",
        title = "Coder",
        subtitle = "claude-opus-4",
        agentProfileId = "coder",
        messages = listOf(
            ChatMessage(
                id = "m-user-1",
                author = MessageAuthor.USER,
                text = "Clean stale build artifacts",
                timestampLabel = "10:00",
                seq = 1L,
            ),
            ChatMessage(
                id = "m-agent-1",
                author = MessageAuthor.AGENT,
                senderName = "Coder",
                senderAccentHex = agentCoder.accentHex,
                text = "Requesting permission to delete the cache directory.",
                timestampLabel = "10:01",
                thinkingText = "Located 1.2 GB stale directory",
                toolSteps = listOf(
                    ToolStep(
                        id = "tool-du",
                        name = "du",
                        preview = "du -sh /var/tmp/hermes-build-cache",
                        summary = "1.2 GB",
                        isRunning = false,
                        durationSeconds = 0.3,
                    ),
                ),
                attachments = listOf(
                    ChatAttachment(
                        id = "att-log",
                        name = "cleanup-plan.txt",
                        mimeType = "text/plain",
                        sizeBytes = 256L,
                        isImage = false,
                    ),
                ),
                seq = 2L,
            ),
        ),
        activeMood = BuddyMood.WAITING_APPROVAL,
        pendingApproval = highRiskApproval(),
        lastSeq = 2L,
    )

    fun lowRiskApprovalSession(): ChatSession = ChatSession(
        id = "sess-doomie",
        kind = HomeItemKind.AGENT,
        targetId = "doomie",
        title = "Doomie",
        subtitle = "claude-sonnet-4",
        agentProfileId = "doomie",
        messages = listOf(
            ChatMessage(
                id = "m-low-1",
                author = MessageAuthor.USER,
                text = "Check git status",
                timestampLabel = "10:05",
                seq = 1L,
            ),
        ),
        activeMood = BuddyMood.WAITING_APPROVAL,
        pendingApproval = lowRiskApproval(),
        lastSeq = 1L,
    )

    fun clarifySession(): ChatSession = ChatSession(
        id = "sess-doomie",
        kind = HomeItemKind.AGENT,
        targetId = "doomie",
        title = "Doomie",
        subtitle = "claude-sonnet-4",
        agentProfileId = "doomie",
        activeMood = BuddyMood.WAITING_APPROVAL,
        pendingClarify = sampleClarifyRequest(),
        lastSeq = 5L,
    )

    fun sensitivePromptSession(
        kind: SensitivePromptKind = SensitivePromptKind.SUDO,
    ): ChatSession = ChatSession(
        id = "sess-doomie",
        kind = HomeItemKind.AGENT,
        targetId = "doomie",
        title = "Doomie",
        subtitle = "claude-sonnet-4",
        agentProfileId = "doomie",
        activeMood = BuddyMood.WAITING_APPROVAL,
        pendingSensitivePrompt = sampleSensitivePrompt(kind = kind),
        lastSeq = 7L,
    )

    fun groupRoomSession(): ChatSession = ChatSession(
        id = groupDesignSquad.id,
        kind = HomeItemKind.GROUP,
        targetId = groupDesignSquad.id,
        title = groupDesignSquad.name,
        subtitle = "3 agents",
        agentProfileId = "doomie",
        groupId = groupDesignSquad.id,
        groupMembers = groupMemberStatuses,
        activeMood = BuddyMood.SPEAKING,
        lastSeq = 24L,
        messages = listOf(
            ChatMessage(
                id = "grp-m1",
                author = MessageAuthor.USER,
                senderId = "user",
                senderName = "You",
                text = "@doomie @spark please verify release readiness",
                timestampLabel = "11:00",
                seq = 21L,
            ),
            ChatMessage(
                id = "grp-m2",
                author = MessageAuthor.AGENT,
                senderId = "doomie",
                senderName = "Doomie",
                senderAccentHex = 0xFF46DCA8,
                text = "Protocol tests pass.",
                timestampLabel = "11:01",
                seq = 22L,
            ),
            ChatMessage(
                id = "grp-m3",
                author = MessageAuthor.AGENT,
                senderId = "spark",
                senderName = "Spark",
                senderAccentHex = 0xFF60A5FA,
                text = "Changelog and SHA-256 sums verified.",
                timestampLabel = "11:02",
                seq = 23L,
            ),
            ChatMessage(
                id = "grp-m4",
                author = MessageAuthor.AGENT,
                senderId = "coder",
                senderName = "Coder",
                senderAccentHex = 0xFFF0B45A,
                text = "APK signed and ready.",
                timestampLabel = "11:03",
                seq = 24L,
            ),
        ),
    )
}
