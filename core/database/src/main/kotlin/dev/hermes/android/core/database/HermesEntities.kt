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
)

@Entity(tableName = "pinned_entries")
data class PinnedEntryEntity(
    @PrimaryKey val key: String,
    val kindName: String,
    val targetId: String,
    val pinnedAtMillis: Long,
)
