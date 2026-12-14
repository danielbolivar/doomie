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
import dev.hermes.android.core.model.RoutineStatus
import dev.hermes.android.data.PreferencesStore

data class WidgetRoutineEntry(
    val id: String,
    val name: String,
    val subtitle: String,
    val rightLabel: String,
    val status: RoutineStatus,
)

data class DoomieRoutinesWidgetState(
    val entries: List<WidgetRoutineEntry>,
    val openHomeIntent: Intent,
)

/**
 * Widget 5 · Routines Glance (4×2).
 * Flat R1 editorial list showing up to 3 scheduled routines with matte 7dp status dots,
 * schedule/agent subtitle, and next run / live status label.
 */
class DoomieRoutinesWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = loadState(context)
        provideContent {
            RoutinesWidgetContent(state = state)
        }
    }

    companion object {
        suspend fun loadState(
            context: Context,
            preferencesStore: PreferencesStore = PreferencesStore(context),
            snapshotOverride: CachedWorkspaceSnapshot? = null,
        ): DoomieRoutinesWidgetState {
            val ws = DoomieWidgetWorkspaceLoader.load(context, preferencesStore, snapshotOverride)
            val agentNames = ws.agents.associate { it.id to it.displayName }

            val entries = ws.routines
                .sortedWith(
                    compareByDescending<dev.hermes.android.core.model.HermesRoutine> {
                        when (it.status) {
                            RoutineStatus.RUNNING -> 4
                            RoutineStatus.ERROR, RoutineStatus.WARNING -> 3
                            RoutineStatus.ACTIVE -> 2
                            RoutineStatus.PAUSED -> 1
                        }
                    },
                )
                .take(3)
                .map { routine ->
                    val agentLabel = routine.agentProfileId.takeIf { it.isNotBlank() }?.let { agentNames[it] ?: it }.orEmpty()
                    val scheduleText = routine.scheduleDisplay.ifBlank { routine.schedule }
                    val subtitle = listOf(scheduleText, agentLabel)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                    val rightLabel = when (routine.status) {
                        RoutineStatus.RUNNING -> context.getString(R.string.widget_routine_running)
                        RoutineStatus.PAUSED -> context.getString(R.string.widget_routine_paused)
                        RoutineStatus.ERROR -> context.getString(R.string.widget_routine_error)
                        else -> routine.nextRunLabel.ifBlank { routine.lastRunLabel }
                    }
                    WidgetRoutineEntry(
                        id = routine.id,
                        name = routine.name,
                        subtitle = subtitle,
                        rightLabel = rightLabel,
                        status = routine.status,
                    )
                }

            return DoomieRoutinesWidgetState(
                entries = entries,
                openHomeIntent = DoomieWidgetWorkspaceLoader.openHomeIntent(context),
            )
        }
    }

    @Composable
    private fun RoutinesWidgetContent(state: DoomieRoutinesWidgetState) {
        val context = LocalContext.current
        if (state.entries.isEmpty()) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(DoomieWidgetPalette.SurfaceCard)
                    .cornerRadius(24.dp)
                    .clickable(actionStartActivity(state.openHomeIntent))
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = context.getString(R.string.widget_no_routines),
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
                .clickable(actionStartActivity(state.openHomeIntent))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            state.entries.forEachIndexed { idx, entry ->
                if (idx > 0) {
                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(DoomieWidgetPalette.Hairline),
                    ) {}
                }
                val dotColor = when (entry.status) {
                    RoutineStatus.RUNNING -> DoomieWidgetPalette.AccentBlue
                    RoutineStatus.ACTIVE -> DoomieWidgetPalette.Mint
                    RoutineStatus.WARNING -> DoomieWidgetPalette.Amber
                    RoutineStatus.ERROR -> DoomieWidgetPalette.Danger
                    RoutineStatus.PAUSED -> DoomieWidgetPalette.Dim
                }
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.Vertical.CenterVertically,
                ) {
                    Box(
                        modifier = GlanceModifier
                            .size(7.dp)
                            .background(dotColor)
                            .cornerRadius(4.dp),
                    ) {}
                    Spacer(modifier = GlanceModifier.width(10.dp))
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Vertical.CenterVertically,
                        ) {
                            Text(
                                text = entry.name,
                                style = TextStyle(
                                    color = DoomieWidgetPalette.Ink,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                maxLines = 1,
                                modifier = GlanceModifier.defaultWeight(),
                            )
                            if (entry.rightLabel.isNotBlank()) {
                                Spacer(modifier = GlanceModifier.width(8.dp))
                                Text(
                                    text = entry.rightLabel,
                                    style = TextStyle(
                                        color = if (entry.status == RoutineStatus.RUNNING) {
                                            DoomieWidgetPalette.AccentBlue
                                        } else {
                                            DoomieWidgetPalette.Muted
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    maxLines = 1,
                                )
                            }
                        }
                        if (entry.subtitle.isNotBlank()) {
                            Text(
                                text = entry.subtitle,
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
}

class DoomieRoutinesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DoomieRoutinesWidget()
}
