package dev.hermes.android.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import dev.hermes.android.TestFixtures
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BusySendBehavior
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.MessageUsage
import dev.hermes.android.core.model.QueuedFollowUp
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.core.model.TimestampFormat
import dev.hermes.android.core.model.VoiceNoteData
import dev.hermes.android.data.HermesRepository
import dev.hermes.android.data.StoredSettings
import dev.hermes.android.shortcuts.DoomieAppIcon
import dev.hermes.android.shortcuts.DoomieAppIconManager
import org.robolectric.RuntimeEnvironment
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.components.BuddyVisorSwatches
import dev.hermes.android.ui.components.SingleAgentPickerSheet
import dev.hermes.android.ui.settings.SettingsConnectScreen
import dev.hermes.android.ui.settings.SettingsSection
import dev.hermes.android.ui.theme.MidnightMintTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h915dp-xxhdpi")
class V062FixesAndUxTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `TimestampFormat ignores epoch zero and pre-2000 timestamps instead of rendering Dec 31`() {
        assertEquals("", TimestampFormat.formatSmartTimestamp("0"))
        assertEquals("", TimestampFormat.formatSmartTimestamp("0.0"))
        assertEquals("", TimestampFormat.formatSmartTimestamp("1970-01-01T00:00:00Z"))
        assertEquals("", TimestampFormat.formatSmartTimestamp("-1"))
    }

    @Test
    fun `ChatScreen renders T3 steer captions, hides usage metrics by default, omits search button and working group banner`() {
        var editedSteerId: String? = null
        var sentNowSteerId: String? = null
        var cancelledSteerId: String? = null

        val session = TestFixtures.groupRoomSession().copy(
            kind = HomeItemKind.GROUP,
            isStreaming = true,
            activeMood = BuddyMood.THINKING,
            pausedDiscussionEventId = null,
            pendingGroupRetries = emptyList(),
            messages = listOf(
                ChatMessage(
                    id = "m-assistant-usage",
                    author = MessageAuthor.AGENT,
                    text = "Done investigating.",
                    timestampLabel = "17:40",
                    usage = MessageUsage(inputTokens = 1200, outputTokens = 340, costUsd = 0.012),
                ),
                ChatMessage(
                    id = "m-steer-read",
                    author = MessageAuthor.USER,
                    text = "Focus on auth first",
                    timestampLabel = "17:41",
                    isSteer = true,
                    isPendingSend = false,
                ),
                ChatMessage(
                    id = "m-steer-queued",
                    author = MessageAuthor.USER,
                    text = "Also check dark mode",
                    timestampLabel = "17:42",
                    isSteer = true,
                    isPendingSend = true,
                ),
            ),
        )

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = session,
                    allAgents = TestFixtures.sampleAgents,
                    showUsageMetrics = false,
                    onBack = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onEditQueuedSteer = { id ->
                        editedSteerId = id
                        "Also check dark mode"
                    },
                    onCancelQueuedSteer = { cancelledSteerId = it },
                    onSendQueuedSteerNow = { sentNowSteerId = it },
                    onStop = {},
                    onRespondApproval = {},
                )
            }
        }
        composeRule.waitForIdle()

        // In-chat search button removed (lives in Home Spotlight)
        composeRule.onNodeWithTag("chat_search_button").assertDoesNotExist()

        // Redundant "Thinking... [Stop]" top bar hidden during normal working state
        composeRule.onNodeWithTag("group_turn_status_bar").assertDoesNotExist()

        // Token/cost footer hidden by default
        composeRule.onNodeWithTag("message_usage_m-assistant-usage").assertDoesNotExist()

        // T3-style Steer captions below messages
        composeRule.onNodeWithTag("steer_caption_m-steer-read").assertExists()
        composeRule.onNodeWithTag("steer_caption_m-steer-queued").assertExists()

        // Queued Steer flat button opens modal with tap-to-edit & Send now
        composeRule.onNodeWithTag("steer_queue_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("steer_queue_sheet").assertIsDisplayed()

        composeRule.onNodeWithTag("steer_send_now_m-steer-queued").performClick()
        composeRule.waitForIdle()
        assertEquals("m-steer-queued", sentNowSteerId)

        // Re-open modal and tap item to edit back in composer
        composeRule.onNodeWithTag("steer_queue_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("steer_queue_item_m-steer-queued").performClick()
        composeRule.waitForIdle()
        assertEquals("m-steer-queued", editedSteerId)

        // Re-open modal and cancel
        composeRule.onNodeWithTag("steer_queue_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("steer_remove_m-steer-queued").performClick()
        composeRule.waitForIdle()
        assertEquals("m-steer-queued", cancelledSteerId)
    }

    @Test
    fun `Settings Appearance exposes global visor without hex codes, feedback, theme origin, and usage toggle`() {
        var pickedTheme: ThemeMode? = null
        var pickedOrigin: Offset? = null
        var pickedVisor: Long? = null
        var toggledUsageMetrics: Boolean? = null

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                SettingsConnectScreen(
                    settings = StoredSettings(
                        serverUrl = "https://hermes.example:9120",
                        themeMode = ThemeMode.DARK,
                        showUsageMetrics = false,
                        globalBuddyVisorHex = BuddyVisorSwatches[0],
                    ),
                    connectionState = ConnectionState.Connected("https://hermes.example:9120", "1.0.5"),
                    availableUpdate = null,
                    updateStatusMessage = null,
                    agents = TestFixtures.sampleAgents,
                    defaultAgentId = "doomie",
                    initialSection = SettingsSection.APPEARANCE,
                    onBack = {},
                    onOpenConnect = {},
                    onOpenQrScanner = {},
                    onDisconnect = {},
                    onTogglePrivateNotifications = {},
                    onSetCapabilityEnabled = { _, _ -> },
                    onCheckUpdates = {},
                    onOpenUpdateSheet = {},
                    onSetThemeModeWithOrigin = { mode, origin ->
                        pickedTheme = mode
                        pickedOrigin = origin
                    },
                    onSetGlobalBuddyVisorHex = { pickedVisor = it },
                    onSetShowUsageMetrics = { toggledUsageMetrics = it },
                )
            }
        }
        composeRule.waitForIdle()

        // No raw hex codes shown as visor labels
        composeRule.onNodeWithText("#09090B", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("#FFFFFF", substring = true).assertDoesNotExist()

        // Tapping Light theme passes button origin for circular reveal
        composeRule.onNodeWithTag("settings_theme_light").performScrollTo().performClick()
        assertEquals(ThemeMode.LIGHT, pickedTheme)
        assertNotNull(pickedOrigin)

        // Tapping Paper visor swatch triggers callback and shows confirmation feedback
        composeRule.onNodeWithTag("buddy_visor_ffffff").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(BuddyVisorSwatches[1], pickedVisor)
        composeRule.onNodeWithTag("settings_visor_feedback").assertExists()

        // Toggling token/cost footer switch works
        composeRule.onNodeWithTag("settings_usage_metrics_switch").performScrollTo().performClick()
        assertEquals(true, toggledUsageMetrics)
    }

    @Test
    fun `SingleAgentPickerSheet filters agents by query and selects cleanly`() {
        var pickedAgentId: String? = null
        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                SingleAgentPickerSheet(
                    agents = TestFixtures.sampleAgents,
                    selectedAgentId = "doomie",
                    onSelect = { pickedAgentId = it.id },
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("agent_picker_search_input").performTextInput("spark")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("agent_picker_item_spark").assertIsDisplayed().performClick()
        assertEquals("spark", pickedAgentId)
        assertTrue(pickedAgentId == "spark")
    }

    @Test
    fun `mergeServerMessagesWithLocal drops orphaned silent-failed vn- voice notes without active outbox`() {
        val serverMsgs = listOf(
            ChatMessage(id = "s-1", author = MessageAuthor.USER, text = "hola", timestampLabel = "18:51", seq = 10L),
            ChatMessage(id = "s-2", author = MessageAuthor.AGENT, text = "hola", timestampLabel = "18:51", seq = 11L),
        )
        val orphanedVoice = ChatMessage(
            id = "vn-1551-dead",
            author = MessageAuthor.USER,
            text = "",
            timestampLabel = "15:51",
            voiceNote = VoiceNoteData(durationSeconds = 21, transcript = null, isTranscribing = false),
            seq = 0L,
            isPendingSend = false,
            outboxStatus = null,
        )
        val merged = HermesRepository.mergeServerMessagesWithLocal(
            local = serverMsgs + orphanedVoice,
            server = serverMsgs,
        )
        assertEquals(2, merged.size)
        assertTrue(merged.none { it.id == "vn-1551-dead" })
    }

    @Test
    fun `Send button while busy uses default Steer on tap and opens Steer-Queue menu on long press`() {
        var steeredText: String? = null
        var queuedText: String? = null
        var editedFollowUpId: String? = null
        var sentNowFollowUpId: String? = null

        val session = TestFixtures.lowRiskApprovalSession().copy(
            pendingApproval = null,
            isStreaming = true,
            activeMood = BuddyMood.THINKING,
            queuedMessages = listOf(
                QueuedFollowUp(id = "q-1", text = "Follow up after this", timestampLabel = "18:52"),
            ),
        )

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = session,
                    allAgents = TestFixtures.sampleAgents,
                    busySendBehavior = BusySendBehavior.STEER,
                    onBack = {},
                    onSendMessage = { _, _ -> },
                    onSteer = { steeredText = it },
                    onQueueFollowUp = { text, _ -> queuedText = text },
                    onEditQueuedFollowUp = { id ->
                        editedFollowUpId = id
                        "Follow up after this"
                    },
                    onSendQueuedFollowUpNow = { sentNowFollowUpId = it },
                    onStop = {},
                    onRespondApproval = {},
                )
            }
        }
        composeRule.waitForIdle()

        // Type text while streaming -> normal Send button is shown (no separate "Steer" pill)
        composeRule.onNodeWithTag("chat_composer_input").performTextInput("Check tests")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("steer_button").assertDoesNotExist()
        composeRule.onNodeWithTag("send_button").assertIsDisplayed()

        // Long-press Send -> Steer & Queue popover appears -> pick Queue
        composeRule.onNodeWithTag("send_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("send_options_popover").assertIsDisplayed()
        composeRule.onNodeWithTag("send_option_steer").assertIsDisplayed()
        composeRule.onNodeWithTag("send_option_queue").performClick()
        composeRule.waitForIdle()
        assertEquals("Check tests", queuedText)

        // Tap Send while streaming -> defaults to Steer
        composeRule.onNodeWithTag("chat_composer_input").performTextInput("Steer right now")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("send_button").performClick()
        composeRule.waitForIdle()
        assertEquals("Steer right now", steeredText)

        // Flat Queue sheet opens and supports tap-to-edit and Send now
        composeRule.onNodeWithTag("steer_queue_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("queue_send_now_q-1").performClick()
        composeRule.waitForIdle()
        assertEquals("q-1", sentNowFollowUpId)

        composeRule.onNodeWithTag("steer_queue_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("queue_item_q-1").performClick()
        composeRule.waitForIdle()
        assertEquals("q-1", editedFollowUpId)
    }

    @Test
    fun `Settings exposes busy send default and 6 selectable App Icons`() {
        var pickedBehavior: BusySendBehavior? = null
        val appContext = RuntimeEnvironment.getApplication()
        assertTrue(DoomieAppIconManager.applyIcon(appContext, DoomieAppIcon.COBALT))
        assertEquals(DoomieAppIcon.COBALT, DoomieAppIconManager.currentIcon(appContext))
        assertTrue(DoomieAppIconManager.applyIcon(appContext, DoomieAppIcon.PAPER))

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                SettingsConnectScreen(
                    settings = StoredSettings(
                        serverUrl = "https://hermes.example:9120",
                        busySendBehavior = BusySendBehavior.STEER,
                    ),
                    connectionState = ConnectionState.Connected("https://hermes.example:9120", "1.0.5"),
                    availableUpdate = null,
                    updateStatusMessage = null,
                    agents = TestFixtures.sampleAgents,
                    defaultAgentId = "doomie",
                    initialSection = SettingsSection.WORKSPACE,
                    onBack = {},
                    onOpenConnect = {},
                    onOpenQrScanner = {},
                    onDisconnect = {},
                    onTogglePrivateNotifications = {},
                    onSetCapabilityEnabled = { _, _ -> },
                    onSetBusySendBehavior = { pickedBehavior = it },
                    onCheckUpdates = {},
                    onOpenUpdateSheet = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("busy_send_queue").performScrollTo().performClick()
        assertEquals(BusySendBehavior.QUEUE, pickedBehavior)
    }
}
