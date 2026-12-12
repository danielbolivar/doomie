package dev.hermes.android.ui

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import dev.hermes.android.R
import dev.hermes.android.core.updater.GitHubReleaseUpdater
import dev.hermes.android.ui.theme.AmberApproval
import dev.hermes.android.ui.theme.DarkTintaColors
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.LightTintaColors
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
        assertEquals(Color(0xFFB86E0E), LightTintaColors.amber)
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
            "Expected #F7F7F5 paper visor in B1 ic_launcher_foreground",
            0xFFF7F7F5.toInt() in foundColors,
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
            assertTrue("Expected #F7F7F5 in ${file.path}", content.contains("#F7F7F5", ignoreCase = true))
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
}
