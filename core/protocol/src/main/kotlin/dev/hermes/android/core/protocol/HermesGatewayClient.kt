package dev.hermes.android.core.protocol

import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.AgentProfileDetails
import dev.hermes.android.core.model.AgentSessionSummary
import dev.hermes.android.core.model.ApprovalChoice
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.model.GroupRoom
import dev.hermes.android.core.model.GroupRoomEvent
import dev.hermes.android.core.model.HermesProject
import dev.hermes.android.core.model.ProjectSessionSummary
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

/**
 * OpenRPC 2.0 WebSocket client for Hermes Gateway (:9120 /api/ws) with lossless
 * `replay_epoch` / watermark reconciliation and jittered exponential backoff reconnect.
 */
class HermesGatewayClient(
    private val httpClient: HermesHttpClient = HermesHttpClient(),
    private val appVersion: String = "0.1.0",
    private val tokenProvider: TokenProvider? = null,
    private val autoReconnect: Boolean = true,
    private val readyTimeoutMs: Long = 1_500L,
    private val baseReconnectDelayMs: Long = 1_000L,
    private val maxReconnectDelayMs: Long = 30_000L,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val socketOpener: (suspend (wsUrl: String) -> WebSocketSession)? = null,
) {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    @OptIn(ExperimentalCoroutinesApi::class)
    private val watermarkDispatcher = ioDispatcher.limitedParallelism(1)
    private val rpcIdCounter = AtomicLong(1L)
    private val connectionGeneration = AtomicLong(0L)
    private val manualDisconnect = AtomicBoolean(false)
    private val pendingRpc = ConcurrentHashMap<Long, CompletableDeferred<JsonElement>>()
    private val trackedSessions = ConcurrentHashMap<String, String>()
    private val subscribedSessions = ConcurrentHashMap<String, String>()
    private val sessionExecutionGenerations = ConcurrentHashMap<String, Long>()
    private val promptExecutionGenerations = ConcurrentHashMap<String, Long>()
    private val networkSignal = Channel<Unit>(Channel.CONFLATED)

    fun isSessionSubscribed(sessionId: String): Boolean =
        subscribedSessions.containsKey(sessionId)

    @Volatile
    private var socketSession: WebSocketSession? = null
    private var readerJob: Job? = null
    private var reconnectJob: Job? = null
    @Volatile
    private var readyDeferred: CompletableDeferred<HermesGatewayEvent.GatewayReady>? = null
    @Volatile
    private var lastServerUrl: String? = null
    @Volatile
    private var lastBearerToken: String? = null

    private var watermarkProvider: (suspend () -> Map<String, Long>)? = null
    private var cachedReplayEpochProvider: (suspend () -> String?)? = null
    private var onReplayEpochChanged: (suspend (newEpoch: String?) -> Unit)? = null
    private var onWatermarkUpdated: (suspend (sessionId: String, seq: Long, replayEpoch: String?) -> Unit)? = null
    private var onReconnectRehydrate: (suspend (replayEpochChanged: Boolean) -> Unit)? = null

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _events = MutableSharedFlow<HermesGatewayEvent>(extraBufferCapacity = 512)
    val events: SharedFlow<HermesGatewayEvent> = _events.asSharedFlow()

    fun configureSyncHooks(
        watermarkProvider: (suspend () -> Map<String, Long>)? = null,
        cachedReplayEpochProvider: (suspend () -> String?)? = null,
        onReplayEpochChanged: (suspend (newEpoch: String?) -> Unit)? = null,
        onWatermarkUpdated: (suspend (sessionId: String, seq: Long, replayEpoch: String?) -> Unit)? = null,
        onReconnectRehydrate: (suspend (replayEpochChanged: Boolean) -> Unit)? = null,
    ) {
        this.watermarkProvider = watermarkProvider
        this.cachedReplayEpochProvider = cachedReplayEpochProvider
        this.onReplayEpochChanged = onReplayEpochChanged
        this.onWatermarkUpdated = onWatermarkUpdated
        this.onReconnectRehydrate = onReconnectRehydrate
    }

    suspend fun connect(
        serverUrl: String,
        bearerToken: String? = null,
    ): Result<HealthResponse> {
        manualDisconnect.set(false)
        reconnectJob?.cancel()
        reconnectJob = null
        lastServerUrl = serverUrl
        lastBearerToken = bearerToken
        val gen = connectionGeneration.incrementAndGet()
        return connectInternal(
            serverUrl = serverUrl,
            bearerToken = bearerToken,
            isReconnect = false,
            gen = gen,
        )
    }

    private suspend fun connectInternal(
        serverUrl: String,
        bearerToken: String?,
        isReconnect: Boolean,
        gen: Long,
    ): Result<HealthResponse> = runCatching {
        if (connectionGeneration.get() != gen || manualDisconnect.get()) {
            throw CancellationException("Connection attempt superseded")
        }
        closeActiveSocketOnly()
        _connectionState.value = ConnectionState.Connecting

        val normalizedUrl = HermesHttpClient.normalizeBaseUrl(serverUrl)
        val health = httpClient.fetchHealth(normalizedUrl)
        val effectiveToken = bearerToken?.takeIf { it.isNotBlank() }
            ?: tokenProvider?.currentAccessToken()?.takeIf { it.isNotBlank() }

        val ticket = if (!effectiveToken.isNullOrBlank()) {
            runCatching {
                httpClient.requestSocketTickets(
                    baseUrl = normalizedUrl,
                    bearerToken = effectiveToken,
                    sockets = listOf("gateway"),
                )["gateway"]
            }.getOrNull()
        } else {
            null
        }

        val wsUrl = HermesHttpClient.buildWebSocketUrl(
            baseUrl = normalizedUrl,
            path = "/api/ws",
            ticket = ticket,
            token = if (ticket.isNullOrBlank()) effectiveToken else null,
        )

        val session = socketOpener?.invoke(wsUrl)
            ?: httpClient.httpClient.webSocketSession(wsUrl)
        if (connectionGeneration.get() != gen || manualDisconnect.get()) {
            runCatching { session.close() }
            throw CancellationException("Connection attempt superseded")
        }
        socketSession = session

        val readySignal = CompletableDeferred<HermesGatewayEvent.GatewayReady>()
        readyDeferred = readySignal

        readerJob = scope.launch {
            var disconnectReason: String? = null
            try {
                for (frame in session.incoming) {
                    if (frame is Frame.Text) {
                        handleIncomingText(frame.readText())
                    }
                }
                disconnectReason = "Connection closed"
            } catch (err: Throwable) {
                disconnectReason = err.message ?: "Connection closed"
            } finally {
                if (connectionGeneration.get() == gen) {
                    pendingRpc.values.forEach {
                        it.completeExceptionally(IllegalStateException(disconnectReason ?: "Disconnected"))
                    }
                    pendingRpc.clear()
                    if (!manualDisconnect.get()) {
                        _connectionState.value = ConnectionState.Error(disconnectReason ?: "Connection closed")
                        if (autoReconnect) {
                            scheduleReconnect(normalizedUrl, gen)
                        }
                    }
                }
            }
        }

        val readyEvent = withTimeoutOrNull(readyTimeoutMs) { readySignal.await() }
        readyDeferred = null

        // Send mandatory Hermes 1.0.x capabilities handshake with server_requests = true
        sendCapabilities()

        val newEpoch = readyEvent?.replayEpoch
        _connectionState.value = ConnectionState.Connected(
            serverUrl = normalizedUrl,
            serverVersion = readyEvent?.version?.ifBlank { null }
                ?: health.displayVersion.ifBlank { health.version.ifBlank { "1.0.x" } },
            replayEpoch = newEpoch,
        )

        reconcileOnReady(newEpoch = newEpoch, isReconnect = isReconnect)
        health
    }.onFailure { err ->
        if (!manualDisconnect.get() && connectionGeneration.get() == gen) {
            _connectionState.value = ConnectionState.Error(err.message ?: "Unable to connect")
        }
    }

    private suspend fun reconcileOnReady(
        newEpoch: String?,
        isReconnect: Boolean,
    ) {
        val cachedEpoch = cachedReplayEpochProvider?.invoke()
        val watermarks = watermarkProvider?.invoke().orEmpty()
        val epochChanged = newEpoch != null && cachedEpoch != null && newEpoch != cachedEpoch

        if (epochChanged) {
            try { onReplayEpochChanged?.invoke(newEpoch) } catch (_: Throwable) {}
            trackedSessions.forEach { (sessionId, profile) ->
                try {
                    val resumed = resumeSession(sessionId = sessionId, profile = profile)
                    _events.emit(HermesGatewayEvent.SessionResumed(resumed))
                } catch (_: Throwable) {}
            }
            try { onReconnectRehydrate?.invoke(true) } catch (_: Throwable) {}
            return
        }

        if (watermarks.isNotEmpty()) {
            val profilesMap = watermarks.keys.mapNotNull { sid ->
                trackedSessions[sid]?.let { sid to it }
            }.toMap()
            try {
                sendClientHello(
                    replayEpoch = newEpoch,
                    watermarks = watermarks,
                    sessionProfiles = profilesMap,
                )
            } catch (_: Throwable) {}
            watermarks.forEach { (sessionId, lastSeq) ->
                val profile = trackedSessions[sessionId]
                val missed = runCatching {
                    getEventsSince(sessionId = sessionId, sinceSeq = lastSeq, profile = profile)
                }.getOrDefault(emptyList())
                missed.forEach { evt ->
                    val evtSeq = evt.eventSeq
                    if (evtSeq != null &&
                        evt !is HermesGatewayEvent.MessageDelta &&
                        evt !is HermesGatewayEvent.ReasoningDelta
                    ) {
                        try { onWatermarkUpdated?.invoke(sessionId, evtSeq, newEpoch) } catch (_: Throwable) {}
                    }
                    _events.emit(evt)
                }
            }
            try { onReconnectRehydrate?.invoke(false) } catch (_: Throwable) {}
        } else if (isReconnect) {
            trackedSessions.forEach { (sessionId, profile) ->
                try {
                    val resumed = resumeSession(sessionId = sessionId, profile = profile)
                    _events.emit(HermesGatewayEvent.SessionResumed(resumed))
                } catch (_: Throwable) {}
            }
            try { onReconnectRehydrate?.invoke(false) } catch (_: Throwable) {}
        }
    }

    private fun scheduleReconnect(
        serverUrl: String,
        failedGeneration: Long,
    ) {
        if (reconnectJob?.isActive == true) return
        reconnectJob = scope.launch {
            var attempt = 0
            while (!manualDisconnect.get() && connectionGeneration.get() == failedGeneration) {
                val delayMs = computeBackoffDelayMs(attempt)
                // Drain any stale network signal before waiting
                while (networkSignal.tryReceive().isSuccess) { /* drained */ }
                withTimeoutOrNull(delayMs) {
                    networkSignal.receive()
                }
                if (manualDisconnect.get() || connectionGeneration.get() != failedGeneration) break

                val result = connectInternal(
                    serverUrl = serverUrl,
                    bearerToken = lastBearerToken,
                    isReconnect = true,
                    gen = failedGeneration,
                )
                if (result.isSuccess) {
                    break
                }
                attempt++
            }
        }
    }

    fun notifyNetworkAvailable() {
        if (manualDisconnect.get()) return
        val signaled = networkSignal.trySend(Unit).isSuccess
        val currentState = _connectionState.value
        val url = lastServerUrl
        if (autoReconnect && url != null && currentState is ConnectionState.Error && reconnectJob?.isActive != true) {
            val gen = connectionGeneration.get()
            scheduleReconnect(HermesHttpClient.normalizeBaseUrl(url), gen)
        } else if (!signaled) {
            networkSignal.trySend(Unit)
        }
    }

    internal fun computeBackoffDelayMs(
        attempt: Int,
        jitterRatio: Double = Random.nextDouble(0.0, 0.2),
    ): Long {
        val shift = attempt.coerceIn(0, 5)
        val raw = (baseReconnectDelayMs shl shift).coerceAtMost(maxReconnectDelayMs)
        val jitter = (raw * jitterRatio.coerceIn(0.0, 0.25)).toLong()
        return (raw + jitter).coerceAtMost(maxReconnectDelayMs)
    }

    private suspend fun closeActiveSocketOnly() {
        readerJob?.cancel()
        readerJob = null
        readyDeferred?.cancel()
        readyDeferred = null
        try {
            socketSession?.close()
        } catch (_: Throwable) {
        }
        socketSession = null
        pendingRpc.values.forEach { it.cancel() }
        pendingRpc.clear()
        subscribedSessions.clear()
    }

    suspend fun disconnect() {
        manualDisconnect.set(true)
        connectionGeneration.incrementAndGet()
        reconnectJob?.cancel()
        reconnectJob = null
        closeActiveSocketOnly()
        _connectionState.value = ConnectionState.Disconnected
    }

    fun close() {
        manualDisconnect.set(true)
        connectionGeneration.incrementAndGet()
        reconnectJob?.cancel()
        readerJob?.cancel()
        scope.cancel()
    }

    suspend fun sendCapabilities(): JsonElement =
        callRpc(
            method = "client.capabilities",
            params = HermesJson.encodeToJsonElement(
                ClientCapabilitiesParams(
                    serverRequests = true,
                    client = ClientInfoDto(
                        name = "doomie-android",
                        version = appVersion,
                        kind = "android",
                    ),
                ),
            ),
        )

    suspend fun sendClientHello(
        replayEpoch: String?,
        watermarks: Map<String, Long>,
        sessionProfiles: Map<String, String> = emptyMap(),
    ): JsonElement =
        callRpc(
            method = "client.hello",
            params = HermesJson.encodeToJsonElement(
                ClientHelloParams(
                    capabilities = ClientCapabilitiesParams(
                        serverRequests = true,
                        client = ClientInfoDto(
                            name = "doomie-android",
                            version = appVersion,
                            kind = "android",
                        ),
                    ),
                    replayEpoch = replayEpoch,
                    watermarks = watermarks,
                    sessionProfiles = sessionProfiles,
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

    suspend fun fetchProfileAsset(profile: String): String? {
        val result = callRpc(
            method = "profiles.get_asset",
            params = buildJsonObject {
                put("name", profile)
                put("asset", "avatar")
            },
        )
        val obj = result as? JsonObject ?: return null
        val found = (obj["found"] as? JsonPrimitive)?.contentOrNull?.toBooleanStrictOrNull()
        if (found == false) return null
        return listOf("data", "data_url", "dataUrl", "url", "asset")
            .firstNotNullOfOrNull { k -> (obj[k] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } }
    }

    suspend fun describeProfile(name: String): AgentProfileDetails {
        val result = callRpc(
            method = "profiles.describe",
            params = buildJsonObject { put("name", name) },
        )
        val obj = result as? JsonObject ?: JsonObject(emptyMap())
        val modelObj = obj["model"] as? JsonObject
        val skillsArr = obj["skills"] as? JsonArray
        val enabledSkills = skillsArr?.count { elem ->
            ((elem as? JsonObject)?.get("enabled") as? JsonPrimitive)?.contentOrNull?.toBooleanStrictOrNull() != false
        } ?: 0
        val toolsetsArr = obj["toolsets"] as? JsonArray
        val enabledToolsets = toolsetsArr?.count { elem ->
            ((elem as? JsonObject)?.get("enabled") as? JsonPrimitive)?.contentOrNull?.toBooleanStrictOrNull() == true
        } ?: 0
        val mcpArr = obj["mcp_servers"] as? JsonArray
        val mcpNames = mcpArr?.mapNotNull { elem ->
            val m = elem as? JsonObject ?: return@mapNotNull null
            val enabled = (m["enabled"] as? JsonPrimitive)?.contentOrNull?.toBooleanStrictOrNull() != false
            if (!enabled) return@mapNotNull null
            (m["name"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        }.orEmpty()

        return AgentProfileDetails(
            id = (obj["name"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: name,
            description = (obj["description"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            soul = (obj["soul"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            model = (modelObj?.get("default") as? JsonPrimitive)?.contentOrNull.orEmpty(),
            provider = (modelObj?.get("provider") as? JsonPrimitive)?.contentOrNull.orEmpty(),
            enabledSkillCount = enabledSkills,
            totalSkillCount = skillsArr?.size ?: 0,
            enabledToolsetCount = enabledToolsets,
            mcpServerNames = mcpNames,
        )
    }

    suspend fun configureProfile(
        name: String,
        displayName: String? = null,
        accentHex: Long? = null,
        description: String? = null,
        soul: String? = null,
        buddyShape: dev.hermes.android.core.model.BuddyShape? = null,
        visorHex: Long? = null,
    ): JsonElement {
        val botsMeta = buildJsonObject {
            if (!displayName.isNullOrBlank()) put("title", displayName.trim())
            if (accentHex != null) {
                val rgb = accentHex and 0xFFFFFFL
                put("accent", String.format("#%06X", rgb))
            }
            if (buddyShape != null) {
                put("buddyShape", buddyShape.wireValue)
            }
            if (visorHex != null) {
                val rgb = visorHex and 0xFFFFFFL
                put("visor", String.format("#%06X", rgb))
            }
        }
        return callRpc(
            method = "profiles.configure",
            params = buildJsonObject {
                put("name", name)
                if (botsMeta.isNotEmpty()) {
                    put("ui_meta", buildJsonObject { put("hermes-bots", botsMeta) })
                }
                if (description != null) put("description", description)
                if (soul != null) put("soul", soul)
            },
        )
    }

    suspend fun setProfileAvatar(
        name: String,
        dataUrl: String? = null,
        clear: Boolean = false,
    ): JsonElement = callRpc(
        method = "profiles.set_asset",
        params = buildJsonObject {
            put("name", name)
            put("asset", "avatar")
            if (clear) {
                put("clear", true)
            } else if (!dataUrl.isNullOrBlank()) {
                put("data", dataUrl)
            }
        },
    )

    suspend fun createProfile(
        name: String,
        description: String? = null,
        soul: String? = null,
    ): JsonElement = callRpc(
        method = "profiles.create",
        params = buildJsonObject {
            put("name", name)
            if (!description.isNullOrBlank()) put("description", description)
            if (!soul.isNullOrBlank()) put("soul", soul)
        },
    )

    suspend fun listGroups(
        profile: String? = null,
        includeDisbanded: Boolean = false,
        limit: Int? = null,
        offset: Int? = null,
    ): List<GroupRoom> {
        val params = buildJsonObject {
            if (!profile.isNullOrBlank()) put("profile", profile)
            if (includeDisbanded) put("include_disbanded", true)
            if (limit != null) put("limit", limit)
            if (offset != null) put("offset", offset)
        }
        val result = callRpc("groups.list", params.takeIf { it.isNotEmpty() })
        val array = when (result) {
            is JsonArray -> result
            is JsonObject -> (result["rooms"] ?: result["groups"]) as? JsonArray ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
        }
        return array.mapNotNull { elem ->
            runCatching { HermesJson.decodeFromJsonElement<GroupSummaryDto>(elem).toDomain() }.getOrNull()
        }
    }

    suspend fun getGroupState(roomId: String, profile: String? = null): JsonElement =
        callRpc(
            method = "groups.state",
            params = buildJsonObject {
                put("room_id", roomId)
                if (!profile.isNullOrBlank()) put("profile", profile.trim())
            },
        )

    suspend fun getGroupStateSnapshot(roomId: String, profile: String? = null): GroupStateSnapshot =
        parseGroupState(getGroupState(roomId = roomId, profile = profile))

    suspend fun getGroupLog(
        roomId: String,
        sinceSeq: Long? = null,
        limit: Int = 100,
        profile: String? = null,
    ): List<GroupRoomEvent> {
        val collected = mutableListOf<GroupRoomEvent>()
        var cursor: Long? = sinceSeq
        val cleanProfile = profile?.trim()?.takeIf { it.isNotEmpty() }
        repeat(20) {
            val result = callRpc(
                method = "groups.log",
                params = buildJsonObject {
                    put("room_id", roomId)
                    if (cursor != null) put("since_seq", cursor!!)
                    put("limit", limit)
                    if (cleanProfile != null) put("profile", cleanProfile)
                },
            )
            val array = when (result) {
                is JsonArray -> result
                is JsonObject -> (result["events"] ?: result["log"]) as? JsonArray ?: JsonArray(emptyList())
                else -> JsonArray(emptyList())
            }
            val page = array.mapNotNull { elem ->
                runCatching { HermesJson.decodeFromJsonElement<GroupRoomEventDto>(elem).toDomain() }.getOrNull()
            }
            collected += page
            val hasMore = (result as? JsonObject)?.get("has_more")?.let {
                (it as? JsonPrimitive)?.contentOrNull?.toBooleanStrictOrNull() == true
            } ?: false
            val nextCursor = (result as? JsonObject)?.get("cursor")?.let {
                (it as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
            } ?: page.maxOfOrNull { it.seq }
            val currentCursor = cursor
            if (!hasMore || nextCursor == null || (currentCursor != null && nextCursor <= currentCursor)) {
                return collected
            }
            cursor = nextCursor
        }
        return collected
    }

    suspend fun uploadGroupAttachment(
        roomId: String,
        uploadId: String,
        name: String,
        declaredMime: String,
        isImageHint: Boolean,
        bytes: ByteArray,
    ): GroupAttachmentManifestDto {
        require(bytes.isNotEmpty()) { "Attachment file is empty" }
        val (kind, mime) = resolveGroupAttachmentKindAndMime(
            bytes = bytes,
            declaredMime = declaredMime,
            isImageHint = isImageHint,
        )
        val safeUploadId = uploadId
            .replace(Regex("[^A-Za-z0-9._:-]"), "_")
            .trimStart('.', '_', ':', '-')
            .take(96)
            .ifBlank { "up_${UUID.randomUUID().toString().take(12)}" }
        val safeName = name
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[\\u0000\\r\\n]"), " ")
            .trim()
            .take(255)
            .takeIf { it.isNotEmpty() && it != "." && it != ".." }
            ?: "attachment"
        val encoded = java.util.Base64.getEncoder().encodeToString(bytes)
        val result = callRpc(
            method = "groups.attachment.upload",
            params = buildJsonObject {
                put("room_id", roomId)
                put("upload_id", safeUploadId)
                put("kind", kind)
                put("name", safeName)
                put("mime", mime)
                put("data_base64", encoded)
            },
            timeoutMs = 45_000L,
        )
        val rootObj = result as? JsonObject
            ?: throw IllegalStateException("Unexpected groups.attachment.upload response")
        val obj = (rootObj["attachment"] as? JsonObject) ?: rootObj
        val attachmentId = (obj["attachment_id"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Missing attachment_id from groups.attachment.upload")
        return GroupAttachmentManifestDto(
            attachmentId = attachmentId,
            kind = (obj["kind"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: kind,
            name = (obj["name"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: safeName,
            size = (obj["size"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: bytes.size.toLong(),
            mime = (obj["mime"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: mime,
        )
    }

    suspend fun sendGroupMessage(
        roomId: String,
        text: String,
        @Suppress("UNUSED_PARAMETER")
        mentions: List<String> = emptyList(),
        eventId: String? = null,
        threadId: String? = null,
        attachments: List<GroupAttachmentManifestDto> = emptyList(),
    ): JsonElement {
        val resolvedEventId = eventId?.trim()?.takeIf { it.isNotEmpty() } ?: UUID.randomUUID().toString()
        val resolvedThreadId = threadId?.trim()?.takeIf { it.isNotEmpty() } ?: resolvedEventId
        return callRpc(
            method = "groups.send",
            params = HermesJson.encodeToJsonElement(
                GroupSendParams(
                    roomId = roomId,
                    eventId = resolvedEventId,
                    payload = GroupMessagePayloadDto(
                        text = text,
                        threadId = resolvedThreadId,
                        attachments = attachments.takeIf { it.isNotEmpty() },
                    ),
                ),
            ),
        )
    }

    suspend fun approveGroupMember(
        roomId: String,
        memberId: String,
        taskId: String,
        executionGeneration: Long,
        choice: ApprovalChoice,
        requestId: String,
    ): JsonElement =
        callRpc(
            method = "groups.approve",
            params = buildJsonObject {
                put("room_id", roomId)
                put("member_id", memberId)
                put("task_id", taskId)
                put("execution_generation", executionGeneration)
                put("choice", choice.wireValue)
                put("request_id", requestId)
            },
        )

    suspend fun createGroup(
        name: String,
        members: List<String>,
        context: String? = null,
        roomId: String = UUID.randomUUID().toString(),
        memberDisplayNames: Map<String, String> = emptyMap(),
        profile: String? = null,
    ): GroupRoom {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Group name must not be empty" }
        val roster = buildLocalGroupMemberInputs(members, memberDisplayNames)
        require(roster.size >= MIN_GROUP_MEMBERS) {
            "Select at least $MIN_GROUP_MEMBERS agents to create a group"
        }
        require(roster.size <= MAX_GROUP_MEMBERS) {
            "Groups support up to $MAX_GROUP_MEMBERS agents"
        }

        val resolvedRoomId = roomId.trim().ifEmpty { UUID.randomUUID().toString() }
        val resolvedProfile = profile?.trim()?.takeIf { it.isNotEmpty() }
        val result = callRpc(
            method = "groups.create",
            params = HermesJson.encodeToJsonElement(
                GroupCreateParams(
                    roomId = resolvedRoomId,
                    name = cleanName,
                    members = roster,
                    profile = resolvedProfile,
                ),
            ),
        )
        val target = (result as? JsonObject)?.let { obj ->
            (obj["room"] ?: obj["group"]) as? JsonObject ?: obj
        } ?: result
        val created = HermesJson.decodeFromJsonElement<GroupSummaryDto>(target).toDomain()

        val cleanContext = context?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanContext != null) {
            val (purpose, notes) = if (!cleanContext.contains('\n') && cleanContext.length <= MAX_GROUP_PURPOSE_CHARS) {
                cleanContext to ""
            } else {
                "" to truncateUtf8(cleanContext, MAX_GROUP_NOTES_BYTES)
            }
            runCatching {
                setGroupContext(
                    roomId = created.id,
                    purpose = purpose,
                    notes = notes,
                    profile = resolvedProfile,
                )
            }
        }
        return created
    }

    suspend fun setGroupContext(
        roomId: String,
        purpose: String,
        notes: String = "",
        eventId: String = UUID.randomUUID().toString(),
        profile: String? = null,
    ): JsonElement =
        callRpc(
            method = "groups.context",
            params = HermesJson.encodeToJsonElement(
                GroupContextParams(
                    roomId = roomId,
                    eventId = eventId.trim().ifEmpty { UUID.randomUUID().toString() },
                    purpose = purpose.trim().take(MAX_GROUP_PURPOSE_CHARS),
                    notes = truncateUtf8(notes.trim(), MAX_GROUP_NOTES_BYTES),
                    profile = profile?.trim()?.takeIf { it.isNotEmpty() },
                ),
            ),
        )

    suspend fun renameGroup(
        roomId: String,
        name: String,
        eventId: String = UUID.randomUUID().toString(),
        profile: String? = null,
    ): JsonElement =
        callRpc(
            method = "groups.rename",
            params = buildJsonObject {
                put("room_id", roomId)
                put("event_id", eventId.trim().ifEmpty { UUID.randomUUID().toString() })
                put("name", name.trim())
                if (!profile.isNullOrBlank()) put("profile", profile.trim())
            },
        )

    suspend fun updateGroupMembers(
        roomId: String,
        members: List<String>,
        eventId: String = UUID.randomUUID().toString(),
        expectedRevision: Long? = null,
        memberDisplayNames: Map<String, String> = emptyMap(),
        profile: String? = null,
    ): JsonElement {
        val cleanProfile = profile?.trim()?.takeIf { it.isNotEmpty() }
        val existingByProfile = mutableMapOf<String, JsonObject>()
        val resolvedRevision = expectedRevision ?: run {
            val stateObj = runCatching { getGroupState(roomId, profile = cleanProfile) as? JsonObject }.getOrNull()
            val roomObj = (stateObj?.get("room") as? JsonObject) ?: stateObj
            val existingArr = roomObj?.get("members") as? JsonArray
            existingArr?.forEach { elem ->
                val obj = elem as? JsonObject ?: return@forEach
                val prof = (obj["profile"] as? JsonPrimitive)?.contentOrNull?.trim()
                    ?: (obj["member_id"] as? JsonPrimitive)?.contentOrNull?.trim()
                if (!prof.isNullOrEmpty()) {
                    existingByProfile[prof.lowercase()] = obj
                }
            }
            (roomObj?.get("revision") as? JsonPrimitive)?.longOrNull ?: 1L
        }
        val freshInputs = buildLocalGroupMemberInputs(members, memberDisplayNames)
        require(freshInputs.size >= MIN_GROUP_MEMBERS) {
            "Select at least $MIN_GROUP_MEMBERS agents for a group"
        }
        require(freshInputs.size <= MAX_GROUP_MEMBERS) {
            "Groups support up to $MAX_GROUP_MEMBERS agents"
        }
        val memberElements = JsonArray(
            freshInputs.map { input ->
                existingByProfile[input.profile.lowercase()] ?: HermesJson.encodeToJsonElement(input)
            },
        )
        return callRpc(
            method = "groups.members.update",
            params = buildJsonObject {
                put("room_id", roomId)
                put("event_id", eventId.trim().ifEmpty { UUID.randomUUID().toString() })
                put("expected_revision", resolvedRevision)
                put("members", memberElements)
                if (cleanProfile != null) put("profile", cleanProfile)
            },
        )
    }

    suspend fun stopGroup(
        roomId: String,
        cancelId: String? = null,
        profile: String? = null,
    ): JsonElement =
        callRpc(
            "groups.stop",
            buildJsonObject {
                put("room_id", roomId)
                if (!cancelId.isNullOrBlank()) put("cancel_id", cancelId.trim())
                if (!profile.isNullOrBlank()) put("profile", profile.trim())
            },
        )

    suspend fun continueGroup(
        roomId: String,
        discussionEventId: String,
        profile: String? = null,
    ): JsonElement {
        val cleanRoomId = roomId.trim()
        val cleanDiscussionEventId = discussionEventId.trim()
        require(cleanRoomId.isNotEmpty()) { "roomId must not be blank" }
        require(cleanDiscussionEventId.isNotEmpty()) { "discussionEventId must not be blank" }
        val cleanProfile = profile?.trim()?.takeIf { it.isNotEmpty() }
        return callRpc(
            "groups.continue",
            buildJsonObject {
                put("room_id", cleanRoomId)
                put("discussion_event_id", cleanDiscussionEventId)
                if (cleanProfile != null) put("profile", cleanProfile)
            },
        )
    }

    suspend fun retryGroup(
        roomId: String,
        memberId: String,
        taskId: String,
        executionGeneration: Long = 1L,
        profile: String? = null,
    ): JsonElement {
        val cleanRoomId = roomId.trim()
        val cleanMemberId = memberId.trim()
        val cleanTaskId = taskId.trim()
        require(cleanRoomId.isNotEmpty()) { "roomId must not be blank" }
        require(cleanMemberId.isNotEmpty()) { "memberId must not be blank" }
        require(cleanTaskId.isNotEmpty()) { "taskId must not be blank" }
        require(executionGeneration >= 1L) { "executionGeneration must be >= 1" }
        val cleanProfile = profile?.trim()?.takeIf { it.isNotEmpty() }
        return callRpc(
            "groups.retry",
            buildJsonObject {
                put("room_id", cleanRoomId)
                put("member_id", cleanMemberId)
                put("task_id", cleanTaskId)
                put("execution_generation", executionGeneration)
                if (cleanProfile != null) put("profile", cleanProfile)
            },
        )
    }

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
        profile: String? = null,
        sessionLimit: Int = 50,
    ): JsonElement =
        callRpc(
            method = "projects.project_sessions",
            params = HermesJson.encodeToJsonElement(
                ProjectSessionsParams(
                    projectId = projectId,
                    profile = profile,
                    sessionLimit = sessionLimit,
                    cursor = cursor,
                    pinnedIds = pinnedIds,
                ),
            ),
        )

    suspend fun getProjectSessionsList(
        projectId: String,
        profile: String? = null,
        sessionLimit: Int = 50,
        cursor: String? = null,
        pinnedIds: List<String> = emptyList(),
    ): List<ProjectSessionSummary> {
        val raw = getProjectSessions(
            projectId = projectId,
            cursor = cursor,
            pinnedIds = pinnedIds,
            profile = profile,
            sessionLimit = sessionLimit,
        )
        val fallbackProfile = profile ?: "default"
        val array = when (raw) {
            is JsonArray -> raw
            is JsonObject -> {
                val proj = raw["project"] as? JsonObject
                (proj?.get("previewSessions")
                    ?: proj?.get("preview_sessions")
                    ?: proj?.get("sessions")
                    ?: raw["previewSessions"]
                    ?: raw["preview_sessions"]
                    ?: raw["sessions"]) as? JsonArray ?: JsonArray(emptyList())
            }
            else -> JsonArray(emptyList())
        }
        return array.mapNotNull { elem ->
            runCatching {
                HermesJson.decodeFromJsonElement<ProjectSessionPreviewDto>(elem).toSummary(fallbackProfile)
            }.getOrNull()
        }
    }

    suspend fun createProject(
        name: String,
        path: String? = null,
        profile: String? = null,
        description: String? = null,
        icon: String? = null,
        color: String? = null,
        boardSlug: String? = null,
    ): HermesProject {
        val cleanPath = path?.trim()?.takeIf { it.isNotEmpty() }
        val result = callRpc(
            method = "projects.create",
            params = buildJsonObject {
                put("name", name)
                if (cleanPath != null) {
                    put("primary_path", cleanPath)
                    put("folders", JsonArray(listOf(JsonPrimitive(cleanPath))))
                }
                if (!profile.isNullOrBlank()) put("profile", profile)
                if (!description.isNullOrBlank()) put("description", description)
                if (!icon.isNullOrBlank()) put("icon", icon)
                if (!color.isNullOrBlank()) put("color", color)
                if (!boardSlug.isNullOrBlank()) put("board_slug", boardSlug)
            },
        )
        val target = (result as? JsonObject)?.let { obj ->
            (obj["project"] as? JsonObject) ?: obj
        } ?: result
        return HermesJson.decodeFromJsonElement<ProjectTreeNodeDto>(target).toDomain(0)
    }

    suspend fun updateProject(
        projectId: String,
        name: String? = null,
        description: String? = null,
        icon: String? = null,
        color: String? = null,
        boardSlug: String? = null,
        profile: String? = null,
    ): JsonElement =
        callRpc(
            method = "projects.update",
            params = buildJsonObject {
                put("id", projectId)
                if (!profile.isNullOrBlank()) put("profile", profile)
                if (!name.isNullOrBlank()) put("name", name)
                if (description != null) put("description", description)
                if (icon != null) put("icon", icon)
                if (color != null) put("color", color)
                if (boardSlug != null) put("board_slug", boardSlug)
            },
        )

    fun trackSession(sessionId: String, profile: String) {
        if (sessionId.isNotBlank()) {
            trackedSessions[sessionId] = profile.ifBlank { "default" }
        }
    }

    suspend fun createSession(
        profile: String,
        title: String? = null,
        hidden: Boolean = false,
    ): String {
        val res = callRpc(
            method = "session.create",
            params = HermesJson.encodeToJsonElement(
                SessionCreateParams(
                    profile = profile,
                    source = "gui",
                    title = title,
                    hidden = hidden,
                    requestId = UUID.randomUUID().toString(),
                    followProfileConfig = true,
                ),
            ),
        )
        val obj = res as? JsonObject
        val sessionId = (obj?.get("stored_session_id") as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: (obj?.get("session_id") as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Server did not return a session_id")
        val execGen = (obj?.get("execution_generation") as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: 0L
        trackedSessions[sessionId] = profile
        subscribedSessions[sessionId] = profile
        sessionExecutionGenerations[sessionId] = execGen
        return sessionId
    }

    suspend fun listSessions(
        profile: String = "default",
        scope: String = "stored",
        limit: Int = 30,
        includeHidden: Boolean = false,
        canonicalSessionId: String? = null,
    ): List<AgentSessionSummary> {
        val params = buildJsonObject {
            put("profile", profile)
            put("scope", scope)
            put("limit", limit)
            put("include_hidden", includeHidden)
            if (scope == "stored") {
                put("picker", true)
            }
        }
        val result = try {
            callRpc(method = "session.list", params = params)
        } catch (err: Throwable) {
            // Fallback for older gateways that don't support canonical scope/picker params
            if (err.message.orEmpty().contains("invalid_params", ignoreCase = true)) {
                callRpc(
                    method = "session.list",
                    params = buildJsonObject {
                        put("profile", profile)
                        put("limit", limit)
                        put("include_hidden", includeHidden)
                    },
                )
            } else {
                throw err
            }
        }
        val array = when (result) {
            is JsonArray -> result
            is JsonObject -> result["sessions"] as? JsonArray ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
        }
        return array.mapNotNull { elem ->
            runCatching {
                HermesJson.decodeFromJsonElement<SessionListRowDto>(elem).toDomain(canonicalSessionId)
            }.getOrNull()
        }
    }

    suspend fun resumeSession(
        sessionId: String = "",
        profile: String = "default",
        title: String? = null,
        displayProjection: Boolean = true,
    ): SessionResumeResult {
        if (sessionId.isNotBlank()) {
            trackedSessions[sessionId] = profile
        }
        val primaryParams = buildJsonObject {
            if (sessionId.isNotBlank()) put("session_id", sessionId)
            if (!title.isNullOrBlank()) put("title", title)
            put("profile", profile)
            if (displayProjection) put("display_projection", true)
        }
        val result = try {
            callRpc(method = "session.resume", params = primaryParams)
        } catch (err: Throwable) {
            // Compatibility fallback for older gateways that reject display_projection
            if (displayProjection && err.message.orEmpty().contains("invalid_params", ignoreCase = true)) {
                callRpc(
                    method = "session.resume",
                    params = buildJsonObject {
                        if (sessionId.isNotBlank()) put("session_id", sessionId)
                        if (!title.isNullOrBlank()) put("title", title)
                        put("profile", profile)
                    },
                )
            } else {
                throw err
            }
        }
        val obj = result as? JsonObject ?: JsonObject(emptyMap())
        val parsed = HermesEventParser.parseSessionResume(obj, fallbackSessionId = sessionId)
        val effectiveId = parsed.storedSessionId.ifBlank { parsed.sessionId }
        if (effectiveId.isNotBlank()) {
            trackedSessions[effectiveId] = profile
            subscribedSessions[effectiveId] = profile
            sessionExecutionGenerations[effectiveId] = parsed.executionGeneration
        }
        if (parsed.sessionId.isNotBlank()) {
            trackedSessions[parsed.sessionId] = profile
            subscribedSessions[parsed.sessionId] = profile
            sessionExecutionGenerations[parsed.sessionId] = parsed.executionGeneration
        }
        return parsed
    }

    suspend fun getEventsSince(
        sessionId: String,
        sinceSeq: Long,
        profile: String? = null,
    ): List<HermesGatewayEvent> {
        val result = callRpc(
            method = "session.events.since",
            params = buildJsonObject {
                put("session_id", sessionId)
                if (!profile.isNullOrBlank()) put("profile", profile)
                put("last_sequence", sinceSeq)
            },
        )
        val array = when (result) {
            is JsonArray -> result
            is JsonObject -> result["events"] as? JsonArray ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
        }
        return array.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            HermesEventParser.parseEventObject(obj)
        }
    }

    suspend fun submitPrompt(
        sessionId: String,
        profile: String,
        text: String,
        voiceTurn: Boolean = false,
        submissionId: String = UUID.randomUUID().toString(),
        clarifyBatch: Boolean = true,
    ): JsonElement {
        trackedSessions[sessionId] = profile
        return try {
            callRpc(
                method = "prompt.submit",
                params = HermesJson.encodeToJsonElement(
                    PromptSubmitParams(
                        sessionId = sessionId,
                        profile = profile,
                        text = text,
                        submissionId = submissionId,
                        voiceTurn = voiceTurn,
                        clarifyBatch = clarifyBatch,
                    ),
                ),
            )
        } catch (err: Throwable) {
            if (clarifyBatch && err.message.orEmpty().contains("invalid_params", ignoreCase = true)) {
                callRpc(
                    method = "prompt.submit",
                    params = buildJsonObject {
                        put("session_id", sessionId)
                        put("profile", profile)
                        put("text", text)
                        put("submission_id", submissionId)
                        put("voice_turn", voiceTurn)
                    },
                )
            } else {
                throw err
            }
        }
    }

    suspend fun interruptSession(sessionId: String, profile: String? = null): JsonElement {
        val resolvedProfile = profile ?: trackedSessions[sessionId]
        val execGen = sessionExecutionGenerations[sessionId] ?: 0L
        return callRpc(
            method = "session.interrupt",
            params = buildJsonObject {
                put("session_id", sessionId)
                if (!resolvedProfile.isNullOrBlank()) put("profile", resolvedProfile)
                put("execution_generation", execGen)
            },
        )
    }

    suspend fun steerSession(sessionId: String, text: String, profile: String? = null): JsonElement {
        val resolvedProfile = profile ?: trackedSessions[sessionId]
        val execGen = sessionExecutionGenerations[sessionId] ?: 0L
        return callRpc(
            method = "session.steer",
            params = buildJsonObject {
                put("session_id", sessionId)
                if (!resolvedProfile.isNullOrBlank()) put("profile", resolvedProfile)
                put("execution_generation", execGen)
                put("text", text)
            },
        )
    }

    suspend fun attachImageBytes(
        sessionId: String,
        profile: String,
        bytes: ByteArray,
        mimeType: String = "image/jpeg",
        filename: String = "image.jpg",
    ): JsonElement {
        val ext = resolveImageExtension(mimeType, filename)
        return callRpc(
            method = "image.attach_bytes",
            params = buildJsonObject {
                put("session_id", sessionId)
                put("profile", profile)
                put("data", Base64.getEncoder().encodeToString(bytes))
                put("filename", filename)
                if (ext != null) put("ext", ext)
            },
        )
    }

    suspend fun attachFile(
        sessionId: String,
        profile: String,
        stagedPath: String,
        name: String? = null,
        @Suppress("UNUSED_PARAMETER")
        mimeType: String? = null,
        stagedUpload: JsonObject? = null,
    ): JsonElement =
        callRpc(
            method = "file.attach",
            params = buildJsonObject {
                put("session_id", sessionId)
                put("profile", profile)
                put("path", stagedPath)
                if (!name.isNullOrBlank()) put("name", name)
                if (stagedUpload != null) put("staged_upload", stagedUpload)
            },
        )

    suspend fun respondApproval(
        requestId: String,
        choice: ApprovalChoice,
        rpcId: String? = null,
    ) {
        val session = socketSession ?: error("Not connected to Hermes Gateway")
        if (!rpcId.isNullOrBlank()) {
            val reply = JsonRpcClientReply(
                id = rpcId,
                result = buildJsonObject {
                    put("choice", choice.wireValue)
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

    suspend fun lockClarifyAnswer(
        requestId: String,
        questionId: String,
        answer: String,
        @Suppress("UNUSED_PARAMETER")
        sessionId: String? = null,
        profile: String? = null,
    ): JsonElement =
        callRpc(
            method = "clarify.lock",
            params = buildJsonObject {
                put("request_id", requestId)
                put("question_id", questionId)
                put("answer", answer)
                if (!profile.isNullOrBlank()) put("profile", profile)
            },
        )

    suspend fun respondClarify(
        requestId: String,
        answers: Map<String, String>,
        rpcId: String? = null,
        sessionId: String? = null,
        profile: String? = null,
        executionGeneration: Long? = null,
    ) {
        val session = socketSession ?: error("Not connected to Hermes Gateway")
        if (!rpcId.isNullOrBlank()) {
            val reply = JsonRpcClientReply(
                id = rpcId,
                result = buildJsonObject {
                    put("answers", HermesJson.encodeToJsonElement(answers))
                    put("outcome", "submitted")
                },
            )
            session.send(Frame.Text(HermesJson.encodeToString(reply)))
        } else {
            val resolvedSessionId = sessionId?.trim()?.takeIf { it.isNotEmpty() }
            if (resolvedSessionId != null) {
                val resolvedProfile = profile?.trim()?.takeIf { it.isNotEmpty() }
                    ?: trackedSessions[resolvedSessionId]
                val resolvedGeneration = executionGeneration
                    ?: promptExecutionGenerations.remove(requestId)
                    ?: sessionExecutionGenerations[resolvedSessionId]
                    ?: 0L
                val singleAnswer = answers[requestId]
                    ?: answers.values.firstOrNull { it.isNotBlank() }
                    ?: answers.values.firstOrNull().orEmpty()
                callRpc(
                    method = "clarify.respond",
                    params = buildJsonObject {
                        put("session_id", resolvedSessionId)
                        put("execution_generation", resolvedGeneration)
                        put("prompt_id", requestId)
                        put("answer", singleAnswer)
                        if (!resolvedProfile.isNullOrBlank()) put("profile", resolvedProfile)
                    },
                )
            } else {
                callRpc(
                    method = "clarify.respond",
                    params = buildJsonObject {
                        put("request_id", requestId)
                        put("answers", HermesJson.encodeToJsonElement(answers))
                    },
                )
            }
        }
    }

    suspend fun respondSensitivePrompt(
        requestId: String,
        value: String,
        cancelled: Boolean = false,
        rpcId: String? = null,
    ) {
        val session = socketSession ?: error("Not connected to Hermes Gateway")
        if (!rpcId.isNullOrBlank()) {
            val reply = JsonRpcClientReply(
                id = rpcId,
                result = buildJsonObject {
                    put("value", if (cancelled) "" else value)
                    put("cancelled", cancelled)
                },
            )
            session.send(Frame.Text(HermesJson.encodeToString(reply)))
        } else {
            callRpc(
                method = "sensitive.respond",
                params = buildJsonObject {
                    put("request_id", requestId)
                    put("cancelled", cancelled)
                    if (!cancelled) put("value", value)
                },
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

    private suspend fun handleIncomingText(raw: String) {
        val envelope = runCatching { HermesJson.decodeFromString<JsonRpcEnvelope>(raw) }.getOrNull()
            ?: return

        // Response to an outbound client RPC call
        val numericId = (envelope.id as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
        if (numericId != null && envelope.method == null) {
            val pending = pendingRpc.remove(numericId) ?: return
            if (envelope.error != null) {
                val err = envelope.error
                val dataObj = err.data as? JsonObject
                val detail = (dataObj?.get("detail") as? JsonPrimitive)
                    ?.contentOrNull
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() && !it.equals(err.message, ignoreCase = true) }
                val message = if (detail != null) "${err.message}: $detail" else err.message
                pending.completeExceptionally(IllegalStateException(message))
            } else {
                pending.complete(envelope.result ?: JsonObject(emptyMap()))
            }
            return
        }

        // Track execution_generation on incoming session events / prompts so clarify.respond & interrupt stay in sync
        val paramsObj = envelope.params as? JsonObject
        if (paramsObj != null) {
            val payloadObj = (paramsObj["payload"] as? JsonObject) ?: paramsObj
            val execGen = (payloadObj["execution_generation"] as? JsonPrimitive)?.longOrNull
                ?: (paramsObj["execution_generation"] as? JsonPrimitive)?.longOrNull
            if (execGen != null) {
                val sid = (paramsObj["session_id"] as? JsonPrimitive)?.contentOrNull
                    ?: (payloadObj["session_id"] as? JsonPrimitive)?.contentOrNull
                if (!sid.isNullOrBlank()) {
                    sessionExecutionGenerations[sid] = execGen
                }
                val promptId = (payloadObj["prompt_id"] as? JsonPrimitive)?.contentOrNull
                    ?: (payloadObj["request_id"] as? JsonPrimitive)?.contentOrNull
                if (!promptId.isNullOrBlank()) {
                    promptExecutionGenerations[promptId] = execGen
                }
            }
        }

        // Server event or Server -> Client request
        val event = HermesEventParser.parseFrame(raw) ?: return
        if (event is HermesGatewayEvent.GatewayReady) {
            readyDeferred?.complete(event)
            val current = _connectionState.value
            if (current is ConnectionState.Connected) {
                _connectionState.value = current.copy(
                    serverVersion = event.version.ifBlank { current.serverVersion },
                    replayEpoch = event.replayEpoch,
                )
            }
        } else {
            val sessionId = event.eventSessionId
            val seq = event.eventSeq
            val isHighFrequencyDelta = event is HermesGatewayEvent.MessageDelta ||
                event is HermesGatewayEvent.ReasoningDelta
            if (sessionId != null && seq != null && !isHighFrequencyDelta) {
                val epoch = (_connectionState.value as? ConnectionState.Connected)?.replayEpoch
                scope.launch(watermarkDispatcher) {
                    try { onWatermarkUpdated?.invoke(sessionId, seq, epoch) } catch (_: Throwable) {}
                }
            }
        }
        // Suspend-emit instead of tryEmit so high-frequency token bursts NEVER drop MessageDelta or MessageComplete.
        _events.emit(event)
    }

    companion object {
        const val MIN_GROUP_MEMBERS = 2
        const val MAX_GROUP_MEMBERS = 6
        private const val MAX_GROUP_DISPLAY_NAME_CHARS = 200
        private const val MAX_GROUP_PURPOSE_CHARS = 500
        private const val MAX_GROUP_NOTES_BYTES = 4 * 1024
        private val RESERVED_HANDLES = setOf("all", "everyone")

        internal fun buildLocalGroupMemberInputs(
            members: List<String>,
            displayNames: Map<String, String> = emptyMap(),
        ): List<GroupMemberInputDto> {
            val unique = linkedMapOf<String, String>()
            members.forEach { raw ->
                val trimmed = raw.trim()
                if (trimmed.isNotEmpty()) {
                    unique.putIfAbsent(trimmed.lowercase(), trimmed)
                }
            }
            val usedHandles = mutableSetOf<String>()
            return unique.values.map { profile ->
                val baseHandle = if (profile.lowercase() in RESERVED_HANDLES) "${profile}-bot" else profile
                var handle = baseHandle
                var suffix = 2
                while (handle.lowercase() in RESERVED_HANDLES || !usedHandles.add(handle.lowercase())) {
                    handle = "$baseHandle-$suffix"
                    suffix++
                }
                val resolvedDisplayName = displayNames[profile]
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.take(MAX_GROUP_DISPLAY_NAME_CHARS)
                GroupMemberInputDto(
                    memberId = profile,
                    profile = profile,
                    handle = handle,
                    displayName = resolvedDisplayName,
                    target = GroupMemberTargetDto(kind = "local", profile = profile),
                )
            }
        }

        private fun resolveImageExtension(mimeType: String, filename: String): String? {
            val fromMime = when (mimeType.substringBefore(';').trim().lowercase()) {
                "image/jpeg", "image/jpg" -> "jpg"
                "image/png" -> "png"
                "image/webp" -> "webp"
                "image/gif" -> "gif"
                "image/bmp" -> "bmp"
                "image/heic" -> "heic"
                else -> null
            }
            if (fromMime != null) return fromMime
            val ext = filename.substringAfterLast('.', "").trim().lowercase()
            return ext.takeIf { it.isNotEmpty() && it.length <= 8 && it.all(Char::isLetterOrDigit) }
        }

        private val GROUP_ATTACHMENT_MIME_RE = Regex(
            "^[A-Za-z0-9][A-Za-z0-9!#\$&^_.+-]*/[A-Za-z0-9][A-Za-z0-9!#\$&^_.+-]*$",
        )

        /**
         * Sniffs bytes using the same magic-header rules as Hermes's
         * `gateway/hosted_room_attachments.py` so `groups.attachment.upload`
         * never rejects a valid file due to a declared MIME/kind mismatch.
         */
        fun resolveGroupAttachmentKindAndMime(
            bytes: ByteArray,
            declaredMime: String,
            @Suppress("UNUSED_PARAMETER")
            isImageHint: Boolean = false,
        ): Pair<String, String> {
            val cleanDeclared = declaredMime
                .substringBefore(';')
                .trim()
                .lowercase()
                .takeIf { it.length in 1..127 && GROUP_ATTACHMENT_MIME_RE.matches(it) }
                .orEmpty()

            fun startsWithBytes(vararg expected: Int): Boolean {
                if (bytes.size < expected.size) return false
                for (i in expected.indices) {
                    if ((bytes[i].toInt() and 0xFF) != expected[i]) return false
                }
                return true
            }

            if (startsWithBytes(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) {
                return "image" to "image/png"
            }
            if (startsWithBytes(0xFF, 0xD8, 0xFF)) {
                return "image" to "image/jpeg"
            }
            if (startsWithBytes(0x47, 0x49, 0x46, 0x38, 0x37, 0x61) ||
                startsWithBytes(0x47, 0x49, 0x46, 0x38, 0x39, 0x61)
            ) {
                return "image" to "image/gif"
            }
            if (startsWithBytes(0x42, 0x4D)) {
                return "image" to "image/bmp"
            }
            if (bytes.size >= 12 &&
                startsWithBytes(0x52, 0x49, 0x46, 0x46) &&
                bytes[8] == 'W'.code.toByte() &&
                bytes[9] == 'E'.code.toByte() &&
                bytes[10] == 'B'.code.toByte() &&
                bytes[11] == 'P'.code.toByte()
            ) {
                return "image" to "image/webp"
            }
            if (startsWithBytes(0x25, 0x50, 0x44, 0x46, 0x2D)) {
                return "pdf" to "application/pdf"
            }

            val isZip = startsWithBytes(0x50, 0x4B, 0x03, 0x04)
            val isGzip = startsWithBytes(0x1F, 0x8B)
            val isValidUtf8Text = !isZip && !isGzip && bytes.none { it == 0.toByte() } && runCatching {
                val decoder = Charsets.UTF_8.newDecoder()
                    .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                    .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                decoder.decode(java.nio.ByteBuffer.wrap(bytes))
                true
            }.getOrDefault(false)

            if (isValidUtf8Text) {
                val resolvedMime = if (cleanDeclared.startsWith("text/")) {
                    cleanDeclared
                } else {
                    "text/plain"
                }
                return "file" to resolvedMime
            }

            val binaryMime = if (cleanDeclared.isNotBlank() &&
                !cleanDeclared.startsWith("image/") &&
                cleanDeclared != "application/pdf" &&
                !cleanDeclared.startsWith("text/")
            ) {
                cleanDeclared
            } else {
                "application/octet-stream"
            }
            return "file" to binaryMime
        }

        private fun truncateUtf8(value: String, maxBytes: Int): String {
            val bytes = value.toByteArray(Charsets.UTF_8)
            if (bytes.size <= maxBytes) return value
            var end = value.length
            while (end > 0 && value.substring(0, end).toByteArray(Charsets.UTF_8).size > maxBytes) {
                end--
            }
            return value.substring(0, end)
        }
    }
}
