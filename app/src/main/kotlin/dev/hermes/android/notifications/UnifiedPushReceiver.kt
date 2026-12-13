package dev.hermes.android.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dev.hermes.android.R
import dev.hermes.android.capabilities.PhoneCapabilitiesBridge
import dev.hermes.android.core.model.ApprovalChoice
import dev.hermes.android.core.model.RiskLevel
import dev.hermes.android.data.isIntentionalSilenceText
import dev.hermes.android.data.isInterAgentTriggerText
import dev.hermes.android.core.protocol.HermesJson
import dev.hermes.android.data.PreferencesStore
import dev.hermes.android.security.ConnectorKeyBundle
import dev.hermes.android.security.TinkTokenVault
import dev.hermes.android.security.TokenVault
import dev.hermes.android.widget.DoomieDeepLinks
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import org.unifiedpush.android.connector.FailedReason
import org.unifiedpush.android.connector.MessagingReceiver
import org.unifiedpush.android.connector.data.PushEndpoint
import org.unifiedpush.android.connector.data.PushMessage
import java.nio.charset.StandardCharsets

data class ParsedPushNotification(
    val type: String,
    val title: String,
    val body: String,
    val sessionId: String? = null,
    val agentId: String? = null,
    val requestId: String? = null,
    val rpcId: String? = null,
    val roomId: String? = null,
    val memberId: String? = null,
    val taskId: String? = null,
    val executionGeneration: Long = 0L,
    val risk: RiskLevel = RiskLevel.LOW,
    val desktopActive: Boolean = false,
    val isDataWake: Boolean = false,
    val silent: Boolean = false,
)

/**
 * Handles UnifiedPush (`org.unifiedpush.android:connector:3.3.6`) registrations and encrypted E2EE messages.
 */
class UnifiedPushReceiver : MessagingReceiver() {

