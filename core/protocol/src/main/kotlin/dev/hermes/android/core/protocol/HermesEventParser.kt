package dev.hermes.android.core.protocol

import dev.hermes.android.core.model.ApprovalChoice
import dev.hermes.android.core.model.ApprovalRequest
import dev.hermes.android.core.model.ChatAttachment
import dev.hermes.android.core.model.ClarifyOption
import dev.hermes.android.core.model.ClarifyQuestion
import dev.hermes.android.core.model.ClarifyQuestionKind
import dev.hermes.android.core.model.ClarifyRequest
import dev.hermes.android.core.model.MessageUsage
import dev.hermes.android.core.model.RiskLevel
import dev.hermes.android.core.model.SensitivePromptKind
import dev.hermes.android.core.model.SensitivePromptRequest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.time.Instant
import kotlin.math.abs

sealed interface HermesGatewayEvent {
    data class GatewayReady(
        val version: String,
        val replayEpoch: String?,
    ) : HermesGatewayEvent

    data class MessageStart(
        val sessionId: String,
        val seq: Long? = null,
    ) : HermesGatewayEvent

    data class ReasoningDelta(
        val sessionId: String,
        val delta: String,
        val seq: Long? = null,
    ) : HermesGatewayEvent

    data class MessageDelta(
        val sessionId: String,
        val delta: String,
        val seq: Long? = null,
    ) : HermesGatewayEvent

    data class MessageInterim(
        val sessionId: String,
        val text: String,
        val seq: Long? = null,
    ) : HermesGatewayEvent

    data class MessageComplete(
        val sessionId: String,
        val text: String,
        val error: String? = null,
        val seq: Long? = null,
        val usage: MessageUsage? = null,
        val reasoning: String? = null,
    ) : HermesGatewayEvent

    data class ToolStart(
        val sessionId: String,
        val toolId: String,
        val name: String,
        val preview: String,
        val seq: Long? = null,
    ) : HermesGatewayEvent

    data class ToolProgress(
        val sessionId: String,
        val toolId: String,
        val progressText: String,
        val seq: Long? = null,
    ) : HermesGatewayEvent

    data class ToolComplete(
        val sessionId: String,
        val toolId: String,
        val summary: String,
        val durationSeconds: Double? = null,
        val seq: Long? = null,
        val inlineDiff: String? = null,
        val imagePath: String? = null,
    ) : HermesGatewayEvent

    data class ToolOutputRisk(
        val sessionId: String,
        val toolId: String,
        val reason: String,
        val seq: Long? = null,
    ) : HermesGatewayEvent

    data class SubagentStart(
        val sessionId: String,
        val subagentId: String,
        val title: String = "",
        val seq: Long? = null,
    ) : HermesGatewayEvent

    data class SubagentProgress(
        val sessionId: String,
        val subagentId: String,
        val message: String = "",
        val seq: Long? = null,
    ) : HermesGatewayEvent

    data class SubagentComplete(
        val sessionId: String,
        val subagentId: String,
        val summary: String = "",
        val seq: Long? = null,
    ) : HermesGatewayEvent

    data class ApprovalRequested(
        val request: ApprovalRequest,
        val seq: Long? = null,
    ) : HermesGatewayEvent

    data class ClarifyRequested(
        val request: ClarifyRequest,
        val seq: Long? = null,
    ) : HermesGatewayEvent

    data class SensitivePromptRequested(
        val request: SensitivePromptRequest,
        val seq: Long? = null,
    ) : HermesGatewayEvent

    data class RequestCancelled(
        val requestId: String,
        val sessionId: String? = null,
        val seq: Long? = null,
    ) : HermesGatewayEvent

    data class SessionTitle(
        val sessionId: String,
        val title: String,
        val seq: Long? = null,
    ) : HermesGatewayEvent

    data class StatusUpdate(
        val sessionId: String,
        val status: String,
        val seq: Long? = null,
    ) : HermesGatewayEvent

    data class SessionsChanged(
        val profile: String? = null,
        val profiles: List<String> = emptyList(),
        val changedSessionIds: Map<String, List<String>> = emptyMap(),
        val fullRefresh: Boolean = false,
        val broadcastId: String? = null,
    ) : HermesGatewayEvent {
        fun affectedProfiles(): Set<String> = buildSet {
            profile?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
            profiles.map { it.trim() }.filter { it.isNotEmpty() }.forEach { add(it) }
            changedSessionIds.keys.map { it.trim() }.filter { it.isNotEmpty() }.forEach { add(it) }
        }
    }

    data class SessionResumed(
        val result: SessionResumeResult,
    ) : HermesGatewayEvent

    data class ProjectsChanged(
        val profiles: List<String> = emptyList(),
        val fullRefresh: Boolean = false,
        val broadcastId: String? = null,
    ) : HermesGatewayEvent

    data class GroupsChanged(
        val roomIds: List<String> = emptyList(),
        val broadcastId: String? = null,
    ) : HermesGatewayEvent

    data class CronChanged(
        val profile: String? = null,
        val broadcastId: String? = null,
        val seq: Long? = null,
    ) : HermesGatewayEvent

