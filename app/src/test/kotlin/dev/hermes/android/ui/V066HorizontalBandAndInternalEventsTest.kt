package dev.hermes.android.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.PinnedEntry
import dev.hermes.android.core.model.SyntheticEventKind
import dev.hermes.android.core.model.SyntheticInternalEventClassifier
import dev.hermes.android.data.AppUiState
import dev.hermes.android.ui.chat.ChatScreen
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
class V066HorizontalBandAndInternalEventsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `SyntheticInternalEventClassifier recognizes all Hermes synthetic user-role callbacks`() {
        val asyncBatch = SyntheticInternalEventClassifier.classify(
            "[ASYNC DELEGATION BATCH COMPLETE — deleg_d03e1393]\nA background fan-out unit you dispatched earlier has finished.\nDispatched: 2026-12-14 03:09:19 (23s ago)\nContext you provided: launch plan",
        )
        assertNotNull(asyncBatch)
        assertEquals(SyntheticEventKind.ASYNC_DELEGATION, asyncBatch!!.kind)
        assertEquals("23s", asyncBatch.durationHint)
        assertFalse(asyncBatch.isFailure)

        val asyncFailed = SyntheticInternalEventClassifier.classify(
            "[ASYNC DELEGATION TASK FAILED — deleg_x, task 2/3]\nSubagent exited with error.",
        )
        assertEquals(SyntheticEventKind.ASYNC_DELEGATION, asyncFailed?.kind)
        assertTrue(asyncFailed?.isFailure == true)

        assertEquals(
            SyntheticEventKind.ASYNC_DELEGATION,
            SyntheticInternalEventClassifier.classify(
                "A background fan-out of 2 subagent(s) you dispatched earlier has finished.",
            )?.kind,
        )
        assertEquals(
            SyntheticEventKind.BACKGROUND_PROCESS,
            SyntheticInternalEventClassifier.classify(
                "[IMPORTANT: Background process build-1 exited with code 0]",
            )?.kind,
        )
        assertEquals(
            SyntheticEventKind.BACKGROUND_PROCESS,
            SyntheticInternalEventClassifier.classify(
                "[SYSTEM: Background process matched watch pattern]",
            )?.kind,
        )
        assertEquals(
            SyntheticEventKind.CONTEXT_COMPACTION,
            SyntheticInternalEventClassifier.classify(
                "[CONTEXT COMPACTION — previous 42 turns summarized]",
            )?.kind,
        )
        assertEquals(
            SyntheticEventKind.CONTEXT_COMPACTION,
            SyntheticInternalEventClassifier.classify(
                "[Planning state preserved across compaction]",
            )?.kind,
        )
        assertEquals(
            SyntheticEventKind.CRON_OR_OUT_OF_BAND,
            SyntheticInternalEventClassifier.classify(
                "Cronjob Response: Daily brief completed cleanly.",
            )?.kind,
        )
        assertEquals(
            SyntheticEventKind.CRON_OR_OUT_OF_BAND,
            SyntheticInternalEventClassifier.classify(
                "[OUT-OF-BAND update from Kanban worker]",
            )?.kind,
        )
        assertEquals(
            SyntheticEventKind.SYSTEM_NOTICE,
            SyntheticInternalEventClassifier.classify(
                "[System: The active model for this chat has changed to claude-opus]",
            )?.kind,
        )
        assertEquals(
            SyntheticEventKind.SYSTEM_NOTICE,
            SyntheticInternalEventClassifier.classify(
                "[Runtime note: session resumed after gateway restart]",
            )?.kind,
        )

        // Normal user messages must NEVER be misclassified
        assertNull(SyntheticInternalEventClassifier.classify("Hola, revisa el deploy de hoy"))
        assertNull(SyntheticInternalEventClassifier.classify("[Pregunta] ¿Cuándo lanzamos Doomie?"))
        assertNull(SyntheticInternalEventClassifier.classify(""))
    }

    @Test
    fun `ChatScreen renders async delegation callback as quiet collapsible row instead of user bubble`() {
        val session = ChatSession(
            id = "sess-chief",
            targetId = "chief",
            kind = HomeItemKind.AGENT,
            title = "Chief of Staff",
            agentProfileId = "chief",
            messages = listOf(
                ChatMessage(
                    id = "m-agent-1",
                    author = MessageAuthor.AGENT,
                    senderName = "Chief of Staff",
                    text = "Mandé a un agente a investigar.",
                    timestampLabel = "22:09",
                ),
                ChatMessage(
                    id = "m-async",
                    author = MessageAuthor.USER,
                    text = "[ASYNC DELEGATION BATCH COMPLETE — deleg_d03e1393]\nDispatched: 2026-12-14 03:09:19 (23s ago)\nContext you provided: Doomie launch plan",
                    timestampLabel = "22:09",
                ),
                ChatMessage(
                    id = "m-agent-2",
                    author = MessageAuthor.AGENT,
                    senderName = "Chief of Staff",
                    text = "Ya tengo el plan listo.",
                    timestampLabel = "22:10",
                ),
            ),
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

        // Rendered as collapsed quiet activity row, NOT a user bubble
        composeRule.onNodeWithTag("chat_message_m-async").assertDoesNotExist()
        composeRule.onNodeWithTag("synthetic_event_row_m-async").assertIsDisplayed()
        composeRule.onNodeWithTag("synthetic_event_details_m-async").assertDoesNotExist()

        // Tapping expands the 1-level detail rail
        composeRule.onNodeWithTag("synthetic_event_toggle_m-async").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("synthetic_event_details_m-async").assertIsDisplayed()
    }

    @Test
    fun `Home chat preview skips synthetic internal user callbacks`() {
        val agentKey = PinnedEntry.keyFor(HomeItemKind.AGENT, "chief")
        val state = AppUiState(
            agents = listOf(
                AgentProfile(
                    id = "chief",
                    displayName = "Chief of Staff",
                    lastPreview = "[ASYNC DELEGATION BATCH COMPLETE — deleg_old]",
                ),
            ),
            sessions = mapOf(
                agentKey to ChatSession(
                    id = "sess-chief",
                    targetId = "chief",
                    kind = HomeItemKind.AGENT,
                    title = "Chief of Staff",
                    agentProfileId = "chief",
                    messages = listOf(
                        ChatMessage(
                            id = "m1",
                            author = MessageAuthor.AGENT,
                            text = "Ya tengo el plan de lanzamiento listo.",
                        ),
                        ChatMessage(
                            id = "m2",
                            author = MessageAuthor.USER,
                            text = "[ASYNC DELEGATION BATCH COMPLETE — deleg_d03e1393]\nResults below",
                        ),
                    ),
                ),
            ),
        )

        val homeItems = state.buildHomeItems()
        val chiefRow = homeItems.first { it.targetId == "chief" }
        assertEquals("Ya tengo el plan de lanzamiento listo.", chiefRow.preview)
    }
}
