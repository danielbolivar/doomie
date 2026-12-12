package dev.hermes.android.core.protocol

import dev.hermes.android.core.model.ApprovalChoice
import dev.hermes.android.core.model.ApprovalRequest
import dev.hermes.android.core.model.RiskLevel
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

sealed interface HermesGatewayEvent {
    data class GatewayReady(
        val version: String,
        val replayEpoch: String?,
    ) : HermesGatewayEvent

    data class MessageStart(
        val sessionId: String,
    ) : HermesGatewayEvent

    data class ReasoningDelta(
        val sessionId: String,
        val delta: String,
    ) : HermesGatewayEvent

    data class MessageDelta(
        val sessionId: String,
        val delta: String,
    ) : HermesGatewayEvent

    data class MessageInterim(
        val sessionId: String,
        val text: String,
    ) : HermesGatewayEvent

    data class MessageComplete(
        val sessionId: String,
        val text: String,
        val error: String? = null,
    ) : HermesGatewayEvent

    data class ToolStart(
        val sessionId: String,
        val toolId: String,
        val name: String,
        val preview: String,
    ) : HermesGatewayEvent

    data class ToolProgress(
        val sessionId: String,
        val toolId: String,
        val progressText: String,
    ) : HermesGatewayEvent

    data class ToolComplete(
        val sessionId: String,
        val toolId: String,
        val summary: String,
        val durationSeconds: Double? = null,
    ) : HermesGatewayEvent

    data class ToolOutputRisk(
        val sessionId: String,
        val toolId: String,
        val reason: String,
    ) : HermesGatewayEvent

    data class ApprovalRequested(
        val request: ApprovalRequest,
    ) : HermesGatewayEvent

    data class RequestCancelled(
        val requestId: String,
    ) : HermesGatewayEvent

    data class SessionTitle(
        val sessionId: String,
        val title: String,
    ) : HermesGatewayEvent

    data object ProjectsChanged : HermesGatewayEvent

    data object GroupsChanged : HermesGatewayEvent

    data class Unknown(
        val type: String,
    ) : HermesGatewayEvent
}

object HermesEventParser {
    fun parseFrame(rawJson: String): HermesGatewayEvent? {
        val envelope = runCatching {
            HermesJson.decodeFromString<JsonRpcEnvelope>(rawJson)
        }.getOrNull() ?: return null

        val method = envelope.method ?: return null
        val paramsObj = envelope.params as? JsonObject ?: JsonObject(emptyMap())

        // Server -> Client bidirectional JSON-RPC request (carries both id and method)
        if (envelope.id != null && method == "approval") {
            val rpcId = envelope.id.asStringId()
            return HermesGatewayEvent.ApprovalRequested(parseApproval(paramsObj, rpcId))
        }

        // Canonical event envelope: { session_id, seq, type, payload } OR direct method name
        val eventType = paramsObj.stringField("type") ?: method
        val payload = (paramsObj["payload"] as? JsonObject) ?: paramsObj
        val sessionId = paramsObj.stringField("session_id")
            ?: payload.stringField("session_id")
            ?: ""

        return when (eventType) {
            "gateway.ready" -> HermesGatewayEvent.GatewayReady(
                version = payload.stringField("version") ?: "",
                replayEpoch = payload.stringField("replay_epoch"),
            )

            "message.start" -> HermesGatewayEvent.MessageStart(sessionId)

            "reasoning.delta", "thinking.delta" -> HermesGatewayEvent.ReasoningDelta(
                sessionId = sessionId,
                delta = payload.stringField("delta") ?: payload.stringField("text") ?: "",
            )

            "message.delta" -> HermesGatewayEvent.MessageDelta(
                sessionId = sessionId,
                delta = payload.stringField("delta") ?: payload.stringField("text") ?: "",
            )

            "message.interim" -> HermesGatewayEvent.MessageInterim(
                sessionId = sessionId,
                text = payload.stringField("text") ?: "",
            )

            "message.complete" -> HermesGatewayEvent.MessageComplete(
                sessionId = sessionId,
                text = payload.stringField("text") ?: "",
                error = payload.stringField("error"),
            )

            "tool.generating", "tool.start" -> HermesGatewayEvent.ToolStart(
                sessionId = sessionId,
                toolId = payload.stringField("tool_id") ?: payload.stringField("id") ?: "tool",
                name = payload.stringField("name") ?: "tool",
                preview = payload.stringField("preview") ?: "",
            )

            "tool.progress" -> HermesGatewayEvent.ToolProgress(
                sessionId = sessionId,
                toolId = payload.stringField("tool_id") ?: payload.stringField("id") ?: "tool",
                progressText = payload.stringField("message")
                    ?: payload.stringField("preview")
                    ?: "",
            )

            "tool.complete" -> HermesGatewayEvent.ToolComplete(
                sessionId = sessionId,
                toolId = payload.stringField("tool_id") ?: payload.stringField("id") ?: "tool",
                summary = payload.stringField("summary") ?: "",
                durationSeconds = payload["duration_s"]?.jsonPrimitive?.doubleOrNull,
            )

            "tool.output_risk" -> HermesGatewayEvent.ToolOutputRisk(
                sessionId = sessionId,
                toolId = payload.stringField("tool_id") ?: payload.stringField("id") ?: "tool",
                reason = payload.stringField("reason") ?: "Flagged output",
            )

            "approval.request", "approval" -> HermesGatewayEvent.ApprovalRequested(
                request = parseApproval(payload, envelope.id?.asStringId()),
            )

            "request.cancel" -> HermesGatewayEvent.RequestCancelled(
                requestId = payload.stringField("request_id") ?: "",
            )

            "session.title" -> HermesGatewayEvent.SessionTitle(
                sessionId = sessionId,
                title = payload.stringField("title") ?: "",
            )

            "projects.changed" -> HermesGatewayEvent.ProjectsChanged
            "groups.changed" -> HermesGatewayEvent.GroupsChanged
            else -> HermesGatewayEvent.Unknown(eventType)
        }
    }

    private fun parseApproval(obj: JsonObject, rpcId: String?): ApprovalRequest {
        val rawChoices = (obj["choices"] as? JsonArray)
            ?.mapNotNull { it.jsonPrimitive.contentOrNull?.let(ApprovalChoice::fromWire) }
            .orEmpty()
        val choices = rawChoices.ifEmpty {
            listOf(ApprovalChoice.ONCE, ApprovalChoice.SESSION, ApprovalChoice.DENY)
        }
        return ApprovalRequest(
            requestId = obj.stringField("request_id") ?: rpcId ?: "req-unknown",
            rpcId = rpcId,
            sessionId = obj.stringField("session_id") ?: "",
            toolName = obj.stringField("tool_name") ?: obj.stringField("kind") ?: "command",
            command = obj.stringField("command") ?: obj.stringField("description") ?: "",
            description = obj.stringField("description") ?: "",
            path = obj.stringField("path"),
            host = obj.stringField("host"),
            risk = RiskLevel.fromWire(obj.stringField("risk")),
            choices = choices,
        )
    }

    private fun JsonObject.stringField(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonElement.asStringId(): String =
        (this as? JsonPrimitive)?.contentOrNull ?: toString()
}
