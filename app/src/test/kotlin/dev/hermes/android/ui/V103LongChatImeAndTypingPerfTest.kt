package dev.hermes.android.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.hermes.android.core.database.HermesLocalCache
import dev.hermes.android.core.model.ChatAttachment
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.protocol.HermesGatewayClient
import dev.hermes.android.data.HermesRepository
import dev.hermes.android.data.MarkdownParser
import dev.hermes.android.data.PreferencesStore
import dev.hermes.android.security.InMemoryTokenVault
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.chat.ChatTimelineItem
import dev.hermes.android.ui.chat.collectSessionGalleryItems
import dev.hermes.android.ui.chat.computeChatMessagesDerivedState
import dev.hermes.android.ui.theme.MidnightMintTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

@RunWith(RobolectricTestRunner::class)
class V103LongChatImeAndTypingPerfTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun markdownLruCache_hitsWithZeroReparsingAndPreservesIdentityAcross500Messages() {
        MarkdownParser.clearCacheForTesting()

        val sampleMarkdown = """
            ## Executive Brief
            
            - Item **one** with `inline_code`
            - Item *two* with [docs](https://example.com)
            
            ```kotlin
            fun fast() = 42
            ```
        """.trimIndent()

        assertEquals(
            "msg-42:${sampleMarkdown.length}:${sampleMarkdown.hashCode()}",
            MarkdownParser.cacheKeyFor("msg-42", sampleMarkdown),
        )

        val first = MarkdownParser.parseImmutable(sampleMarkdown, messageId = "msg-42")
        assertEquals(1, MarkdownParser.parseExecutionCount)
        assertEquals(0, MarkdownParser.cacheHitCount)

        // Repeated lookups (e.g., viewport resize on IME open/close or LazyColumn item re-bind)
        // must hit cache in O(1) with ZERO re-parsing and identical ImmutableMarkdownBlocks reference.
        repeat(25) {
            val repeated = MarkdownParser.parseImmutable(sampleMarkdown, messageId = "msg-42")
            assertSame("Expected identical cached ImmutableMarkdownBlocks reference", first, repeated)
        }
        assertEquals("Cache hits must not trigger additional parses", 1, MarkdownParser.parseExecutionCount)
        assertEquals(25, MarkdownParser.cacheHitCount)

        // Modified text for the same messageId produces a new cache key and re-parses cleanly
        val updated = MarkdownParser.parseImmutable("$sampleMarkdown\n\nAppended line.", messageId = "msg-42")
        assertNotSame(first, updated)
        assertEquals(2, MarkdownParser.parseExecutionCount)

        // 500 distinct messages all stay hot inside the 512-entry LRU window
        MarkdownParser.clearCacheForTesting()
        val corpus = (1..500).map { idx ->
            "m-$idx" to "### Brief #$idx\n\nSummary for turn **$idx** with `metric_$idx`."
        }
        val initialResults = corpus.map { (id, md) -> MarkdownParser.parseImmutable(md, messageId = id) }
        assertEquals(500, MarkdownParser.parseExecutionCount)
        assertEquals(0, MarkdownParser.cacheHitCount)

