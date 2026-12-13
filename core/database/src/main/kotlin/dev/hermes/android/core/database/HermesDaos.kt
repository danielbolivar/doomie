package dev.hermes.android.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface AgentDao {
    @Query("SELECT * FROM cached_agents ORDER BY sortOrder ASC")
    suspend fun getAll(): List<CachedAgentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CachedAgentEntity>)

    @Query("DELETE FROM cached_agents")
    suspend fun clearAll()
}

@Dao
interface GroupDao {
    @Query("SELECT * FROM cached_groups ORDER BY sortOrder ASC")
    suspend fun getAll(): List<CachedGroupEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CachedGroupEntity>)

    @Query("DELETE FROM cached_groups")
    suspend fun clearAll()
}

@Dao
interface ProjectDao {
    @Query("SELECT * FROM cached_projects ORDER BY sortOrder ASC")
    suspend fun getAll(): List<CachedProjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CachedProjectEntity>)

    @Query("DELETE FROM cached_projects")
    suspend fun clearAll()
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM cached_sessions")
    suspend fun getAllSessions(): List<CachedSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: CachedSessionEntity)

    @Query("SELECT * FROM cached_messages ORDER BY sequenceOrder ASC")
    suspend fun getAllMessages(): List<CachedMessageEntity>

    @Query("DELETE FROM cached_messages WHERE sessionKey = :sessionKey")
    suspend fun deleteMessagesForSession(sessionKey: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<CachedMessageEntity>)

    @Query(
        "UPDATE cached_messages SET outboxStatusName = :statusName, outboxError = :errorMessage WHERE id = :messageId",
    )
    suspend fun updateMessageOutboxStatus(
        messageId: String,
        statusName: String?,
        errorMessage: String?,
    )

    @Query(
        """
        SELECT * FROM cached_messages
        WHERE length(trim(:escapedQuery)) >= 2
          AND (
            lower(text) LIKE '%' || lower(:escapedQuery) || '%' ESCAPE '\'
            OR lower(senderName) LIKE '%' || lower(:escapedQuery) || '%' ESCAPE '\'
          )
        ORDER BY seq DESC, sequenceOrder DESC
        LIMIT :limit
        """,
    )
    suspend fun searchMessagesByEscapedLike(
        escapedQuery: String,
        limit: Int = 50,
    ): List<CachedMessageEntity>

    suspend fun searchMessages(
        query: String,
        limit: Int = 50,
    ): List<CachedMessageEntity> {
        val trimmed = query.trim()
        if (trimmed.length < 2 || limit <= 0) return emptyList()
        val escaped = trimmed
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
        return searchMessagesByEscapedLike(escaped, limit)
    }

    @Query("DELETE FROM cached_messages")
    suspend fun clearAllMessages()

    @Query("DELETE FROM cached_sessions")
    suspend fun clearAllSessions()
}

@Dao
interface OutboxDao {
    @Query("SELECT * FROM outbox WHERE statusName IN ('PENDING', 'FAILED') ORDER BY createdAtMillis ASC")
    suspend fun loadAllPendingOrFailed(): List<OutboxMessageEntity>

    @Query("SELECT * FROM outbox WHERE sessionKey = :sessionKey ORDER BY createdAtMillis ASC")
    suspend fun loadBySession(sessionKey: String): List<OutboxMessageEntity>

    @Query("SELECT * FROM outbox WHERE messageId = :messageId LIMIT 1")
    suspend fun getById(messageId: String): OutboxMessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: OutboxMessageEntity)

    @Query(
        "UPDATE outbox SET statusName = :statusName, errorMessage = :errorMessage, attemptCount = :attemptCount WHERE messageId = :messageId",
    )
    suspend fun updateStatus(
        messageId: String,
        statusName: String,
        errorMessage: String?,
        attemptCount: Int,
    )

    @Query("DELETE FROM outbox WHERE messageId = :messageId")
    suspend fun deleteById(messageId: String)

    @Query("DELETE FROM outbox WHERE sessionKey = :sessionKey")
    suspend fun deleteBySession(sessionKey: String)

    @Query("DELETE FROM outbox WHERE statusName = 'SENT' AND createdAtMillis < :cutoff")
    suspend fun deleteSentOlderThan(cutoff: Long)

    @Query("DELETE FROM outbox")
    suspend fun clearAll()
}

@Dao
interface PinnedEntryDao {
    @Query("SELECT * FROM pinned_entries ORDER BY pinnedAtMillis ASC")
    suspend fun getAll(): List<PinnedEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: PinnedEntryEntity)

    @Query("DELETE FROM pinned_entries WHERE `key` = :key")
    suspend fun deleteByKey(key: String)

    @Query("DELETE FROM pinned_entries")
    suspend fun clearAll()
}

@Dao
interface WatermarkDao {
    @Query("SELECT * FROM sync_watermarks")
    suspend fun getAll(): List<SyncWatermarkEntity>

    @Query("SELECT * FROM sync_watermarks WHERE sessionId = :sessionId LIMIT 1")
    suspend fun getBySessionId(sessionId: String): SyncWatermarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SyncWatermarkEntity)

    @Query("DELETE FROM sync_watermarks WHERE sessionId = :sessionId")
    suspend fun deleteBySessionId(sessionId: String)

    @Query("DELETE FROM sync_watermarks")
    suspend fun clearAll()
}

@Dao
interface RoutineDao {
    @Query("SELECT * FROM cached_routines ORDER BY sortOrder ASC")
    suspend fun getAll(): List<CachedRoutineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CachedRoutineEntity>)

    @Query("DELETE FROM cached_routines")
    suspend fun clearAll()
}

@Dao
interface KanbanTaskDao {
    @Query("SELECT * FROM cached_kanban_tasks ORDER BY sortOrder ASC")
    suspend fun getAll(): List<CachedKanbanTaskEntity>

    @Query("SELECT * FROM cached_kanban_tasks WHERE projectId = :projectId ORDER BY sortOrder ASC")
    suspend fun getForProject(projectId: String): List<CachedKanbanTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CachedKanbanTaskEntity>)

    @Query("DELETE FROM cached_kanban_tasks WHERE projectId = :projectId")
    suspend fun deleteForProject(projectId: String)

    @Query("DELETE FROM cached_kanban_tasks")
    suspend fun clearAll()
}
