package dev.hermes.android.ui

import android.content.Context
import android.view.View
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.ChatAttachment
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.data.ConnectProgressStep
import dev.hermes.android.data.StoredSettings
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.chat.computeNonOverlappingPillX
import dev.hermes.android.ui.components.BuddyBoopReaction
import dev.hermes.android.ui.components.BuddyDelightRandomizer
import dev.hermes.android.ui.components.BuddyIdleMicroMode
import dev.hermes.android.ui.components.BuddyWorkingStyle
import dev.hermes.android.ui.components.BuddyWorkingTurnLocker
import dev.hermes.android.ui.components.evaluateBoopPose
import dev.hermes.android.ui.connect.ConnectScreen
import dev.hermes.android.ui.settings.SettingsConnectScreen
import dev.hermes.android.ui.settings.SettingsSection
import dev.hermes.android.ui.theme.MidnightMintTheme
import dev.hermes.android.ui.theme.MintHaptics
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
class V100DelightAndBug05Test {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun restoreHapticsDefault() {
        MintHaptics.isEnabled = true
    }

    @Test
    fun boopRandomizer_coversAll15ReactionsAndNeverRepeatsBackToBack() {
        assertEquals(15, BuddyBoopReaction.entries.size)
        val rng = Random(2026)
        val seen = mutableSetOf<BuddyBoopReaction>()
        var last: BuddyBoopReaction? = null
        repeat(500) {
            val next = BuddyDelightRandomizer.nextBoopReaction(last, rng)
            assertNotEquals("Boop reaction must never repeat twice in a row", last, next)
            seen.add(next)
            last = next
        }
        assertEquals(BuddyBoopReaction.entries.toSet(), seen)

        // Verify all 15 reaction poses evaluate cleanly across 0f..1f
        BuddyBoopReaction.entries.forEach { reaction ->
            listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { p ->
                val pose = evaluateBoopPose(reaction, p)
                assertTrue(pose.scaleX.isFinite() && pose.scaleX > 0f)
                assertTrue(pose.scaleY.isFinite() && pose.scaleY > 0f)
                assertTrue(pose.offsetY.isFinite())
                assertTrue(pose.rotDeg.isFinite())
            }
        }
    }

    @Test
    fun idleAndWorkingRandomizers_preserveClassicAndCoverAllAdditiveModesWithoutBackToBackRepeats() {
        assertEquals(6, BuddyIdleMicroMode.entries.size)
        assertTrue(BuddyIdleMicroMode.CLASSIC_LIVING_IDLE in BuddyIdleMicroMode.entries)
        assertEquals(10, BuddyWorkingStyle.entries.size)
        assertTrue(BuddyWorkingStyle.CLASSIC_GEAR in BuddyWorkingStyle.entries)
        assertTrue(BuddyWorkingStyle.TWIN_GEARS in BuddyWorkingStyle.entries)
        assertTrue(BuddyWorkingStyle.CHECKLIST_TICK in BuddyWorkingStyle.entries)
        assertTrue(BuddyWorkingStyle.STACKING_BLOCKS in BuddyWorkingStyle.entries)
        assertTrue(BuddyWorkingStyle.SKETCHING_PENCIL in BuddyWorkingStyle.entries)
        assertTrue(BuddyWorkingStyle.LIGHTBULB_SPARK in BuddyWorkingStyle.entries)
        val rng = Random(42)

        var lastIdle: BuddyIdleMicroMode? = null
        val seenIdle = mutableSetOf<BuddyIdleMicroMode>()
        repeat(200) {
            val next = BuddyDelightRandomizer.nextIdleMicroMode(lastIdle, rng)
            assertNotEquals(lastIdle, next)
            seenIdle.add(next)
            lastIdle = next
        }
        assertEquals(BuddyIdleMicroMode.entries.toSet(), seenIdle)

        var lastWork: BuddyWorkingStyle? = null
        val seenWork = mutableSetOf<BuddyWorkingStyle>()
        repeat(200) {
            val next = BuddyDelightRandomizer.nextWorkingStyle(lastWork, rng)
            assertNotEquals(lastWork, next)
            seenWork.add(next)
            lastWork = next
        }
        assertEquals(BuddyWorkingStyle.entries.toSet(), seenWork)
    }

