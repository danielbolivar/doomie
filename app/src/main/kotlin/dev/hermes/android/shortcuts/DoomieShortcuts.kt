package dev.hermes.android.shortcuts

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.IconCompat
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.HomeListItem
import dev.hermes.android.widget.DoomieDeepLinks

/**
 * Manages Doomie's Android App Shortcuts (Pack A: Talk + New Chat + Top 2 Pinned/Active items)
 * and native Home-Screen Pinned Shortcuts (`ShortcutManagerCompat.requestPinShortcut`).
 *
 * Static shortcut (`res/xml/shortcuts.xml`) provides `New chat` immediately on install;
 * dynamic shortcuts provide `Talk · <Agent>` plus up to 2 pinned/recent Buddies, Groups, or Projects.
 */
object DoomieShortcuts {

    private const val STATIC_SHORTCUT_COUNT = 1
    private const val MAX_DYNAMIC_CHAT_ITEMS = 2
    private const val TALK_SHORTCUT_ID = "doomie_talk_default"
    private const val PINNED_TALK_PREFIX = "doomie_pin_talk_"
    private const val ITEM_SHORTCUT_PREFIX = "doomie_item_"
    private const val PINNED_ITEM_PREFIX = "doomie_pin_item_"
    private const val ICON_SIZE_PX = 108

    private const val MIDNIGHT_BG = 0xFF0E1117.toInt()
    private const val MIDNIGHT_MINT = 0xFF46DCA8.toInt()
    private const val TALK_DISC_BG = 0xFF17322A.toInt()
    private const val EYE_WHITE = 0xFFF4FFFB.toInt()

    /**
     * Picks up to [maxCount] items for the launcher long-press menu:
     * pinned entries always come first (preserving order), followed by top recent entries.
     */
    fun selectShortcutItems(
        items: List<HomeListItem>,
        maxCount: Int = MAX_DYNAMIC_CHAT_ITEMS,
    ): List<HomeListItem> {
        if (maxCount <= 0 || items.isEmpty()) return emptyList()
        val pinned = items.filter { it.isPinned }
        val unpinned = items.filterNot { it.isPinned }
        return (pinned + unpinned)
            .distinctBy { it.key }
            .take(maxCount)
    }