    data class SkillsChanged(
        val profile: String? = null,
        val broadcastId: String? = null,
        val seq: Long? = null,
    ) : HermesGatewayEvent

    data class SkinChanged(
        val name: String? = null,
        val profile: String? = null,
        val seq: Long? = null,
    ) : HermesGatewayEvent

    data class Unknown(
        val type: String,
        val seq: Long? = null,
    ) : HermesGatewayEvent
}

val HermesGatewayEvent.eventSessionId: String?
    get() = when (this) {
        is HermesGatewayEvent.MessageStart -> sessionId
        is HermesGatewayEvent.ReasoningDelta -> sessionId
        is HermesGatewayEvent.MessageDelta -> sessionId
        is HermesGatewayEvent.MessageInterim -> sessionId
        is HermesGatewayEvent.MessageComplete -> sessionId
        is HermesGatewayEvent.ToolStart -> sessionId
        is HermesGatewayEvent.ToolProgress -> sessionId
        is HermesGatewayEvent.ToolComplete -> sessionId
        is HermesGatewayEvent.ToolOutputRisk -> sessionId
        is HermesGatewayEvent.SubagentStart -> sessionId
        is HermesGatewayEvent.SubagentProgress -> sessionId
        is HermesGatewayEvent.SubagentComplete -> sessionId
        is HermesGatewayEvent.ApprovalRequested -> request.sessionId
        is HermesGatewayEvent.ClarifyRequested -> request.sessionId
        is HermesGatewayEvent.SensitivePromptRequested -> request.sessionId
        is HermesGatewayEvent.RequestCancelled -> sessionId
        is HermesGatewayEvent.SessionTitle -> sessionId
        is HermesGatewayEvent.StatusUpdate -> sessionId
        else -> null
    }?.takeIf { it.isNotBlank() }

val HermesGatewayEvent.eventSeq: Long?
    get() = when (this) {
        is HermesGatewayEvent.MessageStart -> seq
        is HermesGatewayEvent.ReasoningDelta -> seq
        is HermesGatewayEvent.MessageDelta -> seq
        is HermesGatewayEvent.MessageInterim -> seq
        is HermesGatewayEvent.MessageComplete -> seq
        is HermesGatewayEvent.ToolStart -> seq
        is HermesGatewayEvent.ToolProgress -> seq
        is HermesGatewayEvent.ToolComplete -> seq
        is HermesGatewayEvent.ToolOutputRisk -> seq
        is HermesGatewayEvent.SubagentStart -> seq
        is HermesGatewayEvent.SubagentProgress -> seq
        is HermesGatewayEvent.SubagentComplete -> seq
        is HermesGatewayEvent.ApprovalRequested -> seq
        is HermesGatewayEvent.ClarifyRequested -> seq
        is HermesGatewayEvent.SensitivePromptRequested -> seq
        is HermesGatewayEvent.RequestCancelled -> seq
        is HermesGatewayEvent.SessionTitle -> seq
        is HermesGatewayEvent.StatusUpdate -> seq
        is HermesGatewayEvent.CronChanged -> seq
        is HermesGatewayEvent.SkillsChanged -> seq
        is HermesGatewayEvent.SkinChanged -> seq
        is HermesGatewayEvent.Unknown -> seq
        else -> null
    }

object HermesEventParser {
    fun parseFrame(rawJson: String): HermesGatewayEvent? {
        val envelope = runCatching {
            HermesJson.decodeFromString<JsonRpcEnvelope>(rawJson)
        }.getOrNull() ?: return null

        val method = envelope.method ?: return null
        val paramsObj = envelope.params as? JsonObject ?: JsonObject(emptyMap())
        val rpcId = envelope.id?.asStringId()

        // Server -> Client bidirectional JSON-RPC request (carries both id and method)
        if (rpcId != null) {
            when (method) {
                "approval" -> return HermesGatewayEvent.ApprovalRequested(
                    request = parseApproval(paramsObj, rpcId),
                    seq = paramsObj.longField("seq"),
                )
                "clarify" -> return HermesGatewayEvent.ClarifyRequested(
                    request = parseClarify(paramsObj, rpcId),
                    seq = paramsObj.longField("seq"),
                )
                "sudo" -> return HermesGatewayEvent.SensitivePromptRequested(
                    request = parseSensitivePrompt(paramsObj, rpcId, SensitivePromptKind.SUDO),
                    seq = paramsObj.longField("seq"),
                )
                "secret" -> return HermesGatewayEvent.SensitivePromptRequested(
                    request = parseSensitivePrompt(paramsObj, rpcId, SensitivePromptKind.SECRET),
                    seq = paramsObj.longField("seq"),
                )
            }
        }

        return parseEventObject(paramsObj, rpcId = rpcId, fallbackMethod = method)
    }

