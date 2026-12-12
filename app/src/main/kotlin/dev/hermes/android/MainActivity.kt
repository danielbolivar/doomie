package dev.hermes.android

import android.app.Application
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import dev.hermes.android.data.HermesRepository
import dev.hermes.android.ui.HermesApp
import dev.hermes.android.widget.DoomieDeepLinks

sealed interface DeepLinkTarget {
    data class Chat(val agentId: String?, val sessionKey: String?) : DeepLinkTarget
    data class NewChat(val agentId: String?) : DeepLinkTarget
    data class Project(val projectId: String) : DeepLinkTarget
}

class HermesViewModel(application: Application) : AndroidViewModel(application) {
    val repository = HermesRepository(application)

    override fun onCleared() {
        repository.close()
    }
}

class MainActivity : ComponentActivity() {
    private val viewModel: HermesViewModel by viewModels()
    private val deepLinkState = mutableStateOf<DeepLinkTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.parseColor("#0E1117")),
            navigationBarStyle = SystemBarStyle.dark(Color.parseColor("#0E1117")),
        )
        extractDeepLink(intent)?.let { deepLinkState.value = it }

        setContent {
            HermesApp(
                repository = viewModel.repository,
                deepLinkTarget = deepLinkState.value,
                onConsumeDeepLink = { deepLinkState.value = null },
            )
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.repository.setAppInForeground(true)
    }

    override fun onStop() {
        super.onStop()
        viewModel.repository.setAppInForeground(false)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractDeepLink(intent)?.let { deepLinkState.value = it }
    }

    companion object {
        fun extractDeepLink(intent: Intent?): DeepLinkTarget? {
            if (intent == null) return null
            val agentId = intent.getStringExtra(DoomieDeepLinks.EXTRA_AGENT_ID)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            val sessionKey = intent.getStringExtra(DoomieDeepLinks.EXTRA_SESSION_KEY)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            val projectId = intent.getStringExtra(DoomieDeepLinks.EXTRA_PROJECT_ID)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }

            return when (intent.action) {
                DoomieDeepLinks.ACTION_OPEN_VOICE -> DeepLinkTarget.Chat(
                    agentId = agentId,
                    sessionKey = sessionKey,
                )
                DoomieDeepLinks.ACTION_NEW_CHAT -> DeepLinkTarget.NewChat(agentId = agentId)
                DoomieDeepLinks.ACTION_OPEN_PROJECT -> projectId?.let { DeepLinkTarget.Project(projectId = it) }
                DoomieDeepLinks.ACTION_OPEN_CHAT -> DeepLinkTarget.Chat(
                    agentId = agentId,
                    sessionKey = sessionKey,
                )
                else -> when {
                    projectId != null -> DeepLinkTarget.Project(projectId = projectId)
                    sessionKey != null -> DeepLinkTarget.Chat(agentId = agentId, sessionKey = sessionKey)
                    agentId != null -> DeepLinkTarget.Chat(agentId = agentId, sessionKey = null)
                    else -> null
                }
            }
        }
    }
}
