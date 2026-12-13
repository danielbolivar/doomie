package dev.hermes.android.core.protocol

import dev.hermes.android.core.model.KanbanStage
import dev.hermes.android.core.model.RoutineStatus
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RoutinesKanbanProtocolTest {

    @Test
    fun formatScheduleDisplayConvertsCommonCronExpressions() {
        assertEquals("Daily · 08:00", HermesRoutinesKanbanParser.formatScheduleDisplay("0 8 * * *"))
        assertEquals("Every 4h", HermesRoutinesKanbanParser.formatScheduleDisplay("0 */4 * * *"))
        assertEquals("Every 30m", HermesRoutinesKanbanParser.formatScheduleDisplay("*/30 * * * *"))
        assertEquals("Mon · 09:00", HermesRoutinesKanbanParser.formatScheduleDisplay("0 9 * * 1"))
        assertEquals("Weekdays · 07:30", HermesRoutinesKanbanParser.formatScheduleDisplay("30 7 * * 1-5"))
    }

    @Test
    fun parseRoutinesHandlesStatusesAndScriptOnlyFlag() {
        val raw = """
            {
              "jobs": [
                {
                  "id": "job-1",
                  "name": "Morning brief",
                  "schedule": "0 8 * * *",
                  "prompt": "Summarize overnight activity",
                  "profile": "doomie",
                  "enabled": true,
                  "status": "ok",
                  "last_summary": "3 PRs merged"
                },
                {
                  "id": "job-2",
                  "name": "Gateway health",
                  "schedule": "*/30 * * * *",
                  "script": "curl -sf http://localhost:9120/api/health",
                  "no_agent": true,
                  "enabled": true,
                  "running": true
                },
                {
                  "id": "job-3",
                  "name": "Dependency audit",
                  "schedule": "0 9 * * 1",
                  "prompt": "Check Gradle deps",
                  "enabled": true,
                  "last_error": "Ktor 3.1.2 patch available"
                },
                {
                  "id": "job-4",
                  "name": "Release digest",
                  "schedule": "0 18 * * 5",
                  "prompt": "Draft notes",
                  "paused": true
                }
              ]
            }
        """.trimIndent()

        val parsed = HermesRoutinesKanbanParser.parseRoutines(Json.parseToJsonElement(raw))
        assertEquals(4, parsed.size)

        assertEquals(RoutineStatus.ACTIVE, parsed[0].status)
        assertEquals("Daily · 08:00", parsed[0].scheduleDisplay)
        assertFalse(parsed[0].isScriptOnly)

        assertEquals(RoutineStatus.RUNNING, parsed[1].status)
        assertTrue(parsed[1].isScriptOnly)
        assertEquals("now", parsed[1].nextRunLabel)

        assertEquals(RoutineStatus.WARNING, parsed[2].status)
        assertEquals("Ktor 3.1.2 patch available", parsed[2].lastSummary)

        assertEquals(RoutineStatus.PAUSED, parsed[3].status)
        assertFalse(parsed[3].enabled)
        assertEquals("Paused", parsed[3].nextRunLabel)
    }

    @Test
    fun parseKanbanTasksSupportsGroupedColumnsAndFlatArrays() {
        val grouped = """
            {
              "board_slug": "hermes-android",
              "columns": {
                "in_progress": [
                  {
                    "id": "K-41",
                    "title": "Wire kanban RPC",
                    "assignee": "spark",
                    "branch": "feat/kanban",
                    "session_id": "sess-k41"
                  }
                ],
                "blocked": [
                  {
                    "id": "K-39",
                    "title": "Confirm gateway auth scope",
                    "assignee": "doomie",
                    "blocked_reason": "Needs approval on :9120"
                  }
                ],
                "completed": [
                  {
                    "id": "K-36",
                    "title": "Migrate ProjectScreen",
                    "assignee": "atlas"
                  }
                ]
              }
            }
        """.trimIndent()

        val tasks = HermesRoutinesKanbanParser.parseKanbanTasks(Json.parseToJsonElement(grouped))
        assertEquals(3, tasks.size)
        assertEquals(KanbanStage.RUNNING, tasks[0].stage)
        assertEquals("sess-k41", tasks[0].sessionId)
        assertEquals(KanbanStage.BLOCKED, tasks[1].stage)
        assertEquals("Needs approval on :9120", tasks[1].statusNote)
        assertEquals(KanbanStage.DONE, tasks[2].stage)
        assertEquals("hermes-android", tasks[0].boardSlug)
    }

    @Test
    fun httpClientCallsCronAndKanbanEndpointsWithAuth() = runTest {
        val seenRequests = mutableListOf<Pair<HttpMethod, String>>()
        val engine = MockEngine { request ->
            seenRequests += request.method to request.url.encodedPathAndQuery
            assertEquals("Bearer test-token", request.headers[HttpHeaders.Authorization])
            val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            when {
                request.url.encodedPath == "/api/cron/jobs" -> respond(
                    content = """{"jobs":[{"id":"r1","name":"Morning brief","schedule":"0 8 * * *","prompt":"hi"}]}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                request.url.encodedPath == "/api/cron/jobs/r1/trigger" -> respond(
                    content = """{"ok":true}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                request.url.encodedPath == "/api/plugins/kanban/board" -> respond(
                    content = """{"board":"hermes-android","tasks":[{"id":"K-1","title":"Ship board","status":"ready","assignee":"spark"}]}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                request.url.encodedPath == "/api/plugins/kanban/tasks/K-1" && request.method == HttpMethod.Patch -> respond(
                    content = """{"ok":true}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
                else -> respond(
                    content = """{"ok":true}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders,
                )
            }
        }

        val client = HermesHttpClient(engine = engine)
        val routines = client.fetchRoutines("https://hermes.local:9120", bearerToken = "test-token")
        assertEquals(1, routines.size)
        assertEquals("Morning brief", routines[0].name)

        client.runRoutineNow("https://hermes.local:9120", "r1", bearerToken = "test-token")

        val tasks = client.fetchKanbanBoard("https://hermes.local:9120", boardSlug = "hermes-android", bearerToken = "test-token")
        assertEquals(1, tasks.size)
        assertEquals(KanbanStage.READY, tasks[0].stage)

        client.updateKanbanTask(
            baseUrl = "https://hermes.local:9120",
            taskId = "K-1",
            boardSlug = "hermes-android",
            stage = KanbanStage.RUNNING,
            bearerToken = "test-token",
        )

        assertTrue(seenRequests.any { it.first == HttpMethod.Get && it.second == "/api/cron/jobs?profile=all" })
        assertTrue(seenRequests.any { it.first == HttpMethod.Post && it.second == "/api/cron/jobs/r1/trigger" })
        assertTrue(seenRequests.any { it.first == HttpMethod.Get && it.second == "/api/plugins/kanban/board?board=hermes-android" })
        assertTrue(seenRequests.any { it.first == HttpMethod.Patch && it.second == "/api/plugins/kanban/tasks/K-1?board=hermes-android" })
        client.close()
    }
}
