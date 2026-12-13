package dev.hermes.android.core.protocol

import dev.hermes.android.core.model.ApprovalChoice
import dev.hermes.android.core.model.ClarifyQuestionKind
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.model.KanbanStage
import dev.hermes.android.core.model.RiskLevel
import dev.hermes.android.core.model.SensitivePromptKind
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketExtension
import io.ktor.websocket.WebSocketSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.CoroutineContext

class HermesProtocolTest {

    @Test
    fun `encodes client capabilities handshake with android kind and server_requests true`() {
        val req = JsonRpcRequest(
            id = 1,
            method = "client.capabilities",
            params = HermesJson.encodeToJsonElement(
                ClientCapabilitiesParams(
                    serverRequests = true,
                    client = ClientInfoDto(name = "hermes-android", version = "0.1.0", kind = "android"),
                ),
            ),
        )
        val encoded = HermesJson.encodeToString(req)
        assertTrue(encoded.contains("\"method\":\"client.capabilities\""))
        assertTrue(encoded.contains("\"server_requests\":true"))
        assertTrue(encoded.contains("\"kind\":\"android\""))
    }

    @Test
    fun `parses streaming message delta reasoning delta and seq`() {
        val msgFrame = """
            {"jsonrpc":"2.0","method":"session.event","params":{"session_id":"sess-1","seq":12,"type":"message.delta","payload":{"delta":"Hello from Hermes"}}}
        """.trimIndent()
        val reasonFrame = """
            {"jsonrpc":"2.0","method":"session.event","params":{"session_id":"sess-1","seq":11,"type":"reasoning.delta","payload":{"delta":"Checking git status"}}}
        """.trimIndent()

        val msgEvent = HermesEventParser.parseFrame(msgFrame) as HermesGatewayEvent.MessageDelta
        assertEquals("Hello from Hermes", msgEvent.delta)
        assertEquals(12L, msgEvent.seq)
        assertEquals(12L, msgEvent.eventSeq)
        assertEquals("sess-1", msgEvent.eventSessionId)

        val reasonEvent = HermesEventParser.parseFrame(reasonFrame) as HermesGatewayEvent.ReasoningDelta
        assertEquals("Checking git status", reasonEvent.delta)
        assertEquals(11L, reasonEvent.seq)
    }

    @Test
    fun `parses tool subagent groups changed projects changed clarify sudo and secret events`() {
        val start = HermesEventParser.parseFrame(
            """{"jsonrpc":"2.0","method":"tool.start","params":{"session_id":"s1","tool_id":"t1","name":"web_search","preview":"kotlin compose 2026"}}""",
        ) as HermesGatewayEvent.ToolStart
        assertEquals("web_search", start.name)
        assertEquals("kotlin compose 2026", start.preview)

        val complete = HermesEventParser.parseFrame(
            """{"jsonrpc":"2.0","method":"tool.complete","params":{"session_id":"s1","tool_id":"t1","summary":"4 results","duration_s":1.4}}""",
        ) as HermesGatewayEvent.ToolComplete
        assertEquals("4 results", complete.summary)
        assertEquals(1.4, complete.durationSeconds ?: 0.0, 0.001)

        val subStart = HermesEventParser.parseFrame(
            """{"jsonrpc":"2.0","method":"session.event","params":{"session_id":"s1","seq":20,"type":"subagent.start","payload":{"subagent_id":"sub-1","title":"Indexing repo"}}}""",
        ) as HermesGatewayEvent.SubagentStart
        assertEquals("sub-1", subStart.subagentId)
        assertEquals("Indexing repo", subStart.title)
        assertEquals(20L, subStart.seq)

        val subProg = HermesEventParser.parseFrame(
            """{"jsonrpc":"2.0","method":"subagent.progress","params":{"session_id":"s1","subagent_id":"sub-1","message":"50%"}}""",
        ) as HermesGatewayEvent.SubagentProgress
        assertEquals("50%", subProg.message)

        val subDone = HermesEventParser.parseFrame(
            """{"jsonrpc":"2.0","method":"subagent.complete","params":{"session_id":"s1","subagent_id":"sub-1","summary":"Indexed 42 files"}}""",
        ) as HermesGatewayEvent.SubagentComplete
        assertEquals("Indexed 42 files", subDone.summary)

        val groupsChanged = HermesEventParser.parseFrame(
            """{"jsonrpc":"2.0","method":"groups.changed","params":{"room_ids":["room-1","room-2"],"broadcast_id":"b-9"}}""",
        ) as HermesGatewayEvent.GroupsChanged
        assertEquals(listOf("room-1", "room-2"), groupsChanged.roomIds)
        assertEquals("b-9", groupsChanged.broadcastId)

        val projectsChanged = HermesEventParser.parseFrame(
            """{"jsonrpc":"2.0","method":"projects.changed","params":{"profiles":["default","coder"],"full_refresh":true,"broadcast_id":"p-1"}}""",
        ) as HermesGatewayEvent.ProjectsChanged
        assertEquals(listOf("default", "coder"), projectsChanged.profiles)
        assertTrue(projectsChanged.fullRefresh)

        val clarify = HermesEventParser.parseFrame(
            """
            {
              "jsonrpc":"2.0",
              "id":"srq-clr-1",
              "method":"clarify",
              "params":{
                "request_id":"clr-1",
                "session_id":"s1",
                "questions":[
                  {"id":"q1","prompt":"Pick deploy target","kind":"single_choice","options":[{"id":"prod","label":"Production","description":"Live cluster"}]},
                  {"id":"q2","prompt":"Extra notes","kind":"free_text"}
                ]
              }
            }
            """.trimIndent(),
        ) as HermesGatewayEvent.ClarifyRequested
        assertEquals("srq-clr-1", clarify.request.rpcId)
        assertEquals(2, clarify.request.questions.size)
        assertEquals(ClarifyQuestionKind.SINGLE_CHOICE, clarify.request.questions[0].kind)
        assertEquals(ClarifyQuestionKind.FREE_TEXT, clarify.request.questions[1].kind)

        val sudo = HermesEventParser.parseFrame(
            """{"jsonrpc":"2.0","id":"srq-sudo-1","method":"sudo","params":{"request_id":"sudo-1","session_id":"s1","title":"Sudo required","prompt":"Enter password for apt update"}}""",
        ) as HermesGatewayEvent.SensitivePromptRequested
        assertEquals(SensitivePromptKind.SUDO, sudo.request.kind)
        assertEquals("srq-sudo-1", sudo.request.rpcId)

        val secret = HermesEventParser.parseFrame(
            """{"jsonrpc":"2.0","id":"srq-sec-1","method":"secret","params":{"request_id":"sec-1","session_id":"s1","prompt":"Enter API token","field_label":"API Key"}}""",
        ) as HermesGatewayEvent.SensitivePromptRequested
        assertEquals(SensitivePromptKind.SECRET, secret.request.kind)
        assertEquals("API Key", secret.request.fieldLabel)
    }

    @Test
    fun `parses bidirectional approval request and enforces high risk guardrail`() {
        val approvalFrame = """
            {
              "jsonrpc": "2.0",
              "id": "srq-abcdef123456",
              "method": "approval",
              "params": {
                "request_id": "req-99",
                "session_id": "sess-7",
                "tool_name": "terminal",
                "command": "rm -rf /tmp/old-artifacts",
                "description": "Remove temporary artifacts",
                "risk": "high",
                "risk_reason": "Recursive deletion",
                "member_id": "coder",
                "choices": ["once", "session", "always", "deny"]
              }
            }
        """.trimIndent()

        val parsed = HermesEventParser.parseFrame(approvalFrame) as HermesGatewayEvent.ApprovalRequested
        assertEquals("srq-abcdef123456", parsed.request.rpcId)
        assertEquals(RiskLevel.HIGH, parsed.request.risk)
        assertEquals("Recursive deletion", parsed.request.riskReason)
        assertEquals("coder", parsed.request.memberId)
        assertTrue(parsed.request.effectiveSecondaryChoices().isEmpty())
        assertFalse(parsed.request.effectiveSecondaryChoices().contains(ApprovalChoice.ALWAYS))
        assertFalse(parsed.request.effectiveSecondaryChoices().contains(ApprovalChoice.SESSION))
    }

    @Test
    fun `parses session resume open_requests across approval clarify sudo and secret`() {
        val raw = """
            {
              "session_id": "sess-9",
              "last_seq": 31,
              "messages": [
                {"id": "m1", "role": "user", "text": "Deploy", "seq": 30}
              ],
              "open_requests": [
                {"kind": "approval", "rpc_id": "srq-1", "payload": {"request_id": "a1", "tool_name": "terminal", "command": "rm -rf /tmp/x", "risk": "high", "choices": ["once", "session", "always", "deny"]}},
                {"kind": "clarify", "rpc_id": "srq-2", "payload": {"request_id": "c1", "questions": [{"id": "q1", "prompt": "Region?"}]}},
                {"kind": "sudo", "rpc_id": "srq-3", "payload": {"request_id": "s1", "prompt": "Password?"}}
              ]
            }
        """.trimIndent()
        val obj = HermesJson.parseToJsonElement(raw).jsonObject
        val resumed = HermesEventParser.parseSessionResume(obj)
        assertEquals("sess-9", resumed.sessionId)
        assertEquals(31L, resumed.lastSeq)
        assertEquals(1, resumed.messages.size)
        assertEquals(1, resumed.openApprovals.size)
        assertTrue(resumed.openApprovals.first().effectiveSecondaryChoices().isEmpty())
        assertEquals(1, resumed.openClarifies.size)
        assertEquals(1, resumed.openSensitivePrompts.size)
        assertEquals(SensitivePromptKind.SUDO, resumed.openSensitivePrompts.first().kind)
    }

    @Test
    fun `decodes flexible string and numeric timestamps without dropping rows`() {
        val profileJson = """
            {
              "name": "coder",
              "has_avatar": true,
              "ui_meta": {
                "hermes-bots": {
                  "buddyShape": "triangle"
                }
              },
              "last_session": {
                "id": "s-1",
                "preview": "Numeric timestamp",
                "updated_at": 1765500000
              }
            }
        """.trimIndent()
        val profile = HermesJson.decodeFromString<ProfileDto>(profileJson).toDomain(0)
        assertTrue(profile.hasAvatar)
        assertEquals(dev.hermes.android.core.model.BuddyShape.TRIANGLE, profile.buddyShape)
        assertTrue(profile.lastActiveIso?.startsWith("202") == true)
        assertTrue(profile.lastUpdatedLabel.isNotBlank())
        assertTrue(profile.lastUpdatedLabel != "Now")

        val projectJson = """
            {
              "id": "p_abc",
              "label": "Doomie",
              "lastActive": 1765500000000,
              "isAuto": true,
              "totalTokens": 9000,
              "totalCostUsd": 0.15,
              "previewSessions": [
                {"id": "ps-1", "title": "Main", "last_active": 1765500000}
              ]
            }
        """.trimIndent()
        val projNode = HermesJson.decodeFromString<ProjectTreeNodeDto>(projectJson)
        val proj = projNode.toDomain(0)
        assertTrue(proj.isAuto)
        assertEquals(9000L, proj.totalTokens)
        assertTrue(proj.lastUpdatedLabel.isNotBlank())
        assertTrue(proj.lastUpdatedLabel != "Recent")
        assertTrue(projNode.previewSessions.first().toSummary().lastActiveLabel.isNotBlank())
    }

