package dev.hermes.android

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.lifecycleScope
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.data.HermesRepository
import dev.hermes.android.ui.HermesApp
import dev.hermes.android.widget.DoomieDeepLinks
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

sealed interface DeepLinkTarget {
    data class Chat(val agentId: String?, val sessionKey: String?) : DeepLinkTarget
    data class NewChat(val agentId: String?) : DeepLinkTarget
    data class Project(val projectId: String) : DeepLinkTarget
}

class HermesViewModel(application: Application) : AndroidViewModel(application) {
    private val ownsRepository: Boolean = application !is DoomieApplication
    val repository: HermesRepository = (application as? DoomieApplication)?.repository
        ?: HermesRepository(application)

    override fun onCleared() {
        if (ownsRepository) {
            repository.close()
        }
    }
}

class MainActivity : ComponentActivity() {
    private val viewModel: HermesViewModel by viewModels()
    private val deepLinkState = mutableStateOf<DeepLinkTarget?>(null)
    private var notificationPermissionRequested = false

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* Permission result handled automatically by NotificationHandler on next alert */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        extractDeepLink(intent)?.let { deepLinkState.value = it }

        setContent {
            val state by viewModel.repository.state.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val useDark = when (state.settings.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }
            LaunchedEffect(useDark) {
                if (useDark) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                    )
                }
            }
            HermesApp(
                repository = viewModel.repository,
                deepLinkTarget = deepLinkState.value,
                onConsumeDeepLink = { deepLinkState.value = null },
            )
        }

        requestNotificationPermissionIfNeeded()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (notificationPermissionRequested) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) return

        lifecycleScope.launch {
            val state = viewModel.repository.state.first { it.isHydrated }
            if (state.settings.privateNotificationsEnabled &&
                state.settings.serverUrl.isNotBlank() &&
                !notificationPermissionRequested
            ) {
                notificationPermissionRequested = true
                runCatching {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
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
