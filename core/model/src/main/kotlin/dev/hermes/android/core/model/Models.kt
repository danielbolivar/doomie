package dev.hermes.android.core.model

import kotlinx.serialization.Serializable

/**
 * The 8 real-time states of the Midnight Mint Buddy, mapped 1:1 to Hermes 1.0.x events.
 */
@Serializable
enum class BuddyMood {
    IDLE,
    LISTENING,
    THINKING,
    USING_TOOL,
    WAITING_APPROVAL,
    SPEAKING,
    HAPPY,
    SLEEPING,
}

/**
 * Distinct flat-matte animated avatar silhouettes for Hermes agents.
 */
@Serializable
enum class BuddyShape(
    val wireValue: String,
    val label: String,
) {
    CLASSIC("classic", "Classic"),
    CIRCLE("circle", "Circle"),
    DIAMOND("diamond", "Diamond"),
    TRIANGLE("triangle", "Triangle"),
    CUBE("cube", "Cube"),
    HEX("hex", "Hex"),
    CLOUD("cloud", "Cloud"),
    CAT("cat", "Cat"),
    ;

    companion object {
        fun fromWire(value: String?): BuddyShape? {
            val normalized = value?.trim()?.lowercase() ?: return null
            if (normalized.isEmpty()) return null
            return entries.firstOrNull {
                it.wireValue == normalized || it.name.equals(normalized, ignoreCase = true)
            }
        }

        /**
         * Stable per-agent default silhouette so every roster naturally feels varied
         * while keeping the flagship default/doomie/hermes bot in the Classic silhouette.
         */
        fun defaultFor(agentId: String): BuddyShape {
            val clean = agentId.trim().lowercase()
            if (clean.isEmpty() || clean == "default" || clean == "doomie" || clean == "hermes") {
                return CLASSIC
            }
            var hash = 2166136261L
            for (ch in clean) {
                hash = (hash xor ch.code.toLong()) * 16777619L
            }
            val nonClassic = entries.filter { it != CLASSIC }
            val idx = ((hash ushr 1) % nonClassic.size.toLong()).toInt()
            return nonClassic[idx]
        }
    }
}

@Serializable
enum class HomeFilter {
    ALL,
    AGENTS,
    GROUPS,
    PROJECTS,
    ROUTINES,
}

@Serializable
enum class SttEngineMode {
    SERVER_HERMES,
    ON_DEVICE_PARAKEET,
}

@Serializable
enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT,
}

@Serializable
enum class TimeFormatMode {
    TWELVE_HOUR,
    TWENTY_FOUR_HOUR,
}

@Serializable
enum class BusySendBehavior {
    STEER,
    QUEUE,
}

@Serializable
data class QueuedFollowUp(
    val id: String,
    val text: String,
    val mentions: List<String> = emptyList(),
    val timestampLabel: String = "",
    val attachments: List<ChatAttachment> = emptyList(),
)

@Serializable
enum class NotificationScope {
    ALL,
    DEFAULT_ONLY,
    CUSTOM,
}

@Serializable
enum class BackgroundSyncMode {
    /** Zero permanent notification when idle; runs background catch-up via WorkManager + temporary FGS only while a turn is actively streaming. */
    QUIET,
    /** Keeps live WebSocket connected 24/7 via IMPORTANCE_MIN sync channel (no status-bar icon). */
    LIVE,
}

@Serializable
enum class HomeItemKind {
    AGENT,
    GROUP,
    PROJECT,
}

/**
 * Risk classification for Hermes human-in-the-loop (HITL) approval requests.
 */
@Serializable
enum class RiskLevel {
    LOW,
    MEDIUM,
    HIGH,
    ;

    companion object {
        fun fromWire(value: String?): RiskLevel =
            when (value?.trim()?.lowercase()) {
                "high", "critical", "destructive", "danger" -> HIGH
                "medium", "moderate", "warn", "warning" -> MEDIUM
                else -> LOW
            }
    }
}

@Serializable
enum class ApprovalChoice(val wireValue: String) {
    ONCE("once"),
    SESSION("session"),
    ALWAYS("always"),
    DENY("deny"),
    ;

    companion object {
        fun fromWire(value: String): ApprovalChoice? =
            entries.firstOrNull { it.wireValue.equals(value.trim(), ignoreCase = true) }
    }
}

@Serializable
enum class ClarifyQuestionKind {
    SINGLE_CHOICE,
    MULTI_CHOICE,
    FREE_TEXT,
}

