package dev.hermes.android.notifications

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dev.hermes.android.R
import dev.hermes.android.widget.DoomieDeepLinks

/**
 * Foreground service keeping voice sessions or long-running Hermes turns alive in the background.
 * Dynamically filters foregroundServiceType flags against granted runtime permissions so Android 14+
 * never throws [SecurityException].
 */
class HermesSessionService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTimeout(startId: Int) {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START_VOICE -> {
                val agentId = intent.getStringExtra(DoomieDeepLinks.EXTRA_AGENT_ID)
                val agentName = intent.getStringExtra(EXTRA_AGENT_NAME)?.takeIf { it.isNotBlank() }
                    ?: getString(R.string.app_name)
                promoteForeground(
                    title = getString(R.string.notif_service_talking_with, agentName),
                    body = getString(R.string.notif_service_voice_active),
                    includeMicrophone = true,
                    includeMediaPlayback = true,
                    includeDataSync = true,
                    agentId = agentId,
                )
            }
            else -> {
                val agentId = intent?.getStringExtra(DoomieDeepLinks.EXTRA_AGENT_ID)
                val statusText = intent?.getStringExtra(EXTRA_STATUS_TEXT)?.takeIf { it.isNotBlank() }
                    ?: getString(R.string.notif_service_sync_running)
                promoteForeground(
                    title = getString(R.string.app_name),
                    body = statusText,
                    includeMicrophone = false,
                    includeMediaPlayback = false,
                    includeDataSync = true,
                    agentId = agentId,
                )
                runCatching {
                    (application as? dev.hermes.android.DoomieApplication)?.repository?.ensureBackgroundConnected()
                }
            }
        }
        return START_STICKY
    }

    private fun promoteForeground(
        title: String,
        body: String,
        includeMicrophone: Boolean,
        includeMediaPlayback: Boolean,
        includeDataSync: Boolean,
        agentId: String?,
    ) {
        NotificationChannels.ensureCreated(this)
        val notification = buildNotification(title, body, agentId, includeMicrophone)
        val hasMicPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val fgsTypes = computeForegroundServiceTypes(
                hasRecordAudioPermission = hasMicPermission,
                includeMicrophone = includeMicrophone,
                includeMediaPlayback = includeMediaPlayback,
                includeDataSync = includeDataSync,
            )
            try {
                startForeground(NOTIFICATION_ID, notification, fgsTypes)
            } catch (_: SecurityException) {
                // Ultimate fallback to DATA_SYNC only if system rejects dynamic combination
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
                )
            }
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(
        title: String,
        body: String,
        agentId: String?,
        isVoice: Boolean,
    ): Notification {
        val openIntent = if (isVoice) {
            DoomieDeepLinks.openVoiceIntent(this, agentId)
        } else {
            DoomieDeepLinks.openChatIntent(this, agentId)
        }
        val contentPending = PendingIntent.getActivity(
            this,
            1001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, HermesSessionService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1002,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val channelId = if (isVoice) {
            NotificationChannels.CHANNEL_VOICE
        } else {
            NotificationChannels.CHANNEL_SYNC
        }
        return NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_tile_talk)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setSilent(!isVoice)
            .setPriority(if (isVoice) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_MIN)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPending)
            .addAction(0, getString(R.string.notif_service_stop), stopPending)
            .build()
    }

    companion object {
        const val NOTIFICATION_ID = 4101
        const val ACTION_START_VOICE = "dev.hermes.android.service.START_VOICE"
        const val ACTION_START_SYNC = "dev.hermes.android.service.START_SYNC"
        const val ACTION_STOP = "dev.hermes.android.service.STOP"
        const val EXTRA_AGENT_NAME = "dev.hermes.android.service.AGENT_NAME"
        const val EXTRA_STATUS_TEXT = "dev.hermes.android.service.STATUS_TEXT"

        fun computeForegroundServiceTypes(
            hasRecordAudioPermission: Boolean,
            includeMicrophone: Boolean,
            includeMediaPlayback: Boolean,
            includeDataSync: Boolean,
        ): Int {
            var flags = 0
            if (includeMicrophone && hasRecordAudioPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                flags = flags or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            if (includeMediaPlayback && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                flags = flags or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            }
            if (includeDataSync && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                flags = flags or ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            }
            if (flags == 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                flags = ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            }
            return flags
        }

        fun startVoice(context: Context, agentId: String?, agentName: String?) {
            val intent = Intent(context, HermesSessionService::class.java).apply {
                action = ACTION_START_VOICE
                putExtra(DoomieDeepLinks.EXTRA_AGENT_ID, agentId)
                putExtra(EXTRA_AGENT_NAME, agentName)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun startSync(context: Context, agentId: String? = null, statusText: String? = null) {
            val intent = Intent(context, HermesSessionService::class.java).apply {
                action = ACTION_START_SYNC
                putExtra(DoomieDeepLinks.EXTRA_AGENT_ID, agentId)
                putExtra(EXTRA_STATUS_TEXT, statusText)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, HermesSessionService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
