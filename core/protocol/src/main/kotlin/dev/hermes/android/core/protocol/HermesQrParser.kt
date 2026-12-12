package dev.hermes.android.core.protocol

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class HermesPairingPayload(
    val serverUrl: String,
    val bearerToken: String? = null,
    val authMode: String? = null,
    val label: String? = null,
)

/**
 * Parses QR code payloads for quick Hermes Gateway (:9120) pairing:
 * 1. JSON objects: {"url":"...","token":"..."}, {"gateway_url":"...","session_token":"..."},
 *    {"server":"...","bearer_token":"..."}
 * 2. Custom URI schemes: hermes://pair?url=...&token=..., hermes://connect?...
 * 3. Direct HTTP/HTTPS URLs: https://your-hermes-host:9120 or https://your-hermes-host:9120/?token=...
 */
object HermesQrParser {
    private val ALLOWED_SCHEMES = setOf("http", "https", "ws", "wss")

    fun parse(rawInput: String): HermesPairingPayload? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        // 1. JSON pairing object
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            return parseJsonPayload(trimmed)
        }

        // 2. Custom URI scheme (hermes://pair?... or hermes://connect?...)
        if (trimmed.startsWith("hermes://", ignoreCase = true)) {
            return parseCustomUri(trimmed)
        }

        // 3. Direct URL (https://..., http://..., wss://..., ws://...)
        if (trimmed.contains("://")) {
            return parseDirectUrl(trimmed)
        }

        return null
    }

    private fun parseJsonPayload(raw: String): HermesPairingPayload? {
        val obj = runCatching {
            HermesJson.parseToJsonElement(raw) as? JsonObject
        }.getOrNull() ?: return null

        val rawUrl = obj.firstString("url", "gateway_url", "server", "server_url", "host")
            ?: return null
        val token = obj.firstString("token", "session_token", "bearer_token", "access_token")
        val authMode = obj.firstString("auth", "auth_mode")
        val label = obj.firstString("label", "name")

        val sanitized = sanitizeServerUrl(rawUrl) ?: return null
        return HermesPairingPayload(
            serverUrl = sanitized.first,
            bearerToken = token?.takeIf { it.isNotBlank() } ?: sanitized.second,
            authMode = authMode,
            label = label,
        )
    }

    private fun parseCustomUri(raw: String): HermesPairingPayload? {
        val uri = runCatching { URI(raw) }.getOrNull() ?: return null
        val action = uri.host?.lowercase() ?: ""
        if (action !in setOf("pair", "connect", "setup", "login")) return null

        val queryParams = parseQueryParams(uri.rawQuery)
        val rawUrl = queryParams.firstValue("url", "gateway_url", "server", "server_url", "host")
            ?: return null
        val token = queryParams.firstValue("token", "session_token", "bearer_token", "access_token")
        val authMode = queryParams.firstValue("auth", "auth_mode")
        val label = queryParams.firstValue("label", "name")

        val sanitized = sanitizeServerUrl(rawUrl) ?: return null
        return HermesPairingPayload(
            serverUrl = sanitized.first,
            bearerToken = token?.takeIf { it.isNotBlank() } ?: sanitized.second,
            authMode = authMode,
            label = label,
        )
    }

    private fun parseDirectUrl(raw: String): HermesPairingPayload? {
        val sanitized = sanitizeServerUrl(raw) ?: return null
        return HermesPairingPayload(
            serverUrl = sanitized.first,
            bearerToken = sanitized.second,
        )
    }

    /**
     * Validates scheme & host, strips `/api/ws` or query string into a clean base URL,
     * and extracts any `?token=` / `?session_token=` parameter if embedded.
     */
    private fun sanitizeServerUrl(raw: String): Pair<String, String?>? {
        val candidate = raw.trim()
        val withScheme = if (candidate.contains("://")) candidate else "https://$candidate"
        val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme !in ALLOWED_SCHEMES) return null

        val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
        val normalizedScheme = when (scheme) {
            "ws" -> "http"
            "wss" -> "https"
            else -> scheme
        }

        val queryParams = parseQueryParams(uri.rawQuery)
        val embeddedToken = queryParams.firstValue("token", "session_token", "bearer_token")

        val rawPath = uri.path.orEmpty()
            .removeSuffix("/api/ws")
            .removeSuffix("/api/health")
            .trimEnd('/')

        val portPart = if (uri.port > 0) ":${uri.port}" else ""
        val cleanUrl = "$normalizedScheme://$host$portPart$rawPath"
        return cleanUrl to embeddedToken
    }

    private fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val map = linkedMapOf<String, String>()
        rawQuery.split("&").forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val key = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8.name())
                val value = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8.name())
                if (value.isNotBlank()) {
                    map[key.lowercase()] = value
                }
            }
        }
        return map
    }

    private fun JsonObject.firstString(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { key ->
            (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        }

    private fun Map<String, String>.firstValue(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { key -> this[key.lowercase()]?.trim()?.takeIf { it.isNotEmpty() } }
}
