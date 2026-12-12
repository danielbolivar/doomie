package dev.hermes.android.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.hermes.android.TestFixtures
import dev.hermes.android.audio.AudioInputSource
import dev.hermes.android.audio.AudioOutputSink
import dev.hermes.android.audio.SpeakStreamSession
import dev.hermes.android.audio.TranscribeStreamSession
import dev.hermes.android.audio.VoicePhase
import dev.hermes.android.audio.VoiceStreamEngine
import dev.hermes.android.audio.VoiceStreamTransport
import dev.hermes.android.capabilities.CalendarEventRecord
import dev.hermes.android.capabilities.CapabilityPlatformAdapter
import dev.hermes.android.capabilities.DeviceConnectorClient
import dev.hermes.android.capabilities.ForegroundStateChecker
import dev.hermes.android.capabilities.PhoneCapabilitiesBridge
import dev.hermes.android.capabilities.RuntimePermissionChecker
import dev.hermes.android.core.database.HermesLocalCache
import dev.hermes.android.core.model.ApprovalChoice
import dev.hermes.android.core.model.AuthMode
import dev.hermes.android.core.model.AuthSession
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.model.PhoneCapabilityKind
import dev.hermes.android.core.model.SensitivePromptKind
import dev.hermes.android.core.protocol.DeviceRegistrationResponse
import dev.hermes.android.core.protocol.HermesGatewayClient
import dev.hermes.android.core.protocol.HermesHttpClient
import dev.hermes.android.core.protocol.HermesJson
import dev.hermes.android.core.protocol.PendingDeviceRequestDto
import dev.hermes.android.core.protocol.TranscribeBatchResponse
import dev.hermes.android.core.updater.GitHubReleaseUpdater
import dev.hermes.android.notifications.NotificationHandler
import dev.hermes.android.security.ConnectorKeyBundle
import dev.hermes.android.security.InMemoryTokenVault
import dev.hermes.android.security.PkceAuthManager
import dev.hermes.android.security.VaultTokenProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
class HermesRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var localCache: HermesLocalCache
    private val reposToClose = mutableListOf<HermesRepository>()
    private val serversToClose = mutableListOf<FakeGatewayServer>()

    @Before
    fun setUp() = runBlocking {
        context = RuntimeEnvironment.getApplication()
        localCache = HermesLocalCache(context)
        localCache.clearForServerSwitch()
        localCache.replacePinnedKeys(emptySet())
    }

    @After
    fun tearDown() = runBlocking {
        reposToClose.forEach { runCatching { it.close() } }
        reposToClose.clear()
        serversToClose.forEach { runCatching { it.close() } }
        serversToClose.clear()
        localCache.clearForServerSwitch()
        localCache.replacePinnedKeys(emptySet())
    }

    @Test
    fun `unpaired cold start hydrates empty state with zero demo rows`() = runBlocking {
        val prefs = createTempPreferencesStore()
        val vault = InMemoryTokenVault()
        val repo = createRepository(prefs = prefs, tokenVault = vault)

        awaitUntil { repo.state.value.isHydrated }
        // Allow init coroutine to settle
        delay(50)

        val state = repo.state.value
        assertTrue(state.isHydrated)
        assertTrue(state.agents.isEmpty())
        assertTrue(state.groups.isEmpty())
        assertTrue(state.projects.isEmpty())
        assertTrue(state.sessions.isEmpty())
        assertEquals("", state.settings.serverUrl)
        assertFalse(state.isOfflineBannerVisible)
        assertTrue(state.buildHomeItems().isEmpty())
    }

    @Test
    fun `paired hydration loads cached catalog and shows offline banner until connected`() = runBlocking {
        val closedPort = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { it.localPort }
        val offlineUrl = "http://127.0.0.1:$closedPort"

        val prefs = createTempPreferencesStore()
        prefs.saveServerConnection(offlineUrl, AuthMode.SESSION_TOKEN)
        prefs.saveLastUpdateCheckAt(1_765_500_000_000L)

        val vault = InMemoryTokenVault()
        vault.saveAuthSession(
            AuthSession(
                serverUrl = offlineUrl,
                mode = AuthMode.SESSION_TOKEN,
                accessToken = "cached-session-tok",
            ),
        )

        val cachedSession = TestFixtures.lowRiskApprovalSession()
        val sessionKey = TestFixtures.agentSessionKey("doomie")
        localCache.replaceCatalog(
            agents = TestFixtures.sampleAgents,
            groups = TestFixtures.sampleGroups,
            projects = TestFixtures.sampleProjects,
        )
        localCache.saveSession(sessionKey, cachedSession)
        localCache.setPinned(sessionKey, true)

        val repo = createRepository(
            prefs = prefs,
            tokenVault = vault,
            nowMillis = { 1_765_500_001_000L },
        )

        awaitUntil { repo.state.value.isHydrated }

        val state = repo.state.value
        assertTrue(state.isHydrated)
        assertEquals(offlineUrl, state.settings.serverUrl)
        assertEquals(TestFixtures.sampleAgents, state.agents)
        assertEquals(TestFixtures.sampleGroups, state.groups)
        assertEquals(TestFixtures.sampleProjects, state.projects)
        assertTrue(state.sessions.containsKey(sessionKey))
        assertTrue(state.settings.pinnedKeys.contains(sessionKey))
        assertTrue(state.isOfflineBannerVisible)
    }

    @Test
    fun `high-risk approval guardrail clamps ALWAYS and SESSION to ONCE`() = runBlocking {
        val server = startFakeGatewayServer()
        val repo = createRepository()

        repo.connectWithToken(server.baseUrl, "tok-approval")
        awaitUntil {
            repo.state.value.connectionState is ConnectionState.Connected &&
                repo.state.value.agents.isNotEmpty() &&
                repo.state.value.settings.serverUrl.isNotBlank()
        }

        repo.openAgentSession("coder")
        val coderKey = TestFixtures.agentSessionKey("coder")
        awaitUntil { repo.state.value.sessions[coderKey] != null }

        // 1. Bidirectional HIGH-risk approval request with rpcId: ALWAYS must clamp to ONCE
        server.sendWsText(
            """
            {
              "jsonrpc":"2.0",
              "id":"srq-high-always",
              "method":"approval",
              "params":{
                "request_id":"req-high-1",
                "session_id":"sess-coder",
                "tool_name":"terminal",
                "command":"rm -rf /var/tmp/hermes-build-cache",
                "risk":"high",
                "choices":["once","session","always","deny"]
              }
            }
            """.trimIndent(),
        )
        awaitUntil { repo.state.value.sessions[coderKey]?.pendingApproval?.requestId == "req-high-1" }

        repo.respondApproval(coderKey, ApprovalChoice.ALWAYS)
        awaitUntil {
            repo.state.value.sessions[coderKey]?.pendingApproval == null &&
                server.outboundWsFrames.any { it.contains("srq-high-always") }
        }

        val replyJson = server.outboundWsJson.first {
            (it["id"] as? JsonPrimitive)?.contentOrNull == "srq-high-always"
        }
        val decision = replyJson["result"]!!.jsonObject["decision"]!!.jsonPrimitive.content
        assertEquals("once", decision)
        assertEquals(true, replyJson["result"]!!.jsonObject["approved"]!!.jsonPrimitive.booleanOrNull)
        val summary1 = repo.state.value.sessions[coderKey]!!.messages.last().resolvedApprovalSummary.orEmpty()
        assertTrue(summary1.startsWith("Approved once:"))

        // 2. HIGH-risk approval via RPC fallback (rpcId = null): SESSION must also clamp to ONCE
        server.sendWsText(
            """
            {
              "jsonrpc":"2.0",
              "method":"session.event",
              "params":{
                "session_id":"sess-coder",
                "seq":11,
                "type":"approval.request",
                "payload":{
                  "request_id":"req-high-2",
                  "tool_name":"terminal",
                  "command":"dd if=/dev/zero of=/tmp/img",
                  "risk":"high",
                  "choices":["once","session","always","deny"]
                }
              }
            }
            """.trimIndent(),
        )
        awaitUntil { repo.state.value.sessions[coderKey]?.pendingApproval?.requestId == "req-high-2" }

        repo.respondApproval(coderKey, ApprovalChoice.SESSION)
        awaitUntil {
            repo.state.value.sessions[coderKey]?.pendingApproval == null &&
                server.outboundWsJson.any {
                    (it["method"] as? JsonPrimitive)?.contentOrNull == "approval.respond"
                }
        }

        val rpcCall = server.outboundWsJson.last {
            (it["method"] as? JsonPrimitive)?.contentOrNull == "approval.respond"
        }
        assertEquals("once", rpcCall["params"]!!.jsonObject["decision"]!!.jsonPrimitive.content)

        // 3. Contrast: LOW-risk approval allows ALWAYS
        repo.openAgentSession("doomie")
        val doomieKey = TestFixtures.agentSessionKey("doomie")
        awaitUntil { repo.state.value.sessions[doomieKey] != null }
        server.sendWsText(
            """
            {
              "jsonrpc":"2.0",
              "id":"srq-low-always",
              "method":"approval",
              "params":{
                "request_id":"req-low-1",
                "session_id":"sess-doomie",
                "tool_name":"terminal",
                "command":"git status --short",
                "risk":"low",
                "choices":["once","session","always","deny"]
              }
            }
            """.trimIndent(),
        )
        awaitUntil { repo.state.value.sessions[doomieKey]?.pendingApproval?.requestId == "req-low-1" }

        repo.respondApproval(doomieKey, ApprovalChoice.ALWAYS)
        awaitUntil {
            repo.state.value.sessions[doomieKey]?.pendingApproval == null &&
                server.outboundWsFrames.any { it.contains("srq-low-always") }
        }

        val lowReply = server.outboundWsJson.first {
            (it["id"] as? JsonPrimitive)?.contentOrNull == "srq-low-always"
        }
        assertEquals("always", lowReply["result"]!!.jsonObject["decision"]!!.jsonPrimitive.content)
    }

    @Test
    fun `sensitive prompt response clears state and never persists secret to localCache or messages`() = runBlocking {
        val server = startFakeGatewayServer()
        val repo = createRepository()

        repo.connectWithToken(server.baseUrl, "tok-sensitive")
        awaitUntil { repo.state.value.connectionState is ConnectionState.Connected }

        repo.openAgentSession("doomie")
        val doomieKey = TestFixtures.agentSessionKey("doomie")
        awaitUntil { repo.state.value.sessions[doomieKey] != null }

        server.sendWsText(
            """
            {
              "jsonrpc":"2.0",
              "id":"srq-sudo-1",
              "method":"sudo",
              "params":{
                "request_id":"sudo-1",
                "session_id":"sess-doomie",
                "title":"Administrator password",
                "prompt":"Enter sudo password"
              }
            }
            """.trimIndent(),
        )
        awaitUntil {
            repo.state.value.sessions[doomieKey]?.pendingSensitivePrompt?.requestId == "sudo-1"
        }
        assertEquals(
            SensitivePromptKind.SUDO,
            repo.state.value.sessions[doomieKey]?.pendingSensitivePrompt?.kind,
        )
        // Never persisted to Room even while pending
        assertNull(localCache.loadSnapshot().sessions[doomieKey]?.pendingSensitivePrompt)

        val secretValue = "ultra-secret-sudo-password-9988"
        repo.respondSensitivePrompt(
            sessionKey = doomieKey,
            requestId = "sudo-1",
            value = secretValue,
            cancelled = false,
        )

        awaitUntil {
            repo.state.value.sessions[doomieKey]?.pendingSensitivePrompt == null &&
                server.outboundWsFrames.any { it.contains("srq-sudo-1") }
        }
        delay(50)

        val sessionAfter = repo.state.value.sessions[doomieKey]!!
        assertNull(sessionAfter.pendingSensitivePrompt)
        assertFalse(sessionAfter.messages.any { it.text.contains(secretValue) })

        val cachedSnapshot = localCache.loadSnapshot()
        val cachedSession = cachedSnapshot.sessions[doomieKey]
        assertNull(cachedSession?.pendingSensitivePrompt)
        assertFalse(cachedSession?.messages.orEmpty().any { it.text.contains(secretValue) })

        val wsReply = server.outboundWsJson.first {
            (it["id"] as? JsonPrimitive)?.contentOrNull == "srq-sudo-1"
        }
        assertEquals(secretValue, wsReply["result"]!!.jsonObject["value"]!!.jsonPrimitive.content)
        assertEquals(false, wsReply["result"]!!.jsonObject["cancelled"]!!.jsonPrimitive.booleanOrNull)
    }

    @Test
    fun `clarify lock updates lockedAnswer in state and respondClarify clears pendingClarify`() = runBlocking {
        val server = startFakeGatewayServer()
        val repo = createRepository()

        repo.connectWithToken(server.baseUrl, "tok-clarify")
        awaitUntil { repo.state.value.connectionState is ConnectionState.Connected }

        repo.openAgentSession("doomie")
        val doomieKey = TestFixtures.agentSessionKey("doomie")
        awaitUntil { repo.state.value.sessions[doomieKey] != null }

        server.sendWsText(
            """
            {
              "jsonrpc":"2.0",
              "id":"srq-clr-1",
              "method":"clarify",
              "params":{
                "request_id":"clr-1",
                "session_id":"sess-doomie",
                "questions":[
                  {
                    "id":"q-env",
                    "prompt":"Which environment?",
                    "kind":"single_choice",
                    "options":[
                      {"id":"staging","label":"Staging"},
                      {"id":"prod","label":"Production"}
                    ]
                  },
                  {
                    "id":"q-notes",
                    "prompt":"Release notes?",
                    "kind":"free_text"
                  }
                ]
              }
            }
            """.trimIndent(),
        )
        awaitUntil { repo.state.value.sessions[doomieKey]?.pendingClarify?.requestId == "clr-1" }

        repo.lockClarifyAnswer(
            sessionKey = doomieKey,
            requestId = "clr-1",
            questionId = "q-env",
            answer = "staging",
        )

        val lockedQ = repo.state.value.sessions[doomieKey]!!
            .pendingClarify!!
            .questions
            .first { it.id == "q-env" }
        assertEquals("staging", lockedQ.lockedAnswer)

        awaitUntil {
            server.outboundWsJson.any {
                (it["method"] as? JsonPrimitive)?.contentOrNull == "clarify.lock"
            }
        }
        val lockRpc = server.outboundWsJson.first {
            (it["method"] as? JsonPrimitive)?.contentOrNull == "clarify.lock"
        }
        assertEquals("clr-1", lockRpc["params"]!!.jsonObject["request_id"]!!.jsonPrimitive.content)
        assertEquals("q-env", lockRpc["params"]!!.jsonObject["question_id"]!!.jsonPrimitive.content)
        assertEquals("staging", lockRpc["params"]!!.jsonObject["answer"]!!.jsonPrimitive.content)

        repo.respondClarify(
            sessionKey = doomieKey,
            requestId = "clr-1",
            answers = mapOf("q-env" to "staging", "q-notes" to "All checks green"),
        )

        awaitUntil {
            repo.state.value.sessions[doomieKey]?.pendingClarify == null &&
                server.outboundWsFrames.any { it.contains("srq-clr-1") }
        }

        val sessionAfter = repo.state.value.sessions[doomieKey]!!
        assertNull(sessionAfter.pendingClarify)
        assertEquals(BuddyMood.THINKING, sessionAfter.activeMood)
        val clarifyReply = server.outboundWsJson.first {
            (it["id"] as? JsonPrimitive)?.contentOrNull == "srq-clr-1"
        }
        val answersObj = clarifyReply["result"]!!.jsonObject["answers"]!!.jsonObject
        assertEquals("staging", answersObj["q-env"]!!.jsonPrimitive.content)
        assertEquals("All checks green", answersObj["q-notes"]!!.jsonPrimitive.content)
    }

    @Test
    fun `checkForUpdates enforces 12-hour throttle unless force is true`() = runBlocking {
        val initialCheckAt = 1_765_500_000_000L
        var fakeNow = initialCheckAt + 1_000L

        val prefs = createTempPreferencesStore()
        prefs.saveLastUpdateCheckAt(initialCheckAt)

        val repo = createRepository(
            prefs = prefs,
            nowMillis = { fakeNow },
        )

        awaitUntil {
            repo.state.value.isHydrated &&
                repo.state.value.settings.lastUpdateCheckAtMillis == initialCheckAt
        }

        // Elapsed = 1s (< 12h) and force = false -> skipped
        repo.checkForUpdates(force = false)
        delay(150)
        assertNull(repo.state.value.updateStatusMessage)
        assertEquals(initialCheckAt, prefs.settingsFlow.first().lastUpdateCheckAtMillis)

        // Advance >= 12 hours -> force = false executes check and updates timestamp
        fakeNow = initialCheckAt + HermesRepository.UPDATE_CHECK_THROTTLE_MS
        repo.checkForUpdates(force = false)
        awaitUntil(timeoutMs = 15_000L) {
            prefs.settingsFlow.first().lastUpdateCheckAtMillis == fakeNow &&
                repo.state.value.updateStatusMessage != null &&
                repo.state.value.updateStatusMessage != "Checking GitHub Releases..."
        }
        assertEquals(fakeNow, prefs.settingsFlow.first().lastUpdateCheckAtMillis)

        // Advance only 5 seconds (< 12h), force = true -> bypasses throttle
        fakeNow += 5_000L
        repo.checkForUpdates(force = true)
        awaitUntil(timeoutMs = 15_000L) {
            prefs.settingsFlow.first().lastUpdateCheckAtMillis == fakeNow
        }
        assertEquals(fakeNow, prefs.settingsFlow.first().lastUpdateCheckAtMillis)
    }

    @Test
    fun `handles streaming, tool, approval, clarify, sensitive, and cancel gateway events`() = runBlocking {
        val server = startFakeGatewayServer()
        val repo = createRepository()

        repo.connectWithToken(server.baseUrl, "tok-events")
        awaitUntil {
            repo.state.value.connectionState is ConnectionState.Connected &&
                repo.state.value.agents.isNotEmpty() &&
                repo.state.value.settings.serverUrl.isNotBlank()
        }

        repo.openAgentSession("doomie")
        val doomieKey = TestFixtures.agentSessionKey("doomie")
        awaitUntil { repo.state.value.sessions[doomieKey] != null }

        // 1. MessageStart
        server.sendWsText(
            """{"jsonrpc":"2.0","method":"session.event","params":{"session_id":"sess-doomie","seq":1,"type":"message.start","payload":{}}}""",
        )
        awaitUntil { repo.state.value.sessions[doomieKey]?.isStreaming == true }
        assertEquals(BuddyMood.THINKING, repo.state.value.sessions[doomieKey]!!.activeMood)

        // 2. ReasoningDelta
        server.sendWsText(
            """{"jsonrpc":"2.0","method":"session.event","params":{"session_id":"sess-doomie","seq":2,"type":"reasoning.delta","payload":{"delta":"Inspecting repo"}}}""",
        )
        awaitUntil {
            repo.state.value.sessions[doomieKey]?.activeThinkingText == "Inspecting repo"
        }

        // 3. ToolStart
        server.sendWsText(
            """{"jsonrpc":"2.0","method":"tool.start","params":{"session_id":"sess-doomie","seq":3,"tool_id":"t-1","name":"grep","preview":"HermesRepository"}}""",
        )
        awaitUntil {
            repo.state.value.sessions[doomieKey]?.activeMood == BuddyMood.USING_TOOL
        }
        val withRunningTool = repo.state.value.sessions[doomieKey]!!
        assertEquals("grep: HermesRepository", withRunningTool.activeToolLabel)
        assertTrue(withRunningTool.messages.last().toolSteps.any { it.id == "t-1" && it.isRunning })

        // 4. ToolComplete
        server.sendWsText(
            """{"jsonrpc":"2.0","method":"tool.complete","params":{"session_id":"sess-doomie","seq":4,"tool_id":"t-1","summary":"12 matches","duration_s":0.35}}""",
        )
        awaitUntil {
            val step = repo.state.value.sessions[doomieKey]?.messages?.lastOrNull()?.toolSteps?.firstOrNull { it.id == "t-1" }
            step != null && !step.isRunning
        }
        val completedStep = repo.state.value.sessions[doomieKey]!!.messages.last().toolSteps.first { it.id == "t-1" }
        assertEquals("12 matches", completedStep.summary)
        assertEquals(0.35, completedStep.durationSeconds ?: 0.0, 0.001)
        assertNull(repo.state.value.sessions[doomieKey]!!.activeToolLabel)

        // 5. MessageDelta
        server.sendWsText(
            """{"jsonrpc":"2.0","method":"session.event","params":{"session_id":"sess-doomie","seq":5,"type":"message.delta","payload":{"delta":"Found 12 matches."}}}""",
        )
        awaitUntil {
            repo.state.value.sessions[doomieKey]?.messages?.lastOrNull()?.text == "Found 12 matches."
        }
        assertEquals(BuddyMood.SPEAKING, repo.state.value.sessions[doomieKey]!!.activeMood)

        // 6. MessageComplete
        server.sendWsText(
            """{"jsonrpc":"2.0","method":"session.event","params":{"session_id":"sess-doomie","seq":6,"type":"message.complete","payload":{"text":"Found 12 matches in HermesRepository."}}}""",
        )
        awaitUntil { repo.state.value.sessions[doomieKey]?.isStreaming == false }
        val completedSession = repo.state.value.sessions[doomieKey]!!
        assertEquals(BuddyMood.HAPPY, completedSession.activeMood)
        assertEquals("", completedSession.activeThinkingText)
        val finalizedMsg = completedSession.messages.last()
        assertFalse(finalizedMsg.isStreaming)
        assertEquals("Found 12 matches in HermesRepository.", finalizedMsg.text)
        assertEquals("Inspecting repo", finalizedMsg.thinkingText)

        // 7. ApprovalRequested + RequestCancelled
        server.sendWsText(
            """{"jsonrpc":"2.0","id":"srq-ev-ap","method":"approval","params":{"request_id":"ev-ap-1","session_id":"sess-doomie","tool_name":"terminal","command":"ls -la","risk":"low"}}""",
        )
        awaitUntil { repo.state.value.sessions[doomieKey]?.pendingApproval?.requestId == "ev-ap-1" }
        assertEquals(BuddyMood.WAITING_APPROVAL, repo.state.value.sessions[doomieKey]!!.activeMood)
        assertTrue(repo.state.value.agents.first { it.id == "doomie" }.hasPendingApproval)

        server.sendWsText(
            """{"jsonrpc":"2.0","method":"session.event","params":{"session_id":"sess-doomie","seq":7,"type":"request.cancel","payload":{"request_id":"ev-ap-1"}}}""",
        )
        awaitUntil { repo.state.value.sessions[doomieKey]?.pendingApproval == null }
        assertEquals(BuddyMood.IDLE, repo.state.value.sessions[doomieKey]!!.activeMood)
        assertFalse(repo.state.value.agents.first { it.id == "doomie" }.hasPendingApproval)

        // 8. ClarifyRequested + RequestCancelled
        server.sendWsText(
            """{"jsonrpc":"2.0","id":"srq-ev-clr","method":"clarify","params":{"request_id":"ev-clr-1","session_id":"sess-doomie","questions":[{"id":"q1","prompt":"Continue?"}]}}""",
        )
        awaitUntil { repo.state.value.sessions[doomieKey]?.pendingClarify?.requestId == "ev-clr-1" }

        server.sendWsText(
            """{"jsonrpc":"2.0","method":"session.event","params":{"session_id":"sess-doomie","seq":8,"type":"request.cancel","payload":{"request_id":"ev-clr-1"}}}""",
        )
        awaitUntil { repo.state.value.sessions[doomieKey]?.pendingClarify == null }

        // 9. SensitivePromptRequested + RequestCancelled
        server.sendWsText(
            """{"jsonrpc":"2.0","id":"srq-ev-sec","method":"secret","params":{"request_id":"ev-sec-1","session_id":"sess-doomie","prompt":"Enter API key"}}""",
        )
        awaitUntil { repo.state.value.sessions[doomieKey]?.pendingSensitivePrompt?.requestId == "ev-sec-1" }

        server.sendWsText(
            """{"jsonrpc":"2.0","method":"session.event","params":{"session_id":"sess-doomie","seq":9,"type":"request.cancel","payload":{"request_id":"ev-sec-1"}}}""",
        )
        awaitUntil { repo.state.value.sessions[doomieKey]?.pendingSensitivePrompt == null }
        assertEquals(BuddyMood.IDLE, repo.state.value.sessions[doomieKey]!!.activeMood)
    }

    @Test
    fun `togglePin, setDefaultTalkAgent, and setCapabilityEnabled persist and sync`() = runBlocking {
        val closedPort = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { it.localPort }
        val localUrl = "http://127.0.0.1:$closedPort"

        val prefs = createTempPreferencesStore()
        prefs.saveServerConnection(localUrl, AuthMode.SESSION_TOKEN)
        prefs.saveLastUpdateCheckAt(1_765_500_000_000L)

        val vault = InMemoryTokenVault()
        vault.saveAuthSession(
            AuthSession(
                serverUrl = localUrl,
                mode = AuthMode.SESSION_TOKEN,
                accessToken = "tok-settings",
            ),
        )
        vault.saveConnectorKeys(
            ConnectorKeyBundle(
                installKey = "ik-1",
                installId = "inst-1",
                previewKeyBase64 = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
                deviceId = "dev-test-1",
                deviceToken = "dt-test-1",
            ),
        )
        localCache.replaceCatalog(
            agents = TestFixtures.sampleAgents,
            groups = TestFixtures.sampleGroups,
            projects = TestFixtures.sampleProjects,
        )

        val fakeConnector = RecordingDeviceConnectorClient()
        val repo = createRepository(
            prefs = prefs,
            tokenVault = vault,
            connectorClient = fakeConnector,
            nowMillis = { 1_765_500_001_000L },
        )

        awaitUntil {
            repo.state.value.isHydrated && repo.state.value.agents.isNotEmpty()
        }

        // 1. Pin & unpin
        val sparkKey = TestFixtures.agentSessionKey("spark")
        repo.togglePin(sparkKey)
        awaitUntil {
            sparkKey in repo.state.value.settings.pinnedKeys &&
                sparkKey in localCache.loadSnapshot().pinnedKeys
        }

        repo.togglePin(sparkKey)
        awaitUntil {
            sparkKey !in repo.state.value.settings.pinnedKeys &&
                sparkKey !in localCache.loadSnapshot().pinnedKeys
        }

        // 2. Default Talk Agent
        repo.setDefaultTalkAgent("spark")
        awaitUntil { repo.state.value.settings.defaultTalkAgentId == "spark" }
        assertEquals("Spark", repo.state.value.settings.defaultTalkAgentName)
        assertEquals("spark", repo.state.value.defaultTalkAgent.id)
        assertEquals("Spark", repo.state.value.defaultTalkAgent.displayName)

        // 3. Capabilities toggle + connector sync
        repo.setCapabilityEnabled(PhoneCapabilityKind.ALARMS, true)
        awaitUntil {
            PhoneCapabilityKind.ALARMS in repo.state.value.settings.enabledCapabilities &&
                fakeConnector.registeredCapabilities.isNotEmpty()
        }
        assertEquals(listOf("alarms"), fakeConnector.registeredCapabilities.last())

        repo.setCapabilityEnabled(PhoneCapabilityKind.ALARMS, false)
        awaitUntil {
            PhoneCapabilityKind.ALARMS !in repo.state.value.settings.enabledCapabilities &&
                fakeConnector.registeredCapabilities.size >= 2
        }
        assertTrue(fakeConnector.registeredCapabilities.last().isEmpty())
    }

    @Test
    fun `hydrated sessions are tracked and SessionResumed merges state without persisting sensitive prompt`() = runBlocking {
        val server = startFakeGatewayServer()
        val prefs = createTempPreferencesStore()
        prefs.saveServerConnection(server.baseUrl, AuthMode.SESSION_TOKEN)
        prefs.saveLastUpdateCheckAt(1_765_500_000_000L)

        val vault = InMemoryTokenVault()
        vault.saveAuthSession(
            AuthSession(
                serverUrl = server.baseUrl,
                mode = AuthMode.SESSION_TOKEN,
                accessToken = "tok-resume",
            ),
        )

        val doomieKey = TestFixtures.agentSessionKey("doomie")
        localCache.replaceCatalog(
            agents = TestFixtures.sampleAgents,
            groups = TestFixtures.sampleGroups,
            projects = TestFixtures.sampleProjects,
        )
        localCache.saveSession(
            doomieKey,
            TestFixtures.lowRiskApprovalSession().copy(pendingApproval = null, lastSeq = 1L),
        )
        // Seed old replay epoch so FakeGatewayServer's "ep-test-1" triggers epochChanged -> resumeSession -> SessionResumed
        localCache.updateWatermark("sess-doomie", 1L, "ep-stale-0")

        server.sessionResumePayload = """
            {
              "session_id": "sess-doomie",
              "last_seq": 12,
              "messages": [
                {"id": "res-1", "role": "user", "text": "Deploy release", "seq": 10},
                {"id": "res-2", "role": "assistant", "text": "Need sudo password", "seq": 11}
              ],
              "open_requests": [
                {
                  "kind": "approval",
                  "rpc_id": "srq-res-ap",
                  "payload": {
                    "request_id": "res-ap-1",
                    "tool_name": "terminal",
                    "command": "systemctl restart hermes",
                    "risk": "low"
                  }
                },
                {
                  "kind": "secret",
                  "rpc_id": "srq-res-sec",
                  "payload": {
                    "request_id": "res-sec-1",
                    "title": "Deploy key",
                    "prompt": "Enter deploy secret"
                  }
                }
              ]
            }
        """.trimIndent()

        val repo = createRepository(prefs = prefs, tokenVault = vault)
        awaitUntil(timeoutMs = 8_000L) {
            val s = repo.state.value.sessions[doomieKey]
            s != null && s.lastSeq == 12L && s.pendingApproval?.requestId == "res-ap-1"
        }

        val resumed = repo.state.value.sessions[doomieKey]!!
        assertEquals(2, resumed.messages.size)
        assertEquals("Need sudo password", resumed.messages.last().text)
        assertEquals("res-ap-1", resumed.pendingApproval?.requestId)
        assertEquals("res-sec-1", resumed.pendingSensitivePrompt?.requestId)
        assertEquals(BuddyMood.WAITING_APPROVAL, resumed.activeMood)

        delay(50)
        // Sensitive prompt must NEVER be persisted to Room
        assertNull(localCache.loadSnapshot().sessions[doomieKey]?.pendingSensitivePrompt)
    }

    @Test
    fun `offline respondApproval keeps pendingApproval intact and warns user`() = runBlocking {
        val closedPort = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { it.localPort }
        val offlineUrl = "http://127.0.0.1:$closedPort"

        val prefs = createTempPreferencesStore()
        prefs.saveServerConnection(offlineUrl, AuthMode.SESSION_TOKEN)
        prefs.saveLastUpdateCheckAt(1_765_500_000_000L)

        val doomieKey = TestFixtures.agentSessionKey("doomie")
        localCache.replaceCatalog(
            agents = TestFixtures.sampleAgents,
            groups = TestFixtures.sampleGroups,
            projects = TestFixtures.sampleProjects,
        )
        localCache.saveSession(doomieKey, TestFixtures.lowRiskApprovalSession())

        val repo = createRepository(prefs = prefs, nowMillis = { 1_765_500_001_000L })
        awaitUntil { repo.state.value.isHydrated && repo.state.value.sessions[doomieKey] != null }
        assertFalse(repo.state.value.connectionState is ConnectionState.Connected)

        val msgCountBefore = repo.state.value.sessions[doomieKey]!!.messages.size
        repo.respondApproval(doomieKey, ApprovalChoice.ONCE)
        delay(50)

        val sessionAfter = repo.state.value.sessions[doomieKey]!!
        assertNotNull(sessionAfter.pendingApproval)
        assertEquals("req-low-1", sessionAfter.pendingApproval?.requestId)
        assertEquals(msgCountBefore, sessionAfter.messages.size)
        assertFalse(sessionAfter.messages.any { it.resolvedApprovalSummary != null })
        assertEquals("Connect to your server before responding to approvals", repo.state.value.toastMessage)
    }

    @Test
    fun `cancelVoiceTranscription while stopVoiceAndSubmit is transcribing aborts submit and resets to IDLE`(): Unit = runBlocking {
        val server = startFakeGatewayServer()
        val transcribeStarted = CompletableDeferred<Unit>()
        val transcribeGate = CompletableDeferred<TranscribeBatchResponse>()
        var speakStreamOpened = false

        val suspendingTransport = object : VoiceStreamTransport {
            override suspend fun acquireSttLease(baseUrl: String, bearerToken: String?, active: Boolean) = Unit
            override suspend fun acquireTtsLease(baseUrl: String, bearerToken: String?, active: Boolean) = Unit
            override suspend fun openTranscribeStream(
                baseUrl: String,
                profile: String,
                bearerToken: String?,
            ): TranscribeStreamSession = throw IllegalStateException("Use batch fallback")

            override suspend fun transcribeBatch(
                baseUrl: String,
                wavBytes: ByteArray,
                profile: String,
                bearerToken: String?,
            ): TranscribeBatchResponse {
                transcribeStarted.complete(Unit)
                return transcribeGate.await()
            }

            override suspend fun openSpeakStream(
                baseUrl: String,
                profile: String,
                bearerToken: String?,
            ): SpeakStreamSession {
                speakStreamOpened = true
                throw UnsupportedOperationException("Should not open speak stream when cancelled")
            }

            override suspend fun interruptSession(sessionId: String) = Unit
        }

        val repo = createRepository(voiceTransport = suspendingTransport)
        repo.connectWithToken(server.baseUrl, "tok-voice-cancel")
        awaitUntil {
            repo.state.value.connectionState is ConnectionState.Connected &&
                repo.state.value.agents.isNotEmpty() &&
                repo.state.value.settings.serverUrl.isNotBlank()
        }

        repo.startVoiceListening("doomie")
        awaitUntil { repo.state.value.voiceState.phase == VoicePhase.LISTENING }

        repo.stopVoiceAndSubmit("doomie")
        withTimeout(5_000L) { transcribeStarted.await() }
        awaitUntil { repo.state.value.voiceState.phase == VoicePhase.TRANSCRIBING }

        repo.cancelVoiceTranscription()
        awaitUntil { repo.state.value.voiceState.phase == VoicePhase.IDLE }
        delay(100)

        assertEquals(VoicePhase.IDLE, repo.state.value.voiceState.phase)
        assertFalse(speakStreamOpened)
        assertNull(repo.state.value.toastMessage)
        assertFalse(
            server.outboundWsJson.any {
                (it["method"] as? JsonPrimitive)?.contentOrNull == "prompt.submit"
            },
        )
    }

    // -------------------------------------------------------------------------
    // Test Harness Helpers
    // -------------------------------------------------------------------------

    private fun createTempPreferencesStore(): PreferencesStore {
        val file = File(tempFolder.root, "prefs_${UUID.randomUUID()}.preferences_pb")
        return PreferencesStore(PreferenceDataStoreFactory.create(produceFile = { file }))
    }

    @Test
    fun `canonical Bot Chat sync loads full history folds tools and notifies on new background brief without duplicates`() = runBlocking {
        val postedNotifications = CopyOnWriteArrayList<Pair<Int, android.app.Notification>>()
        val server = startFakeGatewayServer()
        server.customRpcHandler = { method, params ->
            when (method) {
                "profiles.list" -> buildJsonObject {
                    put(
                        "profiles",
                        JsonArray(
                            listOf(
                                buildJsonObject {
                                    put("name", "librarian")
                                    put("display_name", "Librarian")
                                    put("model", "claude-sonnet-4")
                                    put(
                                        "canonical_session",
                                        buildJsonObject {
                                            put("id", "local-lib-root")
                                            put("resolved_id", "local-lib-tip")
                                            put("title", "Bot Chat")
                                            put("preview", server.dynamicCanonicalPreview)
                                            put("last_active", server.dynamicCanonicalLastActive)
                                            put("live_message_count", server.dynamicCanonicalMsgCount)
                                        },
                                    )
                                    put(
                                        "last_session",
                                        buildJsonObject {
                                            put("id", "local-cron-transient")
                                            put("title", "Transient cron")
                                            put("preview", "Transient")
                                        },
                                    )
                                },
                            ),
                        ),
                    )
                }
                "session.resume" -> {
                    val requestedId = (params?.get("session_id") as? JsonPrimitive)?.contentOrNull.orEmpty()
                    assertFalse("session.resume must not include forbidden lazy field", params?.containsKey("lazy") == true)
                    if (requestedId == "local-lib-tip") {
                        HermesJson.decodeFromString<JsonObject>(server.dynamicResumeJson)
                    } else if (requestedId == "20261210_telegram_1") {
                        HermesJson.decodeFromString<JsonObject>(
                            """
                            {
                              "session_id": "20261210_telegram_1",
                              "stored_session_id": "20261210_telegram_1",
                              "last_sequence": 5,
                              "display_messages": [
                                {"row_id": 1, "role": "user", "text": "Hola desde Telegram"},
                                {"row_id": 2, "role": "assistant", "text": "Respuesta en Telegram"}
                              ]
                            }
                            """.trimIndent(),
                        )
                    } else {
                        buildJsonObject { put("ok", true) }
                    }
                }
                "session.list" -> buildJsonObject {
                    put(
                        "sessions",
                        JsonArray(
                            listOf(
                                buildJsonObject {
                                    put("id", "20261210_telegram_1")
                                    put("title", "Telegram Chat")
                                    put("source", "telegram")
                                    put("preview", "Respuesta en Telegram")
                                    put("message_count", 2)
                                },
                            ),
                        ),
                    )
                }
                else -> null
            }
        }
        server.dynamicCanonicalPreview = "Yesterday summary"
        server.dynamicCanonicalLastActive = 1797000000.0
        server.dynamicCanonicalMsgCount = 2
        server.dynamicResumeJson = """
            {
              "session_id": "local-lib-tip",
              "stored_session_id": "local-lib-tip",
              "last_sequence": 10,
              "info": {"title": "Bot Chat"},
              "display_messages": [
                {"row_id": 1, "role": "user", "text": "Hidden scaffold", "display_kind": "hidden"},
                {"row_id": 2, "role": "user", "text": "Run yesterday summary"},
                {"row_id": 3, "role": "tool", "name": "read_file", "context": "ops/tasks.md"},
                {"row_id": 4, "role": "assistant", "text": "Yesterday summary", "reasoning": "Checked tasks"}
              ]
            }
        """.trimIndent()

        val vault = InMemoryTokenVault()
        val notifHandler = NotificationHandler(
            context = context,
            tokenVault = vault,
            notificationPoster = { _, id, notif -> postedNotifications += id to notif },
        )
        val repo = createRepository(tokenVault = vault, notificationHandler = notifHandler)
        repo.setAppInForeground(false)

        repo.connectWithToken(server.baseUrl, "tok-briefs")
        val libKey = TestFixtures.agentSessionKey("librarian")
        awaitUntil {
            val s = repo.state.value.sessions[libKey]
            s != null && s.id == "local-lib-tip" && s.messages.size == 2
        }

        // Initial hydration must load full history cleanly, fold tool step, skip hidden row, and NOT spam notifications
        val initialSession = repo.state.value.sessions[libKey]!!
        assertEquals("local-lib-tip", initialSession.id)
        assertEquals(2, initialSession.messages.size)
        assertEquals("Run yesterday summary", initialSession.messages[0].text)
        assertEquals("Yesterday summary", initialSession.messages[1].text)
        assertEquals(1, initialSession.messages[1].toolSteps.size)
        assertEquals("read_file", initialSession.messages[1].toolSteps[0].name)
        assertEquals("Checked tasks", initialSession.messages[1].thinkingText)
        assertTrue("Initial baseline sync must not fire stale notifications", postedNotifications.isEmpty())

        // Now simulate a Morning Life Brief arriving into Librarian's Bot Chat while app is backgrounded
        server.dynamicCanonicalPreview = "Morning Life Brief — Dec 12: Top 3 priorities"
        server.dynamicCanonicalLastActive = 1797080513.0
        server.dynamicCanonicalMsgCount = 4
        server.dynamicResumeJson = """
            {
              "session_id": "local-lib-tip",
              "stored_session_id": "local-lib-tip",
              "last_sequence": 14,
              "info": {"title": "Bot Chat"},
              "display_messages": [
                {"row_id": 2, "role": "user", "text": "Run yesterday summary"},
                {"row_id": 4, "role": "assistant", "text": "Yesterday summary"},
                {"row_id": 5, "role": "assistant", "text": "Morning Life Brief — Dec 12: Top 3 priorities"}
              ]
            }
        """.trimIndent()

        server.sendWsText(
            """
            {
              "jsonrpc": "2.0",
              "method": "sessions.changed",
              "params": {
                "profiles": ["librarian"],
                "changes": [{"profile": "librarian", "seq": 14, "session_ids": ["local-lib-tip"]}],
                "full_refresh": false
              }
            }
            """.trimIndent(),
        )

        awaitUntil {
            val s = repo.state.value.sessions[libKey]
            s != null && s.messages.lastOrNull()?.text?.contains("Morning Life Brief") == true &&
                postedNotifications.size == 1
        }
        assertEquals(1, repo.state.value.agents.first { it.id == "librarian" }.unreadCount)

        // Duplicate sessions.changed with no new message must NOT post a second notification
        server.sendWsText(
            """
            {
              "jsonrpc": "2.0",
              "method": "sessions.changed",
              "params": {
                "profiles": ["librarian"],
                "changes": [{"profile": "librarian", "seq": 14, "session_ids": ["local-lib-tip"]}]
              }
            }
            """.trimIndent(),
        )
        delay(200)
        assertEquals(1, postedNotifications.size)

        // Session history picker loads Bot Chat + Telegram thread and switches cleanly
        repo.loadAgentSessions("librarian")
        awaitUntil { (repo.state.value.agentSessions["librarian"]?.size ?: 0) >= 2 }
        val sessionsList = repo.state.value.agentSessions["librarian"]!!
        assertTrue(sessionsList.first().isCanonical)
        val telegramRow = sessionsList.first { it.source == "telegram" }

        repo.openAgentHistoricalSession("librarian", telegramRow)
        awaitUntil {
            val s = repo.state.value.sessions[libKey]
            s != null && s.id == "20261210_telegram_1" && s.messages.size == 2
        }
        assertEquals("Respuesta en Telegram", repo.state.value.sessions[libKey]!!.messages.last().text)
    }

    private fun createRepository(
        prefs: PreferencesStore = createTempPreferencesStore(),
        tokenVault: InMemoryTokenVault = InMemoryTokenVault(),
        connectorClient: DeviceConnectorClient = RecordingDeviceConnectorClient(),
        voiceTransport: VoiceStreamTransport = NoopVoiceStreamTransport(),
        nowMillis: () -> Long = System::currentTimeMillis,
        notificationHandler: NotificationHandler? = null,
    ): HermesRepository {
        val httpClient = HermesHttpClient(tokenProvider = VaultTokenProvider(tokenVault))
        val pkceAuthManager = PkceAuthManager(httpClient, tokenVault)
        val gateway = HermesGatewayClient(
            httpClient = httpClient,
            appVersion = "0.1.0",
            tokenProvider = VaultTokenProvider(tokenVault, pkceAuthManager),
            autoReconnect = false,
            readyTimeoutMs = 2_000L,
        )
        val voiceEngine = VoiceStreamEngine(
            audioInput = NoopAudioInputSource(),
            audioOutput = NoopAudioOutputSink(),
            transport = voiceTransport,
        )
        val capabilitiesBridge = PhoneCapabilitiesBridge(
            context = context,
            preferencesStore = prefs,
            tokenVault = tokenVault,
            connectorClient = connectorClient,
            permissionChecker = RuntimePermissionChecker { _, _ -> true },
            foregroundChecker = ForegroundStateChecker { true },
            platformAdapter = NoopCapabilityPlatformAdapter(),
        )
        val updater = GitHubReleaseUpdater(
            owner = "hermes-test-invalid-owner",
            repo = "hermes-test-invalid-repo",
        )
        return HermesRepository(
            context = context,
            prefs = prefs,
            localCache = localCache,
            tokenVault = tokenVault,
            httpClient = httpClient,
            pkceAuthManager = pkceAuthManager,
            gateway = gateway,
            voiceEngine = voiceEngine,
            capabilitiesBridge = capabilitiesBridge,
            updater = updater,
            ioDispatcher = Dispatchers.IO,
            nowMillis = nowMillis,
            lanDiscovery = NoopLanServerDiscovery(),
            mainDispatcher = Dispatchers.Unconfined,
            notificationHandler = notificationHandler,
        ).also { reposToClose += it }
    }

    private fun startFakeGatewayServer(): FakeGatewayServer =
        FakeGatewayServer().also { serversToClose += it }

    private suspend fun awaitUntil(
        timeoutMs: Long = 5_000L,
        condition: suspend () -> Boolean,
    ) {
        withTimeout(timeoutMs) {
            while (!condition()) {
                delay(15)
            }
        }
    }
}

