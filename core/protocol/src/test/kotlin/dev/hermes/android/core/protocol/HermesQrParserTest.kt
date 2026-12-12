package dev.hermes.android.core.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HermesQrParserTest {

    @Test
    fun `parses JSON pairing payloads across supported key aliases`() {
        val standard = HermesQrParser.parse(
            """{"url":"https://your-hermes-host:9120","token":"tok_abc123","auth":"token"}""",
        )!!
        assertEquals("https://your-hermes-host:9120", standard.serverUrl)
        assertEquals("tok_abc123", standard.bearerToken)
        assertEquals("token", standard.authMode)

        val gatewayAlias = HermesQrParser.parse(
            """{"gateway_url":"https://your-hermes-host:9120/","session_token":"sess_xyz"}""",
        )!!
        assertEquals("https://your-hermes-host:9120", gatewayAlias.serverUrl)
        assertEquals("sess_xyz", gatewayAlias.bearerToken)

        val serverAlias = HermesQrParser.parse(
            """{"server":"https://hermes.example.com:9120","bearer_token":"br_999","label":"Home"}""",
        )!!
        assertEquals("https://hermes.example.com:9120", serverAlias.serverUrl)
        assertEquals("br_999", serverAlias.bearerToken)
        assertEquals("Home", serverAlias.label)
    }

    @Test
    fun `parses hermes custom URI schemes`() {
        val pair = HermesQrParser.parse(
            "hermes://pair?url=https%3A%2F%2Fyour-hermes-host%3A9120&token=qr_tok_1",
        )!!
        assertEquals("https://your-hermes-host:9120", pair.serverUrl)
        assertEquals("qr_tok_1", pair.bearerToken)

        val connect = HermesQrParser.parse(
            "hermes://connect?gateway_url=https%3A%2F%2Fhermes.local%3A9120&session_token=s_42",
        )!!
        assertEquals("https://hermes.local:9120", connect.serverUrl)
        assertEquals("s_42", connect.bearerToken)
    }

    @Test
    fun `parses direct HTTPS URLs with and without embedded token`() {
        val direct = HermesQrParser.parse("https://your-hermes-host:9120")!!
        assertEquals("https://your-hermes-host:9120", direct.serverUrl)
        assertNull(direct.bearerToken)

        val withToken = HermesQrParser.parse("https://your-hermes-host:9120/?token=direct_tok_7")!!
        assertEquals("https://your-hermes-host:9120", withToken.serverUrl)
        assertEquals("direct_tok_7", withToken.bearerToken)

        val fromWs = HermesQrParser.parse("wss://your-hermes-host:9120/api/ws?token=ws_tok")!!
        assertEquals("https://your-hermes-host:9120", fromWs.serverUrl)
        assertEquals("ws_tok", fromWs.bearerToken)
    }

    @Test
    fun `rejects invalid or dangerous non-Hermes QR payloads`() {
        assertNull(HermesQrParser.parse(""))
        assertNull(HermesQrParser.parse("hello world"))
        assertNull(HermesQrParser.parse("javascript:alert(1)"))
        assertNull(HermesQrParser.parse("file:///etc/passwd"))
        assertNull(HermesQrParser.parse("""{"url":"javascript:alert(1)"}"""))
        assertNull(HermesQrParser.parse("hermes://unknown?url=https://your-hermes-host:9120"))
    }
}
