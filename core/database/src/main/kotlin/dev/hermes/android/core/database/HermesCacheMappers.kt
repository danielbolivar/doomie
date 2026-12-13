package dev.hermes.android.core.database

import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.ApprovalRequest
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.ChatAttachment
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.GroupMemberStatus
import dev.hermes.android.core.model.GroupPendingRetryAction
import dev.hermes.android.core.model.GroupRoom
import dev.hermes.android.core.model.HermesProject
import dev.hermes.android.core.model.HermesRoutine
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.KanbanStage
import dev.hermes.android.core.model.KanbanTask
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.MessageUsage
import dev.hermes.android.core.model.OutboxStatus
import dev.hermes.android.core.model.PinnedEntry
import dev.hermes.android.core.model.RoutineRunRecord
import dev.hermes.android.core.model.RoutineStatus
import dev.hermes.android.core.model.SyncWatermark
import dev.hermes.android.core.model.ToolStep
import dev.hermes.android.core.model.VoiceNoteData
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object HermesCacheMappers {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun AgentProfile.toEntity(sortOrder: Int): CachedAgentEntity =
        CachedAgentEntity(
            id = id,
            displayName = displayName,
            description = description,
            model = model,
            provider = provider,
            skillCount = skillCount,
            accentHex = accentHex,
            moodName = mood.name,
            lastSessionId = lastSessionId,
            lastPreview = lastPreview,
            lastUpdatedLabel = lastUpdatedLabel,
            unreadCount = unreadCount,
            hasPendingApproval = hasPendingApproval,
            sortOrder = sortOrder,
            hasAvatar = hasAvatar,
            buddyShapeName = buddyShape.name,
            canonicalSessionId = canonicalSessionId,
        )

    fun CachedAgentEntity.toDomain(): AgentProfile =
        AgentProfile(
            id = id,
            displayName = displayName,
            description = description,
            model = model,
            provider = provider,
            skillCount = skillCount,
            accentHex = accentHex,
            mood = runCatching { BuddyMood.valueOf(moodName) }.getOrDefault(BuddyMood.IDLE),
            lastSessionId = lastSessionId,
            lastPreview = lastPreview,
            lastUpdatedLabel = lastUpdatedLabel,
            unreadCount = unreadCount,
            hasPendingApproval = hasPendingApproval,
            hasAvatar = hasAvatar,
            buddyShape = BuddyShape.fromWire(buddyShapeName) ?: BuddyShape.defaultFor(id),
            canonicalSessionId = canonicalSessionId,
        )

    fun GroupRoom.toEntity(sortOrder: Int): CachedGroupEntity =
        CachedGroupEntity(
            id = id,
            name = name,
            memberIdsJson = json.encodeToString(memberIds),
            memberNamesJson = json.encodeToString(memberNames),
            lastPreview = lastPreview,
            lastUpdatedLabel = lastUpdatedLabel,
            unreadCount = unreadCount,
            isActive = isActive,
            sortOrder = sortOrder,
            latestSeq = latestSeq,
            authorityEpoch = authorityEpoch,
            driverStatus = driverStatus,
            memberStatusesJson = json.encodeToString(memberStatuses),
            pausedDiscussionEventId = pausedDiscussionEventId,
            pendingGroupRetriesJson = json.encodeToString(pendingGroupRetries),
            groupLastError = groupLastError,
        )

    fun CachedGroupEntity.toDomain(): GroupRoom =
        GroupRoom(
            id = id,
            name = name,
            memberIds = runCatching { json.decodeFromString<List<String>>(memberIdsJson) }.getOrDefault(emptyList()),
            memberNames = runCatching { json.decodeFromString<List<String>>(memberNamesJson) }.getOrDefault(emptyList()),
            lastPreview = lastPreview,
            lastUpdatedLabel = lastUpdatedLabel,
            unreadCount = unreadCount,
            isActive = isActive,
            latestSeq = latestSeq,
            authorityEpoch = authorityEpoch,
            driverStatus = driverStatus,
            memberStatuses = runCatching {
                json.decodeFromString<List<GroupMemberStatus>>(memberStatusesJson)
            }.getOrDefault(emptyList()),
            pausedDiscussionEventId = pausedDiscussionEventId,
            pendingGroupRetries = runCatching {
                json.decodeFromString<List<GroupPendingRetryAction>>(pendingGroupRetriesJson)
            }.getOrDefault(emptyList()),
            groupLastError = groupLastError,
        )

    fun HermesProject.toEntity(sortOrder: Int): CachedProjectEntity =
        CachedProjectEntity(
            id = id,
            label = label,
            agentProfileId = agentProfileId,
            branch = branch,
            sessionCount = sessionCount,
            lastSessionId = lastSessionId,
            lastPreview = lastPreview,
            lastUpdatedLabel = lastUpdatedLabel,
            accentHex = accentHex,
            unreadCount = unreadCount,
            sortOrder = sortOrder,
            path = path,
            isAuto = isAuto,
            isNoProject = isNoProject,
            totalTokens = totalTokens,
            totalCostUsd = totalCostUsd,
            boardSlug = boardSlug,
        )

    fun CachedProjectEntity.toDomain(): HermesProject =
        HermesProject(
            id = id,
            label = label,
            agentProfileId = agentProfileId,
            branch = branch,
            sessionCount = sessionCount,
            lastSessionId = lastSessionId,
            lastPreview = lastPreview,
            lastUpdatedLabel = lastUpdatedLabel,
            accentHex = accentHex,
            unreadCount = unreadCount,
            path = path,
            isAuto = isAuto,
            isNoProject = isNoProject,
            totalTokens = totalTokens,
            totalCostUsd = totalCostUsd,
            boardSlug = boardSlug,
        )

    fun ChatSession.toEntity(sessionKey: String): CachedSessionEntity =
        CachedSessionEntity(
            sessionKey = sessionKey,
            sessionId = id,
            kindName = kind.name,
            targetId = targetId,
            title = title,
            subtitle = subtitle,
            agentProfileId = agentProfileId,
            projectId = projectId,
            groupId = groupId,
            activeMoodName = activeMood.name,
            pendingApprovalJson = pendingApproval?.let { json.encodeToString(it) },
            lastSeq = lastSeq,
            groupMembersJson = json.encodeToString(groupMembers),
            pausedDiscussionEventId = pausedDiscussionEventId,
            pendingGroupRetriesJson = json.encodeToString(pendingGroupRetries),
            groupLastError = groupLastError,
        )

    fun ChatMessage.toEntity(sessionKey: String, sequenceOrder: Int): CachedMessageEntity =
        CachedMessageEntity(
            id = id,
            sessionKey = sessionKey,
            authorName = author.name,
            senderName = senderName,
            senderAccentHex = senderAccentHex,
            text = text,
            timestampLabel = timestampLabel,
            thinkingText = thinkingText,
            toolStepsJson = json.encodeToString(toolSteps),
            resolvedApprovalSummary = resolvedApprovalSummary,
            sequenceOrder = sequenceOrder,
            attachmentsJson = json.encodeToString(attachments),
            isSteer = isSteer,
            senderId = senderId,
            seq = seq,
            voiceNoteJson = voiceNote?.let { json.encodeToString(it) },
            outboxStatusName = outboxStatus?.name ?: if (isPendingSend) OutboxStatus.PENDING.name else null,
            outboxError = outboxError,
            usageJson = usage?.let { json.encodeToString(it) },
        )

    fun CachedMessageEntity.toDomain(): ChatMessage {
        val resolvedOutboxStatus = outboxStatusName?.let { raw ->
            runCatching { OutboxStatus.valueOf(raw) }.getOrNull()
        }
        return ChatMessage(
            id = id,
            author = runCatching { MessageAuthor.valueOf(authorName) }.getOrDefault(MessageAuthor.AGENT),
            senderName = senderName,
            senderAccentHex = senderAccentHex,
            text = text,
            timestampLabel = timestampLabel,
            thinkingText = thinkingText,
            toolSteps = runCatching { json.decodeFromString<List<ToolStep>>(toolStepsJson) }.getOrDefault(emptyList()),
            resolvedApprovalSummary = resolvedApprovalSummary,
            isStreaming = false,
            attachments = runCatching {
                json.decodeFromString<List<ChatAttachment>>(attachmentsJson)
            }.getOrDefault(emptyList()),
            isSteer = isSteer,
            senderId = senderId,
            seq = seq,
            voiceNote = voiceNoteJson?.let { raw ->
                runCatching { json.decodeFromString<VoiceNoteData>(raw) }.getOrNull()
            },
            isPendingSend = resolvedOutboxStatus == OutboxStatus.PENDING,
            outboxStatus = resolvedOutboxStatus,
            outboxError = outboxError,
            usage = usageJson?.let { raw ->
                runCatching { json.decodeFromString<MessageUsage>(raw) }.getOrNull()
            },
        )
    }

    fun CachedSessionEntity.toDomain(messages: List<CachedMessageEntity>): ChatSession =
        ChatSession(
            id = sessionId,
            kind = runCatching { HomeItemKind.valueOf(kindName) }.getOrDefault(HomeItemKind.AGENT),
            targetId = targetId,
            title = title,
            subtitle = subtitle,
            agentProfileId = agentProfileId,
            projectId = projectId,
            groupId = groupId,
            messages = messages.sortedBy { it.sequenceOrder }.map { it.toDomain() },
            isStreaming = false,
            activeMood = runCatching { BuddyMood.valueOf(activeMoodName) }.getOrDefault(BuddyMood.IDLE),
            pendingApproval = pendingApprovalJson?.let { raw ->
                runCatching { json.decodeFromString<ApprovalRequest>(raw) }.getOrNull()
            },
            lastSeq = lastSeq,
            groupMembers = runCatching {
                json.decodeFromString<List<GroupMemberStatus>>(groupMembersJson)
            }.getOrDefault(emptyList()),
            pausedDiscussionEventId = pausedDiscussionEventId,
            pendingGroupRetries = runCatching {
                json.decodeFromString<List<GroupPendingRetryAction>>(pendingGroupRetriesJson)
            }.getOrDefault(emptyList()),
            groupLastError = groupLastError,
        )

    fun OutboxMessage.toEntity(): OutboxMessageEntity =
        OutboxMessageEntity(
            messageId = messageId,
            sessionKey = sessionKey,
            text = text,
            mentionsJson = json.encodeToString(mentions),
            voiceTurn = voiceTurn,
            localAudioPath = localAudioPath,
            attachmentsJson = json.encodeToString(attachments),
            statusName = status.name,
            errorMessage = errorMessage,
            createdAtMillis = createdAtMillis,
            attemptCount = attemptCount,
        )

    fun OutboxMessageEntity.toDomain(): OutboxMessage =
        OutboxMessage(
            messageId = messageId,
            sessionKey = sessionKey,
            text = text,
            mentions = runCatching { json.decodeFromString<List<String>>(mentionsJson) }.getOrDefault(emptyList()),
            voiceTurn = voiceTurn,
            localAudioPath = localAudioPath,
            attachments = runCatching {
                json.decodeFromString<List<ChatAttachment>>(attachmentsJson)
            }.getOrDefault(emptyList()),
            status = runCatching { OutboxStatus.valueOf(statusName) }.getOrDefault(OutboxStatus.PENDING),
            errorMessage = errorMessage,
            createdAtMillis = createdAtMillis,
            attemptCount = attemptCount,
        )

    fun PinnedEntry.toEntity(pinnedAtMillis: Long = System.currentTimeMillis()): PinnedEntryEntity =
        PinnedEntryEntity(
            key = key,
            kindName = kind.name,
            targetId = targetId,
            pinnedAtMillis = pinnedAtMillis,
        )

    fun PinnedEntryEntity.toDomain(): PinnedEntry =
        PinnedEntry(
            key = key,
            kind = runCatching { HomeItemKind.valueOf(kindName) }.getOrDefault(HomeItemKind.AGENT),
            targetId = targetId,
        )

    fun SyncWatermark.toEntity(updatedAtMillis: Long = System.currentTimeMillis()): SyncWatermarkEntity =
        SyncWatermarkEntity(
            sessionId = sessionId,
            lastSeq = lastSeq,
            replayEpoch = replayEpoch,
            updatedAtMillis = updatedAtMillis,
        )

    fun SyncWatermarkEntity.toDomain(): SyncWatermark =
        SyncWatermark(
            sessionId = sessionId,
            lastSeq = lastSeq,
            replayEpoch = replayEpoch,
        )

    fun parsePinKey(key: String): PinnedEntry {
        val prefix = key.substringBefore(":", "agent").uppercase()
        val targetId = key.substringAfter(":", key)
        val kind = runCatching { HomeItemKind.valueOf(prefix) }.getOrDefault(HomeItemKind.AGENT)
        return PinnedEntry(key = key, kind = kind, targetId = targetId)
    }

    fun HermesRoutine.toEntity(sortOrder: Int): CachedRoutineEntity =
        CachedRoutineEntity(
            id = id,
            name = name,
            schedule = schedule,
            scheduleDisplay = scheduleDisplay,
            prompt = prompt,
            agentProfileId = agentProfileId,
            deliver = deliver,
            isScriptOnly = isScriptOnly,
            enabled = enabled,
            statusName = status.name,
            nextRunLabel = nextRunLabel,
            lastRunLabel = lastRunLabel,
            lastSummary = lastSummary,
            lastSessionId = lastSessionId,
            projectId = projectId,
            recentRunsJson = json.encodeToString(recentRuns),
            sortOrder = sortOrder,
        )

    fun CachedRoutineEntity.toDomain(): HermesRoutine =
        HermesRoutine(
            id = id,
            name = name,
            schedule = schedule,
            scheduleDisplay = scheduleDisplay,
            prompt = prompt,
            agentProfileId = agentProfileId,
            deliver = deliver,
            isScriptOnly = isScriptOnly,
            enabled = enabled,
            status = runCatching { RoutineStatus.valueOf(statusName) }.getOrDefault(
                if (enabled) RoutineStatus.ACTIVE else RoutineStatus.PAUSED,
            ),
            nextRunLabel = nextRunLabel,
            lastRunLabel = lastRunLabel,
            lastSummary = lastSummary,
            lastSessionId = lastSessionId,
            projectId = projectId,
            recentRuns = runCatching {
                json.decodeFromString<List<RoutineRunRecord>>(recentRunsJson)
            }.getOrDefault(emptyList()),
        )

    fun KanbanTask.toEntity(projectId: String, sortOrder: Int): CachedKanbanTaskEntity =
        CachedKanbanTaskEntity(
            compositeKey = "$projectId::$id",
            taskId = id,
            projectId = projectId,
            boardSlug = boardSlug,
            title = title,
            description = description,
            stageName = stage.name,
            agentProfileId = agentProfileId,
            branch = branch,
            priority = priority,
            statusNote = statusNote,
            sessionId = sessionId,
            updatedAtLabel = updatedAtLabel,
            sortOrder = sortOrder,
        )

    fun CachedKanbanTaskEntity.toDomain(): KanbanTask =
        KanbanTask(
            id = taskId,
            boardSlug = boardSlug,
            title = title,
            description = description,
            stage = runCatching { KanbanStage.valueOf(stageName) }.getOrDefault(KanbanStage.TODO),
            agentProfileId = agentProfileId,
            branch = branch,
            priority = priority,
            statusNote = statusNote,
            sessionId = sessionId,
            updatedAtLabel = updatedAtLabel,
        )
}
