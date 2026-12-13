package dev.hermes.android.core.database

import androidx.sqlite.db.SupportSQLiteDatabase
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
import dev.hermes.android.core.model.GroupPendingRetryAction
import dev.hermes.android.core.model.GroupRoom
import dev.hermes.android.core.model.HermesProject
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.MessageUsage
import dev.hermes.android.core.model.OutboxStatus
import dev.hermes.android.core.model.RiskLevel
import dev.hermes.android.core.model.SyncWatermark
import dev.hermes.android.core.model.ToolStep
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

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

    @Test
    fun `round-trips outbox message entities across PENDING FAILED and SENT states with voice and attachments`() {
        val attachments = listOf(
            ChatAttachment(
                id = "att-img-1",
                name = "diagram.png",
                mimeType = "image/png",
                sizeBytes = 4096L,
                isImage = true,
                previewUri = "file:///cache/diagram.png",
                stagedServerPath = null,
                localFilePath = "/data/user/0/dev.hermes.android/files/outbox_attachments/att-img-1",
            ),
            ChatAttachment(
                id = "att-doc-2",
                name = "spec.pdf",
                mimeType = "application/pdf",
                sizeBytes = 8192L,
                isImage = false,
                stagedServerPath = "/tmp/uploads/spec.pdf",
                localFilePath = "/data/user/0/dev.hermes.android/files/outbox_attachments/att-doc-2",
            ),
        )

        val pending = OutboxMessage(
            messageId = "msg-out-1",
            sessionKey = "agent:chispa",
            text = "Check this diagram",
            mentions = listOf("chispa", "all"),
            voiceTurn = true,
            localAudioPath = "/data/user/0/dev.hermes.android/files/voice/note_1.wav",
            attachments = attachments,
            status = OutboxStatus.PENDING,
            errorMessage = null,
            createdAtMillis = 1_734_000_000_000L,
            attemptCount = 0,
        )
        val failed = pending.copy(
            messageId = "msg-out-2",
            status = OutboxStatus.FAILED,
            errorMessage = "Socket timeout",
            attemptCount = 3,
        )
        val sent = pending.copy(
            messageId = "msg-out-3",
            voiceTurn = false,
            localAudioPath = null,
            attachments = emptyList(),
            status = OutboxStatus.SENT,
            errorMessage = null,
            attemptCount = 1,
        )

        assertEquals(pending, pending.toEntity().toDomain())
        assertEquals(failed, failed.toEntity().toDomain())
        assertEquals(sent, sent.toEntity().toDomain())

        val restoredPending = pending.toEntity().toDomain()
        assertEquals("/data/user/0/dev.hermes.android/files/voice/note_1.wav", restoredPending.localAudioPath)
        assertEquals(
            "/data/user/0/dev.hermes.android/files/outbox_attachments/att-img-1",
            restoredPending.attachments[0].localFilePath,
        )
        assertEquals(
            "/data/user/0/dev.hermes.android/files/outbox_attachments/att-doc-2",
            restoredPending.attachments[1].localFilePath,
        )
    }

    @Test
    fun `round-trips MessageUsage ToolStep inlineDiff and imagePath and GroupRoom retry metadata`() {
        val usage = MessageUsage(
            inputTokens = 1420,
            outputTokens = 380,
            costUsd = 0.0315,
            durationSeconds = 4.2,
        )
        val toolStep = ToolStep(
            id = "step-edit-1",
            name = "patch",
            preview = "patch app/Main.kt",
            summary = "Updated 4 lines",
            isRunning = false,
            durationSeconds = 0.35,
            riskFlagged = false,
            inlineDiff = "@@ -10,2 +10,2 @@\n-val x = 1\n+val x = 2",
            imagePath = "/tmp/render-preview.png",
        )
        val attachment = ChatAttachment(
            id = "att-local-1",
            name = "capture.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 2048L,
            isImage = true,
            localFilePath = "/data/user/0/dev.hermes.android/files/outbox_attachments/att-local-1",
        )
        val msg = ChatMessage(
            id = "msg-rich-1",
            author = MessageAuthor.AGENT,
            senderName = "Chispa",
            text = "Applied patch and rendered preview.",
            timestampLabel = "10:15",
            toolSteps = listOf(toolStep),
            attachments = listOf(attachment),
            isPendingSend = false,
            outboxStatus = OutboxStatus.FAILED,
            outboxError = "Offline",
            usage = usage,
        )

        val msgEntity = msg.toEntity("agent:chispa", 0)
        assertNotNull(msgEntity.usageJson)
        val restoredMsg = msgEntity.toDomain()
        assertEquals(usage, restoredMsg.usage)
        assertEquals(toolStep, restoredMsg.toolSteps.single())
        assertEquals(attachment.localFilePath, restoredMsg.attachments.single().localFilePath)
        assertEquals(OutboxStatus.FAILED, restoredMsg.outboxStatus)
        assertEquals("Offline", restoredMsg.outboxError)
        assertFalse(restoredMsg.isPendingSend)

        val pendingMsg = msg.copy(outboxStatus = OutboxStatus.PENDING, outboxError = null, isPendingSend = true)
        val restoredPendingMsg = pendingMsg.toEntity("agent:chispa", 1).toDomain()
        assertTrue(restoredPendingMsg.isPendingSend)
        assertEquals(OutboxStatus.PENDING, restoredPendingMsg.outboxStatus)

        val retries = listOf(
            GroupPendingRetryAction(
                kind = "prepare_stall",
                memberId = "compass",
                taskId = "prepare:squad-1",
                executionGeneration = 1L,
            ),
        )
        val group = GroupRoom(
            id = "squad-1",
            name = "Squad",
            memberIds = listOf("chispa", "compass"),
            pausedDiscussionEventId = "evt-bounded-42",
            pendingGroupRetries = retries,
            groupLastError = "Member timed out",
        )
        val restoredGroup = group.toEntity(0).toDomain()
        assertEquals("evt-bounded-42", restoredGroup.pausedDiscussionEventId)
        assertEquals(retries, restoredGroup.pendingGroupRetries)
        assertEquals("Member timed out", restoredGroup.groupLastError)

        val groupSession = ChatSession(
            id = "squad-1",
            kind = HomeItemKind.GROUP,
            targetId = "squad-1",
            title = "Squad",
            groupId = "squad-1",
            pausedDiscussionEventId = "evt-bounded-42",
            pendingGroupRetries = retries,
            groupLastError = "Member timed out",
        )
        val restoredSession = groupSession.toEntity("group:squad-1").toDomain(emptyList())
        assertEquals("evt-bounded-42", restoredSession.pausedDiscussionEventId)
        assertEquals(retries, restoredSession.pendingGroupRetries)
        assertEquals("Member timed out", restoredSession.groupLastError)
    }

    @Test
    fun `MIGRATION_6_7 creates outbox table index and adds v7 columns`() {
        assertEquals(6, HermesDatabase.MIGRATION_6_7.startVersion)
        assertEquals(7, HermesDatabase.MIGRATION_6_7.endVersion)

        val executedSql = mutableListOf<String>()
        val dbProxy = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java),
        ) { _, method, args ->
            if (method.name == "execSQL" && args != null && args.isNotEmpty()) {
                executedSql += args[0] as String
            }
            null
        } as SupportSQLiteDatabase

        HermesDatabase.MIGRATION_6_7.migrate(dbProxy)

        val joined = executedSql.joinToString("\n")
        assertTrue(joined.contains("CREATE TABLE IF NOT EXISTS `outbox`"))
        assertTrue(joined.contains("`messageId` TEXT NOT NULL"))
        assertTrue(joined.contains("`sessionKey` TEXT NOT NULL"))
        assertTrue(joined.contains("`localAudioPath` TEXT"))
        assertTrue(joined.contains("`attachmentsJson` TEXT NOT NULL"))
        assertTrue(joined.contains("`statusName` TEXT NOT NULL"))
        assertTrue(joined.contains("`attemptCount` INTEGER NOT NULL"))
        assertTrue(joined.contains("CREATE INDEX IF NOT EXISTS `index_outbox_sessionKey` ON `outbox` (`sessionKey`)"))
        assertTrue(joined.contains("ALTER TABLE `cached_messages` ADD COLUMN `usageJson` TEXT DEFAULT NULL"))
        assertTrue(joined.contains("ALTER TABLE `cached_messages` ADD COLUMN `outboxStatusName` TEXT DEFAULT NULL"))
        assertTrue(joined.contains("ALTER TABLE `cached_messages` ADD COLUMN `outboxError` TEXT DEFAULT NULL"))
        assertTrue(joined.contains("ALTER TABLE `cached_groups` ADD COLUMN `pausedDiscussionEventId` TEXT DEFAULT NULL"))
        assertTrue(joined.contains("ALTER TABLE `cached_groups` ADD COLUMN `pendingGroupRetriesJson` TEXT NOT NULL DEFAULT '[]'"))
        assertTrue(joined.contains("ALTER TABLE `cached_groups` ADD COLUMN `groupLastError` TEXT DEFAULT NULL"))
        assertTrue(joined.contains("ALTER TABLE `cached_sessions` ADD COLUMN `pausedDiscussionEventId` TEXT DEFAULT NULL"))
        assertTrue(joined.contains("ALTER TABLE `cached_sessions` ADD COLUMN `pendingGroupRetriesJson` TEXT NOT NULL DEFAULT '[]'"))
        assertTrue(joined.contains("ALTER TABLE `cached_sessions` ADD COLUMN `groupLastError` TEXT DEFAULT NULL"))
    }

    @Test
    fun `searchMessages filters trivial queries escapes LIKE wildcards and maps search hits`() = runBlocking {
        val capturedCalls = mutableListOf<Pair<String, Int>>()
        val storedRows = listOf(
            ChatMessage(
                id = "m-oldest",
                author = MessageAuthor.AGENT,
                senderName = "Chispa",
                text = "100% done with migration",
                timestampLabel = "09:00",
                seq = 10L,
            ).toEntity("agent:chispa", 0),
            ChatMessage(
                id = "m-newest",
                author = MessageAuthor.USER,
                senderName = "You",
                text = "Check 100% coverage",
                timestampLabel = "09:05",
                seq = 25L,
            ).toEntity("group:dev", 1),
        )

        val fakeSessionDao = object : SessionDao {
            override suspend fun getAllSessions(): List<CachedSessionEntity> = emptyList()
            override suspend fun upsertSession(session: CachedSessionEntity) = Unit
            override suspend fun getAllMessages(): List<CachedMessageEntity> = emptyList()
            override suspend fun deleteMessagesForSession(sessionKey: String) = Unit
            override suspend fun insertMessages(messages: List<CachedMessageEntity>) = Unit
            override suspend fun updateMessageOutboxStatus(messageId: String, statusName: String?, errorMessage: String?) = Unit
            override suspend fun clearAllMessages() = Unit
            override suspend fun clearAllSessions() = Unit

            override suspend fun searchMessagesByEscapedLike(
                escapedQuery: String,
                limit: Int,
            ): List<CachedMessageEntity> {
                capturedCalls += escapedQuery to limit
                val unescaped = escapedQuery
                    .replace("\\%", "%")
                    .replace("\\_", "_")
                    .replace("\\\\", "\\")
                return storedRows
                    .filter {
                        it.text.contains(unescaped, ignoreCase = true) ||
                            it.senderName.contains(unescaped, ignoreCase = true)
                    }
                    .sortedByDescending { it.seq }
                    .take(limit)
            }
        }

        // Empty and trivial queries must return empty without invoking SQL search
        assertTrue(fakeSessionDao.searchMessages("").isEmpty())
        assertTrue(fakeSessionDao.searchMessages("   ").isEmpty())
        assertTrue(fakeSessionDao.searchMessages("a").isEmpty())
        assertTrue(fakeSessionDao.searchMessages("migration", limit = 0).isEmpty())
        assertTrue(capturedCalls.isEmpty())

        // Wildcard characters must be escaped and matched case-insensitively in seq DESC order
        val results = fakeSessionDao.searchMessages("  100%  ", limit = 25)
        assertEquals(listOf("100\\%" to 25), capturedCalls)
        assertEquals(listOf("m-newest", "m-oldest"), results.map { it.id })
        assertNull(results.first().usageJson)
    }
}
