package dev.hermes.android.core.database

import dev.hermes.android.core.database.HermesCacheMappers.toDomain
import dev.hermes.android.core.database.HermesCacheMappers.toEntity
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.ApprovalChoice
import dev.hermes.android.core.model.ApprovalRequest
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.GroupRoom
import dev.hermes.android.core.model.HermesProject
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.RiskLevel
import dev.hermes.android.core.model.ToolStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HermesDatabaseMapperTest {

    @Test
    fun `round-trips agents groups projects and pinned entries losslessly`() {
        val agent = AgentProfile(
            id = "chispa",
            displayName = "Chispa",
            description = "Coding partner",
            model = "claude-opus-4",
            provider = "anthropic",
            skillCount = 19,
            accentHex = 0xFF60A5FA,
            mood = BuddyMood.WAITING_APPROVAL,
            lastSessionId = "sess-1",
            lastPreview = "Waiting for approval",
            lastUpdatedLabel = "2m",
            unreadCount = 1,
            hasPendingApproval = true,
        )
        assertEquals(agent, agent.toEntity(0).toDomain())

        val group = GroupRoom(
            id = "design-squad",
            name = "Design Squad",
            memberIds = listOf("hermes", "compass"),
            memberNames = listOf("Hermes", "Compass"),
            lastPreview = "All AA passed",
            lastUpdatedLabel = "14m",
            unreadCount = 2,
            isActive = true,
        )
        assertEquals(group, group.toEntity(0).toDomain())

        val project = HermesProject(
            id = "hermes-android",
            label = "hermes-android",
            agentProfileId = "chispa",
            branch = "main",
            sessionCount = 4,
            lastSessionId = "sess-proj",
            lastPreview = "Tests green",
            lastUpdatedLabel = "5m",
            accentHex = 0xFF46DCA8,
        )
        assertEquals(project, project.toEntity(0).toDomain())

        val parsedPin = HermesCacheMappers.parsePinKey("project:hermes-android")
        assertEquals(HomeItemKind.PROJECT, parsedPin.kind)
        assertEquals("hermes-android", parsedPin.targetId)
        assertEquals(parsedPin, parsedPin.toEntity(100L).toDomain())
    }

    @Test
    fun `round-trips chat session with tool steps and high-risk approval`() {
        val approval = ApprovalRequest(
            requestId = "req-rm",
            rpcId = "srq-123",
            sessionId = "sess-chispa",
            toolName = "terminal",
            command = "rm -rf ./cache",
            description = "Clear cache",
            risk = RiskLevel.HIGH,
            choices = listOf(ApprovalChoice.ONCE, ApprovalChoice.SESSION, ApprovalChoice.ALWAYS, ApprovalChoice.DENY),
        )
        val message = ChatMessage(
            id = "m-1",
            author = MessageAuthor.AGENT,
            senderName = "Chispa",
            senderAccentHex = 0xFF60A5FA,
            text = "Please approve",
            timestampLabel = "09:20",
            thinkingText = "Flagged as high risk",
            toolSteps = listOf(
                ToolStep(
                    id = "t-1",
                    name = "du",
                    preview = "du -sh ./cache",
                    summary = "400 MB",
                    durationSeconds = 0.5,
                ),
            ),
            resolvedApprovalSummary = null,
        )
        val session = ChatSession(
            id = "sess-chispa",
            kind = HomeItemKind.AGENT,
            targetId = "chispa",
            title = "Chispa",
            subtitle = "Waiting for approval",
            agentProfileId = "chispa",
            messages = listOf(message),
            activeMood = BuddyMood.WAITING_APPROVAL,
            pendingApproval = approval,
        )

        val sessionEntity = session.toEntity("agent:chispa")
        val msgEntities = session.messages.mapIndexed { idx, m -> m.toEntity("agent:chispa", idx) }
        val restored = sessionEntity.toDomain(msgEntities)

        assertEquals("sess-chispa", restored.id)
        assertEquals(BuddyMood.WAITING_APPROVAL, restored.activeMood)
        assertEquals(1, restored.messages.size)
        assertEquals(1, restored.messages.first().toolSteps.size)
        assertEquals("du", restored.messages.first().toolSteps.first().name)
        assertNotNull(restored.pendingApproval)
        assertEquals(RiskLevel.HIGH, restored.pendingApproval?.risk)
        assertTrue(!restored.pendingApproval!!.effectiveSecondaryChoices().contains(ApprovalChoice.ALWAYS))
    }
}
