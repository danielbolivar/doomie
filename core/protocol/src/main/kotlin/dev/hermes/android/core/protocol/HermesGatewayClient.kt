package dev.hermes.android.core.protocol

import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.ApprovalChoice
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.model.GroupRoom
import dev.hermes.android.core.model.HermesProject
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * OpenRPC 2.0 WebSocket client for Hermes Gateway (:9120 /api/ws).
 */
class HermesGatewayClient(
    private val httpClient: HermesHttpClient = HermesHttpClient(),
    private val appVersion: String = "0.1.0",
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val rpcIdCounter = AtomicLong(1L)
    private val pendingRpc = ConcurrentHashMap<Long, CompletableDeferred<JsonElement>>()

    private var socketSession: DefaultClientWebSocketSession? = null
    private var readerJob: Job? = null

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _events = MutableSharedFlow<HermesGatewayEvent>(extraBufferCapacity = 128)
    val events: SharedFlow<HermesGatewayEvent> = _events.asSharedFlow()

    suspend fun connect(
        serverUrl: String,
        bearerToken: String?,
    ): Result<HealthResponse> = runCatching {
        disconnect()
        _connectionState.value = ConnectionState.Connecting

        val normalizedUrl = HermesHttpClient.normalizeBaseUrl(serverUrl)
        val health = httpClient.fetchHealth(normalizedUrl)

        val ticket = if (!bearerToken.isNullOrBlank()) {
            runCatching { httpClient.requestWsTicket(normalizedUrl, bearerToken).ticket }.getOrNull()
        } else {
            null
        }

        val wsUrl = HermesHttpClient.buildWebSocketUrl(
            baseUrl = normalizedUrl,
            path = "/api/ws",
            ticket = ticket,
            token = if (ticket.isNullOrBlank()) bearerToken else null,
        )

        val session = httpClient.httpClient.webSocketSession(wsUrl)
        socketSession = session

        readerJob = scope.launch {
            runCatching {
                for (frame in session.incoming) {
                    if (frame is Frame.Text) {
                        handleIncomingText(frame.readText())
                    }
                }
            }.onFailure { err ->
                _connectionState.value = ConnectionState.Error(err.message ?: "Connection closed")
            }
        }

        // Send required Hermes 1.0.x capabilities handshake
        sendCapabilities()

        _connectionState.value = ConnectionState.Connected(
            serverUrl = normalizedUrl,
            serverVersion = health.displayVersion.ifBlank { health.version.ifBlank { "1.0.x" } },
        )
        health
    }.onFailure { err ->
        _connectionState.value = ConnectionState.Error(err.message ?: "Unable to connect")
    }

    suspend fun disconnect() {
        readerJob?.cancel()
        readerJob = null
        runCatching { socketSession?.close() }.getOrNull()
        socketSession = null
        pendingRpc.values.forEach { it.cancel() }
        pendingRpc.clear()
        _connectionState.value = ConnectionState.Disconnected
    }

    suspend fun sendCapabilities(): JsonElement =
        callRpc(
            method = "client.capabilities",
            params = HermesJson.encodeToJsonElement(
                ClientCapabilitiesParams(
                    serverRequests = true,
                    client = ClientInfoDto(
                        name = "hermes-android",
                        version = appVersion,
                        kind = "android",
                    ),
                ),
            ),
        )

    suspend fun listProfiles(): List<AgentProfile> {
        val result = callRpc("profiles.list")
        val array = when (result) {
            is JsonArray -> result
            is JsonObject -> result["profiles"] as? JsonArray ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
        }
        return array.mapIndexedNotNull { idx, elem ->
            runCatching { HermesJson.decodeFromJsonElement<ProfileDto>(elem).toDomain(idx) }.getOrNull()
        }
    }

    suspend fun listGroups(): List<GroupRoom> {
        val result = callRpc("groups.list")
        val array = when (result) {
            is JsonArray -> result
            is JsonObject -> result["groups"] as? JsonArray ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
        }
        return array.mapNotNull { elem ->
            runCatching { HermesJson.decodeFromJsonElement<GroupSummaryDto>(elem).toDomain() }.getOrNull()
        }
    }

    suspend fun getGroupState(groupId: String): JsonElement =
        callRpc("groups.state", buildJsonObject { put("group_id", groupId) })

    suspend fun sendGroupMessage(groupId: String, text: String): JsonElement =
        callRpc("groups.send", HermesJson.encodeToJsonElement(GroupSendParams(groupId, text)))

    suspend fun getProjectsTree(
        profile: String? = null,
        pinnedIds: List<String> = emptyList(),
    ): List<HermesProject> {
        val result = callRpc(
            method = "projects.tree",
            params = HermesJson.encodeToJsonElement(
                ProjectsTreeParams(profile = profile, pinnedIds = pinnedIds),
            ),
        )
        val array = when (result) {
            is JsonArray -> result
            is JsonObject -> (result["projects"] ?: result["nodes"]) as? JsonArray ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
        }
        return array.mapIndexedNotNull { idx, elem ->
            runCatching { HermesJson.decodeFromJsonElement<ProjectTreeNodeDto>(elem).toDomain(idx) }.getOrNull()
        }
    }

    suspend fun getProjectSessions(
        projectId: String,
        cursor: String? = null,
        pinnedIds: List<String> = emptyList(),
    ): JsonElement =
        callRpc(
            method = "projects.project_sessions",
            params = HermesJson.encodeToJsonElement(
                ProjectSessionsParams(projectId = projectId, cursor = cursor, pinnedIds = pinnedIds),
            ),
        )

    suspend fun createSession(profile: String, title: String? = null): String {
        val res = callRpc(
            method = "session.create",
            params = HermesJson.encodeToJsonElement(SessionCreateParams(profile = profile, title = title)),
        )
        return (res as? JsonObject)?.get("session_id")?.jsonPrimitive?.content
            ?: "sess-${System.currentTimeMillis()}"
    }

    suspend fun submitPrompt(
        sessionId: String,
        profile: String,
        text: String,
        voiceTurn: Boolean = false,
    ): JsonElement =
        callRpc(
            method = "prompt.submit",
            params = HermesJson.encodeToJsonElement(
                PromptSubmitParams(
                    sessionId = sessionId,
                    profile = profile,
                    text = text,
                    voiceTurn = voiceTurn,
                ),
            ),
        )

    suspend fun interruptSession(sessionId: String): JsonElement =
        callRpc(
            method = "session.interrupt",
            params = HermesJson.encodeToJsonElement(SessionControlParams(sessionId = sessionId)),
        )

    suspend fun steerSession(sessionId: String, text: String): JsonElement =
        callRpc(
            method = "session.steer",
            params = HermesJson.encodeToJsonElement(SessionControlParams(sessionId = sessionId, text = text)),
        )

    suspend fun respondApproval(
        requestId: String,
        choice: ApprovalChoice,
        rpcId: String? = null,
    ) {
        val session = socketSession ?: return
        if (!rpcId.isNullOrBlank()) {
            val reply = JsonRpcClientReply(
                id = rpcId,
                result = buildJsonObject {
                    put("decision", choice.wireValue)
                    put("approved", choice != ApprovalChoice.DENY)
                },
            )
            session.send(Frame.Text(HermesJson.encodeToString(reply)))
        } else {
            callRpc(
                method = "approval.respond",
                params = HermesJson.encodeToJsonElement(
                    ApprovalRespondParams(requestId = requestId, decision = choice.wireValue),
                ),
            )
        }
    }

    suspend fun callRpc(
        method: String,
        params: JsonElement? = null,
        timeoutMs: Long = 15_000L,
    ): JsonElement {
        val session = socketSession ?: error("Not connected to Hermes Gateway")
        val id = rpcIdCounter.getAndIncrement()
        val deferred = CompletableDeferred<JsonElement>()
        pendingRpc[id] = deferred

        val payload = HermesJson.encodeToString(
            JsonRpcRequest(id = id, method = method, params = params),
        )
        session.send(Frame.Text(payload))

        return try {
            withTimeout(timeoutMs) { deferred.await() }
        } finally {
            pendingRpc.remove(id)
        }
    }

    private fun handleIncomingText(raw: String) {
        val envelope = runCatching { HermesJson.decodeFromString<JsonRpcEnvelope>(raw) }.getOrNull()
            ?: return

        // Response to an outbound client RPC call
        val numericId = envelope.id?.jsonPrimitive?.content?.toLongOrNull()
        if (numericId != null && envelope.method == null) {
            val pending = pendingRpc.remove(numericId) ?: return
            if (envelope.error != null) {
                pending.completeExceptionally(IllegalStateException(envelope.error.message))
            } else {
                pending.complete(envelope.result ?: JsonObject(emptyMap()))
            }
            return
        }

        // Server event or Server -> Client request
        val event = HermesEventParser.parseFrame(raw) ?: return
        if (event is HermesGatewayEvent.GatewayReady) {
            val current = _connectionState.value
            if (current is ConnectionState.Connected) {
                _connectionState.value = current.copy(
                    serverVersion = event.version.ifBlank { current.serverVersion },
                    replayEpoch = event.replayEpoch,
                )
            }
        }
        _events.tryEmit(event)
    }
}
