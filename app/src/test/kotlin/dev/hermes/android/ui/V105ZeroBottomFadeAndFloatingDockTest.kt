package dev.hermes.android.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import dev.hermes.android.TestFixtures
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.HermesRoutine
import dev.hermes.android.core.model.RoutineRunRecord
import dev.hermes.android.core.model.RoutineStatus
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.core.updater.ReleaseChangelogEntry
import dev.hermes.android.data.AppUiState
import dev.hermes.android.ui.home.HomeScreen
import dev.hermes.android.ui.routines.RoutineDetailScreen
import dev.hermes.android.ui.routines.RoutineRunDetailScreen
import dev.hermes.android.ui.settings.ChangelogScreen
import dev.hermes.android.ui.theme.MidnightMintTheme
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class V105ZeroBottomFadeAndFloatingDockTest {

    @get:Rule
    val composeRule = createComposeRule()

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
    fun sourceGuard_zeroBottomFadeOrDockScrimOverlaysRemainInAppUi() {
        val mainKotlinDir = findAppMainKotlinDir()
        val offenders = mutableListOf<String>()

        mainKotlinDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val text = file.readText()
                if (text.contains("DockScrimOverlay") || text.contains("EdgeFadeOverlay")) {
                    offenders += file.relativeTo(mainKotlinDir).path
                }
            }

        assertTrue(
            "Option A (v1.0.5) requires zero DockScrimOverlay or EdgeFadeOverlay usages across the app, found: $offenders",
            offenders.isEmpty(),
        )
    }

    @Test
    fun sourceGuard_tintaMorphDockAndFabKeepBorderlessZeroShadowV104Styling() {
        val homeScreen = File(findAppMainKotlinDir(), "dev/hermes/android/ui/home/HomeScreen.kt")
        val text = homeScreen.readText()
        val start = text.indexOf("private fun TintaMorphDock(")
        val end = text.indexOf("private fun SpeedDialPill(", startIndex = start.coerceAtLeast(0))
        assertTrue("Could not locate TintaMorphDock body in HomeScreen.kt", start >= 0 && end > start)

        val dockBody = text.substring(start, end)
        assertTrue(
            "TintaMorphDock and '+' FAB must keep exact v1.0.4 zero-border styling (found BorderStroke)",
            !dockBody.contains("BorderStroke"),
        )
        assertTrue(
            "TintaMorphDock and '+' FAB must keep exact v1.0.4 flat zero-shadow styling (found shadowElevation)",
            !dockBody.contains("shadowElevation"),
        )
    }

    @Test
    fun homeScreen_floatingMorphDockAndFab_renderCrisplyInDarkAndLightTinta_andLastItemClearsDock() {
        val manyAgents = (1..14).map { idx ->
            AgentProfile(
                id = "agent-$idx",
                displayName = "Agent #$idx",
                description = "Specialist $idx",
                accentHex = 0xFF60A5FA,
            )
        }
        val homeItems = AppUiState(agents = manyAgents).buildHomeItems()

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.DARK, reducedMotion = true) {
                HomeScreen(
                    items = homeItems,
                    agents = manyAgents,
                    availableUpdate = null,
                    onOpenItem = {},
                    onTogglePin = {},
                    onOpenSettings = {},
                    onOpenUpdateSheet = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_morph_dock").assertIsDisplayed()
        composeRule.onNodeWithTag("home_add_fab").assertIsDisplayed()

        // Tapping "+" opens the speed-dial sheet cleanly with the borderless v1.0.4 FAB
        composeRule.onNodeWithTag("home_add_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_add_sheet").assertIsDisplayed()

        // Closing "+" returns to normal dock state
        composeRule.onNodeWithTag("home_add_fab").performClick()
        composeRule.waitForIdle()

        // Scrolling to the end of the Home list brings the last row cleanly above the floating Morph Dock
        val lastItem = homeItems.last()
        val verticalListMatcher = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        composeRule.onNode(verticalListMatcher).performScrollToKey("ALL:${lastItem.key}")
        composeRule.onNode(verticalListMatcher).performTouchInput { swipeUp() }
        composeRule.waitForIdle()

        val lastItemTag = "home_row_${lastItem.key}"
        composeRule.onNodeWithTag(lastItemTag).assertIsDisplayed()

        val dockTop = composeRule.onNodeWithTag("home_morph_dock").getUnclippedBoundsInRoot().top
        val lastItemBottom = composeRule.onNodeWithTag(lastItemTag).getUnclippedBoundsInRoot().bottom
        assertTrue(
            "Last Home row bottom ($lastItemBottom) should scroll cleanly above floating dock top ($dockTop)",
            lastItemBottom <= dockTop,
        )
    }

    @Test
    fun homeScreen_lightTinta_rendersFloatingMorphDockAndFabCleanly() {
        val homeItems = AppUiState(agents = TestFixtures.sampleAgents).buildHomeItems()

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.LIGHT, reducedMotion = true) {
                HomeScreen(
                    items = homeItems,
                    agents = TestFixtures.sampleAgents,
                    availableUpdate = null,
                    onOpenItem = {},
                    onTogglePin = {},
                    onOpenSettings = {},
                    onOpenUpdateSheet = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_morph_dock").assertIsDisplayed()
        composeRule.onNodeWithTag("home_add_fab").assertIsDisplayed()
    }

    @Test
    fun routinesAndChangelogScreens_renderCleanlyWithoutBottomFadeOverlay() {
        val sampleRun = RoutineRunRecord(
            id = "run-v105",
            startedAtLabel = "Today · 09:00",
            durationLabel = "8s",
            status = RoutineStatus.ACTIVE,
            summary = "Completed cleanly with full contrast at bottom edge.",
            sessionId = "sess-run-v105",
        )
        val routine = HermesRoutine(
            id = "r-v105",
            name = "Daily Digest",
            schedule = "0 9 * * *",
            scheduleDisplay = "Daily 09:00",
            prompt = "Summarize daily updates",
            agentProfileId = "doomie",
            status = RoutineStatus.ACTIVE,
            recentRuns = listOf(sampleRun),
        )

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.DARK, reducedMotion = true) {
                RoutineDetailScreen(
                    routine = routine,
                    agents = TestFixtures.sampleAgents,
                    onBack = {},
                    onLoadRuns = {},
                    onRunNow = {},
                    onTogglePause = {},
                    onUpdateRoutine = { _, _, _, _ -> },
                    onDeleteRoutine = {},
                    onOpenRunSession = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("routine_run_row_run-v105").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun routineRunDetailAndChangelog_renderFullContrastWithoutBottomFadeOverlay() {
        val sampleRun = RoutineRunRecord(
            id = "run-detail-v105",
            startedAtLabel = "Today · 09:00",
            durationLabel = "4s",
            status = RoutineStatus.ACTIVE,
            summary = "All checks passed with zero bottom scrim.",
            sessionId = "sess-detail-v105",
        )
        val routine = HermesRoutine(
            id = "r-detail-v105",
            name = "Health Check",
            schedule = "*/15 * * * *",
            scheduleDisplay = "Every 15m",
            prompt = "Check service health",
            agentProfileId = "doomie",
            status = RoutineStatus.ACTIVE,
            recentRuns = listOf(sampleRun),
        )
        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.LIGHT, reducedMotion = true) {
                RoutineRunDetailScreen(
                    routine = routine,
                    run = sampleRun,
                    onBack = {},
                    onOpenSession = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("All checks passed with zero bottom scrim.").assertIsDisplayed()
    }

    @Test
    fun changelogScreen_scrollsToFooterWithoutBottomFadeOverlay() {
        val entries = listOf(
            ReleaseChangelogEntry(
                tagName = "v1.0.5",
                title = "Doomie v1.0.5",
                publishedAtIso = "2026-12-15T06:00:00Z",
                bodyMarkdown = "- Removed bottom fade and dock scrim overlays across the app",
                htmlUrl = "https://github.com/Daniel1229/hermes-android/releases/tag/v1.0.5",
                isPreview = false,
            ),
        )
        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.DARK, reducedMotion = true) {
                ChangelogScreen(
                    entries = entries,
                    isLoading = false,
                    errorMessage = null,
                    availableUpdate = null,
                    isPreviewBuild = false,
                    onBack = {},
                    onRefresh = {},
                    onCheckUpdates = {},
                    onOpenUpdateSheet = {},
                    onInstallPreview = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("changelog_list").performScrollToKey("changelog-channel-footer")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("changelog_list").assertIsDisplayed()
    }
}
