package dev.hermes.android.core.protocol

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put
import java.util.Base64

class HermesHttpClient(
    engine: HttpClientEngine = OkHttp.create(),
    private val tokenProvider: TokenProvider? = null,
) {
    val httpClient: HttpClient = HttpClient(engine) {
        install(ContentNegotiation) {
            json(HermesJson)
        }
        install(WebSockets) {
            pingIntervalMillis = 15_000L
        }
    }

    suspend fun fetchHealth(baseUrl: String): HealthResponse {
        val cleanBase = normalizeBaseUrl(baseUrl)
        return httpClient.get("$cleanBase/api/health").body()
    }

    suspend fun fetchAuthProviders(baseUrl: String): AuthProvidersResponse {
        val cleanBase = normalizeBaseUrl(baseUrl)
        return httpClient.get("$cleanBase/api/auth/providers").body()
    }

    suspend fun requestWsTicket(
        baseUrl: String,
        bearerToken: String? = null,
    ): WsTicketResponse {
        val cleanBase = normalizeBaseUrl(baseUrl)
        return executeAuthenticated(bearerToken) { token ->
            httpClient.post {
                url("$cleanBase/api/auth/ws-ticket")
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
            }
        }
    }

    /**
     * Requests ephemeral single-use WebSocket tickets via `/api/webapp/socket-ticket`,
     * falling back to `/api/auth/ws-ticket` when the batch endpoint is unavailable.
     */
    suspend fun requestSocketTickets(
        baseUrl: String,
        bearerToken: String? = null,
        sockets: List<String> = listOf("gateway"),
    ): Map<String, String> {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val requested = sockets.ifEmpty { listOf("gateway") }
        val batchAttempt = runCatching {
            val payload: JsonElement = executeAuthenticated(bearerToken) { token ->
                httpClient.post("$cleanBase/api/webapp/socket-ticket") {
                    contentType(ContentType.Application.Json)
                    if (!token.isNullOrBlank()) {
                        header(HttpHeaders.Authorization, "Bearer $token")
                    }
                    setBody(
                        buildJsonObject {
                            put("sockets", HermesJson.encodeToJsonElement(requested))
                        },
                    )
                }
            }
            parseSocketTicketsResponse(payload, requested)
        }.getOrNull()

        if (!batchAttempt.isNullOrEmpty()) {
            return batchAttempt
        }

        // Fallback to single-use /api/auth/ws-ticket per requested socket
        val fallback = linkedMapOf<String, String>()
        for (socketName in requested) {
            val ticket = requestWsTicket(cleanBase, bearerToken).ticket
            if (ticket.isNotBlank()) {
                fallback[socketName] = ticket
            }
        }
        return fallback
    }

    suspend fun passwordLogin(
        baseUrl: String,
        username: String,
        password: String,
    ): AuthTokenResponse {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val response = httpClient.post("$cleanBase/auth/password-login") {
            contentType(ContentType.Application.Json)
            setBody(
                buildJsonObject {
                    put("username", username)
                    put("password", password)
                },
            )
        }
        if (!response.status.isSuccess()) {
            throw IllegalStateException("Password login failed (${response.status.value})")
        }
        return response.body()
    }

    suspend fun exchangePkceCode(
        baseUrl: String,
        code: String,
        codeVerifier: String,
        redirectUri: String? = null,
        provider: String? = null,
    ): AuthTokenResponse {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val response = httpClient.post("$cleanBase/auth/native/token") {
            contentType(ContentType.Application.Json)
            setBody(
                buildJsonObject {
                    put("code", code)
                    put("code_verifier", codeVerifier)
                    if (!redirectUri.isNullOrBlank()) put("redirect_uri", redirectUri)
                    if (!provider.isNullOrBlank()) put("provider", provider)
                },
            )
        }
        if (!response.status.isSuccess()) {
            throw IllegalStateException("PKCE token exchange failed (${response.status.value})")
        }
        return response.body()
    }

    suspend fun refreshNativeToken(
        baseUrl: String,
        refreshToken: String,
        provider: String? = null,
    ): AuthTokenResponse {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val response = httpClient.post("$cleanBase/auth/native/refresh") {
            contentType(ContentType.Application.Json)
            setBody(
                buildJsonObject {
                    put("refresh_token", refreshToken)
                    if (!provider.isNullOrBlank()) put("provider", provider)
                },
            )
        }
        if (!response.status.isSuccess()) {
            throw IllegalStateException("Token refresh failed (${response.status.value})")
        }
        return response.body()
    }

    fun buildPkceAuthorizeUrl(
        baseUrl: String,
        provider: String,
        codeChallenge: String,
        redirectUri: String,
        state: String,
    ): String = PkceHelper.buildPkceAuthorizeUrl(
        baseUrl = baseUrl,
        provider = provider,
        codeChallenge = codeChallenge,
        redirectUri = redirectUri,
        state = state,
    )

    suspend fun acquireSttLease(
        baseUrl: String,
        bearerToken: String? = null,
        lease: String = "android-voice",
        active: Boolean = true,
    ): LeaseResponse {
        val cleanBase = normalizeBaseUrl(baseUrl)
        return executeAuthenticated(bearerToken) { token ->
            httpClient.post("$cleanBase/api/audio/stt-lease") {
                contentType(ContentType.Application.Json)
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                setBody(
                    buildJsonObject {
                        put("lease", lease)
                        put("active", active)
                    },
                )
            }
        }
    }

    suspend fun acquireTtsLease(
        baseUrl: String,
        bearerToken: String? = null,
        lease: String = "android-voice",
        active: Boolean = true,
    ): LeaseResponse {
        val cleanBase = normalizeBaseUrl(baseUrl)
        return executeAuthenticated(bearerToken) { token ->
            httpClient.post("$cleanBase/api/audio/tts-lease") {
                contentType(ContentType.Application.Json)
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                setBody(
                    buildJsonObject {
                        put("lease", lease)
                        put("active", active)
                    },
                )
            }
        }
    }

    suspend fun transcribeBatch(
        baseUrl: String,
        audioBytes: ByteArray,
        mimeType: String = "audio/wav",
        profile: String? = null,
        bearerToken: String? = null,
    ): TranscribeBatchResponse {
        val encoded = Base64.getEncoder().encodeToString(audioBytes)
        return transcribeBatch(
            baseUrl = baseUrl,
            audioDataUrlOrBase64 = "data:$mimeType;base64,$encoded",
            mimeType = mimeType,
            profile = profile,
            bearerToken = bearerToken,
        )
    }

    suspend fun transcribeBatch(
        baseUrl: String,
        audioDataUrlOrBase64: String,
        mimeType: String = "audio/wav",
        profile: String? = null,
        bearerToken: String? = null,
    ): TranscribeBatchResponse {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val dataUrl = if (audioDataUrlOrBase64.startsWith("data:")) {
            audioDataUrlOrBase64
        } else {
            "data:$mimeType;base64,$audioDataUrlOrBase64"
        }
        val query = if (!profile.isNullOrBlank()) "?profile=${PkceHelper.encodeQueryParam(profile)}" else ""
        return executeAuthenticated(bearerToken) { token ->
            httpClient.post("$cleanBase/api/audio/transcribe$query") {
                contentType(ContentType.Application.Json)
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                setBody(
                    buildJsonObject {
                        put("audio", dataUrl)
                        put("mime_type", mimeType)
                    },
                )
            }
        }
    }

    suspend fun synthesizeSpeechFallback(
        baseUrl: String,
        text: String,
        profile: String? = null,
        bearerToken: String? = null,
    ): SpeakFallbackResponse {
        val cleanBase = normalizeBaseUrl(baseUrl)
        return executeAuthenticated(bearerToken) { token ->
            httpClient.post("$cleanBase/api/audio/speak") {
                contentType(ContentType.Application.Json)
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                setBody(
                    buildJsonObject {
                        put("text", text)
                        if (!profile.isNullOrBlank()) put("profile", profile)
                    },
                )
            }
        }
    }

    suspend fun uploadChatFile(
        baseUrl: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        profile: String = "default",
        bearerToken: String? = null,
    ): FileUploadResponse {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val encodedProfile = PkceHelper.encodeQueryParam(profile)
        return executeAuthenticated(bearerToken) { token ->
            httpClient.post("$cleanBase/api/chat/file-upload?profile=$encodedProfile") {
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                setBody(
                    MultiPartFormDataContent(
                        formData {
                            append(
                                key = "file",
                                value = bytes,
                                headers = Headers.build {
                                    append(HttpHeaders.ContentType, mimeType)
                                    append(HttpHeaders.ContentDisposition, "filename=\"$fileName\"")
                                },
                            )
                        },
                    ),
                )
            }
        }
    }

    suspend fun fetchConnectorSetup(
        baseUrl: String,
        bearerToken: String? = null,
    ): ConnectorSetupResponse {
        val cleanBase = normalizeBaseUrl(baseUrl)
        return executeAuthenticated(bearerToken) { token ->
            httpClient.get("$cleanBase/api/plugins/hermes-mobile-app-connector/setup") {
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
            }
        }
    }

    suspend fun pairConnector(
        baseUrl: String,
        relayUrl: String,
        profile: String? = null,
        bearerToken: String? = null,
    ): ConnectorPairResponse {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val query = if (!profile.isNullOrBlank()) "?profile=${PkceHelper.encodeQueryParam(profile)}" else ""
        return executeAuthenticated(bearerToken) { token ->
            httpClient.post("$cleanBase/api/plugins/hermes-mobile-app-connector/pair$query") {
                contentType(ContentType.Application.Json)
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                setBody(
                    buildJsonObject {
                        put("relay_url", relayUrl)
                    },
                )
            }
        }
    }

    suspend fun registerDeviceCapabilities(
        baseUrl: String,
        deviceId: String,
        capabilities: List<String>,
        deviceToken: String? = null,
        profile: String? = null,
        bearerToken: String? = null,
    ): DeviceRegistrationResponse {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val encodedId = PkceHelper.encodeQueryParam(deviceId)
        val query = if (!profile.isNullOrBlank()) "?profile=${PkceHelper.encodeQueryParam(profile)}" else ""
        return executeAuthenticated(bearerToken) { token ->
            httpClient.put("$cleanBase/api/plugins/hermes-mobile-app-connector/devices/$encodedId$query") {
                contentType(ContentType.Application.Json)
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                if (!deviceToken.isNullOrBlank()) {
                    header(DEVICE_TOKEN_HEADER, deviceToken)
                }
                setBody(
                    buildJsonObject {
                        put("capabilities", HermesJson.encodeToJsonElement(capabilities))
                    },
                )
            }
        }
    }

    suspend fun claimPendingDeviceRequests(
        baseUrl: String,
        deviceId: String,
        deviceToken: String,
        profile: String? = null,
        bearerToken: String? = null,
    ): List<PendingDeviceRequestDto> {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val encodedId = PkceHelper.encodeQueryParam(deviceId)
        val query = if (!profile.isNullOrBlank()) "?profile=${PkceHelper.encodeQueryParam(profile)}" else ""
        val element: JsonElement = executeAuthenticated(bearerToken) { token ->
            httpClient.post("$cleanBase/api/plugins/hermes-mobile-app-connector/devices/$encodedId/pending$query") {
                contentType(ContentType.Application.Json)
                header(DEVICE_TOKEN_HEADER, deviceToken)
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                setBody(buildJsonObject { })
            }
        }
        val array = when (element) {
            is JsonArray -> element
            is JsonObject -> (element["requests"] ?: element["pending"]) as? JsonArray ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
        }
        return array.mapNotNull { item ->
            runCatching { HermesJson.decodeFromJsonElement<PendingDeviceRequestDto>(item) }.getOrNull()
        }
    }

    suspend fun submitDeviceToolResult(
        baseUrl: String,
        deviceId: String,
        requestId: String,
        deviceToken: String,
        result: JsonElement,
        ok: Boolean = true,
        error: String? = null,
        profile: String? = null,
        bearerToken: String? = null,
    ): JsonObject {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val encodedDevice = PkceHelper.encodeQueryParam(deviceId)
        val encodedReq = PkceHelper.encodeQueryParam(requestId)
        val query = if (!profile.isNullOrBlank()) "?profile=${PkceHelper.encodeQueryParam(profile)}" else ""
        return executeAuthenticated(bearerToken) { token ->
            httpClient.post("$cleanBase/api/plugins/hermes-mobile-app-connector/devices/$encodedDevice/results/$encodedReq$query") {
                contentType(ContentType.Application.Json)
                header(DEVICE_TOKEN_HEADER, deviceToken)
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                setBody(
                    buildJsonObject {
                        put("ok", ok)
                        put("result", result)
                        if (!error.isNullOrBlank()) put("error", error)
                    },
                )
            }
        }
    }

    private suspend inline fun <reified T> executeAuthenticated(
        explicitBearerToken: String?,
        crossinline request: suspend (token: String?) -> HttpResponse,
    ): T {
        val initialToken = explicitBearerToken?.takeIf { it.isNotBlank() }
            ?: tokenProvider?.currentAccessToken()?.takeIf { it.isNotBlank() }
        var response = request(initialToken)
        if (response.status == HttpStatusCode.Unauthorized && tokenProvider != null) {
            val rotatedToken = tokenProvider.refreshAccessToken()?.takeIf { it.isNotBlank() }
            if (rotatedToken != null) {
                response = request(rotatedToken)
            }
        }
        if (!response.status.isSuccess()) {
            val bodyText = runCatching { response.bodyAsText() }.getOrDefault("")
            throw IllegalStateException("HTTP ${response.status.value}: $bodyText".trim())
        }
        return response.body()
    }

    private fun parseSocketTicketsResponse(
        element: JsonElement,
        requestedSockets: List<String>,
    ): Map<String, String> {
        val obj = element as? JsonObject ?: return emptyMap()
        val ticketsObj = obj["tickets"] as? JsonObject
        if (ticketsObj != null) {
            return ticketsObj.entries.mapNotNull { (k, v) ->
                (v as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }?.let { k to it }
            }.toMap()
        }
        val single = (obj["ticket"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        if (single != null) {
            val key = requestedSockets.firstOrNull() ?: "gateway"
            return mapOf(key to single)
        }
        return requestedSockets.mapNotNull { name ->
            (obj[name] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }?.let { name to it }
        }.toMap()
    }

    fun close() {
        httpClient.close()
    }

    companion object {
        const val DEVICE_TOKEN_HEADER = "X-Hermes-Mobile-Device-Token"

        fun normalizeBaseUrl(rawUrl: String): String {
            val trimmed = rawUrl.trim().trimEnd('/')
            return when {
                trimmed.startsWith("https://", ignoreCase = true) ||
                    trimmed.startsWith("http://", ignoreCase = true) -> trimmed
                else -> "https://$trimmed"
            }
        }

        fun buildWebSocketUrl(
            baseUrl: String,
            path: String = "/api/ws",
            ticket: String? = null,
            token: String? = null,
            queryParams: Map<String, String> = emptyMap(),
        ): String {
            val clean = normalizeBaseUrl(baseUrl)
            val wsScheme = when {
                clean.startsWith("https://", ignoreCase = true) -> "wss://" + clean.removePrefix("https://")
                clean.startsWith("http://", ignoreCase = true) -> "ws://" + clean.removePrefix("http://")
                else -> "wss://$clean"
            }
            val normalizedPath = if (path.startsWith("/")) path else "/$path"
            val params = buildList {
                queryParams.forEach { (k, v) ->
                    if (v.isNotBlank()) add("${PkceHelper.encodeQueryParam(k)}=${PkceHelper.encodeQueryParam(v)}")
                }
                when {
                    !ticket.isNullOrBlank() -> add("ticket=${PkceHelper.encodeQueryParam(ticket)}")
                    !token.isNullOrBlank() -> add("token=${PkceHelper.encodeQueryParam(token)}")
                }
            }
            val query = if (params.isEmpty()) "" else "?" + params.joinToString("&")
            return "$wsScheme$normalizedPath$query"
        }

        fun buildTranscribeStreamUrl(
            baseUrl: String,
            profile: String = "default",
            ticket: String? = null,
            token: String? = null,
        ): String = buildWebSocketUrl(
            baseUrl = baseUrl,
            path = "/api/audio/transcribe-stream",
            ticket = ticket,
            token = token,
            queryParams = mapOf("profile" to profile),
        )

        fun buildSpeakStreamUrl(
            baseUrl: String,
            profile: String = "default",
            ticket: String? = null,
            token: String? = null,
        ): String = buildWebSocketUrl(
            baseUrl = baseUrl,
            path = "/api/audio/speak-stream",
            ticket = ticket,
            token = token,
            queryParams = mapOf("profile" to profile),
        )
    }
}