    @Test
    fun workingTurnLocker_locksOneAnimationMidTurnAndPicksFreshStyleNextTurn() {
        val locker = BuddyWorkingTurnLocker(random = Random(99))

        // Turn 1: THINKING -> USING_TOOL -> THINKING -> USING_TOOL -> SPEAKING must stay locked on 1 style
        val turn1Style = locker.onMood(dev.hermes.android.core.model.BuddyMood.THINKING)
        assertEquals(turn1Style, locker.onMood(dev.hermes.android.core.model.BuddyMood.USING_TOOL))
        assertEquals(turn1Style, locker.onMood(dev.hermes.android.core.model.BuddyMood.THINKING))
        assertEquals(turn1Style, locker.onMood(dev.hermes.android.core.model.BuddyMood.USING_TOOL))
        assertEquals(turn1Style, locker.onMood(dev.hermes.android.core.model.BuddyMood.SPEAKING))

        // Turn 1 finishes
        locker.onMood(dev.hermes.android.core.model.BuddyMood.HAPPY)
        locker.onMood(dev.hermes.android.core.model.BuddyMood.IDLE)

        // Turn 2 starts: picks a DIFFERENT style and stays locked across its own tool transitions
        val turn2Style = locker.onMood(dev.hermes.android.core.model.BuddyMood.USING_TOOL)
        assertNotEquals("Back-to-back turns must not repeat the same WORKING animation", turn1Style, turn2Style)
        assertEquals(turn2Style, locker.onMood(dev.hermes.android.core.model.BuddyMood.THINKING))
        assertEquals(turn2Style, locker.onMood(dev.hermes.android.core.model.BuddyMood.USING_TOOL))
    }

    @Test
    fun haptics_globalToggleSuppressesVibrationAndGenericTapNeverVibrates() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val calls = mutableListOf<Int>()
        val spyView = object : View(context) {
            override fun performHapticFeedback(feedbackConstant: Int): Boolean {
                calls.add(feedbackConstant)
                return true
            }
        }

        // Generic tap must NEVER vibrate even when haptics are enabled
        MintHaptics.isEnabled = true
        MintHaptics.tap(spyView)
        assertTrue("Generic tap must remain silent", calls.isEmpty())

        // High-value moments vibrate when enabled
        MintHaptics.boop(spyView)
        MintHaptics.confirm(spyView)
        assertEquals(2, calls.size)

