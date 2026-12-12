package dev.hermes.android.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.hermes.android.DoomieApplication
import dev.hermes.android.data.PreferencesStore
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager catch-up worker (15 min minimum interval) that acts as a Doze/OEM-kill
 * safety net: wakes up, connects to Hermes if disconnected, pulls any updated Bot Chats
 * (daily briefs, routines, cross-device replies), and posts missed notifications.
 */
class BackgroundSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = runCatching { PreferencesStore(applicationContext).settingsFlow.first() }.getOrNull()
            ?: return Result.success()
        if (prefs.serverUrl.isBlank() || !prefs.privateNotificationsEnabled) {
            return Result.success()
        }

        val app = applicationContext as? DoomieApplication ?: return Result.success()
        val synced = runCatching { app.repository.performBackgroundCatchUpSync() }.getOrDefault(false)
        return if (synced) Result.success() else Result.retry()
    }

    companion object {
        private const val WORK_NAME = "doomie_periodic_bot_chat_sync"

        fun schedulePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<BackgroundSyncWorker>(
                15L,
                TimeUnit.MINUTES,
            )
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request,
                )
        }
    }
}
