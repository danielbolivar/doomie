package dev.hermes.android.platform

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.hermes.android.MainActivity
import dev.hermes.android.capabilities.CalendarEventRecord
import dev.hermes.android.capabilities.CapabilityPlatformAdapter
import dev.hermes.android.capabilities.DeviceConnectorClient
import dev.hermes.android.capabilities.ForegroundStateChecker
import dev.hermes.android.capabilities.PhoneCapabilitiesBridge
import dev.hermes.android.capabilities.RuntimePermissionChecker
import dev.hermes.android.core.model.AuthMode
import dev.hermes.android.core.model.AuthSession
import dev.hermes.android.core.model.PhoneCapabilityKind
import dev.hermes.android.core.protocol.DeviceRegistrationResponse
import dev.hermes.android.core.protocol.PendingDeviceRequestDto
import dev.hermes.android.data.PreferencesStore
import dev.hermes.android.security.ConnectorKeyBundle
import dev.hermes.android.security.InMemoryTokenVault
import dev.hermes.android.tile.DoomieTalkTileService
import dev.hermes.android.widget.DoomieDeepLinks
import dev.hermes.android.widget.DoomieTalkWidget
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

@RunWith(RobolectricTestRunner::class)
class WidgetTileAndCapabilitiesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `DoomieTalkWidget and DoomieTalkTileService build Midnight Mint voice and chat deep links`() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val prefsFile = File(tempFolder.root, "widget_prefs.preferences_pb")
        val prefs = PreferencesStore(PreferenceDataStoreFactory.create(produceFile = { prefsFile }))

        // Unset default Talk agent -> falls back cleanly to "Doomie"
        val defaultState = DoomieTalkWidget.loadWidgetState(context, prefs)
        assertEquals("Doomie", defaultState.agentName)
        assertEquals(DoomieDeepLinks.ACTION_OPEN_VOICE, defaultState.voiceIntent.action)
        assertEquals(DoomieDeepLinks.ACTION_OPEN_CHAT, defaultState.chatIntent.action)
        assertEquals(MainActivity::class.java.name, defaultState.voiceIntent.component?.className)

        // Pinned Talk agent -> propagated to both Widget and Quick Settings Tile
        prefs.setDefaultTalkAgent("spark", "Spark")
        val state = DoomieTalkWidget.loadWidgetState(context, prefs)
        assertEquals("spark", state.agentId)
        assertEquals("Spark", state.agentName)
        assertEquals("spark", state.voiceIntent.getStringExtra(DoomieDeepLinks.EXTRA_AGENT_ID))
        assertEquals("spark", state.chatIntent.getStringExtra(DoomieDeepLinks.EXTRA_AGENT_ID))
        assertEquals("agent:spark", state.chatIntent.getStringExtra(DoomieDeepLinks.EXTRA_SESSION_KEY))

        val tileIntent = DoomieTalkTileService.buildLaunchIntent(context, prefs)
        assertEquals(DoomieDeepLinks.ACTION_OPEN_VOICE, tileIntent.action)
        assertEquals("spark", tileIntent.getStringExtra(DoomieDeepLinks.EXTRA_AGENT_ID))
        assertEquals(MainActivity::class.java.name, tileIntent.component?.className)
    }

    @Test
    fun `PhoneCapabilitiesBridge enforces opt-in and permission gating for alarms timers reminders and calendar`() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val prefsFile = File(tempFolder.root, "cap_prefs.preferences_pb")
        val prefs = PreferencesStore(PreferenceDataStoreFactory.create(produceFile = { prefsFile }))
        val vault = InMemoryTokenVault()
        val platform = FakeCapabilityPlatformAdapter()
        var isForegrounded = true
        val grantedPermissions = mutableSetOf(
            Manifest.permission.READ_CALENDAR,
            Manifest.permission.POST_NOTIFICATIONS,
        )

        val bridge = PhoneCapabilitiesBridge(
            context = context,
            preferencesStore = prefs,
            tokenVault = vault,
            connectorClient = FakeDeviceConnectorClient(),
            permissionChecker = RuntimePermissionChecker { _, perm -> perm in grantedPermissions },
            foregroundChecker = ForegroundStateChecker { isForegrounded },
            platformAdapter = platform,
        )

        // 1. Disabled by default -> refused
        val deniedDisabled = bridge.executeTool(
            toolName = "set_alarm",
            params = buildJsonObject {
                put("hour", 7)
                put("minutes", 30)
            },
        )
        assertFalse(deniedDisabled.ok)
        assertTrue(deniedDisabled.error!!.contains("disabled"))

        // 2. Enable ALARMS & TIMERS: foreground launches AlarmClock intent; background posts actionable notification (BAL-safe)
        prefs.setEnabledCapabilities(setOf(PhoneCapabilityKind.ALARMS, PhoneCapabilityKind.TIMERS))
        val fgAlarm = bridge.executeTool(
            toolName = "set_alarm",
            params = buildJsonObject {
                put("hour", 7)
                put("minutes", 15)
                put("message", "Standup")
            },
        )
        assertTrue(fgAlarm.ok)
        assertEquals(AlarmClock.ACTION_SET_ALARM, platform.launchedIntents.last().action)
        assertEquals(7, platform.launchedIntents.last().getIntExtra(AlarmClock.EXTRA_HOUR, -1))

        isForegrounded = false
        val bgTimer = bridge.executeTool(
            toolName = "set_timer",
            params = buildJsonObject {
                put("seconds", 120)
                put("message", "Tea")
            },
        )
        assertTrue(bgTimer.ok)
        assertEquals("notification_posted", bgTimer.result.jsonObject["status"]?.jsonPrimitive?.content)
        assertEquals(1, platform.postedActionNotifications.size)
        assertEquals(1, platform.launchedIntents.size) // did NOT crash with background startActivity

        // 3. REMINDERS gated by POST_NOTIFICATIONS
        prefs.setCapabilityEnabled(PhoneCapabilityKind.REMINDERS, true)
        grantedPermissions.remove(Manifest.permission.POST_NOTIFICATIONS)
        val remDenied = bridge.executeTool(
            toolName = "reminders.create",
            params = buildJsonObject {
                put("title", "Check PR")
                put("delay_seconds", 60)
            },
        )
        assertFalse(remDenied.ok)

        grantedPermissions.add(Manifest.permission.POST_NOTIFICATIONS)
        val remOk = bridge.executeTool(
            toolName = "reminders.create",
            params = buildJsonObject {
                put("title", "Check PR")
                put("delay_seconds", 60)
            },
        )
        assertTrue(remOk.ok)
        assertEquals(1, platform.scheduledReminders.size)
        assertEquals(60_000L, platform.scheduledReminders.first().second)

        // 4. CALENDAR_QUERY gated by READ_CALENDAR
        prefs.setCapabilityEnabled(PhoneCapabilityKind.CALENDAR_QUERY, true)
        grantedPermissions.remove(Manifest.permission.READ_CALENDAR)
        val calDenied = bridge.executeTool("calendar.query", JsonObject(emptyMap()))
        assertFalse(calDenied.ok)

        grantedPermissions.add(Manifest.permission.READ_CALENDAR)
        platform.calendarEvents += CalendarEventRecord(
            id = 11L,
            title = "Team Sync",
            startMillis = 1000L,
            endMillis = 2000L,
            location = "Meet",
        )
        val calOk = bridge.executeTool("calendar.query", buildJsonObject { put("query", "sync") })
        assertTrue(calOk.ok)
        assertEquals(1, calOk.result.jsonObject["events"]?.jsonArray?.size)
    }

    @Test
    fun `PhoneCapabilitiesBridge pollAndExecutePending claims requests and submits results`() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val prefsFile = File(tempFolder.root, "cap_poll_prefs.preferences_pb")
        val prefs = PreferencesStore(PreferenceDataStoreFactory.create(produceFile = { prefsFile }))
        prefs.saveServerUrl("https://hermes.example:9120")
        prefs.setEnabledCapabilities(setOf(PhoneCapabilityKind.CALENDAR_QUERY))

        val vault = InMemoryTokenVault()
        vault.saveAuthSession(
            AuthSession(
                serverUrl = "https://hermes.example:9120",
                mode = AuthMode.SESSION_TOKEN,
                accessToken = "tok-1",
            ),
        )
        vault.saveConnectorKeys(
            ConnectorKeyBundle(
                installKey = "ik",
                installId = "inst-1",
                previewKeyBase64 = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
                deviceId = "dev-1",
                deviceToken = "dt-1",
            ),
        )

        val fakeConnector = FakeDeviceConnectorClient(
            pending = listOf(
                PendingDeviceRequestDto(
                    requestId = "req-cal",
                    toolName = "calendar.query",
                    params = JsonObject(emptyMap()),
                ),
                PendingDeviceRequestDto(
                    requestId = "req-alarm-disabled",
                    toolName = "set_alarm",
                    params = buildJsonObject { put("hour", 8) },
                ),
            ),
        )
        val platform = FakeCapabilityPlatformAdapter().apply {
            calendarEvents += CalendarEventRecord(1L, "Standup", 100L, 200L, "")
        }

        val bridge = PhoneCapabilitiesBridge(
            context = context,
            preferencesStore = prefs,
            tokenVault = vault,
            connectorClient = fakeConnector,
            permissionChecker = RuntimePermissionChecker { _, _ -> true },
            foregroundChecker = ForegroundStateChecker { true },
            platformAdapter = platform,
        )

        val count = bridge.pollAndExecutePending()
        assertEquals(2, count)
        assertEquals(2, fakeConnector.submittedResults.size)
        assertTrue(fakeConnector.submittedResults[0].second)
        assertFalse(fakeConnector.submittedResults[1].second)
    }

    @Test
    fun `PhoneCapabilitiesBridge syncEnabledCapabilities persists returned deviceToken`() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val prefsFile = File(tempFolder.root, "cap_sync_prefs.preferences_pb")
        val prefs = PreferencesStore(PreferenceDataStoreFactory.create(produceFile = { prefsFile }))
        prefs.saveServerUrl("https://hermes.example:9120")
        prefs.setEnabledCapabilities(setOf(PhoneCapabilityKind.ALARMS))

        val vault = InMemoryTokenVault()
        vault.saveAuthSession(
            AuthSession(
                serverUrl = "https://hermes.example:9120",
                mode = AuthMode.SESSION_TOKEN,
                accessToken = "tok-1",
            ),
        )
        vault.saveConnectorKeys(
            ConnectorKeyBundle(
                installKey = "ik",
                installId = "inst-1",
                previewKeyBase64 = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
                deviceId = "dev-1",
                deviceToken = null,
            ),
        )

        val fakeConnector = FakeDeviceConnectorClient(
            registrationResponse = DeviceRegistrationResponse(
                ok = true,
                deviceId = "dev-1",
                deviceToken = "dt-rotated-99",
                capabilities = listOf("alarms"),
            ),
        )
        val bridge = PhoneCapabilitiesBridge(
            context = context,
            preferencesStore = prefs,
            tokenVault = vault,
            connectorClient = fakeConnector,
            permissionChecker = RuntimePermissionChecker { _, _ -> true },
            foregroundChecker = ForegroundStateChecker { true },
            platformAdapter = FakeCapabilityPlatformAdapter(),
        )

        assertTrue(bridge.syncEnabledCapabilities(profile = "default"))
        assertEquals("dt-rotated-99", vault.getConnectorKeys()?.deviceToken)
    }
}

