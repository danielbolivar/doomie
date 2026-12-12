package dev.hermes.android.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import dev.hermes.android.TestFixtures
import dev.hermes.android.core.model.ApprovalChoice
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.ui.chat.ApprovalCard
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.theme.MidnightMintTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ApprovalCardAndGroupChatTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `high risk approval shows only Yes this once and No, explains lock, and expands details`() {
        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = TestFixtures.highRiskApprovalSession(),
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

        composeRule.onNodeWithText("Yes, this once").assertExists()
        composeRule.onNodeWithText("No").assertExists()
        composeRule.onNodeWithText("This session").assertDoesNotExist()
        composeRule.onNodeWithText("Always").assertDoesNotExist()
        composeRule.onNodeWithText("High risk", substring = true).assertExists()

        composeRule.onNodeWithText("Details").assertExists()
        composeRule.onNodeWithTag("approval_details_toggle").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Hide").assertExists()
        composeRule.onNodeWithText("/var/tmp/hermes-build-cache").assertExists()
        composeRule.onNodeWithText("terminal").assertExists()
        composeRule.onNodeWithText("High: Recursive directory deletion cannot be undone").assertExists()
    }

    @Test
    fun `low risk approval exposes This session and Always and dispatches ApprovalChoice SESSION`() {
        var selectedChoice: ApprovalChoice? = null

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = TestFixtures.lowRiskApprovalSession(),
                    allAgents = TestFixtures.sampleAgents,
                    onBack = {},
                    onOpenVoice = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = { selectedChoice = it },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Yes, this once").assertExists()
        composeRule.onNodeWithText("No").assertExists()
        composeRule.onNodeWithText("This session").assertExists()
        composeRule.onNodeWithText("Always").assertExists()

        composeRule.onNodeWithText("This session").performClick()
        assertEquals(ApprovalChoice.SESSION, selectedChoice)
    }

    @Test
    fun `approval primary buttons stack vertically at fontScale 1_5`() {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 1.5f)) {
                MidnightMintTheme(reducedMotion = true) {
                    ApprovalCard(
                        approval = TestFixtures.highRiskApproval(),
                        agentName = "Coder",
                        onChoose = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val yesBounds = composeRule.onNodeWithText("Yes, this once").getUnclippedBoundsInRoot()
        val noBounds = composeRule.onNodeWithText("No").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected No button (${noBounds.top.value}dp) below Yes, this once (${yesBounds.bottom.value}dp)",
            noBounds.top.value >= yesBounds.bottom.value - 1f,
        )
    }

    @Test
    fun `group chat roster inserts mention, groups consecutive turns, and mention picker submits mentions`() {
        val baseGroup = TestFixtures.groupRoomSession()
        val groupedSession = baseGroup.copy(
            messages = listOf(
                ChatMessage(
                    id = "m-u",
                    author = MessageAuthor.USER,
                    senderId = "user",
                    senderName = "You",
                    text = "Check build and tests",
                    seq = 1L,
                ),
                ChatMessage(
                    id = "m-d1",
                    author = MessageAuthor.AGENT,
                    senderId = "doomie",
                    senderName = "Doomie",
                    senderAccentHex = 0xFF46DCA8,
                    text = "Checking unit tests.",
                    seq = 2L,
                ),
                ChatMessage(
                    id = "m-d2",
                    author = MessageAuthor.AGENT,
                    senderId = "doomie",
                    senderName = "Doomie",
                    senderAccentHex = 0xFF46DCA8,
                    text = "All unit tests pass.",
                    seq = 3L,
                ),
                ChatMessage(
                    id = "m-s1",
                    author = MessageAuthor.AGENT,
                    senderId = "spark",
                    senderName = "Spark",
                    senderAccentHex = 0xFF60A5FA,
                    text = "Lint is clean too.",
                    seq = 4L,
                ),
            ),
        )

        var sentText: String? = null
        var sentMentions: List<String>? = null

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = groupedSession,
                    allAgents = TestFixtures.sampleAgents,
                    onBack = {},
                    onOpenVoice = {},
                    onSendMessage = { text, mentions ->
                        sentText = text
                        sentMentions = mentions
                    },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("group_roster").assertExists()
        composeRule.onNode(hasText("Doomie") and hasAnyAncestor(hasTestTag("group_roster"))).assertExists()
        composeRule.onNode(hasText("Spark") and hasAnyAncestor(hasTestTag("group_roster"))).assertExists()
        composeRule.onNode(hasText("Coder") and hasAnyAncestor(hasTestTag("group_roster"))).assertExists()

        // 3 agent messages from 2 speaker turns (Doomie x2, Spark x1) -> 2 turn headers
        composeRule.onAllNodesWithTag("group_turn_header").assertCountEquals(2)

        // Tap Spark in roster -> inserts "@Spark " into composer
        composeRule.onNode(hasText("Spark") and hasAnyAncestor(hasTestTag("group_roster"))).performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasTestTag("chat_composer_input") and hasText("@Spark ", substring = true)).assertExists()

        // Typing "@" opens mention_picker; selecting "@coder" adds mention and submits mentions list
        composeRule.onNodeWithTag("chat_composer_input").performTextReplacement("@")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mention_picker").assertExists()

        composeRule.onNode(hasText("@coder") and hasAnyAncestor(hasTestTag("mention_picker"))).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("send_button").performClick()
        composeRule.waitForIdle()

        assertTrue(sentText?.contains("@Coder") == true)
        assertTrue(sentMentions?.contains("coder") == true)
    }

    @Test
    fun `reconciles deleted inserted mention and manually typed at-agentId on send`() {
        val baseGroup = TestFixtures.groupRoomSession()
        var sentMentions: List<String>? = null

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = baseGroup,
                    allAgents = TestFixtures.sampleAgents,
                    onBack = {},
                    onOpenVoice = {},
                    onSendMessage = { _, mentions -> sentMentions = mentions },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                )
            }
        }
        composeRule.waitForIdle()

        // Tap Spark in roster -> inserts "@Spark "
        composeRule.onNode(hasText("Spark") and hasAnyAncestor(hasTestTag("group_roster"))).performClick()
        composeRule.waitForIdle()

        // User deletes "@Spark " and manually types "@coder please check"
        composeRule.onNodeWithTag("chat_composer_input").performTextReplacement("Hey @coder please check")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("send_button").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("coder"), sentMentions)
    }

    @Test
    fun `clearing ClarifyCard customAnswer disables submit cleanly`() {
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
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Staging").performClick()
        composeRule.onNodeWithTag("clarify_submit_button").assertIsNotEnabled()

        composeRule.onNodeWithTag("clarify_custom_input_q-notes").performTextReplacement("Ship it")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clarify_submit_button").assertIsEnabled()

        composeRule.onNodeWithTag("clarify_custom_input_q-notes").performTextReplacement("")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clarify_submit_button").assertIsNotEnabled()
    }
}
