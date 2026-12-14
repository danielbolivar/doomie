package dev.hermes.android.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.AnnotatedString
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.VoiceNoteData
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.chat.findQuotedMessageIndex
import dev.hermes.android.ui.chat.resolveInitialSearchFocusMessage
import dev.hermes.android.ui.components.applySearchHighlight
import dev.hermes.android.ui.theme.MidnightMintTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class V065QuoteAndSearchFocusTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `findQuotedMessageIndex matches truncated markdown link and voice note transcripts`() {
        val messages = listOf(
            ChatMessage(
                id = "m1",
                author = MessageAuthor.AGENT,
                text = "**Punto clave:** revisa [hpnode guide](https://hpnode.tail2858e3.ts.net/docs/tls) antes de reiniciar el servicio.",
                senderName = "Chief of Staff",
            ),
            ChatMessage(
                id = "m2",
                author = MessageAuthor.USER,
                text = "",
                voiceNote = VoiceNoteData(
                    localAudioPath = "/tmp/vn.wav",
                    durationSeconds = 9,
                    transcript = "Necesitamos desplegar la versión cero punto seis cinco hoy en la noche",
                ),
            ),
            ChatMessage(
                id = "m3",
                author = MessageAuthor.USER,
                text = "> Punto clave: revisa [hpnode guide](https://hpnode.tail\n\nLo hacemos hoy?",
            ),
            ChatMessage(
                id = "m4",
                author = MessageAuthor.USER,
                text = "> Necesitamos desplegar la versión cero punto seis cinco\n\nConfirmado",
            ),
        )

        assertEquals(
            0,
            findQuotedMessageIndex(
                messages = messages,
                sourceIndex = 2,
                sourceMessageId = "m3",
                quotedSnippet = "Punto clave: revisa [hpnode guide](https://hpnode.tail",
            ),
        )
        assertEquals(
            1,
            findQuotedMessageIndex(
                messages = messages,
                sourceIndex = 3,
                sourceMessageId = "m4",
                quotedSnippet = "Necesitamos desplegar la versión cero punto seis cinco",
            ),
        )
    }

    @Test
    fun `resolveInitialSearchFocusMessage prioritizes exact message id and falls back to newest text match`() {
        val messages = listOf(
            ChatMessage(id = "a1", author = MessageAuthor.AGENT, text = "Primer deploy listo"),
            ChatMessage(id = "a2", author = MessageAuthor.USER, text = "Todo bien"),
            ChatMessage(id = "a3", author = MessageAuthor.AGENT, text = "Segundo deploy completado"),
        )

        val exact = resolveInitialSearchFocusMessage(
            messages = messages,
            focusMessageId = "a1",
            highlightQuery = "deploy",
        )
        assertEquals("a1", exact?.id)

        val convFallback = resolveInitialSearchFocusMessage(
            messages = messages,
            focusMessageId = null,
            highlightQuery = "DEPLOY",
        )
        assertEquals("a3", convFallback?.id)

        val titleOnly = resolveInitialSearchFocusMessage(
            messages = messages,
            focusMessageId = null,
            highlightQuery = "Builder",
        )
        assertNull(titleOnly)
    }

    @Test
    fun `applySearchHighlight adds soft translucent spans for every match and skips misses`() {
        val base = AnnotatedString("Listo el deploy de v0.6.5 y otro DEPLOY más.")
        val highlighted = applySearchHighlight(
            base = base,
            query = "deploy",
            accent = Color(0xFF60A5FA),
            isDark = true,
        )
        assertEquals(base.text, highlighted.text)
        assertEquals(2, highlighted.spanStyles.size)
        assertEquals(9, highlighted.spanStyles[0].start)
        assertEquals(15, highlighted.spanStyles[0].end)
        assertTrue(highlighted.spanStyles[0].item.background.alpha in 0.15f..0.30f)

        val untouched = applySearchHighlight(
            base = base,
            query = "nonexistent",
            accent = Color(0xFF60A5FA),
            isDark = true,
        )
        assertSame(base, untouched)
    }

    @Test
    fun `ChatScreen opened from global search focuses cleanly without showing in-chat search bar`() {
        val messages = List(8) { idx ->
            ChatMessage(
                id = "msg-$idx",
                author = if (idx % 2 == 0) MessageAuthor.AGENT else MessageAuthor.USER,
                text = if (idx == 2) "Antes del deploy corremos los tests." else "Mensaje de relleno número $idx",
                senderName = "Builder",
                timestampLabel = "19:0$idx",
            )
        }
        val session = ChatSession(
            id = "sess-builder",
            targetId = "builder",
            kind = HomeItemKind.AGENT,
            title = "Builder",
            agentProfileId = "builder",
            messages = messages,
        )

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = session,
                    onBack = {},
                    onNewSession = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                    onRespondClarify = { _, _ -> },
                    initialFocusMessageId = "msg-2",
                    initialHighlightQuery = "deploy",
                )
            }
        }
        composeRule.waitForIdle()

        // Normal clean header stays visible; NO extra search bar chrome is opened
        composeRule.onNodeWithTag("top_app_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_search_input").assertDoesNotExist()
        assertNotNull(composeRule.onNodeWithTag("chat_message_msg-2"))
    }

    @Test
    fun `tapping quoted pill jumps to original message and shows feedback if outside loaded history`() {
        val messages = listOf(
            ChatMessage(
                id = "orig-1",
                author = MessageAuthor.AGENT,
                text = "El certificado se actualiza en hpnode antes del reinicio.",
                senderName = "Chief of Staff",
                timestampLabel = "18:10",
            ),
            ChatMessage(
                id = "reply-missing",
                author = MessageAuthor.USER,
                text = "> Texto inexistente de hace meses fuera del historial\n\n¿Te acuerdas de esto?",
                timestampLabel = "18:20",
            ),
        )
        val session = ChatSession(
            id = "sess-quote",
            targetId = "chief",
            kind = HomeItemKind.AGENT,
            title = "Chief of Staff",
            agentProfileId = "chief",
            messages = messages,
        )

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = session,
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

        composeRule.onNodeWithTag("quoted_message_pill").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_quote_feedback_pill").assertIsDisplayed()
    }
}
