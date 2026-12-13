package dev.hermes.android.ui.routines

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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.HermesRoutine
import dev.hermes.android.core.model.RoutineRunRecord
import dev.hermes.android.core.model.RoutineStatus
import dev.hermes.android.ui.components.AgentAvatar
import dev.hermes.android.ui.components.TintaElasticOverscrollContainer
import dev.hermes.android.ui.components.rememberTintaElasticOverscrollState
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.LocalReducedMotion
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.Tinta
import dev.hermes.android.ui.theme.tactilePress

@Composable
fun routineStatusDotColor(status: RoutineStatus): Color {
    val colors = Tinta.colors
    return when (status) {
        RoutineStatus.ACTIVE -> if (colors.isDark) Color(0xFF7FE0B6) else Color(0xFF169868)
        RoutineStatus.RUNNING -> colors.accent
        RoutineStatus.WARNING -> colors.amber
        RoutineStatus.ERROR -> colors.danger
        RoutineStatus.PAUSED -> colors.inkDim
    }
}

@Composable
fun RoutineStatusDot(
    status: RoutineStatus,
    size: Dp = 7.dp,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    val baseColor = routineStatusDotColor(status)
    val dotAlpha = if (status == RoutineStatus.RUNNING && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "routine-dot-pulse")
        val pulse by transition.animateFloat(
            initialValue = 0.32f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "routine-dot-alpha",
        )
        pulse
    } else {
        1f
    }
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { alpha = dotAlpha }
            .clip(CircleShape)
            .background(baseColor),
    )
}

@Composable
private fun RoutineQuietPulseLine(
    label: String,
    tint: Color,
) {
    val reducedMotion = LocalReducedMotion.current
    val pulse = if (reducedMotion) {
        0.7f
    } else {
        val transition = rememberInfiniteTransition(label = "routine-running-dots")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 3f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "routine-running-phase",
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

@Composable
private fun RoutineAvatar(
    routine: HermesRoutine,
    agent: AgentProfile?,
    size: Dp,
) {
    val colors = Tinta.colors
    if (routine.isScriptOnly) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(colors.surface),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Terminal,
                contentDescription = "Script routine",
                tint = colors.inkSecondary,
                modifier = Modifier.size(size * 0.46f),
            )
        }
    } else {
        val mood = when (routine.status) {
            RoutineStatus.RUNNING -> BuddyMood.USING_TOOL
            RoutineStatus.WARNING, RoutineStatus.ERROR -> BuddyMood.WAITING_APPROVAL
            RoutineStatus.PAUSED -> BuddyMood.SLEEPING
            RoutineStatus.ACTIVE -> BuddyMood.IDLE
        }
        AgentAvatar(
            mood = mood,
            size = size,
            accentColor = Color(agent?.accentHex ?: 0xFF60A5FA),
            avatarDataUrl = agent?.avatarDataUrl,
            buddyShape = agent?.buddyShape ?: BuddyShape.defaultFor(routine.agentProfileId),
            animationSeed = "routine:${routine.id}",
            showDisc = false,
        )
    }
}

@Composable
private fun RoutineAvatarWithStatus(
    routine: HermesRoutine,
    agent: AgentProfile?,
    size: Dp,
    ringColor: Color,
    dotSize: Dp = 7.dp,
) {
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        RoutineAvatar(
            routine = routine,
            agent = agent,
            size = size,
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(dotSize + 3.dp)
                .clip(CircleShape)
                .background(ringColor)
                .testTag("routine_status_dot_${routine.id}"),
            contentAlignment = Alignment.Center,
        ) {
            RoutineStatusDot(
                status = routine.status,
                size = dotSize,
            )
        }
    }
}

