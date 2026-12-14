package dev.hermes.android.shortcuts

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.app.Person
import androidx.core.content.LocusIdCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.IconCompat
import dev.hermes.android.R
import dev.hermes.android.core.model.DEFAULT_BUDDY_VISOR_HEX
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

    const val SHARE_TARGET_CATEGORY = "dev.hermes.android.category.SHARE_TARGET"
    private const val STATIC_SHORTCUT_COUNT = 1
    private const val MAX_DYNAMIC_CHAT_ITEMS = 3
    private const val MAX_DIRECT_SHARE_ITEMS = 4
    private const val ITEM_SHORTCUT_PREFIX = "doomie_item_"
    private const val DIRECT_SHARE_PREFIX = "doomie_share_"
    private const val PINNED_ITEM_PREFIX = "doomie_pin_item_"
    private const val ICON_SIZE_PX = 108

    private const val MIDNIGHT_BG = 0xFF0E1117.toInt()
    private const val MIDNIGHT_MINT = 0xFF60A5FA.toInt()
    private const val TALK_DISC_BG = 0xFF17322A.toInt()
    private const val EYE_WHITE = 0xFFF4FFFB.toInt()
    private const val EYE_DARK = 0xFF0F1117.toInt()

    fun directShareShortcutIdFor(sessionKey: String): String =
        "$DIRECT_SHARE_PREFIX$sessionKey"

    fun sessionKeyFromShortcutId(shortcutId: String?): String? {
        val raw = shortcutId?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return when {
            raw.startsWith(DIRECT_SHARE_PREFIX) -> raw.removePrefix(DIRECT_SHARE_PREFIX).takeIf { it.isNotBlank() }
            raw.startsWith("agent:") || raw.startsWith("group:") -> raw
            else -> null
        }
    }

    fun selectDirectShareItems(
        items: List<HomeListItem>,
        maxCount: Int = MAX_DIRECT_SHARE_ITEMS,
    ): List<HomeListItem> {
        val shareable = items.filter { it.kind == HomeItemKind.AGENT || it.kind == HomeItemKind.GROUP }
        return selectShortcutItems(shareable, maxCount = maxCount)
    }

    /**
     * Reports shortcut usage to Android so Doomie buddies rank higher in the system Share Sheet
     * and Direct Share row.
     */
    fun reportChatUsed(context: Context, sessionKey: String) {
        if (!sessionKey.startsWith("agent:") && !sessionKey.startsWith("group:")) return
        runCatching {
            ShortcutManagerCompat.reportShortcutUsed(context, directShareShortcutIdFor(sessionKey))
        }
    }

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
     * Publishes dynamic shortcuts (up to 3 pinned/recent agents, groups, or projects)
     * alongside the static `New chat` shortcut for a clean 4-slot launcher menu,
     * plus long-lived Android Direct Share targets (with Buddy/Group avatars) for quick sharing.
     */
    fun syncDynamicShortcuts(
        context: Context,
        items: List<HomeListItem>,
        visorColor: Int = DEFAULT_BUDDY_VISOR_HEX.toInt(),
    ) {
        runCatching {
            val launcherMax = ShortcutManagerCompat.getMaxShortcutCountPerActivity(context)
                .coerceAtLeast(4)
            val dynamicBudget = (launcherMax - STATIC_SHORTCUT_COUNT).coerceIn(1, MAX_DYNAMIC_CHAT_ITEMS)

            val shortcuts = selectShortcutItems(items, maxCount = dynamicBudget).mapIndexed { index, item ->
                val isShareable = item.kind == HomeItemKind.AGENT || item.kind == HomeItemKind.GROUP
                buildHomeItemShortcut(
                    context = context,
                    item = item,
                    id = if (isShareable) directShareShortcutIdFor(item.key) else shortcutIdFor(ITEM_SHORTCUT_PREFIX, item.key),
                    rank = index,
                    visorColor = visorColor,
                    enableDirectShare = isShareable,
                )
            }
            ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)

            // Push ALL top pinned/recent Buddies & Groups via pushDynamicShortcut (in reverse rank
            // order so rank 0 lands highest) so Android 11–17's ShortcutManager & OEM Share Sheets
            // (including HyperOS/MIUI) index them into the Direct Share carousel immediately.
            selectDirectShareItems(items, maxCount = MAX_DIRECT_SHARE_ITEMS)
                .withIndex()
                .reversed()
                .forEach { (idx, item) ->
                    val shareShortcut = buildHomeItemShortcut(
                        context = context,
                        item = item,
                        id = directShareShortcutIdFor(item.key),
                        rank = idx,
                        visorColor = visorColor,
                        enableDirectShare = true,
                    )
                    ShortcutManagerCompat.pushDynamicShortcut(context, shareShortcut)
                }
        }
    }

    fun isPinShortcutSupported(context: Context): Boolean =
        runCatching { ShortcutManagerCompat.isRequestPinShortcutSupported(context) }
            .getOrDefault(false)

    /**
     * Triggers the native Android "Add to Home screen" dialog for a specific Agent, Group, or Project.
     */
    fun requestPinHomeItemShortcut(
        context: Context,
        item: HomeListItem,
        visorColor: Int = DEFAULT_BUDDY_VISOR_HEX.toInt(),
    ): Boolean {
        if (!isPinShortcutSupported(context)) return false
        val info = buildHomeItemShortcut(
            context = context,
            item = item,
            id = shortcutIdFor(PINNED_ITEM_PREFIX, item.key),
            rank = 0,
            visorColor = visorColor,
            enableDirectShare = false,
        )
        return runCatching {
            ShortcutManagerCompat.requestPinShortcut(context, info, null)
        }.getOrDefault(false)
    }

    internal fun buildHomeItemShortcut(
        context: Context,
        item: HomeListItem,
        id: String,
        rank: Int,
        visorColor: Int = DEFAULT_BUDDY_VISOR_HEX.toInt(),
        enableDirectShare: Boolean = item.kind == HomeItemKind.AGENT || item.kind == HomeItemKind.GROUP,
    ): ShortcutInfoCompat {
        val shortLabel = item.title.trim().ifBlank { context.getString(R.string.app_name) }.take(22)
        val longLabel = when (item.kind) {
            HomeItemKind.AGENT -> context.getString(R.string.shortcut_chat_with, shortLabel)
            HomeItemKind.GROUP -> context.getString(R.string.shortcut_open_group, shortLabel)
            HomeItemKind.PROJECT -> context.getString(R.string.shortcut_open_project, shortLabel)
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
            HomeItemKind.AGENT -> renderBuddyAdaptiveBitmap(item.accentHex.toInt(), visorColor)
            HomeItemKind.GROUP -> renderGroupAdaptiveBitmap(
                primaryAccent = item.accentHex.toInt(),
                secondaryAccent = item.secondaryAccentHex.toInt(),
                visorColor = visorColor,
            )
            HomeItemKind.PROJECT -> renderProjectAdaptiveBitmap(item.accentHex.toInt())
        }
        val icon = IconCompat.createWithAdaptiveBitmap(bitmap)

        val builder = ShortcutInfoCompat.Builder(context, id)
            .setShortLabel(shortLabel)
            .setLongLabel(longLabel)
            .setIcon(icon)
            .setIntent(intent)
            .setRank(rank)

        if (enableDirectShare) {
            builder
                .setLongLived(true)
                .setLocusId(LocusIdCompat(id))
                .setCategories(setOf(SHARE_TARGET_CATEGORY))
                .setPerson(
                    Person.Builder()
                        .setName(shortLabel)
                        .setKey(item.key)
                        .setIcon(icon)
                        .build(),
                )
        }
        return builder.build()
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

    internal fun renderBuddyAdaptiveBitmap(
        accentColor: Int,
        visorColor: Int = MIDNIGHT_BG,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(ICON_SIZE_PX, ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bgColor = ColorUtils.blendARGB(MIDNIGHT_BG, accentColor, 0.24f)
        canvas.drawColor(bgColor)

        val earAndStem = ColorUtils.blendARGB(accentColor, Color.BLACK, 0.38f)
        val bottomShade = ColorUtils.blendARGB(accentColor, Color.BLACK, 0.22f)
        val tipHighlight = ColorUtils.blendARGB(accentColor, Color.WHITE, 0.72f)
        val eyeColor = if (ColorUtils.calculateLuminance(visorColor) > 0.52) EYE_DARK else EYE_WHITE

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

        // Visor faceplate
        paint.color = visorColor
        canvas.drawRoundRect(RectF(37.2f, 49.5f, 70.8f, 70f), 10.25f, 10.25f, paint)

        // Crisp pill eyes
        paint.color = eyeColor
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

    internal fun renderGroupAdaptiveBitmap(
        primaryAccent: Int,
        secondaryAccent: Int,
        visorColor: Int = MIDNIGHT_BG,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(ICON_SIZE_PX, ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bgColor = ColorUtils.blendARGB(MIDNIGHT_BG, primaryAccent, 0.22f)
        canvas.drawColor(bgColor)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        // Back buddy (right)
        drawMiniBuddyFace(canvas, paint, cx = 63f, cy = 53f, radius = 15.5f, accent = secondaryAccent, visorColor = visorColor)
        // Subtle separation ring around front buddy
        paint.color = bgColor
        canvas.drawCircle(44.5f, 57.5f, 18.2f, paint)
        // Front buddy (left)
        drawMiniBuddyFace(canvas, paint, cx = 44.5f, cy = 57.5f, radius = 16.2f, accent = primaryAccent, visorColor = visorColor)
        return bitmap
    }

    private fun drawMiniBuddyFace(
        canvas: Canvas,
        paint: Paint,
        cx: Float,
        cy: Float,
        radius: Float,
        accent: Int,
        visorColor: Int = MIDNIGHT_BG,
    ) {
        val eyeColor = if (ColorUtils.calculateLuminance(visorColor) > 0.52) EYE_DARK else EYE_WHITE
        paint.color = accent
        canvas.drawCircle(cx, cy, radius, paint)
        val visorW = radius * 1.42f
        val visorH = radius * 0.86f
        paint.color = visorColor
        canvas.drawRoundRect(
            RectF(cx - visorW / 2f, cy - visorH / 2f, cx + visorW / 2f, cy + visorH / 2f),
            visorH / 2f,
            visorH / 2f,
            paint,
        )
        val eyeW = radius * 0.24f
        val eyeH = radius * 0.42f
        val eyeOffset = radius * 0.34f
        paint.color = eyeColor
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
