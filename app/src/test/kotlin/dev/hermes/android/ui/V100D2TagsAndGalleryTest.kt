package dev.hermes.android.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.ChatAttachment
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.chat.buildCleanGalleryCaption
import dev.hermes.android.ui.chat.collectSessionGalleryItems
import dev.hermes.android.ui.theme.MidnightMintTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class V100D2TagsAndGalleryTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun d2SystemTags_renderCleanEditorialEyebrowsInDarkAndLightTinta() {
        val urgentMsg = ChatMessage(
            id = "a-urgent-1",
            author = MessageAuthor.AGENT,
            text = "[URGENT][Career] Recruiter replied with **final-round slots**.",
            timestampLabel = "07:58",
        )
        val cronMsg = ChatMessage(
            id = "u-cron-1",
            author = MessageAuthor.USER,
            text = "[Cronjob \"Morning Executive Brief\" output]\n**Top 3 priorities**\n- Approve PR #854",
            timestampLabel = "08:00",
        )
        val bgMsg = ChatMessage(
            id = "u-bg-1",
            author = MessageAuthor.USER,
            text = "[IMPORTANT: 2 background processes completed (14s ago).\nlintDebug exit 0",
            timestampLabel = "08:02",
        )
        val session = ChatSession(
            id = "sess-d2",
            kind = HomeItemKind.AGENT,
            targetId = "chief",
            title = "Chief of Staff",
            agentProfileId = "chief",
            messages = listOf(urgentMsg, cronMsg, bgMsg),
        )

        var themeMode by mutableStateOf(ThemeMode.DARK)
        composeRule.setContent {
            MidnightMintTheme(themeMode = themeMode) {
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

        // Background process synthetic event (at bottom of list) shows count + duration
        composeRule.onNodeWithTag("synthetic_event_row_u-bg-1").assertExists()
        composeRule.onNodeWithText("2 completed", substring = true).assertIsDisplayed()

        // Cron brief D2 eyebrow rendered cleanly without raw [Cronjob ...] wrapper
        composeRule.onNodeWithTag("chat_message_list").performScrollToIndex(1)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ROUTINE · MORNING EXECUTIVE BRIEF").assertIsDisplayed()
        composeRule.onNodeWithText("Approve PR #854", substring = true).assertIsDisplayed()

        // Urgent + Career D2 eyebrow rendered cleanly without literal brackets
        composeRule.onNodeWithTag("chat_message_list").performScrollToIndex(0)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("URGENT").assertIsDisplayed()
        composeRule.onNodeWithText("CAREER").assertIsDisplayed()
        composeRule.onNodeWithText("Recruiter replied with final-round slots.", substring = true).assertIsDisplayed()
        assertEquals(
            0,
            composeRule.onAllNodesWithText("[URGENT][Career]", substring = true).fetchSemanticsNodes().size,
        )

        // Light Tinta parity check
        composeRule.runOnIdle { themeMode = ThemeMode.LIGHT }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("URGENT").assertIsDisplayed()
    }

    @Test
    fun collectSessionGalleryItems_mapsAccompanyingCaptionsSendersAndDeduplicates() {
        val att1 = ChatAttachment(
            id = "img-1",
            name = "first.png",
            mimeType = "image/png",
            sizeBytes = 1024L,
            isImage = true,
            previewUri = "file:///tmp/first.png",
        )
        val att2 = ChatAttachment(
            id = "img-2",
            name = "second.png",
            mimeType = "image/png",
            sizeBytes = 1024L,
            isImage = true,
            previewUri = "file:///tmp/second.png",
        )
        val messages = listOf(
            ChatMessage(
                id = "m-1",
                author = MessageAuthor.USER,
                text = "Look at **this screen** ⟦1⟧ please",
                attachments = listOf(att1),
                timestampLabel = "08:12",
            ),
            ChatMessage(
                id = "m-2",
                author = MessageAuthor.AGENT,
                senderName = "Chief of Staff",
                text = "[URGENT][Ops] Verified on POCO F7 Ultra ![shot](https://example.com/chart.png)",
                attachments = listOf(att2),
                timestampLabel = "08:14",
            ),
        )

        val items = collectSessionGalleryItems(
            messages = messages,
            userSenderLabel = "You",
            defaultAgentLabel = "Doomie",
        )

        assertEquals(3, items.size)
        assertEquals("file:///tmp/first.png", items[0].imageSource)
        assertEquals("You", items[0].senderLabel)
        assertEquals("08:12", items[0].timestampLabel)
        assertEquals("Look at this screen please", items[0].captionText)

        assertEquals("file:///tmp/second.png", items[1].imageSource)
        assertEquals("Chief of Staff", items[1].senderLabel)
        assertEquals("08:14", items[1].timestampLabel)
        assertEquals("Verified on POCO F7 Ultra", items[1].captionText)

        assertEquals("https://example.com/chart.png", items[2].imageSource)
        assertEquals("Chief of Staff", items[2].senderLabel)

        // Caption cleaner strips Kanban codec, inline tokens, Markdown image syntax, and raw headers
        assertEquals(
            "Clean note here",
            buildCleanGalleryCaption("[[kanban:p|t|todo|Proj|main|Task]]\n[Cronjob \"Brief\"]\n**Clean** ⟦1⟧ note here"),
        )
    }

    @Test
    fun fullscreenGallery_displaysBottomCaptionOverlayWithoutPrevNextButtons() {
        val att1 = ChatAttachment(
            id = "gal-1",
            name = "one.png",
            mimeType = "image/png",
            sizeBytes = 1024L,
            isImage = true,
            previewUri = "file:///tmp/gal1.png",
        )
        val att2 = ChatAttachment(
            id = "gal-2",
            name = "two.png",
            mimeType = "image/png",
            sizeBytes = 1024L,
            isImage = true,
            previewUri = "file:///tmp/gal2.png",
        )
        val session = ChatSession(
            id = "sess-gal",
            kind = HomeItemKind.AGENT,
            targetId = "chief",
            title = "Chief of Staff",
            agentProfileId = "chief",
            messages = listOf(
                ChatMessage(
                    id = "m-gal-0",
                    author = MessageAuthor.AGENT,
                    senderName = "Chief of Staff",
                    text = "Here is the verified screenshot.",
                    attachments = listOf(att2),
                    timestampLabel = "08:10",
                ),
                ChatMessage(
                    id = "m-gal-1",
                    author = MessageAuthor.USER,
                    text = "Check this composer layout ⟦1⟧",
                    attachments = listOf(att1),
                    timestampLabel = "08:12",
                ),
            ),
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

        // Tap inline image thumbnail to launch fullscreen WhatsApp-style gallery
        composeRule.onNodeWithTag("sent_inline_thumb_1", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("fullscreen_image_viewer").assertIsDisplayed()
        composeRule.onNodeWithTag("fullscreen_gallery_counter").assertIsDisplayed()
        composeRule.onNodeWithTag("fullscreen_caption_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("fullscreen_caption_sender").assertIsDisplayed()
        composeRule.onNodeWithTag("fullscreen_caption_text")
            .assertIsDisplayed()
            .assertTextContains("Check this composer layout", substring = true)

        // Verify NO Prev / Next web buttons exist in Android fullscreen viewer
        assertEquals(0, composeRule.onAllNodesWithText("Prev", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Next", substring = true).fetchSemanticsNodes().size)
    }
}
