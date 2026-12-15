package dev.hermes.android.ui.routines

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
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
import dev.hermes.android.R
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.DEFAULT_BUDDY_VISOR_HEX
import dev.hermes.android.core.model.HermesRoutine
import dev.hermes.android.core.model.PreviewTextFormatter
import dev.hermes.android.core.model.RoutineRunRecord
import dev.hermes.android.core.model.RoutineStatus
import dev.hermes.android.core.model.TimestampFormat
import dev.hermes.android.ui.components.AgentAvatar
import dev.hermes.android.ui.components.AgentPickerFieldRow
import dev.hermes.android.ui.components.EdgeFadeOverlay
import dev.hermes.android.ui.components.HorizontalEdgeFadeBox
import dev.hermes.android.ui.components.RichMarkdown
import dev.hermes.android.ui.components.SingleAgentPickerSheet
import dev.hermes.android.ui.components.TintaElasticOverscrollContainer
import dev.hermes.android.ui.components.rememberTintaElasticOverscrollState
import dev.hermes.android.ui.components.tintaMinTouchTarget
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.LocalReducedMotion
import dev.hermes.android.ui.theme.LocalUse24HourClock
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.Tinta
import dev.hermes.android.ui.theme.tactilePress
import kotlinx.coroutines.delay
import java.util.Locale

enum class RoutineStatusFilter {
    ALL,
    ACTIVE,
    RUNNING,
    PAUSED,
    ERRORS,
}

data class CronDescription(
    val isValid: Boolean,
    val summary: String,
    val errorMessage: String? = null,
)

object CronPreview {
    private val monthNames = mapOf(
        "JAN" to 1, "FEB" to 2, "MAR" to 3, "APR" to 4,
        "MAY" to 5, "JUN" to 6, "JUL" to 7, "AUG" to 8,
        "SEP" to 9, "OCT" to 10, "NOV" to 11, "DEC" to 12,
    )
    private val weekdayNames = mapOf(
        "SUN" to 0, "MON" to 1, "TUE" to 2, "WED" to 3,
        "THU" to 4, "FRI" to 5, "SAT" to 6,
    )
    private val fullWeekdayFallbacks = arrayOf(
        "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday",
    )
    private val fullWeekdayResIds = intArrayOf(
        R.string.weekday_sunday,
        R.string.weekday_monday,
        R.string.weekday_tuesday,
        R.string.weekday_wednesday,
        R.string.weekday_thursday,
        R.string.weekday_friday,
        R.string.weekday_saturday,
        R.string.weekday_sunday,
    )

    private fun str(context: Context?, resId: Int, fallback: String, vararg args: Any): String =
        if (context != null) {
            if (args.isEmpty()) context.getString(resId) else context.getString(resId, *args)
        } else {
            if (args.isEmpty()) fallback else String.format(Locale.US, fallback, *args)
        }

    fun describe(expression: String, context: Context? = null): CronDescription {
        val trimmed = expression.trim()
        if (trimmed.isEmpty()) {
            return CronDescription(
                isValid = false,
                summary = "",
                errorMessage = str(context, R.string.cron_error_empty, "Enter a 5-field cron expression"),
            )
        }
        val fields = trimmed.split(Regex("\\s+"))
        if (fields.size != 5) {
            return CronDescription(
                isValid = false,
                summary = "",
                errorMessage = str(context, R.string.cron_error_five_fields, "Expected 5 fields (min hour day month weekday)"),
            )
        }

        val minRaw = fields[0]
        val hourRaw = fields[1]
        val domRaw = fields[2]
        val monRaw = fields[3]
        val dowRaw = fields[4]

        if (!isValidField(minRaw, 0, 59)) {
            return CronDescription(false, "", str(context, R.string.cron_error_invalid_minute, "Invalid minute field (%1\$s)", minRaw))
        }
        if (!isValidField(hourRaw, 0, 23)) {
            return CronDescription(false, "", str(context, R.string.cron_error_invalid_hour, "Invalid hour field (%1\$s)", hourRaw))
        }
        if (!isValidField(domRaw, 1, 31)) {
            return CronDescription(false, "", str(context, R.string.cron_error_invalid_day, "Invalid day-of-month field (%1\$s)", domRaw))
        }
        if (!isValidField(monRaw, 1, 12, monthNames)) {
            return CronDescription(false, "", str(context, R.string.cron_error_invalid_month, "Invalid month field (%1\$s)", monRaw))
        }
        if (!isValidField(dowRaw, 0, 7, weekdayNames)) {
            return CronDescription(false, "", str(context, R.string.cron_error_invalid_weekday, "Invalid weekday field (%1\$s)", dowRaw))
        }

        val summary = buildHumanSummary(minRaw, hourRaw, domRaw, monRaw, dowRaw, context)
        return CronDescription(isValid = true, summary = summary)
    }

    private fun isValidField(
        raw: String,
        minVal: Int,
        maxVal: Int,
        aliases: Map<String, Int> = emptyMap(),
    ): Boolean {
        if (raw.isEmpty()) return false
        val segments = raw.split(',')
        for (segment in segments) {
            if (segment.isEmpty()) return false
            val slashParts = segment.split('/')
            if (slashParts.size > 2) return false
            val base = slashParts[0]
            if (slashParts.size == 2) {
                val step = slashParts[1].toIntOrNull() ?: return false
                if (step <= 0) return false
            }
            if (base == "*") continue
            val rangeParts = base.split('-')
            when (rangeParts.size) {
                1 -> {
                    val value = parseCronAtom(rangeParts[0], minVal, maxVal, aliases) ?: return false
                    if (value !in minVal..maxVal) return false
                }
                2 -> {
                    val start = parseCronAtom(rangeParts[0], minVal, maxVal, aliases) ?: return false
                    val end = parseCronAtom(rangeParts[1], minVal, maxVal, aliases) ?: return false
                    if (start > end) return false
                }
                else -> return false
            }
        }
        return true
    }

