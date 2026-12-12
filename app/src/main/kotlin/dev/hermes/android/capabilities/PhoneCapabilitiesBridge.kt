package dev.hermes.android.capabilities

import android.Manifest
import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.CalendarContract
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.hermes.android.R
import dev.hermes.android.core.model.PhoneCapabilityKind
import dev.hermes.android.core.protocol.DeviceRegistrationResponse
import dev.hermes.android.core.protocol.HermesHttpClient
import dev.hermes.android.core.protocol.PendingDeviceRequestDto
import dev.hermes.android.data.PreferencesStore
import dev.hermes.android.notifications.NotificationChannels
import dev.hermes.android.security.TinkTokenVault
import dev.hermes.android.security.TokenVault
import dev.hermes.android.security.VaultTokenProvider
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.util.concurrent.TimeUnit

data class CapabilityExecutionResult(
    val ok: Boolean,
    val result: JsonElement = JsonObject(emptyMap()),
    val error: String? = null,
)

data class CalendarEventRecord(
    val id: Long,
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val location: String,
)

fun interface RuntimePermissionChecker {
    fun hasPermission(context: Context, permission: String): Boolean
}

fun interface ForegroundStateChecker {
    fun isAppForegrounded(context: Context): Boolean
}

interface CapabilityPlatformAdapter {
    fun launchActivity(context: Context, intent: Intent)
    fun postActionNotification(context: Context, notificationId: Int, title: String, body: String, pendingIntent: PendingIntent)
    fun scheduleReminder(context: Context, reminderId: String, title: String, body: String, delayMillis: Long)
    fun queryCalendarEvents(context: Context, startMillis: Long, endMillis: Long, query: String?, limit: Int): List<CalendarEventRecord>
}

interface DeviceConnectorClient {
    suspend fun registerCapabilities(
        baseUrl: String,
        deviceId: String,
        capabilities: List<String>,
        deviceToken: String?,
        profile: String?,
        bearerToken: String?,
    ): DeviceRegistrationResponse

    suspend fun claimPendingRequests(
        baseUrl: String,
        deviceId: String,
        deviceToken: String,
        profile: String?,
        bearerToken: String?,
    ): List<PendingDeviceRequestDto>

    suspend fun submitToolResult(
        baseUrl: String,
        deviceId: String,
        requestId: String,
        deviceToken: String,
        result: JsonElement,
        ok: Boolean,
        error: String?,
        profile: String?,
        bearerToken: String?,
    )
}

class HttpDeviceConnectorClient(
    private val httpClient: HermesHttpClient,
) : DeviceConnectorClient {
    override suspend fun registerCapabilities(
        baseUrl: String,
        deviceId: String,
        capabilities: List<String>,
        deviceToken: String?,
        profile: String?,
        bearerToken: String?,
    ): DeviceRegistrationResponse =
        httpClient.registerDeviceCapabilities(
            baseUrl = baseUrl,
            deviceId = deviceId,
            capabilities = capabilities,
            deviceToken = deviceToken,
            profile = profile,
            bearerToken = bearerToken,
        )

    override suspend fun claimPendingRequests(
        baseUrl: String,
        deviceId: String,
        deviceToken: String,
        profile: String?,
        bearerToken: String?,
    ): List<PendingDeviceRequestDto> =
        httpClient.claimPendingDeviceRequests(
            baseUrl = baseUrl,
            deviceId = deviceId,
            deviceToken = deviceToken,
            profile = profile,
            bearerToken = bearerToken,
        )

    override suspend fun submitToolResult(
        baseUrl: String,
        deviceId: String,
        requestId: String,
        deviceToken: String,
        result: JsonElement,
        ok: Boolean,
        error: String?,
        profile: String?,
        bearerToken: String?,
    ) {
        httpClient.submitDeviceToolResult(
            baseUrl = baseUrl,
            deviceId = deviceId,
            requestId = requestId,
            deviceToken = deviceToken,
            result = result,
            ok = ok,
            error = error,
            profile = profile,
            bearerToken = bearerToken,
        )
    }
}

