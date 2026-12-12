package dev.hermes.android.widget

import android.content.Context
import android.content.Intent
import dev.hermes.android.MainActivity

/**
 * Shared deep-link Intent contract used by [DoomieTalkWidget],
 * [dev.hermes.android.tile.DoomieTalkTileService], [dev.hermes.android.shortcuts.DoomieShortcuts],
 * and notifications to launch [MainActivity] directly into Voice, Chat, New Chat, or a Project.
 */
object DoomieDeepLinks {
    const val ACTION_OPEN_VOICE = "dev.hermes.android.action.OPEN_VOICE"
    const val ACTION_OPEN_CHAT = "dev.hermes.android.action.OPEN_CHAT"
    const val ACTION_NEW_CHAT = "dev.hermes.android.action.NEW_CHAT"
    const val ACTION_OPEN_PROJECT = "dev.hermes.android.action.OPEN_PROJECT"
    const val EXTRA_AGENT_ID = "dev.hermes.android.extra.AGENT_ID"
    const val EXTRA_SESSION_KEY = "dev.hermes.android.extra.SESSION_KEY"
    const val EXTRA_PROJECT_ID = "dev.hermes.android.extra.PROJECT_ID"

    fun openVoiceIntent(context: Context, agentId: String? = null): Intent =
        Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_VOICE
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!agentId.isNullOrBlank()) {
                putExtra(EXTRA_AGENT_ID, agentId)
            }
        }

    fun openChatIntent(
        context: Context,
        agentId: String? = null,
        sessionKey: String? = null,
    ): Intent =
        Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_CHAT
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!agentId.isNullOrBlank()) {
                putExtra(EXTRA_AGENT_ID, agentId)
            }
            if (!sessionKey.isNullOrBlank()) {
                putExtra(EXTRA_SESSION_KEY, sessionKey)
            }
        }

    fun newChatIntent(context: Context, agentId: String? = null): Intent =
        Intent(context, MainActivity::class.java).apply {
            action = ACTION_NEW_CHAT
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!agentId.isNullOrBlank()) {
                putExtra(EXTRA_AGENT_ID, agentId)
            }
        }

    fun openProjectIntent(context: Context, projectId: String): Intent =
        Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_PROJECT
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_PROJECT_ID, projectId)
        }
}
