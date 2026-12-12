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
            "Active Voice & Sync",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Ongoing voice session and live gateway sync indicator."
        }

        manager.createNotificationChannels(listOf(approvals, replies, voice))
    }
}
