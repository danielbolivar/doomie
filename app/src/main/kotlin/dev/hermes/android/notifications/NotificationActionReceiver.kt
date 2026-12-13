package dev.hermes.android.notifications

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.hermes.android.BuildConfig
import dev.hermes.android.DoomieApplication
import dev.hermes.android.R
import dev.hermes.android.core.model.ApprovalChoice
import dev.hermes.android.core.protocol.HermesGatewayClient
import dev.hermes.android.core.protocol.HermesHttpClient
import dev.hermes.android.data.PreferencesStore
import dev.hermes.android.security.TinkTokenVault
import dev.hermes.android.security.TokenVault
import dev.hermes.android.security.VaultTokenProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

data class ApprovalDispatchPayload(
    val serverUrl: String,
    val bearerToken: String,
    val requestId: String,
    val choice: ApprovalChoice,
    val rpcId: String? = null,
    val roomId: String? = null,
    val memberId: String? = null,
    val taskId: String? = null,
    val executionGeneration: Long = 1L,
)

data class ReplyDispatchPayload(
    val serverUrl: String,
    val bearerToken: String,
    val replyText: String,
    val sessionId: String? = null,
    val agentId: String? = null,
    val roomId: String? = null,
    val conversationKey: String? = null,
)

sealed interface ApprovalDispatchResult {
    data object Succeeded : ApprovalDispatchResult
    data class ExpiredOrMissing(val reason: String) : ApprovalDispatchResult
    data class TransientFailure(val reason: String) : ApprovalDispatchResult
}

fun interface NotificationApprovalDispatcher {
    suspend fun dispatch(payload: ApprovalDispatchPayload): ApprovalDispatchResult
}

fun interface NotificationReplyDispatcher {
    suspend fun dispatch(payload: ReplyDispatchPayload): ApprovalDispatchResult
}

class GatewayApprovalDispatcher(
    private val tokenVault: TokenVault,
) : NotificationApprovalDispatcher {
    override suspend fun dispatch(payload: ApprovalDispatchPayload): ApprovalDispatchResult {
        val tokenProvider = VaultTokenProvider(tokenVault)
        val httpClient = HermesHttpClient(tokenProvider = tokenProvider)
        val gateway = HermesGatewayClient(
            httpClient = httpClient,
            appVersion = BuildConfig.VERSION_NAME,
            tokenProvider = tokenProvider,
            autoReconnect = false,
        )
        return try {
            val connectResult = gateway.connect(payload.serverUrl, payload.bearerToken)
            if (connectResult.isFailure) {
                return ApprovalDispatchResult.TransientFailure(
                    connectResult.exceptionOrNull()?.message ?: "Unable to connect",
                )
            }
            if (!payload.roomId.isNullOrBlank() && !payload.memberId.isNullOrBlank()) {
                gateway.approveGroupMember(
                    roomId = payload.roomId,
                    memberId = payload.memberId,
                    taskId = payload.taskId.orEmpty(),
                    executionGeneration = payload.executionGeneration.coerceAtLeast(1L),
                    choice = payload.choice,
                    requestId = payload.requestId,
                )
            } else {
                gateway.respondApproval(
                    requestId = payload.requestId,
                    choice = payload.choice,
                    rpcId = payload.rpcId,
                )
            }
            ApprovalDispatchResult.Succeeded
        } catch (err: Throwable) {
            val msg = err.message.orEmpty()
            if (isExpiredOrMissingError(msg)) {
                ApprovalDispatchResult.ExpiredOrMissing(msg.ifBlank { "Request expired" })
            } else {
                ApprovalDispatchResult.TransientFailure(msg.ifBlank { "Network error" })
            }
        } finally {
            runCatching { gateway.disconnect() }
            runCatching { gateway.close() }
            runCatching { httpClient.close() }
        }
    }

    companion object {
        fun isExpiredOrMissingError(message: String): Boolean {
            val lower = message.lowercase()
            return lower.contains("expired") ||
                lower.contains("not found") ||
                lower.contains("unknown request") ||
                lower.contains("already resolved")
        }
    }
}

