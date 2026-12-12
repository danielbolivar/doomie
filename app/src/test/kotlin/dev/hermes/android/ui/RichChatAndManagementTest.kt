package dev.hermes.android.ui

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import dev.hermes.android.TestFixtures
import dev.hermes.android.audio.ParakeetModelState
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.SttEngineMode
import dev.hermes.android.core.model.ToolStep
import dev.hermes.android.core.updater.ReleaseInfo
import dev.hermes.android.data.AppUiState
import dev.hermes.android.data.StoredSettings
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.components.RichMarkdown
import dev.hermes.android.ui.home.HomeScreen
import dev.hermes.android.ui.settings.SettingsConnectScreen
import dev.hermes.android.ui.theme.MidnightMintTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class RichChatAndManagementTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `RichMarkdown renders heading, table cells, and copies fenced code block`() {
        val md = """
            # Release Checklist

            ```kotlin
            println("doomie")
            ```

            | Check | Status |
            | --- | --- |
            | Build | Green |
        """.trimIndent()

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                RichMarkdown(markdown = md)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Release Checklist").assertExists()
        composeRule.onNodeWithText("""println("doomie")""").assertExists()
        composeRule.onNodeWithText("Check").assertExists()
        composeRule.onNodeWithText("Status").assertExists()
        composeRule.onNodeWithText("Build").assertExists()
        composeRule.onNodeWithText("Green").assertExists()

        composeRule.onNodeWithTag("copy_code_button").performClick()
        composeRule.waitForIdle()

        val clipboard = RuntimeEnvironment.getApplication()
            .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val copiedText = clipboard.primaryClip?.getItemAt(0)?.text?.toString()
        assertEquals("""println("doomie")""", copiedText)
        composeRule.onNodeWithText("Copied").assertExists()
    }

    @Test
    fun `ClarifyCard locks option and submits answers`() {
        val lockedAnswers = mutableListOf<Triple<String, String, String>>()
        var submitted: Pair<String, Map<String, String>>? = null

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = TestFixtures.clarifySession(),
                    allAgents = TestFixtures.sampleAgents,
                    onBack = {},
                    onOpenVoice = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                    onLockClarifyAnswer = { reqId, qId, answer ->
                        lockedAnswers += Triple(reqId, qId, answer)
                    },
                    onRespondClarify = { reqId, answers ->
                        submitted = reqId to answers
                    },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("clarify_card").assertExists()
        composeRule.onNodeWithText("Staging").performClick()
        composeRule.waitForIdle()

        assertTrue(lockedAnswers.contains(Triple("clr-1", "q-env", "Staging")))

        // Second "Write another answer" field belongs to free-text question q-notes
        val clarifyInputs = composeRule.onAllNodesWithText("Write another answer")
        clarifyInputs[1].performScrollTo().performTextInput("All checks green")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Send answers")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        composeRule.waitForIdle()

        assertEquals("clr-1", submitted?.first)
        assertEquals(
            mapOf("q-env" to "Staging", "q-notes" to "All checks green"),
            submitted?.second,
        )
    }

    @Test
    fun `SudoSecretSheet masks sensitive input with Password semantics and submits value`() {
        var submittedSecret: Triple<String, String, Boolean>? = null

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = TestFixtures.sensitivePromptSession(),
                    allAgents = TestFixtures.sampleAgents,
                    onBack = {},
                    onOpenVoice = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                    onRespondSensitivePrompt = { reqId, value, cancelled ->
                        submittedSecret = Triple(reqId, value, cancelled)
                    },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sensitive_prompt_sheet").assertExists()
        composeRule.onNodeWithTag("sensitive_prompt_input")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))

        composeRule.onNodeWithTag("sensitive_prompt_input").performTextInput("sudo-secret-42")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sensitive_prompt_send").performClick()
        composeRule.waitForIdle()

        assertEquals(Triple("sec-1", "sudo-secret-42", false), submittedSecret)
    }

    @Test
    fun `SettingsConnectScreen omits Demo Mode and renders Doomie version, talk agent, notifications, and capability switches`() {
        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                SettingsConnectScreen(
                    settings = StoredSettings(serverUrl = "https://hermes.example:9120"),
                    connectionState = ConnectionState.Connected(
                        serverUrl = "https://hermes.example:9120",
                        serverVersion = "1.0.2",
                    ),
                    agents = TestFixtures.sampleAgents,
                    defaultTalkAgent = TestFixtures.agentDoomie,
                    availableUpdate = null,
                    updateStatusMessage = null,
                    onBack = {},
                    onOpenConnect = {},
                    onOpenQrScanner = {},
                    onDisconnect = {},
                    onSelectDefaultTalkAgent = {},
                    onTogglePrivateNotifications = {},
                    onSetCapabilityEnabled = { _, _ -> },
                    onCheckUpdates = {},
                    onOpenUpdateSheet = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Demo Mode", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("Doomie v", substring = true).assertExists()
        composeRule.onNodeWithText("Default Talk agent").assertExists()
        composeRule.onAllNodesWithText("Private notifications").onFirst().assertExists()
        composeRule.onNodeWithTag("settings_private_notifications_switch").assertExists()
        composeRule.onNodeWithText("Phone capabilities").assertExists()
        composeRule.onNodeWithTag("cap_alarms_switch").assertExists()
        composeRule.onNodeWithTag("cap_timers_switch").assertExists()
        composeRule.onNodeWithTag("cap_reminders_switch").assertExists()
        composeRule.onNodeWithTag("cap_calendar_switch").assertExists()
    }

    @Test
    fun `HomeScreen shows update row only in All tab and displays offline banner`() {
        val sampleUpdate = ReleaseInfo(
            versionTag = "v0.2.0",
            title = "Doomie v0.2.0",
            changelogNotes = listOf("Midnight Mint polish"),
            apkAssetName = "doomie-0.2.0-release.apk",
            apkDownloadUrl = "https://github.com/danielbolivar/hermes-android/releases/download/v0.2.0/doomie-0.2.0-release.apk",
            apkSizeBytes = 4_096L,
            checksumsUrl = null,
            expectedSha256FromApi = null,
            releaseHtmlUrl = "https://github.com/danielbolivar/hermes-android/releases/tag/v0.2.0",
            etag = null,
        )
        val homeItems = AppUiState(
            agents = TestFixtures.sampleAgents,
            groups = TestFixtures.sampleGroups,
            projects = TestFixtures.sampleProjects,
        ).buildHomeItems()

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                HomeScreen(
                    items = homeItems,
                    agents = TestFixtures.sampleAgents,
                    defaultTalkAgent = TestFixtures.agentDoomie,
                    availableUpdate = sampleUpdate,
                    isOfflineBannerVisible = true,
                    onOpenItem = {},
                    onTogglePin = {},
                    onOpenVoice = {},
                    onSelectDefaultTalkAgent = {},
                    onOpenSettings = {},
                    onOpenUpdateSheet = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("offline_banner").assertExists()
        composeRule.onNodeWithText("Can't reach your server. Retrying…").assertExists()
        composeRule.onNodeWithTag("home_update_row").assertExists()

        composeRule.onNodeWithText("Agents").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_update_row").assertDoesNotExist()
    }

    @Test
    fun `HomeScreen + FAB opens Add sheet with Create Group, Project, and Agent flows`() {
        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                HomeScreen(
                    items = emptyList(),
                    agents = TestFixtures.sampleAgents,
                    defaultTalkAgent = TestFixtures.agentDoomie,
                    availableUpdate = null,
                    onOpenItem = {},
                    onTogglePin = {},
                    onOpenVoice = {},
                    onSelectDefaultTalkAgent = {},
                    onOpenSettings = {},
                    onOpenUpdateSheet = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_add_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("create_group_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("create_group_name_field").assertExists()
    }

    @Test
    fun `HomeScreen + FAB New Project opens Create Project sheet`() {
        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                HomeScreen(
                    items = emptyList(),
                    agents = TestFixtures.sampleAgents,
                    defaultTalkAgent = TestFixtures.agentDoomie,
                    availableUpdate = null,
                    onOpenItem = {},
                    onTogglePin = {},
                    onOpenVoice = {},
                    onSelectDefaultTalkAgent = {},
                    onOpenSettings = {},
                    onOpenUpdateSheet = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_add_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("create_project_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("create_project_name_field").assertExists()
    }

    @Test
    fun `ChatScreen tapping agent header opens profile editor sheet and saves changes`() {
        var savedName: String? = null
        var savedAccent: Long? = null
        var savedShape: dev.hermes.android.core.model.BuddyShape? = null
        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = TestFixtures.clarifySession(),
                    allAgents = TestFixtures.sampleAgents,
                    onBack = {},
                    onOpenVoice = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                    onUpdateAgentProfile = { _, displayName, accentHex, _, _, buddyShape ->
                        savedName = displayName
                        savedAccent = accentHex
                        savedShape = buddyShape
                    },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chat_profile_header").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("agent_profile_sheet").assertExists()
        composeRule.onNodeWithTag("avatar_mode_buddy").assertExists()
        composeRule.onNodeWithTag("avatar_mode_photo").assertExists()
        composeRule.onNodeWithTag("buddy_shape_diamond").performScrollTo().performClick()
        composeRule.onNodeWithTag("profile_name_input").performScrollTo().performTextReplacement("Chief of Staff")
        composeRule.onNodeWithTag("profile_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals("Chief of Staff", savedName)
        assertTrue(savedAccent != null)
        assertEquals(dev.hermes.android.core.model.BuddyShape.DIAMOND, savedShape)
    }

    @Test
    fun `ChatScreen hides tool calls behind cute activity dropdown by default and expands on tap`() {
        val sessionWithTools = ChatSession(
            id = "sess-tools-1",
            kind = HomeItemKind.AGENT,
            targetId = "doomie",
            title = "Doomie",
            agentProfileId = "doomie",
            messages = listOf(
                ChatMessage(
                    id = "m-agent-1",
                    author = MessageAuthor.AGENT,
                    senderName = "Doomie",
                    text = "All set!",
                    thinkingText = "Checking repository status first.",
                    toolSteps = listOf(
                        ToolStep(
                            id = "t-1",
                            name = "terminal_exec",
                            summary = "git status",
                            isRunning = false,
                            durationSeconds = 0.4,
                        ),
                    ),
                ),
            ),
        )

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = sessionWithTools,
                    allAgents = TestFixtures.sampleAgents,
                    onBack = {},
                    onOpenVoice = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                )
            }
        }
        composeRule.waitForIdle()

        // Default collapsed: raw tool name is hidden, cute pill is visible
        composeRule.onNodeWithText("All set!").assertExists()
        composeRule.onNodeWithTag("agent_activity_toggle").assertExists()
        composeRule.onNodeWithText("1 step").assertExists()
        composeRule.onNodeWithText("terminal_exec").assertDoesNotExist()

        // Tap dropdown pill -> reveals underlying tool call details
        composeRule.onNodeWithTag("agent_activity_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("agent_activity_details").assertExists()
        composeRule.onNodeWithText("terminal_exec").assertExists()
    }

    @Test
    fun `SettingsConnectScreen renders Speech to text selector and Parakeet download controls`() {
        var selectedMode: SttEngineMode? = null
        var downloadTapped = false
        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                SettingsConnectScreen(
                    settings = StoredSettings(
                        serverUrl = "https://hermes.example:9120",
                        sttEngineMode = SttEngineMode.ON_DEVICE_PARAKEET,
                    ),
                    connectionState = ConnectionState.Connected(
                        serverUrl = "https://hermes.example:9120",
                        serverVersion = "1.0.2",
                    ),
                    agents = TestFixtures.sampleAgents,
                    defaultTalkAgent = TestFixtures.agentDoomie,
                    availableUpdate = null,
                    updateStatusMessage = null,
                    onBack = {},
                    onOpenConnect = {},
                    onOpenQrScanner = {},
                    onDisconnect = {},
                    onSelectDefaultTalkAgent = {},
                    onTogglePrivateNotifications = {},
                    onSetCapabilityEnabled = { _, _ -> },
                    parakeetModelState = ParakeetModelState.NotDownloaded,
                    onSetSttEngineMode = { selectedMode = it },
                    onDownloadParakeetModel = { downloadTapped = true },
                    onCheckUpdates = {},
                    onOpenUpdateSheet = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("stt_mode_server").performScrollTo().assertExists()
        composeRule.onNodeWithTag("stt_mode_phone").performScrollTo().assertExists()
        composeRule.onNodeWithTag("parakeet_download_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("stt_mode_server").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue(downloadTapped)
        assertEquals(SttEngineMode.SERVER_HERMES, selectedMode)
    }
}
