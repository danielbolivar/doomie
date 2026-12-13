package dev.hermes.android.data

import android.content.Context
import dev.hermes.android.R
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.PortUnreachableException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.CertPathValidatorException
import java.security.cert.CertificateException
import java.util.Locale
import java.util.concurrent.TimeoutException
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import kotlinx.coroutines.TimeoutCancellationException

enum class ErrorCtaAction {
    RETRY,
    REAUTHENTICATE,
    CHECK_SERVER,
}

data class MappedUserError(
    val title: String,
    val message: String,
    val ctaLabel: String? = null,
    val ctaAction: ErrorCtaAction? = null,
)

/**
 * Translates raw network, HTTP, TLS, and gateway RPC errors into human-friendly, localized copy
 * with actionable CTAs. Includes pure-Kotlin fallback strings for JVM unit tests without [Context].
 */
object UserErrorMapper {

    private enum class Category {
        TIMEOUT,
        UNREACHABLE,
        CONNECTION_REFUSED,
        NETWORK_UNAVAILABLE,
        UNAUTHORIZED,
        FORBIDDEN,
        NOT_FOUND,
        RATE_LIMITED,
        SERVER_ERROR,
        INVALID_PARAMS,
        TLS_ERROR,
        UNKNOWN,
    }

    private val CODE_401_REGEX = Regex("""\b401\b""")
    private val CODE_403_REGEX = Regex("""\b403\b""")
    private val CODE_404_REGEX = Regex("""\b404\b""")
    private val CODE_429_REGEX = Regex("""\b429\b""")
    private val CODE_5XX_REGEX = Regex("""\b5\d{2}\b|\b5xx\b""")
    private val CODE_4001_REGEX = Regex("""\b4001\b""")
    private val TLS_WORD_REGEX = Regex("""\b(?:ssl|tls)\b""")

    fun map(
        throwable: Throwable,
        context: Context? = null,
    ): MappedUserError = mapThrowableInternal(throwable = throwable, context = context)

    fun map(
        context: Context,
        throwable: Throwable,
    ): MappedUserError = mapThrowableInternal(throwable = throwable, context = context)

    fun map(
        rawMessage: String?,
        errorCode: Int? = null,
        context: Context? = null,
    ): MappedUserError = mapMessageInternal(
        rawMessage = rawMessage,
        errorCode = errorCode,
        context = context,
    )

    fun map(
        context: Context,
        rawMessage: String?,
        errorCode: Int? = null,
    ): MappedUserError = mapMessageInternal(
        rawMessage = rawMessage,
        errorCode = errorCode,
        context = context,
    )

    private fun mapThrowableInternal(
        throwable: Throwable,
        context: Context?,
    ): MappedUserError {
        val causes = collectCauses(throwable)
        val combinedMessages = causes
            .mapNotNull { it.message?.trim()?.takeIf { msg -> msg.isNotEmpty() } }
            .joinToString(" | ")
        val category = classify(causes = causes, rawMessage = combinedMessages, errorCode = null)
        return buildMappedError(category = category, context = context)
    }

    private fun mapMessageInternal(
        rawMessage: String?,
        errorCode: Int?,
        context: Context?,
    ): MappedUserError {
        val category = classify(
            causes = emptyList(),
            rawMessage = rawMessage.orEmpty(),
            errorCode = errorCode,
        )
        return buildMappedError(category = category, context = context)
    }

    private fun collectCauses(root: Throwable): List<Throwable> {
        val seen = LinkedHashSet<Throwable>()
        var current: Throwable? = root
        while (current != null && seen.size < 16 && seen.add(current)) {
            current = current.cause
        }
        return seen.toList()
    }

