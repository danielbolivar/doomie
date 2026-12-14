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
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import dev.hermes.android.R
import dev.hermes.android.core.database.CachedWorkspaceSnapshot
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.PinnedEntry
import dev.hermes.android.data.PreferencesStore

data class WidgetDockEntry(
    val key: String,
    val label: String,
    val accentHex: Long,
    val visorHex: Long,
    val shape: BuddyShape,
    val hasPendingApproval: Boolean,
    val hasUnread: Boolean,
    val openIntent: Intent,
)

data class DoomieAgentDockWidgetState(
    val entries: List<WidgetDockEntry>,
    val fallbackHomeIntent: Intent,
)

/**
 * Widget 3 · Agent Dock (4×1).
 * Flat horizontal dock of up to 4 pinned/favorite agents & groups with real plush Buddies
 * and subtle unread/approval status dots for instant 1-tap access.
 */
class DoomieAgentDockWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = loadState(context)
        provideContent {
            AgentDockContent(state = state)
        }
    }

    companion object {
        suspend fun loadState(
            context: Context,
            preferencesStore: PreferencesStore = PreferencesStore(context),
            snapshotOverride: CachedWorkspaceSnapshot? = null,
        ): DoomieAgentDockWidgetState {
            val ws = DoomieWidgetWorkspaceLoader.load(context, preferencesStore, snapshotOverride)

            val agentEntries = ws.agents.map { ag ->
                val key = PinnedEntry.keyFor(HomeItemKind.AGENT, ag.id)
                val sess = ws.sessions[key]
                val pending = ag.hasPendingApproval ||
                    sess?.pendingApproval != null ||
                    sess?.pendingClarify != null ||
                    sess?.pendingSensitivePrompt != null
                Triple(
                    key in ws.pinnedKeys,
                    (if (pending) 2 else 0) + (if (ag.unreadCount > 0) 1 else 0),
                    WidgetDockEntry(
                        key = key,
                        label = ag.displayName.ifBlank { ag.id },
                        accentHex = ag.accentHex,
                        visorHex = ws.globalVisorHex,
                        shape = ag.buddyShape,
                        hasPendingApproval = pending,
                        hasUnread = ag.unreadCount > 0,
                        openIntent = DoomieDeepLinks.openChatIntent(
                            context = context,
                            agentId = ag.id,
                            sessionKey = key,
                        ),
                    ),
                )
            }
            val groupEntries = ws.groups.map { g ->
                val key = PinnedEntry.keyFor(HomeItemKind.GROUP, g.id)
                val sess = ws.sessions[key]
                val leadAgent = ws.agents.firstOrNull { it.id == g.memberIds.firstOrNull() }
                val pending = sess?.pendingApproval != null ||
                    sess?.pendingClarify != null ||
                    sess?.pendingSensitivePrompt != null
                Triple(
                    key in ws.pinnedKeys,
                    (if (pending) 2 else 0) + (if (g.unreadCount > 0) 1 else 0),
                    WidgetDockEntry(
                        key = key,
                        label = g.name,
                        accentHex = leadAgent?.accentHex ?: 0xFFA78BFA,
                        visorHex = ws.globalVisorHex,
                        shape = leadAgent?.buddyShape ?: BuddyShape.CLASSIC,
                        hasPendingApproval = pending,
                        hasUnread = g.unreadCount > 0,
                        openIntent = DoomieDeepLinks.openChatIntent(
                            context = context,
                            sessionKey = key,
                        ),
                    ),
                )
            }

            val prioritized = (agentEntries + groupEntries)
                .sortedWith(
                    compareByDescending<Triple<Boolean, Int, WidgetDockEntry>> { it.first }
                        .thenByDescending { it.second },
                )
                .map { it.third }
                .take(4)

            return DoomieAgentDockWidgetState(
                entries = prioritized,
                fallbackHomeIntent = DoomieWidgetWorkspaceLoader.openHomeIntent(context),
            )
        }
    }

    @Composable
    private fun AgentDockContent(state: DoomieAgentDockWidgetState) {
        val context = LocalContext.current
        if (state.entries.isEmpty()) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(DoomieWidgetPalette.SurfaceCard)
                    .cornerRadius(24.dp)
                    .clickable(actionStartActivity(state.fallbackHomeIntent))
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = context.getString(R.string.widget_connect_to_see_agents),
                    style = TextStyle(
                        color = DoomieWidgetPalette.Muted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }
            return
        }

        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(DoomieWidgetPalette.SurfaceCard)
                .cornerRadius(24.dp)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            state.entries.forEach { entry ->
                val statusDot = when {
                    entry.hasPendingApproval -> 0xFFE5AE58.toInt()
                    entry.hasUnread -> 0xFF60A5FA.toInt()
                    else -> null
                }
                val bmp = DoomieWidgetBuddyRenderer.renderBuddyBitmap(
                    accentColor = entry.accentHex.toInt(),
                    visorColor = entry.visorHex.toInt(),
                    shape = entry.shape,
                    sizePx = 112,
                    statusDotColor = statusDot,
                )
                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(actionStartActivity(entry.openIntent))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                ) {
                    Image(
                        provider = ImageProvider(bmp),
                        contentDescription = entry.label,
                        modifier = GlanceModifier.size(36.dp),
                    )
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    Text(
                        text = entry.label,
                        style = TextStyle(
                            color = DoomieWidgetPalette.InkSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

class DoomieAgentDockWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DoomieAgentDockWidget()
}
