package dev.hermes.android.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.hermes.android.DeepLinkTarget
import dev.hermes.android.TestFixtures
import dev.hermes.android.audio.AudioInputSource
import dev.hermes.android.audio.AudioOutputSink
import dev.hermes.android.audio.SpeakStreamSession
import dev.hermes.android.audio.TranscribeStreamSession
import dev.hermes.android.audio.VoiceStreamEngine
import dev.hermes.android.audio.VoiceStreamTransport
import dev.hermes.android.capabilities.CalendarEventRecord
import dev.hermes.android.capabilities.CapabilityPlatformAdapter
import dev.hermes.android.capabilities.DeviceConnectorClient
import dev.hermes.android.capabilities.PhoneCapabilitiesBridge
import dev.hermes.android.capabilities.RuntimePermissionChecker
import dev.hermes.android.core.database.HermesLocalCache
import dev.hermes.android.core.model.AuthMode
import dev.hermes.android.core.model.AuthSession
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.protocol.DeviceRegistrationResponse
import dev.hermes.android.core.protocol.HermesGatewayClient
import dev.hermes.android.core.protocol.HermesHttpClient
import dev.hermes.android.core.protocol.HermesJson
import dev.hermes.android.core.protocol.PendingDeviceRequestDto
import dev.hermes.android.core.protocol.TranscribeBatchResponse
import dev.hermes.android.core.updater.GitHubReleaseUpdater
import dev.hermes.android.data.ConnectProgressStep
import dev.hermes.android.data.HermesRepository
import dev.hermes.android.data.PreferencesStore
import dev.hermes.android.data.StoredSettings
import dev.hermes.android.security.InMemoryTokenVault
import dev.hermes.android.security.PkceAuthManager
import dev.hermes.android.security.VaultTokenProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import dev.hermes.android.ui.connect.ConnectScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
class StartupNavigationAndDemoRemovalTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var localCache: HermesLocalCache
    private val reposToClose = mutableListOf<HermesRepository>()
    private val serversToClose = mutableListOf<FakeNavGatewayServer>()

    @Before
    fun setUp() = runBlocking {
        context = RuntimeEnvironment.getApplication()
        localCache = HermesLocalCache(context)
        localCache.clearForServerSwitch()
        localCache.replacePinnedKeys(emptySet())
    }

    @After
    fun tearDown() = runBlocking {
        reposToClose.forEach { runCatching { it.close() } }
        reposToClose.clear()
        serversToClose.forEach { runCatching { it.close() } }
        serversToClose.clear()
        localCache.clearForServerSwitch()
        localCache.replacePinnedKeys(emptySet())
    }

    @Test
    fun `unpaired cold start opens ConnectScreen with zero demo rows`() {
        val repo = createTestRepository()

        composeRule.setContent {
            HermesApp(repository = repo)
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            repo.state.value.isHydrated &&
                composeRule.onAllNodesWithText("A calm home for your agents & buddies.").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("A calm home for your agents & buddies.").assertExists()
        composeRule.onNodeWithTag("scan_qr_button").assertExists()
        composeRule.onNodeWithText("Chispa").assertDoesNotExist()
        composeRule.onNodeWithText("Design Squad").assertDoesNotExist()
        composeRule.onNodeWithText("Crumbs").assertDoesNotExist()
    }

    @Test
    fun `paired startup opens directly on HomeScreen without ConnectScreen`() = runBlocking {
        val prefs = createTempPreferencesStore()
        prefs.saveServerConnection("https://hermes.example:9120", AuthMode.SESSION_TOKEN)
        prefs.saveLastUpdateCheckAt(System.currentTimeMillis())

        val vault = InMemoryTokenVault()
        vault.saveAuthSession(
            AuthSession(
                serverUrl = "https://hermes.example:9120",
                mode = AuthMode.SESSION_TOKEN,
                accessToken = "tok-paired",
            ),
        )
        localCache.replaceCatalog(
            agents = TestFixtures.sampleAgents,
            groups = TestFixtures.sampleGroups,
            projects = TestFixtures.sampleProjects,
        )

        val repo = createTestRepository(prefs = prefs, tokenVault = vault)

        composeRule.setContent {
            HermesApp(repository = repo)
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            repo.state.value.isHydrated &&
                composeRule.onAllNodesWithTag("home_add_fab").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText("Doomie").onFirst().assertExists()
        composeRule.onNodeWithTag("home_add_fab").assertExists()
        composeRule.onNodeWithText("Connect your Hermes server").assertDoesNotExist()
    }

    @Test
    fun `route navigation and back handling across Search, Project-Chat, Settings-Connect-QrScanner, and Voice`() = runBlocking {
        val server = FakeNavGatewayServer().also { serversToClose += it }
        val prefs = createTempPreferencesStore()
        prefs.saveServerConnection(server.baseUrl, AuthMode.SESSION_TOKEN)
        prefs.saveLastUpdateCheckAt(System.currentTimeMillis())

        val vault = InMemoryTokenVault()
        vault.saveAuthSession(
            AuthSession(
                serverUrl = server.baseUrl,
                mode = AuthMode.SESSION_TOKEN,
                accessToken = "tok-nav",
            ),
        )
        localCache.replaceCatalog(
            agents = TestFixtures.sampleAgents,
            groups = TestFixtures.sampleGroups,
            projects = TestFixtures.sampleProjects,
        )

        val repo = createTestRepository(prefs = prefs, tokenVault = vault)
        var backDispatcher: OnBackPressedDispatcher? = null

        composeRule.setContent {
            val owner = LocalOnBackPressedDispatcherOwner.current
            SideEffect {
                backDispatcher = owner?.onBackPressedDispatcher
            }
            HermesApp(repository = repo)
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            repo.state.value.isHydrated &&
                repo.state.value.connectionState is ConnectionState.Connected &&
                composeRule.onAllNodesWithTag("home_add_fab").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        fun pressBack() {
            composeRule.runOnUiThread {
                backDispatcher!!.onBackPressed()
            }
            composeRule.waitForIdle()
        }

        // 1. Home -> open Search -> Back closes Search while staying on Home
        composeRule.onNodeWithTag("home_search_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_search_field").assertExists()

        pressBack()
        composeRule.onNodeWithTag("home_search_field").assertDoesNotExist()
        composeRule.onNodeWithTag("home_add_fab").assertExists()

        // 2. Home -> Project -> Chat -> Back returns to Project -> Back returns to Home
        composeRule.onNodeWithText("hermes-android").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Offline cache wiring").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("project_edit_button").assertExists()

        composeRule.onNodeWithText("Offline cache wiring").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("chat_composer_input").fetchSemanticsNodes().isNotEmpty()
        }

        pressBack()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("project_edit_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("chat_composer_input").assertDoesNotExist()

        pressBack()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("home_add_fab").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("project_edit_button").assertDoesNotExist()

        // 3. Home -> Settings -> Connect -> QrScanner -> Back pops cleanly
        composeRule.onNodeWithTag("home_settings_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("settings_manage_connection_button").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("settings_manage_connection_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("connected_server_manage_view").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("manage_scan_qr_row").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("qr_scanner_screen").fetchSemanticsNodes().isNotEmpty()
        }

        pressBack()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("connected_server_manage_view").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("qr_scanner_screen").assertDoesNotExist()

        pressBack()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("settings_manage_connection_button").fetchSemanticsNodes().isNotEmpty()
        }

        pressBack()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("home_add_fab").fetchSemanticsNodes().isNotEmpty()
        }

        // 4. Home -> + FAB sheet shows New Agent/Group/Project (no Voice Talk mode)
        composeRule.onNodeWithTag("home_add_fab").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("create_agent_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("talk_action_button").assertDoesNotExist()
        pressBack()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("home_add_fab").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `DemoFixtures class and demoMode or bearerToken settings members are completely removed`() {
        assertThrows(ClassNotFoundException::class.java) {
            Class.forName("dev.hermes.android.data.DemoFixtures")
        }
        val fieldNames = StoredSettings::class.java.declaredFields.map { it.name }.toSet()
        val methodNames = StoredSettings::class.java.declaredMethods.map { it.name }.toSet()
        assertFalse("StoredSettings must not declare demoMode", "demoMode" in fieldNames)
        assertFalse("StoredSettings must not declare bearerToken", "bearerToken" in fieldNames)
        assertFalse(
            "StoredSettings must not expose demoMode or bearerToken accessors",
            methodNames.any { it.contains("demoMode", ignoreCase = true) || it.contains("bearerToken", ignoreCase = true) },
        )
    }

    @Test
    fun `manifest registers Share, ProcessText, hermes deep link, ReminderAlarmReceiver, SystemForegroundService, and NO mDNS`() {
        assertThrows(ClassNotFoundException::class.java) {
            Class.forName("dev.hermes.android.data.AndroidNsdLanDiscovery")
        }
        assertThrows(ClassNotFoundException::class.java) {
            Class.forName("dev.hermes.android.data.DiscoveredServer")
        }
        val repoMethods = HermesRepository::class.java.declaredMethods.map { it.name }.toSet()
        assertFalse("startLanDiscovery" in repoMethods)
        assertFalse("stopLanDiscovery" in repoMethods)

        val pm = context.packageManager
        @Suppress("DEPRECATION")
        val pkgInfo = pm.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS or PackageManager.GET_RECEIVERS or PackageManager.GET_SERVICES,
        )
        val permissions = pkgInfo.requestedPermissions.orEmpty().toSet()
        assertTrue(android.Manifest.permission.SCHEDULE_EXACT_ALARM in permissions)
        assertTrue(android.Manifest.permission.MODIFY_AUDIO_SETTINGS in permissions)
        assertFalse(android.Manifest.permission.CHANGE_WIFI_MULTICAST_STATE in permissions)
        assertFalse(android.Manifest.permission.ACCESS_WIFI_STATE in permissions)

        val receivers = pkgInfo.receivers.orEmpty().map { it.name }.toSet()
        assertTrue("dev.hermes.android.notifications.ReminderAlarmReceiver" in receivers)

        val servicesByName = pkgInfo.services.orEmpty().associateBy { it.name }
        val fgs = servicesByName["androidx.work.impl.foreground.SystemForegroundService"]
        assertTrue("SystemForegroundService must be registered", fgs != null)
        assertTrue(
            "SystemForegroundService must include dataSync foregroundServiceType",
            ((fgs?.foregroundServiceType ?: 0) and ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) != 0,
        )

        val mainActivityName = dev.hermes.android.MainActivity::class.java.name
        val sendMatches = pm.queryIntentActivities(
            Intent(Intent.ACTION_SEND).apply { type = "text/plain" },
            PackageManager.MATCH_DEFAULT_ONLY,
        )
        assertTrue(sendMatches.any { it.activityInfo.name == mainActivityName })

        val sendMultiMatches = pm.queryIntentActivities(
            Intent(Intent.ACTION_SEND_MULTIPLE).apply { type = "image/*" },
            PackageManager.MATCH_DEFAULT_ONLY,
        )
        assertTrue(sendMultiMatches.any { it.activityInfo.name == mainActivityName })

        val processTextMatches = pm.queryIntentActivities(
            Intent(Intent.ACTION_PROCESS_TEXT).apply { type = "text/plain" },
            PackageManager.MATCH_DEFAULT_ONLY,
        )
        assertTrue(processTextMatches.any { it.activityInfo.name == mainActivityName })

        val hermesUriMatches = pm.queryIntentActivities(
            Intent(Intent.ACTION_VIEW, Uri.parse("hermes://connect?url=https://hermes.example")),
            PackageManager.MATCH_DEFAULT_ONLY,
        )
        assertTrue(hermesUriMatches.any { it.activityInfo.name == mainActivityName })
    }

    @Test
    fun `DeepLinkTarget Chat resolves raw sessionId to matching cached session`(): Unit = runBlocking {
        val prefs = createTempPreferencesStore()
        prefs.saveServerConnection("https://hermes.example:9120", AuthMode.SESSION_TOKEN)
        prefs.saveLastUpdateCheckAt(System.currentTimeMillis())

        val vault = InMemoryTokenVault()
        vault.saveAuthSession(
            AuthSession(
                serverUrl = "https://hermes.example:9120",
                mode = AuthMode.SESSION_TOKEN,
                accessToken = "tok-deeplink",
            ),
        )
        localCache.replaceCatalog(
            agents = TestFixtures.sampleAgents,
            groups = TestFixtures.sampleGroups,
            projects = TestFixtures.sampleProjects,
        )
        localCache.saveSession(
            TestFixtures.agentSessionKey("doomie"),
            TestFixtures.lowRiskApprovalSession(),
        )

        val repo = createTestRepository(prefs = prefs, tokenVault = vault)
        var consumed = false

        composeRule.setContent {
            HermesApp(
                repository = repo,
                deepLinkTarget = DeepLinkTarget.Chat(agentId = null, sessionKey = "sess-doomie"),
                onConsumeDeepLink = { consumed = true },
            )
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            repo.state.value.isHydrated &&
                consumed &&
                composeRule.onAllNodesWithTag("chat_composer_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        assertTrue(consumed)
        composeRule.onNodeWithTag("chat_composer_input").assertExists()
        composeRule.onNodeWithText("Check git status").assertExists()
    }

    @Test
    fun `ACTION_SEND and ACTION_SEND_MULTIPLE stage text and attachments in HermesApp composer without auto-sending`(): Unit = runBlocking {
        val server = FakeNavGatewayServer().also { serversToClose += it }
        val prefs = createTempPreferencesStore()
        prefs.saveServerConnection(server.baseUrl, AuthMode.SESSION_TOKEN)
        prefs.saveLastUpdateCheckAt(System.currentTimeMillis())

        val vault = InMemoryTokenVault()
        vault.saveAuthSession(
            AuthSession(
                serverUrl = server.baseUrl,
                mode = AuthMode.SESSION_TOKEN,
                accessToken = "tok-share-ui",
            ),
        )
        localCache.replaceCatalog(
            agents = TestFixtures.sampleAgents,
            groups = TestFixtures.sampleGroups,
            projects = TestFixtures.sampleProjects,
        )

        val sharedFile1 = File(tempFolder.root, "notes.txt").apply { writeText("hello notes") }
        val sharedFile2 = File(tempFolder.root, "log.txt").apply { writeText("stack trace") }
        val shareMultipleIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "Please review these logs")
            putParcelableArrayListExtra(
                Intent.EXTRA_STREAM,
                arrayListOf(Uri.fromFile(sharedFile1), Uri.fromFile(sharedFile2)),
            )
        }
        val target = dev.hermes.android.MainActivity.extractDeepLink(shareMultipleIntent)
        assertNotNull(target)

        val repo = createTestRepository(prefs = prefs, tokenVault = vault)
        var consumed = false

        composeRule.setContent {
            HermesApp(
                repository = repo,
                deepLinkTarget = target,
                onConsumeDeepLink = { consumed = true },
            )
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            repo.state.value.isHydrated &&
                consumed &&
                composeRule.onAllNodesWithTag("share_recipient_picker_sheet").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        // Pick Doomie as the destination conversation
        composeRule.onNodeWithTag("share_recipient_agent:doomie").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("chat_composer_input").fetchSemanticsNodes().isNotEmpty() &&
                repo.state.value.sessions["agent:doomie"]?.stagedAttachments?.size == 2
        }
        composeRule.waitForIdle()

        assertEquals(
            "Please review these logs",
            repo.state.value.settings.sessionDrafts["agent:doomie"],
        )
        assertEquals(
            listOf("notes.txt", "log.txt"),
            repo.state.value.sessions["agent:doomie"]?.stagedAttachments?.map { it.name },
        )
        composeRule.onNodeWithText("Please review these logs", substring = true).assertExists()
        composeRule.onNodeWithText("notes.txt").assertExists()
        composeRule.onNodeWithText("log.txt").assertExists()

        // Critical invariant: Share-to-Doomie NEVER auto-sends
        assertFalse(
            "Share-to-Doomie must NEVER auto-submit prompt.submit or groups.send",
            server.recordedRpcMethods.any { it == "prompt.submit" || it == "groups.send" },
        )
        val agentMessages = repo.state.value.sessions["agent:doomie"]?.messages.orEmpty()
        assertFalse(
            "No user message should be sent automatically after sharing",
            agentMessages.any { it.text.contains("Please review these logs") },
        )
    }

    @Test
    fun `clipboard or share image arriving while already inside active chat stages directly without opening Share with agent sheet`(): Unit = runBlocking {
        val server = FakeNavGatewayServer().also { serversToClose += it }
        val prefs = createTempPreferencesStore()
        prefs.saveServerConnection(server.baseUrl, AuthMode.SESSION_TOKEN)
        prefs.saveLastUpdateCheckAt(System.currentTimeMillis())
        val vault = InMemoryTokenVault()
        vault.saveAuthSession(
            AuthSession(
                serverUrl = server.baseUrl,
                mode = AuthMode.SESSION_TOKEN,
                accessToken = "tok-active-chat-paste",
            ),
        )
        localCache.replaceCatalog(
            agents = TestFixtures.sampleAgents,
            groups = TestFixtures.sampleGroups,
            projects = TestFixtures.sampleProjects,
        )

        val clipImg = File(tempFolder.root, "clipboard_shot.png").apply {
            writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3, 4))
        }
        val pasteIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, Uri.fromFile(clipImg))
        }
        val shareTarget = dev.hermes.android.MainActivity.extractDeepLink(pasteIntent)
        assertNotNull(shareTarget)

        val repo = createTestRepository(prefs = prefs, tokenVault = vault)
        val deepLinkState = androidx.compose.runtime.mutableStateOf<dev.hermes.android.DeepLinkTarget?>(
            dev.hermes.android.DeepLinkTarget.Chat(agentId = "doomie", sessionKey = "agent:doomie"),
        )

        composeRule.setContent {
            HermesApp(
                repository = repo,
                deepLinkTarget = deepLinkState.value,
                onConsumeDeepLink = { deepLinkState.value = null },
            )
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            repo.state.value.isHydrated &&
                composeRule.onAllNodesWithTag("chat_composer_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        // Now deliver clipboard/share image while already inside agent:doomie chat
        composeRule.runOnIdle {
            deepLinkState.value = shareTarget
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            deepLinkState.value == null &&
                repo.state.value.sessions["agent:doomie"]?.stagedAttachments?.size == 1
        }
        composeRule.waitForIdle()

        assertEquals(
            "Share recipient picker sheet must NOT open when already inside an active chat",
            0,
            composeRule.onAllNodesWithTag("share_recipient_picker_sheet").fetchSemanticsNodes().size,
        )
        assertEquals(
            listOf("clipboard_shot.png"),
            repo.state.value.sessions["agent:doomie"]?.stagedAttachments?.map { it.name },
        )
        composeRule.onNodeWithTag("staged_attachment_thumb_1").assertExists()
    }

    @Test
    fun `ACTION_PROCESS_TEXT Ask Doomie stages selected text in HermesApp composer without auto-sending`(): Unit = runBlocking {
        val server = FakeNavGatewayServer().also { serversToClose += it }
        val prefs = createTempPreferencesStore()
        prefs.saveServerConnection(server.baseUrl, AuthMode.SESSION_TOKEN)
        prefs.saveLastUpdateCheckAt(System.currentTimeMillis())

        val vault = InMemoryTokenVault()
        vault.saveAuthSession(
            AuthSession(
                serverUrl = server.baseUrl,
                mode = AuthMode.SESSION_TOKEN,
                accessToken = "tok-process-text",
            ),
        )
        localCache.replaceCatalog(
            agents = TestFixtures.sampleAgents,
            groups = TestFixtures.sampleGroups,
            projects = TestFixtures.sampleProjects,
        )

        val processTextIntent = Intent(Intent.ACTION_PROCESS_TEXT).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_PROCESS_TEXT, "NullPointerException at Foo.kt:42")
        }
        val target = dev.hermes.android.MainActivity.extractDeepLink(processTextIntent)
        assertNotNull(target)

        val repo = createTestRepository(prefs = prefs, tokenVault = vault)
        var consumed = false

        composeRule.setContent {
            HermesApp(
                repository = repo,
                deepLinkTarget = target,
                onConsumeDeepLink = { consumed = true },
            )
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            repo.state.value.isHydrated &&
                consumed &&
                composeRule.onAllNodesWithTag("share_recipient_picker_sheet").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("share_recipient_agent:coder").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("chat_composer_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        assertEquals(
            "NullPointerException at Foo.kt:42",
            repo.state.value.settings.sessionDrafts["agent:coder"],
        )
        composeRule.onNodeWithText("NullPointerException at Foo.kt:42", substring = true).assertExists()
        assertFalse(
            "ACTION_PROCESS_TEXT must NEVER auto-submit prompt.submit or groups.send",
            server.recordedRpcMethods.any { it == "prompt.submit" || it == "groups.send" },
        )
    }

    @Test
    fun `ACTION_SEND while already on target ChatScreen with existing draft merges shared text without overwriting or auto-sending`(): Unit = runBlocking {
        val server = FakeNavGatewayServer().also { serversToClose += it }
        val prefs = createTempPreferencesStore()
        prefs.saveServerConnection(server.baseUrl, AuthMode.SESSION_TOKEN)
        prefs.saveLastUpdateCheckAt(System.currentTimeMillis())

        val vault = InMemoryTokenVault()
        vault.saveAuthSession(
            AuthSession(
                serverUrl = server.baseUrl,
                mode = AuthMode.SESSION_TOKEN,
                accessToken = "tok-share-merge",
            ),
        )
        localCache.replaceCatalog(
            agents = TestFixtures.sampleAgents,
            groups = TestFixtures.sampleGroups,
            projects = TestFixtures.sampleProjects,
        )

        val repo = createTestRepository(prefs = prefs, tokenVault = vault)
        val deepLinkState = mutableStateOf<DeepLinkTarget?>(DeepLinkTarget.Chat(agentId = "doomie", sessionKey = null))

        composeRule.setContent {
            HermesApp(
                repository = repo,
                deepLinkTarget = deepLinkState.value,
                onConsumeDeepLink = { deepLinkState.value = null },
            )
        }

        // Wait until ChatScreen for Doomie is open
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            repo.state.value.isHydrated &&
                deepLinkState.value == null &&
                composeRule.onAllNodesWithTag("chat_composer_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        // Type an existing draft into the composer and wait for debounced persistence
        composeRule.onNodeWithTag("chat_composer_input").performTextInput("my note")
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            repo.state.value.settings.sessionDrafts["agent:doomie"] == "my note"
        }

        // Dispatch inbound ACTION_SEND while already on the target ChatScreen
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "https://example.com")
        }
        val shareTarget = dev.hermes.android.MainActivity.extractDeepLink(shareIntent)
        assertNotNull(shareTarget)
        composeRule.runOnUiThread {
            deepLinkState.value = shareTarget
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            deepLinkState.value == null &&
                composeRule.onAllNodesWithTag("share_recipient_picker_sheet").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("share_recipient_agent:doomie").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            val draft = repo.state.value.settings.sessionDrafts["agent:doomie"].orEmpty()
            draft.contains("my note") && draft.contains("https://example.com")
        }
        composeRule.waitForIdle()

        val mergedDraft = repo.state.value.settings.sessionDrafts["agent:doomie"].orEmpty()
        assertTrue("Existing draft 'my note' must be preserved, was: $mergedDraft", mergedDraft.contains("my note"))
        assertTrue("Shared text 'https://example.com' must be merged, was: $mergedDraft", mergedDraft.contains("https://example.com"))
        composeRule.onNodeWithText("my note", substring = true).assertExists()
        composeRule.onNodeWithText("https://example.com", substring = true).assertExists()

        assertFalse(
            "ACTION_SEND while on ChatScreen must NEVER auto-submit prompt.submit or groups.send",
            server.recordedRpcMethods.any { it == "prompt.submit" || it == "groups.send" },
        )
        val agentMessages = repo.state.value.sessions["agent:doomie"]?.messages.orEmpty()
        assertFalse(
            "No user message should be sent automatically when merging share into existing draft",
            agentMessages.any { it.text.contains("https://example.com") || it.text.contains("my note") },
        )
    }

    @Test
    fun `ConnectScreen revisited with leftover completed connectSteps does not auto-open Connected sheet`() {
        composeRule.setContent {
            dev.hermes.android.ui.theme.MidnightMintTheme(reducedMotion = true) {
                ConnectScreen(
                    settings = StoredSettings(serverUrl = "https://hermes.example:9120"),
                    connectionState = ConnectionState.Connected("https://hermes.example:9120", "1.0.2"),
                    connectionTestStatus = "Connected to Hermes 1.0.2",
                    authProviders = emptyList(),
                    isConnectingFlow = false,
                    connectSteps = listOf(
                        ConnectProgressStep("step-0", "Server responds", isDone = true),
                        ConnectProgressStep("step-1", "Signed in", isDone = true),
                        ConnectProgressStep("step-2", "Catalog synced", isDone = true),
                    ),
                    connectorAvailable = false,
                    canNavigateBack = true,
                    onBack = {},
                    onOpenQrScanner = {},
                    onInspectServer = {},
                    onConnectWithToken = { _, _ -> },
                    onConnectWithPassword = { _, _, _ -> },
                    onStartPkceSignIn = { _, _ -> },
                    onCancelConnect = {},
                    onTogglePrivateNotifications = {},
                    onSeeChats = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("connected_server_manage_view").assertExists()
        composeRule.onNodeWithTag("see_my_chats_button").assertDoesNotExist()
    }

    private fun createTempPreferencesStore(): PreferencesStore {
        val file = File(tempFolder.root, "nav_prefs_${UUID.randomUUID()}.preferences_pb")
        return PreferencesStore(PreferenceDataStoreFactory.create(produceFile = { file }))
    }

    private fun createTestRepository(
        prefs: PreferencesStore = createTempPreferencesStore(),
        tokenVault: InMemoryTokenVault = InMemoryTokenVault(),
    ): HermesRepository {
        val httpClient = HermesHttpClient(tokenProvider = VaultTokenProvider(tokenVault))
        val pkceAuthManager = PkceAuthManager(httpClient, tokenVault, mainDispatcher = Dispatchers.Unconfined)
        val gateway = HermesGatewayClient(
            httpClient = httpClient,
            appVersion = "0.1.0",
            tokenProvider = VaultTokenProvider(tokenVault, pkceAuthManager),
            autoReconnect = false,
            readyTimeoutMs = 2_000L,
        )
        val voiceEngine = VoiceStreamEngine(
            audioInput = object : AudioInputSource {
                override fun start(sampleRateHz: Int) = Unit
                override fun readPcmFrame(): ByteArray? = null
                override fun stop() = Unit
                override fun release() = Unit
            },
            audioOutput = object : AudioOutputSink {
                override fun configure(sampleRateHz: Int, channels: Int) = Unit
                override fun writePcm(pcmBytes: ByteArray) = Unit
                override fun pauseAndFlush() = Unit
                override fun release() = Unit
            },
            transport = object : VoiceStreamTransport {
                override suspend fun acquireSttLease(baseUrl: String, bearerToken: String?, active: Boolean) = Unit
                override suspend fun acquireTtsLease(baseUrl: String, bearerToken: String?, active: Boolean) = Unit
                override suspend fun openTranscribeStream(baseUrl: String, profile: String, bearerToken: String?): TranscribeStreamSession =
                    throw UnsupportedOperationException()
                override suspend fun transcribeBatch(baseUrl: String, wavBytes: ByteArray, profile: String, bearerToken: String?) =
                    TranscribeBatchResponse()
                override suspend fun openSpeakStream(baseUrl: String, profile: String, bearerToken: String?): SpeakStreamSession =
                    throw UnsupportedOperationException()
                override suspend fun interruptSession(sessionId: String) = Unit
            },
        )
        val capabilitiesBridge = PhoneCapabilitiesBridge(
            context = context,
            preferencesStore = prefs,
            tokenVault = tokenVault,
            connectorClient = object : DeviceConnectorClient {
                override suspend fun registerCapabilities(
                    baseUrl: String,
                    deviceId: String,
                    capabilities: List<String>,
                    deviceToken: String?,
                    profile: String?,
                    bearerToken: String?,
                ) = DeviceRegistrationResponse()
                override suspend fun claimPendingRequests(
                    baseUrl: String,
                    deviceId: String,
                    deviceToken: String,
                    profile: String?,
                    bearerToken: String?,
                ): List<PendingDeviceRequestDto> = emptyList()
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
                ) = Unit
            },
            permissionChecker = RuntimePermissionChecker { _, _ -> true },
            platformAdapter = object : CapabilityPlatformAdapter {
                override fun launchActivity(context: Context, intent: android.content.Intent) = Unit
                override fun postActionNotification(
                    context: Context,
                    notificationId: Int,
                    title: String,
                    body: String,
                    pendingIntent: android.app.PendingIntent,
                ) = Unit
                override fun scheduleReminder(
                    context: Context,
                    reminderId: String,
                    title: String,
                    body: String,
                    delayMillis: Long,
                ) = Unit
                override fun queryCalendarEvents(
                    context: Context,
                    startMillis: Long,
                    endMillis: Long,
                    query: String?,
                    limit: Int,
                ): List<CalendarEventRecord> = emptyList()
            },
        )
        val updater = GitHubReleaseUpdater(owner = "hermes-test-invalid", repo = "hermes-test-invalid")
        return HermesRepository(
            context = context,
            prefs = prefs,
            localCache = localCache,
            tokenVault = tokenVault,
            httpClient = httpClient,
            pkceAuthManager = pkceAuthManager,
            gateway = gateway,
            voiceEngine = voiceEngine,
            capabilitiesBridge = capabilitiesBridge,
            updater = updater,
            ioDispatcher = Dispatchers.IO,
            nowMillis = System::currentTimeMillis,
            mainDispatcher = Dispatchers.Unconfined,
        ).also { reposToClose += it }
    }
}

private class FakeNavGatewayServer {
    private val serverSocket = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
    private val executor = Executors.newCachedThreadPool()
    private val wsWriteLock = Any()

    val port: Int = serverSocket.localPort
    val baseUrl: String = "http://127.0.0.1:$port"
    val recordedRpcMethods = CopyOnWriteArrayList<String>()

    init {
        executor.submit {
            while (!serverSocket.isClosed) {
                val client = runCatching { serverSocket.accept() }.getOrNull() ?: break
                executor.submit { handleClient(client) }
            }
        }
    }

    fun close() {
        runCatching { serverSocket.close() }
        executor.shutdownNow()
    }

    private fun handleClient(socket: Socket) {
        socket.use { sock ->
            val input = BufferedInputStream(sock.getInputStream())
            val out = sock.getOutputStream()

            val requestLine = readHttpLine(input)
            if (requestLine.isBlank()) return
            val path = requestLine.split(' ').getOrNull(1).orEmpty().substringBefore('?')

            val headers = linkedMapOf<String, String>()
            while (true) {
                val line = readHttpLine(input)
                if (line.isEmpty()) break
                val colonIdx = line.indexOf(':')
                if (colonIdx > 0) {
                    headers[line.substring(0, colonIdx).trim().lowercase()] =
                        line.substring(colonIdx + 1).trim()
                }
            }

            val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
            if (contentLength > 0) {
                readExact(input, contentLength)
            }

            if (headers["upgrade"].equals("websocket", ignoreCase = true)) {
                val secKey = headers["sec-websocket-key"].orEmpty()
                val accept = Base64.getEncoder().encodeToString(
                    MessageDigest.getInstance("SHA-1")
                        .digest((secKey + WS_MAGIC_GUID).toByteArray(StandardCharsets.US_ASCII)),
                )
                val handshake = buildString {
                    append("HTTP/1.1 101 Switching Protocols\r\n")
                    append("Upgrade: websocket\r\n")
                    append("Connection: Upgrade\r\n")
                    append("Sec-WebSocket-Accept: $accept\r\n")
                    append("\r\n")
                }
                out.write(handshake.toByteArray(StandardCharsets.US_ASCII))
                out.flush()

                writeWsFrame(
                    out,
                    opcode = 0x1,
                    payload = """{"jsonrpc":"2.0","method":"gateway.ready","params":{"version":"1.0.2","replay_epoch":"ep-nav-1"}}"""
                        .toByteArray(StandardCharsets.UTF_8),
                )
                readWebSocketLoop(input, out)
                return
            }

            val jsonBody = when (path) {
                "/api/health" -> """{"ok":true,"version":"1.0.2","displayVersion":"1.0.2+100","auth_required":false}"""
                "/api/auth/providers" -> """{"providers":[]}"""
                "/api/webapp/socket-ticket" -> """{"tickets":{"gateway":"tk-nav-1"}}"""
                else -> """{}"""
            }
            val bytes = jsonBody.toByteArray(StandardCharsets.UTF_8)
            val httpResp = buildString {
                append("HTTP/1.1 200 OK\r\n")
                append("Content-Type: application/json\r\n")
                append("Content-Length: ${bytes.size}\r\n")
                append("Connection: close\r\n")
                append("\r\n")
            }
            out.write(httpResp.toByteArray(StandardCharsets.US_ASCII))
            out.write(bytes)
            out.flush()
        }
    }

    private fun readWebSocketLoop(input: BufferedInputStream, out: OutputStream) {
        val fragmented = ByteArrayOutputStream()
        while (!serverSocket.isClosed) {
            val b0 = input.read()
            if (b0 < 0) break
            val b1 = input.read()
            if (b1 < 0) break

            val fin = (b0 and 0x80) != 0
            val opcode = b0 and 0x0F
            val masked = (b1 and 0x80) != 0
            var payloadLen = (b1 and 0x7F).toLong()
            if (payloadLen == 126L) {
                val hi = input.read()
                val lo = input.read()
                if (hi < 0 || lo < 0) break
                payloadLen = ((hi shl 8) or lo).toLong()
            } else if (payloadLen == 127L) {
                val lenBytes = readExact(input, 8)
                payloadLen = ByteBuffer.wrap(lenBytes).order(ByteOrder.BIG_ENDIAN).long
            }

            val maskKey = if (masked) readExact(input, 4) else null
            val payload = readExact(input, payloadLen.toInt())
            if (maskKey != null) {
                for (i in payload.indices) {
                    payload[i] = (payload[i].toInt() xor maskKey[i % 4].toInt()).toByte()
                }
            }

            when (opcode) {
                0x8 -> break
                0x9 -> writeWsFrame(out, opcode = 0xA, payload = payload)
                0xA -> Unit
                0x1, 0x0 -> {
                    fragmented.write(payload)
                    if (fin) {
                        val text = String(fragmented.toByteArray(), StandardCharsets.UTF_8)
                        fragmented.reset()
                        handleIncomingWsText(out, text)
                    }
                }
            }
        }
    }

    private fun handleIncomingWsText(out: OutputStream, text: String) {
        val obj = runCatching { HermesJson.decodeFromString<JsonObject>(text) }.getOrNull() ?: return
        val method = (obj["method"] as? JsonPrimitive)?.contentOrNull ?: return
        recordedRpcMethods.add(method)
        val idNum = (obj["id"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: return
        val result: JsonElement = when (method) {
            "profiles.list" -> buildJsonObject {
                put(
                    "profiles",
                    JsonArray(
                        listOf(
                            buildJsonObject {
                                put("name", "doomie")
                                put("display_name", "Doomie")
                                put("model", "claude-sonnet-4")
                            },
                            buildJsonObject {
                                put("name", "coder")
                                put("display_name", "Coder")
                                put("model", "claude-opus-4")
                            },
                        ),
                    ),
                )
            }
            "groups.list" -> buildJsonObject { put("rooms", JsonArray(emptyList())) }
            "projects.tree" -> buildJsonObject {
                put(
                    "projects",
                    JsonArray(
                        listOf(
                            buildJsonObject {
                                put("id", "proj-hermes-android")
                                put("label", "hermes-android")
                                put("agent_profile_id", "coder")
                                put("branch", "main")
                                put("session_count", 1)
                                put("path", "/home/user/hermes-android")
                            },
                        ),
                    ),
                )
            }
            "projects.project_sessions" -> buildJsonObject {
                put(
                    "project",
                    buildJsonObject {
                        put(
                            "previewSessions",
                            JsonArray(
                                listOf(
                                    buildJsonObject {
                                        put("id", "sess-proj-1")
                                        put("title", "Offline cache wiring")
                                        put("preview", "Added repository test suite")
                                        put("agent_profile_id", "coder")
                                        put("last_active", 1765500000)
                                    },
                                ),
                            ),
                        )
                    },
                )
            }
            else -> buildJsonObject { put("ok", true) }
        }

        val reply = buildJsonObject {
            put("jsonrpc", "2.0")
            put("id", idNum)
            put("result", result)
        }.toString()
        writeWsFrame(out, opcode = 0x1, payload = reply.toByteArray(StandardCharsets.UTF_8))
    }

    private fun writeWsFrame(out: OutputStream, opcode: Int, payload: ByteArray) {
        synchronized(wsWriteLock) {
            val frame = ByteArrayOutputStream(payload.size + 10)
            frame.write(0x80 or (opcode and 0x0F))
            val len = payload.size
            when {
                len <= 125 -> frame.write(len)
                len <= 65_535 -> {
                    frame.write(126)
                    frame.write((len ushr 8) and 0xFF)
                    frame.write(len and 0xFF)
                }
                else -> {
                    frame.write(127)
                    frame.write(ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN).putLong(len.toLong()).array())
                }
            }
            frame.write(payload)
            out.write(frame.toByteArray())
            out.flush()
        }
    }

    private fun readHttpLine(input: InputStream): String {
        val buf = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b < 0 || b == '\n'.code) break
            if (b != '\r'.code) buf.write(b)
        }
        return String(buf.toByteArray(), StandardCharsets.US_ASCII)
    }

    private fun readExact(input: InputStream, count: Int): ByteArray {
        val buf = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(buf, offset, count - offset)
            if (read < 0) break
            offset += read
        }
        return if (offset == count) buf else buf.copyOf(offset)
    }

    companion object {
        private const val WS_MAGIC_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
    }
}
