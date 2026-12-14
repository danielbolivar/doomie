package dev.hermes.android.ui

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import dev.hermes.android.ui.theme.HermesMonoFamily
import androidx.test.core.app.ApplicationProvider
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.ChatAttachment
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.NotificationScope
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.data.HermesRepository
import dev.hermes.android.data.StoredSettings
import dev.hermes.android.notifications.ParsedPushNotification
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.chat.TokenBoxInput
import dev.hermes.android.ui.chat.computeInlinePillPlacements
import dev.hermes.android.ui.chat.computeNonOverlappingPillX
import dev.hermes.android.ui.components.MentionHighlightTransformation
import dev.hermes.android.ui.theme.MidnightMintTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class V100InlinePillsAndUserMentionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun pillPlacementSolver_preventsOverlapAndClampsWithinNarrowAndMultiLineBounds() {
        val pillW = 84f
        val pillH = 54f
        val minGap = 12f
        val narrowContainerW = 240f
        val containerH = 260f

        // 2 adjacent pills on line 0 + 1 pill on line 2 + 1 pill near right edge on line 1
        val inputs = listOf(
            TokenBoxInput(oneBasedIndex = 1, start = 0, end = 3, leftPx = 10f, topPx = 0f, rightPx = 80f, bottomPx = 56f),
            TokenBoxInput(oneBasedIndex = 2, start = 4, end = 7, leftPx = 40f, topPx = 0f, rightPx = 110f, bottomPx = 56f),
            TokenBoxInput(oneBasedIndex = 3, start = 15, end = 18, leftPx = 220f, topPx = 70f, rightPx = 250f, bottomPx = 126f),
            TokenBoxInput(
                oneBasedIndex = 4,
                start = 30,
                end = 33,
                leftPx = 210f,
                topPx = 140f,
                rightPx = 238f,
                bottomPx = 196f,
                wrapsAcrossLines = true,
                endLeftPx = 0f,
                endTopPx = 200f,
                endRightPx = 86f,
                endBottomPx = 256f,
            ),
        )

        val resolved = computeInlinePillPlacements(
            inputs = inputs,
            pillWidthPx = pillW,
            pillHeightPx = pillH,
            minGapPx = minGap,
            containerWidthPx = narrowContainerW,
            containerHeightPx = containerH,
        ).associateBy { it.oneBasedIndex }

        val p1 = resolved.getValue(1)
        val p2 = resolved.getValue(2)
        val p3 = resolved.getValue(3)
        val p4 = resolved.getValue(4)

        // Adjacent pills on line 0 must NOT overlap
        assertTrue("Pill 2 must sit at least pillW+minGap past Pill 1", p2.xPx >= p1.xPx + pillW + minGap - 0.1f)
        // Pill 3 near right margin must clamp cleanly inside container width
        assertTrue("Pill 3 must not overflow right edge", p3.xPx + pillW <= narrowContainerW + 0.1f)
        // Cross-line wrapped token 4 must anchor on end line (y ~ 200), not previous line
        assertTrue("Wrapped pill 4 must anchor on end line", p4.yPx >= 190f)
        // Every pill must stay strictly inside [0, containerWidthPx - pillW] x [0, containerHeightPx - pillH]
        resolved.values.forEach { p ->
            assertTrue("xPx >= 0 (${p.xPx})", p.xPx >= 0f)
            assertTrue("xPx + pillW <= W (${p.xPx + pillW})", p.xPx + pillW <= narrowContainerW + 0.1f)
            assertTrue("yPx >= 0 (${p.yPx})", p.yPx >= 0f)
            assertTrue("yPx + pillH <= H (${p.yPx + pillH})", p.yPx + pillH <= containerH + 0.1f)
        }

        // Narrow overflow pullback: 3 pills packed into 260px must still never exceed 260px
        val packed = computeNonOverlappingPillX(
            rawXs = listOf(120f, 150f, 180f),
            pillWidthPx = 80f,
            minGapPx = 8f,
            maxContainerWidthPx = 260f,
        )
        assertEquals(3, packed.size)
        packed.forEach { x ->
            assertTrue("Packed x=$x must stay within [0, 180]", x in 0f..180.1f)
        }
    }

    @Test
    fun visualTransformation_reservesMonospaceWidthForInlineAttachmentTokens() {
        val vt = MentionHighlightTransformation(
            mentionAccents = mapOf("user" to Color(0xFF60A5FA)),
            defaultAccent = Color(0xFF60A5FA),
            isDark = true,
        )
        val input = "Check ⟦1⟧ and @user"
        val transformed = vt.filter(AnnotatedString(input))
        assertEquals(input, transformed.text.text)

        val tokenSpan = transformed.text.spanStyles.firstOrNull {
            it.start == 6 && it.end == 9 && it.item.color == Color.Transparent
        }
        assertTrue("Token ⟦1⟧ must have transparent monospace reservation span", tokenSpan != null)
        assertEquals(HermesMonoFamily, tokenSpan?.item?.fontFamily)

        val userSpan = transformed.text.spanStyles.firstOrNull {
            it.start == input.indexOf("@user") && it.end == input.length
        }
        assertTrue("@user must be highlighted in MentionHighlightTransformation", userSpan != null)
    }

    @Test
    fun composer_typingMultiLineAroundTwoInlinePillsStaysStableAndWithinInputBounds() {
        val img1 = ChatAttachment(
            id = "att-stable-1",
            name = "one.png",
            mimeType = "image/png",
            sizeBytes = 1024L,
            isImage = true,
            previewUri = "file:///tmp/one.png",
        )
        val img2 = ChatAttachment(
            id = "att-stable-2",
            name = "two.png",
            mimeType = "image/png",
            sizeBytes = 1024L,
            isImage = true,
            previewUri = "file:///tmp/two.png",
        )
        val session = ChatSession(
            id = "sess-pills",
            kind = HomeItemKind.AGENT,
            targetId = "doomie",
            title = "Doomie",
            agentProfileId = "doomie",
            stagedAttachments = listOf(img1, img2),
        )

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.DARK) {
                ChatScreen(
                    session = session,
                    allAgents = listOf(AgentProfile(id = "doomie", displayName = "Doomie")),
                    initialDraft = "Look ⟦1⟧ ⟦2⟧ ",
                    onBack = {},
                    onNewSession = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("composer_inline_thumb_1").assertIsDisplayed()
        composeRule.onNodeWithTag("composer_inline_thumb_2").assertIsDisplayed()

        // Type several chunks including newlines and ensure pills stay rendered & bounded
        composeRule.onNodeWithTag("chat_composer_input").performTextInput("line one detail\nline two detail\nline three detail")
        composeRule.waitForIdle()

        val inputBounds = composeRule.onNodeWithTag("chat_composer_input").getUnclippedBoundsInRoot()
        val p1Bounds = composeRule.onNodeWithTag("composer_inline_thumb_1").getUnclippedBoundsInRoot()
        val p2Bounds = composeRule.onNodeWithTag("composer_inline_thumb_2").getUnclippedBoundsInRoot()

        assertTrue("Pill 1 must stay inside input left/right bounds", p1Bounds.left >= inputBounds.left && p1Bounds.right <= inputBounds.right)
        assertTrue("Pill 2 must stay inside input left/right bounds", p2Bounds.left >= inputBounds.left && p2Bounds.right <= inputBounds.right)
        assertTrue("Pill 2 must not overlap Pill 1", p2Bounds.left >= p1Bounds.right)
    }

    @Test
    fun chatMessage_highlightsUserMentionAndUnwrapsBackticks() {
        val msg = ChatMessage(
            id = "a-user-ping",
            author = MessageAuthor.AGENT,
            text = "Hey @user and `@user`, your build finished!",
            timestampLabel = "10:12",
        )
        val session = ChatSession(
            id = "sess-user-mention",
            kind = HomeItemKind.AGENT,
            targetId = "chief",
            title = "Chief of Staff",
            agentProfileId = "chief",
            messages = listOf(msg),
        )

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.DARK) {
                ChatScreen(
                    session = session,
                    allAgents = listOf(AgentProfile(id = "chief", displayName = "Chief of Staff")),
                    onBack = {},
                    onNewSession = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Hey @user and @user, your build finished!", substring = true).assertIsDisplayed()
        assertEquals(
            "Backticks around `@user` must be stripped",
            0,
            composeRule.onAllNodesWithText("`@user`", substring = true).fetchSemanticsNodes().size,
        )
    }

    @Test
    fun userMentionNotification_overridesMutedAgentScopeWhileRespectingGlobalToggle() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = HermesRepository(context)
        try {
            val mutedScoutSettings = StoredSettings(
                privateNotificationsEnabled = true,
                notificationScope = NotificationScope.CUSTOM,
                notifiedAgentIds = setOf("chief"),
            )
            val regularMsg = ParsedPushNotification(
                type = "reply",
                title = "Scout",
                body = "Background scan completed normally.",
                agentId = "scout",
            )
            val userPingMsg = ParsedPushNotification(
                type = "reply",
                title = "Scout",
                body = "Hey @user, urgent finding needs your review!",
                agentId = "scout",
            )

            assertFalse(
                "Muted agent's non-mention message must remain suppressed",
                repo.shouldDeliverNotification(mutedScoutSettings, regularMsg, defaultAgentId = "chief"),
            )
            assertTrue(
                "@user mention must trigger notification even when agent is muted",
                repo.shouldDeliverNotification(mutedScoutSettings, userPingMsg, defaultAgentId = "chief"),
            )

            val globalOffSettings = mutedScoutSettings.copy(privateNotificationsEnabled = false)
            assertFalse(
                "Global notifications OFF must still suppress @user pings",
                repo.shouldDeliverNotification(globalOffSettings, userPingMsg, defaultAgentId = "chief"),
            )
        } finally {
            repo.close()
        }
    }
}