    @Test
    fun `fetches health auth providers ws ticket and retries once on 401 via TokenProvider`() = runTest {
        var refreshCount = 0
        var ticketAttempts = 0
        val tokenProvider = object : TokenProvider {
            private var token = "expired-token"
            override suspend fun currentAccessToken(): String = token
            override suspend fun refreshAccessToken(): String {
                refreshCount++
                token = "fresh-rotated-token"
                return token
            }
        }

        val mockEngine = MockEngine { request ->
            val headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            when (request.url.encodedPath) {
                "/api/health" -> respond(
                    content = """{"ok":true,"version":"1.0.2","displayVersion":"1.0.2+245","auth_required":true}""",
                    status = HttpStatusCode.OK,
                    headers = headers,
                )

                "/api/auth/providers" -> respond(
                    content = """{"providers":[{"name":"nous","display_name":"Nous Research","supports_password":false}]}""",
                    status = HttpStatusCode.OK,
                    headers = headers,
                )

                "/api/webapp/socket-ticket" -> respond(
                    content = """{"error":"not found"}""",
                    status = HttpStatusCode.NotFound,
                    headers = headers,
                )

                "/api/auth/ws-ticket" -> {
                    ticketAttempts++
                    val authHeader = request.headers[HttpHeaders.Authorization]
                    if (authHeader == "Bearer expired-token") {
                        respond("""{"error":"unauthorized"}""", HttpStatusCode.Unauthorized, headers)
                    } else {
                        assertEquals("Bearer fresh-rotated-token", authHeader)
                        respond("""{"ticket":"tk_rotated_99","ttl_seconds":30}""", HttpStatusCode.OK, headers)
                    }
                }

                else -> respond("{}", HttpStatusCode.NotFound, headers)
            }
        }

        val client = HermesHttpClient(mockEngine, tokenProvider = tokenProvider)
        val health = client.fetchHealth("https://your-hermes-host:9120")
        assertTrue(health.ok)

        val providers = client.fetchAuthProviders("https://your-hermes-host:9120")
        assertEquals("nous", providers.providers.first().name)

        // Triggers 401 -> refreshAccessToken() -> retry once with fresh-rotated-token
        val tickets = client.requestSocketTickets("https://your-hermes-host:9120", sockets = listOf("gateway"))
        assertEquals("tk_rotated_99", tickets["gateway"])
        assertEquals(1, refreshCount)
        assertEquals(2, ticketAttempts)
    }

    @Test
    fun `exercises PKCE helper, auth, audio, file upload, and connector v2_0_3 REST endpoints`() = runTest {
        val verifier = PkceHelper.generateCodeVerifier()
        val challenge = PkceHelper.computeS256Challenge(verifier)
        assertTrue(verifier.length >= 43)
        assertTrue(challenge.isNotEmpty())

        val authUrl = PkceHelper.buildPkceAuthorizeUrl(
            baseUrl = "https://your-hermes-host:9120",
            provider = "nous",
            codeChallenge = challenge,
            redirectUri = "http://127.0.0.1:43210/callback",
            state = "st-1",
        )
        assertTrue(authUrl.startsWith("https://your-hermes-host:9120/auth/native/authorize?"))
        assertTrue(authUrl.contains("code_challenge_method=S256"))

        val ipv6Url = PkceHelper.buildPkceAuthorizeUrl(
            baseUrl = "https://your-hermes-host:9120",
            provider = "nous",
            codeChallenge = challenge,
            redirectUri = "http://[::1]:43210/callback",
            state = "st-2",
        )
        assertTrue(ipv6Url.contains("auth/native/authorize"))

        assertThrows(IllegalArgumentException::class.java) {
            PkceHelper.buildPkceAuthorizeUrl(
                baseUrl = "https://your-hermes-host:9120",
                provider = "nous",
                codeChallenge = challenge,
                redirectUri = "http://localhost:43210/callback",
                state = "st-3",
            )
        }

        val engine = MockEngine { request ->
            val headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            when (request.url.encodedPath) {
                "/api/webapp/socket-ticket" -> respond(
                    """{"tickets":{"gateway":"tk_gw","transcribe-stream":"tk_stt","speak-stream":"tk_tts"}}""",
                    HttpStatusCode.OK,
                    headers,
                )
                "/auth/password-login" -> respond(
                    """{"access_token":"pw_tok","refresh_token":"pw_ref","token_type":"Bearer"}""",
                    HttpStatusCode.OK,
                    headers,
                )
                "/auth/native/token" -> respond(
                    """{"access_token":"pkce_acc","refresh_token":"pkce_ref_1","expires_at":1790000000}""",
                    HttpStatusCode.OK,
                    headers,
                )
                "/auth/native/refresh" -> respond(
                    """{"access_token":"pkce_acc_2","refresh_token":"pkce_ref_2"}""",
                    HttpStatusCode.OK,
                    headers,
                )
                "/api/audio/stt-lease" -> respond("""{"ok":true,"lease":"android-voice","active":true}""", HttpStatusCode.OK, headers)
                "/api/audio/tts-lease" -> respond("""{"ok":true,"lease":"android-voice","active":true}""", HttpStatusCode.OK, headers)
                "/api/audio/transcribe" -> {
                    val bodyText = (request.body as io.ktor.http.content.TextContent).text
                    assertTrue(bodyText.contains("\"data_url\""))
                    assertFalse(bodyText.contains("\"audio\""))
                    respond("""{"transcript":"hello doomie","provider":"parakeet"}""", HttpStatusCode.OK, headers)
                }
                "/api/audio/speak" -> respond("""{"data_url":"data:audio/wav;base64,UklGRg==","mime_type":"audio/wav"}""", HttpStatusCode.OK, headers)
                "/api/chat/file-upload" -> respond("""{"ok":true,"path":"/staged/report.pdf","size":512,"staged_upload":"up_1"}""", HttpStatusCode.OK, headers)
                "/api/plugins/hermes-mobile-app-connector/setup" -> respond("""{"protocol_version":2,"profiles":["default","coder"],"plugin_version":"2.0.3"}""", HttpStatusCode.OK, headers)
                "/api/plugins/hermes-mobile-app-connector/pair" -> respond("""{"install_key":"ik","install_id":"inst-1","preview_key":"pk","relay_url":"https://ntfy.sh","notifications_ready":true}""", HttpStatusCode.OK, headers)
                "/api/plugins/hermes-mobile-app-connector/devices/dev-1" -> respond("""{"ok":true,"device_id":"dev-1","device_token":"dt-1","capabilities":["alarms","timers"]}""", HttpStatusCode.OK, headers)
                "/api/plugins/hermes-mobile-app-connector/devices/dev-1/pending" -> {
                    assertEquals("dt-1", request.headers[HermesHttpClient.DEVICE_TOKEN_HEADER])
                    respond("""{"requests":[{"request_id":"dr-1","tool_name":"set_alarm","params":{"hour":7,"minute":30}}]}""", HttpStatusCode.OK, headers)
                }
                "/api/plugins/hermes-mobile-app-connector/devices/dev-1/results/dr-1" -> {
                    assertEquals("dt-1", request.headers[HermesHttpClient.DEVICE_TOKEN_HEADER])
                    respond("""{"ok":true}""", HttpStatusCode.OK, headers)
                }
                else -> respond("{}", HttpStatusCode.NotFound, headers)
            }
        }

        val http = HermesHttpClient(engine)
        val tickets = http.requestSocketTickets("https://h:9120", "tok", listOf("gateway", "transcribe-stream", "speak-stream"))
        assertEquals("tk_stt", tickets["transcribe-stream"])
        assertEquals(
            "wss://h:9120/api/audio/transcribe-stream?profile=coder&ticket=tk_stt",
            HermesHttpClient.buildTranscribeStreamUrl("https://h:9120", profile = "coder", ticket = "tk_stt"),
        )
        assertEquals(
            "wss://h:9120/api/audio/speak-stream?profile=coder&ticket=tk_tts",
            HermesHttpClient.buildSpeakStreamUrl("https://h:9120", profile = "coder", ticket = "tk_tts"),
        )

        assertEquals("pw_tok", http.passwordLogin("https://h:9120", "u", "p").accessToken)
        assertEquals("pkce_ref_1", http.exchangePkceCode("https://h:9120", "c", verifier).refreshToken)
        assertEquals("pkce_ref_2", http.refreshNativeToken("https://h:9120", "pkce_ref_1").refreshToken)
        assertTrue(http.acquireSttLease("https://h:9120", "tok").ok)
        assertTrue(http.acquireTtsLease("https://h:9120", "tok").ok)
        assertEquals("hello doomie", http.transcribeBatch("https://h:9120", byteArrayOf(1, 2, 3), bearerToken = "tok").transcript)
        assertTrue(http.synthesizeSpeechFallback("https://h:9120", "hi", bearerToken = "tok").dataUrl.startsWith("data:audio/wav"))

        val upload = http.uploadChatFile("https://h:9120", "report.pdf", "application/pdf", byteArrayOf(4, 5, 6), "coder", "tok")
        assertTrue(upload.ok)
        assertEquals("/staged/report.pdf", upload.path)

        val setup = http.fetchConnectorSetup("https://h:9120", "tok")
        assertEquals(2, setup.protocolVersion)
        val pair = http.pairConnector("https://h:9120", "https://ntfy.sh", bearerToken = "tok")
        assertEquals("inst-1", pair.installId)
        val reg = http.registerDeviceCapabilities("https://h:9120", "dev-1", listOf("alarms", "timers"), bearerToken = "tok")
        assertEquals("dt-1", reg.deviceToken)
        val pending = http.claimPendingDeviceRequests("https://h:9120", "dev-1", "dt-1", bearerToken = "tok")
        assertEquals(1, pending.size)
        assertEquals("set_alarm", pending.first().toolName)
        val submitted = http.submitDeviceToolResult("https://h:9120", "dev-1", "dr-1", "dt-1", buildJsonObject { put("scheduled", true) }, bearerToken = "tok")
        assertEquals(true, submitted["ok"]?.jsonPrimitive?.content?.toBoolean())
    }

