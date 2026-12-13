package dev.hermes.android.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import dev.hermes.android.R
import dev.hermes.android.capabilities.PhoneCapabilitiesBridge
import dev.hermes.android.core.model.ApprovalChoice
import dev.hermes.android.core.model.RiskLevel
import dev.hermes.android.core.protocol.HermesJson
import dev.hermes.android.data.PreferencesStore
import dev.hermes.android.data.isIntentionalSilenceText
import dev.hermes.android.data.isInterAgentTriggerText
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
import org.unifiedpush.android.connector.UnifiedPush
import org.unifiedpush.android.connector.data.PushEndpoint
import org.unifiedpush.android.connector.data.PushMessage
import org.unifiedpush.android.connector.data.ResolvedDistributor
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap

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
    val executionGeneration: Long = 1L,
    val risk: RiskLevel = RiskLevel.LOW,
    val desktopActive: Boolean = false,
    val isDataWake: Boolean = false,
    val silent: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis(),
)

/**
 * Registers this app with UnifiedPush safely when at least one distributor is installed on the device.
 */
fun registerUnifiedPushIfAvailable(
    context: Context,
    instance: String = UnifiedPushReceiver.DEFAULT_INSTANCE,
): Boolean = UnifiedPushReceiver.registerUnifiedPushIfAvailable(context, instance)

/**
 * Handles UnifiedPush (`org.unifiedpush.android:connector:3.3.6`) registrations and encrypted E2EE messages.
 */
class UnifiedPushReceiver : MessagingReceiver() {