class AndroidCapabilityPlatformAdapter : CapabilityPlatformAdapter {
    override fun launchActivity(context: Context, intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    override fun postActionNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        pendingIntent: PendingIntent,
    ) {
        NotificationChannels.ensureCreated(context)
        val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_REPLIES)
            .setSmallIcon(R.drawable.ic_tile_talk)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        postSystemNotification(context, notificationId, notification)
    }

    override fun scheduleReminder(
        context: Context,
        reminderId: String,
        title: String,
        body: String,
        delayMillis: Long,
    ) {
        val data = Data.Builder()
            .putString(ReminderNotificationWorker.KEY_REMINDER_ID, reminderId)
            .putString(ReminderNotificationWorker.KEY_TITLE, title)
            .putString(ReminderNotificationWorker.KEY_BODY, body)
            .build()
        val request = OneTimeWorkRequestBuilder<ReminderNotificationWorker>()
            .setInitialDelay(delayMillis.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
            .setInputData(data)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueue(request)
    }

    override fun queryCalendarEvents(
        context: Context,
        startMillis: Long,
        endMillis: Long,
        query: String?,
        limit: Int,
    ): List<CalendarEventRecord> {
        val projection = arrayOf(
            CalendarContract.Events._ID,
            CalendarContract.Events.TITLE,
            CalendarContract.Events.DTSTART,
            CalendarContract.Events.DTEND,
            CalendarContract.Events.EVENT_LOCATION,
        )
        val selection = "${CalendarContract.Events.DTSTART} >= ? AND ${CalendarContract.Events.DTSTART} <= ?"
        val selectionArgs = arrayOf(startMillis.toString(), endMillis.toString())
        val sortOrder = "${CalendarContract.Events.DTSTART} ASC"

        val results = mutableListOf<CalendarEventRecord>()
        context.contentResolver.query(
            CalendarContract.Events.CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            sortOrder,
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events._ID)
            val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events.TITLE)
            val startIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events.DTSTART)
            val endIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events.DTEND)
            val locIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events.EVENT_LOCATION)
            val filter = query?.trim()?.lowercase().orEmpty()

            while (cursor.moveToNext() && results.size < limit) {
                val title = cursor.getString(titleIdx).orEmpty()
                val location = cursor.getString(locIdx).orEmpty()
                if (filter.isNotEmpty() &&
                    !title.lowercase().contains(filter) &&
                    !location.lowercase().contains(filter)
                ) {
                    continue
                }
                results += CalendarEventRecord(
                    id = cursor.getLong(idIdx),
                    title = title,
                    startMillis = cursor.getLong(startIdx),
                    endMillis = cursor.getLong(endIdx),
                    location = location,
                )
            }
        }
        return results
    }

    companion object {
        internal fun postSystemNotification(context: Context, id: Int, notification: Notification) {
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
}

class ReminderNotificationWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val reminderId = inputData.getString(KEY_REMINDER_ID) ?: "reminder"
        val title = inputData.getString(KEY_TITLE) ?: "Doomie Reminder"
        val body = inputData.getString(KEY_BODY) ?: "Scheduled reminder"

        NotificationChannels.ensureCreated(applicationContext)
        val notification = NotificationCompat.Builder(applicationContext, NotificationChannels.CHANNEL_REPLIES)
            .setSmallIcon(R.drawable.ic_tile_talk)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        AndroidCapabilityPlatformAdapter.postSystemNotification(
            applicationContext,
            reminderId.hashCode(),
            notification,
        )
        return Result.success()
    }

    companion object {
        const val KEY_REMINDER_ID = "reminder_id"
        const val KEY_TITLE = "title"
        const val KEY_BODY = "body"
    }
}

/**
 * Opt-in phone capabilities bridge (`hermes-mobile-app-connector` v2.0.3).
 * Every tool is strictly gated by [PreferencesStore] `enabledCapabilities` AND Android runtime
 * permissions (`READ_CALENDAR`, `POST_NOTIFICATIONS`), and handles Android 10+/14+ background
 * activity launch restrictions safely.
 */
