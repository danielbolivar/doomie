package dev.hermes.android.core.protocol

import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.GroupRoom
import dev.hermes.android.core.model.HermesProject
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

val HermesJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = false
    isLenient = true
}

@Serializable
data class HealthResponse(
    val ok: Boolean = false,
    val version: String = "",
    val displayVersion: String = "",
    val commit: String = "",
    @SerialName("auth_required")
    val authRequired: Boolean = false,
)

@Serializable
data class AuthProviderDto(
    val name: String,
    @SerialName("display_name")
    val displayName: String = name,
    @SerialName("supports_password")
    val supportsPassword: Boolean = false,
)

@Serializable
data class AuthProvidersResponse(
    val providers: List<AuthProviderDto> = emptyList(),
)

@Serializable
data class WsTicketResponse(
    val ticket: String = "",
    @SerialName("ttl_seconds")
    val ttlSeconds: Int = 30,
)

@Serializable
data class JsonRpcRequest(
    val jsonrpc: String = "2.0",
    val id: Long,
    val method: String,
    val params: JsonElement? = null,
)

@Serializable
data class JsonRpcClientReply(
    val jsonrpc: String = "2.0",
    val id: String,
    val result: JsonElement,
)

@Serializable
data class JsonRpcError(
    val code: Int,
    val message: String,
    val data: JsonElement? = null,
)

@Serializable
data class JsonRpcEnvelope(
    val jsonrpc: String = "2.0",
    val id: JsonElement? = null,
    val method: String? = null,
    val params: JsonElement? = null,
    val result: JsonElement? = null,
    val error: JsonRpcError? = null,
)

@Serializable
data class ClientInfoDto(
    val name: String = "hermes-android",
    val version: String = "0.1.0",
    val kind: String = "android",
)

@Serializable
data class ClientCapabilitiesParams(
    @SerialName("server_requests")
    val serverRequests: Boolean = true,
    val client: ClientInfoDto = ClientInfoDto(),
)

@Serializable
data class PromptSubmitParams(
    @SerialName("session_id")
    val sessionId: String,
    val profile: String,
    val text: String,
    @SerialName("voice_turn")
    val voiceTurn: Boolean = false,
)

@Serializable
data class SessionControlParams(
    @SerialName("session_id")
    val sessionId: String,
    val text: String? = null,
)

@Serializable
data class ApprovalRespondParams(
    @SerialName("request_id")
    val requestId: String,
    val decision: String,
)

@Serializable
data class SessionCreateParams(
    val profile: String,
    val source: String = "android",
    val title: String? = null,
)

@Serializable
data class GroupSendParams(
    @SerialName("group_id")
    val groupId: String,
    val text: String,
)

@Serializable
data class ProjectsTreeParams(
    val profile: String? = null,
    @SerialName("preview_limit")
    val previewLimit: Int = 3,
    @SerialName("pinned_ids")
    val pinnedIds: List<String> = emptyList(),
)

@Serializable
data class ProjectSessionsParams(
    @SerialName("project_id")
    val projectId: String,
    val cursor: String? = null,
    @SerialName("pinned_ids")
    val pinnedIds: List<String> = emptyList(),
)

@Serializable
data class ProfileLastSessionDto(
    val id: String? = null,
    val title: String? = null,
    val preview: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null,
)

@Serializable
data class ProfileDto(
    val name: String,
    @SerialName("display_name")
    val displayName: String? = null,
    val description: String = "",
    val model: String = "",
    val provider: String = "",
    @SerialName("skill_count")
    val skillCount: Int = 0,
    @SerialName("last_session")
    val lastSession: ProfileLastSessionDto? = null,
    @SerialName("ui_meta")
    val uiMeta: JsonObject? = null,
) {
    fun toDomain(index: Int): AgentProfile {
        val accents = listOf(0xFF46DCA8, 0xFF60A5FA, 0xFFF0B45A, 0xFFA78BFA)
        return AgentProfile(
            id = name,
            displayName = displayName?.takeIf { it.isNotBlank() }
                ?: name.replaceFirstChar { it.uppercase() },
            description = description,
            model = model,
            provider = provider,
            skillCount = skillCount,
            accentHex = accents[index % accents.size],
            mood = BuddyMood.IDLE,
            lastSessionId = lastSession?.id,
            lastPreview = lastSession?.preview?.takeIf { it.isNotBlank() }
                ?: description.ifBlank { "Ready to chat" },
            lastUpdatedLabel = lastSession?.updatedAt?.take(10) ?: "Now",
        )
    }
}

@Serializable
data class GroupSummaryDto(
    val id: String,
    val name: String = "Group",
    val members: List<String> = emptyList(),
    @SerialName("last_message")
    val lastMessage: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null,
) {
    fun toDomain(): GroupRoom =
        GroupRoom(
            id = id,
            name = name,
            memberIds = members,
            memberNames = members.map { it.replaceFirstChar { c -> c.uppercase() } },
            lastPreview = lastMessage?.takeIf { it.isNotBlank() }
                ?: "${members.size} agents in room",
            lastUpdatedLabel = updatedAt?.take(10) ?: "Now",
        )
}

@Serializable
data class ProjectSessionPreviewDto(
    val id: String,
    val title: String? = null,
    val preview: String? = null,
)

@Serializable
data class ProjectTreeNodeDto(
    val id: String,
    val label: String,
    val profile: String = "default",
    val branch: String = "main",
    val sessionCount: Int = 0,
    val lastActive: String? = null,
    val previewSessions: List<ProjectSessionPreviewDto> = emptyList(),
) {
    fun toDomain(index: Int): HermesProject {
        val accents = listOf(0xFF46DCA8, 0xFF60A5FA, 0xFFF0B45A)
        val firstSession = previewSessions.firstOrNull()
        return HermesProject(
            id = id,
            label = label,
            agentProfileId = profile,
            branch = branch,
            sessionCount = sessionCount,
            lastSessionId = firstSession?.id,
            lastPreview = firstSession?.preview
                ?: firstSession?.title
                ?: "$sessionCount sessions",
            lastUpdatedLabel = lastActive?.take(10) ?: "Recent",
            accentHex = accents[index % accents.size],
        )
    }
}
