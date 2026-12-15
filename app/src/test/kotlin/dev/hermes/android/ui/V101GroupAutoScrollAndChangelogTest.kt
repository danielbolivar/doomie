package dev.hermes.android.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.GroupMemberStatus
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.core.updater.ReleaseChangelogEntry
import dev.hermes.android.ui.chat.ChatAutoScrollMode
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.chat.buildGroupAutoScrollSignature
import dev.hermes.android.ui.chat.computeChatAutoScrollDecision
import dev.hermes.android.ui.settings.ChangelogScreen
import dev.hermes.android.ui.settings.stripRedundantChangelogLead
import dev.hermes.android.ui.theme.MidnightMintTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class V101GroupAutoScrollAndChangelogTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun groupAutoScroll_userSendAlwaysScrollsImmediatelyEvenWhenScrolledUp() {
        val decision = computeChatAutoScrollDecision(
            totalListItems = 22,
            deltaItems = 2,
            wasEmpty = false,
            hasSavedScrollPosition = true,
            forceScroll = true,
            stickToBottom = false,
            userScrolledUp = true,
            isNearBottom = false,
            isUserScrollInProgress = false,
            isDictating = false,
            isGroupChat = true,
            tailChanged = true,
            isLiveStreamingGrowth = false,
        )
        assertEquals(ChatAutoScrollMode.INSTANT, decision.mode)
        assertEquals(0, decision.incrementUnreadBy)
    }

    @Test
    fun groupAutoScroll_agentStreamingAndRepliesFollowSmoothlyWhenAtOrNearBottom() {
        val replyDecision = computeChatAutoScrollDecision(
            totalListItems = 24,
            deltaItems = 1,
            wasEmpty = false,
            hasSavedScrollPosition = false,
            forceScroll = false,
            stickToBottom = true,
            userScrolledUp = false,
            isNearBottom = true,
            isUserScrollInProgress = false,
            isDictating = false,
            isGroupChat = true,
            tailChanged = true,
            isLiveStreamingGrowth = false,
        )
        assertEquals(ChatAutoScrollMode.SMOOTH, replyDecision.mode)
        assertEquals(0, replyDecision.incrementUnreadBy)

        // Group chorus starts thinking (same item count, chorus member signature changes)
        val chorusDecision = computeChatAutoScrollDecision(
            totalListItems = 24,
            deltaItems = 0,
            wasEmpty = false,
            hasSavedScrollPosition = false,
            forceScroll = false,
            stickToBottom = false,
            userScrolledUp = false,
            isNearBottom = true,
            isUserScrollInProgress = false,
            isDictating = false,
            isGroupChat = true,
            tailChanged = false,
            isLiveStreamingGrowth = false,
        )
        assertEquals(ChatAutoScrollMode.SMOOTH, chorusDecision.mode)
        assertEquals(0, chorusDecision.incrementUnreadBy)
    }

    @Test
    fun groupAutoScroll_neverInterruptsManualScrollUpOrActiveDrag() {
        val draggedDecision = computeChatAutoScrollDecision(
            totalListItems = 25,
            deltaItems = 1,
            wasEmpty = false,
            hasSavedScrollPosition = false,
            forceScroll = false,
            stickToBottom = true,
            userScrolledUp = false,
            isNearBottom = true,
            isUserScrollInProgress = true,
            isDictating = false,
            isGroupChat = true,
            tailChanged = true,
            isLiveStreamingGrowth = false,
        )
        assertEquals(ChatAutoScrollMode.NONE, draggedDecision.mode)
        assertEquals(1, draggedDecision.incrementUnreadBy)

        val scrolledUpDecision = computeChatAutoScrollDecision(
            totalListItems = 26,
            deltaItems = 2,
            wasEmpty = false,
            hasSavedScrollPosition = false,
            forceScroll = false,
            stickToBottom = false,
            userScrolledUp = true,
            isNearBottom = false,
            isUserScrollInProgress = false,
            isDictating = false,
            isGroupChat = true,
            tailChanged = true,
            isLiveStreamingGrowth = false,
        )
        assertEquals(ChatAutoScrollMode.NONE, scrolledUpDecision.mode)
        assertEquals(2, scrolledUpDecision.incrementUnreadBy)
    }

    @Test
    fun groupChorusSignature_tracksActiveMembersAndToolTransitions() {
        val idleSig = buildGroupAutoScrollSignature(
            showGroupLiveChorus = false,
            activeGroupMembers = emptyList(),
            activeToolLabel = null,
        )
        val thinkingSig = buildGroupAutoScrollSignature(
            showGroupLiveChorus = true,
            activeGroupMembers = listOf(
                GroupMemberStatus(agentId = "nova", displayName = "Nova", mood = BuddyMood.THINKING),
            ),
            activeToolLabel = null,
        )
        val toolSig = buildGroupAutoScrollSignature(
            showGroupLiveChorus = true,
            activeGroupMembers = listOf(
                GroupMemberStatus(agentId = "nova", displayName = "Nova", mood = BuddyMood.USING_TOOL),
            ),
            activeToolLabel = "web_search",
        )
        assertEquals("idle", idleSig)
        assertNotEquals(idleSig, thinkingSig)
        assertNotEquals(thinkingSig, toolSig)
    }

    @Test
    fun groupChatScreen_autoScrollsOnUserSendAndSubsequentAgentReply() {
        val members = listOf(
            GroupMemberStatus(agentId = "nova", displayName = "Nova", accentHex = 0xFF60A5FA, mood = BuddyMood.IDLE),
            GroupMemberStatus(agentId = "atlas", displayName = "Atlas", accentHex = 0xFFA78BFA, mood = BuddyMood.IDLE),
        )
        val agents = listOf(
            AgentProfile(id = "nova", displayName = "Nova", accentHex = 0xFF60A5FA),
            AgentProfile(id = "atlas", displayName = "Atlas", accentHex = 0xFFA78BFA),
        )
        val seedMessages = (1..24).map { i ->
            ChatMessage(
                id = "m-$i",
                author = if (i % 2 == 0) MessageAuthor.AGENT else MessageAuthor.USER,
                senderId = if (i % 2 == 0) "nova" else "",
                senderName = if (i % 2 == 0) "Nova" else "",
                text = "Group history message number $i with enough text to occupy multiple lines in the viewport.",
                timestampLabel = "10:${i.toString().padStart(2, '0')}",
                seq = i.toLong(),
            )
        }

        var sessionState by mutableStateOf(
            ChatSession(
                id = "grp-scroll",
                kind = HomeItemKind.GROUP,
                targetId = "grp-scroll",
                title = "Core Team",
                subtitle = "2 agents",
                groupId = "grp-scroll",
                groupMembers = members,
                messages = seedMessages,
                lastSeq = 24L,
            ),
        )

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.DARK, reducedMotion = true) {
                ChatScreen(
                    session = sessionState,
                    allAgents = agents,
                    onBack = {},
                    onSendMessage = { text, _ ->
                        val userMsg = ChatMessage(
                            id = "u-new",
                            author = MessageAuthor.USER,
                            text = text,
                            timestampLabel = "10:30",
                            seq = 0L,
                        )
                        sessionState = sessionState.copy(
                            messages = sessionState.messages + userMsg,
                            isStreaming = true,
                            activeMood = BuddyMood.THINKING,
                            groupMembers = members.map {
                                if (it.agentId == "nova") it.copy(mood = BuddyMood.THINKING) else it
                            },
                        )
                    },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                )
            }
        }
        composeRule.waitForIdle()

        // 1) User sends a message in the Group chat -> newly sent message + live chorus auto-scroll into view
        composeRule.onNodeWithTag("chat_composer_input").performTextInput("Hello group team!")
        composeRule.onNodeWithTag("send_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Hello group team!").assertIsDisplayed()
        composeRule.onNodeWithTag("streaming_thinking_indicator").assertIsDisplayed()

        // 2) Group agent posts a multi-line reply while still following bottom -> reply auto-scrolls into view
        val agentReply = ChatMessage(
            id = "a-reply-1",
            author = MessageAuthor.AGENT,
            senderId = "nova",
            senderName = "Nova",
            text = "On it! Here is the full group status update right at the bottom.",
            timestampLabel = "10:31",
            seq = 25L,
        )
        sessionState = sessionState.copy(
            messages = sessionState.messages + agentReply,
            isStreaming = false,
            activeMood = BuddyMood.IDLE,
            groupMembers = members,
            lastSeq = 25L,
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithText("On it! Here is the full group status update right at the bottom.")
            .assertIsDisplayed()
    }

    @Test
    fun changelog_stripsBoilerplateAndNeverRendersBlankNotes() {
        val rawEmptyLikeBody = """
            ## What's new in v1.0.0

            Doomie v1.0.0

            **Full Changelog**: https://github.com/danielbolivar/doomie/compare/v1.0.0-preview.6...v1.0.0
        """.trimIndent()

        assertEquals("", stripRedundantChangelogLead(rawEmptyLikeBody, "v1.0.0"))

        val entries = listOf(
            ReleaseChangelogEntry(
                tagName = "v1.0.0",
                title = "Doomie v1.0.0",
                publishedAtIso = "2026-12-15T01:00:00Z",
                bodyMarkdown = rawEmptyLikeBody,
                htmlUrl = "https://github.com/danielbolivar/doomie/releases/tag/v1.0.0",
                isPreview = false,
            ),
        )
        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.DARK, reducedMotion = true) {
                ChangelogScreen(
                    entries = entries,
                    isLoading = false,
                    errorMessage = null,
                    availableUpdate = null,
                    onBack = {},
                    onRefresh = {},
                    onCheckUpdates = {},
                    onOpenUpdateSheet = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("v1.0.0").assertIsDisplayed()
        composeRule.onNodeWithText("Stability improvements and bug fixes.").assertIsDisplayed()
    }
}
