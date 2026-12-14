package dev.hermes.android.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewKanban
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import dev.hermes.android.BuildConfig
import dev.hermes.android.R
import dev.hermes.android.audio.ParakeetModelState
import dev.hermes.android.audio.ParakeetOnDeviceStt
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BackgroundSyncMode
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.BusySendBehavior
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.model.NotificationScope
import dev.hermes.android.core.model.PhoneCapabilityKind
import dev.hermes.android.core.model.SttEngineMode
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.core.model.TimeFormatMode
import dev.hermes.android.core.updater.ReleaseInfo
import dev.hermes.android.data.StoredSettings
import dev.hermes.android.notifications.NotificationChannels
import dev.hermes.android.shortcuts.DoomieAppIcon
import dev.hermes.android.shortcuts.DoomieAppIconManager
import dev.hermes.android.ui.chat.BuddyVisorSwatchesRow
import dev.hermes.android.ui.components.AgentAvatar
import dev.hermes.android.ui.components.AgentPickerFieldRow
import dev.hermes.android.ui.components.HorizontalEdgeFadeBox
import dev.hermes.android.ui.components.MidnightMintBuddy
import dev.hermes.android.ui.components.MultiAgentPickerFieldRow
import dev.hermes.android.ui.components.MultiAgentPickerSheet
import dev.hermes.android.ui.components.RollingCounterText
import dev.hermes.android.ui.components.SingleAgentPickerSheet
import dev.hermes.android.ui.components.TintaElasticOverscrollContainer
import dev.hermes.android.ui.components.rememberTintaElasticOverscrollState
import dev.hermes.android.ui.components.tintaMinTouchTarget
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.Tinta
import dev.hermes.android.ui.theme.tactilePress

enum class SettingsSection(val title: String) {
    ROOT("Settings"),
    APPEARANCE("Appearance"),
    NOTIFICATIONS("Notifications & sync"),
    VOICE("Voice & transcription"),
    WORKSPACE("Workspace"),
    CAPABILITIES("Phone capabilities"),
}

@StringRes
private fun SettingsSection.titleRes(): Int = when (this) {
    SettingsSection.ROOT -> R.string.settings_title
    SettingsSection.APPEARANCE -> R.string.settings_appearance
    SettingsSection.NOTIFICATIONS -> R.string.settings_notifications_sync
    SettingsSection.VOICE -> R.string.settings_voice_transcription
    SettingsSection.WORKSPACE -> R.string.settings_workspace
    SettingsSection.CAPABILITIES -> R.string.settings_phone_capabilities
}