        // Turning global toggle OFF suppresses all haptics
        calls.clear()
        MintHaptics.isEnabled = false
        MintHaptics.boop(spyView)
        MintHaptics.confirm(spyView)
        MintHaptics.toggle(spyView, true)
        MintHaptics.thresholdPop(spyView)
        MintHaptics.reject(spyView)
        assertTrue("All haptics must be suppressed when global toggle is OFF", calls.isEmpty())
    }

    @Test
    fun settingsAppearance_rendersHapticFeedbackToggleAndPersistsCallback() {
        assertTrue(StoredSettings().hapticFeedbackEnabled)
        var toggledTo: Boolean? = null
        composeRule.setContent {
            MidnightMintTheme {
                SettingsConnectScreen(
                    settings = StoredSettings(hapticFeedbackEnabled = true),
                    connectionState = ConnectionState.Connected("workspace.doomie.local", "1.0.0"),
                    availableUpdate = null,
                    updateStatusMessage = null,
                    initialSection = SettingsSection.APPEARANCE,
                    onBack = {},
                    onOpenConnect = {},
                    onOpenQrScanner = {},
                    onDisconnect = {},
                    onTogglePrivateNotifications = {},
                    onSetCapabilityEnabled = { _, _ -> },
                    onSetHapticFeedbackEnabled = { toggledTo = it },
                    onCheckUpdates = {},
                    onOpenUpdateSheet = {},
                )
            }
        }
        composeRule.onNodeWithTag("settings_haptics_switch").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(false, toggledTo)
        assertFalse(MintHaptics.isEnabled)
    }

    @Test
    fun onboarding_showsBorderlessDoomieFlowWithZeroHermesAndOptionalVisorPicker() {
        var pickedVisor: Long? = null
        var metBuddies = false
        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
                ConnectScreen(
                    settings = StoredSettings(),
                    connectionState = ConnectionState.Connected("workspace.doomie.local", "1.0.0"),
                    connectionTestStatus = null,
                    authProviders = emptyList(),
                    isConnectingFlow = true,
                    connectSteps = listOf(
                        ConnectProgressStep("s1", "Server responds", isDone = true),
                        ConnectProgressStep("s2", "Signed in", isDone = true),
                        ConnectProgressStep("s3", "Catalog synced", isDone = true),
                    ),
                    connectorAvailable = false,
                    canNavigateBack = false,
                    agents = listOf(
                        AgentProfile(id = "nova", displayName = "Nova", accentHex = 0xFF60A5FA),
                        AgentProfile(id = "milo", displayName = "Milo", accentHex = 0xFF4ADE80),
                    ),
                    onBack = {},
                    onOpenQrScanner = {},
                    onInspectServer = {},
                    onConnectWithToken = { _, _ -> },
                    onConnectWithPassword = { _, _, _ -> },
                    onStartPkceSignIn = { _, _ -> },
                    onCancelConnect = {},
                    onTogglePrivateNotifications = {},
                    onSetGlobalBuddyVisorHex = { pickedVisor = it },
                    onSeeChats = { metBuddies = true },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Hermes", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("All connected · Your buddies are ready").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_pick_visor_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_visor_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_visor_obsidian").performScrollTo().performClick()
        assertEquals(0xFF09090BL, pickedVisor)
        composeRule.onNodeWithTag("see_my_chats_button").performScrollTo().performClick()
        assertTrue(metBuddies)
    }

    @Test
    fun bug05_sideBySideImagePillsAndPhotoGridStayNonOverlapping() {
        // Inline pills on same line with overlapping raw X get pushed cleanly apart
        val adjusted = computeNonOverlappingPillX(
            rawXs = listOf(10f, 22f, 34f),
            pillWidthPx = 28f,
            minGapPx = 4f,
        )
        assertEquals(listOf(10f, 42f, 74f), adjusted)
        assertTrue(adjusted[1] - adjusted[0] >= 32f)
        assertTrue(adjusted[2] - adjusted[1] >= 32f)

        val img1 = ChatAttachment(
            id = "att-1",
            name = "photo_1.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 1024L,
            isImage = true,
            previewUri = "file:///tmp/photo_1.jpg",
        )
        val img2 = ChatAttachment(
            id = "att-2",
            name = "photo_2.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 1024L,
            isImage = true,
            previewUri = "file:///tmp/photo_2.jpg",
        )
        val session = ChatSession(
            id = "s-img",
            kind = HomeItemKind.AGENT,
            targetId = "doomie",
            title = "Doomie",
            agentProfileId = "doomie",
            stagedAttachments = listOf(img1, img2),
            messages = listOf(
                ChatMessage(
                    id = "m-img",
                    author = MessageAuthor.USER,
                    text = "Comparing both screenshots",
                    timestampLabel = "10:42",
                    attachments = listOf(img1, img2),
                ),
            ),
        )
        composeRule.setContent {
            MidnightMintTheme(reducedMotion = true) {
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
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("composer_attachment_shelf").assertIsDisplayed()
        composeRule.onNodeWithTag("staged_attachment_thumb_1").assertIsDisplayed()
        composeRule.onNodeWithTag("staged_attachment_thumb_2").assertIsDisplayed()
        composeRule.onNodeWithTag("attachments_photo_grid").assertIsDisplayed()
    }
}
