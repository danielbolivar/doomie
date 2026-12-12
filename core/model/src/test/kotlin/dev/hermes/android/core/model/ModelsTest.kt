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
}