    private fun parseCronAtom(
        token: String,
        minVal: Int,
        maxVal: Int,
        aliases: Map<String, Int>,
    ): Int? {
        if (token.isEmpty()) return null
        val normalized = token.uppercase(Locale.US)
        val parsed = aliases[normalized] ?: token.toIntOrNull() ?: return null
        return parsed.takeIf { it in minVal..maxVal }
    }

    private fun buildHumanSummary(
        minRaw: String,
        hourRaw: String,
        domRaw: String,
        monRaw: String,
        dowRaw: String,
        context: Context? = null,
    ): String {
        val minuteInt = minRaw.toIntOrNull()
        val hourInt = hourRaw.toIntOrNull()
        val allCalendar = domRaw == "*" && monRaw == "*" && dowRaw == "*"

        if (allCalendar) {
            if (minRaw == "*" && hourRaw == "*") return str(context, R.string.cron_every_minute, "Every minute")
            if (minRaw.startsWith("*/") && hourRaw == "*") {
                val step = minRaw.removePrefix("*/").toInt()
                return if (step == 1) {
                    str(context, R.string.cron_every_minute, "Every minute")
                } else {
                    str(context, R.string.cron_every_n_minutes, "Every %1\$d minutes", step)
                }
            }
            if (minRaw == "0" && hourRaw == "*") return str(context, R.string.cron_every_hour, "Every hour")
            if (minuteInt != null && hourRaw == "*") {
                return str(context, R.string.cron_every_hour_at_min, "Every hour at :%1\$02d", minuteInt)
            }
            if (minRaw == "0" && hourRaw.startsWith("*/")) {
                val step = hourRaw.removePrefix("*/").toInt()
                return if (step == 1) {
                    str(context, R.string.cron_every_hour, "Every hour")
                } else {
                    str(context, R.string.cron_every_n_hours, "Every %1\$d hours", step)
                }
            }
            if (minuteInt != null && hourRaw.startsWith("*/")) {
                val step = hourRaw.removePrefix("*/").toInt()
                return str(context, R.string.cron_every_n_hours_at_min, "Every %1\$d hours at :%2\$02d", step, minuteInt)
            }
        }

        if (minuteInt != null && hourInt != null && monRaw == "*") {
            val timeStr = String.format(Locale.US, "%02d:%02d", hourInt, minuteInt)
            if (domRaw == "*" && dowRaw == "*") {
                return str(context, R.string.cron_every_day_at, "Every day at %1\$s", timeStr)
            }
            val dowUpper = dowRaw.uppercase(Locale.US)
            if (domRaw == "*" && (dowUpper == "1-5" || dowUpper == "MON-FRI")) {
                return str(context, R.string.cron_weekdays_at, "Weekdays at %1\$s", timeStr)
            }
            if (domRaw == "*" && dowUpper in setOf("0,6", "6,0", "6-7", "SAT,SUN", "SUN,SAT", "SAT-SUN")) {
                return str(context, R.string.cron_weekends_at, "Weekends at %1\$s", timeStr)
            }
            val singleDow = parseCronAtom(dowRaw, 0, 7, weekdayNames)
            if (domRaw == "*" && singleDow != null) {
                val weekdayName = str(context, fullWeekdayResIds[singleDow], fullWeekdayFallbacks[singleDow])
                return str(context, R.string.cron_every_weekday_at, "Every %1\$s at %2\$s", weekdayName, timeStr)
            }
            if (domRaw == "*" && dowRaw != "*") {
                return str(context, R.string.cron_selected_weekdays_at, "Selected weekdays at %1\$s", timeStr)
            }
            val singleDom = domRaw.toIntOrNull()
            if (singleDom != null && dowRaw == "*") {
                return str(context, R.string.cron_monthly_day_at, "Monthly on day %1\$d at %2\$s", singleDom, timeStr)
            }
        }

        val timeDesc = when {
            minuteInt != null && hourInt != null -> str(context, R.string.cron_at_time, "At %1\$02d:%2\$02d", hourInt, minuteInt)
            minRaw.startsWith("*/") -> str(context, R.string.cron_every_short_min, "Every %1\$sm", minRaw.removePrefix("*/"))
            hourRaw.startsWith("*/") -> str(context, R.string.cron_every_short_hour, "Every %1\$sh", hourRaw.removePrefix("*/"))
            else -> str(context, R.string.cron_custom_time, "Custom time (%1\$s %2\$s)", minRaw, hourRaw)
        }
        val dateDesc = when {
            domRaw == "*" && monRaw == "*" && dowRaw == "*" -> str(context, R.string.cron_date_every_day, "every day")
            dowRaw != "*" && domRaw == "*" -> str(context, R.string.cron_date_weekday, "weekday %1\$s", dowRaw)
            domRaw != "*" && monRaw == "*" -> str(context, R.string.cron_date_day, "day %1\$s", domRaw)
            else -> str(context, R.string.cron_date_day_month, "day %1\$s, month %2\$s", domRaw, monRaw)
        }
        return str(context, R.string.cron_summary_combined, "%1\$s · %2\$s", timeDesc, dateDesc)
    }
}