@Serializable
data class ClarifyOption(
    val id: String,
    val label: String,
    val description: String = "",
)

@Serializable
data class ClarifyQuestion(
    val id: String,
    val prompt: String,
    val kind: ClarifyQuestionKind = ClarifyQuestionKind.SINGLE_CHOICE,
    val options: List<ClarifyOption> = emptyList(),
    val lockedAnswer: String? = null,
)

@Serializable
data class ClarifyRequest(
    val requestId: String,
    val rpcId: String? = null,
    val sessionId: String,
    val questions: List<ClarifyQuestion> = emptyList(),
)

@Serializable
enum class SensitivePromptKind {
    SUDO,
    SECRET,
}

@Serializable
data class SensitivePromptRequest(
    val requestId: String,
    val rpcId: String? = null,
    val sessionId: String,
    val kind: SensitivePromptKind,
    val title: String,
    val prompt: String,
    val fieldLabel: String = "Secret",
)

const val DEFAULT_BUDDY_VISOR_HEX: Long = 0xFFF4EFE6L

@Serializable
data class AgentProfile(
    val id: String,
    val displayName: String,
    val description: String = "",
    val model: String = "",
    val provider: String = "",
    val skillCount: Int = 0,
    val accentHex: Long = 0xFF60A5FA,
    val mood: BuddyMood = BuddyMood.IDLE,
    val lastSessionId: String? = null,
    val lastPreview: String = "",
    val lastUpdatedLabel: String = "",
    val unreadCount: Int = 0,
    val hasPendingApproval: Boolean = false,
    val hasAvatar: Boolean = false,
    val avatarDataUrl: String? = null,
    val buddyShape: BuddyShape = BuddyShape.defaultFor(id),
    val canonicalSessionId: String? = null,
    val lastActiveIso: String? = null,
    val canonicalMessageCount: Int = 0,
    val visorHex: Long = DEFAULT_BUDDY_VISOR_HEX,
)

@Serializable
data class AgentSessionSummary(
    val id: String,
    val resolvedId: String = id,
    val title: String,
    val preview: String = "",
    val source: String = "",
    val lastActiveLabel: String = "",
    val messageCount: Int = 0,
    val isCanonical: Boolean = false,
    val isRunning: Boolean = false,
)

@Serializable
data class AgentProfileDetails(
    val id: String,
    val description: String = "",
    val soul: String = "",
    val model: String = "",
    val provider: String = "",
    val enabledSkillCount: Int = 0,
    val totalSkillCount: Int = 0,
    val enabledToolsetCount: Int = 0,
    val mcpServerNames: List<String> = emptyList(),
)

@Serializable
data class GroupMemberStatus(
    val agentId: String,
    val displayName: String,
    val accentHex: Long = 0xFF60A5FA,
    val mood: BuddyMood = BuddyMood.IDLE,
    val buddyShape: BuddyShape = BuddyShape.defaultFor(agentId),
    val visorHex: Long = DEFAULT_BUDDY_VISOR_HEX,
)

@Serializable
data class GroupPendingRetryAction(
    val kind: String = "retry",
    val memberId: String,
    val taskId: String,
    val executionGeneration: Long = 1L,
)

@Serializable
data class GroupRoom(
    val id: String,
    val name: String,
    val memberIds: List<String>,
    val memberNames: List<String> = emptyList(),
    val lastPreview: String = "",
    val lastUpdatedLabel: String = "",
    val lastActiveIso: String? = null,
    val unreadCount: Int = 0,
    val isActive: Boolean = false,
    val latestSeq: Long = 0L,
    val authorityEpoch: String? = null,
    val driverStatus: String = "",
    val memberStatuses: List<GroupMemberStatus> = emptyList(),
    val pausedDiscussionEventId: String? = null,
    val pendingGroupRetries: List<GroupPendingRetryAction> = emptyList(),
    val groupLastError: String? = null,
    val queuedMessages: List<QueuedFollowUp> = emptyList(),
)

@Serializable
data class GroupRoomEvent(
    val seq: Long,
    val eventId: String,
    val kind: String,
    val actor: String,
    val text: String,
    val createdAt: String,
    val mentions: List<String> = emptyList(),
    val actorKind: String = "",
    val actorDisplayName: String = "",
    val passed: Boolean = false,
    val discussionEventId: String? = null,
    val activityStatus: String? = null,
    val reasonCode: String? = null,
    val attachments: List<ChatAttachment> = emptyList(),
)

