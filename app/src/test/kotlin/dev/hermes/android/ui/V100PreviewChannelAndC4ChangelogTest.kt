package dev.hermes.android.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.core.updater.ReleaseChangelogEntry
import dev.hermes.android.ui.settings.ChangelogScreen
import dev.hermes.android.ui.theme.MidnightMintTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class V100PreviewChannelAndC4ChangelogTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleEntries = listOf(
        ReleaseChangelogEntry(
            tagName = "v1.0.0",
            title = "Doomie v1.0.0",
            publishedAtIso = "2026-12-14T18:00:00Z",
            bodyMarkdown = "- Clean Tinta polish",
            htmlUrl = "https://github.com/Daniel1229/hermes-android/releases/tag/v1.0.0",
            isPreview = false,
        ),
    )

    @Test
    fun stableChangelog_keepsZeroNoiseByDefaultAndUnlocksPreviewAfter5VersionTaps() {
        var installClicks = 0
        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.DARK) {
                ChangelogScreen(
                    entries = sampleEntries,
                    isLoading = false,
                    errorMessage = null,
                    availableUpdate = null,
                    isPreviewBuild = false,
                    onBack = {},
                    onRefresh = {},
                    onCheckUpdates = {},
                    onOpenUpdateSheet = {},
                    onInstallPreview = { installClicks += 1 },
                )
            }
        }
        composeRule.waitForIdle()

        // Default Stable state: zero noise, no Preview badge, no unlocked card yet
        assertEquals(0, composeRule.onAllNodesWithTag("changelog_preview_badge").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("changelog_preview_card").fetchSemanticsNodes().size)

        // 4 taps on version subtitle keep card hidden; 5th tap unlocks C4 side-by-side Preview card
        repeat(4) {
            composeRule.onNodeWithTag("changelog_version_subtitle").performClick()
        }
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("changelog_preview_card").fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("changelog_version_subtitle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("changelog_list").performScrollToKey("changelog-channel-footer")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("changelog_preview_card").assertIsDisplayed()
        composeRule.onNodeWithText("Try Doomie Preview").assertIsDisplayed()
        composeRule.onNodeWithText("Installs side-by-side as a separate app. Your Stable Doomie stays untouched.").assertIsDisplayed()
        composeRule.onNodeWithTag("changelog_install_preview_button").performClick()
        assertEquals(1, installClicks)
    }

    @Test
    fun stableChangelog_earlyAccessLinkUnlocksPreviewCard() {
        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.LIGHT) {
                ChangelogScreen(
                    entries = sampleEntries,
                    isLoading = false,
                    errorMessage = null,
                    availableUpdate = null,
                    isPreviewBuild = false,
                    onBack = {},
                    onRefresh = {},
                    onCheckUpdates = {},
                    onOpenUpdateSheet = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("changelog_list").performScrollToKey("changelog-channel-footer")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("changelog_early_access_link").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("changelog_preview_card").assertIsDisplayed()
    }

    @Test
    fun previewChangelog_displaysSubtlePreviewBadgeAndCalmFooterNote() {
        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.DARK) {
                ChangelogScreen(
                    entries = sampleEntries,
                    isLoading = false,
                    errorMessage = null,
                    availableUpdate = null,
                    isPreviewBuild = true,
                    onBack = {},
                    onRefresh = {},
                    onCheckUpdates = {},
                    onOpenUpdateSheet = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("changelog_preview_badge").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("changelog_early_access_link").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("changelog_preview_card").fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("changelog_list").performScrollToKey("changelog-channel-footer")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("changelog_preview_footer_note").assertIsDisplayed()
        composeRule.onNodeWithText("Side-by-side preview · Uninstall anytime without touching Doomie").assertIsDisplayed()
    }
}
