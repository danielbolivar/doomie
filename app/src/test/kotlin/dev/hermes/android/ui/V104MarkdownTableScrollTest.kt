package dev.hermes.android.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.components.RichMarkdown
import dev.hermes.android.ui.theme.MidnightMintTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class V104MarkdownTableScrollTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val wideThreeColumnTableMarkdown = """
        Here is the comparison matrix across environments:

        | Component / Module | Production Telemetry & Latency Target | Rollout Ownership & Verification Notes |
        | --- | --- | --- |
        | Gateway WebSocket Sync | Sub-40ms p95 frame dispatch at 120Hz | Verified end-to-end across reconnect storms |
        | Markdown Table Renderer | Zero dual-axis gesture lock on touch | Smooth vertical chat scroll and horizontal pan |
        | Offline Room Outbox | Guaranteed delivery without duplicates | Survives process death and airplane mode |
        | Voice Note Pipeline | Real-time waveform scrub and seek | Tested with Parakeet on-device transcription |
    """.trimIndent()

    @Test
    fun markdownTable_insideLazyColumn_allowsVerticalScrollWithThumbJitter_andHorizontalPan() {
        lateinit var listState: androidx.compose.foundation.lazy.LazyListState

        composeRule.setContent {
            MidnightMintTheme {
                listState = rememberLazyListState()
                Box(modifier = Modifier.size(width = 360.dp, height = 640.dp)) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("test_parent_lazy_column"),
                    ) {
                        item(key = "table") {
                            RichMarkdown(
                                markdown = wideThreeColumnTableMarkdown,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                            )
                        }
                        items(24, key = { "spacer_$it" }) { idx ->
                            Text(
                                text = "Trailing message item #$idx",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .padding(horizontal = 16.dp),
                            )
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()

        val tableScrollNode = composeRule.onNodeWithTag("markdown_table_scroll")
        val initialRange = tableScrollNode.fetchSemanticsNode()
            .config[SemanticsProperties.HorizontalScrollAxisRange]
        assertTrue(
            "Wide 3-column table must overflow horizontally on 360dp viewport (maxValue=${initialRange.maxValue()})",
            initialRange.maxValue() > 80f,
        )
        assertEquals(0f, initialRange.value(), 0.5f)

        // 1. Horizontal pan LEFT over the table must smoothly scroll the table horizontally
        tableScrollNode.performTouchInput {
            val y = centerY
            down(Offset(right - 24f, y))
            // Realistic small per-frame steps (< touchSlop per frame — previously killed by consumeHorizontalScrollDrag!)
            repeat(20) { step ->
                advanceEventTime(8L)
                moveTo(Offset(right - 24f - (step + 1) * 10f, y))
            }
            up()
        }
        composeRule.waitForIdle()

        val afterPanLeft = tableScrollNode.fetchSemanticsNode()
            .config[SemanticsProperties.HorizontalScrollAxisRange].value()
        assertTrue(
            "Horizontal drag over Markdown table must pan horizontally (got offset=$afterPanLeft)",
            afterPanLeft > 60f,
        )

        // 2. Horizontal pan RIGHT must smoothly pan back toward column 1
        tableScrollNode.performTouchInput {
            val y = centerY
            down(Offset(left + 24f, y))
            repeat(20) { step ->
                advanceEventTime(8L)
                moveTo(Offset(left + 24f + (step + 1) * 10f, y))
            }
            up()
        }
        composeRule.waitForIdle()

        val afterPanRight = tableScrollNode.fetchSemanticsNode()
            .config[SemanticsProperties.HorizontalScrollAxisRange].value()
        assertTrue(
            "Horizontal pan right must scroll table back toward start (before=$afterPanLeft, after=$afterPanRight)",
            afterPanRight < afterPanLeft - 40f,
        )

        // 3. Vertical swipe UP starting directly on the table WITH realistic horizontal thumb jitter
        //    (previously frame 1's 1.5px horizontal wobble caused consumeHorizontalScrollDrag to kill LazyColumn!)
        val verticalOffsetBefore = listState.firstVisibleItemIndex * 1000 + listState.firstVisibleItemScrollOffset
        tableScrollNode.performTouchInput {
            val startX = centerX
            val startY = bottom - 20f
            down(Offset(startX, startY))
            // Frame 1: subtle horizontal thumb wobble (|dx| > |dy|, |dx| > 0.5px) before touchSlop
            advanceEventTime(8L)
            moveTo(Offset(startX + 2.0f, startY - 1.0f))
            // Subsequent frames: normal upward vertical swipe with mild thumb drift
            repeat(22) { step ->
                advanceEventTime(8L)
                val jitterX = if (step % 4 == 0) 1.5f else -0.5f
                moveTo(Offset(startX + 2.0f + jitterX, startY - 1.0f - (step + 1) * 12f))
            }
            up()
        }
        composeRule.waitForIdle()

        val verticalOffsetAfter = listState.firstVisibleItemIndex * 1000 + listState.firstVisibleItemScrollOffset
        assertTrue(
            "Vertical swipe over wide Markdown table must scroll parent LazyColumn cleanly " +
                "(before=$verticalOffsetBefore, after=$verticalOffsetAfter)",
            verticalOffsetAfter > verticalOffsetBefore + 80,
        )
    }

    @Test
    fun chatScreen_wideMarkdownTable_scrollsBothAxesWithoutTriggeringQuoteOrLockup() {
        val messages = buildList {
            for (i in 1..12) {
                add(
                    ChatMessage(
                        id = "pre-$i",
                        author = if (i % 2 == 1) MessageAuthor.USER else MessageAuthor.AGENT,
                        senderName = if (i % 2 == 1) "" else "Doomie",
                        text = "Earlier conversation message #$i with enough vertical height to fill viewport space.",
                        timestampLabel = "Today, 09:${i.toString().padStart(2, '0')}",
                    ),
                )
            }
            add(
                ChatMessage(
                    id = "msg-table",
                    author = MessageAuthor.AGENT,
                    senderName = "Doomie",
                    text = wideThreeColumnTableMarkdown,
                    timestampLabel = "Today, 09:30",
                ),
            )
            for (i in 1..10) {
                add(
                    ChatMessage(
                        id = "post-$i",
                        author = if (i % 2 == 1) MessageAuthor.USER else MessageAuthor.AGENT,
                        senderName = if (i % 2 == 1) "" else "Doomie",
                        text = "Follow-up conversation message #$i after the comparison table.",
                        timestampLabel = "Today, 09:${(30 + i).toString().padStart(2, '0')}",
                    ),
                )
            }
        }

        val session = ChatSession(
            id = "session-table-scroll",
            targetId = "doomie",
            agentProfileId = "doomie",
            kind = HomeItemKind.AGENT,
            title = "Doomie",
            messages = messages,
        )

        var savedScrollIndex = 12
        var savedScrollOffset = 0

        composeRule.setContent {
            MidnightMintTheme {
                Box(modifier = Modifier.size(width = 360.dp, height = 640.dp)) {
                    ChatScreen(
                        session = session,
                        onBack = {},
                        onSendMessage = { _, _ -> },
                        onSteer = {},
                        onStop = {},
                        onRespondApproval = {},
                        savedScrollPosition = 12 to 0,
                        onSaveScrollPosition = { idx, offset ->
                            savedScrollIndex = idx
                            savedScrollOffset = offset
                        },
                    )
                }
            }
        }

        composeRule.waitForIdle()

        val tableScrollNode = composeRule.onNodeWithTag("markdown_table_scroll")
        tableScrollNode.assertIsDisplayed()

        // 1. Horizontal pan left inside full ChatScreen (with TintaElasticOverscroll + swipe-to-quote + long-press)
        tableScrollNode.performTouchInput {
            val y = centerY
            down(Offset(right - 20f, y))
            repeat(18) { step ->
                advanceEventTime(8L)
                moveTo(Offset(right - 20f - (step + 1) * 10f, y))
            }
            up()
        }
        composeRule.waitForIdle()

        val tableHorizontalAfterLeft = tableScrollNode.fetchSemanticsNode()
            .config[SemanticsProperties.HorizontalScrollAxisRange].value()
        assertTrue(
            "Horizontal pan left inside ChatScreen must pan table (offset=$tableHorizontalAfterLeft)",
            tableHorizontalAfterLeft > 50f,
        )
        // Must NOT accidentally open quote preview bar while panning table
        composeRule.onNodeWithTag("quote_reply_bar").assertDoesNotExist()

        // 2. Vertical drag DOWN starting directly on the table (scrolling up to earlier messages)
        //    with realistic micro horizontal jitter on frame 1
        val tableTopBefore = tableScrollNode.fetchSemanticsNode().boundsInRoot.top
        tableScrollNode.performTouchInput {
            val startX = centerX
            val startY = top + 24f
            down(Offset(startX, startY))
            advanceEventTime(8L)
            moveTo(Offset(startX + 1.8f, startY + 0.8f))
            repeat(22) { step ->
                advanceEventTime(8L)
                moveTo(Offset(startX + 1.8f, startY + 0.8f + (step + 1) * 12f))
            }
            up()
        }
        composeRule.waitForIdle()

        val tableTopAfter = runCatching {
            tableScrollNode.fetchSemanticsNode().boundsInRoot.top
        }.getOrDefault(Float.MAX_VALUE)
        assertTrue(
            "Vertical swipe over Markdown table inside ChatScreen must scroll parent LazyColumn " +
                "(tableTopBefore=$tableTopBefore, tableTopAfter=$tableTopAfter, saved=($savedScrollIndex,$savedScrollOffset))",
            tableTopAfter > tableTopBefore + 80f || savedScrollIndex < 12,
        )
    }

    @Test
    fun narrowMarkdownTable_rendersAllCellsCleanlyWithoutHorizontalOverflow() {
        val compactTable = """
            | Key | Value |
            | --- | --- |
            | Build | v1.0.4 |
            | State | Ready |
        """.trimIndent()

        composeRule.setContent {
            MidnightMintTheme {
                Box(modifier = Modifier.size(width = 360.dp, height = 320.dp)) {
                    RichMarkdown(
                        markdown = compactTable,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("v1.0.4").assertIsDisplayed()
        composeRule.onNodeWithText("Ready").assertIsDisplayed()

        val range = composeRule.onNodeWithTag("markdown_table_scroll")
            .fetchSemanticsNode()
            .config[SemanticsProperties.HorizontalScrollAxisRange]
        assertEquals(
            "Compact 2-column table should fit within 360dp viewport without horizontal overflow",
            0f,
            range.maxValue(),
            0.5f,
        )
    }

    @Test
    fun wideCodeBlock_andSwipeRightToQuote_bothWorkCleanlyWithoutAxisLock() {
        val codeAndTextSession = ChatSession(
            id = "session-code-and-quote",
            targetId = "doomie",
            agentProfileId = "doomie",
            kind = HomeItemKind.AGENT,
            title = "Doomie",
            messages = listOf(
                ChatMessage(
                    id = "msg-plain",
                    author = MessageAuthor.AGENT,
                    senderName = "Doomie",
                    text = "Swipe right on this plain message to verify quote still triggers cleanly.",
                    timestampLabel = "Today, 10:00",
                ),
                ChatMessage(
                    id = "msg-code",
                    author = MessageAuthor.AGENT,
                    senderName = "Doomie",
                    text = "```kotlin\nval veryLongDiagnosticLine = listOf(" +
                        (1..160).joinToString(", ") { "\"segment_$it\"" } +
                        ")\n```",
                    timestampLabel = "Today, 10:01",
                ),
            ),
        )

        composeRule.setContent {
            MidnightMintTheme {
                Box(modifier = Modifier.size(width = 360.dp, height = 640.dp)) {
                    ChatScreen(
                        session = codeAndTextSession,
                        onBack = {},
                        onSendMessage = { _, _ -> },
                        onSteer = {},
                        onStop = {},
                        onRespondApproval = {},
                        savedScrollPosition = 0 to 0,
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // 1. Wide code block pans horizontally with realistic multi-frame drag
        val codeScrollNode = composeRule.onNodeWithTag("markdown_code_scroll")
        codeScrollNode.performTouchInput {
            val y = centerY
            down(Offset(right - 20f, y))
            repeat(18) { step ->
                advanceEventTime(8L)
                moveTo(Offset(right - 20f - (step + 1) * 10f, y))
            }
            up()
        }
        composeRule.waitForIdle()

        val codeScrollRange = codeScrollNode.fetchSemanticsNode()
            .config[SemanticsProperties.HorizontalScrollAxisRange]
        val codeHorizontalOffset = codeScrollRange.value()
        assertTrue(
            "Wide fenced code block must pan horizontally cleanly (offset=$codeHorizontalOffset, maxValue=${codeScrollRange.maxValue()}, bounds=${codeScrollNode.fetchSemanticsNode().boundsInRoot})",
            codeHorizontalOffset > 50f,
        )
        composeRule.onNodeWithTag("quote_reply_bar").assertDoesNotExist()

        // 2. Intentional rightward swipe on a plain message still triggers quote_reply_bar
        composeRule.onNodeWithTag("chat_message_msg-plain").performTouchInput {
            val y = centerY
            down(Offset(left + 20f, y))
            repeat(20) { step ->
                advanceEventTime(8L)
                moveTo(Offset(left + 20f + (step + 1) * 20f, y))
            }
            up()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("quote_reply_bar").assertIsDisplayed()
    }
}