private class FakeGatewayServer {
    private val serverSocket = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
    private val executor = Executors.newCachedThreadPool()
    private val wsWriteLock = Any()

    @Volatile
    private var activeWsOutput: OutputStream? = null

    @Volatile
    private var activeWsSocket: Socket? = null

    @Volatile
    var sessionResumePayload: String? = null

    @Volatile
    var customRpcHandler: ((method: String, params: JsonObject?) -> JsonElement?)? = null

    @Volatile
    var dynamicCanonicalPreview: String = ""

    @Volatile
    var dynamicCanonicalLastActive: Double = 0.0

    @Volatile
    var dynamicCanonicalMsgCount: Int = 0

    @Volatile
    var dynamicResumeJson: String = "{}"

    val port: Int = serverSocket.localPort
    val baseUrl: String = "http://127.0.0.1:$port"
    val outboundWsFrames = CopyOnWriteArrayList<String>()
    val outboundWsJson = CopyOnWriteArrayList<JsonObject>()

    init {
        executor.submit {
            while (!serverSocket.isClosed) {
                val client = runCatching { serverSocket.accept() }.getOrNull() ?: break
                executor.submit { handleClient(client) }
            }
        }
    }

    fun sendWsText(jsonText: String) {
        val out = activeWsOutput ?: error("No active WebSocket client connected")
        writeWsFrame(out, opcode = 0x1, payload = jsonText.toByteArray(StandardCharsets.UTF_8))
    }

