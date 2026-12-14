package dev.hermes.android.ui

import android.Manifest
import android.content.ComponentName
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import dev.hermes.android.MainActivity
import dev.hermes.android.R
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.core.updater.ReleaseChangelogEntry
import dev.hermes.android.data.InlineSpan
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.chat.ViewportShrinkScrollAction
import dev.hermes.android.ui.chat.shouldAutoScrollOnViewportShrink
import dev.hermes.android.ui.components.AgentAvatar
import dev.hermes.android.ui.components.INLINE_CODE_BG_TAG
import dev.hermes.android.ui.components.buildInlineAnnotatedString
import dev.hermes.android.ui.components.computeVisibleInlineCodeLineSlices
import dev.hermes.android.ui.settings.ChangelogScreen
import dev.hermes.android.ui.theme.MidnightMintTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class V100Preview4PerformanceAndPolishTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun mainActivity_handlesUiModeConfigChange_soCircularRevealIsNeverKilled() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val info = context.packageManager.getActivityInfo(
            ComponentName(context, MainActivity::class.java),
            PackageManager.GET_META_DATA,
        )
        assertTrue(
            "MainActivity must declare android:configChanges=\"uiMode\" so setApplicationNightMode() never destroys the 480ms circular reveal",
            (info.configChanges and ActivityInfo.CONFIG_UI_MODE) != 0,
        )
    }

    @Test
    fun inlineCodeSlices_skipLeadingWrappedLineWithNoVisibleGlyphs_rem02() {
        // Simulate a line wrap where offset 10..11 is trailing space on line 0 (visibleEnd = 10)
        // and the actual code token "foo_bar" sits on line 1 (offsets 11..17).
        val raw = "prefix    \u200Afoo_bar tail"
        val slices = computeVisibleInlineCodeLineSlices(
            rawText = raw,
            rangeStart = 10,
            rangeEndExclusive = 18,
            lineForOffset = { off -> if (off <= 10) 0 else 1 },
            lineStart = { line -> if (line == 0) 0 else 11 },
            lineVisibleEndExclusive = { line -> if (line == 0) 10 else raw.length },
        )
        assertEquals(1, slices.size)
        assertEquals(1, slices[0].line)
        assertEquals(11, slices[0].startOffset)
        assertEquals(17, slices[0].endOffset)
        assertEquals("foo_bar", raw.substring(slices[0].startOffset, slices[0].endOffset + 1))
    }

    @Test
    fun inlineCodeSlices_returnsEmptyForWhitespaceOnlyRange_rem02() {
        val raw = "hello \u200A   world"
        val slices = computeVisibleInlineCodeLineSlices(
            rawText = raw,
            rangeStart = 5,
            rangeEndExclusive = 10,
            lineForOffset = { 0 },
            lineStart = { 0 },
            lineVisibleEndExclusive = { raw.length },
        )
        assertTrue(slices.isEmpty())
    }

    @Test
    fun buildInlineAnnotatedString_keepsHairSpacesOutsideInlineCodeBgTag_rem02() {
        var taggedSubstrings = emptyList<String>()
        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.DARK) {
                val annotated = buildInlineAnnotatedString(
                    spans = listOf(
                        InlineSpan.Text("Run "),
                        InlineSpan.Code("gradlew lintDebug"),
                        InlineSpan.Text(" now."),
                    ),
                )
                taggedSubstrings = annotated
                    .getStringAnnotations(INLINE_CODE_BG_TAG, 0, annotated.length)
                    .map { annotated.text.substring(it.start, it.end) }
            }
        }
        composeRule.waitForIdle()
        assertEquals(listOf("gradlew lintDebug"), taggedSubstrings)
    }

    @Test
    fun staticAgentAvatar_rendersCleanlyWithoutInfiniteAnimations() {
        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.DARK) {
                AgentAvatar(
                    mood = BuddyMood.IDLE,
                    buddyShape = BuddyShape.CAT,
                    animationSeed = "winpos-static",
                    animate = false,
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun changelogScreen_displaysFullPreviewVersionTagWithoutSpacerTruncation_rem01() {
        val previewEntry = ReleaseChangelogEntry(
            tagName = "v1.0.0-preview.4",
            title = "Doomie v1.0.0-preview.4",
            bodyMarkdown = "- 120Hz Chat scroll & circular reveal fix",
            publishedAtIso = "2026-12-14T23:00:00Z",
            htmlUrl = "https://github.com/danielbolivar/doomie/releases/tag/v1.0.0-preview.4",
            isPreview = true,
        )
        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.DARK) {
                ChangelogScreen(
                    entries = listOf(previewEntry),
                    isLoading = false,
                    errorMessage = null,
                    availableUpdate = null,
                    updateStatusMessage = null,
                    onBack = {},
                    onRefresh = {},
                    onCheckUpdates = {},
                    onOpenUpdateSheet = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("changelog_open_github_v1.0.0-preview.4").assertIsDisplayed()
        composeRule.onNodeWithText("v1.0.0-preview.4").assertIsDisplayed()
    }

    @Test
    fun backgroundSyncDescriptions_haveNoDanglingMiddot_rem05() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val quiet = context.getString(R.string.settings_sync_quiet_desc)
        val live = context.getString(R.string.settings_sync_live_desc)
        assertFalse("Quiet sync description should not contain middot: $quiet", quiet.contains('·'))
        assertFalse("Live sync description should not contain middot: $live", live.contains('·'))
    }

    @Test
    fun viewportShrinkScrollGuard_neverInterruptsActiveScrollOrVoiceRecording() {
        assertEquals(
            ViewportShrinkScrollAction.NONE,
            shouldAutoScrollOnViewportShrink(
                isScrollInProgress = true,
                isDictating = false,
                shrinkPx = 600,
                stickToBottom = true,
            ),
        )
        assertEquals(
            ViewportShrinkScrollAction.NONE,
            shouldAutoScrollOnViewportShrink(
                isScrollInProgress = false,
                isDictating = true,
                shrinkPx = 600,
                stickToBottom = true,
            ),
        )
        assertEquals(
            ViewportShrinkScrollAction.NONE,
            shouldAutoScrollOnViewportShrink(
                isScrollInProgress = false,
                isDictating = false,
                shrinkPx = 12,
                stickToBottom = true,
            ),
        )
        assertEquals(
            ViewportShrinkScrollAction.SCROLL_TO_BOTTOM,
            shouldAutoScrollOnViewportShrink(
                isScrollInProgress = false,
                isDictating = false,
                shrinkPx = 540,
                stickToBottom = true,
            ),
        )
        assertEquals(
            ViewportShrinkScrollAction.COMPENSATE_BY_DELTA,
            shouldAutoScrollOnViewportShrink(
                isScrollInProgress = false,
                isDictating = false,
                shrinkPx = 540,
                stickToBottom = false,
            ),
        )
    }

    @Test
    fun startingVoiceRecording_doesNotAutoHideSoftKeyboardAndPreservesImeSession() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        var hideCount = 0
        var started = false
        val fakeKeyboard = object : SoftwareKeyboardController {
            override fun show() = Unit
            override fun hide() {
                hideCount += 1
            }
        }
        composeRule.setContent {
            CompositionLocalProvider(LocalSoftwareKeyboardController provides fakeKeyboard) {
                MidnightMintTheme(themeMode = ThemeMode.DARK) {
                    ChatScreen(
                        session = ChatSession(
                            id = "s-voice-ime",
                            kind = HomeItemKind.AGENT,
                            targetId = "chief",
                            title = "Chief of Staff",
                            subtitle = "Ready",
                        ),
                        onBack = {},
                        onSendMessage = { _, _ -> },
                        onSteer = {},
                        onStop = {},
                        onRespondApproval = {},
                        onStartDictation = { started = true },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("composer_mic_button").performClick()
        composeRule.waitForIdle()
        assertTrue("Voice recording should start on mic tap", started)
        assertEquals(
            "Soft keyboard must NOT auto-hide when starting voice recording",
            0,
            hideCount,
        )
        // Composer input must remain mounted and editable (readOnly=false) so Compose never stops IME input
        val semanticsNode = composeRule.onNodeWithTag("chat_composer_input").fetchSemanticsNode()
        assertTrue(
            "Composer BasicTextField must stay editable (readOnly=false) so IME stays open while recording",
            semanticsNode.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.IsEditable) { true } == true,
        )
    }
}