    fun parseEventObject(
        obj: JsonObject,
        rpcId: String? = null,
        fallbackMethod: String? = null,
    ): HermesGatewayEvent {
        // Canonical event envelope: { session_id, seq, type, payload } OR direct method params
        val eventType = obj.stringField("type") ?: fallbackMethod ?: "unknown"
        val payload = (obj["payload"] as? JsonObject) ?: obj
        val seq = obj.longField("seq") ?: payload.longField("seq")
        val sessionId = obj.stringField("session_id")
            ?: payload.stringField("session_id")
            ?: ""

        return when (eventType) {
            "gateway.ready" -> HermesGatewayEvent.GatewayReady(
                version = payload.stringField("version") ?: "",
                replayEpoch = payload.stringField("replay_epoch"),
            )

            "message.start" -> HermesGatewayEvent.MessageStart(sessionId = sessionId, seq = seq)

            "reasoning.delta", "thinking.delta", "reasoning.available" -> HermesGatewayEvent.ReasoningDelta(
                sessionId = sessionId,
                delta = payload.stringField("delta") ?: payload.stringField("text") ?: "",
                seq = seq,
            )

            "message.delta" -> HermesGatewayEvent.MessageDelta(
                sessionId = sessionId,
                delta = payload.stringField("delta") ?: payload.stringField("text") ?: "",
                seq = seq,
            )

            "message.interim" -> HermesGatewayEvent.MessageInterim(
                sessionId = sessionId,
                text = payload.stringField("text") ?: "",
                seq = seq,
            )

            "message.complete" -> HermesGatewayEvent.MessageComplete(
                sessionId = sessionId,
                text = payload.stringField("text") ?: "",
                error = payload.stringField("error"),
                seq = seq,
                usage = parseMessageUsage(payload, obj),
                reasoning = payload.stringField("reasoning")?.takeIf { it.isNotBlank() }
                    ?: payload.stringField("thinking")?.takeIf { it.isNotBlank() },
            )

            "tool.generating", "tool.start" -> HermesGatewayEvent.ToolStart(
                sessionId = sessionId,
                toolId = payload.stringField("tool_id") ?: payload.stringField("id") ?: "tool",
                name = payload.stringField("name") ?: "tool",
                preview = payload.stringField("preview") ?: "",
                seq = seq,
            )

            "tool.progress" -> HermesGatewayEvent.ToolProgress(
                sessionId = sessionId,
                toolId = payload.stringField("tool_id") ?: payload.stringField("id") ?: "tool",
                progressText = payload.stringField("message")
                    ?: payload.stringField("preview")
                    ?: "",
                seq = seq,
            )

            "tool.complete" -> HermesGatewayEvent.ToolComplete(
                sessionId = sessionId,
                toolId = payload.stringField("tool_id") ?: payload.stringField("id") ?: "tool",
                summary = payload.stringField("summary") ?: "",
                durationSeconds = (payload["duration_s"] as? JsonPrimitive)?.doubleOrNull
                    ?: (payload["duration_seconds"] as? JsonPrimitive)?.doubleOrNull,
                seq = seq,
                inlineDiff = (payload.stringField("inline_diff") ?: payload.stringField("inlineDiff"))
                    ?.takeIf { it.isNotBlank() },
                imagePath = (payload.stringField("image_path") ?: payload.stringField("imagePath"))
                    ?.takeIf { it.isNotBlank() },
            )

            "tool.output_risk" -> HermesGatewayEvent.ToolOutputRisk(
                sessionId = sessionId,
                toolId = payload.stringField("tool_id") ?: payload.stringField("id") ?: "tool",
                reason = payload.stringField("reason") ?: "Flagged output",
                seq = seq,
            )

            "subagent.start" -> HermesGatewayEvent.SubagentStart(
                sessionId = sessionId,
                subagentId = payload.stringField("subagent_id")
                    ?: payload.stringField("id")
                    ?: "subagent",
                title = payload.stringField("title")
                    ?: payload.stringField("name")
                    ?: "",
                seq = seq,
            )

            "subagent.progress" -> HermesGatewayEvent.SubagentProgress(
                sessionId = sessionId,
                subagentId = payload.stringField("subagent_id")
                    ?: payload.stringField("id")
                    ?: "subagent",
                message = payload.stringField("message")
                    ?: payload.stringField("preview")
                    ?: "",
                seq = seq,
            )

            "subagent.complete" -> HermesGatewayEvent.SubagentComplete(
                sessionId = sessionId,
                subagentId = payload.stringField("subagent_id")
                    ?: payload.stringField("id")
                    ?: "subagent",
                summary = payload.stringField("summary")
                    ?: payload.stringField("result")
                    ?: "",
                seq = seq,
            )

            "approval.request", "approval" -> HermesGatewayEvent.ApprovalRequested(
                request = parseApproval(payload, rpcId, sessionId),
                seq = seq,
            )

            "clarify.request", "clarify" -> HermesGatewayEvent.ClarifyRequested(
                request = parseClarify(payload, rpcId, sessionId),
                seq = seq,
            )

            "sudo.request", "sudo" -> HermesGatewayEvent.SensitivePromptRequested(
                request = parseSensitivePrompt(payload, rpcId, SensitivePromptKind.SUDO, sessionId),
                seq = seq,
            )

            "secret.request", "secret" -> HermesGatewayEvent.SensitivePromptRequested(
                request = parseSensitivePrompt(payload, rpcId, SensitivePromptKind.SECRET, sessionId),
                seq = seq,
            )

            "request.cancel", "clarify.settled", "approval.settled" -> HermesGatewayEvent.RequestCancelled(
                requestId = payload.stringField("request_id")
                    ?: payload.stringField("prompt_id")
                    ?: payload.stringField("id")
                    ?: "",
                sessionId = sessionId.takeIf { it.isNotBlank() },
                seq = seq,
            )

            "session.title" -> HermesGatewayEvent.SessionTitle(
                sessionId = sessionId,
                title = payload.stringField("title") ?: "",
                seq = seq,
            )

            "status.update" -> HermesGatewayEvent.StatusUpdate(
                sessionId = sessionId,
                status = payload.stringField("status") ?: "",
                seq = seq,
            )

            "sessions.changed" -> {
                val singleProfile = payload.stringField("profile")
                val profileList = payload.stringListField("profiles")
                val changesMap = linkedMapOf<String, List<String>>()
                val changesArr = payload["changes"] as? JsonArray
                changesArr?.forEach { elem ->
                    val entry = elem as? JsonObject ?: return@forEach
                    val prof = entry.stringField("profile")?.trim()?.takeIf { it.isNotEmpty() } ?: return@forEach
                    val sids = entry.stringListField("session_ids")
                    changesMap[prof] = sids
                }
                HermesGatewayEvent.SessionsChanged(
                    profile = singleProfile,
                    profiles = profileList,
                    changedSessionIds = changesMap,
                    fullRefresh = (payload["full_refresh"] as? JsonPrimitive)?.booleanOrNull ?: false,
                    broadcastId = payload.stringField("broadcast_id"),
                )
            }

            "projects.changed" -> HermesGatewayEvent.ProjectsChanged(
                profiles = payload.stringListField("profiles"),
                fullRefresh = (payload["full_refresh"] as? JsonPrimitive)?.booleanOrNull ?: false,
                broadcastId = payload.stringField("broadcast_id"),
            )

            "groups.changed" -> HermesGatewayEvent.GroupsChanged(
                roomIds = payload.stringListField("room_ids").ifEmpty { payload.stringListField("group_ids") },
                broadcastId = payload.stringField("broadcast_id"),
            )

            "cron.changed" -> HermesGatewayEvent.CronChanged(
                profile = payload.stringField("profile") ?: obj.stringField("profile"),
                broadcastId = payload.stringField("broadcast_id") ?: obj.stringField("broadcast_id"),
                seq = seq,
            )

            "skills.changed" -> HermesGatewayEvent.SkillsChanged(
                profile = payload.stringField("profile") ?: obj.stringField("profile"),
                broadcastId = payload.stringField("broadcast_id") ?: obj.stringField("broadcast_id"),
                seq = seq,
            )

            "skin.changed" -> HermesGatewayEvent.SkinChanged(
                name = payload.stringField("name"),
                profile = payload.stringField("profile") ?: obj.stringField("profile"),
                seq = seq,
            )

            else -> HermesGatewayEvent.Unknown(eventType, seq = seq)
        }
    }

