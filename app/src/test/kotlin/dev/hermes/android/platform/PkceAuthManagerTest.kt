package dev.hermes.android.platform

import android.content.Context
import dev.hermes.android.core.model.AuthMode
import dev.hermes.android.core.model.AuthSession
import dev.hermes.android.core.protocol.HermesHttpClient
import dev.hermes.android.security.InMemoryTokenVault
import dev.hermes.android.security.PkceAuthManager
import dev.hermes.android.security.VaultTokenProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
class PkceAuthManagerTest {

    @Test
    fun `loopback PKCE flow validates state, exchanges code, and persists rotated refresh token`() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val vault = InMemoryTokenVault()

        // Local HTTP server standing in for Hermes Gateway /auth/native/token & /auth/native/refresh
        val gatewayServer = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
        val executor = Executors.newSingleThreadExecutor()
        var refreshCalls = 0
        val serverFuture = executor.submit {
            while (!gatewayServer.isClosed) {
                val client = runCatching { gatewayServer.accept() }.getOrNull() ?: break
                client.use { sock ->
                    val reader = BufferedReader(InputStreamReader(sock.getInputStream(), StandardCharsets.UTF_8))
                    val reqLine = reader.readLine().orEmpty()
                    var contentLength = 0
                    while (true) {
                        val h = reader.readLine() ?: break
                        if (h.isEmpty()) break
                        if (h.startsWith("Content-Length:", ignoreCase = true)) {
                            contentLength = h.substringAfter(':').trim().toIntOrNull() ?: 0
                        }
                    }
                    val bodyChars = CharArray(contentLength)
                    var read = 0
                    while (read < contentLength) {
                        val r = reader.read(bodyChars, read, contentLength - read)
                        if (r < 0) break
                        read += r
                    }
                    val jsonResponse = when {
                        reqLine.contains("/auth/native/token") -> {
                            """{"access_token":"pkce_acc_1","refresh_token":"pkce_ref_1","token_type":"Bearer","expires_at":1800000000,"provider":"nous"}"""
                        }
                        reqLine.contains("/auth/native/refresh") -> {
                            refreshCalls++
                            """{"access_token":"pkce_acc_2","refresh_token":"pkce_ref_rotated_2","token_type":"Bearer","expires_at":1800003600,"provider":"nous"}"""
                        }
                        else -> "{}"
                    }
                    val bytes = jsonResponse.toByteArray(StandardCharsets.UTF_8)
                    val httpResp = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                    sock.getOutputStream().write(httpResp.toByteArray(StandardCharsets.UTF_8))
                    sock.getOutputStream().write(bytes)
                    sock.getOutputStream().flush()
                }
            }
        }

        val httpClient = HermesHttpClient()
        try {
            val manager = PkceAuthManager(
                httpClient = httpClient,
                tokenVault = vault,
                mainDispatcher = Dispatchers.Unconfined,
                loopbackTimeoutMs = 5_000,
                customTabLauncher = { _, uri ->
                    // Simulate Custom Tab redirecting back to literal 127.0.0.1 callback with matching state
                    val redirectUri = uri.getQueryParameter("redirect_uri")!!
                    val state = uri.getQueryParameter("state")!!
                    Thread {
                        val conn = URL("$redirectUri?code=auth_code_xyz&state=$state").openConnection() as HttpURLConnection
                        conn.requestMethod = "GET"
                        assertEquals(200, conn.responseCode)
                        conn.disconnect()
                    }.start()
                },
            )

            val baseUrl = "http://127.0.0.1:${gatewayServer.localPort}"
            val result = manager.authorizeWithCustomTab(
                context = context,
                serverUrl = baseUrl,
                provider = "nous",
            )
            assertTrue(result.isSuccess)
            val session = result.getOrThrow()
            assertEquals(AuthMode.OAUTH_PKCE, session.mode)
            assertEquals("pkce_acc_1", session.accessToken)
            assertEquals("pkce_ref_1", session.refreshToken)
            assertEquals(session, vault.getAuthSession())

            // Test Mutex-protected refreshNativeToken and VaultTokenProvider integration
            val tokenProvider = VaultTokenProvider(vault, manager)
            assertEquals("pkce_acc_1", tokenProvider.currentAccessToken())

            val rotatedToken = tokenProvider.refreshAccessToken()
            assertEquals("pkce_acc_2", rotatedToken)
            assertEquals(1, refreshCalls)
            assertEquals("pkce_ref_rotated_2", vault.getAuthSession()?.refreshToken)
        } finally {
            gatewayServer.close()
            serverFuture.cancel(true)
            executor.shutdownNow()
            httpClient.close()
        }
    }

    @Test
    fun `loopback PKCE rejects mismatched state and cancelPendingAuth aborts cleanly`() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val vault = InMemoryTokenVault()
        val httpClient = HermesHttpClient()

        try {
            // 1. State mismatch rejection
            val mismatchManager = PkceAuthManager(
                httpClient = httpClient,
                tokenVault = vault,
                mainDispatcher = Dispatchers.Unconfined,
                loopbackTimeoutMs = 5_000,
                customTabLauncher = { _, uri ->
                    val redirectUri = uri.getQueryParameter("redirect_uri")!!
                    Thread {
                        val conn = URL("$redirectUri?code=abc&state=wrong-state").openConnection() as HttpURLConnection
                        conn.requestMethod = "GET"
                        conn.responseCode
                        conn.disconnect()
                    }.start()
                },
            )

            val mismatchResult = mismatchManager.authorizeWithCustomTab(
                context = context,
                serverUrl = "https://hermes.example:9120",
                provider = "nous",
            )
            assertTrue(mismatchResult.isFailure)
            assertTrue(mismatchResult.exceptionOrNull() is SecurityException)
            assertNull(vault.getAuthSession())

            // 2. Cancel pending auth (Custom Tab dismissed by user)
            var managerRef: PkceAuthManager? = null
            val cancelManager = PkceAuthManager(
                httpClient = httpClient,
                tokenVault = vault,
                mainDispatcher = Dispatchers.Unconfined,
                loopbackTimeoutMs = 15_000,
                customTabLauncher = { _, _ ->
                    Thread {
                        Thread.sleep(80)
                        managerRef?.cancelPendingAuth()
                    }.start()
                },
            )
            managerRef = cancelManager

            val cancelJob = async {
                cancelManager.authorizeWithCustomTab(
                    context = context,
                    serverUrl = "https://hermes.example:9120",
                    provider = "nous",
                )
            }
            val cancelResult = cancelJob.await()
            assertTrue(cancelResult.isFailure)
            assertNotNull(cancelResult.exceptionOrNull())
        } finally {
            httpClient.close()
        }
    }

    @Test
    fun `refreshNativeToken returns null when no refresh token is stored`() = runBlocking {
        val vault = InMemoryTokenVault()
        vault.saveAuthSession(
            AuthSession(
                serverUrl = "https://hermes.example:9120",
                mode = AuthMode.SESSION_TOKEN,
                accessToken = "static-tok",
                refreshToken = null,
            ),
        )
        val httpClient = HermesHttpClient()
        try {
            val manager = PkceAuthManager(httpClient, vault)
            assertNull(manager.refreshNativeToken())
        } finally {
            httpClient.close()
        }
    }
}
