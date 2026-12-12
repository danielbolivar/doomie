package dev.hermes.android.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.PinnedEntry
import dev.hermes.android.data.HermesRepository
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.components.UpdateBottomSheet
import dev.hermes.android.ui.home.HomeScreen
import dev.hermes.android.ui.settings.QrScannerScreen
import dev.hermes.android.ui.settings.SettingsConnectScreen
import dev.hermes.android.ui.theme.MidnightMintTheme
import dev.hermes.android.ui.voice.VoiceScreen

private sealed interface ScreenRoute {
    data object Home : ScreenRoute
    data class Chat(val sessionKey: String) : ScreenRoute
    data class Voice(val agentId: String) : ScreenRoute
    data object Settings : ScreenRoute
    data object QrScanner : ScreenRoute
}

@Composable
fun HermesApp(repository: HermesRepository) {
    val state by repository.state.collectAsState()
    var route by remember { mutableStateOf<ScreenRoute>(ScreenRoute.Home) }
    var showUpdateSheet by remember { mutableStateOf(false) }

    MidnightMintTheme {
        when (val current = route) {
            ScreenRoute.Home -> {
                val homeItems = remember(
                    state.agents,
                    state.groups,
                    state.projects,
                    state.settings.pinnedKeys,
                ) {
                    state.buildHomeItems()
                }
                HomeScreen(
                    items = homeItems,
                    agents = state.agents,
                    defaultTalkAgent = state.defaultTalkAgent,
                    availableUpdate = state.availableUpdate,
                    onOpenItem = { item ->
                        repository.getOrCreateSession(item)
                        route = ScreenRoute.Chat(item.key)
                    },
                    onTogglePin = repository::togglePin,
                    onOpenVoice = { agent ->
                        route = ScreenRoute.Voice(agent.id)
                    },
                    onSelectDefaultTalkAgent = repository::setDefaultTalkAgent,
                    onOpenSettings = { route = ScreenRoute.Settings },
                    onOpenUpdateSheet = { showUpdateSheet = true },
                )
            }

            is ScreenRoute.Chat -> {
                val session = state.sessions[current.sessionKey]
                if (session == null) {
                    route = ScreenRoute.Home
                } else {
                    ChatScreen(
                        session = session,
                        onBack = { route = ScreenRoute.Home },
                        onOpenVoice = {
                            route = ScreenRoute.Voice(session.agentProfileId)
                        },
                        onSendMessage = { text ->
                            repository.sendMessage(current.sessionKey, text)
                        },
                        onSteer = { text ->
                            repository.steerSession(current.sessionKey, text)
                        },
                        onStop = {
                            repository.stopStreaming(current.sessionKey)
                        },
                        onRespondApproval = { choice ->
                            repository.respondApproval(current.sessionKey, choice)
                        },
                    )
                }
            }

            is ScreenRoute.Voice -> {
                val activeAgent = state.agents.firstOrNull { it.id == current.agentId }
                    ?: state.defaultTalkAgent
                VoiceScreen(
                    activeAgent = activeAgent,
                    allAgents = state.agents,
                    onBack = { route = ScreenRoute.Home },
                    onSwitchTalkAgent = { picked ->
                        repository.setDefaultTalkAgent(picked.id)
                        route = ScreenRoute.Voice(picked.id)
                    },
                    onVoiceTurnCompleted = { agent, transcript ->
                        val key = PinnedEntry.keyFor(HomeItemKind.AGENT, agent.id)
                        if (state.sessions[key] != null) {
                            repository.sendMessage(key, transcript, voiceTurn = true)
                        }
                    },
                )
            }

            ScreenRoute.Settings -> {
                SettingsConnectScreen(
                    settings = state.settings,
                    connectionState = state.connectionState,
                    connectionTestStatus = state.connectionTestStatus,
                    agents = state.agents,
                    defaultTalkAgent = state.defaultTalkAgent,
                    availableUpdate = state.availableUpdate,
                    updateStatusMessage = state.updateStatusMessage,
                    onBack = { route = ScreenRoute.Home },
                    onOpenQrScanner = { route = ScreenRoute.QrScanner },
                    onTestConnection = repository::testConnection,
                    onConnectLive = repository::connectLive,
                    onSelectDefaultTalkAgent = repository::setDefaultTalkAgent,
                    onToggleDemoMode = repository::setDemoMode,
                    onCheckUpdates = repository::checkForUpdates,
                    onOpenUpdateSheet = { showUpdateSheet = true },
                )
            }

            ScreenRoute.QrScanner -> {
                QrScannerScreen(
                    onCancel = { route = ScreenRoute.Settings },
                    onQrPaired = { payload ->
                        val token = payload.bearerToken.orEmpty()
                        repository.testConnection(payload.serverUrl, token)
                        repository.connectLive(payload.serverUrl, token)
                        route = ScreenRoute.Settings
                    },
                )
            }
        }

        val release = state.availableUpdate
        if (showUpdateSheet && release != null) {
            UpdateBottomSheet(
                release = release,
                downloadState = state.updateDownloadState,
                onDismiss = {
                    showUpdateSheet = false
                    repository.resetUpdateDownloadState()
                },
                onDownload = { repository.downloadUpdate(release) },
            )
        }
    }
}
