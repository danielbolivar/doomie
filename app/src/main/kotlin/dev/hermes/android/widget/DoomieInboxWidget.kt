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
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import dev.hermes.android.R
import dev.hermes.android.core.database.CachedWorkspaceSnapshot
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.PinnedEntry
import dev.hermes.android.core.model.TimestampFormat
import dev.hermes.android.data.PreferencesStore

data class WidgetInboxItem(
    val key: String,
    val title: String,
    val preview: String,
    val timestampLabel: String,
    val accentHex: Long,
    val visorHex: Long,
    val shape: BuddyShape,
    val unreadCount: Int,
    val hasPendingApproval: Boolean,
    val lastActivityEpochMillis: Long = 0L,
    val openIntent: Intent,
)

data class DoomieInboxWidgetState(
    val rows: List<WidgetInboxItem>,
    val fallbackHomeIntent: Intent,
)

/**
 * Widget 4 · Inbox & Approvals (4×2).
 * Quiet command center listing up to 3 priority conversations (pending approvals first,
 * then unread, then most recent) on a single flat Tinta card with hairline dividers.
 */
class DoomieInboxWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = loadState(context)
        provideContent {
            InboxWidgetContent(state = state)
        }
    }

    companion object {
        suspend fun loadState(
            context: Context,
            preferencesStore: PreferencesStore = PreferencesStore(context),
            snapshotOverride: CachedWorkspaceSnapshot? = null,
        ): DoomieInboxWidgetState {
            val ws = DoomieWidgetWorkspaceLoader.load(context, preferencesStore, snapshotOverride)

            val agentRows = ws.agents.map { ag ->
                val key = PinnedEntry.keyFor(HomeItemKind.AGENT, ag.id)
                val sess = ws.sessions[key]
                val pending = ag.hasPendingApproval ||
                    sess?.pendingApproval != null ||
                    sess?.pendingClarify != null ||
                    sess?.pendingSensitivePrompt != null
                val preview = when {
                    sess?.pendingApproval != null -> sess.pendingApproval!!.command.ifBlank { sess.pendingApproval!!.toolName }
                    else -> DoomieWidgetWorkspaceLoader.cleanLatestSessionPreview(
                        session = sess,
                        fallbackPreview = ag.lastPreview,
                        maxChars = 72,
                    )
                }
                val tsRaw = sess?.messages?.lastOrNull()?.timestampLabel?.takeIf { it.isNotBlank() }
                    ?: ag.lastActiveIso?.takeIf { it.isNotBlank() }
                    ?: ag.lastUpdatedLabel
                val ts = TimestampFormat.formatSmartTimestamp(tsRaw)
                val activityMillis = listOfNotNull(
                    TimestampFormat.parseEpochMillis(ag.lastActiveIso),
                    TimestampFormat.parseEpochMillis(sess?.messages?.lastOrNull()?.timestampLabel),
                    TimestampFormat.parseEpochMillis(ag.lastUpdatedLabel),
                ).maxOrNull() ?: 0L
                WidgetInboxItem(
                    key = key,
                    title = ag.displayName.ifBlank { ag.id },
                    preview = preview,
                    timestampLabel = ts,
                    accentHex = ag.accentHex,
                    visorHex = ws.globalVisorHex,
                    shape = ag.buddyShape,
                    unreadCount = ag.unreadCount,
                    hasPendingApproval = pending,
                    lastActivityEpochMillis = activityMillis,
                    openIntent = DoomieDeepLinks.openChatIntent(
                        context = context,
                        agentId = ag.id,
                        sessionKey = key,
                    ),
                )
            }

            val groupRows = ws.groups.map { g ->
                val key = PinnedEntry.keyFor(HomeItemKind.GROUP, g.id)
                val sess = ws.sessions[key]
                val leadAgent = ws.agents.firstOrNull { it.id == g.memberIds.firstOrNull() }
                val pending = sess?.pendingApproval != null ||
                    sess?.pendingClarify != null ||
                    sess?.pendingSensitivePrompt != null
                val preview = DoomieWidgetWorkspaceLoader.cleanLatestSessionPreview(
                    session = sess,
                    fallbackPreview = g.lastPreview,
                    maxChars = 72,
                )
                val tsRaw = sess?.messages?.lastOrNull()?.timestampLabel?.takeIf { it.isNotBlank() }
                    ?: g.lastActiveIso?.takeIf { it.isNotBlank() }
                    ?: g.lastUpdatedLabel
                val ts = TimestampFormat.formatSmartTimestamp(tsRaw)
                val activityMillis = listOfNotNull(
                    TimestampFormat.parseEpochMillis(g.lastActiveIso),
                    TimestampFormat.parseEpochMillis(sess?.messages?.lastOrNull()?.timestampLabel),
                    TimestampFormat.parseEpochMillis(g.lastUpdatedLabel),
                ).maxOrNull() ?: 0L
                WidgetInboxItem(
                    key = key,
                    title = g.name,
                    preview = preview,
                    timestampLabel = ts,
                    accentHex = leadAgent?.accentHex ?: 0xFFA78BFA,
                    visorHex = ws.globalVisorHex,
                    shape = leadAgent?.buddyShape ?: BuddyShape.CLASSIC,
                    unreadCount = g.unreadCount,
                    hasPendingApproval = pending,
                    lastActivityEpochMillis = activityMillis,
                    openIntent = DoomieDeepLinks.openChatIntent(
                        context = context,
                        sessionKey = key,
                    ),
                )
            }

            val sorted = (agentRows + groupRows)
                .sortedWith(
                    compareByDescending<WidgetInboxItem> { it.hasPendingApproval }
                        .thenByDescending { it.unreadCount }
                        .thenByDescending { it.key in ws.pinnedKeys }
                        .thenByDescending { it.lastActivityEpochMillis },
                )
                .take(3)

            return DoomieInboxWidgetState(
                rows = sorted,
                fallbackHomeIntent = DoomieWidgetWorkspaceLoader.openHomeIntent(context),
            )
        }
    }

    @Composable
    private fun InboxWidgetContent(state: DoomieInboxWidgetState) {
        val context = LocalContext.current
        if (state.rows.isEmpty()) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(DoomieWidgetPalette.SurfaceCard)
                    .cornerRadius(24.dp)
                    .clickable(actionStartActivity(state.fallbackHomeIntent))
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = context.getString(R.string.widget_no_messages),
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

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(DoomieWidgetPalette.SurfaceCard)
                .cornerRadius(24.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            state.rows.forEachIndexed { idx, row ->
                if (idx > 0) {
                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(DoomieWidgetPalette.Hairline),
                    ) {}
                }
                val bmp = DoomieWidgetBuddyRenderer.renderBuddyBitmap(
                    accentColor = row.accentHex.toInt(),
                    visorColor = row.visorHex.toInt(),
                    shape = row.shape,
                    sizePx = 96,
                )
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .clickable(actionStartActivity(row.openIntent))
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.Vertical.CenterVertically,
                ) {
                    Image(
                        provider = ImageProvider(bmp),
                        contentDescription = row.title,
                        modifier = GlanceModifier.size(32.dp),
                    )
                    Spacer(modifier = GlanceModifier.width(10.dp))
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Vertical.CenterVertically,
                        ) {
                            Text(
                                text = row.title,
                                style = TextStyle(
                                    color = DoomieWidgetPalette.Ink,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                maxLines = 1,
                                modifier = GlanceModifier.defaultWeight(),
                            )
                            Spacer(modifier = GlanceModifier.width(6.dp))
                            when {
                                row.hasPendingApproval -> Box(
                                    modifier = GlanceModifier
                                        .background(DoomieWidgetPalette.AmberSurface)
                                        .cornerRadius(999.dp)
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = context.getString(R.string.widget_needs_ok),
                                        style = TextStyle(
                                            color = DoomieWidgetPalette.Amber,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        maxLines = 1,
                                    )
                                }
                                row.unreadCount > 0 -> Box(
                                    modifier = GlanceModifier
                                        .background(DoomieWidgetPalette.AccentBlue)
                                        .cornerRadius(999.dp)
                                        .padding(horizontal = 6.dp, vertical = 1.dp),
                                ) {
                                    Text(
                                        text = if (row.unreadCount > 99) "99+" else row.unreadCount.toString(),
                                        style = TextStyle(
                                            color = DoomieWidgetPalette.OnAccentBlue,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        maxLines = 1,
                                    )
                                }
                                row.timestampLabel.isNotBlank() -> Text(
                                    text = row.timestampLabel,
                                    style = TextStyle(
                                        color = DoomieWidgetPalette.Muted,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Normal,
                                    ),
                                    maxLines = 1,
                                )
                            }
                        }
                        Text(
                            text = row.preview.ifBlank { context.getString(R.string.widget_no_messages) },
                            style = TextStyle(
                                color = DoomieWidgetPalette.Muted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Normal,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

class DoomieInboxWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DoomieInboxWidget()
}
