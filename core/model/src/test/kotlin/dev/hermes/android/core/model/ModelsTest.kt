package dev.hermes.android.core.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelsTest {
    @Test
    fun `high risk approval strips SESSION and ALWAYS choices as safety guardrail`() {
        val highRisk = ApprovalRequest(
            requestId = "req-1",
            sessionId = "sess-1",
            toolName = "terminal",
            command = "rm -rf ./build-cache",
            risk = RiskLevel.HIGH,
            choices = listOf(
                ApprovalChoice.ONCE,
                ApprovalChoice.SESSION,
                ApprovalChoice.ALWAYS,
                ApprovalChoice.DENY,
            ),
            memberId = "coder",
            riskReason = "Recursive delete in workspace",
        )

        val secondary = highRisk.effectiveSecondaryChoices()
        assertTrue(secondary.isEmpty())
        assertFalse(secondary.contains(ApprovalChoice.ALWAYS))
        assertFalse(secondary.contains(ApprovalChoice.SESSION))
        assertEquals("coder", highRisk.memberId)
        assertEquals("Recursive delete in workspace", highRisk.riskReason)
    }

    @Test
    fun `low and medium risk approvals keep SESSION and ALWAYS when server offers them`() {
        val lowRisk = ApprovalRequest(
            requestId = "req-2",
            sessionId = "sess-1",
            toolName = "terminal",
            command = "./gradlew test",
            risk = RiskLevel.LOW,
            choices = listOf(
                ApprovalChoice.ONCE,
                ApprovalChoice.SESSION,
                ApprovalChoice.ALWAYS,
                ApprovalChoice.DENY,
            ),
        )
        assertEquals(
            listOf(ApprovalChoice.SESSION, ApprovalChoice.ALWAYS),
            lowRisk.effectiveSecondaryChoices(),
        )

        val mediumRisk = lowRisk.copy(risk = RiskLevel.MEDIUM)
        assertEquals(
            listOf(ApprovalChoice.SESSION, ApprovalChoice.ALWAYS),
            mediumRisk.effectiveSecondaryChoices(),
        )
    }

    @Test
    fun `sortHomeItems places pinned items first and respects filter and query`() {
        val items = listOf(
            HomeListItem(
                key = "agent:hermes",
                kind = HomeItemKind.AGENT,
                targetId = "hermes",
                title = "Hermes",
                preview = "Ready to help",
                timestampLabel = "Now",
                isPinned = false,
            ),
            HomeListItem(
                key = "group:design",
                kind = HomeItemKind.GROUP,
                targetId = "design",
                title = "Design Squad",
                preview = "Reviewing mockups",
                timestampLabel = "2m",
                isPinned = true,
            ),
            HomeListItem(
                key = "project:android",
                kind = HomeItemKind.PROJECT,
                targetId = "android",
                title = "hermes-android",
                preview = "Gradle build green",
                timestampLabel = "5m",
                isPinned = true,
            ),
        )

        val allSorted = sortHomeItems(items, HomeFilter.ALL, "")
        assertEquals(listOf("group:design", "project:android", "agent:hermes"), allSorted.map { it.key })

        val onlyProjects = sortHomeItems(items, HomeFilter.PROJECTS, "")
        assertEquals(listOf("project:android"), onlyProjects.map { it.key })

        val searched = sortHomeItems(items, HomeFilter.ALL, "gradle")
        assertEquals(listOf("project:android"), searched.map { it.key })
    }

    @Test
    fun `sortHomeItems orders All feed strictly by most recent activity across agents groups and projects`() {
        val items = listOf(
            HomeListItem(
                key = "agent:older",
                kind = HomeItemKind.AGENT,
                targetId = "older",
                title = "Older Agent",
                preview = "Yesterday",
                timestampLabel = "Yesterday",
                lastActivityEpochMillis = 1_700_000_000_000L,
            ),
            HomeListItem(
                key = "agent:recent",
                kind = HomeItemKind.AGENT,
                targetId = "recent",
                title = "Chief of Staff",
                preview = "22:10",
                timestampLabel = "22:10",
                lastActivityEpochMillis = 1_700_005_000_000L,
            ),
            HomeListItem(
                key = "group:winpos",
                kind = HomeItemKind.GROUP,
                targetId = "winpos",
                title = "Winpos",
                preview = "22:18",
                timestampLabel = "22:18",
                lastActivityEpochMillis = 1_700_009_000_000L,
            ),
            HomeListItem(
                key = "project:doomie",
                kind = HomeItemKind.PROJECT,
                targetId = "doomie",
                title = "doomie",
                preview = "22:15",
                timestampLabel = "22:15",
                lastActivityEpochMillis = 1_700_007_000_000L,
            ),
            HomeListItem(
                key = "agent:pinned",
                kind = HomeItemKind.AGENT,
                targetId = "pinned",
                title = "Pinned",
                preview = "Older pinned",
                timestampLabel = "Dec 4",
                isPinned = true,
                lastActivityEpochMillis = 1_699_000_000_000L,
            ),
        )

        val sorted = sortHomeItems(items, HomeFilter.ALL, "")
        assertEquals(
            listOf("agent:pinned", "group:winpos", "project:doomie", "agent:recent", "agent:older"),
            sorted.map { it.key },
        )
    }

    @Test
    fun `new clarify sensitive prompt group project attachment auth and capability models serialize cleanly`() {
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

        val clarify = ClarifyRequest(
            requestId = "clr-1",
            rpcId = "srq-10",
            sessionId = "sess-1",
            questions = listOf(
                ClarifyQuestion(
                    id = "q-1",
                    prompt = "Which target environment?",
                    kind = ClarifyQuestionKind.SINGLE_CHOICE,
                    options = listOf(ClarifyOption("staging", "Staging", "Pre-prod cluster")),
                    lockedAnswer = "staging",
                ),
            ),
        )
        assertEquals(clarify, json.decodeFromString<ClarifyRequest>(json.encodeToString(clarify)))

        val sensitive = SensitivePromptRequest(
            requestId = "sec-1",
            rpcId = "srq-11",
            sessionId = "sess-1",
            kind = SensitivePromptKind.SECRET,
            title = "API Key Needed",
            prompt = "Enter deployment token",
            fieldLabel = "Token",
        )
        assertEquals(sensitive, json.decodeFromString<SensitivePromptRequest>(json.encodeToString(sensitive)))

        val attachment = ChatAttachment(
            id = "att-1",
            name = "diagram.png",
            mimeType = "image/png",
            sizeBytes = 4096L,
            isImage = true,
            stagedServerPath = "/tmp/diagram.png",
        )
        val groupEvent = GroupRoomEvent(
            seq = 7L,
            eventId = "ev-7",
            kind = "message",
            actor = "coder",
            text = "@planner Check tests",
            createdAt = "2026-12-12T04:00:00Z",
            mentions = listOf("planner"),
        )
        val watermark = SyncWatermark(sessionId = "sess-1", lastSeq = 42L, replayEpoch = "ep-1")
        val auth = AuthSession(
            serverUrl = "https://hermes.example:9120",
            mode = AuthMode.OAUTH_PKCE,
            accessToken = "acc-1",
            refreshToken = "ref-1",
            providerName = "nous",
            expiresAtEpochSec = 1790000000L,
        )
        val capConfig = PhoneCapabilityConfig(
            enabledCapabilities = setOf(PhoneCapabilityKind.ALARMS, PhoneCapabilityKind.CALENDAR_QUERY),
            deviceId = "dev-1",
            pairedInstallId = "inst-1",
        )
        val projectSummary = ProjectSessionSummary(
            id = "ps-1",
            title = "Refactor parser",
            preview = "All tests green",
            agentProfileId = "coder",
            lastActiveLabel = "5m",
            branch = "main",
            unreadCount = 2,
            isPinned = true,
        )

        assertEquals(attachment, json.decodeFromString<ChatAttachment>(json.encodeToString(attachment)))
        assertEquals(groupEvent, json.decodeFromString<GroupRoomEvent>(json.encodeToString(groupEvent)))
        assertEquals(watermark, json.decodeFromString<SyncWatermark>(json.encodeToString(watermark)))
        assertEquals(auth, json.decodeFromString<AuthSession>(json.encodeToString(auth)))
        assertEquals(capConfig, json.decodeFromString<PhoneCapabilityConfig>(json.encodeToString(capConfig)))
        assertEquals(projectSummary, json.decodeFromString<ProjectSessionSummary>(json.encodeToString(projectSummary)))
    }

    @Test
    fun `group turn controls outbox status rich media usage and connection models work cleanly`() {
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

        val retryAction = GroupPendingRetryAction(
            memberId = "coder",
            taskId = "task-42",
        )
        assertEquals("retry", retryAction.kind)
        assertEquals(1L, retryAction.executionGeneration)
        assertEquals(retryAction, json.decodeFromString<GroupPendingRetryAction>(json.encodeToString(retryAction)))

        val prepareStallAction = GroupPendingRetryAction(
            kind = "prepare_stall",
            memberId = "reviewer",
            taskId = "prepare:room-1",
            executionGeneration = 3L,
        )
        assertEquals(3L, prepareStallAction.executionGeneration)

        val boundedEvent = GroupRoomEvent(
            seq = 12L,
            eventId = "ev-12",
            kind = "room.activity",
            actor = "gateway",
            text = "Bounded at round limit",
            createdAt = "2026-12-13T08:00:00Z",
            discussionEventId = "ev-9",
            activityStatus = "bounded",
            reasonCode = "bounded",
        )
        assertEquals(boundedEvent, json.decodeFromString<GroupRoomEvent>(json.encodeToString(boundedEvent)))

        val room = GroupRoom(
            id = "room-1",
            name = "Core Squad",
            memberIds = listOf("coder", "reviewer"),
            pausedDiscussionEventId = "ev-9",
            pendingGroupRetries = listOf(retryAction, prepareStallAction),
            groupLastError = "Tool timed out",
        )
        assertEquals(room, json.decodeFromString<GroupRoom>(json.encodeToString(room)))

        val session = ChatSession(
            id = "group:room-1",
            kind = HomeItemKind.GROUP,
            targetId = "room-1",
            title = "Core Squad",
            pausedDiscussionEventId = "ev-9",
            pendingGroupRetries = listOf(retryAction),
            groupLastError = "Tool timed out",
        )
        assertEquals(session, json.decodeFromString<ChatSession>(json.encodeToString(session)))

        val usage = MessageUsage(
            inputTokens = 1200,
            outputTokens = 340,
            costUsd = 0.0125,
            durationSeconds = 4.2,
        )
        assertEquals(usage, json.decodeFromString<MessageUsage>(json.encodeToString(usage)))
        assertEquals(MessageUsage(), MessageUsage(0, 0, null, null))

        val toolStep = ToolStep(
            id = "tool-1",
            name = "patch_file",
            preview = "Models.kt",
            summary = "Applied diff",
            inlineDiff = "@@ -1,2 +1,3 @@\n+val x = 1",
            imagePath = "/tmp/preview.png",
        )
        assertEquals(toolStep, json.decodeFromString<ToolStep>(json.encodeToString(toolStep)))

        val outboxAttachment = ChatAttachment(
            id = "att-outbox",
            name = "photo.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 2048L,
            isImage = true,
            previewUri = "content://media/1",
            localFilePath = "/data/user/0/dev.hermes.android/files/outbox_attachments/att-outbox",
        )
        assertEquals(outboxAttachment, json.decodeFromString<ChatAttachment>(json.encodeToString(outboxAttachment)))

        val outboxMessage = ChatMessage(
            id = "msg-1",
            author = MessageAuthor.USER,
            text = "Ship it",
            thinkingText = "Plan first",
            toolSteps = listOf(toolStep),
            attachments = listOf(outboxAttachment),
            outboxStatus = OutboxStatus.FAILED,
            outboxError = "Network unreachable",
            usage = usage,
        )
        assertEquals(
            setOf(OutboxStatus.PENDING, OutboxStatus.FAILED, OutboxStatus.SENT),
            OutboxStatus.entries.toSet(),
        )
        assertEquals(outboxMessage, json.decodeFromString<ChatMessage>(json.encodeToString(outboxMessage)))

        val feedback = ConnectionTestFeedback(message = "Could not reach server", isError = true)
        assertEquals(feedback, json.decodeFromString<ConnectionTestFeedback>(json.encodeToString(feedback)))

        val serverEntry = SavedServerEntry(
            serverUrl = "https://hermes.tailnet.ts.net:9120",
            displayLabel = "Home Node",
            lastConnectedAtMillis = 1790000000000L,
        )
        assertEquals(serverEntry, json.decodeFromString<SavedServerEntry>(json.encodeToString(serverEntry)))
    }

    @Test
    fun `kanban stage supports review and triage wire values and visible stages`() {
        assertEquals(KanbanStage.REVIEW, KanbanStage.fromWire("review"))
        assertEquals(KanbanStage.REVIEW, KanbanStage.fromWire("in-review"))
        assertEquals(KanbanStage.TRIAGE, KanbanStage.fromWire("triage"))
        assertEquals(KanbanStage.TRIAGE, KanbanStage.fromWire("inbox"))

        val visibleWithoutOptional = KanbanStage.visibleStagesFor(
            listOf(KanbanTask(id = "t-1", title = "Build", stage = KanbanStage.TODO)),
        )
        assertEquals(KanbanStage.coreOrder, visibleWithoutOptional)

        val visibleWithReviewAndTriage = KanbanStage.visibleStagesFor(
            listOf(
                KanbanTask(id = "t-1", title = "Inspect", stage = KanbanStage.REVIEW),
                KanbanTask(id = "t-2", title = "Sort", stage = KanbanStage.TRIAGE),
            ),
        )
        assertTrue(KanbanStage.REVIEW in visibleWithReviewAndTriage)
        assertTrue(KanbanStage.TRIAGE in visibleWithReviewAndTriage)
    }

    @Test
    fun `PreviewTextFormatter strips markdown syntax, directives, and links cleanly`() {
        val raw = """
            ### Daily **Brief** & *Highlights*
            Check [the report](https://example.com/report) and `build.gradle.kts` — ~~old~~ new!
            ```kotlin
            println("code block")
            ```
            MEDIA:/tmp/chart.png
            :::preview
            {"kind":"image"}
            :::
        """.trimIndent()

        val clean = PreviewTextFormatter.stripMarkdown(raw)
        assertFalse("Should not contain bold markers: $clean", clean.contains("**"))
        assertFalse("Should not contain heading hashes: $clean", clean.contains("###"))
        assertFalse("Should not contain backticks: $clean", clean.contains("`"))
        assertFalse("Should not contain strikethrough: $clean", clean.contains("~~"))
        assertFalse("Should not contain raw URL: $clean", clean.contains("https://example.com"))
        assertFalse("Should not contain MEDIA directive: $clean", clean.contains("MEDIA:"))
        assertFalse("Should not contain preview directive: $clean", clean.contains(":::preview"))
        assertTrue("Should keep human-readable words: $clean", clean.contains("Daily Brief & Highlights"))
        assertTrue("Should keep link label: $clean", clean.contains("the report"))
        assertTrue("Should keep inline code text: $clean", clean.contains("build.gradle.kts"))
    }

    @Test
    fun `AgentProfile defaults to Obsidian visor and preserves custom visorHex`() {
        val defaultAgent = AgentProfile(id = "doomie", displayName = "Doomie")
        assertEquals(DEFAULT_BUDDY_VISOR_HEX, defaultAgent.visorHex)

        val custom = defaultAgent.copy(visorHex = 0xFFF4F1EAL)
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        assertEquals(custom, json.decodeFromString<AgentProfile>(json.encodeToString(custom)))
    }
}