@Composable
fun SettingsConnectScreen(
    settings: StoredSettings,
    connectionState: ConnectionState,
    availableUpdate: ReleaseInfo?,
    updateStatusMessage: String?,
    agents: List<AgentProfile> = emptyList(),
    defaultAgentId: String = settings.defaultTalkAgentId,
    initialSection: SettingsSection = SettingsSection.ROOT,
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
    onSetThemeModeWithOrigin: ((ThemeMode, Offset) -> Unit)? = null,
    onSetGlobalBuddyVisorHex: (Long) -> Unit = {},
    onSetShowUsageMetrics: (Boolean) -> Unit = {},
    onSetStreamRepliesLive: (Boolean) -> Unit = {},
    onSetShowSilentAcknowledgements: (Boolean) -> Unit = {},
    onSetHapticFeedbackEnabled: (Boolean) -> Unit = {},
    onSetTimeFormatMode: (TimeFormatMode) -> Unit = {},
    onOpenChangelog: () -> Unit = {},
    onSetBusySendBehavior: (BusySendBehavior) -> Unit = {},
    onSetShowGroups: (Boolean) -> Unit = {},
    onSetShowProjects: (Boolean) -> Unit = {},
    onSetShowKanban: (Boolean) -> Unit = {},
    onSetShowKanbanInAttachMenu: (Boolean) -> Unit = {},
    onSetShowRoutines: (Boolean) -> Unit = {},
    onSetShowAgentTechnicalTags: (Boolean) -> Unit = {},
    onSetUniversalSearchEnabled: (Boolean) -> Unit = {},
    onCheckUpdates: () -> Unit,
    onOpenUpdateSheet: () -> Unit,
    onSelectDefaultTalkAgent: (String, String) -> Unit = { _, _ -> },
    isMeteredNetwork: () -> Boolean = { false },
    onDownloadParakeet: (allowMetered: Boolean) -> Unit = { _ -> onDownloadParakeetModel() },
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val view = LocalView.current
    val colors = Tinta.colors
    var activeSection by rememberSaveable(initialSection) { mutableStateOf(initialSection) }
    var pendingPermissionAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingPermissionLabel by remember { mutableStateOf<String?>(null) }
    var deniedPermissionPrompt by remember { mutableStateOf<String?>(null) }
    var showConfirmDeleteParakeet by rememberSaveable { mutableStateOf(false) }
    var showParakeetMeteredWarning by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = activeSection != SettingsSection.ROOT) {
        activeSection = SettingsSection.ROOT
    }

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
                pendingPermissionLabel = resources.getString(R.string.settings_permission_notifications)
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
                    pendingPermissionLabel = resources.getString(R.string.settings_cap_calendar)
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

    val defaultFallback = stringResource(R.string.settings_notify_default)
    val defaultAgentName = remember(agents, defaultAgentId, settings.defaultTalkAgentName, defaultFallback) {
        agents.firstOrNull { it.id == defaultAgentId }?.displayName
            ?: settings.defaultTalkAgentName.ifBlank { defaultFallback }
    }
    val notifSummary = if (!settings.privateNotificationsEnabled) {
        stringResource(R.string.settings_notify_muted)
    } else {
        val scopeText = when (settings.notificationScope) {
            NotificationScope.ALL -> stringResource(R.string.settings_notify_all_agents)
            NotificationScope.DEFAULT_ONLY -> stringResource(R.string.settings_notify_only_agent, defaultAgentName)
            NotificationScope.CUSTOM -> {
                val count = agents.count { it.id in settings.notifiedAgentIds }
                if (agents.isEmpty()) {
                    stringResource(R.string.settings_notify_selected_count, settings.notifiedAgentIds.size)
                } else {
                    stringResource(R.string.settings_notify_agents_of_total, count, agents.size)
                }
            }
        }
        val syncText = stringResource(
            if (settings.backgroundSyncMode == BackgroundSyncMode.QUIET) {
                R.string.settings_sync_quiet
            } else {
                R.string.settings_sync_live
            },
        )
        "$scopeText · $syncText"
    }
    val sttSummary = if (settings.sttEngineMode == SttEngineMode.ON_DEVICE_PARAKEET) {
        when (parakeetModelState) {
            ParakeetModelState.Ready -> stringResource(R.string.parakeet_offline_label)
            is ParakeetModelState.Downloading -> {
                val pct = (parakeetModelState.progress * 100).toInt().coerceIn(0, 100)
                stringResource(R.string.parakeet_downloading_short, pct)
            }
            else -> stringResource(R.string.search_action_voice_parakeet)
        }
    } else {
        stringResource(R.string.search_action_voice_server)
    }
    val workspaceActiveCount = remember(
        settings.showGroups,
        settings.showProjects,
        settings.showKanban,
        settings.showRoutines,
        settings.showAgentTechnicalTags,
    ) {
        listOf(
            settings.showGroups,
            settings.showProjects,
            settings.showProjects && settings.showKanban,
            settings.showRoutines,
            settings.showAgentTechnicalTags,
        ).count { it }
    }
    val themeLabel = when (settings.themeMode) {
        ThemeMode.SYSTEM -> stringResource(R.string.settings_theme_auto)
        ThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
        ThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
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
                            if (activeSection != SettingsSection.ROOT) {
                                activeSection = SettingsSection.ROOT
                            } else {
                                onBack()
                            }
                        },
                        interactionSource = backInteraction,
                        modifier = Modifier
                            .size(MintTouch.icon)
                            .tactilePress(backInteraction, 0.90f),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = colors.ink,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    Text(
                        text = stringResource(activeSection.titleRes()),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
    ) { innerPadding ->
        AnimatedContent(
            targetState = activeSection,
            transitionSpec = {
                val forward = initialState == SettingsSection.ROOT && targetState != SettingsSection.ROOT
                val offsetSign = if (forward) 1 else -1
                (slideInHorizontally(tween(220)) { width -> offsetSign * (width / 5) } + fadeIn(tween(180))) togetherWith
                    (slideOutHorizontally(tween(180)) { width -> -offsetSign * (width / 6) } + fadeOut(tween(140)))
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            label = "settingsSectionTransition",
        ) { section ->
            val elasticState = rememberTintaElasticOverscrollState(
                allowTop = true,
                allowBottom = true,
                maxTopDisp = 44.dp,
                maxBottomDisp = 44.dp,
            )
            TintaElasticOverscrollContainer(
                state = elasticState,
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (section) {
                        SettingsSection.ROOT -> {
                            // 1. S1 Server header block (consistent 34dp icon tile, zero redundancy)
                            TintaSettingsBlock {
                                val statusLabel = when (connectionState) {
                                    is ConnectionState.Connected -> stringResource(R.string.connect_status_connected)
                                    ConnectionState.Connecting -> stringResource(R.string.connect_status_connecting)
                                    ConnectionState.Disconnected -> stringResource(R.string.connect_status_offline)
                                    is ConnectionState.Error -> stringResource(R.string.connect_status_cant_reach)
                                }
                                val isConnected = connectionState is ConnectionState.Connected
                                val isError = connectionState is ConnectionState.Error
                                val manageInteraction = remember { MutableInteractionSource() }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = MintTouch.row)
                                        .tactilePress(manageInteraction, 0.985f)
                                        .clickable(interactionSource = manageInteraction, indication = null) {
                                            MintHaptics.tap(view)
                                            onOpenConnect()
                                        }
                                        .padding(horizontal = 16.dp, vertical = 13.dp)
                                        .testTag("settings_manage_connection_button"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(colors.surfaceElevated),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Dns,
                                            contentDescription = null,
                                            tint = colors.inkSecondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.settings_server),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.ink,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = when {
                                            isError -> colors.amber
                                            isConnected -> colors.accent
                                            else -> colors.inkMuted
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = stringResource(R.string.settings_manage),
                                        tint = colors.inkDim,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            // 2. Clean S1 Index — Experience (Appearance, Notifications, Voice)
                            TintaSettingsBlock {
                                SettingsIndexRow(
                                    icon = Icons.Rounded.Contrast,
                                    title = stringResource(R.string.settings_appearance),
                                    subtitle = stringResource(R.string.settings_appearance_subtitle),
                                    valuePill = themeLabel,
                                    showChevron = true,
                                    testTag = "settings_row_appearance",
                                    onClick = {
                                        MintHaptics.tap(view)
                                        activeSection = SettingsSection.APPEARANCE
                                    },
                                )
                                SettingsIndexRow(
                                    icon = Icons.Rounded.NotificationsNone,
                                    title = stringResource(R.string.settings_notifications_sync),
                                    subtitle = notifSummary,
                                    testTag = "settings_row_notifications",
                                    onClick = {
                                        MintHaptics.tap(view)
                                        activeSection = SettingsSection.NOTIFICATIONS
                                    },
                                )
                                SettingsIndexRow(
                                    icon = Icons.Rounded.GraphicEq,
                                    title = stringResource(R.string.settings_voice_transcription),
                                    subtitle = sttSummary,
                                    testTag = "settings_row_voice",
                                    onClick = {
                                        MintHaptics.tap(view)
                                        activeSection = SettingsSection.VOICE
                                    },
                                )
                            }

                            // 3. Clean S1 Index — Workspace & Phone
                            TintaSettingsBlock {
                                SettingsIndexRow(
                                    icon = Icons.Rounded.Tune,
                                    title = stringResource(R.string.settings_workspace),
                                    subtitle = stringResource(
                                        R.string.settings_workspace_summary,
                                        workspaceActiveCount,
                                        stringResource(
                                            if (settings.universalSearchEnabled) {
                                                R.string.settings_toggle_on
                                            } else {
                                                R.string.settings_toggle_off
                                            },
                                        ),
                                    ),
                                    testTag = "settings_row_workspace",
                                    onClick = {
                                        MintHaptics.tap(view)
                                        activeSection = SettingsSection.WORKSPACE
                                    },
                                )
                                val enabledCapsCount = settings.enabledCapabilities.size
                                SettingsIndexRow(
                                    icon = Icons.Rounded.PhoneAndroid,
                                    title = stringResource(R.string.settings_phone_capabilities),
                                    subtitle = if (enabledCapsCount == 0) {
                                        stringResource(R.string.settings_phone_capabilities_desc)
                                    } else {
                                        stringResource(R.string.settings_phone_capabilities_summary, enabledCapsCount)
                                    },
                                    testTag = "settings_row_capabilities",
                                    onClick = {
                                        MintHaptics.tap(view)
                                        activeSection = SettingsSection.CAPABILITIES
                                    },
                                )
                            }

                            // 4. Compact App version block (tap Doomie row for full-screen Changelog; Check stays dedicated)
                            TintaSettingsBlock {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    val changelogInteraction = remember { MutableInteractionSource() }
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .tactilePress(changelogInteraction, 0.98f)
                                            .clip(RoundedCornerShape(MintShapes.sm))
                                            .clickable(
                                                interactionSource = changelogInteraction,
                                                indication = null,
                                                onClickLabel = stringResource(R.string.settings_open_changelog_a11y),
                                            ) {
                                                MintHaptics.tap(view)
                                                onOpenChangelog()
                                            }
                                            .padding(vertical = 2.dp)
                                            .testTag("settings_open_changelog"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        DoomieB1Badge(size = 34.dp)

                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.settings_version_format, BuildConfig.VERSION_NAME),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.ink,
                                            )
                                            Text(
                                                text = updateStatusMessage ?: if (availableUpdate != null) {
                                                    stringResource(R.string.settings_update_available, availableUpdate.versionTag)
                                                } else {
                                                    stringResource(R.string.settings_up_to_date)
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (availableUpdate != null) colors.accent else colors.inkMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }

                                    if (availableUpdate != null) {
                                        val installInteraction = remember { MutableInteractionSource() }
                                        Box(
                                            modifier = Modifier
                                                .tintaMinTouchTarget()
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
                                                text = stringResource(R.string.action_install),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = colors.onPrimary,
                                            )
                                        }
                                    } else {
                                        val checkInteraction = remember { MutableInteractionSource() }
                                        Box(
                                            modifier = Modifier
                                                .tintaMinTouchTarget()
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
                                                text = stringResource(R.string.action_check),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                                color = colors.ink,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        SettingsSection.APPEARANCE -> {
                            AppearanceSubpageContent(
                                settings = settings,
                                previewAccentHex = agents.firstOrNull { it.id == defaultAgentId }?.accentHex
                                    ?: agents.firstOrNull()?.accentHex
                                    ?: 0xFF60A5FAL,
                                previewShape = agents.firstOrNull { it.id == defaultAgentId }?.buddyShape
                                    ?: agents.firstOrNull()?.buddyShape
                                    ?: dev.hermes.android.core.model.BuddyShape.CLASSIC,
                                onSelectThemeMode = { mode, origin ->
                                    if (onSetThemeModeWithOrigin != null) {
                                        onSetThemeModeWithOrigin(mode, origin)
                                    } else {
                                        onSetThemeMode(mode)
                                    }
                                },
                                onSelectGlobalVisor = onSetGlobalBuddyVisorHex,
                                onSetShowUsageMetrics = onSetShowUsageMetrics,
                                onSetStreamRepliesLive = onSetStreamRepliesLive,
                                onSetShowSilentAcknowledgements = onSetShowSilentAcknowledgements,
                                onSetHapticFeedbackEnabled = onSetHapticFeedbackEnabled,
                                onSetTimeFormatMode = onSetTimeFormatMode,
                            )
                        }

                        SettingsSection.NOTIFICATIONS -> {
                            NotificationsSubpageContent(
                                settings = settings,
                                agents = agents,
                                defaultAgentId = defaultAgentId,
                                notifSummary = notifSummary,
                                hasUnifiedPushDistributor = hasUnifiedPushDistributor,
                                onTogglePrivateNotifications = { enabled ->
                                    MintHaptics.toggle(view, enabled)
                                    if (enabled) {
                                        requestNotificationPermissionIfNeeded {
                                            onTogglePrivateNotifications(true)
                                        }
                                    } else {
                                        onTogglePrivateNotifications(false)
                                    }
                                },
                                onSetNotificationScope = onSetNotificationScope,
                                onToggleAgentNotification = onToggleAgentNotification,
                                onSetBackgroundSyncMode = onSetBackgroundSyncMode,
                                onSavePushRelayAndEnable = onSavePushRelayAndEnable,
                            )
                        }

                        SettingsSection.VOICE -> {
                            VoiceSubpageContent(
                                settings = settings,
                                agents = agents,
                                defaultAgentId = defaultAgentId,
                                parakeetModelState = parakeetModelState,
                                onSelectDefaultTalkAgent = onSelectDefaultTalkAgent,
                                onSetSttEngineMode = onSetSttEngineMode,
                                onDownloadParakeetClick = {
                                    if (isMeteredNetwork()) {
                                        showParakeetMeteredWarning = true
                                    } else {
                                        onDownloadParakeet(false)
                                    }
                                },
                                onCancelParakeetDownload = onCancelParakeetDownload,
                                onRequestDeleteParakeet = { showConfirmDeleteParakeet = true },
                            )
                        }

                        SettingsSection.WORKSPACE -> {
                            WorkspaceSubpageContent(
                                settings = settings,
                                onSetBusySendBehavior = onSetBusySendBehavior,
                                onSetShowGroups = onSetShowGroups,
                                onSetShowProjects = onSetShowProjects,
                                onSetShowKanban = onSetShowKanban,
                                onSetShowKanbanInAttachMenu = onSetShowKanbanInAttachMenu,
                                onSetShowRoutines = onSetShowRoutines,
                                onSetShowAgentTechnicalTags = onSetShowAgentTechnicalTags,
                                onSetUniversalSearchEnabled = onSetUniversalSearchEnabled,
                            )
                        }

                        SettingsSection.CAPABILITIES -> {
                            CapabilitiesSubpageContent(
                                settings = settings,
                                onToggleCapability = { kind, enabled ->
                                    MintHaptics.toggle(view, enabled)
                                    requestCapabilityEnable(kind, enabled)
                                },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }

    if (showParakeetMeteredWarning) {
        AlertDialog(
            onDismissRequest = { showParakeetMeteredWarning = false },
            containerColor = colors.surfaceElevated,
            titleContentColor = colors.ink,
            textContentColor = colors.inkSecondary,
            title = {
                Text(
                    text = stringResource(R.string.parakeet_mobile_data_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.parakeet_mobile_data_body),
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showParakeetMeteredWarning = false
                        MintHaptics.tap(view)
                        onDownloadParakeet(true)
                    },
                    modifier = Modifier.testTag("parakeet_confirm_cellular_button"),
                ) {
                    Text(stringResource(R.string.parakeet_download_over_cellular), color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showParakeetMeteredWarning = false },
                    modifier = Modifier.testTag("parakeet_cancel_cellular_button"),
                ) {
                    Text(stringResource(R.string.parakeet_use_wifi_only), color = colors.inkSecondary)
                }
            },
        )
    }

    if (showConfirmDeleteParakeet) {
        AlertDialog(
            onDismissRequest = { showConfirmDeleteParakeet = false },
            containerColor = colors.surfaceElevated,
            titleContentColor = colors.ink,
            textContentColor = colors.inkSecondary,
            title = {
                Text(
                    text = stringResource(R.string.parakeet_remove_confirm_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.parakeet_remove_confirm_body, ParakeetOnDeviceStt.ESTIMATED_TOTAL_MB),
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
                    Text(stringResource(R.string.action_remove), color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDeleteParakeet = false }) {
                    Text(stringResource(R.string.action_cancel), color = colors.inkSecondary)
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
                    text = stringResource(R.string.settings_permission_needed, deniedLabel),
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_permission_blocked_body, deniedLabel),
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
                    Text(stringResource(R.string.action_open_settings), color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { deniedPermissionPrompt = null }) {
                    Text(stringResource(R.string.action_not_now), color = colors.inkSecondary)
                }
            },
        )
    }
}

@Composable
private fun SettingsIndexRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    valuePill: String? = null,
    showChevron: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = Tinta.colors
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .tactilePress(interaction, 0.985f)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.inkSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!valuePill.isNullOrBlank()) {
            Text(
                text = valuePill,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = colors.ink,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.surfaceElevated)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.inkMuted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun AppearanceSubpageContent(
    settings: StoredSettings,
    previewAccentHex: Long,
    previewShape: dev.hermes.android.core.model.BuddyShape,
    onSelectThemeMode: (ThemeMode, Offset) -> Unit,
    onSelectGlobalVisor: (Long) -> Unit,
    onSetShowUsageMetrics: (Boolean) -> Unit,
    onSetStreamRepliesLive: (Boolean) -> Unit,
    onSetShowSilentAcknowledgements: (Boolean) -> Unit,
    onSetHapticFeedbackEnabled: (Boolean) -> Unit = {},
    onSetTimeFormatMode: (TimeFormatMode) -> Unit = {},
) {
    val view = LocalView.current
    val colors = Tinta.colors
    var visorFeedbackLabel by remember { mutableStateOf<String?>(null) }
    var visorBounceTick by remember { mutableStateOf(0) }

    LaunchedEffect(visorBounceTick) {
        if (visorBounceTick > 0) {
            kotlinx.coroutines.delay(1500L)
            visorFeedbackLabel = null
        }
    }

    val visorLabels = listOf(
        0xFF09090BL to stringResource(R.string.visor_obsidian),
        0xFFFFFFFFL to stringResource(R.string.visor_paper),
        0xFF1E293BL to stringResource(R.string.visor_slate),
        0xFF172554L to stringResource(R.string.visor_midnight),
        0xFF271C19L to stringResource(R.string.visor_espresso),
        0xFFF4EFE6L to stringResource(R.string.visor_cream),
    )
    val visorNameByRgb = remember(visorLabels) {
        visorLabels.associate { (hex, name) -> (hex and 0xFFFFFFL) to name }
    }

    // 1. Theme selector with exact button-origin Circular Reveal coordinates
    TintaSettingsBlock {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.settings_theme_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ink,
                )
                Text(
                    text = stringResource(R.string.settings_theme_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkMuted,
                )
            }

            val themeOptions = listOf(
                Triple(ThemeMode.SYSTEM, stringResource(R.string.settings_theme_auto), Icons.Rounded.Contrast),
                Triple(ThemeMode.DARK, stringResource(R.string.settings_theme_dark), Icons.Rounded.DarkMode),
                Triple(ThemeMode.LIGHT, stringResource(R.string.settings_theme_light), Icons.Rounded.LightMode),
            )
            val selectedThemeIdx = themeOptions.indexOfFirst { it.first == settings.themeMode }.coerceAtLeast(0)
            val animatedThemeIdx by animateFloatAsState(
                targetValue = selectedThemeIdx.toFloat(),
                animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
                label = "theme-slider-idx",
            )
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(colors.surfaceElevated)
                    .padding(3.dp),
            ) {
                val slotWidth = maxWidth / themeOptions.size.coerceAtLeast(1)
                Box(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    Box(
                        modifier = Modifier
                            .offset(x = slotWidth * animatedThemeIdx)
                            .width(slotWidth)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(colors.primary),
                    )
                    Row(modifier = Modifier.fillMaxWidth()) {
                        themeOptions.forEach { (mode, label, icon) ->
                            val selected = settings.themeMode == mode
                            val interaction = remember { MutableInteractionSource() }
                            var buttonCenter by remember { mutableStateOf(Offset.Zero) }
                            val fgColor by animateColorAsState(
                                targetValue = if (selected) colors.onPrimary else colors.ink,
                                animationSpec = tween(180),
                                label = "themeBtnFg",
                            )
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = MintTouch.chip)
                                    .onGloballyPositioned { coords ->
                                        val pos = coords.positionInRoot()
                                        buttonCenter = Offset(
                                            x = pos.x + coords.size.width / 2f,
                                            y = pos.y + coords.size.height / 2f,
                                        )
                                    }
                                    .tactilePress(interaction, 0.96f)
                                    .clip(CircleShape)
                                    .clickable(interactionSource = interaction, indication = null) {
                                        MintHaptics.segmentTick(view)
                                        onSelectThemeMode(mode, buttonCenter)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                                    .testTag("settings_theme_${mode.name.lowercase()}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = fgColor,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = fgColor,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 1b. Time format selector (smooth physics-driven sliding pill: 12-hour vs 24-hour)
    TintaSettingsBlock {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_time_format_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ink,
                )
                AnimatedContent(
                    targetState = settings.timeFormatMode,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                    },
                    label = "time-format-desc",
                ) { mode ->
                    Text(
                        text = stringResource(
                            if (mode == TimeFormatMode.TWELVE_HOUR) {
                                R.string.settings_time_format_12h_desc
                            } else {
                                R.string.settings_time_format_24h_desc
                            },
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted,
                    )
                }
            }
            TintaSegmentedControl(
                options = listOf(
                    Triple(TimeFormatMode.TWELVE_HOUR, stringResource(R.string.settings_time_format_12h), "settings_time_format_12h"),
                    Triple(TimeFormatMode.TWENTY_FOUR_HOUR, stringResource(R.string.settings_time_format_24h), "settings_time_format_24h"),
                ),
                selected = settings.timeFormatMode,
                onSelect = { mode ->
                    MintHaptics.segmentTick(view)
                    onSetTimeFormatMode(mode)
                },
            )
        }
    }

    // 2. Global Buddy Visor Color with live animated preview + instant feedback
    TintaSettingsBlock {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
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
                        text = stringResource(R.string.settings_visor_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.ink,
                    )
                    Text(
                        text = stringResource(R.string.settings_visor_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted,
                    )
                }
                val activeVisorName = visorNameByRgb[settings.globalBuddyVisorHex and 0xFFFFFFL]
                    ?: stringResource(R.string.visor_obsidian)
                Text(
                    text = activeVisorName,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = colors.ink,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.surfaceElevated)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("settings_active_visor_pill"),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(MintShapes.md))
                    .background(colors.surfaceElevated)
                    .padding(vertical = 18.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MidnightMintBuddy(
                    mood = if (visorFeedbackLabel != null) BuddyMood.HAPPY else BuddyMood.IDLE,
                    size = 80.dp,
                    accentColor = Color(previewAccentHex),
                    visorColor = Color(settings.globalBuddyVisorHex),
                    shape = previewShape,
                    animationSeed = "appearance-visor-preview",
                    showDisc = false,
                    interactiveBoop = true,
                    boopTriggerTick = visorBounceTick,
                    modifier = Modifier.testTag("appearance_visor_preview_buddy"),
                )
                AnimatedVisibility(
                    visible = visorFeedbackLabel != null,
                    enter = fadeIn(tween(150)),
                    exit = fadeOut(tween(220)),
                ) {
                    Text(
                        text = visorFeedbackLabel.orEmpty(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = colors.accent,
                        modifier = Modifier.testTag("settings_visor_feedback"),
                    )
                }
            }

            val updatedTemplate = stringResource(R.string.settings_visor_updated, "%s")
            BuddyVisorSwatchesRow(
                selectedVisor = settings.globalBuddyVisorHex,
                onSelectVisor = { visorHex ->
                    MintHaptics.confirm(view)
                    onSelectGlobalVisor(visorHex)
                    val pickedName = visorNameByRgb[visorHex and 0xFFFFFFL] ?: ""
                    if (pickedName.isNotBlank()) {
                        visorFeedbackLabel = updatedTemplate.replace("%s", pickedName)
                        visorBounceTick++
                    }
                },
            )
        }
    }

    // 3. Selectable App Icon (6 curated Doomie Buddy colorways)
    val context = LocalContext.current
    var activeAppIcon by remember { mutableStateOf(DoomieAppIconManager.currentIcon(context)) }
    var iconFeedbackLabel by remember { mutableStateOf<String?>(null) }
    var iconChangeTick by remember { mutableStateOf(0) }
    LaunchedEffect(iconChangeTick) {
        if (iconChangeTick > 0) {
            kotlinx.coroutines.delay(2200L)
            iconFeedbackLabel = null
        }
    }
    TintaSettingsBlock {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_app_icon_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.ink,
                    )
                    Text(
                        text = stringResource(R.string.settings_app_icon_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted,
                    )
                }
                Text(
                    text = stringResource(activeAppIcon.labelRes),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = colors.ink,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.surfaceElevated)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("settings_active_app_icon_pill"),
                )
            }

            val iconUpdatedTemplate = stringResource(R.string.settings_app_icon_updated, "%s")
            val appIconListState = rememberLazyListState()
            HorizontalEdgeFadeBox(
                showStartFade = appIconListState.canScrollBackward,
                showEndFade = appIconListState.canScrollForward,
                color = colors.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                LazyRow(
                    state = appIconListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_app_icon_row"),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(DoomieAppIcon.entries, key = { it.name }) { option ->
                        val selected = activeAppIcon == option
                        val optionLabel = stringResource(option.labelRes)
                        val tileInteraction = remember { MutableInteractionSource() }
                        val cushionColor by animateColorAsState(
                            targetValue = if (selected) {
                                colors.accent.copy(alpha = if (colors.isDark) 0.20f else 0.14f)
                            } else {
                                colors.surfaceElevated
                            },
                            animationSpec = tween(180),
                            label = "appIconCushion",
                        )
                        Column(
                            modifier = Modifier
                                .tactilePress(tileInteraction, 0.94f)
                                .clip(RoundedCornerShape(MintShapes.md))
                                .clickable(interactionSource = tileInteraction, indication = null) {
                                    if (activeAppIcon != option) {
                                        MintHaptics.confirm(view)
                                        if (DoomieAppIconManager.applyIcon(context, option)) {
                                            activeAppIcon = option
                                            iconFeedbackLabel = iconUpdatedTemplate.replace("%s", optionLabel)
                                            iconChangeTick++
                                        }
                                    } else {
                                        MintHaptics.tap(view)
                                    }
                                }
                                .padding(horizontal = 2.dp, vertical = 4.dp)
                                .testTag("settings_app_icon_${option.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(19.dp))
                                    .background(cushionColor)
                                    .padding(5.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(15.dp))
                                        .background(Color(option.bgHex)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    androidx.compose.runtime.CompositionLocalProvider(
                                        dev.hermes.android.ui.components.LocalGlobalBuddyVisorColor provides null,
                                    ) {
                                        MidnightMintBuddy(
                                            mood = BuddyMood.IDLE,
                                            size = 38.dp,
                                            accentColor = Color(option.bodyHex),
                                            visorColor = Color(option.visorHex),
                                            shape = BuddyShape.CLASSIC,
                                            animationSeed = "icon-${option.name}",
                                            showDisc = false,
                                        )
                                    }
                                }
                            }
                            Text(
                                text = optionLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = if (selected) colors.ink else colors.inkMuted,
                                maxLines = 1,
                            )
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) colors.accent else Color.Transparent),
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = iconFeedbackLabel != null,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(220)),
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
                Text(
                    text = iconFeedbackLabel.orEmpty(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = colors.accent,
                    modifier = Modifier.testTag("settings_app_icon_feedback"),
                )
            }
        }
    }

    // 4. Chat reading preferences: Live streaming & token/cost footer (both off by default)
    TintaSettingsBlock {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            CapabilitySwitchRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.settings_haptics_title),
                subtitle = stringResource(R.string.settings_haptics_desc),
                checked = settings.hapticFeedbackEnabled,
                testTag = "settings_haptics_switch",
                onCheckedChange = { enabled ->
                    MintHaptics.isEnabled = enabled
                    if (enabled) MintHaptics.toggle(view, true)
                    onSetHapticFeedbackEnabled(enabled)
                },
            )
            CapabilitySwitchRow(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.settings_stream_replies_title),
                subtitle = stringResource(R.string.settings_stream_replies_desc),
                checked = settings.streamRepliesLive,
                testTag = "settings_stream_replies_switch",
                onCheckedChange = { enabled ->
                    MintHaptics.toggle(view, enabled)
                    onSetStreamRepliesLive(enabled)
                },
            )
            CapabilitySwitchRow(
                icon = Icons.Rounded.Visibility,
                title = stringResource(R.string.settings_usage_metrics_title),
                subtitle = stringResource(R.string.settings_usage_metrics_desc),
                checked = settings.showUsageMetrics,
                testTag = "settings_usage_metrics_switch",
                onCheckedChange = { enabled ->
                    MintHaptics.toggle(view, enabled)
                    onSetShowUsageMetrics(enabled)
                },
            )
            CapabilitySwitchRow(
                icon = Icons.Rounded.NotificationsOff,
                title = stringResource(R.string.settings_silent_replies_title),
                subtitle = stringResource(R.string.settings_silent_replies_desc),
                checked = settings.showSilentAcknowledgements,
                testTag = "settings_silent_replies_switch",
                onCheckedChange = { enabled ->
                    MintHaptics.toggle(view, enabled)
                    onSetShowSilentAcknowledgements(enabled)
                },
            )
        }
    }
}

