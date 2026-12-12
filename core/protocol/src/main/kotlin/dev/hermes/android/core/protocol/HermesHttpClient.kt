package dev.hermes.android.core.protocol

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.url
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json

class HermesHttpClient(
    engine: HttpClientEngine = OkHttp.create(),
) {
    val httpClient: HttpClient = HttpClient(engine) {
        install(ContentNegotiation) {
            json(HermesJson)
        }
        install(WebSockets) {
            pingIntervalMillis = 15_000L
        }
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
        bearerToken: String?,
    ): WsTicketResponse {
        val cleanBase = normalizeBaseUrl(baseUrl)
        return httpClient.post {
            url("$cleanBase/api/auth/ws-ticket")
            if (!bearerToken.isNullOrBlank()) {
                header(HttpHeaders.Authorization, "Bearer $bearerToken")
            }
        }.body()
    }

    fun close() {
        httpClient.close()
    }

    companion object {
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
        ): String {
            val clean = normalizeBaseUrl(baseUrl)
            val wsScheme = when {
                clean.startsWith("https://", ignoreCase = true) -> "wss://" + clean.removePrefix("https://")
                clean.startsWith("http://", ignoreCase = true) -> "ws://" + clean.removePrefix("http://")
                else -> "wss://$clean"
            }
            val normalizedPath = if (path.startsWith("/")) path else "/$path"
            val query = when {
                !ticket.isNullOrBlank() -> "?ticket=$ticket"
                !token.isNullOrBlank() -> "?token=$token"
                else -> ""
            }
            return "$wsScheme$normalizedPath$query"
        }
    }
}
