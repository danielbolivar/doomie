package dev.hermes.android.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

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
            "Approvals & Prompts",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Actionable approval, clarify, sudo, and secret requests from Hermes agents."
        }

        val replies = NotificationChannel(
            CHANNEL_REPLIES,
            "Agent Replies",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Background chat replies and scheduled deliveries from Doomie."
        }

        val voice = NotificationChannel(
            CHANNEL_VOICE,
            "Active Voice",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Active voice capture session indicator."
            setShowBadge(false)
        }

        // Dedicated IMPORTANCE_MIN channel: zero status bar icon, silent, collapsed,
        // and users can safely disable this channel alone in Android Settings for 0 visual noise.
        val sync = NotificationChannel(
            CHANNEL_SYNC,
            "Background Sync (Optional Indicator)",
            NotificationManager.IMPORTANCE_MIN,
        ).apply {
            description = "Silent background connection keep-alive. Safe to turn off here without affecting agent alerts."
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
        }

        manager.createNotificationChannels(listOf(approvals, replies, voice, sync))
    }
}