@Composable
private fun NotificationsSubpageContent(
    settings: StoredSettings,
    agents: List<AgentProfile>,
    defaultAgentId: String,
    notifSummary: String,
    hasUnifiedPushDistributor: Boolean,
    onTogglePrivateNotifications: (Boolean) -> Unit,
    onSetNotificationScope: (NotificationScope) -> Unit,
    onToggleAgentNotification: (String) -> Unit,
    onSetBackgroundSyncMode: (BackgroundSyncMode) -> Unit,
    onSavePushRelayAndEnable: (String) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = Tinta.colors
    var relayUrlInput by rememberSaveable(settings.pushRelayUrl) {
        mutableStateOf(settings.pushRelayUrl)
    }

    TintaSettingsBlock {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .tintaMinTouchTarget()
                    .clip(RoundedCornerShape(MintShapes.sm))
                    .clickable { onTogglePrivateNotifications(!settings.privateNotificationsEnabled) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.connect_private_notifications),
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
                    onCheckedChange = onTogglePrivateNotifications,
                    colors = tintaSwitchColors(),
                    modifier = Modifier.testTag("settings_private_notifications_switch"),
                )
            }
        }
    }

    AnimatedVisibility(visible = settings.privateNotificationsEnabled) {
        var showNotifAgentsPicker by rememberSaveable { mutableStateOf(false) }
        val enabledAgents = remember(agents, settings.notifiedAgentIds) {
            agents.filter { it.id in settings.notifiedAgentIds }
        }
        val customSummary = when {
            enabledAgents.isEmpty() -> stringResource(R.string.settings_no_agents_selected)
            enabledAgents.size <= 2 -> enabledAgents.joinToString(", ") { it.displayName }
            else -> stringResource(
                R.string.settings_agents_summary_overflow,
                enabledAgents.take(2).joinToString(", ") { it.displayName },
                enabledAgents.size - 2,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TintaSettingsBlock {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_notify_me_for),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.ink,
                    )
                    TintaSegmentedControl(
                        options = listOf(
                            Triple(NotificationScope.ALL, stringResource(R.string.settings_notify_all), "notif_scope_all"),
                            Triple(NotificationScope.DEFAULT_ONLY, stringResource(R.string.settings_notify_default), "notif_scope_default"),
                            Triple(NotificationScope.CUSTOM, stringResource(R.string.settings_notify_custom), "notif_scope_custom"),
                        ),
                        selected = settings.notificationScope,
                        onSelect = { scope ->
                            MintHaptics.segmentTick(view)
                            if (scope == NotificationScope.CUSTOM && settings.notificationScope != NotificationScope.CUSTOM) {
                                showNotifAgentsPicker = true
                            } else if (scope != NotificationScope.CUSTOM) {
                                showNotifAgentsPicker = false
                            }
                            onSetNotificationScope(scope)
                        },
                    )

                    AnimatedVisibility(
                        visible = settings.notificationScope == NotificationScope.CUSTOM && agents.isNotEmpty(),
                    ) {
                        MultiAgentPickerFieldRow(
                            label = stringResource(R.string.settings_selected_agents),
                            selectedAgents = enabledAgents,
                            summaryLabel = stringResource(R.string.settings_agents_fraction, enabledAgents.size, agents.size),
                            subtitle = customSummary,
                            testTag = "notif_custom_agent_dropdown",
                            onClick = { showNotifAgentsPicker = true },
                            containerColor = Color.Transparent,
                            horizontalPadding = 0.dp,
                        )
                    }
                }
            }

            if (showNotifAgentsPicker && agents.isNotEmpty()) {
                MultiAgentPickerSheet(
                    title = stringResource(R.string.settings_selected_agents),
                    agents = agents,
                    selectedAgentIds = settings.notifiedAgentIds,
                    minSelection = 0,
                    onToggleAgent = onToggleAgentNotification,
                    onDismiss = { showNotifAgentsPicker = false },
                )
            }

            TintaSettingsBlock {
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
                                text = stringResource(R.string.settings_background_sync),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.ink,
                            )
                            Text(
                                text = stringResource(
                                    if (settings.backgroundSyncMode == BackgroundSyncMode.QUIET) {
                                        R.string.settings_sync_quiet_desc
                                    } else {
                                        R.string.settings_sync_live_desc
                                    },
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkMuted,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        TintaSegmentedControl(
                            options = listOf(
                                Triple(BackgroundSyncMode.QUIET, stringResource(R.string.settings_sync_quiet), "bg_sync_quiet"),
                                Triple(BackgroundSyncMode.LIVE, stringResource(R.string.settings_sync_live), "bg_sync_live"),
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
                                .tintaMinTouchTarget()
                                .clip(RoundedCornerShape(MintShapes.sm))
                                .background(colors.surfaceElevated)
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
                                text = stringResource(R.string.settings_hide_bg_channel),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = colors.ink,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = colors.inkDim,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }

            // UnifiedPush / Push Relay configuration
            TintaSettingsBlock {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .testTag("settings_unified_push_block"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.settings_push_relay_url),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.ink,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = when {
                                settings.pushEnabled && settings.pushEndpoint.isNotBlank() ->
                                    stringResource(R.string.settings_enabled)
                                hasUnifiedPushDistributor -> stringResource(R.string.settings_push_mode_unifiedpush)
                                else -> stringResource(R.string.settings_push_mode_direct)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (settings.pushEnabled || hasUnifiedPushDistributor) colors.accent else colors.inkMuted,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.surfaceElevated)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    if (settings.pushEndpoint.isNotBlank()) {
                        Text(
                            text = settings.pushEndpoint,
                            style = HermesMonoStyle.copy(fontSize = 11.5.sp),
                            color = colors.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("settings_push_endpoint_text"),
                        )
                    }
                    OutlinedTextField(
                        value = relayUrlInput,
                        onValueChange = { relayUrlInput = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.settings_push_relay_hint),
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
                            onDone = {
                                if (relayUrlInput.isNotBlank()) {
                                    onSavePushRelayAndEnable(relayUrlInput.trim())
                                }
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_push_relay_input"),
                        shape = RoundedCornerShape(MintShapes.md),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.surfaceElevated,
                            unfocusedContainerColor = colors.surfaceElevated,
                            focusedBorderColor = colors.hairlineStrong,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = colors.ink,
                            unfocusedTextColor = colors.ink,
                            cursorColor = colors.primary,
                        ),
                    )
                    Button(
                        onClick = {
                            MintHaptics.tap(view)
                            onSavePushRelayAndEnable(relayUrlInput.trim())
                        },
                        enabled = relayUrlInput.isNotBlank(),
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .tintaMinTouchTarget()
                            .height(MintTouch.std)
                            .testTag("settings_push_relay_save_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_push_relay_save),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceSubpageContent(
    settings: StoredSettings,
    agents: List<AgentProfile>,
    defaultAgentId: String,
    parakeetModelState: ParakeetModelState,
    onSelectDefaultTalkAgent: (String, String) -> Unit,
    onSetSttEngineMode: (SttEngineMode) -> Unit,
    onDownloadParakeetClick: () -> Unit,
    onCancelParakeetDownload: () -> Unit,
    onRequestDeleteParakeet: () -> Unit,
) {
    val view = LocalView.current
    val colors = Tinta.colors

    if (agents.isNotEmpty()) {
        var showTalkAgentPicker by rememberSaveable { mutableStateOf(false) }
        val selectedTalkAgent = remember(agents, defaultAgentId) {
            agents.firstOrNull { it.id == defaultAgentId } ?: agents.firstOrNull()
        }
        AgentPickerFieldRow(
            label = stringResource(R.string.settings_default_talk_agent),
            subtitle = stringResource(R.string.settings_default_talk_agent_desc),
            selectedAgent = selectedTalkAgent,
            fallbackLabel = selectedTalkAgent?.displayName ?: "",
            testTag = "settings_default_talk_agent_block",
            onClick = { showTalkAgentPicker = true },
        )
        if (showTalkAgentPicker) {
            SingleAgentPickerSheet(
                title = stringResource(R.string.settings_default_talk_agent),
                agents = agents,
                selectedAgentId = selectedTalkAgent?.id.orEmpty(),
                onSelect = { agent ->
                    onSelectDefaultTalkAgent(agent.id, agent.displayName)
                },
                onDismiss = { showTalkAgentPicker = false },
            )
        }
    }

    TintaSettingsBlock {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.settings_speech_to_text),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ink,
                )
                Text(
                    text = if (settings.sttEngineMode == SttEngineMode.ON_DEVICE_PARAKEET) {
                        stringResource(R.string.settings_stt_phone_desc)
                    } else {
                        stringResource(R.string.settings_stt_server_desc)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted,
                )
            }
            TintaSegmentedControl(
                options = listOf(
                    Triple(SttEngineMode.SERVER_HERMES, stringResource(R.string.settings_stt_server), "stt_mode_server"),
                    Triple(SttEngineMode.ON_DEVICE_PARAKEET, stringResource(R.string.settings_stt_phone), "stt_mode_phone"),
                ),
                selected = settings.sttEngineMode,
                onSelect = { mode ->
                    MintHaptics.segmentTick(view)
                    onSetSttEngineMode(mode)
                },
            )
        }
    }

    AnimatedVisibility(
        visible = settings.sttEngineMode == SttEngineMode.ON_DEVICE_PARAKEET ||
            parakeetModelState !is ParakeetModelState.NotDownloaded,
        enter = expandVertically(tween(200)) + fadeIn(tween(160)),
        exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
    ) {
        TintaSettingsBlock {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val subtitle = when (parakeetModelState) {
                    ParakeetModelState.NotDownloaded ->
                        stringResource(R.string.parakeet_download_prompt, ParakeetOnDeviceStt.ESTIMATED_TOTAL_MB)
                    is ParakeetModelState.Downloading -> {
                        val pct = (parakeetModelState.progress * 100).toInt().coerceIn(0, 100)
                        stringResource(
                            R.string.parakeet_downloading_progress,
                            pct,
                            parakeetModelState.downloadedMb,
                            parakeetModelState.totalMb,
                        )
                    }
                    ParakeetModelState.Ready ->
                        stringResource(R.string.parakeet_model_ready)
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
                            text = stringResource(R.string.parakeet_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.ink,
                        )
                        if (parakeetModelState is ParakeetModelState.Downloading) {
                            val pct = (parakeetModelState.progress * 100).toInt().coerceIn(0, 100)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.parakeet_downloading_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.inkMuted,
                                )
                                RollingCounterText(
                                    text = "$pct%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.ink,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.parakeet_downloading_mb,
                                        parakeetModelState.downloadedMb,
                                        parakeetModelState.totalMb,
                                    ),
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
                                    onDownloadParakeetClick()
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .tintaMinTouchTarget()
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
                                    text = if (parakeetModelState is ParakeetModelState.Error) {
                                        stringResource(R.string.action_retry)
                                    } else {
                                        stringResource(R.string.action_download)
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                )
                            }
                        }

                        is ParakeetModelState.Downloading -> {
                            Box(
                                modifier = Modifier
                                    .tintaMinTouchTarget()
                                    .clip(CircleShape)
                                    .background(colors.surfaceElevated)
                                    .clickable {
                                        MintHaptics.reject(view)
                                        onCancelParakeetDownload()
                                    }
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(R.string.action_cancel),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.ink,
                                )
                            }
                        }

                        ParakeetModelState.Ready -> {
                            Box(
                                modifier = Modifier
                                    .tintaMinTouchTarget()
                                    .clip(CircleShape)
                                    .background(colors.surfaceElevated)
                                    .clickable {
                                        MintHaptics.tap(view)
                                        onRequestDeleteParakeet()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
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
                                        text = stringResource(R.string.action_remove),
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
                        trackColor = colors.surfaceElevated,
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkspaceSubpageContent(
    settings: StoredSettings,
    onSetBusySendBehavior: (BusySendBehavior) -> Unit = {},
    onSetShowGroups: (Boolean) -> Unit,
    onSetShowProjects: (Boolean) -> Unit,
    onSetShowKanban: (Boolean) -> Unit,
    onSetShowKanbanInAttachMenu: (Boolean) -> Unit = {},
    onSetShowRoutines: (Boolean) -> Unit,
    onSetShowAgentTechnicalTags: (Boolean) -> Unit,
    onSetUniversalSearchEnabled: (Boolean) -> Unit,
) {
    val view = LocalView.current
    val colors = Tinta.colors

    TintaSettingsBlock {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_busy_send_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ink,
                )
                AnimatedContent(
                    targetState = settings.busySendBehavior,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                    },
                    label = "busy-send-desc",
                ) { behavior ->
                    Text(
                        text = stringResource(
                            if (behavior == BusySendBehavior.QUEUE) {
                                R.string.settings_busy_send_queue_desc
                            } else {
                                R.string.settings_busy_send_steer_desc
                            },
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted,
                    )
                }
            }
            TintaSegmentedControl(
                options = listOf(
                    Triple(BusySendBehavior.STEER, stringResource(R.string.chat_steer_button), "busy_send_steer"),
                    Triple(BusySendBehavior.QUEUE, stringResource(R.string.chat_queue_button), "busy_send_queue"),
                ),
                selected = settings.busySendBehavior,
                onSelect = { behavior ->
                    MintHaptics.segmentTick(view)
                    onSetBusySendBehavior(behavior)
                },
            )
        }
    }

    TintaSettingsBlock {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            CapabilitySwitchRow(
                icon = Icons.Rounded.Search,
                title = stringResource(R.string.settings_universal_search),
                subtitle = stringResource(R.string.settings_universal_search_desc),
                checked = settings.universalSearchEnabled,
                testTag = "settings_universal_search_switch",
                onCheckedChange = { enabled ->
                    MintHaptics.toggle(view, enabled)
                    onSetUniversalSearchEnabled(enabled)
                },
            )
        }
    }

    TintaSettingsBlock {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_visible_modules),
                style = MaterialTheme.typography.labelMedium,
                color = colors.inkMuted,
            )
            Spacer(modifier = Modifier.height(6.dp))
            CapabilitySwitchRow(
                icon = Icons.Rounded.Groups,
                title = stringResource(R.string.settings_module_groups),
                subtitle = stringResource(R.string.settings_module_groups_desc),
                checked = settings.showGroups,
                testTag = "settings_module_groups",
                onCheckedChange = { enabled ->
                    MintHaptics.toggle(view, enabled)
                    onSetShowGroups(enabled)
                },
            )
            CapabilitySwitchRow(
                icon = Icons.Rounded.FolderOpen,
                title = stringResource(R.string.settings_module_projects),
                subtitle = stringResource(R.string.settings_module_projects_desc),
                checked = settings.showProjects,
                testTag = "settings_module_projects",
                onCheckedChange = { enabled ->
                    MintHaptics.toggle(view, enabled)
                    onSetShowProjects(enabled)
                },
            )
            CapabilitySwitchRow(
                icon = Icons.Rounded.ViewKanban,
                title = stringResource(R.string.settings_module_kanban),
                subtitle = stringResource(
                    if (settings.showProjects) {
                        R.string.settings_module_kanban_desc
                    } else {
                        R.string.settings_module_kanban_requires_projects
                    },
                ),
                checked = settings.showKanban,
                enabled = settings.showProjects,
                testTag = "settings_module_kanban",
                onCheckedChange = { enabled ->
                    MintHaptics.toggle(view, enabled)
                    onSetShowKanban(enabled)
                },
            )
            CapabilitySwitchRow(
                icon = Icons.Rounded.ViewKanban,
                title = stringResource(R.string.settings_kanban_in_attach_title),
                subtitle = stringResource(R.string.settings_kanban_in_attach_desc),
                checked = settings.showKanbanInAttachMenu,
                enabled = settings.showProjects && settings.showKanban,
                testTag = "settings_kanban_in_attach_switch",
                onCheckedChange = { enabled ->
                    MintHaptics.toggle(view, enabled)
                    onSetShowKanbanInAttachMenu(enabled)
                },
            )
            CapabilitySwitchRow(
                icon = Icons.Rounded.Schedule,
                title = stringResource(R.string.settings_module_routines),
                subtitle = stringResource(R.string.settings_module_routines_desc),
                checked = settings.showRoutines,
                testTag = "settings_module_routines",
                onCheckedChange = { enabled ->
                    MintHaptics.toggle(view, enabled)
                    onSetShowRoutines(enabled)
                },
            )
            CapabilitySwitchRow(
                icon = Icons.Rounded.Code,
                title = stringResource(R.string.settings_module_agent_tags),
                subtitle = stringResource(R.string.settings_module_agent_tags_desc),
                checked = settings.showAgentTechnicalTags,
                testTag = "settings_module_agent_tags",
                onCheckedChange = { enabled ->
                    MintHaptics.toggle(view, enabled)
                    onSetShowAgentTechnicalTags(enabled)
                },
            )
        }
    }
}

