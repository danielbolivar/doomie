package dev.hermes.android.core.protocol

import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * RFC 7636 PKCE + RFC 8252 literal loopback redirect validation helpers for Hermes native auth.
 */
object PkceHelper {
    private val secureRandom = SecureRandom()
    private val urlEncoder = Base64.getUrlEncoder().withoutPadding()

    fun generateCodeVerifier(byteCount: Int = 32): String {
        require(byteCount in 32..96) { "PKCE verifier byteCount must be between 32 and 96" }
        val bytes = ByteArray(byteCount)
        secureRandom.nextBytes(bytes)
        return urlEncoder.encodeToString(bytes)
    }

    fun computeS256Challenge(codeVerifier: String): String {
        require(codeVerifier.length in 43..128) { "PKCE code_verifier length must be 43..128" }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(codeVerifier.toByteArray(StandardCharsets.US_ASCII))
        return urlEncoder.encodeToString(digest)
    }

    fun generateState(byteCount: Int = 24): String {
        val bytes = ByteArray(byteCount)
        secureRandom.nextBytes(bytes)
        return urlEncoder.encodeToString(bytes)
    }

    /**
     * Enforces RFC 8252 / Hermes Gateway rule: redirect URI MUST use http scheme and literal
     * loopback IP (`127.0.0.1:<port>` or `[::1]:<port>`), never `localhost` or custom schemes.
     */
    fun validateLoopbackRedirectUri(redirectUri: String): URI {
        val uri = runCatching { URI(redirectUri.trim()) }.getOrNull()
            ?: throw IllegalArgumentException("Invalid redirect_uri: $redirectUri")
        val scheme = uri.scheme?.lowercase()
        require(scheme == "http") { "Loopback redirect_uri must use http scheme" }
        val host = uri.host?.lowercase()
        require(host == "127.0.0.1" || host == "[::1]" || host == "::1") {
            "redirect_uri host must be literal 127.0.0.1 or [::1], got: $host"
        }
        require(uri.port in 1..65535) {
            "redirect_uri must specify an explicit loopback port"
        }
        return uri
    }

    fun buildPkceAuthorizeUrl(
        baseUrl: String,
        provider: String,
        codeChallenge: String,
        redirectUri: String,
        state: String,
    ): String {
        validateLoopbackRedirectUri(redirectUri)
        val cleanBase = HermesHttpClient.normalizeBaseUrl(baseUrl)
        return buildString {
            append(cleanBase)
            append("/auth/native/authorize")
            append("?provider=").append(encodeQueryParam(provider))
            append("&code_challenge=").append(encodeQueryParam(codeChallenge))
            append("&code_challenge_method=S256")
            append("&redirect_uri=").append(encodeQueryParam(redirectUri))
            append("&state=").append(encodeQueryParam(state))
        }
    }

    internal fun encodeQueryParam(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")
}