class GatewayReplyDispatcher(
    private val tokenVault: TokenVault,
) : NotificationReplyDispatcher {
    override suspend fun dispatch(payload: ReplyDispatchPayload): ApprovalDispatchResult {
        val tokenProvider = VaultTokenProvider(tokenVault)
        val httpClient = HermesHttpClient(tokenProvider = tokenProvider)
        val gateway = HermesGatewayClient(
            httpClient = httpClient,
            appVersion = BuildConfig.VERSION_NAME,
            tokenProvider = tokenProvider,
            autoReconnect = false,
        )
        return try {
            val connectResult = gateway.connect(payload.serverUrl, payload.bearerToken)
            if (connectResult.isFailure) {
                return ApprovalDispatchResult.TransientFailure(
                    connectResult.exceptionOrNull()?.message ?: "Unable to connect",
                )
            }
            if (!payload.roomId.isNullOrBlank()) {
                gateway.sendGroupMessage(
                    roomId = payload.roomId,
                    text = payload.replyText,
                )
            } else {
                val profile = payload.agentId?.takeIf { it.isNotBlank() } ?: "default"
                val resolvedSessionId = payload.sessionId?.takeIf { it.isNotBlank() }
                    ?: run {
                        val resumed = gateway.resumeSession(
                            sessionId = "",
                            profile = profile,
                            title = "Bot Chat",
                            displayProjection = false,
                        )
                        resumed.storedSessionId.ifBlank { resumed.sessionId }
                    }
                if (resolvedSessionId.isBlank()) {
                    return ApprovalDispatchResult.ExpiredOrMissing("No active session")
                }
                gateway.submitPrompt(
                    sessionId = resolvedSessionId,
                    profile = profile,
                    text = payload.replyText,
                )
            }
            ApprovalDispatchResult.Succeeded
        } catch (err: Throwable) {
            val msg = err.message.orEmpty()
            if (GatewayApprovalDispatcher.isExpiredOrMissingError(msg)) {
                ApprovalDispatchResult.ExpiredOrMissing(msg.ifBlank { "Session unavailable" })
            } else {
                ApprovalDispatchResult.TransientFailure(msg.ifBlank { "Network error" })
            }
        } finally {
            runCatching { gateway.disconnect() }
            runCatching { gateway.close() }
            runCatching { httpClient.close() }
        }
    }
}

/**
 * Handles inline Approve (`ONCE`) / Deny (`DENY`) notification actions as well as
 * `RemoteInput` Direct Reply and Mark-as-Read actions directly via `goAsync()`
 * without opening the UI, falling back to [NotificationActionRetryWorker] if offline.
 */