    @Test
    fun `parses groups rooms array, project sessions wrapper, and reconnect state machine`() = runTest {
        val mockHttpEngine = MockEngine { req ->
            val headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            when (req.url.encodedPath) {
                "/api/health" -> respond("""{"ok":true,"version":"1.0.2"}""", HttpStatusCode.OK, headers)
                "/api/webapp/socket-ticket" -> respond("""{"tickets":{"gateway":"tk-ws-1"}}""", HttpStatusCode.OK, headers)
                else -> respond("{}", HttpStatusCode.NotFound, headers)
            }
        }

        val receivedMethods = mutableListOf<Pair<String, JsonObject>>()
        var connectionAttempt = 0
        var epochClearedTo: String? = null
        var currentEpoch = "epoch-1"

        val testDispatcher = StandardTestDispatcher(testScheduler)
        val gateway = HermesGatewayClient(
            httpClient = HermesHttpClient(mockHttpEngine),
            appVersion = "0.2.0",
            autoReconnect = false,
            ioDispatcher = testDispatcher,
            socketOpener = { _ ->
                connectionAttempt++
                FakeRpcWebSocketSession(
                    dispatcher = testDispatcher,
                    initialFrames = listOf(
                        """{"jsonrpc":"2.0","method":"gateway.ready","params":{"version":"1.0.2","replay_epoch":"$currentEpoch"}}""",
                    ),
                    onOutboundRpc = { id, method, params ->
                        receivedMethods += method to (params ?: JsonObject(emptyMap()))
                        when (method) {
                            "client.capabilities", "client.hello" -> buildJsonObject { put("ok", true) }
                            "groups.list" -> buildJsonObject {
                                put(
                                    "rooms",
                                    JsonArray(
                                        listOf(
                                            buildJsonObject {
                                                put("room_id", "room-42")
                                                put("name", "Core Team")
                                                put(
                                                    "members",
                                                    JsonArray(
                                                        listOf(
                                                            JsonPrimitive("spark"),
                                                            buildJsonObject {
                                                                put("agent_id", "planner")
                                                                put("display_name", "Planner")
                                                            },
                                                        ),
                                                    ),
                                                )
                                                put("latest_seq", 77)
                                                put("authority_epoch", "auth-1")
                                                put("updated_at", 1765500000)
                                            },
                                        ),
                                    ),
                                )
                            }
                            "groups.create" -> buildJsonObject {
                                put(
                                    "room",
                                    buildJsonObject {
                                        put("room_id", "room-new")
                                        put("name", "Launch Room")
                                        put("members", JsonArray(listOf(JsonPrimitive("coder"), JsonPrimitive("qa"))))
                                    },
                                )
                            }
                            "projects.create" -> buildJsonObject {
                                put(
                                    "project",
                                    buildJsonObject {
                                        put("id", "p_new")
                                        put("label", "Doomie")
                                        put("path", "/srv/doomie")
                                    },
                                )
                            }
                            "projects.project_sessions" -> buildJsonObject {
                                put(
                                    "project",
                                    buildJsonObject {
                                        put(
                                            "previewSessions",
                                            JsonArray(
                                                listOf(
                                                    buildJsonObject {
                                                        put("id", "sess-proj-1")
                                                        put("title", "Fix insets")
                                                        put("preview", "Applied statusBars padding")
                                                        put("last_active", 1765500000)
                                                    },
                                                ),
                                            ),
                                        )
                                    },
                                )
                            }
                            "session.events.since" -> buildJsonObject {
                                put(
                                    "events",
                                    JsonArray(
                                        listOf(
                                            buildJsonObject {
                                                put("session_id", "sess-1")
                                                put("seq", 15)
                                                put("type", "message.delta")
                                                put("payload", buildJsonObject { put("delta", "Recovered delta") })
                                            },
                                        ),
                                    ),
                                )
                            }
                            "session.resume" -> buildJsonObject {
                                put("session_id", "sess-1")
                                put("last_seq", 15)
                                put("open_requests", JsonArray(emptyList()))
                            }
                            else -> buildJsonObject { put("ok", true) }
                        }
                    },
                )
            },
        )

        gateway.configureSyncHooks(
            watermarkProvider = { if (attemptWatermarks()) mapOf("sess-1" to 14L) else emptyMap() },
            cachedReplayEpochProvider = { "epoch-1" },
            onReplayEpochChanged = { newEpoch -> epochClearedTo = newEpoch },
        )

        // First connect: epoch matches ("epoch-1") and watermark exists -> sends client.capabilities + client.hello + session.events.since
        val connect1 = gateway.connect("https://h:9120", "tok")
        assertTrue(connect1.isSuccess)
        val state1 = gateway.connectionState.value as ConnectionState.Connected
        assertEquals("epoch-1", state1.replayEpoch)
        assertTrue(receivedMethods.any { it.first == "client.capabilities" })
        assertTrue(receivedMethods.any { it.first == "client.hello" })
        assertTrue(receivedMethods.any { it.first == "session.events.since" })

        val capParams = receivedMethods.first { it.first == "client.capabilities" }.second
        assertEquals("true", capParams["server_requests"]?.jsonPrimitive?.content)
        assertEquals("android", capParams["client"]?.jsonObject?.get("kind")?.jsonPrimitive?.content)

        // Groups & Projects RPC checks
        val groups = gateway.listGroups()
        assertEquals(1, groups.size)
        assertEquals("room-42", groups.first().id)
        assertEquals(listOf("spark", "planner"), groups.first().memberIds)
        assertEquals(77L, groups.first().latestSeq)
        assertEquals("auth-1", groups.first().authorityEpoch)

        gateway.getGroupState("room-42", profile = "spark")
        val stateParams = receivedMethods.last { it.first == "groups.state" }.second
        assertEquals("room-42", stateParams["room_id"]?.jsonPrimitive?.content)
        assertEquals("spark", stateParams["profile"]?.jsonPrimitive?.content)

        gateway.sendGroupMessage("room-42", "Hi @planner", mentions = listOf("planner"), eventId = "ev-99")
        val sendParams = receivedMethods.last { it.first == "groups.send" }.second
        assertEquals("room-42", sendParams["room_id"]?.jsonPrimitive?.content)
        assertEquals("ev-99", sendParams["event_id"]?.jsonPrimitive?.content)
        val sendPayload = sendParams["payload"]?.jsonObject
        assertEquals("Hi @planner", sendPayload?.get("text")?.jsonPrimitive?.content)
        assertEquals("ev-99", sendPayload?.get("thread_id")?.jsonPrimitive?.content)
        assertFalse(sendPayload?.containsKey("mentions") == true)

        val createdGroup = gateway.createGroup("Launch Room", listOf("coder", "qa"))
        assertEquals("room-new", createdGroup.id)
        val createParams = receivedMethods.last { it.first == "groups.create" }.second
        assertTrue(createParams["room_id"]?.jsonPrimitive?.content.orEmpty().isNotBlank())
        assertEquals("Launch Room", createParams["name"]?.jsonPrimitive?.content)
        assertFalse(createParams.containsKey("context"))
        val createMembers = createParams["members"]!!.jsonArray
        assertEquals(2, createMembers.size)
        assertEquals("coder", createMembers[0].jsonObject["member_id"]?.jsonPrimitive?.content)
        assertEquals("coder", createMembers[0].jsonObject["profile"]?.jsonPrimitive?.content)
        assertEquals("coder", createMembers[0].jsonObject["handle"]?.jsonPrimitive?.content)
        assertEquals("local", createMembers[0].jsonObject["target"]?.jsonObject?.get("kind")?.jsonPrimitive?.content)
        assertEquals("coder", createMembers[0].jsonObject["target"]?.jsonObject?.get("profile")?.jsonPrimitive?.content)

        val createdProject = gateway.createProject("Doomie", path = "/srv/doomie")
        assertEquals("p_new", createdProject.id)
        assertEquals("/srv/doomie", createdProject.path)
        val createProjParams = receivedMethods.last { it.first == "projects.create" }.second
        assertEquals("/srv/doomie", createProjParams["primary_path"]?.jsonPrimitive?.content)
        assertEquals("/srv/doomie", createProjParams["folders"]?.jsonArray?.first()?.jsonPrimitive?.content)
        assertFalse("projects.create must not send forbidden 'path' key", createProjParams.containsKey("path"))

        gateway.updateProject("p_new", name = "Doomie v2", boardSlug = "doomie")
        val updateProjParams = receivedMethods.last { it.first == "projects.update" }.second
        assertEquals("p_new", updateProjParams["id"]?.jsonPrimitive?.content)
        assertFalse("projects.update must use 'id', not 'project_id'", updateProjParams.containsKey("project_id"))

        gateway.attachImageBytes("sess-1", "coder", byteArrayOf(1, 2, 3), mimeType = "image/png", filename = "shot.png")
        val imgParams = receivedMethods.last { it.first == "image.attach_bytes" }.second
        assertEquals("png", imgParams["ext"]?.jsonPrimitive?.content)
        assertFalse("image.attach_bytes must use 'ext', not 'mime_type'", imgParams.containsKey("mime_type"))

        gateway.attachFile("sess-1", "coder", "/staged/a.pdf", name = "a.pdf", mimeType = "application/pdf")
        val fileParams = receivedMethods.last { it.first == "file.attach" }.second
        assertEquals("/staged/a.pdf", fileParams["path"]?.jsonPrimitive?.content)
        assertFalse("file.attach must not send forbidden 'mime_type'", fileParams.containsKey("mime_type"))

        gateway.lockClarifyAnswer("req-c1", "q1", "prod", sessionId = "sess-1")
        val clarifyLockParams = receivedMethods.last { it.first == "clarify.lock" }.second
        assertEquals("req-c1", clarifyLockParams["request_id"]?.jsonPrimitive?.content)
        assertEquals("q1", clarifyLockParams["question_id"]?.jsonPrimitive?.content)
        assertFalse("clarify.lock must not send forbidden 'session_id'", clarifyLockParams.containsKey("session_id"))

        val projSessions = gateway.getProjectSessionsList("p_new", profile = "coder")
        assertEquals(1, projSessions.size)
        assertEquals("Fix insets", projSessions.first().title)

        // Second connect with changed replay_epoch ("epoch-2") -> clears watermarks via callback and calls session.resume instead of client.hello
        receivedMethods.clear()
        currentEpoch = "epoch-2"
        // Track sess-1 so session.resume runs automatically on epoch change
        gateway.submitPrompt("sess-1", "default", "ping")
        receivedMethods.clear()

        val connect2 = gateway.connect("https://h:9120", "tok")
        assertTrue(connect2.isSuccess)
        assertEquals("epoch-2", epochClearedTo)
        assertFalse(receivedMethods.any { it.first == "client.hello" })
        assertTrue(receivedMethods.any { it.first == "session.resume" })

        gateway.disconnect()
        gateway.close()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `unexpected disconnect triggers reconnect and notifyNetworkAvailable wakes backoff early`() = runTest {
        val mockHttpEngine = MockEngine { req ->
            val headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            when (req.url.encodedPath) {
                "/api/health" -> respond("""{"ok":true,"version":"1.0.2"}""", HttpStatusCode.OK, headers)
                "/api/webapp/socket-ticket" -> respond("""{"tickets":{"gateway":"tk-1"}}""", HttpStatusCode.OK, headers)
                else -> respond("{}", HttpStatusCode.NotFound, headers)
            }
        }

        val testDispatcher = StandardTestDispatcher(testScheduler)
        var socketCount = 0
        var firstSocket: FakeRpcWebSocketSession? = null
        val gateway = HermesGatewayClient(
            httpClient = HermesHttpClient(mockHttpEngine),
            autoReconnect = true,
            baseReconnectDelayMs = 10_000L,
            maxReconnectDelayMs = 30_000L,
            ioDispatcher = testDispatcher,
            socketOpener = { _ ->
                socketCount++
                val s = FakeRpcWebSocketSession(
                    dispatcher = testDispatcher,
                    initialFrames = listOf(
                        """{"jsonrpc":"2.0","method":"gateway.ready","params":{"version":"1.0.2","replay_epoch":"ep-1"}}""",
                    ),
                    onOutboundRpc = { _, _, _ -> buildJsonObject { put("ok", true) } },
                )
                if (socketCount == 1) firstSocket = s
                s
            },
        )

        assertTrue(gateway.computeBackoffDelayMs(0, jitterRatio = 0.0) == 10_000L)
        assertTrue(gateway.computeBackoffDelayMs(5, jitterRatio = 0.0) == 30_000L)

        assertTrue(gateway.connect("https://h:9120", "tok").isSuccess)
        assertEquals(1, socketCount)

        // Simulate unexpected socket drop
        firstSocket?.simulateRemoteClose()
        runCurrent()
        assertTrue(gateway.connectionState.value is ConnectionState.Error)

        // Wake backoff immediately via notifyNetworkAvailable() instead of waiting 10s
        gateway.notifyNetworkAvailable()
        withContext(Dispatchers.Default) {
            withTimeout(2_000L) {
                while (gateway.connectionState.value !is ConnectionState.Connected) {
                    runCurrent()
                    kotlinx.coroutines.delay(10)
                }
            }
        }
        assertTrue(gateway.connectionState.value is ConnectionState.Connected)
        assertEquals(2, socketCount)

        // Explicit disconnect cancels auto-reconnect even after backoff window passes
        gateway.disconnect()
        advanceTimeBy(60_000L)
        runCurrent()
        assertTrue(gateway.connectionState.value is ConnectionState.Disconnected)
        assertEquals(2, socketCount)
        gateway.close()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `multi-attempt reconnect survives failed first retry and emits SessionResumed`() = runTest {
        val mockHttpEngine = MockEngine { req ->
            val headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            when (req.url.encodedPath) {
                "/api/health" -> respond("""{"ok":true,"version":"1.0.2"}""", HttpStatusCode.OK, headers)
                "/api/webapp/socket-ticket" -> respond("""{"tickets":{"gateway":"tk-1"}}""", HttpStatusCode.OK, headers)
                else -> respond("{}", HttpStatusCode.NotFound, headers)
            }
        }

        val testDispatcher = StandardTestDispatcher(testScheduler)
        var openerCalls = 0
        var firstSocket: FakeRpcWebSocketSession? = null
        val gateway = HermesGatewayClient(
            httpClient = HermesHttpClient(mockHttpEngine),
            autoReconnect = true,
            baseReconnectDelayMs = 50L,
            maxReconnectDelayMs = 100L,
            ioDispatcher = testDispatcher,
            socketOpener = { _ ->
                openerCalls++
                if (openerCalls == 2) {
                    throw IllegalStateException("Transient handshake failure on retry 1")
                }
                val s = FakeRpcWebSocketSession(
                    dispatcher = testDispatcher,
                    initialFrames = listOf(
                        """{"jsonrpc":"2.0","method":"gateway.ready","params":{"version":"1.0.2","replay_epoch":"ep-1"}}""",
                    ),
                    onOutboundRpc = { _, method, _ ->
                        when (method) {
                            "session.resume" -> buildJsonObject {
                                put("session_id", "sess-tracked")
                                put("last_seq", 42)
                                put("open_requests", JsonArray(emptyList()))
                            }
                            else -> buildJsonObject { put("ok", true) }
                        }
                    },
                )
                if (openerCalls == 1) firstSocket = s
                s
            },
        )

        val emittedEvents = mutableListOf<HermesGatewayEvent>()
        val collectJob = launch(testDispatcher) {
            gateway.events.collect { emittedEvents += it }
        }

        gateway.trackSession("sess-tracked", "coder")
        assertTrue(gateway.connect("https://h:9120", "tok").isSuccess)
        assertEquals(1, openerCalls)

        // Drop initial connection; retry 1 (openerCalls == 2) fails, retry 2 (openerCalls == 3) succeeds
        firstSocket?.simulateRemoteClose()
        runCurrent()
        assertTrue(gateway.connectionState.value is ConnectionState.Error)

        withContext(Dispatchers.Default) {
            withTimeout(5_000L) {
                while (gateway.connectionState.value !is ConnectionState.Connected || openerCalls < 3) {
                    runCurrent()
                    kotlinx.coroutines.delay(10)
                }
            }
        }
        assertEquals(3, openerCalls)
        assertTrue(gateway.connectionState.value is ConnectionState.Connected)
        runCurrent()

        val resumed = emittedEvents.filterIsInstance<HermesGatewayEvent.SessionResumed>()
        assertTrue(resumed.any { it.result.sessionId == "sess-tracked" && it.result.lastSeq == 42L })

        collectJob.cancel()
        gateway.disconnect()
        gateway.close()
    }

    @Test
    fun `disconnected respondApproval throws IllegalStateException instead of silently succeeding`() = runTest {
        val gateway = HermesGatewayClient(autoReconnect = false)
        var threwApproval = false
        try {
            gateway.respondApproval("req-1", ApprovalChoice.ONCE, rpcId = "rpc-1")
        } catch (_: IllegalStateException) {
            threwApproval = true
        }
        assertTrue(threwApproval)

        var threwClarify = false
        try {
            gateway.respondClarify("req-2", mapOf("q1" to "yes"), rpcId = "rpc-2")
        } catch (_: IllegalStateException) {
            threwClarify = true
        }
        assertTrue(threwClarify)

        var threwSensitive = false
        try {
            gateway.respondSensitivePrompt("req-3", "secret", rpcId = "rpc-3")
        } catch (_: IllegalStateException) {
            threwSensitive = true
        }
        assertTrue(threwSensitive)

        gateway.close()
    }

    @Test
    fun `hermes 1_0_x passwordLogin completes native PKCE broker flow and parses socket-ticket arrays`() = runTest {
        var capturedState = ""
        var capturedChallenge = ""
        val engine = MockEngine { request ->
            val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            when (request.url.encodedPath) {
                "/api/auth/providers" -> respond(
                    """{"providers":[{"name":"basic","display_name":"Username & Password","supports_password":true}]}""",
                    HttpStatusCode.OK,
                    jsonHeaders,
                )
                "/auth/native/authorize" -> {
                    assertEquals("basic", request.url.parameters["provider"])
                    assertEquals("S256", request.url.parameters["code_challenge_method"])
                    capturedChallenge = request.url.parameters["code_challenge"].orEmpty()
                    capturedState = request.url.parameters["state"].orEmpty()
                    respond(
                        content = "",
                        status = HttpStatusCode.Found,
                        headers = headersOf(
                            HttpHeaders.Location to listOf("/login"),
                            HttpHeaders.SetCookie to listOf(
                                "__Host-hermes_session_pkce_abc=broker_cookie_val; HttpOnly; Max-Age=600; Path=/; Secure",
                            ),
                        ),
                    )
                }
                "/auth/password-login" -> {
                    assertEquals("__Host-hermes_session_pkce_abc=broker_cookie_val", request.headers[HttpHeaders.Cookie])
                    val bodyText = (request.body as io.ktor.http.content.TextContent).text
                    val bodyObj = HermesJson.parseToJsonElement(bodyText) as JsonObject
                    assertEquals("basic", bodyObj["provider"]?.jsonPrimitive?.content)
                    val password = bodyObj["password"]?.jsonPrimitive?.content
                    if (password == "wrong") {
                        respond("""{"detail":"Invalid credentials"}""", HttpStatusCode.Unauthorized, jsonHeaders)
                    } else {
                        assertEquals("admin", bodyObj["username"]?.jsonPrimitive?.content)
                        respond(
                            """{"ok":true,"next":"http://127.0.0.1:1/callback?code=gw_code_99&state=$capturedState"}""",
                            HttpStatusCode.OK,
                            jsonHeaders,
                        )
                    }
                }
                "/auth/native/token" -> {
                    val bodyText = (request.body as io.ktor.http.content.TextContent).text
                    val bodyObj = HermesJson.parseToJsonElement(bodyText) as JsonObject
                    assertEquals("gw_code_99", bodyObj["code"]?.jsonPrimitive?.content)
                    val verifier = bodyObj["code_verifier"]?.jsonPrimitive?.content.orEmpty()
                    assertEquals(capturedChallenge, PkceHelper.computeS256Challenge(verifier))
                    respond(
                        """{"access_token":"native_at_1","refresh_token":"native_rt_1","token_type":"Bearer","provider":"basic","user_id":"admin"}""",
                        HttpStatusCode.OK,
                        jsonHeaders,
                    )
                }
                "/api/webapp/socket-ticket" -> respond(
                    """{"tickets":[{"socket":"gateway","ticket":"tk_gw_arr","ttl_seconds":30},{"socket":"transcribe-stream","ticket":"tk_stt_arr","ttl_seconds":30}],"ttl_seconds":30}""",
                    HttpStatusCode.OK,
                    jsonHeaders,
                )
                else -> respond("{}", HttpStatusCode.NotFound, jsonHeaders)
            }
        }

        val http = HermesHttpClient(engine)
        val tokens = http.passwordLogin("https://h:9120", "admin", "secret")
        assertEquals("native_at_1", tokens.accessToken)
        assertEquals("native_rt_1", tokens.refreshToken)
        assertEquals("basic", tokens.provider)

        var badCredsMessage = ""
        try {
            http.passwordLogin("https://h:9120", "admin", "wrong")
        } catch (err: IllegalStateException) {
            badCredsMessage = err.message.orEmpty()
        }
        assertTrue(badCredsMessage.contains("401"))
        assertTrue(badCredsMessage.contains("Invalid credentials"))

        val tickets = http.requestSocketTickets("https://h:9120", "native_at_1", listOf("gateway", "transcribe-stream"))
        assertEquals("tk_gw_arr", tickets["gateway"])
        assertEquals("tk_stt_arr", tickets["transcribe-stream"])
        http.close()
    }

    @Test
    fun `ProfileDto maps default to Hermes and honors hermes-bots ui_meta title and accent`() {
        val defaultBare = HermesJson.decodeFromString<ProfileDto>("""{"name":"default","display_name":""}""").toDomain(0)
        assertEquals("Hermes", defaultBare.displayName)

        val customBot = HermesJson.decodeFromString<ProfileDto>(
            """{"name":"default","display_name":"","ui_meta":{"hermes-bots":{"title":"Chief of Staff","accent":"#60A5FA"}}}""",
        ).toDomain(0)
        assertEquals("Chief of Staff", customBot.displayName)
        assertEquals(0xFF60A5FAL, customBot.accentHex)
    }

    @Test
    fun `SessionCreateParams uses gui surface and PromptSubmitParams includes submission_id`() {
        val createJson = HermesJson.encodeToJsonElement(SessionCreateParams(profile = "default", requestId = "req-1")) as JsonObject
        assertEquals("gui", createJson["source"]?.jsonPrimitive?.content)
        assertEquals("true", createJson["follow_profile_config"]?.jsonPrimitive?.content)

        val submitJson = HermesJson.encodeToJsonElement(
            PromptSubmitParams(
                sessionId = "local-123",
                profile = "default",
                text = "Supp chief?",
                submissionId = "sub-1",
            ),
        ) as JsonObject
        assertEquals("sub-1", submitJson["submission_id"]?.jsonPrimitive?.content)
        assertEquals("local-123", submitJson["session_id"]?.jsonPrimitive?.content)
    }

    @Test
    fun `ProfileDto prefers canonical_session resolved_id preview and last_active over last_session`() {
        val raw = """
            {
              "name": "librarian",
              "display_name": "Librarian",
              "canonical_session": {
                "id": "local-root-1",
                "resolved_id": "local-tip-2",
                "root_title": "Bot Chat",
                "title": "Bot Chat",
                "preview": "Morning Life Brief — Dec 12",
                "last_active": 1797080476.15,
                "message_count": 160,
                "live_message_count": 42
              },
              "last_session": {
                "id": "local-cron-scratch",
                "title": "Radar",
                "preview": "Cron preview",
                "last_active": 1797102048.0
              }
            }
        """.trimIndent()
        val domain = HermesJson.decodeFromString<ProfileDto>(raw).toDomain(0)
        assertEquals("local-tip-2", domain.canonicalSessionId)
        assertEquals("local-tip-2", domain.lastSessionId)
        assertEquals("Morning Life Brief — Dec 12", domain.lastPreview)
        assertEquals(42, domain.canonicalMessageCount)
        assertNotNull(domain.lastActiveIso)
    }

    @Test
    fun `parseSessionResume prefers display_messages reads last_sequence handles multimodal arrays and skips hidden`() {
        val raw = """
            {
              "session_id": "local-bot-1",
              "stored_session_id": "local-bot-1",
              "last_sequence": 99,
              "execution_generation": 4,
              "running": false,
              "info": {"title": "Bot Chat"},
              "messages": [
                {"role": "user", "content": [{"type": "text", "text": "raw fallback"}]}
              ],
              "display_messages": [
                {"row_id": 1, "role": "user", "text": "Hidden prompt", "display_kind": "hidden"},
                {"row_id": 2, "role": "user", "text": "Good morning", "timestamp": 1797080400.0},
                {"row_id": 3, "role": "tool", "name": "read_file", "context": "ops/tasks.md"},
                {"row_id": 4, "role": "assistant", "text": "Morning Life Brief ready!", "reasoning": "Checked calendar", "timestamp": 1797080513.0}
              ]
            }
        """.trimIndent()
        val resumed = HermesEventParser.parseSessionResume(HermesJson.parseToJsonElement(raw).jsonObject)
        assertEquals("local-bot-1", resumed.sessionId)
        assertEquals("local-bot-1", resumed.storedSessionId)
        assertEquals(99L, resumed.lastSeq)
        assertEquals(4L, resumed.executionGeneration)
        assertEquals("Bot Chat", resumed.title)
        assertEquals(3, resumed.messages.size)
        assertEquals("user", resumed.messages[0].role)
        assertEquals("tool", resumed.messages[1].role)
        assertEquals("read_file", resumed.messages[1].name)
        assertEquals("ops/tasks.md", resumed.messages[1].context)
        assertEquals("assistant", resumed.messages[2].role)
        assertEquals("Morning Life Brief ready!", resumed.messages[2].text)
        assertEquals("Checked calendar", resumed.messages[2].reasoning)

        // Also verify multimodal content array fallback when display_messages is absent:
        // real image URLs become ChatAttachments instead of collapsing to literal "[image]"
        val multimodalRaw = """
            {
              "session_id": "local-mm-1",
              "messages": [
                {"role": "user", "content": [{"type": "text", "text": "Look at this"}, {"type": "image_url", "image_url": {"url": "data:image/png;base64,abc"}}]}
              ]
            }
        """.trimIndent()
        val mm = HermesEventParser.parseSessionResume(HermesJson.parseToJsonElement(multimodalRaw).jsonObject)
        assertEquals(1, mm.messages.size)
        assertEquals("Look at this", mm.messages[0].content)
        assertEquals(1, mm.messages[0].attachments.size)
        assertTrue(mm.messages[0].attachments[0].isImage)
        assertEquals("data:image/png;base64,abc", mm.messages[0].attachments[0].previewUri)
        assertEquals("image/png", mm.messages[0].attachments[0].mimeType)
    }

    @Test
    fun `parses Hermes 1_0 sessions_changed payload with profiles and per-profile changes`() {
        val frame = """
            {
              "jsonrpc": "2.0",
              "method": "sessions.changed",
              "params": {
                "profiles": ["librarian", "career"],
                "changes": [
                  {"profile": "librarian", "seq": 14, "session_ids": ["local-f5c8"]}
                ],
                "full_refresh": false,
                "broadcast_id": "bc-7"
              }
            }
        """.trimIndent()
        val ev = HermesEventParser.parseFrame(frame) as HermesGatewayEvent.SessionsChanged
        assertEquals(setOf("librarian", "career"), ev.affectedProfiles())
        assertEquals(listOf("local-f5c8"), ev.changedSessionIds["librarian"])
        assertFalse(ev.fullRefresh)
        assertEquals("bc-7", ev.broadcastId)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `resumeSession omits forbidden lazy param and uses canonical display_projection and events_since last_sequence`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val receivedRpcs = mutableListOf<Pair<String, JsonObject>>()
        val mockEngine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/api/health" -> respond(
                    """{"ok":true,"version":"1.0.2"}""",
                    HttpStatusCode.OK,
                    headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
                "/api/webapp/socket-ticket" -> respond(
                    """{"tickets":[{"socket":"gateway","ticket":"t-1"}]}""",
                    HttpStatusCode.OK,
                    headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
                else -> respond("{}", HttpStatusCode.NotFound)
            }
        }
        val gateway = HermesGatewayClient(
            httpClient = HermesHttpClient(engine = mockEngine),
            autoReconnect = false,
            ioDispatcher = dispatcher,
            socketOpener = {
                FakeRpcWebSocketSession(
                    dispatcher = dispatcher,
                    initialFrames = listOf(
                        """{"jsonrpc":"2.0","method":"gateway.ready","params":{"version":"1.0.2","replay_epoch":"ep-1"}}""",
                    ),
                    onOutboundRpc = { _, method, params ->
                        receivedRpcs += method to (params ?: JsonObject(emptyMap()))
                        when (method) {
                            "session.resume" -> buildJsonObject {
                                put("session_id", "local-bot-9")
                                put("stored_session_id", "local-bot-9")
                                put("last_sequence", 15)
                                put("display_messages", JsonArray(emptyList()))
                            }
                            "session.events.since" -> buildJsonObject {
                                put("events", JsonArray(emptyList()))
                            }
                            "session.list" -> buildJsonObject {
                                put(
                                    "sessions",
                                    JsonArray(
                                        listOf(
                                            buildJsonObject {
                                                put("id", "local-bot-9")
                                                put("title", "Bot Chat")
                                                put("source", "local")
                                                put("message_count", 12)
                                            },
                                            buildJsonObject {
                                                put("id", "20261210_tg")
                                                put("title", "Telegram Chat")
                                                put("source", "telegram")
                                                put("message_count", 88)
                                            },
                                        ),
                                    ),
                                )
                            }
                            else -> buildJsonObject { put("ok", true) }
                        }
                    },
                )
            },
        )

        assertTrue(gateway.connect("https://h:9120", "tok").isSuccess)
        val resumed = gateway.resumeSession(sessionId = "local-bot-9", profile = "librarian")
        assertEquals(15L, resumed.lastSeq)

        val resumeParams = receivedRpcs.last { it.first == "session.resume" }.second
        assertFalse("Canonical session.resume must never send lazy", resumeParams.containsKey("lazy"))
        assertEquals("true", resumeParams["display_projection"]?.jsonPrimitive?.content)
        assertEquals("librarian", resumeParams["profile"]?.jsonPrimitive?.content)

        gateway.getEventsSince(sessionId = "local-bot-9", sinceSeq = 15L, profile = "librarian")
        val eventsParams = receivedRpcs.last { it.first == "session.events.since" }.second
        assertEquals("15", eventsParams["last_sequence"]?.jsonPrimitive?.content)
        assertFalse(eventsParams.containsKey("since_seq"))

        val listed = gateway.listSessions(profile = "librarian", canonicalSessionId = "local-bot-9")
        assertEquals(2, listed.size)
        assertTrue(listed[0].isCanonical)
        assertEquals("telegram", listed[1].source)

        gateway.disconnect()
        gateway.close()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `createGroup sends canonical groups_create payload, applies context via groups_context, and supports rename and member edits`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val receivedRpcs = mutableListOf<Pair<String, JsonObject>>()
        val mockEngine = MockEngine { request ->
            val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            when (request.url.encodedPath) {
                "/api/health" -> respond("""{"ok":true,"version":"1.0.2"}""", HttpStatusCode.OK, jsonHeaders)
                "/api/webapp/socket-ticket" -> respond("""{"tickets":{"gateway":"tk-grp"}}""", HttpStatusCode.OK, jsonHeaders)
                else -> respond("{}", HttpStatusCode.NotFound, jsonHeaders)
            }
        }
        val gateway = HermesGatewayClient(
            httpClient = HermesHttpClient(engine = mockEngine),
            autoReconnect = false,
            ioDispatcher = dispatcher,
            socketOpener = {
                FakeRpcWebSocketSession(
                    dispatcher = dispatcher,
                    initialFrames = listOf(
                        """{"jsonrpc":"2.0","method":"gateway.ready","params":{"version":"1.0.2","replay_epoch":"ep-grp"}}""",
                    ),
                    onOutboundRpc = { _, method, params ->
                        val p = params ?: JsonObject(emptyMap())
                        receivedRpcs += method to p
                        when (method) {
                            "groups.create" -> buildJsonObject {
                                put(
                                    "room",
                                    buildJsonObject {
                                        put("room_id", p["room_id"]!!.jsonPrimitive.content)
                                        put("name", p["name"]!!.jsonPrimitive.content)
                                        put("members", p["members"]!!)
                                        put("authority_gateway_id", "install:test-gw")
                                        put("authority_epoch", 1)
                                        put("revision", 1)
                                        put("created_at", 1765500000.25)
                                        put("updated_at", 1765500000.25)
                                        put("idempotent", false)
                                        put("latest_seq", JsonNull)
                                    },
                                )
                            }
                            "groups.state" -> buildJsonObject {
                                put(
                                    "room",
                                    buildJsonObject {
                                        put("room_id", p["room_id"]!!.jsonPrimitive.content)
                                        put("name", "Launch War Room")
                                        put("revision", 3)
                                        put(
                                            "members",
                                            JsonArray(
                                                listOf(
                                                    buildJsonObject {
                                                        put("member_id", "default")
                                                        put("profile", "default")
                                                        put("handle", "hermes")
                                                        put("display_name", "Hermes")
                                                        put(
                                                            "target",
                                                            buildJsonObject {
                                                                put("kind", "local")
                                                                put("profile", "default")
                                                            },
                                                        )
                                                    },
                                                    buildJsonObject {
                                                        put("member_id", "coder")
                                                        put("profile", "coder")
                                                        put("handle", "coder")
                                                        put(
                                                            "target",
                                                            buildJsonObject {
                                                                put("kind", "local")
                                                                put("profile", "coder")
                                                            },
                                                        )
                                                    },
                                                ),
                                            ),
                                        )
                                    },
                                )
                            }
                            else -> buildJsonObject { put("ok", true) }
                        }
                    },
                )
            },
        )

        assertTrue(gateway.connect("https://h:9120", "tok").isSuccess)
        receivedRpcs.clear()

        // Roster size guardrails refuse <2 or >6 members locally before firing an invalid RPC
        var tooFewError: IllegalArgumentException? = null
        try {
            gateway.createGroup("Solo", listOf("default"))
        } catch (err: IllegalArgumentException) {
            tooFewError = err
        }
        assertNotNull(tooFewError)
        assertTrue(receivedRpcs.isEmpty())

        var tooManyError: IllegalArgumentException? = null
        try {
            gateway.createGroup("Crowded", listOf("a", "b", "c", "d", "e", "f", "g"))
        } catch (err: IllegalArgumentException) {
            tooManyError = err
        }
        assertNotNull(tooManyError)
        assertTrue(receivedRpcs.isEmpty())

        // Canonical create with single-line context -> groups.create (no context key) + groups.context (purpose)
        val created = gateway.createGroup(
            name = "  Launch War Room  ",
            members = listOf("default", "coder", "CODER"),
            context = "Coordinate the v0.6 release",
            roomId = "room-launch-1",
            memberDisplayNames = mapOf("default" to "Hermes", "coder" to "Coder"),
        )
        assertEquals("room-launch-1", created.id)
        assertEquals("Launch War Room", created.name)
        assertEquals(listOf("default", "coder"), created.memberIds)
        assertEquals(listOf("Hermes", "Coder"), created.memberNames)
        assertEquals("1", created.authorityEpoch)
        assertEquals(0L, created.latestSeq)

        assertEquals(listOf("groups.create", "groups.context"), receivedRpcs.map { it.first })
        val createParams = receivedRpcs[0].second
        assertEquals(setOf("room_id", "name", "members"), createParams.keys)
        assertEquals("room-launch-1", createParams["room_id"]?.jsonPrimitive?.content)
        assertEquals("Launch War Room", createParams["name"]?.jsonPrimitive?.content)
        assertFalse("groups.create must never send unknown 'context' field", createParams.containsKey("context"))

        val membersArr = createParams["members"]!!.jsonArray
        assertEquals(2, membersArr.size)
        val m0 = membersArr[0].jsonObject
        assertEquals(setOf("member_id", "profile", "handle", "display_name", "target"), m0.keys)
        assertEquals("default", m0["member_id"]?.jsonPrimitive?.content)
        assertEquals("default", m0["profile"]?.jsonPrimitive?.content)
        assertEquals("default", m0["handle"]?.jsonPrimitive?.content)
        assertEquals("Hermes", m0["display_name"]?.jsonPrimitive?.content)
        assertEquals("local", m0["target"]?.jsonObject?.get("kind")?.jsonPrimitive?.content)
        assertEquals("default", m0["target"]?.jsonObject?.get("profile")?.jsonPrimitive?.content)

        val m1 = membersArr[1].jsonObject
        assertEquals("coder", m1["member_id"]?.jsonPrimitive?.content)
        assertEquals("coder", m1["profile"]?.jsonPrimitive?.content)
        assertEquals("coder", m1["handle"]?.jsonPrimitive?.content)
        assertEquals("Coder", m1["display_name"]?.jsonPrimitive?.content)
        assertEquals("local", m1["target"]?.jsonObject?.get("kind")?.jsonPrimitive?.content)
        assertEquals("coder", m1["target"]?.jsonObject?.get("profile")?.jsonPrimitive?.content)

        val contextParams = receivedRpcs[1].second
        assertEquals("room-launch-1", contextParams["room_id"]?.jsonPrimitive?.content)
        assertTrue(contextParams["event_id"]?.jsonPrimitive?.content.orEmpty().isNotBlank())
        assertEquals("Coordinate the v0.6 release", contextParams["purpose"]?.jsonPrimitive?.content)
        assertEquals("", contextParams["notes"]?.jsonPrimitive?.content)

        // Multi-line context -> routed to notes with empty purpose
        receivedRpcs.clear()
        gateway.createGroup(
            name = "Release Notes",
            members = listOf("default", "qa"),
            context = "Line 1\nLine 2",
            roomId = "room-launch-2",
        )
        assertEquals(listOf("groups.create", "groups.context"), receivedRpcs.map { it.first })
        val notesContextParams = receivedRpcs[1].second
        assertEquals("", notesContextParams["purpose"]?.jsonPrimitive?.content)
        assertEquals("Line 1\nLine 2", notesContextParams["notes"]?.jsonPrimitive?.content)

        // groups.rename includes required event_id
        receivedRpcs.clear()
        gateway.renameGroup(roomId = "room-launch-1", name = "Renamed Room", eventId = "ev-ren-1")
        val renameParams = receivedRpcs.last { it.first == "groups.rename" }.second
        assertEquals("room-launch-1", renameParams["room_id"]?.jsonPrimitive?.content)
        assertEquals("ev-ren-1", renameParams["event_id"]?.jsonPrimitive?.content)
        assertEquals("Renamed Room", renameParams["name"]?.jsonPrimitive?.content)

        // groups.members.update fetches revision, preserves existing member identity, and adds new local member object
        receivedRpcs.clear()
        gateway.updateGroupMembers(
            roomId = "room-launch-1",
            members = listOf("default", "qa"),
            eventId = "ev-upd-1",
        )
        val updateParams = receivedRpcs.last { it.first == "groups.members.update" }.second
        assertEquals("room-launch-1", updateParams["room_id"]?.jsonPrimitive?.content)
        assertEquals("ev-upd-1", updateParams["event_id"]?.jsonPrimitive?.content)
        assertEquals(3L, updateParams["expected_revision"]?.jsonPrimitive?.long)
        val updatedMembers = updateParams["members"]!!.jsonArray
        assertEquals(2, updatedMembers.size)
        // Existing 'default' member preserves its exact handle ('hermes') from groups.state
        assertEquals("hermes", updatedMembers[0].jsonObject["handle"]?.jsonPrimitive?.content)
        // Newly added 'qa' member is encoded as a canonical local RoomMemberInput object
        assertEquals("qa", updatedMembers[1].jsonObject["member_id"]?.jsonPrimitive?.content)
        assertEquals("qa", updatedMembers[1].jsonObject["profile"]?.jsonPrimitive?.content)
        assertEquals("qa", updatedMembers[1].jsonObject["handle"]?.jsonPrimitive?.content)
        assertEquals("local", updatedMembers[1].jsonObject["target"]?.jsonObject?.get("kind")?.jsonPrimitive?.content)

        gateway.disconnect()
        gateway.close()
    }

    @Test
    fun `httpClient matches Hermes cron, kanban, audio speak, and file-upload schemas`() = runTest {
        val captured = mutableListOf<Triple<String, String, JsonObject?>>()
        val engine = MockEngine { request ->
            val headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            val bodyObj = (request.body as? io.ktor.http.content.TextContent)
                ?.text
                ?.takeIf { it.isNotBlank() }
                ?.let { runCatching { HermesJson.parseToJsonElement(it) as? JsonObject }.getOrNull() }
            captured += Triple(request.method.value, request.url.encodedPathAndQuery, bodyObj)
            when (request.url.encodedPath) {
                "/api/audio/speak" -> respond("""{"data_url":"data:audio/mpeg;base64,QQ==","mime_type":"audio/mpeg"}""", HttpStatusCode.OK, headers)
                "/api/chat/file-upload" -> respond(
                    """{"ok":true,"path":"/home/u/.hermes/uploads/web-1-a.pdf","size":12,"staged_upload":{"install_id":"inst-1","path":"/home/u/.hermes/uploads/web-1-a.pdf","profile_home":"/home/u/.hermes"}}""",
                    HttpStatusCode.OK,
                    headers,
                )
                "/api/cron/jobs" -> respond("""{"id":"job-1","name":"Brief","schedule":"0 8 * * *","prompt":"hi"}""", HttpStatusCode.OK, headers)
                "/api/cron/jobs/job-1" -> respond("""{"ok":true}""", HttpStatusCode.OK, headers)
                "/api/cron/jobs/job-1/trigger" -> respond("""{"ok":true}""", HttpStatusCode.OK, headers)
                "/api/plugins/kanban/tasks" -> respond("""{"task":{"id":"K-1","title":"Ship","status":"triage","priority":2}}""", HttpStatusCode.OK, headers)
                "/api/plugins/kanban/tasks/K-1" -> respond("""{"ok":true}""", HttpStatusCode.OK, headers)
                else -> respond("""{"ok":true}""", HttpStatusCode.OK, headers)
            }
        }

        val http = HermesHttpClient(engine)

        // /api/audio/speak passes profile via query param, body only has text
        http.synthesizeSpeechFallback("https://h:9120", "Hello", profile = "coder", bearerToken = "tok")
        val speakReq = captured.last()
        assertEquals("/api/audio/speak?profile=coder", speakReq.second)
        assertEquals("Hello", speakReq.third?.get("text")?.jsonPrimitive?.content)
        assertFalse(speakReq.third?.containsKey("profile") == true)

        // /api/chat/file-upload decodes StagedFileUpload JSON object without failing
        val upload = http.uploadChatFile("https://h:9120", "a.pdf", "application/pdf", byteArrayOf(1, 2), "coder", "tok")
        assertTrue(upload.ok)
        assertTrue(upload.stagedUpload is JsonObject)

        // /api/cron/jobs create passes ?profile=... and paused=false (no body profile/enabled)
        http.createRoutine("https://h:9120", "Brief", "0 8 * * *", "Summarize", profile = "librarian", bearerToken = "tok")
        val createJobReq = captured.last()
        assertEquals("/api/cron/jobs?profile=librarian", createJobReq.second)
        assertEquals("false", createJobReq.third?.get("paused")?.jsonPrimitive?.content)
        assertFalse(createJobReq.third?.containsKey("profile") == true)
        assertFalse(createJobReq.third?.containsKey("enabled") == true)

        // /api/cron/jobs/{id} update wraps fields in {"updates": {...}}
        http.updateRoutine("https://h:9120", "job-1", name = "New Brief", schedule = "0 9 * * *", bearerToken = "tok", profile = "librarian")
        val updateJobReq = captured.last()
        assertEquals("PUT", updateJobReq.first)
        assertEquals("/api/cron/jobs/job-1?profile=librarian", updateJobReq.second)
        val updatesObj = updateJobReq.third?.get("updates")?.jsonObject
        assertNotNull(updatesObj)
        assertEquals("New Brief", updatesObj?.get("name")?.jsonPrimitive?.content)

        // /api/cron/jobs/{id}/trigger uses Hermes /trigger endpoint
        http.runRoutineNow("https://h:9120", "job-1", bearerToken = "tok", profile = "librarian")
        val triggerReq = captured.last()
        assertEquals("POST", triggerReq.first)
        assertEquals("/api/cron/jobs/job-1/trigger?profile=librarian", triggerReq.second)

        // Kanban tasks send integer priority and body (and triage=true when TRIAGE)
        http.createKanbanTask("https://h:9120", "doomie", "Ship", description = "Details", stage = KanbanStage.TRIAGE, priority = "high", bearerToken = "tok")
        val createTaskReq = captured.last()
        assertEquals("2", createTaskReq.third?.get("priority")?.jsonPrimitive?.content)
        assertEquals("true", createTaskReq.third?.get("triage")?.jsonPrimitive?.content)
        assertEquals("Details", createTaskReq.third?.get("body")?.jsonPrimitive?.content)
        assertFalse(createTaskReq.third?.containsKey("description") == true)

        http.updateKanbanTask("https://h:9120", "K-1", "doomie", stage = KanbanStage.READY, priority = "urgent", bearerToken = "tok")
        val updateTaskReq = captured.last()
        assertEquals("3", updateTaskReq.third?.get("priority")?.jsonPrimitive?.content)
        assertEquals("ready", updateTaskReq.third?.get("status")?.jsonPrimitive?.content)

        // PendingDeviceRequestDto decodes connector v2 operation/arguments/lease fields
        val claimed = HermesJson.decodeFromString<PendingDeviceRequestDto>(
            """{"id":"dr-9","operation":"calendar.events","arguments":{"days":7},"lease":"lease-32-chars"}""",
        )
        assertEquals("dr-9", claimed.requestId)
        assertEquals("calendar.events", claimed.toolName)
        assertEquals("7", claimed.params["days"]?.jsonPrimitive?.content)
        assertEquals("lease-32-chars", claimed.lease)

        http.close()
    }

    @Test
    fun `parses canonical clarify_request flat payload, batch clarify with qid and choices, settled events, and resume prompts`() {
        // 1. Canonical PendingControls `clarify.request` event (flat single-question payload)
        val flatClarifyFrame = """
            {
              "jsonrpc": "2.0",
              "method": "event",
              "params": {
                "type": "clarify.request",
                "session_id": "local-sess-1",
                "seq": 42,
                "execution_generation": 3,
                "payload": {
                  "kind": "clarify",
                  "prompt_id": "clr-flat-9",
                  "execution_generation": 3,
                  "question": "Which target should I deploy to?",
                  "choices": ["Staging", "Production"],
                  "multi_select": false,
                  "timeout_s": 60
                }
              }
            }
        """.trimIndent()
        val flatEvt = HermesEventParser.parseFrame(flatClarifyFrame) as HermesGatewayEvent.ClarifyRequested
        assertEquals("clr-flat-9", flatEvt.request.requestId)
        assertEquals(null, flatEvt.request.rpcId)
        assertEquals("local-sess-1", flatEvt.request.sessionId)
        assertEquals(1, flatEvt.request.questions.size)
        val flatQ = flatEvt.request.questions[0]
        assertEquals("clr-flat-9", flatQ.id)
        assertEquals("Which target should I deploy to?", flatQ.prompt)
        assertEquals(ClarifyQuestionKind.SINGLE_CHOICE, flatQ.kind)
        assertEquals(listOf("Staging", "Production"), flatQ.options.map { it.label })

        // 2. Canonical batch `clarify` server->client request with qid, choices, multi_select, and replayed answers
        val batchClarifyFrame = """
            {
              "jsonrpc": "2.0",
              "id": "srq-batch-77",
              "method": "clarify",
              "params": {
                "session_id": "local-sess-1",
                "questions": [
                  {"qid": "env", "question": "Environment?", "choices": ["Dev", "Prod"], "multi_select": false},
                  {"qid": "flags", "question": "Enable modules?", "choices": ["Auth", "Metrics", "Cache"], "multi_select": true},
                  {"qid": "notes", "question": "Extra notes?"}
                ],
                "answers": {"env": "Prod"}
              }
            }
        """.trimIndent()
        val batchEvt = HermesEventParser.parseFrame(batchClarifyFrame) as HermesGatewayEvent.ClarifyRequested
        assertEquals("srq-batch-77", batchEvt.request.requestId)
        assertEquals("srq-batch-77", batchEvt.request.rpcId)
        assertEquals(3, batchEvt.request.questions.size)
        assertEquals("env", batchEvt.request.questions[0].id)
        assertEquals(ClarifyQuestionKind.SINGLE_CHOICE, batchEvt.request.questions[0].kind)
        assertEquals(listOf("Dev", "Prod"), batchEvt.request.questions[0].options.map { it.label })
        assertEquals("Prod", batchEvt.request.questions[0].lockedAnswer)
        assertEquals("flags", batchEvt.request.questions[1].id)
        assertEquals(ClarifyQuestionKind.MULTI_CHOICE, batchEvt.request.questions[1].kind)
        assertEquals(listOf("Auth", "Metrics", "Cache"), batchEvt.request.questions[1].options.map { it.label })
        assertEquals("notes", batchEvt.request.questions[2].id)
        assertEquals(ClarifyQuestionKind.FREE_TEXT, batchEvt.request.questions[2].kind)

        // 3. `clarify.settled`, `approval.settled`, and `request.cancel` (with `id`) all map to RequestCancelled
        val clarifySettled = HermesEventParser.parseFrame(
            """{"jsonrpc":"2.0","method":"event","params":{"type":"clarify.settled","session_id":"local-sess-1","seq":43,"payload":{"prompt_id":"clr-flat-9","execution_generation":3}}}""",
        ) as HermesGatewayEvent.RequestCancelled
        assertEquals("clr-flat-9", clarifySettled.requestId)
        assertEquals("local-sess-1", clarifySettled.sessionId)

        val requestCancelById = HermesEventParser.parseFrame(
            """{"jsonrpc":"2.0","method":"event","params":{"type":"request.cancel","session_id":"local-sess-1","seq":44,"payload":{"id":"srq-batch-77","method":"clarify","reason":"timeout"}}}""",
        ) as HermesGatewayEvent.RequestCancelled
        assertEquals("srq-batch-77", requestCancelById.requestId)

        // 4. `session.resume` hydrates active PendingControls from `prompts` as well as `open_requests`
        val resumeObj = HermesJson.parseToJsonElement(
            """
            {
              "session_id": "local-sess-1",
              "execution_generation": 3,
              "last_sequence": 42,
              "prompts": [
                {"kind": "clarify", "prompt_id": "clr-prompt-1", "execution_generation": 3, "question": "Proceed?", "choices": ["Yes", "No"], "multi_select": false},
                {"kind": "approval", "prompt_id": "apr-prompt-1", "execution_generation": 3, "command": "ls", "choices": ["once", "deny"]}
              ],
              "open_requests": [
                {"id": "srq-open-1", "method": "clarify", "params": {"session_id": "local-sess-1", "questions": [{"qid": "q1", "question": "Color?", "choices": ["Blue", "Red"]}]}}
              ]
            }
            """.trimIndent(),
        ).jsonObject
        val resumed = HermesEventParser.parseSessionResume(resumeObj)
        assertEquals(2, resumed.openClarifies.size)
        assertEquals("srq-open-1", resumed.openClarifies[0].requestId)
        assertEquals("srq-open-1", resumed.openClarifies[0].rpcId)
        assertEquals(listOf("Blue", "Red"), resumed.openClarifies[0].questions[0].options.map { it.label })
        assertEquals("clr-prompt-1", resumed.openClarifies[1].requestId)
        assertEquals(null, resumed.openClarifies[1].rpcId)
        assertEquals(listOf("Yes", "No"), resumed.openClarifies[1].questions[0].options.map { it.label })
        assertEquals(1, resumed.openApprovals.size)
        assertEquals("apr-prompt-1", resumed.openApprovals[0].requestId)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `submitPrompt advertises clarify_batch and respondClarify handles both canonical clarify_respond and batch srq replies`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val receivedRpcs = mutableListOf<Pair<String, JsonObject>>()
        val rawOutbound = mutableListOf<JsonObject>()
        var socket: FakeRpcWebSocketSession? = null
        val mockEngine = MockEngine { request ->
            val headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            when (request.url.encodedPath) {
                "/api/health" -> respond("""{"ok":true,"version":"1.0.2"}""", HttpStatusCode.OK, headers)
                "/api/webapp/socket-ticket" -> respond("""{"tickets":{"gateway":"tk-clr"}}""", HttpStatusCode.OK, headers)
                else -> respond("{}", HttpStatusCode.NotFound, headers)
            }
        }
        val gateway = HermesGatewayClient(
            httpClient = HermesHttpClient(engine = mockEngine),
            autoReconnect = false,
            ioDispatcher = dispatcher,
            socketOpener = {
                FakeRpcWebSocketSession(
                    dispatcher = dispatcher,
                    initialFrames = listOf(
                        """{"jsonrpc":"2.0","method":"gateway.ready","params":{"version":"1.0.2","replay_epoch":"ep-clr"}}""",
                    ),
                    onOutboundRpc = { _, method, params ->
                        val p = params ?: JsonObject(emptyMap())
                        receivedRpcs += method to p
                        buildJsonObject { put("ok", true) }
                    },
                    onOutboundFrame = { obj -> rawOutbound += obj },
                ).also { socket = it }
            },
        )

        assertTrue(gateway.connect("https://h:9120", "tok").isSuccess)
        receivedRpcs.clear()

        // 1. prompt.submit sends clarify_batch = true
        gateway.submitPrompt(sessionId = "local-s1", profile = "coder", text = "Help me deploy")
        val submitParams = receivedRpcs.last { it.first == "prompt.submit" }.second
        assertEquals("true", submitParams["clarify_batch"]?.jsonPrimitive?.content)

        // 2. Incoming clarify.request event records execution_generation=5 for prompt_id="clr-55"
        socket!!.pushIncoming(
            """{"jsonrpc":"2.0","method":"event","params":{"type":"clarify.request","session_id":"local-s1","seq":10,"execution_generation":5,"payload":{"kind":"clarify","prompt_id":"clr-55","execution_generation":5,"question":"Region?","choices":["US","EU"],"multi_select":false}}}""",
        )
        runCurrent()

        // Answering clarify.request (rpcId == null) sends canonical clarify.respond with session_id, execution_generation, prompt_id, answer
        gateway.respondClarify(
            requestId = "clr-55",
            answers = mapOf("clr-55" to "EU"),
            rpcId = null,
            sessionId = "local-s1",
            profile = "coder",
        )
        val clarifyRespParams = receivedRpcs.last { it.first == "clarify.respond" }.second
        assertEquals("local-s1", clarifyRespParams["session_id"]?.jsonPrimitive?.content)
        assertEquals(5L, clarifyRespParams["execution_generation"]?.jsonPrimitive?.long)
        assertEquals("clr-55", clarifyRespParams["prompt_id"]?.jsonPrimitive?.content)
        assertEquals("EU", clarifyRespParams["answer"]?.jsonPrimitive?.content)
        assertEquals("coder", clarifyRespParams["profile"]?.jsonPrimitive?.content)

        // 3. Answering batch clarify server-request (rpcId != null) sends JsonRpcClientReply with answers + outcome="submitted"
        rawOutbound.clear()
        gateway.respondClarify(
            requestId = "srq-batch-9",
            answers = mapOf("env" to "Prod", "flags" to "Auth, Metrics"),
            rpcId = "srq-batch-9",
        )
        runCurrent()
        val clientReply = rawOutbound.last { it["id"]?.jsonPrimitive?.content == "srq-batch-9" }
        val replyResult = clientReply["result"]!!.jsonObject
        assertEquals("submitted", replyResult["outcome"]?.jsonPrimitive?.content)
        assertEquals("Prod", replyResult["answers"]?.jsonObject?.get("env")?.jsonPrimitive?.content)
        assertEquals("Auth, Metrics", replyResult["answers"]?.jsonObject?.get("flags")?.jsonPrimitive?.content)

        gateway.disconnect()
        gateway.close()
    }

    @Test
    fun `GroupRoomEventDto decodes Hermes object actor, member replies, user messages, and passed turns`() {
        val memberRaw = """
            {
              "seq": 3,
              "event_id": "dmessage:abc123",
              "kind": "message.member",
              "actor": {"display_name": "Chief of Staff", "id": "default", "kind": "member", "profile": "default"},
              "payload": {"member_id": "default", "text": "Hello Daniel! Ready to coordinate."},
              "created_at": 1797139954.17
            }
        """.trimIndent()
        val memberEv = HermesJson.decodeFromString<GroupRoomEventDto>(memberRaw).toDomain()
        assertEquals(3L, memberEv.seq)
        assertEquals("message.member", memberEv.kind)
        assertEquals("default", memberEv.actor)
        assertEquals("member", memberEv.actorKind)
        assertEquals("Chief of Staff", memberEv.actorDisplayName)
        assertEquals("Hello Daniel! Ready to coordinate.", memberEv.text)
        assertFalse(memberEv.passed)

        val userRaw = """
            {
              "seq": 2,
              "event_id": "user:xyz",
              "kind": "message.user",
              "actor": {"id": "desktop", "kind": "user"},
              "payload": {"text": "Hello agents!"},
              "created_at": 1797139949.61
            }
        """.trimIndent()
        val userEv = HermesJson.decodeFromString<GroupRoomEventDto>(userRaw).toDomain()
        assertEquals("desktop", userEv.actor)
        assertEquals("user", userEv.actorKind)
        assertEquals("Hello agents!", userEv.text)

        val passedRaw = """
            {
              "seq": 13,
              "event_id": "dterminal:pass1",
              "kind": "turn.settled",
              "actor": {"id": "install:09f8ca7b", "kind": "gateway"},
              "payload": {"member_id": "builder", "passed": true},
              "created_at": 1797140325.0
            }
        """.trimIndent()
        val passedEv = HermesJson.decodeFromString<GroupRoomEventDto>(passedRaw).toDomain()
        assertEquals("turn.settled", passedEv.kind)
        assertEquals("builder", passedEv.actor)
        assertTrue(passedEv.passed)

        val boundedRaw = """
            {
              "seq": 14,
              "event_id": "activity:14",
              "kind": "room.activity",
              "actor": {"id": "install:09f8ca7b", "kind": "gateway"},
              "payload": {
                "status": "bounded",
                "reason_code": "bounded",
                "discussion_event_id": "user:xyz"
              },
              "created_at": 1797140330.0
            }
        """.trimIndent()
        val boundedEv = HermesJson.decodeFromString<GroupRoomEventDto>(boundedRaw).toDomain()
        assertEquals("room.activity", boundedEv.kind)
        assertEquals("user:xyz", boundedEv.discussionEventId)
        assertEquals("bounded", boundedEv.activityStatus)
        assertEquals("bounded", boundedEv.reasonCode)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `groups continue, retry, stop, and parseGroupState enforce canonical coordinates and generation coercion`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val receivedRpcs = mutableListOf<Pair<String, JsonObject>>()
        val mockEngine = MockEngine { request ->
            val headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            when (request.url.encodedPath) {
                "/api/health" -> respond("""{"ok":true,"version":"1.0.2"}""", HttpStatusCode.OK, headers)
                "/api/webapp/socket-ticket" -> respond("""{"tickets":{"gateway":"tk-grp-ctrl"}}""", HttpStatusCode.OK, headers)
                else -> respond("{}", HttpStatusCode.NotFound, headers)
            }
        }
        val gateway = HermesGatewayClient(
            httpClient = HermesHttpClient(engine = mockEngine),
            autoReconnect = false,
            ioDispatcher = dispatcher,
            socketOpener = {
                FakeRpcWebSocketSession(
                    dispatcher = dispatcher,
                    initialFrames = listOf(
                        """{"jsonrpc":"2.0","method":"gateway.ready","params":{"version":"1.0.2","replay_epoch":"ep-gc"}}""",
                    ),
                    onOutboundRpc = { _, method, params ->
                        val p = params ?: JsonObject(emptyMap())
                        receivedRpcs += method to p
                        when (method) {
                            "groups.state" -> HermesJson.parseToJsonElement(
                                """
                                {
                                  "room": {"room_id": "room-1", "revision": 5, "latest_seq": 22},
                                  "driver_status": {
                                    "running": true,
                                    "working": true,
                                    "blocked": true,
                                    "last_error": "Worker timed out",
                                    "max_continues": 3,
                                    "max_rounds": 4,
                                    "member_activity": [
                                      {"member_id": "coder", "status": "running", "tool": "terminal", "thread_id": "th-1", "round_index": 1}
                                    ],
                                    "pending_actions": [
                                      {"kind": "approval", "member_id": "coder", "task_id": "task-ap-1", "execution_generation": 2, "request_id": "apr-1", "session_id": "sess-ap"},
                                      {"kind": "retry", "member_id": "planner", "task_id": "task-77", "execution_generation": 3},
                                      {"kind": "retry", "member_id": "coder, planner", "task_id": "prepare:room-1"},
                                      {"kind": "prepare_stall", "member_id": "reviewer", "task_id": "prepare:room-1-alt", "execution_generation": 0}
                                    ]
                                  }
                                }
                                """.trimIndent(),
                            ).jsonObject
                            "groups.log" -> HermesJson.parseToJsonElement(
                                """
                                {
                                  "events": [
                                    {
                                      "seq": 22,
                                      "event_id": "act-22",
                                      "kind": "room.activity",
                                      "actor": {"kind": "gateway", "id": "gw-1"},
                                      "payload": {"status": "bounded", "reason_code": "bounded", "discussion_event_id": "user-ev-10"},
                                      "created_at": 1797140400.0
                                    }
                                  ],
                                  "cursor": 22,
                                  "has_more": false
                                }
                                """.trimIndent(),
                            ).jsonObject
                            else -> buildJsonObject { put("ok", true) }
                        }
                    },
                )
            },
        )

        assertTrue(gateway.connect("https://h:9120", "tok").isSuccess)
        receivedRpcs.clear()

        // 1. parseGroupState separates approvals from retries and coerces omitted/0 execution_generation to 1L
        val snapshot = gateway.getGroupStateSnapshot("room-1")
        assertTrue(snapshot.working)
        assertTrue(snapshot.blocked)
        assertTrue(snapshot.running)
        assertEquals("Worker timed out", snapshot.lastError)
        assertEquals(3, snapshot.maxContinues)
        assertEquals(4, snapshot.maxRounds)
        assertEquals(5L, snapshot.revision)
        assertEquals(22L, snapshot.latestSeq)
        assertEquals(1, snapshot.memberActivity.size)
        assertEquals("coder", snapshot.memberActivity[0].memberId)
        assertEquals("terminal", snapshot.memberActivity[0].tool)
        assertEquals(1, snapshot.pendingApprovals.size)
        assertEquals("apr-1", snapshot.pendingApprovals[0].requestId)
        assertEquals(3, snapshot.pendingRetries.size)
        assertEquals("planner", snapshot.pendingRetries[0].memberId)
        assertEquals("task-77", snapshot.pendingRetries[0].taskId)
        assertEquals(3L, snapshot.pendingRetries[0].executionGeneration)
        assertEquals("prepare:room-1", snapshot.pendingRetries[1].taskId)
        assertEquals("coder, planner", snapshot.pendingRetries[1].memberId)
        assertEquals(1L, snapshot.pendingRetries[1].executionGeneration)
        assertEquals("prepare:room-1-alt", snapshot.pendingRetries[2].taskId)
        assertEquals(1L, snapshot.pendingRetries[2].executionGeneration)

        val logEvents = gateway.getGroupLog("room-1")
        assertEquals(1, logEvents.size)
        assertEquals("user-ev-10", logEvents[0].discussionEventId)
        assertEquals("bounded", logEvents[0].activityStatus)
        assertEquals("bounded", logEvents[0].reasonCode)

        // 2. groups.continue rejects blank discussionEventId before sending RPC, sends room_id + discussion_event_id when valid
        receivedRpcs.clear()
        var continueRejected = false
        try {
            gateway.continueGroup("room-1", "   ")
        } catch (_: IllegalArgumentException) {
            continueRejected = true
        }
        assertTrue(continueRejected)
        assertTrue(receivedRpcs.none { it.first == "groups.continue" })

        gateway.continueGroup("room-1", "user-ev-10", profile = "default")
        val continueParams = receivedRpcs.last { it.first == "groups.continue" }.second
        assertEquals("room-1", continueParams["room_id"]?.jsonPrimitive?.content)
        assertEquals("user-ev-10", continueParams["discussion_event_id"]?.jsonPrimitive?.content)
        assertEquals("default", continueParams["profile"]?.jsonPrimitive?.content)

        // 3. groups.retry rejects blank memberId, blank taskId, or executionGeneration < 1L
        receivedRpcs.clear()
        var retryBlankMember = false
        try {
            gateway.retryGroup("room-1", "", "task-77", 1L)
        } catch (_: IllegalArgumentException) {
            retryBlankMember = true
        }
        assertTrue(retryBlankMember)

        var retryBlankTask = false
        try {
            gateway.retryGroup("room-1", "planner", "  ", 1L)
        } catch (_: IllegalArgumentException) {
            retryBlankTask = true
        }
        assertTrue(retryBlankTask)

        var retryZeroGen = false
        try {
            gateway.retryGroup("room-1", "planner", "task-77", 0L)
        } catch (_: IllegalArgumentException) {
            retryZeroGen = true
        }
        assertTrue(retryZeroGen)
        assertTrue(receivedRpcs.none { it.first == "groups.retry" })

        // Valid normal retry + prepare:<room_id> stall retry
        gateway.retryGroup("room-1", "planner", "task-77", 3L, profile = "coder")
        val retryParams = receivedRpcs.last { it.first == "groups.retry" }.second
        assertEquals("room-1", retryParams["room_id"]?.jsonPrimitive?.content)
        assertEquals("planner", retryParams["member_id"]?.jsonPrimitive?.content)
        assertEquals("task-77", retryParams["task_id"]?.jsonPrimitive?.content)
        assertEquals(3L, retryParams["execution_generation"]?.jsonPrimitive?.long)
        assertEquals("coder", retryParams["profile"]?.jsonPrimitive?.content)

        val stallAction = snapshot.pendingRetries[1]
        gateway.retryGroup("room-1", stallAction.memberId, stallAction.taskId, stallAction.executionGeneration)
        val stallRetryParams = receivedRpcs.last { it.first == "groups.retry" }.second
        assertEquals("prepare:room-1", stallRetryParams["task_id"]?.jsonPrimitive?.content)
        assertEquals(1L, stallRetryParams["execution_generation"]?.jsonPrimitive?.long)

        // 4. groups.stop sends room_id + cancel_id
        gateway.stopGroup("room-1", cancelId = "cancel-42", profile = "default")
        val stopParams = receivedRpcs.last { it.first == "groups.stop" }.second
        assertEquals("room-1", stopParams["room_id"]?.jsonPrimitive?.content)
        assertEquals("cancel-42", stopParams["cancel_id"]?.jsonPrimitive?.content)
        assertEquals("default", stopParams["profile"]?.jsonPrimitive?.content)

        gateway.disconnect()
        gateway.close()
    }

    @Test
    fun `parses tool_complete rich media, message_complete usage, resume image attachments, and ws invalidation events`() {
        // 1. tool.complete inline_diff & image_path
        val toolDone = HermesEventParser.parseFrame(
            """
            {
              "jsonrpc": "2.0",
              "method": "session.event",
              "params": {
                "session_id": "sess-rich",
                "seq": 50,
                "type": "tool.complete",
                "payload": {
                  "tool_id": "t-patch",
                  "summary": "Patched MainActivity.kt",
                  "duration_s": 0.42,
                  "inline_diff": "--- a/Main.kt\n+++ b/Main.kt\n@@ -1 +1 @@\n-old\n+new",
                  "image_path": "/tmp/hermes/preview.png"
                }
              }
            }
            """.trimIndent(),
        ) as HermesGatewayEvent.ToolComplete
        assertEquals("t-patch", toolDone.toolId)
        assertTrue(toolDone.inlineDiff?.contains("+new") == true)
        assertEquals("/tmp/hermes/preview.png", toolDone.imagePath)

        // 2. message.complete usage (input_tokens, output_tokens, cost_usd, duration_s / duration_seconds) & reasoning
        val msgDone = HermesEventParser.parseFrame(
            """
            {
              "jsonrpc": "2.0",
              "method": "session.event",
              "params": {
                "session_id": "sess-rich",
                "seq": 51,
                "type": "message.complete",
                "payload": {
                  "text": "Applied patch.",
                  "reasoning": "Verified diff lines",
                  "usage": {
                    "input_tokens": 1240,
                    "output_tokens": 310,
                    "cost_usd": 0.0045,
                    "duration_s": 2.35
                  }
                }
              }
            }
            """.trimIndent(),
        ) as HermesGatewayEvent.MessageComplete
        assertEquals("Applied patch.", msgDone.text)
        assertEquals("Verified diff lines", msgDone.reasoning)
        val usage = msgDone.usage
        assertNotNull(usage)
        assertEquals(1240, usage!!.inputTokens)
        assertEquals(310, usage.outputTokens)
        assertEquals(0.0045, usage.costUsd ?: 0.0, 0.00001)
        assertEquals(2.35, usage.durationSeconds ?: 0.0, 0.001)

        val msgDoneAlt = HermesEventParser.parseFrame(
            """
            {
              "jsonrpc": "2.0",
              "method": "session.event",
              "params": {
                "session_id": "sess-rich",
                "seq": 52,
                "type": "message.complete",
                "payload": {
                  "text": "Done",
                  "duration_seconds": 1.8,
                  "usage": {"input": 500, "output": 120, "cost_usd": 0.0012}
                }
              }
            }
            """.trimIndent(),
        ) as HermesGatewayEvent.MessageComplete
        assertEquals(500, msgDoneAlt.usage?.inputTokens)
        assertEquals(120, msgDoneAlt.usage?.outputTokens)
        assertEquals(1.8, msgDoneAlt.usage?.durationSeconds ?: 0.0, 0.001)

        // 3. session.resume image attachments across image_url, input_image, image, url, path, plus thinking preservation
        val resumeRaw = """
            {
              "session_id": "sess-mm",
              "messages": [
                {
                  "row_id": 10,
                  "role": "user",
                  "content": [
                    {"type": "text", "text": "Compare these"},
                    {"type": "image_url", "image_url": {"url": "https://cdn.example.com/a.jpg"}},
                    {"type": "input_image", "input_image": "/srv/uploads/b.webp"},
                    {"type": "image", "image": {"path": "/srv/uploads/c.png"}},
                    {"type": "image_url", "url": "https://cdn.example.com/d.png"}
                  ]
                },
                {
                  "row_id": 11,
                  "role": "assistant",
                  "content": [
                    {"type": "thinking", "thinking": "Comparing layouts"},
                    {"type": "text", "text": "Here is the comparison."}
                  ],
                  "image_path": "/srv/out/diff.png"
                }
              ]
            }
        """.trimIndent()
        val resumed = HermesEventParser.parseSessionResume(HermesJson.parseToJsonElement(resumeRaw).jsonObject)
        assertEquals(2, resumed.messages.size)
        val userMsg = resumed.messages[0]
        assertEquals("Compare these", userMsg.content)
        assertEquals(4, userMsg.attachments.size)
        assertEquals("https://cdn.example.com/a.jpg", userMsg.attachments[0].previewUri)
        assertEquals(null, userMsg.attachments[0].stagedServerPath)
        assertEquals("/srv/uploads/b.webp", userMsg.attachments[1].previewUri)
        assertEquals("/srv/uploads/b.webp", userMsg.attachments[1].stagedServerPath)
        assertEquals("/srv/uploads/c.png", userMsg.attachments[2].previewUri)
        assertEquals("https://cdn.example.com/d.png", userMsg.attachments[3].previewUri)

        val assistantMsg = resumed.messages[1]
        assertEquals("Here is the comparison.", assistantMsg.content)
        assertEquals("Comparing layouts", assistantMsg.reasoning)
        assertEquals(1, assistantMsg.attachments.size)
        assertEquals("/srv/out/diff.png", assistantMsg.attachments[0].previewUri)

        // 4. WS invalidation events: cron.changed, skills.changed, skin.changed (never Unknown)
        val cronChanged = HermesEventParser.parseFrame(
            """{"jsonrpc":"2.0","method":"cron.changed","params":{"profile":"default","broadcast_id":"c-1"}}""",
        ) as HermesGatewayEvent.CronChanged
        assertEquals("default", cronChanged.profile)
        assertEquals("c-1", cronChanged.broadcastId)

        val skillsChanged = HermesEventParser.parseFrame(
            """{"jsonrpc":"2.0","method":"skills.changed","params":{"profile":"coder","broadcast_id":"s-1"}}""",
        ) as HermesGatewayEvent.SkillsChanged
        assertEquals("coder", skillsChanged.profile)
        assertEquals("s-1", skillsChanged.broadcastId)

        val skinChanged = HermesEventParser.parseFrame(
            """{"jsonrpc":"2.0","method":"skin.changed","params":{"name":"tinta-paper","profile":"default"}}""",
        ) as HermesGatewayEvent.SkinChanged
        assertEquals("tinta-paper", skinChanged.name)
        assertEquals("default", skinChanged.profile)
    }

    private fun attemptWatermarks(): Boolean = true
}

private class FakeRpcWebSocketSession(
    dispatcher: TestDispatcher,
    initialFrames: List<String> = emptyList(),
    private val onOutboundRpc: (id: Long, method: String, params: JsonObject?) -> JsonObject,
    private val onOutboundFrame: ((JsonObject) -> Unit)? = null,
) : WebSocketSession {
    private val job = SupervisorJob()
    override val coroutineContext: CoroutineContext = dispatcher + job
    private val scope = CoroutineScope(coroutineContext)

    private val incomingChannel = Channel<Frame>(Channel.UNLIMITED)
    private val outgoingChannel = Channel<Frame>(Channel.UNLIMITED)

    override val incoming: ReceiveChannel<Frame> get() = incomingChannel
    override val outgoing: SendChannel<Frame> get() = outgoingChannel
    override val extensions: List<WebSocketExtension<*>> get() = emptyList()
    override var masking: Boolean = false
    override var maxFrameSize: Long = Long.MAX_VALUE

    init {
        initialFrames.forEach { incomingChannel.trySend(Frame.Text(it)) }
        scope.launch {
            for (frame in outgoingChannel) {
                if (frame is Frame.Text) {
                    val text = String(frame.data, Charsets.UTF_8)
                    runCatching { HermesJson.parseToJsonElement(text) as? JsonObject }.getOrNull()?.let {
                        onOutboundFrame?.invoke(it)
                    }
                    val env = runCatching { HermesJson.decodeFromString<JsonRpcEnvelope>(text) }.getOrNull()
                    val numId = (env?.id as? JsonPrimitive)?.content?.toLongOrNull()
                    val method = env?.method
                    if (numId != null && method != null) {
                        val res = onOutboundRpc(numId, method, env.params as? JsonObject)
                        val reply = buildJsonObject {
                            put("jsonrpc", "2.0")
                            put("id", numId)
                            put("result", res)
                        }
                        incomingChannel.trySend(Frame.Text(HermesJson.encodeToString(reply)))
                    }
                }
            }
        }
    }

    fun pushIncoming(rawJson: String) {
        incomingChannel.trySend(Frame.Text(rawJson))
    }

    fun simulateRemoteClose() {
        incomingChannel.close()
    }

    override suspend fun flush() = Unit

    @Deprecated("Use cancel() instead", ReplaceWith("cancel()"))
    override fun terminate() {
        incomingChannel.close()
        outgoingChannel.close()
        scope.cancel()
    }
}
