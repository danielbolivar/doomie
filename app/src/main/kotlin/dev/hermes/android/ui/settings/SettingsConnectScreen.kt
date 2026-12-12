package dev.hermes.android.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import dev.hermes.android.BuildConfig
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.model.PhoneCapabilityKind
import dev.hermes.android.core.updater.ReleaseInfo
import dev.hermes.android.data.StoredSettings
import dev.hermes.android.ui.components.AgentAvatar
import dev.hermes.android.ui.components.MidnightMintBuddy
import dev.hermes.android.ui.theme.AmberApproval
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsConnectScreen(
    settings: StoredSettings,
    connectionState: ConnectionState,
    agents: List<AgentProfile>,
    defaultTalkAgent: AgentProfile,
    availableUpdate: ReleaseInfo?,
    updateStatusMessage: String?,
    onBack: () -> Unit,
    onOpenConnect: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onDisconnect: () -> Unit,
    onSelectDefaultTalkAgent: (String) -> Unit,
    onTogglePrivateNotifications: (Boolean) -> Unit,
    hasUnifiedPushDistributor: Boolean = false,
    onSavePushRelayAndEnable: (String) -> Unit = {},
    onSetCapabilityEnabled: (PhoneCapabilityKind, Boolean) -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenUpdateSheet: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var showTalkPicker by remember { mutableStateOf(false) }
    var showPushRelaySheet by remember { mutableStateOf(false) }
    var relayUrlInput by remember(settings.pushRelayUrl) { mutableStateOf(settings.pushRelayUrl) }
    var pendingPermissionAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val runtimePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val action = pendingPermissionAction
        pendingPermissionAction = null
        if (granted) {
            action?.invoke()
        }
    }

    fun requestNotificationPermissionIfNeeded(onGranted: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                onGranted()
            } else {
                pendingPermissionAction = onGranted
                runtimePermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            onGranted()
        }
    }

    fun requestCapabilityEnable(kind: PhoneCapabilityKind, enabled: Boolean) {
        if (!enabled) {
            onSetCapabilityEnabled(kind, false)
            return
        }
        when (kind) {
            PhoneCapabilityKind.CALENDAR_QUERY -> {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_CALENDAR,
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    onSetCapabilityEnabled(kind, true)
                } else {
                    pendingPermissionAction = { onSetCapabilityEnabled(kind, true) }
                    runtimePermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                }
            }
            PhoneCapabilityKind.ALARMS,
            PhoneCapabilityKind.TIMERS,
            PhoneCapabilityKind.REMINDERS,
            -> {
                requestNotificationPermissionIfNeeded {
                    onSetCapabilityEnabled(kind, true)
                }
            }
        }
    }

    Scaffold(
        containerColor = MidnightBg,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MidnightBg)
                    .windowInsetsPadding(
                        WindowInsets.statusBars.union(
                            WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                        ),
                    )
                    .testTag("top_app_bar"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 64.dp)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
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
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary,
                    )
                }
                HorizontalDivider(color = MidnightHairline, thickness = 1.dp)
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Default Talk agent
            SettingsCard(title = "Default Talk agent") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 64.dp)
                        .clip(RoundedCornerShape(MintShapes.md))
                        .background(MidnightSurfaceElevated)
                        .clickable {
                            MintHaptics.tap(view)
                            showTalkPicker = true
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("settings_default_talk_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MidnightMintBuddy(
                        mood = defaultTalkAgent.mood,
                        size = 42.dp,
                        accentColor = Color(defaultTalkAgent.accentHex),
                        showDisc = true,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = defaultTalkAgent.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary,
                        )
                        Text(
                            text = "Answers when you tap Talk.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = InkMuted,
                    )
                }
            }

            // 2. Server
            SettingsCard(title = "Server") {
                val statusLabel = when (connectionState) {
                    is ConnectionState.Connected -> "Connected · Hermes ${connectionState.serverVersion}"
                    ConnectionState.Connecting -> "Connecting…"
                    ConnectionState.Disconnected -> "Disconnected"
                    is ConnectionState.Error -> "Can't reach server: ${connectionState.message}"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(MintShapes.sm))
                            .background(MidnightSurfaceElevated),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Dns,
                            contentDescription = null,
                            tint = if (connectionState is ConnectionState.Connected) MintPrimary else InkSecondary,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = settings.serverUrl.ifBlank { "No server paired" },
                            style = if (settings.serverUrl.isNotBlank()) HermesMonoStyle else MaterialTheme.typography.titleSmall,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = when (connectionState) {
                                is ConnectionState.Connected -> MintPrimary
                                is ConnectionState.Error -> AmberApproval
                                else -> InkMuted
                            },
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            MintHaptics.tap(view)
                            onOpenConnect()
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
                        Text(
                            text = "Manage connection",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Button(
                        onClick = {
                            MintHaptics.tap(view)
                            onOpenQrScanner()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(MintTouch.std),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MintPrimary,
                            contentColor = MintOnPrimary,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Scan QR code",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                if (settings.serverUrl.isNotBlank()) {
                    Button(
                        onClick = {
                            MintHaptics.reject(view)
                            onDisconnect()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_disconnect_button"),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MidnightSurfaceElevated,
                            contentColor = InkPrimary,
                        ),
                    ) {
                        Text("Disconnect", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // 3. Private notifications
            SettingsCard(title = "Private notifications") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = null,
                        tint = MintPrimary,
                    )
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
                        if (settings.pushRelayUrl.isNotBlank()) {
                            Text(
                                text = settings.pushRelayUrl,
                                style = HermesMonoStyle,
                                color = InkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Switch(
                        checked = settings.privateNotificationsEnabled,
                        onCheckedChange = { enabled ->
                            MintHaptics.tap(view)
                            if (enabled) {
                                requestNotificationPermissionIfNeeded {
                                    if (settings.pushRelayUrl.isBlank() && !hasUnifiedPushDistributor) {
                                        showPushRelaySheet = true
                                    } else {
                                        onTogglePrivateNotifications(true)
                                    }
                                }
                            } else {
                                onTogglePrivateNotifications(false)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MintOnPrimary,
                            checkedTrackColor = MintPrimary,
                            uncheckedThumbColor = InkPrimary,
                            uncheckedTrackColor = MidnightSurfaceElevated,
                            uncheckedBorderColor = MidnightHairlineStrong,
                        ),
                        modifier = Modifier.testTag("settings_private_notifications_switch"),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(MintShapes.md))
                        .background(MidnightSurfaceElevated)
                        .clickable {
                            MintHaptics.tap(view)
                            relayUrlInput = settings.pushRelayUrl
                            showPushRelaySheet = true
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Push relay URL",
                            style = MaterialTheme.typography.titleSmall,
                            color = InkPrimary,
                        )
                        Text(
                            text = when {
                                settings.pushRelayUrl.isNotBlank() -> settings.pushRelayUrl
                                hasUnifiedPushDistributor -> "Automatic via UnifiedPush"
                                else -> "Tap to enter an https:// relay or install ntfy"
                            },
                            style = if (settings.pushRelayUrl.isNotBlank()) HermesMonoStyle else MaterialTheme.typography.bodySmall,
                            color = InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Configure push relay",
                        tint = InkMuted,
                    )
                }
            }

            // 4. Phone capabilities (opt-in with runtime permissions)
            SettingsCard(title = "Phone capabilities") {
                CapabilityRow(
                    icon = Icons.Rounded.Alarm,
                    title = "Alarms",
                    subtitle = "Allow agents to set clock alarms.",
                    checked = PhoneCapabilityKind.ALARMS in settings.enabledCapabilities,
                    testTag = "cap_alarms_switch",
                    onCheckedChange = { enabled ->
                        MintHaptics.tap(view)
                        requestCapabilityEnable(PhoneCapabilityKind.ALARMS, enabled)
                    },
                )
                HorizontalDivider(color = MidnightHairline, thickness = 1.dp)
                CapabilityRow(
                    icon = Icons.Rounded.Timer,
                    title = "Timers",
                    subtitle = "Allow agents to start countdown timers.",
                    checked = PhoneCapabilityKind.TIMERS in settings.enabledCapabilities,
                    testTag = "cap_timers_switch",
                    onCheckedChange = { enabled ->
                        MintHaptics.tap(view)
                        requestCapabilityEnable(PhoneCapabilityKind.TIMERS, enabled)
                    },
                )
                HorizontalDivider(color = MidnightHairline, thickness = 1.dp)
                CapabilityRow(
                    icon = Icons.Rounded.Notifications,
                    title = "Reminders",
                    subtitle = "Schedule local notification reminders.",
                    checked = PhoneCapabilityKind.REMINDERS in settings.enabledCapabilities,
                    testTag = "cap_reminders_switch",
                    onCheckedChange = { enabled ->
                        MintHaptics.tap(view)
                        requestCapabilityEnable(PhoneCapabilityKind.REMINDERS, enabled)
                    },
                )
                HorizontalDivider(color = MidnightHairline, thickness = 1.dp)
                CapabilityRow(
                    icon = Icons.Rounded.CalendarToday,
                    title = "Calendar",
                    subtitle = "Read upcoming calendar events when asked.",
                    checked = PhoneCapabilityKind.CALENDAR_QUERY in settings.enabledCapabilities,
                    testTag = "cap_calendar_switch",
                    onCheckedChange = { enabled ->
                        MintHaptics.tap(view)
                        requestCapabilityEnable(PhoneCapabilityKind.CALENDAR_QUERY, enabled)
                    },
                )
            }

            // 5. App version & updates
            SettingsCard(title = "App version") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Doomie v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                    )
                    Text(
                        text = updateStatusMessage ?: "Updates from GitHub Releases.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            MintHaptics.tap(view)
                            onCheckUpdates()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(MintTouch.std),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MidnightSurfaceElevated,
                            contentColor = InkPrimary,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = MintPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Check for updates", style = MaterialTheme.typography.labelLarge)
                    }
                    if (availableUpdate != null) {
                        Button(
                            onClick = {
                                MintHaptics.tap(view)
                                onOpenUpdateSheet()
                            },
                            modifier = Modifier.height(MintTouch.std),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MintPrimary,
                                contentColor = MintOnPrimary,
                            ),
                        ) {
                            Text("Install ${availableUpdate.versionTag}", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showTalkPicker) {
        ModalBottomSheet(
            onDismissRequest = { showTalkPicker = false },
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
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Default Talk agent",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary,
                )
                Text(
                    text = "Who answers when you tap Talk.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                )
                agents.forEach { agent ->
                    val selected = agent.id == defaultTalkAgent.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 64.dp)
                            .clip(RoundedCornerShape(MintShapes.lg))
                            .background(if (selected) MintSoft else MidnightSurfaceElevated)
                            .clickable {
                                MintHaptics.tap(view)
                                onSelectDefaultTalkAgent(agent.id)
                                showTalkPicker = false
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AgentAvatar(
                            mood = agent.mood,
                            size = 44.dp,
                            accentColor = Color(agent.accentHex),
                            avatarDataUrl = agent.avatarDataUrl,
                            showDisc = true,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = agent.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary,
                            )
                            Text(
                                text = agent.description.ifBlank { agent.model.ifBlank { "Hermes agent" } },
                                style = MaterialTheme.typography.labelMedium,
                                color = InkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Default",
                                tint = MintPrimary,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPushRelaySheet) {
        ModalBottomSheet(
            onDismissRequest = { showPushRelaySheet = false },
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
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Private notifications",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary,
                )
                Text(
                    text = "Hermes delivers encrypted alerts through a push relay. Install a UnifiedPush app like ntfy for automatic pairing, or paste an https:// push relay URL below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                )
                OutlinedTextField(
                    value = relayUrlInput,
                    onValueChange = { relayUrlInput = it },
                    label = { Text("Push relay URL") },
                    placeholder = { Text("https://ntfy.sh/your-topic", style = HermesMonoStyle, color = InkMuted) },
                    singleLine = true,
                    textStyle = HermesMonoStyle.copy(color = InkPrimary),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(MintShapes.md),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MidnightSurfaceElevated,
                        unfocusedContainerColor = MidnightSurfaceElevated,
                        focusedBorderColor = MintPrimary,
                        unfocusedBorderColor = MidnightHairlineStrong,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary,
                    ),
                )
                Button(
                    onClick = {
                        MintHaptics.confirm(view)
                        onSavePushRelayAndEnable(relayUrlInput.trim())
                        showPushRelaySheet = false
                    },
                    enabled = relayUrlInput.trim().startsWith("https://", ignoreCase = true) ||
                        relayUrlInput.trim().startsWith("http://localhost", ignoreCase = true) ||
                        relayUrlInput.trim().startsWith("http://127.0.0.1", ignoreCase = true),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(MintTouch.std),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MintPrimary,
                        contentColor = MintOnPrimary,
                    ),
                ) {
                    Text("Save & enable", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun CapabilityRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = InkSecondary,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = InkPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MintOnPrimary,
                checkedTrackColor = MintPrimary,
                uncheckedThumbColor = InkPrimary,
                uncheckedTrackColor = MidnightSurfaceElevated,
                uncheckedBorderColor = MidnightHairlineStrong,
            ),
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MintShapes.lg))
            .background(MidnightSurface)
            .border(1.dp, MidnightHairline, RoundedCornerShape(MintShapes.lg))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MintPrimary,
        )
        content()
    }
}
