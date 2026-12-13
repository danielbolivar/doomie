package dev.hermes.android.ui

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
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
import dev.hermes.android.core.model.ClarifyOption
import dev.hermes.android.core.model.ClarifyQuestion
import dev.hermes.android.core.model.ClarifyQuestionKind
import dev.hermes.android.core.model.ClarifyRequest
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.MessageUsage
import dev.hermes.android.core.model.OutboxStatus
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
                    availableUpdate = null,
                    updateStatusMessage = null,
                    onBack = {},
                    onOpenConnect = {},
                    onOpenQrScanner = {},
                    onDisconnect = {},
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
        composeRule.onNodeWithTag("settings_row_appearance").assertExists()
        composeRule.onNodeWithTag("settings_row_notifications").assertExists()
        composeRule.onNodeWithTag("settings_row_voice").assertExists()
        composeRule.onNodeWithTag("settings_row_workspace").assertExists()
        composeRule.onNodeWithTag("settings_row_capabilities").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cap_alarms_switch").performScrollTo().assertExists()
        composeRule.onNodeWithTag("cap_timers_switch").performScrollTo().assertExists()
        composeRule.onNodeWithTag("cap_reminders_switch").performScrollTo().assertExists()
        composeRule.onNodeWithTag("cap_calendar_switch").performScrollTo().assertExists()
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
                    availableUpdate = sampleUpdate,
                    isOfflineBannerVisible = true,
                    onOpenItem = {},
                    onTogglePin = {},
                    onOpenSettings = {},
                    onOpenUpdateSheet = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("offline_banner").assertExists()
        composeRule.onNodeWithText("Can't reach your server. Retrying…").assertExists()
        composeRule.onNodeWithTag("home_update_row").assertExists()

        composeRule.onNodeWithTag("home_filter_agents").performClick()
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
                    availableUpdate = null,
                    onOpenItem = {},
                    onTogglePin = {},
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
                    availableUpdate = null,
                    onOpenItem = {},
                    onTogglePin = {},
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
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                    onUpdateAgentProfile = { _, displayName, accentHex, _, _, buddyShape, _ ->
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
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                )
            }
        }
        composeRule.waitForIdle()

        // Default collapsed: 1 quiet C1 summary line, details rail hidden
        composeRule.onNodeWithText("All set!").assertExists()
        composeRule.onNodeWithTag("agent_activity_toggle").assertExists()
        composeRule.onNodeWithText("Used terminal_exec · 0.4 s").assertExists()
        composeRule.onNodeWithTag("agent_activity_details").assertDoesNotExist()

        // Tap quiet line -> expands 1 single flat level showing reasoning & tool summary
        composeRule.onNodeWithTag("agent_activity_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("agent_activity_details").assertExists()
        composeRule.onNodeWithText("git status").assertExists()
        composeRule.onNodeWithText("Checking repository status first.").assertExists()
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
                    availableUpdate = null,
                    updateStatusMessage = null,
                    onBack = {},
                    onOpenConnect = {},
                    onOpenQrScanner = {},
                    onDisconnect = {},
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

        composeRule.onNodeWithTag("settings_row_voice").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("stt_mode_server").performScrollTo().assertExists()
        composeRule.onNodeWithTag("stt_mode_phone").performScrollTo().assertExists()
        composeRule.onNodeWithTag("parakeet_download_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("stt_mode_server").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue(downloadTapped)
        assertEquals(SttEngineMode.SERVER_HERMES, selectedMode)
    }

    @Test
    fun `ClarifyCard disables options and custom input when lockedAnswer is present`() {
        var lockedClickCount = 0
        val lockedClarify = ClarifyRequest(
            requestId = "clr-locked",
            sessionId = "sess-doomie",
            questions = listOf(
                ClarifyQuestion(
                    id = "q-env",
                    prompt = "Target environment",
                    kind = ClarifyQuestionKind.SINGLE_CHOICE,
                    options = listOf(
                        ClarifyOption(id = "staging", label = "Staging", description = "Pre-release cluster"),
                        ClarifyOption(id = "prod", label = "Production", description = "Live traffic"),
                    ),
                    lockedAnswer = "Staging",
                ),
            ),
        )
        val session = ChatSession(
            id = "sess-doomie",
            kind = HomeItemKind.AGENT,
            targetId = "doomie",
            title = "Doomie",
            agentProfileId = "doomie",
            pendingClarify = lockedClarify,
        )

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = session,
                    allAgents = TestFixtures.sampleAgents,
                    onBack = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                    onLockClarifyAnswer = { _, _, _ -> lockedClickCount++ },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("clarify_locked_badge_q-env").assertExists()
        composeRule.onNodeWithText("Confirmed").assertExists()
        composeRule.onNodeWithTag("clarify_option_q-env_prod").assertIsNotEnabled()
        composeRule.onNodeWithTag("clarify_custom_input_q-env").assertIsNotEnabled()
        composeRule.onNodeWithText("Production").performClick()
        assertEquals(0, lockedClickCount)
        composeRule.onNodeWithTag("clarify_submit_button").assertIsEnabled()
    }

    @Test
    fun `ChatScreen renders MessageAuthor SYSTEM as editorial pill without agent turn header`() {
        val session = ChatSession(
            id = "sess-sys-1",
            kind = HomeItemKind.AGENT,
            targetId = "doomie",
            title = "Doomie",
            agentProfileId = "doomie",
            messages = listOf(
                ChatMessage(
                    id = "sys-1",
                    author = MessageAuthor.SYSTEM,
                    text = "Session switched to main branch",
                    timestampLabel = "10:10",
                ),
            ),
        )

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = session,
                    allAgents = TestFixtures.sampleAgents,
                    showUsageMetrics = true,
                    onBack = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("system_message_sys-1").assertExists()
        composeRule.onNodeWithText("Session switched to main branch").assertExists()
        composeRule.onNodeWithTag("group_turn_header").assertDoesNotExist()
    }

    @Test
    fun `OutboxStatus rows open recovery popover for Retry, Edit, and Delete`() {
        var retriedId: String? = null
        var editedId: String? = null
        var cancelledId: String? = null
        val session = ChatSession(
            id = "sess-outbox-1",
            kind = HomeItemKind.AGENT,
            targetId = "doomie",
            title = "Doomie",
            agentProfileId = "doomie",
            messages = listOf(
                ChatMessage(
                    id = "m-pending",
                    author = MessageAuthor.USER,
                    text = "Queued message",
                    outboxStatus = OutboxStatus.PENDING,
                    isPendingSend = true,
                ),
                ChatMessage(
                    id = "m-failed",
                    author = MessageAuthor.USER,
                    text = "Failed message",
                    outboxStatus = OutboxStatus.FAILED,
                    outboxError = "Timeout",
                ),
            ),
        )

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = session,
                    allAgents = TestFixtures.sampleAgents,
                    onBack = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                    onRetryOutbox = { retriedId = it },
                    onEditOutbox = {
                        editedId = it
                        "Recovered draft"
                    },
                    onCancelOutbox = { cancelledId = it },
                )
            }
        }
        composeRule.waitForIdle()

        // Option 2 minimal side indicators (clock for pending, red ! for failed) with clean accessible descriptions
        composeRule.onNodeWithTag("outbox_status_m-pending").assertExists()
        composeRule.onNodeWithTag("outbox_status_m-failed").assertExists()
        composeRule.onNodeWithContentDescription("Queued · tap for options").assertExists()
        composeRule.onNodeWithContentDescription("Not sent · tap to retry").assertExists()

        composeRule.onNodeWithTag("outbox_status_m-failed").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("outbox_actions_popover").assertExists()
        composeRule.onNodeWithTag("outbox_retry_button").performClick()
        assertEquals("m-failed", retriedId)

        composeRule.onNodeWithTag("outbox_status_m-failed").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("outbox_edit_button").performClick()
        composeRule.waitForIdle()
        assertEquals("m-failed", editedId)
        composeRule.onNode(hasTestTag("chat_composer_input") and hasText("Recovered draft")).assertExists()

        composeRule.onNodeWithTag("outbox_status_m-pending").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("outbox_cancel_button").performClick()
        assertEquals("m-pending", cancelledId)
    }

    @Test
    fun `ChatScreen renders inlineDiff, message usage, and coalesced read_file xN`() {
        val session = ChatSession(
            id = "sess-rich-tools",
            kind = HomeItemKind.AGENT,
            targetId = "doomie",
            title = "Doomie",
            agentProfileId = "doomie",
            messages = listOf(
                ChatMessage(
                    id = "m-rich-1",
                    author = MessageAuthor.AGENT,
                    senderName = "Doomie",
                    text = "Updated the handler.",
                    timestampLabel = "14:22",
                    usage = MessageUsage(
                        inputTokens = 1200,
                        outputTokens = 340,
                        costUsd = 0.015,
                        durationSeconds = 1.2,
                    ),
                    toolSteps = listOf(
                        ToolStep(id = "r1", name = "read_file", summary = "src/A.kt", durationSeconds = 0.1),
                        ToolStep(id = "r2", name = "read_file", summary = "src/B.kt", durationSeconds = 0.1),
                        ToolStep(id = "r3", name = "read_file", summary = "src/C.kt", durationSeconds = 0.1),
                        ToolStep(
                            id = "diff-1",
                            name = "patch_file",
                            summary = "src/A.kt",
                            inlineDiff = "@@ -1,2 +1,2 @@\n-oldLine()\n+newLine()",
                            durationSeconds = 0.2,
                        ),
                    ),
                ),
            ),
        )

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = session,
                    allAgents = TestFixtures.sampleAgents,
                    showUsageMetrics = true,
                    onBack = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("message_usage_m-rich-1").assertExists()
        composeRule.onNodeWithText("1.2k in · 340 out", substring = true).assertExists()
        composeRule.onNodeWithText("Used read_file ×3, patch_file · 0.5 s").assertExists()

        composeRule.onNodeWithTag("agent_activity_toggle").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("coalesced_read_file_0").assertExists()
        composeRule.onNodeWithTag("tool_inline_diff_diff-1").assertExists()
        composeRule.onNodeWithText("+newLine()").assertExists()
    }

    @Test
    fun `SudoSecretSheet visibility toggle switches Password semantics`() {
        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = TestFixtures.sensitivePromptSession(),
                    allAgents = TestFixtures.sampleAgents,
                    onBack = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sensitive_prompt_input")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))

        composeRule.onNodeWithTag("sensitive_prompt_visibility_toggle").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sensitive_prompt_input")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Password))

        composeRule.onNodeWithTag("sensitive_prompt_visibility_toggle").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sensitive_prompt_input")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
    }

    @Test
    fun `New chat prompts confirmation when streaming or draft non-empty`() {
        var newSessionCalled = 0
        val streamingSession = ChatSession(
            id = "sess-stream-confirm",
            kind = HomeItemKind.AGENT,
            targetId = "doomie",
            title = "Doomie",
            agentProfileId = "doomie",
            isStreaming = true,
        )

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = streamingSession,
                    allAgents = TestFixtures.sampleAgents,
                    onBack = {},
                    onNewSession = { newSessionCalled++ },
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("new_session_button").performClick()
        composeRule.waitForIdle()

        assertEquals(0, newSessionCalled)
        composeRule.onNodeWithTag("new_chat_confirm_dialog").assertExists()

        composeRule.onNodeWithTag("new_chat_confirm_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, newSessionCalled)
    }

    @Test
    fun `Option 2 failed outbox badge opens popover and retries failed voice or text turn`() {
        var retriedId: String? = null
        val failedMessage = ChatMessage(
            id = "outbox-voice-1",
            author = MessageAuthor.USER,
            text = "Voice note waiting to transcribe",
            timestampLabel = "Now",
            outboxStatus = OutboxStatus.FAILED,
            outboxError = "Gateway offline",
        )
        val session = ChatSession(
            id = "sess-outbox-opt2",
            kind = HomeItemKind.AGENT,
            targetId = "doomie",
            title = "Doomie",
            agentProfileId = "doomie",
            messages = listOf(failedMessage),
        )

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = session,
                    allAgents = TestFixtures.sampleAgents,
                    onBack = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                    onRetryOutbox = { retriedId = it },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("outbox_status_outbox-voice-1").assertExists().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("outbox_retry_button").assertExists().performClick()
        composeRule.waitForIdle()

        assertEquals("outbox-voice-1", retriedId)
    }
}
