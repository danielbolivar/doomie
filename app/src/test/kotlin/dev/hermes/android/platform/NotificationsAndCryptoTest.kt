package dev.hermes.android.platform

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.CalendarContract
import android.text.Spanned
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.hermes.android.MainActivity
import dev.hermes.android.R
import dev.hermes.android.capabilities.AndroidCapabilityPlatformAdapter
import dev.hermes.android.core.model.ApprovalChoice
import dev.hermes.android.core.model.AuthMode
import dev.hermes.android.core.model.AuthSession
import dev.hermes.android.core.model.RiskLevel
import dev.hermes.android.data.PreferencesStore
import dev.hermes.android.notifications.ApprovalDispatchPayload
import dev.hermes.android.notifications.ApprovalDispatchResult
import dev.hermes.android.notifications.ConnectorCrypto
import dev.hermes.android.notifications.HermesSessionService
import dev.hermes.android.notifications.NotificationActionReceiver
import dev.hermes.android.notifications.NotificationApprovalDispatcher
import dev.hermes.android.notifications.NotificationChannels
import dev.hermes.android.notifications.NotificationHandler
import dev.hermes.android.notifications.NotificationReplyDispatcher
import dev.hermes.android.notifications.NotificationTextFormatter
import dev.hermes.android.notifications.ParsedPushNotification
import dev.hermes.android.notifications.ReminderAlarmReceiver
import dev.hermes.android.notifications.ReplyDispatchPayload
import dev.hermes.android.notifications.UnifiedPushReceiver
import dev.hermes.android.notifications.registerUnifiedPushIfAvailable
import dev.hermes.android.security.ConnectorKeyBundle
import dev.hermes.android.security.InMemoryTokenVault
import dev.hermes.android.widget.DoomieDeepLinks
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowContentResolver
import org.unifiedpush.android.connector.FailedReason
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Base64
import javax.crypto.AEADBadTagException

@RunWith(RobolectricTestRunner::class)
class NotificationsAndCryptoTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `ConnectorCrypto AES-256-GCM decrypts valid sealed payload and rejects tampered AAD or bytes`() {
        val key = ByteArray(32) { (it + 1).toByte() }
        val installId = "install-abc-123"
        val plaintext = """{"type":"approval","title":"Spark","command":"npm test","risk":"high"}"""

        val sealed = ConnectorCrypto.encryptPreview(plaintext, key, installId)
        val decrypted = ConnectorCrypto.decryptPreview(sealed, key, installId)
        assertEquals(plaintext, decrypted)

        // Wrong installId -> AAD mismatch -> AEADBadTagException
        var aadRejected = false
        try {
            ConnectorCrypto.decryptPreview(sealed, key, "wrong-install-id")
        } catch (_: AEADBadTagException) {
            aadRejected = true
        }
        assertTrue(aadRejected)

