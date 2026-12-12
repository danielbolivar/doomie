package dev.hermes.android.platform

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.graphics.Typeface
import android.os.Build
import android.text.Spanned
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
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
import dev.hermes.android.notifications.NotificationTextFormatter
import dev.hermes.android.notifications.ParsedPushNotification
import dev.hermes.android.security.ConnectorKeyBundle
import dev.hermes.android.security.InMemoryTokenVault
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
}
