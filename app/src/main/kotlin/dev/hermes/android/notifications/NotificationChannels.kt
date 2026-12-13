package dev.hermes.android.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import dev.hermes.android.R

/**
 * Registers Doomie's Android notification channels on API 26+.
 */
object NotificationChannels {
    const val CHANNEL_APPROVALS = "doomie_approvals"
    const val CHANNEL_REPLIES = "doomie_replies"
    const val CHANNEL_VOICE = "doomie_voice"
    const val CHANNEL_SYNC = "doomie_background_sync"

    fun ensureCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val approvals = NotificationChannel(
            CHANNEL_APPROVALS,
            context.getString(R.string.notif_channel_approvals_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notif_channel_approvals_desc)
        }

        val replies = NotificationChannel(
            CHANNEL_REPLIES,
            context.getString(R.string.notif_channel_replies_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notif_channel_replies_desc)
        }

        val voice = NotificationChannel(
            CHANNEL_VOICE,
            context.getString(R.string.notif_channel_voice_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notif_channel_voice_desc)
            setShowBadge(false)
        }

        // Dedicated IMPORTANCE_MIN channel: zero status bar icon, silent, collapsed,
        // and users can safely disable this channel alone in Android Settings for 0 visual noise.
        val sync = NotificationChannel(
            CHANNEL_SYNC,
            context.getString(R.string.notif_channel_sync_name),
            NotificationManager.IMPORTANCE_MIN,
        ).apply {
            description = context.getString(R.string.notif_channel_sync_desc)
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
        }

        manager.createNotificationChannels(listOf(approvals, replies, voice, sync))
    }
}