/**
 * R1 ("Plano Home") Routines list — matches HomeChatRow edge-to-edge with a flat matte status dot
 * anchored to the bottom-right corner of the routine icon, zero borders, and unified Borderless
 * Spotlight + Popover on long-press.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RoutinesListContent(
    routines: List<HermesRoutine>,
    agents: List<AgentProfile>,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenRoutine: (HermesRoutine) -> Unit,
    onRunRoutine: (String) -> Unit,
    onTogglePauseRoutine: (String) -> Unit,
    modifier: Modifier = Modifier,
    onDeleteRoutine: ((String) -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
) {
    val view = LocalView.current
    val colors = Tinta.colors
    var contextRoutineId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(routines, contextRoutineId) {
        if (contextRoutineId != null && routines.none { it.id == contextRoutineId }) {
            contextRoutineId = null
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            MintHaptics.tick(view)
            onRefresh()
        },
        modifier = modifier.fillMaxSize(),
    ) {
        val routinesElasticState = rememberTintaElasticOverscrollState(
            allowTop = false,
            allowBottom = true,
            maxBottomDisp = 50.dp,
        )
        TintaElasticOverscrollContainer(
            state = routinesElasticState,
            modifier = Modifier.fillMaxSize(),
        ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("routines_list"),
            contentPadding = PaddingValues(top = 2.dp, bottom = 112.dp),
        ) {
            if (routines.isEmpty()) {
                item(key = "routines-empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 84.dp, horizontal = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(colors.surface),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Repeat,
                                contentDescription = null,
                                tint = colors.inkMuted,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Text(
                            text = "No routines yet.",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink,
                        )
                        Text(
                            text = "Scheduled agent jobs and scripts on your Hermes server will appear here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkMuted,
                        )
                    }
                }
            }

            itemsIndexed(routines, key = { _, r -> r.id }) { index, routine ->
                val isSpotlighted = contextRoutineId == routine.id
                val isDimmed = contextRoutineId != null && !isSpotlighted
                if (index > 0 && !isSpotlighted) {
                    HorizontalDivider(
                        modifier = Modifier
                            .padding(start = 78.dp, end = 20.dp)
                            .graphicsLayer { alpha = if (isDimmed) 0.25f else 1f },
                        thickness = 0.75.dp,
                        color = colors.hairline,
                    )
                }
                val matchingAgent = agents.firstOrNull { it.id == routine.agentProfileId }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(),
                ) {
                    RoutineRow(
                        routine = routine,
                        matchingAgent = matchingAgent,
                        isSpotlighted = isSpotlighted,
                        isDimmed = isDimmed,
                        onClick = {
                            MintHaptics.tap(view)
                            onOpenRoutine(routine)
                        },
                        onLongClick = {
                            MintHaptics.longPress(view)
                            contextRoutineId = routine.id
                        },
                    )

                    RoutineRowContextPopover(
                        expanded = isSpotlighted,
                        routine = routine,
                        onDismiss = {
                            if (contextRoutineId == routine.id) {
                                contextRoutineId = null
                            }
                        },
                        onRunNow = {
                            MintHaptics.confirm(view)
                            onRunRoutine(routine.id)
                            contextRoutineId = null
                        },
                        onTogglePause = {
                            MintHaptics.tick(view)
                            onTogglePauseRoutine(routine.id)
                            contextRoutineId = null
                        },
                        onOpenDetails = {
                            MintHaptics.tap(view)
                            contextRoutineId = null
                            onOpenRoutine(routine)
                        },
                        onDelete = onDeleteRoutine?.let { deleteFn ->
                            {
                                MintHaptics.reject(view)
                                contextRoutineId = null
                                deleteFn(routine.id)
                            }
                        },
                    )
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RoutineRow(
    routine: HermesRoutine,
    matchingAgent: AgentProfile?,
    isSpotlighted: Boolean,
    isDimmed: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = Tinta.colors
    val interaction = remember { MutableInteractionSource() }
    val rowAlpha by animateFloatAsState(
        targetValue = if (isDimmed) 0.34f else 1f,
        animationSpec = tween(160),
        label = "routine-row-dim",
    )
    val spotlightScale by animateFloatAsState(
        targetValue = if (isSpotlighted) 1.015f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "routine-row-spotlight",
    )
    val isPaused = routine.status == RoutineStatus.PAUSED
    val isAttention = routine.status == RoutineStatus.WARNING || routine.status == RoutineStatus.ERROR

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
            .padding(horizontal = if (isSpotlighted) 12.dp else 20.dp, vertical = 11.dp)
            .testTag("routine_row_${routine.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoutineAvatarWithStatus(
            routine = routine,
            agent = matchingAgent,
            size = 44.dp,
            ringColor = if (isSpotlighted) colors.surface else colors.bg,
            dotSize = 7.dp,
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
                Text(
                    text = routine.name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.5.sp,
                        fontWeight = when {
                            routine.status == RoutineStatus.RUNNING -> FontWeight.SemiBold
                            isPaused -> FontWeight.Normal
                            else -> FontWeight.Medium
                        },
                    ),
                    color = if (isPaused) colors.inkMuted else colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                val rightLabel = routine.nextRunLabel.ifBlank {
                    if (isPaused) "Paused" else routine.lastRunLabel
                }
                if (rightLabel.isNotBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = rightLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted,
                    )
                }
            }

            when {
                routine.status == RoutineStatus.RUNNING -> {
                    RoutineQuietPulseLine(
                        label = routine.lastSummary.ifBlank { "Running now" },
                        tint = colors.inkSecondary,
                    )
                }
                isAttention -> {
                    Text(
                        text = routine.lastSummary.ifBlank {
                            if (routine.status == RoutineStatus.ERROR) "Last run failed" else "Warning on last run"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (routine.status == RoutineStatus.ERROR) colors.danger else colors.amber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                else -> {
                    val subText = buildString {
                        if (routine.scheduleDisplay.isNotBlank()) append(routine.scheduleDisplay)
                        if (routine.isScriptOnly) {
                            if (isNotEmpty()) append(" · ")
                            append("Script")
                        }
                        if (routine.lastSummary.isNotBlank()) {
                            if (isNotEmpty()) append(" · ")
                            append(routine.lastSummary)
                        }
                    }.ifBlank { routine.schedule.ifBlank { "Scheduled routine" } }
                    Text(
                        text = subText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Unified Borderless Spotlight + Flat Popover matching HomeRowContextPopover and EditorialMessagePopover.
 */