private class FakeCapabilityPlatformAdapter : CapabilityPlatformAdapter {
    val launchedIntents = mutableListOf<Intent>()
    val postedActionNotifications = mutableListOf<Pair<Int, String>>()
    val scheduledReminders = mutableListOf<Pair<String, Long>>()
    val calendarEvents = mutableListOf<CalendarEventRecord>()

    override fun launchActivity(context: Context, intent: Intent) {
        launchedIntents += intent
    }

    override fun postActionNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        pendingIntent: PendingIntent,
    ) {
        postedActionNotifications += notificationId to title
    }

    override fun scheduleReminder(
        context: Context,
        reminderId: String,
        title: String,
        body: String,
        delayMillis: Long,
    ) {
        scheduledReminders += title to delayMillis
    }

    override fun queryCalendarEvents(
        context: Context,
        startMillis: Long,
        endMillis: Long,
        query: String?,
        limit: Int,
    ): List<CalendarEventRecord> {
        val filter = query?.lowercase().orEmpty()
        return calendarEvents
            .filter { filter.isEmpty() || it.title.lowercase().contains(filter) }
            .take(limit)
    }
}

private class FakeDeviceConnectorClient(
    private val pending: List<PendingDeviceRequestDto> = emptyList(),
    private val registrationResponse: DeviceRegistrationResponse = DeviceRegistrationResponse(ok = true, deviceId = "dev-1"),
) : DeviceConnectorClient {
    val submittedResults = mutableListOf<Triple<String, Boolean, String?>>()

    override suspend fun registerCapabilities(
        baseUrl: String,
        deviceId: String,
        capabilities: List<String>,
        deviceToken: String?,
        profile: String?,
        bearerToken: String?,
    ): DeviceRegistrationResponse = registrationResponse

    override suspend fun claimPendingRequests(
        baseUrl: String,
        deviceId: String,
        deviceToken: String,
        profile: String?,
        bearerToken: String?,
    ): List<PendingDeviceRequestDto> = pending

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
        submittedResults += Triple(requestId, ok, error)
    }
}
