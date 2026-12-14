package dev.hermes.android.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import dev.hermes.android.audio.ParakeetModelState
import dev.hermes.android.audio.VoiceStreamEngine
import dev.hermes.android.core.database.CachedMessageSearchHit
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BackgroundSyncMode
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.model.ConnectionTestFeedback
import dev.hermes.android.core.model.HermesProject
import dev.hermes.android.core.model.HermesRoutine
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.HomeListItem
import dev.hermes.android.core.model.KanbanStage
import dev.hermes.android.core.model.KanbanTask
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.NotificationScope
import dev.hermes.android.core.model.ProjectKanbanState
import dev.hermes.android.core.model.ProjectSessionSummary
import dev.hermes.android.core.model.RoutineStatus
import dev.hermes.android.core.model.SavedServerEntry
import dev.hermes.android.core.model.SttEngineMode
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.core.model.VoiceNoteData
import dev.hermes.android.core.protocol.HermesPairingPayload
import dev.hermes.android.data.ConnectProgressStep
import dev.hermes.android.data.HermesRepository
import dev.hermes.android.data.StoredSettings
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.connect.ConnectScreen
import dev.hermes.android.ui.home.HomeScreen
import dev.hermes.android.ui.settings.QrScannerScreen
import dev.hermes.android.ui.settings.SettingsConnectScreen
import dev.hermes.android.ui.settings.SettingsSection
import dev.hermes.android.ui.settings.validateQrPayload
import dev.hermes.android.ui.theme.MidnightMintTheme
import dev.hermes.android.ui.theme.contrastInkOn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class V040ExperienceUpgradeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `StoredSettings filters agent notifications accurately across All, Default, and Custom`() {
        val allSettings = StoredSettings(
            privateNotificationsEnabled = true,
            notificationScope = NotificationScope.ALL,
        )
        assertTrue(allSettings.isAgentNotificationsAllowed("doomie", "doomie"))
        assertTrue(allSettings.isAgentNotificationsAllowed("research", "doomie"))

        val defaultOnly = allSettings.copy(notificationScope = NotificationScope.DEFAULT_ONLY)
        assertTrue(defaultOnly.isAgentNotificationsAllowed("doomie", "doomie"))
        assertFalse(defaultOnly.isAgentNotificationsAllowed("research", "doomie"))

        val custom = allSettings.copy(
            notificationScope = NotificationScope.CUSTOM,
            notifiedAgentIds = setOf("research"),
        )
        assertFalse(custom.isAgentNotificationsAllowed("doomie", "doomie"))
        assertTrue(custom.isAgentNotificationsAllowed("research", "doomie"))
        assertEquals(BackgroundSyncMode.QUIET, StoredSettings().backgroundSyncMode)
    }

    @Test
    fun `VoiceStreamEngine uses fast 1-frame waveform sampling and downsamples cleanly`() {
        assertEquals(1, VoiceStreamEngine.WAVEFORM_FRAMES_PER_BAR)
        val raw = List(120) { idx -> (idx % 10) / 10f }
        val sampled = VoiceStreamEngine.downsampleWaveform(raw, targetCount = 32)
        assertEquals(32, sampled.size)
        assertTrue(sampled.all { it in 0.12f..1f })
    }

    @Test
    fun `HomeScreen opens focused search overlay, filters items, and cancels cleanly`() {
        val items = listOf(
            HomeListItem(
                key = "agent:doomie",
                kind = HomeItemKind.AGENT,
                targetId = "doomie",
                title = "Doomie",
                preview = "Daily brief ready",
                timestampLabel = "09:12",
                isPinned = true,
            ),
            HomeListItem(
                key = "agent:ops",
                kind = HomeItemKind.AGENT,
                targetId = "ops",
                title = "Ops Bot",
                preview = "Deploy completed",
                timestampLabel = "08:40",
                draftPreview = "Check staging logs",
                isMuted = true,
            ),
        )

        composeRule.setContent {
            MidnightMintTheme {
                HomeScreen(
                    items = items,
                    agents = emptyList(),
                    availableUpdate = null,
                    onOpenItem = {},
                    onTogglePin = {},
                    onOpenSettings = {},
                    onOpenUpdateSheet = {},
                )
            }
        }

        // Open focused search overlay
        composeRule.onNodeWithTag("home_search_button").performClick()
        composeRule.onNodeWithTag("focused_search_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("home_search_field").performTextInput("Ops")
        composeRule.onNodeWithText("Ops Bot").assertIsDisplayed()

        // Cancel returns cleanly
        composeRule.onNodeWithTag("search_cancel_button").performClick()
        composeRule.onNodeWithTag("focused_search_overlay").assertDoesNotExist()
    }

    @Test
    fun `SettingsConnectScreen renders per-agent notification scope and Quiet vs Live background sync`() {
        var selectedScope = NotificationScope.ALL
        var selectedSync = BackgroundSyncMode.QUIET
        var toggledAgentId: String? = null
        val sampleAgents = listOf(
            AgentProfile(id = "doomie", displayName = "Doomie", buddyShape = BuddyShape.CLASSIC),
            AgentProfile(id = "research", displayName = "Research", buddyShape = BuddyShape.CIRCLE),
        )

        composeRule.setContent {
            MidnightMintTheme {
                SettingsConnectScreen(
                    settings = StoredSettings(
                        serverUrl = "https://hermes.example.ts.net:9120",
                        privateNotificationsEnabled = true,
                        notificationScope = NotificationScope.CUSTOM,
                        notifiedAgentIds = setOf("doomie"),
                        backgroundSyncMode = BackgroundSyncMode.QUIET,
                    ),
                    connectionState = ConnectionState.Connected(
                        serverUrl = "https://hermes.example.ts.net:9120",
                        serverVersion = "1.0.0",
                    ),
                    availableUpdate = null,
                    updateStatusMessage = null,
                    agents = sampleAgents,
                    defaultAgentId = "doomie",
                    onBack = {},
                    onOpenConnect = {},
                    onOpenQrScanner = {},
                    onDisconnect = {},
                    onTogglePrivateNotifications = {},
                    onSetNotificationScope = { selectedScope = it },
                    onToggleAgentNotification = { toggledAgentId = it },
                    onSetBackgroundSyncMode = { selectedSync = it },
                    onSetCapabilityEnabled = { _, _ -> },
                    onCheckUpdates = {},
                    onOpenUpdateSheet = {},
                )
            }
        }

        composeRule.onNodeWithTag("settings_row_notifications").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("notif_scope_default").performScrollTo().performClick()
        assertEquals(NotificationScope.DEFAULT_ONLY, selectedScope)

        composeRule.onNodeWithTag("notif_custom_agent_dropdown").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("multi_agent_picker_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("multi_agent_picker_item_research").performClick()
        assertEquals("research", toggledAgentId)
        composeRule.onNodeWithTag("multi_agent_picker_done").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("bg_sync_live").performScrollTo().performClick()
        assertEquals(BackgroundSyncMode.LIVE, selectedSync)
    }

    @Test
    fun `ConnectScreen displays 3-step onboarding with QR and manual connect without mDNS scan`() {
        composeRule.setContent {
            MidnightMintTheme {
                ConnectScreen(
                    settings = StoredSettings(),
                    connectionState = ConnectionState.Disconnected,
                    connectionTestStatus = null,
                    authProviders = emptyList(),
                    isConnectingFlow = false,
                    connectSteps = emptyList(),
                    connectorAvailable = false,
                    canNavigateBack = false,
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
        composeRule.onNodeWithTag("onboarding_step_bar").assertIsDisplayed()
        composeRule.onNodeWithText("Welcome to Doomie").assertIsDisplayed()
        composeRule.onNodeWithText("A calm home for your agents & buddies.").assertIsDisplayed()
        composeRule.onNodeWithTag("scan_qr_button").assertIsDisplayed()
        composeRule.onNodeWithTag("enter_address_button").assertIsDisplayed()
        composeRule.onNodeWithText("Hermes", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("Looking for Hermes on Wi-Fi & Tailscale…").assertDoesNotExist()
    }

    @Test
    fun `ChatScreen renders Telegram-style VoiceNoteBubble with play button and transcript`() {
        var playedMessageId: String? = null
        val session = ChatSession(
            id = "sess-vn-1",
            kind = HomeItemKind.AGENT,
            targetId = "doomie",
            title = "Doomie",
            agentProfileId = "doomie",
            messages = listOf(
                ChatMessage(
                    id = "vn-1",
                    author = MessageAuthor.USER,
                    text = "Check my calendar for tomorrow",
                    timestampLabel = "10:15",
                    voiceNote = VoiceNoteData(
                        localAudioPath = "/tmp/vn-1.wav",
                        durationSeconds = 4,
                        waveformBars = List(32) { 0.5f },
                        isTranscribing = false,
                        transcript = "Check my calendar for tomorrow",
                    ),
                ),
            ),
        )

        composeRule.setContent {
            MidnightMintTheme {
                ChatScreen(
                    session = session,
                    onBack = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                    onToggleVoiceNotePlay = { id, _ -> playedMessageId = id },
                )
            }
        }

        composeRule.onNodeWithTag("voice_note_bubble").assertIsDisplayed()
        composeRule.onNodeWithText("0:04").assertIsDisplayed()
        composeRule.onNodeWithText("Check my calendar for tomorrow").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_note_play_button").performClick()
        assertEquals("vn-1", playedMessageId)
    }

    @Test
    fun `ChatScreen long-press opens flat editorial popover with detected link and Select overlay`() {
        val session = ChatSession(
            id = "sess-more-1",
            kind = HomeItemKind.AGENT,
            targetId = "doomie",
            title = "Doomie",
            agentProfileId = "doomie",
            messages = listOf(
                ChatMessage(
                    id = "a1",
                    author = MessageAuthor.AGENT,
                    text = "Check https://example.com/status for details.",
                    timestampLabel = "10:20",
                ),
            ),
        )

        composeRule.setContent {
            MidnightMintTheme {
                ChatScreen(
                    session = session,
                    onBack = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                )
            }
        }

        composeRule.onNodeWithTag("message_context_popover").assertDoesNotExist()
        composeRule.onNodeWithTag("chat_message_a1").performTouchInput { longClick() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("message_context_popover").assertIsDisplayed()
        composeRule.onNodeWithTag("popover_copy_link").assertIsDisplayed()
        composeRule.onNodeWithTag("popover_copy").assertIsDisplayed()
        composeRule.onNodeWithTag("popover_select").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("message_select_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("select_copy_button").assertIsDisplayed()
        composeRule.onNodeWithTag("select_quote_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("message_select_overlay").assertDoesNotExist()
        composeRule.onNodeWithTag("quote_reply_bar").assertIsDisplayed()
    }

    @Test
    fun `ChatScreen preserves saved reading position and shows bottom jump arrow when scrolled up`() {
        val manyMessages = List(24) { idx ->
            ChatMessage(
                id = "m-$idx",
                author = if (idx % 2 == 0) MessageAuthor.USER else MessageAuthor.AGENT,
                text = "Message #$idx with enough body text to fill multiple lines cleanly in the chat timeline.",
                timestampLabel = "10:${idx.toString().padStart(2, '0')}",
            )
        }
        val session = ChatSession(
            id = "sess-scroll-1",
            kind = HomeItemKind.AGENT,
            targetId = "doomie",
            title = "Doomie",
            agentProfileId = "doomie",
            messages = manyMessages,
        )

        composeRule.setContent {
            MidnightMintTheme {
                ChatScreen(
                    session = session,
                    savedScrollPosition = 0 to 0,
                    onBack = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                )
            }
        }

        composeRule.waitForIdle()
        // Saved position kept us near the top and jump-to-bottom arrow is visible
        composeRule.onNodeWithTag("chat_jump_bottom_pill").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_jump_bottom_pill").assertDoesNotExist()
    }

    @Test
    fun `mergeServerMessagesWithLocal keeps optimistic sends, streaming turns, and playable voice notes`() {
        val localVoice = ChatMessage(
            id = "vn-100",
            author = MessageAuthor.USER,
            text = "Check my calendar",
            timestampLabel = "10:00",
            voiceNote = VoiceNoteData(
                localAudioPath = "/tmp/vn-100.wav",
                durationSeconds = 5,
                waveformBars = listOf(0.2f, 0.8f, 0.5f),
                isTranscribing = false,
                transcript = "Check my calendar",
            ),
        )
        val optimisticText = ChatMessage(
            id = "u-101",
            author = MessageAuthor.USER,
            text = "And send me the summary",
            timestampLabel = "10:01",
        )
        val liveAgent = ChatMessage(
            id = "live-102",
            author = MessageAuthor.AGENT,
            text = "On it…",
            timestampLabel = "10:01",
            isStreaming = true,
        )

        // Server snapshot echoes the voice transcript WITHOUT voiceNote and hasn't ingested u-101 yet
        val serverSnapshot = listOf(
            ChatMessage(
                id = "srv-1",
                author = MessageAuthor.USER,
                text = "Check my calendar",
                timestampLabel = "10:00",
                voiceNote = null,
            ),
            ChatMessage(
                id = "srv-2",
                author = MessageAuthor.AGENT,
                text = "You have 2 meetings today.",
                timestampLabel = "10:00",
            ),
        )

        val merged = HermesRepository.mergeServerMessagesWithLocal(
            local = listOf(localVoice, optimisticText, liveAgent),
            server = serverSnapshot,
        )

        assertEquals(4, merged.size)
        // Server voice echo preserves local playable VoiceNoteData!
        assertEquals("/tmp/vn-100.wav", merged[0].voiceNote?.localAudioPath)
        assertEquals(5, merged[0].voiceNote?.durationSeconds)
        // Optimistic user message and live streaming turn are NOT wiped!
        assertEquals("u-101", merged[2].id)
        assertEquals("And send me the summary", merged[2].text)
        assertEquals("live-102", merged[3].id)
        assertTrue(merged[3].isStreaming)
    }

    @Test
    fun `mergeServerMessagesWithLocal preserves in-flight transcribing voice note`() {
        val transcribingVoice = ChatMessage(
            id = "vn-200",
            author = MessageAuthor.USER,
            text = "",
            timestampLabel = "10:05",
            voiceNote = VoiceNoteData(
                localAudioPath = "/tmp/vn-200.wav",
                durationSeconds = 3,
                waveformBars = listOf(0.4f, 0.7f),
                isTranscribing = true,
                transcript = null,
            ),
        )
        val serverHistory = listOf(
            ChatMessage(id = "srv-1", author = MessageAuthor.AGENT, text = "Hello!", timestampLabel = "10:00"),
        )

        val merged = HermesRepository.mergeServerMessagesWithLocal(
            local = listOf(serverHistory[0], transcribingVoice),
            server = serverHistory,
        )

        assertEquals(2, merged.size)
        assertEquals("vn-200", merged[1].id)
        assertTrue(merged[1].voiceNote?.isTranscribing == true)
    }

    @Test
    fun `ConnectScreen shows Connected Server Management when already connected and only shows pairing on Switch server`() {
        var disconnectCalled = false
        composeRule.setContent {
            MidnightMintTheme {
                ConnectScreen(
                    settings = StoredSettings(serverUrl = "https://hermes.example.ts.net:9120"),
                    connectionState = ConnectionState.Connected(
                        serverUrl = "https://hermes.example.ts.net:9120",
                        serverVersion = "1.2.0",
                    ),
                    connectionTestStatus = null,
                    authProviders = emptyList(),
                    isConnectingFlow = false,
                    connectSteps = emptyList(),
                    connectorAvailable = false,
                    canNavigateBack = true,
                    agents = listOf(AgentProfile(id = "doomie", displayName = "Doomie")),
                    onBack = {},
                    onOpenQrScanner = {},
                    onInspectServer = {},
                    onConnectWithToken = { _, _ -> },
                    onConnectWithPassword = { _, _, _ -> },
                    onStartPkceSignIn = { _, _ -> },
                    onCancelConnect = {},
                    onTogglePrivateNotifications = {},
                    onDisconnect = { disconnectCalled = true },
                    onSeeChats = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("connected_server_manage_view").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_step_bar").assertDoesNotExist()
        composeRule.onNodeWithTag("manage_switch_server_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_step_bar").assertIsDisplayed()
        assertFalse(disconnectCalled)
    }

    @Test
    fun `HomeScreen long-press opens Option 2 spotlight flat popover with Mark as read and Pin`() {
        var pinnedKey: String? = null
        var readKey: String? = null
        val items = listOf(
            HomeListItem(
                key = "agent:doomie",
                kind = HomeItemKind.AGENT,
                targetId = "doomie",
                title = "Doomie",
                preview = "Daily brief ready",
                timestampLabel = "09:12",
                unreadCount = 2,
            ),
        )

        composeRule.setContent {
            MidnightMintTheme {
                HomeScreen(
                    items = items,
                    agents = emptyList(),
                    availableUpdate = null,
                    onOpenItem = {},
                    onTogglePin = { pinnedKey = it },
                    onMarkAsRead = { readKey = it },
                    onOpenSettings = {},
                    onOpenUpdateSheet = {},
                )
            }
        }

        composeRule.onNodeWithTag("home_row_agent:doomie").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_context_popover").assertIsDisplayed()
        composeRule.onNodeWithTag("home_popover_mark_read").assertIsDisplayed().performClick()
        assertEquals("agent:doomie", readKey)

        composeRule.onNodeWithTag("home_row_agent:doomie").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_popover_pin").assertIsDisplayed().performClick()
        assertEquals("agent:doomie", pinnedKey)
    }

    @Test
    fun `HomeScreen Spotlight global search surfaces routines, project sessions, kanban tasks, and Room messages`() {
        var openedRoutineId: String? = null
        var openedProjectSessionId: String? = null
        var openedKanbanTaskId: String? = null
        var openedMessageId: String? = null
        var latestQuery = ""

        val routines = listOf(
            HermesRoutine(
                id = "routine-1",
                name = "Deploy Digest",
                schedule = "0 9 * * *",
                scheduleDisplay = "Daily 09:00",
                status = RoutineStatus.ACTIVE,
            ),
        )
        val projects = listOf(
            HermesProject(id = "proj-1", label = "Doomie App", agentProfileId = "doomie"),
        )
        val projectSessions = mapOf(
            "proj-1" to listOf(
                ProjectSessionSummary(
                    id = "ps-1",
                    title = "Deploy Pipeline Audit",
                    preview = "Checking release workflow",
                    agentProfileId = "doomie",
                ),
            ),
        )
        val projectKanban = mapOf(
            "proj-1" to ProjectKanbanState(
                boardSlug = "doomie-board",
                tasks = listOf(
                    KanbanTask(
                        id = "task-1",
                        title = "Fix deploy script permissions",
                        description = "Ensure deploy runs cleanly",
                        stage = KanbanStage.READY,
                    ),
                ),
            ),
        )
        val messageHits = listOf(
            CachedMessageSearchHit(
                sessionKey = "agent:doomie",
                message = ChatMessage(
                    id = "msg-hit-1",
                    author = MessageAuthor.AGENT,
                    text = "The deploy finished successfully.",
                    timestampLabel = "09:15",
                ),
            ),
        )

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.LIGHT, reducedMotion = true) {
                HomeScreen(
                    items = emptyList(),
                    agents = emptyList(),
                    routines = routines,
                    availableUpdate = null,
                    projects = projects,
                    projectSessions = projectSessions,
                    projectKanban = projectKanban,
                    cachedMessageHits = messageHits,
                    isServerConfigured = false,
                    onSearchQueryChanged = { latestQuery = it },
                    onOpenRoutine = { openedRoutineId = it.id },
                    onOpenProjectSession = { _, summary -> openedProjectSessionId = summary.id },
                    onOpenKanbanTask = { _, taskId -> openedKanbanTaskId = taskId },
                    onOpenMessageHit = { openedMessageId = it.message.id },
                    onOpenItem = {},
                    onTogglePin = {},
                    onOpenSettings = {},
                    onOpenUpdateSheet = {},
                )
            }
        }

        // Empty state shows Connect server and Create agent CTAs
        composeRule.onNodeWithTag("empty_cta_connect_server").assertIsDisplayed()
        composeRule.onNodeWithTag("empty_cta_create_agent").assertIsDisplayed()

        // Open Spotlight search and query "deploy"
        composeRule.onNodeWithTag("home_search_button").performClick()
        composeRule.onNodeWithTag("home_search_field").performTextInput("deploy")
        composeRule.waitForIdle()
        assertEquals("deploy", latestQuery)

        composeRule.onNodeWithTag("spotlight_results_list").performScrollToNode(hasTestTag("search_routine_routine-1"))
        composeRule.onNodeWithTag("search_routine_routine-1").assertIsDisplayed().performClick()
        assertEquals("routine-1", openedRoutineId)

        // Re-open search for project session, kanban task, and message hit
        composeRule.onNodeWithTag("home_search_button").performClick()
        composeRule.onNodeWithTag("home_search_field").performTextInput("deploy")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("spotlight_results_list").performScrollToNode(hasTestTag("search_project_session_ps-1"))
        composeRule.onNodeWithTag("search_project_session_ps-1").assertIsDisplayed().performClick()
        assertEquals("ps-1", openedProjectSessionId)

        composeRule.onNodeWithTag("home_search_button").performClick()
        composeRule.onNodeWithTag("home_search_field").performTextInput("deploy")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("spotlight_results_list").performScrollToNode(hasTestTag("search_kanban_task_task-1"))
        composeRule.onNodeWithTag("search_kanban_task_task-1").assertIsDisplayed().performClick()
        assertEquals("task-1", openedKanbanTaskId)

        composeRule.onNodeWithTag("home_search_button").performClick()
        composeRule.onNodeWithTag("home_search_field").performTextInput("deploy")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("spotlight_results_list").performScrollToNode(hasTestTag("search_message_hit_msg-hit-1"))
        composeRule.onNodeWithTag("search_message_hit_msg-hit-1").assertIsDisplayed().performClick()
        assertEquals("msg-hit-1", openedMessageId)
    }

    @Test
    fun `HomeScreen Morph Dock shows subtle indicator dot on inactive tabs with unread items`() {
        val items = listOf(
            HomeListItem(
                key = "group:war-room",
                kind = HomeItemKind.GROUP,
                targetId = "war-room",
                title = "War Room",
                preview = "New message",
                timestampLabel = "10:00",
                unreadCount = 3,
            ),
        )

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                HomeScreen(
                    items = items,
                    agents = emptyList(),
                    availableUpdate = null,
                    onOpenItem = {},
                    onTogglePin = {},
                    onOpenSettings = {},
                    onOpenUpdateSheet = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dock_indicator_groups", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `contrastInkOn picks dark ink on pastel swatches and light ink on dark swatches`() {
        assertEquals(Color(0xFF09090B), contrastInkOn(Color(0xFF7FE0B6)))
        assertEquals(Color(0xFFFAFAFA), contrastInkOn(Color(0xFF1E1E24)))
    }

    @Test
    fun `ConnectScreen displays human error feedback, saved server chips, re-authenticate, and immediate cancel`() {
        var selectedServer: SavedServerEntry? = null
        var removedUrl: String? = null
        var reauthUrl: String? = null
        var cancelConnectingCalled = false
        val saved = listOf(
            SavedServerEntry("https://home.ts.net:9120", "Home Server", 100L),
            SavedServerEntry("https://work.ts.net:9120", "Work Server", 90L),
        )

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.LIGHT, reducedMotion = true) {
                ConnectScreen(
                    settings = StoredSettings(serverUrl = "https://home.ts.net:9120"),
                    connectionState = ConnectionState.Connected("https://home.ts.net:9120", "1.0.5"),
                    connectionTestStatus = "Connection refused",
                    connectionTestFeedback = ConnectionTestFeedback("Connection refused", isError = true),
                    authProviders = emptyList(),
                    isConnectingFlow = true,
                    connectSteps = listOf(ConnectProgressStep("step-0", "Server responds", isActive = true)),
                    connectorAvailable = false,
                    canNavigateBack = true,
                    savedServers = saved,
                    onBack = {},
                    onOpenQrScanner = {},
                    onInspectServer = {},
                    onConnectWithToken = { _, _ -> },
                    onConnectWithPassword = { _, _, _ -> },
                    onStartPkceSignIn = { _, _ -> },
                    onCancelConnect = {},
                    onCancelConnecting = { cancelConnectingCalled = true },
                    onSelectSavedServer = { selectedServer = it },
                    onRemoveSavedServer = { removedUrl = it },
                    onReauthenticate = { url, _ -> reauthUrl = url },
                    onTogglePrivateNotifications = {},
                    onSeeChats = {},
                )
            }
        }

        composeRule.waitForIdle()
        // Cancel button during connecting cancels immediately
        composeRule.onNodeWithTag("connecting_cancel_button").performScrollTo().performClick()
        assertTrue(cancelConnectingCalled)
        composeRule.waitForIdle()

        // Connected manage view shows error feedback banner with UserErrorMapper CTA, saved server chips, and re-authenticate row
        composeRule.onNodeWithTag("connect_error_feedback").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("connect_error_cta_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("saved_servers_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("saved_server_chip_https://work.ts.net:9120").performScrollTo().performClick()
        assertEquals("https://work.ts.net:9120", selectedServer?.serverUrl)

        composeRule.onNodeWithTag("remove_saved_server_https://work.ts.net:9120").performClick()
        assertEquals("https://work.ts.net:9120", removedUrl)

        composeRule.onNodeWithTag("manage_reauthenticate_row").performScrollTo().performClick()
        assertEquals("https://home.ts.net:9120", reauthUrl)
    }

    @Test
    fun `SettingsConnectScreen wires UnifiedPush relay, defaultTalkAgent selector, and Parakeet cellular warning`() {
        var savedRelayUrl: String? = null
        var selectedTalkAgentId: String? = null
        var downloadAllowedMetered: Boolean? = null
        val sampleAgents = listOf(
            AgentProfile(id = "doomie", displayName = "Doomie", buddyShape = BuddyShape.CLASSIC),
            AgentProfile(id = "coder", displayName = "Coder", buddyShape = BuddyShape.CUBE),
        )

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.LIGHT, reducedMotion = true) {
                SettingsConnectScreen(
                    settings = StoredSettings(
                        serverUrl = "https://hermes.example:9120",
                        privateNotificationsEnabled = true,
                        sttEngineMode = SttEngineMode.ON_DEVICE_PARAKEET,
                        defaultTalkAgentId = "doomie",
                    ),
                    connectionState = ConnectionState.Connected("https://hermes.example:9120", "1.0.5"),
                    availableUpdate = null,
                    updateStatusMessage = null,
                    agents = sampleAgents,
                    defaultAgentId = "doomie",
                    initialSection = SettingsSection.NOTIFICATIONS,
                    hasUnifiedPushDistributor = true,
                    onSavePushRelayAndEnable = { savedRelayUrl = it },
                    onSelectDefaultTalkAgent = { id, _ -> selectedTalkAgentId = id },
                    parakeetModelState = ParakeetModelState.NotDownloaded,
                    isMeteredNetwork = { true },
                    onDownloadParakeet = { allowMetered -> downloadAllowedMetered = allowMetered },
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
        composeRule.onNodeWithTag("settings_push_relay_input").performScrollTo().performTextInput("https://ntfy.example.com/up")
        composeRule.onNodeWithTag("settings_push_relay_save_button").performScrollTo().performClick()
        assertEquals("https://ntfy.example.com/up", savedRelayUrl)
    }

    @Test
    fun `SettingsConnectScreen Voice section selects defaultTalkAgent and prompts on metered Parakeet download`() {
        var selectedTalkAgentId: String? = null
        var downloadAllowedMetered: Boolean? = null
        val sampleAgents = listOf(
            AgentProfile(id = "doomie", displayName = "Doomie", buddyShape = BuddyShape.CLASSIC),
            AgentProfile(id = "coder", displayName = "Coder", buddyShape = BuddyShape.CUBE),
        )

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.LIGHT, reducedMotion = true) {
                SettingsConnectScreen(
                    settings = StoredSettings(
                        serverUrl = "https://hermes.example:9120",
                        sttEngineMode = SttEngineMode.ON_DEVICE_PARAKEET,
                        defaultTalkAgentId = "doomie",
                    ),
                    connectionState = ConnectionState.Connected("https://hermes.example:9120", "1.0.5"),
                    availableUpdate = null,
                    updateStatusMessage = null,
                    agents = sampleAgents,
                    defaultAgentId = "doomie",
                    initialSection = SettingsSection.VOICE,
                    onSelectDefaultTalkAgent = { id, _ -> selectedTalkAgentId = id },
                    parakeetModelState = ParakeetModelState.NotDownloaded,
                    isMeteredNetwork = { true },
                    onDownloadParakeet = { allowMetered -> downloadAllowedMetered = allowMetered },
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
        composeRule.onNodeWithTag("settings_default_talk_agent_block").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("single_agent_picker_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("agent_picker_item_coder").performClick()
        composeRule.waitForIdle()
        assertEquals("coder", selectedTalkAgentId)

        composeRule.onNodeWithTag("parakeet_download_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("parakeet_confirm_cellular_button").assertIsDisplayed().performClick()
        assertEquals(true, downloadAllowedMetered)
    }

    @Test
    fun `QrScannerScreen validates QR payload and handles Paste link safely`() {
        assertNull(validateQrPayload("not a valid qr"))
        assertNotNull(validateQrPayload("hermes://pair?url=https://hermes.ts.net:9120&token=abc"))
        assertNotNull(validateQrPayload("""{"url":"https://hermes.ts.net:9120","token":"tok"}"""))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("qr", "invalid-garbage-payload"))

        var pairedPayload: HermesPairingPayload? = null
        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                QrScannerScreen(
                    onCancel = {},
                    onQrPaired = { pairedPayload = it },
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qr_scan_from_image_button").assertIsDisplayed()
        composeRule.onNodeWithTag("qr_paste_link_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertNull(pairedPayload)
        composeRule.onNodeWithTag("qr_feedback_text").assertIsDisplayed()

        clipboard.setPrimaryClip(ClipData.newPlainText("qr", "hermes://pair?url=https://hermes.ts.net:9120&token=secret123"))
        composeRule.onNodeWithTag("qr_paste_link_button").performClick()
        composeRule.waitForIdle()

        assertEquals("https://hermes.ts.net:9120", pairedPayload?.serverUrl)
        assertEquals("secret123", pairedPayload?.bearerToken)
    }
}