    override fun onNewEndpoint(context: Context, endpoint: PushEndpoint, instance: String) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + ioDispatcher).launch {
            try {
                PreferencesStore(context.applicationContext).savePushRelayUrl(endpoint.url)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onMessage(context: Context, message: PushMessage, instance: String) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + ioDispatcher).launch {
            try {
                handlerFactory(context.applicationContext).handlePushBytes(message.content)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onRegistrationFailed(context: Context, reason: FailedReason, instance: String) {
        // UnifiedPush registration failure; app stays functional via direct WebSocket / FGS.
    }

    override fun onUnregistered(context: Context, instance: String) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + ioDispatcher).launch {
            try {
                PreferencesStore(context.applicationContext).savePushRelayUrl("")
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO
        internal var handlerFactory: (Context) -> NotificationHandler = { ctx -> NotificationHandler(ctx) }
    }
}

/**
 * Parses, decrypts (`AES-256-GCM`), filters (`desktop_active`), and posts Doomie notifications,
 * plus triggers [PhoneCapabilitiesBridge.pollAndExecutePending] on data wake pushes.
 */
class NotificationHandler(
    private val context: Context,
    private val tokenVault: TokenVault = TinkTokenVault(context.applicationContext),
    private val onDataWake: suspend (Context) -> Unit = { ctx ->
        PhoneCapabilitiesBridge(ctx).pollAndExecutePending()
    },
    private val notificationPoster: (Context, Int, Notification) -> Unit = ::defaultPostNotification,
) {
    suspend fun handlePushBytes(rawBytes: ByteArray): ParsedPushNotification? {
        val rawText = String(rawBytes, StandardCharsets.UTF_8).trim()
        if (rawText.isEmpty()) return null

        val outer = runCatching { HermesJson.decodeFromString<JsonObject>(rawText) }.getOrNull()
        val connectorKeys = tokenVault.getConnectorKeys()
        val parsed = parseAndDecryptPayload(outer, rawText, connectorKeys) ?: return null

        if (parsed.isDataWake) {
            runCatching { onDataWake(context) }
            if (parsed.type == "wake" || parsed.type == "device_wake") {
                return parsed
            }
        }

        if (parsed.type == "reply" && (isIntentionalSilenceText(parsed.body) || isInterAgentTriggerText(parsed.body))) {
            return parsed
        }

        val notification = buildNotification(parsed)
        val notificationId = (parsed.requestId ?: parsed.sessionId ?: parsed.type).hashCode()
        notificationPoster(context, notificationId, notification)
        return parsed
    }

    /**
     * Posts a native Android notification directly from the live Hermes ↔ Doomie WebSocket
     * connection when the app is in the background (zero third-party push relay required).
     */
    fun postDirectNotification(parsed: ParsedPushNotification) {
        if (parsed.type == "reply" && (isIntentionalSilenceText(parsed.body) || isInterAgentTriggerText(parsed.body))) {
            return
        }
        val notification = buildNotification(parsed)
        val notificationId = (parsed.requestId ?: parsed.sessionId ?: parsed.type).hashCode()
        notificationPoster(context, notificationId, notification)
    }

    internal fun parseAndDecryptPayload(
        outer: JsonObject?,
        rawFallback: String,
        connectorKeys: ConnectorKeyBundle?,
    ): ParsedPushNotification? {
        if (outer == null) {
            return ParsedPushNotification(
                type = "system",
                title = "Doomie",
                body = rawFallback,
            )
        }

        val sealed = outer.stringField("hermes.sealed")
            ?: outer.stringField("sealed")
            ?: (outer["hermes"] as? JsonObject)?.stringField("sealed")

        val payloadObj: JsonObject = if (!sealed.isNullOrBlank()) {
            val keys = connectorKeys ?: return null
            val previewKeyBytes = runCatching {
                ConnectorCrypto.decodeBase64Flexible(keys.previewKeyBase64)
            }.getOrNull() ?: return null
            val decryptedJson = runCatching {
                ConnectorCrypto.decryptPreview(
                    sealedBase64 = sealed,
                    previewKeyBytes = previewKeyBytes,
                    installId = keys.installId,
                )
            }.getOrNull() ?: return null
            runCatching { HermesJson.decodeFromString<JsonObject>(decryptedJson) }.getOrNull()
                ?: JsonObject(mapOf("body" to JsonPrimitive(decryptedJson)))
        } else {
            outer
        }

        val type = (payloadObj.stringField("type") ?: outer.stringField("type") ?: "reply").lowercase()
        val desktopActive = payloadObj.booleanField("desktop_active")
            ?: outer.booleanField("desktop_active")
            ?: false
        val wakeFlag = payloadObj.booleanField("wake")
            ?: outer.booleanField("wake")
            ?: (type == "wake" || type == "device_wake")

        val title = payloadObj.stringField("title")
            ?: payloadObj.stringField("agent_name")
            ?: when (type) {
                "approval" -> "Approval needed"
                "clarify" -> "Question from Doomie"
                "sudo" -> "Administrator password needed"
                "secret" -> "Secret needed"
                else -> "Doomie"
            }

        val command = payloadObj.stringField("command")
        val body = payloadObj.stringField("body")
            ?: payloadObj.stringField("preview")
            ?: payloadObj.stringField("message")
            ?: command?.let { "Wants to run $it" }
            ?: "New update from your server."

        val risk = RiskLevel.fromWire(payloadObj.stringField("risk"))
        val isInteractive = type in INTERACTIVE_TYPES
        val suppressSoundAndVibration = (type == "reply") && desktopActive && !isInteractive

        return ParsedPushNotification(
            type = type,
            title = title,
            body = body,
            sessionId = payloadObj.stringField("session_id"),
            agentId = payloadObj.stringField("agent_id") ?: payloadObj.stringField("profile"),
            requestId = payloadObj.stringField("request_id"),
            rpcId = payloadObj.stringField("rpc_id"),
            roomId = payloadObj.stringField("room_id"),
            memberId = payloadObj.stringField("member_id"),
            taskId = payloadObj.stringField("task_id"),
            executionGeneration = payloadObj.longField("execution_generation") ?: 0L,
            risk = risk,
            desktopActive = desktopActive,
            isDataWake = wakeFlag,
            silent = suppressSoundAndVibration,
        )
    }

    internal fun buildNotification(parsed: ParsedPushNotification): Notification {
        NotificationChannels.ensureCreated(context)
        val isInteractive = parsed.type in INTERACTIVE_TYPES
        val channelId = if (isInteractive || parsed.type == "turn_error") {
            NotificationChannels.CHANNEL_APPROVALS
        } else {
            NotificationChannels.CHANNEL_REPLIES
        }

        val openIntent = DoomieDeepLinks.openChatIntent(
            context = context,
            agentId = parsed.agentId,
            sessionKey = parsed.sessionId,
        )
        val contentPending = PendingIntent.getActivity(
            context,
            (parsed.requestId ?: parsed.sessionId ?: parsed.type).hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val formattedTitle = NotificationTextFormatter.formatTitle(parsed.title)
        val formattedBody = NotificationTextFormatter.formatBody(parsed.body)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_tile_talk)
            .setContentTitle(formattedTitle)
            .setContentText(formattedBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(formattedBody))
            .setAutoCancel(true)
            .setContentIntent(contentPending)

        if (parsed.silent) {
            builder.setSilent(true)
            builder.setPriority(NotificationCompat.PRIORITY_LOW)
        } else if (isInteractive) {
            builder.setPriority(NotificationCompat.PRIORITY_HIGH)
            builder.setCategory(NotificationCompat.CATEGORY_MESSAGE)
        }

        // Attach inline Approve ("Yes, this once") & Deny ("No") actions for approval requests.
        // High-risk guardrail: NEVER expose SESSION or ALWAYS in notifications.
        if (parsed.type == "approval" && !parsed.requestId.isNullOrBlank()) {
            val notifId = parsed.requestId.hashCode()
            val approveIntent = NotificationActionReceiver.buildActionIntent(
                context = context,
                requestId = parsed.requestId,
                choice = ApprovalChoice.ONCE,
                notificationId = notifId,
                rpcId = parsed.rpcId,
                roomId = parsed.roomId,
                memberId = parsed.memberId,
                taskId = parsed.taskId,
                executionGeneration = parsed.executionGeneration,
            )
            val denyIntent = NotificationActionReceiver.buildActionIntent(
                context = context,
                requestId = parsed.requestId,
                choice = ApprovalChoice.DENY,
                notificationId = notifId,
                rpcId = parsed.rpcId,
                roomId = parsed.roomId,
                memberId = parsed.memberId,
                taskId = parsed.taskId,
                executionGeneration = parsed.executionGeneration,
            )
            val approvePending = PendingIntent.getBroadcast(
                context,
                (parsed.requestId + ":once").hashCode(),
                approveIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val denyPending = PendingIntent.getBroadcast(
                context,
                (parsed.requestId + ":deny").hashCode(),
                denyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, "Yes, this once", approvePending)
            builder.addAction(0, "No", denyPending)
        }

        return builder.build()
    }

    companion object {
        private val INTERACTIVE_TYPES = setOf("approval", "clarify", "sudo", "secret")

        private fun defaultPostNotification(context: Context, id: Int, notification: Notification) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            manager.notify(id, notification)
        }

        private fun JsonObject.stringField(key: String): String? =
            (this[key] as? JsonPrimitive)?.contentOrNull

        private fun JsonObject.booleanField(key: String): Boolean? =
            (this[key] as? JsonPrimitive)?.booleanOrNull

        private fun JsonObject.longField(key: String): Long? =
            (this[key] as? JsonPrimitive)?.longOrNull
    }
}