        // Re-visiting all 500 messages produces 500/500 cache hits and ZERO additional parses
        corpus.forEachIndexed { idx, (id, md) ->
            val hit = MarkdownParser.parseImmutable(md, messageId = id)
            assertSame(initialResults[idx], hit)
        }
        assertEquals(500, MarkdownParser.parseExecutionCount)
        assertEquals(500, MarkdownParser.cacheHitCount)
    }

    @Test
    fun computeChatMessagesDerivedState_andGalleryFastPath_scaleCleanlyAcross600Messages() {
        MarkdownParser.clearCacheForTesting()

        val messages = buildList {
            for (i in 1..600) {
                val day = when {
                    i <= 200 -> "May 10, 09:${(i % 60).toString().padStart(2, '0')}"
                    i <= 400 -> "Yesterday, 14:${(i % 60).toString().padStart(2, '0')}"
                    else -> "Today, 18:${(i % 60).toString().padStart(2, '0')}"
                }
                val isUser = i % 2 == 1
                add(
                    ChatMessage(
                        id = "long-$i",
                        author = if (isUser) MessageAuthor.USER else MessageAuthor.AGENT,
                        senderName = if (isUser) "" else "Chief of Staff",
                        text = if (isUser) {
                            "Follow-up question #$i about roadmap priorities"
                        } else {
                            "**Update #$i**: All KPIs are green with `0` regressions."
                        },
                        timestampLabel = day,
                        isSteer = i == 599,
                        isPendingSend = i == 599,
                    ),
                )
            }
        }

        val derived = computeChatMessagesDerivedState(
            messages = messages,
            includeSilentReceipts = false,
            todayDateLabel = "Today",
            yesterdayDateLabel = "Yesterday",
            sessionKind = HomeItemKind.AGENT,
            agentProfileId = "cos",
        )

        assertEquals(600, derived.timeline.items.size)
        assertFalse(derived.hasStreamingAgentMessage)
        assertEquals(1, derived.queuedSteers.size)
        assertEquals("long-599", derived.queuedSteers.single().id)
        assertEquals("long-600", derived.lastMessage?.id)
        assertEquals(0, derived.messageIndexById["long-1"])
        assertEquals(599, derived.messageIndexById["long-600"])
        assertEquals(599, derived.timelineIndexByMessageId["long-600"])
        assertTrue(derived.showDayDividerAt[0])
        assertTrue(derived.showDayDividerAt[200])
        assertTrue(derived.showDayDividerAt[400])
        assertFalse(derived.showDayDividerAt[401])
        assertTrue(derived.isFirstInAgentRunAt[1])
        assertEquals("long-1", (derived.timeline.items[0] as ChatTimelineItem.MessageItem).message.id)

        // Gallery collector must NOT invoke MarkdownParser.parse on 600 text-only messages!
        val galleryEmpty = collectSessionGalleryItems(
            messages = messages,
            userSenderLabel = "You",
            defaultAgentLabel = "Chief of Staff",
        )
        assertTrue(galleryEmpty.isEmpty())
        assertEquals(
            "collectSessionGalleryItems must skip Markdown parsing for messages without images",
            0,
            MarkdownParser.parseExecutionCount,
        )

        // Adding one message with an image attachment collects ONLY that image without parsing other 600
        val withOneImage = messages + ChatMessage(
            id = "long-601",
            author = MessageAuthor.USER,
            text = "Here is the chart",
            timestampLabel = "Today, 18:59",
            attachments = listOf(
                ChatAttachment(
                    id = "att-img-1",
                    name = "chart.png",
                    mimeType = "image/png",
                    sizeBytes = 1024L,
                    isImage = true,
                    previewUri = "content://chart/1",
                ),
            ),
        )
        val galleryOne = collectSessionGalleryItems(
            messages = withOneImage,
            userSenderLabel = "You",
            defaultAgentLabel = "Chief of Staff",
        )
        assertEquals(1, galleryOne.size)
        assertEquals("content://chart/1", galleryOne.single().imageSource)
        assertEquals("Here is the chart", galleryOne.single().captionText)
        assertEquals(0, MarkdownParser.parseExecutionCount)
    }

    @Test
    fun typingIn550MessageConversation_doesNotReparseVisibleMarkdownOrBlockSend() {
        MarkdownParser.clearCacheForTesting()

        val longMessages = (1..550).map { idx ->
            val isUser = idx % 2 == 1
            ChatMessage(
                id = "cos-$idx",
                author = if (isUser) MessageAuthor.USER else MessageAuthor.AGENT,
                senderName = if (isUser) "" else "Chief of Staff",
                text = if (isUser) {
                    "Check status item #$idx"
                } else {
                    "### Status #$idx\n\nCompleted **task $idx** (`ok`)."
                },
                timestampLabel = "10:${(idx % 60).toString().padStart(2, '0')}",
            )
        }
        val sentMessages = mutableListOf<String>()
        val draftCallbacks = mutableListOf<String>()
        var sessionState by mutableStateOf(
            ChatSession(
                id = "s-cos-long",
                targetId = "cos",
                kind = HomeItemKind.AGENT,
                title = "Chief of Staff",
                agentProfileId = "cos",
                messages = longMessages,
            ),
        )

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ChatScreen(
                    session = sessionState,
                    onBack = {},
                    onSendMessage = { text, _ ->
                        sentMessages += text
                        sessionState = sessionState.copy(
                            messages = sessionState.messages + ChatMessage(
                                id = "cos-sent-${sentMessages.size}",
                                author = MessageAuthor.USER,
                                text = text,
                                timestampLabel = "11:00",
                            ),
                        )
                    },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                    onDraftChanged = { draftCallbacks += it },
                )
            }
        }
        composeRule.waitForIdle()

        // Option 3 header renders cleanly with zero top/bottom chat edge fade gradients
        composeRule.onNodeWithTag("top_app_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_top_edge_fade").assertDoesNotExist()
        composeRule.onNodeWithTag("chat_bottom_edge_fade").assertDoesNotExist()

        val parsesAfterInitialRender = MarkdownParser.parseExecutionCount
        assertTrue(
            "Initial render of 550-message chat should only parse visible tail messages, parsed=$parsesAfterInitialRender",
            parsesAfterInitialRender in 1..40,
        )

        // Rapid typing in the composer must NEVER re-parse visible Markdown or synchronously flush drafts
        composeRule.onNodeWithTag("chat_composer_input").performTextInput("Quick ")
        composeRule.onNodeWithTag("chat_composer_input").performTextInput("follow-up ")
        composeRule.onNodeWithTag("chat_composer_input").performTextInput("on Q3")
        composeRule.waitForIdle()

        assertEquals(
            "Typing in composer must cause ZERO Markdown re-parses in a 550-message thread",
            parsesAfterInitialRender,
            MarkdownParser.parseExecutionCount,
        )
        assertTrue(
            "Draft persistence must be debounced rather than firing synchronously on every keystroke",
            draftCallbacks.isEmpty(),
        )

        // Sending still works cleanly at the bottom of the 550-message thread
        composeRule.onNodeWithTag("send_button").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("Quick follow-up on Q3"), sentMessages)
        composeRule.onNodeWithText("Quick follow-up on Q3").assertIsDisplayed()
    }

    @Test
    fun saveDraft_isDebouncedOffMainThreadAndNeverEmitsAppUiStateWhileTypingInActiveChat() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val dataStore = PreferenceDataStoreFactory.create(
            produceFile = { File(tempFolder.newFolder("ds-draft"), "prefs.preferences_pb") },
        )
        val prefs = PreferencesStore(dataStore)
        val repo = HermesRepository(
            context = context,
            prefs = prefs,
            tokenVault = InMemoryTokenVault(),
            localCache = HermesLocalCache(context),
            gateway = HermesGatewayClient(),
        )
        try {
            val start = System.currentTimeMillis()
            while (!repo.state.value.isHydrated && System.currentTimeMillis() - start < 5_000L) {
                delay(20L)
            }
            assertTrue("Repository should hydrate", repo.state.value.isHydrated)

            val sessionKey = "agent:cos"
            repo.setActiveChatSessionKey(sessionKey)
            delay(100L)

            var uiStateEmissionsDuringTyping = 0
            val collector = launch {
                var first = true
                repo.state.collect {
                    if (first) {
                        first = false
                    } else {
                        uiStateEmissionsDuringTyping++
                    }
                }
            }
            delay(50L)

            // Simulate rapid debounced draft saves while typing in an active long conversation
            repo.saveDraft(sessionKey, "Draft 1")
            repo.saveDraft(sessionKey, "Draft 12")
            repo.saveDraft(sessionKey, "Draft 123 final")

            // Immediately visible via getSessionDraft & isolated sessionDrafts flow
            assertEquals("Draft 123 final", repo.getSessionDraft(sessionKey))
            assertEquals("Draft 123 final", repo.sessionDrafts.value[sessionKey])

            // Wait past DataStore debounce + disk write echo
            delay(HermesRepository.DRAFT_PERSIST_DEBOUNCE_MS + 350L)

            assertEquals(
                "saveDraft (and its DataStore write-back) must emit ZERO AppUiState updates while active chat is open",
                0,
                uiStateEmissionsDuringTyping,
            )
            collector.cancel()

            // Leaving the chat flushes the live draft into AppUiState so Home screen shows Draft preview
            repo.setActiveChatSessionKey(null)
            assertEquals("Draft 123 final", repo.state.value.settings.sessionDrafts[sessionKey])
        } finally {
            repo.close()
        }
    }
}
