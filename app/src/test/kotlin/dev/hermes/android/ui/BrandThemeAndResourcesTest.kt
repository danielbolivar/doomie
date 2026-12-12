package dev.hermes.android.ui

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import dev.hermes.android.R
import dev.hermes.android.core.updater.GitHubReleaseUpdater
import dev.hermes.android.ui.theme.AmberApproval
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.MidnightBg
import dev.hermes.android.ui.theme.MidnightMintTypography
import dev.hermes.android.ui.theme.MidnightSurface
import dev.hermes.android.ui.theme.MidnightSurfaceElevated
import dev.hermes.android.ui.theme.MintColors
import dev.hermes.android.ui.theme.MintOnPrimary
import dev.hermes.android.ui.theme.MintPrimary
import dev.hermes.android.ui.theme.UserBubble
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.xmlpull.v1.XmlPullParser
import java.io.File

@RunWith(RobolectricTestRunner::class)
class BrandThemeAndResourcesTest {

    private val context: Context
        get() = RuntimeEnvironment.getApplication()

    @Test
    fun `strings use Doomie branding`() {
        assertEquals("Doomie", context.getString(R.string.app_name))
        assertTrue(
            "Expected tile_talk_label to contain Doomie",
            context.getString(R.string.tile_talk_label).contains("Doomie"),
        )
    }

    @Test
    fun `Midnight Mint color constants match specification`() {
        assertEquals(0xFF0E1117.toInt(), MidnightBg.toArgb())
        assertEquals(0xFF171B24.toInt(), MidnightSurface.toArgb())
        assertEquals(0xFF222835.toInt(), MidnightSurfaceElevated.toArgb())
        assertEquals(0xFF46DCA8.toInt(), MintPrimary.toArgb())
        assertEquals(0xFF06180F.toInt(), MintOnPrimary.toArgb())
        assertEquals(0xFFF0B45A.toInt(), AmberApproval.toArgb())
        assertEquals(0xFF253041.toInt(), UserBubble.toArgb())

        assertEquals(Color(0xFF0E1117), MintColors.Bg)
        assertEquals(Color(0xFF171B24), MintColors.Surface)
        assertEquals(Color(0xFF222835), MintColors.Surface2)
        assertEquals(Color(0xFF46DCA8), MintColors.Accent)
        assertEquals(Color(0xFF06180F), MintColors.OnAccent)
        assertEquals(Color(0xFFF0B45A), MintColors.Warn)
        assertEquals(Color(0xFF253041), MintColors.Bubble)
    }

    @Test
    fun `all typography styles are at least 13sp and bundled fonts load non-null`() {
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
                "Expected $name fontSize (${style.fontSize}) >= 13.sp",
                style.fontSize >= 13.sp,
            )
        }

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
    fun `launcher drawables and widget xml inflate cleanly and foreground uses flat Midnight Mint palette without glow`() {
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground))
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_launcher_monochrome))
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
            "Expected #46DCA8 in ic_launcher_foreground",
            0xFF46DCA8.toInt() in foundColors,
        )
        assertTrue(
            "Expected #171B24 in ic_launcher_foreground",
            0xFF171B24.toInt() in foundColors,
        )
        assertTrue(
            "Expected zero gradient/blur/shadow tags in ic_launcher_foreground",
            tagNames.none { it.contains("gradient") || it.contains("blur") || it.contains("shadow") },
        )
        val rawAttrsLower = attrText.toString().lowercase()
        assertFalse("Unexpected gradient in ic_launcher_foreground", rawAttrsLower.contains("gradient"))
        assertFalse("Unexpected blur in ic_launcher_foreground", rawAttrsLower.contains("blur"))
        assertFalse("Unexpected shadow in ic_launcher_foreground", rawAttrsLower.contains("shadow"))

        // Also check raw source XML / SVG if accessible from working directory
        val candidateFiles = listOf(
            File("src/main/res/drawable/ic_launcher_foreground.xml"),
            File("app/src/main/res/drawable/ic_launcher_foreground.xml"),
            File("assets/icon.svg"),
            File("../assets/icon.svg"),
        ).filter { it.exists() }
        candidateFiles.forEach { file ->
            val content = file.readText()
            assertTrue("Expected #46DCA8 in ${file.path}", content.contains("#46DCA8", ignoreCase = true))
            assertTrue("Expected #171B24 in ${file.path}", content.contains("#171B24", ignoreCase = true))
            assertFalse("Unexpected gradient in ${file.path}", content.contains("gradient", ignoreCase = true))
            assertFalse("Unexpected blur in ${file.path}", content.contains("blur", ignoreCase = true))
            assertFalse("Unexpected shadow in ${file.path}", content.contains("shadow", ignoreCase = true))
        }
    }

    @Test
    fun `GitHubReleaseUpdater preserves repository owner and name`() {
        assertEquals("danielbolivar", GitHubReleaseUpdater.DEFAULT_REPO_OWNER)
        assertEquals("hermes-android", GitHubReleaseUpdater.DEFAULT_REPO_NAME)
    }
}
