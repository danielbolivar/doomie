package dev.hermes.android.platform

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.provider.AlarmClock
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.hermes.android.DeepLinkTarget
import dev.hermes.android.MainActivity
import dev.hermes.android.PendingSharePayload
import dev.hermes.android.core.database.CachedWorkspaceSnapshot
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.ApprovalRequest
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.toPendingSharePayloadOrNull
import dev.hermes.android.ui.theme.DarkTintaColors
import dev.hermes.android.ui.theme.LightTintaColors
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

        // Unset default agent -> falls back cleanly to "Doomie"
        val defaultState = DoomieTalkWidget.loadWidgetState(context, prefs)
        assertEquals("Doomie", defaultState.agentName)
        assertEquals(DoomieDeepLinks.ACTION_NEW_CHAT, defaultState.voiceIntent.action)
        assertEquals(DoomieDeepLinks.ACTION_OPEN_CHAT, defaultState.chatIntent.action)
        assertEquals(MainActivity::class.java.name, defaultState.voiceIntent.component?.className)

        // Pinned agent -> propagated to both Widget and Quick Settings Tile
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
    fun `DoomieTalkWidget loads unread count, preview snippet, pending approval, and adaptive Light Dark palette`() = runBlocking {
        val baseContext: Context = RuntimeEnvironment.getApplication()
        val prefsFile = File(tempFolder.root, "widget_snapshot_prefs.preferences_pb")
        val prefs = PreferencesStore(PreferenceDataStoreFactory.create(produceFile = { prefsFile }))
        prefs.setDefaultTalkAgent("spark", "Spark")

        val snapshot = CachedWorkspaceSnapshot(
            agents = listOf(
                AgentProfile(
                    id = "spark",
                    displayName = "Spark",
                    unreadCount = 4,
                    hasPendingApproval = true,
                    lastPreview = "Fallback preview",
                ),
            ),
            groups = emptyList(),
            projects = emptyList(),
            sessions = mapOf(
                "agent:spark" to ChatSession(
                    id = "sess-spark",
                    kind = HomeItemKind.AGENT,
                    targetId = "spark",
                    title = "Spark",
                    agentProfileId = "spark",
                    messages = listOf(
                        ChatMessage(
                            id = "m-1",
                            author = MessageAuthor.AGENT,
                            senderName = "Spark",
                            text = "Ready to deploy\nwith one approval pending.",
                            timestampLabel = "09:15",
                        ),
                    ),
                    pendingApproval = ApprovalRequest(
                        requestId = "req-1",
                        sessionId = "sess-spark",
                        toolName = "terminal",
                        command = "git push",
                    ),
                ),
            ),
            pinnedKeys = emptySet(),
        )

        val widgetState = DoomieTalkWidget.loadWidgetState(
            context = baseContext,
            preferencesStore = prefs,
            snapshotOverride = snapshot,
        )
        assertEquals("spark", widgetState.agentId)
        assertEquals("Spark", widgetState.agentName)
        assertEquals(4, widgetState.unreadCount)
        assertTrue(widgetState.hasPendingApproval)
        assertEquals("Ready to deploy with one approval pending.", widgetState.latestPreview)

        val dayConfig = Configuration(baseContext.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_NO
        }
        val nightConfig = Configuration(baseContext.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES
        }
        val dayContext = baseContext.createConfigurationContext(dayConfig)
        val nightContext = baseContext.createConfigurationContext(nightConfig)

        assertEquals(LightTintaColors.bg, DoomieTalkWidget.Palette.BgColor.getColor(dayContext))
        assertEquals(DarkTintaColors.bg, DoomieTalkWidget.Palette.BgColor.getColor(nightContext))
        assertEquals(LightTintaColors.surface, DoomieTalkWidget.Palette.SurfaceColor.getColor(dayContext))
        assertEquals(DarkTintaColors.surface, DoomieTalkWidget.Palette.SurfaceColor.getColor(nightContext))
        assertEquals(LightTintaColors.ink, DoomieTalkWidget.Palette.InkColor.getColor(dayContext))
        assertEquals(DarkTintaColors.ink, DoomieTalkWidget.Palette.InkColor.getColor(nightContext))
    }

    @Test
    fun `MainActivity extractDeepLink parses OPEN_VOICE, Share, ProcessText, and hermes URIs safely`() {
        val context: Context = RuntimeEnvironment.getApplication()

        val voiceTarget = MainActivity.extractDeepLink(DoomieDeepLinks.openVoiceIntent(context, "spark"))
        assertEquals(
            DeepLinkTarget.Chat(agentId = "spark", sessionKey = null, startDictation = true),
            voiceTarget,
        )

        val shareTextIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Article")
            putExtra(Intent.EXTRA_TEXT, "https://example.com/post")
        }
        val shareTextTarget = MainActivity.extractDeepLink(shareTextIntent)
        assertEquals(
            DeepLinkTarget.Share(
                text = "Article\nhttps://example.com/post",
                uris = emptyList(),
                mimeType = "text/plain",
            ),
            shareTextTarget,
        )
        assertEquals(
            PendingSharePayload(
                text = "Article\nhttps://example.com/post",
                uris = emptyList(),
                mimeType = "text/plain",
                isProcessText = false,
            ),
            shareTextTarget?.toPendingSharePayloadOrNull(),
        )

        val shareMultiIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_TEXT, "Screenshots")
            putParcelableArrayListExtra(
                Intent.EXTRA_STREAM,
                arrayListOf(Uri.parse("content://media/1"), Uri.parse("content://media/2")),
            )
        }
        assertEquals(
            DeepLinkTarget.Share(
                text = "Screenshots",
                uris = listOf("content://media/1", "content://media/2"),
                mimeType = "image/*",
            ),
            MainActivity.extractDeepLink(shareMultiIntent),
        )

        val processTextIntent = Intent(Intent.ACTION_PROCESS_TEXT).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_PROCESS_TEXT, "Explain this stack trace")
        }
        val processTextTarget = MainActivity.extractDeepLink(processTextIntent)
        assertEquals(
            DeepLinkTarget.ProcessText(selectedText = "Explain this stack trace"),
            processTextTarget,
        )
        assertEquals(
            PendingSharePayload(
                text = "Explain this stack trace",
                uris = emptyList(),
                mimeType = "text/plain",
                isProcessText = true,
            ),
            processTextTarget?.toPendingSharePayloadOrNull(),
        )

        val pairingUri = "hermes://connect?url=https://hermes.example:9120&token=tok-1"
        assertEquals(
            DeepLinkTarget.ConnectPairing(rawUri = pairingUri),
            MainActivity.extractDeepLink(Intent(Intent.ACTION_VIEW, Uri.parse(pairingUri))),
        )
        assertEquals(
            DeepLinkTarget.Project(projectId = "proj-42"),
            MainActivity.extractDeepLink(Intent(Intent.ACTION_VIEW, Uri.parse("hermes://project/proj-42"))),
        )
        assertEquals(
            DeepLinkTarget.Chat(agentId = "spark", sessionKey = null, startDictation = true),
            MainActivity.extractDeepLink(Intent(Intent.ACTION_VIEW, Uri.parse("hermes://chat/spark?voice=true"))),
        )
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