@Composable
private fun RoutineRowContextPopover(
    expanded: Boolean,
    routine: HermesRoutine,
    onDismiss: () -> Unit,
    onRunNow: () -> Unit,
    onTogglePause: () -> Unit,
    onOpenDetails: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    if (!expanded) return
    val colors = Tinta.colors
    val density = LocalDensity.current
    val isPaused = routine.status == RoutineStatus.PAUSED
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
            shape = RoundedCornerShape(16.dp),
            shadowElevation = 10.dp,
            tonalElevation = 0.dp,
            modifier = Modifier
                .width(220.dp)
                .graphicsLayer {
                    val p = enterAnim.value
                    alpha = p.coerceIn(0f, 1f)
                    val s = 0.90f + 0.10f * p
                    scaleX = s
                    scaleY = s
                    transformOrigin = TransformOrigin(0.85f, 0f)
                }
                .testTag("routine_context_popover"),
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                RoutinePopoverRow(
                    label = "Run now",
                    icon = Icons.Rounded.PlayArrow,
                    tint = colors.accent,
                    testTag = "routine_popover_run_now",
                    onClick = onRunNow,
                )
                RoutinePopoverRow(
                    label = if (isPaused) "Resume" else "Pause",
                    icon = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    tint = colors.ink,
                    testTag = "routine_popover_toggle_pause",
                    onClick = onTogglePause,
                )
                RoutinePopoverRow(
                    label = "Open details",
                    icon = Icons.Rounded.Tune,
                    tint = colors.ink,
                    testTag = "routine_popover_open_details",
                    onClick = onOpenDetails,
                )
                if (onDelete != null) {
                    RoutinePopoverRow(
                        label = "Delete",
                        icon = Icons.Rounded.DeleteOutline,
                        tint = colors.danger,
                        testTag = "routine_popover_delete",
                        onClick = onDelete,
                    )
                }
            }
        }
    }
}

