package dev.hermes.android.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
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
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.PinnedEntry
import dev.hermes.android.data.PreferencesStore
import kotlinx.coroutines.flow.first

data class DoomieTalkWidgetState(
    val agentId: String,
    val agentName: String,
    val voiceIntent: Intent,
    val chatIntent: Intent,
)

/**
 * Midnight Mint Glance home-screen widget providing < 1 s direct launch to Talk or Chat
 * with the pinned `defaultTalkAgent`.
 */
class DoomieTalkWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = loadWidgetState(context)
        provideContent {
            DoomieWidgetContent(state = state)
        }
    }

    companion object {
        private val BgColor = Color(0xFF0E1117)
        private val SurfaceColor = Color(0xFF171B24)
        private val Surface2Color = Color(0xFF222835)
        private val AccentColor = Color(0xFF46DCA8)
        private val OnAccentColor = Color(0xFF06180F)
        private val InkColor = Color(0xFFE8EAEE)
        private val MutedColor = Color(0xFF8E97A6)

        suspend fun loadWidgetState(
            context: Context,
            preferencesStore: PreferencesStore = PreferencesStore(context),
        ): DoomieTalkWidgetState {
            val settings = preferencesStore.settingsFlow.first()
            val agentId = settings.defaultTalkAgentId.trim()
            val agentName = settings.defaultTalkAgentName
                .takeIf { it.isNotBlank() }
                ?: agentId.takeIf { it.isNotBlank() }?.replaceFirstChar { it.uppercase() }
                ?: "Doomie"
            val sessionKey = agentId.takeIf { it.isNotBlank() }
                ?.let { PinnedEntry.keyFor(HomeItemKind.AGENT, it) }

            return DoomieTalkWidgetState(
                agentId = agentId,
                agentName = agentName,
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
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(BgColor)
                .padding(12.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Column(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(SurfaceColor)
                    .cornerRadius(20.dp)
                    .padding(14.dp),
            ) {
                Text(
                    text = "Doomie",
                    style = TextStyle(
                        color = ColorProvider(MutedColor),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = state.agentName,
                    style = TextStyle(
                        color = ColorProvider(InkColor),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.height(12.dp))
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically,
                ) {
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .height(44.dp)
                            .background(AccentColor)
                            .cornerRadius(22.dp)
                            .clickable(actionStartActivity(state.voiceIntent)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "New chat",
                            style = TextStyle(
                                color = ColorProvider(OnAccentColor),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .height(44.dp)
                            .background(Surface2Color)
                            .cornerRadius(22.dp)
                            .clickable(actionStartActivity(state.chatIntent)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Chat",
                            style = TextStyle(
                                color = ColorProvider(InkColor),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                    }
                }
            }
        }
    }
}
