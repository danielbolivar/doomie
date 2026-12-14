@file:OptIn(ExperimentalSerializationApi::class)

package dev.hermes.android.core.protocol

import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.AgentSessionSummary
import dev.hermes.android.core.model.ApprovalRequest
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.ChatAttachment
import dev.hermes.android.core.model.ClarifyRequest
import dev.hermes.android.core.model.GroupMemberStatus
import dev.hermes.android.core.model.GroupPendingRetryAction
import dev.hermes.android.core.model.GroupRoom
import dev.hermes.android.core.model.GroupRoomEvent
import dev.hermes.android.core.model.HermesProject
import dev.hermes.android.core.model.ProjectSessionSummary
import dev.hermes.android.core.model.SensitivePromptRequest
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonNames
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.time.Instant
import java.util.UUID
import kotlin.math.abs

val HermesJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = false
    isLenient = true
}

/**
 * Accepts JSON string (ISO-8601) OR JSON number (epoch seconds/millis) without failing decoding.
 */
object FlexibleTimestampSerializer : KSerializer<String?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleTimestamp", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: String?) {
        if (value == null) {
            if (encoder is JsonEncoder) {
                encoder.encodeJsonElement(JsonNull)
            } else {
                encoder.encodeNull()
            }
        } else {
            encoder.encodeString(value)
        }
    }

    override fun deserialize(decoder: Decoder): String? {
        val jsonDecoder = decoder as? JsonDecoder
            ?: return if (decoder.decodeNotNullMark()) decoder.decodeString() else {
                decoder.decodeNull()
                null
            }
        val element = jsonDecoder.decodeJsonElement()
        if (element is JsonNull) return null
        val primitive = element as? JsonPrimitive ?: return element.toString()
        if (primitive.isString) {
            return primitive.content.trim().takeIf { it.isNotEmpty() }
        }
        val numeric = primitive.doubleOrNull ?: return primitive.content
        val epochMillis = if (abs(numeric) >= 100_000_000_000.0) {
            numeric.toLong()
        } else {
            (numeric * 1000.0).toLong()
        }
        return runCatching { Instant.ofEpochMilli(epochMillis).toString() }
            .getOrElse { primitive.content }
    }
}

@Serializable
data class GroupMemberDto(
    val id: String,
    val displayName: String,
    val accentHex: Long = 0xFF60A5FA,
    val mood: BuddyMood = BuddyMood.IDLE,
) {
    fun toDomain(index: Int = 0): GroupMemberStatus {
        val accents = listOf(0xFF60A5FA, 0xFFA78BFA, 0xFFF0B45A, 0xFFF472B6)
        return GroupMemberStatus(
            agentId = id,
            displayName = displayName,
            accentHex = if (accentHex != 0xFF60A5FA) accentHex else accents[index % accents.size],
            mood = mood,
        )
    }
}

