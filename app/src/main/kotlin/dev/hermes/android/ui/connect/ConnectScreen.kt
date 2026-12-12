package dev.hermes.android.ui.connect

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.protocol.AuthProviderDto
import dev.hermes.android.data.ConnectProgressStep
import dev.hermes.android.data.DiscoveredServer
import dev.hermes.android.data.StoredSettings
import dev.hermes.android.ui.components.MidnightMintBuddy
import dev.hermes.android.ui.theme.AmberApproval
import dev.hermes.android.ui.theme.AmberBorder
import dev.hermes.android.ui.theme.AmberSurface
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.InkMuted
import dev.hermes.android.ui.theme.InkPrimary
import dev.hermes.android.ui.theme.InkSecondary
import dev.hermes.android.ui.theme.MidnightBg
import dev.hermes.android.ui.theme.MidnightHairline
import dev.hermes.android.ui.theme.MidnightHairlineStrong
import dev.hermes.android.ui.theme.MidnightSurface
import dev.hermes.android.ui.theme.MidnightSurfaceElevated
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintOnPrimary
import dev.hermes.android.ui.theme.MintPrimary
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintSoft
import dev.hermes.android.ui.theme.MintTouch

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
    onSeeChats: () -> Unit,
) {
    val view = LocalView.current

    var showManualSheet by remember { mutableStateOf(false) }
    var manualUrl by remember(settings.serverUrl) {
        mutableStateOf(settings.serverUrl.ifBlank { "https://your-hermes-host:9120" })
    }

    var authTargetUrl by remember { mutableStateOf<String?>(null) }
    var authSheetMode by remember { mutableStateOf(AuthSheetMode.CHOOSER) }
    var tokenInput by remember { mutableStateOf("") }
    var usernameInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }

    var showConnectingSheet by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onStartDiscovery()
        onDispose { onStopDiscovery() }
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

    val isConnectDone = connectSteps.isNotEmpty() && connectSteps.all { it.isDone }
    val heroMood = when {
        isConnectDone || connectionState is ConnectionState.Connected -> BuddyMood.HAPPY
        isConnectingFlow -> BuddyMood.LISTENING
        else -> BuddyMood.SLEEPING
    }

    Scaffold(
        containerColor = MidnightBg,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MidnightBg)
                    .windowInsetsPadding(
                        WindowInsets.statusBars.union(
                            WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                        ),
                    )
                    .testTag("top_app_bar")
                    .defaultMinSize(minHeight = 56.dp)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (canNavigateBack) {
                    IconButton(
                        onClick = {
                            MintHaptics.tap(view)
                            onBack()
                        },
                        modifier = Modifier.size(MintTouch.icon),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = InkPrimary,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(12.dp))
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            MidnightMintBuddy(
                mood = heroMood,
                size = 128.dp,
                showDisc = true,
                contentDescription = "Buddy waiting for a Hermes server",
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Connect your Hermes server",
                style = MaterialTheme.typography.headlineLarge,
                color = InkPrimary,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Scan the QR code from your server. You only do this once.",
                style = MaterialTheme.typography.bodyLarge,
                color = InkSecondary,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    MintHaptics.tap(view)
                    onOpenQrScanner()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(MintTouch.key)
                    .testTag("scan_qr_button"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MintPrimary,
                    contentColor = MintOnPrimary,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.QrCodeScanner,
                    contentDescription = null,
                    tint = MintOnPrimary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.size(10.dp))
                Text(
                    text = "Scan QR code",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
            }

            Spacer(modifier = Modifier.height(26.dp))

            Text(
                text = "On your network",
                style = MaterialTheme.typography.labelMedium,
                color = InkMuted,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
            )

            Spacer(modifier = Modifier.height(10.dp))

            if (discoveredServers.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(MintShapes.lg))
                        .background(MidnightSurface)
                        .border(1.dp, MidnightHairline, RoundedCornerShape(MintShapes.lg))
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MidnightSurfaceElevated),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Wifi,
                            contentDescription = null,
                            tint = InkMuted,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Searching your network",
                            style = MaterialTheme.typography.titleSmall,
                            color = InkPrimary,
                        )
                        Text(
                            text = "Servers on Wi-Fi or Tailscale appear here automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    discoveredServers.forEach { server ->
                        val isTailscale = server.kindLabel.equals("Tailscale", ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 72.dp)
                                .clip(RoundedCornerShape(MintShapes.lg))
                                .background(MidnightSurface)
                                .border(1.dp, MidnightHairline, RoundedCornerShape(MintShapes.lg))
                                .clickable {
                                    MintHaptics.tap(view)
                                    onInspectServer(server.url)
                                    authTargetUrl = server.url
                                    authSheetMode = AuthSheetMode.CHOOSER
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MidnightSurfaceElevated),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (isTailscale) Icons.Rounded.Dns else Icons.Rounded.Wifi,
                                    contentDescription = null,
                                    tint = InkPrimary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${server.name} · ${server.kindLabel}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${server.host}:${server.port}",
                                    style = HermesMonoStyle,
                                    color = InkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = InkMuted,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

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
                    containerColor = MidnightSurfaceElevated,
                    contentColor = InkPrimary,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.size(10.dp))
                Text(
                    text = "Enter address",
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            if (connectorAvailable || settings.serverUrl.isNotBlank()) {
                Spacer(modifier = Modifier.height(26.dp))

                Text(
                    text = "Notifications",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkMuted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 72.dp)
                        .clip(RoundedCornerShape(MintShapes.lg))
                        .background(MidnightSurface)
                        .border(1.dp, MidnightHairline, RoundedCornerShape(MintShapes.lg))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MidnightSurfaceElevated),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Notifications,
                            contentDescription = null,
                            tint = InkPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Private notifications",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary,
                        )
                        Text(
                            text = "Alerts with the app closed. End-to-end encrypted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted,
                        )
                    }
                    Switch(
                        checked = settings.privateNotificationsEnabled,
                        onCheckedChange = { enabled ->
                            MintHaptics.tap(view)
                            onTogglePrivateNotifications(enabled)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MintOnPrimary,
                            checkedTrackColor = MintPrimary,
                            uncheckedThumbColor = InkPrimary,
                            uncheckedTrackColor = MidnightSurfaceElevated,
                            uncheckedBorderColor = MidnightHairlineStrong,
                        ),
                    )
                }
            }
        }
    }

    // 1. Enter address sheet
    if (showManualSheet) {
        ModalBottomSheet(
            onDismissRequest = { showManualSheet = false },
            containerColor = MidnightSurface,
            contentColor = InkPrimary,
            shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "Server address",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Address with port",
                        style = MaterialTheme.typography.labelLarge,
                        color = InkSecondary,
                    )
                    OutlinedTextField(
                        value = manualUrl,
                        onValueChange = { manualUrl = it },
                        placeholder = {
                            Text("https://your-hermes-host:9120", style = HermesMonoStyle, color = InkMuted)
                        },
                        singleLine = true,
                        textStyle = HermesMonoStyle.copy(color = InkPrimary),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            autoCorrectEnabled = false,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_server_url_field"),
                        shape = RoundedCornerShape(MintShapes.md),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MidnightBg,
                            unfocusedContainerColor = MidnightBg,
                            focusedBorderColor = MintPrimary,
                            unfocusedBorderColor = MidnightHairlineStrong,
                            focusedTextColor = InkPrimary,
                            unfocusedTextColor = InkPrimary,
                        ),
                    )
                }
                if (!connectionTestStatus.isNullOrBlank()) {
                    Text(
                        text = connectionTestStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                    )
                }
                Button(
                    onClick = {
                        val target = manualUrl.trim()
                        if (target.isNotEmpty()) {
                            MintHaptics.tap(view)
                            onInspectServer(target)
                            showManualSheet = false
                            authTargetUrl = target
                            authSheetMode = AuthSheetMode.CHOOSER
                        }
                    },
                    enabled = manualUrl.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(MintTouch.key)
                        .testTag("manual_connect_button"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MintPrimary,
                        contentColor = MintOnPrimary,
                    ),
                ) {
                    Text("Connect", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    // 2. Choose how to sign in sheet
    authTargetUrl?.let { targetUrl ->
        ModalBottomSheet(
            onDismissRequest = {
                authTargetUrl = null
                authSheetMode = AuthSheetMode.CHOOSER
            },
            containerColor = MidnightSurface,
            contentColor = InkPrimary,
            shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
                    .testTag("auth_providers_sheet"),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (authSheetMode) {
                    AuthSheetMode.CHOOSER -> {
                        Text(
                            text = "Choose how to sign in",
                            style = MaterialTheme.typography.headlineSmall,
                            color = InkPrimary,
                        )
                        Text(
                            text = "We only show the methods this server has turned on.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                        )
                        if (!connectionTestStatus.isNullOrBlank()) {
                            Text(
                                text = connectionTestStatus,
                                style = MaterialTheme.typography.labelMedium,
                                color = InkMuted,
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

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        Text(
                            text = "Session token",
                            style = MaterialTheme.typography.headlineSmall,
                            color = InkPrimary,
                        )
                        Text(
                            text = "Paste your gateway token or leave empty if authentication is disabled.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                        )
                        OutlinedTextField(
                            value = tokenInput,
                            onValueChange = { tokenInput = it },
                            label = { Text("Session token", color = InkMuted) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                autoCorrectEnabled = false,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("session_token_input"),
                            shape = RoundedCornerShape(MintShapes.md),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MidnightBg,
                                unfocusedContainerColor = MidnightBg,
                                focusedBorderColor = MintPrimary,
                                unfocusedBorderColor = MidnightHairlineStrong,
                                focusedTextColor = InkPrimary,
                                unfocusedTextColor = InkPrimary,
                            ),
                        )
                        Button(
                            onClick = {
                                MintHaptics.tap(view)
                                val tok = tokenInput
                                tokenInput = ""
                                authTargetUrl = null
                                authSheetMode = AuthSheetMode.CHOOSER
                                showConnectingSheet = true
                                onConnectWithToken(targetUrl, tok)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(MintTouch.key),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MintPrimary,
                                contentColor = MintOnPrimary,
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
                                containerColor = MidnightSurfaceElevated,
                                contentColor = InkPrimary,
                            ),
                        ) {
                            Text("Back", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    AuthSheetMode.PASSWORD -> {
                        Text(
                            text = "Username and password",
                            style = MaterialTheme.typography.headlineSmall,
                            color = InkPrimary,
                        )
                        OutlinedTextField(
                            value = usernameInput,
                            onValueChange = { usernameInput = it },
                            label = { Text("Username", color = InkMuted) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("password_username_input"),
                            shape = RoundedCornerShape(MintShapes.md),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MidnightBg,
                                unfocusedContainerColor = MidnightBg,
                                focusedBorderColor = MintPrimary,
                                unfocusedBorderColor = MidnightHairlineStrong,
                                focusedTextColor = InkPrimary,
                                unfocusedTextColor = InkPrimary,
                            ),
                        )
                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it },
                            label = { Text("Password", color = InkMuted) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                autoCorrectEnabled = false,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("password_secret_input"),
                            shape = RoundedCornerShape(MintShapes.md),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MidnightBg,
                                unfocusedContainerColor = MidnightBg,
                                focusedBorderColor = MintPrimary,
                                unfocusedBorderColor = MidnightHairlineStrong,
                                focusedTextColor = InkPrimary,
                                unfocusedTextColor = InkPrimary,
                            ),
                        )
                        Button(
                            onClick = {
                                MintHaptics.tap(view)
                                val user = usernameInput
                                val pass = passwordInput
                                passwordInput = ""
                                authTargetUrl = null
                                authSheetMode = AuthSheetMode.CHOOSER
                                showConnectingSheet = true
                                onConnectWithPassword(targetUrl, user, pass)
                            },
                            enabled = usernameInput.isNotBlank() && passwordInput.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(MintTouch.key),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MintPrimary,
                                contentColor = MintOnPrimary,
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
                                containerColor = MidnightSurfaceElevated,
                                contentColor = InkPrimary,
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

        ModalBottomSheet(
            onDismissRequest = {
                if (!isConnectingFlow) {
                    showConnectingSheet = false
                }
            },
            containerColor = MidnightSurface,
            contentColor = InkPrimary,
            shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                MidnightMintBuddy(
                    mood = when {
                        allDone -> BuddyMood.HAPPY
                        hasError -> BuddyMood.WAITING_APPROVAL
                        else -> BuddyMood.THINKING
                    },
                    size = 96.dp,
                    showDisc = true,
                )

                Text(
                    text = when {
                        allDone -> "Connected"
                        hasError -> "Could not connect"
                        else -> "Connecting"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary,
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
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            step.isDone -> MintSoft
                                            !step.error.isNullOrBlank() -> AmberSurface
                                            else -> MidnightSurfaceElevated
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                when {
                                    step.isDone -> Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MintPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    step.isActive -> CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = MintPrimary,
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = step.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (step.isDone) InkPrimary else InkMuted,
                                )
                                if (!step.error.isNullOrBlank()) {
                                    Text(
                                        text = step.error,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AmberApproval,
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
                            .background(AmberSurface)
                            .border(1.dp, AmberBorder, RoundedCornerShape(MintShapes.md))
                            .padding(14.dp),
                    ) {
                        Text(
                            text = connectionTestStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = InkPrimary,
                        )
                    }
                }

                if (allDone) {
                    Button(
                        onClick = {
                            MintHaptics.confirm(view)
                            showConnectingSheet = false
                            onSeeChats()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(MintTouch.key)
                            .testTag("see_my_chats_button"),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MintPrimary,
                            contentColor = MintOnPrimary,
                        ),
                    ) {
                        Text("See my chats", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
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
                            containerColor = MidnightSurfaceElevated,
                            contentColor = InkPrimary,
                        ),
                    ) {
                        Text(if (isConnectingFlow) "Cancel" else "Close", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthMethodButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(MintTouch.key),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = MidnightSurfaceElevated,
            contentColor = InkPrimary,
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
                tint = MintPrimary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = InkPrimary,
            )
        }
    }
}
