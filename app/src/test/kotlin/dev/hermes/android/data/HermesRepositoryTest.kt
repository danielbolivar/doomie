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
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.ChatAttachment
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.model.GroupPendingRetryAction
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.OutboxStatus
import dev.hermes.android.core.model.PhoneCapabilityKind
import dev.hermes.android.core.model.SensitivePromptKind
import dev.hermes.android.core.protocol.DeviceRegistrationResponse
import dev.hermes.android.core.protocol.HermesGatewayClient
import dev.hermes.android.core.protocol.HermesHttpClient
import dev.hermes.android.core.protocol.HermesJson
import dev.hermes.android.core.protocol.PendingDeviceRequestDto
import dev.hermes.android.core.protocol.TranscribeBatchResponse
import dev.hermes.android.core.updater.GitHubReleaseUpdater
import dev.hermes.android.core.updater.ReleaseInfo
import dev.hermes.android.core.updater.UpdateDownloadState
import dev.hermes.android.R
import dev.hermes.android.notifications.NotificationHandler
import dev.hermes.android.security.ConnectorKeyBundle
import dev.hermes.android.security.InMemoryTokenVault
import dev.hermes.android.security.PkceAuthManager
import dev.hermes.android.security.VaultTokenProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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

        awaitUntil {
            val s = repo.state.value
            s.isHydrated &&
                (s.connectionState is ConnectionState.Error || s.connectionState is ConnectionState.Disconnected)
        }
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

        awaitUntil {
            val s = repo.state.value
            s.isHydrated &&
                (s.connectionState is ConnectionState.Error || s.connectionState is ConnectionState.Disconnected)
        }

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

    @Test
    fun `continueGroup and retryGroup resolve required params and block empty RPCs with human toast`() = runBlocking {
        val server = startFakeGatewayServer()
        server.customRpcHandler = { method, params ->
            when (method) {
                "groups.list" -> buildJsonObject {
                    put(
                        "rooms",
                        JsonArray(
                            listOf(
                                buildJsonObject {
                                    put("room_id", "room-turn")
                                    put("name", "Turn Room")
                                    put("members", JsonArray(listOf(JsonPrimitive("doomie"), JsonPrimitive("coder"))))
                                },
                                buildJsonObject {
                                    put("room_id", "room-empty")
                                    put("name", "Empty Room")
                                    put("members", JsonArray(listOf(JsonPrimitive("doomie"))))
                                },
                            ),
                        ),
                    )
                }
                "groups.state" -> {
                    val roomId = (params?.get("room_id") as? JsonPrimitive)?.contentOrNull.orEmpty()
                    if (roomId == "room-turn") {
                        buildJsonObject {
                            put("room_id", "room-turn")
                            put("name", "Turn Room")
                            put("members", JsonArray(listOf(JsonPrimitive("doomie"), JsonPrimitive("coder"))))
                            put(
                                "driver_status",
                                buildJsonObject {
                                    put("working", false)
                                    put("blocked", false)
                                    put("last_error", "Coder timed out")
                                    put(
                                        "pending_actions",
                                        JsonArray(
                                            listOf(
                                                buildJsonObject {
                                                    put("kind", "retry")
                                                    put("member_id", "coder")
                                                    put("task_id", "prepare:task-9")
                                                    put("execution_generation", 2)
                                                },
                                            ),
                                        ),
                                    )
                                },
                            )
                        }
                    } else {
                        buildJsonObject {
                            put("room_id", roomId)
                            put("name", "Empty Room")
                            put(
                                "driver_status",
                                buildJsonObject {
                                    put("working", false)
                                },
                            )
                            put("members", JsonArray(listOf(JsonPrimitive("doomie"))))
                        }
                    }
                }
                "groups.log" -> {
                    val roomId = (params?.get("room_id") as? JsonPrimitive)?.contentOrNull.orEmpty()
                    if (roomId == "room-turn") {
                        buildJsonObject {
                            put(
                                "events",
                                JsonArray(
                                    listOf(
                                        buildJsonObject {
                                            put("seq", 10)
                                            put("event_id", "evt-user-1")
                                            put("kind", "message.user")
                                            put("actor", "human")
                                            put("text", "Debate this")
                                        },
                                        buildJsonObject {
                                            put("seq", 11)
                                            put("event_id", "evt-act-11")
                                            put("kind", "room.activity")
                                            put("actor", "system")
                                            put(
                                                "payload",
                                                buildJsonObject {
                                                    put("status", "bounded")
                                                    put("discussion_event_id", "evt-bound-42")
                                                },
                                            )
                                        },
                                    ),
                                ),
                            )
                        }
                    } else {
                        buildJsonObject { put("events", JsonArray(emptyList())) }
                    }
                }
                else -> null
            }
        }

        val repo = createRepository()
        repo.connectWithToken(server.baseUrl, "tok-group-turn")
        awaitUntil {
            repo.state.value.connectionState is ConnectionState.Connected &&
                repo.state.value.groups.size == 2
        }

        repo.openGroupSession("room-turn")
        awaitUntil {
            val session = repo.state.value.sessions["group:room-turn"]
            session?.pausedDiscussionEventId == "evt-bound-42" &&
                session.pendingGroupRetries.isNotEmpty()
        }

        val turnSession = repo.state.value.sessions["group:room-turn"]!!
        val turnGroup = repo.state.value.groups.first { it.id == "room-turn" }
        assertEquals("evt-bound-42", turnSession.pausedDiscussionEventId)
        assertEquals("evt-bound-42", turnGroup.pausedDiscussionEventId)
        assertEquals("Coder timed out", turnSession.groupLastError)
        assertEquals("coder", turnSession.pendingGroupRetries.first().memberId)
        assertEquals("prepare:task-9", turnSession.pendingGroupRetries.first().taskId)
        assertEquals(2L, turnSession.pendingGroupRetries.first().executionGeneration)

        repo.continueGroup("room-turn")
        awaitUntil {
            server.outboundWsJson.any {
                (it["method"] as? JsonPrimitive)?.contentOrNull == "groups.continue"
            }
        }
        val contParams = server.outboundWsJson.last {
            (it["method"] as? JsonPrimitive)?.contentOrNull == "groups.continue"
        }["params"]!!.jsonObject
        assertEquals("room-turn", (contParams["room_id"] as JsonPrimitive).content)
        assertEquals("evt-bound-42", (contParams["discussion_event_id"] as JsonPrimitive).content)

        repo.retryGroup("room-turn")
        awaitUntil {
            server.outboundWsJson.any {
                (it["method"] as? JsonPrimitive)?.contentOrNull == "groups.retry"
            }
        }
        val retryParams = server.outboundWsJson.last {
            (it["method"] as? JsonPrimitive)?.contentOrNull == "groups.retry"
        }["params"]!!.jsonObject
        assertEquals("room-turn", (retryParams["room_id"] as JsonPrimitive).content)
        assertEquals("coder", (retryParams["member_id"] as JsonPrimitive).content)
        assertEquals("prepare:task-9", (retryParams["task_id"] as JsonPrimitive).content)
        assertEquals("2", retryParams["execution_generation"]!!.jsonPrimitive.content)

        // Empty room without paused discussion or pending retry must NOT fire invalid RPCs
        repo.clearToast()
        repo.continueGroup("room-empty")
        awaitUntil { repo.state.value.toastMessage == context.getString(R.string.group_no_paused_discussion) }
        repo.clearToast()
        repo.retryGroup("room-empty")
        awaitUntil { repo.state.value.toastMessage == context.getString(R.string.group_nothing_pending_retry) }

        assertFalse(
            server.outboundWsJson.any { req ->
                val method = (req["method"] as? JsonPrimitive)?.contentOrNull
                val rid = (req["params"]?.jsonObject?.get("room_id") as? JsonPrimitive)?.contentOrNull
                (method == "groups.continue" || method == "groups.retry") && rid == "room-empty"
            },
        )
    }

    @Test
    fun `updateGroupMembers updateAgentProfile and empty GroupsChanged reactively update groups and open sessions`() = runBlocking {
        val server = startFakeGatewayServer()
        var currentRoomName = "Sync Squad"
        var currentMembers = listOf("doomie")
        var currentCoderName = "Coder"
        var currentCoderAccent = "#FFA78BFA"
        var currentCoderShape = "orb"

        server.customRpcHandler = { method, _ ->
            when (method) {
                "profiles.list" -> buildJsonObject {
                    put(
                        "profiles",
                        JsonArray(
                            listOf(
                                buildJsonObject {
                                    put("name", "doomie")
                                    put("display_name", "Doomie")
                                    put("accent_hex", "#FF60A5FA")
                                },
                                buildJsonObject {
                                    put("name", "coder")
                                    put("display_name", currentCoderName)
                                    put(
                                        "ui_meta",
                                        buildJsonObject {
                                            put(
                                                "hermes-bots",
                                                buildJsonObject {
                                                    put("title", currentCoderName)
                                                    put("accent", currentCoderAccent)
                                                    put("buddyShape", currentCoderShape)
                                                },
                                            )
                                        },
                                    )
                                },
                            ),
                        ),
                    )
                }
                "groups.list" -> buildJsonObject {
                    put(
                        "rooms",
                        JsonArray(
                            listOf(
                                buildJsonObject {
                                    put("room_id", "room-sync")
                                    put("name", currentRoomName)
                                    put("members", JsonArray(currentMembers.map { JsonPrimitive(it) }))
                                },
                            ),
                        ),
                    )
                }
                "groups.state" -> buildJsonObject {
                    put("room_id", "room-sync")
                    put("name", currentRoomName)
                    put("driver_status", "idle")
                    put("members", JsonArray(currentMembers.map { JsonPrimitive(it) }))
                }
                "groups.log" -> buildJsonObject {
                    put("events", JsonArray(emptyList()))
                }
                else -> null
            }
        }

        val repo = createRepository()
        repo.connectWithToken(server.baseUrl, "tok-reactive")
        awaitUntil {
            repo.state.value.connectionState is ConnectionState.Connected &&
                repo.state.value.groups.any { it.id == "room-sync" }
        }

        repo.openGroupSession("room-sync")
        awaitUntil { repo.state.value.sessions.containsKey("group:room-sync") }

        currentMembers = listOf("doomie", "coder")
        repo.updateGroupMembers("room-sync", listOf("doomie", "coder"))
        awaitUntil {
            val g = repo.state.value.groups.firstOrNull { it.id == "room-sync" }
            val s = repo.state.value.sessions["group:room-sync"]
            g?.memberIds == listOf("doomie", "coder") &&
                s?.groupMembers?.map { it.agentId } == listOf("doomie", "coder")
        }

        val beforeSaveCount = repo.state.value.profileSaveCounter
        currentCoderName = "Code Wizard"
        currentCoderAccent = "#FF22C55E"
        currentCoderShape = "cat"
        repo.updateAgentProfile(
            profileId = "coder",
            displayName = "Code Wizard",
            accentHex = 0xFF22C55EL,
            description = "Fast",
            buddyShape = BuddyShape.CAT,
        )
        awaitUntil {
            repo.state.value.profileSaveCounter > beforeSaveCount &&
                !repo.state.value.isSavingProfile
        }

        val updatedAgent = repo.state.value.agents.first { it.id == "coder" }
        assertEquals("Code Wizard", updatedAgent.displayName)
        assertEquals(0xFF22C55EL, updatedAgent.accentHex)
        assertEquals(BuddyShape.CAT, updatedAgent.buddyShape)

        val groupStatus = repo.state.value.groups.first { it.id == "room-sync" }
            .memberStatuses.first { it.agentId == "coder" }
        assertEquals("Code Wizard", groupStatus.displayName)
        assertEquals(0xFF22C55EL, groupStatus.accentHex)
        assertEquals(BuddyShape.CAT, groupStatus.buddyShape)

        val sessionStatus = repo.state.value.sessions["group:room-sync"]!!
            .groupMembers.first { it.agentId == "coder" }
        assertEquals("Code Wizard", sessionStatus.displayName)
        assertEquals(0xFF22C55EL, sessionStatus.accentHex)
        assertEquals(BuddyShape.CAT, sessionStatus.buddyShape)

        // groups.changed with empty room_ids must refresh open group sessions
        currentRoomName = "Refreshed Squad"
        server.sendWsText(
            """{"jsonrpc":"2.0","method":"groups.changed","params":{"room_ids":[]}}""",
        )
        awaitUntil {
            repo.state.value.sessions["group:room-sync"]?.title == "Refreshed Squad"
        }
    }

    @Test
    fun `persistent Room outbox survives reload retries edits cancels and emits no fake agent error bubble`() = runBlocking {
        val prefs = createTempPreferencesStore()
        val vault = InMemoryTokenVault()
        val repo1 = createRepository(prefs = prefs, tokenVault = vault)
        awaitUntil { repo1.state.value.isHydrated }

        repo1.openAgentSession("doomie")
        val sessionKey = "agent:doomie"
        repo1.stageFileAttachment(
            sessionKey = sessionKey,
            name = "notes.txt",
            mimeType = "text/plain",
            bytes = "hello attachment".toByteArray(),
        )

        // Send while disconnected -> stays PENDING in Room outbox with NO fake agent bubble
        repo1.sendMessage(sessionKey, "Queue me offline")
        awaitUntil {
            val s = repo1.state.value.sessions[sessionKey]
            s != null && s.messages.any { it.text == "Queue me offline" && it.outboxStatus == OutboxStatus.PENDING }
        }
        val queuedSession = repo1.state.value.sessions[sessionKey]!!
        assertFalse(queuedSession.messages.any { it.author == MessageAuthor.AGENT })
        val pendingOutbox = localCache.loadPendingOutbox()
        assertEquals(1, pendingOutbox.size)
        val persistedAtt = pendingOutbox.first().attachments.firstOrNull()
        assertEquals("notes.txt", persistedAtt?.name)
        assertNotNull(persistedAtt?.localFilePath)
        assertTrue(File(persistedAtt!!.localFilePath!!).exists())
        repo1.close()

        // New repository instance reloads PENDING outbox and flushes upon connecting
        val server = startFakeGatewayServer()
        val repo2 = createRepository(prefs = prefs, tokenVault = vault)
        awaitUntil {
            repo2.state.value.isHydrated &&
                repo2.state.value.sessions[sessionKey]?.messages?.any {
                    it.text == "Queue me offline" && it.outboxStatus == OutboxStatus.PENDING
                } == true
        }
        repo2.connectWithToken(server.baseUrl, "tok-outbox")
        awaitUntil {
            server.outboundWsJson.any {
                (it["method"] as? JsonPrimitive)?.contentOrNull == "prompt.submit"
            } &&
                repo2.state.value.sessions[sessionKey]?.messages?.any {
                    it.text == "Queue me offline" && it.outboxStatus == null && !it.isPendingSend
                } == true
        }
        assertTrue(localCache.loadPendingOutbox().isEmpty())

        // Permanent RPC failure marks FAILED without fake agent error bubble; retry/edit/cancel work cleanly
        server.customRpcErrorHandler = { method, _ ->
            if (method == "prompt.submit") -32602 to "invalid params" else null
        }
        repo2.sendMessage(sessionKey, "Bad send")
        awaitUntil {
            repo2.state.value.sessions[sessionKey]?.messages?.any {
                it.text == "Bad send" && it.outboxStatus == OutboxStatus.FAILED && it.outboxError != null
            } == true
        }
        val failedMsg = repo2.state.value.sessions[sessionKey]!!.messages.first { it.text == "Bad send" }
        assertFalse(
            repo2.state.value.sessions[sessionKey]!!.messages.any {
                it.author == MessageAuthor.AGENT && it.text.startsWith("Connection error")
            },
        )

        // Retry succeeds once error handler is cleared
        server.customRpcErrorHandler = null
        repo2.retryOutboxMessage(sessionKey, failedMsg.id)
        awaitUntil {
            repo2.state.value.sessions[sessionKey]?.messages?.firstOrNull { it.id == failedMsg.id }?.outboxStatus == null
        }

        // Fail again and test edit + cancel
        server.customRpcErrorHandler = { method, _ ->
            if (method == "prompt.submit") -32602 to "invalid params" else null
        }
        repo2.sendMessage(sessionKey, "Edit me later")
        awaitUntil {
            repo2.state.value.sessions[sessionKey]?.messages?.any {
                it.text == "Edit me later" && it.outboxStatus == OutboxStatus.FAILED
            } == true
        }
        val editId = repo2.state.value.sessions[sessionKey]!!.messages.first { it.text == "Edit me later" }.id
        val restored = repo2.editFailedOutboxMessage(sessionKey, editId)
        assertEquals("Edit me later", restored)
        assertEquals("Edit me later", repo2.state.value.settings.sessionDrafts[sessionKey])
        assertFalse(repo2.state.value.sessions[sessionKey]!!.messages.any { it.id == editId })

        repo2.sendMessage(sessionKey, "Cancel me")
        awaitUntil {
            repo2.state.value.sessions[sessionKey]?.messages?.any {
                it.text == "Cancel me" && it.outboxStatus == OutboxStatus.FAILED
            } == true
        }
        val cancelId = repo2.state.value.sessions[sessionKey]!!.messages.first { it.text == "Cancel me" }.id
        repo2.cancelOutboxMessage(sessionKey, cancelId)
        awaitUntil {
            repo2.state.value.sessions[sessionKey]?.messages?.none { it.id == cancelId } == true &&
                localCache.loadPendingOutbox().none { it.messageId == cancelId }
        }
    }

    @Test
    fun `stageSharedContent populates draft and attachments without auto-sending`() = runBlocking {
        val server = startFakeGatewayServer()
        val repo = createRepository()
        repo.connectWithToken(server.baseUrl, "tok-share")
        awaitUntil {
            repo.state.value.connectionState is ConnectionState.Connected &&
                repo.state.value.agents.isNotEmpty()
        }

        val sessionKey = "agent:doomie"
        repo.openAgentSession("doomie")
        val sharedAttachment = ChatAttachment(
            id = "att-shared-1",
            name = "snippet.kt",
            mimeType = "text/plain",
            sizeBytes = 12L,
            isImage = false,
            localFilePath = File(tempFolder.root, "snippet.kt").apply { writeText("fun hi() {}") }.absolutePath,
        )

        repo.stageSharedContent(
            sessionKey = sessionKey,
            sharedText = "Shared snippet",
            sharedAttachments = listOf(sharedAttachment),
        )
        awaitUntil {
            repo.state.value.settings.sessionDrafts[sessionKey] == "Shared snippet" &&
                repo.state.value.sessions[sessionKey]?.stagedAttachments?.size == 1
        }
        delay(120)

        assertEquals("Shared snippet", repo.state.value.settings.sessionDrafts[sessionKey])
        assertEquals("snippet.kt", repo.state.value.sessions[sessionKey]?.stagedAttachments?.first()?.name)
        assertFalse(
            server.outboundWsJson.any {
                val m = (it["method"] as? JsonPrimitive)?.contentOrNull
                m == "prompt.submit" || m == "groups.send"
            },
        )
    }

    @Test
    fun `gateway ToolComplete media MessageComplete usage and resumed attachments map cleanly`() = runBlocking {
        val server = startFakeGatewayServer()
        server.sessionResumePayload = """
            {
              "session_id": "sess-media-1",
              "last_seq": 4,
              "messages": [
                {
                  "id": "m-user-att",
                  "role": "user",
                  "text": "Check this screenshot",
                  "seq": 2,
                  "attachments": [
                    {
                      "id": "att-1",
                      "name": "screen.png",
                      "mime_type": "image/png",
                      "size_bytes": 1024,
                      "is_image": true,
                      "preview_uri": "https://127.0.0.1/screen.png"
                    }
                  ]
                }
              ]
            }
        """.trimIndent()
        server.customRpcHandler = { method, _ ->
            when (method) {
                "profiles.list" -> buildJsonObject {
                    put(
                        "profiles",
                        JsonArray(
                            listOf(
                                buildJsonObject {
                                    put("name", "doomie")
                                    put("display_name", "Doomie")
                                    put(
                                        "canonical_session",
                                        buildJsonObject {
                                            put("id", "sess-media-1")
                                            put("title", "Bot Chat")
                                            put("preview", "Check this screenshot")
                                        },
                                    )
                                },
                            ),
                        ),
                    )
                }
                else -> null
            }
        }

        val repo = createRepository()
        repo.connectWithToken(server.baseUrl, "tok-media")
        awaitUntil {
            repo.state.value.connectionState is ConnectionState.Connected &&
                repo.state.value.agents.isNotEmpty()
        }

        repo.openAgentSession("doomie")
        awaitUntil {
            val s = repo.state.value.sessions["agent:doomie"]
            s != null && s.id == "sess-media-1" && s.messages.any { it.attachments.isNotEmpty() }
        }
        assertEquals("screen.png", repo.state.value.sessions["agent:doomie"]!!.messages.first().attachments.first().name)

        server.sendWsText(
            """
            {"jsonrpc":"2.0","method":"tool.start","params":{"session_id":"sess-media-1","tool_id":"t-1","name":"patch_file","preview":"App.kt","seq":5}}
            """.trimIndent(),
        )
        server.sendWsText(
            """
            {"jsonrpc":"2.0","method":"tool.complete","params":{"session_id":"sess-media-1","tool_id":"t-1","summary":"Patched App.kt","duration_seconds":1.4,"inline_diff":"+val x = 1","image_path":"/tmp/diff.png","seq":6}}
            """.trimIndent(),
        )
        server.sendWsText(
            """
            {"jsonrpc":"2.0","method":"message.complete","params":{"session_id":"sess-media-1","text":"Updated App.kt","reasoning":"Checked AST first","usage":{"input_tokens":120,"output_tokens":45,"total_tokens":165,"cost_usd":0.0042},"seq":7}}
            """.trimIndent(),
        )

        awaitUntil {
            val msgs = repo.state.value.sessions["agent:doomie"]?.messages.orEmpty()
            msgs.any { it.text == "Updated App.kt" && !it.isStreaming && it.usage != null }
        }

        val session = repo.state.value.sessions["agent:doomie"]!!
        val finalMsg = session.messages.last { it.text == "Updated App.kt" }
        assertEquals("", session.activeThinkingText)
        assertEquals("Checked AST first", finalMsg.thinkingText)
        assertEquals(120, finalMsg.usage?.inputTokens)
        assertEquals(45, finalMsg.usage?.outputTokens)
        assertEquals(0.0042, finalMsg.usage?.costUsd ?: 0.0, 0.0001)
        assertEquals(1, finalMsg.toolSteps.size)
        assertEquals("+val x = 1", finalMsg.toolSteps.first().inlineDiff)
        assertEquals("/tmp/diff.png", finalMsg.toolSteps.first().imagePath)
    }

    @Test
    fun `updater emits VerifyingChecksum and cancelUpdateDownload resets state to Idle`() = runBlocking {
        val apkBytes = "fake-apk-binary-payload-for-test".toByteArray(StandardCharsets.UTF_8)
        val digestHex = MessageDigest.getInstance("SHA-256")
            .digest(apkBytes)
            .joinToString("") { "%02x".format(it) }

        val slowDownloadStarted = CompletableDeferred<Unit>()
        val allowSlowFinish = CompletableDeferred<Unit>()
        val httpSocket = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val httpExecutor = Executors.newCachedThreadPool()
        httpExecutor.submit {
            while (!httpSocket.isClosed) {
                val sock = runCatching { httpSocket.accept() }.getOrNull() ?: break
                httpExecutor.submit {
                    sock.use { s ->
                        val input = BufferedInputStream(s.getInputStream())
                        val reqLine = buildString {
                            val buf = ByteArrayOutputStream()
                            while (true) {
                                val b = input.read()
                                if (b < 0 || b == '\n'.code) break
                                if (b != '\r'.code) buf.write(b)
                            }
                            append(String(buf.toByteArray(), StandardCharsets.US_ASCII))
                        }
                        val path = reqLine.split(' ').getOrNull(1).orEmpty()
                        while (true) {
                            val lineBuf = ByteArrayOutputStream()
                            while (true) {
                                val b = input.read()
                                if (b < 0 || b == '\n'.code) break
                                if (b != '\r'.code) lineBuf.write(b)
                            }
                            if (lineBuf.size() == 0) break
                        }
                        val out = s.getOutputStream()
                        when (path) {
                            "/fast.apk" -> {
                                val hdr = "HTTP/1.1 200 OK\r\nContent-Length: ${apkBytes.size}\r\nConnection: close\r\n\r\n"
                                out.write(hdr.toByteArray(StandardCharsets.US_ASCII))
                                out.write(apkBytes)
                                out.flush()
                            }
                            "/slow.apk" -> {
                                val hdr = "HTTP/1.1 200 OK\r\nContent-Length: ${apkBytes.size * 10}\r\nConnection: close\r\n\r\n"
                                out.write(hdr.toByteArray(StandardCharsets.US_ASCII))
                                out.write(apkBytes.copyOf(8))
                                out.flush()
                                slowDownloadStarted.complete(Unit)
                                runBlocking { runCatching { withTimeout(5_000L) { allowSlowFinish.await() } } }
                            }
                        }
                    }
                }
            }
        }

        try {
            val baseUrl = "http://127.0.0.1:${httpSocket.localPort}"
            val repo = createRepository()
            val observedStates = CopyOnWriteArrayList<UpdateDownloadState>()
            val collectorJob = kotlinx.coroutines.CoroutineScope(Dispatchers.Unconfined).launch {
                repo.state.collect { observedStates += it.updateDownloadState }
            }

            try {
                val fastRelease = ReleaseInfo(
                    versionTag = "v9.9.9",
                    title = "v9.9.9",
                    changelogNotes = listOf("Fixes"),
                    apkAssetName = "doomie-9.9.9.apk",
                    apkDownloadUrl = "$baseUrl/fast.apk",
                    apkSizeBytes = apkBytes.size.toLong(),
                    checksumsUrl = null,
                    expectedSha256FromApi = digestHex,
                    releaseHtmlUrl = baseUrl,
                    etag = null,
                )
                repo.downloadUpdate(fastRelease)
                awaitUntil {
                    repo.state.value.updateDownloadState is UpdateDownloadState.ReadyToInstall
                }
                assertTrue(observedStates.any { it is UpdateDownloadState.VerifyingChecksum })
                val ready = repo.state.value.updateDownloadState as UpdateDownloadState.ReadyToInstall
                assertEquals(digestHex, ready.verifiedSha256)

                val slowRelease = fastRelease.copy(
                    apkAssetName = "doomie-slow.apk",
                    apkDownloadUrl = "$baseUrl/slow.apk",
                    apkSizeBytes = (apkBytes.size * 10).toLong(),
                )
                repo.downloadUpdate(slowRelease)
                withTimeout(5_000L) { slowDownloadStarted.await() }
                awaitUntil { repo.state.value.updateDownloadState is UpdateDownloadState.Downloading }

                repo.cancelUpdateDownload()
                awaitUntil { repo.state.value.updateDownloadState is UpdateDownloadState.Idle }
                assertEquals(UpdateDownloadState.Idle, repo.state.value.updateDownloadState)
            } finally {
                collectorJob.cancel()
                allowSlowFinish.complete(Unit)
            }
        } finally {
            runCatching { httpSocket.close() }
            httpExecutor.shutdownNow()
        }
    }

    @Test
    fun `ResolvePausedDiscussionClearsOnRoomStopRequestedAndMembersChanged`() = runBlocking {
        val server = startFakeGatewayServer()
        var currentEvents = listOf(
            buildJsonObject {
                put("seq", 1L)
                put("event_id", "evt-user-1")
                put("kind", "message.user")
                put("actor", "human")
                put("text", "Start")
            },
            buildJsonObject {
                put("seq", 2L)
                put("event_id", "evt-bound-act")
                put("kind", "room.activity")
                put("actor", "system")
                put(
                    "payload",
                    buildJsonObject {
                        put("status", "bounded")
                        put("discussion_event_id", "evt-bound-100")
                    },
                )
            },
        )
        server.customRpcHandler = { method, _ ->
            when (method) {
                "groups.list" -> buildJsonObject {
                    put(
                        "rooms",
                        JsonArray(
                            listOf(
                                buildJsonObject {
                                    put("room_id", "room-clear")
                                    put("name", "Clear Room")
                                    put("members", JsonArray(listOf(JsonPrimitive("doomie"), JsonPrimitive("coder"))))
                                },
                            ),
                        ),
                    )
                }
                "groups.state" -> buildJsonObject {
                    put("room_id", "room-clear")
                    put("name", "Clear Room")
                    put("members", JsonArray(listOf(JsonPrimitive("doomie"), JsonPrimitive("coder"))))
                    put("driver_status", buildJsonObject { put("working", false) })
                }
                "groups.log" -> buildJsonObject { put("events", JsonArray(currentEvents)) }
                else -> null
            }
        }

        val repo = createRepository()
        repo.connectWithToken(server.baseUrl, "tok-clear-paused")
        awaitUntil {
            repo.state.value.connectionState is ConnectionState.Connected &&
                repo.state.value.groups.any { it.id == "room-clear" }
        }

        repo.openGroupSession("room-clear")
        awaitUntil {
            repo.state.value.sessions["group:room-clear"]?.pausedDiscussionEventId == "evt-bound-100"
        }

        // room.stop_requested clears pausedDiscussionEventId
        currentEvents = listOf(
            buildJsonObject {
                put("seq", 3L)
                put("event_id", "evt-stop-3")
                put("kind", "room.stop_requested")
                put("actor", "human")
            },
        )
        server.sendWsText("""{"jsonrpc":"2.0","method":"groups.changed","params":{"room_ids":["room-clear"]}}""")
        awaitUntil {
            repo.state.value.sessions["group:room-clear"]?.pausedDiscussionEventId == null &&
                repo.state.value.groups.first { it.id == "room-clear" }.pausedDiscussionEventId == null
        }

        // Re-pause then clear via room.members_changed
        currentEvents = listOf(
            buildJsonObject {
                put("seq", 4L)
                put("event_id", "evt-bound-act-2")
                put("kind", "room.activity")
                put("actor", "system")
                put(
                    "payload",
                    buildJsonObject {
                        put("status", "bounded")
                        put("discussion_event_id", "evt-bound-200")
                    },
                )
            },
        )
        server.sendWsText("""{"jsonrpc":"2.0","method":"groups.changed","params":{"room_ids":["room-clear"]}}""")
        awaitUntil {
            repo.state.value.sessions["group:room-clear"]?.pausedDiscussionEventId == "evt-bound-200"
        }

        currentEvents = listOf(
            buildJsonObject {
                put("seq", 5L)
                put("event_id", "evt-mem-5")
                put("kind", "room.members_changed")
                put("actor", "human")
            },
        )
        server.sendWsText("""{"jsonrpc":"2.0","method":"groups.changed","params":{"room_ids":["room-clear"]}}""")
        awaitUntil {
            repo.state.value.sessions["group:room-clear"]?.pausedDiscussionEventId == null &&
                repo.state.value.groups.first { it.id == "room-clear" }.pausedDiscussionEventId == null
        }
    }

    @Test
    fun `GroupsChangedPreservesAgentAccentsAndPausedState`() = runBlocking {
        val server = startFakeGatewayServer()
        val closedRoomLogEvents = listOf(
            buildJsonObject {
                put("seq", 2L)
                put("event_id", "evt-closed-act")
                put("kind", "room.activity")
                put("actor", "system")
                put(
                    "payload",
                    buildJsonObject {
                        put("status", "bounded")
                        put("discussion_event_id", "evt-closed-pause")
                    },
                )
            },
        )

        val groupListCalls = java.util.concurrent.atomic.AtomicInteger(0)
        server.customRpcHandler = { method, _ ->
            when (method) {
                "profiles.list" -> buildJsonObject {
                    put(
                        "profiles",
                        JsonArray(
                            listOf(
                                buildJsonObject {
                                    put("name", "doomie")
                                    put("display_name", "Doomie")
                                    put(
                                        "ui_meta",
                                        buildJsonObject {
                                            put(
                                                "hermes-bots",
                                                buildJsonObject {
                                                    put("title", "Doomie")
                                                    put("accent", "#FF60A5FA")
                                                },
                                            )
                                        },
                                    )
                                },
                                buildJsonObject {
                                    put("name", "coder")
                                    put("display_name", "Code Wizard")
                                    put(
                                        "ui_meta",
                                        buildJsonObject {
                                            put(
                                                "hermes-bots",
                                                buildJsonObject {
                                                    put("title", "Code Wizard")
                                                    put("accent", "#FF22C55E")
                                                    put("buddyShape", "cat")
                                                },
                                            )
                                        },
                                    )
                                },
                            ),
                        ),
                    )
                }
                "groups.list" -> {
                    groupListCalls.incrementAndGet()
                    buildJsonObject {
                        put(
                            "rooms",
                            JsonArray(
                                listOf(
                                    buildJsonObject {
                                        put("room_id", "room-closed")
                                        put("name", "Closed Room")
                                        put("members", JsonArray(listOf(JsonPrimitive("doomie"), JsonPrimitive("coder"))))
                                    },
                                ),
                            ),
                        )
                    }
                }
                "groups.state" -> buildJsonObject {
                    put("room_id", "room-closed")
                    put("name", "Closed Room")
                    put("members", JsonArray(listOf(JsonPrimitive("doomie"), JsonPrimitive("coder"))))
                    put(
                        "driver_status",
                        buildJsonObject {
                            put("working", false)
                            put("last_error", "Previous timeout")
                            put(
                                "pending_actions",
                                JsonArray(
                                    listOf(
                                        buildJsonObject {
                                            put("kind", "retry")
                                            put("member_id", "coder")
                                            put("task_id", "task-closed-1")
                                            put("execution_generation", 2)
                                        },
                                    ),
                                ),
                            )
                        },
                    )
                }
                "groups.log" -> buildJsonObject { put("events", JsonArray(closedRoomLogEvents)) }
                else -> null
            }
        }

        val repo = createRepository()
        repo.connectWithToken(server.baseUrl, "tok-groups-preserve")
        awaitUntil {
            repo.state.value.connectionState is ConnectionState.Connected &&
                repo.state.value.groups.any { it.id == "room-closed" } &&
                repo.state.value.agents.firstOrNull { it.id == "coder" }?.accentHex == 0xFF22C55EL
        }

        // Open once to populate pausedDiscussionEventId, pendingGroupRetries, groupLastError on group-closed,
        // then create another repository or test directly with closed session by removing open session via GroupsChanged check:
        repo.openGroupSession("room-closed")
        awaitUntil {
            repo.state.value.groups.first { it.id == "room-closed" }.pausedDiscussionEventId == "evt-closed-pause"
        }

        val seededGroup = repo.state.value.groups.first { it.id == "room-closed" }.copy(
            unreadCount = 3,
            pausedDiscussionEventId = "evt-closed-pause",
            pendingGroupRetries = listOf(
                GroupPendingRetryAction(
                    memberId = "coder",
                    taskId = "task-closed-1",
                    executionGeneration = 2L,
                ),
            ),
            groupLastError = "Previous timeout",
        )
        val seededAgents = repo.state.value.agents
        repo.close()

        // Clear cached sessions so room-closed is catalog-only (NOT an open session) in repoClosed
        localCache.clearForServerSwitch()
        localCache.replaceCatalog(
            agents = seededAgents,
            groups = listOf(seededGroup),
            projects = emptyList(),
        )

        val prefs2 = createTempPreferencesStore()
        val vault2 = InMemoryTokenVault()
        val repoClosed = createRepository(prefs = prefs2, tokenVault = vault2)
        awaitUntil {
            repoClosed.state.value.isHydrated &&
                repoClosed.state.value.groups.any { it.id == "room-closed" && it.pausedDiscussionEventId == "evt-closed-pause" }
        }

        repoClosed.connectWithToken(server.baseUrl, "tok-groups-preserve")
        awaitUntil {
            repoClosed.state.value.connectionState is ConnectionState.Connected &&
                repoClosed.state.value.groups.any { it.id == "room-closed" }
        }
        // Emit groups.changed while room-closed is NOT an open session
        assertFalse(repoClosed.state.value.sessions.containsKey("group:room-closed"))
        val callsBeforeGroupsChanged = groupListCalls.get()
        server.sendWsText("""{"jsonrpc":"2.0","method":"groups.changed","params":{"room_ids":["room-closed"]}}""")
        awaitUntil { groupListCalls.get() > callsBeforeGroupsChanged }
        delay(50)

        val preserved = repoClosed.state.value.groups.first { it.id == "room-closed" }
        assertEquals(3, preserved.unreadCount)
        assertEquals("evt-closed-pause", preserved.pausedDiscussionEventId)
        assertEquals("Previous timeout", preserved.groupLastError)
        assertEquals(1, preserved.pendingGroupRetries.size)
        val coderStatus = preserved.memberStatuses.first { it.agentId == "coder" }
        assertEquals("Code Wizard", coderStatus.displayName)
        assertEquals(0xFF22C55EL, coderStatus.accentHex)
        assertEquals(BuddyShape.CAT, coderStatus.buddyShape)
    }

    @Test
    fun `steerSession with staged images attaches both images, clears shelf, and strips raw markers from backend prompt`() = runBlocking {
        val server = startFakeGatewayServer()
        val attachedFilenames = java.util.concurrent.CopyOnWriteArrayList<String>()
        val steeredTexts = java.util.concurrent.CopyOnWriteArrayList<String>()
        server.customRpcHandler = { method, params ->
            when (method) {
                "image.attach_bytes" -> {
                    val fn = params?.get("filename")?.jsonPrimitive?.contentOrNull.orEmpty()
                    attachedFilenames.add(fn)
                    buildJsonObject { put("ok", true) }
                }
                "session.steer" -> {
                    val txt = params?.get("text")?.jsonPrimitive?.contentOrNull.orEmpty()
                    steeredTexts.add(txt)
                    buildJsonObject { put("ok", true) }
                }
                else -> null
            }
        }

        val repo = createRepository()
        repo.connectWithToken(server.baseUrl, "tok-steer-images")
        awaitUntil {
            repo.state.value.connectionState is ConnectionState.Connected &&
                repo.state.value.agents.isNotEmpty()
        }
        val agent = repo.state.value.agents.first()
        val openedSession = repo.openAgentSession(agent.id)
        val sessionKey = "agent:${agent.id}"
        awaitUntil { repo.state.value.sessions[sessionKey] != null }
        assertNotNull(openedSession)

        // Stage 2 images into the composer shelf
        repo.stageImageAttachment(sessionKey, "shot1.jpg", "image/jpeg", byteArrayOf(1, 2, 3, 4), null)
        repo.stageImageAttachment(sessionKey, "shot2.png", "image/png", byteArrayOf(5, 6, 7, 8), null)
        assertEquals(2, repo.state.value.sessions[sessionKey]?.stagedAttachments?.size)

        // Send as Steer with inline ⟦1⟧ ⟦2⟧ markers while busy
        repo.steerSession(sessionKey, "Compare ⟦1⟧ and ⟦2⟧ please")

        // Immediately clears shelf and attaches both images onto the sent steer bubble
        val afterSend = repo.state.value.sessions[sessionKey]!!
        assertTrue(
            "Composer attachment shelf must clear immediately after Steer send",
            afterSend.stagedAttachments.isEmpty(),
        )
        val steerMsg = afterSend.messages.last { it.isSteer }
        assertEquals(2, steerMsg.attachments.size)

        // Backend receives both image attachments AND clean text with zero raw ⟦N⟧ Unicode markers
        awaitUntil { steeredTexts.isNotEmpty() }
        assertEquals(listOf("shot1.jpg", "shot2.png"), attachedFilenames.toList())
        val sentBackendText = steeredTexts.first()
        assertFalse("Backend steer prompt must not leak raw ⟦ markers: $sentBackendText", sentBackendText.contains('⟦'))
        assertFalse("Backend steer prompt must not leak raw ⟧ markers: $sentBackendText", sentBackendText.contains('⟧'))
        assertEquals("Compare and please", sentBackendText)

        // Wait for steer send to settle and verify preview files on disk were NOT deleted by outbox cleanup
        awaitUntil {
            repo.state.value.sessions[sessionKey]?.messages?.lastOrNull { it.isSteer }?.isPendingSend == false
        }
        val settledSteer = repo.state.value.sessions[sessionKey]!!.messages.last { it.isSteer }
        settledSteer.attachments.forEach { att ->
            val previewPath = att.localFilePath
            assertNotNull("Steer attachment should retain local preview file path", previewPath)
            assertTrue("Steer preview image file must remain on disk after sync", File(previewPath!!).isFile)
        }

        // E2E-BUG-01b: Simulate server history reconciliation returning stripped text with NO attachment metadata
        val serverReconciled = listOf(
            dev.hermes.android.core.model.ChatMessage(
                id = "srv-steer-1",
                author = MessageAuthor.USER,
                text = sentBackendText,
                timestampLabel = "01:10",
                attachments = emptyList(),
                isSteer = false,
                seq = 12L,
            ),
        )
        val merged = HermesRepository.mergeServerMessagesWithLocal(
            local = repo.state.value.sessions[sessionKey]!!.messages,
            server = serverReconciled,
        )
        val reconciledSteer = merged.first { it.id == "srv-steer-1" }
        assertTrue("Reconciled Steer message must preserve isSteer flag", reconciledSteer.isSteer)
        assertEquals(
            "Reconciled Steer message must preserve BOTH staged images even when server omits attachment metadata",
            2,
            reconciledSteer.attachments.size,
        )
        assertEquals("Compare ⟦1⟧ and ⟦2⟧ please", reconciledSteer.text)
        assertNotNull(reconciledSteer.attachments[0].previewUri)
        assertNotNull(reconciledSteer.attachments[1].previewUri)
    }

    @Test
    fun `groups approve sends non-zero executionGeneration and taskId from pending_actions`() = runBlocking {
        val server = startFakeGatewayServer()
        server.customRpcHandler = { method, _ ->
            when (method) {
                "groups.list" -> buildJsonObject {
                    put(
                        "rooms",
                        JsonArray(
                            listOf(
                                buildJsonObject {
                                    put("room_id", "room-ap")
                                    put("name", "Approval Room")
                                    put("members", JsonArray(listOf(JsonPrimitive("doomie"), JsonPrimitive("coder"))))
                                },
                            ),
                        ),
                    )
                }
                "groups.state" -> buildJsonObject {
                    put("room_id", "room-ap")
                    put("name", "Approval Room")
                    put("members", JsonArray(listOf(JsonPrimitive("doomie"), JsonPrimitive("coder"))))
                    put(
                        "driver_status",
                        buildJsonObject {
                            put("working", true)
                            put("blocked", true)
                            put(
                                "pending_actions",
                                JsonArray(
                                    listOf(
                                        buildJsonObject {
                                            put("kind", "approval")
                                            put("member_id", "coder")
                                            put("task_id", "task-ap-77")
                                            put("execution_generation", 3)
                                            put("request_id", "apr-grp-1")
                                            put("session_id", "sess-room-ap-coder")
                                        },
                                    ),
                                ),
                            )
                        },
                    )
                }
                "groups.log" -> buildJsonObject { put("events", JsonArray(emptyList())) }
                else -> null
            }
        }

        val repo = createRepository()
        repo.connectWithToken(server.baseUrl, "tok-grp-approve")
        awaitUntil {
            repo.state.value.connectionState is ConnectionState.Connected &&
                repo.state.value.groups.any { it.id == "room-ap" }
        }

        repo.openGroupSession("room-ap")
        awaitUntil { repo.state.value.sessions.containsKey("group:room-ap") }

        server.sendWsText(
            """
            {
              "jsonrpc":"2.0",
              "id":"rpc-grp-ap",
              "method":"approval",
              "params":{
                "request_id":"apr-grp-1",
                "session_id":"room-ap",
                "member_id":"coder",
                "tool_name":"bash",
                "command":"ls -la",
                "risk":"medium"
              }
            }
            """.trimIndent(),
        )
        awaitUntil { repo.state.value.sessions["group:room-ap"]?.pendingApproval != null }

        repo.respondApproval("group:room-ap", ApprovalChoice.SESSION)
        awaitUntil {
            server.outboundWsJson.any { (it["method"] as? JsonPrimitive)?.contentOrNull == "groups.approve" }
        }

        val approveParams = server.outboundWsJson.last {
            (it["method"] as? JsonPrimitive)?.contentOrNull == "groups.approve"
        }["params"]!!.jsonObject
        assertEquals("room-ap", (approveParams["room_id"] as JsonPrimitive).content)
        assertEquals("coder", (approveParams["member_id"] as JsonPrimitive).content)
        assertEquals("task-ap-77", (approveParams["task_id"] as JsonPrimitive).content)
        assertEquals("3", approveParams["execution_generation"]!!.jsonPrimitive.content)
        assertEquals("once", (approveParams["choice"] as JsonPrimitive).content)
        assertEquals("apr-grp-1", (approveParams["request_id"] as JsonPrimitive).content)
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
            mainDispatcher = Dispatchers.Unconfined,
            notificationHandler = notificationHandler,
        ).also { reposToClose += it }
    }

    private fun startFakeGatewayServer(): FakeGatewayServer =
        FakeGatewayServer().also { serversToClose += it }

    @Test
    fun `streaming delta burst coalesces into isolated liveStreams without per-token AppUiState copies and settles losslessly`() = runBlocking {
        val server = startFakeGatewayServer()
        val repo = createRepository()

        repo.connectWithToken(server.baseUrl, "tok-coalesce")
        awaitUntil {
            repo.state.value.connectionState is ConnectionState.Connected &&
                repo.state.value.agents.isNotEmpty()
        }
        repo.setStreamRepliesLive(true)
        repo.openAgentSession("doomie")
        val doomieKey = TestFixtures.agentSessionKey("doomie")
        awaitUntil { repo.state.value.sessions[doomieKey] != null }

        // Start turn -> Thinking
        server.sendWsText(
            """{"jsonrpc":"2.0","method":"session.event","params":{"session_id":"sess-doomie","seq":10,"type":"message.start","payload":{}}}""",
        )
        awaitUntil {
            repo.state.value.sessions[doomieKey]?.isStreaming == true &&
                repo.liveStreams.value["sess-doomie"]?.isThinking == true
        }

        // Count root AppUiState emissions while firing a rapid burst of 40 single-token deltas
        var stateEmissionsDuringBurst = 0
        val countJob = launch(Dispatchers.Unconfined) {
            repo.state.collect { stateEmissionsDuringBurst++ }
        }
        stateEmissionsDuringBurst = 0

        val expectedBuilder = StringBuilder()
        for (i in 1..40) {
            val tok = "tok$i "
            expectedBuilder.append(tok)
            server.sendWsText(
                """{"jsonrpc":"2.0","method":"session.event","params":{"session_id":"sess-doomie","seq":${10 + i},"type":"message.delta","payload":{"delta":"$tok"}}}""",
            )
        }
        val expectedFull = expectedBuilder.toString()

        // Wait for coalesced liveStreams flow to deliver the complete burst
        awaitUntil {
            repo.liveStreams.value["sess-doomie"]?.text == expectedFull
        }
        val liveSnap = repo.liveStreams.value["sess-doomie"]!!
        assertFalse("First visible delta must immediately exit Thinking state", liveSnap.isThinking)
        assertEquals(BuddyMood.SPEAKING, liveSnap.mood)

        // Root AppUiState must NOT have copied 40 times during the rapid 40-token burst!
        assertTrue(
            "Expected isolated streaming to emit far fewer than 40 AppUiState copies, got $stateEmissionsDuringBurst",
            stateEmissionsDuringBurst <= 10,
        )
        countJob.cancel()

        // Complete with blank event.text to prove buffered deltas are drained losslessly into final settled message
        server.sendWsText(
            """{"jsonrpc":"2.0","method":"session.event","params":{"session_id":"sess-doomie","seq":51,"type":"message.complete","payload":{"text":""}}}""",
        )
        awaitUntil { repo.state.value.sessions[doomieKey]?.isStreaming == false }

        assertNull("liveStreams entry must clear on MessageComplete", repo.liveStreams.value["sess-doomie"])
        val settled = repo.state.value.sessions[doomieKey]!!
        assertEquals(BuddyMood.HAPPY, settled.activeMood)
        assertEquals(expectedFull, settled.messages.last().text)
        assertFalse(settled.messages.last().isStreaming)
    }

    @Test
    fun `tool-call to text and non-live streaming turns transition Thinking cleanly without stalling`() = runBlocking {
        val server = startFakeGatewayServer()
        val repo = createRepository()

        repo.connectWithToken(server.baseUrl, "tok-handoff")
        awaitUntil {
            repo.state.value.connectionState is ConnectionState.Connected &&
                repo.state.value.agents.isNotEmpty()
        }
        repo.setStreamRepliesLive(false)
        repo.openAgentSession("doomie")
        val doomieKey = TestFixtures.agentSessionKey("doomie")
        awaitUntil { repo.state.value.sessions[doomieKey] != null }

        // Turn 1 (non-live mode): MessageStart -> ToolStart -> ToolComplete -> MessageDelta -> MessageComplete
        server.sendWsText(
            """{"jsonrpc":"2.0","method":"session.event","params":{"session_id":"sess-doomie","seq":1,"type":"message.start","payload":{}}}""",
        )
        awaitUntil { repo.state.value.sessions[doomieKey]?.activeMood == BuddyMood.THINKING }

        server.sendWsText(
            """{"jsonrpc":"2.0","method":"tool.start","params":{"session_id":"sess-doomie","seq":2,"tool_id":"t-h1","name":"read_file","preview":"ChatScreen.kt"}}""",
        )
        awaitUntil { repo.state.value.sessions[doomieKey]?.activeMood == BuddyMood.USING_TOOL }

        server.sendWsText(
            """{"jsonrpc":"2.0","method":"tool.complete","params":{"session_id":"sess-doomie","seq":3,"tool_id":"t-h1","summary":"Read 120 lines","duration_s":0.2}}""",
        )
        awaitUntil {
            val s = repo.state.value.sessions[doomieKey]
            s != null && s.activeToolLabel == null && s.activeMood == BuddyMood.THINKING
        }

        server.sendWsText(
            """{"jsonrpc":"2.0","method":"session.event","params":{"session_id":"sess-doomie","seq":4,"type":"message.delta","payload":{"delta":"Fixed "}}}""",
        )
        server.sendWsText(
            """{"jsonrpc":"2.0","method":"session.event","params":{"session_id":"sess-doomie","seq":5,"type":"message.delta","payload":{"delta":"both bugs."}}}""",
        )
        awaitUntil { repo.state.value.sessions[doomieKey]?.activeMood == BuddyMood.SPEAKING }

        server.sendWsText(
            """{"jsonrpc":"2.0","method":"session.event","params":{"session_id":"sess-doomie","seq":6,"type":"message.complete","payload":{"text":"Fixed both bugs."}}}""",
        )
        awaitUntil { repo.state.value.sessions[doomieKey]?.isStreaming == false }

        val finalSession = repo.state.value.sessions[doomieKey]!!
        assertEquals(BuddyMood.HAPPY, finalSession.activeMood)
        assertNull(finalSession.activeToolLabel)
        assertNull(repo.liveStreams.value["sess-doomie"])
        val finalMsg = finalSession.messages.last()
        assertFalse(finalMsg.isStreaming)
        assertEquals("Fixed both bugs.", finalMsg.text)
        assertTrue(finalMsg.toolSteps.single().let { !it.isRunning && it.name == "read_file" })
    }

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
    var customRpcErrorHandler: ((method: String, params: JsonObject?) -> Pair<Int, String>?)? = null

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
            } else if (headers["transfer-encoding"]?.contains("chunked", ignoreCase = true) == true) {
                while (true) {
                    val sizeLine = readHttpLine(input).substringBefore(';').trim()
                    val chunkSize = sizeLine.toIntOrNull(16) ?: break
                    if (chunkSize == 0) {
                        readHttpLine(input)
                        break
                    }
                    readExact(input, chunkSize)
                    readHttpLine(input)
                }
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
                "/api/chat/file-upload" ->
                    """{"ok":true,"path":"/tmp/staged/notes.txt","size":16}"""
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
        val obj = runCatching { HermesJson.decodeFromString<JsonObject>(text) }.getOrNull()
        if (obj != null) {
            outboundWsJson += obj
        }
        outboundWsFrames += text
        if (obj == null) return

        val method = (obj["method"] as? JsonPrimitive)?.contentOrNull ?: return
        val idNum = (obj["id"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: return
        val paramsObj = obj["params"] as? JsonObject
        val customError = customRpcErrorHandler?.invoke(method, paramsObj)
        if (customError != null) {
            val errReply = buildJsonObject {
                put("jsonrpc", "2.0")
                put("id", idNum)
                put(
                    "error",
                    buildJsonObject {
                        put("code", customError.first)
                        put("message", customError.second)
                    },
                )
            }.toString()
            writeWsFrame(out, opcode = 0x1, payload = errReply.toByteArray(StandardCharsets.UTF_8))
            return
        }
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
            "session.create" -> buildJsonObject {
                put("session_id", "sess-created-1")
                put("stored_session_id", "sess-created-1")
            }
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