@Serializable
data class HermesProject(
    val id: String,
    val label: String,
    val agentProfileId: String,
    val branch: String = "main",
    val sessionCount: Int = 0,
    val lastSessionId: String? = null,
    val lastPreview: String = "",
    val lastUpdatedLabel: String = "",
    val lastActiveIso: String? = null,
    val accentHex: Long = 0xFF60A5FA,
    val unreadCount: Int = 0,
    val path: String = "",
    val isAuto: Boolean = false,
    val isNoProject: Boolean = false,
    val totalTokens: Long = 0L,
    val totalCostUsd: Double = 0.0,
    val boardSlug: String? = null,
)

@Serializable
enum class RoutineStatus {
    ACTIVE,
    RUNNING,
    WARNING,
    ERROR,
    PAUSED,
    ;

    companion object {
        fun fromWire(
            status: String?,
            enabled: Boolean = true,
            isRunning: Boolean = false,
            hasError: Boolean = false,
        ): RoutineStatus {
            if (!enabled) return PAUSED
            if (isRunning) return RUNNING
            val norm = status?.trim()?.lowercase().orEmpty()
            return when {
                norm in setOf("running", "in_progress", "executing", "active_run") -> RUNNING
                norm in setOf("paused", "disabled", "stopped") -> PAUSED
                norm in setOf("error", "failed", "failure", "crashed") -> ERROR
                norm in setOf("warn", "warning", "degraded", "partial") -> WARNING
                hasError -> WARNING
                else -> ACTIVE
            }
        }
    }
}

@Serializable
data class RoutineRunRecord(
    val id: String,
    val startedAtLabel: String,
    val durationLabel: String = "",
    val status: RoutineStatus = RoutineStatus.ACTIVE,
    val summary: String = "",
    val sessionId: String? = null,
)

@Serializable
data class HermesRoutine(
    val id: String,
    val name: String,
    val schedule: String = "",
    val scheduleDisplay: String = "",
    val prompt: String = "",
    val agentProfileId: String = "default",
    val deliver: String = "",
    val isScriptOnly: Boolean = false,
    val enabled: Boolean = true,
    val status: RoutineStatus = RoutineStatus.ACTIVE,
    val nextRunLabel: String = "",
    val lastRunLabel: String = "",
    val lastSummary: String = "",
    val lastSessionId: String? = null,
    val projectId: String? = null,
    val recentRuns: List<RoutineRunRecord> = emptyList(),
)

@Serializable
enum class KanbanStage(
    val wireValue: String,
    val label: String,
) {
    RUNNING("running", "Running"),
    BLOCKED("blocked", "Blocked"),
    READY("ready", "Ready"),
    TODO("todo", "Todo"),
    REVIEW("review", "Review"),
    TRIAGE("triage", "Triage"),
    DONE("done", "Done"),
    ;

    companion object {
        val coreOrder: List<KanbanStage> = listOf(RUNNING, BLOCKED, READY, TODO, DONE)

        fun visibleStagesFor(tasks: List<KanbanTask>): List<KanbanStage> {
            val present = tasks.map { it.stage }.toSet()
            return buildList {
                add(RUNNING)
                add(BLOCKED)
                add(READY)
                add(TODO)
                if (REVIEW in present) add(REVIEW)
                if (TRIAGE in present) add(TRIAGE)
                add(DONE)
            }
        }

        fun fromWire(raw: String?): KanbanStage =
            when (raw?.trim()?.lowercase()) {
                "running", "in_progress", "in-progress", "active", "working", "executing" -> RUNNING
                "blocked", "stuck", "needs_input", "waiting" -> BLOCKED
                "ready", "queued", "scheduled" -> READY
                "review", "in_review", "in-review", "pr" -> REVIEW
                "triage", "inbox", "new" -> TRIAGE
                "done", "completed", "complete", "closed", "archived" -> DONE
                else -> TODO
            }
    }
}

@Serializable
data class KanbanTask(
    val id: String,
    val boardSlug: String = "",
    val title: String,
    val description: String = "",
    val stage: KanbanStage = KanbanStage.TODO,
    val agentProfileId: String = "default",
    val branch: String = "",
    val priority: String = "",
    val statusNote: String = "",
    val sessionId: String? = null,
    val updatedAtLabel: String = "",
)

@Serializable
data class KanbanBoardSummary(
    val slug: String,
    val name: String = slug,
    val taskCount: Int = 0,
    val projectId: String? = null,
    val projectName: String? = null,
    val defaultWorkdir: String? = null,
)

