package dev.hermes.android.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.ChatAttachment
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.theme.MidnightMintTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class V100ClipboardAttachmentsAndUserMarkdownTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun userBubble_rendersMarkdownBoldCodeAndBulletsInDarkAndLightTinta() {
        val cronAndUserText = """
            [Cronjob "Morning Executive Brief" output]
            **Top priorities** for `deploy.sh`:
            - Review PR #42
            - Ship v1.0.0
        """.trimIndent()

        val msg = ChatMessage(
            id = "u-md-1",
            author = MessageAuthor.USER,
            text = cronAndUserText,
            timestampLabel = "08:00",
        )
        val session = ChatSession(
            id = "sess-md",
            kind = HomeItemKind.AGENT,
            targetId = "chief",
            title = "Chief of Staff",
            agentProfileId = "chief",
            messages = listOf(msg),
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

        // Formatted text is visible without raw ** or backtick markers
        composeRule.onNodeWithText("Top priorities", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("deploy.sh", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Review PR #42", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Ship v1.0.0", substring = true).assertIsDisplayed()
        assertEquals(
            "Raw ** markers must not leak in user-bubble Markdown",
            0,
            composeRule.onAllNodesWithText("**Top priorities**", substring = true).fetchSemanticsNodes().size,
        )
        assertEquals(
            "Raw backticks must not leak in user-bubble Markdown",
            0,
            composeRule.onAllNodesWithText("`deploy.sh`", substring = true).fetchSemanticsNodes().size,
        )

        // Verify Light Tinta also renders cleanly without crashing
        composeRule.runOnIdle { themeMode = ThemeMode.LIGHT }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Top priorities", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Review PR #42", substring = true).assertIsDisplayed()
    }

    @Test
    fun userBubble_combinesMarkdownAndInlineAttachmentThumbnails() {
        val att1 = ChatAttachment(
            id = "att-inline-1",
            name = "screen.png",
            mimeType = "image/png",
            sizeBytes = 2048L,
            isImage = true,
            previewUri = "file:///tmp/screen.png",
        )
        val msg = ChatMessage(
            id = "u-md-att",
            author = MessageAuthor.USER,
            text = "Check **this layout** ⟦1⟧ and `padding`",
            attachments = listOf(att1),
            timestampLabel = "09:15",
        )
        val session = ChatSession(
            id = "sess-md-att",
            kind = HomeItemKind.AGENT,
            targetId = "doomie",
            title = "Doomie",
            agentProfileId = "doomie",
            messages = listOf(msg),
        )

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.DARK) {
                ChatScreen(
                    session = session,
                    allAgents = listOf(AgentProfile(id = "doomie", displayName = "Doomie")),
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

        composeRule.onNodeWithText("this layout", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("sent_inline_thumb_1", useUnmergedTree = true).assertExists()
        assertEquals(
            0,
            composeRule.onAllNodesWithText("**this layout**", substring = true).fetchSemanticsNodes().size,
        )
    }

    @Test
    fun composer_appendingSecondPhotoPreservesFirstStagedInlineAttachmentAndToken() {
        val img1 = ChatAttachment(
            id = "att-1",
            name = "first.png",
            mimeType = "image/png",
            sizeBytes = 1024L,
            isImage = true,
            previewUri = "file:///tmp/first.png",
        )
        val img2 = ChatAttachment(
            id = "att-2",
            name = "second.png",
            mimeType = "image/png",
            sizeBytes = 1024L,
            isImage = true,
            previewUri = "file:///tmp/second.png",
        )

        var staged by mutableStateOf(listOf(img1))
        var persistedDraft by mutableStateOf("Look at ⟦1⟧ ")
        var lastDraftCallback = persistedDraft

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.DARK) {
                ChatScreen(
                    session = ChatSession(
                        id = "sess-append",
                        kind = HomeItemKind.AGENT,
                        targetId = "doomie",
                        title = "Doomie",
                        agentProfileId = "doomie",
                        stagedAttachments = staged,
                    ),
                    allAgents = listOf(AgentProfile(id = "doomie", displayName = "Doomie")),
                    initialDraft = persistedDraft,
                    onDraftChanged = {
                        lastDraftCallback = it
                        persistedDraft = it
                    },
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
        composeRule.onNodeWithTag("staged_attachment_thumb_1").assertExists()

        // Simulate picking a second image via "+ -> Photos" while img1 is already staged
        composeRule.runOnIdle {
            staged = listOf(img1, img2)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("staged_attachment_thumb_1").assertExists()
        composeRule.onNodeWithTag("staged_attachment_thumb_2").assertExists()
        assertTrue(
            "Composer draft must keep ⟦1⟧ and append ⟦2⟧, got: $lastDraftCallback",
            lastDraftCallback.contains("⟦1⟧") && lastDraftCallback.contains("⟦2⟧"),
        )
    }

    @Test
    fun stageImageAndImageFile_createStableLocalCopiesAndAppendWithoutDropping() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = dev.hermes.android.data.HermesRepository(context)
        try {
            val sessionKey = "agent:doomie"
            repo.openAgentSession("doomie")

            val pngBytes1 = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3, 4)
            val pngBytes2 = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 5, 6, 7, 8)

            repo.stageImageAttachment(
                sessionKey = sessionKey,
                name = "clip.png",
                mimeType = "image/png",
                bytes = pngBytes1,
                previewUri = "content://media/picker/ephemeral/1",
            )
            // Second pick via Files > Photos (stageFileAttachment with image/* MIME)
            repo.stageFileAttachment(
                sessionKey = sessionKey,
                name = "gallery.png",
                mimeType = "image/png",
                bytes = pngBytes2,
                previewUri = "content://com.android.providers.media.documents/document/image:2",
            )

            val staged = repo.state.value.sessions[sessionKey]?.stagedAttachments.orEmpty()
            assertEquals("Both staged images must be preserved", 2, staged.size)
            assertEquals(listOf("clip.png", "gallery.png"), staged.map { it.name })
            assertTrue("First image must be flagged as image", staged[0].isImage)
            assertTrue("Image picked from Files must also be flagged as image", staged[1].isImage)
            assertTrue(
                "First staged image must have a stable local file:// preview copy",
                staged[0].previewUri?.startsWith("file://") == true && staged[0].localFilePath != null,
            )
            assertTrue(
                "Second staged image must have a stable local file:// preview copy",
                staged[1].previewUri?.startsWith("file://") == true && staged[1].localFilePath != null,
            )
        } finally {
            repo.close()
        }
    }
}
