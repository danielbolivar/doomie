package dev.hermes.android.ui

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import dev.hermes.android.R
import dev.hermes.android.core.database.CachedWorkspaceSnapshot
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.ApprovalRequest
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.GroupRoom
import dev.hermes.android.core.model.HermesRoutine
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.PinnedEntry
import dev.hermes.android.core.model.RoutineStatus
import dev.hermes.android.data.PreferencesStore
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.theme.MidnightMintTheme
import dev.hermes.android.widget.DoomieAgentDockWidget
import dev.hermes.android.widget.DoomieDeepLinks
import dev.hermes.android.widget.DoomieInboxWidget
import dev.hermes.android.widget.DoomieQuickTalkWidget
import dev.hermes.android.widget.DoomieRoutinesWidget
import dev.hermes.android.widget.DoomieWidgetBuddyRenderer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class V067StreamingAndWidgetsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `ChatScreen in normal chat mode hides partial streaming words and reveals reply once finished`() {
        val partialReply = "Half-written streaming sentence"
        val finalReply = "Complete calm chat response ready to read."

        var sessionState by mutableStateOf(
            ChatSession(
                id = "sess-normal",
                targetId = "chief",
                kind = HomeItemKind.AGENT,
                title = "Chief of Staff",
                agentProfileId = "chief",
                isStreaming = true,
                messages = listOf(
                    ChatMessage(
                        id = "m-user",
                        author = MessageAuthor.USER,
                        text = "Give me the launch summary",
                        timestampLabel = "10:00",
                    ),
                    ChatMessage(
                        id = "m-agent",
                        author = MessageAuthor.AGENT,
                        senderName = "Chief of Staff",
                        text = partialReply,
                        isStreaming = true,
                        timestampLabel = "10:00",
                    ),
                ),
            ),
        )

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = sessionState,
                    streamRepliesLive = false,
                    onBack = {},
                    onNewSession = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                    onRespondClarify = { _, _ -> },
                )
            }
        }
        composeRule.waitForIdle()

        // While streaming with streamRepliesLive = false, partial text is hidden and Thinking indicator is shown
        composeRule.onNodeWithText(partialReply, substring = true).assertDoesNotExist()
        composeRule.onAllNodesWithText("Thinking", substring = true)[0].assertIsDisplayed()

        // Once the turn finishes (isStreaming = false), the complete message renders immediately
        composeRule.runOnUiThread {
            sessionState = sessionState.copy(
                isStreaming = false,
                messages = listOf(
                    sessionState.messages.first(),
                    sessionState.messages.last().copy(
                        text = finalReply,
                        isStreaming = false,
                    ),
                ),
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(finalReply, substring = true).assertIsDisplayed()
    }

    @Test
    fun `ChatScreen with streamRepliesLive enabled shows live tokens while streaming`() {
        val liveChunk = "Streaming live word by word"
        val session = ChatSession(
            id = "sess-live",
            targetId = "chief",
            kind = HomeItemKind.AGENT,
            title = "Chief of Staff",
            agentProfileId = "chief",
            isStreaming = true,
            messages = listOf(
                ChatMessage(
                    id = "m-agent",
                    author = MessageAuthor.AGENT,
                    senderName = "Chief of Staff",
                    text = liveChunk,
                    isStreaming = true,
                ),
            ),
        )

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = session,
                    streamRepliesLive = true,
                    onBack = {},
                    onNewSession = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                    onRespondClarify = { _, _ -> },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(liveChunk, substring = true).assertIsDisplayed()
    }

    @Test
    fun `PreferencesStore defaults streamRepliesLive to false and persists toggle`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = PreferencesStore(context)
        assertFalse("Normal chat (non-streaming) should be the default", store.settingsFlow.first().streamRepliesLive)
        store.setStreamRepliesLive(true)
        assertTrue(store.settingsFlow.first().streamRepliesLive)
        store.setStreamRepliesLive(false)
        assertFalse(store.settingsFlow.first().streamRepliesLive)
    }

    @Test
    fun `All 4 new widgets load prioritized workspace state and Buddy renderer creates crisp bitmaps`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = PreferencesStore(context)
        prefs.setDefaultTalkAgent("chief", "Chief of Staff")

        val chiefKey = PinnedEntry.keyFor(HomeItemKind.AGENT, "chief")
        val coderKey = PinnedEntry.keyFor(HomeItemKind.AGENT, "coder")
        val opsKey = PinnedEntry.keyFor(HomeItemKind.AGENT, "ops")
        val groupKey = PinnedEntry.keyFor(HomeItemKind.GROUP, "g-core")

        val snapshot = CachedWorkspaceSnapshot(
            agents = listOf(
                AgentProfile(
                    id = "chief",
                    displayName = "Chief of Staff",
                    accentHex = 0xFF60A5FA,
                    buddyShape = BuddyShape.CLASSIC,
                    unreadCount = 2,
                    lastPreview = "**Launch plan** is ready",
                ),
                AgentProfile(
                    id = "coder",
                    displayName = "Coder",
                    accentHex = 0xFF34D399,
                    buddyShape = BuddyShape.HEX,
                    hasPendingApproval = true,
                    unreadCount = 0,
                    lastPreview = "Waiting for command approval",
                ),
                AgentProfile(
                    id = "ops",
                    displayName = "Ops",
                    accentHex = 0xFFF59E0B,
                    buddyShape = BuddyShape.CUBE,
                    unreadCount = 0,
                    lastPreview = "All healthy",
                ),
            ),
            groups = listOf(
                GroupRoom(
                    id = "g-core",
                    name = "Core Team",
                    memberIds = listOf("chief", "coder"),
                    unreadCount = 1,
                    lastPreview = "Ready to ship",
                ),
            ),
            projects = emptyList(),
            sessions = mapOf(
                chiefKey to ChatSession(
                    id = "s-chief",
                    targetId = "chief",
                    kind = HomeItemKind.AGENT,
                    title = "Chief of Staff",
                    agentProfileId = "chief",
                    messages = listOf(
                        ChatMessage(
                            id = "c1",
                            author = MessageAuthor.AGENT,
                            text = "Launch checklist verified.",
                        ),
                        ChatMessage(
                            id = "c2",
                            author = MessageAuthor.USER,
                            text = "[ASYNC DELEGATION BATCH COMPLETE — deleg_99]\nInternal callback payload",
                        ),
                    ),
                ),
                coderKey to ChatSession(
                    id = "s-coder",
                    targetId = "coder",
                    kind = HomeItemKind.AGENT,
                    title = "Coder",
                    agentProfileId = "coder",
                    pendingApproval = ApprovalRequest(
                        requestId = "apr-1",
                        sessionId = "s-coder",
                        toolName = "terminal",
                        command = "./gradlew assembleRelease",
                        description = "Build release APK",
                    ),
                ),
                opsKey to ChatSession(
                    id = "s-ops",
                    targetId = "ops",
                    kind = HomeItemKind.AGENT,
                    title = "Ops",
                    agentProfileId = "ops",
                ),
                groupKey to ChatSession(
                    id = "s-group",
                    targetId = "g-core",
                    kind = HomeItemKind.GROUP,
                    title = "Core Team",
                ),
            ),
            pinnedKeys = setOf(opsKey),
            routines = listOf(
                HermesRoutine(
                    id = "r-paused",
                    name = "Weekly Archive",
                    scheduleDisplay = "Sun 09:00",
                    status = RoutineStatus.PAUSED,
                ),
                HermesRoutine(
                    id = "r-running",
                    name = "Morning Brief",
                    scheduleDisplay = "Daily 08:00",
                    agentProfileId = "chief",
                    status = RoutineStatus.RUNNING,
                ),
                HermesRoutine(
                    id = "r-error",
                    name = "Nightly Backup",
                    scheduleDisplay = "Daily 02:00",
                    agentProfileId = "ops",
                    status = RoutineStatus.ERROR,
                ),
                HermesRoutine(
                    id = "r-active",
                    name = "PR Digest",
                    scheduleDisplay = "Weekdays 18:00",
                    nextRunLabel = "18:00",
                    status = RoutineStatus.ACTIVE,
                ),
            ),
        )

        // 1. Quick Talk Pill
        val quickTalk = DoomieQuickTalkWidget.loadState(context, prefs, snapshot)
        assertEquals("Chief of Staff", quickTalk.agentName)
        assertEquals(DoomieDeepLinks.ACTION_OPEN_CHAT, quickTalk.chatIntent.action)
        assertEquals(DoomieDeepLinks.ACTION_OPEN_VOICE, quickTalk.voiceIntent.action)

        // 2. Agent Dock (pinned first, max 4)
        val dock = DoomieAgentDockWidget.loadState(context, prefs, snapshot)
        assertEquals(4, dock.entries.size)
        assertEquals("Ops", dock.entries.first().label)
        assertTrue(dock.entries.any { it.label == "Coder" && it.hasPendingApproval })

        // 3. Inbox & Approvals (approvals first, synthetic internal events stripped, max 3)
        val inbox = DoomieInboxWidget.loadState(context, prefs, snapshot)
        assertEquals(3, inbox.rows.size)
        assertEquals("Coder", inbox.rows.first().title)
        assertTrue(inbox.rows.first().hasPendingApproval)
        assertEquals("./gradlew assembleRelease", inbox.rows.first().preview)
        val chiefRow = inbox.rows.first { it.title == "Chief of Staff" }
        assertEquals("Launch checklist verified.", chiefRow.preview)

        // 4. Routines Glance (Running > Error > Active > Paused, max 3)
        val routines = DoomieRoutinesWidget.loadState(context, prefs, snapshot)
        assertEquals(3, routines.entries.size)
        assertEquals("Morning Brief", routines.entries[0].name)
        assertEquals(context.getString(R.string.widget_routine_running), routines.entries[0].rightLabel)
        assertEquals("Nightly Backup", routines.entries[1].name)
        assertEquals("PR Digest", routines.entries[2].name)
        assertEquals(Intent.ACTION_MAIN, routines.openHomeIntent.action)

        // 5. Plush Buddy & Mic Bitmap renderers
        val buddyBmp = DoomieWidgetBuddyRenderer.renderBuddyBitmap(
            accentColor = 0xFF60A5FA.toInt(),
            visorColor = 0xFFF4EFE6.toInt(),
            shape = BuddyShape.HEX,
            sizePx = 120,
            statusDotColor = 0xFFF59E0B.toInt(),
        )
        assertEquals(120, buddyBmp.width)
        assertEquals(120, buddyBmp.height)
        val micBmp = DoomieWidgetBuddyRenderer.renderMicGlyphBitmap(
            iconColor = 0xFFFFFFFF.toInt(),
            sizePx = 64,
        )
        assertEquals(64, micBmp.width)
        assertEquals(64, micBmp.height)
    }

    @Test
    fun `All 5 widget XML providers declare valid appwidget-provider metadata`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val xmlIds = listOf(
            R.xml.doomie_talk_widget_info,
            R.xml.doomie_quick_talk_widget_info,
            R.xml.doomie_agent_dock_widget_info,
            R.xml.doomie_inbox_widget_info,
            R.xml.doomie_routines_widget_info,
        )
        xmlIds.forEach { resId ->
            var foundRoot = false
            context.resources.getXml(resId).use { parser ->
                while (parser.next() != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                    if (parser.eventType == org.xmlpull.v1.XmlPullParser.START_TAG && parser.name == "appwidget-provider") {
                        foundRoot = true
                        break
                    }
                }
            }
            assertTrue("Expected <appwidget-provider> root for xml resId=$resId", foundRoot)
        }
    }

    @Test
    fun `Stale initialDraft echo after sending does not resurrect message in composer`() {
        val sentMessages = mutableListOf<String>()
        var initialDraftState by mutableStateOf("")
        val session = ChatSession(
            id = "sess-echo",
            targetId = "chief",
            kind = HomeItemKind.AGENT,
            title = "Chief of Staff",
            agentProfileId = "chief",
        )

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = session,
                    initialDraft = initialDraftState,
                    onDraftChanged = {},
                    onBack = {},
                    onNewSession = {},
                    onSendMessage = { text, _ -> sentMessages += text },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                    onRespondClarify = { _, _ -> },
                )
            }
        }
        composeRule.waitForIdle()

        // Type message and send immediately
        composeRule.onNodeWithTag("chat_composer_input").performTextInput("Cual es mi nombre?")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("send_button").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("Cual es mi nombre?"), sentMessages)

        // Simulate late DataStore emission echoing back the pre-send draft right after Send
        composeRule.runOnUiThread {
            initialDraftState = "Cual es mi nombre?"
        }
        composeRule.waitForIdle()

        // Composer must stay clean — stale echo must NOT resurrect the sent message
        composeRule.onNodeWithText("Cual es mi nombre?").assertDoesNotExist()
        // At the bottom of a short chat, the bottom edge fade stays hidden so timestamps are never dimmed
        composeRule.onNodeWithTag("chat_bottom_edge_fade").assertDoesNotExist()
    }
}
