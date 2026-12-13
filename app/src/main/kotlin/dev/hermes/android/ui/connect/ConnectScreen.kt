package dev.hermes.android.ui.connect

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.model.NotificationScope
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.core.protocol.AuthProviderDto
import dev.hermes.android.data.ConnectProgressStep
import dev.hermes.android.data.DiscoveredServer
import dev.hermes.android.data.StoredSettings
import dev.hermes.android.ui.components.AgentAvatar
import dev.hermes.android.ui.components.MidnightMintBuddy
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.Tinta
import dev.hermes.android.ui.theme.tactilePress

private enum class AuthSheetMode {
    CHOOSER,
    TOKEN,
    PASSWORD,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectScreen(
    settings: StoredSettings,
    connectionState: ConnectionState,
    connectionTestStatus: String?,
    discoveredServers: List<DiscoveredServer>,
    authProviders: List<AuthProviderDto>,
    isConnectingFlow: Boolean,
    connectSteps: List<ConnectProgressStep>,
    connectorAvailable: Boolean,
    canNavigateBack: Boolean,
    agents: List<AgentProfile> = emptyList(),
    initialAuthServerUrl: String? = null,
    onConsumeInitialAuthUrl: () -> Unit = {},
    onStartDiscovery: () -> Unit,
    onStopDiscovery: () -> Unit,
    onBack: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onInspectServer: (String) -> Unit,
    onConnectWithToken: (String, String) -> Unit,
    onConnectWithPassword: (String, String, String) -> Unit,
    onStartPkceSignIn: (String, String) -> Unit,
    onCancelConnect: () -> Unit,
    onTogglePrivateNotifications: (Boolean) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit = {},
    onSetNotificationScope: (NotificationScope) -> Unit = {},
    onDisconnect: () -> Unit = {},
    onSeeChats: () -> Unit,
) {
    val view = LocalView.current
    val colors = Tinta.colors
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    var showManualSheet by remember { mutableStateOf(false) }
    var showSwitchServerFlow by remember { mutableStateOf(false) }
    var showDisconnectConfirm by remember { mutableStateOf(false) }
    var copiedUrlFeedback by remember { mutableStateOf(false) }
    var lastAttemptedUrl by remember { mutableStateOf<String?>(null) }
    var manualUrl by remember(settings.serverUrl) {
        mutableStateOf(settings.serverUrl)
    }

    var authTargetUrl by remember { mutableStateOf<String?>(null) }
    var authSheetMode by remember { mutableStateOf(AuthSheetMode.CHOOSER) }
    var tokenInput by remember { mutableStateOf("") }
    var showTokenSecret by remember { mutableStateOf(false) }
    var usernameInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var showPasswordSecret by remember { mutableStateOf(false) }

    LaunchedEffect(copiedUrlFeedback) {
        if (copiedUrlFeedback) {
            delay(1600)
            copiedUrlFeedback = false
        }
    }

    var showConnectingSheet by remember { mutableStateOf(false) }
    val isConnectedManageMode = settings.serverUrl.isNotBlank() &&
        canNavigateBack &&
        !showSwitchServerFlow &&
        !showConnectingSheet

    // Auto-discover Hermes servers on Wi-Fi & Tailscale when pairing or switching servers
    LaunchedEffect(isConnectedManageMode) {
        if (!isConnectedManageMode) {
            onStartDiscovery()
        } else {
            onStopDiscovery()
        }
    }
    DisposableEffect(Unit) {
        onDispose { onStopDiscovery() }
    }

    // Smart auth auto-skip: if server exposes only a single auth method, jump straight to it
    LaunchedEffect(authTargetUrl, authProviders) {
        if (authTargetUrl != null && authSheetMode == AuthSheetMode.CHOOSER && authProviders.isNotEmpty()) {
            val hasToken = authProviders.any {
                it.name.lowercase() in setOf("token", "session", "session_token", "bearer")
            }
            val hasPassword = authProviders.any {
                it.name.lowercase() in setOf("basic", "password") || it.supportsPassword
            }
            val hasOauth = authProviders.any { p ->
                p.name.lowercase() !in setOf("token", "session", "session_token", "bearer", "basic", "password")
            }
            when {
                hasToken && !hasPassword && !hasOauth -> authSheetMode = AuthSheetMode.TOKEN
                hasPassword && !hasToken && !hasOauth -> authSheetMode = AuthSheetMode.PASSWORD
            }
        }
    }

    LaunchedEffect(initialAuthServerUrl) {
        if (!initialAuthServerUrl.isNullOrBlank()) {
            onInspectServer(initialAuthServerUrl)
            authTargetUrl = initialAuthServerUrl
            authSheetMode = AuthSheetMode.CHOOSER
            onConsumeInitialAuthUrl()
        }
    }

    LaunchedEffect(isConnectingFlow, connectSteps) {
        if (isConnectingFlow) {
            showConnectingSheet = true
        }
    }

    val isConnectDone = showConnectingSheet && connectSteps.isNotEmpty() && connectSteps.all { it.isDone }
    val activeOnboardingStep = when {
        isConnectDone -> 3
        showConnectingSheet || authTargetUrl != null -> 2
        else -> 1
    }
    val heroMood = when {
        isConnectDone || connectionState is ConnectionState.Connected -> BuddyMood.HAPPY
        isConnectingFlow -> BuddyMood.LISTENING
        discoveredServers.isNotEmpty() -> BuddyMood.IDLE
        else -> BuddyMood.IDLE
    }

    val radarTransition = rememberInfiniteTransition(label = "onboarding-radar")
    val radarAlpha by radarTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "radar-dot-alpha",
    )

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.surfaceElevated,
        unfocusedContainerColor = colors.surfaceElevated,
        focusedBorderColor = colors.hairlineStrong,
        unfocusedBorderColor = Color.Transparent,
        focusedTextColor = colors.ink,
        unfocusedTextColor = colors.ink,
        cursorColor = colors.primary,
    )

    Scaffold(
        containerColor = colors.bg,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg)
                    .windowInsetsPadding(
                        WindowInsets.statusBars.union(
                            WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                        ),
                    )
                    .testTag("top_app_bar")
                    .defaultMinSize(minHeight = 56.dp)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (canNavigateBack) {
                    IconButton(
                        onClick = {
                            MintHaptics.tap(view)
                            if (showSwitchServerFlow && settings.serverUrl.isNotBlank()) {
                                showSwitchServerFlow = false
                            } else {
                                onBack()
                            }
                        },
                        modifier = Modifier.size(MintTouch.icon),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.ink,
                        )
                    }
                    if (isConnectedManageMode) {
                        Text(
                            text = "Server",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.ink,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(12.dp))
                }
            }
        },
    ) { innerPadding ->
        if (isConnectedManageMode) {
            val activeUrl = (connectionState as? ConnectionState.Connected)?.serverUrl
                ?.takeIf { it.isNotBlank() }
                ?: settings.serverUrl
            val isOnline = connectionState is ConnectionState.Connected
            val connectedAccent = colors.accent
            val statusDotColor = when (connectionState) {
                is ConnectionState.Connected -> connectedAccent
                ConnectionState.Connecting -> colors.inkSecondary
                is ConnectionState.Error -> colors.amber
                ConnectionState.Disconnected -> colors.inkMuted
            }
            val statusLabel = when (connectionState) {
                is ConnectionState.Connected -> "Connected"
                ConnectionState.Connecting -> "Connecting…"
                is ConnectionState.Error -> "Can't reach server"
                ConnectionState.Disconnected -> "Offline"
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(top = 12.dp, bottom = 28.dp)
                    .testTag("connected_server_manage_view"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                MidnightMintBuddy(
                    mood = if (isOnline) BuddyMood.HAPPY else BuddyMood.IDLE,
                    size = 86.dp,
                    showDisc = false,
                    contentDescription = "Hermes server status",
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusDotColor),
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                MintHaptics.confirm(view)
                                clipboardManager.setText(AnnotatedString(activeUrl))
                                copiedUrlFeedback = true
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (copiedUrlFeedback) "Copied server URL" else activeUrl,
                            style = if (copiedUrlFeedback) {
                                MaterialTheme.typography.labelMedium
                            } else {
                                HermesMonoStyle.copy(fontSize = 12.5.sp)
                            },
                            color = if (copiedUrlFeedback) colors.accent else colors.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            imageVector = if (copiedUrlFeedback) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = "Copy server URL",
                            tint = if (copiedUrlFeedback) colors.accent else colors.inkMuted,
                            modifier = Modifier.size(14.dp),
                        )
                    }

                    val metaParts = buildList {
                        (connectionState as? ConnectionState.Connected)?.serverVersion
                            ?.takeIf { it.isNotBlank() }
                            ?.let { add("Hermes $it") }
                        if (agents.isNotEmpty()) add("${agents.size} agents synced")
                    }
                    if (metaParts.isNotEmpty()) {
                        Text(
                            text = metaParts.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted,
                        )
                    }

                    if (!connectionTestStatus.isNullOrBlank()) {
                        Text(
                            text = connectionTestStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = connectedAccent,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }

                // Clean flat server actions card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(MintShapes.md))
                        .background(colors.surface),
                ) {
                    ConnectedServerActionRow(
                        icon = Icons.Rounded.Refresh,
                        title = "Test connection",
                        subtitle = "Verify gateway health & latency",
                        tint = colors.ink,
                        testTag = "manage_test_connection_row",
                        onClick = {
                            MintHaptics.tap(view)
                            onInspectServer(activeUrl)
                        },
                    )
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = colors.hairline,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    ConnectedServerActionRow(
                        icon = Icons.Rounded.SwapHoriz,
                        title = "Switch server",
                        subtitle = "Discover on Wi-Fi / Tailscale or enter address",
                        tint = colors.ink,
                        testTag = "manage_switch_server_row",
                        onClick = {
                            MintHaptics.tap(view)
                            showSwitchServerFlow = true
                        },
                    )
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = colors.hairline,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    ConnectedServerActionRow(
                        icon = Icons.Rounded.QrCodeScanner,
                        title = "Scan new QR code",
                        subtitle = "Re-pair with Hermes Desktop or CLI",
                        tint = colors.ink,
                        testTag = "manage_scan_qr_row",
                        onClick = {
                            MintHaptics.tap(view)
                            onOpenQrScanner()
                        },
                    )
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = colors.hairline,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    ConnectedServerActionRow(
                        icon = Icons.Rounded.LinkOff,
                        title = "Disconnect",
                        subtitle = "Sign out and unlink this server",
                        tint = colors.danger,
                        testTag = "manage_disconnect_row",
                        onClick = {
                            MintHaptics.tap(view)
                            showDisconnectConfirm = true
                        },
                    )
                }
            }
        } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 3-step onboarding progress pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 36.dp, vertical = 4.dp)
                    .testTag("onboarding_step_bar"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (stepIdx in 1..3) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(
                                if (stepIdx <= activeOnboardingStep) colors.primary else colors.surfaceElevated,
                            ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            MidnightMintBuddy(
                mood = heroMood,
                size = 104.dp,
                showDisc = false,
                contentDescription = "Doomie buddy ready to connect",
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (!canNavigateBack) {
                Text(
                    text = "Welcome to Doomie",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkMuted,
                )
                Spacer(modifier = Modifier.height(4.dp))
            }

            Text(
                text = "Connect your Hermes server",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.ink,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (canNavigateBack) {
                    "Switch servers or pair a new Hermes gateway."
                } else {
                    "Pair with your Hermes server in one tap. You only do this once."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkMuted,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(22.dp))

            // Auto-discovered servers right up top for 1-tap setup
            if (discoveredServers.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(colors.primary.copy(alpha = radarAlpha)),
                    )
                    Text(
                        text = "Found on your network",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkSecondary,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    discoveredServers.forEach { server ->
                        val isTailscale = server.kindLabel.equals("Tailscale", ignoreCase = true)
                        val cardInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 64.dp)
                                .tactilePress(cardInteraction, 0.98f)
                                .clip(RoundedCornerShape(MintShapes.md))
                                .background(colors.surface)
                                .clickable(interactionSource = cardInteraction, indication = null) {
                                    MintHaptics.tap(view)
                                    onInspectServer(server.url)
                                    authTargetUrl = server.url
                                    authSheetMode = AuthSheetMode.CHOOSER
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("discovered_server_card"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surfaceElevated),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (isTailscale) Icons.Rounded.Dns else Icons.Rounded.Wifi,
                                    contentDescription = null,
                                    tint = colors.ink,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${server.name} · ${server.kindLabel}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${server.host}:${server.port}",
                                    style = HermesMonoStyle,
                                    color = colors.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "Connect",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.onPrimary,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.primary)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            } else {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.surface)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(colors.inkMuted.copy(alpha = radarAlpha)),
                    )
                    Text(
                        text = "Looking for Hermes on Wi-Fi & Tailscale…",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted,
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
            }

            Button(
                onClick = {
                    MintHaptics.tap(view)
                    onOpenQrScanner()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(MintTouch.std)
                    .testTag("scan_qr_button"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.QrCodeScanner,
                    contentDescription = null,
                    tint = colors.onPrimary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.size(10.dp))
                Text(
                    text = "Scan QR code",
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Open Hermes Desktop → Mobile, or run hermes mobile pair",
                style = HermesMonoStyle.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                color = colors.inkMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp),
            )

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = {
                    MintHaptics.tap(view)
                    showManualSheet = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(MintTouch.std)
                    .testTag("enter_address_button"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.surface,
                    contentColor = colors.ink,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(10.dp))
                Text(
                    text = "Enter address manually",
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            if (connectorAvailable || settings.serverUrl.isNotBlank()) {
                Spacer(modifier = Modifier.height(22.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(MintShapes.md))
                        .background(colors.surface)
                        .clickable {
                            val next = !settings.privateNotificationsEnabled
                            MintHaptics.toggle(view, next)
                            onTogglePrivateNotifications(next)
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = null,
                        tint = colors.inkSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Private notifications",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.ink,
                        )
                        Text(
                            text = "Alerts with the app closed. End-to-end encrypted.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkMuted,
                        )
                    }
                    Switch(
                        checked = settings.privateNotificationsEnabled,
                        onCheckedChange = { enabled ->
                            MintHaptics.toggle(view, enabled)
                            onTogglePrivateNotifications(enabled)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.onPrimary,
                            checkedTrackColor = colors.primary,
                            checkedBorderColor = Color.Transparent,
                            uncheckedThumbColor = colors.inkSecondary,
                            uncheckedTrackColor = colors.surfaceElevated,
                            uncheckedBorderColor = colors.hairlineStrong,
                        ),
                    )
                }
            }
        }
        }
    }

    // 1. Enter address sheet
    if (showManualSheet) {
        val manualSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val submitManualAddress: () -> Unit = {
            val target = manualUrl.trim()
            if (target.isNotEmpty()) {
                MintHaptics.tap(view)
                lastAttemptedUrl = target
                onInspectServer(target)
                showManualSheet = false
                authTargetUrl = target
                authSheetMode = AuthSheetMode.CHOOSER
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showManualSheet = false },
            sheetState = manualSheetState,
            containerColor = colors.surface,
            contentColor = colors.ink,
            shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Server address",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.ink,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Host, IP, or Tailscale name",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkSecondary,
                    )
                    OutlinedTextField(
                        value = manualUrl,
                        onValueChange = { manualUrl = it },
                        placeholder = {
                            Text("my-hermes.ts.net or 192.168.1.42", style = HermesMonoStyle, color = colors.inkMuted)
                        },
                        singleLine = true,
                        textStyle = HermesMonoStyle.copy(color = colors.ink),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done,
                            autoCorrectEnabled = false,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { submitManualAddress() },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_server_url_field"),
                        shape = RoundedCornerShape(MintShapes.md),
                        colors = fieldColors,
                    )
                    Text(
                        text = "We automatically try https:// and port 9120 if you omit them.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted,
                    )
                }
                if (!connectionTestStatus.isNullOrBlank()) {
                    Text(
                        text = connectionTestStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                    )
                }
                Button(
                    onClick = submitManualAddress,
                    enabled = manualUrl.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(MintTouch.std)
                        .testTag("manual_connect_button"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                ) {
                    Text("Connect", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    // 2. Choose how to sign in sheet
    authTargetUrl?.let { targetUrl ->
        val authSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val passwordFocusRequester = remember { FocusRequester() }
        ModalBottomSheet(
            onDismissRequest = {
                authTargetUrl = null
                authSheetMode = AuthSheetMode.CHOOSER
            },
            sheetState = authSheetState,
            containerColor = colors.surface,
            contentColor = colors.ink,
            shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
                    .testTag("auth_providers_sheet"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (authSheetMode) {
                    AuthSheetMode.CHOOSER -> {
                        Text(
                            text = "Choose how to sign in",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.ink,
                        )
                        Text(
                            text = "We only show the methods this server has turned on.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted,
                        )
                        if (authProviders.isEmpty() && connectionTestStatus.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.inkSecondary,
                                )
                                Text(
                                    text = "Checking server sign-in methods…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.inkMuted,
                                )
                            }
                        } else if (!connectionTestStatus.isNullOrBlank()) {
                            Text(
                                text = connectionTestStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkMuted,
                            )
                        }

                        val tokenProvider = authProviders.firstOrNull {
                            it.name.lowercase() in setOf("token", "session", "session_token", "bearer")
                        }
                        val passwordProviders = authProviders.filter {
                            it.name.lowercase() in setOf("basic", "password") || it.supportsPassword
                        }
                        val oauthProviders = authProviders.filter { p ->
                            p.name.lowercase() !in setOf("token", "session", "session_token", "bearer", "basic", "password")
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (authProviders.isEmpty() || tokenProvider != null) {
                                AuthMethodButton(
                                    label = "Paste session token",
                                    icon = Icons.Rounded.Key,
                                    onClick = {
                                        MintHaptics.tap(view)
                                        authSheetMode = AuthSheetMode.TOKEN
                                    },
                                )
                            }

                            if (passwordProviders.isNotEmpty()) {
                                AuthMethodButton(
                                    label = "Username and password",
                                    icon = Icons.Rounded.Person,
                                    onClick = {
                                        MintHaptics.tap(view)
                                        authSheetMode = AuthSheetMode.PASSWORD
                                    },
                                )
                            }

                            oauthProviders.forEach { provider ->
                                AuthMethodButton(
                                    label = "Continue with ${provider.displayName}",
                                    icon = Icons.Rounded.Language,
                                    onClick = {
                                        MintHaptics.tap(view)
                                        lastAttemptedUrl = targetUrl
                                        authTargetUrl = null
                                        authSheetMode = AuthSheetMode.CHOOSER
                                        showConnectingSheet = true
                                        onStartPkceSignIn(targetUrl, provider.name)
                                    },
                                )
                            }
                        }
                    }

                    AuthSheetMode.TOKEN -> {
                        val submitToken: () -> Unit = {
                            MintHaptics.tap(view)
                            val tok = tokenInput
                            tokenInput = ""
                            showTokenSecret = false
                            lastAttemptedUrl = targetUrl
                            authTargetUrl = null
                            authSheetMode = AuthSheetMode.CHOOSER
                            showConnectingSheet = true
                            onConnectWithToken(targetUrl, tok)
                        }
                        Text(
                            text = "Session token",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.ink,
                        )
                        Text(
                            text = "Paste your gateway token or leave empty if authentication is disabled.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted,
                        )
                        OutlinedTextField(
                            value = tokenInput,
                            onValueChange = { tokenInput = it },
                            label = { Text("Session token", color = colors.inkMuted) },
                            singleLine = true,
                            visualTransformation = if (showTokenSecret) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            val clip = clipboardManager.getText()?.text?.trim()
                                            if (!clip.isNullOrBlank()) {
                                                MintHaptics.confirm(view)
                                                tokenInput = clip
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentPaste,
                                            contentDescription = "Paste token",
                                            tint = colors.inkSecondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            MintHaptics.tap(view)
                                            showTokenSecret = !showTokenSecret
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (showTokenSecret) {
                                                Icons.Rounded.VisibilityOff
                                            } else {
                                                Icons.Rounded.Visibility
                                            },
                                            contentDescription = if (showTokenSecret) "Hide token" else "Show token",
                                            tint = colors.inkSecondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done,
                                autoCorrectEnabled = false,
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { submitToken() },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("session_token_input"),
                            shape = RoundedCornerShape(MintShapes.md),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
                            colors = fieldColors,
                        )
                        Button(
                            onClick = submitToken,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(MintTouch.std),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary,
                            ),
                        ) {
                            Text("Sign in", style = MaterialTheme.typography.labelLarge)
                        }
                        Button(
                            onClick = {
                                MintHaptics.tap(view)
                                authSheetMode = AuthSheetMode.CHOOSER
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(MintTouch.std),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.surfaceElevated,
                                contentColor = colors.ink,
                            ),
                        ) {
                            Text("Back", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    AuthSheetMode.PASSWORD -> {
                        val submitPassword: () -> Unit = {
                            if (usernameInput.isNotBlank() && passwordInput.isNotBlank()) {
                                MintHaptics.tap(view)
                                val user = usernameInput
                                val pass = passwordInput
                                passwordInput = ""
                                showPasswordSecret = false
                                lastAttemptedUrl = targetUrl
                                authTargetUrl = null
                                authSheetMode = AuthSheetMode.CHOOSER
                                showConnectingSheet = true
                                onConnectWithPassword(targetUrl, user, pass)
                            }
                        }
                        Text(
                            text = "Username and password",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.ink,
                        )
                        OutlinedTextField(
                            value = usernameInput,
                            onValueChange = { usernameInput = it },
                            label = { Text("Username", color = colors.inkMuted) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                imeAction = ImeAction.Next,
                                autoCorrectEnabled = false,
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { passwordFocusRequester.requestFocus() },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("password_username_input"),
                            shape = RoundedCornerShape(MintShapes.md),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
                            colors = fieldColors,
                        )
                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it },
                            label = { Text("Password", color = colors.inkMuted) },
                            singleLine = true,
                            visualTransformation = if (showPasswordSecret) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        MintHaptics.tap(view)
                                        showPasswordSecret = !showPasswordSecret
                                    },
                                ) {
                                    Icon(
                                        imageVector = if (showPasswordSecret) {
                                            Icons.Rounded.VisibilityOff
                                        } else {
                                            Icons.Rounded.Visibility
                                        },
                                        contentDescription = if (showPasswordSecret) "Hide password" else "Show password",
                                        tint = colors.inkSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done,
                                autoCorrectEnabled = false,
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { submitPassword() },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(passwordFocusRequester)
                                .testTag("password_secret_input"),
                            shape = RoundedCornerShape(MintShapes.md),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
                            colors = fieldColors,
                        )
                        Button(
                            onClick = submitPassword,
                            enabled = usernameInput.isNotBlank() && passwordInput.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(MintTouch.std),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary,
                            ),
                        ) {
                            Text("Sign in", style = MaterialTheme.typography.labelLarge)
                        }
                        Button(
                            onClick = {
                                MintHaptics.tap(view)
                                authSheetMode = AuthSheetMode.CHOOSER
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(MintTouch.std),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.surfaceElevated,
                                contentColor = colors.ink,
                            ),
                        ) {
                            Text("Back", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }

    // 3. Connecting progress sheet
    if (showConnectingSheet && (isConnectingFlow || connectSteps.isNotEmpty())) {
        val hasError = connectSteps.any { !it.error.isNullOrBlank() }
        val allDone = connectSteps.isNotEmpty() && connectSteps.all { it.isDone }
        val connectingSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = {
                if (!isConnectingFlow) {
                    showConnectingSheet = false
                }
            },
            sheetState = connectingSheetState,
            containerColor = colors.surface,
            contentColor = colors.ink,
            shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MidnightMintBuddy(
                    mood = when {
                        allDone -> BuddyMood.HAPPY
                        hasError -> BuddyMood.WAITING_APPROVAL
                        else -> BuddyMood.THINKING
                    },
                    size = 88.dp,
                    showDisc = false,
                )

                Text(
                    text = when {
                        allDone -> "Connected"
                        hasError -> "Could not connect"
                        else -> "Connecting"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.ink,
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    connectSteps.forEach { step ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            step.isDone -> colors.primary
                                            !step.error.isNullOrBlank() -> colors.amberSurface
                                            else -> colors.surfaceElevated
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                when {
                                    step.isDone -> Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = colors.onPrimary,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    !step.error.isNullOrBlank() -> Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = "Step failed",
                                        tint = colors.amber,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    step.isActive -> CircularProgressIndicator(
                                        modifier = Modifier.size(13.dp),
                                        strokeWidth = 2.dp,
                                        color = colors.ink,
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = step.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (step.isDone || step.isActive || !step.error.isNullOrBlank()) colors.ink else colors.inkMuted,
                                )
                                if (!step.error.isNullOrBlank()) {
                                    Text(
                                        text = step.error,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.amber,
                                    )
                                }
                            }
                        }
                    }
                }

                if (hasError && !connectionTestStatus.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(MintShapes.md))
                            .background(colors.amberSurface)
                            .border(1.dp, colors.amberBorder, RoundedCornerShape(MintShapes.md))
                            .padding(14.dp),
                    ) {
                        Text(
                            text = connectionTestStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.ink,
                        )
                    }
                }

                if (allDone) {
                    // Step 3 Ready — celebrate synced buddies + instant Appearance & Notifications quick setup
                    if (agents.isNotEmpty()) {
                        Row(
                            modifier = Modifier.padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            agents.take(4).forEach { agent ->
                                AgentAvatar(
                                    mood = BuddyMood.HAPPY,
                                    size = 42.dp,
                                    accentColor = Color(agent.accentHex),
                                    avatarDataUrl = agent.avatarDataUrl,
                                    buddyShape = agent.buddyShape,
                                    animationSeed = agent.id,
                                    showDisc = false,
                                )
                            }
                        }
                        Text(
                            text = if (agents.size == 1) "1 agent ready" else "${agents.size} agents ready",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkSecondary,
                        )
                    }

                    // Quick theme + notification preference pills right before entering
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(MintShapes.md))
                            .background(colors.surfaceElevated)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Theme",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.inkSecondary,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    ThemeMode.SYSTEM to "Auto",
                                    ThemeMode.DARK to "Dark",
                                    ThemeMode.LIGHT to "Light",
                                ).forEach { (mode, label) ->
                                    val selected = settings.themeMode == mode
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        ),
                                        color = if (selected) colors.onPrimary else colors.inkSecondary,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (selected) colors.primary else colors.surface)
                                            .clickable {
                                                MintHaptics.segmentTick(view)
                                                onSetThemeMode(mode)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Alerts",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.inkSecondary,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    NotificationScope.DEFAULT_ONLY to "Default only",
                                    NotificationScope.ALL to "All agents",
                                ).forEach { (scope, label) ->
                                    val selected = settings.notificationScope == scope
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        ),
                                        color = if (selected) colors.onPrimary else colors.inkSecondary,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (selected) colors.primary else colors.surface)
                                            .clickable {
                                                MintHaptics.segmentTick(view)
                                                onSetNotificationScope(scope)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            MintHaptics.confirm(view)
                            showConnectingSheet = false
                            onSeeChats()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(MintTouch.std)
                            .testTag("see_my_chats_button"),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                    ) {
                        Text("Start chatting", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    if (hasError && !isConnectingFlow) {
                        Button(
                            onClick = {
                                MintHaptics.tap(view)
                                showConnectingSheet = false
                                val retryUrl = lastAttemptedUrl?.takeIf { it.isNotBlank() }
                                    ?: settings.serverUrl.takeIf { it.isNotBlank() }
                                if (retryUrl != null) {
                                    onInspectServer(retryUrl)
                                    authTargetUrl = retryUrl
                                    authSheetMode = AuthSheetMode.CHOOSER
                                } else {
                                    showManualSheet = true
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(MintTouch.std),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary,
                            ),
                        ) {
                            Text("Try again", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Button(
                        onClick = {
                            MintHaptics.tap(view)
                            onCancelConnect()
                            showConnectingSheet = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(MintTouch.std),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.surfaceElevated,
                            contentColor = colors.ink,
                        ),
                    ) {
                        Text(if (isConnectingFlow) "Cancel" else "Close", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    if (showDisconnectConfirm) {
        AlertDialog(
            onDismissRequest = { showDisconnectConfirm = false },
            containerColor = colors.surfaceElevated,
            titleContentColor = colors.ink,
            textContentColor = colors.inkSecondary,
            title = {
                Text(
                    text = "Disconnect from server?",
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Text(
                    text = "You will be signed out of ${settings.serverUrl.ifBlank { "this Hermes server" }} and need to pair again to chat.",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDisconnectConfirm = false
                        MintHaptics.reject(view)
                        onDisconnect()
                    },
                ) {
                    Text("Disconnect", color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisconnectConfirm = false }) {
                    Text("Cancel", color = colors.inkSecondary)
                }
            },
        )
    }
}

@Composable
private fun AuthMethodButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val colors = Tinta.colors
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(MintTouch.std),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.surfaceElevated,
            contentColor = colors.ink,
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.inkSecondary,
                modifier = Modifier.size(19.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = colors.ink,
            )
        }
    }
}

@Composable
private fun ConnectedServerActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    val colors = Tinta.colors
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tactilePress(interaction, 0.98f)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = tint,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.inkMuted,
            modifier = Modifier.size(18.dp),
        )
    }
}
