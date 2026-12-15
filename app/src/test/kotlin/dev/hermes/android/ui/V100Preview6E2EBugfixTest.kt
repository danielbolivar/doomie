package dev.hermes.android.ui

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import dev.hermes.android.MainActivity
import dev.hermes.android.audio.ParakeetOnDeviceStt
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.ChatAttachment
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.ui.chat.AgentProfileSheet
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.chat.InlineAttachmentMarkers
import dev.hermes.android.ui.chat.SafePickMultipleVisualMedia
import dev.hermes.android.ui.chat.collectSessionGalleryItems
import dev.hermes.android.ui.theme.MidnightMintTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class V100Preview6E2EBugfixTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun inlineAttachmentMarkers_stripAllTokensAndFormatForBackend_e2eBug01() {
        assertEquals(
            "Compare and please",
            InlineAttachmentMarkers.stripAllTokens("Compare ⟦1⟧ and ⟦2⟧ please"),
        )
        assertEquals(
            "",
            InlineAttachmentMarkers.stripAllTokens("⟦1⟧ ⟦2⟧"),
        )
        assertEquals(
            "Please review the 2 attached files.",
            InlineAttachmentMarkers.formatForBackendPrompt("⟦1⟧ ⟦2⟧", attachmentCount = 2),
        )
        assertEquals(
            "Check this screenshot",
            InlineAttachmentMarkers.formatForBackendPrompt("Check this screenshot ⟦1⟧", attachmentCount = 1),
        )
    }

    @Test
    fun sanitizeActivityResultIntent_ensuresNonNullExtrasWhilePreservingMediaUris_e2eBug02() {
        val uri1 = Uri.parse("content://media/picker/0/image/101")
        val uri2 = Uri.parse("content://media/picker/0/image/102")
        val raw = Intent().apply {
            data = uri1
            clipData = ClipData.newRawUri("photos", uri1).apply {
                addItem(ClipData.Item(uri2))
            }
        }
        assertNull("Precondition: Photo Picker intent often has null extras", raw.extras)

        val sanitized = MainActivity.sanitizeActivityResultIntent(raw)
        assertNotNull(sanitized)
        assertNotNull("Sanitized intent must carry a non-null Bundle extras", sanitized!!.extras)
        assertEquals(uri1, sanitized.data)
        assertEquals(2, sanitized.clipData?.itemCount)
        assertEquals(uri2, sanitized.clipData?.getItemAt(1)?.uri)

        assertNull(MainActivity.sanitizeActivityResultIntent(null))
    }

    @Test
    fun safePickMultipleVisualMedia_handlesNullIntentAndNullExtrasCleanly_e2eBug02() {
        val contract = SafePickMultipleVisualMedia(maxItems = 8)
        assertTrue(contract.parseResult(Activity.RESULT_CANCELED, null).isEmpty())
        assertTrue(contract.parseResult(Activity.RESULT_OK, null).isEmpty())

        val uri = Uri.parse("content://media/picker/0/image/42")
        val resultIntent = Intent().apply { data = uri }
        assertNull(resultIntent.extras)
        val parsed = contract.parseResult(Activity.RESULT_OK, resultIntent)
        assertEquals(listOf(uri), parsed)
    }

    @Test
    fun parakeetEncoderChecksumMatchesUpstreamAndDeletesCorruptedPartOnMismatch_e2eBug03() = runBlocking {
        assertEquals(
            "269c3819b33395c9a85b68afa6378d76cb52ccb2f38cb9e657285c23e0a1ebe8",
            ParakeetOnDeviceStt.SHA256_ENCODER,
        )
        val encoderSpec = ParakeetOnDeviceStt.MODEL_FILES.first { it.fileName == "encoder.int8.onnx" }
        assertEquals(653_312_901L, encoderSpec.expectedBytes)
        assertEquals(ParakeetOnDeviceStt.SHA256_ENCODER, encoderSpec.sha256)

        // Verify SHA-256 mismatch cleanly deletes the corrupted .part file instead of stranding it
        val dir = tempFolder.newFolder("parakeet-bad-part")
        val testSpec = ParakeetOnDeviceStt.ModelFileSpec(
            fileName = "encoder.int8.onnx",
            expectedBytes = 16L,
            minBytes = 4L,
            sha256 = "0000000000000000000000000000000000000000000000000000000000000000",
        )
        var threwMismatch = false
        try {
            ParakeetOnDeviceStt.downloadAllFilesToDir(
                modelDir = dir,
                modelFiles = listOf(testSpec),
                fileDownloader = { _, dest, _ ->
                    dest.writeBytes(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8))
                },
            )
        } catch (e: IOException) {
            threwMismatch = e.message?.contains("SHA-256 checksum mismatch") == true
        }
        assertTrue("Mismatch should throw SHA-256 checksum mismatch", threwMismatch)
        assertFalse(
            "Corrupted .part file must be deleted on checksum failure",
            File(dir, "encoder.int8.onnx.part").exists(),
        )
    }

    @Test
    fun agentProfileSheet_rendersAboveFieldLabelsCleanly_e2eUx03() {
        val agent = AgentProfile(
            id = "chief",
            displayName = "Chief of Staff",
            accentHex = 0xFF60A5FAL,
            buddyShape = BuddyShape.CLASSIC,
        )
        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.DARK) {
                AgentProfileSheet(
                    agent = agent,
                    details = null,
                    isSaving = false,
                    saveCounter = 0,
                    onDismiss = {},
                    onLoadDetails = {},
                    onSaveProfile = { _, _, _, _, _, _ -> },
                    onUploadAvatar = {},
                    onClearAvatar = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Display name").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Role & description").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun collectSessionGalleryItems_collectsUserAndAssistantImagesIncludingServerMediaPathsWithCaptions() {
        val messages = listOf(
            ChatMessage(
                id = "m-user-1",
                author = MessageAuthor.USER,
                text = "Check out ⟦1⟧ from today",
                timestampLabel = "Today 09:15",
                attachments = listOf(
                    ChatAttachment(
                        id = "att-1",
                        name = "photo.jpg",
                        mimeType = "image/jpeg",
                        sizeBytes = 1024L,
                        isImage = true,
                        previewUri = "content://media/picker/0/image/1",
                    ),
                ),
            ),
            ChatMessage(
                id = "m-agent-1",
                author = MessageAuthor.AGENT,
                senderName = "Chief of Staff",
                text = "Here is the generated chart:\nMEDIA:/home/goliath/charts/revenue.png",
                timestampLabel = "Today 09:16",
            ),
            ChatMessage(
                id = "m-agent-2",
                author = MessageAuthor.AGENT,
                senderName = "Chief of Staff",
                text = "And the comparison mockup:\n![Mockup](/home/goliath/charts/mockup.webp)",
                timestampLabel = "Today 09:17",
            ),
        )
        val items = collectSessionGalleryItems(
            messages = messages,
            userSenderLabel = "You",
            defaultAgentLabel = "Chief of Staff",
        )
        assertEquals(3, items.size)

        assertEquals("content://media/picker/0/image/1", items[0].imageSource)
        assertEquals("You", items[0].senderLabel)
        assertEquals("Check out from today", items[0].captionText)

        assertEquals("/home/goliath/charts/revenue.png", items[1].imageSource)
        assertEquals("Chief of Staff", items[1].senderLabel)
        assertEquals("Here is the generated chart:", items[1].captionText)

        assertEquals("/home/goliath/charts/mockup.webp", items[2].imageSource)
        assertEquals("Chief of Staff", items[2].senderLabel)
        assertEquals("And the comparison mockup:", items[2].captionText)
    }

    @Test
    fun tappingChatImage_opensFullscreenGalleryWithAllChatImagesAndBottomCaptionOverlay() {
        val messages = listOf(
            ChatMessage(
                id = "m-user-gallery",
                author = MessageAuthor.USER,
                text = "Look at ⟦1⟧ from my desk",
                timestampLabel = "Today 09:15",
                attachments = listOf(
                    ChatAttachment(
                        id = "att-u1",
                        name = "desk.jpg",
                        mimeType = "image/jpeg",
                        sizeBytes = 2048L,
                        isImage = true,
                        previewUri = "https://example.com/desk.jpg",
                    ),
                ),
            ),
            ChatMessage(
                id = "m-agent-gallery",
                author = MessageAuthor.AGENT,
                senderName = "Chief of Staff",
                text = "Generated summary chart\nMEDIA:/home/goliath/summary.png",
                timestampLabel = "Today 09:16",
            ),
        )
        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.DARK) {
                ChatScreen(
                    session = ChatSession(
                        id = "s-gallery",
                        kind = HomeItemKind.AGENT,
                        targetId = "chief",
                        title = "Chief of Staff",
                        subtitle = "Ready",
                        messages = messages,
                    ),
                    onBack = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sent_inline_thumb_1").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("fullscreen_image_viewer").assertIsDisplayed()
        composeRule.onNodeWithTag("fullscreen_gallery_counter").assertIsDisplayed()
        composeRule.onNodeWithTag("fullscreen_caption_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("fullscreen_caption_sender").assertIsDisplayed()
        composeRule.onNodeWithText("Look at from my desk").assertIsDisplayed()
    }
}