@Composable
private fun RoutinePopoverRow(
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
            .defaultMinSize(minHeight = 44.dp)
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

/**
 * Full-screen Routine Detail (zero modal) — matches Doomie's flat borderless Tinta editorial layout.
 */
@Composable
fun RoutineDetailScreen(
    routine: HermesRoutine,
    agents: List<AgentProfile>,
    onBack: () -> Unit,
    onLoadRuns: () -> Unit,
    onRunNow: () -> Unit,
    onTogglePause: () -> Unit,
    onUpdateRoutine: (name: String, schedule: String, prompt: String, deliver: String?) -> Unit,
    onDeleteRoutine: () -> Unit,
    onOpenRunSession: (sessionId: String) -> Unit,
) {
    val view = LocalView.current
    val colors = Tinta.colors
    var isEditing by remember(routine.id) { mutableStateOf(false) }

    LaunchedEffect(routine.id) {
        onLoadRuns()
    }

    if (isEditing) {
        CreateOrEditRoutineScreen(
            title = "Edit routine",
            confirmLabel = "Save",
            agents = agents,
            initialName = routine.name,
            initialSchedule = routine.schedule,
            initialPrompt = routine.prompt,
            initialAgentId = routine.agentProfileId,
            initialDeliver = routine.deliver,
            initialScriptOnly = routine.isScriptOnly,
            allowAgentChange = false,
            onCancel = { isEditing = false },
            onConfirm = { name, schedule, prompt, _, deliver, _ ->
                onUpdateRoutine(name, schedule, prompt, deliver)
                isEditing = false
            },
        )
        return
    }

    val matchingAgent = agents.firstOrNull { it.id == routine.agentProfileId }
    val agentLabel = if (routine.isScriptOnly) {
        "Script · No LLM"
    } else {
        matchingAgent?.displayName ?: routine.agentProfileId.replaceFirstChar { it.uppercase() }
    }
    val isPaused = routine.status == RoutineStatus.PAUSED
    val isRunning = routine.status == RoutineStatus.RUNNING
    val statusText = when (routine.status) {
        RoutineStatus.RUNNING -> "Running now"
        RoutineStatus.WARNING -> "Warning on last run"
        RoutineStatus.ERROR -> "Failed on last run"
        RoutineStatus.PAUSED -> "Paused"
        RoutineStatus.ACTIVE -> if (routine.nextRunLabel.isNotBlank()) "Active · ${routine.nextRunLabel}" else "Active"
    }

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
                    .defaultMinSize(minHeight = 56.dp)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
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
                        contentDescription = "Back to routines",
                        tint = colors.ink,
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                ) {
                    Text(
                        text = routine.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = routine.scheduleDisplay.ifBlank { routine.schedule.ifBlank { "Routine" } },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = {
                        MintHaptics.tap(view)
                        isEditing = true
                    },
                    modifier = Modifier.size(MintTouch.icon),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit routine",
                        tint = colors.ink,
                        modifier = Modifier.size(20.dp),
                    )
                }

                IconButton(
                    onClick = {
                        MintHaptics.reject(view)
                        onDeleteRoutine()
                        onBack()
                    },
                    modifier = Modifier.size(MintTouch.icon),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete routine",
                        tint = colors.inkMuted,
                        modifier = Modifier.size(20.dp),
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
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Identity + status header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RoutineAvatarWithStatus(
                    routine = routine,
                    agent = matchingAgent,
                    size = 48.dp,
                    ringColor = colors.bg,
                    dotSize = 8.dp,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = agentLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.ink,
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = when (routine.status) {
                            RoutineStatus.WARNING -> colors.amber
                            RoutineStatus.ERROR -> colors.danger
                            else -> colors.inkMuted
                        },
                    )
                }
            }

            // Flat primary + tonal action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        MintHaptics.confirm(view)
                        onRunNow()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("routine_run_now_button"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isRunning) "Running…" else "Run now",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Button(
                    onClick = {
                        MintHaptics.tap(view)
                        onTogglePause()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("routine_pause_toggle_button"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.surfaceElevated,
                        contentColor = colors.ink,
                    ),
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPaused) "Resume" else "Pause",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            // Flat borderless tonal block: Instructions / Script
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(MintShapes.lg))
                    .background(colors.surface)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = if (routine.isScriptOnly) "Script" else "Instructions",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkMuted,
                )
                Text(
                    text = routine.prompt.ifBlank { "No prompt specified." },
                    style = if (routine.isScriptOnly) HermesMonoStyle else MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary,
                )
            }

            // Flat borderless tonal block: Schedule & Delivery metadata
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(MintShapes.lg))
                    .background(colors.surface),
            ) {
                RoutineMetaRow(
                    label = "Schedule",
                    value = routine.scheduleDisplay.ifBlank { routine.schedule.ifBlank { "Custom" } },
                    monoSub = routine.schedule.takeIf { it.isNotBlank() && it != routine.scheduleDisplay },
                )
                if (routine.deliver.isNotBlank()) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        thickness = 0.75.dp,
                        color = colors.hairline,
                    )
                    RoutineMetaRow(
                        label = "Delivery",
                        value = routine.deliver,
                    )
                }
                if (routine.lastRunLabel.isNotBlank()) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        thickness = 0.75.dp,
                        color = colors.hairline,
                    )
                    RoutineMetaRow(
                        label = "Last run",
                        value = routine.lastRunLabel,
                    )
                }
            }

            // Recent runs history
            Text(
                text = "Recent runs",
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkMuted,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            if (routine.recentRuns.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(MintShapes.lg))
                        .background(colors.surface)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = routine.lastSummary.ifBlank { "No run history recorded yet." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkMuted,
                    )
                    val lastSid = routine.lastSessionId
                    if (!lastSid.isNullOrBlank()) {
                        Text(
                            text = "Open last session",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.ink,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.surfaceElevated)
                                .clickable {
                                    MintHaptics.tap(view)
                                    onOpenRunSession(lastSid)
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(MintShapes.lg))
                        .background(colors.surface),
                ) {
                    routine.recentRuns.forEachIndexed { idx, run ->
                        if (idx > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                thickness = 0.75.dp,
                                color = colors.hairline,
                            )
                        }
                        RoutineRunRow(
                            run = run,
                            onClick = run.sessionId?.let { sid ->
                                {
                                    MintHaptics.tap(view)
                                    onOpenRunSession(sid)
                                }
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun RoutineMetaRow(
    label: String,
    value: String,
    monoSub: String? = null,
) {
    val colors = Tinta.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkMuted,
        )
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = colors.ink,
            )
            if (!monoSub.isNullOrBlank()) {
                Text(
                    text = monoSub,
                    style = HermesMonoStyle.copy(fontSize = 11.sp, lineHeight = 14.sp),
                    color = colors.inkMuted,
                )
            }
        }
    }
}

