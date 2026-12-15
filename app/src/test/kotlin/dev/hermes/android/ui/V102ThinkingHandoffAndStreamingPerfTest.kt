package dev.hermes.android.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.ToolStep
import dev.hermes.android.data.HermesRepository
import dev.hermes.android.data.IncrementalMarkdownParser
import dev.hermes.android.data.LiveStreamSnapshot
import dev.hermes.android.data.MarkdownBlock
import dev.hermes.android.data.MarkdownParser
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.chat.InlineAttachmentMarkers
import dev.hermes.android.ui.chat.extractActiveMentionQuery
import dev.hermes.android.ui.chat.findActiveKanbanSlashTriggerStart
import dev.hermes.android.ui.chat.resolveAgentStreamingUiState
import dev.hermes.android.ui.components.MentionHighlightTransformation
import dev.hermes.android.ui.theme.MidnightMintTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class V102ThinkingHandoffAndStreamingPerfTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun resolveAgentStreamingUiState_transitionsCleanlyAcrossLiveNonLiveAndToolTurns() {
        // 1. Live mode before first token -> 3-dot Thinking active, body hidden
        val liveThinking = resolveAgentStreamingUiState(
            isStreaming = true,
            text = "",
            thinkingText = null,
            toolSteps = emptyList(),
            streamRepliesLive = true,
        )
        assertTrue(liveThinking.showInlineThinking)
        assertFalse(liveThinking.shouldRevealReply)
        assertEquals(BuddyMood.THINKING, liveThinking.effectiveAvatarMood)

        // 2. Live mode with whitespace-only opening delta -> still Thinking (no blank stall)
        val liveWhitespace = resolveAgentStreamingUiState(
            isStreaming = true,
            text = "  \n ",
            thinkingText = null,
            toolSteps = emptyList(),
            streamRepliesLive = true,
        )
        assertTrue(liveWhitespace.showInlineThinking)
        assertFalse(liveWhitespace.shouldRevealReply)

        // 3. Live mode first visible delta -> 3-dot Thinking OFF immediately, text revealed, SPEAKING
        val liveSpeaking = resolveAgentStreamingUiState(
            isStreaming = true,
            text = "Here is the answer",
            thinkingText = null,
            toolSteps = emptyList(),
            streamRepliesLive = true,
        )
        assertFalse(liveSpeaking.showInlineThinking)
        assertTrue(liveSpeaking.shouldRevealReply)
        assertEquals(BuddyMood.SPEAKING, liveSpeaking.effectiveAvatarMood)

        // 4. Tool-call running -> activity row active (Using tool), USING_TOOL
        val toolRunning = resolveAgentStreamingUiState(
            isStreaming = true,
            text = "",
            thinkingText = null,
            toolSteps = listOf(ToolStep(id = "t1", name = "grep", isRunning = true)),
            streamRepliesLive = true,
        )
        assertFalse(toolRunning.showInlineThinking)
        assertTrue(toolRunning.showActivityRow)
        assertTrue(toolRunning.isActivityRowActive)
        assertEquals(BuddyMood.USING_TOOL, toolRunning.effectiveAvatarMood)

        // 5. Tool completed and text deltas start arriving -> activity row SETTLES (no 3-dot wave lingering!)
        val toolDoneThenText = resolveAgentStreamingUiState(
            isStreaming = true,
            text = "Found 3 matches.",
            thinkingText = "Checking codebase",
            toolSteps = listOf(ToolStep(id = "t1", name = "grep", isRunning = false, durationSeconds = 0.2)),
            streamRepliesLive = true,
        )
        assertFalse(toolDoneThenText.showInlineThinking)
        assertTrue(toolDoneThenText.showActivityRow)
        assertFalse("Activity row must settle out of 3-dot wave once tools finish and text streams", toolDoneThenText.isActivityRowActive)
        assertTrue(toolDoneThenText.shouldRevealReply)
        assertEquals(BuddyMood.SPEAKING, toolDoneThenText.effectiveAvatarMood)

        // 6. Non-live mode (streamRepliesLive = false) while streaming -> hides partial draft, shows Thinking
        val nonLiveStreaming = resolveAgentStreamingUiState(
            isStreaming = true,
            text = "Partial token draft",
            thinkingText = null,
            toolSteps = emptyList(),
            streamRepliesLive = false,
        )
        assertTrue(nonLiveStreaming.showInlineThinking)
        assertTrue(nonLiveStreaming.hideStreamingDraft)
        assertFalse(nonLiveStreaming.shouldRevealReply)

        // 7. Non-live mode turn complete -> Thinking OFF, full reply revealed, IDLE
        val nonLiveDone = resolveAgentStreamingUiState(
            isStreaming = false,
            text = "Complete final answer.",
            thinkingText = null,
            toolSteps = emptyList(),
            streamRepliesLive = false,
        )
        assertFalse(nonLiveDone.showInlineThinking)
        assertFalse(nonLiveDone.hideStreamingDraft)
        assertTrue(nonLiveDone.shouldRevealReply)
        assertEquals(BuddyMood.IDLE, nonLiveDone.effectiveAvatarMood)
    }

    @Test
    fun isolatedLiveStreamsFlow_transitionsThinkingToTextWithoutMutatingSessionState() {
        val liveStreams = MutableStateFlow<Map<String, LiveStreamSnapshot>>(
            mapOf(
                "s-live-1" to LiveStreamSnapshot(
                    sessionId = "s-live-1",
                    messageId = "live-1",
                    text = "",
                    isThinking = true,
                    mood = BuddyMood.THINKING,
                ),
            ),
        )
        val session = ChatSession(
            id = "s-live-1",
            targetId = "doomie",
            kind = HomeItemKind.AGENT,
            title = "Doomie",
            agentProfileId = "doomie",
            isStreaming = true,
            activeMood = BuddyMood.THINKING,
            messages = listOf(
                ChatMessage(
                    id = "u-1",
                    author = MessageAuthor.USER,
                    text = "Explain caching",
                    timestampLabel = "10:00",
                ),
                ChatMessage(
                    id = "live-1",
                    author = MessageAuthor.AGENT,
                    senderName = "Doomie",
                    text = "",
                    isStreaming = true,
                    timestampLabel = "10:00",
                ),
            ),
        )

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = session,
                    streamRepliesLive = true,
                    liveStreams = liveStreams,
                    onBack = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                )
            }
        }
        composeRule.waitForIdle()

        // Initially showing 3-dot Thinking…
        composeRule.onAllNodesWithText("Thinking", substring = true)[0].assertIsDisplayed()

        // Emit first coalesced text delta purely through isolated liveStreams flow (session object unchanged!)
        liveStreams.value = mapOf(
            "s-live-1" to LiveStreamSnapshot(
                sessionId = "s-live-1",
                messageId = "live-1",
                text = "Caching stores parsed blocks so completed paragraphs skip work.",
                isThinking = false,
                mood = BuddyMood.SPEAKING,
            ),
        )
        composeRule.waitForIdle()

        // Response text renders immediately via isolated leaf collector
        composeRule.onNodeWithText("Caching stores parsed blocks", substring = true).assertIsDisplayed()
    }

    @Test
    fun mergeServerMessagesWithLocal_dropsZombieStreamingPlaceholderWhenServerIsNotRunning() {
        val local = listOf(
            ChatMessage(id = "u-1", author = MessageAuthor.USER, text = "Hi Doomie"),
            ChatMessage(id = "live-99", author = MessageAuthor.AGENT, text = "", isStreaming = true),
        )
        val server = listOf(
            ChatMessage(id = "srv-u-1", author = MessageAuthor.USER, text = "Hi Doomie", seq = 1L),
            ChatMessage(id = "srv-a-1", author = MessageAuthor.AGENT, text = "Hey Daniel!", seq = 2L),
        )

        val mergedSettled = HermesRepository.mergeServerMessagesWithLocal(
            local = local,
            server = server,
            serverIsRunning = false,
        )
        assertTrue(
            "When server reports running=false, zombie isStreaming placeholders must be dropped",
            mergedSettled.none { it.isStreaming },
        )
        assertEquals("Hey Daniel!", mergedSettled.last().text)

        // Contrast: when serverIsRunning=true, active streaming message is preserved
        val mergedRunning = HermesRepository.mergeServerMessagesWithLocal(
            local = local,
            server = server.take(1),
            serverIsRunning = true,
        )
        assertTrue(mergedRunning.any { it.id == "live-99" && it.isStreaming })
    }

    @Test
    fun incrementalMarkdownParser_memoizesCompletedBlocksAndRespectsOpenCodeFences() {
        val parser = IncrementalMarkdownParser()

        val p1 = "# Architecture\n\nFirst completed paragraph with `code`.\n\n"
        val (stable1, tail1) = parser.parse(p1 + "Second paragraph star")
        assertEquals(2, stable1.blocks.size)
        assertTrue(stable1.blocks[0] is MarkdownBlock.Heading)
        assertTrue(stable1.blocks[1] is MarkdownBlock.Paragraph)
        assertEquals(1, tail1.blocks.size)
        val parsesAfterFirstStable = parser.stableParseCount

        // Growing the active tail paragraph must reuse the EXACT same ImmutableMarkdownBlocks reference!
        val (stable2, tail2) = parser.parse(p1 + "Second paragraph streaming more words right now")
        assertSame(
            "Completed prefix blocks must keep identical object identity while tail streams",
            stable1,
            stable2,
        )
        assertEquals(
            "Completed prefix must NOT be re-parsed while tail grows",
            parsesAfterFirstStable,
            parser.stableParseCount,
        )
        assertEquals(1, tail2.blocks.size)

        // Open fenced code block with blank lines inside MUST NOT split inside the fence
        val withOpenFence = p1 + "```kotlin\nfun a() {}\n\nfun b() {}\n"
        val (stableFence, tailFence) = parser.parse(withOpenFence)
        assertSame(stable1, stableFence)
        assertEquals(1, tailFence.blocks.size)
        assertTrue(tailFence.blocks[0] is MarkdownBlock.CodeBlock)

        // Closing the fence + adding a blank line and new paragraph appends ONLY the closed code block
        val withClosedFence = "$withOpenFence```\n\nClosing summary."
        val (stableClosed, tailClosed) = parser.parse(withClosedFence)
        assertEquals(3, stableClosed.blocks.size)
        assertTrue(stableClosed.blocks[2] is MarkdownBlock.CodeBlock)
        assertEquals(1, tailClosed.blocks.size)
        assertEquals(
            MarkdownParser.parse(withClosedFence),
            stableClosed.blocks + tailClosed.blocks,
        )
    }

    @Test
    fun composerTriggerHelpersAndVisualTransformation_fastPathAndCachePlainText() {
        // Plain typing with no '@', '/', or '⟦' returns immediately
        assertNull(extractActiveMentionQuery("Hello Daniel how is the build going", 35))
        assertNull(findActiveKanbanSlashTriggerStart("Hello Daniel how is the build going", 35))
        assertTrue(InlineAttachmentMarkers.findTokens("Hello Daniel how is the build going").isEmpty())

        // Active triggers still parse accurately
        assertEquals("cod", extractActiveMentionQuery("Hey @cod", 8))
        assertEquals(4, findActiveKanbanSlashTriggerStart("Try /kan", 8))

        // MentionHighlightTransformation caches repeated filter calls on unchanged mention text
        val transformation = MentionHighlightTransformation(
            mentionAccents = mapOf("doomie" to Color(0xFF60A5FA)),
            defaultAccent = Color(0xFF60A5FA),
            isDark = true,
        )
        val mentionInput = AnnotatedString("Ping @doomie about v1.0.2")
        val first = transformation.filter(mentionInput)
        val second = transformation.filter(mentionInput)
        assertSame("Expected cached TransformedText for identical mention input", first, second)
    }

    @Test
    fun typingInComposer_andSendingMessage_worksSmoothlyWithIsolatedDraftState() {
        val sentMessages = mutableListOf<String>()
        var sessionState by mutableStateOf(
            ChatSession(
                id = "s-smooth-send",
                targetId = "doomie",
                kind = HomeItemKind.AGENT,
                title = "Doomie",
                agentProfileId = "doomie",
                messages = listOf(
                    ChatMessage(
                        id = "m-prev",
                        author = MessageAuthor.AGENT,
                        senderName = "Doomie",
                        text = "Ready when you are.",
                        timestampLabel = "10:00",
                    ),
                ),
            ),
        )

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = false) {
                ChatScreen(
                    session = sessionState,
                    onBack = {},
                    onSendMessage = { text, _ ->
                        sentMessages += text
                        sessionState = sessionState.copy(
                            isStreaming = true,
                            activeMood = BuddyMood.THINKING,
                            messages = sessionState.messages + ChatMessage(
                                id = "u-new-${sentMessages.size}",
                                author = MessageAuthor.USER,
                                text = text,
                                timestampLabel = "10:01",
                            ),
                        )
                    },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chat_composer_input").performTextInput("Smooth send test!")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("send_button").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("Smooth send test!"), sentMessages)
        composeRule.onNodeWithText("Smooth send test!").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_message_u-new-1").assertIsDisplayed()
    }
}