    fun close() {
        runCatching { serverSocket.close() }
        synchronized(wsWriteLock) {
            runCatching { activeWsSocket?.close() }
            activeWsSocket = null
            activeWsOutput = null
        }
        executor.shutdownNow()
    }

    private fun handleClient(socket: Socket) {
        socket.use { sock ->
            val input = BufferedInputStream(sock.getInputStream())
            val out = sock.getOutputStream()

            val requestLine = readHttpLine(input)
            if (requestLine.isBlank()) return
            val path = requestLine.split(' ').getOrNull(1).orEmpty().substringBefore('?')

            val headers = linkedMapOf<String, String>()
            while (true) {
                val line = readHttpLine(input)
                if (line.isEmpty()) break
                val colonIdx = line.indexOf(':')
                if (colonIdx > 0) {
                    headers[line.substring(0, colonIdx).trim().lowercase()] =
                        line.substring(colonIdx + 1).trim()
                }
            }

            val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
            if (contentLength > 0) {
                readExact(input, contentLength)
            }

            if (headers["upgrade"].equals("websocket", ignoreCase = true)) {
                val secKey = headers["sec-websocket-key"].orEmpty()
                val accept = Base64.getEncoder().encodeToString(
                    MessageDigest.getInstance("SHA-1")
                        .digest((secKey + WS_MAGIC_GUID).toByteArray(StandardCharsets.US_ASCII)),
                )
                val handshake = buildString {
                    append("HTTP/1.1 101 Switching Protocols\r\n")
                    append("Upgrade: websocket\r\n")
                    append("Connection: Upgrade\r\n")
                    append("Sec-WebSocket-Accept: $accept\r\n")
                    append("\r\n")
                }
                out.write(handshake.toByteArray(StandardCharsets.US_ASCII))
                out.flush()

                synchronized(wsWriteLock) {
                    activeWsSocket = sock
                    activeWsOutput = out
                }
                sendWsText(
                    """{"jsonrpc":"2.0","method":"gateway.ready","params":{"version":"1.0.2","replay_epoch":"ep-test-1"}}""",
                )
                try {
                    readWebSocketLoop(input, out)
                } finally {
                    synchronized(wsWriteLock) {
                        if (activeWsOutput === out) {
                            activeWsOutput = null
                            activeWsSocket = null
                        }
                    }
                }
                return
            }

            val jsonBody = when (path) {
                "/api/health" -> """{"ok":true,"version":"1.0.2","displayVersion":"1.0.2+100","auth_required":false}"""
                "/api/auth/providers" -> """{"providers":[]}"""
                "/api/webapp/socket-ticket" -> """{"tickets":{"gateway":"tk-test-1"}}"""
                "/api/plugins/hermes-mobile-app-connector/setup" ->
                    """{"protocol_version":2,"profiles":["default"],"plugin_version":"2.0.3"}"""
                else -> """{}"""
            }
            val bytes = jsonBody.toByteArray(StandardCharsets.UTF_8)
            val httpResp = buildString {
                append("HTTP/1.1 200 OK\r\n")
                append("Content-Type: application/json\r\n")
                append("Content-Length: ${bytes.size}\r\n")
                append("Connection: close\r\n")
                append("\r\n")
            }
            out.write(httpResp.toByteArray(StandardCharsets.US_ASCII))
            out.write(bytes)
            out.flush()
        }
    }