    private fun classify(
        causes: List<Throwable>,
        rawMessage: String,
        errorCode: Int?,
    ): Category {
        when (errorCode) {
            4001 -> return Category.INVALID_PARAMS
            401 -> return Category.UNAUTHORIZED
            403 -> return Category.FORBIDDEN
            404 -> return Category.NOT_FOUND
            429 -> return Category.RATE_LIMITED
            in 500..599 -> return Category.SERVER_ERROR
        }

        val normalized = rawMessage.trim().lowercase(Locale.ROOT)

        // Check cause chain exception types (most specific first; timeouts before ConnectException
        // because Ktor's ConnectTimeoutException can subclass ConnectException).
        for (cause in causes) {
            when (cause) {
                is SSLHandshakeException,
                is SSLPeerUnverifiedException,
                is SSLException,
                is CertificateException,
                is CertPathValidatorException,
                -> return Category.TLS_ERROR

                is SocketTimeoutException,
                is TimeoutCancellationException,
                is TimeoutException,
                -> return Category.TIMEOUT
            }
            val className = cause::class.java.name.lowercase(Locale.ROOT)
            if ("timeout" in className) {
                return Category.TIMEOUT
            }
            if ("ssl" in className || "certificate" in className || "certpath" in className) {
                return Category.TLS_ERROR
            }
        }

        for (cause in causes) {
            when (cause) {
                is UnknownHostException -> return Category.UNREACHABLE
                is NoRouteToHostException,
                is PortUnreachableException,
                -> return Category.UNREACHABLE
                is ConnectException -> {
                    return if (isNetworkUnavailableMessage(normalized)) {
                        Category.NETWORK_UNAVAILABLE
                    } else {
                        Category.CONNECTION_REFUSED
                    }
                }
            }
        }

        if (normalized.isEmpty()) {
            return Category.UNKNOWN
        }

        return when {
            "invalid_params" in normalized ||
                "invalid params" in normalized ||
                CODE_4001_REGEX.containsMatchIn(normalized) -> Category.INVALID_PARAMS

            CODE_401_REGEX.containsMatchIn(normalized) ||
                "unauthorized" in normalized ||
                "invalid token" in normalized ||
                "invalid_token" in normalized ||
                "token expired" in normalized ||
                "session expired" in normalized ||
                "authentication required" in normalized ||
                "auth_required" in normalized -> Category.UNAUTHORIZED

            CODE_403_REGEX.containsMatchIn(normalized) ||
                "forbidden" in normalized ||
                "access denied" in normalized -> Category.FORBIDDEN

            CODE_404_REGEX.containsMatchIn(normalized) ||
                "not found" in normalized -> Category.NOT_FOUND

            CODE_429_REGEX.containsMatchIn(normalized) ||
                "too many requests" in normalized ||
                "rate limit" in normalized ||
                "rate_limit" in normalized -> Category.RATE_LIMITED

            CODE_5XX_REGEX.containsMatchIn(normalized) ||
                "internal server error" in normalized ||
                "bad gateway" in normalized ||
                "service unavailable" in normalized -> Category.SERVER_ERROR

            "sslhandshake" in normalized ||
                "sslpeerunverified" in normalized ||
                "sslexception" in normalized ||
                "certificate" in normalized ||
                "certpath" in normalized ||
                "trust anchor" in normalized ||
                "hostname verification" in normalized ||
                "handshake" in normalized ||
                TLS_WORD_REGEX.containsMatchIn(normalized) -> Category.TLS_ERROR

            "sockettimeout" in normalized ||
                "connecttimeout" in normalized ||
                "httprequesttimeout" in normalized ||
                "timed out" in normalized ||
                "timeout" in normalized -> Category.TIMEOUT

            "econnrefused" in normalized ||
                "connection refused" in normalized ||
                "connectexception" in normalized -> Category.CONNECTION_REFUSED

            isNetworkUnavailableMessage(normalized) -> Category.NETWORK_UNAVAILABLE

            "unknownhost" in normalized ||
                "unable to resolve host" in normalized ||
                "nodename nor servname" in normalized ||
                "name or service not known" in normalized ||
                "ehostunreach" in normalized ||
                "no route to host" in normalized ||
                "unreachable" in normalized -> Category.UNREACHABLE

            else -> Category.UNKNOWN
        }
    }

    private fun isNetworkUnavailableMessage(normalized: String): Boolean =
        "enetunreach" in normalized ||
            "enetdown" in normalized ||
            "network is unreachable" in normalized ||
            "network connection unavailable" in normalized ||
            "network unavailable" in normalized ||
            "no internet" in normalized ||
            "no network" in normalized

