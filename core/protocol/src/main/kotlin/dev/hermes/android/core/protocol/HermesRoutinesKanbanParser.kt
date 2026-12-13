package dev.hermes.android.core.protocol

import dev.hermes.android.core.model.HermesRoutine
import dev.hermes.android.core.model.KanbanBoardSummary
import dev.hermes.android.core.model.KanbanStage
import dev.hermes.android.core.model.KanbanTask
import dev.hermes.android.core.model.RoutineRunRecord
import dev.hermes.android.core.model.RoutineStatus
import dev.hermes.android.core.model.TimestampFormat
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import java.time.Duration
import java.time.Instant
import java.util.Locale

/**
 * Resilient parsers for Hermes 1.0.x Cron/Routines (/api/cron) and Kanban
 * (/api/plugins/kanban) payloads across gateway versions and plugin schemas.
 */
object HermesRoutinesKanbanParser {

    fun parseRoutines(element: JsonElement): List<HermesRoutine> {
        val array = when (element) {
            is JsonArray -> element
            is JsonObject -> (
                element["jobs"]
                    ?: element["routines"]
                    ?: element["items"]
                    ?: element["data"]
                ) as? JsonArray ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
        }
        return array.mapNotNull { item ->
            (item as? JsonObject)?.let(::parseRoutineObject)
        }
    }

    fun parseSingleRoutine(element: JsonElement): HermesRoutine? {
        val obj = when (element) {
            is JsonObject -> (element["job"] ?: element["routine"] ?: element) as? JsonObject
            else -> null
        } ?: return null
        return parseRoutineObject(obj)
    }

    fun parseRoutineRuns(element: JsonElement): List<RoutineRunRecord> {
        val array = when (element) {
            is JsonArray -> element
            is JsonObject -> (element["runs"] ?: element["history"] ?: element["items"]) as? JsonArray
                ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
        }
        return array.mapIndexedNotNull { idx, item ->
            val obj = item as? JsonObject ?: return@mapIndexedNotNull null
            parseRunRecord(obj, idx)
        }
    }