    override fun onNewEndpoint(context: Context, endpoint: PushEndpoint, instance: String) {
        lastRegistrationFailure = null
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + ioDispatcher).launch {
            try {
                handleNewEndpoint(appContext, endpoint.url)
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
        lastRegistrationFailure = reason
    }

    override fun onUnregistered(context: Context, instance: String) {
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + ioDispatcher).launch {
            try {
                handleUnregistered(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    internal suspend fun handleNewEndpoint(
        context: Context,
        endpointUrl: String,
        preferencesStore: PreferencesStore = prefsFactory(context),
    ) {
        preferencesStore.savePushRelayUrl(endpointUrl)
        preferencesStore.savePushEndpoint(endpointUrl)
        preferencesStore.setPushEnabled(endpointUrl.isNotBlank())
    }

    internal suspend fun handleUnregistered(
        context: Context,
        preferencesStore: PreferencesStore = prefsFactory(context),
    ) {
        preferencesStore.savePushRelayUrl("")
        preferencesStore.savePushEndpoint("")
        preferencesStore.setPushEnabled(false)
    }

    companion object {
        const val DEFAULT_INSTANCE = "doomie"

        @Volatile
        internal var lastRegistrationFailure: FailedReason? = null

        internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO
        internal var handlerFactory: (Context) -> NotificationHandler = { ctx -> NotificationHandler(ctx) }
        internal var prefsFactory: (Context) -> PreferencesStore = { ctx -> PreferencesStore(ctx.applicationContext) }
        internal var distributorsProvider: (Context) -> List<String> = { ctx ->
            runCatching { UnifiedPush.getDistributors(ctx) }.getOrDefault(emptyList())
        }
        internal var unifiedPushRegistrar: (Context, String, List<String>) -> Unit = { ctx, instance, distributors ->
            val saved = runCatching { UnifiedPush.getSavedDistributor(ctx) }.getOrNull()
            if (saved.isNullOrBlank() || saved !in distributors) {
                val preferred = runCatching {
                    (UnifiedPush.resolveDefaultDistributor(ctx) as? ResolvedDistributor.Found)?.packageName
                }.getOrNull()?.takeIf { it in distributors } ?: distributors.first()
                UnifiedPush.saveDistributor(ctx, preferred)
            }
            UnifiedPush.register(ctx, instance = instance)
        }

        fun registerUnifiedPushIfAvailable(
            context: Context,
            instance: String = DEFAULT_INSTANCE,
        ): Boolean {
            val appContext = context.applicationContext
            val distributors = distributorsProvider(appContext)
            if (distributors.isEmpty()) return false
            return runCatching {
                unifiedPushRegistrar(appContext, instance, distributors)
                true
            }.getOrDefault(false)
        }
    }
}

internal class NotificationConversationStore {
    data class Entry(
        val senderName: String,
        val senderKey: String,
        val text: CharSequence,
        val timestampMillis: Long,
    )

    data class ActiveConversation(
        val notificationId: Int,
        val title: String,
        val latestBody: CharSequence,
        val isGroup: Boolean,
    )

    private val lock = Any()
    private val histories = LinkedHashMap<String, ArrayDeque<Entry>>()
    private val active = LinkedHashMap<String, ActiveConversation>()

    fun appendMessage(
        conversationKey: String,
        notificationId: Int,
        entry: Entry,
        isGroup: Boolean,
    ): List<Entry> = synchronized(lock) {
        if (!histories.containsKey(conversationKey) && histories.size >= MAX_TRACKED_CONVERSATIONS) {
            val oldestKey = histories.keys.firstOrNull()
            if (oldestKey != null) {
                histories.remove(oldestKey)
                active.remove(oldestKey)
            }
        }
        val queue = histories.getOrPut(conversationKey) { ArrayDeque() }
        queue.addLast(entry)
        while (queue.size > MAX_MESSAGES_PER_CONVERSATION) {
            queue.removeFirst()
        }
        active[conversationKey] = ActiveConversation(
            notificationId = notificationId,
            title = entry.senderName,
            latestBody = entry.text,
            isGroup = isGroup,
        )
        queue.toList()
    }

    fun activeConversations(): List<ActiveConversation> = synchronized(lock) {
        active.values.toList()
    }

    fun activeReplyCount(): Int = synchronized(lock) { active.size }

    fun clearConversation(conversationKey: String) {
        synchronized(lock) {
            histories.remove(conversationKey)
            active.remove(conversationKey)
        }
    }

    fun clearAll() {
        synchronized(lock) {
            histories.clear()
            active.clear()
        }
    }

    companion object {
        private const val MAX_MESSAGES_PER_CONVERSATION = 8
        private const val MAX_TRACKED_CONVERSATIONS = 32
    }
}

private object DefaultNotificationPoster : (Context, Int, Notification) -> Unit {
    override fun invoke(context: Context, id: Int, notification: Notification) {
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
}

/**
 * Parses, decrypts (`AES-256-GCM`), filters (`desktop_active` / `[SILENT]`), and posts Doomie
 * notifications (with `MessagingStyle` conversation grouping, `RemoteInput` Direct Reply, and Mark as read),
 * plus triggers [PhoneCapabilitiesBridge.pollAndExecutePending] on data wake pushes.
 */
class NotificationHandler(
    private val context: Context,
    private val tokenVault: TokenVault = TinkTokenVault(context.applicationContext),
    private val onDataWake: suspend (Context) -> Unit = { ctx ->
        PhoneCapabilitiesBridge(ctx).pollAndExecutePending()
    },
    private val notificationPoster: (Context, Int, Notification) -> Unit = DefaultNotificationPoster,
) {
    private val conversationStore: NotificationConversationStore =
        if (notificationPoster === DefaultNotificationPoster) {
            sharedConversationStore
        } else {
            NotificationConversationStore()
        }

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

        postBuiltNotification(parsed)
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
        postBuiltNotification(parsed)
    }

    private fun postBuiltNotification(parsed: ParsedPushNotification) {
        val notification = buildNotification(parsed)
        val notificationId = notificationIdFor(parsed)
        notificationPoster(context, notificationId, notification)
        if (parsed.type == "reply" && conversationStore.activeReplyCount() >= 2) {
            notificationPoster(
                context,
                SUMMARY_NOTIFICATION_ID,
                buildGroupSummaryNotification(silent = parsed.silent),
            )
        }
    }

    internal fun parseAndDecryptPayload(
        outer: JsonObject?,
        rawFallback: String,
        connectorKeys: ConnectorKeyBundle?,
    ): ParsedPushNotification? {
        if (outer == null) {
            return ParsedPushNotification(
                type = "system",
                title = context.getString(R.string.app_name),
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
                "approval" -> context.getString(R.string.notif_type_approval)
                "clarify" -> context.getString(R.string.notif_type_clarify)
                "sudo" -> context.getString(R.string.notif_type_sudo)
                "secret" -> context.getString(R.string.notif_type_secret)
                else -> context.getString(R.string.app_name)
            }

        val command = payloadObj.stringField("command")
        val body = payloadObj.stringField("body")
            ?: payloadObj.stringField("preview")
            ?: payloadObj.stringField("message")
            ?: command?.let { context.getString(R.string.notif_wants_to_run, it) }
            ?: context.getString(R.string.notif_new_update)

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
            executionGeneration = (payloadObj.longField("execution_generation") ?: 1L).coerceAtLeast(1L),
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

        val notifId = notificationIdFor(parsed)
        val openIntent = DoomieDeepLinks.openChatIntent(
            context = context,
            agentId = parsed.agentId,
            sessionKey = parsed.sessionId,
        )
        val contentPending = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val formattedTitle = NotificationTextFormatter.formatTitle(parsed.title)
        val formattedBody = NotificationTextFormatter.formatBody(parsed.body)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_tile_talk)
            .setContentTitle(formattedTitle)
            .setContentText(formattedBody)
            .setAutoCancel(true)
            .setContentIntent(contentPending)

        if (parsed.type == "reply") {
            val convKey = conversationKeyFor(parsed)
            val isGroupConv = !parsed.roomId.isNullOrBlank()
            val history = conversationStore.appendMessage(
                conversationKey = convKey,
                notificationId = notifId,
                entry = NotificationConversationStore.Entry(
                    senderName = formattedTitle,
                    senderKey = parsed.agentId ?: parsed.roomId ?: convKey,
                    text = formattedBody,
                    timestampMillis = parsed.timestampMillis,
                ),
                isGroup = isGroupConv,
            )

            val selfPerson = Person.Builder()
                .setName("You")
                .setKey("self")
                .build()
            val messagingStyle = NotificationCompat.MessagingStyle(selfPerson)
                .setGroupConversation(isGroupConv)
            if (isGroupConv) {
                messagingStyle.setConversationTitle(formattedTitle)
            }
            history.forEach { msg ->
                val sender = Person.Builder()
                    .setName(msg.senderName)
                    .setKey(msg.senderKey)
                    .build()
                messagingStyle.addMessage(msg.text, msg.timestampMillis, sender)
            }
            builder.setStyle(messagingStyle)
            builder.setCategory(NotificationCompat.CATEGORY_MESSAGE)
            builder.setGroup(GROUP_KEY_REPLIES)

            // Re-apply formatted title & body so Notification.EXTRA_TITLE / EXTRA_TEXT remain rich Spanned
            builder.setContentTitle(formattedTitle)
            builder.setContentText(formattedBody)

            val remoteInput = RemoteInput.Builder(NotificationActionReceiver.KEY_REPLY_TEXT)
                .setLabel(context.getString(R.string.notif_action_reply_hint))
                .build()
            val replyIntent = NotificationActionReceiver.buildDirectReplyIntent(
                context = context,
                notificationId = notifId,
                conversationKey = convKey,
                sessionId = parsed.sessionId,
                agentId = parsed.agentId,
                roomId = parsed.roomId,
                title = formattedTitle,
            )
            val replyPending = PendingIntent.getBroadcast(
                context,
                ("reply:$convKey").hashCode(),
                replyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            val replyAction = NotificationCompat.Action.Builder(
                0,
                context.getString(R.string.notif_action_reply),
                replyPending,
            )
                .addRemoteInput(remoteInput)
                .setAllowGeneratedReplies(true)
                .build()
            builder.addAction(replyAction)

            val markReadIntent = NotificationActionReceiver.buildMarkReadIntent(
                context = context,
                notificationId = notifId,
                conversationKey = convKey,
                sessionId = parsed.sessionId,
                agentId = parsed.agentId,
                roomId = parsed.roomId,
            )
            val markReadPending = PendingIntent.getBroadcast(
                context,
                ("mark_read:$convKey").hashCode(),
                markReadIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(
                0,
                context.getString(R.string.notif_action_mark_as_read),
                markReadPending,
            )
        } else {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(formattedBody))
        }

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
            val approvalNotifId = parsed.requestId.hashCode()
            val coercedExecutionGen = parsed.executionGeneration.coerceAtLeast(1L)
            val approveIntent = NotificationActionReceiver.buildActionIntent(
                context = context,
                requestId = parsed.requestId,
                choice = ApprovalChoice.ONCE,
                notificationId = approvalNotifId,
                rpcId = parsed.rpcId,
                roomId = parsed.roomId,
                memberId = parsed.memberId,
                taskId = parsed.taskId,
                executionGeneration = coercedExecutionGen,
            )
            val denyIntent = NotificationActionReceiver.buildActionIntent(
                context = context,
                requestId = parsed.requestId,
                choice = ApprovalChoice.DENY,
                notificationId = approvalNotifId,
                rpcId = parsed.rpcId,
                roomId = parsed.roomId,
                memberId = parsed.memberId,
                taskId = parsed.taskId,
                executionGeneration = coercedExecutionGen,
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
            builder.addAction(0, context.getString(R.string.notif_action_approve_once), approvePending)
            builder.addAction(0, context.getString(R.string.notif_action_deny), denyPending)
        }

        return builder.build()
    }

    internal fun buildGroupSummaryNotification(silent: Boolean = true): Notification {
        NotificationChannels.ensureCreated(context)
        val active = conversationStore.activeConversations()
        val inboxStyle = NotificationCompat.InboxStyle()
            .setBigContentTitle(context.getString(R.string.app_name))
        active.forEach { conv ->
            inboxStyle.addLine("${conv.title}: ${conv.latestBody}")
        }
        val latest = active.lastOrNull()
        val openIntent = DoomieDeepLinks.openChatIntent(context = context)
        val contentPending = PendingIntent.getActivity(
            context,
            SUMMARY_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, NotificationChannels.CHANNEL_REPLIES)
            .setSmallIcon(R.drawable.ic_tile_talk)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(latest?.latestBody ?: context.getString(R.string.notif_new_update))
            .setStyle(inboxStyle)
            .setGroup(GROUP_KEY_REPLIES)
            .setGroupSummary(true)
            .setAutoCancel(true)
            .setSilent(silent)
            .setContentIntent(contentPending)
            .build()
    }

    companion object {
        const val GROUP_KEY_REPLIES = "doomie_replies"
        val SUMMARY_NOTIFICATION_ID: Int = "doomie_replies_summary".hashCode()
        private val INTERACTIVE_TYPES = setOf("approval", "clarify", "sudo", "secret")
        private val sharedConversationStore = NotificationConversationStore()

        internal fun conversationKeyFor(parsed: ParsedPushNotification): String =
            parsed.roomId?.takeIf { it.isNotBlank() }?.let { "group:$it" }
                ?: parsed.sessionId?.takeIf { it.isNotBlank() }
                ?: parsed.agentId?.takeIf { it.isNotBlank() }
                ?: parsed.type

        internal fun notificationIdFor(parsed: ParsedPushNotification): Int =
            (parsed.requestId ?: parsed.sessionId ?: parsed.roomId ?: parsed.agentId ?: parsed.type).hashCode()

        fun clearConversation(conversationKey: String) {
            sharedConversationStore.clearConversation(conversationKey)
        }

        fun activeReplyCount(): Int = sharedConversationStore.activeReplyCount()

        internal fun clearAllConversations() {
            sharedConversationStore.clearAll()
        }

        private fun JsonObject.stringField(key: String): String? =
            (this[key] as? JsonPrimitive)?.contentOrNull

        private fun JsonObject.booleanField(key: String): Boolean? =
            (this[key] as? JsonPrimitive)?.booleanOrNull

        private fun JsonObject.longField(key: String): Long? =
            (this[key] as? JsonPrimitive)?.longOrNull
    }
}