@Serializable
data class ProjectKanbanState(
    val boardSlug: String = "",
    val boardName: String = "",
    val tasks: List<KanbanTask> = emptyList(),
    val isLoading: Boolean = false,
    val isAvailable: Boolean = true,
    val errorMessage: String? = null,
) {
    val runningCount: Int get() = tasks.count { it.stage == KanbanStage.RUNNING }
    val blockedCount: Int get() = tasks.count { it.stage == KanbanStage.BLOCKED }
}

@Serializable
data class ProjectSessionSummary(
    val id: String,
    val title: String,
    val preview: String = "",
    val agentProfileId: String = "default",
    val lastActiveLabel: String = "",
    val branch: String = "main",
    val unreadCount: Int = 0,
    val isPinned: Boolean = false,
)

@Serializable
data class PinnedEntry(
    val key: String,
    val kind: HomeItemKind,
    val targetId: String,
) {
    companion object {
        fun keyFor(kind: HomeItemKind, targetId: String): String = "${kind.name.lowercase()}:$targetId"
    }
}

@Serializable
data class TalkAgentPreference(
    val agentId: String,
    val agentDisplayName: String,
)

@Serializable
data class ChatAttachment(
    val id: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val isImage: Boolean,
    val previewUri: String? = null,
    val stagedServerPath: String? = null,
    val localFilePath: String? = null,
)

@Serializable
data class ChatSession(
    val id: String,
    val kind: HomeItemKind,
    val targetId: String,
    val title: String,
    val subtitle: String = "",
    val agentProfileId: String = "default",
    val projectId: String? = null,
    val groupId: String? = null,
    val messages: List<ChatMessage> = emptyList(),
    val isStreaming: Boolean = false,
    val activeMood: BuddyMood = BuddyMood.IDLE,
    val activeThinkingText: String = "",
    val activeToolLabel: String? = null,
    val pendingApproval: ApprovalRequest? = null,
    val lastSeq: Long = 0L,
    val pendingClarify: ClarifyRequest? = null,
    val pendingSensitivePrompt: SensitivePromptRequest? = null,
    val stagedAttachments: List<ChatAttachment> = emptyList(),
    val groupMembers: List<GroupMemberStatus> = emptyList(),
    val pausedDiscussionEventId: String? = null,
    val pendingGroupRetries: List<GroupPendingRetryAction> = emptyList(),
    val groupLastError: String? = null,
    val queuedMessages: List<QueuedFollowUp> = emptyList(),
)

@Serializable
enum class MessageAuthor {
    USER,
    AGENT,
    SYSTEM,
}

@Serializable
enum class OutboxStatus {
    PENDING,
    FAILED,
    SENT,
}

@Serializable
data class MessageUsage(
    val inputTokens: Int = 0,
    val outputTokens: Int = 0,
    val costUsd: Double? = null,
    val durationSeconds: Double? = null,
)

@Serializable
data class ToolStep(
    val id: String,
    val name: String,
    val preview: String = "",
    val summary: String = "",
    val isRunning: Boolean = false,
    val durationSeconds: Double? = null,
    val riskFlagged: Boolean = false,
    val inlineDiff: String? = null,
    val imagePath: String? = null,
)

@Serializable
data class VoiceNoteData(
    val localAudioPath: String = "",
    val durationSeconds: Int = 0,
    val waveformBars: List<Float> = emptyList(),
    val isTranscribing: Boolean = false,
    val transcript: String? = null,
)

@Serializable
data class ChatMessage(
    val id: String,
    val author: MessageAuthor,
    val senderName: String = "",
    val senderAccentHex: Long = 0xFF60A5FA,
    val text: String,
    val timestampLabel: String = "",
    val thinkingText: String? = null,
    val toolSteps: List<ToolStep> = emptyList(),
    val resolvedApprovalSummary: String? = null,
    val isStreaming: Boolean = false,
    val attachments: List<ChatAttachment> = emptyList(),
    val isSteer: Boolean = false,
    val senderId: String = "",
    val seq: Long = 0L,
    val voiceNote: VoiceNoteData? = null,
    val isPendingSend: Boolean = false,
    val outboxStatus: OutboxStatus? = null,
    val outboxError: String? = null,
    val usage: MessageUsage? = null,
)