    private fun buildMappedError(
        category: Category,
        context: Context?,
    ): MappedUserError = when (category) {
        Category.TIMEOUT -> MappedUserError(
            title = str(context, R.string.connect_status_cant_reach, "Can't reach server"),
            message = str(
                context,
                R.string.error_timeout,
                "The server took too long to respond. Check your connection and try again.",
            ),
            ctaLabel = str(context, R.string.error_cta_retry, "Retry"),
            ctaAction = ErrorCtaAction.RETRY,
        )

        Category.UNREACHABLE -> MappedUserError(
            title = str(context, R.string.connect_status_cant_reach, "Can't reach server"),
            message = str(
                context,
                R.string.error_unreachable,
                "Couldn't reach your Hermes server. Make sure it is running and reachable.",
            ),
            ctaLabel = str(context, R.string.error_cta_check_server, "Check server"),
            ctaAction = ErrorCtaAction.CHECK_SERVER,
        )

        Category.CONNECTION_REFUSED -> MappedUserError(
            title = str(context, R.string.connect_status_cant_reach, "Can't reach server"),
            message = str(
                context,
                R.string.error_refused,
                "The server refused the connection. Verify the address and port.",
            ),
            ctaLabel = str(context, R.string.error_cta_check_server, "Check server"),
            ctaAction = ErrorCtaAction.CHECK_SERVER,
        )

        Category.NETWORK_UNAVAILABLE -> MappedUserError(
            title = str(context, R.string.connect_status_offline, "Offline"),
            message = str(
                context,
                R.string.error_network,
                "Network connection unavailable. Check Wi-Fi or mobile data.",
            ),
            ctaLabel = str(context, R.string.error_cta_retry, "Retry"),
            ctaAction = ErrorCtaAction.RETRY,
        )

        Category.UNAUTHORIZED -> MappedUserError(
            title = str(context, R.string.connect_status_failed, "Connection failed"),
            message = str(
                context,
                R.string.error_unauthorized,
                "Your session expired or the token was rejected. Please sign in again.",
            ),
            ctaLabel = str(context, R.string.error_cta_reauthenticate, "Re-authenticate"),
            ctaAction = ErrorCtaAction.REAUTHENTICATE,
        )

        Category.FORBIDDEN -> MappedUserError(
            title = str(context, R.string.connect_status_failed, "Connection failed"),
            message = str(
                context,
                R.string.error_forbidden,
                "Access denied by the server. Check your permissions or credentials.",
            ),
            ctaLabel = str(context, R.string.error_cta_reauthenticate, "Re-authenticate"),
            ctaAction = ErrorCtaAction.REAUTHENTICATE,
        )

        Category.NOT_FOUND -> MappedUserError(
            title = str(context, R.string.connect_status_cant_reach, "Can't reach server"),
            message = str(
                context,
                R.string.error_not_found,
                "The requested item or endpoint was not found on the server.",
            ),
            ctaLabel = str(context, R.string.error_cta_check_server, "Check server"),
            ctaAction = ErrorCtaAction.CHECK_SERVER,
        )

        Category.RATE_LIMITED -> MappedUserError(
            title = str(context, R.string.connect_status_failed, "Connection failed"),
            message = str(
                context,
                R.string.error_rate_limited,
                "Too many requests. Please wait a moment and try again.",
            ),
            ctaLabel = str(context, R.string.error_cta_retry, "Retry"),
            ctaAction = ErrorCtaAction.RETRY,
        )

        Category.SERVER_ERROR -> MappedUserError(
            title = str(context, R.string.connect_status_failed, "Connection failed"),
            message = str(
                context,
                R.string.error_server,
                "The Hermes server encountered an internal error. Try again shortly.",
            ),
            ctaLabel = str(context, R.string.error_cta_retry, "Retry"),
            ctaAction = ErrorCtaAction.RETRY,
        )

        Category.INVALID_PARAMS -> MappedUserError(
            title = str(context, R.string.connect_status_failed, "Connection failed"),
            message = str(
                context,
                R.string.error_invalid_params,
                "The request could not be completed because required details were missing or invalid.",
            ),
            ctaLabel = str(context, R.string.error_cta_retry, "Retry"),
            ctaAction = ErrorCtaAction.RETRY,
        )

        Category.TLS_ERROR -> MappedUserError(
            title = str(context, R.string.connect_status_failed, "Connection failed"),
            message = str(
                context,
                R.string.error_tls,
                "Secure TLS/SSL connection failed. Check your server certificate and URL.",
            ),
            ctaLabel = str(context, R.string.error_cta_check_server, "Check server"),
            ctaAction = ErrorCtaAction.CHECK_SERVER,
        )

        Category.UNKNOWN -> MappedUserError(
            title = str(context, R.string.connect_status_failed, "Connection failed"),
            message = str(
                context,
                R.string.error_unknown,
                "Something went wrong. Please try again.",
            ),
            ctaLabel = str(context, R.string.error_cta_retry, "Retry"),
            ctaAction = ErrorCtaAction.RETRY,
        )
    }

    private fun str(context: Context?, resId: Int, fallback: String): String =
        context?.getString(resId) ?: fallback
}
