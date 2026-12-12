package dev.hermes.android.core.database

import dev.hermes.android.core.database.HermesCacheMappers.toDomain
import dev.hermes.android.core.database.HermesCacheMappers.toEntity
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.ApprovalChoice
import dev.hermes.android.core.model.ApprovalRequest
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.ChatAttachment
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.GroupMemberStatus
import dev.hermes.android.core.model.GroupRoom
import dev.hermes.android.core.model.HermesProject
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.RiskLevel
import dev.hermes.android.core.model.SyncWatermark
import dev.hermes.android.core.model.ToolStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HermesDatabaseMapperTest {

    @Test
    fun `round-trips agents groups projects watermarks and pinned entries losslessly`() {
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
            hasAvatar = true,
            buddyShape = dev.hermes.android.core.model.BuddyShape.DIAMOND,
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
            latestSeq = 42L,
            authorityEpoch = "ep-group-1",
            driverStatus = "idle",
            memberStatuses = listOf(
                GroupMemberStatus("hermes", "Hermes", 0xFF46DCA8, BuddyMood.IDLE),
                GroupMemberStatus("compass", "Compass", 0xFF60A5FA, BuddyMood.THINKING),
            ),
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
            path = "/home/user/hermes-android",
            isAuto = true,
            isNoProject = false,
            totalTokens = 12_500L,
            totalCostUsd = 0.42,
        )
        assertEquals(project, project.toEntity(0).toDomain())

        val parsedPin = HermesCacheMappers.parsePinKey("project:hermes-android")
        assertEquals(HomeItemKind.PROJECT, parsedPin.kind)
        assertEquals("hermes-android", parsedPin.targetId)
        assertEquals(parsedPin, parsedPin.toEntity(100L).toDomain())

        val watermark = SyncWatermark(sessionId = "sess-1", lastSeq = 99L, replayEpoch = "ep-1")
        assertEquals(watermark, watermark.toEntity(500L).toDomain())
    }

    @Test
    fun `round-trips chat session with attachments steer seq and high-risk approval`() {
        val approval = ApprovalRequest(
            requestId = "req-rm",
            rpcId = "srq-123",
            sessionId = "sess-chispa",
            toolName = "terminal",
            command = "rm -rf ./cache",
            description = "Clear cache",
            risk = RiskLevel.HIGH,
            choices = listOf(ApprovalChoice.ONCE, ApprovalChoice.SESSION, ApprovalChoice.ALWAYS, ApprovalChoice.DENY),
            memberId = "chispa",
            riskReason = "Recursive file deletion",
        )
        val attachment = ChatAttachment(
            id = "att-1",
            name = "logs.txt",
            mimeType = "text/plain",
            sizeBytes = 1024L,
            isImage = false,
            stagedServerPath = "/tmp/logs.txt",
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
            attachments = listOf(attachment),
            isSteer = true,
            senderId = "chispa",
            seq = 15L,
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
            lastSeq = 15L,
            groupMembers = listOf(GroupMemberStatus("chispa", "Chispa", 0xFF60A5FA, BuddyMood.WAITING_APPROVAL)),
        )

        val sessionEntity = session.toEntity("agent:chispa")
        val msgEntities = session.messages.mapIndexed { idx, m -> m.toEntity("agent:chispa", idx) }
        val restored = sessionEntity.toDomain(msgEntities)

        assertEquals("sess-chispa", restored.id)
        assertEquals(15L, restored.lastSeq)
        assertEquals(1, restored.groupMembers.size)
        assertEquals(BuddyMood.WAITING_APPROVAL, restored.activeMood)
        assertEquals(1, restored.messages.size)
        val restoredMsg = restored.messages.first()
        assertEquals(1, restoredMsg.toolSteps.size)
        assertEquals("du", restoredMsg.toolSteps.first().name)
        assertEquals(listOf(attachment), restoredMsg.attachments)
        assertTrue(restoredMsg.isSteer)
        assertEquals("chispa", restoredMsg.senderId)
        assertEquals(15L, restoredMsg.seq)
        assertNotNull(restored.pendingApproval)
        assertEquals(RiskLevel.HIGH, restored.pendingApproval?.risk)
        assertTrue(restored.pendingApproval!!.effectiveSecondaryChoices().isEmpty())
        assertFalse(restored.pendingApproval!!.effectiveSecondaryChoices().contains(ApprovalChoice.SESSION))
        assertFalse(restored.pendingApproval!!.effectiveSecondaryChoices().contains(ApprovalChoice.ALWAYS))
    }
}
