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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.ViewKanban
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import dev.hermes.android.R
import dev.hermes.android.core.database.CachedMessageSearchHit
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.DEFAULT_BUDDY_VISOR_HEX
import dev.hermes.android.core.model.HermesProject
import dev.hermes.android.core.model.HermesRoutine
import dev.hermes.android.core.model.HomeFilter
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.HomeListItem
import dev.hermes.android.core.model.KanbanTask
import dev.hermes.android.core.model.PreviewTextFormatter
import dev.hermes.android.core.model.TimestampFormat
import dev.hermes.android.core.model.ProjectKanbanState
import dev.hermes.android.core.model.ProjectSessionSummary
import dev.hermes.android.core.model.RoutineStatus
import dev.hermes.android.core.model.sortHomeItems
import dev.hermes.android.core.updater.ReleaseInfo
import dev.hermes.android.ui.chat.BuddyShapeGrid
import dev.hermes.android.ui.chat.BuddyVisorSwatchesRow
import dev.hermes.android.ui.components.AgentAccentSwatches
import dev.hermes.android.ui.components.AgentAvatar
import dev.hermes.android.ui.components.AgentPickerFieldRow
import dev.hermes.android.ui.components.GroupDuoBuddy
import dev.hermes.android.ui.components.HorizontalEdgeFadeBox
import dev.hermes.android.ui.components.MidnightMintBuddy
import dev.hermes.android.ui.components.MultiAgentPickerFieldRow
import dev.hermes.android.ui.components.MultiAgentPickerSheet
import dev.hermes.android.ui.components.ProjectBuddyBadge
import dev.hermes.android.ui.components.RollingCounterText
import dev.hermes.android.ui.components.SingleAgentPickerSheet
import dev.hermes.android.ui.components.TintaElasticOverscrollContainer
import dev.hermes.android.ui.components.rememberTintaElasticOverscrollState
import dev.hermes.android.ui.components.tintaMinTouchTarget
import dev.hermes.android.ui.routines.CreateOrEditRoutineScreen
import dev.hermes.android.ui.routines.RoutinesListContent
import dev.hermes.android.ui.theme.LocalReducedMotion
import dev.hermes.android.ui.theme.LocalUse24HourClock
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintMotion
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.Tinta
import dev.hermes.android.ui.theme.contrastInkOn
import dev.hermes.android.ui.theme.sharedBuddyElement
import dev.hermes.android.ui.theme.tactilePress
import kotlinx.coroutines.launch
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
    isRefreshingHome: Boolean = false,
    onRefreshHome: (() -> Unit)? = null,
    onRefreshCatalog: () -> Unit = {},
    onPinToHomeScreen: (HomeListItem) -> Unit = {},
    onCreateGroup: (name: String, memberIds: List<String>, context: String?) -> Unit = { _, _, _ -> },
    onCreateProject: (name: String, path: String?, profile: String?, description: String?) -> Unit = { _, _, _, _ -> },
    onCreateAgent: (name: String, description: String?, soul: String?, buddyShape: BuddyShape?, accentHex: Long?, visorHex: Long?) -> Unit = { _, _, _, _, _, _ -> },
    onOpenSettings: () -> Unit,
    onOpenUpdateSheet: () -> Unit,
    projects: List<HermesProject> = emptyList(),
    projectSessions: Map<String, List<ProjectSessionSummary>> = emptyMap(),
    projectKanban: Map<String, ProjectKanbanState> = emptyMap(),
    cachedMessageHits: List<CachedMessageSearchHit> = emptyList(),
    isServerConfigured: Boolean = true,
    onSearchQueryChanged: (String) -> Unit = {},
    onOpenProjectSession: (String, ProjectSessionSummary) -> Unit = { _, _ -> },
    onOpenKanbanTask: (String, String) -> Unit = { _, _ -> },
    onOpenMessageHit: (CachedMessageSearchHit) -> Unit = {},
    onOpenSearchMessageHit: ((CachedMessageSearchHit, String) -> Unit)? = null,
    onOpenSearchItem: ((HomeListItem, String) -> Unit)? = null,
    onOpenConnect: () -> Unit = {},
    runningRoutineIds: Set<String> = emptySet(),
    onEnterRoutines: () -> Unit = {},
) {
    val view = LocalView.current
    val colors = Tinta.colors
    val density = LocalDensity.current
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
    var savedFilterName by rememberSaveable(initialFilter) { mutableStateOf(initialFilter.name) }
    val savedFilter = remember(savedFilterName) {
        HomeFilter.entries.firstOrNull { it.name == savedFilterName } ?: initialFilter
    }
    val initialPageIndex = remember(savedFilter, filters) {
        filters.indexOf(savedFilter).takeIf { it >= 0 } ?: 0
    }
    val pagerState = rememberPagerState(initialPage = initialPageIndex, pageCount = { filters.size })
    val activeFilter = filters.getOrElse(pagerState.currentPage) { HomeFilter.ALL }
    LaunchedEffect(filters.size) {
        if (pagerState.currentPage >= filters.size) {
            pagerState.scrollToPage(0)
        }
    }
    var lastHapticPage by rememberSaveable { mutableIntStateOf(initialPageIndex) }

    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchScopeName by rememberSaveable { mutableStateOf(HomeFilter.ALL.name) }
    val searchScope = HomeFilter.entries.firstOrNull { it.name == searchScopeName } ?: HomeFilter.ALL
    var contextRowItem by remember { mutableStateOf<HomeListItem?>(null) }
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    var showCreateAgentSheet by rememberSaveable { mutableStateOf(false) }
    var showCreateGroupSheet by rememberSaveable { mutableStateOf(false) }
    var showCreateProjectSheet by rememberSaveable { mutableStateOf(false) }
    var showCreateRoutineSheet by rememberSaveable { mutableStateOf(false) }
    var dockWidthPx by remember { mutableIntStateOf(0) }

    val triggerHomeRefresh: () -> Unit = {
        if (!isRefreshingHome) {
            if (onRefreshHome != null) {
                onRefreshHome()
            } else {
                onRefreshCatalog()
                onRefreshRoutines()
            }
        }
    }

    val homeElasticState = rememberTintaElasticOverscrollState(
        allowTop = true,
        allowBottom = true,
        maxTopDisp = 66.dp,
        maxBottomDisp = 52.dp,
        topThresholdDisp = 42.dp,
        onTopThresholdCrossed = { MintHaptics.thresholdPop(view) },
        onTopThresholdRelease = {
            triggerHomeRefresh()
        },
    )

    LaunchedEffect(pagerState.currentPage, filters) {
        val currentFilter = filters.getOrElse(pagerState.currentPage) { HomeFilter.ALL }
        savedFilterName = currentFilter.name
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
                onSearchQueryChanged("")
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
            contentWindowInsets = WindowInsets.systemBars
                .union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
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
                            text = if (activeFilter == HomeFilter.ROUTINES) {
                                stringResource(R.string.home_tab_routines)
                            } else {
                                stringResource(R.string.app_name)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.ink,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            val searchInteraction = remember { MutableInteractionSource() }
                            IconButton(
                                onClick = {
                                    MintHaptics.tap(view)
                                    searchScopeName = (if (activeFilter == HomeFilter.ROUTINES) HomeFilter.ALL else activeFilter).name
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
                                    contentDescription = stringResource(R.string.action_search),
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
                                    contentDescription = stringResource(R.string.settings_title),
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
                        runningRoutineIds = runningRoutineIds,
                        onEnterRoutines = onEnterRoutines,
                        onCreateRoutine = { showCreateRoutineSheet = true },
                        elasticOverscrollState = homeElasticState,
                    )
                    return@HorizontalPager
                }
                val pageItems = remember(visibleItems, pageFilter) {
                    sortHomeItems(items = visibleItems, filter = pageFilter, query = "")
                }
                val agentsById = remember(agents) { agents.associateBy { it.id } }
                TintaElasticOverscrollContainer(
                    state = homeElasticState,
                    modifier = Modifier.fillMaxSize(),
                ) {
                LazyColumn(
                    state = pageListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 172.dp),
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
                                        text = stringResource(R.string.home_offline_banner),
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
                                        .tintaMinTouchTarget()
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
                                        text = stringResource(R.string.home_update_ready, availableUpdate.versionTag),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.inkSecondary,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = stringResource(R.string.action_update),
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
                                        .padding(vertical = 72.dp, horizontal = 32.dp)
                                        .testTag("home_empty_state_${pageFilter.name.lowercase()}"),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    MidnightMintBuddy(
                                        mood = BuddyMood.SLEEPING,
                                        size = 76.dp,
                                        showDisc = false,
                                    )
                                    Text(
                                        text = stringResource(R.string.home_empty_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.ink,
                                    )
                                    Text(
                                        text = stringResource(R.string.home_empty_subtitle),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.inkMuted,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        when (pageFilter) {
                                            HomeFilter.ALL -> {
                                                if (!isServerConfigured) {
                                                    Button(
                                                        onClick = {
                                                            MintHaptics.tap(view)
                                                            onOpenConnect()
                                                        },
                                                        shape = CircleShape,
                                                        modifier = Modifier
                                                            .tintaMinTouchTarget()
                                                            .testTag("empty_cta_connect_server"),
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = colors.primary,
                                                            contentColor = colors.onPrimary,
                                                        ),
                                                    ) {
                                                        Text(
                                                            text = stringResource(R.string.home_empty_cta_connect),
                                                            style = MaterialTheme.typography.labelMedium,
                                                        )
                                                    }
                                                }
                                                Button(
                                                    onClick = {
                                                        MintHaptics.tap(view)
                                                        showCreateAgentSheet = true
                                                    },
                                                    shape = CircleShape,
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = colors.surfaceElevated,
                                                        contentColor = colors.ink,
                                                    ),
                                                    modifier = Modifier
                                                        .tintaMinTouchTarget()
                                                        .testTag("empty_cta_create_agent"),
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.home_empty_cta_agent),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = colors.ink,
                                                    )
                                                }
                                                if (showGroups && agents.size >= 2) {
                                                    Button(
                                                        onClick = {
                                                            MintHaptics.tap(view)
                                                            showCreateGroupSheet = true
                                                        },
                                                        shape = CircleShape,
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = colors.surfaceElevated,
                                                            contentColor = colors.ink,
                                                        ),
                                                        modifier = Modifier
                                                            .tintaMinTouchTarget()
                                                            .testTag("empty_cta_create_group"),
                                                    ) {
                                                        Text(
                                                            text = stringResource(R.string.home_empty_cta_group),
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = colors.ink,
                                                        )
                                                    }
                                                }
                                            }
                                            HomeFilter.AGENTS -> {
                                                Button(
                                                    onClick = {
                                                        MintHaptics.tap(view)
                                                        showCreateAgentSheet = true
                                                    },
                                                    shape = CircleShape,
                                                    modifier = Modifier
                                                        .tintaMinTouchTarget()
                                                        .testTag("empty_cta_create_agent"),
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = colors.primary,
                                                        contentColor = colors.onPrimary,
                                                    ),
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.home_empty_cta_agent),
                                                        style = MaterialTheme.typography.labelMedium,
                                                    )
                                                }
                                            }
                                            HomeFilter.GROUPS -> {
                                                Button(
                                                    onClick = {
                                                        MintHaptics.tap(view)
                                                        showCreateGroupSheet = true
                                                    },
                                                    shape = CircleShape,
                                                    modifier = Modifier
                                                        .tintaMinTouchTarget()
                                                        .testTag("empty_cta_create_group"),
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = colors.primary,
                                                        contentColor = colors.onPrimary,
                                                    ),
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.home_empty_cta_group),
                                                        style = MaterialTheme.typography.labelMedium,
                                                    )
                                                }
                                            }
                                            HomeFilter.PROJECTS -> {
                                                Button(
                                                    onClick = {
                                                        MintHaptics.tap(view)
                                                        showCreateProjectSheet = true
                                                    },
                                                    shape = CircleShape,
                                                    modifier = Modifier
                                                        .tintaMinTouchTarget()
                                                        .testTag("empty_cta_create_project"),
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = colors.primary,
                                                        contentColor = colors.onPrimary,
                                                    ),
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.home_empty_cta_project),
                                                        style = MaterialTheme.typography.labelMedium,
                                                    )
                                                }
                                            }
                                            HomeFilter.ROUTINES -> Unit
                                        }
                                    }
                                }
                            }
                        }

                        itemsIndexed(
                            items = pageItems,
                            key = { _, item -> "${pageFilter.name}:${item.key}" },
                            contentType = { _, item -> item.kind },
                        ) { _, item ->
                            val isSpotlighted = contextRowItem?.key == item.key
                            val isDimmed = contextRowItem != null && !isSpotlighted
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem(
                                        placementSpec = spring(
                                            dampingRatio = 0.82f,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                    ),
                            ) {
                                HomeChatRow(
                                    item = item,
                                    avatarDataUrl = if (item.kind == HomeItemKind.AGENT) {
                                        agentsById[item.targetId]?.avatarDataUrl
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

        // Elastic pull-to-refresh pill emerging inside the opened top space (borderless, zero shadow)
        val topPullPx = homeElasticState.topPullDispPx
        val pullProgress = (topPullPx / homeElasticState.topThresholdDispPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val showRefreshPill = !searchOpen && (isRefreshingHome || pullProgress > 0.14f)
        if (showRefreshPill) {
            val ready = !isRefreshingHome && homeElasticState.isTopThresholdReached
            val pillAlpha = if (isRefreshingHome) 1f else ((pullProgress - 0.14f) / 0.55f).coerceIn(0f, 1f)
            val pillScale = if (isRefreshingHome) 1f else (0.86f + 0.14f * pullProgress)
            val pillTranslationY = if (isRefreshingHome) {
                4f
            } else {
                (topPullPx * 0.18f - 6f).coerceIn(-6f, 12f)
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 60.dp)
                    .graphicsLayer {
                        alpha = pillAlpha
                        scaleX = pillScale
                        scaleY = pillScale
                        translationY = pillTranslationY
                    }
                    .testTag("home_pull_refresh_indicator"),
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (ready) colors.primary else colors.surfaceElevated)
                        .padding(horizontal = 13.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isRefreshingHome) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 1.8.dp,
                            color = colors.ink,
                            trackColor = colors.surface3,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = if (ready) colors.onPrimary else colors.inkSecondary,
                            modifier = Modifier
                                .size(14.dp)
                                .graphicsLayer { rotationZ = pullProgress * 180f },
                        )
                    }
                    Text(
                        text = when {
                            isRefreshingHome -> stringResource(R.string.home_refreshing)
                            ready -> stringResource(R.string.home_release_to_refresh)
                            else -> stringResource(R.string.home_pull_to_refresh)
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = if (ready) colors.onPrimary else colors.inkSecondary,
                    )
                }
            }
        }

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
                .then(
                    if (dockWidthPx > 0) {
                        Modifier.width(with(density) { dockWidthPx.toDp() })
                    } else {
                        Modifier.widthIn(max = 316.dp).fillMaxWidth()
                    },
                )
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
                        label = stringResource(R.string.home_new_routine),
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
                        label = stringResource(R.string.home_new_project),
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
                        label = stringResource(R.string.home_new_group),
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
                    label = stringResource(R.string.home_new_agent),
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
        val dockIndicators = remember(visibleItems, routines, runningRoutineIds, activeFilter) {
            mapOf(
                HomeFilter.ALL to visibleItems.any { it.unreadCount > 0 || it.hasPendingApproval },
                HomeFilter.AGENTS to visibleItems.any { it.kind == HomeItemKind.AGENT && (it.unreadCount > 0 || it.hasPendingApproval) },
                HomeFilter.GROUPS to visibleItems.any { it.kind == HomeItemKind.GROUP && (it.unreadCount > 0 || it.hasPendingApproval) },
                HomeFilter.PROJECTS to visibleItems.any { it.kind == HomeItemKind.PROJECT && (it.unreadCount > 0 || it.hasPendingApproval) },
                HomeFilter.ROUTINES to routines.any {
                    it.status == RoutineStatus.RUNNING ||
                        it.id in runningRoutineIds ||
                        it.status == RoutineStatus.ERROR ||
                        it.status == RoutineStatus.WARNING
                },
            )
        }
        TintaMorphDock(
            activeFilter = activeFilter,
            enabledFilters = filters,
            tabIndicators = dockIndicators,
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
                .onSizeChanged { dockWidthPx = it.width }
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
                projects = if (showProjects) projects else emptyList(),
                projectSessions = if (showProjects) projectSessions else emptyMap(),
                projectKanban = if (showProjects) projectKanban else emptyMap(),
                cachedMessageHits = cachedMessageHits,
                universalSearchEnabled = universalSearchEnabled,
                universalSearchActions = if (universalSearchEnabled) universalSearchActions else emptyList(),
                query = searchQuery,
                scope = searchScope,
                showGroups = showGroups,
                showProjects = showProjects,
                offline = isOfflineBannerVisible,
                onQueryChange = {
                    searchQuery = it
                    onSearchQueryChanged(it)
                },
                onScopeChange = {
                    MintHaptics.tick(view)
                    searchScopeName = it.name
                },
                onClose = {
                    MintHaptics.tap(view)
                    searchOpen = false
                    searchQuery = ""
                    onSearchQueryChanged("")
                },
                onOpenRoutine = { routine ->
                    searchOpen = false
                    searchQuery = ""
                    onSearchQueryChanged("")
                    onOpenRoutine(routine)
                },
                onOpenProjectSession = { projectId, summary ->
                    MintHaptics.tap(view)
                    searchOpen = false
                    searchQuery = ""
                    onSearchQueryChanged("")
                    onOpenProjectSession(projectId, summary)
                },
                onOpenKanbanTask = { projectId, taskId ->
                    MintHaptics.tap(view)
                    searchOpen = false
                    searchQuery = ""
                    onSearchQueryChanged("")
                    onOpenKanbanTask(projectId, taskId)
                },
                onOpenMessageHit = { hit ->
                    val activeQuery = searchQuery.trim()
                    MintHaptics.tap(view)
                    searchOpen = false
                    searchQuery = ""
                    onSearchQueryChanged("")
                    if (onOpenSearchMessageHit != null) {
                        onOpenSearchMessageHit(hit, activeQuery)
                    } else {
                        onOpenMessageHit(hit)
                    }
                },
                onOpenItem = { item ->
                    val activeQuery = searchQuery.trim()
                    MintHaptics.tap(view)
                    searchOpen = false
                    searchQuery = ""
                    onSearchQueryChanged("")
                    if (onOpenSearchItem != null && activeQuery.isNotEmpty()) {
                        onOpenSearchItem(item, activeQuery)
                    } else {
                        onOpenItem(item)
                    }
                },
            )
        }

        // Full-Screen Create Agent View
        AnimatedVisibility(
            visible = showCreateAgentSheet,
            enter = fadeIn(tween(160)) + slideInVertically(tween(200)) { it / 12 },
            exit = fadeOut(tween(130)) + slideOutVertically(tween(150)) { it / 12 },
        ) {
            var agentName by rememberSaveable { mutableStateOf("") }
            var agentRole by rememberSaveable { mutableStateOf("") }
            var agentSoul by rememberSaveable { mutableStateOf("") }
            var selectedShapeName by rememberSaveable { mutableStateOf(BuddyShape.CIRCLE.name) }
            val selectedShape = BuddyShape.entries.firstOrNull { it.name == selectedShapeName } ?: BuddyShape.CIRCLE
            var selectedAccent by rememberSaveable { mutableLongStateOf(AgentAccentSwatches.first()) }
            var selectedVisor by rememberSaveable { mutableLongStateOf(DEFAULT_BUDDY_VISOR_HEX) }
            val resetAgentForm = {
                agentName = ""
                agentRole = ""
                agentSoul = ""
                selectedShapeName = BuddyShape.CIRCLE.name
                selectedAccent = AgentAccentSwatches.first()
                selectedVisor = DEFAULT_BUDDY_VISOR_HEX
            }
            FullScreenCreateScaffold(
                title = stringResource(R.string.home_create_agent_title),
                confirmLabel = stringResource(R.string.action_create),
                confirmEnabled = agentName.isNotBlank(),
                testTag = "create_agent_sheet",
                onCancel = {
                    resetAgentForm()
                    showCreateAgentSheet = false
                },
                onConfirm = {
                    MintHaptics.confirm(view)
                    onCreateAgent(
                        agentName.trim(),
                        agentRole.trim().ifBlank { null },
                        agentSoul.trim().ifBlank { null },
                        selectedShape,
                        selectedAccent,
                        selectedVisor,
                    )
                    resetAgentForm()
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
                        visorColor = Color(selectedVisor),
                        shape = selectedShape,
                        animationSeed = "create:${selectedShape.wireValue}",
                        showDisc = false,
                    )
                }
                Text(
                    text = stringResource(R.string.agent_profile_buddy_style),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkMuted,
                )
                BuddyShapeGrid(
                    selectedShape = selectedShape,
                    accentColor = Color(selectedAccent),
                    visorColor = Color(selectedVisor),
                    onSelectShape = { shape ->
                        MintHaptics.tap(view)
                        selectedShapeName = shape.name
                    },
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AgentAccentSwatches.forEach { swatchHex ->
                        val isSelected = (swatchHex and 0xFFFFFFL) == (selectedAccent and 0xFFFFFFL)
                        Box(
                            modifier = Modifier
                                .tintaMinTouchTarget()
                                .clip(CircleShape)
                                .clickable {
                                    MintHaptics.tap(view)
                                    selectedAccent = swatchHex
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(swatchHex))
                                    .border(
                                        width = if (isSelected) 2.dp else 0.dp,
                                        color = if (isSelected) colors.ink else Color.Transparent,
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = stringResource(R.string.cd_selected_color),
                                        tint = contrastInkOn(Color(swatchHex)),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                TintaSheetTextField(
                    value = agentName,
                    onValueChange = { agentName = it },
                    label = stringResource(R.string.home_create_agent_name_label),
                    placeholder = stringResource(R.string.home_create_agent_name_hint),
                )
                TintaSheetTextField(
                    value = agentRole,
                    onValueChange = { agentRole = it },
                    label = stringResource(R.string.home_create_agent_role_label),
                    placeholder = stringResource(R.string.home_create_agent_role_hint),
                )
                TintaSheetTextField(
                    value = agentSoul,
                    onValueChange = { agentSoul = it },
                    label = stringResource(R.string.home_create_agent_instructions_label),
                    placeholder = stringResource(R.string.home_create_agent_instructions_hint),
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
                            selectedVisor,
                        )
                        resetAgentForm()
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
                    Text(stringResource(R.string.home_create_agent_cta), style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Full-Screen Create Group View
        AnimatedVisibility(
            visible = showCreateGroupSheet,
            enter = fadeIn(tween(160)) + slideInVertically(tween(200)) { it / 12 },
            exit = fadeOut(tween(130)) + slideOutVertically(tween(150)) { it / 12 },
        ) {
            var groupName by rememberSaveable { mutableStateOf("") }
            var groupContext by rememberSaveable { mutableStateOf("") }
            val memberListSaver = remember {
                listSaver<List<String>, String>(
                    save = { it },
                    restore = { it },
                )
            }
            var selectedMembers by rememberSaveable(agents, stateSaver = memberListSaver) {
                mutableStateOf(agents.take(2).map { it.id })
            }
            val validGroupMembers = selectedMembers.size in 2..6
            val resetGroupForm = {
                groupName = ""
                groupContext = ""
                selectedMembers = agents.take(2).map { it.id }
            }
            FullScreenCreateScaffold(
                title = stringResource(R.string.home_create_group_title),
                confirmLabel = stringResource(R.string.action_create),
                confirmEnabled = groupName.isNotBlank() && validGroupMembers,
                testTag = "create_group_screen",
                onCancel = {
                    resetGroupForm()
                    showCreateGroupSheet = false
                },
                onConfirm = {
                    MintHaptics.confirm(view)
                    onCreateGroup(groupName.trim(), selectedMembers, groupContext.trim().ifBlank { null })
                    resetGroupForm()
                    showCreateGroupSheet = false
                },
            ) {
                TintaSheetTextField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    label = stringResource(R.string.home_create_group_name_label),
                    placeholder = stringResource(R.string.home_create_group_name_hint),
                    modifier = Modifier.testTag("create_group_name_field"),
                )
                var showGroupMembersPicker by rememberSaveable { mutableStateOf(false) }
                val pickedGroupAgents = remember(agents, selectedMembers) {
                    selectedMembers.mapNotNull { id -> agents.firstOrNull { it.id == id } }
                }
                val groupMembersSubtitle = when {
                    pickedGroupAgents.isEmpty() -> stringResource(R.string.home_create_group_selected_count, 0, 2, 6)
                    pickedGroupAgents.size <= 3 -> pickedGroupAgents.joinToString(", ") { it.displayName }
                    else -> stringResource(
                        R.string.settings_agents_summary_overflow,
                        pickedGroupAgents.take(2).joinToString(", ") { it.displayName },
                        pickedGroupAgents.size - 2,
                    )
                }
                MultiAgentPickerFieldRow(
                    label = stringResource(R.string.home_create_group_agents_label),
                    selectedAgents = pickedGroupAgents,
                    summaryLabel = stringResource(R.string.home_create_group_selected_count, selectedMembers.size, 2, 6),
                    subtitle = groupMembersSubtitle,
                    testTag = "create_group_agents_picker",
                    onClick = { showGroupMembersPicker = true },
                )
                if (showGroupMembersPicker && agents.isNotEmpty()) {
                    MultiAgentPickerSheet(
                        title = stringResource(R.string.home_create_group_agents_label),
                        agents = agents,
                        selectedAgentIds = selectedMembers.toSet(),
                        minSelection = 0,
                        maxSelection = 6,
                        onToggleAgent = { agentId ->
                            selectedMembers = if (agentId in selectedMembers) {
                                selectedMembers - agentId
                            } else if (selectedMembers.size < 6) {
                                selectedMembers + agentId
                            } else {
                                selectedMembers
                            }
                        },
                        onDismiss = { showGroupMembersPicker = false },
                    )
                }
                TintaSheetTextField(
                    value = groupContext,
                    onValueChange = { groupContext = it },
                    label = stringResource(R.string.home_create_group_context_label),
                    placeholder = stringResource(R.string.home_create_group_context_hint),
                    singleLine = false,
                    minLines = 3,
                    maxLines = 5,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = {
                        MintHaptics.confirm(view)
                        onCreateGroup(groupName.trim(), selectedMembers, groupContext.trim().ifBlank { null })
                        resetGroupForm()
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
                    Text(stringResource(R.string.home_create_group_cta), style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Full-Screen Create Project View
        AnimatedVisibility(
            visible = showCreateProjectSheet,
            enter = fadeIn(tween(160)) + slideInVertically(tween(200)) { it / 12 },
            exit = fadeOut(tween(130)) + slideOutVertically(tween(150)) { it / 12 },
        ) {
            var projectName by rememberSaveable { mutableStateOf("") }
            var projectPath by rememberSaveable { mutableStateOf("") }
            var projectDesc by rememberSaveable { mutableStateOf("") }
            var selectedAgentId by rememberSaveable(agents) { mutableStateOf(agents.firstOrNull()?.id ?: "default") }
            val resetProjectForm = {
                projectName = ""
                projectPath = ""
                projectDesc = ""
                selectedAgentId = agents.firstOrNull()?.id ?: "default"
            }
            FullScreenCreateScaffold(
                title = stringResource(R.string.home_create_project_title),
                confirmLabel = stringResource(R.string.action_create),
                confirmEnabled = projectName.isNotBlank(),
                testTag = "create_project_screen",
                onCancel = {
                    resetProjectForm()
                    showCreateProjectSheet = false
                },
                onConfirm = {
                    MintHaptics.confirm(view)
                    onCreateProject(
                        projectName.trim(),
                        projectPath.trim().ifBlank { null },
                        selectedAgentId,
                        projectDesc.trim().ifBlank { null },
                    )
                    resetProjectForm()
                    showCreateProjectSheet = false
                },
            ) {
                TintaSheetTextField(
                    value = projectName,
                    onValueChange = { projectName = it },
                    label = stringResource(R.string.home_create_project_name_label),
                    placeholder = stringResource(R.string.home_create_project_name_hint),
                    modifier = Modifier.testTag("create_project_name_field"),
                )
                TintaSheetTextField(
                    value = projectPath,
                    onValueChange = { projectPath = it },
                    label = stringResource(R.string.home_create_project_path_label),
                    placeholder = stringResource(R.string.home_create_project_path_hint),
                )
                if (agents.isNotEmpty()) {
                    var showProjectAgentPicker by rememberSaveable { mutableStateOf(false) }
                    val selectedProjectAgent = remember(agents, selectedAgentId) {
                        agents.firstOrNull { it.id == selectedAgentId } ?: agents.firstOrNull()
                    }
                    AgentPickerFieldRow(
                        label = stringResource(R.string.home_create_project_default_agent),
                        selectedAgent = selectedProjectAgent,
                        fallbackLabel = selectedProjectAgent?.displayName ?: "",
                        testTag = "create_project_agent_picker",
                        onClick = { showProjectAgentPicker = true },
                    )
                    if (showProjectAgentPicker) {
                        SingleAgentPickerSheet(
                            title = stringResource(R.string.home_create_project_default_agent),
                            agents = agents,
                            selectedAgentId = selectedProjectAgent?.id.orEmpty(),
                            onSelect = { agent -> selectedAgentId = agent.id },
                            onDismiss = { showProjectAgentPicker = false },
                        )
                    }
                }
                TintaSheetTextField(
                    value = projectDesc,
                    onValueChange = { projectDesc = it },
                    label = stringResource(R.string.home_create_project_desc_label),
                    placeholder = stringResource(R.string.home_create_project_desc_hint),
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
                        resetProjectForm()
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
                    Text(stringResource(R.string.home_create_project_cta), style = MaterialTheme.typography.labelLarge)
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
                title = stringResource(R.string.home_new_routine),
                confirmLabel = stringResource(R.string.action_create),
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
    tabIndicators: Map<HomeFilter, Boolean> = emptyMap(),
    isAddMenuOpen: Boolean = false,
    onSelectFilter: (HomeFilter) -> Unit,
    onScrubFilter: (HomeFilter) -> Unit = onSelectFilter,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Tinta.colors
    val tabAll = stringResource(R.string.home_tab_all)
    val tabAgents = stringResource(R.string.home_tab_agents)
    val tabGroups = stringResource(R.string.home_tab_groups)
    val tabProjects = stringResource(R.string.home_tab_projects)
    val tabRoutines = stringResource(R.string.home_tab_routines)
    val tabs = remember(enabledFilters, tabAll, tabAgents, tabGroups, tabProjects, tabRoutines) {
        val catalog = listOf(
            Triple(HomeFilter.ALL, tabAll, Icons.Rounded.ChatBubbleOutline),
            Triple(HomeFilter.AGENTS, tabAgents, Icons.Rounded.SmartToy),
            Triple(HomeFilter.GROUPS, tabGroups, Icons.Rounded.Groups),
            Triple(HomeFilter.PROJECTS, tabProjects, Icons.Rounded.FolderOpen),
            Triple(HomeFilter.ROUTINES, tabRoutines, Icons.Rounded.Repeat),
        )
        catalog.filter { it.first in enabledFilters }
    }
    var tabsRowWidthPx by remember { mutableIntStateOf(1) }
    val tabBoundsPx = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }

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
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val selectedTabIdx = tabs.indexOfFirst { it.first == activeFilter }.coerceAtLeast(0)
        val activeTabBounds = tabBoundsPx[selectedTabIdx]
        val indicatorLeftPx by animateFloatAsState(
            targetValue = activeTabBounds?.first ?: 0f,
            animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
            label = "dock-pill-left",
        )
        val indicatorWidthPx by animateFloatAsState(
            targetValue = activeTabBounds?.let { (l, r) -> (r - l).coerceAtLeast(0f) } ?: 0f,
            animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
            label = "dock-pill-width",
        )
        val dockDensity = LocalDensity.current

        Box(modifier = Modifier.weight(1f, fill = false)) {
            if (activeTabBounds != null && indicatorWidthPx > 1f) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(indicatorLeftPx.roundToInt(), 0) }
                        .width(with(dockDensity) { indicatorWidthPx.toDp() })
                        .height(MintTouch.chip)
                        .clip(CircleShape)
                        .background(colors.surfaceElevated),
                )
            }
            Row(
                modifier = Modifier
                    .onSizeChanged { tabsRowWidthPx = it.width.coerceAtLeast(1) }
                    .pointerInput(tabs) {
                        var currentX = 0f
                        fun resolveTabIndex(x: Float): Int {
                            if (tabBoundsPx.size == tabs.size) {
                                val direct = tabBoundsPx.entries.firstOrNull { (_, range) ->
                                    x >= range.first && x <= range.second
                                }?.key
                                if (direct != null) return direct
                                return tabBoundsPx.entries.minByOrNull { (_, range) ->
                                    val center = (range.first + range.second) * 0.5f
                                    kotlin.math.abs(x - center)
                                }?.key ?: 0
                            }
                            return ((x / tabsRowWidthPx.toFloat()) * tabs.size)
                                .toInt()
                                .coerceIn(0, tabs.lastIndex)
                        }
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                currentX = offset.x
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                currentX = (currentX + dragAmount).coerceIn(0f, tabsRowWidthPx.toFloat())
                                val idx = resolveTabIndex(currentX).coerceIn(0, tabs.lastIndex)
                                onScrubFilter(tabs[idx].first)
                            },
                        )
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                tabs.forEachIndexed { idx, (filter, label, icon) ->
                    val selected = activeFilter == filter
                    val hasIndicator = !selected && (tabIndicators[filter] == true)
                    val interaction = remember { MutableInteractionSource() }
                    val contentTint by animateColorAsState(
                        targetValue = if (selected) colors.ink else colors.inkMuted,
                        animationSpec = tween(180),
                        label = "dock-tab-tint",
                    )
                    Row(
                        modifier = Modifier
                            .onGloballyPositioned { coords ->
                                val left = coords.positionInParent().x
                                tabBoundsPx[idx] = left to (left + coords.size.width.toFloat())
                            }
                            .height(MintTouch.chip)
                            .defaultMinSize(minWidth = 38.dp)
                            .tactilePress(interaction, 0.93f)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                onClick = { onSelectFilter(filter) },
                            )
                            .padding(horizontal = if (selected) 11.dp else 8.dp)
                            .semantics { contentDescription = label }
                            .testTag("home_filter_${filter.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Box {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = contentTint,
                                modifier = Modifier.size(19.dp),
                            )
                            if (hasIndicator) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 3.dp, y = (-2).dp)
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent)
                                        .testTag("dock_indicator_${filter.name.lowercase()}"),
                                )
                            }
                        }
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
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 5.dp),
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        // Inverted circular "+" button inside the dock (rotates smoothly 45° to "×" when speed-dial is open)
        val addInteraction = remember { MutableInteractionSource() }
        val addRotation by animateFloatAsState(
            targetValue = if (isAddMenuOpen) 45f else 0f,
            animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
            label = "dock-add-rotation",
        )
        val cdAdd = when {
            isAddMenuOpen -> stringResource(R.string.home_add_menu_close)
            activeFilter == HomeFilter.AGENTS -> stringResource(R.string.home_new_agent)
            activeFilter == HomeFilter.GROUPS -> stringResource(R.string.home_new_group)
            activeFilter == HomeFilter.PROJECTS -> stringResource(R.string.home_new_project)
            activeFilter == HomeFilter.ROUTINES -> stringResource(R.string.home_new_routine)
            else -> stringResource(R.string.home_add_menu_open)
        }
        Box(
            modifier = Modifier
                .requiredSize(MintTouch.chip)
                .tactilePress(addInteraction, 0.90f)
                .clip(CircleShape)
                .background(if (isAddMenuOpen) colors.surfaceElevated else colors.primary)
                .clickable(
                    interactionSource = addInteraction,
                    indication = null,
                    onClick = onAddClick,
                )
                .semantics { contentDescription = cdAdd }
                .testTag("home_add_fab"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = if (isAddMenuOpen) stringResource(R.string.action_close) else null,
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
        shadowElevation = 6.dp,
        modifier = Modifier
            .tintaMinTouchTarget()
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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .windowInsetsPadding(
                WindowInsets.statusBars.union(
                    WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                ),
            )
            .windowInsetsPadding(
                WindowInsets.navigationBars
                    .union(WindowInsets.ime)
                    .only(WindowInsetsSides.Bottom),
            )
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .tintaMinTouchTarget()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onCancel)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkMuted,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.ink,
            )
            Box(
                modifier = Modifier
                    .tintaMinTouchTarget()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = confirmEnabled, onClick = onConfirm)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = confirmLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (confirmEnabled) colors.accent else colors.inkMuted.copy(alpha = 0.45f),
                )
            }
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
            .tintaMinTouchTarget()
            .height(44.dp)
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
            visorColor = Color(item.visorHex),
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
            primaryVisorColor = Color(item.visorHex),
            secondaryVisorColor = Color(item.secondaryVisorHex),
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
    val pulseState = if (reducedMotion) {
        null
    } else {
        val transition = rememberInfiniteTransition(label = "home-typing-pulse")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 3f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "home-typing-phase",
        )
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        for (dot in 0..2) {
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .graphicsLayer {
                        val pulse = pulseState?.value
                        alpha = if (pulse == null) {
                            0.7f
                        } else {
                            val dist = kotlin.math.abs(pulse - dot)
                            1f - (dist.coerceAtMost(1.2f) / 1.2f) * 0.65f
                        }
                    }
                    .clip(CircleShape)
                    .background(tint),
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

    val pinnedPrefix = stringResource(R.string.home_row_a11y_pinned)
    val mutedPrefix = stringResource(R.string.home_row_a11y_muted)
    val needsOkPrefix = stringResource(R.string.home_row_a11y_needs_ok)
    val draftA11yPrefix = stringResource(R.string.home_row_a11y_draft)
    val labelPin = stringResource(R.string.action_pin_to_top)
    val labelUnpin = stringResource(R.string.action_unpin)
    val labelMarkRead = stringResource(R.string.action_mark_as_read)
    val labelMute = stringResource(R.string.action_mute_notifications)
    val labelUnmute = stringResource(R.string.action_unmute_notifications)

    val accessibleSummary = buildString {
        if (item.isPinned) append(pinnedPrefix)
        if (item.isMuted) append(mutedPrefix)
        append(item.title).append(". ")
        if (item.hasPendingApproval) append(needsOkPrefix)
        if (item.draftPreview != null) append(draftA11yPrefix).append(item.draftPreview).append(". ")
        else append(item.preview).append(". ")
        if (item.timestampLabel.isNotBlank()) append(item.timestampLabel)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = rowAlpha
            }
            .background(if (isSpotlighted) colors.surface else colors.bg)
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
                    actions += CustomAccessibilityAction(if (item.isPinned) labelUnpin else labelPin) {
                        onTogglePin()
                        true
                    }
                }
                if (onMarkAsRead != null && item.unreadCount > 0) {
                    actions += CustomAccessibilityAction(labelMarkRead) {
                        onMarkAsRead()
                        true
                    }
                }
                if (onToggleMute != null) {
                    actions += CustomAccessibilityAction(
                        if (item.isMuted) labelUnmute else labelMute,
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
                                    contentDescription = stringResource(R.string.cd_muted),
                                    tint = colors.inkMuted,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                            if (item.isPinned) {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = stringResource(R.string.cd_pinned),
                                    tint = colors.inkMuted,
                                    modifier = Modifier
                                        .size(13.dp)
                                        .graphicsLayer { rotationZ = 42f },
                                )
                            }
                            if (item.timestampLabel.isNotBlank()) {
                                val use24Hour = LocalUse24HourClock.current
                                Text(
                                    text = TimestampFormat.formatForDisplay(item.timestampLabel, use24Hour),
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
                                    text = item.preview.ifBlank { stringResource(R.string.home_row_waiting_approval) },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.amber,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            item.draftPreview != null && highlightQuery.isBlank() -> {
                                val draftPrefix = stringResource(R.string.home_row_draft_prefix)
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(SpanStyle(color = colors.amber, fontWeight = FontWeight.Medium)) {
                                            append(draftPrefix)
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
                                    BuddyMood.SPEAKING -> stringResource(R.string.home_row_writing)
                                    BuddyMood.USING_TOOL -> stringResource(R.string.home_row_working)
                                    else -> stringResource(R.string.home_row_thinking)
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
    projects: List<HermesProject> = emptyList(),
    projectSessions: Map<String, List<ProjectSessionSummary>> = emptyMap(),
    projectKanban: Map<String, ProjectKanbanState> = emptyMap(),
    cachedMessageHits: List<CachedMessageSearchHit> = emptyList(),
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
    onOpenProjectSession: (String, ProjectSessionSummary) -> Unit = { _, _ -> },
    onOpenKanbanTask: (String, String) -> Unit = { _, _ -> },
    onOpenMessageHit: (CachedMessageSearchHit) -> Unit = {},
    onOpenItem: (HomeListItem) -> Unit,
) {
    val view = LocalView.current
    val colors = Tinta.colors
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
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
    val matchedProjectSessions = remember(showProjects, projects, projectSessions, cleanQuery, scope) {
        if (!showProjects || cleanQuery.isEmpty() || (scope != HomeFilter.ALL && scope != HomeFilter.PROJECTS)) {
            emptyList()
        } else {
            val tokens = cleanQuery.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
            val projectMap = projects.associateBy { it.id }
            projectSessions.entries.flatMap { (projectId, summaries) ->
                val project = projectMap[projectId]
                summaries.mapNotNull { summary ->
                    val haystack = "${project?.label.orEmpty()} ${summary.title} ${summary.preview} ${summary.branch} ${summary.agentProfileId}".lowercase()
                    if (tokens.all { it in haystack }) Triple(projectId, project, summary) else null
                }
            }
        }
    }
    val matchedKanbanTasks = remember(showProjects, projects, projectKanban, cleanQuery, scope) {
        if (!showProjects || cleanQuery.isEmpty() || (scope != HomeFilter.ALL && scope != HomeFilter.PROJECTS)) {
            emptyList()
        } else {
            val tokens = cleanQuery.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
            val projectMap = projects.associateBy { it.id }
            projectKanban.entries.flatMap { (projectId, kanban) ->
                val projectLabel = projectMap[projectId]?.label.orEmpty()
                kanban.tasks.mapNotNull { task ->
                    val haystack = "$projectLabel ${task.title} ${task.description} ${task.branch} ${task.stage.label} ${task.agentProfileId} ${task.statusNote}".lowercase()
                    if (tokens.all { it in haystack }) Triple(projectId, projectLabel, task) else null
                }
            }
        }
    }
    val matchedMessageHits = remember(cachedMessageHits, cleanQuery, scope, showGroups, showProjects) {
        if (cleanQuery.isEmpty()) {
            emptyList()
        } else {
            cachedMessageHits.filter { hit ->
                val allowedByVisibility = when {
                    hit.sessionKey.startsWith("group:") -> showGroups
                    hit.sessionKey.startsWith("project:") -> showProjects
                    else -> true
                }
                val allowedByScope = when (scope) {
                    HomeFilter.ALL -> true
                    HomeFilter.AGENTS -> hit.sessionKey.startsWith("agent:")
                    HomeFilter.GROUPS -> hit.sessionKey.startsWith("group:")
                    HomeFilter.PROJECTS -> hit.sessionKey.startsWith("project:")
                    HomeFilter.ROUTINES -> false
                }
                allowedByVisibility && allowedByScope
            }
        }
    }
    val itemTitleByKey = remember(items) { items.associate { it.key to it.title } }
    val quickItems = remember(items) {
        val pinned = items.filter { it.isPinned }
        (pinned + items.filterNot { it.isPinned }).take(6)
    }
    val quickSettings = remember(universalSearchEnabled, universalSearchActions) {
        if (!universalSearchEnabled) emptyList() else universalSearchActions.take(4)
    }
    val tabAll = stringResource(R.string.home_tab_all)
    val tabAgents = stringResource(R.string.home_tab_agents)
    val tabGroups = stringResource(R.string.home_tab_groups)
    val tabProjects = stringResource(R.string.home_tab_projects)
    val tabRoutines = stringResource(R.string.home_tab_routines)
    val scopes = remember(showGroups, showProjects, universalSearchEnabled, routines, tabAll, tabAgents, tabGroups, tabProjects, tabRoutines) {
        buildList {
            add(HomeFilter.ALL to tabAll)
            add(HomeFilter.AGENTS to tabAgents)
            if (showGroups) add(HomeFilter.GROUPS to tabGroups)
            if (showProjects) add(HomeFilter.PROJECTS to tabProjects)
            if (universalSearchEnabled && routines.isNotEmpty()) add(HomeFilter.ROUTINES to tabRoutines)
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
            .windowInsetsPadding(
                WindowInsets.navigationBars
                    .union(WindowInsets.ime)
                    .only(WindowInsetsSides.Bottom),
            )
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
                    .height(MintTouch.icon)
                    .clip(CircleShape)
                    .background(colors.surface)
                    .padding(start = 14.dp, end = 3.dp),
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
                                stringResource(R.string.search_placeholder_universal)
                            } else {
                                stringResource(R.string.search_placeholder_basic)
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
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboardController?.hide()
                            },
                        ),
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
                            .size(MintTouch.icon)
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
                                contentDescription = stringResource(R.string.cd_clear_search),
                                tint = colors.inkSecondary,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
            }
            Text(
                text = stringResource(R.string.action_cancel),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.inkSecondary,
                modifier = Modifier
                    .tintaMinTouchTarget()
                    .clip(CircleShape)
                    .clickable(onClick = onClose)
                    .padding(horizontal = 8.dp, vertical = 12.dp)
                    .testTag("search_cancel_button"),
            )
        }

        // Scope chips (44dp touch floor + animated tonal color + dynamic left/right edge fade)
        val scopeScrollState = rememberScrollState()
        HorizontalEdgeFadeBox(
            showStartFade = scopeScrollState.canScrollBackward,
            showEndFade = scopeScrollState.canScrollForward,
            color = colors.bg,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scopeScrollState)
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
                            .tintaMinTouchTarget()
                            .height(MintTouch.chip)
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
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (query.isBlank()) {
            // UX-02: Clean empty-query quick access state with aligned 16dp gutter & full-bleed Quick jump LazyRow
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (quickItems.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.search_quick_jump),
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.6.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = colors.inkMuted,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    val quickJumpState = rememberLazyListState()
                    HorizontalEdgeFadeBox(
                        showStartFade = quickJumpState.canScrollBackward,
                        showEndFade = quickJumpState.canScrollForward,
                        color = colors.bg,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        LazyRow(
                            state = quickJumpState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_quick_jump_row"),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(quickItems, key = { "${it.kind.name}:${it.targetId}" }) { item ->
                                val interaction = remember { MutableInteractionSource() }
                                Row(
                                    modifier = Modifier
                                        .tintaMinTouchTarget()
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
                }
                if (quickSettings.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.search_quick_settings),
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.6.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = colors.inkMuted,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(MintShapes.md))
                            .background(colors.surface),
                    ) {
                        quickSettings.forEach { act ->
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
                            .padding(horizontal = 16.dp)
                            .padding(top = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.search_empty_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkMuted,
                        )
                    }
                }
            }
        } else if (
            filtered.isEmpty() &&
            matchedActions.isEmpty() &&
            matchedRoutines.isEmpty() &&
            matchedProjectSessions.isEmpty() &&
            matchedKanbanTasks.isEmpty() &&
            matchedMessageHits.isEmpty()
        ) {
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
                    text = stringResource(R.string.search_no_matches_title, query),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                )
                Text(
                    text = stringResource(R.string.search_no_matches_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkMuted,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("spotlight_results_list"),
                contentPadding = PaddingValues(bottom = 44.dp),
            ) {
                if (matchedActions.isNotEmpty()) {
                    item(key = "search-section-settings") {
                        Text(
                            text = stringResource(R.string.search_section_settings),
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.6.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = colors.inkMuted,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        )
                    }
                    itemsIndexed(matchedActions, key = { _, act -> "search-act:${act.id}" }) { _, act ->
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
                            text = stringResource(R.string.search_section_routines),
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.6.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = colors.inkMuted,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 6.dp),
                        )
                    }
                    itemsIndexed(matchedRoutines, key = { _, r -> "search-routine:${r.id}" }) { _, routine ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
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

                if (matchedProjectSessions.isNotEmpty()) {
                    item(key = "search-section-project-sessions") {
                        Text(
                            text = stringResource(R.string.search_section_projects),
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.6.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = colors.inkMuted,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 6.dp),
                        )
                    }
                    itemsIndexed(matchedProjectSessions, key = { _, entry -> "search-proj-sess:${entry.first}:${entry.third.id}" }) { _, (projectId, project, summary) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .clickable { onOpenProjectSession(projectId, summary) }
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                                .testTag("search_project_session_${summary.id}"),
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
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = highlightMatch(summary.title, cleanQuery, colors.accent, colors.ink),
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val cleanSummaryPreview = remember(summary.preview) {
                                    PreviewTextFormatter.stripMarkdown(summary.preview)
                                }
                                val subtitle = buildString {
                                    if (project != null) append(project.label)
                                    if (cleanSummaryPreview.isNotBlank()) {
                                        if (isNotEmpty()) append(" · ")
                                        append(cleanSummaryPreview)
                                    }
                                }.ifBlank { summary.branch }
                                Text(
                                    text = subtitle,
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

                if (matchedKanbanTasks.isNotEmpty()) {
                    item(key = "search-section-tasks") {
                        Text(
                            text = stringResource(R.string.search_section_tasks),
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.6.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = colors.inkMuted,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 6.dp),
                        )
                    }
                    itemsIndexed(matchedKanbanTasks, key = { _, entry -> "search-task:${entry.first}:${entry.third.id}" }) { _, (projectId, projectLabel, task) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .clickable { onOpenKanbanTask(projectId, task.id) }
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                                .testTag("search_kanban_task_${task.id}"),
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
                                    imageVector = Icons.Rounded.ViewKanban,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = highlightMatch(task.title, cleanQuery, colors.accent, colors.ink),
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val subtitle = buildString {
                                    if (projectLabel.isNotBlank()) append(projectLabel).append(" · ")
                                    append(task.stage.label)
                                    if (task.description.isNotBlank()) append(" · ").append(task.description)
                                }
                                Text(
                                    text = subtitle,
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
                    if (
                        matchedActions.isNotEmpty() ||
                        matchedRoutines.isNotEmpty() ||
                        matchedProjectSessions.isNotEmpty() ||
                        matchedKanbanTasks.isNotEmpty()
                    ) {
                        item(key = "search-section-chats") {
                            Text(
                                text = stringResource(R.string.search_section_conversations),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 0.6.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = colors.inkMuted,
                                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 6.dp),
                            )
                        }
                    }
                    itemsIndexed(filtered, key = { _, item -> "search:${item.key}" }) { _, item ->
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

                if (matchedMessageHits.isNotEmpty()) {
                    item(key = "search-section-messages") {
                        Text(
                            text = stringResource(R.string.search_section_messages),
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.6.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = colors.inkMuted,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 6.dp),
                        )
                    }
                    itemsIndexed(
                        matchedMessageHits,
                        key = { _, hit -> "search-msg:${hit.sessionKey}:${hit.message.id}" },
                    ) { _, hit ->
                        val conversationTitle = itemTitleByKey[hit.sessionKey]
                            ?: hit.message.senderName.ifBlank { hit.sessionKey }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .clickable { onOpenMessageHit(hit) }
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                                .testTag("search_message_hit_${hit.message.id}"),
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
                                    imageVector = Icons.Rounded.ChatBubbleOutline,
                                    contentDescription = null,
                                    tint = colors.inkSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = conversationTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (hit.message.timestampLabel.isNotBlank()) {
                                        val use24Hour = LocalUse24HourClock.current
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = TimestampFormat.formatForDisplay(hit.message.timestampLabel, use24Hour),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.inkMuted,
                                        )
                                    }
                                }
                                val cleanHitText = remember(hit.message.text, cleanQuery) {
                                    buildCenteredSearchExcerpt(
                                        text = PreviewTextFormatter.stripMarkdown(hit.message.text),
                                        query = cleanQuery,
                                    )
                                }
                                Text(
                                    text = highlightMatch(cleanHitText, cleanQuery, colors.accent, colors.inkSecondary),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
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

internal fun buildCenteredSearchExcerpt(
    text: String,
    query: String,
    leadingChars: Int = 34,
): String {
    val cleanText = text.replace(Regex("\\s+"), " ").trim()
    val cleanQuery = query.trim()
    if (cleanText.isEmpty() || cleanQuery.isEmpty()) return cleanText
    val matchIdx = cleanText.indexOf(cleanQuery, ignoreCase = true)
    if (matchIdx <= leadingChars) return cleanText
    var startIdx = (matchIdx - leadingChars).coerceAtLeast(0)
    // Snap forward to the next word boundary so the leading excerpt doesn't start mid-word
    val nextSpace = cleanText.indexOf(' ', startIndex = startIdx)
    if (nextSpace in (startIdx + 1) until matchIdx) {
        startIdx = nextSpace + 1
    }
    return "…" + cleanText.substring(startIdx).trimStart()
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
    var mounted by remember { mutableStateOf(expanded) }
    val enterAnim = remember { Animatable(0f) }
    LaunchedEffect(expanded) {
        if (expanded) {
            mounted = true
            enterAnim.animateTo(
                1f,
                spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
            )
        } else if (mounted) {
            enterAnim.animateTo(0f, tween(durationMillis = 120))
            mounted = false
        }
    }
    if (!mounted) return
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
        Surface(
            color = colors.surfaceElevated,
            shape = RoundedCornerShape(18.dp),
            shadowElevation = 10.dp,
            tonalElevation = 0.dp,
            modifier = Modifier
                .widthIn(min = 216.dp, max = 248.dp)
                .graphicsLayer {
                    val p = enterAnim.value
                    alpha = p.coerceIn(0f, 1f)
                    val s = 0.91f + 0.09f * p
                    scaleX = s
                    scaleY = s
                    translationY = (1f - p) * -10f
                    transformOrigin = TransformOrigin(0.85f, 0f)
                }
                .testTag("home_context_popover"),
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                if (item.unreadCount > 0) {
                    HomePopoverRow(
                        label = stringResource(R.string.action_mark_as_read),
                        icon = Icons.Rounded.Check,
                        tint = skyAccent,
                        testTag = "home_popover_mark_read",
                        onClick = onMarkAsRead,
                    )
                }
                HomePopoverRow(
                    label = if (item.isPinned) {
                        stringResource(R.string.action_unpin)
                    } else {
                        stringResource(R.string.action_pin_to_top)
                    },
                    icon = Icons.Rounded.PushPin,
                    tint = colors.ink,
                    testTag = "home_popover_pin",
                    onClick = onTogglePin,
                )
                if (item.kind == HomeItemKind.AGENT) {
                    HomePopoverRow(
                        label = if (item.isMuted) {
                            stringResource(R.string.action_unmute_notifications)
                        } else {
                            stringResource(R.string.action_mute_notifications)
                        },
                        icon = if (item.isMuted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                        tint = colors.ink,
                        testTag = "home_popover_mute",
                        onClick = onToggleMute,
                    )
                }
                if (canPinShortcuts) {
                    HomePopoverRow(
                        label = stringResource(R.string.action_add_to_home_screen),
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
            .tintaMinTouchTarget()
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
