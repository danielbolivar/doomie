package dev.hermes.android.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import dev.hermes.android.TestFixtures
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.ui.chat.AgentProfileSheet
import dev.hermes.android.ui.components.MidnightMintBuddy
import dev.hermes.android.ui.components.computeBuddyTimingProfile
import dev.hermes.android.ui.theme.MidnightMintTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BuddyAvatarsAndLivelyMotionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `different agents receive distinct desynchronized timing profiles`() {
        val seeds = listOf("doomie", "spark", "coder", "researcher", "planner")
        val profiles = seeds.map { computeBuddyTimingProfile(it) }

        // Deterministic for identical seed
        assertEquals(profiles.first(), computeBuddyTimingProfile("doomie"))

        // Blink delays, gaze delays, and breathing phase offsets are genuinely staggered
        assertTrue(profiles.map { it.initialBlinkDelayMs }.toSet().size >= 4)
        assertTrue(profiles.map { it.initialGazeDelayMs }.toSet().size >= 4)
        assertTrue(profiles.map { it.breatheStartOffsetMs }.toSet().size >= 4)
        assertTrue(profiles.map { it.breatheDurationMs }.toSet().size >= 3)
    }

    @Test
    fun `BuddyShape defaultFor gives Classic to flagship agents and varied shapes to others`() {
        assertEquals(BuddyShape.CLASSIC, BuddyShape.defaultFor("default"))
        assertEquals(BuddyShape.CLASSIC, BuddyShape.defaultFor("doomie"))
        assertEquals(BuddyShape.CLASSIC, BuddyShape.defaultFor("hermes"))

        val varied = listOf("spark", "coder", "research", "ops", "design", "qa", "finance", "coach")
            .map { BuddyShape.defaultFor(it) }
            .toSet()
        assertTrue("Expected varied default shapes across distinct agent IDs, got $varied", varied.size >= 4)
        assertEquals(BuddyShape.TRIANGLE, BuddyShape.fromWire("triangle"))
        assertEquals(BuddyShape.DIAMOND, BuddyShape.fromWire("DIAMOND"))
        assertEquals(BuddyShape.CIRCLE, BuddyShape.fromWire("circle"))
    }

    @Test
    fun `all 8 BuddyShape silhouettes render cleanly across moods`() {
        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                Row {
                    BuddyShape.entries.forEachIndexed { idx, shape ->
                        val mood = BuddyMood.entries[idx % BuddyMood.entries.size]
                        MidnightMintBuddy(
                            mood = mood,
                            size = 56.dp,
                            shape = shape,
                            animationSeed = "test:${shape.wireValue}",
                            showDisc = true,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `AgentProfileSheet lets user switch from uploaded photo back to chosen animated buddy`() {
        val photoAgent: AgentProfile = TestFixtures.agentSpark.copy(
            hasAvatar = true,
            avatarDataUrl = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==",
            buddyShape = BuddyShape.CIRCLE,
        )
        var clearedAvatar = false
        var savedShape: BuddyShape? = null
        var savedVisorHex: Long? = null

        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                AgentProfileSheet(
                    agent = photoAgent,
                    details = null,
                    isSaving = false,
                    onDismiss = {},
                    onLoadDetails = {},
                    onSaveProfile = { _, _, _, _, shape, visorHex ->
                        savedShape = shape
                        savedVisorHex = visorHex
                    },
                    onUploadAvatar = {},
                    onClearAvatar = { clearedAvatar = true },
                )
            }
        }
        composeRule.waitForIdle()

        // Starts in Profile photo mode because agent already has an uploaded photo
        composeRule.onNodeWithTag("profile_change_icon_button").assertExists()

        // Switch to Animated buddy mode, pick Triangle and Paper visor
        composeRule.onNodeWithTag("avatar_mode_buddy").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("buddy_shape_triangle").performScrollTo().performClick()
        composeRule.onNodeWithTag("buddy_visor_ffffff").performScrollTo().performClick()
        composeRule.onNodeWithTag("profile_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue("Expected switching back to Animated buddy and saving to clear uploaded photo", clearedAvatar)
        assertEquals(BuddyShape.TRIANGLE, savedShape)
        assertEquals(dev.hermes.android.ui.components.BuddyVisorSwatches[1], savedVisorHex)
    }
}
