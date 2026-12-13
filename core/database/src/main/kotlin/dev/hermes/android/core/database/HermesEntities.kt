package dev.hermes.android.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "cached_agents")
data class CachedAgentEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val description: String,
    val model: String,
    val provider: String,
    val skillCount: Int,
    val accentHex: Long,
    val moodName: String,
    val lastSessionId: String?,
    val lastPreview: String,
    val lastUpdatedLabel: String,
    val unreadCount: Int,
    val hasPendingApproval: Boolean,
    val sortOrder: Int,
    val hasAvatar: Boolean = false,
    val buddyShapeName: String = "",
    val canonicalSessionId: String? = null,
)

@Entity(tableName = "cached_groups")
data class CachedGroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val memberIdsJson: String,
    val memberNamesJson: String,
    val lastPreview: String,
    val lastUpdatedLabel: String,
    val unreadCount: Int,
    val isActive: Boolean,
    val sortOrder: Int,
    val latestSeq: Long = 0L,
    val authorityEpoch: String? = null,
    val driverStatus: String = "",
    val memberStatusesJson: String = "[]",
    val pausedDiscussionEventId: String? = null,
    val pendingGroupRetriesJson: String = "[]",
    val groupLastError: String? = null,
)

@Entity(tableName = "cached_projects")
data class CachedProjectEntity(
    @PrimaryKey val id: String,
    val label: String,
    val agentProfileId: String,
    val branch: String,
    val sessionCount: Int,
    val lastSessionId: String?,
    val lastPreview: String,
    val lastUpdatedLabel: String,
    val accentHex: Long,
    val unreadCount: Int,
    val sortOrder: Int,
    val path: String = "",
    val isAuto: Boolean = false,
    val isNoProject: Boolean = false,
    val totalTokens: Long = 0L,
    val totalCostUsd: Double = 0.0,
    val boardSlug: String? = null,
)

@Entity(tableName = "cached_sessions")
data class CachedSessionEntity(
    @PrimaryKey val sessionKey: String,
    val sessionId: String,
    val kindName: String,
    val targetId: String,
    val title: String,
    val subtitle: String,
    val agentProfileId: String,
    val projectId: String?,
    val groupId: String?,
    val activeMoodName: String,
    val pendingApprovalJson: String?,
    val lastSeq: Long = 0L,
    val groupMembersJson: String = "[]",
    val pausedDiscussionEventId: String? = null,
    val pendingGroupRetriesJson: String = "[]",
    val groupLastError: String? = null,
)

@Entity(
    tableName = "cached_messages",
    indices = [Index(value = ["sessionKey"])],
)
data class CachedMessageEntity(
    @PrimaryKey val id: String,
    val sessionKey: String,
    val authorName: String,
    val senderName: String,
    val senderAccentHex: Long,
    val text: String,
    val timestampLabel: String,
    val thinkingText: String?,
    val toolStepsJson: String,
    val resolvedApprovalSummary: String?,
    val sequenceOrder: Int,
    val attachmentsJson: String = "[]",
    val isSteer: Boolean = false,
    val senderId: String = "",
    val seq: Long = 0L,
    val voiceNoteJson: String? = null,
    val outboxStatusName: String? = null,
    val outboxError: String? = null,
    val usageJson: String? = null,
)

@Entity(
    tableName = "outbox",
    indices = [Index(value = ["sessionKey"])],
)
data class OutboxMessageEntity(
    @PrimaryKey val messageId: String,
    val sessionKey: String,
    val text: String,
    val mentionsJson: String = "[]",
    val voiceTurn: Boolean = false,
    val localAudioPath: String? = null,
    val attachmentsJson: String = "[]",
    val statusName: String = "PENDING",
    val errorMessage: String? = null,
    val createdAtMillis: Long = 0L,
    val attemptCount: Int = 0,
)

@Entity(tableName = "pinned_entries")
data class PinnedEntryEntity(
    @PrimaryKey val key: String,
    val kindName: String,
    val targetId: String,
    val pinnedAtMillis: Long,
)

@Entity(tableName = "sync_watermarks")
data class SyncWatermarkEntity(
    @PrimaryKey val sessionId: String,
    val lastSeq: Long,
    val replayEpoch: String?,
    val updatedAtMillis: Long,
)

@Entity(tableName = "cached_routines")
data class CachedRoutineEntity(
    @PrimaryKey val id: String,
    val name: String,
    val schedule: String,
    val scheduleDisplay: String,
    val prompt: String,
    val agentProfileId: String,
    val deliver: String,
    val isScriptOnly: Boolean,
    val enabled: Boolean,
    val statusName: String,
    val nextRunLabel: String,
    val lastRunLabel: String,
    val lastSummary: String,
    val lastSessionId: String?,
    val projectId: String?,
    val recentRunsJson: String,
    val sortOrder: Int,
)

@Entity(
    tableName = "cached_kanban_tasks",
    indices = [Index(value = ["projectId"])],
)
data class CachedKanbanTaskEntity(
    @PrimaryKey val compositeKey: String,
    val taskId: String,
    val projectId: String,
    val boardSlug: String,
    val title: String,
    val description: String,
    val stageName: String,
    val agentProfileId: String,
    val branch: String,
    val priority: String,
    val statusNote: String,
    val sessionId: String?,
    val updatedAtLabel: String,
    val sortOrder: Int,
)
