package dev.hermes.android.security

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import dev.hermes.android.core.model.AuthMode
import dev.hermes.android.core.model.AuthSession
import dev.hermes.android.core.protocol.HermesHttpClient
import dev.hermes.android.core.protocol.PkceHelper
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicReference

/**
 * RFC 8252 OAuth 2.0 PKCE authentication manager using a literal IPv4 loopback
 * (`http://127.0.0.1:<ephemeral_port>/callback`) + Chrome Custom Tabs and single-flight
 * refresh-token rotation stored in [TokenVault].
 */
class PkceAuthManager(
    private val httpClient: HermesHttpClient,
    private val tokenVault: TokenVault,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    private val loopbackTimeoutMs: Int = DEFAULT_LOOPBACK_TIMEOUT_MS,
    private val customTabLauncher: (Context, Uri) -> Unit = ::launchCustomTab,
) {
    private val refreshMutex = Mutex()
    private val activeServerSocket = AtomicReference<ServerSocket?>(null)
    @Volatile
    private var cancelledByCaller: Boolean = false

    suspend fun authorizeWithCustomTab(
        context: Context,
        serverUrl: String,
        provider: String,
        onAuthorizeUrlReady: ((redirectUri: String, authorizeUrl: String) -> Unit)? = null,
    ): Result<AuthSession> = withContext(ioDispatcher) {
        runCatching {
            cancelledByCaller = false
            val cleanBaseUrl = HermesHttpClient.normalizeBaseUrl(serverUrl)
            val codeVerifier = PkceHelper.generateCodeVerifier()
            val codeChallenge = PkceHelper.computeS256Challenge(codeVerifier)
            val expectedState = PkceHelper.generateState()

            val serverSocket = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).apply {
                soTimeout = loopbackTimeoutMs
            }
            activeServerSocket.getAndSet(serverSocket)?.closeQuietly()

            val redirectUri = "http://127.0.0.1:${serverSocket.localPort}/callback"
            val authorizeUrl = httpClient.buildPkceAuthorizeUrl(
                baseUrl = cleanBaseUrl,
                provider = provider,
                codeChallenge = codeChallenge,
                redirectUri = redirectUri,
                state = expectedState,
            )

            try {
                onAuthorizeUrlReady?.invoke(redirectUri, authorizeUrl)
                withContext(mainDispatcher) {
                    customTabLauncher(context, Uri.parse(authorizeUrl))
                }

                val callbackParams = awaitLoopbackCallback(serverSocket)
                val error = callbackParams["error"]
                if (!error.isNullOrBlank()) {
                    val desc = callbackParams["error_description"] ?: error
                    throw IllegalStateException("OAuth error: $desc")
                }

                val returnedState = callbackParams["state"]
                if (returnedState != expectedState) {
                    throw SecurityException("OAuth state mismatch; potential CSRF redirect")
                }

                val code = callbackParams["code"]?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("Missing authorization code in loopback callback")

                val tokenResponse = httpClient.exchangePkceCode(
                    baseUrl = cleanBaseUrl,
                    code = code,
                    codeVerifier = codeVerifier,
                    redirectUri = redirectUri,
                    provider = provider,
                )

                val session = AuthSession(
                    serverUrl = cleanBaseUrl,
                    mode = AuthMode.OAUTH_PKCE,
                    accessToken = tokenResponse.accessToken,
                    refreshToken = tokenResponse.refreshToken,
                    providerName = tokenResponse.provider ?: provider,
                    expiresAtEpochSec = tokenResponse.expiresAt,
                )
                tokenVault.saveAuthSession(session)
                session
            } finally {
                activeServerSocket.compareAndSet(serverSocket, null)
                serverSocket.closeQuietly()
            }
        }
    }

    /**
     * Cancels any in-progress loopback callback listener (e.g., when Chrome Custom Tabs is dismissed).
     */
    fun cancelPendingAuth() {
        cancelledByCaller = true
        activeServerSocket.getAndSet(null)?.closeQuietly()
    }

    /**
     * Rotates the OAuth access & refresh token under a [Mutex] and persists the newly rotated
     * `refresh_token` atomically in [TokenVault] (preventing reuse detection errors).
     */
    suspend fun refreshNativeToken(serverUrl: String? = null): AuthSession? = refreshMutex.withLock {
        val current = tokenVault.getAuthSession() ?: return@withLock null
        val refreshToken = current.refreshToken?.takeIf { it.isNotBlank() } ?: return@withLock null
        val effectiveBase = (serverUrl ?: current.serverUrl).takeIf { it.isNotBlank() } ?: return@withLock null

        val refreshed = httpClient.refreshNativeToken(
            baseUrl = effectiveBase,
            refreshToken = refreshToken,
            provider = current.providerName,
        )

        val updated = current.copy(
            serverUrl = HermesHttpClient.normalizeBaseUrl(effectiveBase),
            mode = AuthMode.OAUTH_PKCE,
            accessToken = refreshed.accessToken,
            refreshToken = refreshed.refreshToken?.takeIf { it.isNotBlank() } ?: refreshToken,
            providerName = refreshed.provider ?: current.providerName,
            expiresAtEpochSec = refreshed.expiresAt ?: current.expiresAtEpochSec,
        )
        tokenVault.saveAuthSession(updated)
        updated
    }

    private suspend fun awaitLoopbackCallback(serverSocket: ServerSocket): Map<String, String> =
        withContext(ioDispatcher) {
            while (isActive) {
                val client = try {
                    serverSocket.accept()
                } catch (timeout: SocketTimeoutException) {
                    throw CancellationException("OAuth sign-in timed out after ${loopbackTimeoutMs / 1000}s")
                } catch (socketErr: SocketException) {
                    if (cancelledByCaller || serverSocket.isClosed) {
                        throw CancellationException("OAuth sign-in cancelled")
                    }
                    throw socketErr
                }

                client.use { socket ->
                    socket.soTimeout = 10_000
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))
                    val requestLine = reader.readLine().orEmpty()
                    if (requestLine.contains("favicon.ico")) {
                        writeHttpResponse(socket.getOutputStream(), statusCode = 204, body = "")
                        continue
                    }

                    val params = parseCallbackQueryParams(requestLine)
                    val isError = params.containsKey("error")
                    val html = if (isError) {
                        "<!doctype html><html><body style='background:#0E1117;color:#E8EAEE;font-family:sans-serif;padding:32px'>" +
                            "<h2>Sign-in did not complete</h2><p>You can close this tab and return to Doomie.</p></body></html>"
                    } else {
                        "<!doctype html><html><body style='background:#0E1117;color:#46DCA8;font-family:sans-serif;padding:32px'>" +
                            "<h2>Signed in to Doomie</h2><p style='color:#E8EAEE'>You can close this tab and return to the app.</p></body></html>"
                    }
                    writeHttpResponse(socket.getOutputStream(), statusCode = 200, body = html)
                    return@withContext params
                }
            }
            throw CancellationException("OAuth sign-in cancelled")
        }

    companion object {
        const val DEFAULT_LOOPBACK_TIMEOUT_MS = 120_000

        fun parseCallbackQueryParams(requestLine: String): Map<String, String> {
            // Request line format: "GET /callback?code=abc&state=xyz HTTP/1.1"
            val parts = requestLine.split(' ')
            if (parts.size < 2) return emptyMap()
            val target = parts[1]
            val queryIdx = target.indexOf('?')
            if (queryIdx < 0 || queryIdx == target.lastIndex) return emptyMap()
            val query = target.substring(queryIdx + 1)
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

        private fun writeHttpResponse(
            out: java.io.OutputStream,
            statusCode: Int,
            body: String,
        ) {
            val statusText = if (statusCode == 204) "No Content" else "OK"
            val bodyBytes = body.toByteArray(StandardCharsets.UTF_8)
            val headers = buildString {
                append("HTTP/1.1 $statusCode $statusText\r\n")
                append("Content-Type: text/html; charset=utf-8\r\n")
                append("Content-Length: ${bodyBytes.size}\r\n")
                append("Connection: close\r\n\r\n")
            }
            out.write(headers.toByteArray(StandardCharsets.UTF_8))
            if (bodyBytes.isNotEmpty()) {
                out.write(bodyBytes)
            }
            out.flush()
        }

        private fun ServerSocket.closeQuietly() {
            try {
                close()
            } catch (_: Throwable) {
            }
        }

        fun launchCustomTab(context: Context, uri: Uri) {
            val customTabsIntent = CustomTabsIntent.Builder()
                .setShowTitle(true)
                .build()
            if (context !is Activity) {
                customTabsIntent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            customTabsIntent.launchUrl(context, uri)
        }
    }
}