@Serializable
data class ApprovalRequest(
    val requestId: String,
    val rpcId: String? = null,
    val sessionId: String,
    val toolName: String,
    val command: String,
    val description: String = "",
    val path: String? = null,
    val host: String? = null,
    val risk: RiskLevel = RiskLevel.LOW,
    val choices: List<ApprovalChoice> = listOf(ApprovalChoice.ONCE, ApprovalChoice.SESSION, ApprovalChoice.DENY),
    val memberId: String? = null,
    val riskReason: String? = null,
) {
    /**
     * Safety guardrail: when risk == HIGH, NEVER offer "This session" or "Always" so a quick thumb
     * cannot rubber-stamp destructive commands. Only "Yes, this once" and "No" are exposed.
     */
    fun effectiveSecondaryChoices(): List<ApprovalChoice> =
        if (risk == RiskLevel.HIGH) {
            emptyList()
        } else {
            choices.filter { it == ApprovalChoice.SESSION || it == ApprovalChoice.ALWAYS }
        }
}

@Serializable
data class SyncWatermark(
    val sessionId: String,
    val lastSeq: Long,
    val replayEpoch: String? = null,
)

@Serializable
enum class AuthMode {
    NONE,
    SESSION_TOKEN,
    BASIC_PASSWORD,
    OAUTH_PKCE,
}

@Serializable
data class AuthSession(
    val serverUrl: String,
    val mode: AuthMode,
    val accessToken: String,
    val refreshToken: String? = null,
    val providerName: String? = null,
    val expiresAtEpochSec: Long? = null,
)

@Serializable
enum class PhoneCapabilityKind {
    ALARMS,
    TIMERS,
    REMINDERS,
    CALENDAR_QUERY,
}

@Serializable
data class PhoneCapabilityConfig(
    val enabledCapabilities: Set<PhoneCapabilityKind> = emptySet(),
    val deviceId: String = "",
    val pairedInstallId: String = "",
)

@Serializable
data class ConnectionTestFeedback(
    val message: String,
    val isError: Boolean = false,
)

@Serializable
data class SavedServerEntry(
    val serverUrl: String,
    val displayLabel: String = "",
    val lastConnectedAtMillis: Long = 0L,
)

@Serializable
sealed interface ConnectionState {
    @Serializable
    data object Disconnected : ConnectionState

    @Serializable
    data object Connecting : ConnectionState

    @Serializable
    data class Connected(
        val serverUrl: String,
        val serverVersion: String,
        val replayEpoch: String? = null,
    ) : ConnectionState

    @Serializable
    data class Error(
        val message: String,
    ) : ConnectionState
}

/**
 * Unified row model for the minimalist WhatsApp/Telegram-style Home list.
 */
data class HomeListItem(
    val key: String,
    val kind: HomeItemKind,
    val targetId: String,
    val title: String,
    val preview: String,
    val timestampLabel: String,
    val badgeText: String? = null,
    val unreadCount: Int = 0,
    val isPinned: Boolean = false,
    val hasPendingApproval: Boolean = false,
    val mood: BuddyMood = BuddyMood.IDLE,
    val accentHex: Long = 0xFF60A5FA,
    val secondaryAccentHex: Long = 0xFF60A5FA,
    val buddyShape: BuddyShape = BuddyShape.defaultFor(targetId),
    val secondaryBuddyShape: BuddyShape = BuddyShape.CIRCLE,
    val isMuted: Boolean = false,
    val draftPreview: String? = null,
    val visorHex: Long = DEFAULT_BUDDY_VISOR_HEX,
    val secondaryVisorHex: Long = DEFAULT_BUDDY_VISOR_HEX,
    val lastActivityEpochMillis: Long = 0L,
)

/**
 * Sorts Home items with pinned rows at the top and all rows ordered strictly by most recent
 * activity first (regardless of whether an item is an agent, group, or project).
 */
fun sortHomeItems(
    items: List<HomeListItem>,
    filter: HomeFilter,
    query: String,
): List<HomeListItem> {
    val trimmed = query.trim().lowercase()
    return items
        .asSequence()
        .filter { item ->
            when (filter) {
                HomeFilter.ALL -> true
                HomeFilter.AGENTS -> item.kind == HomeItemKind.AGENT
                HomeFilter.GROUPS -> item.kind == HomeItemKind.GROUP
                HomeFilter.PROJECTS -> item.kind == HomeItemKind.PROJECT
                HomeFilter.ROUTINES -> false
            }
        }
        .filter { item ->
            trimmed.isEmpty() ||
                item.title.lowercase().contains(trimmed) ||
                item.preview.lowercase().contains(trimmed) ||
                (item.badgeText?.lowercase()?.contains(trimmed) == true)
        }
        .sortedWith(
            compareByDescending<HomeListItem> { it.isPinned }
                .thenByDescending { it.lastActivityEpochMillis },
        )
        .toList()
}

