package dev.hermes.android.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.ChatAttachment
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.InterAgentMessageParser
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.OutboxStatus
import dev.hermes.android.core.model.PinnedEntry
import dev.hermes.android.core.updater.ReleaseChangelogEntry
import dev.hermes.android.data.AppUiState
import dev.hermes.android.data.HermesRepository
import dev.hermes.android.data.StoredSettings
import dev.hermes.android.data.extractServerInlineAttachments
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.settings.ChangelogScreen
import dev.hermes.android.ui.theme.MidnightMintTheme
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
class V0610PolishAndFixesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `InterAgentMessageParser extracts sender, handle, no-reply flag, and clean Markdown body`() {
        val raw = """
            Message from 🤖 Chief of Staff (@hermes): [no reply needed] Standing rule update from Daniel [no reply needed]:
            1. General **research** tasks should also be delegated to local T3 Code (`t3 thread start`).
        """.trimIndent()

        val parsed = InterAgentMessageParser.parse(raw)
        assertNotNull(parsed)
        assertEquals("Chief of Staff", parsed!!.senderName)
        assertEquals("hermes", parsed.senderHandle)
        assertTrue(parsed.noReplyNeeded)
        assertEquals("Standing rule update from Daniel", parsed.previewLine)
        assertFalse(parsed.bodyMarkdown.contains("Message from"))
        assertFalse(parsed.bodyMarkdown.contains("[no reply needed]"))
        assertTrue(parsed.bodyMarkdown.contains("**research**"))

