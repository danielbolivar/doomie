package dev.hermes.android.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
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
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider as GlanceColorProvider
import dev.hermes.android.DoomieApplication
import dev.hermes.android.R
import dev.hermes.android.core.database.CachedWorkspaceSnapshot
import dev.hermes.android.core.database.HermesLocalCache
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.PinnedEntry
import dev.hermes.android.data.PreferencesStore
import dev.hermes.android.ui.theme.DarkTintaColors
import dev.hermes.android.ui.theme.LightTintaColors
import kotlinx.coroutines.flow.first

data class DoomieTalkWidgetState(
    val agentId: String,
    val agentName: String,
    val unreadCount: Int = 0,
    val latestPreview: String = "",
    val hasPendingApproval: Boolean = false,
    val voiceIntent: Intent,
    val chatIntent: Intent,
)

/**
 * Adaptive Light/Dark Tinta Glance home-screen widget displaying live unread badge,
 * latest message preview snippet, pending approval indicator, and direct New chat / Chat actions
 * for the pinned `defaultTalkAgent` (strictly NO TTS).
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
            val settings = preferencesStore.settingsFlow.first()
            val agentId = settings.defaultTalkAgentId.trim()
            val sessionKey = agentId.takeIf { it.isNotBlank() }
                ?.let { PinnedEntry.keyFor(HomeItemKind.AGENT, it) }

            val liveState = if (snapshotOverride == null) {
                (context.applicationContext as? DoomieApplication)
                    ?.repository
                    ?.state
                    ?.value
                    ?.takeIf { it.isHydrated && (it.agents.isNotEmpty() || it.sessions.isNotEmpty()) }
            } else {
                null
            }

            val agents = liveState?.agents
                ?: snapshotOverride?.agents
                ?: runCatching { HermesLocalCache(context).loadSnapshot().agents }.getOrDefault(emptyList())
            val groups = liveState?.groups
                ?: snapshotOverride?.groups
                ?: runCatching { HermesLocalCache(context).loadSnapshot().groups }.getOrDefault(emptyList())
            val projects = liveState?.projects
                ?: snapshotOverride?.projects
                ?: runCatching { HermesLocalCache(context).loadSnapshot().projects }.getOrDefault(emptyList())
            val sessions = liveState?.sessions
                ?: snapshotOverride?.sessions
                ?: runCatching { HermesLocalCache(context).loadSnapshot().sessions }.getOrDefault(emptyMap())

            val targetAgent = if (agentId.isNotBlank()) {
                agents.firstOrNull { it.id == agentId }
            } else {
                agents.firstOrNull()
            }
            val resolvedAgentKey = targetAgent?.id?.let { PinnedEntry.keyFor(HomeItemKind.AGENT, it) } ?: sessionKey
            val targetSession = resolvedAgentKey?.let { sessions[it] }

            val agentName = settings.defaultTalkAgentName
                .takeIf { it.isNotBlank() }
                ?: targetAgent?.displayName?.takeIf { it.isNotBlank() }
                ?: agentId.takeIf { it.isNotBlank() }?.replaceFirstChar { it.uppercase() }
                ?: "Doomie"

            val totalUnread = agents.sumOf { it.unreadCount } +
                groups.sumOf { it.unreadCount } +
                projects.sumOf { it.unreadCount }
            val unreadCount = if (agentId.isNotBlank() && targetAgent != null) {
                if (targetAgent.unreadCount > 0) targetAgent.unreadCount else totalUnread
            } else {
                totalUnread
            }

            val hasPendingApproval = targetAgent?.hasPendingApproval == true ||
                targetSession?.pendingApproval != null ||
                targetSession?.pendingClarify != null ||
                targetSession?.pendingSensitivePrompt != null ||
                agents.any { it.hasPendingApproval } ||
                sessions.values.any {
                    it.pendingApproval != null ||
                        it.pendingClarify != null ||
                        it.pendingSensitivePrompt != null
                }

            val rawPreview = targetSession?.messages
                ?.lastOrNull { it.text.isNotBlank() }
                ?.text
                ?: targetAgent?.lastPreview?.takeIf { it.isNotBlank() }
                ?: sessions.values.firstNotNullOfOrNull { s ->
                    s.messages.lastOrNull { it.text.isNotBlank() }?.text
                }
                ?: ""
            val latestPreview = dev.hermes.android.core.model.PreviewTextFormatter.stripMarkdown(
                raw = rawPreview,
                maxChars = 120,
            )

            return DoomieTalkWidgetState(
                agentId = agentId,
                agentName = agentName,
                unreadCount = unreadCount,
                latestPreview = latestPreview,
                hasPendingApproval = hasPendingApproval,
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
            val ids = manager.getGlanceIds(DoomieTalkWidget::class.java)
            val widget = DoomieTalkWidget()
            ids.forEach { glanceId ->
                widget.update(context, glanceId)
            }
        }
    }

    @Composable
    private fun DoomieWidgetContent(state: DoomieTalkWidgetState) {
        val context = LocalContext.current
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(Palette.BgColor)
                .padding(10.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Column(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(Palette.SurfaceColor)
                    .cornerRadius(20.dp)
                    .padding(14.dp),
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically,
                ) {
                    Text(
                        text = context.getString(R.string.app_name),
                        style = TextStyle(
                            color = Palette.MutedColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    if (state.hasPendingApproval) {
                        Box(
                            modifier = GlanceModifier
                                .background(Palette.AmberSurfaceColor)
                                .cornerRadius(10.dp)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = context.getString(R.string.widget_pending_approval),
                                style = TextStyle(
                                    color = Palette.AmberColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                maxLines = 1,
                            )
                        }
                        if (state.unreadCount > 0) {
                            Spacer(modifier = GlanceModifier.width(4.dp))
                        }
                    }
                    if (state.unreadCount > 0) {
                        Box(
                            modifier = GlanceModifier
                                .background(Palette.AccentColor)
                                .cornerRadius(10.dp)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = context.getString(R.string.widget_unread_badge, state.unreadCount),
                                style = TextStyle(
                                    color = Palette.OnAccentColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = state.agentName,
                    style = TextStyle(
                        color = Palette.InkColor,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = state.latestPreview.ifBlank { context.getString(R.string.widget_no_messages) },
                    style = TextStyle(
                        color = Palette.InkSecondaryColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                    ),
                    maxLines = 2,
                )
                Spacer(modifier = GlanceModifier.height(10.dp))
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically,
                ) {
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .height(40.dp)
                            .background(Palette.AccentColor)
                            .cornerRadius(20.dp)
                            .clickable(actionStartActivity(state.voiceIntent)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = context.getString(R.string.chat_new_chat),
                            style = TextStyle(
                                color = Palette.OnAccentColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .height(40.dp)
                            .background(Palette.Surface2Color)
                            .cornerRadius(20.dp)
                            .clickable(actionStartActivity(state.chatIntent)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = context.getString(R.string.widget_chat_button),
                            style = TextStyle(
                                color = Palette.InkColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