data class ResolvedGroupDuo(
    val primaryAccentHex: Long,
    val secondaryAccentHex: Long,
    val primaryVisorHex: Long,
    val secondaryVisorHex: Long,
    val primaryShape: BuddyShape,
    val secondaryShape: BuddyShape,
    val primaryMood: BuddyMood,
    val secondaryMood: BuddyMood,
)

/**
 * Resolves the two featured Buddies for a Group's [GroupDuoBuddy] avatar consistently across
 * Home, Chat header, Empty Chat, and Group Manage screens.
 *
 * - Matches each member against [allAgents] case-insensitively by `id` or `displayName` so real
 *   silhouettes (e.g. `BuddyShape.CAT` for Winpos) are never lost.
 * - If a member's name or id matches [groupTitle], prioritizes that namesake Buddy as `primary`
 *   so the group's signature silhouette is always prominently displayed.
 */
fun resolveGroupDuo(
    groupTitle: String,
    memberIds: List<String>,
    memberStatuses: List<GroupMemberStatus>,
    allAgents: List<AgentProfile>,
    fallbackMood: BuddyMood = BuddyMood.IDLE,
    seedId: String = "",
): ResolvedGroupDuo {
    val agentsById = allAgents.associateBy { it.id.lowercase() }
    val agentsByName = allAgents.associateBy { it.displayName.trim().lowercase() }

    data class MemberEntry(
        val id: String,
        val status: GroupMemberStatus?,
        val agent: AgentProfile?,
    )

    val combinedIds = buildList<String> {
        memberStatuses.forEach { st ->
            if (st.agentId.isNotBlank() && none { it.equals(st.agentId, ignoreCase = true) }) {
                add(st.agentId)
            }
        }
        memberIds.forEach { id ->
            if (id.isNotBlank() && none { it.equals(id, ignoreCase = true) }) {
                add(id)
            }
        }
    }
    val statusById = memberStatuses.associateBy { it.agentId.lowercase() }
    val entries = combinedIds.map { rawId ->
        val key = rawId.lowercase()
        val st = statusById[key]
        val agent = agentsById[key]
            ?: st?.displayName?.trim()?.lowercase()?.let { agentsByName[it] }
            ?: agentsByName[key]
        MemberEntry(id = rawId, status = st, agent = agent)
    }

    val normalizedTitle = groupTitle.trim().lowercase()
    val namesakeIdx = if (normalizedTitle.isNotEmpty()) {
        entries.indexOfFirst { entry ->
            entry.id.lowercase() == normalizedTitle ||
                entry.agent?.displayName?.trim()?.lowercase() == normalizedTitle ||
                entry.status?.displayName?.trim()?.lowercase() == normalizedTitle
        }
    } else {
        -1
    }
    val ordered = if (namesakeIdx > 0) {
        buildList {
            add(entries[namesakeIdx])
            entries.forEachIndexed { idx, entry -> if (idx != namesakeIdx) add(entry) }
        }
    } else {
        entries
    }

    val first = ordered.getOrNull(0)
    val second = ordered.getOrNull(1)
    return ResolvedGroupDuo(
        primaryAccentHex = first?.agent?.accentHex ?: first?.status?.accentHex ?: 0xFF60A5FA,
        secondaryAccentHex = second?.agent?.accentHex ?: second?.status?.accentHex ?: 0xFFA78BFA,
        primaryVisorHex = first?.agent?.visorHex ?: first?.status?.visorHex ?: DEFAULT_BUDDY_VISOR_HEX,
        secondaryVisorHex = second?.agent?.visorHex ?: second?.status?.visorHex ?: DEFAULT_BUDDY_VISOR_HEX,
        primaryShape = first?.agent?.buddyShape
            ?: first?.status?.buddyShape
            ?: BuddyShape.defaultFor(first?.id ?: seedId.ifBlank { groupTitle }),
        secondaryShape = second?.agent?.buddyShape
            ?: second?.status?.buddyShape
            ?: BuddyShape.defaultFor(second?.id ?: "${seedId.ifBlank { groupTitle }}:2"),
        primaryMood = first?.status?.mood ?: fallbackMood,
        secondaryMood = second?.status?.mood ?: BuddyMood.IDLE,
    )
}