    fun parseKanbanBoards(element: JsonElement): List<KanbanBoardSummary> {
        val array = when (element) {
            is JsonArray -> element
            is JsonObject -> (element["boards"] ?: element["items"]) as? JsonArray ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
        }
        return array.mapNotNull { item ->
            when (item) {
                is JsonPrimitive -> item.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    KanbanBoardSummary(slug = it, name = it)
                }
                is JsonObject -> {
                    val slug = item.str("slug", "board_slug", "id", "name") ?: return@mapNotNull null
                    val name = item.str("name", "label", "title") ?: slug
                    val count = item.int("task_count", "taskCount", "count") ?: 0
                    val projectId = item.str("project_id", "projectId")
                    val projectName = item.str("project_name", "projectName")
                    val defaultWorkdir = item.str("default_workdir", "defaultWorkdir", "workdir", "repo_path", "path")
                    KanbanBoardSummary(
                        slug = slug,
                        name = name,
                        taskCount = count,
                        projectId = projectId,
                        projectName = projectName,
                        defaultWorkdir = defaultWorkdir,
                    )
                }
                else -> null
            }
        }
    }

    fun parseKanbanTasks(
        element: JsonElement,
        fallbackBoardSlug: String = "",
    ): List<KanbanTask> {
        val tasks = mutableListOf<KanbanTask>()
        val seenIds = mutableSetOf<String>()

        fun addTask(obj: JsonObject, columnStageOverride: KanbanStage? = null) {
            val parsed = parseKanbanTaskObject(obj, fallbackBoardSlug, columnStageOverride) ?: return
            if (seenIds.add(parsed.id)) {
                tasks += parsed
            }
        }

        when (element) {
            is JsonArray -> element.forEach { (it as? JsonObject)?.let { o -> addTask(o) } }
            is JsonObject -> {
                val resolvedSlug = element.str("board", "board_slug", "slug") ?: fallbackBoardSlug
                val directTasks = (element["tasks"] ?: element["items"] ?: element["cards"]) as? JsonArray
                directTasks?.forEach { item ->
                    (item as? JsonObject)?.let { obj ->
                        val parsed = parseKanbanTaskObject(obj, resolvedSlug, null)
                        if (parsed != null && seenIds.add(parsed.id)) tasks += parsed
                    }
                }

                when (val columns = element["columns"] ?: element["lanes"] ?: element["stages"]) {
                    is JsonArray -> {
                        columns.forEach { col ->
                            val colObj = col as? JsonObject ?: return@forEach
                            val colKey = colObj.str("id", "status", "key", "stage", "name")
                            val colStage = colKey?.let { KanbanStage.fromWire(it) }
                            val colTasks = (colObj["tasks"] ?: colObj["items"] ?: colObj["cards"]) as? JsonArray
                            colTasks?.forEach { item ->
                                (item as? JsonObject)?.let { obj ->
                                    val parsed = parseKanbanTaskObject(obj, resolvedSlug, colStage)
                                    if (parsed != null && seenIds.add(parsed.id)) tasks += parsed
                                }
                            }
                        }
                    }
                    is JsonObject -> {
                        columns.entries.forEach { (colKey, colVal) ->
                            val colStage = KanbanStage.fromWire(colKey)
                            val colTasks = when (colVal) {
                                is JsonArray -> colVal
                                is JsonObject -> (colVal["tasks"] ?: colVal["items"] ?: colVal["cards"]) as? JsonArray
                                else -> null
                            }
                            colTasks?.forEach { item ->
                                (item as? JsonObject)?.let { obj ->
                                    val parsed = parseKanbanTaskObject(obj, resolvedSlug, colStage)
                                    if (parsed != null && seenIds.add(parsed.id)) tasks += parsed
                                }
                            }
                        }
                    }
                    else -> Unit
                }
            }
            else -> Unit
        }

        return tasks
    }

    fun parseSingleKanbanTask(
        element: JsonElement,
        fallbackBoardSlug: String = "",
    ): KanbanTask? {
        val obj = when (element) {
            is JsonObject -> (element["task"] ?: element["card"] ?: element) as? JsonObject
            else -> null
        } ?: return null
        return parseKanbanTaskObject(obj, fallbackBoardSlug, null)
    }

    /**
     * Converts common 5-field cron expressions into calm, readable schedule text
     * matching Doomie's Tinta copy style ("Daily · 08:00", "Every 4h", "Mon · 09:00").
     */
    fun formatScheduleDisplay(rawSchedule: String, humanHint: String? = null): String {
        val hint = humanHint?.trim()?.takeIf { it.isNotEmpty() && !it.startsWith("*") }
        if (hint != null) return hint

        val trimmed = rawSchedule.trim()
        if (trimmed.isEmpty()) return "Scheduled"
        val lower = trimmed.lowercase(Locale.US)
        when (lower) {
            "@hourly" -> return "Every 1h"
            "@daily", "@midnight" -> return "Daily · 00:00"
            "@weekly" -> return "Sun · 00:00"
            "@monthly" -> return "Monthly"
        }

        val parts = trimmed.split(Regex("\\s+"))
        if (parts.size != 5) return trimmed

        val (min, hour, dom, month, dow) = parts
        if (min.startsWith("*/") && hour == "*" && dom == "*" && month == "*" && dow == "*") {
            val step = min.removePrefix("*/").toIntOrNull()
            if (step != null && step > 0) return "Every ${step}m"
        }
        if (min == "0" && hour.startsWith("*/") && dom == "*" && month == "*" && dow == "*") {
            val step = hour.removePrefix("*/").toIntOrNull()
            if (step != null && step > 0) return "Every ${step}h"
        }
        val mInt = min.toIntOrNull()
        val hInt = hour.toIntOrNull()
        if (mInt != null && hInt != null && dom == "*" && month == "*") {
            val hhmm = String.format(Locale.US, "%02d:%02d", hInt, mInt)
            if (dow == "*") return "Daily · $hhmm"
            if (dow == "1-5") return "Weekdays · $hhmm"
            val dayName = when (dow.lowercase(Locale.US)) {
                "0", "7", "sun" -> "Sun"
                "1", "mon" -> "Mon"
                "2", "tue" -> "Tue"
                "3", "wed" -> "Wed"
                "4", "thu" -> "Thu"
                "5", "fri" -> "Fri"
                "6", "sat" -> "Sat"
                else -> null
            }
            if (dayName != null) return "$dayName · $hhmm"
        }
        return trimmed
    }

    fun formatRelativeFuture(iso: String?): String {
        val raw = iso?.trim()?.takeIf { it.isNotEmpty() } ?: return ""
        val instant = runCatching { Instant.parse(raw) }.getOrNull() ?: return TimestampFormat.formatSmartTimestamp(raw)
        val now = Instant.now()
        val diff = Duration.between(now, instant)
        val seconds = diff.seconds
        return when {
            seconds <= 0L -> "soon"
            seconds < 60L -> "in ${seconds}s"
            seconds < 3600L -> "in ${seconds / 60L}m"
            seconds < 86_400L -> "in ${seconds / 3600L}h"
            else -> TimestampFormat.formatSmartTimestamp(raw)
        }
    }

    private fun parseRoutineObject(obj: JsonObject): HermesRoutine? {
        val id = obj.str("id", "job_id", "jobId", "name") ?: return null
        val name = obj.str("name", "title", "label") ?: id
        val scheduleObj = obj["schedule"] as? JsonObject
        val rawSchedule = obj.str("schedule", "cron", "cron_expr", "expr", "expression")
            ?: scheduleObj?.str("expr", "cron", "expression", "display")
            ?: ""
        val scheduleHint = obj.str("schedule_display", "scheduleDisplay", "human_schedule", "humanSchedule")
            ?: scheduleObj?.str("display", "human")
        val prompt = obj.str("prompt", "message", "instruction", "instructions", "script", "command") ?: ""
        val profile = obj.str("profile", "agent_profile_id", "agentProfileId", "agent") ?: "default"
        val deliver = obj.str("deliver", "delivery", "delivery_target", "target") ?: ""
        val scriptOnly = obj.bool("no_agent", "noAgent", "script_only", "scriptOnly")
            ?: (!obj.str("script").isNullOrBlank() && obj.str("prompt").isNullOrBlank())

        val pausedFlag = obj.bool("paused", "is_paused", "isPaused")
        val enabledFlag = obj.bool("enabled", "is_enabled", "isEnabled", "active")
        val enabled = when {
            pausedFlag != null -> !pausedFlag
            enabledFlag != null -> enabledFlag
            else -> true
        }
        val isRunning = obj.bool("running", "is_running", "isRunning") ?: false
        val rawStatus = obj.str("status", "state", "last_status", "lastStatus")
        val lastError = obj.str("last_error", "lastError", "error")
        val status = RoutineStatus.fromWire(
            status = rawStatus,
            enabled = enabled,
            isRunning = isRunning,
            hasError = !lastError.isNullOrBlank(),
        )

        val nextRaw = obj.str("next_run", "nextRun", "next_run_at", "nextRunAt", "next_fire_at")
        val lastRaw = obj.str("last_run", "lastRun", "last_run_at", "lastRunAt", "updated_at")
        val nextRunLabel = when (status) {
            RoutineStatus.PAUSED -> "Paused"
            RoutineStatus.RUNNING -> "now"
            else -> formatRelativeFuture(nextRaw)
        }
        val lastRunLabel = TimestampFormat.formatSmartTimestamp(lastRaw)
        val lastSummary = lastError?.takeIf { it.isNotBlank() }
            ?: obj.str("last_summary", "lastSummary", "last_output", "lastOutput", "summary", "preview")
            ?: prompt.lineSequence().firstOrNull()?.trim().orEmpty()
        val lastSessionId = obj.str("last_session_id", "lastSessionId", "session_id", "sessionId")
        val projectId = obj.str("project_id", "projectId", "project")
        val inlineRuns = (obj["runs"] ?: obj["recent_runs"] ?: obj["history"])?.let(::parseRoutineRuns).orEmpty()

        return HermesRoutine(
            id = id,
            name = name,
            schedule = rawSchedule,
            scheduleDisplay = formatScheduleDisplay(rawSchedule, scheduleHint),
            prompt = prompt,
            agentProfileId = profile,
            deliver = deliver,
            isScriptOnly = scriptOnly,
            enabled = enabled,
            status = status,
            nextRunLabel = nextRunLabel,
            lastRunLabel = lastRunLabel,
            lastSummary = lastSummary,
            lastSessionId = lastSessionId,
            projectId = projectId,
            recentRuns = inlineRuns,
        )
    }

    private fun parseRunRecord(obj: JsonObject, index: Int): RoutineRunRecord {
        val id = obj.str("id", "run_id", "runId") ?: "run-$index"
        val startedAt = obj.str("started_at", "startedAt", "created_at", "timestamp", "ran_at")
        val durSec = obj.double("duration_seconds", "durationSeconds", "duration_s", "elapsed_seconds")
        val durMs = obj.double("duration_ms", "durationMs")
        val durationLabel = when {
            durSec != null && durSec >= 0.0 -> if (durSec < 10.0) String.format(Locale.US, "%.1fs", durSec) else "${durSec.toInt()}s"
            durMs != null && durMs >= 0.0 -> if (durMs < 1000.0) "${durMs.toInt()}ms" else "${(durMs / 1000.0).toInt()}s"
            else -> obj.str("duration", "duration_label").orEmpty()
        }
        val error = obj.str("error", "error_message")
        val status = RoutineStatus.fromWire(
            status = obj.str("status", "state", "outcome"),
            enabled = true,
            isRunning = obj.bool("running", "is_running") == true,
            hasError = !error.isNullOrBlank(),
        )
        val summary = error?.takeIf { it.isNotBlank() }
            ?: obj.str("summary", "output", "preview", "result", "message")
            ?: ""
        val sessionId = obj.str("session_id", "sessionId")
        return RoutineRunRecord(
            id = id,
            startedAtLabel = TimestampFormat.formatSmartTimestamp(startedAt).ifBlank { "Recent" },
            durationLabel = durationLabel,
            status = status,
            summary = summary,
            sessionId = sessionId,
        )
    }

    private fun parseKanbanTaskObject(
        obj: JsonObject,
        fallbackBoardSlug: String,
        stageOverride: KanbanStage?,
    ): KanbanTask? {
        val id = obj.str("id", "task_id", "taskId", "key") ?: return null
        val title = obj.str("title", "name", "summary") ?: id
        val description = obj.str("body", "description", "details", "prompt") ?: ""
        val rawStage = obj.str("status", "column", "stage", "state", "lane")
        val stage = rawStage?.let { KanbanStage.fromWire(it) } ?: stageOverride ?: KanbanStage.TODO
        val assignee = obj.str("assignee", "agent_profile_id", "agentProfileId", "profile", "worker_profile", "agent")
            ?: "default"
        val branch = obj.str("branch", "git_branch", "gitBranch", "worktree_branch") ?: ""
        val priority = obj.str("priority", "prio") ?: ""
        val blocker = obj.str("blocked_reason", "blockedReason", "blocker", "error")
        val note = blocker?.takeIf { it.isNotBlank() }
            ?: obj.str("status_note", "statusNote", "progress", "last_event", "subtitle")
            ?: description.lineSequence().firstOrNull()?.trim().orEmpty()
        val sessionId = obj.str("session_id", "sessionId", "worker_session_id", "active_session_id")
        val updated = obj.str("updated_at", "updatedAt", "last_active", "created_at")
        val slug = obj.str("board_slug", "boardSlug", "board") ?: fallbackBoardSlug

        return KanbanTask(
            id = id,
            boardSlug = slug,
            title = title,
            description = description,
            stage = stage,
            agentProfileId = assignee,
            branch = branch,
            priority = priority,
            statusNote = note,
            sessionId = sessionId,
            updatedAtLabel = TimestampFormat.formatSmartTimestamp(updated),
        )
    }

    private fun JsonObject.str(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { k ->
            (this[k] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        }

    private fun JsonObject.bool(vararg keys: String): Boolean? =
        keys.firstNotNullOfOrNull { k ->
            (this[k] as? JsonPrimitive)?.booleanOrNull
        }

    private fun JsonObject.int(vararg keys: String): Int? =
        keys.firstNotNullOfOrNull { k ->
            (this[k] as? JsonPrimitive)?.intOrNull
        }

    private fun JsonObject.double(vararg keys: String): Double? =
        keys.firstNotNullOfOrNull { k ->
            (this[k] as? JsonPrimitive)?.doubleOrNull
        }
}