object GroupMemberListSerializer : KSerializer<List<GroupMemberDto>> {
    private val delegate = ListSerializer(JsonElement.serializer())
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: List<GroupMemberDto>) {
        val jsonEncoder = encoder as? JsonEncoder
        if (jsonEncoder != null) {
            val arr = JsonArray(
                value.map { member ->
                    buildJsonObject {
                        put("id", member.id)
                        put("display_name", member.displayName)
                        put("accent_hex", member.accentHex)
                        put("mood", member.mood.name.lowercase())
                    }
                },
            )
            jsonEncoder.encodeJsonElement(arr)
        } else {
            encoder.encodeSerializableValue(ListSerializer(GroupMemberDto.serializer()), value)
        }
    }

    override fun deserialize(decoder: Decoder): List<GroupMemberDto> {
        val jsonDecoder = decoder as? JsonDecoder
            ?: return decoder.decodeSerializableValue(ListSerializer(GroupMemberDto.serializer()))
        val elem = jsonDecoder.decodeJsonElement()
        val array = elem as? JsonArray ?: return emptyList()
        val accents = listOf(0xFF60A5FA, 0xFFA78BFA, 0xFFF0B45A, 0xFFF472B6)
        return array.mapIndexedNotNull { idx, item ->
            when (item) {
                is JsonPrimitive -> {
                    val id = item.contentOrNull?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapIndexedNotNull null
                    GroupMemberDto(
                        id = id,
                        displayName = id.replaceFirstChar { it.uppercase() },
                        accentHex = accents[idx % accents.size],
                    )
                }

                is JsonObject -> {
                    val id = listOf("agent_id", "id", "member_id", "name", "profile")
                        .firstNotNullOfOrNull { k -> (item[k] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() } }
                        ?: return@mapIndexedNotNull null
                    val displayName = listOf("display_name", "displayName", "name")
                        .firstNotNullOfOrNull { k -> (item[k] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() } }
                        ?: id.replaceFirstChar { it.uppercase() }
                    val accent = (item["accent_hex"] as? JsonPrimitive)?.longOrNull
                        ?: (item["accentHex"] as? JsonPrimitive)?.longOrNull
                        ?: accents[idx % accents.size]
                    val moodRaw = (item["mood"] as? JsonPrimitive)?.contentOrNull
                        ?: (item["status"] as? JsonPrimitive)?.contentOrNull
                    val mood = when (moodRaw?.trim()?.lowercase()) {
                        "thinking", "busy", "running" -> BuddyMood.THINKING
                        "using_tool", "tool" -> BuddyMood.USING_TOOL
                        "waiting_approval", "approval" -> BuddyMood.WAITING_APPROVAL
                        "speaking", "streaming" -> BuddyMood.SPEAKING
                        "sleeping", "offline" -> BuddyMood.SLEEPING
                        else -> BuddyMood.IDLE
                    }
                    GroupMemberDto(
                        id = id,
                        displayName = displayName,
                        accentHex = accent,
                        mood = mood,
                    )
                }

                else -> null
            }
        }
    }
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
data class AuthTokenResponse(
    @JsonNames("access_token", "token", "session_token")
    val accessToken: String = "",
    @SerialName("refresh_token")
    val refreshToken: String? = null,
    @SerialName("token_type")
    val tokenType: String = "Bearer",
    @JsonNames("expires_at", "expiresAt")
    val expiresAt: Long? = null,
    val provider: String? = null,
    @SerialName("user_id")
    val userId: String? = null,
)

@Serializable
data class LeaseResponse(
    val ok: Boolean = true,
    val lease: String = "",
    val active: Boolean = true,
)

@Serializable
data class TranscribeBatchResponse(
    val transcript: String = "",
    val provider: String = "",
)

@Serializable
data class SpeakFallbackResponse(
    @JsonNames("data_url", "dataUrl", "audio_url")
    val dataUrl: String = "",
    @SerialName("mime_type")
    val mimeType: String = "audio/mpeg",
)

@Serializable
data class FileUploadResponse(
    val ok: Boolean = false,
    val path: String = "",
    val size: Long = 0L,
    @SerialName("staged_upload")
    val stagedUpload: JsonElement? = null,
)

@Serializable
data class ConnectorSetupResponse(
    @SerialName("protocol_version")
    val protocolVersion: Int = 2,
    val profiles: List<String> = emptyList(),
    @SerialName("plugin_version")
    val pluginVersion: String = "",
)

@Serializable
data class ConnectorPairResponse(
    @SerialName("install_key")
    val installKey: String = "",
    @SerialName("install_id")
    val installId: String = "",
    @SerialName("preview_key")
    val previewKey: String = "",
    @SerialName("relay_url")
    val relayUrl: String = "",
    val source: String = "",
    @SerialName("notifications_ready")
    val notificationsReady: Boolean = false,
    @SerialName("device_token")
    val deviceToken: String? = null,
)

@Serializable
data class DeviceRegistrationResponse(
    val ok: Boolean = true,
    @SerialName("device_id")
    val deviceId: String = "",
    @SerialName("device_token")
    val deviceToken: String? = null,
    val capabilities: List<String> = emptyList(),
)