        assertNull(InterAgentMessageParser.parse("Hey Chief of Staff, what's up?"))
    }

    @Test
    fun `ChatScreen renders inter-agent relay as Option 4 quiet collapsible handoff and hides silent acks by default`() {
        val relayText = "Message from 🤖 Chief of Staff (@hermes): [no reply needed] Standing rule update:\n1. Use **T3 Code**."
        val session = ChatSession(
            id = "sess-winpos",
            targetId = "winpos",
            kind = HomeItemKind.AGENT,
            title = "Winpos",
            agentProfileId = "winpos",
            messages = listOf(
                ChatMessage(
                    id = "m-silent",
                    author = MessageAuthor.AGENT,
                    senderName = "Winpos",
                    text = "[SILENT]",
                    timestampLabel = "22:40",
                ),
                ChatMessage(
                    id = "m-relay",
                    author = MessageAuthor.USER,
                    text = relayText,
                    timestampLabel = "22:44",
                ),
            ),
        )

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = session,
                    allAgents = listOf(
                        AgentProfile(id = "hermes", displayName = "Chief of Staff", accentHex = 0xFF818CF8),
                    ),
                    showSilentAcknowledgements = false,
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

        // Silent acknowledgement is hidden when showSilentAcknowledgements = false
        composeRule.onNodeWithText("Acknowledged silently").assertDoesNotExist()

        // Inter-agent message is rendered as collapsed Option 4 handoff row (not a user bubble)
        composeRule.onNodeWithTag("chat_message_m-relay").assertDoesNotExist()
        composeRule.onNodeWithTag("inter_agent_relay_row_m-relay").assertIsDisplayed()
        composeRule.onNodeWithTag("inter_agent_relay_details_m-relay").assertDoesNotExist()

        // Tapping expands the 1-level Markdown detail with sender accent rail
        composeRule.onNodeWithTag("inter_agent_relay_toggle_m-relay").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("inter_agent_relay_details_m-relay").assertIsDisplayed()
        composeRule.onNodeWithText("No reply needed · 22:44").assertIsDisplayed()
    }

    @Test
    fun `Silent acknowledgements do not bump Home recency timestamp or clobber preview`() {
        val agentKey = PinnedEntry.keyFor(HomeItemKind.AGENT, "winpos")
        val state = AppUiState(
            settings = StoredSettings(showSilentAcknowledgements = false),
            agents = listOf(
                AgentProfile(
                    id = "winpos",
                    displayName = "Winpos",
                    lastPreview = "[SILENT]",
                    lastActiveIso = "2026-12-14T22:55:00Z",
                ),
            ),
            sessions = mapOf(
                agentKey to ChatSession(
                    id = "s-winpos",
                    targetId = "winpos",
                    kind = HomeItemKind.AGENT,
                    title = "Winpos",
                    agentProfileId = "winpos",
                    messages = listOf(
                        ChatMessage(
                            id = "m1",
                            author = MessageAuthor.AGENT,
                            text = "Real reply from yesterday.",
                            timestampLabel = "Dec 13, 18:00",
                        ),
                        ChatMessage(
                            id = "m2",
                            author = MessageAuthor.AGENT,
                            text = "[SILENT]",
                            timestampLabel = "22:55",
                        ),
                    ),
                ),
            ),
        )

        val item = state.buildHomeItems().first { it.targetId == "winpos" }
        assertEquals("Real reply from yesterday.", item.preview)
        assertFalse("Silent tail must not bump timestamp to 22:55", item.timestampLabel == "22:55")
    }

    @Test
    fun `extractServerInlineAttachments converts @image and @file tokens into attachments and strips raw paths`() {
        val raw = "@image:/home/goliath/.hermes/cache/documents/native-inputs/abc123/upload_pxv6vugc.jpg"
        val (text, attachments) = extractServerInlineAttachments(raw, "msg-1")
        assertEquals("", text)
        assertEquals(1, attachments.size)
        assertTrue(attachments[0].isImage)
        assertEquals("upload_pxv6vugc.jpg", attachments[0].name)
        assertEquals("image/jpeg", attachments[0].mimeType)
        assertEquals(
            "/home/goliath/.hermes/cache/documents/native-inputs/abc123/upload_pxv6vugc.jpg",
            attachments[0].stagedServerPath,
        )

        val rawWithCaption = "Check this error\n@file:/tmp/build.pdf"
        val (captionText, fileAtts) = extractServerInlineAttachments(rawWithCaption, "msg-2")
        assertEquals("Check this error", captionText)
        assertEquals(1, fileAtts.size)
        assertFalse(fileAtts[0].isImage)
        assertEquals("application/pdf", fileAtts[0].mimeType)
    }

    @Test
    fun `mergeServerMessagesWithLocal never resurrects settled photo messages below newer server turns`() {
        val localPhoto1 = ChatMessage(
            id = "u-170001",
            author = MessageAuthor.USER,
            text = "",
            timestampLabel = "00:07",
            attachments = listOf(
                ChatAttachment(
                    id = "a1",
                    name = "photo1.jpg",
                    mimeType = "image/jpeg",
                    sizeBytes = 1024L,
                    isImage = true,
                    previewUri = "file:///local/photo1.jpg",
                ),
            ),
            outboxStatus = null,
            isPendingSend = false,
        )
        val pendingOutbox = ChatMessage(
            id = "u-170099",
            author = MessageAuthor.USER,
            text = "Still sending offline",
            timestampLabel = "00:11",
            outboxStatus = OutboxStatus.PENDING,
            isPendingSend = true,
        )
        val serverPhoto1 = ChatMessage(
            id = "srv-1",
            author = MessageAuthor.USER,
            text = "",
            timestampLabel = "00:07",
            attachments = listOf(
                ChatAttachment(
                    id = "srv-a1",
                    name = "upload_pxv6vugc.jpg",
                    mimeType = "image/jpeg",
                    sizeBytes = 0L,
                    isImage = true,
                    stagedServerPath = "/home/goliath/.hermes/upload_pxv6vugc.jpg",
                ),
            ),
            seq = 1L,
        )
        val serverNewerReply = ChatMessage(
            id = "srv-2",
            author = MessageAuthor.AGENT,
            senderName = "Chief of Staff",
            text = "Perfecto, aquí quedo listo.",
            timestampLabel = "00:10",
            seq = 2L,
        )

        val merged = HermesRepository.mergeServerMessagesWithLocal(
            local = listOf(localPhoto1, pendingOutbox),
            server = listOf(serverPhoto1, serverNewerReply),
        )

        // Settled 00:07 photo must NOT reappear after 00:10 reply, while its local previewUri is preserved on srv-1
        assertEquals(listOf("srv-1", "srv-2", "u-170099"), merged.map { it.id })
        assertEquals("file:///local/photo1.jpg", merged[0].attachments.first().previewUri)
    }

    @Test
    fun `ChangelogScreen renders full-screen release history with Installed badge`() {
        val installedTag = "v${dev.hermes.android.BuildConfig.VERSION_NAME}"
        val entries = listOf(
            ReleaseChangelogEntry(
                tagName = installedTag,
                title = "Doomie $installedTag",
                publishedAtIso = "2026-12-14T05:00:00Z",
                bodyMarkdown = "- Quiet inter-agent handoffs\n- Full-screen changelog",
                htmlUrl = "https://github.com/danielbolivar/doomie/releases/tag/$installedTag",
            ),
            ReleaseChangelogEntry(
                tagName = "v0.6.9",
                title = "Doomie v0.6.9",
                publishedAtIso = "2026-12-14T04:30:00Z",
                bodyMarkdown = "- Blur-to-Crisp settle",
                htmlUrl = "https://github.com/danielbolivar/doomie/releases/tag/v0.6.9",
            ),
        )

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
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

        composeRule.onNodeWithTag("changelog_list").assertIsDisplayed()
        composeRule.onNodeWithTag("changelog_entry_$installedTag").assertIsDisplayed()
        composeRule.onNodeWithText("Installed").assertIsDisplayed()
        composeRule.onNodeWithTag("changelog_entry_v0.6.9").assertIsDisplayed()
    }
}