    fun parseSessionResume(result: JsonObject, fallbackSessionId: String = ""): SessionResumeResult {
        val sessionId = result.stringField("session_id")?.takeIf { it.isNotBlank() } ?: fallbackSessionId
        val storedSessionId = listOf("stored_session_id", "session_key", "resumed", "session_id")
            .firstNotNullOfOrNull { key -> result.stringField(key)?.takeIf { it.isNotBlank() } }
            ?: sessionId

        val displayArr = result["display_messages"] as? JsonArray
        val rawArr = (result["messages"] ?: result["history"]) as? JsonArray
        val messagesArray = when {
            displayArr != null && displayArr.isNotEmpty() -> displayArr
            rawArr != null -> rawArr
            else -> JsonArray(emptyList())
        }
        val messages = messagesArray.mapNotNull { elem ->
            parseResumedMessage(elem as? JsonObject ?: return@mapNotNull null)
        }

        val approvals = mutableListOf<ApprovalRequest>()
        val clarifies = mutableListOf<ClarifyRequest>()
        val sensitives = mutableListOf<SensitivePromptRequest>()
        val seenApprovalIds = mutableSetOf<String>()
        val seenClarifyIds = mutableSetOf<String>()

        val openRequests = result["open_requests"] as? JsonArray ?: JsonArray(emptyList())
        for (elem in openRequests) {
            val obj = elem as? JsonObject ?: continue
            val kind = obj.stringField("kind")
                ?: obj.stringField("type")
                ?: obj.stringField("method")
                ?: "approval"
            val rpcId = obj.stringField("rpc_id") ?: obj.stringField("id")
            val payload = (obj["payload"] as? JsonObject) ?: (obj["params"] as? JsonObject) ?: obj
            when (kind.lowercase()) {
                "clarify", "clarify.request" -> {
                    val parsed = parseClarify(payload, rpcId, sessionId)
                    if (seenClarifyIds.add(parsed.requestId)) clarifies += parsed
                }
                "sudo", "sudo.request" -> sensitives += parseSensitivePrompt(payload, rpcId, SensitivePromptKind.SUDO, sessionId)
                "secret", "secret.request" -> sensitives += parseSensitivePrompt(payload, rpcId, SensitivePromptKind.SECRET, sessionId)
                else -> {
                    val parsed = parseApproval(payload, rpcId, sessionId)
                    if (seenApprovalIds.add(parsed.requestId)) approvals += parsed
                }
            }
        }

        // Canonical session.resume also returns active PendingControls under `prompts`
        // (approval / clarify cards answered via `approval.respond` / `clarify.respond`, rpcId = null).
        val pendingPrompts = result["prompts"] as? JsonArray ?: JsonArray(emptyList())
        for (elem in pendingPrompts) {
            val obj = elem as? JsonObject ?: continue
            val kind = obj.stringField("kind")
                ?: obj.stringField("type")
                ?: "approval"
            when (kind.lowercase()) {
                "clarify", "clarify.request" -> {
                    val parsed = parseClarify(obj, rpcId = null, fallbackSessionId = sessionId)
                    if (seenClarifyIds.add(parsed.requestId)) clarifies += parsed
                }
                "sudo", "sudo.request" -> sensitives += parseSensitivePrompt(obj, rpcId = null, SensitivePromptKind.SUDO, sessionId)
                "secret", "secret.request" -> sensitives += parseSensitivePrompt(obj, rpcId = null, SensitivePromptKind.SECRET, sessionId)
                else -> {
                    val parsed = parseApproval(obj, rpcId = null, fallbackSessionId = sessionId)
                    if (seenApprovalIds.add(parsed.requestId)) approvals += parsed
                }
            }
        }

        val lastSeq = result.longField("last_sequence")
            ?: result.longField("last_seq")
            ?: result.longField("seq")
            ?: messages.maxOfOrNull { it.seq }
            ?: 0L
        val executionGeneration = result.longField("execution_generation") ?: 0L
        val running = (result["running"] as? JsonPrimitive)?.booleanOrNull ?: false
        val replayEpoch = result.stringField("replay_epoch")
        val infoObj = result["info"] as? JsonObject
        val title = infoObj?.stringField("title") ?: result.stringField("title")

        return SessionResumeResult(
            sessionId = sessionId,
            storedSessionId = storedSessionId,
            messages = messages,
            openApprovals = approvals,
            openClarifies = clarifies,
            openSensitivePrompts = sensitives,
            lastSeq = lastSeq,
            executionGeneration = executionGeneration,
            running = running,
            replayEpoch = replayEpoch,
            title = title,
        )
    }

