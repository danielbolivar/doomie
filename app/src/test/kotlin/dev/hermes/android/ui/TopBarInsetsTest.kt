package dev.hermes.android.ui

import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import dev.hermes.android.TestFixtures
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.data.StoredSettings
import dev.hermes.android.ui.chat.ChatScreen
import dev.hermes.android.ui.connect.ConnectScreen
import dev.hermes.android.ui.home.HomeScreen
import dev.hermes.android.ui.project.ProjectScreen
import dev.hermes.android.ui.settings.SettingsConnectScreen
import dev.hermes.android.ui.theme.MidnightMintTheme
import dev.hermes.android.ui.voice.VoiceScreen
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TopBarInsetsTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun renderWithStatusBarInsets(
        expectedTopPx: Int = 96,
        content: @androidx.compose.runtime.Composable () -> Unit,
    ) {
        var resolvedTopPx = 0
        var resolvedTopDp = 0f

        composeRule.runOnUiThread {
            WindowCompat.setDecorFitsSystemWindows(composeRule.activity.window, false)
            val decor = composeRule.activity.window.decorView
            ViewCompat.setOnApplyWindowInsetsListener(decor) { view, _ ->
                val custom = WindowInsetsCompat.Builder()
                    .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, expectedTopPx, 0, 0))
                    .build()
                val contentView = view.findViewById<View>(android.R.id.content)
                if (contentView != null) {
                    ViewCompat.dispatchApplyWindowInsets(contentView, custom)
                }
                custom
            }
        }

        composeRule.setContent {
            val density = LocalDensity.current
            val topPx = WindowInsets.statusBars.getTop(density)
            val topDp = with(density) { topPx.toDp().value }
            SideEffect {
                resolvedTopPx = topPx
                resolvedTopDp = topDp
            }
            MidnightMintTheme(reducedMotion = true) {
                content()
            }
        }

        composeRule.runOnUiThread {
            val decor = composeRule.activity.window.decorView
            ViewCompat.requestApplyInsets(decor)
        }
        composeRule.waitForIdle()

        assertTrue(
            "Expected WindowInsets.statusBars.getTop() > 0 (expected $expectedTopPx), got $resolvedTopPx",
            resolvedTopPx == expectedTopPx && resolvedTopDp > 0f,
        )

        val topBarBounds = composeRule.onNodeWithTag("top_app_bar").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected top_app_bar top (${topBarBounds.top.value}dp) >= statusBarTopDp ($resolvedTopDp dp) - 0.5f",
            topBarBounds.top.value >= resolvedTopDp - 0.5f,
        )
    }

    @Test
    fun `HomeScreen top_app_bar clears statusBars insets`() {
        renderWithStatusBarInsets {
            HomeScreen(
                items = emptyList(),
                agents = TestFixtures.sampleAgents,
                defaultTalkAgent = TestFixtures.agentDoomie,
                availableUpdate = null,
                onOpenItem = {},
                onTogglePin = {},
                onOpenVoice = {},
                onSelectDefaultTalkAgent = {},
                onOpenSettings = {},
                onOpenUpdateSheet = {},
            )
        }
    }

    @Test
    fun `ProjectScreen top_app_bar clears statusBars insets`() {
        renderWithStatusBarInsets {
            ProjectScreen(
                project = TestFixtures.projectHermesAndroid,
                sessions = TestFixtures.sampleProjectSessions,
                agents = TestFixtures.sampleAgents,
                defaultTalkAgent = TestFixtures.agentDoomie,
                onBack = {},
                onOpenSession = {},
                onUpdateProject = { _, _ -> },
                onOpenVoice = {},
                onOpenSettings = {},
            )
        }
    }

    @Test
    fun `ChatScreen top_app_bar clears statusBars insets`() {
        renderWithStatusBarInsets {
            ChatScreen(
                session = TestFixtures.lowRiskApprovalSession(),
                allAgents = TestFixtures.sampleAgents,
                onBack = {},
                onOpenVoice = {},
                onSendMessage = { _, _ -> },
                onSteer = {},
                onStop = {},
                onRespondApproval = {},
            )
        }
    }

    @Test
    fun `VoiceScreen top_app_bar clears statusBars insets`() {
        renderWithStatusBarInsets {
            VoiceScreen(
                activeAgent = TestFixtures.agentDoomie,
                allAgents = TestFixtures.sampleAgents,
                onBack = {},
                onSwitchTalkAgent = {},
            )
        }
    }

    @Test
    fun `SettingsConnectScreen top_app_bar clears statusBars insets`() {
        renderWithStatusBarInsets {
            SettingsConnectScreen(
                settings = StoredSettings(serverUrl = "https://hermes.example:9120"),
                connectionState = ConnectionState.Connected(
                    serverUrl = "https://hermes.example:9120",
                    serverVersion = "1.0.2",
                ),
                agents = TestFixtures.sampleAgents,
                defaultTalkAgent = TestFixtures.agentDoomie,
                availableUpdate = null,
                updateStatusMessage = null,
                onBack = {},
                onOpenConnect = {},
                onOpenQrScanner = {},
                onDisconnect = {},
                onSelectDefaultTalkAgent = {},
                onTogglePrivateNotifications = {},
                onSetCapabilityEnabled = { _, _ -> },
                onCheckUpdates = {},
                onOpenUpdateSheet = {},
            )
        }
    }

    @Test
    fun `ConnectScreen top_app_bar clears statusBars insets`() {
        renderWithStatusBarInsets {
            ConnectScreen(
                settings = StoredSettings(),
                connectionState = ConnectionState.Disconnected,
                connectionTestStatus = null,
                discoveredServers = emptyList(),
                authProviders = emptyList(),
                isConnectingFlow = false,
                connectSteps = emptyList(),
                connectorAvailable = false,
                canNavigateBack = false,
                onStartDiscovery = {},
                onStopDiscovery = {},
                onBack = {},
                onOpenQrScanner = {},
                onInspectServer = {},
                onConnectWithToken = { _, _ -> },
                onConnectWithPassword = { _, _, _ -> },
                onStartPkceSignIn = { _, _ -> },
                onCancelConnect = {},
                onTogglePrivateNotifications = {},
                onSeeChats = {},
            )
        }
    }
}