    private fun readWebSocketLoop(input: BufferedInputStream, out: OutputStream) {
        val fragmented = ByteArrayOutputStream()
        while (!serverSocket.isClosed) {
            val b0 = input.read()
            if (b0 < 0) break
            val b1 = input.read()
            if (b1 < 0) break

            val fin = (b0 and 0x80) != 0
            val opcode = b0 and 0x0F
            val masked = (b1 and 0x80) != 0
            var payloadLen = (b1 and 0x7F).toLong()
            if (payloadLen == 126L) {
                val hi = input.read()
                val lo = input.read()
                if (hi < 0 || lo < 0) break
                payloadLen = ((hi shl 8) or lo).toLong()
            } else if (payloadLen == 127L) {
                val lenBytes = readExact(input, 8)
                payloadLen = ByteBuffer.wrap(lenBytes).order(ByteOrder.BIG_ENDIAN).long
            }

            val maskKey = if (masked) readExact(input, 4) else null
            val payload = readExact(input, payloadLen.toInt())
            if (maskKey != null) {
                for (i in payload.indices) {
                    payload[i] = (payload[i].toInt() xor maskKey[i % 4].toInt()).toByte()
                }
            }

            when (opcode) {
                0x8 -> break
                0x9 -> writeWsFrame(out, opcode = 0xA, payload = payload)
                0xA -> Unit
                0x1, 0x0 -> {
                    fragmented.write(payload)
                    if (fin) {
                        val text = String(fragmented.toByteArray(), StandardCharsets.UTF_8)
                        fragmented.reset()
                        handleIncomingWsText(out, text)
                    }
                }
            }
        }
    }

