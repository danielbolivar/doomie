package dev.hermes.android.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.ViewKanban
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import dev.hermes.android.BuildConfig
import dev.hermes.android.audio.ParakeetModelState
import dev.hermes.android.audio.ParakeetOnDeviceStt
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BackgroundSyncMode
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.model.NotificationScope
import dev.hermes.android.core.model.PhoneCapabilityKind
import dev.hermes.android.core.model.SttEngineMode
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.core.updater.ReleaseInfo
import dev.hermes.android.data.StoredSettings
import dev.hermes.android.notifications.NotificationChannels
import dev.hermes.android.ui.components.AgentAvatar
import dev.hermes.android.ui.components.RollingCounterText
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.Tinta
import dev.hermes.android.ui.theme.tactilePress

@Composable
fun SettingsConnectScreen(
    settings: StoredSettings,
    connectionState: ConnectionState,
    availableUpdate: ReleaseInfo?,
    updateStatusMessage: String?,
    agents: List<AgentProfile> = emptyList(),
    defaultAgentId: String = settings.defaultTalkAgentId,
    onBack: () -> Unit,
    onOpenConnect: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onDisconnect: () -> Unit,
    onTogglePrivateNotifications: (Boolean) -> Unit,
    onSetNotificationScope: (NotificationScope) -> Unit = {},
    onToggleAgentNotification: (String) -> Unit = {},
    onSetBackgroundSyncMode: (BackgroundSyncMode) -> Unit = {},
    hasUnifiedPushDistributor: Boolean = false,
    onSavePushRelayAndEnable: (String) -> Unit = {},
    onSetCapabilityEnabled: (PhoneCapabilityKind, Boolean) -> Unit,
    parakeetModelState: ParakeetModelState = ParakeetModelState.NotDownloaded,
    onSetSttEngineMode: (SttEngineMode) -> Unit = {},
    onDownloadParakeetModel: () -> Unit = {},
    onCancelParakeetDownload: () -> Unit = {},
    onDeleteParakeetModel: () -> Unit = {},
    onSetThemeMode: (ThemeMode) -> Unit = {},
    onSetShowGroups: (Boolean) -> Unit = {},
    onSetShowProjects: (Boolean) -> Unit = {},
    onSetShowKanban: (Boolean) -> Unit = {},
    onSetShowRoutines: (Boolean) -> Unit = {},
    onSetShowAgentTechnicalTags: (Boolean) -> Unit = {},
    onCheckUpdates: () -> Unit,
    onOpenUpdateSheet: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = Tinta.colors
    var pendingPermissionAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingPermissionLabel by remember { mutableStateOf<String?>(null) }
    var deniedPermissionPrompt by remember { mutableStateOf<String?>(null) }
    var showConfirmDeleteParakeet by remember { mutableStateOf(false) }
    var capabilitiesExpanded by rememberSaveable { mutableStateOf(false) }

    val runtimePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val action = pendingPermissionAction
        val label = pendingPermissionLabel
        pendingPermissionAction = null
        pendingPermissionLabel = null
        if (granted) {
            action?.invoke()
        } else if (!label.isNullOrBlank()) {
            MintHaptics.reject(view)
            deniedPermissionPrompt = label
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
                pendingPermissionLabel = "Notifications"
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
                    pendingPermissionLabel = "Calendar"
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
        containerColor = colors.bg,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg)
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
                        .defaultMinSize(minHeight = 56.dp)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val backInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = {
                            MintHaptics.tap(view)
                            onBack()
                        },
                        interactionSource = backInteraction,
                        modifier = Modifier
                            .size(MintTouch.icon)
                            .tactilePress(backInteraction, 0.90f),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.ink,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.ink,
                    )
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Direct Connection block (no accordion, single "Manage" button)
            TintaSettingsBlock {
                val statusLabel = when (connectionState) {
                    is ConnectionState.Connected -> {
                        val ver = connectionState.serverVersion.trim()
                        if (ver.isNotEmpty()) "Connected · Hermes $ver" else "Connected"
                    }
                    ConnectionState.Connecting -> "Connecting…"
                    ConnectionState.Disconnected -> "Disconnected"
                    is ConnectionState.Error -> "Can't reach server"
                }
                val isConnected = connectionState is ConnectionState.Connected
                val isError = connectionState is ConnectionState.Error
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = "Connection",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.ink,
                        )
                        Text(
                            text = settings.serverUrl.ifBlank { "No server paired" },
                            style = if (settings.serverUrl.isNotBlank()) {
                                HermesMonoStyle.copy(fontSize = 12.sp, lineHeight = 16.sp)
                            } else {
                                MaterialTheme.typography.bodySmall
                            },
                            color = colors.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isError -> colors.amber
                                            isConnected -> colors.accent
                                            else -> colors.inkMuted
                                        },
                                    ),
                            )
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isError) colors.amber else colors.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    val manageInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = MintTouch.chip)
                            .tactilePress(manageInteraction, 0.94f)
                            .clip(CircleShape)
                            .background(colors.surfaceElevated)
                            .clickable(interactionSource = manageInteraction, indication = null) {
                                MintHaptics.tap(view)
                                onOpenConnect()
                            }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                            .testTag("settings_manage_connection_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Manage",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = colors.ink,
                        )
                    }
                }
            }

            // 2. Unified Preferences block (flat borderless tonal block, sentence case everywhere)
            TintaSettingsBlock {
                // Appearance: Auto | Dark | Light
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.ink,
                    )
                    TintaSegmentedControl(
                        options = listOf(
                            Triple(ThemeMode.SYSTEM, "Auto", "theme_mode_system"),
                            Triple(ThemeMode.DARK, "Dark", "theme_mode_dark"),
                            Triple(ThemeMode.LIGHT, "Light", "theme_mode_light"),
                        ),
                        selected = settings.themeMode,
                        onSelect = { mode ->
                            MintHaptics.segmentTick(view)
                            onSetThemeMode(mode)
                        },
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 0.75.dp,
                    color = colors.hairline,
                )

                // Notifications: master switch + per-agent filter (All | Default | Custom) + Quiet / Live sync
                val defaultAgentName = remember(agents, defaultAgentId) {
                    agents.firstOrNull { it.id == defaultAgentId }?.displayName
                        ?: settings.defaultTalkAgentName.ifBlank { "Default" }
                }
                val notifSummary = remember(settings, agents, defaultAgentId, defaultAgentName) {
                    if (!settings.privateNotificationsEnabled) {
                        "Muted"
                    } else {
                        val scopeText = when (settings.notificationScope) {
                            NotificationScope.ALL -> "All agents"
                            NotificationScope.DEFAULT_ONLY -> "Only $defaultAgentName (default)"
                            NotificationScope.CUSTOM -> {
                                val count = agents.count { it.id in settings.notifiedAgentIds }
                                if (agents.isEmpty()) "${settings.notifiedAgentIds.size} selected" else "$count of ${agents.size} agents"
                            }
                        }
                        val syncText = if (settings.backgroundSyncMode == BackgroundSyncMode.QUIET) "Quiet" else "Live"
                        "$scopeText · $syncText"
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val togglePrivateNotifications: (Boolean) -> Unit = { enabled ->
                        MintHaptics.toggle(view, enabled)
                        if (enabled) {
                            requestNotificationPermissionIfNeeded {
                                onTogglePrivateNotifications(true)
                            }
                        } else {
                            onTogglePrivateNotifications(false)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(MintShapes.sm))
                            .clickable { togglePrivateNotifications(!settings.privateNotificationsEnabled) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Private notifications",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.ink,
                            )
                            Text(
                                text = notifSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkMuted,
                            )
                        }
                        Switch(
                            checked = settings.privateNotificationsEnabled,
                            onCheckedChange = togglePrivateNotifications,
                            colors = tintaSwitchColors(),
                            modifier = Modifier.testTag("settings_private_notifications_switch"),
                        )
                    }

                    AnimatedVisibility(visible = settings.privateNotificationsEnabled) {
                        var customAgentsExpanded by rememberSaveable { mutableStateOf(false) }
                        val enabledAgents = remember(agents, settings.notifiedAgentIds) {
                            agents.filter { it.id in settings.notifiedAgentIds }
                        }
                        val customSummary = when {
                            enabledAgents.isEmpty() -> "No agents selected"
                            enabledAgents.size <= 2 -> enabledAgents.joinToString(", ") { it.displayName }
                            else -> "${enabledAgents.take(2).joinToString(", ") { it.displayName }} +${enabledAgents.size - 2}"
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            TintaSegmentedControl(
                                options = listOf(
                                    Triple(NotificationScope.ALL, "All", "notif_scope_all"),
                                    Triple(NotificationScope.DEFAULT_ONLY, "Default", "notif_scope_default"),
                                    Triple(NotificationScope.CUSTOM, "Custom", "notif_scope_custom"),
                                ),
                                selected = settings.notificationScope,
                                onSelect = { scope ->
                                    MintHaptics.segmentTick(view)
                                    if (scope == NotificationScope.CUSTOM && settings.notificationScope != NotificationScope.CUSTOM) {
                                        customAgentsExpanded = true
                                    } else if (scope != NotificationScope.CUSTOM) {
                                        customAgentsExpanded = false
                                    }
                                    onSetNotificationScope(scope)
                                },
                            )

                            AnimatedVisibility(
                                visible = settings.notificationScope == NotificationScope.CUSTOM && agents.isNotEmpty(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(MintShapes.sm))
                                        .background(colors.surfaceElevated),
                                ) {
                                    // Compact collapsible dropdown header
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                MintHaptics.tap(view)
                                                customAgentsExpanded = !customAgentsExpanded
                                            }
                                            .padding(horizontal = 12.dp, vertical = 11.dp)
                                            .testTag("notif_custom_agent_dropdown"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = "Selected agents",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = colors.ink,
                                            )
                                            Text(
                                                text = customSummary,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.inkMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (enabledAgents.isNotEmpty()) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                enabledAgents.take(3).forEach { agent ->
                                                    AgentAvatar(
                                                        mood = BuddyMood.IDLE,
                                                        size = 20.dp,
                                                        accentColor = Color(agent.accentHex),
                                                        avatarDataUrl = agent.avatarDataUrl,
                                                        buddyShape = agent.buddyShape,
                                                        animationSeed = agent.id,
                                                        showDisc = false,
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "${enabledAgents.size}/${agents.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.inkSecondary,
                                        )
                                        val agentsChevronAngle by animateFloatAsState(
                                            targetValue = if (customAgentsExpanded) 180f else 0f,
                                            animationSpec = tween(200),
                                            label = "agentsChevronAngle",
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.ExpandMore,
                                            contentDescription = if (customAgentsExpanded) "Collapse agents" else "Choose agents",
                                            tint = colors.inkMuted,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .rotate(agentsChevronAngle),
                                        )
                                    }

                                    AnimatedVisibility(visible = customAgentsExpanded) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp)
                                                .padding(bottom = 6.dp)
                                                .testTag("notif_custom_agent_list"),
                                        ) {
                                            HorizontalDivider(thickness = 0.75.dp, color = colors.hairline)
                                            agents.forEachIndexed { idx, agent ->
                                                if (idx > 0) {
                                                    HorizontalDivider(thickness = 0.5.dp, color = colors.hairline)
                                                }
                                                val allowed = agent.id in settings.notifiedAgentIds
                                                val isDefault = agent.id == defaultAgentId
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            MintHaptics.tap(view)
                                                            onToggleAgentNotification(agent.id)
                                                        }
                                                        .padding(vertical = 8.dp)
                                                        .testTag("notif_agent_switch_${agent.id}"),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                ) {
                                                    AgentAvatar(
                                                        mood = BuddyMood.IDLE,
                                                        size = 24.dp,
                                                        accentColor = Color(agent.accentHex),
                                                        avatarDataUrl = agent.avatarDataUrl,
                                                        buddyShape = agent.buddyShape,
                                                        animationSeed = agent.id,
                                                        showDisc = false,
                                                    )
                                                    Row(
                                                        modifier = Modifier.weight(1f),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        Text(
                                                            text = agent.displayName,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = if (allowed) colors.ink else colors.inkMuted,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        if (isDefault) {
                                                            Text(
                                                                text = "Default",
                                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                                                color = colors.inkMuted,
                                                                modifier = Modifier
                                                                    .clip(CircleShape)
                                                                    .background(colors.surface3)
                                                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                                                            )
                                                        }
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .size(22.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (allowed) colors.primary else colors.surface3,
                                                            ),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        if (allowed) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Check,
                                                                contentDescription = "Enabled",
                                                                tint = colors.onPrimary,
                                                                modifier = Modifier.size(14.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Background sync mode: Quiet (zero persistent notification) vs Live (24/7)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(MintShapes.sm))
                                    .background(colors.surfaceElevated)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = "Background sync",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.ink,
                                        )
                                        Text(
                                            text = if (settings.backgroundSyncMode == BackgroundSyncMode.QUIET) {
                                                "No persistent notification · periodic sync"
                                            } else {
                                                "Instant 24/7 alerts · minimal silent channel"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.inkMuted,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    TintaSegmentedControl(
                                        options = listOf(
                                            Triple(BackgroundSyncMode.QUIET, "Quiet", "bg_sync_quiet"),
                                            Triple(BackgroundSyncMode.LIVE, "Live", "bg_sync_live"),
                                        ),
                                        selected = settings.backgroundSyncMode,
                                        onSelect = { mode ->
                                            MintHaptics.segmentTick(view)
                                            onSetBackgroundSyncMode(mode)
                                        },
                                        modifier = Modifier.width(136.dp),
                                    )
                                }

                                AnimatedVisibility(
                                    visible = settings.backgroundSyncMode == BackgroundSyncMode.LIVE &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O,
                                    enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                                    exit = shrinkVertically(tween(160)) + fadeOut(tween(120)),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = MintTouch.chip)
                                            .clip(RoundedCornerShape(MintShapes.sm))
                                            .background(colors.surface3)
                                            .clickable {
                                                MintHaptics.tap(view)
                                                val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                    putExtra(Settings.EXTRA_CHANNEL_ID, NotificationChannels.CHANNEL_SYNC)
                                                }
                                                runCatching { context.startActivity(intent) }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                            .testTag("hide_sync_channel_button"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.NotificationsOff,
                                            contentDescription = null,
                                            tint = colors.inkSecondary,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Text(
                                            text = "Hide background channel in Android",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                            color = colors.ink,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 0.75.dp,
                    color = colors.hairline,
                )

                // Speech to text (direct inline Server | Phone + compact Parakeet v3 status)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Speech to text",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.ink,
                            )
                            Text(
                                text = if (settings.sttEngineMode == SttEngineMode.ON_DEVICE_PARAKEET) {
                                    "On-device Parakeet v3"
                                } else {
                                    "Transcribed on your Hermes server"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkMuted,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        TintaSegmentedControl(
                            options = listOf(
                                Triple(SttEngineMode.SERVER_HERMES, "Server", "stt_mode_server"),
                                Triple(SttEngineMode.ON_DEVICE_PARAKEET, "Phone", "stt_mode_phone"),
                            ),
                            selected = settings.sttEngineMode,
                            onSelect = { mode ->
                                MintHaptics.segmentTick(view)
                                onSetSttEngineMode(mode)
                            },
                            modifier = Modifier.width(152.dp),
                        )
                    }

                    AnimatedVisibility(
                        visible = settings.sttEngineMode == SttEngineMode.ON_DEVICE_PARAKEET ||
                            parakeetModelState !is ParakeetModelState.NotDownloaded,
                        enter = expandVertically(tween(200)) + fadeIn(tween(160)),
                        exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(MintShapes.sm))
                                .background(colors.surfaceElevated)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val subtitle = when (parakeetModelState) {
                                ParakeetModelState.NotDownloaded ->
                                    "Spanish & English · ~${ParakeetOnDeviceStt.ESTIMATED_TOTAL_MB} MB offline download"
                                is ParakeetModelState.Downloading -> {
                                    val pct = (parakeetModelState.progress * 100).toInt().coerceIn(0, 100)
                                    "Downloading… $pct% (${parakeetModelState.downloadedMb} / ${parakeetModelState.totalMb} MB)"
                                }
                                ParakeetModelState.Ready ->
                                    "Model ready · Private offline transcription"
                                is ParakeetModelState.Error ->
                                    parakeetModelState.message
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "Parakeet v3",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.ink,
                                    )
                                    if (parakeetModelState is ParakeetModelState.Downloading) {
                                        val pct = (parakeetModelState.progress * 100).toInt().coerceIn(0, 100)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = "Downloading…",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.inkMuted,
                                            )
                                            RollingCounterText(
                                                text = "$pct%",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = colors.ink,
                                            )
                                            Text(
                                                text = "(${parakeetModelState.downloadedMb} / ${parakeetModelState.totalMb} MB)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.inkMuted,
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (parakeetModelState is ParakeetModelState.Error) colors.amber else colors.inkMuted,
                                        )
                                    }
                                }

                                when (parakeetModelState) {
                                    ParakeetModelState.NotDownloaded,
                                    is ParakeetModelState.Error,
                                    -> {
                                        Button(
                                            onClick = {
                                                MintHaptics.tap(view)
                                                onDownloadParakeetModel()
                                            },
                                            shape = CircleShape,
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                            modifier = Modifier
                                                .height(34.dp)
                                                .testTag("parakeet_download_button"),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = colors.primary,
                                                contentColor = colors.onPrimary,
                                            ),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Download,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = if (parakeetModelState is ParakeetModelState.Error) "Retry" else "Download",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            )
                                        }
                                    }

                                    is ParakeetModelState.Downloading -> {
                                        Box(
                                            modifier = Modifier
                                                .height(32.dp)
                                                .clip(CircleShape)
                                                .background(colors.surface3)
                                                .clickable {
                                                    MintHaptics.reject(view)
                                                    onCancelParakeetDownload()
                                                }
                                                .padding(horizontal = 12.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "Cancel",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.ink,
                                            )
                                        }
                                    }

                                    ParakeetModelState.Ready -> {
                                        Box(
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 38.dp)
                                                .clip(CircleShape)
                                                .background(colors.surface3)
                                                .clickable {
                                                    MintHaptics.tap(view)
                                                    showConfirmDeleteParakeet = true
                                                }
                                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                                .testTag("parakeet_delete_button"),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = null,
                                                    tint = colors.inkSecondary,
                                                    modifier = Modifier.size(15.dp),
                                                )
                                                Text(
                                                    text = "Remove",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.inkSecondary,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (parakeetModelState is ParakeetModelState.Downloading) {
                                LinearProgressIndicator(
                                    progress = { parakeetModelState.progress.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(CircleShape),
                                    color = colors.primary,
                                    trackColor = colors.surface3,
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 0.75.dp,
                    color = colors.hairline,
                )

                // Phone capabilities (normal collapsible dropdown with switches)
                val enabledCount = settings.enabledCapabilities.size
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                MintHaptics.tap(view)
                                capabilitiesExpanded = !capabilitiesExpanded
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("settings_phone_capabilities_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Phone capabilities",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.ink,
                            )
                            Text(
                                text = if (enabledCount == 0) {
                                    "Alarms, timers, reminders, calendar"
                                } else {
                                    "$enabledCount of 4 active"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkMuted,
                            )
                        }
                        val capsChevronAngle by animateFloatAsState(
                            targetValue = if (capabilitiesExpanded) 180f else 0f,
                            animationSpec = tween(200),
                            label = "capsChevronAngle",
                        )
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = if (capabilitiesExpanded) "Collapse phone capabilities" else "Expand phone capabilities",
                            tint = colors.inkMuted,
                            modifier = Modifier
                                .size(20.dp)
                                .rotate(capsChevronAngle),
                        )
                    }

                    AnimatedVisibility(visible = capabilitiesExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                        ) {
                            CapabilitySwitchRow(
                                icon = Icons.Rounded.Alarm,
                                title = "Alarms",
                                subtitle = "Allow agents to set clock alarms",
                                checked = PhoneCapabilityKind.ALARMS in settings.enabledCapabilities,
                                testTag = "cap_alarms_switch",
                                onCheckedChange = { enabled ->
                                    MintHaptics.toggle(view, enabled)
                                    requestCapabilityEnable(PhoneCapabilityKind.ALARMS, enabled)
                                },
                            )
                            HorizontalDivider(thickness = 0.75.dp, color = colors.hairline)
                            CapabilitySwitchRow(
                                icon = Icons.Rounded.Timer,
                                title = "Timers",
                                subtitle = "Allow agents to start countdown timers",
                                checked = PhoneCapabilityKind.TIMERS in settings.enabledCapabilities,
                                testTag = "cap_timers_switch",
                                onCheckedChange = { enabled ->
                                    MintHaptics.toggle(view, enabled)
                                    requestCapabilityEnable(PhoneCapabilityKind.TIMERS, enabled)
                                },
                            )
                            HorizontalDivider(thickness = 0.75.dp, color = colors.hairline)
                            CapabilitySwitchRow(
                                icon = Icons.Rounded.Notifications,
                                title = "Reminders",
                                subtitle = "Schedule local notification reminders",
                                checked = PhoneCapabilityKind.REMINDERS in settings.enabledCapabilities,
                                testTag = "cap_reminders_switch",
                                onCheckedChange = { enabled ->
                                    MintHaptics.toggle(view, enabled)
                                    requestCapabilityEnable(PhoneCapabilityKind.REMINDERS, enabled)
                                },
                            )
                            HorizontalDivider(thickness = 0.75.dp, color = colors.hairline)
                            CapabilitySwitchRow(
                                icon = Icons.Rounded.CalendarToday,
                                title = "Calendar",
                                subtitle = "Read upcoming calendar events when asked",
                                checked = PhoneCapabilityKind.CALENDAR_QUERY in settings.enabledCapabilities,
                                testTag = "cap_calendar_switch",
                                onCheckedChange = { enabled ->
                                    MintHaptics.toggle(view, enabled)
                                    requestCapabilityEnable(PhoneCapabilityKind.CALENDAR_QUERY, enabled)
                                },
                            )
                        }
                    }
                }
            }

            // 3. Workspace modules visibility block (flat borderless tonal block)
            TintaSettingsBlock {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = "Workspace",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Hide modules you don't use to keep Doomie focused",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CapabilitySwitchRow(
                        icon = Icons.Rounded.Groups,
                        title = "Group chats",
                        subtitle = "Show Groups tab and multi-agent rooms",
                        checked = settings.showGroups,
                        testTag = "settings_module_groups",
                        onCheckedChange = { enabled ->
                            MintHaptics.toggle(view, enabled)
                            onSetShowGroups(enabled)
                        },
                    )
                    HorizontalDivider(thickness = 0.75.dp, color = colors.hairline)
                    CapabilitySwitchRow(
                        icon = Icons.Rounded.FolderOpen,
                        title = "Projects",
                        subtitle = "Show Projects tab and workspace sessions",
                        checked = settings.showProjects,
                        testTag = "settings_module_projects",
                        onCheckedChange = { enabled ->
                            MintHaptics.toggle(view, enabled)
                            onSetShowProjects(enabled)
                        },
                    )
                    HorizontalDivider(thickness = 0.75.dp, color = colors.hairline)
                    CapabilitySwitchRow(
                        icon = Icons.Rounded.ViewKanban,
                        title = "Kanban boards",
                        subtitle = if (settings.showProjects) {
                            "Show Board view inside projects"
                        } else {
                            "Requires Projects to be enabled"
                        },
                        checked = settings.showKanban,
                        enabled = settings.showProjects,
                        testTag = "settings_module_kanban",
                        onCheckedChange = { enabled ->
                            MintHaptics.toggle(view, enabled)
                            onSetShowKanban(enabled)
                        },
                    )
                    HorizontalDivider(thickness = 0.75.dp, color = colors.hairline)
                    CapabilitySwitchRow(
                        icon = Icons.Rounded.Schedule,
                        title = "Routines",
                        subtitle = "Show Routines tab and scheduled jobs",
                        checked = settings.showRoutines,
                        testTag = "settings_module_routines",
                        onCheckedChange = { enabled ->
                            MintHaptics.toggle(view, enabled)
                            onSetShowRoutines(enabled)
                        },
                    )
                    HorizontalDivider(thickness = 0.75.dp, color = colors.hairline)
                    CapabilitySwitchRow(
                        icon = Icons.Rounded.Code,
                        title = "Agent technical tags",
                        subtitle = "Show @id, model and skill count in profiles",
                        checked = settings.showAgentTechnicalTags,
                        testTag = "settings_module_agent_tags",
                        onCheckedChange = { enabled ->
                            MintHaptics.toggle(view, enabled)
                            onSetShowAgentTechnicalTags(enabled)
                        },
                    )
                }
            }

            // 4. Compact App version block with B1 Papel & Tinta Doomie icon
            TintaSettingsBlock {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DoomieB1Badge(size = 38.dp)

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Doomie v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.ink,
                        )
                        Text(
                            text = updateStatusMessage ?: "Updates from GitHub Releases",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (availableUpdate != null) {
                        val installInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = MintTouch.chip)
                                .tactilePress(installInteraction, 0.94f)
                                .clip(CircleShape)
                                .background(colors.primary)
                                .clickable(interactionSource = installInteraction, indication = null) {
                                    MintHaptics.tap(view)
                                    onOpenUpdateSheet()
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Install",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.onPrimary,
                            )
                        }
                    } else {
                        val checkInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = MintTouch.chip)
                                .tactilePress(checkInteraction, 0.94f)
                                .clip(CircleShape)
                                .background(colors.surfaceElevated)
                                .clickable(interactionSource = checkInteraction, indication = null) {
                                    MintHaptics.tap(view)
                                    onCheckUpdates()
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("settings_check_updates_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Check",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = colors.ink,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showConfirmDeleteParakeet) {
        AlertDialog(
            onDismissRequest = { showConfirmDeleteParakeet = false },
            containerColor = colors.surfaceElevated,
            titleContentColor = colors.ink,
            textContentColor = colors.inkSecondary,
            title = {
                Text(
                    text = "Remove offline speech model?",
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Text(
                    text = "This removes the ~${ParakeetOnDeviceStt.ESTIMATED_TOTAL_MB} MB Parakeet v3 model from your phone. You can download it again anytime.",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmDeleteParakeet = false
                        MintHaptics.reject(view)
                        onDeleteParakeetModel()
                    },
                ) {
                    Text("Remove", color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDeleteParakeet = false }) {
                    Text("Cancel", color = colors.inkSecondary)
                }
            },
        )
    }

    val deniedLabel = deniedPermissionPrompt
    if (deniedLabel != null) {
        AlertDialog(
            onDismissRequest = { deniedPermissionPrompt = null },
            containerColor = colors.surfaceElevated,
            titleContentColor = colors.ink,
            textContentColor = colors.inkSecondary,
            title = {
                Text(
                    text = "$deniedLabel permission needed",
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Text(
                    text = "Android blocked $deniedLabel access. Open App Settings to enable it for Doomie.",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        deniedPermissionPrompt = null
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null),
                        )
                        runCatching { context.startActivity(intent) }
                    },
                ) {
                    Text("Open Settings", color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { deniedPermissionPrompt = null }) {
                    Text("Not now", color = colors.inkSecondary)
                }
            },
        )
    }
}

