package dev.hermes.android.audio

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dev.hermes.android.R
import dev.hermes.android.notifications.NotificationChannels
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Resumable WorkManager download worker for the ~640 MB NVIDIA Parakeet TDT v3 INT8 model.
 *
 * Runs as a `dataSync` foreground service with a progress notification, supports HTTP `Range`
 * resuming into `.part` files across network drops or app restarts, and verifies pinned SHA-256
 * digests for every downloaded model file.
 */
class ParakeetDownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        NotificationChannels.ensureCreated(applicationContext)
        val modelDir = File(
            File(applicationContext.filesDir, "models"),
            ParakeetOnDeviceStt.MODEL_DIR_NAME,
        )

        val initialSnapshot = ParakeetOnDeviceStt.computeCurrentDownloadSnapshot(modelDir)
        setForeground(
            createForegroundInfo(
                progress = initialSnapshot.progress,
                downloadedMb = initialSnapshot.downloadedMb,
                totalMb = initialSnapshot.totalMb,
                verifying = false,
            ),
        )
        setProgress(
            workDataOf(
                KEY_PROGRESS to initialSnapshot.progress,
                KEY_DOWNLOADED_MB to initialSnapshot.downloadedMb,
                KEY_TOTAL_MB to initialSnapshot.totalMb,
                KEY_STATUS to STATUS_DOWNLOADING,
            ),
        )

        var lastProgressEmitTimeMs = 0L
        var lastEmittedPct = -1
        var lastVerifying = false

        return try {
            ParakeetOnDeviceStt.downloadAllFilesToDir(
                modelDir = modelDir,
                onProgress = { progress, downloadedMb, totalMb, verifying ->
                    val pct = (progress * 100f).toInt().coerceIn(0, 100)
                    val now = System.currentTimeMillis()
                    val shouldEmit = verifying != lastVerifying ||
                        pct > lastEmittedPct ||
                        now - lastProgressEmitTimeMs >= PROGRESS_UPDATE_THROTTLE_MS
                    if (shouldEmit) {
                        lastProgressEmitTimeMs = now
                        lastEmittedPct = pct
                        lastVerifying = verifying
                        setProgress(
                            workDataOf(
                                KEY_PROGRESS to progress,
                                KEY_DOWNLOADED_MB to downloadedMb,
                                KEY_TOTAL_MB to totalMb,
                                KEY_STATUS to if (verifying) STATUS_VERIFYING else STATUS_DOWNLOADING,
                            ),
                        )
                        setForeground(
                            createForegroundInfo(
                                progress = progress,
                                downloadedMb = downloadedMb,
                                totalMb = totalMb,
                                verifying = verifying,
                            ),
                        )
                    }
                },
            )

            if (ParakeetOnDeviceStt.isModelReadyInDir(modelDir)) {
                setProgress(
                    workDataOf(
                        KEY_PROGRESS to 1f,
                        KEY_DOWNLOADED_MB to ParakeetOnDeviceStt.ESTIMATED_TOTAL_MB,
                        KEY_TOTAL_MB to ParakeetOnDeviceStt.ESTIMATED_TOTAL_MB,
                        KEY_STATUS to STATUS_READY,
                    ),
                )
                Result.success()
            } else {
                Result.failure(
                    workDataOf(KEY_ERROR_MESSAGE to "Parakeet model files are incomplete."),
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (io: IOException) {
            val msg = io.message ?: "Network error downloading Parakeet model"
            if (msg.contains("SHA-256", ignoreCase = true) && runAttemptCount >= 2) {
                Result.failure(workDataOf(KEY_ERROR_MESSAGE to msg))
            } else if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                Result.retry()
            } else {
                Result.failure(workDataOf(KEY_ERROR_MESSAGE to msg))
            }
        } catch (t: Throwable) {
            Result.failure(
                workDataOf(
                    KEY_ERROR_MESSAGE to (t.message ?: "Failed to download Parakeet model"),
                ),
            )
        }
    }

    private fun createForegroundInfo(
        progress: Float,
        downloadedMb: Int,
        totalMb: Int,
        verifying: Boolean,
    ): ForegroundInfo {
        val pct = (progress * 100f).toInt().coerceIn(0, 100)
        val title = applicationContext.getString(R.string.parakeet_title)
        val body = if (verifying) {
            applicationContext.getString(R.string.parakeet_verifying_checksum)
        } else {
            applicationContext.getString(
                R.string.parakeet_downloading_progress,
                pct,
                downloadedMb.coerceAtLeast(0),
                totalMb.coerceAtLeast(1),
            )
        }
        val cancelPendingIntent = WorkManager.getInstance(applicationContext)
            .createCancelPendingIntent(id)

        val notification = NotificationCompat.Builder(
            applicationContext,
            NotificationChannels.CHANNEL_SYNC,
        )
            .setSmallIcon(R.drawable.ic_tile_talk)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setProgress(100, pct, verifying)
            .addAction(
                0,
                applicationContext.getString(R.string.action_cancel),
                cancelPendingIntent,
            )
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val WORK_NAME = "doomie_parakeet_model_download"
        const val NOTIFICATION_ID = 4201

        const val KEY_ALLOW_METERED = "allow_metered"
        const val KEY_PROGRESS = "progress"
        const val KEY_DOWNLOADED_MB = "downloaded_mb"
        const val KEY_TOTAL_MB = "total_mb"
        const val KEY_STATUS = "status"
        const val KEY_ERROR_MESSAGE = "error_message"

        const val STATUS_DOWNLOADING = "downloading"
        const val STATUS_VERIFYING = "verifying"
        const val STATUS_READY = "ready"

        private const val MAX_RETRY_ATTEMPTS = 5
        private const val PROGRESS_UPDATE_THROTTLE_MS = 500L

        fun buildRequest(allowMetered: Boolean = false): OneTimeWorkRequest {
            val networkType = if (allowMetered) NetworkType.CONNECTED else NetworkType.UNMETERED
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(networkType)
                .setRequiresStorageNotLow(true)
                .build()

            return OneTimeWorkRequestBuilder<ParakeetDownloadWorker>()
                .setConstraints(constraints)
                .setInputData(workDataOf(KEY_ALLOW_METERED to allowMetered))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15L, TimeUnit.SECONDS)
                .addTag(WORK_NAME)
                .build()
        }

        fun enqueue(
            context: Context,
            allowMetered: Boolean = false,
            existingWorkPolicy: ExistingWorkPolicy = ExistingWorkPolicy.KEEP,
        ) {
            val request = buildRequest(allowMetered = allowMetered)
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(
                    WORK_NAME,
                    existingWorkPolicy,
                    request,
                )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork(WORK_NAME)
        }

        fun observeWorkInfo(context: Context): Flow<List<WorkInfo>> =
            WorkManager.getInstance(context.applicationContext)
                .getWorkInfosForUniqueWorkFlow(WORK_NAME)
    }
}
