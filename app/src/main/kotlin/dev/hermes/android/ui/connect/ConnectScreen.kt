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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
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
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.Tinta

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
    val colors = Tinta.colors

    var showManualSheet by remember { mutableStateOf(false) }
    var manualUrl by remember(settings.serverUrl) {
        mutableStateOf(settings.serverUrl)
    }

    var authTargetUrl by remember { mutableStateOf<String?>(null) }
    var authSheetMode by remember { mutableStateOf(AuthSheetMode.CHOOSER) }
    var tokenInput by remember { mutableStateOf("") }
    var usernameInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }

    var showConnectingSheet by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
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
                            onBack()
                        },
                        modifier = Modifier.size(MintTouch.icon),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.ink,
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
            Spacer(modifier = Modifier.height(10.dp))

            MidnightMintBuddy(
                mood = heroMood,
                size = 112.dp,
                showDisc = false,
                contentDescription = "Buddy waiting for a Hermes server",
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Connect your Hermes server",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.ink,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Scan the QR code from your server. You only do this once.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkMuted,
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

            Spacer(modifier = Modifier.height(10.dp))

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
                    text = "Enter address",
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            if (discoveredServers.isNotEmpty()) {
                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = "On your network",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkMuted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                )

                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    discoveredServers.forEach { server ->
                        val isTailscale = server.kindLabel.equals("Tailscale", ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 64.dp)
                                .clip(RoundedCornerShape(MintShapes.md))
                                .background(colors.surface)
                                .clickable {
                                    MintHaptics.tap(view)
                                    onInspectServer(server.url)
                                    authTargetUrl = server.url
                                    authSheetMode = AuthSheetMode.CHOOSER
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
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
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = colors.inkMuted,
                            )
                        }
                    }
                }
            }

            if (connectorAvailable || settings.serverUrl.isNotBlank()) {
                Spacer(modifier = Modifier.height(22.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(MintShapes.md))
                        .background(colors.surface)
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
                            MintHaptics.tap(view)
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

    // 1. Enter address sheet
    if (showManualSheet) {
        ModalBottomSheet(
            onDismissRequest = { showManualSheet = false },
            containerColor = colors.surface,
            contentColor = colors.ink,
            shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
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
                        text = "Address with port",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkSecondary,
                    )
                    OutlinedTextField(
                        value = manualUrl,
                        onValueChange = { manualUrl = it },
                        placeholder = {
                            Text("https://your-hermes-host:9120", style = HermesMonoStyle, color = colors.inkMuted)
                        },
                        singleLine = true,
                        textStyle = HermesMonoStyle.copy(color = colors.ink),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            autoCorrectEnabled = false,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_server_url_field"),
                        shape = RoundedCornerShape(MintShapes.md),
                        colors = fieldColors,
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
        ModalBottomSheet(
            onDismissRequest = {
                authTargetUrl = null
                authSheetMode = AuthSheetMode.CHOOSER
            },
            containerColor = colors.surface,
            contentColor = colors.ink,
            shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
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
                        if (!connectionTestStatus.isNullOrBlank()) {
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
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                autoCorrectEnabled = false,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("session_token_input"),
                            shape = RoundedCornerShape(MintShapes.md),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
                            colors = fieldColors,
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
                            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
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
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                autoCorrectEnabled = false,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("password_secret_input"),
                            shape = RoundedCornerShape(MintShapes.md),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
                            colors = fieldColors,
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

        ModalBottomSheet(
            onDismissRequest = {
                if (!isConnectingFlow) {
                    showConnectingSheet = false
                }
            },
            containerColor = colors.surface,
            contentColor = colors.ink,
            shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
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
                                    color = if (step.isDone) colors.ink else colors.inkMuted,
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
