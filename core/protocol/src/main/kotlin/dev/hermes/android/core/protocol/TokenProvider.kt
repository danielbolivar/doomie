package dev.hermes.android.core.protocol

/**
 * Provides access tokens and coordinates single-flight token refresh on HTTP 401 responses.
 */
interface TokenProvider {
    suspend fun currentAccessToken(): String?
    suspend fun refreshAccessToken(): String?
}