    private fun parseResumedMessage(obj: JsonObject): ResumedMessageDto? {
        val displayKind = obj.stringField("display_kind") ?: obj.stringField("displayKind")
        if (displayKind.equals("hidden", ignoreCase = true)) {
            return null
        }
        val role = (obj.stringField("role") ?: obj.stringField("author") ?: "assistant").trim()
        val rowId = obj.longField("row_id") ?: obj.longField("rowId")
        val id = obj.stringField("id")
            ?: rowId?.let { "row-$it" }
            ?: obj.stringField("tool_call_id")
            ?: ""
        val seq = obj.longField("seq") ?: rowId ?: 0L
        val textField = obj.stringField("text").orEmpty()
        val contentField = extractContentText(obj["content"])
        val attachments = extractResumedAttachments(
            obj = obj,
            idPrefix = id.ifBlank { rowId?.toString() ?: seq.toString() },
        )
        val reasoning = obj.stringField("reasoning")?.takeIf { it.isNotBlank() }
            ?: obj.stringField("thinking")?.takeIf { it.isNotBlank() }
            ?: obj.stringField("reasoning_content")?.takeIf { it.isNotBlank() }
            ?: extractContentReasoning(obj["content"])
        val createdAt = parseFlexibleTimestamp(obj["created_at"] ?: obj["createdAt"] ?: obj["timestamp"])
        return ResumedMessageDto(
            id = id,
            rowId = rowId,
            role = role,
            author = obj.stringField("author"),
            text = textField,
            content = contentField,
            reasoning = reasoning,
            displayKind = displayKind,
            name = obj.stringField("name") ?: obj.stringField("tool_name"),
            context = obj.stringField("context"),
            senderName = obj.stringField("sender_name") ?: obj.stringField("senderName") ?: "",
            senderId = obj.stringField("sender_id") ?: obj.stringField("senderId") ?: "",
            createdAt = createdAt,
            seq = seq,
            attachments = attachments,
        )
    }

    private fun extractContentText(elem: JsonElement?): String? = when (elem) {
        null -> null
        is JsonPrimitive -> elem.contentOrNull
        is JsonObject -> extractContentPartText(elem)?.takeIf { it.isNotBlank() }
        is JsonArray -> {
            val parts = elem.mapNotNull { part ->
                when (part) {
                    is JsonPrimitive -> part.contentOrNull?.takeIf { it.isNotBlank() }
                    is JsonObject -> extractContentPartText(part)?.takeIf { it.isNotBlank() }
                    else -> null
                }
            }
            parts.joinToString("\n").takeIf { it.isNotBlank() }
        }
    }

    private fun extractContentPartText(part: JsonObject): String? {
        val type = part.stringField("type")?.lowercase()
        return when (type) {
            "image_url", "input_image", "image" -> {
                val resolvedUrl = extractImageUrlOrPath(part)
                if (resolvedUrl != null) null else "[image]"
            }
            "thinking", "reasoning" -> null
            else -> part.stringField("text")
                ?: part.stringField("content")
                ?: part.stringField("value")
        }
    }

