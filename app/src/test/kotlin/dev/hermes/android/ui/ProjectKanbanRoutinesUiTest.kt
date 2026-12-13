package dev.hermes.android.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.height
import dev.hermes.android.R
import dev.hermes.android.TestFixtures
import dev.hermes.android.core.model.HermesRoutine
import dev.hermes.android.core.model.KanbanStage
import dev.hermes.android.core.model.KanbanTask
import dev.hermes.android.core.model.ProjectKanbanState
import dev.hermes.android.core.model.RoutineRunRecord
import dev.hermes.android.core.model.RoutineStatus
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.ui.project.KanbanTaskDetailScreen
import dev.hermes.android.ui.project.ProjectKanbanBoard
import dev.hermes.android.ui.project.ProjectScreen
import dev.hermes.android.ui.routines.CreateOrEditRoutineScreen
import dev.hermes.android.ui.routines.CronPreview
import dev.hermes.android.ui.routines.RoutineDetailScreen
import dev.hermes.android.ui.routines.RoutineRunDetailScreen
import dev.hermes.android.ui.routines.RoutinesListContent
import dev.hermes.android.ui.theme.MidnightMintTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class ProjectKanbanRoutinesUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun sampleKanbanTasks(): List<KanbanTask> = listOf(
        KanbanTask(
            id = "task-todo",
            boardSlug = "hermes-android",
            title = "Write outbox tests",
            description = "Add Room persistence tests",
            stage = KanbanStage.TODO,
            agentProfileId = "coder",
            branch = "feat/outbox",
            priority = "medium",
        ),
        KanbanTask(
            id = "task-ready",
            boardSlug = "hermes-android",
            title = "Wire deep links",
            stage = KanbanStage.READY,
            agentProfileId = "doomie",
            branch = "feat/links",
            priority = "high",
        ),
        KanbanTask(
            id = "task-review",
            boardSlug = "hermes-android",
            title = "Audit light mode contrast",
            stage = KanbanStage.REVIEW,
            agentProfileId = "spark",
            branch = "fix/light-mode",
            priority = "urgent",
        ),
        KanbanTask(
            id = "task-triage",
            boardSlug = "hermes-android",
            title = "Investigate cold start flash",
            stage = KanbanStage.TRIAGE,
            agentProfileId = "coder",
            priority = "low",
        ),
    )

    private fun sampleRoutines(): List<HermesRoutine> = listOf(
        HermesRoutine(
            id = "r-active",
            name = "Morning Brief",
            schedule = "0 9 * * *",
            scheduleDisplay = "Daily 09:00",
            prompt = "Summarize overnight PRs",
            agentProfileId = "doomie",
            deliver = "announce",
            status = RoutineStatus.ACTIVE,
            lastSummary = "All green",
            recentRuns = listOf(
                RoutineRunRecord(
                    id = "run-1",
                    startedAtLabel = "Today · 09:00",
                    durationLabel = "12s",
                    status = RoutineStatus.ACTIVE,
                    summary = "Checked 5 PRs and posted summary to main inbox without errors.",
                    sessionId = "sess-run-1",
                ),
            ),
        ),
        HermesRoutine(
            id = "r-running",
            name = "Nightly Build",
            schedule = "0 2 * * *",
            scheduleDisplay = "Daily 02:00",
            prompt = "./gradlew test",
            agentProfileId = "coder",
            isScriptOnly = true,
            status = RoutineStatus.RUNNING,
            lastSummary = "Running tests",
        ),
        HermesRoutine(
            id = "r-paused",
            name = "Weekly Cleanup",
            schedule = "0 10 * * 1",
            scheduleDisplay = "Mon 10:00",
            prompt = "Clean stale artifacts",
            agentProfileId = "spark",
            enabled = false,
            status = RoutineStatus.PAUSED,
        ),
        HermesRoutine(
            id = "r-error",
            name = "Staging Healthcheck",
            schedule = "*/15 * * * *",
            scheduleDisplay = "Every 15m",
            prompt = "Check health endpoint",
            agentProfileId = "coder",
            status = RoutineStatus.ERROR,
            lastSummary = "HTTP 503 from staging",
        ),
    )

    @Test
    fun `PullToRefreshBox is completely removed from ProjectKanbanBoard and RoutinesComponents`() {
        val projectRoot = generateSequence(File(".").absoluteFile) { it.parentFile }
            .firstOrNull { File(it, "app/src/main/kotlin").exists() }
            ?: error("Could not locate project root")
        val kanbanSource = File(
            projectRoot,
            "app/src/main/kotlin/dev/hermes/android/ui/project/ProjectKanbanBoard.kt",
        ).readText()
        val routinesSource = File(
            projectRoot,
            "app/src/main/kotlin/dev/hermes/android/ui/routines/RoutinesComponents.kt",
        ).readText()

        assertFalse("ProjectKanbanBoard.kt must not contain PullToRefreshBox", kanbanSource.contains("PullToRefreshBox"))
        assertFalse("RoutinesComponents.kt must not contain PullToRefreshBox", routinesSource.contains("PullToRefreshBox"))
    }

    @Test
    fun `CronPreview describes valid expressions and rejects invalid syntax`() {
        val daily = CronPreview.describe("0 9 * * *")
        assertTrue(daily.isValid)
        assertEquals("Every day at 09:00", daily.summary)

        val weekdays = CronPreview.describe("0 9 * * 1-5")
        assertTrue(weekdays.isValid)
        assertEquals("Weekdays at 09:00", weekdays.summary)

        val every15m = CronPreview.describe("*/15 * * * *")
        assertTrue(every15m.isValid)
        assertEquals("Every 15 minutes", every15m.summary)

        val every4h = CronPreview.describe("0 */4 * * *")
        assertTrue(every4h.isValid)
        assertEquals("Every 4 hours", every4h.summary)

        val monday = CronPreview.describe("0 9 * * 1")
        assertTrue(monday.isValid)
        assertEquals("Every Monday at 09:00", monday.summary)

        listOf(
            "",
            "not a cron",
            "0 9 * *",
            "0 9 * * * *",
            "60 * * * *",
            "0 25 * * *",
            "*/0 * * * *",
            "5-2 * * * *",
        ).forEach { invalid ->
            val result = CronPreview.describe(invalid)
            assertFalse("Expected '$invalid' to be invalid", result.isValid)
            assertTrue(!result.errorMessage.isNullOrBlank())
        }
    }

    @Test
    fun `CreateOrEditRoutineScreen shows CronPreview, blocks invalid cron submit, selects delivery chips, and handles Back`() {
        var cancelled = false
        var submittedDeliver: String? = null
        var submittedCount = 0

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.LIGHT, reducedMotion = true) {
                CreateOrEditRoutineScreen(
                    agents = TestFixtures.sampleAgents,
                    onCancel = { cancelled = true },
                    onConfirm = { _, _, _, _, deliver, _ ->
                        submittedCount += 1
                        submittedDeliver = deliver
                    },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("create_routine_name_field").performTextInput("Daily Digest")
        composeRule.onNodeWithTag("routine_prompt_field").performTextInput("Summarize activity")
        composeRule.onNodeWithTag("cron_preview_summary").assertIsDisplayed()

        // Invalid cron blocks submit and displays inline syntax error
        composeRule.onNodeWithTag("routine_cron_field").performTextClearance()
        composeRule.onNodeWithTag("routine_cron_field").performTextInput("99 * * * *")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("cron_preview_error").assertIsDisplayed()
        composeRule.onNodeWithTag("routine_form_submit_button").performScrollTo().assertIsNotEnabled()

        // Valid cron re-enables submit and updates summary
        composeRule.onNodeWithTag("routine_cron_field").performTextClearance()
        composeRule.onNodeWithTag("routine_cron_field").performTextInput("0 9 * * 1-5")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Weekdays at 09:00").assertIsDisplayed()
        composeRule.onNodeWithTag("delivery_chip_webhook").performScrollTo().performClick()
        composeRule.onNodeWithTag("routine_form_submit_button").performScrollTo().assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals(1, submittedCount)
        assertEquals("webhook", submittedDeliver)

        // BackHandler triggers onCancel
        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertTrue(cancelled)
    }

    @Test
    fun `ProjectScreen triggers quiet refresh, passes project agent on new chat, edits full-screen with BackHandler, and preselects viewed Kanban stage`() {
        val enteredProjects = mutableListOf<String>()
        var newChatAgentId: String? = null
        var updatedProject: Pair<String?, String?>? = null
        var createdStage: KanbanStage? = null

        val kanbanState = ProjectKanbanState(
            boardSlug = "hermes-android",
            boardName = "hermes-android",
            tasks = sampleKanbanTasks(),
            isAvailable = true,
        )

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.LIGHT, reducedMotion = true) {
                ProjectScreen(
                    project = TestFixtures.projectHermesAndroid,
                    sessions = TestFixtures.sampleProjectSessions,
                    agents = TestFixtures.sampleAgents,
                    kanbanState = kanbanState,
                    onBack = {},
                    onOpenSession = {},
                    onNewChatWithAgent = { agentId -> newChatAgentId = agentId },
                    onCreateTask = { _, _, stage, _, _, _ -> createdStage = stage },
                    onUpdateProject = { name, desc -> updatedProject = name to desc },
                    onEnterProject = { id -> enteredProjects += id },
                )
            }
        }
        composeRule.waitForIdle()

        assertEquals(listOf(TestFixtures.projectHermesAndroid.id), enteredProjects)

        // New chat passes project.agentProfileId ("coder")
        composeRule.onNodeWithTag("project_new_chat_button").performClick()
        composeRule.waitForIdle()
        assertEquals("coder", newChatAgentId)

        // Full-screen Edit Project view + BackHandler dismissal
        composeRule.onNodeWithTag("project_edit_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_project_screen").assertIsDisplayed()
        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_project_screen").assertDoesNotExist()

        // Re-open Edit Project and save
        composeRule.onNodeWithTag("project_edit_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_project_name_field").performTextClearance()
        composeRule.onNodeWithTag("edit_project_name_field").performTextInput("Doomie Mobile")
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.action_save)).performClick()
        composeRule.waitForIdle()
        assertEquals("Doomie Mobile", updatedProject?.first)

        // Switch to Board tab -> REVIEW & TRIAGE stage pills visible + touch targets >= 44dp
        composeRule.onNodeWithTag("project_tab_board").performClick()
        composeRule.waitForIdle()

        val readyPill = composeRule.onNodeWithTag("kanban_stage_pill_ready")
        readyPill.assertExists()
        assertTrue(readyPill.getUnclippedBoundsInRoot().height.value >= 43.9f)

        composeRule.onNodeWithTag("kanban_stage_pill_rail")
            .performScrollToNode(hasTestTag("kanban_stage_pill_review"))
        composeRule.onNodeWithTag("kanban_stage_pill_review").assertExists()
        composeRule.onNodeWithTag("kanban_stage_pill_rail")
            .performScrollToNode(hasTestTag("kanban_stage_pill_triage"))
        composeRule.onNodeWithTag("kanban_stage_pill_triage").assertExists()

        // Select Ready stage then tap + New task -> preselects READY
        composeRule.onNodeWithTag("kanban_stage_pill_rail")
            .performScrollToNode(hasTestTag("kanban_stage_pill_ready"))
        readyPill.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("project_add_task_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("create_kanban_task_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("create_task_title_field").performTextInput("Preselected Ready Task")
        composeRule.onNodeWithTag("task_form_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(KanbanStage.READY, createdStage)
    }

    @Test
    fun `ProjectKanbanBoard long-press quick-move menu moves task directly to Review`() {
        var movedTask: Pair<String, KanbanStage>? = null
        val tasks = listOf(
            KanbanTask(
                id = "t-move-1",
                boardSlug = "hermes-android",
                title = "Implement quick-move menu",
                stage = KanbanStage.RUNNING,
                agentProfileId = "coder",
            ),
        )

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.LIGHT, reducedMotion = true) {
                ProjectKanbanBoard(
                    kanbanState = ProjectKanbanState(
                        boardSlug = "hermes-android",
                        boardName = "hermes-android",
                        tasks = tasks,
                        isAvailable = true,
                    ),
                    agents = TestFixtures.sampleAgents,
                    projectAccentHex = 0xFF46DCA8,
                    onOpenTask = {},
                    onDispatchBoard = {},
                    onMoveTask = { taskId, stage -> movedTask = taskId to stage },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("kanban_task_t-move-1").performTouchInput { longClick() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("kanban_quick_move_menu_t-move-1").assertIsDisplayed()
        composeRule.onNodeWithTag("kanban_quick_move_review").performClick()
        composeRule.waitForIdle()

        assertEquals("t-move-1" to KanbanStage.REVIEW, movedTask)
    }

    @Test
    fun `KanbanTaskDetailScreen supports full editing, REVIEW stage mover, and delete confirmation dialog`() {
        var deleted = false
        var updatedTitle: String? = null
        var updatedPriority: String? = null
        var movedStage: KanbanStage? = null

        val task = KanbanTask(
            id = "t-detail-1",
            boardSlug = "hermes-android",
            title = "Original Task",
            description = "Old description",
            stage = KanbanStage.TODO,
            agentProfileId = "coder",
            branch = "main",
            priority = "medium",
        )

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.LIGHT, reducedMotion = true) {
                KanbanTaskDetailScreen(
                    projectLabel = "hermes-android",
                    task = task,
                    agents = TestFixtures.sampleAgents,
                    fallbackAccentHex = 0xFF46DCA8,
                    onBack = {},
                    onMoveStage = { movedStage = it },
                    onOpenWorkerSession = null,
                    onDeleteTask = { deleted = true },
                    onUpdateTask = { title, _, _, _, _, priority ->
                        updatedTitle = title
                        updatedPriority = priority
                    },
                )
            }
        }
        composeRule.waitForIdle()

        // REVIEW and TRIAGE stage pills exist on detail screen
        composeRule.onNodeWithTag("kanban_detail_stage_review").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(KanbanStage.REVIEW, movedStage)

        // Full task edit
        composeRule.onNodeWithTag("kanban_edit_task_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_kanban_task_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("create_task_title_field").performTextClearance()
        composeRule.onNodeWithTag("create_task_title_field").performTextInput("Updated Task Title")
        composeRule.onNodeWithTag("task_form_priority_urgent").performScrollTo().performClick()
        composeRule.onNodeWithTag("task_form_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals("Updated Task Title", updatedTitle)
        assertEquals("urgent", updatedPriority)

        // Delete confirmation required before invoking onDeleteTask
        composeRule.onNodeWithTag("kanban_delete_task_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.kanban_delete_task_confirm_title))
            .assertIsDisplayed()
        assertFalse(deleted)

        composeRule.onNodeWithTag("kanban_delete_confirm_button").performClick()
        composeRule.waitForIdle()
        assertTrue(deleted)
    }

    @Test
    fun `RoutinesListContent filters by status, refreshes on entry, exposes TalkBack customActions, and confirms delete`() {
        var entered = 0
        var deletedId: String? = null
        val routines = sampleRoutines()

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.LIGHT, reducedMotion = true) {
                RoutinesListContent(
                    routines = routines,
                    agents = TestFixtures.sampleAgents,
                    onOpenRoutine = {},
                    onRunRoutine = {},
                    onTogglePauseRoutine = {},
                    onDeleteRoutine = { deletedId = it },
                    onEnterRoutines = { entered += 1 },
                )
            }
        }
        composeRule.waitForIdle()

        assertEquals(1, entered)

        // TalkBack customActions present on RoutineRow
        val firstRowNode = composeRule.onNodeWithTag("routine_row_r-active").fetchSemanticsNode()
        val actions = firstRowNode.config[SemanticsActions.CustomActions]
        assertTrue(actions.any { it.label == composeRule.activity.getString(R.string.routines_run_now) })
        assertTrue(actions.any { it.label == composeRule.activity.getString(R.string.routines_pause) })
        assertTrue(actions.any { it.label == composeRule.activity.getString(R.string.routines_delete) })

        // Filter: Paused
        composeRule.onNodeWithTag("routines_filter_row")
            .performScrollToNode(hasTestTag("routines_filter_paused"))
        val pausedChip = composeRule.onNodeWithTag("routines_filter_paused")
        assertTrue(pausedChip.getUnclippedBoundsInRoot().height.value >= 43.9f)
        pausedChip.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("routine_row_r-paused").assertExists()
        composeRule.onNodeWithTag("routine_row_r-active").assertDoesNotExist()

        // Filter: Errors
        composeRule.onNodeWithTag("routines_filter_row")
            .performScrollToNode(hasTestTag("routines_filter_errors"))
        composeRule.onNodeWithTag("routines_filter_errors").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("routine_row_r-error").assertExists()
        composeRule.onNodeWithTag("routine_row_r-paused").assertDoesNotExist()

        // Back to All + long-press delete confirmation
        composeRule.onNodeWithTag("routines_filter_row")
            .performScrollToNode(hasTestTag("routines_filter_all"))
        composeRule.onNodeWithTag("routines_filter_all").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("routine_row_r-active").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("routine_popover_delete").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(composeRule.activity.getString(R.string.routines_delete_confirm_title))
            .assertIsDisplayed()
        assertEquals(null, deletedId)
        composeRule.onNodeWithTag("routine_delete_confirm_button").performClick()
        composeRule.waitForIdle()
        assertEquals("r-active", deletedId)
    }

    @Test
    fun `RoutineDetailScreen shows spinner when runningRoutineIds contains id, expands run log, and exits edit mode on Back`() {
        var enteredDetailId: String? = null
        var openedSessionId: String? = null
        var deleted = false
        val routine = sampleRoutines().first()

        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.LIGHT, reducedMotion = true) {
                RoutineDetailScreen(
                    routine = routine,
                    agents = TestFixtures.sampleAgents,
                    onBack = {},
                    onLoadRuns = {},
                    onRunNow = {},
                    onTogglePause = {},
                    onUpdateRoutine = { _, _, _, _ -> },
                    onDeleteRoutine = { deleted = true },
                    onOpenRunSession = { openedSessionId = it },
                    runningRoutineIds = setOf(routine.id),
                    onEnterRoutineDetail = { enteredDetailId = it },
                )
            }
        }
        composeRule.waitForIdle()

        assertEquals(routine.id, enteredDetailId)

        // Run now disabled with inline spinner
        composeRule.onNodeWithTag("routine_run_now_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("routine_run_now_spinner").assertExists()

        // Expand run row -> reveals "Open session" CTA
        composeRule.onNodeWithTag("routine_run_chevron_run-1", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("routine_run_row_run-1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("routine_run_open_session_run-1").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("sess-run-1", openedSessionId)

        // Edit mode + BackHandler exits edit mode cleanly
        composeRule.onNodeWithTag("routine_edit_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("create_routine_screen").assertIsDisplayed()
        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("create_routine_screen").assertDoesNotExist()
        composeRule.onNodeWithTag("routine_run_now_button").assertExists()

        // Delete confirmation dialog
        composeRule.onNodeWithTag("routine_delete_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.routines_delete_confirm_title))
            .assertIsDisplayed()
        assertFalse(deleted)
        composeRule.onNodeWithTag("routine_delete_confirm_button").performClick()
        composeRule.waitForIdle()
        assertTrue(deleted)
    }

    @Test
    fun `RoutinesListContent empty state displays Create routine CTA and CronPreview uses Android resources`() {
        var createClicked = false
        composeRule.setContent {
            MidnightMintTheme(themeMode = ThemeMode.LIGHT, reducedMotion = true) {
                RoutinesListContent(
                    routines = emptyList(),
                    agents = TestFixtures.sampleAgents,
                    onOpenRoutine = {},
                    onRunRoutine = {},
                    onTogglePauseRoutine = {},
                    onCreateRoutine = { createClicked = true },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("empty_cta_create_routine").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(createClicked)

        val localizedDesc = CronPreview.describe("0 9 * * 1-5", composeRule.activity)
        assertTrue(localizedDesc.isValid)
        assertEquals("Weekdays at 09:00", localizedDesc.summary)
    }

    @Test
    fun `RoutineDetailScreen opens full-screen RoutineRunDetailScreen on run tap instead of modal`() {
        val routine = sampleRoutines().first()
        var openedSessionId: String? = null
        var wentBack = false

        composeRule.setContent {
            var openedRun by remember { mutableStateOf<RoutineRunRecord?>(null) }
            MidnightMintTheme(themeMode = ThemeMode.LIGHT, reducedMotion = true) {
                val activeRun = openedRun
                if (activeRun == null) {
                    RoutineDetailScreen(
                        routine = routine,
                        agents = TestFixtures.sampleAgents,
                        onBack = {},
                        onLoadRuns = {},
                        onRunNow = {},
                        onTogglePause = {},
                        onUpdateRoutine = { _, _, _, _ -> },
                        onDeleteRoutine = {},
                        onOpenRunSession = {},
                        onOpenRun = { openedRun = it },
                    )
                } else {
                    RoutineRunDetailScreen(
                        routine = routine,
                        run = activeRun,
                        onBack = {
                            wentBack = true
                            openedRun = null
                        },
                        onOpenSession = activeRun.sessionId?.let { sid -> { openedSessionId = sid } },
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("routine_run_row_run-1").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("routine_run_detail_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("routine_run_detail_output").assertIsDisplayed()
        composeRule.onNodeWithTag("routine_run_detail_copy").assertExists().performClick()
        composeRule.onNodeWithTag("routine_run_detail_open_session").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals("sess-run-1", openedSessionId)

        composeRule.onNodeWithTag("routine_run_detail_back").performClick()
        composeRule.waitForIdle()
        assertTrue(wentBack)
    }
}
