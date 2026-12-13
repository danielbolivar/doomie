package dev.hermes.android.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import dev.hermes.android.DeepLinkTarget
import dev.hermes.android.MainActivity
import dev.hermes.android.core.protocol.HermesQrParser

/**
 * Shared deep-link Intent contract used by [DoomieTalkWidget],
 * [dev.hermes.android.tile.DoomieTalkTileService], [dev.hermes.android.shortcuts.DoomieShortcuts],
 * notifications, Share-to-Doomie, and `hermes://` URIs to launch [MainActivity].
 *
 * Strict NO-TTS contract: voice entry points open speech-to-text dictation only.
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

    fun parseHermesUri(uri: Uri?): DeepLinkTarget? {
        if (uri == null || !uri.scheme.equals("hermes", ignoreCase = true)) return null
        val host = uri.host?.trim()?.lowercase().orEmpty()
        val pathSegments = uri.pathSegments.orEmpty().mapNotNull { it.trim().takeIf(String::isNotEmpty) }

        return when (host) {
            "connect", "pair", "setup", "login" -> {
                val rawUri = uri.toString()
                if (HermesQrParser.parse(rawUri) != null || host == "connect") {
                    DeepLinkTarget.ConnectPairing(rawUri = rawUri)
                } else {
                    null
                }
            }
            "project" -> {
                val projectId = pathSegments.firstOrNull()
                    ?: uri.getQueryParameter("project_id")?.trim()?.takeIf { it.isNotEmpty() }
                    ?: uri.getQueryParameter("id")?.trim()?.takeIf { it.isNotEmpty() }
                projectId?.let { DeepLinkTarget.Project(projectId = it) }
            }
            "new-chat", "new_chat", "newchat" -> {
                val agentId = pathSegments.firstOrNull()
                    ?: uri.getQueryParameter("agent_id")?.trim()?.takeIf { it.isNotEmpty() }
                    ?: uri.getQueryParameter("agent")?.trim()?.takeIf { it.isNotEmpty() }
                DeepLinkTarget.NewChat(agentId = agentId)
            }
            "voice", "talk" -> {
                val agentId = pathSegments.firstOrNull()
                    ?: uri.getQueryParameter("agent_id")?.trim()?.takeIf { it.isNotEmpty() }
                    ?: uri.getQueryParameter("agent")?.trim()?.takeIf { it.isNotEmpty() }
                val sessionKey = uri.getQueryParameter("session_key")?.trim()?.takeIf { it.isNotEmpty() }
                DeepLinkTarget.Chat(
                    agentId = agentId,
                    sessionKey = sessionKey,
                    startDictation = true,
                )
            }
            "chat" -> {
                val pathTarget = pathSegments.firstOrNull()
                val queryAgentId = uri.getQueryParameter("agent_id")?.trim()?.takeIf { it.isNotEmpty() }
                    ?: uri.getQueryParameter("agent")?.trim()?.takeIf { it.isNotEmpty() }
                val querySessionKey = uri.getQueryParameter("session_key")?.trim()?.takeIf { it.isNotEmpty() }
                    ?: uri.getQueryParameter("session")?.trim()?.takeIf { it.isNotEmpty() }
                val resolvedSessionKey = querySessionKey
                    ?: pathTarget?.takeIf { it.contains(":") || it.startsWith("sess-") }
                val resolvedAgentId = queryAgentId
                    ?: pathTarget?.takeUnless { it == resolvedSessionKey }
                val startDictation = uri.getQueryParameter("voice")?.equals("true", ignoreCase = true) == true ||
                    uri.getQueryParameter("dictate")?.equals("true", ignoreCase = true) == true
                if (resolvedAgentId != null || resolvedSessionKey != null) {
                    DeepLinkTarget.Chat(
                        agentId = resolvedAgentId,
                        sessionKey = resolvedSessionKey,
                        startDictation = startDictation,
                    )
                } else {
                    null
                }
            }
            else -> null
        }
    }
}