    private fun extractContentReasoning(elem: JsonElement?): String? {
        val parts = when (elem) {
            is JsonObject -> listOf(elem)
            is JsonArray -> elem.mapNotNull { it as? JsonObject }
            else -> emptyList()
        }
        val chunks = parts.mapNotNull { part ->
            val type = part.stringField("type")?.lowercase()
            if (type == "thinking" || type == "reasoning") {
                part.stringField("thinking")
                    ?: part.stringField("reasoning")
                    ?: part.stringField("text")
                    ?: part.stringField("content")
            } else {
                null
            }
        }.map { it.trim() }.filter { it.isNotEmpty() }
        return chunks.joinToString("\n").takeIf { it.isNotBlank() }
    }

    private fun extractResumedAttachments(obj: JsonObject, idPrefix: String): List<ChatAttachment> {
        val out = mutableListOf<ChatAttachment>()
        val seenSources = mutableSetOf<String>()

        fun addImageSource(source: String, partObj: JsonObject? = null) {
            val clean = source.trim()
            if (clean.isEmpty() || !seenSources.add(clean)) return
            val isRemoteOrData = clean.startsWith("data:", ignoreCase = true) ||
                clean.startsWith("http://", ignoreCase = true) ||
                clean.startsWith("https://", ignoreCase = true) ||
                clean.startsWith("content://", ignoreCase = true) ||
                clean.startsWith("file://", ignoreCase = true)
            val name = partObj?.stringField("name")
                ?: partObj?.stringField("filename")
                ?: inferAttachmentName(clean, out.size)
            val mimeType = partObj?.stringField("mime_type")
                ?: partObj?.stringField("mimeType")
                ?: inferImageMimeType(clean)
            val sizeBytes = partObj?.longField("size_bytes")
                ?: partObj?.longField("size")
                ?: 0L
            out += ChatAttachment(
                id = partObj?.stringField("id") ?: "res-att-$idPrefix-${out.size}",
                name = name,
                mimeType = mimeType,
                sizeBytes = sizeBytes,
                isImage = true,
                previewUri = clean,
                stagedServerPath = if (isRemoteOrData) null else clean,
            )
        }

        val contentParts = when (val content = obj["content"]) {
            is JsonObject -> listOf(content)
            is JsonArray -> content.mapNotNull { it as? JsonObject }
            else -> emptyList()
        }
        contentParts.forEach { part ->
            val type = part.stringField("type")?.lowercase()
            val hasImagePayload = type in IMAGE_CONTENT_TYPES ||
                part.containsKey("image_url") ||
                part.containsKey("input_image") ||
                part.containsKey("image")
            if (hasImagePayload) {
                extractImageUrlOrPath(part)?.let { addImageSource(it, part) }
            }
        }

        (obj["attachments"] as? JsonArray)?.forEach { elem ->
            val attObj = elem as? JsonObject ?: return@forEach
            val source = extractImageUrlOrPath(attObj)
                ?: attObj.stringField("preview_uri")
                ?: attObj.stringField("previewUri")
                ?: attObj.stringField("staged_server_path")
                ?: attObj.stringField("stagedServerPath")
                ?: return@forEach
            val mimeType = attObj.stringField("mime_type")
                ?: attObj.stringField("mimeType")
                ?: inferImageMimeType(source)
            val isImage = (attObj["is_image"] as? JsonPrimitive)?.booleanOrNull
                ?: (attObj["isImage"] as? JsonPrimitive)?.booleanOrNull
                ?: mimeType.startsWith("image/", ignoreCase = true)
            if (isImage) {
                addImageSource(source, attObj)
            } else if (seenSources.add(source)) {
                val isRemoteOrData = source.startsWith("data:", ignoreCase = true) ||
                    source.startsWith("http://", ignoreCase = true) ||
                    source.startsWith("https://", ignoreCase = true) ||
                    source.startsWith("content://", ignoreCase = true) ||
                    source.startsWith("file://", ignoreCase = true)
                out += ChatAttachment(
                    id = attObj.stringField("id") ?: "res-att-$idPrefix-${out.size}",
                    name = attObj.stringField("name") ?: attObj.stringField("filename") ?: inferAttachmentName(source, out.size),
                    mimeType = mimeType,
                    sizeBytes = attObj.longField("size_bytes") ?: attObj.longField("size") ?: 0L,
                    isImage = false,
                    previewUri = source,
                    stagedServerPath = if (isRemoteOrData) null else source,
                )
            }
        }

        listOf("image_path", "imagePath", "image_url", "imageUrl").forEach { key ->
            extractUrlFromElement(obj[key])?.let { addImageSource(it) }
        }

        return out
    }

    private fun extractImageUrlOrPath(part: JsonObject): String? =
        extractUrlFromElement(part["image_url"])
            ?: extractUrlFromElement(part["input_image"])
            ?: extractUrlFromElement(part["image"])
            ?: part.stringField("url")?.takeIf { it.isNotBlank() }
            ?: part.stringField("path")?.takeIf { it.isNotBlank() }

