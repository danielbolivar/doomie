package dev.hermes.android.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import dev.hermes.android.BuildConfig
import dev.hermes.android.R
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.core.updater.GitHubReleaseUpdater
import dev.hermes.android.core.updater.ReleaseInfo
import dev.hermes.android.core.updater.UpdateDownloadState
import dev.hermes.android.ui.components.MidnightMintBuddy
import dev.hermes.android.ui.components.RichMarkdown
import dev.hermes.android.ui.components.RollingCounterText
import dev.hermes.android.ui.components.UpdateBottomSheet
import dev.hermes.android.ui.components.injectHermesWidgetPrelude
import dev.hermes.android.ui.theme.AmberApproval
import dev.hermes.android.ui.theme.DarkTintaColors
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.LightTintaColors
import dev.hermes.android.ui.theme.LocalReducedMotion
import dev.hermes.android.ui.theme.MidnightBg
import dev.hermes.android.ui.theme.MidnightMintTheme
import dev.hermes.android.ui.theme.MidnightMintTypography
import dev.hermes.android.ui.theme.MidnightSurface
import dev.hermes.android.ui.theme.MidnightSurfaceElevated
import dev.hermes.android.ui.theme.MintColors
import dev.hermes.android.ui.theme.MintOnPrimary
import dev.hermes.android.ui.theme.MintPrimary
import dev.hermes.android.ui.theme.UserBubble
import dev.hermes.android.ui.theme.contrastInkOn
import dev.hermes.android.ui.theme.contrastRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.xmlpull.v1.XmlPullParser
import java.io.File

