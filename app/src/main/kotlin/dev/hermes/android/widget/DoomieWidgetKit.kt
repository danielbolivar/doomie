package dev.hermes.android.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.ColorUtils
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider as GlanceColorProvider
import dev.hermes.android.DoomieApplication
import dev.hermes.android.MainActivity
import dev.hermes.android.core.database.CachedWorkspaceSnapshot
import dev.hermes.android.core.database.HermesLocalCache
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.DEFAULT_BUDDY_VISOR_HEX
import dev.hermes.android.core.model.GroupRoom
import dev.hermes.android.core.model.HermesProject
import dev.hermes.android.core.model.HermesRoutine
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.PinnedEntry
import dev.hermes.android.core.model.PreviewTextFormatter
import dev.hermes.android.core.model.SyntheticInternalEventClassifier
import dev.hermes.android.data.PreferencesStore
import dev.hermes.android.ui.theme.DarkTintaColors
import dev.hermes.android.ui.theme.LightTintaColors
import kotlinx.coroutines.flow.first

/**
 * Shared flat Doomie Tinta colour tokens for all Glance home-screen widgets (Day & Night).
 * Every widget uses a single flat surface card — zero nested boxes, zero heavy borders.
 */
object DoomieWidgetPalette {
    val SurfaceCard: GlanceColorProvider = ColorProvider(
        day = LightTintaColors.bg,
        night = DarkTintaColors.surface,
    )
    val TonalPill: GlanceColorProvider = ColorProvider(
        day = LightTintaColors.surface,
        night = DarkTintaColors.surfaceElevated,
    )
    val PrimaryPill: GlanceColorProvider = ColorProvider(
        day = LightTintaColors.primary,
        night = DarkTintaColors.primary,
    )
    val OnPrimaryPill: GlanceColorProvider = ColorProvider(
        day = LightTintaColors.onPrimary,
        night = DarkTintaColors.onPrimary,
    )
    val AccentBlue: GlanceColorProvider = ColorProvider(
        day = LightTintaColors.accent,
        night = DarkTintaColors.accent,
    )
    val OnAccentBlue: GlanceColorProvider = ColorProvider(
        day = LightTintaColors.onAccent,
        night = DarkTintaColors.onAccent,
    )
    val Ink: GlanceColorProvider = ColorProvider(
        day = LightTintaColors.ink,
        night = DarkTintaColors.ink,
    )
    val InkSecondary: GlanceColorProvider = ColorProvider(
        day = LightTintaColors.inkSecondary,
        night = DarkTintaColors.inkSecondary,
    )
    val Muted: GlanceColorProvider = ColorProvider(
        day = LightTintaColors.inkMuted,
        night = DarkTintaColors.inkMuted,
    )
    val Dim: GlanceColorProvider = ColorProvider(
        day = LightTintaColors.inkDim,
        night = DarkTintaColors.inkDim,
    )
    val Hairline: GlanceColorProvider = ColorProvider(
        day = LightTintaColors.hairline,
        night = DarkTintaColors.hairline,
    )
    val Amber: GlanceColorProvider = ColorProvider(
        day = LightTintaColors.amber,
        night = DarkTintaColors.amber,
    )
    val AmberSurface: GlanceColorProvider = ColorProvider(
        day = LightTintaColors.amberSurface,
        night = DarkTintaColors.amberSurface,
    )
    val Mint: GlanceColorProvider = ColorProvider(
        day = LightTintaColors.success,
        night = DarkTintaColors.success,
    )
    val Danger: GlanceColorProvider = ColorProvider(
        day = LightTintaColors.danger,
        night = DarkTintaColors.danger,
    )
}

data class LoadedWidgetWorkspace(
    val agents: List<AgentProfile>,
    val groups: List<GroupRoom>,
    val projects: List<HermesProject>,
    val sessions: Map<String, ChatSession>,
    val routines: List<HermesRoutine>,
    val pinnedKeys: Set<String>,
    val defaultTalkAgentId: String,
    val defaultTalkAgentName: String,
    val globalVisorHex: Long,
)

object DoomieWidgetWorkspaceLoader {

