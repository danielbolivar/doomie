package dev.hermes.android.widget

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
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
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import dev.hermes.android.R
import dev.hermes.android.core.database.CachedWorkspaceSnapshot
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.DEFAULT_BUDDY_VISOR_HEX
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.PinnedEntry
import dev.hermes.android.data.PreferencesStore

data class DoomieQuickTalkWidgetState(
    val agentName: String,
    val accentHex: Long,
    val visorHex: Long,
    val shape: BuddyShape,
    val chatIntent: Intent,
    val voiceIntent: Intent,
)

/**
 * Widget 2 · Quick Talk Pill (4×1).
 * Ultra-minimal flat capsule with plush Buddy, "Ask <Agent>…" tap-to-chat prompt,
 * and one-tap primary mic button for instant voice dictation.
 */
class DoomieQuickTalkWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = loadState(context)
        provideContent {
            QuickTalkContent(state = state)
        }
    }

    companion object {
        suspend fun loadState(
            context: Context,
            preferencesStore: PreferencesStore = PreferencesStore(context),
            snapshotOverride: CachedWorkspaceSnapshot? = null,
        ): DoomieQuickTalkWidgetState {
            val ws = DoomieWidgetWorkspaceLoader.load(context, preferencesStore, snapshotOverride)
            val targetAgent = if (ws.defaultTalkAgentId.isNotBlank()) {
                ws.agents.firstOrNull { it.id == ws.defaultTalkAgentId }
            } else {
                ws.agents.firstOrNull()
            }
            val agentId = targetAgent?.id ?: ws.defaultTalkAgentId
            val agentName = ws.defaultTalkAgentName.ifBlank {
                targetAgent?.displayName?.ifBlank { "Doomie" } ?: "Doomie"
            }
            val sessionKey = agentId.takeIf { it.isNotBlank() }?.let { PinnedEntry.keyFor(HomeItemKind.AGENT, it) }
            return DoomieQuickTalkWidgetState(
                agentName = agentName,
                accentHex = targetAgent?.accentHex ?: 0xFF60A5FA,
                visorHex = ws.globalVisorHex.takeIf { it != 0L } ?: DEFAULT_BUDDY_VISOR_HEX,
                shape = targetAgent?.buddyShape ?: BuddyShape.CLASSIC,
                chatIntent = DoomieDeepLinks.openChatIntent(
                    context = context,
                    agentId = agentId.takeIf { it.isNotBlank() },
                    sessionKey = sessionKey,
                ),
                voiceIntent = DoomieDeepLinks.openVoiceIntent(
                    context = context,
                    agentId = agentId.takeIf { it.isNotBlank() },
                ),
            )
        }
    }

    @Composable
    private fun QuickTalkContent(state: DoomieQuickTalkWidgetState) {
        val context = LocalContext.current
        val isNight = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val micIconColor = if (isNight) 0xFF09090B.toInt() else 0xFFFFFFFF.toInt()
        val buddyBitmap = DoomieWidgetBuddyRenderer.renderBuddyBitmap(
            accentColor = state.accentHex.toInt(),
            visorColor = state.visorHex.toInt(),
            shape = state.shape,
            sizePx = 108,
        )
        val micBitmap = DoomieWidgetBuddyRenderer.renderMicGlyphBitmap(
            iconColor = micIconColor,
            sizePx = 64,
        )

        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(DoomieWidgetPalette.SurfaceCard)
                .cornerRadius(999.dp)
                .clickable(actionStartActivity(state.chatIntent))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Image(
                provider = ImageProvider(buddyBitmap),
                contentDescription = state.agentName,
                modifier = GlanceModifier.size(34.dp),
            )
            Spacer(modifier = GlanceModifier.width(10.dp))
            Text(
                text = context.getString(R.string.widget_quick_talk_prompt, state.agentName),
                style = TextStyle(
                    color = DoomieWidgetPalette.Muted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight(),
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            Box(
                modifier = GlanceModifier
                    .size(36.dp)
                    .background(DoomieWidgetPalette.PrimaryPill)
                    .cornerRadius(18.dp)
                    .clickable(actionStartActivity(state.voiceIntent)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(micBitmap),
                    contentDescription = context.getString(R.string.widget_voice_button),
                    modifier = GlanceModifier.size(18.dp),
                )
            }
        }
    }
}

class DoomieQuickTalkWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DoomieQuickTalkWidget()
}