class PhoneCapabilitiesBridge(
    private val context: Context,
    private val preferencesStore: PreferencesStore = PreferencesStore(context),
    private val tokenVault: TokenVault = TinkTokenVault(context),
    private val connectorClient: DeviceConnectorClient = HttpDeviceConnectorClient(
        HermesHttpClient(tokenProvider = VaultTokenProvider(tokenVault)),
    ),
    private val permissionChecker: RuntimePermissionChecker = RuntimePermissionChecker { ctx, perm ->
        ContextCompat.checkSelfPermission(ctx, perm) == PackageManager.PERMISSION_GRANTED
    },
    private val foregroundChecker: ForegroundStateChecker = ForegroundStateChecker { ctx ->
        defaultIsForegrounded(ctx)
    },
    private val platformAdapter: CapabilityPlatformAdapter = AndroidCapabilityPlatformAdapter(),
) {

    suspend fun syncEnabledCapabilities(profile: String? = null): Boolean {
        val settings = preferencesStore.settingsFlow.first()
        val auth = tokenVault.getAuthSession()
        val keys = tokenVault.getConnectorKeys() ?: return false
        val serverUrl = auth?.serverUrl?.ifBlank { settings.serverUrl } ?: settings.serverUrl
        if (serverUrl.isBlank() || keys.deviceId.isBlank()) return false

        val wireNames = settings.enabledCapabilities.map { it.toWireCapability() }
        val resp = connectorClient.registerCapabilities(
            baseUrl = serverUrl,
            deviceId = keys.deviceId,
            capabilities = wireNames,
            deviceToken = keys.deviceToken,
            profile = profile,
            bearerToken = auth?.accessToken,
        )
        if (!resp.deviceToken.isNullOrBlank() && resp.deviceToken != keys.deviceToken) {
            tokenVault.saveConnectorKeys(keys.copy(deviceToken = resp.deviceToken))
        }
        return true
    }

    suspend fun pollAndExecutePending(profile: String? = null): Int {
        val settings = preferencesStore.settingsFlow.first()
        val auth = tokenVault.getAuthSession()
        val keys = tokenVault.getConnectorKeys() ?: return 0
        val deviceToken = keys.deviceToken?.takeIf { it.isNotBlank() } ?: return 0
        val deviceId = keys.deviceId.takeIf { it.isNotBlank() } ?: return 0
        val serverUrl = (auth?.serverUrl?.ifBlank { settings.serverUrl } ?: settings.serverUrl)
            .takeIf { it.isNotBlank() } ?: return 0

        val pending = runCatching {
            connectorClient.claimPendingRequests(
                baseUrl = serverUrl,
                deviceId = deviceId,
                deviceToken = deviceToken,
                profile = profile,
                bearerToken = auth?.accessToken,
            )
        }.getOrDefault(emptyList())

        var executedCount = 0
        for (req in pending) {
            val execResult = executeTool(
                toolName = req.toolName,
                params = req.params,
                enabledCapabilities = settings.enabledCapabilities,
            )
            runCatching {
                connectorClient.submitToolResult(
                    baseUrl = serverUrl,
                    deviceId = deviceId,
                    requestId = req.requestId,
                    deviceToken = deviceToken,
                    result = execResult.result,
                    ok = execResult.ok,
                    error = execResult.error,
                    profile = req.profile ?: profile,
                    bearerToken = auth?.accessToken,
                )
            }
            executedCount++
        }
        return executedCount
    }

    suspend fun executeTool(
        toolName: String,
        params: JsonObject,
        enabledCapabilities: Set<PhoneCapabilityKind>? = null,
    ): CapabilityExecutionResult {
        val enabled = enabledCapabilities ?: preferencesStore.settingsFlow.first().enabledCapabilities
        val kind = mapToolToCapability(toolName)
            ?: return CapabilityExecutionResult(
                ok = false,
                error = "Unsupported phone capability tool: $toolName",
            )

        if (kind !in enabled) {
            return CapabilityExecutionResult(
                ok = false,
                error = "Capability ${kind.name} is disabled by user settings",
            )
        }

        return when (kind) {
            PhoneCapabilityKind.ALARMS -> executeAlarm(params)
            PhoneCapabilityKind.TIMERS -> executeTimer(params)
            PhoneCapabilityKind.REMINDERS -> executeReminder(params)
            PhoneCapabilityKind.CALENDAR_QUERY -> executeCalendarQuery(params)
        }
    }

    private fun executeAlarm(params: JsonObject): CapabilityExecutionResult {
        val hour = params.intField("hour") ?: return CapabilityExecutionResult(
            ok = false,
            error = "Missing required 'hour' parameter",
        )
        val minutes = params.intField("minutes") ?: params.intField("minute") ?: 0
        val message = params.stringField("message") ?: params.stringField("label") ?: "Doomie Alarm"
        val skipUi = params.booleanField("skip_ui") ?: true

        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minutes.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_MESSAGE, message)
            putExtra(AlarmClock.EXTRA_SKIP_UI, skipUi)
        }

        return dispatchClockIntent(
            intent = intent,
            notificationId = ("alarm:$hour:$minutes:$message").hashCode(),
            notificationTitle = "Set alarm for %02d:%02d".format(hour.coerceIn(0, 23), minutes.coerceIn(0, 59)),
            notificationBody = "Tap to confirm alarm: $message",
        )
    }

    private fun executeTimer(params: JsonObject): CapabilityExecutionResult {
        val seconds = params.intField("seconds")
            ?: params.intField("length")
            ?: params.intField("duration_seconds")
            ?: return CapabilityExecutionResult(
                ok = false,
                error = "Missing required 'seconds' parameter",
            )
        val message = params.stringField("message") ?: params.stringField("label") ?: "Doomie Timer"
        val skipUi = params.booleanField("skip_ui") ?: true

        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1))
            putExtra(AlarmClock.EXTRA_MESSAGE, message)
            putExtra(AlarmClock.EXTRA_SKIP_UI, skipUi)
        }

        return dispatchClockIntent(
            intent = intent,
            notificationId = ("timer:$seconds:$message").hashCode(),
            notificationTitle = "Start ${seconds}s timer",
            notificationBody = "Tap to start timer: $message",
        )
    }

    private fun dispatchClockIntent(
        intent: Intent,
        notificationId: Int,
        notificationTitle: String,
        notificationBody: String,
    ): CapabilityExecutionResult {
        val isForegrounded = foregroundChecker.isAppForegrounded(context)
        if (isForegrounded) {
            return runCatching {
                platformAdapter.launchActivity(context, intent)
                CapabilityExecutionResult(
                    ok = true,
                    result = buildJsonObject {
                        put("status", "launched")
                    },
                )
            }.getOrElse { err ->
                CapabilityExecutionResult(
                    ok = false,
                    error = err.message ?: "Unable to launch clock intent",
                )
            }
        }

        // Background Activity Launch (BAL) restrictions on Android 10+/14+:
        // post an actionable notification instead of calling startActivity() from background.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !permissionChecker.hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        ) {
            return CapabilityExecutionResult(
                ok = false,
                error = "POST_NOTIFICATIONS permission required to prompt while backgrounded",
            )
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        platformAdapter.postActionNotification(
            context = context,
            notificationId = notificationId,
            title = notificationTitle,
            body = notificationBody,
            pendingIntent = pendingIntent,
        )
        return CapabilityExecutionResult(
            ok = true,
            result = buildJsonObject {
                put("status", "notification_posted")
                put("requires_tap", true)
            },
        )
    }

    private fun executeReminder(params: JsonObject): CapabilityExecutionResult {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !permissionChecker.hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        ) {
            return CapabilityExecutionResult(
                ok = false,
                error = "POST_NOTIFICATIONS permission denied",
            )
        }

        val title = params.stringField("title") ?: "Doomie Reminder"
        val body = params.stringField("body") ?: params.stringField("message") ?: title
        val delayMs = params.longField("delay_ms")
            ?: params.longField("delay_seconds")?.times(1000L)
            ?: params.longField("trigger_at_epoch_ms")?.let { (it - System.currentTimeMillis()).coerceAtLeast(0L) }
            ?: 0L
        val reminderId = params.stringField("id") ?: "rem-${System.currentTimeMillis()}"

        platformAdapter.scheduleReminder(
            context = context,
            reminderId = reminderId,
            title = title,
            body = body,
            delayMillis = delayMs,
        )
        return CapabilityExecutionResult(
            ok = true,
            result = buildJsonObject {
                put("status", "scheduled")
                put("reminder_id", reminderId)
                put("delay_ms", delayMs)
            },
        )
    }

    private fun executeCalendarQuery(params: JsonObject): CapabilityExecutionResult {
        if (!permissionChecker.hasPermission(context, Manifest.permission.READ_CALENDAR)) {
            return CapabilityExecutionResult(
                ok = false,
                error = "READ_CALENDAR permission denied",
            )
        }

        val now = System.currentTimeMillis()
        val startMs = params.longField("start_millis") ?: now
        val endMs = params.longField("end_millis") ?: (now + 7L * 24L * 60L * 60L * 1000L)
        val query = params.stringField("query")
        val limit = (params.intField("limit") ?: 25).coerceIn(1, 100)

        val events = runCatching {
            platformAdapter.queryCalendarEvents(context, startMs, endMs, query, limit)
        }.getOrElse { err ->
            return CapabilityExecutionResult(
                ok = false,
                error = err.message ?: "Calendar query failed",
            )
        }

        val eventsJson: JsonArray = buildJsonArray {
            events.forEach { ev ->
                add(
                    buildJsonObject {
                        put("id", ev.id)
                        put("title", ev.title)
                        put("start_millis", ev.startMillis)
                        put("end_millis", ev.endMillis)
                        put("location", ev.location)
                    },
                )
            }
        }
        return CapabilityExecutionResult(
            ok = true,
            result = buildJsonObject {
                put("events", eventsJson)
                put("count", events.size)
            },
        )
    }

    companion object {
        fun mapToolToCapability(toolName: String): PhoneCapabilityKind? =
            when (toolName.trim().lowercase()) {
                "alarms", "alarm.set", "alarms.create", "set_alarm", "create_alarm" -> PhoneCapabilityKind.ALARMS
                "timers", "timer.set", "timers.create", "set_timer", "create_timer" -> PhoneCapabilityKind.TIMERS
                "reminders", "reminder.create", "reminders.create", "set_reminder", "create_reminder" -> PhoneCapabilityKind.REMINDERS
                "calendar_query", "calendar.query", "calendar.list", "calendar.events", "query_calendar" ->
                    PhoneCapabilityKind.CALENDAR_QUERY
                else -> null
            }

        fun PhoneCapabilityKind.toWireCapability(): String =
            when (this) {
                PhoneCapabilityKind.ALARMS -> "alarms"
                PhoneCapabilityKind.TIMERS -> "timers"
                PhoneCapabilityKind.REMINDERS -> "reminders"
                PhoneCapabilityKind.CALENDAR_QUERY -> "calendar_query"
            }

        private fun defaultIsForegrounded(context: Context): Boolean {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
            val procs = am.runningAppProcesses ?: return false
            val pkg = context.packageName
            return procs.any { proc ->
                proc.processName == pkg &&
                    proc.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
            }
        }

        private fun JsonObject.stringField(key: String): String? =
            (this[key] as? JsonPrimitive)?.contentOrNull

        private fun JsonObject.intField(key: String): Int? =
            (this[key] as? JsonPrimitive)?.intOrNull

        private fun JsonObject.longField(key: String): Long? =
            (this[key] as? JsonPrimitive)?.longOrNull

        private fun JsonObject.booleanField(key: String): Boolean? =
            (this[key] as? JsonPrimitive)?.booleanOrNull
    }
}