@Serializable
data class PendingDeviceRequestDto(
    @JsonNames("request_id", "id")
    val requestId: String,
    @JsonNames("tool", "tool_name", "capability", "operation")
    val toolName: String,
    @JsonNames("params", "arguments")
    val params: JsonObject = JsonObject(emptyMap()),
    @SerialName("profile")
    val profile: String? = null,
    @SerialName("expires_at")
    val expiresAt: Long? = null,
    val lease: String? = null,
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
    val name: String = "doomie-android",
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
data class ClientHelloParams(
    val capabilities: ClientCapabilitiesParams = ClientCapabilitiesParams(),
    @SerialName("replay_epoch")
    val replayEpoch: String? = null,
    val watermarks: Map<String, Long> = emptyMap(),
    @SerialName("session_profiles")
    val sessionProfiles: Map<String, String> = emptyMap(),
)

@Serializable
data class PromptSubmitParams(
    @SerialName("session_id")
    val sessionId: String,
    val profile: String,
    val text: String,
    @SerialName("submission_id")
    val submissionId: String = UUID.randomUUID().toString(),
    @SerialName("voice_turn")
    val voiceTurn: Boolean = false,
    @SerialName("clarify_batch")
    val clarifyBatch: Boolean = true,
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
    val source: String = "gui",
    val title: String? = null,
    val hidden: Boolean = false,
    @SerialName("request_id")
    val requestId: String? = null,
    @SerialName("follow_profile_config")
    val followProfileConfig: Boolean = true,
)

@Serializable
data class GroupMemberTargetDto(
    val kind: String = "local",
    val profile: String,
)

@Serializable
data class GroupMemberInputDto(
    @SerialName("member_id")
    val memberId: String,
    val profile: String,
    val handle: String,
    @SerialName("display_name")
    val displayName: String? = null,
    val target: GroupMemberTargetDto = GroupMemberTargetDto(kind = "local", profile = profile),
)

@Serializable
data class GroupCreateParams(
    @SerialName("room_id")
    val roomId: String,
    val name: String,
    val members: List<GroupMemberInputDto>,
    val profile: String? = null,
)

@Serializable
data class GroupContextParams(
    @SerialName("room_id")
    val roomId: String,
    @SerialName("event_id")
    val eventId: String,
    val purpose: String,
    val notes: String,
    val profile: String? = null,
)

@Serializable
data class GroupAttachmentManifestDto(
    @SerialName("attachment_id")
    val attachmentId: String,
    val kind: String,
    val name: String,
    val size: Long,
    val mime: String,
)

@Serializable
data class GroupMessagePayloadDto(
    val text: String,
    @SerialName("thread_id")
    val threadId: String,
    val attachments: List<GroupAttachmentManifestDto>? = null,
)

@Serializable
data class GroupSendParams(
    @SerialName("room_id")
    val roomId: String,
    @SerialName("event_id")
    val eventId: String,
    val payload: GroupMessagePayloadDto,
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
    val profile: String? = null,
    @SerialName("session_limit")
    val sessionLimit: Int = 50,
    val cursor: String? = null,
    @SerialName("pinned_ids")
    val pinnedIds: List<String> = emptyList(),
)

@Serializable
data class ProfileLastSessionDto(
    val id: String? = null,
    @JsonNames("resolved_id", "resolvedId")
    val resolvedId: String? = null,
    @JsonNames("root_title", "rootTitle")
    val rootTitle: String? = null,
    val title: String? = null,
    val preview: String? = null,
    @JsonNames("started_at", "startedAt")
    @Serializable(with = FlexibleTimestampSerializer::class)
    val startedAt: String? = null,
    @JsonNames("last_active", "lastActive", "updated_at", "updatedAt")
    @Serializable(with = FlexibleTimestampSerializer::class)
    val updatedAt: String? = null,
    @JsonNames("message_count", "messageCount")
    val messageCount: Int = 0,
    @JsonNames("live_message_count", "liveMessageCount")
    val liveMessageCount: Int? = null,
) {
    val effectiveId: String?
        get() = resolvedId?.trim()?.takeIf { it.isNotEmpty() }
            ?: id?.trim()?.takeIf { it.isNotEmpty() }

    val effectiveMessageCount: Int
        get() = liveMessageCount ?: messageCount
}

@Serializable
data class ProfileDto(
    val name: String,
    @JsonNames("display_name", "displayName")
    val displayName: String? = null,
    val description: String = "",
    val model: String = "",
    val provider: String = "",
    @JsonNames("skill_count", "skillCount")
    val skillCount: Int = 0,
    @JsonNames("has_avatar", "hasAvatar")
    val hasAvatar: Boolean = false,
    @JsonNames("avatar_data_url", "avatarDataUrl")
    val avatarDataUrl: String? = null,
    @JsonNames("canonical_session", "canonicalSession")
    val canonicalSession: ProfileLastSessionDto? = null,
    @JsonNames("last_session", "lastSession")
    val lastSession: ProfileLastSessionDto? = null,
    @JsonNames("ui_meta", "uiMeta")
    val uiMeta: JsonObject? = null,
) {
    fun toDomain(index: Int): AgentProfile {
        val accents = listOf(0xFF60A5FA, 0xFFA78BFA, 0xFFF0B45A, 0xFFF472B6, 0xFF2DD4BF, 0xFF818CF8)
        val botsMeta = uiMeta?.get("hermes-bots") as? JsonObject
        val botTitle = (botsMeta?.get("title") as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedName = botTitle
            ?: displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: if (name.equals("default", ignoreCase = true)) {
                "Hermes"
            } else {
                name.replaceFirstChar { it.uppercase() }
            }
        val metaAccentRaw = listOf("accent", "color", "accentHex")
            .firstNotNullOfOrNull { key ->
                (botsMeta?.get(key) as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            }
        val resolvedAccent = parseHexColorLong(metaAccentRaw) ?: accents[index % accents.size]
        val metaVisorRaw = listOf("visor", "visorHex", "visorColor", "visor_color")
            .firstNotNullOfOrNull { key ->
                (botsMeta?.get(key) as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            }
        val resolvedVisor = parseHexColorLong(metaVisorRaw) ?: dev.hermes.android.core.model.DEFAULT_BUDDY_VISOR_HEX
        val metaShapeRaw = listOf("buddyShape", "buddy_shape", "shape")
            .firstNotNullOfOrNull { key ->
                (botsMeta?.get(key) as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            }
        val resolvedShape = dev.hermes.android.core.model.BuddyShape.fromWire(metaShapeRaw)
            ?: dev.hermes.android.core.model.BuddyShape.defaultFor(name)

        // Canonical "Bot Chat" is the forever-chat shared across Desktop, Webapp, mobile,
        // and all `deliver: bot-chat` routines/briefs. Always prefer it over transient sessions.
        val canonicalId = canonicalSession?.effectiveId
        val primarySession = canonicalSession ?: lastSession
        val resolvedUpdatedAt = canonicalSession?.updatedAt
            ?: lastSession?.updatedAt
        val resolvedPreview = canonicalSession?.preview?.takeIf { it.isNotBlank() }
            ?.let { dev.hermes.android.core.model.PreviewTextFormatter.stripMarkdown(it) }
            ?.takeIf { it.isNotBlank() }
            ?: lastSession?.preview?.takeIf { it.isNotBlank() }
                ?.let { dev.hermes.android.core.model.PreviewTextFormatter.stripMarkdown(it) }
                ?.takeIf { it.isNotBlank() }
            ?: description.ifBlank { "Ready to chat" }

        return AgentProfile(
            id = name,
            displayName = resolvedName,
            description = description,
            model = model,
            provider = provider,
            skillCount = skillCount,
            accentHex = resolvedAccent,
            visorHex = resolvedVisor,
            mood = BuddyMood.IDLE,
            lastSessionId = canonicalId ?: lastSession?.effectiveId,
            lastPreview = resolvedPreview,
            lastUpdatedLabel = dev.hermes.android.core.model.TimestampFormat.formatSmartTimestamp(resolvedUpdatedAt),
            hasAvatar = hasAvatar,
            avatarDataUrl = avatarDataUrl,
            buddyShape = resolvedShape,
            canonicalSessionId = canonicalId,
            lastActiveIso = resolvedUpdatedAt,
            canonicalMessageCount = primarySession?.effectiveMessageCount ?: 0,
        )
    }

    companion object {
        internal fun parseHexColorLong(raw: String?): Long? {
            if (raw.isNullOrBlank()) return null
            val cleaned = raw.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
            return when (cleaned.length) {
                6 -> cleaned.toLongOrNull(16)?.let { 0xFF000000L or it }
                8 -> cleaned.toLongOrNull(16)
                else -> null
            }
        }
    }
}

@Serializable
data class GroupSummaryDto(
    @JsonNames("id", "room_id")
    val id: String,
    val name: String = "Group",
    @Serializable(with = GroupMemberListSerializer::class)
    val members: List<GroupMemberDto> = emptyList(),
    @JsonNames("last_message", "lastMessage", "preview")
    val lastMessage: String? = null,
    @JsonNames("updated_at", "updatedAt")
    @Serializable(with = FlexibleTimestampSerializer::class)
    val updatedAt: String? = null,
    @JsonNames("latest_seq", "latestSeq")
    val latestSeq: Long? = null,
    @JsonNames("authority_epoch", "authorityEpoch")
    val authorityEpoch: String? = null,
    @JsonNames("driver_status", "driverStatus")
    val driverStatus: String? = null,
) {
    fun toDomain(): GroupRoom =
        GroupRoom(
            id = id,
            name = name,
            memberIds = members.map { it.id },
            memberNames = members.map { it.displayName },
            lastPreview = lastMessage?.takeIf { it.isNotBlank() }
                ?: "${members.size} agents in room",
            lastUpdatedLabel = dev.hermes.android.core.model.TimestampFormat.formatSmartTimestamp(updatedAt),
            lastActiveIso = updatedAt,
            latestSeq = latestSeq ?: 0L,
            authorityEpoch = authorityEpoch,
            driverStatus = driverStatus.orEmpty(),
            memberStatuses = members.mapIndexed { idx, m -> m.toDomain(idx) },
        )
}

@Serializable
data class GroupRoomEventDto(
    val seq: Long = 0L,
    @JsonNames("event_id", "eventId", "id")
    val eventId: String = "",
    val kind: String = "message",
    val actor: JsonElement? = null,
    val payload: JsonObject? = null,
    val text: String? = null,
    @JsonNames("created_at", "createdAt")
    @Serializable(with = FlexibleTimestampSerializer::class)
    val createdAt: String? = null,
    val mentions: List<String> = emptyList(),
) {
    fun toDomain(): GroupRoomEvent {
        val resolvedText = text
            ?: (payload?.get("text") as? JsonPrimitive)?.contentOrNull
            ?: ""
        val resolvedMentions = mentions.ifEmpty {
            (payload?.get("mentions") as? JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
                .orEmpty()
        }
        val payloadMemberId = (payload?.get("member_id") as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        val passed = (payload?.get("passed") as? JsonPrimitive)?.contentOrNull?.toBooleanStrictOrNull() == true
        var actorId = ""
        var actorKind = ""
        var actorDisplayName = ""
        when (actor) {
            is JsonPrimitive -> {
                actorId = actor.contentOrNull?.trim().orEmpty()
            }
            is JsonObject -> {
                actorKind = (actor["kind"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                actorDisplayName = (actor["display_name"] as? JsonPrimitive)?.contentOrNull?.trim()
                    ?: (actor["displayName"] as? JsonPrimitive)?.contentOrNull?.trim()
                    ?: (actor["name"] as? JsonPrimitive)?.contentOrNull?.trim()
                    ?: ""
                actorId = (actor["profile"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                    ?: (actor["member_id"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                    ?: (actor["id"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                    ?: ""
            }
            else -> Unit
        }
        if ((actorId.isBlank() || actorKind.equals("gateway", ignoreCase = true)) && payloadMemberId.isNotBlank()) {
            actorId = payloadMemberId
        }
        val discussionEventId = payload?.jsonString("discussion_event_id", "discussionEventId")
        val activityStatus = payload?.jsonString("status")
        val reasonCode = payload?.jsonString("reason_code", "reasonCode")
        val resolvedAttachments = (payload?.get("attachments") as? JsonArray)
            ?.mapNotNull { elem ->
                val obj = elem as? JsonObject ?: return@mapNotNull null
                val attId = obj.jsonString("attachment_id", "attachmentId", "id")?.takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                val attName = obj.jsonString("name")?.takeIf { it.isNotBlank() } ?: "attachment"
                val attMime = obj.jsonString("mime", "mime_type", "mimeType")?.takeIf { it.isNotBlank() }
                    ?: "application/octet-stream"
                val attKind = obj.jsonString("kind")?.lowercase().orEmpty()
                val attSize = (obj["size"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: 0L
                ChatAttachment(
                    id = attId,
                    name = attName,
                    mimeType = attMime,
                    sizeBytes = attSize,
                    isImage = attKind == "image" || attMime.startsWith("image/", ignoreCase = true),
                    stagedServerPath = attId,
                )
            }
            .orEmpty()
        return GroupRoomEvent(
            seq = seq,
            eventId = eventId.ifBlank { "ev-$seq" },
            kind = kind,
            actor = actorId,
            text = resolvedText,
            createdAt = createdAt ?: "",
            mentions = resolvedMentions,
            actorKind = actorKind,
            actorDisplayName = actorDisplayName,
            passed = passed,
            discussionEventId = discussionEventId,
            activityStatus = activityStatus,
            reasonCode = reasonCode,
            attachments = resolvedAttachments,
        )
    }
}

data class GroupMemberActivity(
    val memberId: String,
    val status: String,
    val tool: String? = null,
    val threadId: String? = null,
    val roundIndex: Int? = null,
)

data class GroupPendingApprovalAction(
    val memberId: String,
    val taskId: String? = null,
    val executionGeneration: Long = 1L,
    val requestId: String? = null,
    val sessionId: String? = null,
)

data class GroupStateSnapshot(
    val working: Boolean = false,
    val blocked: Boolean = false,
    val running: Boolean = false,
    val lastError: String? = null,
    val maxContinues: Int? = null,
    val maxRounds: Int? = null,
    val revision: Long? = null,
    val latestSeq: Long? = null,
    val memberActivity: List<GroupMemberActivity> = emptyList(),
    val pendingRetries: List<GroupPendingRetryAction> = emptyList(),
    val pendingApprovals: List<GroupPendingApprovalAction> = emptyList(),
)

fun parseGroupState(element: JsonElement): GroupStateSnapshot {
    val obj = element as? JsonObject ?: return GroupStateSnapshot()
    val roomObj = (obj["room"] as? JsonObject) ?: obj
    val driverObj = obj["driver_status"] as? JsonObject
    val legacyDriverStatus = (obj["driver_status"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

    val working = driverObj?.jsonBoolean("working")
        ?: (legacyDriverStatus.equals("working", ignoreCase = true) || legacyDriverStatus.equals("running", ignoreCase = true))
    val blocked = driverObj?.jsonBoolean("blocked") ?: false
    val running = driverObj?.jsonBoolean("running") ?: working
    val lastError = driverObj?.jsonString("last_error", "lastError")
    val maxContinues = driverObj?.jsonInt("max_continues", "maxContinues")
    val maxRounds = driverObj?.jsonInt("max_rounds", "maxRounds")
    val revision = roomObj.jsonLong("revision")
    val latestSeq = roomObj.jsonLong("latest_seq", "latestSeq")
    val roomId = roomObj.jsonString("room_id", "id")

    val memberActivity = (driverObj?.get("member_activity") as? JsonArray)?.mapNotNull { item ->
        val actObj = item as? JsonObject ?: return@mapNotNull null
        val memberId = actObj.jsonString("member_id", "memberId") ?: return@mapNotNull null
        val status = actObj.jsonString("status")?.lowercase().orEmpty()
        GroupMemberActivity(
            memberId = memberId,
            status = status,
            tool = actObj.jsonString("tool"),
            threadId = actObj.jsonString("thread_id", "threadId"),
            roundIndex = actObj.jsonInt("round_index", "roundIndex"),
        )
    }.orEmpty()

    val pendingRetries = mutableListOf<GroupPendingRetryAction>()
    val pendingApprovals = mutableListOf<GroupPendingApprovalAction>()
    (driverObj?.get("pending_actions") as? JsonArray)?.forEach { item ->
        val actObj = item as? JsonObject ?: return@forEach
        val kind = actObj.jsonString("kind")?.lowercase() ?: "retry"
        val rawMemberId = actObj.jsonString("member_id", "memberId")
        val taskId = actObj.jsonString("task_id", "taskId")
        val rawExecGen = actObj.jsonLong("execution_generation", "executionGeneration")
        val coercedExecGen = if (rawExecGen == null || rawExecGen < 1L) 1L else rawExecGen

        if (kind == "approval") {
            if (!rawMemberId.isNullOrBlank()) {
                pendingApprovals += GroupPendingApprovalAction(
                    memberId = rawMemberId,
                    taskId = taskId,
                    executionGeneration = coercedExecGen,
                    requestId = actObj.jsonString("request_id", "requestId"),
                    sessionId = actObj.jsonString("session_id", "sessionId"),
                )
            }
        } else if (!taskId.isNullOrBlank()) {
            val resolvedMemberId = rawMemberId
                ?: if (taskId.startsWith("prepare:")) {
                    roomId ?: taskId.removePrefix("prepare:").takeIf { it.isNotBlank() }
                } else {
                    null
                }
            if (!resolvedMemberId.isNullOrBlank()) {
                pendingRetries += GroupPendingRetryAction(
                    kind = kind,
                    memberId = resolvedMemberId,
                    taskId = taskId,
                    executionGeneration = coercedExecGen,
                )
            }
        }
    }

    return GroupStateSnapshot(
        working = working,
        blocked = blocked,
        running = running,
        lastError = lastError,
        maxContinues = maxContinues,
        maxRounds = maxRounds,
        revision = revision,
        latestSeq = latestSeq,
        memberActivity = memberActivity,
        pendingRetries = pendingRetries,
        pendingApprovals = pendingApprovals,
    )
}

private fun JsonObject.jsonString(vararg keys: String): String? =
    keys.firstNotNullOfOrNull { key ->
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
    }

private fun JsonObject.jsonBoolean(vararg keys: String): Boolean? =
    keys.firstNotNullOfOrNull { key ->
        val prim = this[key] as? JsonPrimitive ?: return@firstNotNullOfOrNull null
        prim.booleanOrNull ?: prim.contentOrNull?.toBooleanStrictOrNull()
    }

private fun JsonObject.jsonInt(vararg keys: String): Int? =
    keys.firstNotNullOfOrNull { key ->
        val prim = this[key] as? JsonPrimitive ?: return@firstNotNullOfOrNull null
        prim.intOrNull ?: prim.contentOrNull?.toIntOrNull()
    }

private fun JsonObject.jsonLong(vararg keys: String): Long? =
    keys.firstNotNullOfOrNull { key ->
        val prim = this[key] as? JsonPrimitive ?: return@firstNotNullOfOrNull null
        prim.longOrNull ?: prim.contentOrNull?.toLongOrNull()
    }

@Serializable
data class ProjectSessionPreviewDto(
    val id: String,
    val title: String? = null,
    val preview: String? = null,
    val profile: String? = null,
    @JsonNames("agent_profile_id", "agentProfileId")
    val agentProfileId: String? = null,
    @JsonNames("last_active", "lastActive", "updated_at")
    @Serializable(with = FlexibleTimestampSerializer::class)
    val lastActive: String? = null,
    @JsonNames("git_branch", "gitBranch", "branch")
    val branch: String = "main",
    val unread: Int = 0,
    val pinned: Boolean = false,
) {
    fun toSummary(fallbackProfile: String = "default"): ProjectSessionSummary =
        ProjectSessionSummary(
            id = id,
            title = title?.takeIf { it.isNotBlank() } ?: id,
            preview = preview ?: "",
            agentProfileId = agentProfileId ?: profile ?: fallbackProfile,
            lastActiveLabel = dev.hermes.android.core.model.TimestampFormat.formatSmartTimestamp(lastActive),
            branch = branch,
            unreadCount = unread,
            isPinned = pinned,
        )
}

@Serializable
data class ProjectTreeNodeDto(
    val id: String,
    val label: String = "",
    val name: String = "",
    val profile: String = "default",
    val branch: String = "main",
    @JsonNames("session_count", "sessionCount")
    val sessionCount: Int = 0,
    @JsonNames("last_active", "lastActive")
    @Serializable(with = FlexibleTimestampSerializer::class)
    val lastActive: String? = null,
    @JsonNames("preview_sessions", "previewSessions", "sessions")
    val previewSessions: List<ProjectSessionPreviewDto> = emptyList(),
    val path: String = "",
    @JsonNames("is_auto", "isAuto")
    val isAuto: Boolean = false,
    @JsonNames("is_no_project", "isNoProject")
    val isNoProject: Boolean = false,
    @JsonNames("total_tokens", "totalTokens")
    val totalTokens: Long = 0L,
    @JsonNames("total_cost_usd", "totalCostUsd")
    val totalCostUsd: Double = 0.0,
    @JsonNames("board_slug", "boardSlug")
    val boardSlug: String? = null,
) {
    fun toDomain(index: Int): HermesProject {
        val accents = listOf(0xFF60A5FA, 0xFFA78BFA, 0xFFF0B45A)
        val firstSession = previewSessions.firstOrNull()
        val resolvedLabel = label.ifBlank { name }.ifBlank { id }
        val resolvedLastActive = lastActive?.takeIf { it.isNotBlank() } ?: firstSession?.lastActive
        return HermesProject(
            id = id,
            label = resolvedLabel,
            agentProfileId = profile,
            branch = branch,
            sessionCount = sessionCount,
            lastSessionId = firstSession?.id,
            lastPreview = firstSession?.preview
                ?: firstSession?.title
                ?: "$sessionCount sessions",
            lastUpdatedLabel = dev.hermes.android.core.model.TimestampFormat.formatSmartTimestamp(resolvedLastActive),
            lastActiveIso = resolvedLastActive,
            accentHex = accents[index % accents.size],
            path = path,
            isAuto = isAuto,
            isNoProject = isNoProject || id == "__no_project__",
            totalTokens = totalTokens,
            totalCostUsd = totalCostUsd,
            boardSlug = boardSlug?.trim()?.takeIf { it.isNotEmpty() },
        )
    }
}

@Serializable
data class SessionListRowDto(
    val id: String = "",
    @JsonNames("session_id", "sessionId")
    val sessionId: String = "",
    @JsonNames("resolved_id", "resolvedId")
    val resolvedId: String? = null,
    val title: String = "",
    @JsonNames("root_title", "rootTitle")
    val rootTitle: String? = null,
    val preview: String? = null,
    @JsonNames("last_reply", "lastReply")
    val lastReply: String? = null,
    val source: String? = null,
    @JsonNames("started_at", "startedAt")
    @Serializable(with = FlexibleTimestampSerializer::class)
    val startedAt: String? = null,
    @JsonNames("last_active_at", "last_active", "lastActive", "updated_at")
    @Serializable(with = FlexibleTimestampSerializer::class)
    val lastActive: String? = null,
    @JsonNames("message_count", "messageCount")
    val messageCount: Int = 0,
    @JsonNames("live_message_count", "liveMessageCount")
    val liveMessageCount: Int? = null,
    val running: Boolean = false,
) {
    fun toDomain(canonicalSessionId: String? = null): AgentSessionSummary? {
        val rawId = sessionId.ifBlank { id }.trim()
        if (rawId.isEmpty()) return null
        val targetId = resolvedId?.trim()?.takeIf { it.isNotEmpty() } ?: rawId
        val isBotChat = title.equals("Bot Chat", ignoreCase = true) ||
            rootTitle.equals("Bot Chat", ignoreCase = true) ||
            (!canonicalSessionId.isNullOrBlank() && (targetId == canonicalSessionId || rawId == canonicalSessionId))
        val resolvedTitle = when {
            isBotChat -> "Bot Chat"
            title.isNotBlank() -> title
            else -> rawId.take(18)
        }
        val resolvedPreview = lastReply?.takeIf { it.isNotBlank() }
            ?: preview?.takeIf { it.isNotBlank() }
            ?: ""
        val timeLabel = dev.hermes.android.core.model.TimestampFormat.formatSmartTimestamp(lastActive ?: startedAt)
        return AgentSessionSummary(
            id = rawId,
            resolvedId = targetId,
            title = resolvedTitle,
            preview = resolvedPreview,
            source = source.orEmpty(),
            lastActiveLabel = timeLabel,
            messageCount = liveMessageCount ?: messageCount,
            isCanonical = isBotChat,
            isRunning = running,
        )
    }
}

@Serializable
data class ResumedMessageDto(
    val id: String = "",
    @JsonNames("row_id", "rowId")
    val rowId: Long? = null,
    val role: String = "assistant",
    val author: String? = null,
    val text: String = "",
    val content: String? = null,
    val reasoning: String? = null,
    @JsonNames("display_kind", "displayKind")
    val displayKind: String? = null,
    val name: String? = null,
    val context: String? = null,
    @JsonNames("sender_name", "senderName")
    val senderName: String = "",
    @JsonNames("sender_id", "senderId")
    val senderId: String = "",
    @JsonNames("created_at", "createdAt", "timestamp")
    @Serializable(with = FlexibleTimestampSerializer::class)
    val createdAt: String? = null,
    val seq: Long = 0L,
    val attachments: List<ChatAttachment> = emptyList(),
)

data class SessionResumeResult(
    val sessionId: String,
    val storedSessionId: String = sessionId,
    val messages: List<ResumedMessageDto> = emptyList(),
    val openApprovals: List<ApprovalRequest> = emptyList(),
    val openClarifies: List<ClarifyRequest> = emptyList(),
    val openSensitivePrompts: List<SensitivePromptRequest> = emptyList(),
    val lastSeq: Long = 0L,
    val executionGeneration: Long = 0L,
    val running: Boolean = false,
    val replayEpoch: String? = null,
    val title: String? = null,
)