@Composable
private fun CapabilitiesSubpageContent(
    settings: StoredSettings,
    onToggleCapability: (PhoneCapabilityKind, Boolean) -> Unit,
) {
    TintaSettingsBlock {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            CapabilitySwitchRow(
                icon = Icons.Rounded.Alarm,
                title = stringResource(R.string.settings_cap_alarms),
                subtitle = stringResource(R.string.settings_cap_alarms_desc),
                checked = PhoneCapabilityKind.ALARMS in settings.enabledCapabilities,
                testTag = "cap_alarms_switch",
                onCheckedChange = { onToggleCapability(PhoneCapabilityKind.ALARMS, it) },
            )
            CapabilitySwitchRow(
                icon = Icons.Rounded.Timer,
                title = stringResource(R.string.settings_cap_timers),
                subtitle = stringResource(R.string.settings_cap_timers_desc),
                checked = PhoneCapabilityKind.TIMERS in settings.enabledCapabilities,
                testTag = "cap_timers_switch",
                onCheckedChange = { onToggleCapability(PhoneCapabilityKind.TIMERS, it) },
            )
            CapabilitySwitchRow(
                icon = Icons.Rounded.Notifications,
                title = stringResource(R.string.settings_cap_reminders),
                subtitle = stringResource(R.string.settings_cap_reminders_desc),
                checked = PhoneCapabilityKind.REMINDERS in settings.enabledCapabilities,
                testTag = "cap_reminders_switch",
                onCheckedChange = { onToggleCapability(PhoneCapabilityKind.REMINDERS, it) },
            )
            CapabilitySwitchRow(
                icon = Icons.Rounded.CalendarToday,
                title = stringResource(R.string.settings_cap_calendar),
                subtitle = stringResource(R.string.settings_cap_calendar_desc),
                checked = PhoneCapabilityKind.CALENDAR_QUERY in settings.enabledCapabilities,
                testTag = "cap_calendar_switch",
                onCheckedChange = { onToggleCapability(PhoneCapabilityKind.CALENDAR_QUERY, it) },
            )
        }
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
    if (options.isEmpty()) return
    val selectedIdx = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val animatedIdx by animateFloatAsState(
        targetValue = selectedIdx.toFloat(),
        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
        label = "seg-thumb-idx",
    )
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(colors.surfaceElevated)
            .padding(3.dp),
    ) {
        val slotWidth = maxWidth / options.size
        Box(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .offset(x = slotWidth * animatedIdx)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(colors.primary),
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                options.forEach { (value, label, tag) ->
                    val isSelected = value == selected
                    val fg by animateColorAsState(
                        targetValue = if (isSelected) colors.onPrimary else colors.inkSecondary,
                        animationSpec = tween(180),
                        label = "seg-fg",
                    )
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .tintaMinTouchTarget()
                            .tactilePress(interaction, 0.96f)
                            .clip(CircleShape)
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
            .defaultMinSize(minHeight = 54.dp)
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
 * Borderless I1 vector badge of the active Doomie app icon on a soft surfaceElevated cushion
 * so Paper pops in Light mode and Obsidian pops in Dark mode without any visible border.
 */
@Composable
fun DoomieB1Badge(
    size: Dp = 34.dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = Tinta.colors
    val activeIcon = remember(context) { DoomieAppIconManager.currentIcon(context) }
    // In Dark Tinta, adapt the light Paper icon to a refined dark-surface ink colorway so it never glares as a pure-white hotspot
    val effectiveIcon = if (colors.isDark && activeIcon == DoomieAppIcon.PAPER) {
        DoomieAppIcon.OBSIDIAN
    } else {
        activeIcon
    }
    val bg = Color(effectiveIcon.bgHex)
    val bodyColor = Color(effectiveIcon.bodyHex)
    val visorColor = Color(effectiveIcon.visorHex)
    val eyeColor = Color(effectiveIcon.eyeHex)
    val accentEar = bodyColor.copy(alpha = 0.72f)
    val innerSize = (size - 6.dp).coerceAtLeast(24.dp)
    val badgeShape = RoundedCornerShape(innerSize * 0.27f)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceElevated),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .size(innerSize)
                .clip(badgeShape),
        ) {
            val w = this.size.width
            val h = this.size.height
            val s = minOf(w, h) / 108f

            drawRect(color = bg, topLeft = Offset.Zero, size = this.size)

            rotate(degrees = -10f, pivot = Offset(31f * s, 58.5f * s)) {
                drawOval(color = accentEar, topLeft = Offset(26.1f * s, 50.5f * s), size = Size(9.8f * s, 16f * s))
            }
            rotate(degrees = 10f, pivot = Offset(77f * s, 58.5f * s)) {
                drawOval(color = accentEar, topLeft = Offset(72.1f * s, 50.5f * s), size = Size(9.8f * s, 16f * s))
            }

            drawLine(
                color = accentEar,
                start = Offset(54f * s, 40.5f * s),
                end = Offset(54f * s, 31.5f * s),
                strokeWidth = 3.1f * s,
                cap = StrokeCap.Round,
            )
            drawCircle(color = bodyColor, radius = 3.8f * s, center = Offset(54f * s, 28.5f * s))

            val body = Path().apply {
                moveTo(54f * s, 39f * s)
                cubicTo(68.8f * s, 39f * s, 76f * s, 46.6f * s, 76f * s, 60f * s)
                cubicTo(76f * s, 72.8f * s, 67.4f * s, 81.4f * s, 54f * s, 81.4f * s)
                cubicTo(40.6f * s, 81.4f * s, 32f * s, 72.8f * s, 32f * s, 60f * s)
                cubicTo(32f * s, 46.6f * s, 39.2f * s, 39f * s, 54f * s, 39f * s)
                close()
            }
            drawPath(body, color = bodyColor)

            drawRoundRect(
                color = visorColor,
                topLeft = Offset(36.2f * s, 49.4f * s),
                size = Size(35.6f * s, 21.6f * s),
                cornerRadius = CornerRadius(10.8f * s, 10.8f * s),
            )

            drawRoundRect(
                color = eyeColor,
                topLeft = Offset(44.2f * s, 55f * s),
                size = Size(5.0f * s, 8.0f * s),
                cornerRadius = CornerRadius(2.5f * s, 2.5f * s),
            )
            drawRoundRect(
                color = eyeColor,
                topLeft = Offset(58.8f * s, 55f * s),
                size = Size(5.0f * s, 8.0f * s),
                cornerRadius = CornerRadius(2.5f * s, 2.5f * s),
            )

            val smile = Path().apply {
                moveTo(50.6f * s, 65.4f * s)
                quadraticTo(54f * s, 68.4f * s, 57.4f * s, 65.4f * s)
            }
            drawPath(
                path = smile,
                color = eyeColor,
                style = Stroke(width = 2.1f * s, cap = StrokeCap.Round),
            )
        }
    }
}