@RunWith(RobolectricTestRunner::class)
class BrandThemeAndResourcesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context
        get() = RuntimeEnvironment.getApplication()

    @Test
    fun `strings use Doomie branding`() {
        val expectedAppName = if (BuildConfig.IS_PREVIEW_BUILD) "Doomie Preview" else "Doomie"
        assertEquals(expectedAppName, context.getString(R.string.app_name))
        assertTrue(
            "Expected tile_talk_label to contain Doomie",
            context.getString(R.string.tile_talk_label).contains("Doomie"),
        )
    }

    @Test
    fun `Tinta Dark and Light color palettes match specification`() {
        assertEquals(0xFF09090B.toInt(), MidnightBg.toArgb())
        assertEquals(0xFF141418.toInt(), MidnightSurface.toArgb())
        assertEquals(0xFF202026.toInt(), MidnightSurfaceElevated.toArgb())
        assertEquals(0xFFFAFAFA.toInt(), MintPrimary.toArgb())
        assertEquals(0xFF09090B.toInt(), MintOnPrimary.toArgb())
        assertEquals(0xFFE5AE58.toInt(), AmberApproval.toArgb())
        assertEquals(0xFF1E1E24.toInt(), UserBubble.toArgb())

        assertEquals(Color(0xFF09090B), MintColors.Bg)
        assertEquals(Color(0xFF141418), MintColors.Surface)
        assertEquals(Color(0xFF202026), MintColors.Surface2)
        assertEquals(Color(0xFFFAFAFA), MintColors.Accent)
        assertEquals(Color(0xFF09090B), MintColors.OnAccent)
        assertEquals(Color(0xFFE5AE58), MintColors.Warn)
        assertEquals(Color(0xFF1E1E24), MintColors.Bubble)

        assertTrue(DarkTintaColors.isDark)
        assertFalse(LightTintaColors.isDark)
        assertEquals(Color(0xFFFFFFFF), LightTintaColors.bg)
        assertEquals(Color(0xFFF3F3F6), LightTintaColors.surface)
        assertEquals(Color(0xFF09090B), LightTintaColors.ink)
        assertEquals(Color(0xFF9A5B06), LightTintaColors.amber)
        assertEquals(Color(0xFF797982), DarkTintaColors.inkDim)
    }

    @Test
    fun `Tinta typography uses calm weight ladder and bundled fonts load non-null`() {
        val styles = listOf(
            "displayLarge" to MidnightMintTypography.displayLarge,
            "displayMedium" to MidnightMintTypography.displayMedium,
            "displaySmall" to MidnightMintTypography.displaySmall,
            "headlineLarge" to MidnightMintTypography.headlineLarge,
            "headlineMedium" to MidnightMintTypography.headlineMedium,
            "headlineSmall" to MidnightMintTypography.headlineSmall,
            "titleLarge" to MidnightMintTypography.titleLarge,
            "titleMedium" to MidnightMintTypography.titleMedium,
            "titleSmall" to MidnightMintTypography.titleSmall,
            "bodyLarge" to MidnightMintTypography.bodyLarge,
            "bodyMedium" to MidnightMintTypography.bodyMedium,
            "bodySmall" to MidnightMintTypography.bodySmall,
            "labelLarge" to MidnightMintTypography.labelLarge,
            "labelMedium" to MidnightMintTypography.labelMedium,
            "labelSmall" to MidnightMintTypography.labelSmall,
            "HermesMonoStyle" to HermesMonoStyle,
        )
        styles.forEach { (name, style) ->
            assertTrue(
                "Expected $name fontSize (${style.fontSize}) >= 12.sp",
                style.fontSize >= 12.sp,
            )
            assertTrue(
                "Expected $name to avoid ExtraBold soup (got ${style.fontWeight})",
                style.fontWeight != FontWeight.ExtraBold,
            )
        }
        assertEquals(20.sp, MidnightMintTypography.titleLarge.fontSize)
        assertEquals(FontWeight.SemiBold, MidnightMintTypography.titleLarge.fontWeight)

        val fontIds = listOf(
            R.font.plus_jakarta_sans_regular,
            R.font.plus_jakarta_sans_medium,
            R.font.plus_jakarta_sans_semibold,
            R.font.plus_jakarta_sans_bold,
            R.font.plus_jakarta_sans_extrabold,
            R.font.jetbrains_mono_regular,
            R.font.jetbrains_mono_medium,
        )
        fontIds.forEach { fontId ->
            assertNotNull("Expected bundled font $fontId to load", ResourcesCompat.getFont(context, fontId))
        }
    }

    @Test
    fun `launcher and notification drawables inflate cleanly and use flat B1 Papel y Tinta palette without glow`() {
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground))
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_launcher_monochrome))
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_tile_talk))
        assertNotNull(ContextCompat.getDrawable(context, R.mipmap.ic_launcher))

        context.resources.getXml(R.xml.doomie_talk_widget_info).use { parser ->
            var foundAppWidgetProvider = false
            while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG && parser.name == "appwidget-provider") {
                    foundAppWidgetProvider = true
                    break
                }
                parser.next()
            }
            assertTrue("Expected <appwidget-provider> root in doomie_talk_widget_info.xml", foundAppWidgetProvider)
        }

        val foundColors = mutableSetOf<Int>()
        val tagNames = mutableListOf<String>()
        val attrText = StringBuilder()

        context.resources.getXml(R.drawable.ic_launcher_foreground).use { parser ->
            while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG) {
                    tagNames += parser.name.lowercase()
                    for (i in 0 until parser.attributeCount) {
                        val attrName = parser.getAttributeName(i)
                        val attrVal = parser.getAttributeValue(i).orEmpty()
                        attrText.append(attrName).append('=').append(attrVal).append('\n')
                        if (attrName == "fillColor") {
                            val parsed = runCatching {
                                if (attrVal.startsWith("#")) {
                                    android.graphics.Color.parseColor(attrVal)
                                } else {
                                    parser.getAttributeIntValue(i, 0)
                                }
                            }.getOrNull()
                            if (parsed != null && parsed != 0) {
                                foundColors += parsed
                            }
                        }
                    }
                }
                parser.next()
            }
        }

        assertTrue(
            "Expected #09090B ink body in B1 ic_launcher_foreground",
            0xFF09090B.toInt() in foundColors,
        )
        assertTrue(
            "Expected #F4EFE6 cream visor in B1 ic_launcher_foreground",
            0xFFF4EFE6.toInt() in foundColors,
        )
        assertTrue(
            "Expected zero gradient/blur/shadow tags in ic_launcher_foreground",
            tagNames.none { it.contains("gradient") || it.contains("blur") || it.contains("shadow") },
        )
        val rawAttrsLower = attrText.toString().lowercase()
        assertFalse("Unexpected gradient in ic_launcher_foreground", rawAttrsLower.contains("gradient"))
        assertFalse("Unexpected blur in ic_launcher_foreground", rawAttrsLower.contains("blur"))
        assertFalse("Unexpected shadow in ic_launcher_foreground", rawAttrsLower.contains("shadow"))

        val candidateFiles = listOf(
            File("src/main/res/drawable/ic_launcher_foreground.xml"),
            File("app/src/main/res/drawable/ic_launcher_foreground.xml"),
            File("assets/icon.svg"),
            File("../assets/icon.svg"),
        ).filter { it.exists() }
        candidateFiles.forEach { file ->
            val content = file.readText()
            assertTrue("Expected #09090B in ${file.path}", content.contains("#09090B", ignoreCase = true))
            assertTrue("Expected #F4EFE6 in ${file.path}", content.contains("#F4EFE6", ignoreCase = true))
            assertFalse("Unexpected gradient in ${file.path}", content.contains("gradient", ignoreCase = true))
            assertFalse("Unexpected blur in ${file.path}", content.contains("blur", ignoreCase = true))
            assertFalse("Unexpected shadow in ${file.path}", content.contains("shadow", ignoreCase = true))
        }
    }

    @Test
    fun `GitHubReleaseUpdater preserves repository owner and name`() {
        assertEquals("danielbolivar", GitHubReleaseUpdater.DEFAULT_REPO_OWNER)
        assertEquals("doomie", GitHubReleaseUpdater.DEFAULT_REPO_NAME)
    }

    @Test
    fun `LightTintaColors inkDim and semantic tokens meet WCAG AA contrast on white paper`() {
        assertEquals(Color(0xFF71717A), LightTintaColors.inkDim)
        val dimRatio = contrastRatio(LightTintaColors.inkDim, LightTintaColors.bg)
        assertTrue("Expected LightTintaColors.inkDim contrast >= 4.5 on #FFFFFF, got $dimRatio", dimRatio >= 4.5)
        assertTrue(contrastRatio(LightTintaColors.inkMuted, LightTintaColors.bg) >= 4.5)
        assertTrue(contrastRatio(LightTintaColors.inkSecondary, LightTintaColors.bg) >= 4.5)
        assertTrue(contrastRatio(LightTintaColors.ink, LightTintaColors.bg) >= 4.5)
        assertTrue(contrastRatio(LightTintaColors.accent, LightTintaColors.bg) >= 4.5)
        assertTrue(
            "Expected LightTintaColors.amber contrast >= 4.5 on #FFFFFF",
            contrastRatio(LightTintaColors.amber, LightTintaColors.bg) >= 4.5,
        )
        assertTrue(contrastRatio(LightTintaColors.danger, LightTintaColors.bg) >= 4.5)
        assertTrue(contrastRatio(LightTintaColors.success, LightTintaColors.bg) >= 4.5)

        val darkDimRatio = contrastRatio(DarkTintaColors.inkDim, DarkTintaColors.bg)
        assertTrue("Expected DarkTintaColors.inkDim contrast >= 4.5 on #09090B, got $darkDimRatio", darkDimRatio >= 4.5)
        assertTrue(contrastRatio(DarkTintaColors.inkMuted, DarkTintaColors.bg) >= 4.5)
        assertTrue(contrastRatio(DarkTintaColors.inkSecondary, DarkTintaColors.bg) >= 4.5)
        assertTrue(contrastRatio(DarkTintaColors.ink, DarkTintaColors.bg) >= 4.5)
        assertTrue(contrastRatio(DarkTintaColors.accent, DarkTintaColors.bg) >= 4.5)
        assertTrue(contrastRatio(DarkTintaColors.amber, DarkTintaColors.bg) >= 4.5)
        assertTrue(contrastRatio(DarkTintaColors.danger, DarkTintaColors.bg) >= 4.5)
        assertTrue(contrastRatio(DarkTintaColors.success, DarkTintaColors.bg) >= 4.5)

        // Luminance-aware contrastInkOn picks dark ink on bright pastel swatches and light ink on dark surfaces
        assertEquals(Color(0xFF09090B), contrastInkOn(Color(0xFFFFD27A)))
        assertEquals(Color(0xFF09090B), contrastInkOn(Color(0xFF7FE0B6)))
        assertEquals(Color(0xFFFAFAFA), contrastInkOn(Color(0xFF09090B)))
        assertEquals(Color(0xFFFAFAFA), contrastInkOn(Color(0xFF1E3A8A)))
    }

    @Test
    fun `MidnightMintBuddy source has zero hardcoded MidnightBg leaks and renders in Light Mode`() {
        val candidateFiles = listOf(
            File("src/main/kotlin/dev/hermes/android/ui/components/MidnightMintBuddy.kt"),
            File("app/src/main/kotlin/dev/hermes/android/ui/components/MidnightMintBuddy.kt"),
        ).filter { it.exists() }
        assertTrue("Expected MidnightMintBuddy.kt to be inspectable", candidateFiles.isNotEmpty())
        candidateFiles.forEach { file ->
            val src = file.readText()
            assertFalse("MidnightMintBuddy.kt must not reference MidnightBg", src.contains("MidnightBg"))
            assertFalse("MidnightMintBuddy.kt must not reference MidnightSurfaceElevated", src.contains("MidnightSurfaceElevated"))
            assertFalse("MidnightMintBuddy.kt must not reference AmberApproval", src.contains("AmberApproval"))
        }

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.LIGHT, reducedMotion = true) {
                MidnightMintBuddy(
                    mood = BuddyMood.USING_TOOL,
                    showDisc = true,
                    contentDescription = "Light mode buddy",
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `RollingCounterText merges descendants with full contentDescription`() {
        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.LIGHT, reducedMotion = false) {
                RollingCounterText(
                    text = "42%",
                    style = MaterialTheme.typography.labelLarge,
                    color = LightTintaColors.ink,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("42%")),
        ).assertExists()
    }

    @Test
    fun `rememberReducedMotion updates live when ANIMATOR_DURATION_SCALE changes`() {
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        var observedReducedMotion = false

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.LIGHT) {
                observedReducedMotion = LocalReducedMotion.current
            }
        }
        composeRule.waitForIdle()
        assertFalse(observedReducedMotion)

        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        Shadows.shadowOf(context.contentResolver).getContentObservers(uri).forEach {
            it.dispatchChange(false, uri)
        }
        composeRule.waitForIdle()
        assertTrue("Expected LocalReducedMotion to flip true immediately on setting change", observedReducedMotion)

        // Restore default
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    @Test
    fun `injectHermesWidgetPrelude emits light and dark CSS theme tokens`() {
        val lightHtml = injectHermesWidgetPrelude("<div>Hi</div>", isDark = false)
        assertTrue(lightHtml.contains("color-scheme: light;"))
        assertTrue(lightHtml.contains("--foreground: #09090B;"))
        assertTrue(lightHtml.contains("rgba("))

        val darkHtml = injectHermesWidgetPrelude("<div>Hi</div>", isDark = true)
        assertTrue(darkHtml.contains("color-scheme: dark;"))
        assertTrue(darkHtml.contains("--foreground: #FAFAFA;"))
    }

    @Test
    fun `UpdateBottomSheet exposes cancel during downloading, verifying checksum copy, and View on GitHub link`() {
        var downloadState by mutableStateOf<UpdateDownloadState>(UpdateDownloadState.Downloading(0.5f))
        var cancelled = false
        val release = ReleaseInfo(
            versionTag = "v0.6.0",
            title = "v0.6.0",
            changelogNotes = listOf("Light mode polish"),
            apkAssetName = "doomie.apk",
            apkDownloadUrl = "https://github.com/danielbolivar/doomie/releases/download/v0.6.0/doomie.apk",
            apkSizeBytes = 12_000_000L,
            checksumsUrl = null,
            expectedSha256FromApi = null,
            releaseHtmlUrl = "https://github.com/danielbolivar/doomie/releases/tag/v0.6.0",
            etag = null,
        )

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.LIGHT, reducedMotion = true) {
                UpdateBottomSheet(
                    release = release,
                    downloadState = downloadState,
                    onDismiss = {},
                    onDownload = {},
                    onCancelDownload = { cancelled = true },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("updater_view_on_github").assertExists()
        composeRule.onNodeWithTag("updater_cancel_button").performClick()
        assertTrue("Expected Cancel button to invoke onCancelDownload", cancelled)

        downloadState = UpdateDownloadState.VerifyingChecksum
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.updater_verifying_checksum)).assertExists()
    }

    @Test
    fun `RichMarkdown renders Markdown Pro blocks in Light Mode`() {
        val md = """
            ---
            - [x] Done task
            - [ ] Pending ~~old~~ task
            - Parent
              - Nested child

            ```kotlin
            // greeting
            val msg = "hi"
            ```
        """.trimIndent()

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.LIGHT, reducedMotion = true) {
                RichMarkdown(markdown = md)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Done task").assertExists()
        composeRule.onNodeWithText("Parent").assertExists()
        composeRule.onNodeWithText("Nested child").assertExists()
        composeRule.onNodeWithText("// greeting\nval msg = \"hi\"").assertExists()
    }
}