@Composable
fun routineStatusDotColor(status: RoutineStatus): Color {
    val colors = Tinta.colors
    return when (status) {
        RoutineStatus.ACTIVE -> colors.success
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
                contentDescription = stringResource(R.string.routines_script_routine),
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
        val fallbackAccent = remember(colors.accent) { Color(colors.accent.toArgb()) }
        AgentAvatar(
            mood = mood,
            size = size,
            accentColor = agent?.accentHex?.let { Color(it) } ?: fallbackAccent,
            visorColor = Color(agent?.visorHex ?: DEFAULT_BUDDY_VISOR_HEX),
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

@Composable
private fun RoutineFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Tinta.colors
    val interaction = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) colors.surface3 else colors.surface,
        animationSpec = tween(160),
        label = "routine-filter-bg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) colors.ink else colors.inkMuted,
        animationSpec = tween(160),
        label = "routine-filter-fg",
    )
    Box(
        modifier = modifier
            .tintaMinTouchTarget()
            .tactilePress(interaction, 0.95f)
            .clip(CircleShape)
            .background(bg)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = fg,
            maxLines = 1,
        )
    }
}

/**
 * R1 ("Plano Home") Routines list — matches HomeChatRow edge-to-edge with a flat matte status dot
 * anchored to the bottom-right corner of the routine icon, status filter chips, zero borders,
 * TalkBack customActions, delete confirmation, and unified Borderless Spotlight + Popover on long-press.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RoutinesListContent(
    routines: List<HermesRoutine>,
    agents: List<AgentProfile>,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onOpenRoutine: (HermesRoutine) -> Unit,
    onRunRoutine: (String) -> Unit,
    onTogglePauseRoutine: (String) -> Unit,
    modifier: Modifier = Modifier,
    onDeleteRoutine: ((String) -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    runningRoutineIds: Set<String> = emptySet(),
    onEnterRoutines: () -> Unit = {},
    onCreateRoutine: (() -> Unit)? = null,
) {
    val view = LocalView.current
    val colors = Tinta.colors
    var contextRoutineId by remember { mutableStateOf<String?>(null) }
    var selectedFilterName by rememberSaveable { mutableStateOf(RoutineStatusFilter.ALL.name) }
    val selectedFilter = remember(selectedFilterName) {
        runCatching { RoutineStatusFilter.valueOf(selectedFilterName) }.getOrDefault(RoutineStatusFilter.ALL)
    }
    var pendingDeleteRoutineId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        onEnterRoutines()
    }

    LaunchedEffect(routines, contextRoutineId) {
        if (contextRoutineId != null && routines.none { it.id == contextRoutineId }) {
            contextRoutineId = null
        }
    }

    var previousFilter by remember { mutableStateOf(selectedFilter) }
    LaunchedEffect(selectedFilter) {
        if (previousFilter != selectedFilter) {
            previousFilter = selectedFilter
            listState.scrollToItem(0)
        }
    }

    val filteredRoutines = remember(routines, selectedFilter, runningRoutineIds) {
        when (selectedFilter) {
            RoutineStatusFilter.ALL -> routines
            RoutineStatusFilter.ACTIVE -> routines.filter { it.status == RoutineStatus.ACTIVE }
            RoutineStatusFilter.RUNNING -> routines.filter {
                it.status == RoutineStatus.RUNNING || it.id in runningRoutineIds
            }
            RoutineStatusFilter.PAUSED -> routines.filter { it.status == RoutineStatus.PAUSED }
            RoutineStatusFilter.ERRORS -> routines.filter {
                it.status == RoutineStatus.ERROR || it.status == RoutineStatus.WARNING
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (routines.isNotEmpty()) {
            val filterListState = rememberLazyListState()
            HorizontalEdgeFadeBox(
                showStartFade = filterListState.canScrollBackward,
                showEndFade = filterListState.canScrollForward,
                color = colors.bg,
                modifier = Modifier.fillMaxWidth(),
            ) {
                LazyRow(
                    state = filterListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("routines_filter_row"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items(RoutineStatusFilter.entries, key = { it.name }) { filter ->
                        val label = when (filter) {
                            RoutineStatusFilter.ALL -> stringResource(R.string.routines_filter_all)
                            RoutineStatusFilter.ACTIVE -> stringResource(R.string.routines_filter_active)
                            RoutineStatusFilter.RUNNING -> stringResource(R.string.routines_filter_running)
                            RoutineStatusFilter.PAUSED -> stringResource(R.string.routines_filter_paused)
                            RoutineStatusFilter.ERRORS -> stringResource(R.string.routines_filter_errors)
                        }
                        RoutineFilterPill(
                            label = label,
                            selected = selectedFilter == filter,
                            onClick = {
                                if (selectedFilter != filter) {
                                    MintHaptics.tick(view)
                                    selectedFilterName = filter.name
                                }
                            },
                            modifier = Modifier.testTag("routines_filter_${filter.name.lowercase()}"),
                        )
                    }
                }
            }
        }

        val agentsById = remember(agents) { agents.associateBy { it.id } }
        val routinesElasticState = rememberTintaElasticOverscrollState(
            allowTop = false,
            allowBottom = true,
            maxBottomDisp = 50.dp,
        )
        TintaElasticOverscrollContainer(
            state = routinesElasticState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("routines_list"),
                contentPadding = PaddingValues(top = 2.dp, bottom = 172.dp),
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
                                text = stringResource(R.string.routines_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.ink,
                            )
                            Text(
                                text = stringResource(R.string.routines_empty_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkMuted,
                            )
                            if (onCreateRoutine != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Button(
                                    onClick = {
                                        MintHaptics.tap(view)
                                        onCreateRoutine()
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .tintaMinTouchTarget()
                                        .testTag("empty_cta_create_routine"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.primary,
                                        contentColor = colors.onPrimary,
                                    ),
                                ) {
                                    Text(
                                        text = stringResource(R.string.home_empty_cta_routine),
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                        }
                    }
                } else if (filteredRoutines.isEmpty()) {
                    item(key = "routines-filter-empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 64.dp, horizontal = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.routines_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.ink,
                            )
                            Text(
                                text = stringResource(R.string.search_no_matches_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkMuted,
                            )
                        }
                    }
                }

                itemsIndexed(
                    items = filteredRoutines,
                    key = { _, r -> r.id },
                    contentType = { _, _ -> "routine_row" },
                ) { _, routine ->
                    val isSpotlighted = contextRoutineId == routine.id
                    val isDimmed = contextRoutineId != null && !isSpotlighted
                    val isTriggering = routine.id in runningRoutineIds
                    val matchingAgent = agentsById[routine.agentProfileId]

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
                            isTriggering = isTriggering,
                            onClick = {
                                MintHaptics.tap(view)
                                onOpenRoutine(routine)
                            },
                            onLongClick = {
                                MintHaptics.longPress(view)
                                contextRoutineId = routine.id
                            },
                            onRunNow = { onRunRoutine(routine.id) },
                            onTogglePause = { onTogglePauseRoutine(routine.id) },
                            onDelete = onDeleteRoutine?.let {
                                { pendingDeleteRoutineId = routine.id }
                            },
                        )

                        RoutineRowContextPopover(
                            expanded = isSpotlighted,
                            routine = routine,
                            isTriggering = isTriggering,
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
                            onDelete = onDeleteRoutine?.let {
                                {
                                    MintHaptics.tap(view)
                                    contextRoutineId = null
                                    pendingDeleteRoutineId = routine.id
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    val deleteId = pendingDeleteRoutineId
    if (deleteId != null && onDeleteRoutine != null) {
        RoutineDeleteConfirmDialog(
            onDismiss = { pendingDeleteRoutineId = null },
            onConfirm = {
                MintHaptics.reject(view)
                pendingDeleteRoutineId = null
                onDeleteRoutine(deleteId)
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RoutineRow(
    routine: HermesRoutine,
    matchingAgent: AgentProfile?,
    isSpotlighted: Boolean,
    isDimmed: Boolean,
    isTriggering: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRunNow: () -> Unit,
    onTogglePause: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val colors = Tinta.colors
    val interaction = remember { MutableInteractionSource() }
    val rowAlphaState = animateFloatAsState(
        targetValue = if (isDimmed) 0.34f else 1f,
        animationSpec = tween(160),
        label = "routine-row-dim",
    )
    val isPaused = routine.status == RoutineStatus.PAUSED
    val isRunning = routine.status == RoutineStatus.RUNNING || isTriggering
    val isAttention = routine.status == RoutineStatus.WARNING || routine.status == RoutineStatus.ERROR

    val runNowLabel = stringResource(R.string.routines_run_now)
    val pauseResumeLabel = stringResource(if (isPaused) R.string.routines_resume else R.string.routines_pause)
    val deleteLabel = stringResource(R.string.routines_delete)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = rowAlphaState.value
            }
            .background(if (isSpotlighted) colors.surface else colors.bg)
            .defaultMinSize(minHeight = MintTouch.row)
            .tactilePress(interaction, 0.985f)
            .semantics {
                customActions = buildList {
                    if (!isRunning) {
                        add(
                            CustomAccessibilityAction(runNowLabel) {
                                onRunNow()
                                true
                            },
                        )
                    }
                    add(
                        CustomAccessibilityAction(pauseResumeLabel) {
                            onTogglePause()
                            true
                        },
                    )
                    if (onDelete != null) {
                        add(
                            CustomAccessibilityAction(deleteLabel) {
                                onDelete()
                                true
                            },
                        )
                    }
                }
            }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 20.dp, vertical = 11.dp)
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
                            isRunning -> FontWeight.SemiBold
                            isPaused -> FontWeight.Normal
                            else -> FontWeight.Medium
                        },
                    ),
                    color = if (isPaused) colors.inkMuted else colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                val use24Hour = LocalUse24HourClock.current
                val rightLabel = TimestampFormat.formatForDisplay(
                    routine.nextRunLabel.ifBlank {
                        if (isPaused) stringResource(R.string.routines_status_paused) else routine.lastRunLabel
                    },
                    use24Hour,
                )
                if (rightLabel.isNotBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = rightLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted,
                    )
                }
            }

            val cleanSummary = remember(routine.lastSummary) {
                PreviewTextFormatter.stripMarkdown(routine.lastSummary)
            }
            when {
                isRunning -> {
                    RoutineQuietPulseLine(
                        label = cleanSummary.ifBlank { stringResource(R.string.routines_status_running) },
                        tint = colors.inkSecondary,
                    )
                }
                isAttention -> {
                    Text(
                        text = cleanSummary.ifBlank {
                            if (routine.status == RoutineStatus.ERROR) {
                                stringResource(R.string.routines_status_failed)
                            } else {
                                stringResource(R.string.routines_status_warning)
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (routine.status == RoutineStatus.ERROR) colors.danger else colors.amber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                else -> {
                    val scriptLabel = stringResource(R.string.routines_script)
                    val scheduledFallback = stringResource(R.string.routines_scheduled_routine)
                    val subText = buildString {
                        if (routine.scheduleDisplay.isNotBlank()) append(routine.scheduleDisplay)
                        if (routine.isScriptOnly) {
                            if (isNotEmpty()) append(" · ")
                            append(scriptLabel)
                        }
                        if (cleanSummary.isNotBlank()) {
                            if (isNotEmpty()) append(" · ")
                            append(cleanSummary)
                        }
                    }.ifBlank { routine.schedule.ifBlank { scheduledFallback } }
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
    isTriggering: Boolean,
    onDismiss: () -> Unit,
    onRunNow: () -> Unit,
    onTogglePause: () -> Unit,
    onOpenDetails: () -> Unit,
    onDelete: (() -> Unit)? = null,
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
    val isPaused = routine.status == RoutineStatus.PAUSED
    val isRunning = routine.status == RoutineStatus.RUNNING || isTriggering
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
                .width(220.dp)
                .graphicsLayer {
                    val p = enterAnim.value
                    alpha = p.coerceIn(0f, 1f)
                    val s = 0.91f + 0.09f * p
                    scaleX = s
                    scaleY = s
                    translationY = (1f - p) * -10f
                    transformOrigin = TransformOrigin(0.85f, 0f)
                }
                .testTag("routine_context_popover"),
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                RoutinePopoverRow(
                    label = stringResource(if (isRunning) R.string.routines_running_ellipsis else R.string.routines_run_now),
                    icon = Icons.Rounded.PlayArrow,
                    tint = if (isRunning) colors.inkMuted else colors.accent,
                    enabled = !isRunning,
                    testTag = "routine_popover_run_now",
                    onClick = onRunNow,
                )
                RoutinePopoverRow(
                    label = stringResource(if (isPaused) R.string.routines_resume else R.string.routines_pause),
                    icon = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    tint = colors.ink,
                    testTag = "routine_popover_toggle_pause",
                    onClick = onTogglePause,
                )
                RoutinePopoverRow(
                    label = stringResource(R.string.routines_open_details),
                    icon = Icons.Rounded.Tune,
                    tint = colors.ink,
                    testTag = "routine_popover_open_details",
                    onClick = onOpenDetails,
                )
                if (onDelete != null) {
                    RoutinePopoverRow(
                        label = stringResource(R.string.action_delete),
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
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tintaMinTouchTarget()
            .tactilePress(interaction, 0.97f)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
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
    onOpenRun: ((RoutineRunRecord) -> Unit)? = null,
    runningRoutineIds: Set<String> = emptySet(),
    onEnterRoutineDetail: (String) -> Unit = {},
) {
    val view = LocalView.current
    val colors = Tinta.colors
    var isEditing by rememberSaveable(routine.id) { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable(routine.id) { mutableStateOf(false) }

    LaunchedEffect(routine.id) {
        onEnterRoutineDetail(routine.id)
        onLoadRuns()
    }

    BackHandler(enabled = isEditing) {
        isEditing = false
    }

    if (isEditing) {
        CreateOrEditRoutineScreen(
            title = stringResource(R.string.routines_edit),
            confirmLabel = stringResource(R.string.action_save),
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
        stringResource(R.string.routines_script_no_llm)
    } else {
        matchingAgent?.displayName ?: routine.agentProfileId.replaceFirstChar { it.uppercase() }
    }
    val isPaused = routine.status == RoutineStatus.PAUSED
    val isTriggering = routine.id in runningRoutineIds
    val isRunning = routine.status == RoutineStatus.RUNNING || isTriggering
    val statusText = when {
        isRunning -> stringResource(R.string.routines_status_running)
        routine.status == RoutineStatus.WARNING -> stringResource(R.string.routines_status_warning)
        routine.status == RoutineStatus.ERROR -> stringResource(R.string.routines_status_failed)
        routine.status == RoutineStatus.PAUSED -> stringResource(R.string.routines_status_paused)
        routine.nextRunLabel.isNotBlank() -> stringResource(R.string.routines_status_active_next, routine.nextRunLabel)
        else -> stringResource(R.string.routines_status_active)
    }

    Scaffold(
        containerColor = colors.bg,
        contentWindowInsets = WindowInsets.systemBars
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal),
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
                    modifier = Modifier.tintaMinTouchTarget(),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.routines_back),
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
                        text = routine.scheduleDisplay.ifBlank {
                            routine.schedule.ifBlank { stringResource(R.string.routines_title) }
                        },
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
                    modifier = Modifier
                        .tintaMinTouchTarget()
                        .testTag("routine_edit_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.routines_edit),
                        tint = colors.ink,
                        modifier = Modifier.size(20.dp),
                    )
                }

                IconButton(
                    onClick = {
                        MintHaptics.tap(view)
                        showDeleteConfirm = true
                    },
                    modifier = Modifier
                        .tintaMinTouchTarget()
                        .testTag("routine_delete_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.routines_delete),
                        tint = colors.inkMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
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
                        color = when {
                            routine.status == RoutineStatus.WARNING -> colors.amber
                            routine.status == RoutineStatus.ERROR -> colors.danger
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
                    enabled = !isRunning,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("routine_run_now_button"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                        disabledContainerColor = colors.surfaceElevated,
                        disabledContentColor = colors.inkMuted,
                    ),
                ) {
                    if (isRunning) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .size(16.dp)
                                .testTag("routine_run_now_spinner"),
                            strokeWidth = 2.dp,
                            color = colors.inkMuted,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.routines_running_ellipsis),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.routines_run_now),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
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
                        text = stringResource(if (isPaused) R.string.routines_resume else R.string.routines_pause),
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
                    text = stringResource(if (routine.isScriptOnly) R.string.routines_script else R.string.routines_instructions),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkMuted,
                )
                Text(
                    text = routine.prompt.ifBlank { stringResource(R.string.routines_no_prompt) },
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
                    label = stringResource(R.string.routines_schedule),
                    value = routine.scheduleDisplay.ifBlank {
                        routine.schedule.ifBlank { stringResource(R.string.routines_custom) }
                    },
                    monoSub = routine.schedule.takeIf { it.isNotBlank() && it != routine.scheduleDisplay },
                )
                if (routine.deliver.isNotBlank()) {
                    RoutineMetaRow(
                        label = stringResource(R.string.routines_delivery),
                        value = routine.deliver,
                    )
                }
                if (routine.lastRunLabel.isNotBlank()) {
                    RoutineMetaRow(
                        label = stringResource(R.string.routines_last_run),
                        value = TimestampFormat.formatForDisplay(routine.lastRunLabel, LocalUse24HourClock.current),
                    )
                }
            }

            // Recent runs history
            Text(
                text = stringResource(R.string.routines_recent_runs),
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
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val cleanLastSummary = remember(routine.lastSummary) {
                        PreviewTextFormatter.stripMarkdown(routine.lastSummary, maxChars = 400)
                    }
                    Text(
                        text = cleanLastSummary.ifBlank { stringResource(R.string.routines_no_run_history) },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkMuted,
                    )
                    val lastSid = routine.lastSessionId
                    if (!lastSid.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .tintaMinTouchTarget()
                                .clip(CircleShape)
                                .background(colors.surfaceElevated)
                                .clickable {
                                    MintHaptics.tap(view)
                                    onOpenRunSession(lastSid)
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.routines_open_last_session),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.ink,
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(MintShapes.lg))
                        .background(colors.surface),
                ) {
                    routine.recentRuns.forEach { run ->
                        RoutineRunRow(
                            run = run,
                            onOpenRun = onOpenRun?.let { open ->
                                {
                                    MintHaptics.tap(view)
                                    open(run)
                                }
                            },
                            onOpenSession = run.sessionId?.let { sid ->
                                {
                                    MintHaptics.tap(view)
                                    onOpenRunSession(sid)
                                }
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(48.dp))
            }
            EdgeFadeOverlay(
                color = colors.bg,
                fromBottom = true,
                height = 36.dp,
                includeNavigationBar = true,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (showDeleteConfirm) {
        RoutineDeleteConfirmDialog(
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                MintHaptics.reject(view)
                showDeleteConfirm = false
                onDeleteRoutine()
                onBack()
            },
        )
    }
}

@Composable
private fun RoutineDeleteConfirmDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = Tinta.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceElevated,
        titleContentColor = colors.ink,
        textContentColor = colors.inkSecondary,
        title = {
            Text(
                text = stringResource(R.string.routines_delete_confirm_title),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.routines_delete_confirm_body),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier
                    .tintaMinTouchTarget()
                    .testTag("routine_delete_confirm_button"),
            ) {
                Text(
                    text = stringResource(R.string.action_delete),
                    color = colors.danger,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.tintaMinTouchTarget(),
            ) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    color = colors.inkSecondary,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
    )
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
    onOpenRun: (() -> Unit)? = null,
    onOpenSession: (() -> Unit)?,
) {
    val view = LocalView.current
    val colors = Tinta.colors
    var expanded by rememberSaveable(run.id) { mutableStateOf(false) }
    val cleanSummary = remember(run.summary) {
        PreviewTextFormatter.stripMarkdown(run.summary, maxChars = 240)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .tintaMinTouchTarget()
            .clickable {
                if (onOpenRun != null) {
                    onOpenRun()
                } else {
                    MintHaptics.tap(view)
                    expanded = !expanded
                }
            }
            .padding(horizontal = 16.dp, vertical = 13.dp)
            .testTag("routine_run_row_${run.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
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
                        text = TimestampFormat.formatForDisplay(run.startedAtLabel, LocalUse24HourClock.current),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.ink,
                        modifier = Modifier.weight(1f),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (run.durationLabel.isNotBlank()) {
                            Text(
                                text = run.durationLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkMuted,
                            )
                        }
                        Icon(
                            imageVector = when {
                                onOpenRun != null -> Icons.AutoMirrored.Rounded.KeyboardArrowRight
                                expanded -> Icons.Rounded.ExpandLess
                                else -> Icons.Rounded.ExpandMore
                            },
                            contentDescription = null,
                            tint = colors.inkMuted,
                            modifier = Modifier
                                .size(18.dp)
                                .testTag("routine_run_chevron_${run.id}"),
                        )
                    }
                }
                if (cleanSummary.isNotBlank()) {
                    Text(
                        text = cleanSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = when (run.status) {
                            RoutineStatus.WARNING -> colors.amber
                            RoutineStatus.ERROR -> colors.danger
                            else -> colors.inkMuted
                        },
                        maxLines = if (onOpenRun == null && expanded) Int.MAX_VALUE else 2,
                        overflow = if (onOpenRun == null && expanded) TextOverflow.Clip else TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (onOpenRun == null && expanded && onOpenSession != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 17.dp),
                horizontalArrangement = Arrangement.Start,
            ) {
                Box(
                    modifier = Modifier
                        .tintaMinTouchTarget()
                        .clip(CircleShape)
                        .background(colors.surfaceElevated)
                        .clickable(onClick = onOpenSession)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("routine_run_open_session_${run.id}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.routines_open_session),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = colors.ink,
                    )
                }
            }
        }
    }
}

/**
 * Full-screen Recent Run detail view (pushed on the normal backstack, never a modal).
 * Shows run metadata, full scrollable output (RichMarkdown or mono for scripts), 1-tap copy,
 * and a button to jump directly to the linked chat session when available.
 */