class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != ACTION_APPROVAL_RESPOND &&
            action != ACTION_DIRECT_REPLY &&
            action != ACTION_MARK_READ
        ) {
            return
        }
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + ioDispatcher).launch {
            try {
                handleIntent(context.applicationContext, intent)
            } finally {
                pendingResult.finish()
            }
        }
    }

    internal suspend fun handleIntent(
        context: Context,
        intent: Intent,
        tokenVault: TokenVault = vaultFactory(context),
        preferencesStore: PreferencesStore = PreferencesStore(context),
        dispatcher: NotificationApprovalDispatcher = dispatcherFactory(tokenVault),
        enqueueRetry: (Context, ApprovalDispatchPayload, Int) -> Unit = ::enqueueWorkManagerRetry,
        replyDispatcher: NotificationReplyDispatcher = replyDispatcherFactory(tokenVault),
        onMarkAsRead: (Context, String) -> Unit = ::defaultMarkAsRead,
    ) {
        when (intent.action) {
            ACTION_DIRECT_REPLY -> {
                handleDirectReply(
                    context = context,
                    intent = intent,
                    tokenVault = tokenVault,
                    preferencesStore = preferencesStore,
                    replyDispatcher = replyDispatcher,
                    onMarkAsRead = onMarkAsRead,
                )
            }
            ACTION_MARK_READ -> {
                handleMarkRead(
                    context = context,
                    intent = intent,
                    onMarkAsRead = onMarkAsRead,
                )
            }
            ACTION_APPROVAL_RESPOND -> {
                handleApprovalRespond(
                    context = context,
                    intent = intent,
                    tokenVault = tokenVault,
                    preferencesStore = preferencesStore,
                    dispatcher = dispatcher,
                    enqueueRetry = enqueueRetry,
                )
            }
        }
    }

    private suspend fun handleApprovalRespond(
        context: Context,
        intent: Intent,
        tokenVault: TokenVault,
        preferencesStore: PreferencesStore,
        dispatcher: NotificationApprovalDispatcher,
        enqueueRetry: (Context, ApprovalDispatchPayload, Int) -> Unit,
    ) {
        val requestId = intent.getStringExtra(EXTRA_REQUEST_ID)?.takeIf { it.isNotBlank() } ?: return
        val choiceWire = intent.getStringExtra(EXTRA_CHOICE) ?: ApprovalChoice.DENY.wireValue
        val choice = ApprovalChoice.fromWire(choiceWire) ?: ApprovalChoice.DENY
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, requestId.hashCode())
        val rpcId = intent.getStringExtra(EXTRA_RPC_ID)
        val roomId = intent.getStringExtra(EXTRA_ROOM_ID)
        val memberId = intent.getStringExtra(EXTRA_MEMBER_ID)
        val taskId = intent.getStringExtra(EXTRA_TASK_ID)
        val executionGen = intent.getLongExtra(EXTRA_EXECUTION_GENERATION, 1L).coerceAtLeast(1L)

        val settings = preferencesStore.settingsFlow.first()
        val authSession = tokenVault.getAuthSession()
        val serverUrl = authSession?.serverUrl?.ifBlank { settings.serverUrl } ?: settings.serverUrl
        val bearerToken = authSession?.accessToken.orEmpty()

        if (serverUrl.isBlank()) {
            updateOrDismissNotification(
                context = context,
                notificationId = notificationId,
                dismiss = true,
                statusText = null,
            )
            return
        }

        val payload = ApprovalDispatchPayload(
            serverUrl = serverUrl,
            bearerToken = bearerToken,
            requestId = requestId,
            choice = choice,
            rpcId = rpcId,
            roomId = roomId,
            memberId = memberId,
            taskId = taskId,
            executionGeneration = executionGen,
        )

        when (dispatcher.dispatch(payload)) {
            ApprovalDispatchResult.Succeeded -> {
                updateOrDismissNotification(
                    context = context,
                    notificationId = notificationId,
                    dismiss = true,
                    statusText = null,
                )
            }
            is ApprovalDispatchResult.ExpiredOrMissing -> {
                updateOrDismissNotification(
                    context = context,
                    notificationId = notificationId,
                    dismiss = false,
                    statusText = context.getString(R.string.notif_approval_expired),
                )
            }
            is ApprovalDispatchResult.TransientFailure -> {
                enqueueRetry(context, payload, notificationId)
                updateOrDismissNotification(
                    context = context,
                    notificationId = notificationId,
                    dismiss = false,
                    statusText = context.getString(R.string.notif_approval_queued_offline),
                )
            }
        }
    }

    private suspend fun handleDirectReply(
        context: Context,
        intent: Intent,
        tokenVault: TokenVault,
        preferencesStore: PreferencesStore,
        replyDispatcher: NotificationReplyDispatcher,
        onMarkAsRead: (Context, String) -> Unit,
    ) {
        val replyText = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(KEY_REPLY_TEXT)
            ?.toString()
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: intent.getStringExtra(KEY_REPLY_TEXT)?.trim()?.takeIf { it.isNotEmpty() }
            ?: return

        val sessionId = intent.getStringExtra(EXTRA_SESSION_ID)?.takeIf { it.isNotBlank() }
        val agentId = intent.getStringExtra(EXTRA_AGENT_ID)?.takeIf { it.isNotBlank() }
        val roomId = intent.getStringExtra(EXTRA_ROOM_ID)?.takeIf { it.isNotBlank() }
        val conversationKey = intent.getStringExtra(EXTRA_CONVERSATION_KEY)?.takeIf { it.isNotBlank() }
            ?: roomId?.let { "group:$it" }
            ?: sessionId
            ?: agentId
        val notificationId = intent.getIntExtra(
            EXTRA_NOTIFICATION_ID,
            (conversationKey ?: "reply").hashCode(),
        )

        val settings = preferencesStore.settingsFlow.first()
        val authSession = tokenVault.getAuthSession()
        val serverUrl = authSession?.serverUrl?.ifBlank { settings.serverUrl } ?: settings.serverUrl
        val bearerToken = authSession?.accessToken.orEmpty()

        if (serverUrl.isBlank()) {
            dismissConversationNotification(context, notificationId, conversationKey)
            return
        }

        val payload = ReplyDispatchPayload(
            serverUrl = serverUrl,
            bearerToken = bearerToken,
            replyText = replyText,
            sessionId = sessionId,
            agentId = agentId,
            roomId = roomId,
            conversationKey = conversationKey,
        )

        when (val result = replyDispatcher.dispatch(payload)) {
            ApprovalDispatchResult.Succeeded -> {
                dismissConversationNotification(context, notificationId, conversationKey)
                val itemKey = resolveItemKey(roomId, agentId, sessionId, conversationKey)
                if (itemKey.isNotBlank()) {
                    onMarkAsRead(context, itemKey)
                }
            }
            is ApprovalDispatchResult.ExpiredOrMissing -> {
                updateOrDismissNotification(
                    context = context,
                    notificationId = notificationId,
                    dismiss = false,
                    statusText = result.reason,
                    channelId = NotificationChannels.CHANNEL_REPLIES,
                )
            }
            is ApprovalDispatchResult.TransientFailure -> {
                updateOrDismissNotification(
                    context = context,
                    notificationId = notificationId,
                    dismiss = false,
                    statusText = result.reason,
                    channelId = NotificationChannels.CHANNEL_REPLIES,
                )
            }
        }
    }

    private fun handleMarkRead(
        context: Context,
        intent: Intent,
        onMarkAsRead: (Context, String) -> Unit,
    ) {
        val sessionId = intent.getStringExtra(EXTRA_SESSION_ID)?.takeIf { it.isNotBlank() }
        val agentId = intent.getStringExtra(EXTRA_AGENT_ID)?.takeIf { it.isNotBlank() }
        val roomId = intent.getStringExtra(EXTRA_ROOM_ID)?.takeIf { it.isNotBlank() }
        val conversationKey = intent.getStringExtra(EXTRA_CONVERSATION_KEY)?.takeIf { it.isNotBlank() }
            ?: roomId?.let { "group:$it" }
            ?: sessionId
            ?: agentId
        val notificationId = intent.getIntExtra(
            EXTRA_NOTIFICATION_ID,
            (conversationKey ?: "reply").hashCode(),
        )

        dismissConversationNotification(context, notificationId, conversationKey)
        val itemKey = resolveItemKey(roomId, agentId, sessionId, conversationKey)
        if (itemKey.isNotBlank()) {
            onMarkAsRead(context, itemKey)
        }
    }

    companion object {
        const val ACTION_APPROVAL_RESPOND = "dev.hermes.android.notifications.ACTION_APPROVAL_RESPOND"
        const val ACTION_DIRECT_REPLY = "dev.hermes.android.notifications.ACTION_DIRECT_REPLY"
        const val ACTION_MARK_READ = "dev.hermes.android.notifications.ACTION_MARK_READ"
        const val KEY_REPLY_TEXT = "key_reply_text"

        const val EXTRA_REQUEST_ID = "extra_request_id"
        const val EXTRA_CHOICE = "extra_choice"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_RPC_ID = "extra_rpc_id"
        const val EXTRA_ROOM_ID = "extra_room_id"
        const val EXTRA_MEMBER_ID = "extra_member_id"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_EXECUTION_GENERATION = "extra_execution_generation"
        const val EXTRA_SESSION_ID = "extra_session_id"
        const val EXTRA_AGENT_ID = "extra_agent_id"
        const val EXTRA_CONVERSATION_KEY = "extra_conversation_key"
        const val EXTRA_CONVERSATION_TITLE = "extra_conversation_title"

        internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO
        internal var vaultFactory: (Context) -> TokenVault = { ctx -> TinkTokenVault(ctx.applicationContext) }
        internal var dispatcherFactory: (TokenVault) -> NotificationApprovalDispatcher =
            { vault -> GatewayApprovalDispatcher(vault) }
        internal var replyDispatcherFactory: (TokenVault) -> NotificationReplyDispatcher =
            { vault -> GatewayReplyDispatcher(vault) }

        fun buildActionIntent(
            context: Context,
            requestId: String,
            choice: ApprovalChoice,
            notificationId: Int,
            rpcId: String? = null,
            roomId: String? = null,
            memberId: String? = null,
            taskId: String? = null,
            executionGeneration: Long = 1L,
        ): Intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_APPROVAL_RESPOND
            putExtra(EXTRA_REQUEST_ID, requestId)
            putExtra(EXTRA_CHOICE, choice.wireValue)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            if (!rpcId.isNullOrBlank()) putExtra(EXTRA_RPC_ID, rpcId)
            if (!roomId.isNullOrBlank()) putExtra(EXTRA_ROOM_ID, roomId)
            if (!memberId.isNullOrBlank()) putExtra(EXTRA_MEMBER_ID, memberId)
            if (!taskId.isNullOrBlank()) putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_EXECUTION_GENERATION, executionGeneration.coerceAtLeast(1L))
        }

        fun buildDirectReplyIntent(
            context: Context,
            notificationId: Int,
            conversationKey: String,
            sessionId: String? = null,
            agentId: String? = null,
            roomId: String? = null,
            title: String? = null,
        ): Intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_DIRECT_REPLY
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_CONVERSATION_KEY, conversationKey)
            if (!sessionId.isNullOrBlank()) putExtra(EXTRA_SESSION_ID, sessionId)
            if (!agentId.isNullOrBlank()) putExtra(EXTRA_AGENT_ID, agentId)
            if (!roomId.isNullOrBlank()) putExtra(EXTRA_ROOM_ID, roomId)
            if (!title.isNullOrBlank()) putExtra(EXTRA_CONVERSATION_TITLE, title)
        }

        fun buildMarkReadIntent(
            context: Context,
            notificationId: Int,
            conversationKey: String,
            sessionId: String? = null,
            agentId: String? = null,
            roomId: String? = null,
        ): Intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_MARK_READ
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_CONVERSATION_KEY, conversationKey)
            if (!sessionId.isNullOrBlank()) putExtra(EXTRA_SESSION_ID, sessionId)
            if (!agentId.isNullOrBlank()) putExtra(EXTRA_AGENT_ID, agentId)
            if (!roomId.isNullOrBlank()) putExtra(EXTRA_ROOM_ID, roomId)
        }

        internal fun resolveItemKey(
            roomId: String?,
            agentId: String?,
            sessionId: String?,
            conversationKey: String?,
        ): String = when {
            !roomId.isNullOrBlank() -> "group:$roomId"
            !agentId.isNullOrBlank() -> "agent:$agentId"
            !conversationKey.isNullOrBlank() -> conversationKey
            !sessionId.isNullOrBlank() -> sessionId
            else -> ""
        }

        internal fun defaultMarkAsRead(context: Context, itemKey: String) {
            runCatching {
                (context.applicationContext as? DoomieApplication)?.repository?.markAsRead(itemKey)
            }
        }

        internal fun dismissConversationNotification(
            context: Context,
            notificationId: Int,
            conversationKey: String?,
        ) {
            if (!conversationKey.isNullOrBlank()) {
                NotificationHandler.clearConversation(conversationKey)
            }
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            manager.cancel(notificationId)
            if (NotificationHandler.activeReplyCount() == 0) {
                manager.cancel(NotificationHandler.SUMMARY_NOTIFICATION_ID)
            }
        }

        internal fun updateOrDismissNotification(
            context: Context,
            notificationId: Int,
            dismiss: Boolean,
            statusText: String?,
            channelId: String = NotificationChannels.CHANNEL_APPROVALS,
        ) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (dismiss) {
                manager.cancel(notificationId)
                return
            }
            NotificationChannels.ensureCreated(context)
            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_tile_talk)
                .setContentTitle(context.getString(R.string.app_name))
                .setContentText(statusText ?: context.getString(R.string.notif_decision_updated))
                .setAutoCancel(true)
                .setSilent(true)
                .build()
            manager.notify(notificationId, notification)
        }

        fun enqueueWorkManagerRetry(
            context: Context,
            payload: ApprovalDispatchPayload,
            notificationId: Int,
        ) {
            val input = Data.Builder()
                .putString(EXTRA_REQUEST_ID, payload.requestId)
                .putString(EXTRA_CHOICE, payload.choice.wireValue)
                .putInt(EXTRA_NOTIFICATION_ID, notificationId)
                .apply {
                    payload.rpcId?.let { putString(EXTRA_RPC_ID, it) }
                    payload.roomId?.let { putString(EXTRA_ROOM_ID, it) }
                    payload.memberId?.let { putString(EXTRA_MEMBER_ID, it) }
                    payload.taskId?.let { putString(EXTRA_TASK_ID, it) }
                    putLong(EXTRA_EXECUTION_GENERATION, payload.executionGeneration.coerceAtLeast(1L))
                }
                .build()

            val request = OneTimeWorkRequestBuilder<NotificationActionRetryWorker>()
                .setInputData(input)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build(),
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                "approval_retry_${payload.requestId}",
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }
}

class NotificationActionRetryWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val requestId = inputData.getString(NotificationActionReceiver.EXTRA_REQUEST_ID)
            ?.takeIf { it.isNotBlank() } ?: return Result.failure()
        val choiceWire = inputData.getString(NotificationActionReceiver.EXTRA_CHOICE)
            ?: ApprovalChoice.DENY.wireValue
        val choice = ApprovalChoice.fromWire(choiceWire) ?: ApprovalChoice.DENY
        val notificationId = inputData.getInt(
            NotificationActionReceiver.EXTRA_NOTIFICATION_ID,
            requestId.hashCode(),
        )

        val tokenVault = TinkTokenVault(applicationContext)
        val prefs = PreferencesStore(applicationContext)
        val settings = prefs.settingsFlow.first()
        val auth = tokenVault.getAuthSession()
        val serverUrl = auth?.serverUrl?.ifBlank { settings.serverUrl } ?: settings.serverUrl
        if (serverUrl.isBlank()) return Result.failure()

        val payload = ApprovalDispatchPayload(
            serverUrl = serverUrl,
            bearerToken = auth?.accessToken.orEmpty(),
            requestId = requestId,
            choice = choice,
            rpcId = inputData.getString(NotificationActionReceiver.EXTRA_RPC_ID),
            roomId = inputData.getString(NotificationActionReceiver.EXTRA_ROOM_ID),
            memberId = inputData.getString(NotificationActionReceiver.EXTRA_MEMBER_ID),
            taskId = inputData.getString(NotificationActionReceiver.EXTRA_TASK_ID),
            executionGeneration = inputData.getLong(NotificationActionReceiver.EXTRA_EXECUTION_GENERATION, 1L)
                .coerceAtLeast(1L),
        )

        return when (GatewayApprovalDispatcher(tokenVault).dispatch(payload)) {
            ApprovalDispatchResult.Succeeded -> {
                NotificationActionReceiver.updateOrDismissNotification(
                    applicationContext,
                    notificationId,
                    dismiss = true,
                    statusText = null,
                )
                Result.success()
            }
            is ApprovalDispatchResult.ExpiredOrMissing -> {
                NotificationActionReceiver.updateOrDismissNotification(
                    applicationContext,
                    notificationId,
                    dismiss = false,
                    statusText = applicationContext.getString(R.string.notif_approval_expired),
                )
                Result.success()
            }
            is ApprovalDispatchResult.TransientFailure -> {
                if (runAttemptCount >= 4) Result.failure() else Result.retry()
            }
        }
    }
}