    private fun extractUrlFromElement(elem: JsonElement?): String? = when (elem) {
        is JsonPrimitive -> elem.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        is JsonObject -> elem.stringField("url")?.takeIf { it.isNotBlank() }
            ?: elem.stringField("path")?.takeIf { it.isNotBlank() }
            ?: elem.stringField("uri")?.takeIf { it.isNotBlank() }
            ?: elem.stringField("image_url")?.takeIf { it.isNotBlank() }
        else -> null
    }

    private fun inferAttachmentName(source: String, index: Int): String {
        if (source.startsWith("data:", ignoreCase = true)) {
            val ext = inferImageMimeType(source).substringAfter('/', "png")
            return "image-${index + 1}.$ext"
        }
        val clean = source.substringBefore('?').substringBefore('#')
        val candidate = clean.substringAfterLast('/').substringAfterLast('\\').trim()
        return candidate.takeIf { it.isNotEmpty() } ?: "image-${index + 1}.png"
    }

    private fun inferImageMimeType(source: String): String {
        if (source.startsWith("data:", ignoreCase = true)) {
            val header = source.removePrefix("data:").substringBefore(';').substringBefore(',').trim()
            if (header.contains('/')) return header.lowercase()
        }
        return when (source.substringBefore('?').substringAfterLast('.', "").trim().lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "svg" -> "image/svg+xml"
            "bmp" -> "image/bmp"
            "heic" -> "image/heic"
            else -> "image/png"
        }
    }

    private fun parseMessageUsage(payload: JsonObject, envelopeObj: JsonObject): MessageUsage? {
        val usageObj = (payload["usage"] as? JsonObject) ?: (envelopeObj["usage"] as? JsonObject)
        val durationSeconds = usageObj?.doubleField("duration_s")
            ?: usageObj?.doubleField("duration_seconds")
            ?: usageObj?.doubleField("durationSeconds")
            ?: usageObj?.doubleField("avg_latency_s")
            ?: payload.doubleField("duration_s")
            ?: payload.doubleField("duration_seconds")
            ?: payload.doubleField("durationSeconds")
        if (usageObj == null && durationSeconds == null) return null
        val inputTokens = usageObj?.intField("input_tokens")
            ?: usageObj?.intField("inputTokens")
            ?: usageObj?.intField("input")
            ?: usageObj?.intField("prompt_tokens")
            ?: usageObj?.intField("prompt")
            ?: 0
        val outputTokens = usageObj?.intField("output_tokens")
            ?: usageObj?.intField("outputTokens")
            ?: usageObj?.intField("output")
            ?: usageObj?.intField("completion_tokens")
            ?: usageObj?.intField("completion")
            ?: 0
        val costUsd = usageObj?.doubleField("cost_usd") ?: usageObj?.doubleField("costUsd")
        return MessageUsage(
            inputTokens = inputTokens,
            outputTokens = outputTokens,
            costUsd = costUsd,
            durationSeconds = durationSeconds,
        )
    }

    private fun parseFlexibleTimestamp(elem: JsonElement?): String? {
        val primitive = elem as? JsonPrimitive ?: return null
        if (primitive.isString) {
            return primitive.content.trim().takeIf { it.isNotEmpty() }
        }
        val numeric = primitive.doubleOrNull ?: return primitive.content
        val epochMillis = if (abs(numeric) >= 100_000_000_000.0) {
            numeric.toLong()
        } else {
            (numeric * 1000.0).toLong()
        }
        return runCatching { Instant.ofEpochMilli(epochMillis).toString() }.getOrElse { primitive.content }
    }

    private fun parseApproval(
        obj: JsonObject,
        rpcId: String?,
        fallbackSessionId: String = "",
    ): ApprovalRequest {
        val rawChoices = (obj["choices"] as? JsonArray)
            ?.mapNotNull { it.jsonPrimitive.contentOrNull?.let(ApprovalChoice::fromWire) }
            .orEmpty()
        val choices = rawChoices.ifEmpty {
            listOf(ApprovalChoice.ONCE, ApprovalChoice.SESSION, ApprovalChoice.DENY)
        }
        return ApprovalRequest(
            requestId = obj.stringField("request_id") ?: obj.stringField("prompt_id") ?: rpcId ?: "req-unknown",
            rpcId = rpcId,
            sessionId = obj.stringField("session_id") ?: fallbackSessionId,
            toolName = obj.stringField("tool_name") ?: obj.stringField("kind") ?: "command",
            command = obj.stringField("command") ?: obj.stringField("description") ?: "",
            description = obj.stringField("description") ?: "",
            path = obj.stringField("path"),
            host = obj.stringField("host"),
            risk = RiskLevel.fromWire(obj.stringField("risk")),
            choices = choices,
            memberId = obj.stringField("member_id"),
            riskReason = obj.stringField("risk_reason") ?: obj.stringField("reason"),
        )
    }

