package dev.hermes.android.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.LinkAnnotation
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.TimeFormatMode
import dev.hermes.android.core.model.TimestampFormat
import dev.hermes.android.core.model.ToolStep
import dev.hermes.android.core.updater.ReleaseChangelogEntry
import dev.hermes.android.data.InlineSpan
import dev.hermes.android.data.MarkdownParser
import dev.hermes.android.data.StoredSettings
import dev.hermes.android.notifications.HermesSessionService
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.chat.resolveMessageSpeaker
import dev.hermes.android.ui.components.VIDEO_EXTENSIONS
import dev.hermes.android.ui.components.buildMentionAnnotatedString
import dev.hermes.android.ui.components.findMentionMatches
import dev.hermes.android.ui.components.formatVideoDuration
import dev.hermes.android.ui.home.buildCenteredSearchExcerpt
import dev.hermes.android.ui.settings.ChangelogScreen
import dev.hermes.android.ui.settings.SettingsConnectScreen
import dev.hermes.android.ui.settings.SettingsSection
import dev.hermes.android.ui.settings.protectSlashTokensForWrap
import dev.hermes.android.ui.theme.MidnightMintTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class V100GroupAttachmentsAndMentionsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun findMentionMatches_strictlyMatchesOnlyExistingKnownKeys() {
        val known = setOf("builder", "chief", "chief of staff")

        // Non-existent @tester and @all (outside group) must NOT match
        val noGhost = findMentionMatches("Alineé a @tester y @all para hoy", known)
        assertTrue(noGhost.isEmpty())

        // Existing handles + trailing sentence punctuation + multi-word display names match cleanly
        val sample = "Habla con @builder. También avisa a @Chief of Staff"
        val valid = findMentionMatches(sample, known)
        assertEquals(2, valid.size)
        assertEquals("builder", valid[0].key)
        assertEquals("@builder", sample.substring(valid[0].start, valid[0].end))
        assertEquals("chief of staff", valid[1].key)
    }

    @Test
    fun buildMentionAnnotatedString_attachesClickableLinkOnlyForExistingAgents() {
        val accents = mapOf(
            "builder" to Color(0xFF60A5FA),
            "all" to Color(0xFF4ADE80),
        )
        val agentIds = mapOf("builder" to "builder")
        val clicked = mutableListOf<String>()

        val annotated = buildMentionAnnotatedString(
            text = "Hola @builder, @tester y @all",
            mentionAccents = accents,
            defaultAccent = Color(0xFF4ADE80),
            isDark = true,
            mentionAgentIds = agentIds,
            onMentionAgentClick = { clicked += it },
        )

        val links = annotated.getLinkAnnotations(0, annotated.length)
        assertEquals(1, links.size)
        val clickable = links[0].item as LinkAnnotation.Clickable
        assertEquals("agent_mention:builder", clickable.tag)
        assertEquals("@builder", annotated.text.substring(links[0].start, links[0].end))

        clickable.linkInteractionListener?.onClick(clickable)
        assertEquals(listOf("builder"), clicked)
    }

    @Test
    fun chatScreen_wiresExistingAgentMentionLinksAndIgnoresUnknownHandles() {
        val agents = listOf(
            AgentProfile(id = "chief", displayName = "Chief of Staff", accentHex = 0xFF60A5FA),
            AgentProfile(id = "builder", displayName = "Builder", accentHex = 0xFFA78BFA),
        )
        val session = ChatSession(
            id = "s-chief",
            kind = HomeItemKind.AGENT,
            targetId = "chief",
            title = "Chief of Staff",
            agentProfileId = "chief",
            messages = listOf(
                ChatMessage(
                    id = "m1",
                    author = MessageAuthor.AGENT,
                    text = "Ya coordiné con @builder y mencioné a @ghost_agent.",
                    timestampLabel = "03:31",
                ),
            ),
        )
        val opened = mutableListOf<String>()

        composeRule.setContent {
            MidnightMintTheme {
                ChatScreen(
                    session = session,
                    allAgents = agents,
                    onBack = {},
                    onOpenAgentChat = { opened += it },
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                )
            }
        }

        val node = composeRule.onNodeWithText("Ya coordiné con @builder y mencioné a @ghost_agent.").fetchSemanticsNode()
        val texts = node.config.getOrElse(SemanticsProperties.Text) { emptyList() }
        val rendered = texts.first()
        val links = rendered.getLinkAnnotations(0, rendered.length)
        assertEquals(1, links.size)
        val clickable = links[0].item as LinkAnnotation.Clickable
        assertEquals("agent_mention:builder", clickable.tag)
        clickable.linkInteractionListener?.onClick(clickable)
        assertEquals(listOf("builder"), opened)
    }

    @Test
    fun markdownParser_rendersInlineCodeInsideBoldWithoutRawBackticks() {
        val spans = MarkdownParser.parseInline("**movida a `TEST - Hecho y revisar`.**")
        assertEquals(
            listOf(
                InlineSpan.Bold("movida a "),
                InlineSpan.Code("TEST - Hecho y revisar", bold = true),
                InlineSpan.Bold("."),
            ),
            spans,
        )
    }

    @Test
    fun isErrorToast_flagsGenericFailureAndLimitMessages() {
        assertTrue(isErrorToast("Something went wrong. Please try again."))
        assertTrue(isErrorToast("File exceeds the 15 MB group chat attachment limit"))
        assertTrue(isErrorToast("Algo salió mal. Intenta de nuevo."))
        assertFalse(isErrorToast("Copied"))
        assertFalse(isErrorToast("Chat pinned"))
    }

    @Test
    fun videoExtensionsAndDurationFormatting_coverMp4Playback() {
        assertTrue("mp4" in VIDEO_EXTENSIONS)
        assertTrue("webm" in VIDEO_EXTENSIONS)
        assertTrue("mov" in VIDEO_EXTENSIONS)
        assertEquals("0:34", formatVideoDuration(34_000L))
        assertEquals("1:05", formatVideoDuration(65_000L))
        assertEquals("1:02:03", formatVideoDuration(3_723_000L))
    }

    @Test
    fun changelogScreen_placesGithubArrowBesideVersionWithoutFooterLink() {
        val entries = listOf(
            ReleaseChangelogEntry(
                tagName = "v0.6.11",
                title = "Doomie v0.6.11",
                bodyMarkdown = "- Borderless flat Tinta polish",
                publishedAtIso = "2026-12-14T08:00:00Z",
                htmlUrl = "https://github.com/danielbolivar/doomie/releases/tag/v0.6.11",
            ),
        )
        composeRule.setContent {
            MidnightMintTheme {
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
        composeRule.onNodeWithTag("changelog_open_github_v0.6.11").assertIsDisplayed()
        composeRule.onNodeWithText("View on GitHub").assertDoesNotExist()
    }

    @Test
    fun settingsScreen_rendersS1ServerRowInsteadOfRedundantConnectionLabel() {
        composeRule.setContent {
            MidnightMintTheme {
                SettingsConnectScreen(
                    settings = StoredSettings(),
                    connectionState = ConnectionState.Connected("hpnode.tail2858e3.ts.net", "1.0.2"),
                    availableUpdate = null,
                    updateStatusMessage = null,
                    onBack = {},
                    onOpenConnect = {},
                    onOpenQrScanner = {},
                    onDisconnect = {},
                    onTogglePrivateNotifications = {},
                    onSetCapabilityEnabled = { _, _ -> },
                    onCheckUpdates = {},
                    onOpenUpdateSheet = {},
                )
            }
        }
        composeRule.onNodeWithTag("settings_manage_connection_button").assertIsDisplayed()
        composeRule.onNodeWithText("Server").assertIsDisplayed()
        composeRule.onNodeWithText("Connected").assertIsDisplayed()
    }

    @Test
    fun timestampFormat_convertsCleanlyBetween12HourAnd24HourClock() {
        assertEquals("2:35 PM", TimestampFormat.formatForDisplay("14:35", use24Hour = false))
        assertEquals("12:05 AM", TimestampFormat.formatForDisplay("00:05", use24Hour = false))
        assertEquals("12:30 PM", TimestampFormat.formatForDisplay("12:30", use24Hour = false))
        assertEquals("Dec 13, 6:03 PM", TimestampFormat.formatForDisplay("Dec 13, 18:03", use24Hour = false))
        assertEquals("14:35", TimestampFormat.formatForDisplay("2:35 PM", use24Hour = true))
        assertEquals("00:05", TimestampFormat.formatForDisplay("12:05 AM", use24Hour = true))
        assertEquals("Dec 13, 18:03", TimestampFormat.formatForDisplay("Dec 13, 6:03 PM", use24Hour = true))
        assertEquals("Yesterday", TimestampFormat.formatForDisplay("Yesterday", use24Hour = false))
        assertEquals("6:03 PM", TimestampFormat.extractDisplayClockTime("Dec 13, 18:03", use24Hour = false))
        assertEquals("18:03", TimestampFormat.extractDisplayClockTime("Dec 13, 6:03 PM", use24Hour = true))

        val ms24 = TimestampFormat.parseEpochMillis("Dec 13, 18:03")
        val ms12 = TimestampFormat.parseEpochMillis("Dec 13, 6:03 PM")
        assertEquals(ms24, ms12)
    }

    @Test
    fun settingsAppearance_rendersSmooth12hAnd24hTimeFormatSelector() {
        var selected: TimeFormatMode? = null
        composeRule.setContent {
            MidnightMintTheme {
                SettingsConnectScreen(
                    settings = StoredSettings(timeFormatMode = TimeFormatMode.TWENTY_FOUR_HOUR),
                    connectionState = ConnectionState.Connected("hpnode.tail2858e3.ts.net", "1.0.2"),
                    availableUpdate = null,
                    updateStatusMessage = null,
                    initialSection = SettingsSection.APPEARANCE,
                    onBack = {},
                    onOpenConnect = {},
                    onOpenQrScanner = {},
                    onDisconnect = {},
                    onTogglePrivateNotifications = {},
                    onSetCapabilityEnabled = { _, _ -> },
                    onSetTimeFormatMode = { selected = it },
                    onCheckUpdates = {},
                    onOpenUpdateSheet = {},
                )
            }
        }
        composeRule.onNodeWithTag("settings_time_format_12h").assertIsDisplayed().performClick()
        assertEquals(TimeFormatMode.TWELVE_HOUR, selected)
    }

    @Test
    fun chatScreen_enablesAtMentionAutocompleteInDirect1to1AgentChats() {
        val agents = listOf(
            AgentProfile(id = "chief", displayName = "Chief of Staff", accentHex = 0xFF60A5FA),
            AgentProfile(id = "builder", displayName = "Builder", accentHex = 0xFFA78BFA),
        )
        val session = ChatSession(
            id = "s-chief",
            kind = HomeItemKind.AGENT,
            targetId = "chief",
            title = "Chief of Staff",
            agentProfileId = "chief",
        )
        composeRule.setContent {
            MidnightMintTheme {
                ChatScreen(
                    session = session,
                    allAgents = agents,
                    onBack = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                )
            }
        }
        composeRule.onNodeWithTag("chat_composer_input").performTextInput("Revisa con @buil")
        composeRule.onNodeWithTag("mention_picker").assertIsDisplayed()
        composeRule.onNodeWithText("Builder").assertIsDisplayed()
    }

    @Test
    fun chatScreen_doesNotDuplicateStreamingIndicatorWhenUserOutboxSitsBelowActiveAgentTurn() {
        val session = ChatSession(
            id = "s-chief",
            kind = HomeItemKind.AGENT,
            targetId = "chief",
            title = "Chief of Staff",
            agentProfileId = "chief",
            isStreaming = true,
            activeToolLabel = "terminal",
            messages = listOf(
                ChatMessage(
                    id = "live-1",
                    author = MessageAuthor.AGENT,
                    text = "",
                    timestampLabel = "04:46",
                    isStreaming = true,
                    toolSteps = listOf(ToolStep(id = "t1", name = "terminal", isRunning = true)),
                ),
                ChatMessage(
                    id = "u-failed",
                    author = MessageAuthor.USER,
                    text = "Nota fallida",
                    timestampLabel = "04:47",
                ),
            ),
        )
        composeRule.setContent {
            MidnightMintTheme {
                ChatScreen(
                    session = session,
                    onBack = {},
                    onSendMessage = { _, _ -> },
                    onSteer = {},
                    onStop = {},
                    onRespondApproval = {},
                )
            }
        }
        composeRule.onNodeWithTag("streaming_thinking_indicator").assertDoesNotExist()
    }

    @Test
    fun bug01_resolveMessageSpeakerUsesActiveAgentSilhouetteAndColorForHistorical1to1Messages() {
        val tester = AgentProfile(
            id = "tester",
            displayName = "Tester",
            accentHex = 0xFF9333EA,
            visorHex = 0xFFF4EFE6,
            buddyShape = BuddyShape.DIAMOND,
        )
        val session = ChatSession(
            id = "s-tester",
            kind = HomeItemKind.AGENT,
            targetId = "tester",
            title = "Tester",
            agentProfileId = "tester",
        )
        val historicalMsg = ChatMessage(
            id = "h-1",
            author = MessageAuthor.AGENT,
            text = "All checks passed.",
            timestampLabel = "03:40",
            senderId = "",
            senderName = "",
            senderAccentHex = 0xFF60A5FA, // default sky-blue fallback must NOT win
        )
        val resolved = resolveMessageSpeaker(
            msg = historicalMsg,
            session = session,
            allAgents = listOf(tester),
            activeAgent = tester,
            activeAgentShape = tester.buddyShape,
        )
        assertEquals(Color(0xFF9333EA), resolved.color)
        assertEquals(Color(0xFFF4EFE6), resolved.visorColor)
        assertEquals(BuddyShape.DIAMOND, resolved.shape)
        assertEquals("Tester", resolved.name)
    }

    @Test
    fun bug02_markdownParserHandlesBoldAndItalicInlineCodeAndBacktickWrappedMentions() {
        val spans = MarkdownParser.parseInline("Use **`TEXT`** and *`code`* plus `@builder` now")
        val rendered = spans.joinToString("") { span ->
            when (span) {
                is InlineSpan.Text -> span.text
                is InlineSpan.Bold -> span.text
                is InlineSpan.Italic -> span.text
                is InlineSpan.Strikethrough -> span.text
                is InlineSpan.Code -> span.text
                is InlineSpan.Link -> span.label
            }
        }
        assertFalse("No raw backticks should remain: $rendered", '`' in rendered)
        assertTrue(spans.any { it is InlineSpan.Code && it.bold && it.text == "TEXT" })
        assertTrue(spans.any { it is InlineSpan.Code && it.text == "@builder" })

        val annotated = buildMentionAnnotatedString(
            text = "Ping `@builder` please",
            mentionAccents = mapOf("builder" to Color(0xFF60A5FA)),
            defaultAccent = Color(0xFF60A5FA),
            isDark = true,
            mentionAgentIds = mapOf("builder" to "builder"),
            onMentionAgentClick = {},
        )
        assertFalse("Flanking backticks around @mention must be stripped", '`' in annotated.text)
        assertTrue("@builder should remain clickable", annotated.getLinkAnnotations(0, annotated.length).isNotEmpty())
    }

    @Test
    fun bug03_buildCenteredSearchExcerptCentersAroundDeepMatch() {
        val longBody = "Introductory text discussing project planning, release cadence, architecture notes, " +
            "and team velocity across several sprints before mentioning the new kanban board integration " +
            "and trailing details."
        val excerpt = buildCenteredSearchExcerpt(longBody, "kanban", leadingChars = 34)
        assertTrue("Excerpt should include matched term: $excerpt", excerpt.contains("kanban", ignoreCase = true))
        assertTrue("Deep match should start with ellipsis: $excerpt", excerpt.startsWith("…"))
    }

    @Test
    fun bug04_hermesSessionServiceOverridesOnTimeoutForAndroid15Safety() {
        val singleArg = HermesSessionService::class.java.getDeclaredMethod("onTimeout", Int::class.javaPrimitiveType)
        val twoArg = HermesSessionService::class.java.getDeclaredMethod(
            "onTimeout",
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
        )
        assertEquals(HermesSessionService::class.java, singleArg.declaringClass)
        assertEquals(HermesSessionService::class.java, twoArg.declaringClass)
    }

    @Test
    fun ux01_appearanceSettingsShowsThemeCopyAndFullBleedAppIconLazyRow() {
        composeRule.setContent {
            MidnightMintTheme {
                SettingsConnectScreen(
                    settings = StoredSettings(),
                    connectionState = ConnectionState.Connected("hpnode.tail2858e3.ts.net", "1.0.2"),
                    availableUpdate = null,
                    updateStatusMessage = null,
                    initialSection = SettingsSection.APPEARANCE,
                    onBack = {},
                    onOpenConnect = {},
                    onOpenQrScanner = {},
                    onDisconnect = {},
                    onTogglePrivateNotifications = {},
                    onSetCapabilityEnabled = { _, _ -> },
                    onCheckUpdates = {},
                    onOpenUpdateSheet = {},
                )
            }
        }
        composeRule.onNodeWithText("Theme").assertIsDisplayed()
        composeRule.onNodeWithText("Match system or pick a theme").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_app_icon_row").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun ux04_changelogFormatsDateAndTimeAndProtectsSlashTokensFromOrphanWrap() {
        val iso = "2026-12-14T03:47:00Z"
        val formatted24 = TimestampFormat.formatDateAndTime(iso, zoneId = java.time.ZoneOffset.UTC, use24Hour = true)
        val formatted12 = TimestampFormat.formatDateAndTime(iso, zoneId = java.time.ZoneOffset.UTC, use24Hour = false)
        assertEquals("Dec 14, 03:47", formatted24)
        assertEquals("Dec 14, 3:47 AM", formatted12)

        val protected = protectSlashTokensForWrap("Type /kanban to pick a card or `/clear` to reset.")
        assertTrue(protected.contains("/\u2060kanban"))
        assertTrue(protected.contains("`/\u2060clear`"))
    }
}