@Composable
private fun TintaSettingsBlock(
    content: @Composable () -> Unit,
) {
    val colors = Tinta.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MintShapes.md))
            .background(colors.surface),
    ) {
        content()
    }
}

@Composable
private fun <T> TintaSegmentedControl(
    options: List<Triple<T, String, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Tinta.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(colors.surfaceElevated)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { (value, label, tag) ->
            val isSelected = value == selected
            val bg by animateColorAsState(
                targetValue = if (isSelected) colors.primary else Color.Transparent,
                animationSpec = tween(160),
                label = "seg-bg",
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) colors.onPrimary else colors.inkSecondary,
                animationSpec = tween(160),
                label = "seg-fg",
            )
            val interaction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 36.dp)
                    .tactilePress(interaction, 0.95f)
                    .clip(CircleShape)
                    .background(bg)
                    .clickable(interactionSource = interaction, indication = null) {
                        onSelect(value)
                    }
                    .testTag(tag),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = fg,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun CapabilitySwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = Tinta.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .alpha(if (enabled) 1f else 0.48f)
            .clip(RoundedCornerShape(MintShapes.sm))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.inkMuted,
            modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.ink,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkMuted,
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = tintaSwitchColors(),
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun tintaSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = Tinta.colors.onPrimary,
    checkedTrackColor = Tinta.colors.primary,
    checkedBorderColor = Color.Transparent,
    uncheckedThumbColor = Tinta.colors.inkSecondary,
    uncheckedTrackColor = Tinta.colors.surfaceElevated,
    uncheckedBorderColor = Tinta.colors.hairlineStrong,
)

