package dev.hermes.android.notifications

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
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
    val executionGeneration: Long = 0L,
)

sealed interface ApprovalDispatchResult {
    data object Succeeded : ApprovalDispatchResult
    data class ExpiredOrMissing(val reason: String) : ApprovalDispatchResult
    data class TransientFailure(val reason: String) : ApprovalDispatchResult
}

fun interface NotificationApprovalDispatcher {
    suspend fun dispatch(payload: ApprovalDispatchPayload): ApprovalDispatchResult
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
                    executionGeneration = payload.executionGeneration,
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

/**
 * Handles inline Approve (`ONCE`) / Deny (`DENY`) notification actions directly via `goAsync()`
 * without opening the UI, falling back to [NotificationActionRetryWorker] if offline.
 */
class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_APPROVAL_RESPOND) return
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
    ) {
        val requestId = intent.getStringExtra(EXTRA_REQUEST_ID)?.takeIf { it.isNotBlank() } ?: return
        val choiceWire = intent.getStringExtra(EXTRA_CHOICE) ?: ApprovalChoice.DENY.wireValue
        val choice = ApprovalChoice.fromWire(choiceWire) ?: ApprovalChoice.DENY
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, requestId.hashCode())
        val rpcId = intent.getStringExtra(EXTRA_RPC_ID)
        val roomId = intent.getStringExtra(EXTRA_ROOM_ID)
        val memberId = intent.getStringExtra(EXTRA_MEMBER_ID)
        val taskId = intent.getStringExtra(EXTRA_TASK_ID)
        val executionGen = intent.getLongExtra(EXTRA_EXECUTION_GENERATION, 0L)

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
                    statusText = "Approval request already expired or resolved.",
                )
            }
            is ApprovalDispatchResult.TransientFailure -> {
                enqueueRetry(context, payload, notificationId)
                updateOrDismissNotification(
                    context = context,
                    notificationId = notificationId,
                    dismiss = false,
                    statusText = "Offline — queued your decision to send automatically.",
                )
            }
        }
    }

    companion object {
        const val ACTION_APPROVAL_RESPOND = "dev.hermes.android.notifications.ACTION_APPROVAL_RESPOND"
        const val EXTRA_REQUEST_ID = "extra_request_id"
        const val EXTRA_CHOICE = "extra_choice"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_RPC_ID = "extra_rpc_id"
        const val EXTRA_ROOM_ID = "extra_room_id"
        const val EXTRA_MEMBER_ID = "extra_member_id"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_EXECUTION_GENERATION = "extra_execution_generation"

        internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO
        internal var vaultFactory: (Context) -> TokenVault = { ctx -> TinkTokenVault(ctx.applicationContext) }
        internal var dispatcherFactory: (TokenVault) -> NotificationApprovalDispatcher =
            { vault -> GatewayApprovalDispatcher(vault) }

        fun buildActionIntent(
            context: Context,
            requestId: String,
            choice: ApprovalChoice,
            notificationId: Int,
            rpcId: String? = null,
            roomId: String? = null,
            memberId: String? = null,
            taskId: String? = null,
            executionGeneration: Long = 0L,
        ): Intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_APPROVAL_RESPOND
            putExtra(EXTRA_REQUEST_ID, requestId)
            putExtra(EXTRA_CHOICE, choice.wireValue)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            if (!rpcId.isNullOrBlank()) putExtra(EXTRA_RPC_ID, rpcId)
            if (!roomId.isNullOrBlank()) putExtra(EXTRA_ROOM_ID, roomId)
            if (!memberId.isNullOrBlank()) putExtra(EXTRA_MEMBER_ID, memberId)
            if (!taskId.isNullOrBlank()) putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_EXECUTION_GENERATION, executionGeneration)
        }

        internal fun updateOrDismissNotification(
            context: Context,
            notificationId: Int,
            dismiss: Boolean,
            statusText: String?,
        ) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (dismiss) {
                manager.cancel(notificationId)
                return
            }
            NotificationChannels.ensureCreated(context)
            val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_APPROVALS)
                .setSmallIcon(R.drawable.ic_tile_talk)
                .setContentTitle("Doomie")
                .setContentText(statusText ?: "Decision updated.")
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
                    putLong(EXTRA_EXECUTION_GENERATION, payload.executionGeneration)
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
            executionGeneration = inputData.getLong(NotificationActionReceiver.EXTRA_EXECUTION_GENERATION, 0L),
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
                    statusText = "Approval request already expired or resolved.",
                )
                Result.success()
            }
            is ApprovalDispatchResult.TransientFailure -> {
                if (runAttemptCount >= 4) Result.failure() else Result.retry()
            }
        }
    }
}
