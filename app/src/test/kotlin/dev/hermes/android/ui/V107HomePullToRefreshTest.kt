package dev.hermes.android.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import dev.hermes.android.TestFixtures
import dev.hermes.android.core.model.HermesRoutine
import dev.hermes.android.core.model.HomeFilter
import dev.hermes.android.core.model.RoutineStatus
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.data.AppUiState
import dev.hermes.android.ui.home.HomeScreen
import dev.hermes.android.ui.theme.MidnightMintTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class V107HomePullToRefreshTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun findAppSrcMainDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        val candidates = listOf(
            File(cwd, "src/main"),
            File(cwd, "app/src/main"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate app/src/main from ${cwd.absolutePath}")
    }

    @Test
    fun sourceGuard_pullToSearchRemovedAndRefreshIndicatorHasZeroBordersOrShadows() {
        val mainDir = findAppSrcMainDir()
        val homeScreen = File(mainDir, "kotlin/dev/hermes/android/ui/home/HomeScreen.kt").readText()
        assertFalse(
            "HomeScreen.kt must no longer reference home_pull_to_search",
            homeScreen.contains("home_pull_to_search"),
        )
        assertFalse(
            "HomeScreen.kt must no longer reference home_release_to_search",
            homeScreen.contains("home_release_to_search"),
        )

        val start = homeScreen.indexOf("// Elastic pull-to-refresh pill")
        val end = homeScreen.indexOf("// Subtle scrim when Speed-Dial Pills are open", startIndex = start.coerceAtLeast(0))
        assertTrue("Could not locate pull-to-refresh indicator block in HomeScreen.kt", start >= 0 && end > start)

        val indicatorBlock = homeScreen.substring(start, end)
        assertFalse(
            "Pull-to-refresh indicator must have zero BorderStroke",
            indicatorBlock.contains("BorderStroke"),
        )
        assertFalse(
            "Pull-to-refresh indicator must have zero .border(",
            indicatorBlock.contains(".border("),
        )
        assertFalse(
            "Pull-to-refresh indicator must have zero shadowElevation",
            indicatorBlock.contains("shadowElevation"),
        )

        val enStrings = File(mainDir, "res/values/strings.xml").readText()
        val esStrings = File(mainDir, "res/values-es/strings.xml").readText()
        listOf("home_pull_to_refresh", "home_release_to_refresh", "home_refreshing").forEach { key ->
            assertTrue("Missing EN string $key", enStrings.contains("name=\"$key\""))
            assertTrue("Missing ES string $key", esStrings.contains("name=\"$key\""))
        }
        assertFalse("Old EN string home_pull_to_search should be removed", enStrings.contains("home_pull_to_search"))
        assertFalse("Old ES string home_pull_to_search should be removed", esStrings.contains("home_pull_to_search"))
    }

    @Test
    fun homeScreen_pullDownTriggersRefreshInsteadOfSearch_andSearchButtonStillWorks() {
        val homeItems = AppUiState(agents = TestFixtures.sampleAgents).buildHomeItems()
        var refreshCount = 0

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.DARK, reducedMotion = true) {
                HomeScreen(
                    items = homeItems,
                    agents = TestFixtures.sampleAgents,
                    availableUpdate = null,
                    onRefreshHome = { refreshCount++ },
                    onOpenItem = {},
                    onTogglePin = {},
                    onOpenSettings = {},
                    onOpenUpdateSheet = {},
                )
            }
        }
        composeRule.waitForIdle()

        // Pulling down at the top of Home triggers refresh — NOT universal search
        val verticalListMatcher = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        composeRule.onNode(verticalListMatcher).performTouchInput {
            swipeDown(startY = top + 40f, endY = bottom - 40f, durationMillis = 300)
        }
        composeRule.waitForIdle()

        assertEquals("Pulling down on Home should trigger onRefreshHome once", 1, refreshCount)
        composeRule.onNodeWithTag("home_search_field").assertDoesNotExist()

        // Regular search icon in the top bar still opens universal search cleanly
        composeRule.onNodeWithTag("home_search_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_search_field").assertIsDisplayed()
    }

    @Test
    fun homeScreen_pullDownOnRoutinesTabTriggersRefreshInsteadOfSearch() {
        val homeItems = AppUiState(agents = TestFixtures.sampleAgents).buildHomeItems()
        val routines = listOf(
            HermesRoutine(
                id = "r-1",
                name = "Morning Brief",
                schedule = "0 9 * * *",
                scheduleDisplay = "Daily 09:00",
                prompt = "Summarize overnight work",
                agentProfileId = TestFixtures.sampleAgents.first().id,
                status = RoutineStatus.ACTIVE,
            ),
        )
        var refreshCount = 0

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.LIGHT, reducedMotion = true) {
                HomeScreen(
                    items = homeItems,
                    agents = TestFixtures.sampleAgents,
                    routines = routines,
                    initialFilter = HomeFilter.ROUTINES,
                    availableUpdate = null,
                    onRefreshHome = { refreshCount++ },
                    onOpenItem = {},
                    onTogglePin = {},
                    onOpenSettings = {},
                    onOpenUpdateSheet = {},
                )
            }
        }
        composeRule.waitForIdle()

        val verticalListMatcher = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        composeRule.onNode(verticalListMatcher).performTouchInput {
            swipeDown(startY = top + 40f, endY = bottom - 40f, durationMillis = 300)
        }
        composeRule.waitForIdle()

        assertEquals("Pulling down on Routines tab should trigger onRefreshHome", 1, refreshCount)
        composeRule.onNodeWithTag("home_search_field").assertDoesNotExist()
    }

    @Test
    fun homeScreen_showsBorderlessRefreshIndicatorWhileRefreshing_andHidesWhenDone() {
        val homeItems = AppUiState(agents = TestFixtures.sampleAgents).buildHomeItems()
        var refreshing by mutableStateOf(true)

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.DARK, reducedMotion = true) {
                HomeScreen(
                    items = homeItems,
                    agents = TestFixtures.sampleAgents,
                    isRefreshingHome = refreshing,
                    availableUpdate = null,
                    onOpenItem = {},
                    onTogglePin = {},
                    onOpenSettings = {},
                    onOpenUpdateSheet = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_pull_refresh_indicator").assertIsDisplayed()
        composeRule.onNodeWithText("Refreshing…").assertIsDisplayed()

        refreshing = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_pull_refresh_indicator").assertDoesNotExist()
    }
}
