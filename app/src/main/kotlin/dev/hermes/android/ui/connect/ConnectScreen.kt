package dev.hermes.android.ui.connect

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBarsPadding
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
import dev.hermes.android.R
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.model.ConnectionTestFeedback
import dev.hermes.android.core.model.NotificationScope
import dev.hermes.android.core.model.SavedServerEntry
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.core.protocol.AuthProviderDto
import dev.hermes.android.data.ConnectProgressStep
import dev.hermes.android.data.ErrorCtaAction
import dev.hermes.android.data.StoredSettings
import dev.hermes.android.data.UserErrorMapper
import dev.hermes.android.ui.components.AgentAvatar
import dev.hermes.android.ui.components.BuddyBoopReaction
import dev.hermes.android.ui.components.MidnightMintBuddy
import dev.hermes.android.ui.components.tintaMinTouchTarget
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
    authProviders: List<AuthProviderDto>,
    isConnectingFlow: Boolean,
    connectSteps: List<ConnectProgressStep>,
    connectorAvailable: Boolean,
    canNavigateBack: Boolean,
    agents: List<AgentProfile> = emptyList(),
    initialAuthServerUrl: String? = null,
    onConsumeInitialAuthUrl: () -> Unit = {},
    onBack: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onInspectServer: (String) -> Unit,
    onConnectWithToken: (String, String) -> Unit,
    onConnectWithPassword: (String, String, String) -> Unit,
    onStartPkceSignIn: (String, String) -> Unit,
    onCancelConnect: () -> Unit,
    onTogglePrivateNotifications: (Boolean) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit = {},
    onSetGlobalBuddyVisorHex: (Long) -> Unit = {},
    onSetNotificationScope: (NotificationScope) -> Unit = {},
    onDisconnect: () -> Unit = {},
    onSeeChats: () -> Unit,
    connectionTestFeedback: ConnectionTestFeedback? = null,
    savedServers: List<SavedServerEntry> = emptyList(),
    onCancelConnecting: () -> Unit = onCancelConnect,
    onSelectSavedServer: (SavedServerEntry) -> Unit = {},
    onRemoveSavedServer: (String) -> Unit = {},
    onReauthenticate: (String, String?) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = Tinta.colors
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    var showManualSheet by rememberSaveable { mutableStateOf(false) }
    var showSwitchServerFlow by rememberSaveable { mutableStateOf(false) }
    var showDisconnectConfirm by remember { mutableStateOf(false) }
    var copiedUrlFeedback by remember { mutableStateOf(false) }
    var lastAttemptedUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var manualUrl by rememberSaveable(settings.serverUrl) {
        mutableStateOf(settings.serverUrl)
    }

    var authTargetUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var authSheetMode by rememberSaveable { mutableStateOf(AuthSheetMode.CHOOSER) }
    var isReauthFlow by rememberSaveable { mutableStateOf(false) }
    var tokenInput by rememberSaveable { mutableStateOf("") }
    var showTokenSecret by remember { mutableStateOf(false) }
    var usernameInput by rememberSaveable { mutableStateOf("") }
    var passwordInput by rememberSaveable { mutableStateOf("") }
    var showPasswordSecret by remember { mutableStateOf(false) }

    val effectiveSavedServers = remember(savedServers, settings.savedServers) {
        if (savedServers.isNotEmpty()) savedServers else settings.savedServers
    }

    val resolvedFeedback: ConnectionTestFeedback? = remember(
        connectionTestFeedback,
        connectionTestStatus,
        connectionState,
    ) {
        when {
            connectionTestFeedback != null -> connectionTestFeedback
            !connectionTestStatus.isNullOrBlank() -> {
                val lower = connectionTestStatus.lowercase()
                val looksLikeError = listOf(
                    "fail", "error", "unable", "timeout", "timed out", "refused",
                    "could not", "can't", "unauthorized", "forbidden", "unreachable",
                    "enter a", "401", "403", "404", "500", "502", "503",
                ).any { it in lower }
                ConnectionTestFeedback(connectionTestStatus, isError = looksLikeError)
            }
            connectionState is ConnectionState.Error -> {
                ConnectionTestFeedback(connectionState.message, isError = true)
            }
            else -> null
        }
    }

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

    BackHandler(
        enabled = showDisconnectConfirm ||
            showConnectingSheet ||
            authTargetUrl != null ||
            showManualSheet ||
            (showSwitchServerFlow && settings.serverUrl.isNotBlank()),
    ) {
        when {
            showDisconnectConfirm -> showDisconnectConfirm = false
            showConnectingSheet -> {
                if (isConnectingFlow) {
                    onCancelConnecting()
                }
                showConnectingSheet = false
            }
            authTargetUrl != null -> {
                if (authSheetMode != AuthSheetMode.CHOOSER && !isReauthFlow) {
                    authSheetMode = AuthSheetMode.CHOOSER
                } else {
                    authTargetUrl = null
                    authSheetMode = AuthSheetMode.CHOOSER
                    isReauthFlow = false
                }
            }
            showManualSheet -> showManualSheet = false
            showSwitchServerFlow && settings.serverUrl.isNotBlank() -> showSwitchServerFlow = false
        }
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
        else -> BuddyMood.IDLE
    }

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
        contentWindowInsets = WindowInsets.systemBars
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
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
                            contentDescription = stringResource(R.string.cd_back),
                            tint = colors.ink,
                        )
                    }
                    if (isConnectedManageMode) {
                        Text(
                            text = stringResource(R.string.connect_title),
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
                is ConnectionState.Error -> colors.danger
                ConnectionState.Disconnected -> colors.inkMuted
            }
            val statusLabel = when (connectionState) {
                is ConnectionState.Connected -> stringResource(R.string.connect_status_connected)
                ConnectionState.Connecting -> stringResource(R.string.connect_status_connecting)
                is ConnectionState.Error -> stringResource(R.string.connect_status_cant_reach)
                ConnectionState.Disconnected -> stringResource(R.string.connect_status_offline)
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
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MidnightMintBuddy(
                    mood = if (isOnline) BuddyMood.HAPPY else BuddyMood.IDLE,
                    size = 72.dp,
                    showDisc = false,
                    interactiveBoop = true,
                    contentDescription = stringResource(R.string.connect_hermes_status_cd),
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
                            .tintaMinTouchTarget()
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
                            text = if (copiedUrlFeedback) stringResource(R.string.connect_copied_server_url) else activeUrl,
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
                            contentDescription = stringResource(R.string.connect_copy_server_url),
                            tint = if (copiedUrlFeedback) colors.accent else colors.inkMuted,
                            modifier = Modifier.size(14.dp),
                        )
                    }

                    val metaParts = buildList {
                        (connectionState as? ConnectionState.Connected)?.serverVersion
                            ?.takeIf { it.isNotBlank() }
                            ?.let { add(stringResource(R.string.connect_hermes_version, it)) }
                        if (agents.isNotEmpty()) {
                            add(stringResource(R.string.connect_agents_synced, agents.size))
                        }
                    }
                    if (metaParts.isNotEmpty()) {
                        Text(
                            text = metaParts.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted,
                        )
                    }

                    if (resolvedFeedback != null) {
                        ConnectFeedbackBanner(
                            feedback = resolvedFeedback,
                            onAction = { action ->
                                when (action) {
                                    ErrorCtaAction.RETRY -> onInspectServer(activeUrl)
                                    ErrorCtaAction.REAUTHENTICATE -> {
                                        isReauthFlow = true
                                        authTargetUrl = activeUrl
                                        authSheetMode = AuthSheetMode.TOKEN
                                        onReauthenticate(activeUrl, null)
                                    }
                                    ErrorCtaAction.CHECK_SERVER -> showSwitchServerFlow = true
                                }
                            },
                        )
                    }
                }

                if (effectiveSavedServers.isNotEmpty()) {
                    SavedServersChipsSection(
                        servers = effectiveSavedServers,
                        activeUrl = activeUrl,
                        onSelect = { entry ->
                            MintHaptics.tap(view)
                            onSelectSavedServer(entry)
                        },
                        onRemove = { url ->
                            MintHaptics.tap(view)
                            onRemoveSavedServer(url)
                        },
                    )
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
                        title = stringResource(R.string.connect_test_connection),
                        subtitle = stringResource(R.string.connect_test_connection_subtitle),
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
                        icon = Icons.Rounded.Key,
                        title = stringResource(R.string.connect_reauthenticate),
                        subtitle = stringResource(R.string.connect_reauthenticate_subtitle),
                        tint = colors.ink,
                        testTag = "manage_reauthenticate_row",
                        onClick = {
                            MintHaptics.tap(view)
                            isReauthFlow = true
                            authTargetUrl = activeUrl
                            authSheetMode = AuthSheetMode.TOKEN
                            onReauthenticate(activeUrl, null)
                        },
                    )
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = colors.hairline,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    ConnectedServerActionRow(
                        icon = Icons.Rounded.SwapHoriz,
                        title = stringResource(R.string.connect_switch_server),
                        subtitle = stringResource(R.string.connect_switch_server_subtitle),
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
                        title = stringResource(R.string.connect_scan_new_qr),
                        subtitle = stringResource(R.string.connect_scan_new_qr_subtitle),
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
                        title = stringResource(R.string.connect_disconnect),
                        subtitle = stringResource(R.string.connect_disconnect_subtitle),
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
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Borderless 3-step onboarding pill indicator (active step expands smoothly)
            Row(
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .testTag("onboarding_step_bar"),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (stepIdx in 1..3) {
                    val isCurrent = stepIdx == activeOnboardingStep
                    val isDone = stepIdx < activeOnboardingStep
                    val pillWidth by animateDpAsState(
                        targetValue = if (isCurrent) 42.dp else 22.dp,
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                        label = "ob-step-pill-$stepIdx",
                    )
                    Box(
                        modifier = Modifier
                            .width(pillWidth)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isCurrent -> colors.primary
                                    isDone -> colors.inkMuted
                                    else -> colors.surfaceElevated
                                },
                            ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .size(124.dp)
                    .clip(CircleShape)
                    .background(colors.surface.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                MidnightMintBuddy(
                    mood = heroMood,
                    size = 104.dp,
                    showDisc = false,
                    interactiveBoop = true,
                    animationSeed = "onboarding-hero-buddy",
                    contentDescription = stringResource(R.string.connect_buddy_ready_cd),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (!canNavigateBack) {
                Text(
                    text = stringResource(R.string.connect_welcome_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkMuted,
                )
                Spacer(modifier = Modifier.height(4.dp))
            }

            Text(
                text = stringResource(R.string.connect_connect_title),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.ink,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (canNavigateBack) {
                    stringResource(R.string.connect_switch_subtitle)
                } else {
                    stringResource(R.string.connect_pair_subtitle)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp),
            )

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = {
                    onOpenQrScanner()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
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
                    modifier = Modifier.size(19.dp),
                )
                Spacer(modifier = Modifier.size(10.dp))
                Text(
                    text = stringResource(R.string.connect_scan_qr),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(colors.surface)
                    .clickable {
                        showManualSheet = true
                    }
                    .testTag("enter_address_button"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.connect_enter_manually),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = colors.inkSecondary,
                )
            }

            if (effectiveSavedServers.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                SavedServersChipsSection(
                    servers = effectiveSavedServers,
                    activeUrl = settings.serverUrl,
                    onSelect = { entry ->
                        MintHaptics.tap(view)
                        onSelectSavedServer(entry)
                    },
                    onRemove = { url ->
                        MintHaptics.tap(view)
                        onRemoveSavedServer(url)
                    },
                )
            }

            if (resolvedFeedback != null && !showManualSheet && authTargetUrl == null && !showConnectingSheet) {
                Spacer(modifier = Modifier.height(14.dp))
                ConnectFeedbackBanner(
                    feedback = resolvedFeedback,
                    onAction = { action ->
                        val target = lastAttemptedUrl?.takeIf { it.isNotBlank() }
                            ?: settings.serverUrl.takeIf { it.isNotBlank() }
                        when (action) {
                            ErrorCtaAction.RETRY -> {
                                if (target != null) onInspectServer(target) else showManualSheet = true
                            }
                            ErrorCtaAction.REAUTHENTICATE -> {
                                if (target != null) {
                                    isReauthFlow = true
                                    authTargetUrl = target
                                    authSheetMode = AuthSheetMode.TOKEN
                                } else {
                                    showManualSheet = true
                                }
                            }
                            ErrorCtaAction.CHECK_SERVER -> showManualSheet = true
                        }
                    },
                )
            }

            if (connectorAvailable || settings.serverUrl.isNotBlank()) {
                Spacer(modifier = Modifier.height(22.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tintaMinTouchTarget()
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
                            text = stringResource(R.string.connect_private_notifications),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.ink,
                        )
                        Text(
                            text = stringResource(R.string.connect_private_notifications_desc),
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
                    text = stringResource(R.string.connect_server_address),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.ink,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.connect_server_address_subtitle),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkSecondary,
                    )
                    OutlinedTextField(
                        value = manualUrl,
                        onValueChange = { manualUrl = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.connect_server_address_hint),
                                style = HermesMonoStyle,
                                color = colors.inkMuted,
                            )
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
                        text = stringResource(R.string.connect_server_address_helper),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted,
                    )
                }
                if (resolvedFeedback != null) {
                    ConnectFeedbackBanner(
                        feedback = resolvedFeedback,
                        onAction = { action ->
                            when (action) {
                                ErrorCtaAction.RETRY -> submitManualAddress()
                                ErrorCtaAction.REAUTHENTICATE -> submitManualAddress()
                                ErrorCtaAction.CHECK_SERVER -> Unit
                            }
                        },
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
                    Text(stringResource(R.string.connect_cta), style = MaterialTheme.typography.labelLarge)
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
                isReauthFlow = false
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
                            text = stringResource(R.string.connect_auth_choose),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.ink,
                        )
                        Text(
                            text = stringResource(R.string.connect_auth_methods_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted,
                        )
                        if (authProviders.isEmpty() && resolvedFeedback == null) {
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
                                    text = stringResource(R.string.connect_auth_checking),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.inkMuted,
                                )
                            }
                        } else if (resolvedFeedback != null) {
                            ConnectFeedbackBanner(
                                feedback = resolvedFeedback,
                                onAction = { action ->
                                    when (action) {
                                        ErrorCtaAction.RETRY -> onInspectServer(targetUrl)
                                        ErrorCtaAction.REAUTHENTICATE -> authSheetMode = AuthSheetMode.TOKEN
                                        ErrorCtaAction.CHECK_SERVER -> {
                                            authTargetUrl = null
                                            showManualSheet = true
                                        }
                                    }
                                },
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
                                    label = stringResource(R.string.connect_auth_paste_token_option),
                                    icon = Icons.Rounded.Key,
                                    onClick = {
                                        MintHaptics.tap(view)
                                        authSheetMode = AuthSheetMode.TOKEN
                                    },
                                )
                            }

                            if (passwordProviders.isNotEmpty()) {
                                AuthMethodButton(
                                    label = stringResource(R.string.connect_auth_password_option),
                                    icon = Icons.Rounded.Person,
                                    onClick = {
                                        MintHaptics.tap(view)
                                        authSheetMode = AuthSheetMode.PASSWORD
                                    },
                                )
                            }

                            oauthProviders.forEach { provider ->
                                AuthMethodButton(
                                    label = stringResource(R.string.connect_auth_continue_with, provider.displayName),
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
                            val reauth = isReauthFlow
                            tokenInput = ""
                            showTokenSecret = false
                            lastAttemptedUrl = targetUrl
                            authTargetUrl = null
                            authSheetMode = AuthSheetMode.CHOOSER
                            isReauthFlow = false
                            showConnectingSheet = true
                            if (reauth) {
                                onReauthenticate(targetUrl, tok)
                            } else {
                                onConnectWithToken(targetUrl, tok)
                            }
                        }
                        Text(
                            text = if (isReauthFlow) {
                                stringResource(R.string.connect_reauthenticate)
                            } else {
                                stringResource(R.string.connect_auth_session_token)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.ink,
                        )
                        Text(
                            text = stringResource(R.string.connect_auth_token_helper),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted,
                        )
                        OutlinedTextField(
                            value = tokenInput,
                            onValueChange = { tokenInput = it },
                            label = { Text(stringResource(R.string.connect_auth_session_token), color = colors.inkMuted) },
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
                                            contentDescription = stringResource(R.string.connect_auth_paste_token),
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
                                            contentDescription = stringResource(
                                                if (showTokenSecret) {
                                                    R.string.connect_auth_hide_token
                                                } else {
                                                    R.string.connect_auth_show_token
                                                },
                                            ),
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
                            Text(stringResource(R.string.connect_auth_sign_in), style = MaterialTheme.typography.labelLarge)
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
                            Text(stringResource(R.string.action_back), style = MaterialTheme.typography.labelLarge)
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
                            text = stringResource(R.string.connect_auth_password_option),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.ink,
                        )
                        OutlinedTextField(
                            value = usernameInput,
                            onValueChange = { usernameInput = it },
                            label = { Text(stringResource(R.string.connect_auth_username), color = colors.inkMuted) },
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
                            label = { Text(stringResource(R.string.connect_auth_password), color = colors.inkMuted) },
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
                                        contentDescription = stringResource(
                                            if (showPasswordSecret) {
                                                R.string.connect_auth_hide_password
                                            } else {
                                                R.string.connect_auth_show_password
                                            },
                                        ),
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
                            Text(stringResource(R.string.connect_auth_sign_in), style = MaterialTheme.typography.labelLarge)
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
                            Text(stringResource(R.string.action_back), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }

    // 3. Connecting progress (ModalBottomSheet while connecting/error) -> direct full-screen Steps 2 & 3 (FLAGGED-03)
    if (showConnectingSheet && (isConnectingFlow || connectSteps.isNotEmpty())) {
        val hasError = connectSteps.any { !it.error.isNullOrBlank() }
        val allDone = connectSteps.isNotEmpty() && connectSteps.all { it.isDone }
        var showVisorPickerStep by rememberSaveable(allDone) { mutableStateOf(false) }
        var celebrationBoopTick by remember { mutableIntStateOf(0) }
        var visorWinkTick by remember { mutableIntStateOf(0) }

        LaunchedEffect(allDone) {
            if (allDone) {
                MintHaptics.confirm(view)
                celebrationBoopTick++
            }
        }

        if (allDone) {
            // Direct, borderless, full-screen onboarding Steps 2 & 3 (zero dimmed modal overlay)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.bg)
                    .systemBarsPadding()
                    .imePadding()
                    .testTag("onboarding_fullscreen_complete"),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AnimatedContent(
                        targetState = showVisorPickerStep,
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                        label = "onboarding-complete-step",
                    ) { pickingVisor ->
                        if (!pickingVisor) {
                            // Step 2: Instant Joyful Handshake
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                val connectedGreen = if (colors.isDark) Color(0xFF4ADE80) else Color(0xFF15803D)
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(connectedGreen.copy(alpha = 0.14f))
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(connectedGreen),
                                    )
                                    Text(
                                        text = stringResource(R.string.connect_all_connected_badge),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = connectedGreen,
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(132.dp)
                                        .clip(CircleShape)
                                        .background(colors.surface.copy(alpha = 0.72f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    MidnightMintBuddy(
                                        mood = BuddyMood.HAPPY,
                                        size = 104.dp,
                                        showDisc = false,
                                        interactiveBoop = true,
                                        boopTriggerTick = celebrationBoopTick,
                                        forcedBoopReaction = BuddyBoopReaction.JOYFUL_HOP,
                                        animationSeed = "onboarding-celebrate-buddy",
                                    )
                                }

                                Text(
                                    text = stringResource(R.string.connect_ready_title),
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.ink,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = stringResource(R.string.connect_ready_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.inkMuted,
                                    textAlign = TextAlign.Center,
                                )

                                if (agents.isNotEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(MintShapes.lg))
                                            .background(colors.surface)
                                            .padding(14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = if (agents.size == 1) {
                                                stringResource(R.string.connect_agents_ready_one)
                                            } else {
                                                stringResource(R.string.connect_agents_ready_many, agents.size)
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.inkMuted,
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            agents.take(3).forEach { agent ->
                                                Row(
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .background(colors.surfaceElevated)
                                                        .padding(horizontal = 11.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(8.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(agent.accentHex)),
                                                    )
                                                    Text(
                                                        text = agent.displayName,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                        color = colors.ink,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                Button(
                                    onClick = {
                                        MintHaptics.segmentTick(view)
                                        showVisorPickerStep = true
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("onboarding_pick_visor_button"),
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.primary,
                                        contentColor = colors.onPrimary,
                                    ),
                                ) {
                                    Text(
                                        text = stringResource(R.string.connect_pick_visor_cta),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            MintHaptics.confirm(view)
                                            showConnectingSheet = false
                                            onSeeChats()
                                        }
                                        .testTag("see_my_chats_button"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.connect_meet_buddies_now),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                        color = colors.inkMuted,
                                    )
                                }
                            }
                        } else {
                            // Step 3: Direct Full-Screen Borderless Visor Picker
                            val visorChoices = listOf(
                                0xFFF4EFE6L to stringResource(R.string.visor_cream),
                                0xFFFFFFFFL to stringResource(R.string.visor_paper),
                                0xFF09090BL to stringResource(R.string.visor_obsidian),
                                0xFF1E293BL to stringResource(R.string.visor_slate),
                                0xFF172554L to stringResource(R.string.visor_midnight),
                                0xFF271C19L to stringResource(R.string.visor_espresso),
                            )
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(128.dp)
                                        .clip(CircleShape)
                                        .background(colors.surface.copy(alpha = 0.72f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    MidnightMintBuddy(
                                        mood = BuddyMood.IDLE,
                                        size = 100.dp,
                                        visorColor = Color(settings.globalBuddyVisorHex),
                                        showDisc = false,
                                        interactiveBoop = true,
                                        boopTriggerTick = visorWinkTick,
                                        forcedBoopReaction = BuddyBoopReaction.HAPPY_WINK,
                                        animationSeed = "onboarding-visor-buddy",
                                    )
                                }

                                Text(
                                    text = stringResource(R.string.connect_pick_visor_cta),
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.ink,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = stringResource(R.string.connect_pick_visor_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.inkMuted,
                                    textAlign = TextAlign.Center,
                                )

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("onboarding_visor_grid"),
                                    verticalArrangement = Arrangement.spacedBy(9.dp),
                                ) {
                                    visorChoices.chunked(2).forEach { pair ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                                        ) {
                                            pair.forEach { (hex, label) ->
                                                val selected = (settings.globalBuddyVisorHex and 0xFFFFFFL) == (hex and 0xFFFFFFL)
                                                val swatchColor = Color(hex)
                                                val tickColor = if (swatchColor.luminance() > 0.45f) Color(0xFF09090B) else Color(0xFFFAFAFA)
                                                Row(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(46.dp)
                                                        .clip(CircleShape)
                                                        .background(if (selected) colors.surfaceElevated else colors.surface)
                                                        .clickable {
                                                            MintHaptics.tick(view)
                                                            onSetGlobalBuddyVisorHex(hex)
                                                            visorWinkTick++
                                                        }
                                                        .padding(horizontal = 10.dp)
                                                        .testTag("onboarding_visor_${label.lowercase()}"),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(24.dp)
                                                            .clip(CircleShape)
                                                            .background(swatchColor),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        if (selected) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Check,
                                                                contentDescription = null,
                                                                tint = tickColor,
                                                                modifier = Modifier.size(13.dp),
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                        ),
                                                        color = colors.ink,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Button(
                                    onClick = {
                                        MintHaptics.confirm(view)
                                        showConnectingSheet = false
                                        onSeeChats()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("see_my_chats_button"),
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.primary,
                                        contentColor = colors.onPrimary,
                                    ),
                                ) {
                                    Text(
                                        text = stringResource(R.string.connect_start_chatting),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            showVisorPickerStep = false
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_back),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                        color = colors.inkMuted,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val connectingSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = {
                    if (!isConnectingFlow) {
                        showConnectingSheet = false
                    }
                },
                sheetState = connectingSheetState,
                containerColor = colors.bg,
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
                        mood = if (hasError) BuddyMood.WAITING_APPROVAL else BuddyMood.THINKING,
                        size = 92.dp,
                        showDisc = false,
                        interactiveBoop = true,
                    )

                    Text(
                        text = if (hasError) {
                            stringResource(R.string.connect_result_failed)
                        } else {
                            stringResource(R.string.connect_result_connecting)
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
                                                !step.error.isNullOrBlank() -> colors.danger.copy(alpha = 0.14f)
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
                                            contentDescription = stringResource(R.string.connect_step_failed),
                                            tint = colors.danger,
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
                                            color = colors.danger,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (hasError && resolvedFeedback != null) {
                        ConnectFeedbackBanner(
                            feedback = resolvedFeedback.copy(isError = true),
                            onAction = { action ->
                                showConnectingSheet = false
                                val retryUrl = lastAttemptedUrl?.takeIf { it.isNotBlank() }
                                    ?: settings.serverUrl.takeIf { it.isNotBlank() }
                                when (action) {
                                    ErrorCtaAction.RETRY -> {
                                        if (retryUrl != null) {
                                            onInspectServer(retryUrl)
                                            authTargetUrl = retryUrl
                                            authSheetMode = AuthSheetMode.CHOOSER
                                        } else {
                                            showManualSheet = true
                                        }
                                    }
                                    ErrorCtaAction.REAUTHENTICATE -> {
                                        if (retryUrl != null) {
                                            isReauthFlow = true
                                            authTargetUrl = retryUrl
                                            authSheetMode = AuthSheetMode.TOKEN
                                        } else {
                                            showManualSheet = true
                                        }
                                    }
                                    ErrorCtaAction.CHECK_SERVER -> showManualSheet = true
                                }
                            },
                        )
                    }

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
                            Text(stringResource(R.string.action_try_again), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Button(
                        onClick = {
                            MintHaptics.tap(view)
                            onCancelConnecting()
                            showConnectingSheet = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(MintTouch.std)
                            .testTag("connecting_cancel_button"),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.surfaceElevated,
                            contentColor = colors.ink,
                        ),
                    ) {
                        Text(
                            text = if (isConnectingFlow) stringResource(R.string.action_cancel) else stringResource(R.string.action_close),
                            style = MaterialTheme.typography.labelLarge,
                        )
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
                    text = stringResource(R.string.connect_disconnect_confirm_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Text(
                    text = stringResource(
                        R.string.connect_disconnect_confirm_body,
                        settings.serverUrl.ifBlank { stringResource(R.string.connect_this_hermes_server) },
                    ),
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
                    Text(stringResource(R.string.connect_disconnect), color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisconnectConfirm = false }) {
                    Text(stringResource(R.string.action_cancel), color = colors.inkSecondary)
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
private fun ConnectFeedbackBanner(
    feedback: ConnectionTestFeedback,
    onAction: (ErrorCtaAction) -> Unit,
) {
    val context = LocalContext.current
    val colors = Tinta.colors
    if (feedback.isError) {
        val mapped = remember(feedback.message, context) {
            UserErrorMapper.map(rawMessage = feedback.message, context = context)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(MintShapes.md))
                .background(colors.danger.copy(alpha = 0.10f))
                .padding(14.dp)
                .testTag("connect_error_feedback"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = colors.danger,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = mapped.message,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = colors.danger,
                    modifier = Modifier.weight(1f),
                )
            }
            val ctaLabel = mapped.ctaLabel
            val ctaAction = mapped.ctaAction
            if (!ctaLabel.isNullOrBlank() && ctaAction != null) {
                Button(
                    onClick = { onAction(ctaAction) },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.danger.copy(alpha = 0.16f),
                        contentColor = colors.danger,
                    ),
                    modifier = Modifier
                        .tintaMinTouchTarget()
                        .testTag("connect_error_cta_button"),
                ) {
                    Text(
                        text = ctaLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.danger,
                    )
                }
            }
        }
    } else {
        Text(
            text = feedback.message,
            style = MaterialTheme.typography.labelSmall,
            color = colors.accent,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(top = 4.dp)
                .testTag("connect_status_feedback"),
        )
    }
}

@Composable
private fun SavedServersChipsSection(
    servers: List<SavedServerEntry>,
    activeUrl: String,
    onSelect: (SavedServerEntry) -> Unit,
    onRemove: (String) -> Unit,
) {
    val colors = Tinta.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_servers_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.connect_saved_servers),
            style = MaterialTheme.typography.labelMedium,
            color = colors.inkMuted,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            servers.forEach { entry ->
                val isCurrent = activeUrl.isNotBlank() &&
                    entry.serverUrl.trimEnd('/').equals(activeUrl.trimEnd('/'), ignoreCase = true)
                val label = entry.displayLabel.ifBlank { entry.serverUrl }
                Surface(
                    shape = CircleShape,
                    color = if (isCurrent) colors.surfaceElevated else colors.surface,
                    modifier = Modifier.tintaMinTouchTarget(),
                ) {
                    Row(
                        modifier = Modifier.padding(end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .tintaMinTouchTarget()
                                .clip(CircleShape)
                                .clickable { onSelect(entry) }
                                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
                                .testTag("saved_server_chip_${entry.serverUrl}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (isCurrent) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent),
                                )
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = if (isCurrent) colors.ink else colors.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { onRemove(entry.serverUrl) },
                            modifier = Modifier
                                .size(MintTouch.icon)
                                .testTag("remove_saved_server_${entry.serverUrl}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_remove),
                                tint = colors.inkDim,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            }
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
            .tintaMinTouchTarget()
            .tactilePress(interaction, 0.98f)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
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