    private fun parseClarify(
        obj: JsonObject,
        rpcId: String?,
        fallbackSessionId: String = "",
    ): ClarifyRequest {
        val requestId = obj.stringField("request_id")
            ?: obj.stringField("prompt_id")
            ?: rpcId
            ?: "clarify-unknown"
        val replayedAnswers = obj["answers"] as? JsonObject
        val questionsArr = obj["questions"] as? JsonArray
        val questions = if (questionsArr != null && questionsArr.isNotEmpty()) {
            questionsArr.mapIndexedNotNull { idx, elem ->
                val qObj = elem as? JsonObject ?: return@mapIndexedNotNull null
                parseClarifyQuestion(
                    qObj = qObj,
                    fallbackId = "q-$idx",
                    replayedAnswers = replayedAnswers,
                )
            }
        } else {
            // Canonical single-question `clarify.request` event from PendingControls:
            // { kind: "clarify", prompt_id, execution_generation, question, choices, multi_select }
            val flatPrompt = obj.stringField("question")
                ?: obj.stringField("prompt")
                ?: obj.stringField("text")
            if (!flatPrompt.isNullOrBlank()) {
                listOf(
                    parseClarifyQuestion(
                        qObj = obj,
                        fallbackId = requestId,
                        replayedAnswers = replayedAnswers,
                    ),
                )
            } else {
                emptyList()
            }
        }
        return ClarifyRequest(
            requestId = requestId,
            rpcId = rpcId,
            sessionId = obj.stringField("session_id") ?: fallbackSessionId,
            questions = questions,
        )
    }

    private fun parseClarifyQuestion(
        qObj: JsonObject,
        fallbackId: String,
        replayedAnswers: JsonObject? = null,
    ): ClarifyQuestion {
        val optionsArr = (qObj["options"] ?: qObj["choices"]) as? JsonArray ?: JsonArray(emptyList())
        val options = optionsArr.mapIndexedNotNull { oIdx, oElem ->
            when (oElem) {
                is JsonPrimitive -> {
                    val label = oElem.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                        ?: return@mapIndexedNotNull null
                    ClarifyOption(id = label, label = label)
                }
                is JsonObject -> {
                    val id = oElem.stringField("id")
                        ?: oElem.stringField("value")
                        ?: "opt-$oIdx"
                    val label = oElem.stringField("label")
                        ?: oElem.stringField("title")
                        ?: id
                    ClarifyOption(
                        id = id,
                        label = label,
                        description = oElem.stringField("description") ?: "",
                    )
                }
                else -> null
            }
        }
        val multiSelectFlag = (qObj["multi_select"] as? JsonPrimitive)?.booleanOrNull == true ||
            (qObj["multiSelect"] as? JsonPrimitive)?.booleanOrNull == true
        val rawKind = (qObj.stringField("kind") ?: qObj.stringField("type"))?.lowercase()
        val kind = when {
            multiSelectFlag -> ClarifyQuestionKind.MULTI_CHOICE
            rawKind in setOf("multi", "multi_choice", "multiple", "checkbox") -> ClarifyQuestionKind.MULTI_CHOICE
            rawKind in setOf("text", "free_text", "input") -> ClarifyQuestionKind.FREE_TEXT
            options.isEmpty() -> ClarifyQuestionKind.FREE_TEXT
            else -> ClarifyQuestionKind.SINGLE_CHOICE
        }
        val qid = qObj.stringField("qid")
            ?: qObj.stringField("id")
            ?: fallbackId
        val lockedAnswer = qObj.stringField("locked_answer")
            ?: qObj.stringField("lockedAnswer")
            ?: replayedAnswers?.stringField(qid)
        return ClarifyQuestion(
            id = qid,
            prompt = qObj.stringField("prompt")
                ?: qObj.stringField("question")
                ?: qObj.stringField("text")
                ?: "",
            kind = kind,
            options = options,
            lockedAnswer = lockedAnswer,
        )
    }

    private fun parseSensitivePrompt(
        obj: JsonObject,
        rpcId: String?,
        kind: SensitivePromptKind,
        fallbackSessionId: String = "",
    ): SensitivePromptRequest {
        val defaultTitle = if (kind == SensitivePromptKind.SUDO) "Administrator password" else "Secret required"
        val defaultLabel = if (kind == SensitivePromptKind.SUDO) "Password" else "Secret"
        return SensitivePromptRequest(
            requestId = obj.stringField("request_id") ?: rpcId ?: "sensitive-unknown",
            rpcId = rpcId,
            sessionId = obj.stringField("session_id") ?: fallbackSessionId,
            kind = kind,
            title = obj.stringField("title") ?: defaultTitle,
            prompt = obj.stringField("prompt")
                ?: obj.stringField("message")
                ?: obj.stringField("description")
                ?: "",
            fieldLabel = obj.stringField("field_label")
                ?: obj.stringField("label")
                ?: defaultLabel,
        )
    }

    private fun JsonObject.stringField(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.longField(key: String): Long? =
        (this[key] as? JsonPrimitive)?.longOrNull

    private fun JsonObject.intField(key: String): Int? =
        (this[key] as? JsonPrimitive)?.intOrNull

    private fun JsonObject.doubleField(key: String): Double? =
        (this[key] as? JsonPrimitive)?.doubleOrNull

    private fun JsonObject.stringListField(key: String): List<String> =
        (this[key] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            .orEmpty()

    private fun JsonElement.asStringId(): String =
        (this as? JsonPrimitive)?.contentOrNull ?: toString()

    private val IMAGE_CONTENT_TYPES = setOf("image_url", "input_image", "image")
}
