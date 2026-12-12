package dev.hermes.android.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import dev.hermes.android.ui.components.EdgeFadeOverlay
import dev.hermes.android.ui.components.GroupDuoBuddy
import dev.hermes.android.ui.components.MidnightMintBuddy
import dev.hermes.android.ui.components.ProjectBuddyBadge
import dev.hermes.android.ui.components.RollingCounterText
import dev.hermes.android.ui.theme.LocalReducedMotion
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintMotion
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.Tinta
import dev.hermes.android.ui.theme.tactilePress
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    items: List<HomeListItem>,
    agents: List<AgentProfile>,
    availableUpdate: ReleaseInfo?,
    isOfflineBannerVisible: Boolean = false,
    canPinShortcuts: Boolean = false,
    onOpenItem: (HomeListItem) -> Unit,
    onTogglePin: (String) -> Unit,
    onMarkAsRead: (String) -> Unit = {},
    onToggleAgentMute: (String) -> Unit = {},
    onRefreshCatalog: () -> Unit = {},
    onPinToHomeScreen: (HomeListItem) -> Unit = {},
    onCreateGroup: (name: String, memberIds: List<String>, context: String?) -> Unit = { _, _, _ -> },
    onCreateProject: (name: String, path: String?, profile: String?, description: String?) -> Unit = { _, _, _, _ -> },
    onCreateAgent: (name: String, description: String?, soul: String?, buddyShape: BuddyShape?, accentHex: Long?) -> Unit = { _, _, _, _, _ -> },
    onOpenSettings: () -> Unit,
    onOpenUpdateSheet: () -> Unit,
) {
    val view = LocalView.current
    val colors = Tinta.colors
    val coroutineScope = rememberCoroutineScope()
    val filters = remember {
        listOf(HomeFilter.ALL, HomeFilter.AGENTS, HomeFilter.GROUPS, HomeFilter.PROJECTS)
    }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { filters.size })
    val activeFilter = filters[pagerState.currentPage]
    var lastHapticPage by remember { mutableIntStateOf(0) }
    var isRefreshing by remember { mutableStateOf(false) }

    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchScope by remember { mutableStateOf(HomeFilter.ALL) }
    var contextRowItem by remember { mutableStateOf<HomeListItem?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showCreateAgentSheet by remember { mutableStateOf(false) }
    var showCreateGroupSheet by remember { mutableStateOf(false) }
    var showCreateProjectSheet by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage != lastHapticPage) {
            lastHapticPage = pagerState.currentPage
            MintHaptics.tick(view)
        }
    }

    BackHandler(enabled = searchOpen) {
        searchOpen = false
        searchQuery = ""
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        if (!searchOpen) {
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
                            .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Doomie",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.ink,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            val searchInteraction = remember { MutableInteractionSource() }
                            IconButton(
                                onClick = {
                                    MintHaptics.tap(view)
                                    searchScope = activeFilter
                                    searchOpen = true
                                },
                                interactionSource = searchInteraction,
                                modifier = Modifier
                                    .size(MintTouch.icon)
                                    .tactilePress(searchInteraction, 0.90f)
                                    .testTag("home_search_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Search",
                                    tint = colors.ink,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            val settingsInteraction = remember { MutableInteractionSource() }
                            IconButton(
                                onClick = {
                                    MintHaptics.tap(view)
                                    onOpenSettings()
                                },
                                interactionSource = settingsInteraction,
                                modifier = Modifier
                                    .size(MintTouch.icon)
                                    .tactilePress(settingsInteraction, 0.90f)
                                    .testTag("home_settings_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = "Settings",
                                    tint = colors.ink,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .testTag("home_pager"),
                beyondViewportPageCount = 0,
            ) { pageIndex ->
                val pageFilter = filters[pageIndex]
                val pageItems = remember(items, pageFilter) {
                    sortHomeItems(items = items, filter = pageFilter, query = "")
                }

                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = {
                        MintHaptics.tick(view)
                        isRefreshing = true
                        onRefreshCatalog()
                        coroutineScope.launch {
                            delay(650)
                            isRefreshing = false
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 112.dp),
                    ) {
                        if (isOfflineBannerVisible) {
                            item(key = "offline-banner-$pageIndex") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp)
                                        .defaultMinSize(minHeight = 44.dp)
                                        .clip(RoundedCornerShape(MintShapes.md))
                                        .background(colors.amberSurface)
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("offline_banner"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WifiOff,
                                        contentDescription = null,
                                        tint = colors.amber,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Can't reach your server. Retrying…",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = colors.amber,
                                    )
                                }
                            }
                        }

                        if (pageFilter == HomeFilter.ALL && availableUpdate != null) {
                            item(key = "update-row") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp)
                                        .clip(RoundedCornerShape(MintShapes.md))
                                        .background(colors.surface)
                                        .clickable {
                                            MintHaptics.tap(view)
                                            onOpenUpdateSheet()
                                        }
                                        .padding(horizontal = 14.dp, vertical = 11.dp)
                                        .testTag("home_update_row"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SystemUpdate,
                                        contentDescription = null,
                                        tint = colors.inkSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Version ${availableUpdate.versionTag} is ready",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.inkSecondary,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "Update",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.ink,
                                    )
                                }
                            }
                        }

                        if (pageItems.isEmpty()) {
                            item(key = "empty-$pageIndex") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 80.dp, horizontal = 32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    MidnightMintBuddy(
                                        mood = BuddyMood.SLEEPING,
                                        size = 76.dp,
                                        showDisc = false,
                                    )
                                    Text(
                                        text = "Nothing here yet.",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.ink,
                                    )
                                    Text(
                                        text = "Your agents, groups, and projects will appear here.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.inkMuted,
                                    )
                                }
                            }
                        }

                        itemsIndexed(pageItems, key = { _, item -> "${pageFilter.name}:${item.key}" }) { index, item ->
                            if (index > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 82.dp, end = 20.dp),
                                    thickness = 0.75.dp,
                                    color = colors.hairline,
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
                                onClick = {
                                    MintHaptics.tap(view)
                                    onOpenItem(item)
                                },
                                onLongClick = {
                                    MintHaptics.longPress(view)
                                    contextRowItem = item
                                },
                                onTogglePin = { onTogglePin(item.key) },
                                onMarkAsRead = { onMarkAsRead(item.key) },
                                onToggleMute = if (item.kind == HomeItemKind.AGENT) {
                                    { onToggleAgentMute(item.targetId) }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                }
            }
        }

        // Subtle ink dissolve above floating dock
        EdgeFadeOverlay(
            color = colors.bg,
            fromBottom = true,
            height = 36.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 52.dp),
        )

        // D5-D Plano Tinta centered floating morph dock with thumb-scrubbing synced to HorizontalPager
        TintaMorphDock(
            activeFilter = activeFilter,
            onSelectFilter = { next ->
                val targetIndex = filters.indexOf(next).coerceAtLeast(0)
                if (targetIndex != pagerState.currentPage) {
                    MintHaptics.tap(view)
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(targetIndex)
                    }
                }
            },
            onScrubFilter = { next ->
                val targetIndex = filters.indexOf(next).coerceAtLeast(0)
                if (targetIndex != pagerState.currentPage) {
                    MintHaptics.tick(view)
                    coroutineScope.launch {
                        pagerState.scrollToPage(targetIndex)
                    }
                }
            },
            onAddClick = {
                MintHaptics.tap(view)
                showAddSheet = true
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        )
        }

        // Focused Search Full-Canvas Overlay
        AnimatedVisibility(
            visible = searchOpen,
            enter = fadeIn(tween(170)) + slideInVertically(tween(200)) { -it / 14 },
            exit = fadeOut(tween(140)) + slideOutVertically(tween(160)) { -it / 16 },
        ) {
            FocusedSearchOverlay(
                items = items,
                agents = agents,
                query = searchQuery,
                scope = searchScope,
                offline = isOfflineBannerVisible,
                onQueryChange = { searchQuery = it },
                onScopeChange = {
                    MintHaptics.tick(view)
                    searchScope = it
                },
                onClose = {
                    MintHaptics.tap(view)
                    searchOpen = false
                    searchQuery = ""
                },
                onOpenItem = { item ->
                    MintHaptics.tap(view)
                    searchOpen = false
                    searchQuery = ""
                    onOpenItem(item)
                },
            )
        }
    }

    // "+" Add menu bottom sheet
    if (showAddSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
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
                    .testTag("home_add_sheet"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "New",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.ink,
                )
                Spacer(modifier = Modifier.height(2.dp))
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
            containerColor = colors.surface,
            contentColor = colors.ink,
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
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.ink,
                )
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    MidnightMintBuddy(
                        mood = BuddyMood.IDLE,
                        size = 72.dp,
                        accentColor = Color(selectedAccent),
                        shape = selectedShape,
                        animationSeed = "create:${selectedShape.wireValue}",
                        showDisc = false,
                    )
                }
                Text(
                    text = "Buddy style",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkMuted,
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
                                    width = if (isSelected) 2.dp else 0.dp,
                                    color = if (isSelected) colors.ink else Color.Transparent,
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
                                    tint = Color(0xFF09090B),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
                TintaSheetTextField(
                    value = agentName,
                    onValueChange = { agentName = it },
                    label = "Agent name",
                    placeholder = "e.g. Research Lead",
                )
                TintaSheetTextField(
                    value = agentRole,
                    onValueChange = { agentRole = it },
                    label = "Role / description (optional)",
                    placeholder = "What this agent owns",
                )
                TintaSheetTextField(
                    value = agentSoul,
                    onValueChange = { agentSoul = it },
                    label = "Instructions (optional)",
                    placeholder = "Initial SOUL.md instructions",
                    singleLine = false,
                    minLines = 2,
                    maxLines = 5,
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
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                ) {
                    Text("Create agent", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    // Long-press Pin/Unpin / Read sheet
    contextRowItem?.let { selected ->
        ModalBottomSheet(
            onDismissRequest = { contextRowItem = null },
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
                        size = 48.dp,
                    )
                    Column {
                        Text(
                            text = selected.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink,
                        )
                        Text(
                            text = when (selected.kind) {
                                HomeItemKind.AGENT -> "Agent"
                                HomeItemKind.GROUP -> "Group"
                                HomeItemKind.PROJECT -> "Project"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted,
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
                    ContextActionRow(
                        icon = if (selected.isMuted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                        label = if (selected.isMuted) "Unmute notifications" else "Mute notifications",
                        enabled = true,
                        onClick = {
                            MintHaptics.tick(view)
                            onToggleAgentMute(selected.targetId)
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
            containerColor = colors.surface,
            contentColor = colors.ink,
            shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "New group",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.ink,
                )
                TintaSheetTextField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    label = "Group name",
                    modifier = Modifier.testTag("create_group_name_field"),
                )
                Text(
                    text = "Agents",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkSecondary,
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
                            color = if (picked) colors.primary else colors.surfaceElevated,
                            modifier = Modifier
                                .height(40.dp)
                                .clip(CircleShape)
                                .clickable {
                                    MintHaptics.tap(view)
                                    if (picked) selectedMembers.remove(agent.id) else selectedMembers.add(agent.id)
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AgentAvatar(
                                    mood = BuddyMood.IDLE,
                                    size = 22.dp,
                                    accentColor = Color(agent.accentHex),
                                    avatarDataUrl = agent.avatarDataUrl,
                                    buddyShape = agent.buddyShape,
                                    animationSeed = agent.id,
                                )
                                Text(
                                    text = agent.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (picked) colors.onPrimary else colors.ink,
                                )
                            }
                        }
                    }
                }
                TintaSheetTextField(
                    value = groupContext,
                    onValueChange = { groupContext = it },
                    label = "Context (optional)",
                    singleLine = false,
                    minLines = 2,
                    maxLines = 3,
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
                        .height(MintTouch.std)
                        .testTag("confirm_create_group_button"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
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
        var selectedAgentId by remember(agents) { mutableStateOf(agents.firstOrNull()?.id ?: "default") }

        ModalBottomSheet(
            onDismissRequest = { showCreateProjectSheet = false },
            containerColor = colors.surface,
            contentColor = colors.ink,
            shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "New project",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.ink,
                )
                TintaSheetTextField(
                    value = projectName,
                    onValueChange = { projectName = it },
                    label = "Project name",
                    modifier = Modifier.testTag("create_project_name_field"),
                )
                TintaSheetTextField(
                    value = projectPath,
                    onValueChange = { projectPath = it },
                    label = "Workspace path (optional)",
                )
                if (agents.isNotEmpty()) {
                    Text(
                        text = "Default agent",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkSecondary,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        agents.forEach { agent ->
                            val picked = agent.id == selectedAgentId
                            SelectableChip(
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
                TintaSheetTextField(
                    value = projectDesc,
                    onValueChange = { projectDesc = it },
                    label = "Description (optional)",
                    singleLine = false,
                    minLines = 2,
                    maxLines = 3,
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
                        .height(MintTouch.std)
                        .testTag("confirm_create_project_button"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                ) {
                    Text("Create project", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/**
 * D5-D Plano Tinta — centered floating morph dock (0 borders, flat matte fill,
 * active filter morphs to show label, inverted circular "+" button on right).
 */
@Composable
private fun TintaMorphDock(
    activeFilter: HomeFilter,
    onSelectFilter: (HomeFilter) -> Unit,
    onScrubFilter: (HomeFilter) -> Unit = onSelectFilter,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Tinta.colors
    val tabs = remember {
        listOf(
            Triple(HomeFilter.ALL, "All", Icons.Rounded.ChatBubbleOutline),
            Triple(HomeFilter.AGENTS, "Agents", Icons.Rounded.SmartToy),
            Triple(HomeFilter.GROUPS, "Groups", Icons.Rounded.Groups),
            Triple(HomeFilter.PROJECTS, "Projects", Icons.Rounded.FolderOpen),
        )
    }
    var tabsRowWidthPx by remember { mutableIntStateOf(1) }

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(colors.surface)
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = 0.86f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
            .testTag("home_morph_dock"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier
                .onSizeChanged { tabsRowWidthPx = it.width.coerceAtLeast(1) }
                .pointerInput(tabs) {
                    var currentX = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            currentX = offset.x
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            currentX = (currentX + dragAmount).coerceIn(0f, tabsRowWidthPx.toFloat())
                            val idx = ((currentX / tabsRowWidthPx.toFloat()) * tabs.size)
                                .toInt()
                                .coerceIn(0, tabs.lastIndex)
                            onScrubFilter(tabs[idx].first)
                        },
                    )
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            tabs.forEach { (filter, label, icon) ->
                val selected = activeFilter == filter
                val interaction = remember { MutableInteractionSource() }
                val pillBg by animateColorAsState(
                    targetValue = if (selected) colors.surfaceElevated else Color.Transparent,
                    animationSpec = tween(180),
                    label = "dock-tab-bg",
                )
                val contentTint by animateColorAsState(
                    targetValue = if (selected) colors.ink else colors.inkMuted,
                    animationSpec = tween(180),
                    label = "dock-tab-tint",
                )
                Row(
                    modifier = Modifier
                        .height(40.dp)
                        .defaultMinSize(minWidth = 40.dp)
                        .tactilePress(interaction, 0.93f)
                        .clip(CircleShape)
                        .background(pillBg)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = { onSelectFilter(filter) },
                        )
                        .padding(horizontal = if (selected) 13.dp else 10.dp)
                        .semantics { contentDescription = label }
                        .testTag("home_filter_${filter.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentTint,
                        modifier = Modifier.size(19.dp),
                    )
                    AnimatedVisibility(
                        visible = selected,
                        enter = fadeIn(tween(140)) + expandHorizontally(tween(180)),
                        exit = fadeOut(tween(100)) + shrinkHorizontally(tween(140)),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.ink,
                            maxLines = 1,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(2.dp))

        // Inverted circular "+" button inside the dock
        val addInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(40.dp)
                .tactilePress(addInteraction, 0.90f)
                .clip(CircleShape)
                .background(colors.primary)
                .clickable(
                    interactionSource = addInteraction,
                    indication = null,
                    onClick = onAddClick,
                )
                .semantics {
                    contentDescription = "Add new agent, group, or project"
                }
                .testTag("home_add_fab"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Add",
                tint = colors.onPrimary,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

@Composable
private fun TintaSheetTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = 1,
    modifier: Modifier = Modifier,
) {
    val colors = Tinta.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.bodySmall, color = colors.inkMuted) },
        placeholder = placeholder?.let {
            { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.inkMuted) }
        },
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(MintShapes.md),
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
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
}

@Composable
private fun SelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = Tinta.colors
    Surface(
        shape = CircleShape,
        color = if (selected) colors.primary else colors.surfaceElevated,
        modifier = Modifier
            .height(38.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) colors.onPrimary else colors.inkSecondary,
            )
        }
    }
}

@Composable
private fun HomeAddActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit,
) {
    val colors = Tinta.colors
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 58.dp)
            .tactilePress(interaction, 0.97f)
            .clip(RoundedCornerShape(MintShapes.md))
            .background(colors.surfaceElevated)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(colors.surface3),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.ink,
                modifier = Modifier.size(19.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted,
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
            showDisc = false,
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

@Composable
private fun QuietTypingPreview(
    label: String,
    tint: Color,
) {
    val reducedMotion = LocalReducedMotion.current
    val pulse = if (reducedMotion) {
        0.7f
    } else {
        val transition = rememberInfiniteTransition(label = "home-typing-pulse")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 3f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "home-typing-phase",
        )
        value
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        for (dot in 0..2) {
            val dist = kotlin.math.abs(pulse - dot)
            val alpha = if (reducedMotion) 0.7f else (1f - (dist.coerceAtMost(1.2f) / 1.2f) * 0.65f)
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = alpha)),
            )
        }
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeChatRow(
    item: HomeListItem,
    avatarDataUrl: String? = null,
    offline: Boolean,
    highlightQuery: String = "",
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onTogglePin: () -> Unit,
    onMarkAsRead: () -> Unit,
    onToggleMute: (() -> Unit)? = null,
) {
    val colors = Tinta.colors
    val view = LocalView.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }
    val isWorking = item.mood == BuddyMood.THINKING ||
        item.mood == BuddyMood.USING_TOOL ||
        item.mood == BuddyMood.SPEAKING
    val isHighlighted = item.unreadCount > 0 || item.hasPendingApproval
    val isUntouched = item.timestampLabel.isBlank() && !isHighlighted && !isWorking && item.draftPreview == null

    val titleWeight = when {
        isHighlighted -> FontWeight.SemiBold
        isUntouched -> FontWeight.Normal
        else -> FontWeight.Medium
    }
    val titleColor = if (isUntouched) colors.inkSecondary else colors.ink

    val accessibleSummary = buildString {
        if (item.isPinned) append("Pinned. ")
        if (item.isMuted) append("Muted. ")
        append(item.title).append(". ")
        if (item.hasPendingApproval) append("Needs your OK: ")
        if (item.draftPreview != null) append("Draft: ").append(item.draftPreview).append(". ")
        else append(item.preview).append(". ")
        if (item.timestampLabel.isNotBlank()) append(item.timestampLabel)
    }

    val thresholdPx = with(density) { 64.dp.toPx() }
    val maxDragPx = with(density) { 96.dp.toPx() }
    val offsetX = remember(item.key) { Animatable(0f) }
    var rowWidthPx by remember { mutableIntStateOf(1000) }
    var thresholdReached by remember { mutableStateOf(false) }
    val leftActionIsRead = item.unreadCount > 0
    val leftActionEnabled = leftActionIsRead || onToggleMute != null

    val progress = (abs(offsetX.value) / thresholdPx).coerceIn(0f, 1.15f)
    val iconScale by animateFloatAsState(
        targetValue = if (abs(offsetX.value) >= thresholdPx) 1.18f else 0.75f + progress * 0.25f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "swipe-icon-scale",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { rowWidthPx = it.width.coerceAtLeast(1) }
            .pointerInput(item.key, leftActionEnabled) {
                var activeEdgeSwipe = false
                detectHorizontalDragGestures(
                    onDragStart = { start ->
                        val frac = start.x / rowWidthPx.toFloat()
                        activeEdgeSwipe = frac < 0.24f || (frac > 0.76f && leftActionEnabled)
                        thresholdReached = false
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        if (!activeEdgeSwipe) return@detectHorizontalDragGestures
                        val proposed = offsetX.value + dragAmount
                        val clamped = when {
                            proposed > 0f -> proposed.coerceAtMost(maxDragPx)
                            proposed < 0f && leftActionEnabled -> proposed.coerceAtLeast(-maxDragPx)
                            else -> 0f
                        }
                        change.consume()
                        coroutineScope.launch { offsetX.snapTo(clamped) }
                        val passed = abs(clamped) >= thresholdPx
                        if (passed && !thresholdReached) {
                            thresholdReached = true
                            MintHaptics.thresholdPop(view)
                        } else if (!passed && thresholdReached) {
                            thresholdReached = false
                        }
                    },
                    onDragEnd = {
                        if (activeEdgeSwipe) {
                            val current = offsetX.value
                            if (current >= thresholdPx) {
                                onTogglePin()
                            } else if (current <= -thresholdPx) {
                                if (leftActionIsRead) onMarkAsRead() else onToggleMute?.invoke()
                            }
                            coroutineScope.launch {
                                offsetX.animateTo(
                                    0f,
                                    spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                                )
                            }
                        }
                        activeEdgeSwipe = false
                        thresholdReached = false
                    },
                    onDragCancel = {
                        if (activeEdgeSwipe) {
                            coroutineScope.launch {
                                offsetX.animateTo(
                                    0f,
                                    spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                                )
                            }
                        }
                        activeEdgeSwipe = false
                        thresholdReached = false
                    },
                )
            },
    ) {
        // Magnetic reveal background underneath row
        if (abs(offsetX.value) > 2f) {
            val isRight = offsetX.value > 0f
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(colors.surface)
                    .padding(horizontal = 24.dp),
                contentAlignment = if (isRight) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                Icon(
                    imageVector = when {
                        isRight -> Icons.Rounded.PushPin
                        leftActionIsRead -> Icons.Rounded.Check
                        item.isMuted -> Icons.Rounded.NotificationsActive
                        else -> Icons.Rounded.NotificationsOff
                    },
                    contentDescription = null,
                    tint = if (abs(offsetX.value) >= thresholdPx) colors.ink else colors.inkMuted,
                    modifier = Modifier
                        .size(20.dp)
                        .scale(iconScale),
                )
            }
        }

        Row(
            modifier = Modifier
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .fillMaxWidth()
                .background(colors.bg)
                .defaultMinSize(minHeight = MintTouch.row)
                .tactilePress(interaction, 0.985f)
                .combinedClickable(
                    interactionSource = interaction,
                    indication = null,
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
                    if (item.unreadCount > 0) {
                        actions += CustomAccessibilityAction("Mark as read") {
                            onMarkAsRead()
                            true
                        }
                    }
                    if (onToggleMute != null) {
                        actions += CustomAccessibilityAction(
                            if (item.isMuted) "Unmute notifications" else "Mute notifications",
                        ) {
                            onToggleMute()
                            true
                        }
                    }
                    customActions = actions
                }
                .padding(horizontal = 20.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HomeItemAvatar(
                item = item,
                offline = offline,
                size = 48.dp,
                avatarDataUrl = avatarDataUrl,
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (highlightQuery.isNotBlank()) {
                        Text(
                            text = highlightMatch(
                                text = item.title,
                                query = highlightQuery,
                                highlightColor = colors.ink,
                                baseColor = colors.inkSecondary,
                            ),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.5.sp,
                                fontWeight = titleWeight,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.5.sp,
                                fontWeight = titleWeight,
                            ),
                            color = titleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (item.isPinned || item.isMuted || item.timestampLabel.isNotBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (item.isMuted) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsOff,
                                    contentDescription = "Muted",
                                    tint = colors.inkMuted,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                            if (item.isPinned) {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = "Pinned",
                                    tint = colors.inkMuted,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                            if (item.timestampLabel.isNotBlank()) {
                                Text(
                                    text = item.timestampLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.inkMuted,
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        when {
                            item.hasPendingApproval -> {
                                // Soft amber font ONLY — zero OK container badge, zero extra dots
                                Text(
                                    text = item.preview.ifBlank { "Waiting for your approval" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.amber,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            item.draftPreview != null && highlightQuery.isBlank() -> {
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(SpanStyle(color = colors.amber, fontWeight = FontWeight.Medium)) {
                                            append("Draft: ")
                                        }
                                        withStyle(SpanStyle(color = colors.inkSecondary)) {
                                            append(item.draftPreview)
                                        }
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            isWorking -> {
                                val label = when (item.mood) {
                                    BuddyMood.SPEAKING -> "Writing…"
                                    BuddyMood.USING_TOOL -> "Working…"
                                    else -> "Thinking…"
                                }
                                QuietTypingPreview(label = label, tint = colors.inkSecondary)
                            }

                            highlightQuery.isNotBlank() -> {
                                Text(
                                    text = highlightMatch(
                                        text = item.preview,
                                        query = highlightQuery,
                                        highlightColor = colors.ink,
                                        baseColor = colors.inkMuted,
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            else -> {
                                Text(
                                    text = item.preview,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (item.unreadCount > 0) colors.inkSecondary else colors.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    if (item.unreadCount > 0 && !item.hasPendingApproval) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
                                .clip(CircleShape)
                                .background(colors.primary)
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            RollingCounterText(
                                text = item.unreadCount.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = colors.onPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusedSearchOverlay(
    items: List<HomeListItem>,
    agents: List<AgentProfile>,
    query: String,
    scope: HomeFilter,
    offline: Boolean,
    onQueryChange: (String) -> Unit,
    onScopeChange: (HomeFilter) -> Unit,
    onClose: () -> Unit,
    onOpenItem: (HomeListItem) -> Unit,
) {
    val colors = Tinta.colors
    val focusRequester = remember { FocusRequester() }
    val filtered = remember(items, scope, query) {
        sortHomeItems(items = items, filter = scope, query = query)
    }
    val quickItems = remember(items) {
        val pinned = items.filter { it.isPinned }
        (pinned + items.filterNot { it.isPinned }).take(6)
    }
    val scopes = remember {
        listOf(
            HomeFilter.ALL to "All",
            HomeFilter.AGENTS to "Agents",
            HomeFilter.GROUPS to "Groups",
            HomeFilter.PROJECTS to "Projects",
        )
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .windowInsetsPadding(
                WindowInsets.statusBars.union(
                    WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                ),
            )
            .navigationBarsPadding()
            .imePadding()
            .testTag("focused_search_overlay"),
    ) {
        // Sleek focused search header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(colors.surface)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = colors.inkMuted,
                    modifier = Modifier.size(18.dp),
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search agents, groups, projects…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .testTag("home_search_field"),
                    )
                }
                if (query.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceElevated)
                            .clickable { onQueryChange("") }
                            .testTag("search_clear_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = colors.inkSecondary,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
            Text(
                text = "Cancel",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.inkSecondary,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onClose)
                    .padding(horizontal = 6.dp, vertical = 8.dp)
                    .testTag("search_cancel_button"),
            )
        }

        // Scope chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            scopes.forEach { (filter, label) ->
                val selected = scope == filter
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(if (selected) colors.primary else colors.surface)
                        .clickable { onScopeChange(filter) }
                        .padding(horizontal = 14.dp)
                        .testTag("search_scope_${filter.name.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (selected) colors.onPrimary else colors.inkSecondary,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (query.isBlank()) {
            // Clean empty-query quick access state
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (quickItems.isNotEmpty()) {
                    Text(
                        text = "Quick jump",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.6.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = colors.inkMuted,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        quickItems.forEach { item ->
                            val interaction = remember { MutableInteractionSource() }
                            Row(
                                modifier = Modifier
                                    .tactilePress(interaction, 0.94f)
                                    .clip(CircleShape)
                                    .background(colors.surface)
                                    .clickable(interactionSource = interaction, indication = null) {
                                        onOpenItem(item)
                                    }
                                    .padding(start = 8.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HomeItemAvatar(
                                    item = item,
                                    offline = offline,
                                    size = 26.dp,
                                    avatarDataUrl = if (item.kind == HomeItemKind.AGENT) {
                                        agents.firstOrNull { it.id == item.targetId }?.avatarDataUrl
                                    } else {
                                        null
                                    },
                                )
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Type a name, topic, or message snippet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkMuted,
                    )
                }
            }
        } else if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 72.dp, horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MidnightMintBuddy(
                    mood = BuddyMood.SLEEPING,
                    size = 64.dp,
                    showDisc = false,
                )
                Text(
                    text = "No matches for \"$query\"",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                )
                Text(
                    text = "Try a different keyword or switch scope above.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkMuted,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                itemsIndexed(filtered, key = { _, item -> "search:${item.key}" }) { index, item ->
                    if (index > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 82.dp, end = 20.dp),
                            thickness = 0.75.dp,
                            color = colors.hairline,
                        )
                    }
                    HomeChatRow(
                        item = item,
                        avatarDataUrl = if (item.kind == HomeItemKind.AGENT) {
                            agents.firstOrNull { it.id == item.targetId }?.avatarDataUrl
                        } else {
                            null
                        },
                        offline = offline,
                        highlightQuery = query,
                        onClick = { onOpenItem(item) },
                        onLongClick = {},
                        onTogglePin = {},
                        onMarkAsRead = {},
                    )
                }
            }
        }
    }
}

private fun highlightMatch(
    text: String,
    query: String,
    highlightColor: Color,
    baseColor: Color,
): AnnotatedString {
    val cleanQuery = query.trim()
    if (cleanQuery.isEmpty()) {
        return buildAnnotatedString {
            withStyle(SpanStyle(color = baseColor)) { append(text) }
        }
    }
    return buildAnnotatedString {
        var cursor = 0
        val lowerText = text.lowercase()
        val lowerQuery = cleanQuery.lowercase()
        while (cursor < text.length) {
            val matchIndex = lowerText.indexOf(lowerQuery, startIndex = cursor)
            if (matchIndex < 0) {
                withStyle(SpanStyle(color = baseColor)) { append(text.substring(cursor)) }
                break
            }
            if (matchIndex > cursor) {
                withStyle(SpanStyle(color = baseColor)) { append(text.substring(cursor, matchIndex)) }
            }
            withStyle(SpanStyle(color = highlightColor, fontWeight = FontWeight.SemiBold)) {
                append(text.substring(matchIndex, matchIndex + cleanQuery.length))
            }
            cursor = matchIndex + cleanQuery.length
        }
    }
}

@Composable
private fun ContextActionRow(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = Tinta.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = MintTouch.std)
            .clip(RoundedCornerShape(MintShapes.md))
            .background(colors.surfaceElevated)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) colors.inkSecondary else colors.inkMuted,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
            color = if (enabled) colors.ink else colors.inkMuted,
        )
    }
}
