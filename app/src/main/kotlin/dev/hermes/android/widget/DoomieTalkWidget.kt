package dev.hermes.android.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider as GlanceColorProvider
import dev.hermes.android.R
import dev.hermes.android.core.database.CachedWorkspaceSnapshot
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.DEFAULT_BUDDY_VISOR_HEX
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.PinnedEntry
import dev.hermes.android.core.model.TimestampFormat
import dev.hermes.android.data.PreferencesStore
import dev.hermes.android.ui.theme.DarkTintaColors
import dev.hermes.android.ui.theme.LightTintaColors

data class DoomieTalkWidgetState(
    val agentId: String,
    val agentName: String,
    val unreadCount: Int = 0,
    val latestPreview: String = "",
    val latestTimestamp: String = "",
    val hasPendingApproval: Boolean = false,
    val agentAccentHex: Long = 0xFF60A5FA,
    val agentVisorHex: Long = DEFAULT_BUDDY_VISOR_HEX,
    val agentShape: BuddyShape = BuddyShape.CLASSIC,
    val voiceIntent: Intent,
    val chatIntent: Intent,
)

/**
 * Widget 1 · Buddy Spotlight (4×2).
 * Single flat Doomie Tinta card (zero nested boxes) featuring the pinned Buddy (with Cream/custom visor),
 * clean latest message preview, unread / Needs OK indicator, and sleek New chat + Open chat pills.
 */
class DoomieTalkWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = loadWidgetState(context)
        provideContent {
            DoomieWidgetContent(state = state)
        }
    }

    object Palette {
        val BgColor: GlanceColorProvider = ColorProvider(
            day = LightTintaColors.bg,
            night = DarkTintaColors.bg,
        )
        val SurfaceColor: GlanceColorProvider = ColorProvider(
            day = LightTintaColors.surface,
            night = DarkTintaColors.surface,
        )
        val Surface2Color: GlanceColorProvider = ColorProvider(
            day = LightTintaColors.surfaceElevated,
            night = DarkTintaColors.surfaceElevated,
        )
        val AccentColor: GlanceColorProvider = ColorProvider(
            day = LightTintaColors.primary,
            night = DarkTintaColors.primary,
        )
        val OnAccentColor: GlanceColorProvider = ColorProvider(
            day = LightTintaColors.onPrimary,
            night = DarkTintaColors.onPrimary,
        )
        val InkColor: GlanceColorProvider = ColorProvider(
            day = LightTintaColors.ink,
            night = DarkTintaColors.ink,
        )
        val InkSecondaryColor: GlanceColorProvider = ColorProvider(
            day = LightTintaColors.inkSecondary,
            night = DarkTintaColors.inkSecondary,
        )
        val MutedColor: GlanceColorProvider = ColorProvider(
            day = LightTintaColors.inkMuted,
            night = DarkTintaColors.inkMuted,
        )
        val AmberColor: GlanceColorProvider = ColorProvider(
            day = LightTintaColors.amber,
            night = DarkTintaColors.amber,
        )
        val AmberSurfaceColor: GlanceColorProvider = ColorProvider(
            day = LightTintaColors.amberSurface,
            night = DarkTintaColors.amberSurface,
        )
    }

    companion object {
        suspend fun loadWidgetState(
            context: Context,
            preferencesStore: PreferencesStore = PreferencesStore(context),
            snapshotOverride: CachedWorkspaceSnapshot? = null,
        ): DoomieTalkWidgetState {
            val ws = DoomieWidgetWorkspaceLoader.load(context, preferencesStore, snapshotOverride)
            val agentId = ws.defaultTalkAgentId
            val sessionKey = agentId.takeIf { it.isNotBlank() }
                ?.let { PinnedEntry.keyFor(HomeItemKind.AGENT, it) }

            val targetAgent = if (agentId.isNotBlank()) {
                ws.agents.firstOrNull { it.id == agentId }
            } else {
                ws.agents.firstOrNull()
            }
            val resolvedAgentKey = targetAgent?.id?.let { PinnedEntry.keyFor(HomeItemKind.AGENT, it) } ?: sessionKey
            val targetSession = resolvedAgentKey?.let { ws.sessions[it] }

            val agentName = ws.defaultTalkAgentName
                .takeIf { it.isNotBlank() }
                ?: targetAgent?.displayName?.takeIf { it.isNotBlank() }
                ?: agentId.takeIf { it.isNotBlank() }?.replaceFirstChar { it.uppercase() }
                ?: "Doomie"

            val totalUnread = ws.agents.sumOf { it.unreadCount } +
                ws.groups.sumOf { it.unreadCount } +
                ws.projects.sumOf { it.unreadCount }
            val unreadCount = if (agentId.isNotBlank() && targetAgent != null) {
                if (targetAgent.unreadCount > 0) targetAgent.unreadCount else totalUnread
            } else {
                totalUnread
            }

            val hasPendingApproval = targetAgent?.hasPendingApproval == true ||
                targetSession?.pendingApproval != null ||
                targetSession?.pendingClarify != null ||
                targetSession?.pendingSensitivePrompt != null ||
                ws.agents.any { it.hasPendingApproval } ||
                ws.sessions.values.any {
                    it.pendingApproval != null ||
                        it.pendingClarify != null ||
                        it.pendingSensitivePrompt != null
                }

            val fallbackSession = ws.sessions.values.firstOrNull { s ->
                DoomieWidgetWorkspaceLoader.cleanLatestSessionPreview(s).isNotBlank()
            }
            val latestPreview = DoomieWidgetWorkspaceLoader.cleanLatestSessionPreview(
                session = targetSession ?: fallbackSession,
                fallbackPreview = targetAgent?.lastPreview.orEmpty(),
                maxChars = 120,
            )
            val rawTimestamp = targetSession?.messages?.lastOrNull()?.timestampLabel?.takeIf { it.isNotBlank() }
                ?: targetAgent?.lastActiveIso?.takeIf { it.isNotBlank() }
                ?: targetAgent?.lastUpdatedLabel.orEmpty()
            val latestTimestamp = TimestampFormat.formatSmartTimestamp(rawTimestamp)

            return DoomieTalkWidgetState(
                agentId = agentId,
                agentName = agentName,
                unreadCount = unreadCount,
                latestPreview = latestPreview,
                latestTimestamp = latestTimestamp,
                hasPendingApproval = hasPendingApproval,
                agentAccentHex = targetAgent?.accentHex ?: 0xFF60A5FA,
                agentVisorHex = ws.globalVisorHex,
                agentShape = targetAgent?.buddyShape ?: BuddyShape.CLASSIC,
                voiceIntent = DoomieDeepLinks.newChatIntent(context, agentId.takeIf { it.isNotBlank() }),
                chatIntent = DoomieDeepLinks.openChatIntent(
                    context = context,
                    agentId = agentId.takeIf { it.isNotBlank() },
                    sessionKey = sessionKey,
                ),
            )
        }

        suspend fun refreshAll(context: Context) {
            val manager = GlanceAppWidgetManager(context)
            runCatching {
                val widget = DoomieTalkWidget()
                manager.getGlanceIds(DoomieTalkWidget::class.java).forEach { widget.update(context, it) }
            }
            runCatching {
                val widget = DoomieQuickTalkWidget()
                manager.getGlanceIds(DoomieQuickTalkWidget::class.java).forEach { widget.update(context, it) }
            }
            runCatching {
                val widget = DoomieAgentDockWidget()
                manager.getGlanceIds(DoomieAgentDockWidget::class.java).forEach { widget.update(context, it) }
            }
            runCatching {
                val widget = DoomieInboxWidget()
                manager.getGlanceIds(DoomieInboxWidget::class.java).forEach { widget.update(context, it) }
            }
            runCatching {
                val widget = DoomieRoutinesWidget()
                manager.getGlanceIds(DoomieRoutinesWidget::class.java).forEach { widget.update(context, it) }
            }
        }
    }

    @Composable
    private fun DoomieWidgetContent(state: DoomieTalkWidgetState) {
        val context = LocalContext.current
        val buddyBitmap = DoomieWidgetBuddyRenderer.renderBuddyBitmap(
            accentColor = state.agentAccentHex.toInt(),
            visorColor = state.agentVisorHex.toInt(),
            shape = state.agentShape,
            sizePx = 120,
        )

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(DoomieWidgetPalette.SurfaceCard)
                .cornerRadius(24.dp)
                .clickable(actionStartActivity(state.chatIntent))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Image(
                    provider = ImageProvider(buddyBitmap),
                    contentDescription = state.agentName,
                    modifier = GlanceModifier.size(38.dp),
                )
                Spacer(modifier = GlanceModifier.width(10.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = state.agentName,
                        style = TextStyle(
                            color = DoomieWidgetPalette.Ink,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                    if (state.latestTimestamp.isNotBlank()) {
                        Text(
                            text = state.latestTimestamp,
                            style = TextStyle(
                                color = DoomieWidgetPalette.Muted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Normal,
                            ),
                            maxLines = 1,
                        )
                    }
                }
                if (state.hasPendingApproval) {
                    Box(
                        modifier = GlanceModifier
                            .background(DoomieWidgetPalette.AmberSurface)
                            .cornerRadius(999.dp)
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = context.getString(R.string.widget_needs_ok),
                            style = TextStyle(
                                color = DoomieWidgetPalette.Amber,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                        )
                    }
                } else if (state.unreadCount > 0) {
                    Box(
                        modifier = GlanceModifier
                            .background(DoomieWidgetPalette.AccentBlue)
                            .cornerRadius(999.dp)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (state.unreadCount > 99) "99+" else state.unreadCount.toString(),
                            style = TextStyle(
                                color = DoomieWidgetPalette.OnAccentBlue,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(modifier = GlanceModifier.height(10.dp))

            Text(
                text = state.latestPreview.ifBlank { context.getString(R.string.widget_no_messages) },
                style = TextStyle(
                    color = DoomieWidgetPalette.InkSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                ),
                maxLines = 2,
            )

            Spacer(modifier = GlanceModifier.height(12.dp))

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .height(36.dp)
                        .background(DoomieWidgetPalette.PrimaryPill)
                        .cornerRadius(18.dp)
                        .clickable(actionStartActivity(state.voiceIntent)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = context.getString(R.string.chat_new_chat),
                        style = TextStyle(
                            color = DoomieWidgetPalette.OnPrimaryPill,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                }
                Spacer(modifier = GlanceModifier.width(8.dp))
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .height(36.dp)
                        .background(DoomieWidgetPalette.TonalPill)
                        .cornerRadius(18.dp)
                        .clickable(actionStartActivity(state.chatIntent)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = context.getString(R.string.widget_open_chat_button),
                        style = TextStyle(
                            color = DoomieWidgetPalette.Ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