    private fun handleIncomingWsText(out: OutputStream, text: String) {
        outboundWsFrames += text
        val obj = runCatching { HermesJson.decodeFromString<JsonObject>(text) }.getOrNull() ?: return
        outboundWsJson += obj

        val method = (obj["method"] as? JsonPrimitive)?.contentOrNull ?: return
        val idNum = (obj["id"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: return
        val paramsObj = obj["params"] as? JsonObject
        val customResult = customRpcHandler?.invoke(method, paramsObj)
        val result: JsonElement = customResult ?: when (method) {
            "profiles.list" -> buildJsonObject {
                put(
                    "profiles",
                    JsonArray(
                        listOf(
                            buildJsonObject {
                                put("name", "doomie")
                                put("display_name", "Doomie")
                                put("model", "claude-sonnet-4")
                            },
                            buildJsonObject {
                                put("name", "coder")
                                put("display_name", "Coder")
                                put("model", "claude-opus-4")
                            },
                        ),
                    ),
                )
            }
            "groups.list" -> buildJsonObject { put("rooms", JsonArray(emptyList())) }
            "projects.tree" -> buildJsonObject { put("projects", JsonArray(emptyList())) }
            "session.resume" -> sessionResumePayload?.let {
                HermesJson.decodeFromString<JsonObject>(it)
            } ?: buildJsonObject { put("ok", true) }
            else -> buildJsonObject { put("ok", true) }
        }

        val reply = buildJsonObject {
            put("jsonrpc", "2.0")
            put("id", idNum)
            put("result", result)
        }.toString()
        writeWsFrame(out, opcode = 0x1, payload = reply.toByteArray(StandardCharsets.UTF_8))
    }

    private fun writeWsFrame(out: OutputStream, opcode: Int, payload: ByteArray) {
        synchronized(wsWriteLock) {
            val frame = ByteArrayOutputStream(payload.size + 10)
            frame.write(0x80 or (opcode and 0x0F))
            val len = payload.size
            when {
                len <= 125 -> frame.write(len)
                len <= 65_535 -> {
                    frame.write(126)
                    frame.write((len ushr 8) and 0xFF)
                    frame.write(len and 0xFF)
                }
                else -> {
                    frame.write(127)
                    frame.write(ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN).putLong(len.toLong()).array())
                }
            }
            frame.write(payload)
            out.write(frame.toByteArray())
            out.flush()
        }
    }

    private fun readHttpLine(input: InputStream): String {
        val buf = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b < 0 || b == '\n'.code) break
            if (b != '\r'.code) buf.write(b)
        }
        return String(buf.toByteArray(), StandardCharsets.US_ASCII)
    }

    private fun readExact(input: InputStream, count: Int): ByteArray {
        val buf = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(buf, offset, count - offset)
            if (read < 0) break
            offset += read
        }
        return if (offset == count) buf else buf.copyOf(offset)
    }

    companion object {
        private const val WS_MAGIC_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
    }
}

