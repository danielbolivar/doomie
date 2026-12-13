package dev.hermes.android.core.protocol

import dev.hermes.android.core.model.HermesRoutine
import dev.hermes.android.core.model.KanbanBoardSummary
import dev.hermes.android.core.model.KanbanStage
import dev.hermes.android.core.model.KanbanTask
import dev.hermes.android.core.model.RoutineRunRecord
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.request.delete
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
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
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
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

    private val noRedirectClient: HttpClient = httpClient.config {
        followRedirects = false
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
        provider: String? = null,
    ): AuthTokenResponse {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val resolvedProvider = provider?.trim()?.takeIf { it.isNotEmpty() }
            ?: runCatching {
                fetchAuthProviders(cleanBase).providers
                    .firstOrNull { it.supportsPassword }
                    ?.name
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
            }.getOrNull()
            ?: "basic"

        // Hermes 1.0.x password login uses the RFC 8252 native broker flow so the server issues
        // standalone Bearer + refresh tokens instead of browser-only session cookies:
        //   1) GET /auth/native/authorize (no redirects) -> sets PKCE broker cookie
        //   2) POST /auth/password-login with Cookie + {provider, username, password} -> {"ok": true, "next": "...?code=...&state=..."}
        //   3) POST /auth/native/token with {code, code_verifier} -> {access_token, refresh_token, ...}
        val codeVerifier = PkceHelper.generateCodeVerifier()
        val codeChallenge = PkceHelper.computeS256Challenge(codeVerifier)
        val expectedState = PkceHelper.generateState()
        val redirectUri = "http://127.0.0.1:1/callback"
        val authorizeUrl = buildPkceAuthorizeUrl(
            baseUrl = cleanBase,
            provider = resolvedProvider,
            codeChallenge = codeChallenge,
            redirectUri = redirectUri,
            state = expectedState,
        )
        val authStart = runCatching { noRedirectClient.get(authorizeUrl) }.getOrNull()
        val pkceCookieHeader = authStart
            ?.headers
            ?.getAll(HttpHeaders.SetCookie)
            .orEmpty()
            .mapNotNull { raw -> raw.substringBefore(';').trim().takeIf { it.contains('=') } }
            .joinToString("; ")

        val response = noRedirectClient.post("$cleanBase/auth/password-login") {
            contentType(ContentType.Application.Json)
            if (pkceCookieHeader.isNotBlank()) {
                header(HttpHeaders.Cookie, pkceCookieHeader)
            }
            setBody(
                buildJsonObject {
                    put("provider", resolvedProvider)
                    put("username", username)
                    put("password", password)
                },
            )
        }
        val rawBody = runCatching { response.bodyAsText() }.getOrDefault("")
        if (!response.status.isSuccess()) {
            val detail = extractErrorDetail(rawBody)
            val suffix = if (detail.isNullOrBlank()) "" else ": $detail"
            throw IllegalStateException("Password login failed (${response.status.value})$suffix")
        }

        // Backwards compatibility for servers/mocks that return bearer tokens directly.
        val directToken = runCatching { HermesJson.decodeFromString<AuthTokenResponse>(rawBody) }.getOrNull()
        if (directToken != null && directToken.accessToken.isNotBlank()) {
            return directToken
        }

        val payloadObj = runCatching { HermesJson.parseToJsonElement(rawBody) as? JsonObject }.getOrNull()
        val nextUrl = (payloadObj?.get("next") as? JsonPrimitive)?.contentOrNull.orEmpty()
        val callbackParams = parseQueryParams(nextUrl)
        val authCode = callbackParams["code"]?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Password login did not return an authorization code")
        val returnedState = callbackParams["state"]
        if (!returnedState.isNullOrBlank() && returnedState != expectedState) {
            throw SecurityException("OAuth state mismatch during password login")
        }

        return exchangePkceCode(
            baseUrl = cleanBase,
            code = authCode,
            codeVerifier = codeVerifier,
            redirectUri = redirectUri,
            provider = resolvedProvider,
        )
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
            val detail = extractErrorDetail(runCatching { response.bodyAsText() }.getOrDefault(""))
            val suffix = if (detail.isNullOrBlank()) "" else ": $detail"
            throw IllegalStateException("PKCE token exchange failed (${response.status.value})$suffix")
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
            val detail = extractErrorDetail(runCatching { response.bodyAsText() }.getOrDefault(""))
            val suffix = if (detail.isNullOrBlank()) "" else ": $detail"
            throw IllegalStateException("Token refresh failed (${response.status.value})$suffix")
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
                        put("data_url", dataUrl)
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
        val query = if (!profile.isNullOrBlank()) "?profile=${PkceHelper.encodeQueryParam(profile)}" else ""
        return executeAuthenticated(bearerToken) { token ->
            httpClient.post("$cleanBase/api/audio/speak$query") {
                contentType(ContentType.Application.Json)
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                setBody(
                    buildJsonObject {
                        put("text", text)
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

    // -------------------------------------------------------------------------
    // Hermes Cron / Routines REST API (/api/cron/*)
    // -------------------------------------------------------------------------

    suspend fun fetchRoutines(
        baseUrl: String,
        bearerToken: String? = null,
    ): List<HermesRoutine> {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val payload: JsonElement = try {
            executeAuthenticated(bearerToken) { token ->
                httpClient.get("$cleanBase/api/cron/jobs?profile=all") {
                    if (!token.isNullOrBlank()) {
                        header(HttpHeaders.Authorization, "Bearer $token")
                    }
                }
            }
        } catch (_: Throwable) {
            executeAuthenticated(bearerToken) { token ->
                httpClient.get("$cleanBase/api/cron/jobs") {
                    if (!token.isNullOrBlank()) {
                        header(HttpHeaders.Authorization, "Bearer $token")
                    }
                }
            }
        }
        return HermesRoutinesKanbanParser.parseRoutines(payload)
    }

    suspend fun fetchRoutineRuns(
        baseUrl: String,
        jobId: String,
        bearerToken: String? = null,
    ): List<RoutineRunRecord> {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val encoded = PkceHelper.encodeQueryParam(jobId)
        val payload: JsonElement = executeAuthenticated(bearerToken) { token ->
            httpClient.get("$cleanBase/api/cron/jobs/$encoded/runs") {
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
            }
        }
        return HermesRoutinesKanbanParser.parseRoutineRuns(payload)
    }

    suspend fun createRoutine(
        baseUrl: String,
        name: String,
        schedule: String,
        prompt: String,
        profile: String = "default",
        deliver: String? = null,
        isScriptOnly: Boolean = false,
        bearerToken: String? = null,
    ): HermesRoutine? {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val query = if (profile.isNotBlank()) "?profile=${PkceHelper.encodeQueryParam(profile)}" else ""
        val payload: JsonElement = executeAuthenticated(bearerToken) { token ->
            httpClient.post("$cleanBase/api/cron/jobs$query") {
                contentType(ContentType.Application.Json)
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                setBody(
                    buildJsonObject {
                        put("name", name)
                        put("schedule", schedule)
                        if (isScriptOnly) {
                            put("script", prompt)
                            put("no_agent", true)
                        } else {
                            put("prompt", prompt)
                        }
                        if (!deliver.isNullOrBlank()) put("deliver", deliver)
                        put("paused", false)
                    },
                )
            }
        }
        return HermesRoutinesKanbanParser.parseSingleRoutine(payload)
    }

    suspend fun updateRoutine(
        baseUrl: String,
        jobId: String,
        name: String? = null,
        schedule: String? = null,
        prompt: String? = null,
        deliver: String? = null,
        bearerToken: String? = null,
        profile: String? = null,
    ): JsonElement {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val encoded = PkceHelper.encodeQueryParam(jobId)
        val query = if (!profile.isNullOrBlank()) "?profile=${PkceHelper.encodeQueryParam(profile)}" else ""
        val updatesObj = buildJsonObject {
            if (!name.isNullOrBlank()) put("name", name)
            if (!schedule.isNullOrBlank()) put("schedule", schedule)
            if (prompt != null) put("prompt", prompt)
            if (deliver != null) put("deliver", deliver)
        }
        val bodyObj = buildJsonObject {
            put("updates", updatesObj)
        }
        return executeAuthenticated(bearerToken) { token ->
            httpClient.put("$cleanBase/api/cron/jobs/$encoded$query") {
                contentType(ContentType.Application.Json)
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                setBody(bodyObj)
            }
        }
    }

    suspend fun pauseRoutine(
        baseUrl: String,
        jobId: String,
        bearerToken: String? = null,
    ): JsonElement {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val encoded = PkceHelper.encodeQueryParam(jobId)
        return executeAuthenticated(bearerToken) { token ->
            httpClient.post("$cleanBase/api/cron/jobs/$encoded/pause") {
                contentType(ContentType.Application.Json)
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                setBody(buildJsonObject { })
            }
        }
    }

    suspend fun resumeRoutine(
        baseUrl: String,
        jobId: String,
        bearerToken: String? = null,
    ): JsonElement {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val encoded = PkceHelper.encodeQueryParam(jobId)
        return executeAuthenticated(bearerToken) { token ->
            httpClient.post("$cleanBase/api/cron/jobs/$encoded/resume") {
                contentType(ContentType.Application.Json)
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                setBody(buildJsonObject { })
            }
        }
    }

    suspend fun runRoutineNow(
        baseUrl: String,
        jobId: String,
        bearerToken: String? = null,
        profile: String? = null,
    ): JsonElement {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val encoded = PkceHelper.encodeQueryParam(jobId)
        val query = if (!profile.isNullOrBlank()) "?profile=${PkceHelper.encodeQueryParam(profile)}" else ""
        return executeAuthenticated(bearerToken) { token ->
            httpClient.post("$cleanBase/api/cron/jobs/$encoded/trigger$query") {
                contentType(ContentType.Application.Json)
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                setBody(buildJsonObject { })
            }
        }
    }

    suspend fun deleteRoutine(
        baseUrl: String,
        jobId: String,
        bearerToken: String? = null,
    ): JsonElement {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val encoded = PkceHelper.encodeQueryParam(jobId)
        return executeAuthenticated(bearerToken) { token ->
            httpClient.delete("$cleanBase/api/cron/jobs/$encoded") {
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Hermes Kanban Plugin REST API (/api/plugins/kanban/*)
    // -------------------------------------------------------------------------

    suspend fun fetchKanbanBoards(
        baseUrl: String,
        bearerToken: String? = null,
    ): List<KanbanBoardSummary> {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val payload: JsonElement = executeAuthenticated(bearerToken) { token ->
            httpClient.get("$cleanBase/api/plugins/kanban/boards") {
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
            }
        }
        return HermesRoutinesKanbanParser.parseKanbanBoards(payload)
    }

    suspend fun createKanbanBoard(
        baseUrl: String,
        slug: String,
        name: String,
        projectId: String,
        bearerToken: String? = null,
    ): KanbanBoardSummary {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val body = buildJsonObject {
            put("slug", slug.trim())
            put("name", name.trim())
            put("project_id", projectId.trim())
        }
        val payload: JsonElement = executeAuthenticated(bearerToken) { token ->
            httpClient.post("$cleanBase/api/plugins/kanban/boards") {
                contentType(ContentType.Application.Json)
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                setBody(HermesJson.encodeToString(JsonObject.serializer(), body))
            }
        }
        val boardObj = ((payload as? JsonObject)?.get("board") ?: payload) as? JsonObject
        val parsed = boardObj?.let { HermesRoutinesKanbanParser.parseKanbanBoards(JsonArray(listOf(it))).firstOrNull() }
        return parsed ?: KanbanBoardSummary(
            slug = slug.trim(),
            name = name.trim().ifBlank { slug.trim() },
            projectId = projectId.trim(),
        )
    }

    suspend fun fetchKanbanBoard(
        baseUrl: String,
        boardSlug: String? = null,
        bearerToken: String? = null,
    ): List<KanbanTask> {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val query = if (!boardSlug.isNullOrBlank()) "?board=${PkceHelper.encodeQueryParam(boardSlug)}" else ""
        val payload: JsonElement = executeAuthenticated(bearerToken) { token ->
            httpClient.get("$cleanBase/api/plugins/kanban/board$query") {
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
            }
        }
        return HermesRoutinesKanbanParser.parseKanbanTasks(payload, fallbackBoardSlug = boardSlug.orEmpty())
    }

    suspend fun createKanbanTask(
        baseUrl: String,
        boardSlug: String? = null,
        title: String,
        description: String = "",
        stage: KanbanStage = KanbanStage.TODO,
        assignee: String? = null,
        @Suppress("UNUSED_PARAMETER")
        branch: String? = null,
        priority: String? = null,
        bearerToken: String? = null,
    ): KanbanTask? {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val query = if (!boardSlug.isNullOrBlank()) "?board=${PkceHelper.encodeQueryParam(boardSlug)}" else ""
        val priorityInt = parseKanbanPriorityInt(priority)
        val payload: JsonElement = executeAuthenticated(bearerToken) { token ->
            httpClient.post("$cleanBase/api/plugins/kanban/tasks$query") {
                contentType(ContentType.Application.Json)
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                setBody(
                    buildJsonObject {
                        put("title", title)
                        if (description.isNotBlank()) put("body", description)
                        if (stage == KanbanStage.TRIAGE) put("triage", true)
                        if (!assignee.isNullOrBlank()) put("assignee", assignee)
                        if (priorityInt != null) put("priority", priorityInt)
                    },
                )
            }
        }
        return HermesRoutinesKanbanParser.parseSingleKanbanTask(payload, fallbackBoardSlug = boardSlug.orEmpty())
    }

    suspend fun updateKanbanTask(
        baseUrl: String,
        taskId: String,
        boardSlug: String? = null,
        stage: KanbanStage? = null,
        title: String? = null,
        description: String? = null,
        assignee: String? = null,
        @Suppress("UNUSED_PARAMETER")
        branch: String? = null,
        priority: String? = null,
        bearerToken: String? = null,
    ): JsonElement {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val encoded = PkceHelper.encodeQueryParam(taskId)
        val query = if (!boardSlug.isNullOrBlank()) "?board=${PkceHelper.encodeQueryParam(boardSlug)}" else ""
        val priorityInt = parseKanbanPriorityInt(priority)
        return executeAuthenticated(bearerToken) { token ->
            httpClient.patch("$cleanBase/api/plugins/kanban/tasks/$encoded$query") {
                contentType(ContentType.Application.Json)
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                setBody(
                    buildJsonObject {
                        if (stage != null) put("status", stage.wireValue)
                        if (!title.isNullOrBlank()) put("title", title)
                        if (description != null) put("body", description)
                        if (assignee != null) put("assignee", assignee)
                        if (priorityInt != null) put("priority", priorityInt)
                    },
                )
            }
        }
    }

    suspend fun deleteKanbanTask(
        baseUrl: String,
        taskId: String,
        boardSlug: String? = null,
        bearerToken: String? = null,
    ): JsonElement {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val encoded = PkceHelper.encodeQueryParam(taskId)
        val query = if (!boardSlug.isNullOrBlank()) "?board=${PkceHelper.encodeQueryParam(boardSlug)}" else ""
        return executeAuthenticated(bearerToken) { token ->
            httpClient.delete("$cleanBase/api/plugins/kanban/tasks/$encoded$query") {
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
            }
        }
    }

    suspend fun dispatchKanbanBoard(
        baseUrl: String,
        boardSlug: String? = null,
        bearerToken: String? = null,
    ): JsonElement {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val query = if (!boardSlug.isNullOrBlank()) "?board=${PkceHelper.encodeQueryParam(boardSlug)}" else ""
        return executeAuthenticated(bearerToken) { token ->
            httpClient.post("$cleanBase/api/plugins/kanban/dispatch$query") {
                contentType(ContentType.Application.Json)
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
                setBody(buildJsonObject { })
            }
        }
    }

    suspend fun readServerFileText(
        baseUrl: String,
        path: String,
        profile: String? = null,
        sessionId: String? = null,
        bearerToken: String? = null,
    ): String {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val query = buildFsQuery(path = path, profile = profile, sessionId = sessionId)
        val primary = runCatching {
            val response = executeAuthenticatedRaw(bearerToken) { token ->
                httpClient.get("$cleanBase/api/fs/read-text?$query") {
                    if (!token.isNullOrBlank()) {
                        header(HttpHeaders.Authorization, "Bearer $token")
                    }
                }
            }
            val obj = HermesJson.parseToJsonElement(response.bodyAsText()) as? JsonObject
            (obj?.get("text") as? JsonPrimitive)?.contentOrNull
                ?: error("Missing text field in /api/fs/read-text response")
        }
        if (primary.isSuccess) return primary.getOrThrow()

        val fallbackResp = executeAuthenticatedRaw(bearerToken) { token ->
            httpClient.get("$cleanBase/api/fs/download?$query") {
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
            }
        }
        return fallbackResp.bodyAsText()
    }

    suspend fun downloadServerFileBytes(
        baseUrl: String,
        path: String,
        profile: String? = null,
        sessionId: String? = null,
        bearerToken: String? = null,
    ): Pair<ByteArray, String> {
        val cleanBase = normalizeBaseUrl(baseUrl)
        val query = buildFsQuery(path = path, profile = profile, sessionId = sessionId)
        val response = executeAuthenticatedRaw(bearerToken) { token ->
            httpClient.get("$cleanBase/api/fs/download?$query") {
                if (!token.isNullOrBlank()) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }
            }
        }
        val bytes = response.body<ByteArray>()
        val mime = response.headers[HttpHeaders.ContentType]
            ?.substringBefore(';')
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals("application/octet-stream", ignoreCase = true) }
            ?: guessMimeTypeFromPath(path)
        return bytes to mime
    }

    private fun buildFsQuery(
        path: String,
        profile: String?,
        sessionId: String?,
    ): String = buildList {
        add("path=${PkceHelper.encodeQueryParam(path)}")
        if (!profile.isNullOrBlank()) add("profile=${PkceHelper.encodeQueryParam(profile)}")
        if (!sessionId.isNullOrBlank()) add("session_id=${PkceHelper.encodeQueryParam(sessionId)}")
    }.joinToString("&")

    private fun guessMimeTypeFromPath(path: String): String {
        val ext = path.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "bmp" -> "image/bmp"
            "svg" -> "image/svg+xml"
            "html", "htm" -> "text/html"
            "pdf" -> "application/pdf"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "ogg" -> "audio/ogg"
            "m4a" -> "audio/mp4"
            "mp4" -> "video/mp4"
            "json" -> "application/json"
            "csv" -> "text/csv"
            "txt", "md", "log" -> "text/plain"
            else -> "application/octet-stream"
        }
    }

    private suspend inline fun executeAuthenticatedRaw(
        explicitBearerToken: String?,
        crossinline request: suspend (token: String?) -> HttpResponse,
    ): HttpResponse {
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
        return response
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
        val ticketsArray = obj["tickets"] as? JsonArray
        if (ticketsArray != null) {
            val mapped = linkedMapOf<String, String>()
            ticketsArray.forEachIndexed { idx, item ->
                val entry = item as? JsonObject ?: return@forEachIndexed
                val socketName = (entry["socket"] as? JsonPrimitive)?.contentOrNull
                    ?.takeIf { it.isNotBlank() }
                    ?: requestedSockets.getOrNull(idx)
                    ?: return@forEachIndexed
                val ticket = (entry["ticket"] as? JsonPrimitive)?.contentOrNull
                    ?.takeIf { it.isNotBlank() }
                    ?: return@forEachIndexed
                mapped[socketName] = ticket
            }
            if (mapped.isNotEmpty()) return mapped
        }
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

    private fun extractErrorDetail(rawBody: String): String? {
        val trimmed = rawBody.trim()
        if (trimmed.isEmpty()) return null
        val obj = runCatching { HermesJson.parseToJsonElement(trimmed) as? JsonObject }.getOrNull()
        val detailEl = obj?.get("detail") ?: obj?.get("error")
        return when (detailEl) {
            is JsonPrimitive -> detailEl.contentOrNull?.takeIf { it.isNotBlank() }
            is JsonArray -> detailEl.firstOrNull()?.let { item ->
                ((item as? JsonObject)?.get("msg") as? JsonPrimitive)?.contentOrNull
            }
            else -> null
        }
    }

    private fun parseQueryParams(url: String): Map<String, String> {
        val queryStart = url.indexOf('?')
        if (queryStart < 0 || queryStart == url.lastIndex) return emptyMap()
        val query = url.substring(queryStart + 1).substringBefore('#')
        return query.split('&')
            .mapNotNull { pair ->
                val eq = pair.indexOf('=')
                if (eq <= 0) return@mapNotNull null
                val key = URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8.name())
                val value = URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8.name())
                key to value
            }
            .toMap()
    }

    fun close() {
        runCatching { noRedirectClient.close() }
        httpClient.close()
    }

    companion object {
        const val DEVICE_TOKEN_HEADER = "X-Hermes-Mobile-Device-Token"

        internal fun parseKanbanPriorityInt(raw: String?): Int? {
            val cleaned = raw?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
            cleaned.toIntOrNull()?.let { return it }
            return when (cleaned) {
                "urgent", "critical", "p0" -> 3
                "high", "p1" -> 2
                "medium", "normal", "p2" -> 1
                "low", "p3" -> 0
                else -> null
            }
        }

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