@Composable
private fun RoutineRunRow(
    run: RoutineRunRecord,
    onClick: (() -> Unit)?,
) {
    val colors = Tinta.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        RoutineStatusDot(
            status = run.status,
            size = 7.dp,
            modifier = Modifier.padding(top = 6.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = run.startedAtLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ink,
                )
                if (run.durationLabel.isNotBlank()) {
                    Text(
                        text = run.durationLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted,
                    )
                }
            }
            if (run.summary.isNotBlank()) {
                Text(
                    text = run.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = when (run.status) {
                        RoutineStatus.WARNING -> colors.amber
                        RoutineStatus.ERROR -> colors.danger
                        else -> colors.inkMuted
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Full-screen Create / Edit Routine screen (zero modal) matching FullScreenCreateScaffold in HomeScreen.
 */
@Composable
fun CreateOrEditRoutineScreen(
    title: String = "New routine",
    confirmLabel: String = "Create",
    agents: List<AgentProfile>,
    initialName: String = "",
    initialSchedule: String = "0 8 * * *",
    initialPrompt: String = "",
    initialAgentId: String = agents.firstOrNull()?.id ?: "default",
    initialDeliver: String = "",
    initialScriptOnly: Boolean = false,
    allowAgentChange: Boolean = true,
    onCancel: () -> Unit,
    onConfirm: (
        name: String,
        schedule: String,
        prompt: String,
        agentProfileId: String,
        deliver: String?,
        isScriptOnly: Boolean,
    ) -> Unit,
) {
    val view = LocalView.current
    val colors = Tinta.colors
    val accentSky = if (colors.isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)

    var name by remember { mutableStateOf(initialName) }
    var schedule by remember { mutableStateOf(initialSchedule) }
    var prompt by remember { mutableStateOf(initialPrompt) }
    var selectedAgentId by remember { mutableStateOf(initialAgentId) }
    var deliver by remember { mutableStateOf(initialDeliver) }
    var isScriptOnly by remember { mutableStateOf(initialScriptOnly) }

    val presets = remember {
        listOf(
            "Daily · 08:00" to "0 8 * * *",
            "Every 4h" to "0 */4 * * *",
            "Every 30m" to "*/30 * * * *",
            "Mon · 09:00" to "0 9 * * 1",
        )
    }
    val canSubmit = name.isNotBlank() && schedule.isNotBlank() && prompt.isNotBlank()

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
            .testTag("create_routine_screen"),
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
                color = if (canSubmit) accentSky else colors.inkMuted.copy(alpha = 0.45f),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = canSubmit) {
                        MintHaptics.confirm(view)
                        onConfirm(
                            name.trim(),
                            schedule.trim(),
                            prompt.trim(),
                            selectedAgentId,
                            deliver.trim().ifBlank { null },
                            isScriptOnly,
                        )
                    }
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
        ) {
            RoutineTextField(
                value = name,
                onValueChange = { name = it },
                label = "Routine name",
                placeholder = "e.g. Morning brief",
                modifier = Modifier.testTag("create_routine_name_field"),
            )

            Text(
                text = "Schedule",
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkSecondary,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { (label, expr) ->
                    val selected = schedule.trim() == expr
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(if (selected) colors.surface3 else colors.surface)
                            .clickable {
                                MintHaptics.tap(view)
                                schedule = expr
                            }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (selected) colors.ink else colors.inkMuted,
                        )
                    }
                }
            }
            RoutineTextField(
                value = schedule,
                onValueChange = { schedule = it },
                label = "Cron expression",
                placeholder = "0 8 * * *",
            )

            if (allowAgentChange) {
                Text(
                    text = "Runner",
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
                        val picked = !isScriptOnly && selectedAgentId == agent.id
                        Box(
                            modifier = Modifier
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(if (picked) colors.surface3 else colors.surface)
                                .clickable {
                                    MintHaptics.tap(view)
                                    isScriptOnly = false
                                    selectedAgentId = agent.id
                                }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = agent.displayName,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (picked) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = if (picked) colors.ink else colors.inkMuted,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(CircleShape)
                            .background(if (isScriptOnly) colors.surface3 else colors.surface)
                            .clickable {
                                MintHaptics.tap(view)
                                isScriptOnly = true
                            }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Script only",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isScriptOnly) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (isScriptOnly) colors.ink else colors.inkMuted,
                        )
                    }
                }
            }

            RoutineTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = if (isScriptOnly) "Shell command" else "Instructions",
                placeholder = if (isScriptOnly) "curl -sf https://..." else "What should the agent do each run?",
                singleLine = false,
                minLines = 3,
                maxLines = 6,
            )

            RoutineTextField(
                value = deliver,
                onValueChange = { deliver = it },
                label = "Delivery target (optional)",
                placeholder = "e.g. inbox, telegram, silent",
            )

            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = {
                    MintHaptics.confirm(view)
                    onConfirm(
                        name.trim(),
                        schedule.trim(),
                        prompt.trim(),
                        selectedAgentId,
                        deliver.trim().ifBlank { null },
                        isScriptOnly,
                    )
                },
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(MintTouch.std),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
            ) {
                Text(if (title == "New routine") "Create routine" else "Save changes", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun RoutineTextField(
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
