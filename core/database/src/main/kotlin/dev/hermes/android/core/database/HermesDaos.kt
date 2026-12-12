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

    @Query("DELETE FROM cached_messages")
    suspend fun clearAllMessages()

    @Query("DELETE FROM cached_sessions")
    suspend fun clearAllSessions()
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