    suspend fun load(
        context: Context,
        preferencesStore: PreferencesStore = PreferencesStore(context),
        snapshotOverride: CachedWorkspaceSnapshot? = null,
    ): LoadedWidgetWorkspace {
        val settings = preferencesStore.settingsFlow.first()
        val liveState = if (snapshotOverride == null) {
            (context.applicationContext as? DoomieApplication)
                ?.repository
                ?.state
                ?.value
                ?.takeIf {
                    it.isHydrated && (it.agents.isNotEmpty() || it.sessions.isNotEmpty() || it.routines.isNotEmpty())
                }
        } else {
            null
        }
        val fallbackSnapshot = if (liveState == null) {
            snapshotOverride ?: runCatching { HermesLocalCache(context).loadSnapshot() }.getOrNull()
        } else {
            null
        }

        val agents = liveState?.agents ?: fallbackSnapshot?.agents.orEmpty()
        val groups = liveState?.groups ?: fallbackSnapshot?.groups.orEmpty()
        val projects = liveState?.projects ?: fallbackSnapshot?.projects.orEmpty()
        val sessions = liveState?.sessions ?: fallbackSnapshot?.sessions.orEmpty()
        val routines = liveState?.routines ?: fallbackSnapshot?.routines.orEmpty()
        val pinnedKeys = settings.pinnedKeys.ifEmpty { fallbackSnapshot?.pinnedKeys.orEmpty() }

        return LoadedWidgetWorkspace(
            agents = agents,
            groups = groups,
            projects = projects,
            sessions = sessions,
            routines = routines,
            pinnedKeys = pinnedKeys,
            defaultTalkAgentId = settings.defaultTalkAgentId.trim(),
            defaultTalkAgentName = settings.defaultTalkAgentName.trim(),
            globalVisorHex = settings.globalBuddyVisorHex,
        )
    }

    fun cleanLatestSessionPreview(session: ChatSession?, fallbackPreview: String = "", maxChars: Int = 110): String {
        val fromSession = session?.messages
            ?.lastOrNull { m ->
                m.text.isNotBlank() &&
                    !(m.author == MessageAuthor.USER && SyntheticInternalEventClassifier.isSynthetic(m.text))
            }
            ?.text
        val safeFallback = fallbackPreview.takeUnless {
            SyntheticInternalEventClassifier.isSynthetic(it)
        }.orEmpty()
        val raw = fromSession ?: safeFallback
        return PreviewTextFormatter.stripMarkdown(raw = raw, maxChars = maxChars)
    }

    fun openHomeIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
}

/**
 * Renders crisp transparent-background plush `MidnightMintBuddy` bitmaps (respecting shape,
 * accent, global Cream/custom visor, clipped chin depth, and rosy blush) for Glance home widgets.
 */
object DoomieWidgetBuddyRenderer {

    private const val INK_DARK = 0xFF09090B.toInt()
    private const val LED_LIGHT = 0xFFF8FAFC.toInt()