        // Tampered ciphertext byte -> AEADBadTagException
        val raw = Base64.getDecoder().decode(sealed)
        raw[raw.size - 1] = (raw[raw.size - 1].toInt() xor 0xFF).toByte()
        val tampered = Base64.getEncoder().encodeToString(raw)
        var tamperRejected = false
        try {
            ConnectorCrypto.decryptPreview(tampered, key, installId)
        } catch (_: AEADBadTagException) {
            tamperRejected = true
        }
        assertTrue(tamperRejected)
    }

    @Test
    fun `NotificationChannels creates doomie_approvals doomie_replies and doomie_voice`() {
        val context: Context = RuntimeEnvironment.getApplication()
        NotificationChannels.ensureCreated(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        val channels = manager.notificationChannels.associateBy { it.id }

        assertEquals(NotificationManager.IMPORTANCE_HIGH, channels[NotificationChannels.CHANNEL_APPROVALS]?.importance)
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, channels[NotificationChannels.CHANNEL_REPLIES]?.importance)
        assertEquals(NotificationManager.IMPORTANCE_LOW, channels[NotificationChannels.CHANNEL_VOICE]?.importance)
    }

    @Test
    fun `HermesSessionService dynamically omits microphone FGS type when RECORD_AUDIO is denied`() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val withoutMic = HermesSessionService.computeForegroundServiceTypes(
                hasRecordAudioPermission = false,
                includeMicrophone = true,
                includeMediaPlayback = true,
                includeDataSync = true,
            )
            assertEquals(0, withoutMic and ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            assertTrue((withoutMic and ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) != 0)

            val withMic = HermesSessionService.computeForegroundServiceTypes(
                hasRecordAudioPermission = true,
                includeMicrophone = true,
                includeMediaPlayback = true,
                includeDataSync = true,
            )
            assertTrue((withMic and ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) != 0)
        }
    }

    @Test
    fun `NotificationHandler silences desktop_active replies, never suppresses high-risk approvals, and triggers data wake`() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val vault = InMemoryTokenVault()
        val previewKey = ByteArray(32) { (it * 3 + 7).toByte() }
        vault.saveConnectorKeys(
            ConnectorKeyBundle(
                installKey = "ik",
                installId = "inst-1",
                previewKeyBase64 = Base64.getEncoder().encodeToString(previewKey),
            ),
        )

        val postedNotifications = mutableListOf<Pair<Int, Notification>>()
        var dataWakeCount = 0
        val handler = NotificationHandler(
            context = context,
            tokenVault = vault,
            onDataWake = { dataWakeCount++ },
            notificationPoster = { _, id, notification ->
                postedNotifications += id to notification
            },
        )

        // 1. Sealed reply with desktop_active = true -> silent notification
        val replyJson = """{"type":"reply","title":"Spark","body":"Done","session_id":"s1","desktop_active":true}"""
        val sealedReply = ConnectorCrypto.encryptPreview(replyJson, previewKey, "inst-1")
        val replyPayload = """{"hermes":{"sealed":"$sealedReply"}}""".toByteArray(StandardCharsets.UTF_8)

        val parsedReply = handler.handlePushBytes(replyPayload)
        assertNotNull(parsedReply)
        assertTrue(parsedReply!!.silent)
        assertEquals(1, postedNotifications.size)
        assertEquals(NotificationChannels.CHANNEL_REPLIES, postedNotifications.last().second.channelId)

        // 2. Sealed high-risk approval with desktop_active = true -> NEVER suppressed, ONLY "Yes, this once" and "No" actions
        val approvalJson = """
            {
              "type":"approval",
              "title":"Spark",
              "command":"rm -rf /tmp/build",
              "risk":"high",
              "request_id":"req-high-1",
              "session_id":"s1",
              "desktop_active":true,
              "choices":["once","session","always","deny"]
            }
        """.trimIndent()
        val sealedApproval = ConnectorCrypto.encryptPreview(approvalJson, previewKey, "inst-1")
        val approvalPayload = """{"sealed":"$sealedApproval"}""".toByteArray(StandardCharsets.UTF_8)

        val parsedApproval = handler.handlePushBytes(approvalPayload)
        assertNotNull(parsedApproval)
        assertFalse(parsedApproval!!.silent)
        assertEquals(RiskLevel.HIGH, parsedApproval.risk)
        val approvalNotif = postedNotifications.last().second
        assertEquals(NotificationChannels.CHANNEL_APPROVALS, approvalNotif.channelId)
        val actionTitles = approvalNotif.actions?.map { it.title.toString() }.orEmpty()
        assertEquals(listOf("Yes, this once", "No"), actionTitles)

        // 3. Data wake push triggers PhoneCapabilitiesBridge wake callback
        val wakePayload = """{"type":"device_wake","wake":true}""".toByteArray(StandardCharsets.UTF_8)
        val parsedWake = handler.handlePushBytes(wakePayload)
        assertNotNull(parsedWake)
        assertEquals(1, dataWakeCount)
    }

    @Test
    fun `NotificationActionReceiver dispatches approval, handles expired requests, and queues retry on network error`() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val notifManager = context.getSystemService(NotificationManager::class.java)
        val shadowNotifManager = shadowOf(notifManager)

        val vault = InMemoryTokenVault()
        vault.saveAuthSession(
            AuthSession(
                serverUrl = "https://hermes.example:9120",
                mode = AuthMode.SESSION_TOKEN,
                accessToken = "tok-live",
            ),
        )
        val prefsFile = File(tempFolder.root, "notif_prefs.preferences_pb")
        val prefs = PreferencesStore(PreferenceDataStoreFactory.create(produceFile = { prefsFile }))
        prefs.saveServerUrl("https://hermes.example:9120")
        assertEquals("https://hermes.example:9120", prefs.settingsFlow.first().serverUrl)

        val receiver = NotificationActionReceiver()

        // 1. Success -> dismisses notification
        val notifId1 = 101
        notifManager.notify(notifId1, Notification.Builder(context, NotificationChannels.CHANNEL_APPROVALS).build())
        var capturedPayload: ApprovalDispatchPayload? = null
        val intentOnce = NotificationActionReceiver.buildActionIntent(
            context = context,
            requestId = "req-1",
            choice = ApprovalChoice.ONCE,
            notificationId = notifId1,
            rpcId = "srq-1",
        )
        receiver.handleIntent(
            context = context,
            intent = intentOnce,
            tokenVault = vault,
            preferencesStore = prefs,
            dispatcher = NotificationApprovalDispatcher { payload ->
                capturedPayload = payload
                ApprovalDispatchResult.Succeeded
            },
            enqueueRetry = { _, _, _ -> },
        )
        assertEquals("req-1", capturedPayload?.requestId)
        assertEquals(ApprovalChoice.ONCE, capturedPayload?.choice)
        assertEquals("tok-live", capturedPayload?.bearerToken)
        assertNull(shadowNotifManager.getNotification(notifId1))

        // 2. Expired/missing -> updates notification cleanly without retry
        var retryCount = 0
        val notifId2 = 102
        val intentDeny = NotificationActionReceiver.buildActionIntent(
            context = context,
            requestId = "req-expired",
            choice = ApprovalChoice.DENY,
            notificationId = notifId2,
        )
        receiver.handleIntent(
            context = context,
            intent = intentDeny,
            tokenVault = vault,
            preferencesStore = prefs,
            dispatcher = NotificationApprovalDispatcher {
                ApprovalDispatchResult.ExpiredOrMissing("Request expired")
            },
            enqueueRetry = { _, _, _ -> retryCount++ },
        )
        assertEquals(0, retryCount)
        assertNotNull(shadowNotifManager.getNotification(notifId2))

        // 3. Transient failure -> schedules WorkManager retry
        val notifId3 = 103
        val intentGroup = NotificationActionReceiver.buildActionIntent(
            context = context,
            requestId = "req-grp",
            choice = ApprovalChoice.ONCE,
            notificationId = notifId3,
            roomId = "room-1",
            memberId = "spark",
            taskId = "task-9",
            executionGeneration = 4L,
        )
        var retriedPayload: ApprovalDispatchPayload? = null
        receiver.handleIntent(
            context = context,
            intent = intentGroup,
            tokenVault = vault,
            preferencesStore = prefs,
            dispatcher = NotificationApprovalDispatcher {
                ApprovalDispatchResult.TransientFailure("timeout")
            },
            enqueueRetry = { _, payload, _ ->
                retryCount++
                retriedPayload = payload
            },
        )
        assertEquals(1, retryCount)
        assertEquals("room-1", retriedPayload?.roomId)
        assertEquals("spark", retriedPayload?.memberId)
        assertEquals(4L, retriedPayload?.executionGeneration)
    }

    @Test
    fun `NotificationTextFormatter renders real bold italic code spans and strips raw markdown`() {
        val context = RuntimeEnvironment.getApplication()
        val raw = """
            ## Summary
            Your **deploy** is *almost* done with `v0.2.4` — see [Release](https://example.com).
            - **Item one**
        """.trimIndent()

        val formatted = NotificationTextFormatter.formatBody(raw)
        val plain = formatted.toString()

        assertFalse(plain.contains("**"))
        assertFalse(plain.contains("`"))
        assertFalse(plain.contains("##"))
        assertFalse(plain.contains("https://example.com"))
        assertTrue(plain.contains("Summary"))
        assertTrue(plain.contains("Your deploy is almost done with v0.2.4 — see Release."))
        assertTrue(plain.contains("• Item one"))

        val spanned = formatted as Spanned
        val boldSpans = spanned.getSpans(0, spanned.length, StyleSpan::class.java)
            .filter { it.style == Typeface.BOLD }
        val italicSpans = spanned.getSpans(0, spanned.length, StyleSpan::class.java)
            .filter { it.style == Typeface.ITALIC }
        val monoSpans = spanned.getSpans(0, spanned.length, TypefaceSpan::class.java)
            .filter { it.family == "monospace" }

        assertTrue(boldSpans.isNotEmpty())
        assertTrue(italicSpans.isNotEmpty())
        assertTrue(monoSpans.isNotEmpty())

        val handler = NotificationHandler(context)
        val notification = handler.buildNotification(
            ParsedPushNotification(
                type = "reply",
                title = "**Chief of Staff**",
                body = "Check **this** update now",
                sessionId = "sess-fmt-1",
                agentId = "chief",
            ),
        )
        val extrasTitle = notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val extrasText = notification.extras.getCharSequence(Notification.EXTRA_TEXT)
        assertEquals("Chief of Staff", extrasTitle)
        assertEquals("Check this update now", extrasText?.toString())
        assertTrue(extrasText is Spanned)
    }

    @Test
    fun `NotificationHandler builds MessagingStyle replies with Direct Reply RemoteInput, Mark as read, and group summary`() {
        val context: Context = RuntimeEnvironment.getApplication()
        val posted = mutableListOf<Pair<Int, Notification>>()
        val handler = NotificationHandler(
            context = context,
            notificationPoster = { _, id, notif -> posted += id to notif },
        )

        // Two replies in same conversation accumulate in MessagingStyle
        handler.postDirectNotification(
            ParsedPushNotification(
                type = "reply",
                title = "Spark",
                body = "Build finished",
                sessionId = "sess-1",
                agentId = "spark",
                timestampMillis = 1_000L,
            ),
        )
        assertEquals(1, posted.size)
        handler.postDirectNotification(
            ParsedPushNotification(
                type = "reply",
                title = "Spark",
                body = "All tests green",
                sessionId = "sess-1",
                agentId = "spark",
                timestampMillis = 2_000L,
            ),
        )
        assertEquals(2, posted.size)
        val latestNotif = posted.last().second
        assertEquals(NotificationHandler.GROUP_KEY_REPLIES, latestNotif.group)
        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(latestNotif)
        assertNotNull(style)
        assertEquals(2, style!!.messages.size)
        assertEquals("Build finished", style.messages[0].text.toString())
        assertEquals("All tests green", style.messages[1].text.toString())
        assertNotNull("Expected Buddy avatar icon on MessagingStyle sender", style.messages[0].person?.icon)
        assertNotNull("Expected Buddy largeIcon on notification", latestNotif.getLargeIcon())

        // Verify Direct Reply (RemoteInput) and Mark as read actions
        val replyAction = NotificationCompat.getAction(latestNotif, 0)
        assertEquals(context.getString(R.string.notif_action_reply), replyAction?.title?.toString())
        assertEquals(
            NotificationActionReceiver.KEY_REPLY_TEXT,
            replyAction?.remoteInputs?.firstOrNull()?.resultKey,
        )
        val markReadAction = NotificationCompat.getAction(latestNotif, 1)
        assertEquals(context.getString(R.string.notif_action_mark_as_read), markReadAction?.title?.toString())

        // Second conversation triggers group summary notification
        handler.postDirectNotification(
            ParsedPushNotification(
                type = "reply",
                title = "Atlas",
                body = "Morning brief ready",
                sessionId = "sess-2",
                agentId = "atlas",
                timestampMillis = 3_000L,
            ),
        )
        val summaryPair = posted.last()
        assertEquals(NotificationHandler.SUMMARY_NOTIFICATION_ID, summaryPair.first)
        assertTrue((summaryPair.second.flags and Notification.FLAG_GROUP_SUMMARY) != 0)
        assertEquals(NotificationHandler.GROUP_KEY_REPLIES, summaryPair.second.group)
    }

    @Test
    fun `NotificationHandler suppresses SILENT and inter-agent replies`() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val posted = mutableListOf<Pair<Int, Notification>>()
        val handler = NotificationHandler(
            context = context,
            notificationPoster = { _, id, notif -> posted += id to notif },
        )

        handler.postDirectNotification(
            ParsedPushNotification(type = "reply", title = "Spark", body = "[SILENT]", sessionId = "s1"),
        )
        handler.postDirectNotification(
            ParsedPushNotification(type = "reply", title = "Spark", body = "NO_REPLY", sessionId = "s1"),
        )
        handler.handlePushBytes(
            """{"type":"reply","title":"Spark","body":"Message from Spark (@spark): ping","session_id":"s1"}"""
                .toByteArray(StandardCharsets.UTF_8),
        )
        assertTrue(posted.isEmpty())
    }

    @Test
    fun `NotificationActionReceiver handles RemoteInput Direct Reply and Mark as read actions`() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val notifManager = context.getSystemService(NotificationManager::class.java)
        val shadowNotifManager = shadowOf(notifManager)

        val vault = InMemoryTokenVault()
        vault.saveAuthSession(
            AuthSession(
                serverUrl = "https://hermes.example:9120",
                mode = AuthMode.SESSION_TOKEN,
                accessToken = "tok-reply",
            ),
        )
        val prefsFile = File(tempFolder.root, "reply_prefs.preferences_pb")
        val prefs = PreferencesStore(PreferenceDataStoreFactory.create(produceFile = { prefsFile }))
        prefs.saveServerUrl("https://hermes.example:9120")

        val receiver = NotificationActionReceiver()

        // 1. Direct Reply via RemoteInput
        val notifId = 501
        notifManager.notify(notifId, Notification.Builder(context, NotificationChannels.CHANNEL_REPLIES).build())
        val replyIntent = NotificationActionReceiver.buildDirectReplyIntent(
            context = context,
            notificationId = notifId,
            conversationKey = "sess-reply-1",
            sessionId = "sess-reply-1",
            agentId = "spark",
            title = "Spark",
        )
        val remoteInput = RemoteInput.Builder(NotificationActionReceiver.KEY_REPLY_TEXT).build()
        RemoteInput.addResultsToIntent(
            arrayOf(remoteInput),
            replyIntent,
            Bundle().apply { putCharSequence(NotificationActionReceiver.KEY_REPLY_TEXT, "Sounds good, ship it") },
        )

        var dispatchedReply: ReplyDispatchPayload? = null
        val markedReadKeys = mutableListOf<String>()
        receiver.handleIntent(
            context = context,
            intent = replyIntent,
            tokenVault = vault,
            preferencesStore = prefs,
            replyDispatcher = NotificationReplyDispatcher { payload ->
                dispatchedReply = payload
                ApprovalDispatchResult.Succeeded
            },
            onMarkAsRead = { _, key -> markedReadKeys += key },
        )
        assertEquals("Sounds good, ship it", dispatchedReply?.replyText)
        assertEquals("sess-reply-1", dispatchedReply?.sessionId)
        assertEquals("spark", dispatchedReply?.agentId)
        assertEquals("tok-reply", dispatchedReply?.bearerToken)
        assertEquals(listOf("agent:spark"), markedReadKeys)
        assertNull(shadowNotifManager.getNotification(notifId))

        // 2. Mark as read cancels notification and clears unread state
        val notifIdRead = 502
        notifManager.notify(notifIdRead, Notification.Builder(context, NotificationChannels.CHANNEL_REPLIES).build())
        val markReadIntent = NotificationActionReceiver.buildMarkReadIntent(
            context = context,
            notificationId = notifIdRead,
            conversationKey = "group:room-7",
            roomId = "room-7",
        )
        receiver.handleIntent(
            context = context,
            intent = markReadIntent,
            tokenVault = vault,
            preferencesStore = prefs,
            onMarkAsRead = { _, key -> markedReadKeys += key },
        )
        assertNull(shadowNotifManager.getNotification(notifIdRead))
        assertEquals(listOf("agent:spark", "group:room-7"), markedReadKeys)
    }

    @Test
    fun `UnifiedPushReceiver registerUnifiedPushIfAvailable checks distributors and handles registration failures`() {
        val context: Context = RuntimeEnvironment.getApplication()
        val origProviders = UnifiedPushReceiver.distributorsProvider
        val origRegistrar = UnifiedPushReceiver.unifiedPushRegistrar
        try {
            UnifiedPushReceiver.distributorsProvider = { emptyList() }
            assertFalse(registerUnifiedPushIfAvailable(context))

            var registeredInstance: String? = null
            UnifiedPushReceiver.distributorsProvider = { listOf("org.example.ntfy") }
            UnifiedPushReceiver.unifiedPushRegistrar = { _, instance, _ ->
                registeredInstance = instance
            }
            assertTrue(registerUnifiedPushIfAvailable(context, instance = "doomie"))
            assertEquals("doomie", registeredInstance)

            UnifiedPushReceiver().onRegistrationFailed(context, FailedReason.ACTION_REQUIRED, "doomie")
            assertEquals(FailedReason.ACTION_REQUIRED, UnifiedPushReceiver.lastRegistrationFailure)
        } finally {
            UnifiedPushReceiver.distributorsProvider = origProviders
            UnifiedPushReceiver.unifiedPushRegistrar = origRegistrar
            UnifiedPushReceiver.lastRegistrationFailure = null
        }
    }

    @Test
    fun `UnifiedPushReceiver handleNewEndpoint and handleUnregistered sync pushRelayUrl, pushEndpoint, and pushEnabled`() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val prefsFile = File(tempFolder.root, "up_endpoint_prefs.preferences_pb")
        val prefs = PreferencesStore(PreferenceDataStoreFactory.create(produceFile = { prefsFile }))
        val receiver = UnifiedPushReceiver()

        receiver.handleNewEndpoint(context, "https://ntfy.sh/doomie-abc", prefs)
        val enabledSettings = prefs.settingsFlow.first()
        assertEquals("https://ntfy.sh/doomie-abc", enabledSettings.pushRelayUrl)
        assertEquals("https://ntfy.sh/doomie-abc", enabledSettings.pushEndpoint)
        assertTrue(enabledSettings.pushEnabled)

        receiver.handleUnregistered(context, prefs)
        val clearedSettings = prefs.settingsFlow.first()
        assertEquals("", clearedSettings.pushRelayUrl)
        assertEquals("", clearedSettings.pushEndpoint)
        assertFalse(clearedSettings.pushEnabled)
    }

    @Test
    fun `Group approval push payloads and NotificationActionReceiver coerce executionGeneration to at least 1L and preserve taskId`() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val vault = InMemoryTokenVault()
        vault.saveAuthSession(
            AuthSession(
                serverUrl = "https://hermes.example:9120",
                mode = AuthMode.SESSION_TOKEN,
                accessToken = "tok-grp",
            ),
        )
        val prefsFile = File(tempFolder.root, "grp_approval_prefs.preferences_pb")
        val prefs = PreferencesStore(PreferenceDataStoreFactory.create(produceFile = { prefsFile }))
        prefs.saveServerUrl("https://hermes.example:9120")

        val posted = mutableListOf<Pair<Int, Notification>>()
        val handler = NotificationHandler(
            context = context,
            tokenVault = vault,
            notificationPoster = { _, id, notif -> posted += id to notif },
        )

        // 1. Omitted/zero execution_generation in group approval payload coerces to 1L and preserves task_id
        val zeroGenJson = """
            {
              "type": "approval",
              "title": "Spark",
              "command": "pytest",
              "request_id": "req-grp-0",
              "room_id": "room-99",
              "member_id": "spark",
              "task_id": "task-42",
              "execution_generation": 0
            }
        """.trimIndent().toByteArray(StandardCharsets.UTF_8)
        val parsedZero = handler.handlePushBytes(zeroGenJson)
        assertNotNull(parsedZero)
        assertEquals("task-42", parsedZero!!.taskId)
        assertEquals(1L, parsedZero.executionGeneration)
        val approvePending = posted.last().second.actions?.firstOrNull()?.actionIntent
        assertNotNull(approvePending)
        val approveIntent = shadowOf(approvePending).savedIntent
        assertEquals("task-42", approveIntent.getStringExtra(NotificationActionReceiver.EXTRA_TASK_ID))
        assertEquals(1L, approveIntent.getLongExtra(NotificationActionReceiver.EXTRA_EXECUTION_GENERATION, -1L))

        // 2. Real execution_generation >= 1L is preserved intact
        val realGenJson = """
            {
              "type": "approval",
              "title": "Spark",
              "command": "pytest",
              "request_id": "req-grp-7",
              "room_id": "room-99",
              "member_id": "spark",
              "task_id": "task-77",
              "execution_generation": 7
            }
        """.trimIndent().toByteArray(StandardCharsets.UTF_8)
        val parsedSeven = handler.handlePushBytes(realGenJson)
        assertEquals(7L, parsedSeven?.executionGeneration)
        assertEquals("task-77", parsedSeven?.taskId)

        // 3. NotificationActionReceiver coerces raw 0L intent extra to 1L before dispatching
        val receiver = NotificationActionReceiver()
        val rawZeroIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_APPROVAL_RESPOND
            putExtra(NotificationActionReceiver.EXTRA_REQUEST_ID, "req-raw-0")
            putExtra(NotificationActionReceiver.EXTRA_CHOICE, ApprovalChoice.ONCE.wireValue)
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, 701)
            putExtra(NotificationActionReceiver.EXTRA_ROOM_ID, "room-99")
            putExtra(NotificationActionReceiver.EXTRA_MEMBER_ID, "spark")
            putExtra(NotificationActionReceiver.EXTRA_TASK_ID, "task-42")
            putExtra(NotificationActionReceiver.EXTRA_EXECUTION_GENERATION, 0L)
        }
        var dispatched: ApprovalDispatchPayload? = null
        receiver.handleIntent(
            context = context,
            intent = rawZeroIntent,
            tokenVault = vault,
            preferencesStore = prefs,
            dispatcher = NotificationApprovalDispatcher { payload ->
                dispatched = payload
                ApprovalDispatchResult.Succeeded
            },
        )
        assertEquals("task-42", dispatched?.taskId)
        assertEquals(1L, dispatched?.executionGeneration)
    }

    @Test
    fun `AndroidCapabilityPlatformAdapter schedules reminders with AlarmManager and opens chat via ReminderAlarmReceiver`() {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val alarmManager = app.getSystemService(AlarmManager::class.java)
        val shadowAlarmManager = shadowOf(alarmManager)
        val notifManager = app.getSystemService(NotificationManager::class.java)
        val shadowNotifManager = shadowOf(notifManager)

        val adapter = AndroidCapabilityPlatformAdapter()
        adapter.scheduleReminder(
            context = app,
            reminderId = "rem-42",
            title = "Check release",
            body = "Review build logs",
            delayMillis = 45_000L,
            agentId = "spark",
            sessionKey = "agent:spark",
        )

        val scheduled = shadowAlarmManager.scheduledAlarms
        assertEquals(1, scheduled.size)
        val pendingAlarm = shadowOf(scheduled.first().operation)
        val broadcastIntent = pendingAlarm.savedIntent
        assertEquals(ReminderAlarmReceiver.ACTION_TRIGGER_REMINDER, broadcastIntent.action)
        assertEquals("rem-42", broadcastIntent.getStringExtra(ReminderAlarmReceiver.EXTRA_REMINDER_ID))
        assertEquals("spark", broadcastIntent.getStringExtra(ReminderAlarmReceiver.EXTRA_AGENT_ID))
        assertEquals("agent:spark", broadcastIntent.getStringExtra(ReminderAlarmReceiver.EXTRA_SESSION_KEY))

        ReminderAlarmReceiver().onReceive(app, broadcastIntent)
        val posted = shadowNotifManager.getNotification(ReminderAlarmReceiver.notificationIdFor("rem-42"))
        assertNotNull(posted)
        assertEquals(NotificationChannels.CHANNEL_REPLIES, posted.channelId)
        val contentIntent = shadowOf(posted.contentIntent).savedIntent
        assertEquals(DoomieDeepLinks.ACTION_OPEN_CHAT, contentIntent.action)
        assertEquals(MainActivity::class.java.name, contentIntent.component?.className)
        assertEquals("spark", contentIntent.getStringExtra(DoomieDeepLinks.EXTRA_AGENT_ID))
        assertEquals("agent:spark", contentIntent.getStringExtra(DoomieDeepLinks.EXTRA_SESSION_KEY))
    }

    @Test
    fun `AndroidCapabilityPlatformAdapter queries CalendarContract Instances URI for recurring events`() {
        val context: Context = RuntimeEnvironment.getApplication()
        var queriedUri: Uri? = null
        val provider = object : ContentProvider() {
            override fun onCreate(): Boolean = true
            override fun query(
                uri: Uri,
                projection: Array<out String>?,
                selection: String?,
                selectionArgs: Array<out String>?,
                sortOrder: String?,
            ): Cursor {
                queriedUri = uri
                val cursor = MatrixCursor(
                    arrayOf(
                        CalendarContract.Instances.EVENT_ID,
                        CalendarContract.Instances.TITLE,
                        CalendarContract.Instances.BEGIN,
                        CalendarContract.Instances.END,
                        CalendarContract.Instances.EVENT_LOCATION,
                    ),
                )
                cursor.addRow(arrayOf<Any?>(77L, "Daily Standup", 1500L, 2400L, "Meet"))
                cursor.addRow(arrayOf<Any?>(88L, "Lunch", 3000L, 3600L, "Cafe"))
                return cursor
            }

            override fun getType(uri: Uri): String? = null
            override fun insert(uri: Uri, values: ContentValues?): Uri? = null
            override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
            override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
        }
        ShadowContentResolver.registerProviderInternal(CalendarContract.AUTHORITY, provider)

        val events = AndroidCapabilityPlatformAdapter().queryCalendarEvents(
            context = context,
            startMillis = 1000L,
            endMillis = 5000L,
            query = "standup",
            limit = 10,
        )

        assertNotNull(queriedUri)
        assertTrue(queriedUri.toString().startsWith(CalendarContract.Instances.CONTENT_URI.toString()))
        assertTrue(queriedUri.toString().endsWith("/1000/5000"))
        assertEquals(1, events.size)
        assertEquals(77L, events.first().id)
        assertEquals("Daily Standup", events.first().title)
        assertEquals(1500L, events.first().startMillis)
        assertEquals(2400L, events.first().endMillis)
    }
}