@Composable
fun RoutineRunDetailScreen(
    routine: HermesRoutine,
    run: RoutineRunRecord,
    onBack: () -> Unit,
    onOpenSession: (() -> Unit)? = null,
) {
    val view = LocalView.current
    val colors = Tinta.colors
    val clipboard = LocalClipboardManager.current
    var copied by remember(run.id) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800L)
            copied = false
        }
    }

    BackHandler(onBack = onBack)

    val statusText = when (run.status) {
        RoutineStatus.RUNNING -> stringResource(R.string.routines_status_running)
        RoutineStatus.WARNING -> stringResource(R.string.routines_status_warning)
        RoutineStatus.ERROR -> stringResource(R.string.routines_status_failed)
        RoutineStatus.PAUSED -> stringResource(R.string.routines_status_paused)
        RoutineStatus.ACTIVE -> stringResource(R.string.routines_status_active)
    }
    val statusColor = when (run.status) {
        RoutineStatus.WARNING -> colors.amber
        RoutineStatus.ERROR -> colors.danger
        RoutineStatus.ACTIVE -> colors.accent
        else -> colors.inkSecondary
    }

    Scaffold(
        containerColor = colors.bg,
        contentWindowInsets = WindowInsets.systemBars
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal),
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
                    modifier = Modifier
                        .tintaMinTouchTarget()
                        .testTag("routine_run_detail_back"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.routines_back),
                        tint = colors.ink,
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.routine_run_detail_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = routine.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (run.summary.isNotBlank()) {
                    IconButton(
                        onClick = {
                            MintHaptics.tap(view)
                            clipboard.setText(AnnotatedString(run.summary))
                            copied = true
                        },
                        modifier = Modifier
                            .tintaMinTouchTarget()
                            .testTag("routine_run_detail_copy"),
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.routine_run_copy_output),
                            tint = if (copied) colors.accent else colors.inkSecondary,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .navigationBarsPadding()
                    .testTag("routine_run_detail_screen"),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(MintShapes.lg))
                    .background(colors.surface),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.routine_run_status_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkMuted,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        RoutineStatusDot(status = run.status, size = 7.dp)
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = statusColor,
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 0.75.dp,
                    color = colors.hairline,
                )
                RoutineMetaRow(
                    label = stringResource(R.string.routine_run_started_label),
                    value = TimestampFormat.formatForDisplay(run.startedAtLabel, LocalUse24HourClock.current).ifBlank { "—" },
                )

                if (run.durationLabel.isNotBlank()) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        thickness = 0.75.dp,
                        color = colors.hairline,
                    )
                    RoutineMetaRow(
                        label = stringResource(R.string.routine_run_duration_label),
                        value = run.durationLabel,
                    )
                }
            }

            if (onOpenSession != null) {
                Button(
                    onClick = {
                        MintHaptics.tap(view)
                        onOpenSession()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("routine_run_detail_open_session"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.routine_run_open_session),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            Text(
                text = stringResource(R.string.routine_run_output_label)
                    .uppercase(androidx.compose.ui.platform.LocalLocale.current.platformLocale),
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 0.8.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = colors.inkMuted,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(MintShapes.lg))
                    .background(colors.surface)
                    .padding(16.dp)
                    .testTag("routine_run_detail_output"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (run.summary.isBlank()) {
                    Text(
                        text = stringResource(R.string.routine_run_no_output),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkMuted,
                    )
                } else if (routine.isScriptOnly) {
                    Text(
                        text = run.summary,
                        style = HermesMonoStyle,
                        color = when (run.status) {
                            RoutineStatus.ERROR -> colors.danger
                            RoutineStatus.WARNING -> colors.amber
                            else -> colors.ink
                        },
                    )
                } else {
                    RichMarkdown(
                        markdown = run.summary,
                        textColor = when (run.status) {
                            RoutineStatus.ERROR -> colors.danger
                            RoutineStatus.WARNING -> colors.amber
                            else -> colors.ink
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(48.dp))
            }
            EdgeFadeOverlay(
                color = colors.bg,
                fromBottom = true,
                height = 36.dp,
                includeNavigationBar = true,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

/**
 * Full-screen Create / Edit Routine screen (zero modal) matching FullScreenCreateScaffold in HomeScreen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateOrEditRoutineScreen(
    title: String = stringResource(R.string.routines_new),
    confirmLabel: String = stringResource(R.string.action_create),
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
    val context = LocalContext.current
    val colors = Tinta.colors

    BackHandler(onBack = onCancel)

    var name by rememberSaveable(title, initialName) { mutableStateOf(initialName) }
    var schedule by rememberSaveable(title, initialSchedule) { mutableStateOf(initialSchedule) }
    var prompt by rememberSaveable(title, initialPrompt) { mutableStateOf(initialPrompt) }
    var selectedAgentId by rememberSaveable(title, initialAgentId) { mutableStateOf(initialAgentId) }
    var deliver by rememberSaveable(title, initialDeliver) { mutableStateOf(initialDeliver) }
    var isScriptOnly by rememberSaveable(title, initialScriptOnly) { mutableStateOf(initialScriptOnly) }

    val cronDescription = remember(schedule, context) { CronPreview.describe(schedule, context) }
    val presetDaily = stringResource(R.string.routines_preset_daily)
    val preset4h = stringResource(R.string.routines_preset_4h)
    val preset30m = stringResource(R.string.routines_preset_30m)
    val presetWeekly = stringResource(R.string.routines_preset_weekly)
    val presets = remember(presetDaily, preset4h, preset30m, presetWeekly) {
        listOf(
            presetDaily to "0 8 * * *",
            preset4h to "0 */4 * * *",
            preset30m to "*/30 * * * *",
            presetWeekly to "0 9 * * 1",
        )
    }

    val deliveryTargets = listOf(
        "announce" to stringResource(R.string.routines_delivery_announce),
        "none" to stringResource(R.string.routines_delivery_none),
        "webhook" to stringResource(R.string.routines_delivery_webhook),
    )

    val canSubmit = name.isNotBlank() && prompt.isNotBlank() && cronDescription.isValid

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
            Box(
                modifier = Modifier
                    .tintaMinTouchTarget()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        MintHaptics.tap(view)
                        onCancel()
                    }
                    .padding(horizontal = 6.dp),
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
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = confirmLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (canSubmit) colors.accent else colors.inkDim,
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
        ) {
            RoutineTextField(
                value = name,
                onValueChange = { name = it },
                label = stringResource(R.string.routines_name_label),
                placeholder = stringResource(R.string.routines_name_hint),
                modifier = Modifier.testTag("create_routine_name_field"),
            )

            Text(
                text = stringResource(R.string.routines_schedule),
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkSecondary,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { (label, expr) ->
                    val selected = schedule.trim() == expr
                    Box(
                        modifier = Modifier
                            .tintaMinTouchTarget()
                            .clip(CircleShape)
                            .background(if (selected) colors.surface3 else colors.surface)
                            .clickable {
                                MintHaptics.tap(view)
                                schedule = expr
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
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
                label = stringResource(R.string.routines_cron_label),
                placeholder = "0 8 * * *",
                isError = schedule.isNotBlank() && !cronDescription.isValid,
                modifier = Modifier.testTag("routine_cron_field"),
            )

            if (cronDescription.isValid) {
                Text(
                    text = cronDescription.summary,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = colors.accent,
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .testTag("cron_preview_summary"),
                )
            } else if (schedule.isNotBlank()) {
                Text(
                    text = cronDescription.errorMessage ?: stringResource(R.string.routines_cron_invalid),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.danger,
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .testTag("cron_preview_error"),
                )
            }

            if (allowAgentChange) {
                var showRunnerAgentPicker by rememberSaveable { mutableStateOf(false) }
                val selectedRunnerAgent = remember(agents, selectedAgentId) {
                    agents.firstOrNull { it.id == selectedAgentId } ?: agents.firstOrNull()
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.routines_runner_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkSecondary,
                    )
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.surface)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        listOf(
                            false to stringResource(R.string.agent_picker_runner_agent),
                            true to stringResource(R.string.routines_script_only),
                        ).forEach { (scriptMode, label) ->
                            val picked = isScriptOnly == scriptMode
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (picked) colors.surfaceElevated else Color.Transparent)
                                    .clickable {
                                        MintHaptics.tap(view)
                                        isScriptOnly = scriptMode
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (picked) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = if (picked) colors.ink else colors.inkMuted,
                                )
                            }
                        }
                    }
                }
                if (!isScriptOnly && agents.isNotEmpty()) {
                    AgentPickerFieldRow(
                        label = stringResource(R.string.agent_picker_runner_agent),
                        selectedAgent = selectedRunnerAgent,
                        fallbackLabel = selectedRunnerAgent?.displayName ?: "",
                        testTag = "routine_runner_agent_picker",
                        onClick = { showRunnerAgentPicker = true },
                    )
                }
                if (showRunnerAgentPicker && agents.isNotEmpty()) {
                    SingleAgentPickerSheet(
                        title = stringResource(R.string.routines_runner_label),
                        agents = agents,
                        selectedAgentId = selectedRunnerAgent?.id.orEmpty(),
                        onSelect = { agent ->
                            isScriptOnly = false
                            selectedAgentId = agent.id
                        },
                        onDismiss = { showRunnerAgentPicker = false },
                    )
                }
            }

            RoutineTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = stringResource(if (isScriptOnly) R.string.routines_shell_command else R.string.routines_instructions),
                placeholder = stringResource(if (isScriptOnly) R.string.routines_shell_command_hint else R.string.routines_instructions_hint),
                singleLine = false,
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.testTag("routine_prompt_field"),
            )

            Text(
                text = stringResource(R.string.routines_delivery),
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkSecondary,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                deliveryTargets.forEach { (key, label) ->
                    val selected = deliver.trim().equals(key, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .testTag("delivery_chip_$key")
                            .tintaMinTouchTarget()
                            .clip(CircleShape)
                            .background(if (selected) colors.surface3 else colors.surface)
                            .clickable {
                                MintHaptics.tap(view)
                                deliver = if (selected) "" else key
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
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
                value = deliver,
                onValueChange = { deliver = it },
                label = stringResource(R.string.routines_delivery_target_label),
                placeholder = stringResource(R.string.routines_delivery_target_hint),
                modifier = Modifier.testTag("routine_deliver_field"),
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
                    .height(MintTouch.std)
                    .testTag("routine_form_submit_button"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
            ) {
                Text(
                    text = stringResource(
                        if (allowAgentChange) R.string.routines_create else R.string.action_save_changes,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                )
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
    isError: Boolean = false,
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
        isError = isError,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(MintShapes.md),
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.surfaceElevated,
            unfocusedContainerColor = colors.surfaceElevated,
            errorContainerColor = colors.surfaceElevated,
            focusedBorderColor = colors.hairlineStrong,
            unfocusedBorderColor = Color.Transparent,
            errorBorderColor = colors.danger,
            focusedTextColor = colors.ink,
            unfocusedTextColor = colors.ink,
            errorTextColor = colors.ink,
            cursorColor = colors.primary,
        ),
    )
}
