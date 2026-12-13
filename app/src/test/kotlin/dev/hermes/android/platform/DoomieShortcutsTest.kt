package dev.hermes.android.platform

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import dev.hermes.android.DeepLinkTarget
import dev.hermes.android.MainActivity
import dev.hermes.android.R
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.HomeListItem
import dev.hermes.android.core.model.PinnedEntry
import dev.hermes.android.shortcuts.DoomieShortcuts
import dev.hermes.android.widget.DoomieDeepLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.xmlpull.v1.XmlPullParser

@RunWith(RobolectricTestRunner::class)
class DoomieShortcutsTest {

    private val context: Context
        get() = RuntimeEnvironment.getApplication()

    @Test
    fun `static shortcuts xml and shortcut vector icons inflate cleanly`() {
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_shortcut_talk))
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_shortcut_new_chat))

        var foundShortcutsRoot = false
        var foundNewChatShortcut = false
        var shortcutTargetPackage: String? = null
        var shortcutTargetClass: String? = null
        var shortcutAction: String? = null
        context.resources.getXml(R.xml.shortcuts).use { parser ->
            val androidNs = "http://schemas.android.com/apk/res/android"
            while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG) {
                    if (parser.name == "shortcuts") foundShortcutsRoot = true
                    if (parser.name == "shortcut") foundNewChatShortcut = true
                    if (parser.name == "intent") {
                        shortcutTargetPackage = parser.getAttributeValue(androidNs, "targetPackage")
                        shortcutTargetClass = parser.getAttributeValue(androidNs, "targetClass")
                        shortcutAction = parser.getAttributeValue(androidNs, "action")
                    }
                }
                parser.next()
            }
        }
        assertTrue("Expected <shortcuts> root in shortcuts.xml", foundShortcutsRoot)
        assertTrue("Expected at least one static <shortcut> in shortcuts.xml", foundNewChatShortcut)
        assertEquals(context.packageName, shortcutTargetPackage)
        assertEquals(MainActivity::class.java.name, shortcutTargetClass)
        assertEquals(DoomieDeepLinks.ACTION_NEW_CHAT, shortcutAction)

        val resolvedStaticIntent = Intent(shortcutAction).apply {
            component = ComponentName(shortcutTargetPackage!!, shortcutTargetClass!!)
        }
        assertNotNull(context.packageManager.resolveActivity(resolvedStaticIntent, 0))
        assertEquals(DeepLinkTarget.NewChat(agentId = null), MainActivity.extractDeepLink(resolvedStaticIntent))
    }

    @Test
    fun `deep links extract NewChat and Project intents cleanly`() {
        val newChatIntent = DoomieDeepLinks.newChatIntent(context, agentId = "spark")
        assertEquals(
            DeepLinkTarget.NewChat(agentId = "spark"),
            MainActivity.extractDeepLink(newChatIntent),
        )

        val projectIntent = DoomieDeepLinks.openProjectIntent(context, projectId = "proj-hermes")
        assertEquals(
            DeepLinkTarget.Project(projectId = "proj-hermes"),
            MainActivity.extractDeepLink(projectIntent),
        )
    }

    @Test
    fun `selectShortcutItems prioritizes pinned entries and falls back to top recent`() {
        val items = listOf(
            homeItem("spark", HomeItemKind.AGENT, "Spark", pinned = false),
            homeItem("ops", HomeItemKind.AGENT, "Ops", pinned = true),
            homeItem("council", HomeItemKind.GROUP, "Council", pinned = false),
            homeItem("hermes", HomeItemKind.PROJECT, "Hermes", pinned = true),
        )

        val selected = DoomieShortcuts.selectShortcutItems(items, maxCount = 2)
        assertEquals(listOf("agent:ops", "project:hermes"), selected.map { it.key })

        val onlyOnePinned = items.map { it.copy(isPinned = it.targetId == "ops") }
        val fallback = DoomieShortcuts.selectShortcutItems(onlyOnePinned, maxCount = 2)
        assertEquals(listOf("agent:ops", "agent:spark"), fallback.map { it.key })
    }

    @Test
    fun `shortcut builders produce expected labels intents and 108px adaptive bitmaps`() {
        val agentItem = homeItem("spark", HomeItemKind.AGENT, "Spark", pinned = true)
        val agentInfo = DoomieShortcuts.buildHomeItemShortcut(context, agentItem, id = "agent_test", rank = 0)
        assertEquals("Spark", agentInfo.shortLabel.toString())
        assertEquals(DoomieDeepLinks.ACTION_OPEN_CHAT, agentInfo.intent.action)
        assertEquals("spark", agentInfo.intent.getStringExtra(DoomieDeepLinks.EXTRA_AGENT_ID))

        val groupItem = homeItem("council", HomeItemKind.GROUP, "Council", pinned = true)
        val groupInfo = DoomieShortcuts.buildHomeItemShortcut(context, groupItem, id = "grp_test", rank = 1)
        assertEquals("Council", groupInfo.shortLabel.toString())
        assertEquals(DoomieDeepLinks.ACTION_OPEN_CHAT, groupInfo.intent.action)
        assertEquals("group:council", groupInfo.intent.getStringExtra(DoomieDeepLinks.EXTRA_SESSION_KEY))

        val projectItem = homeItem("hermes", HomeItemKind.PROJECT, "Hermes", pinned = true)
        val projectInfo = DoomieShortcuts.buildHomeItemShortcut(context, projectItem, id = "proj_test", rank = 2)
        assertEquals(DoomieDeepLinks.ACTION_OPEN_PROJECT, projectInfo.intent.action)
        assertEquals("hermes", projectInfo.intent.getStringExtra(DoomieDeepLinks.EXTRA_PROJECT_ID))

        val buddyBmp = DoomieShortcuts.renderBuddyAdaptiveBitmap(0xFF46DCA8.toInt())
        val groupBmp = DoomieShortcuts.renderGroupAdaptiveBitmap(0xFF46DCA8.toInt(), 0xFF8EC3FF.toInt())
        val projectBmp = DoomieShortcuts.renderProjectAdaptiveBitmap(0xFFFFD27A.toInt())

        listOf(buddyBmp, groupBmp, projectBmp).forEach { bmp ->
            assertEquals(108, bmp.width)
            assertEquals(108, bmp.height)
        }

        // Direct Share metadata on Buddy & Group shortcuts
        assertTrue(agentInfo.categories?.contains(DoomieShortcuts.SHARE_TARGET_CATEGORY) == true)
        assertTrue(groupInfo.categories?.contains(DoomieShortcuts.SHARE_TARGET_CATEGORY) == true)
        assertEquals(
            "agent:spark",
            DoomieShortcuts.sessionKeyFromShortcutId(DoomieShortcuts.directShareShortcutIdFor("agent:spark")),
        )
        assertEquals(
            "group:council",
            DoomieShortcuts.sessionKeyFromShortcutId(DoomieShortcuts.directShareShortcutIdFor("group:council")),
        )
    }

    @Test
    fun `shortcuts xml declares share-target and MainActivity extracts direct share shortcut id`() {
        var foundShareTarget = false
        var shareCategory: String? = null
        context.resources.getXml(R.xml.shortcuts).use { parser ->
            val androidNs = "http://schemas.android.com/apk/res/android"
            while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG) {
                    if (parser.name == "share-target") foundShareTarget = true
                    if (parser.name == "category") {
                        shareCategory = parser.getAttributeValue(androidNs, "name")
                    }
                }
                parser.next()
            }
        }
        assertTrue("Expected <share-target> in shortcuts.xml", foundShareTarget)
        assertEquals(DoomieShortcuts.SHARE_TARGET_CATEGORY, shareCategory)

        val directShareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "Check this article")
            putExtra(
                androidx.core.content.pm.ShortcutManagerCompat.EXTRA_SHORTCUT_ID,
                DoomieShortcuts.directShareShortcutIdFor("agent:spark"),
            )
        }
        val target = MainActivity.extractDeepLink(directShareIntent) as DeepLinkTarget.Share
        assertEquals("Check this article", target.text)
        assertEquals(DoomieShortcuts.directShareShortcutIdFor("agent:spark"), target.shortcutId)
    }

    private fun homeItem(
        id: String,
        kind: HomeItemKind,
        title: String,
        pinned: Boolean,
    ): HomeListItem = HomeListItem(
        key = PinnedEntry.keyFor(kind, id),
        kind = kind,
        targetId = id,
        title = title,
        preview = "",
        timestampLabel = "now",
        isPinned = pinned,
    )
}