/**
 * Miniature vector rendering of the B1 · Papel & Tinta Doomie app icon.
 */
@Composable
fun DoomieB1Badge(
    size: Dp = 38.dp,
    modifier: Modifier = Modifier,
) {
    val colors = Tinta.colors
    val paper = Color(0xFFF7F7F5)
    val ink = Color(0xFF09090B)
    val zinc = Color(0xFF3F3F46)
    val badgeShape = RoundedCornerShape(size * 0.27f)
    Canvas(
        modifier = modifier
            .size(size)
            .clip(badgeShape)
            .then(
                if (!colors.isDark) {
                    Modifier.border(0.75.dp, colors.hairlineStrong, badgeShape)
                } else {
                    Modifier
                },
            ),
    ) {
        val w = this.size.width
        val h = this.size.height
        val s = minOf(w, h) / 108f

        // Warm paper background
        drawRect(color = paper, topLeft = Offset.Zero, size = this.size)

        // Zinc ears
        rotate(degrees = -10f, pivot = Offset(31f * s, 58.5f * s)) {
            drawOval(color = zinc, topLeft = Offset(26.1f * s, 50.5f * s), size = Size(9.8f * s, 16f * s))
        }
        rotate(degrees = 10f, pivot = Offset(77f * s, 58.5f * s)) {
            drawOval(color = zinc, topLeft = Offset(72.1f * s, 50.5f * s), size = Size(9.8f * s, 16f * s))
        }

        // Antenna
        drawLine(
            color = zinc,
            start = Offset(54f * s, 40.5f * s),
            end = Offset(54f * s, 31.5f * s),
            strokeWidth = 3.1f * s,
            cap = StrokeCap.Round,
        )
        drawCircle(color = ink, radius = 3.8f * s, center = Offset(54f * s, 28.5f * s))

        // Ink body silhouette
        val body = Path().apply {
            moveTo(54f * s, 39f * s)
            cubicTo(68.8f * s, 39f * s, 76f * s, 46.6f * s, 76f * s, 60f * s)
            cubicTo(76f * s, 72.8f * s, 67.4f * s, 81.4f * s, 54f * s, 81.4f * s)
            cubicTo(40.6f * s, 81.4f * s, 32f * s, 72.8f * s, 32f * s, 60f * s)
            cubicTo(32f * s, 46.6f * s, 39.2f * s, 39f * s, 54f * s, 39f * s)
            close()
        }
        drawPath(body, color = ink)

        // Paper visor
        drawRoundRect(
            color = paper,
            topLeft = Offset(36.2f * s, 49.4f * s),
            size = Size(35.6f * s, 21.6f * s),
            cornerRadius = CornerRadius(10.8f * s, 10.8f * s),
        )

        // Ink pill eyes
        drawRoundRect(
            color = ink,
            topLeft = Offset(44.2f * s, 55f * s),
            size = Size(5.0f * s, 8.0f * s),
            cornerRadius = CornerRadius(2.5f * s, 2.5f * s),
        )
        drawRoundRect(
            color = ink,
            topLeft = Offset(58.8f * s, 55f * s),
            size = Size(5.0f * s, 8.0f * s),
            cornerRadius = CornerRadius(2.5f * s, 2.5f * s),
        )

        // Ink smile
        val smile = Path().apply {
            moveTo(50.6f * s, 65.4f * s)
            quadraticTo(54f * s, 68.4f * s, 57.4f * s, 65.4f * s)
        }
        drawPath(
            path = smile,
            color = ink,
            style = Stroke(width = 2.1f * s, cap = StrokeCap.Round),
        )
    }
}
