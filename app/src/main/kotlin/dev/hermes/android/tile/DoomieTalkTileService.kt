package dev.hermes.android.tile

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import dev.hermes.android.R
import dev.hermes.android.data.PreferencesStore
import dev.hermes.android.widget.DoomieDeepLinks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Quick Settings tile launching Doomie directly into STT voice dictation (NO TTS)
 * for the pinned `defaultTalkAgent`.
 */
class DoomieTalkTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        scope.launch {
            val settings = runCatching { PreferencesStore(applicationContext).settingsFlow.first() }.getOrNull()
            val agentName = settings?.defaultTalkAgentName
                ?.takeIf { it.isNotBlank() }
                ?: settings?.defaultTalkAgentId?.takeIf { it.isNotBlank() }?.replaceFirstChar { it.uppercase() }
                ?: getString(R.string.app_name)
            qsTile?.apply {
                label = getString(R.string.tile_talk_agent_label, agentName)
                state = Tile.STATE_INACTIVE
                updateTile()
            }
        }
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            val intent = buildLaunchIntent(applicationContext)
            launchVoiceFromTile(intent)
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    internal fun launchVoiceFromTile(intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                TILE_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TILE_REQUEST_CODE = 4201

        suspend fun buildLaunchIntent(
            context: Context,
            preferencesStore: PreferencesStore = PreferencesStore(context),
        ): Intent {
            val settings = runCatching { preferencesStore.settingsFlow.first() }.getOrNull()
            val agentId = settings?.defaultTalkAgentId?.takeIf { it.isNotBlank() }
            return DoomieDeepLinks.openVoiceIntent(context, agentId = agentId)
        }
    }
}
