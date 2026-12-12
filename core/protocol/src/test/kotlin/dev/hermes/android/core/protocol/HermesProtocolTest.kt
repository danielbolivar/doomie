package dev.hermes.android.core.protocol

import dev.hermes.android.core.model.ApprovalChoice
import dev.hermes.android.core.model.RiskLevel
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.encodeToJsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
    fun `parses streaming message delta and reasoning delta events`() {
        val msgFrame = """
            {"jsonrpc":"2.0","method":"session.event","params":{"session_id":"sess-1","seq":12,"type":"message.delta","payload":{"delta":"Hello from Hermes"}}}
        """.trimIndent()
        val reasonFrame = """
            {"jsonrpc":"2.0","method":"session.event","params":{"session_id":"sess-1","seq":11,"type":"reasoning.delta","payload":{"delta":"Checking git status"}}}
        """.trimIndent()

        val msgEvent = HermesEventParser.parseFrame(msgFrame)
        assertTrue(msgEvent is HermesGatewayEvent.MessageDelta)
        assertEquals("Hello from Hermes", (msgEvent as HermesGatewayEvent.MessageDelta).delta)

        val reasonEvent = HermesEventParser.parseFrame(reasonFrame)
        assertTrue(reasonEvent is HermesGatewayEvent.ReasoningDelta)
        assertEquals("Checking git status", (reasonEvent as HermesGatewayEvent.ReasoningDelta).delta)
    }

    @Test
    fun `parses tool start and complete events`() {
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
                "choices": ["once", "session", "always", "deny"]
              }
            }
        """.trimIndent()

        val parsed = HermesEventParser.parseFrame(approvalFrame) as HermesGatewayEvent.ApprovalRequested
        assertEquals("srq-abcdef123456", parsed.request.rpcId)
        assertEquals(RiskLevel.HIGH, parsed.request.risk)
        assertFalse(parsed.request.effectiveSecondaryChoices().contains(ApprovalChoice.ALWAYS))
        assertTrue(parsed.request.effectiveSecondaryChoices().contains(ApprovalChoice.SESSION))
    }

    @Test
    fun `fetches health auth providers and ws ticket via Ktor MockEngine`() = runTest {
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

                "/api/auth/ws-ticket" -> {
                    assertEquals("Bearer test-token", request.headers[HttpHeaders.Authorization])
                    respond(
                        content = """{"ticket":"tk_one_use_123","ttl_seconds":30}""",
                        status = HttpStatusCode.OK,
                        headers = headers,
                    )
                }

                else -> respond("{}", HttpStatusCode.NotFound, headers)
            }
        }

        val client = HermesHttpClient(mockEngine)
        val health = client.fetchHealth("https://your-hermes-host:9120")
        assertTrue(health.ok)
        assertEquals("1.0.2", health.version)

        val providers = client.fetchAuthProviders("https://your-hermes-host:9120")
        assertEquals(1, providers.providers.size)
        assertEquals("nous", providers.providers.first().name)

        val ticket = client.requestWsTicket("https://your-hermes-host:9120", "test-token")
        assertEquals("tk_one_use_123", ticket.ticket)

        assertEquals(
            "wss://your-hermes-host:9120/api/ws?ticket=tk_one_use_123",
            HermesHttpClient.buildWebSocketUrl("https://your-hermes-host:9120", ticket = ticket.ticket),
        )
    }
}
