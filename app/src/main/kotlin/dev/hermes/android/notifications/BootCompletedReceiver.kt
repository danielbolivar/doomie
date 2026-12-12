package dev.hermes.android.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.hermes.android.DoomieApplication
import dev.hermes.android.data.PreferencesStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Re-schedules periodic catch-up sync and reconnects the background Hermes listener after
 * device reboot or app upgrade when paired and notifications are enabled.
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                runCatching { BackgroundSyncWorker.schedulePeriodic(appContext) }
                val settings = runCatching { PreferencesStore(appContext).settingsFlow.first() }.getOrNull()
                if (settings != null && settings.serverUrl.isNotBlank() && settings.privateNotificationsEnabled) {
                    (appContext as? DoomieApplication)?.repository?.ensureBackgroundConnected()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
