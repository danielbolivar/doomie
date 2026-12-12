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

@Serializable
enum class HomeFilter {
    ALL,
    AGENTS,
    GROUPS,
    PROJECTS,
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
data class AgentProfile(
    val id: String,
    val displayName: String,
    val description: String = "",
    val model: String = "",
    val provider: String = "",
    val skillCount: Int = 0,
    val accentHex: Long = 0xFF46DCA8,
    val mood: BuddyMood = BuddyMood.IDLE,
    val lastSessionId: String? = null,
    val lastPreview: String = "",
    val lastUpdatedLabel: String = "",
    val unreadCount: Int = 0,
    val hasPendingApproval: Boolean = false,
)

@Serializable
data class GroupRoom(
    val id: String,
    val name: String,
    val memberIds: List<String>,
    val memberNames: List<String> = emptyList(),
    val lastPreview: String = "",
    val lastUpdatedLabel: String = "",
    val unreadCount: Int = 0,
    val isActive: Boolean = false,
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
    val accentHex: Long = 0xFF46DCA8,
    val unreadCount: Int = 0,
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
)

@Serializable
enum class MessageAuthor {
    USER,
    AGENT,
    SYSTEM,
}

@Serializable
data class ToolStep(
    val id: String,
    val name: String,
    val preview: String = "",
    val summary: String = "",
    val isRunning: Boolean = false,
    val durationSeconds: Double? = null,
    val riskFlagged: Boolean = false,
)

@Serializable
data class ChatMessage(
    val id: String,
    val author: MessageAuthor,
    val senderName: String = "",
    val senderAccentHex: Long = 0xFF46DCA8,
    val text: String,
    val timestampLabel: String = "",
    val thinkingText: String? = null,
    val toolSteps: List<ToolStep> = emptyList(),
    val resolvedApprovalSummary: String? = null,
    val isStreaming: Boolean = false,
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
) {
    /**
     * Safety guardrail: when risk == HIGH, NEVER offer "Always" so a quick thumb cannot
     * rubber-stamp destructive commands permanently.
     */
    fun effectiveSecondaryChoices(): List<ApprovalChoice> =
        choices.filter { choice ->
            when (choice) {
                ApprovalChoice.ONCE, ApprovalChoice.DENY -> false
                ApprovalChoice.ALWAYS -> risk != RiskLevel.HIGH
                ApprovalChoice.SESSION -> true
            }
        }
}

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
    val accentHex: Long = 0xFF46DCA8,
    val secondaryAccentHex: Long = 0xFF60A5FA,
)

/**
 * Sorts Home items with pinned rows grouped cleanly at the top while preserving original order
 * within each group.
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
            }
        }
        .filter { item ->
            trimmed.isEmpty() ||
                item.title.lowercase().contains(trimmed) ||
                item.preview.lowercase().contains(trimmed) ||
                (item.badgeText?.lowercase()?.contains(trimmed) == true)
        }
        .sortedByDescending { it.isPinned }
        .toList()
}