private class RecordingDeviceConnectorClient : DeviceConnectorClient {
    val registeredCapabilities = CopyOnWriteArrayList<List<String>>()

    override suspend fun registerCapabilities(
        baseUrl: String,
        deviceId: String,
        capabilities: List<String>,
        deviceToken: String?,
        profile: String?,
        bearerToken: String?,
    ): DeviceRegistrationResponse {
        registeredCapabilities += capabilities
        return DeviceRegistrationResponse(
            deviceId = deviceId,
            deviceToken = deviceToken,
            capabilities = capabilities,
        )
    }

    override suspend fun claimPendingRequests(
        baseUrl: String,
        deviceId: String,
        deviceToken: String,
        profile: String?,
        bearerToken: String?,
    ): List<PendingDeviceRequestDto> = emptyList()

    override suspend fun submitToolResult(
        baseUrl: String,
        deviceId: String,
        requestId: String,
        deviceToken: String,
        result: JsonElement,
        ok: Boolean,
        error: String?,
        profile: String?,
        bearerToken: String?,
    ) = Unit
}

private class NoopCapabilityPlatformAdapter : CapabilityPlatformAdapter {
    override fun launchActivity(context: Context, intent: android.content.Intent) = Unit
    override fun postActionNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        pendingIntent: android.app.PendingIntent,
    ) = Unit
    override fun scheduleReminder(
        context: Context,
        reminderId: String,
        title: String,
        body: String,
        delayMillis: Long,
    ) = Unit
    override fun queryCalendarEvents(
        context: Context,
        startMillis: Long,
        endMillis: Long,
        query: String?,
        limit: Int,
    ): List<CalendarEventRecord> = emptyList()
}

