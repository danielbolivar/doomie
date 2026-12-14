package dev.hermes.android.ui

import androidx.compose.ui.test.junit4.createComposeRule
import dev.hermes.android.MainActivity
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.GroupMemberStatus
import dev.hermes.android.core.model.SystemTagParser
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.core.model.resolveGroupDuo
import dev.hermes.android.data.InlineSpan
import dev.hermes.android.data.MarkdownParser
import dev.hermes.android.ui.components.BuddyDelightRandomizer
import dev.hermes.android.ui.components.BuddyThinkingStyle
import dev.hermes.android.ui.components.BuddyThinkingTurnLocker
import dev.hermes.android.ui.components.INLINE_CODE_BG_TAG
import dev.hermes.android.ui.components.buildInlineAnnotatedString
import dev.hermes.android.ui.settings.stripRedundantChangelogLead
import dev.hermes.android.ui.theme.MidnightMintTheme
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class V100Preview2PolishAndThinkingTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun thinkingStylePool_hasSixPropFreeStylesAndLocksOnePerTurn() {
        assertEquals(6, BuddyThinkingStyle.entries.size)
        assertTrue(BuddyThinkingStyle.CLASSIC_THINKING in BuddyThinkingStyle.entries)
        assertTrue(BuddyThinkingStyle.UPWARD_GAZE_DRIFT in BuddyThinkingStyle.entries)
        assertTrue(BuddyThinkingStyle.FLOATING_THOUGHT_PUFF in BuddyThinkingStyle.entries)
        assertTrue(BuddyThinkingStyle.CURIOUS_HEAD_TILT_PERK in BuddyThinkingStyle.entries)
        assertTrue(BuddyThinkingStyle.ANTENNA_BREATHE_GLOW in BuddyThinkingStyle.entries)
        assertTrue(BuddyThinkingStyle.COZY_SQUINT_BLINK in BuddyThinkingStyle.entries)

        val rng = Random(77)
        var last: BuddyThinkingStyle? = null
        val seen = mutableSetOf<BuddyThinkingStyle>()
        repeat(150) {
            val next = BuddyDelightRandomizer.nextThinkingStyle(last, rng)
            assertNotEquals(last, next)
            seen += next
            last = next
        }
        assertEquals(BuddyThinkingStyle.entries.toSet(), seen)

        // Locker must stay locked across repeated THINKING ticks and switch only on the next turn
        val locker = BuddyThinkingTurnLocker(random = Random(123))
        val turn1 = locker.onMood(BuddyMood.THINKING)
        assertEquals(turn1, locker.onMood(BuddyMood.THINKING))
        assertEquals(turn1, locker.onMood(BuddyMood.THINKING))

        // Leaving THINKING ends the thinking turn; next THINKING turn picks a fresh non-repeating style
        locker.onMood(BuddyMood.IDLE)
        val turn2 = locker.onMood(BuddyMood.THINKING)
        assertNotEquals(turn1, turn2)
        assertEquals(turn2, locker.onMood(BuddyMood.THINKING))
    }

    @Test
    fun activityResultNpeGuard_absorbsNullBundleExceptionsAndAllowsNormalDispatch() {
        var ran = false
        assertTrue(MainActivity.safeDispatchActivityResult { ran = true })
        assertTrue(ran)

        assertFalse(
            MainActivity.safeDispatchActivityResult {
                throw NullPointerException("Attempt to invoke virtual method 'java.lang.String android.os.Bundle.getString(java.lang.String)' on a null object reference")
            },
        )
        assertFalse(
            MainActivity.safeDispatchActivityResult {
                throw RuntimeException("Failure delivering result", NullPointerException("null bundle"))
            },
        )
        assertEquals(null, MainActivity.extractDeepLink(null))
    }

    @Test
    fun markdownAndSystemTagParsers_returnMemoizedInstancesAcrossScrollRecycles() {
        val md = "## Summary\n- Check `app/build.gradle.kts` for `v1.0.0-preview.2`."
        val firstBlocks = MarkdownParser.parse(md)
        val secondBlocks = MarkdownParser.parse(md)
        assertSame("Expected LRU-memoized MarkdownBlock list for zero-jank scroll", firstBlocks, secondBlocks)

        val tagged = "[URGENT][Career] Interview confirmed for tomorrow at 10:00."
        val firstTag = SystemTagParser.parse(tagged)
        val secondTag = SystemTagParser.parse(tagged)
        assertSame("Expected LRU-memoized SystemTagParser result for zero-jank scroll", firstTag, secondTag)
    }

    @Test
    fun inlineCode_omitsOrphanedSpaceBeforeTrailingPunctuationAndTagsBackgroundForInsetRendering() {
        var builtText = ""
        var codeAnnotationCount = 0
        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.DARK) {
                val annotated = buildInlineAnnotatedString(
                    spans = listOf(
                        InlineSpan.Text("Check "),
                        InlineSpan.Code("winposcloud/winpos-frontend/pull/854"),
                        InlineSpan.Text(", and "),
                        InlineSpan.Code("MainActivity.kt"),
                        InlineSpan.Text(": ready"),
                    ),
                )
                builtText = annotated.text
                codeAnnotationCount = annotated.getStringAnnotations(INLINE_CODE_BG_TAG, 0, annotated.length).size
            }
        }
        composeRule.waitForIdle()

        assertEquals(2, codeAnnotationCount)
        assertFalse("Must not insert space before comma", builtText.contains("pull/854 ,"))
        assertFalse("Must not insert space before colon", builtText.contains("MainActivity.kt :"))
        assertTrue(builtText.contains("pull/854,"))
        assertTrue(builtText.contains("MainActivity.kt:"))
    }

    @Test
    fun resolveGroupDuo_preservesMemberCatSilhouetteAndPrioritizesNamesakeMember() {
        val agents = listOf(
            AgentProfile(id = "chief", displayName = "Chief of Staff", accentHex = 0xFF8B5CF6, buddyShape = BuddyShape.CLASSIC),
            AgentProfile(id = "builder", displayName = "Builder", accentHex = 0xFF60A5FA, buddyShape = BuddyShape.CUBE),
            AgentProfile(id = "winpos", displayName = "Winpos", accentHex = 0xFF2DD4BF, buddyShape = BuddyShape.CAT),
        )
        val members = listOf(
            GroupMemberStatus(agentId = "chief", displayName = "Chief of Staff", accentHex = 0xFF8B5CF6, buddyShape = BuddyShape.CLASSIC),
            GroupMemberStatus(agentId = "builder", displayName = "Builder", accentHex = 0xFF60A5FA, buddyShape = BuddyShape.CUBE),
            GroupMemberStatus(agentId = "winpos", displayName = "Winpos", accentHex = 0xFF2DD4BF, buddyShape = BuddyShape.CLASSIC),
        )

        val duo = resolveGroupDuo(
            groupTitle = "Winpos",
            memberIds = listOf("chief", "builder", "winpos"),
            memberStatuses = members,
            allAgents = agents,
        )

        assertEquals(BuddyShape.CAT, duo.primaryShape)
        assertEquals(0xFF2DD4BF, duo.primaryAccentHex)
        assertEquals(BuddyShape.CLASSIC, duo.secondaryShape)
    }

    @Test
    fun stripRedundantChangelogLead_removesDuplicateVersionHeadingAndBanner() {
        val raw = """
            ## What's new in v1.0.0-preview.1

            Doomie v1.0.0-preview.1 — First side-by-side Preview build!

            - **Side-by-Side Doomie Preview:** Installs alongside Stable.
            - **Buddy Delight:** 15 Tap-to-Boop reactions.
        """.trimIndent()

        val cleaned = stripRedundantChangelogLead(raw, "v1.0.0-preview.1")
        assertFalse(cleaned.contains("What's new in v1.0.0-preview.1"))
        assertFalse(cleaned.contains("First side-by-side Preview build"))
        assertTrue(cleaned.startsWith("- **Side-by-Side Doomie Preview:**"))
    }
}