    fun renderBuddyBitmap(
        accentColor: Int,
        visorColor: Int = DEFAULT_BUDDY_VISOR_HEX.toInt(),
        shape: BuddyShape = BuddyShape.CLASSIC,
        sizePx: Int = 128,
        statusDotColor: Int? = null,
    ): Bitmap {
        val px = sizePx.coerceIn(48, 256)
        val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val s = px / 120f

        val earAndStem = ColorUtils.blendARGB(accentColor, Color.BLACK, 0.40f)
        val bottomShade = ColorUtils.blendARGB(accentColor, Color.BLACK, 0.22f)
        val tipColor = ColorUtils.blendARGB(accentColor, Color.WHITE, 0.72f)
        val isLightVisor = ColorUtils.calculateLuminance(visorColor) > 0.45
        val ledColor = if (isLightVisor) INK_DARK else LED_LIGHT
        val blushColor = if (isLightVisor) 0x45E11D48 else 0x73FF8FA3

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        // 1. Appendages (ears & antenna for CLASSIC/CAT/etc.)
        when (shape) {
            BuddyShape.CLASSIC -> {
                fill.color = earAndStem
                canvas.drawOval(RectF(17.5f * s, 54.5f * s, 32.5f * s, 77.5f * s), fill)
                canvas.drawOval(RectF(87.5f * s, 54.5f * s, 102.5f * s, 77.5f * s), fill)
                stroke.color = earAndStem
                stroke.strokeWidth = 3.2f * s
                canvas.drawLine(60f * s, 33f * s, 60f * s, 20f * s, stroke)
                fill.color = tipColor
                canvas.drawCircle(60f * s, 16.5f * s, 5.2f * s, fill)
            }
            BuddyShape.CAT -> {
                fill.color = earAndStem
                val leftEar = Path().apply {
                    moveTo(30f * s, 50f * s)
                    lineTo(24f * s, 22f * s)
                    lineTo(50f * s, 38f * s)
                    close()
                }
                val rightEar = Path().apply {
                    moveTo(90f * s, 50f * s)
                    lineTo(96f * s, 22f * s)
                    lineTo(70f * s, 38f * s)
                    close()
                }
                canvas.drawPath(leftEar, fill)
                canvas.drawPath(rightEar, fill)
            }
            else -> {
                stroke.color = earAndStem
                stroke.strokeWidth = 3.0f * s
                canvas.drawLine(60f * s, 30f * s, 60f * s, 20f * s, stroke)
                fill.color = tipColor
                canvas.drawCircle(60f * s, 17f * s, 4.4f * s, fill)
            }
        }

        // 2. Shape body path
        val bodyPath = when (shape) {
            BuddyShape.CIRCLE -> Path().apply {
                addOval(RectF(22f * s, 27f * s, 98f * s, 103f * s), Path.Direction.CW)
            }
            BuddyShape.CUBE -> Path().apply {
                addRoundRect(RectF(22f * s, 30f * s, 98f * s, 102f * s), 20f * s, 20f * s, Path.Direction.CW)
            }
            BuddyShape.DIAMOND -> Path().apply {
                moveTo(60f * s, 22f * s)
                lineTo(101f * s, 64f * s)
                lineTo(60f * s, 105f * s)
                lineTo(19f * s, 64f * s)
                close()
            }
            BuddyShape.HEX -> Path().apply {
                moveTo(40f * s, 30f * s)
                lineTo(80f * s, 30f * s)
                lineTo(100f * s, 66f * s)
                lineTo(80f * s, 102f * s)
                lineTo(40f * s, 102f * s)
                lineTo(20f * s, 66f * s)
                close()
            }
            else -> Path().apply {
                moveTo(60f * s, 31f * s)
                cubicTo(85f * s, 31f * s, 97f * s, 44f * s, 97f * s, 67f * s)
                cubicTo(97f * s, 89f * s, 82f * s, 103f * s, 60f * s, 103f * s)
                cubicTo(38f * s, 103f * s, 23f * s, 89f * s, 23f * s, 67f * s)
                cubicTo(23f * s, 44f * s, 35f * s, 31f * s, 60f * s, 31f * s)
                close()
            }
        }

        fill.color = accentColor
        canvas.drawPath(bodyPath, fill)

        // Clipped lower chin depth
        canvas.save()
        canvas.clipPath(bodyPath)
        fill.color = bottomShade
        canvas.drawOval(RectF(12f * s, 90f * s, 108f * s, 134f * s), fill)
        canvas.restore()

        // 3. Visor faceplate
        val visorRect = if (shape == BuddyShape.CUBE) {
            RectF(31f * s, 49f * s, 89f * s, 84f * s)
        } else {
            RectF(32f * s, 50f * s, 88f * s, 85f * s)
        }
        val visorRadius = if (shape == BuddyShape.CUBE) 11.5f * s else 17.5f * s
        fill.color = visorColor
        canvas.drawRoundRect(visorRect, visorRadius, visorRadius, fill)
        if (isLightVisor) {
            stroke.color = 0x2409090B
            stroke.strokeWidth = 1.2f * s
            canvas.drawRoundRect(visorRect, visorRadius, visorRadius, stroke)
        }

        // 4. Rosy cheek blush
        fill.color = blushColor
        canvas.drawOval(RectF(35.1f * s, 73f * s, 41.9f * s, 77f * s), fill)
        canvas.drawOval(RectF(78.1f * s, 73f * s, 84.9f * s, 77f * s), fill)

        // 5. Crisp pill eyes + sweet smile
        fill.color = ledColor
        canvas.drawRoundRect(RectF(44f * s, 59f * s, 52f * s, 71f * s), 4f * s, 4f * s, fill)
        canvas.drawRoundRect(RectF(68f * s, 59f * s, 76f * s, 71f * s), 4f * s, 4f * s, fill)

        val smile = Path().apply {
            moveTo(55.5f * s, 77f * s)
            quadTo(60f * s, 80.2f * s, 64.5f * s, 77f * s)
        }
        stroke.color = ledColor
        stroke.strokeWidth = 2.3f * s
        canvas.drawPath(smile, stroke)

        // 6. Optional corner status dot (unread blue / needs-OK amber)
        if (statusDotColor != null) {
            fill.color = statusDotColor
            canvas.drawCircle(99f * s, 26f * s, 11f * s, fill)
        }

        return bitmap
    }

    fun renderMicGlyphBitmap(iconColor: Int, sizePx: Int = 72): Bitmap {
        val px = sizePx.coerceIn(36, 144)
        val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val s = px / 24f

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = iconColor
            style = Paint.Style.FILL
        }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = iconColor
            style = Paint.Style.STROKE
            strokeWidth = 2.1f * s
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        canvas.drawRoundRect(RectF(9.2f * s, 3f * s, 14.8f * s, 13.4f * s), 2.8f * s, 2.8f * s, fill)
        canvas.drawArc(RectF(6.2f * s, 6.2f * s, 17.8f * s, 16.8f * s), 0f, 180f, false, stroke)
        canvas.drawLine(12f * s, 16.8f * s, 12f * s, 20.5f * s, stroke)
        canvas.drawLine(8.8f * s, 20.5f * s, 15.2f * s, 20.5f * s, stroke)
        return bitmap
    }
}