private class NoopLanServerDiscovery : LanServerDiscovery {
    override fun start(onDiscovered: (DiscoveredServer) -> Unit) = Unit
    override fun stop() = Unit
}

private class NoopAudioInputSource : AudioInputSource {
    override fun start(sampleRateHz: Int) = Unit
    override fun readPcmFrame(): ByteArray? = null
    override fun stop() = Unit
    override fun release() = Unit
}

private class NoopAudioOutputSink : AudioOutputSink {
    override fun configure(sampleRateHz: Int, channels: Int) = Unit
    override fun writePcm(pcmBytes: ByteArray) = Unit
    override fun pauseAndFlush() = Unit
    override fun release() = Unit
}

private class NoopVoiceStreamTransport : VoiceStreamTransport {
    override suspend fun acquireSttLease(baseUrl: String, bearerToken: String?, active: Boolean) = Unit
    override suspend fun acquireTtsLease(baseUrl: String, bearerToken: String?, active: Boolean) = Unit
    override suspend fun openTranscribeStream(
        baseUrl: String,
        profile: String,
        bearerToken: String?,
    ): TranscribeStreamSession = throw UnsupportedOperationException("Unused in repository tests")
    override suspend fun transcribeBatch(
        baseUrl: String,
        wavBytes: ByteArray,
        profile: String,
        bearerToken: String?,
    ): TranscribeBatchResponse = TranscribeBatchResponse()
    override suspend fun openSpeakStream(
        baseUrl: String,
        profile: String,
        bearerToken: String?,
    ): SpeakStreamSession = throw UnsupportedOperationException("Unused in repository tests")
    override suspend fun interruptSession(sessionId: String) = Unit
}
