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
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.HermesRoutine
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
import dev.hermes.android.ui.components.TintaElasticOverscrollContainer
import dev.hermes.android.ui.components.rememberTintaElasticOverscrollState
import dev.hermes.android.ui.components.RollingCounterText
import dev.hermes.android.ui.routines.CreateOrEditRoutineScreen
import dev.hermes.android.ui.routines.RoutinesListContent
import dev.hermes.android.ui.theme.LocalReducedMotion
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintMotion
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.Tinta
import dev.hermes.android.ui.theme.sharedBuddyElement
import dev.hermes.android.ui.theme.tactilePress
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

data class UniversalSearchAction(
    val id: String,
    val title: String,
    val subtitle: String,
    val keywords: String,
    val badge: String? = null,
    val isToggle: Boolean = false,
    val checked: Boolean = false,
    val dismissOnInvoke: Boolean = true,
    val onInvoke: () -> Unit,
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    items: List<HomeListItem>,
    agents: List<AgentProfile>,
    routines: List<HermesRoutine> = emptyList(),
    isLoadingRoutines: Boolean = false,
    availableUpdate: ReleaseInfo?,
    isOfflineBannerVisible: Boolean = false,
    canPinShortcuts: Boolean = false,
    showGroups: Boolean = true,
    showProjects: Boolean = true,
    showRoutines: Boolean = true,
    universalSearchEnabled: Boolean = true,
    universalSearchActions: List<UniversalSearchAction> = emptyList(),
    initialFilter: HomeFilter = HomeFilter.ALL,
    onFilterChanged: (HomeFilter) -> Unit = {},
    listStates: Map<HomeFilter, LazyListState> = emptyMap(),
    onOpenItem: (HomeListItem) -> Unit,
    onOpenRoutine: (HermesRoutine) -> Unit = {},
    onRefreshRoutines: () -> Unit = {},
    onRunRoutine: (String) -> Unit = {},
    onTogglePauseRoutine: (String) -> Unit = {},
    onDeleteRoutine: ((String) -> Unit)? = null,
    onCreateRoutine: (name: String, schedule: String, prompt: String, agentProfileId: String, deliver: String?, isScriptOnly: Boolean) -> Unit = { _, _, _, _, _, _ -> },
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
    val filters = remember(showGroups, showProjects, showRoutines) {
        buildList {
            add(HomeFilter.ALL)
            add(HomeFilter.AGENTS)
            if (showGroups) add(HomeFilter.GROUPS)
            if (showProjects) add(HomeFilter.PROJECTS)
            if (showRoutines) add(HomeFilter.ROUTINES)
        }
    }
    val visibleItems = remember(items, showGroups, showProjects) {
        items.filter { item ->
            when (item.kind) {
                HomeItemKind.GROUP -> showGroups
                HomeItemKind.PROJECT -> showProjects
                HomeItemKind.AGENT -> true
            }
        }
    }
    val initialPageIndex = remember(initialFilter, filters) {
        filters.indexOf(initialFilter).takeIf { it >= 0 } ?: 0
    }
    val pagerState = rememberPagerState(initialPage = initialPageIndex, pageCount = { filters.size })
    val activeFilter = filters.getOrElse(pagerState.currentPage) { HomeFilter.ALL }
    LaunchedEffect(filters.size) {
        if (pagerState.currentPage >= filters.size) {
            pagerState.scrollToPage(0)
        }
    }
    var lastHapticPage by remember { mutableIntStateOf(initialPageIndex) }

    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchScope by remember { mutableStateOf(HomeFilter.ALL) }
    var contextRowItem by remember { mutableStateOf<HomeListItem?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showCreateAgentSheet by remember { mutableStateOf(false) }
    var showCreateGroupSheet by remember { mutableStateOf(false) }
    var showCreateProjectSheet by remember { mutableStateOf(false) }
    var showCreateRoutineSheet by remember { mutableStateOf(false) }

    val homeElasticState = rememberTintaElasticOverscrollState(
        allowTop = true,
        allowBottom = true,
        maxTopDisp = 66.dp,
        maxBottomDisp = 52.dp,
        topThresholdDisp = 42.dp,
        onTopThresholdCrossed = { MintHaptics.thresholdPop(view) },
        onTopThresholdRelease = {
            searchScope = if (activeFilter == HomeFilter.ROUTINES) HomeFilter.ALL else activeFilter
            searchOpen = true
        },
    )

    LaunchedEffect(pagerState.currentPage, filters) {
        val currentFilter = filters.getOrElse(pagerState.currentPage) { HomeFilter.ALL }
        onFilterChanged(currentFilter)
        if (pagerState.currentPage != lastHapticPage) {
            lastHapticPage = pagerState.currentPage
            showAddSheet = false
            homeElasticState.resetImmediate()
            MintHaptics.tick(view)
        }
        if (currentFilter == HomeFilter.ROUTINES) {
            onRefreshRoutines()
        }
    }

    BackHandler(
        enabled = searchOpen || showAddSheet || showCreateAgentSheet || showCreateGroupSheet || showCreateProjectSheet || showCreateRoutineSheet,
    ) {
        when {
            showCreateRoutineSheet -> showCreateRoutineSheet = false
            showCreateAgentSheet -> showCreateAgentSheet = false
            showCreateGroupSheet -> showCreateGroupSheet = false
            showCreateProjectSheet -> showCreateProjectSheet = false
            showAddSheet -> showAddSheet = false
            else -> {
                searchOpen = false
                searchQuery = ""
            }
        }
    }

    val fallbackListStates = remember {
        HomeFilter.entries.associateWith { LazyListState() }
    }
    val hasFullScreenOverlay = searchOpen ||
        showCreateAgentSheet ||
        showCreateGroupSheet ||
        showCreateProjectSheet ||
        showCreateRoutineSheet

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        Scaffold(
            modifier = if (hasFullScreenOverlay) Modifier.clearAndSetSemantics {} else Modifier,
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
                            text = if (activeFilter == HomeFilter.ROUTINES) "Routines" else "Doomie",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.ink,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            val searchInteraction = remember { MutableInteractionSource() }
                            IconButton(
                                onClick = {
                                    MintHaptics.tap(view)
                                    searchScope = if (activeFilter == HomeFilter.ROUTINES) HomeFilter.ALL else activeFilter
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
                val pageListState = listStates[pageFilter] ?: fallbackListStates.getValue(pageFilter)
                if (pageFilter == HomeFilter.ROUTINES) {
                    RoutinesListContent(
                        routines = routines,
                        agents = agents,
                        isRefreshing = isLoadingRoutines,
                        onRefresh = onRefreshRoutines,
                        onOpenRoutine = onOpenRoutine,
                        onRunRoutine = onRunRoutine,
                        onTogglePauseRoutine = onTogglePauseRoutine,
                        onDeleteRoutine = onDeleteRoutine,
                        listState = pageListState,
                    )
                    return@HorizontalPager
                }
                val pageItems = remember(visibleItems, pageFilter) {
                    sortHomeItems(items = visibleItems, filter = pageFilter, query = "")
                }
                TintaElasticOverscrollContainer(
                    state = homeElasticState,
                    modifier = Modifier.fillMaxSize(),
                ) {
                LazyColumn(
                    state = pageListState,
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
                            val isSpotlighted = contextRowItem?.key == item.key
                            val isDimmed = contextRowItem != null && !isSpotlighted
                            if (index > 0 && !isSpotlighted) {
                                HorizontalDivider(
                                    modifier = Modifier
                                        .padding(start = 82.dp, end = 20.dp)
                                        .graphicsLayer { alpha = if (isDimmed) 0.25f else 1f },
                                    thickness = 0.75.dp,
                                    color = colors.hairline,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem(),
                            ) {
                                HomeChatRow(
                                    item = item,
                                    avatarDataUrl = if (item.kind == HomeItemKind.AGENT) {
                                        agents.firstOrNull { it.id == item.targetId }?.avatarDataUrl
                                    } else {
                                        null
                                    },
                                    offline = isOfflineBannerVisible,
                                    isSpotlighted = isSpotlighted,
                                    isDimmed = isDimmed,
                                    enableHeroBuddy = pageIndex == pagerState.currentPage && item.kind != HomeItemKind.PROJECT,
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

                                HomeRowContextPopover(
                                    expanded = isSpotlighted,
                                    item = item,
                                    canPinShortcuts = canPinShortcuts,
                                    onDismiss = {
                                        if (contextRowItem?.key == item.key) {
                                            contextRowItem = null
                                        }
                                    },
                                    onMarkAsRead = {
                                        MintHaptics.tap(view)
                                        onMarkAsRead(item.key)
                                        contextRowItem = null
                                    },
                                    onTogglePin = {
                                        MintHaptics.tick(view)
                                        onTogglePin(item.key)
                                        contextRowItem = null
                                    },
                                    onToggleMute = {
                                        MintHaptics.tick(view)
                                        onToggleAgentMute(item.targetId)
                                        contextRowItem = null
                                    },
                                    onPinToHomeScreen = {
                                        MintHaptics.tap(view)
                                        onPinToHomeScreen(item)
                                        contextRowItem = null
                                    },
                                )
                            }
                        }
                }
                }
            }
        }

        // Elastic pull-to-search Spotlight hint pill emerging inside the opened top space
        val topPullPx = homeElasticState.topPullDispPx
        val pullProgress = (topPullPx / homeElasticState.topThresholdDispPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        if (!searchOpen && pullProgress > 0.14f) {
            val ready = homeElasticState.isTopThresholdReached
            val pillAlpha = ((pullProgress - 0.14f) / 0.55f).coerceIn(0f, 1f)
            val pillScale = 0.86f + 0.14f * pullProgress
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 60.dp)
                    .graphicsLayer {
                        alpha = pillAlpha
                        scaleX = pillScale
                        scaleY = pillScale
                        translationY = (topPullPx * 0.18f - 6f).coerceIn(-6f, 12f)
                    },
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (ready) colors.primary else colors.surfaceElevated,
                    shadowElevation = 4.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = if (ready) colors.onPrimary else colors.inkSecondary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (ready) "Release to search" else "Pull to search",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = if (ready) colors.onPrimary else colors.inkSecondary,
                        )
                    }
                }
            }
        }

        // Full-bleed ink dissolve behind floating dock (zero un-faded strip underneath)
        EdgeFadeOverlay(
            color = colors.bg,
            fromBottom = true,
            height = 76.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding(),
        )

        // Subtle scrim when Speed-Dial Pills are open
        AnimatedVisibility(
            visible = showAddSheet,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(120)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.bg.copy(alpha = 0.72f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        showAddSheet = false
                    },
            )
        }

        // Option 3: Floating Speed-Dial Pills aligned directly above the centered "+" dock button
        AnimatedVisibility(
            visible = showAddSheet,
            enter = fadeIn(tween(140)) + slideInVertically(
                animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow),
            ) { it / 2 },
            exit = fadeOut(tween(110)) + slideOutVertically(tween(120)) { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 316.dp)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(end = 6.dp, bottom = 78.dp),
        ) {
            val skyAccent = colors.accent
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_add_sheet"),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showRoutines) {
                    SpeedDialPill(
                        label = "New routine",
                        icon = Icons.Rounded.Repeat,
                        tint = colors.ink,
                        borderColor = colors.hairline,
                        testTag = "create_routine_button",
                        onClick = {
                            MintHaptics.tap(view)
                            showAddSheet = false
                            showCreateRoutineSheet = true
                        },
                    )
                }
                if (showProjects) {
                    SpeedDialPill(
                        label = "New project",
                        icon = Icons.Rounded.Folder,
                        tint = colors.ink,
                        borderColor = colors.hairline,
                        testTag = "create_project_button",
                        onClick = {
                            MintHaptics.tap(view)
                            showAddSheet = false
                            showCreateProjectSheet = true
                        },
                    )
                }
                if (showGroups) {
                    SpeedDialPill(
                        label = "New group",
                        icon = Icons.Rounded.GroupAdd,
                        tint = colors.ink,
                        borderColor = colors.hairline,
                        testTag = "create_group_button",
                        onClick = {
                            MintHaptics.tap(view)
                            showAddSheet = false
                            showCreateGroupSheet = true
                        },
                    )
                }
                SpeedDialPill(
                    label = "New agent",
                    icon = Icons.Rounded.SmartToy,
                    tint = skyAccent,
                    borderColor = skyAccent.copy(alpha = 0.35f),
                    testTag = "create_agent_button",
                    onClick = {
                        MintHaptics.tap(view)
                        showAddSheet = false
                        showCreateAgentSheet = true
                    },
                )
            }
        }

        // D5-D Plano Tinta centered floating morph dock — active-tab tap scrolls to top or jumps to next unread
        TintaMorphDock(
            activeFilter = activeFilter,
            enabledFilters = filters,
            isAddMenuOpen = showAddSheet,
            onSelectFilter = { next ->
                val targetIndex = filters.indexOf(next).coerceAtLeast(0)
                if (targetIndex != pagerState.currentPage) {
                    showAddSheet = false
                    MintHaptics.segmentTick(view)
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(targetIndex)
                    }
                } else {
                    val activeState = listStates[next] ?: fallbackListStates.getValue(next)
                    if (activeState.firstVisibleItemIndex > 0 || activeState.firstVisibleItemScrollOffset > 0) {
                        MintHaptics.segmentTick(view)
                        coroutineScope.launch {
                            activeState.animateScrollToItem(0)
                        }
                    } else if (next != HomeFilter.ROUTINES) {
                        val nextUnread = sortHomeItems(items = visibleItems, filter = next, query = "")
                            .firstOrNull { it.unreadCount > 0 || it.hasPendingApproval }
                        if (nextUnread != null) {
                            MintHaptics.tap(view)
                            onOpenItem(nextUnread)
                        }
                    }
                }
            },
            onScrubFilter = { next ->
                val targetIndex = filters.indexOf(next).coerceAtLeast(0)
                if (targetIndex != pagerState.currentPage) {
                    showAddSheet = false
                    MintHaptics.segmentTick(view)
                    coroutineScope.launch {
                        pagerState.scrollToPage(targetIndex)
                    }
                }
            },
            onAddClick = {
                MintHaptics.tap(view)
                when (activeFilter) {
                    HomeFilter.ALL -> {
                        if (!showGroups && !showProjects && !showRoutines) {
                            showCreateAgentSheet = true
                        } else {
                            showAddSheet = !showAddSheet
                        }
                    }
                    HomeFilter.AGENTS -> {
                        showAddSheet = false
                        showCreateAgentSheet = true
                    }
                    HomeFilter.GROUPS -> {
                        showAddSheet = false
                        showCreateGroupSheet = true
                    }
                    HomeFilter.PROJECTS -> {
                        showAddSheet = false
                        showCreateProjectSheet = true
                    }
                    HomeFilter.ROUTINES -> {
                        showAddSheet = false
                        showCreateRoutineSheet = true
                    }
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .then(if (hasFullScreenOverlay) Modifier.clearAndSetSemantics {} else Modifier),
        )

        // Focused Search Full-Canvas Overlay
        AnimatedVisibility(
            visible = searchOpen,
            enter = fadeIn(tween(170)) + slideInVertically(tween(200)) { -it / 14 },
            exit = fadeOut(tween(140)) + slideOutVertically(tween(160)) { -it / 16 },
        ) {
            FocusedSearchOverlay(
                items = visibleItems,
                agents = agents,
                routines = if (showRoutines) routines else emptyList(),
                universalSearchEnabled = universalSearchEnabled,
                universalSearchActions = if (universalSearchEnabled) universalSearchActions else emptyList(),
                query = searchQuery,
                scope = searchScope,
                showGroups = showGroups,
                showProjects = showProjects,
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
                onOpenRoutine = { routine ->
                    searchOpen = false
                    searchQuery = ""
                    onOpenRoutine(routine)
                },
                onOpenItem = { item ->
                    MintHaptics.tap(view)
                    searchOpen = false
                    searchQuery = ""
                    onOpenItem(item)
                },
            )
        }

        // Full-Screen Create Agent View
        AnimatedVisibility(
            visible = showCreateAgentSheet,
            enter = fadeIn(tween(160)) + slideInVertically(tween(200)) { it / 12 },
            exit = fadeOut(tween(130)) + slideOutVertically(tween(150)) { it / 12 },
        ) {
            var agentName by remember { mutableStateOf("") }
            var agentRole by remember { mutableStateOf("") }
            var agentSoul by remember { mutableStateOf("") }
            var selectedShape by remember { mutableStateOf(BuddyShape.CIRCLE) }
            var selectedAccent by remember { mutableLongStateOf(AgentAccentSwatches.first()) }
            FullScreenCreateScaffold(
                title = "New agent",
                confirmLabel = "Create",
                confirmEnabled = agentName.isNotBlank(),
                testTag = "create_agent_sheet",
                onCancel = { showCreateAgentSheet = false },
                onConfirm = {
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
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MidnightMintBuddy(
                        mood = BuddyMood.IDLE,
                        size = 84.dp,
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
                                .size(34.dp)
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
                    minLines = 3,
                    maxLines = 6,
                )
                Spacer(modifier = Modifier.height(6.dp))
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

        // Full-Screen Create Group View
        AnimatedVisibility(
            visible = showCreateGroupSheet,
            enter = fadeIn(tween(160)) + slideInVertically(tween(200)) { it / 12 },
            exit = fadeOut(tween(130)) + slideOutVertically(tween(150)) { it / 12 },
        ) {
            var groupName by remember { mutableStateOf("") }
            var groupContext by remember { mutableStateOf("") }
            val selectedMembers = remember(agents) {
                mutableStateListOf<String>().apply {
                    agents.take(2).forEach { add(it.id) }
                }
            }
            val validGroupMembers = selectedMembers.size in 2..6
            FullScreenCreateScaffold(
                title = "New group",
                confirmLabel = "Create",
                confirmEnabled = groupName.isNotBlank() && validGroupMembers,
                testTag = "create_group_screen",
                onCancel = { showCreateGroupSheet = false },
                onConfirm = {
                    MintHaptics.confirm(view)
                    onCreateGroup(groupName.trim(), selectedMembers.toList(), groupContext.trim().ifBlank { null })
                    showCreateGroupSheet = false
                },
            ) {
                TintaSheetTextField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    label = "Group name",
                    placeholder = "e.g. Launch War Room",
                    modifier = Modifier.testTag("create_group_name_field"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Agents",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkSecondary,
                    )
                    Text(
                        text = "${selectedMembers.size} selected · choose 2–6",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (validGroupMembers) colors.inkMuted else colors.amber,
                    )
                }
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
                                .height(42.dp)
                                .clip(CircleShape)
                                .clickable {
                                    if (picked) {
                                        MintHaptics.tap(view)
                                        selectedMembers.remove(agent.id)
                                    } else if (selectedMembers.size < 6) {
                                        MintHaptics.tap(view)
                                        selectedMembers.add(agent.id)
                                    } else {
                                        MintHaptics.reject(view)
                                    }
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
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
                                    showDisc = false,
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
                    label = "Shared context (optional)",
                    placeholder = "Goal or rules for this room",
                    singleLine = false,
                    minLines = 3,
                    maxLines = 5,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = {
                        MintHaptics.confirm(view)
                        onCreateGroup(groupName.trim(), selectedMembers.toList(), groupContext.trim().ifBlank { null })
                        showCreateGroupSheet = false
                    },
                    enabled = groupName.isNotBlank() && validGroupMembers,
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

        // Full-Screen Create Project View
        AnimatedVisibility(
            visible = showCreateProjectSheet,
            enter = fadeIn(tween(160)) + slideInVertically(tween(200)) { it / 12 },
            exit = fadeOut(tween(130)) + slideOutVertically(tween(150)) { it / 12 },
        ) {
            var projectName by remember { mutableStateOf("") }
            var projectPath by remember { mutableStateOf("") }
            var projectDesc by remember { mutableStateOf("") }
            var selectedAgentId by remember(agents) { mutableStateOf(agents.firstOrNull()?.id ?: "default") }
            FullScreenCreateScaffold(
                title = "New project",
                confirmLabel = "Create",
                confirmEnabled = projectName.isNotBlank(),
                testTag = "create_project_screen",
                onCancel = { showCreateProjectSheet = false },
                onConfirm = {
                    MintHaptics.confirm(view)
                    onCreateProject(
                        projectName.trim(),
                        projectPath.trim().ifBlank { null },
                        selectedAgentId,
                        projectDesc.trim().ifBlank { null },
                    )
                    showCreateProjectSheet = false
                },
            ) {
                TintaSheetTextField(
                    value = projectName,
                    onValueChange = { projectName = it },
                    label = "Project name",
                    placeholder = "e.g. Doomie Android",
                    modifier = Modifier.testTag("create_project_name_field"),
                )
                TintaSheetTextField(
                    value = projectPath,
                    onValueChange = { projectPath = it },
                    label = "Workspace path (optional)",
                    placeholder = "/home/user/projects/doomie",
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
                    placeholder = "What this workspace is for",
                    singleLine = false,
                    minLines = 3,
                    maxLines = 5,
                )
                Spacer(modifier = Modifier.height(6.dp))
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

        // Full-Screen Create Routine View
        AnimatedVisibility(
            visible = showCreateRoutineSheet,
            enter = fadeIn(tween(160)) + slideInVertically(tween(200)) { it / 12 },
            exit = fadeOut(tween(130)) + slideOutVertically(tween(150)) { it / 12 },
        ) {
            CreateOrEditRoutineScreen(
                title = "New routine",
                confirmLabel = "Create",
                agents = agents,
                onCancel = { showCreateRoutineSheet = false },
                onConfirm = { name, schedule, prompt, agentId, deliver, isScriptOnly ->
                    onCreateRoutine(name, schedule, prompt, agentId, deliver, isScriptOnly)
                    showCreateRoutineSheet = false
                },
            )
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
    enabledFilters: List<HomeFilter> = listOf(
        HomeFilter.ALL,
        HomeFilter.AGENTS,
        HomeFilter.GROUPS,
        HomeFilter.PROJECTS,
        HomeFilter.ROUTINES,
    ),
    isAddMenuOpen: Boolean = false,
    onSelectFilter: (HomeFilter) -> Unit,
    onScrubFilter: (HomeFilter) -> Unit = onSelectFilter,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Tinta.colors
    val tabs = remember(enabledFilters) {
        val catalog = listOf(
            Triple(HomeFilter.ALL, "All", Icons.Rounded.ChatBubbleOutline),
            Triple(HomeFilter.AGENTS, "Agents", Icons.Rounded.SmartToy),
            Triple(HomeFilter.GROUPS, "Groups", Icons.Rounded.Groups),
            Triple(HomeFilter.PROJECTS, "Projects", Icons.Rounded.FolderOpen),
            Triple(HomeFilter.ROUTINES, "Routines", Icons.Rounded.Repeat),
        )
        catalog.filter { it.first in enabledFilters }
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

        // Inverted circular "+" button inside the dock (rotates smoothly 45° to "×" when speed-dial is open)
        val addInteraction = remember { MutableInteractionSource() }
        val addRotation by animateFloatAsState(
            targetValue = if (isAddMenuOpen) 45f else 0f,
            animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
            label = "dock-add-rotation",
        )
        Box(
            modifier = Modifier
                .size(40.dp)
                .tactilePress(addInteraction, 0.90f)
                .clip(CircleShape)
                .background(if (isAddMenuOpen) colors.surfaceElevated else colors.primary)
                .clickable(
                    interactionSource = addInteraction,
                    indication = null,
                    onClick = onAddClick,
                )
                .semantics {
                    contentDescription = when {
                        isAddMenuOpen -> "Close add menu"
                        activeFilter == HomeFilter.AGENTS -> "New agent"
                        activeFilter == HomeFilter.GROUPS -> "New group"
                        activeFilter == HomeFilter.PROJECTS -> "New project"
                        activeFilter == HomeFilter.ROUTINES -> "New routine"
                        else -> "Add new agent, group, or project"
                    }
                }
                .testTag("home_add_fab"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = if (isAddMenuOpen) "Close" else "Add",
                tint = if (isAddMenuOpen) colors.ink else colors.onPrimary,
                modifier = Modifier
                    .size(21.dp)
                    .graphicsLayer { rotationZ = addRotation },
            )
        }
    }
}

@Composable
private fun SpeedDialPill(
    label: String,
    icon: ImageVector,
    tint: Color,
    borderColor: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    val colors = Tinta.colors
    val interaction = remember { MutableInteractionSource() }
    Surface(
        shape = CircleShape,
        color = colors.surfaceElevated,
        border = BorderStroke(0.75.dp, borderColor),
        shadowElevation = 6.dp,
        modifier = Modifier
            .tactilePress(interaction, 0.94f)
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = tint,
            )
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun FullScreenCreateScaffold(
    title: String,
    confirmLabel: String,
    confirmEnabled: Boolean,
    testTag: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val colors = Tinta.colors
    val accentSky = if (colors.isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)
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
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Cancel",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkMuted,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onCancel)
                    .padding(horizontal = 6.dp, vertical = 8.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.ink,
            )
            Text(
                text = confirmLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (confirmEnabled) accentSky else colors.inkMuted.copy(alpha = 0.45f),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = confirmEnabled, onClick = onConfirm)
                    .padding(horizontal = 6.dp, vertical = 8.dp),
            )
        }
        HorizontalDivider(thickness = 0.75.dp, color = colors.hairline)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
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
    isSpotlighted: Boolean = false,
    isDimmed: Boolean = false,
    enableHeroBuddy: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onTogglePin: (() -> Unit)? = null,
    onMarkAsRead: (() -> Unit)? = null,
    onToggleMute: (() -> Unit)? = null,
) {
    val colors = Tinta.colors
    val interaction = remember { MutableInteractionSource() }
    val rowAlpha by animateFloatAsState(
        targetValue = if (isDimmed) 0.28f else 1f,
        animationSpec = tween(160),
        label = "home-row-dim",
    )
    val spotlightScale by animateFloatAsState(
        targetValue = if (isSpotlighted) 1.015f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "home-row-spotlight",
    )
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

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = rowAlpha
                scaleX = spotlightScale
                scaleY = spotlightScale
            }
            .then(
                if (isSpotlighted) {
                    Modifier
                        .padding(horizontal = 10.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surface)
                } else {
                    Modifier.background(colors.bg)
                },
            )
            .defaultMinSize(minHeight = MintTouch.row)
            .tactilePress(interaction, 0.985f)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .testTag("home_row_${item.key}")
            .semantics {
                contentDescription = accessibleSummary
                val actions = mutableListOf<CustomAccessibilityAction>()
                if (onTogglePin != null) {
                    actions += CustomAccessibilityAction(if (item.isPinned) "Unpin" else "Pin to top") {
                        onTogglePin()
                        true
                    }
                }
                if (onMarkAsRead != null && item.unreadCount > 0) {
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
            .padding(horizontal = if (isSpotlighted) 12.dp else 20.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
            Box(
                modifier = if (enableHeroBuddy && item.kind != HomeItemKind.PROJECT) {
                    Modifier.sharedBuddyElement("buddy-${item.key}")
                } else {
                    Modifier
                },
            ) {
                HomeItemAvatar(
                    item = item,
                    offline = offline,
                    size = 48.dp,
                    avatarDataUrl = avatarDataUrl,
                )
            }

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

@Composable
private fun FocusedSearchOverlay(
    items: List<HomeListItem>,
    agents: List<AgentProfile>,
    routines: List<HermesRoutine> = emptyList(),
    universalSearchEnabled: Boolean = true,
    universalSearchActions: List<UniversalSearchAction> = emptyList(),
    query: String,
    scope: HomeFilter,
    showGroups: Boolean = true,
    showProjects: Boolean = true,
    offline: Boolean,
    onQueryChange: (String) -> Unit,
    onScopeChange: (HomeFilter) -> Unit,
    onClose: () -> Unit,
    onOpenRoutine: (HermesRoutine) -> Unit = {},
    onOpenItem: (HomeListItem) -> Unit,
) {
    val view = LocalView.current
    val colors = Tinta.colors
    val focusRequester = remember { FocusRequester() }
    val cleanQuery = query.trim()
    val filtered = remember(items, scope, query) {
        sortHomeItems(items = items, filter = scope, query = query)
    }
    val matchedActions = remember(universalSearchEnabled, universalSearchActions, cleanQuery, scope) {
        if (!universalSearchEnabled || cleanQuery.isEmpty() || scope != HomeFilter.ALL) {
            emptyList()
        } else {
            val tokens = cleanQuery.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
            universalSearchActions.filter { act ->
                val haystack = "${act.title} ${act.subtitle} ${act.keywords}".lowercase()
                tokens.all { it in haystack }
            }
        }
    }
    val matchedRoutines = remember(universalSearchEnabled, routines, cleanQuery, scope) {
        if (!universalSearchEnabled || cleanQuery.isEmpty() || (scope != HomeFilter.ALL && scope != HomeFilter.ROUTINES)) {
            emptyList()
        } else {
            val tokens = cleanQuery.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
            routines.filter { r ->
                val haystack = "${r.name} ${r.prompt} ${r.scheduleDisplay} ${r.agentProfileId}".lowercase()
                tokens.all { it in haystack }
            }
        }
    }
    val quickItems = remember(items) {
        val pinned = items.filter { it.isPinned }
        (pinned + items.filterNot { it.isPinned }).take(6)
    }
    val quickSettings = remember(universalSearchEnabled, universalSearchActions) {
        if (!universalSearchEnabled) emptyList() else universalSearchActions.take(4)
    }
    val scopes = remember(showGroups, showProjects, universalSearchEnabled, routines) {
        buildList {
            add(HomeFilter.ALL to "All")
            add(HomeFilter.AGENTS to "Agents")
            if (showGroups) add(HomeFilter.GROUPS to "Groups")
            if (showProjects) add(HomeFilter.PROJECTS to "Projects")
            if (universalSearchEnabled && routines.isNotEmpty()) add(HomeFilter.ROUTINES to "Routines")
        }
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
                            text = if (universalSearchEnabled) {
                                "Search chats, routines, settings…"
                            } else {
                                "Search agents, groups, projects…"
                            },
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
                AnimatedVisibility(
                    visible = query.isNotEmpty(),
                    enter = fadeIn(tween(120)),
                    exit = fadeOut(tween(100)),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable { onQueryChange("") }
                            .testTag("search_clear_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceElevated),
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
            }
            Text(
                text = "Cancel",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.inkSecondary,
                modifier = Modifier
                    .defaultMinSize(minHeight = 44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose)
                    .padding(horizontal = 8.dp, vertical = 12.dp)
                    .testTag("search_cancel_button"),
            )
        }

        // Scope chips (44dp touch floor + animated tonal color)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            scopes.forEach { (filter, label) ->
                val selected = scope == filter
                val chipBg by animateColorAsState(
                    targetValue = if (selected) colors.primary else colors.surface,
                    animationSpec = tween(150),
                    label = "search-scope-bg",
                )
                val chipFg by animateColorAsState(
                    targetValue = if (selected) colors.onPrimary else colors.inkSecondary,
                    animationSpec = tween(150),
                    label = "search-scope-fg",
                )
                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(chipBg)
                        .clickable { onScopeChange(filter) }
                        .padding(horizontal = 15.dp)
                        .testTag("search_scope_${filter.name.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = chipFg,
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
                if (quickSettings.isNotEmpty()) {
                    Text(
                        text = "Quick settings",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.6.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = colors.inkMuted,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(MintShapes.md))
                            .background(colors.surface),
                    ) {
                        quickSettings.forEachIndexed { idx, act ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    thickness = 0.75.dp,
                                    color = colors.hairline,
                                )
                            }
                            UniversalSearchActionRow(
                                action = act,
                                highlightQuery = "",
                                onClick = {
                                    MintHaptics.tap(view)
                                    act.onInvoke()
                                    if (act.dismissOnInvoke) onClose()
                                },
                            )
                        }
                    }
                } else {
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
            }
        } else if (filtered.isEmpty() && matchedActions.isEmpty() && matchedRoutines.isEmpty()) {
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
                if (matchedActions.isNotEmpty()) {
                    item(key = "search-section-settings") {
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.6.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = colors.inkMuted,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        )
                    }
                    itemsIndexed(matchedActions, key = { _, act -> "search-act:${act.id}" }) { index, act ->
                        if (index > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 20.dp),
                                thickness = 0.75.dp,
                                color = colors.hairline,
                            )
                        }
                        UniversalSearchActionRow(
                            action = act,
                            highlightQuery = cleanQuery,
                            modifier = Modifier.padding(horizontal = 4.dp),
                            onClick = {
                                MintHaptics.tap(view)
                                act.onInvoke()
                                if (act.dismissOnInvoke) onClose()
                            },
                        )
                    }
                }

                if (matchedRoutines.isNotEmpty()) {
                    item(key = "search-section-routines") {
                        Text(
                            text = "Routines",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.6.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = colors.inkMuted,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 6.dp),
                        )
                    }
                    itemsIndexed(matchedRoutines, key = { _, r -> "search-routine:${r.id}" }) { index, routine ->
                        if (index > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 20.dp),
                                thickness = 0.75.dp,
                                color = colors.hairline,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    MintHaptics.tap(view)
                                    onOpenRoutine(routine)
                                }
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                                .testTag("search_routine_${routine.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surface),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Repeat,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = highlightMatch(routine.name, cleanQuery, colors.accent, colors.ink),
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = routine.scheduleDisplay.ifBlank { routine.schedule },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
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
                }

                if (filtered.isNotEmpty()) {
                    if (matchedActions.isNotEmpty() || matchedRoutines.isNotEmpty()) {
                        item(key = "search-section-chats") {
                            Text(
                                text = "Conversations",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 0.6.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = colors.inkMuted,
                                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 6.dp),
                            )
                        }
                    }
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
                            onTogglePin = null,
                            onMarkAsRead = null,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UniversalSearchActionRow(
    action: UniversalSearchAction,
    highlightQuery: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Tinta.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 54.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp)
            .testTag("universal_search_action_${action.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(colors.surfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = null,
                tint = colors.inkSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = highlightMatch(action.title, highlightQuery, colors.accent, colors.ink),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = action.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        when {
            action.isToggle -> {
                Switch(
                    checked = action.checked,
                    onCheckedChange = { onClick() },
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
            !action.badge.isNullOrBlank() -> {
                Text(
                    text = action.badge,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = colors.ink,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.surfaceElevated)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.inkMuted,
                    modifier = Modifier.size(18.dp),
                )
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

/**
 * Unified Borderless Spotlight + Flat Popover (Popup-anchored, matching Chat's EditorialMessagePopover).
 */
@Composable
private fun HomeRowContextPopover(
    expanded: Boolean,
    item: HomeListItem,
    canPinShortcuts: Boolean,
    onDismiss: () -> Unit,
    onMarkAsRead: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit,
    onPinToHomeScreen: () -> Unit,
) {
    if (!expanded) return
    val colors = Tinta.colors
    val density = LocalDensity.current
    val skyAccent = colors.accent
    val marginPx = with(density) { 14.dp.roundToPx() }
    val gapPx = with(density) { 8.dp.roundToPx() }
    val topSafePx = with(density) { 56.dp.roundToPx() }

    val positionProvider = remember(marginPx, gapPx, topSafePx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val maxX = (windowSize.width - popupContentSize.width - marginPx)
                    .coerceAtLeast(marginPx)
                val x = (anchorBounds.right - popupContentSize.width - marginPx).coerceIn(marginPx, maxX)
                val belowY = anchorBounds.bottom + gapPx
                val maxY = (windowSize.height - popupContentSize.height - marginPx)
                    .coerceAtLeast(topSafePx)
                val y = if (belowY <= maxY) {
                    belowY
                } else {
                    (anchorBounds.top - popupContentSize.height - gapPx).coerceIn(topSafePx, maxY)
                }
                return IntOffset(x, y)
            }
        }
    }

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        val enterAnim = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            enterAnim.animateTo(
                1f,
                spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
            )
        }
        Surface(
            color = colors.surfaceElevated,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.75.dp, colors.hairline),
            shadowElevation = 8.dp,
            tonalElevation = 0.dp,
            modifier = Modifier
                .widthIn(min = 216.dp, max = 248.dp)
                .graphicsLayer {
                    val p = enterAnim.value
                    alpha = p.coerceIn(0f, 1f)
                    val s = 0.90f + 0.10f * p
                    scaleX = s
                    scaleY = s
                    transformOrigin = TransformOrigin(0.85f, 0f)
                }
                .testTag("home_context_popover"),
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                if (item.unreadCount > 0) {
                    HomePopoverRow(
                        label = "Mark as read",
                        icon = Icons.Rounded.Check,
                        tint = skyAccent,
                        testTag = "home_popover_mark_read",
                        onClick = onMarkAsRead,
                    )
                }
                HomePopoverRow(
                    label = if (item.isPinned) "Unpin" else "Pin to top",
                    icon = Icons.Rounded.PushPin,
                    tint = colors.ink,
                    testTag = "home_popover_pin",
                    onClick = onTogglePin,
                )
                if (item.kind == HomeItemKind.AGENT) {
                    HomePopoverRow(
                        label = if (item.isMuted) "Unmute notifications" else "Mute notifications",
                        icon = if (item.isMuted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                        tint = colors.ink,
                        testTag = "home_popover_mute",
                        onClick = onToggleMute,
                    )
                }
                if (canPinShortcuts) {
                    HomePopoverRow(
                        label = "Add to home screen",
                        icon = Icons.Rounded.AddToHomeScreen,
                        tint = colors.ink,
                        testTag = "home_popover_shortcut",
                        onClick = onPinToHomeScreen,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomePopoverRow(
    label: String,
    icon: ImageVector,
    tint: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tactilePress(interaction, 0.97f)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        )
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint.copy(alpha = 0.85f),
            modifier = Modifier.size(16.dp),
        )
    }
}