    /**
     * Publishes dynamic shortcuts (`Talk · <Agent>` + up to 2 pinned/recent items)
     * alongside the static `New chat` shortcut for a clean 4-slot launcher menu.
     */
    fun syncDynamicShortcuts(
        context: Context,
        defaultTalkAgent: AgentProfile,
        items: List<HomeListItem>,
    ) {
        runCatching {
            val launcherMax = ShortcutManagerCompat.getMaxShortcutCountPerActivity(context)
                .coerceAtLeast(4)
            val dynamicBudget = (launcherMax - STATIC_SHORTCUT_COUNT).coerceIn(1, 3)
            val itemSlots = (dynamicBudget - 1).coerceIn(0, MAX_DYNAMIC_CHAT_ITEMS)

            val shortcuts = buildList {
                add(buildTalkShortcut(context, defaultTalkAgent, id = TALK_SHORTCUT_ID, rank = 0))
                selectShortcutItems(items, maxCount = itemSlots).forEachIndexed { index, item ->
                    add(
                        buildHomeItemShortcut(
                            context = context,
                            item = item,
                            id = shortcutIdFor(ITEM_SHORTCUT_PREFIX, item.key),
                            rank = index + 1,
                        ),
                    )
                }
            }
            ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)
        }
    }

    fun isPinShortcutSupported(context: Context): Boolean =
        runCatching { ShortcutManagerCompat.isRequestPinShortcutSupported(context) }
            .getOrDefault(false)

    /**
     * Triggers the native Android "Add to Home screen" dialog for a specific Agent, Group, or Project.
     */
    fun requestPinHomeItemShortcut(context: Context, item: HomeListItem): Boolean {
        if (!isPinShortcutSupported(context)) return false
        val info = buildHomeItemShortcut(
            context = context,
            item = item,
            id = shortcutIdFor(PINNED_ITEM_PREFIX, item.key),
            rank = 0,
        )
        return runCatching {
            ShortcutManagerCompat.requestPinShortcut(context, info, null)
        }.getOrDefault(false)
    }

    /**
     * Triggers the native Android "Add to Home screen" dialog for direct Talk with [agent].
     */
    fun requestPinTalkShortcut(context: Context, agent: AgentProfile): Boolean {
        if (!isPinShortcutSupported(context)) return false
        val info = buildTalkShortcut(
            context = context,
            agent = agent,
            id = shortcutIdFor(PINNED_TALK_PREFIX, agent.id),
            rank = 0,
        )
        return runCatching {
            ShortcutManagerCompat.requestPinShortcut(context, info, null)
        }.getOrDefault(false)
    }

    internal fun buildTalkShortcut(
        context: Context,
        agent: AgentProfile,
        id: String,
        rank: Int,
    ): ShortcutInfoCompat {
        val cleanName = agent.displayName.trim().ifBlank { "Doomie" }
        val shortLabel = if (cleanName.equals("Doomie", ignoreCase = true)) {
            "Talk"
        } else {
            "Talk · $cleanName".take(22)
        }
        val longLabel = "Talk with $cleanName"
        val intent = DoomieDeepLinks.openVoiceIntent(context, agent.id.takeIf { it.isNotBlank() })

        return ShortcutInfoCompat.Builder(context, id)
            .setShortLabel(shortLabel)
            .setLongLabel(longLabel)
            .setIcon(IconCompat.createWithAdaptiveBitmap(renderTalkAdaptiveBitmap()))
            .setIntent(intent)
            .setRank(rank)
            .build()
    }

    internal fun buildHomeItemShortcut(
        context: Context,
        item: HomeListItem,
        id: String,
        rank: Int,
    ): ShortcutInfoCompat {
        val shortLabel = item.title.trim().ifBlank { "Doomie" }.take(22)
        val longLabel = when (item.kind) {
            HomeItemKind.AGENT -> "Chat with $shortLabel"
            HomeItemKind.GROUP -> "Open group $shortLabel"
            HomeItemKind.PROJECT -> "Open project $shortLabel"
        }
        val intent = when (item.kind) {
            HomeItemKind.PROJECT -> DoomieDeepLinks.openProjectIntent(context, item.targetId)
            HomeItemKind.AGENT -> DoomieDeepLinks.openChatIntent(
                context = context,
                agentId = item.targetId,
                sessionKey = item.key,
            )
            HomeItemKind.GROUP -> DoomieDeepLinks.openChatIntent(
                context = context,
                agentId = null,
                sessionKey = item.key,
            )
        }
        val bitmap = when (item.kind) {
            HomeItemKind.AGENT -> renderBuddyAdaptiveBitmap(item.accentHex.toInt())
            HomeItemKind.GROUP -> renderGroupAdaptiveBitmap(
                primaryAccent = item.accentHex.toInt(),
                secondaryAccent = item.secondaryAccentHex.toInt(),
            )
            HomeItemKind.PROJECT -> renderProjectAdaptiveBitmap(item.accentHex.toInt())
        }

        return ShortcutInfoCompat.Builder(context, id)
            .setShortLabel(shortLabel)
            .setLongLabel(longLabel)
            .setIcon(IconCompat.createWithAdaptiveBitmap(bitmap))
            .setIntent(intent)
            .setRank(rank)
            .build()
    }

    internal fun renderTalkAdaptiveBitmap(): Bitmap {
        val bitmap = Bitmap.createBitmap(ICON_SIZE_PX, ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(TALK_DISC_BG)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MIDNIGHT_MINT
            style = Paint.Style.FILL
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MIDNIGHT_MINT
            style = Paint.Style.STROKE
            strokeWidth = 4.8f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        // Mic capsule centered inside 30..78 adaptive safe zone
        canvas.drawRoundRect(RectF(45.5f, 32f, 62.5f, 60f), 8.5f, 8.5f, fillPaint)
        // Cradle arc
        canvas.drawArc(RectF(38.5f, 40f, 69.5f, 67f), 0f, 180f, false, strokePaint)
        // Stem and base
        canvas.drawLine(54f, 67f, 54f, 75.5f, strokePaint)
        canvas.drawLine(45.5f, 75.5f, 62.5f, 75.5f, strokePaint)
        return bitmap
    }

    internal fun renderBuddyAdaptiveBitmap(accentColor: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(ICON_SIZE_PX, ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bgColor = ColorUtils.blendARGB(MIDNIGHT_BG, accentColor, 0.24f)
        canvas.drawColor(bgColor)

        val earAndStem = ColorUtils.blendARGB(accentColor, Color.BLACK, 0.38f)
        val bottomShade = ColorUtils.blendARGB(accentColor, Color.BLACK, 0.22f)
        val tipHighlight = ColorUtils.blendARGB(accentColor, Color.WHITE, 0.72f)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        // Ears
        paint.color = earAndStem
        canvas.save()
        canvas.rotate(-10f, 32.5f, 58f)
        canvas.drawOval(RectF(28.2f, 51f, 36.8f, 65f), paint)
        canvas.restore()

        canvas.save()
        canvas.rotate(10f, 75.5f, 58f)
        canvas.drawOval(RectF(71.2f, 51f, 79.8f, 65f), paint)
        canvas.restore()

        // Antenna
        val stemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = earAndStem
            style = Paint.Style.STROKE
            strokeWidth = 2.8f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(54f, 40.5f, 54f, 33f, stemPaint)
        paint.color = tipHighlight
        canvas.drawCircle(54f, 31f, 3.2f, paint)

        // Buddy rounded body
        val bodyPath = Path().apply {
            moveTo(54f, 39.5f)
            cubicTo(68f, 39.5f, 75f, 46.8f, 75f, 59.5f)
            cubicTo(75f, 71.8f, 66.8f, 80f, 54f, 80f)
            cubicTo(41.2f, 80f, 33f, 71.8f, 33f, 59.5f)
            cubicTo(33f, 46.8f, 40f, 39.5f, 54f, 39.5f)
            close()
        }
        paint.color = accentColor
        canvas.drawPath(bodyPath, paint)

        // Clipped flat bottom shade
        canvas.save()
        canvas.clipPath(bodyPath)
        paint.color = bottomShade
        canvas.drawOval(RectF(28f, 71f, 80f, 94f), paint)
        canvas.restore()

        // Obsidian faceplate
        paint.color = MIDNIGHT_BG
        canvas.drawRoundRect(RectF(37.2f, 49.5f, 70.8f, 70f), 10.25f, 10.25f, paint)

        // Bright pill eyes
        paint.color = EYE_WHITE
        canvas.drawRoundRect(RectF(44.5f, 54.8f, 49.3f, 62.6f), 2.4f, 2.4f, paint)
        canvas.drawRoundRect(RectF(58.7f, 54.8f, 63.5f, 62.6f), 2.4f, 2.4f, paint)

        // Friendly smile
        val smilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.STROKE
            strokeWidth = 2f
            strokeCap = Paint.Cap.ROUND
        }
        val smilePath = Path().apply {
            moveTo(50.8f, 65.2f)
            quadTo(54f, 67.6f, 57.2f, 65.2f)
        }
        canvas.drawPath(smilePath, smilePaint)
        return bitmap
    }

    internal fun renderGroupAdaptiveBitmap(primaryAccent: Int, secondaryAccent: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(ICON_SIZE_PX, ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bgColor = ColorUtils.blendARGB(MIDNIGHT_BG, primaryAccent, 0.22f)
        canvas.drawColor(bgColor)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        // Back buddy (right)
        drawMiniBuddyFace(canvas, paint, cx = 63f, cy = 53f, radius = 15.5f, accent = secondaryAccent)
        // Subtle separation ring around front buddy
        paint.color = bgColor
        canvas.drawCircle(44.5f, 57.5f, 18.2f, paint)
        // Front buddy (left)
        drawMiniBuddyFace(canvas, paint, cx = 44.5f, cy = 57.5f, radius = 16.2f, accent = primaryAccent)
        return bitmap
    }

    private fun drawMiniBuddyFace(
        canvas: Canvas,
        paint: Paint,
        cx: Float,
        cy: Float,
        radius: Float,
        accent: Int,
    ) {
        paint.color = accent
        canvas.drawCircle(cx, cy, radius, paint)
        val visorW = radius * 1.42f
        val visorH = radius * 0.86f
        paint.color = MIDNIGHT_BG
        canvas.drawRoundRect(
            RectF(cx - visorW / 2f, cy - visorH / 2f, cx + visorW / 2f, cy + visorH / 2f),
            visorH / 2f,
            visorH / 2f,
            paint,
        )
        val eyeW = radius * 0.24f
        val eyeH = radius * 0.42f
        val eyeOffset = radius * 0.34f
        paint.color = EYE_WHITE
        canvas.drawRoundRect(
            RectF(cx - eyeOffset - eyeW / 2f, cy - eyeH / 2f, cx - eyeOffset + eyeW / 2f, cy + eyeH / 2f),
            eyeW / 2f,
            eyeW / 2f,
            paint,
        )
        canvas.drawRoundRect(
            RectF(cx + eyeOffset - eyeW / 2f, cy - eyeH / 2f, cx + eyeOffset + eyeW / 2f, cy + eyeH / 2f),
            eyeW / 2f,
            eyeW / 2f,
            paint,
        )
    }

    internal fun renderProjectAdaptiveBitmap(accentColor: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(ICON_SIZE_PX, ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bgColor = ColorUtils.blendARGB(MIDNIGHT_BG, accentColor, 0.22f)
        canvas.drawColor(bgColor)

        val tabColor = ColorUtils.blendARGB(accentColor, Color.BLACK, 0.18f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        // Folder back tab
        paint.color = tabColor
        canvas.drawRoundRect(RectF(33f, 38f, 56f, 52f), 5f, 5f, paint)
        // Folder main rounded body
        paint.color = accentColor
        canvas.drawRoundRect(RectF(33f, 44f, 75f, 70f), 7f, 7f, paint)
        // Subtle inner detail stripe
        paint.color = MIDNIGHT_BG
        canvas.drawRoundRect(RectF(41f, 54.5f, 61f, 58.5f), 2f, 2f, paint)
        return bitmap
    }

    private fun shortcutIdFor(prefix: String, raw: String): String {
        val safe = raw.replace(Regex("[^A-Za-z0-9_.-]"), "_").take(40)
        return "$prefix${safe.ifBlank { "default" }}"
    }
}
