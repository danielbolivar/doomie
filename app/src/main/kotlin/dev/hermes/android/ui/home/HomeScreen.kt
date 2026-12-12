package dev.hermes.android.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WifiOff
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.HomeFilter
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.HomeListItem
import dev.hermes.android.core.model.sortHomeItems
import dev.hermes.android.core.updater.ReleaseInfo
import dev.hermes.android.ui.chat.BuddyShapeGrid
import dev.hermes.android.ui.components.AgentAccentSwatches
import dev.hermes.android.ui.components.AgentAvatar
import dev.hermes.android.ui.components.GroupDuoBuddy
import dev.hermes.android.ui.components.MidnightMintBuddy
import dev.hermes.android.ui.components.ProjectBuddyBadge
import dev.hermes.android.ui.theme.AmberApproval
import dev.hermes.android.ui.theme.AmberBorder
import dev.hermes.android.ui.theme.AmberOnApproval
import dev.hermes.android.ui.theme.AmberSurface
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

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    items: List<HomeListItem>,
    agents: List<AgentProfile>,
    defaultTalkAgent: AgentProfile,
    availableUpdate: ReleaseInfo?,
    isOfflineBannerVisible: Boolean = false,
    canPinShortcuts: Boolean = false,
    onOpenItem: (HomeListItem) -> Unit,
    onTogglePin: (String) -> Unit,
    onMarkAsRead: (String) -> Unit = {},
    onPinToHomeScreen: (HomeListItem) -> Unit = {},
    onPinTalkToHomeScreen: (AgentProfile) -> Unit = {},
    onOpenVoice: (AgentProfile) -> Unit,
    onSelectDefaultTalkAgent: (String) -> Unit,
    onCreateGroup: (name: String, memberIds: List<String>, context: String?) -> Unit = { _, _, _ -> },
    onCreateProject: (name: String, path: String?, profile: String?, description: String?) -> Unit = { _, _, _, _ -> },
    onCreateAgent: (name: String, description: String?, soul: String?, buddyShape: BuddyShape?, accentHex: Long?) -> Unit = { _, _, _, _, _ -> },
    onOpenSettings: () -> Unit,
    onOpenUpdateSheet: () -> Unit,
) {
    val view = LocalView.current
    var activeFilter by remember { mutableStateOf(HomeFilter.ALL) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var contextRowItem by remember { mutableStateOf<HomeListItem?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showTalkPicker by remember { mutableStateOf(false) }
    var showCreateAgentSheet by remember { mutableStateOf(false) }
    var showCreateGroupSheet by remember { mutableStateOf(false) }
    var showCreateProjectSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = searchOpen) {
        searchOpen = false
        searchQuery = ""
    }

    val visibleItems = remember(items, activeFilter, searchQuery) {
        sortHomeItems(items = items, filter = activeFilter, query = searchQuery)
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
                        .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Doomie",
                        style = MaterialTheme.typography.headlineLarge,
                        color = InkPrimary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = {
                                MintHaptics.tap(view)
                                searchOpen = !searchOpen
                                if (!searchOpen) searchQuery = ""
                            },
                            modifier = Modifier
                                .size(MintTouch.icon)
                                .testTag("home_search_button"),
                        ) {
                            Icon(
                                imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = if (searchOpen) "Close search" else "Search",
                                tint = InkPrimary,
                            )
                        }
                        IconButton(
                            onClick = {
                                MintHaptics.tap(view)
                                onOpenSettings()
                            },
                            modifier = Modifier
                                .size(MintTouch.icon)
                                .testTag("home_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                tint = InkPrimary,
                            )
                        }
                    }
                }

                if (searchOpen) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search", color = InkMuted) },
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = InkMuted,
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("home_search_field"),
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MidnightSurfaceElevated,
                            unfocusedContainerColor = MidnightSurfaceElevated,
                            focusedBorderColor = MintPrimary,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = InkPrimary,
                            unfocusedTextColor = InkPrimary,
                        ),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterPill("All", activeFilter == HomeFilter.ALL) {
                        MintHaptics.tap(view)
                        activeFilter = HomeFilter.ALL
                    }
                    FilterPill("Agents", activeFilter == HomeFilter.AGENTS) {
                        MintHaptics.tap(view)
                        activeFilter = HomeFilter.AGENTS
                    }
                    FilterPill("Groups", activeFilter == HomeFilter.GROUPS) {
                        MintHaptics.tap(view)
                        activeFilter = HomeFilter.GROUPS
                    }
                    FilterPill("Projects", activeFilter == HomeFilter.PROJECTS) {
                        MintHaptics.tap(view)
                        activeFilter = HomeFilter.PROJECTS
                    }
                }
            }
        },
        floatingActionButton = {
            // Circular Mint "+" FAB to create an agent, group, project, or start voice Talk
            Surface(
                shape = CircleShape,
                color = MintPrimary,
                contentColor = MintOnPrimary,
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .combinedClickable(
                        onClick = {
                            MintHaptics.tap(view)
                            showAddSheet = true
                        },
                        onLongClick = {
                            MintHaptics.longPress(view)
                            onOpenVoice(defaultTalkAgent)
                        },
                    )
                    .semantics {
                        contentDescription = "Add new agent, group, or project"
                    }
                    .testTag("home_add_fab"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add",
                        tint = MintOnPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 104.dp),
        ) {
            if (isOfflineBannerVisible) {
                item(key = "offline-banner") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(MintShapes.md))
                            .background(AmberSurface)
                            .border(1.dp, AmberBorder, RoundedCornerShape(MintShapes.md))
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("offline_banner"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WifiOff,
                            contentDescription = null,
                            tint = AmberApproval,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Can't reach your server. Retrying…",
                            style = MaterialTheme.typography.titleSmall,
                            color = AmberApproval,
                        )
                    }
                }
            }

            if (activeFilter == HomeFilter.ALL && availableUpdate != null) {
                item(key = "update-row") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .clickable {
                                MintHaptics.tap(view)
                                onOpenUpdateSheet()
                            }
                            .padding(horizontal = 20.dp, vertical = 6.dp)
                            .testTag("home_update_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier.width(58.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(MintShapes.sm))
                                    .background(MintSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    tint = MintPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Text(
                            text = "Version ${availableUpdate.versionTag} is ready",
                            style = MaterialTheme.typography.titleSmall,
                            color = InkSecondary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Update",
                            style = MaterialTheme.typography.labelLarge,
                            color = MintPrimary,
                        )
                    }
                }
            }

            if (visibleItems.isEmpty()) {
                item(key = "empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 72.dp, horizontal = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MidnightMintBuddy(
                            mood = BuddyMood.SLEEPING,
                            size = 84.dp,
                            showDisc = true,
                        )
                        Text(
                            text = if (searchQuery.isNotBlank()) {
                                "Nothing matches \"$searchQuery\"."
                            } else {
                                "Nothing here yet."
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary,
                        )
                        Text(
                            text = if (searchQuery.isNotBlank()) {
                                "Try clearing your search or switching tabs."
                            } else {
                                "Your agents, groups, and projects will appear here."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkMuted,
                        )
                    }
                }
            }

            itemsIndexed(visibleItems, key = { _, item -> item.key }) { index, item ->
                if (index > 0 || (activeFilter == HomeFilter.ALL && availableUpdate != null)) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 92.dp, end = 0.dp),
                        thickness = 1.dp,
                        color = MidnightHairline,
                    )
                }
                HomeChatRow(
                    item = item,
                    avatarDataUrl = if (item.kind == HomeItemKind.AGENT) {
                        agents.firstOrNull { it.id == item.targetId }?.avatarDataUrl
                    } else {
                        null
                    },
                    offline = isOfflineBannerVisible,
                    isDefaultTalk = item.kind == HomeItemKind.AGENT && item.targetId == defaultTalkAgent.id,
                    onClick = {
                        MintHaptics.tap(view)
                        onOpenItem(item)
                    },
                    onLongClick = {
                        MintHaptics.longPress(view)
                        contextRowItem = item
                    },
                    onTogglePin = { onTogglePin(item.key) },
                    onMakeDefaultTalk = { onSelectDefaultTalkAgent(item.targetId) },
                    onMarkAsRead = { onMarkAsRead(item.key) },
                )
            }
        }
    }

    // "+" Add menu bottom sheet
    if (showAddSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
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
                    .testTag("home_add_sheet"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "New",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary,
                )
                HomeAddActionRow(
                    icon = Icons.Rounded.SmartToy,
                    title = "New agent",
                    subtitle = "Create a custom Hermes bot profile",
                    tag = "create_agent_button",
                    onClick = {
                        MintHaptics.tap(view)
                        showAddSheet = false
                        showCreateAgentSheet = true
                    },
                )
                HomeAddActionRow(
                    icon = Icons.Rounded.GroupAdd,
                    title = "New group chat",
                    subtitle = "Bring multiple agents into one room",
                    tag = "create_group_button",
                    onClick = {
                        MintHaptics.tap(view)
                        showAddSheet = false
                        showCreateGroupSheet = true
                    },
                )
                HomeAddActionRow(
                    icon = Icons.Rounded.Folder,
                    title = "New project",
                    subtitle = "Organize workspace sessions by folder",
                    tag = "create_project_button",
                    onClick = {
                        MintHaptics.tap(view)
                        showAddSheet = false
                        showCreateProjectSheet = true
                    },
                )
                HomeAddActionRow(
                    icon = Icons.Rounded.GraphicEq,
                    title = "Voice talk · ${defaultTalkAgent.displayName}",
                    subtitle = "Start a live voice conversation",
                    tag = "talk_action_button",
                    onClick = {
                        MintHaptics.tap(view)
                        showAddSheet = false
                        onOpenVoice(defaultTalkAgent)
                    },
                )
            }
        }
    }

    // Create Agent modal bottom sheet
    if (showCreateAgentSheet) {
        var agentName by remember { mutableStateOf("") }
        var agentRole by remember { mutableStateOf("") }
        var agentSoul by remember { mutableStateOf("") }
        var selectedShape by remember { mutableStateOf(BuddyShape.CIRCLE) }
        var selectedAccent by remember { mutableLongStateOf(AgentAccentSwatches.first()) }
        ModalBottomSheet(
            onDismissRequest = { showCreateAgentSheet = false },
            containerColor = MidnightSurface,
            contentColor = InkPrimary,
            shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
                    .testTag("create_agent_sheet"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "New agent",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary,
                )
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    MidnightMintBuddy(
                        mood = BuddyMood.IDLE,
                        size = 76.dp,
                        accentColor = Color(selectedAccent),
                        shape = selectedShape,
                        animationSeed = "create:${selectedShape.wireValue}",
                        showDisc = true,
                    )
                }
                Text(
                    text = "Buddy style",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkMuted,
                )
                BuddyShapeGrid(
                    selectedShape = selectedShape,
                    accentColor = Color(selectedAccent),
                    onSelectShape = { shape ->
                        MintHaptics.tap(view)
                        selectedShape = shape
                    },
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AgentAccentSwatches.forEach { swatchHex ->
                        val isSelected = (swatchHex and 0xFFFFFFL) == (selectedAccent and 0xFFFFFFL)
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(swatchHex))
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) InkPrimary else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .clickable {
                                    MintHaptics.tap(view)
                                    selectedAccent = swatchHex
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected color",
                                    tint = MintOnPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = agentName,
                    onValueChange = { agentName = it },
                    label = { Text("Agent name") },
                    placeholder = { Text("e.g. Research Lead", color = InkMuted) },
                    singleLine = true,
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
                OutlinedTextField(
                    value = agentRole,
                    onValueChange = { agentRole = it },
                    label = { Text("Role / description (optional)") },
                    placeholder = { Text("What this agent owns", color = InkMuted) },
                    singleLine = true,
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
                OutlinedTextField(
                    value = agentSoul,
                    onValueChange = { agentSoul = it },
                    label = { Text("Instructions (optional)") },
                    placeholder = { Text("Initial SOUL.md instructions", color = InkMuted) },
                    minLines = 2,
                    maxLines = 5,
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
                        onCreateAgent(
                            agentName.trim(),
                            agentRole.trim().ifBlank { null },
                            agentSoul.trim().ifBlank { null },
                            selectedShape,
                            selectedAccent,
                        )
                        showCreateAgentSheet = false
                    },
                    enabled = agentName.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(MintTouch.std),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MintPrimary,
                        contentColor = MintOnPrimary,
                    ),
                ) {
                    Text("Create agent", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    // Long-press Pin/Unpin / Talk / Read sheet
    contextRowItem?.let { selected ->
        ModalBottomSheet(
            onDismissRequest = { contextRowItem = null },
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
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HomeItemAvatar(
                        item = selected,
                        avatarDataUrl = if (selected.kind == HomeItemKind.AGENT) {
                            agents.firstOrNull { it.id == selected.targetId }?.avatarDataUrl
                        } else {
                            null
                        },
                        offline = isOfflineBannerVisible,
                        size = 56.dp,
                    )
                    Column {
                        Text(
                            text = selected.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = InkPrimary,
                        )
                        Text(
                            text = when (selected.kind) {
                                HomeItemKind.AGENT -> "Agent"
                                HomeItemKind.GROUP -> "Group"
                                HomeItemKind.PROJECT -> "Project"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = InkMuted,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                ContextActionRow(
                    icon = Icons.Rounded.PushPin,
                    label = if (selected.isPinned) "Unpin" else "Pin to top",
                    enabled = true,
                    onClick = {
                        MintHaptics.tick(view)
                        onTogglePin(selected.key)
                        contextRowItem = null
                    },
                )

                if (selected.kind == HomeItemKind.AGENT) {
                    val alreadyDefault = selected.targetId == defaultTalkAgent.id
                    ContextActionRow(
                        icon = Icons.Rounded.GraphicEq,
                        label = if (alreadyDefault) "Default Talk agent" else "Make default Talk agent",
                        enabled = !alreadyDefault,
                        onClick = {
                            MintHaptics.tap(view)
                            onSelectDefaultTalkAgent(selected.targetId)
                            contextRowItem = null
                        },
                    )
                }

                if (canPinShortcuts) {
                    ContextActionRow(
                        icon = Icons.Rounded.AddToHomeScreen,
                        label = "Add to home screen",
                        enabled = true,
                        onClick = {
                            MintHaptics.tap(view)
                            onPinToHomeScreen(selected)
                            contextRowItem = null
                        },
                    )
                }

                ContextActionRow(
                    icon = Icons.Rounded.Check,
                    label = "Mark as read",
                    enabled = selected.unreadCount > 0,
                    onClick = {
                        MintHaptics.tap(view)
                        onMarkAsRead(selected.key)
                        contextRowItem = null
                    },
                )
            }
        }
    }

    // Long-press Talk FAB -> Default Talk Agent picker sheet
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
                Spacer(modifier = Modifier.height(4.dp))
                agents.forEach { agent ->
                    val isDefault = agent.id == defaultTalkAgent.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 64.dp)
                            .clip(RoundedCornerShape(MintShapes.lg))
                            .background(if (isDefault) MintSoft else MidnightSurfaceElevated)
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
                            mood = if (isOfflineBannerVisible) BuddyMood.SLEEPING else agent.mood,
                            size = 48.dp,
                            accentColor = Color(agent.accentHex),
                            avatarDataUrl = agent.avatarDataUrl,
                            buddyShape = agent.buddyShape,
                            animationSeed = agent.id,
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
                        if (isDefault) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Default",
                                tint = MintPrimary,
                            )
                        }
                    }
                }
                if (canPinShortcuts) {
                    Spacer(modifier = Modifier.height(4.dp))
                    ContextActionRow(
                        icon = Icons.Rounded.AddToHomeScreen,
                        label = "Add Talk shortcut to home screen",
                        enabled = true,
                        onClick = {
                            MintHaptics.tap(view)
                            onPinTalkToHomeScreen(defaultTalkAgent)
                            showTalkPicker = false
                        },
                    )
                }
            }
        }
    }

    // Create Group Sheet
    if (showCreateGroupSheet) {
        var groupName by remember { mutableStateOf("") }
        var groupContext by remember { mutableStateOf("") }
        val selectedMembers = remember {
            mutableStateListOf<String>().apply {
                agents.firstOrNull()?.id?.let { add(it) }
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showCreateGroupSheet = false },
            containerColor = MidnightSurface,
            contentColor = InkPrimary,
            shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "New group",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary,
                )
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    label = { Text("Group name", color = InkMuted) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_group_name_field"),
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
                Text(
                    text = "Agents",
                    style = MaterialTheme.typography.labelLarge,
                    color = InkSecondary,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    agents.forEach { agent ->
                        val picked = agent.id in selectedMembers
                        Surface(
                            shape = CircleShape,
                            color = if (picked) MintSoft else MidnightSurfaceElevated,
                            modifier = Modifier
                                .height(MintTouch.chip)
                                .clip(CircleShape)
                                .border(
                                    1.dp,
                                    if (picked) MintPrimary else MidnightHairline,
                                    CircleShape,
                                )
                                .clickable {
                                    MintHaptics.tap(view)
                                    if (picked) selectedMembers.remove(agent.id) else selectedMembers.add(agent.id)
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AgentAvatar(
                                    mood = BuddyMood.IDLE,
                                    size = 24.dp,
                                    accentColor = Color(agent.accentHex),
                                    avatarDataUrl = agent.avatarDataUrl,
                                    buddyShape = agent.buddyShape,
                                    animationSeed = agent.id,
                                )
                                Text(
                                    text = agent.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (picked) MintPrimary else InkPrimary,
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = groupContext,
                    onValueChange = { groupContext = it },
                    label = { Text("Context (optional)", color = InkMuted) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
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
                        MintHaptics.confirm(view)
                        onCreateGroup(groupName.trim(), selectedMembers.toList(), groupContext.trim().ifBlank { null })
                        showCreateGroupSheet = false
                    },
                    enabled = groupName.isNotBlank() && selectedMembers.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(MintTouch.key)
                        .testTag("confirm_create_group_button"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MintPrimary,
                        contentColor = MintOnPrimary,
                    ),
                ) {
                    Text("Create group", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    // Create Project Sheet
    if (showCreateProjectSheet) {
        var projectName by remember { mutableStateOf("") }
        var projectPath by remember { mutableStateOf("") }
        var projectDesc by remember { mutableStateOf("") }
        var selectedAgentId by remember(agents) { mutableStateOf(agents.firstOrNull()?.id ?: defaultTalkAgent.id) }

        ModalBottomSheet(
            onDismissRequest = { showCreateProjectSheet = false },
            containerColor = MidnightSurface,
            contentColor = InkPrimary,
            shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "New project",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary,
                )
                OutlinedTextField(
                    value = projectName,
                    onValueChange = { projectName = it },
                    label = { Text("Project name", color = InkMuted) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_project_name_field"),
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
                    value = projectPath,
                    onValueChange = { projectPath = it },
                    label = { Text("Workspace path (optional)", color = InkMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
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
                if (agents.isNotEmpty()) {
                    Text(
                        text = "Default agent",
                        style = MaterialTheme.typography.labelLarge,
                        color = InkSecondary,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        agents.forEach { agent ->
                            val picked = agent.id == selectedAgentId
                            FilterPill(
                                label = agent.displayName,
                                selected = picked,
                                onClick = {
                                    MintHaptics.tap(view)
                                    selectedAgentId = agent.id
                                },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = projectDesc,
                    onValueChange = { projectDesc = it },
                    label = { Text("Description (optional)", color = InkMuted) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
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
                        MintHaptics.confirm(view)
                        onCreateProject(
                            projectName.trim(),
                            projectPath.trim().ifBlank { null },
                            selectedAgentId,
                            projectDesc.trim().ifBlank { null },
                        )
                        showCreateProjectSheet = false
                    },
                    enabled = projectName.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(MintTouch.key)
                        .testTag("confirm_create_project_button"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MintPrimary,
                        contentColor = MintOnPrimary,
                    ),
                ) {
                    Text("Create project", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = if (selected) MintSoft else MidnightSurfaceElevated,
        modifier = Modifier
            .height(MintTouch.chip)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MintPrimary else InkSecondary,
            )
        }
    }
}

@Composable
private fun HomeAddActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .clip(RoundedCornerShape(MintShapes.md))
            .background(MidnightSurfaceElevated)
            .border(1.dp, MidnightHairline, RoundedCornerShape(MintShapes.md))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MintSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MintPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HomeItemAvatar(
    item: HomeListItem,
    offline: Boolean,
    size: androidx.compose.ui.unit.Dp,
    avatarDataUrl: String? = null,
) {
    val effectiveMood = if (offline) BuddyMood.SLEEPING else item.mood
    when (item.kind) {
        HomeItemKind.AGENT -> AgentAvatar(
            mood = effectiveMood,
            size = size,
            accentColor = Color(item.accentHex),
            avatarDataUrl = avatarDataUrl,
            buddyShape = item.buddyShape,
            animationSeed = item.targetId,
            showDisc = true,
        )

        HomeItemKind.GROUP -> GroupDuoBuddy(
            primaryAccent = Color(item.accentHex),
            secondaryAccent = Color(item.secondaryAccentHex),
            size = size,
            primaryMood = effectiveMood,
            secondaryMood = if (offline) BuddyMood.SLEEPING else BuddyMood.IDLE,
            primaryShape = item.buddyShape,
            secondaryShape = item.secondaryBuddyShape,
            animationSeed = item.targetId,
        )

        HomeItemKind.PROJECT -> ProjectBuddyBadge(
            accentColor = Color(item.accentHex),
            size = size,
            mood = effectiveMood,
            buddyShape = item.buddyShape,
            animationSeed = item.targetId,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeChatRow(
    item: HomeListItem,
    avatarDataUrl: String? = null,
    offline: Boolean,
    isDefaultTalk: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onTogglePin: () -> Unit,
    onMakeDefaultTalk: () -> Unit,
    onMarkAsRead: () -> Unit,
) {
    val accessibleSummary = buildString {
        if (item.isPinned) append("Pinned. ")
        append(item.title).append(". ")
        if (item.hasPendingApproval) append("Needs your OK: ")
        append(item.preview).append(". ")
        append(item.timestampLabel)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = MintTouch.row)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .semantics {
                contentDescription = accessibleSummary
                val actions = mutableListOf(
                    CustomAccessibilityAction(if (item.isPinned) "Unpin" else "Pin to top") {
                        onTogglePin()
                        true
                    },
                )
                if (item.kind == HomeItemKind.AGENT && !isDefaultTalk) {
                    actions += CustomAccessibilityAction("Make default Talk agent") {
                        onMakeDefaultTalk()
                        true
                    }
                }
                if (item.unreadCount > 0) {
                    actions += CustomAccessibilityAction("Mark as read") {
                        onMarkAsRead()
                        true
                    }
                }
                customActions = actions
            }
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HomeItemAvatar(
            item = item,
            offline = offline,
            size = 58.dp,
            avatarDataUrl = avatarDataUrl,
        )

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.preview,
                style = MaterialTheme.typography.bodyMedium,
                color = when {
                    item.hasPendingApproval -> AmberApproval
                    item.mood == BuddyMood.THINKING || item.mood == BuddyMood.USING_TOOL || item.mood == BuddyMood.SPEAKING -> MintPrimary
                    else -> InkMuted
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (item.isPinned) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Pinned",
                        tint = InkMuted,
                        modifier = Modifier.size(15.dp),
                    )
                }
                Text(
                    text = item.timestampLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (item.unreadCount > 0 && !item.hasPendingApproval) MintPrimary else InkMuted,
                )
            }

            when {
                item.hasPendingApproval -> {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                            .clip(CircleShape)
                            .background(AmberApproval)
                            .padding(horizontal = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "OK",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = AmberOnApproval,
                        )
                    }
                }

                item.unreadCount > 0 -> {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                            .clip(CircleShape)
                            .background(MintPrimary)
                            .padding(horizontal = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = item.unreadCount.toString(),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = MintOnPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContextActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = MintTouch.std)
            .clip(RoundedCornerShape(MintShapes.md))
            .background(MidnightSurfaceElevated)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) InkSecondary else InkMuted,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = if (enabled) InkPrimary else InkMuted,
        )
    }
}
