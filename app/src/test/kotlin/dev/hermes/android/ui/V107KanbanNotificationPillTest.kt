package dev.hermes.android.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.chat.KanbanNotificationParser
import dev.hermes.android.ui.chat.KanbanNotificationStatus
import dev.hermes.android.ui.theme.MidnightMintTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class V107KanbanNotificationPillTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleCompletedRaw = """
        [kanban] Task t_67102db7 completed.
        Title: Fix checkout tax rounding on split invoices
        Assignee: @winpos
        Board: winposcloud

        Check the result or decide the next step.
        Result: Updated VAT rounding in CheckoutService and added 4 regression unit tests.
        All CI checks passed on branch fix/tax-rounding.

        This is an automatic task-status notification, not a request to decompose the task again. Review the result and respond briefly if follow-up is needed.
    """.trimIndent()

    private val sampleBlockedRaw = """
        [kanban] Task t_88aa102f blocked.
        Title: Provision staging webhook secret
        Assignee: devops
        Board: payments-core

        Check the result or decide the next step.
        Summary: Missing Stripe signing key in staging vault; waiting on security approval.

        This is an automatic task-status notification, not a request to decompose the task again.
    """.trimIndent()

    private val sampleFailedRaw = """
        [kanban] Task t_99cc4410 failed.
        Title: Migrate nightly ETL worker
        Assignee: @builder
        Board: data-pipeline

        Check the result or decide the next step.
        Result: Connection refused while migrating table etl_checkpoints.

        This is an automatic task-status notification, not a request to decompose the task again.
    """.trimIndent()

    private val sampleReviewRaw = """
        [kanban] Task t_44dd9012 moved to review.
        Title: Refine dark mode contrast tokens
        Assignee: @designer
        Board: doomie-android

        Summary: Ready for visual QA on Dark & Light Tinta surfaces.

        This is an automatic task-status notification, not a request to decompose the task again.
    """.trimIndent()

    private fun findAppMainKotlinDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        val candidates = listOf(
            File(cwd, "src/main/kotlin"),
            File(cwd, "app/src/main/kotlin"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate app/src/main/kotlin from ${cwd.absolutePath}")
    }

    @Test
    fun parser_extractsCompletedBlockedFailedAndReviewFields_andStripsBoilerplate() {
        val completed = KanbanNotificationParser.parse(sampleCompletedRaw)
        assertNotNull(completed)
        assertEquals("t_67102db7", completed!!.taskId)
        assertEquals(KanbanNotificationStatus.COMPLETED, completed.status)
        assertEquals("Fix checkout tax rounding on split invoices", completed.title)
        assertEquals("@winpos", completed.assignee)
        assertEquals("@winpos", completed.displayAssignee)
        assertEquals("winposcloud", completed.board)
        assertEquals(
            "Updated VAT rounding in CheckoutService and added 4 regression unit tests.\nAll CI checks passed on branch fix/tax-rounding.",
            completed.result,
        )
        assertFalse(completed.result.contains("Check the result or decide the next step", ignoreCase = true))
        assertFalse(completed.result.contains("This is an automatic task-status notification", ignoreCase = true))

        val blocked = KanbanNotificationParser.parse(sampleBlockedRaw)
        assertNotNull(blocked)
        assertEquals("t_88aa102f", blocked!!.taskId)
        assertEquals(KanbanNotificationStatus.BLOCKED, blocked.status)
        assertEquals("Provision staging webhook secret", blocked.title)
        assertEquals("@devops", blocked.displayAssignee)
        assertEquals("payments-core", blocked.board)
        assertEquals(
            "Missing Stripe signing key in staging vault; waiting on security approval.",
            blocked.result,
        )

        val failed = KanbanNotificationParser.parse(sampleFailedRaw)
        assertNotNull(failed)
        assertEquals("t_99cc4410", failed!!.taskId)
        assertEquals(KanbanNotificationStatus.FAILED, failed.status)
        assertEquals("Migrate nightly ETL worker", failed.title)
        assertEquals("@builder", failed.displayAssignee)
        assertEquals("data-pipeline", failed.board)
        assertEquals("Connection refused while migrating table etl_checkpoints.", failed.result)

        val review = KanbanNotificationParser.parse(sampleReviewRaw)
        assertNotNull(review)
        assertEquals(KanbanNotificationStatus.REVIEW, review!!.status)
        assertEquals("Ready for visual QA on Dark & Light Tinta surfaces.", review.result)
    }

    @Test
    fun parser_fallsBackToNullForNonKanbanOrMalformedMessages() {
        assertNull(KanbanNotificationParser.parse(null))
        assertNull(KanbanNotificationParser.parse(""))
        assertNull(KanbanNotificationParser.parse("   "))
        assertNull(KanbanNotificationParser.parse("Hey, can you check the kanban board?"))
        assertNull(KanbanNotificationParser.parse("[kanban] let's triage the backlog today"))
        assertNull(KanbanNotificationParser.parse("[kanban] Task t_123 completed."))
        assertFalse(KanbanNotificationParser.isKanbanNotification("Normal user chat message"))
    }

    @Test
    fun sourceGuard_kanbanNotificationPillHasZeroBordersAndZeroShadows() {
        val chatScreen = File(findAppMainKotlinDir(), "dev/hermes/android/ui/chat/ChatScreen.kt")
        val text = chatScreen.readText()
        val start = text.indexOf("private fun KanbanNotificationPill(")
        val end = text.indexOf("private fun SyntheticInternalEventRow(", startIndex = start.coerceAtLeast(0))
        assertTrue("Could not locate KanbanNotificationPill body in ChatScreen.kt", start >= 0 && end > start)

        val pillBody = text.substring(start, end)
        assertTrue(
            "KanbanNotificationPill must obey anti-border Tinta rule (found BorderStroke)",
            !pillBody.contains("BorderStroke"),
        )
        assertTrue(
            "KanbanNotificationPill must obey anti-border Tinta rule (found .border()",
            !pillBody.contains(".border("),
        )
        assertTrue(
            "KanbanNotificationPill must have zero extra shadows (found shadowElevation)",
            !pillBody.contains("shadowElevation"),
        )
    }

    @Test
    fun chatScreen_darkTinta_rendersKanbanPillCollapsedByDefault_expandsCleanly_andHidesBoilerplate() {
        val session = ChatSession(
            id = "sess-kanban-dark",
            targetId = "winpos",
            kind = HomeItemKind.AGENT,
            title = "WinPOS",
            agentProfileId = "winpos",
            messages = listOf(
                ChatMessage(
                    id = "m-normal",
                    author = MessageAuthor.USER,
                    text = "[kanban] quick question on the release timeline",
                    timestampLabel = "14:20",
                ),
                ChatMessage(
                    id = "m-kanban",
                    author = MessageAuthor.USER,
                    text = sampleCompletedRaw,
                    timestampLabel = "14:22",
                ),
            ),
        )

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.DARK, reducedMotion = true) {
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

        // Non-kanban message falls back gracefully to normal user bubble
        composeRule.onNodeWithTag("chat_message_m-normal").assertIsDisplayed()
        composeRule.onNodeWithTag("kanban_notification_row_m-normal").assertDoesNotExist()

        // Automated [kanban] notification NEVER renders as a right-aligned user bubble
        composeRule.onNodeWithTag("chat_message_m-kanban").assertDoesNotExist()
        composeRule.onNodeWithTag("kanban_notification_row_m-kanban").assertIsDisplayed()
        composeRule.onNodeWithTag("kanban_notification_details_m-kanban").assertDoesNotExist()

        // Collapsed 2-line preview shows localized status + title and muted board · @assignee · timestamp
        composeRule.onNodeWithText("Task completed · Fix checkout tax rounding on split invoices", substring = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText("winposcloud · @winpos · 14:22").assertIsDisplayed()

        // Result body and raw boilerplate are hidden while collapsed
        composeRule.onNodeWithText("Updated VAT rounding", substring = true).assertDoesNotExist()
        assertEquals(
            0,
            composeRule.onAllNodesWithText("Check the result or decide the next step", substring = true)
                .fetchSemanticsNodes().size,
        )
        assertEquals(
            0,
            composeRule.onAllNodesWithText("This is an automatic task-status notification", substring = true)
                .fetchSemanticsNodes().size,
        )

        // 1-tap expands in-place with status pill, board, full title, clean result, and footer
        composeRule.onNodeWithTag("kanban_notification_toggle_m-kanban").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("kanban_notification_details_m-kanban").assertIsDisplayed()
        composeRule.onNodeWithText("Task completed").assertIsDisplayed()
        composeRule.onNodeWithText("winposcloud").assertIsDisplayed()
        composeRule.onNodeWithText("Fix checkout tax rounding on split invoices").assertIsDisplayed()
        composeRule.onNodeWithText("Updated VAT rounding in CheckoutService", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("@winpos · t_67102db7 · 14:22").assertIsDisplayed()

        // Zero raw boilerplate leaks even when expanded
        assertEquals(
            0,
            composeRule.onAllNodesWithText("Check the result or decide the next step", substring = true)
                .fetchSemanticsNodes().size,
        )
        assertEquals(
            0,
            composeRule.onAllNodesWithText("This is an automatic task-status notification", substring = true)
                .fetchSemanticsNodes().size,
        )

        // Tapping again collapses cleanly back to the 2-line pill
        composeRule.onNodeWithTag("kanban_notification_toggle_m-kanban").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("kanban_notification_details_m-kanban").assertDoesNotExist()
    }

    @Test
    fun chatScreen_lightTinta_rendersBlockedAndFailedKanbanPillsCleanly() {
        val session = ChatSession(
            id = "sess-kanban-light",
            targetId = "devops",
            kind = HomeItemKind.AGENT,
            title = "DevOps",
            agentProfileId = "devops",
            messages = listOf(
                ChatMessage(
                    id = "m-blocked",
                    author = MessageAuthor.USER,
                    text = sampleBlockedRaw,
                    timestampLabel = "09:15",
                ),
                ChatMessage(
                    id = "m-failed",
                    author = MessageAuthor.USER,
                    text = sampleFailedRaw,
                    timestampLabel = "09:18",
                ),
            ),
        )

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.LIGHT, reducedMotion = true) {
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

        composeRule.onNodeWithTag("kanban_notification_row_m-blocked").assertIsDisplayed()
        composeRule.onNodeWithTag("kanban_notification_row_m-failed").assertIsDisplayed()
        composeRule.onNodeWithText("payments-core · @devops · 09:15").assertIsDisplayed()
        composeRule.onNodeWithText("data-pipeline · @builder · 09:18").assertIsDisplayed()

        composeRule.onNodeWithTag("kanban_notification_toggle_m-failed").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("kanban_notification_details_m-failed").assertIsDisplayed()
        composeRule.onNodeWithText("Connection refused while migrating table etl_checkpoints.").assertIsDisplayed()
        composeRule.onNodeWithText("@builder · t_99cc4410 · 09:18").assertIsDisplayed()
    }
}
