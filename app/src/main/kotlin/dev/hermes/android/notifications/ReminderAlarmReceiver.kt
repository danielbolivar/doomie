package dev.hermes.android.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dev.hermes.android.R
import dev.hermes.android.widget.DoomieDeepLinks

/**
 * Fires scheduled local reminder notifications triggered via [android.app.AlarmManager],
 * attaching a [PendingIntent] that deep-links directly to the relevant Doomie chat.
 */
class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != null && action != ACTION_TRIGGER_REMINDER) return

        val appContext = context.applicationContext
        val reminderId = intent.getStringExtra(EXTRA_REMINDER_ID)?.takeIf { it.isNotBlank() } ?: "reminder"
        val title = intent.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() }
            ?: appContext.getString(R.string.cap_reminder_default_title)
        val body = intent.getStringExtra(EXTRA_BODY)?.takeIf { it.isNotBlank() }
            ?: appContext.getString(R.string.cap_reminder_default_body)
        val agentId = intent.getStringExtra(EXTRA_AGENT_ID)?.takeIf { it.isNotBlank() }
        val sessionKey = intent.getStringExtra(EXTRA_SESSION_KEY)?.takeIf { it.isNotBlank() }

        val notification = buildReminderNotification(
            context = appContext,
            reminderId = reminderId,
            title = title,
            body = body,
            agentId = agentId,
            sessionKey = sessionKey,
        )
        postNotification(appContext, notificationIdFor(reminderId), notification)
    }

    companion object {
        const val ACTION_TRIGGER_REMINDER = "dev.hermes.android.notifications.ACTION_TRIGGER_REMINDER"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"
        const val EXTRA_AGENT_ID = "extra_agent_id"
        const val EXTRA_SESSION_KEY = "extra_session_key"

        fun notificationIdFor(reminderId: String): Int = ("reminder:$reminderId").hashCode()

        fun buildAlarmIntent(
            context: Context,
            reminderId: String,
            title: String,
            body: String,
            agentId: String? = null,
            sessionKey: String? = null,
        ): Intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER_REMINDER
            putExtra(EXTRA_REMINDER_ID, reminderId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
            if (!agentId.isNullOrBlank()) putExtra(EXTRA_AGENT_ID, agentId)
            if (!sessionKey.isNullOrBlank()) putExtra(EXTRA_SESSION_KEY, sessionKey)
        }

        internal fun buildReminderNotification(
            context: Context,
            reminderId: String,
            title: String,
            body: String,
            agentId: String? = null,
            sessionKey: String? = null,
        ): Notification {
            NotificationChannels.ensureCreated(context)
            val openChatIntent = DoomieDeepLinks.openChatIntent(
                context = context,
                agentId = agentId,
                sessionKey = sessionKey,
            )
            val contentIntent = PendingIntent.getActivity(
                context,
                notificationIdFor(reminderId),
                openChatIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            return NotificationCompat.Builder(context, NotificationChannels.CHANNEL_REPLIES)
                .setSmallIcon(R.drawable.ic_tile_talk)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()
        }

        internal fun postNotification(context: Context, id: Int, notification: Notification) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            manager.notify(id, notification)
        }
    }
}
