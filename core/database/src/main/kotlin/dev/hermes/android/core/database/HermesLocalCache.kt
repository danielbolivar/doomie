package dev.hermes.android.core.database

import android.content.Context
import androidx.room.withTransaction
import dev.hermes.android.core.database.HermesCacheMappers.toDomain
import dev.hermes.android.core.database.HermesCacheMappers.toEntity
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.ChatAttachment
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.GroupRoom
import dev.hermes.android.core.model.HermesProject
import dev.hermes.android.core.model.HermesRoutine
import dev.hermes.android.core.model.KanbanTask
import dev.hermes.android.core.model.OutboxStatus
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class OutboxMessage(
    val messageId: String,
    val sessionKey: String,
    val text: String,
    val mentions: List<String> = emptyList(),
    val voiceTurn: Boolean = false,
    val localAudioPath: String? = null,
    val attachments: List<ChatAttachment> = emptyList(),
    val status: OutboxStatus = OutboxStatus.PENDING,
    val errorMessage: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val attemptCount: Int = 0,
)

data class CachedMessageSearchHit(
    val sessionKey: String,
    val message: ChatMessage,
)

data class CachedWorkspaceSnapshot(
    val agents: List<AgentProfile>,
    val groups: List<GroupRoom>,
    val projects: List<HermesProject>,
    val sessions: Map<String, ChatSession>,
    val pinnedKeys: Set<String>,
    val routines: List<HermesRoutine> = emptyList(),
    val projectKanbanTasks: Map<String, List<KanbanTask>> = emptyMap(),
    val pendingOutbox: List<OutboxMessage> = emptyList(),
) {
    val isEmpty: Boolean
        get() = agents.isEmpty() && groups.isEmpty() && projects.isEmpty() && sessions.isEmpty() && routines.isEmpty()
}

class HermesLocalCache(
    private val db: HermesDatabase,
) {
    private val watermarkMutex = Mutex()

    constructor(context: Context) : this(HermesDatabase.getInstance(context))

    suspend fun loadSnapshot(): CachedWorkspaceSnapshot = db.withTransaction {
        val agents = db.agentDao().getAll().map { it.toDomain() }
        val groups = db.groupDao().getAll().map { it.toDomain() }
        val projects = db.projectDao().getAll().map { it.toDomain() }
        val rawSessions = db.sessionDao().getAllSessions()
        val messagesByKey = db.sessionDao().getAllMessages().groupBy { it.sessionKey }
        val pendingOutbox = db.outboxDao().loadAllPendingOrFailed().map { it.toDomain() }
        val outboxBySessionAndId = pendingOutbox.groupBy { it.sessionKey }
            .mapValues { (_, list) -> list.associateBy { it.messageId } }
        val sessions = rawSessions.associate { entity ->
            val domainSession = entity.toDomain(messagesByKey[entity.sessionKey].orEmpty())
            val sessionOutbox = outboxBySessionAndId[entity.sessionKey].orEmpty()
            val mergedMessages = if (sessionOutbox.isEmpty()) {
                domainSession.messages
            } else {
                domainSession.messages.map { msg ->
                    val entry = sessionOutbox[msg.id]
                    if (entry != null) {
                        msg.copy(
                            isPendingSend = entry.status == OutboxStatus.PENDING,
                            outboxStatus = entry.status,
                            outboxError = entry.errorMessage,
                        )
                    } else {
                        msg
                    }
                }
            }
            entity.sessionKey to domainSession.copy(messages = mergedMessages)
        }
        val pinnedKeys = db.pinnedEntryDao().getAll().map { it.key }.toSet()
        val routines = db.routineDao().getAll().map { it.toDomain() }
        val kanbanByProject = db.kanbanTaskDao().getAll()
            .groupBy { it.projectId }
            .mapValues { (_, list) -> list.map { it.toDomain() } }
        CachedWorkspaceSnapshot(
            agents = agents,
            groups = groups,
            projects = projects,
            sessions = sessions,
            pinnedKeys = pinnedKeys,
            routines = routines,
            projectKanbanTasks = kanbanByProject,
            pendingOutbox = pendingOutbox,
        )
    }

    suspend fun replaceCatalog(
        agents: List<AgentProfile>,
        groups: List<GroupRoom>,
        projects: List<HermesProject>,
    ) {
        db.withTransaction {
            db.agentDao().clearAll()
            db.agentDao().insertAll(agents.mapIndexed { idx, a -> a.toEntity(idx) })

            db.groupDao().clearAll()
            db.groupDao().insertAll(groups.mapIndexed { idx, g -> g.toEntity(idx) })

            db.projectDao().clearAll()
            db.projectDao().insertAll(projects.mapIndexed { idx, p -> p.toEntity(idx) })
        }
    }

    suspend fun saveSession(sessionKey: String, session: ChatSession) {
        db.withTransaction {
            db.sessionDao().upsertSession(session.toEntity(sessionKey))
            db.sessionDao().deleteMessagesForSession(sessionKey)
            db.sessionDao().insertMessages(
                session.messages.mapIndexed { idx, msg -> msg.toEntity(sessionKey, idx) },
            )
        }
    }

    suspend fun saveAllSessions(sessions: Map<String, ChatSession>) {
        db.withTransaction {
            sessions.forEach { (key, session) ->
                db.sessionDao().upsertSession(session.toEntity(key))
                db.sessionDao().deleteMessagesForSession(key)
                db.sessionDao().insertMessages(
                    session.messages.mapIndexed { idx, msg -> msg.toEntity(key, idx) },
                )
            }
        }
    }

    suspend fun setPinned(itemKey: String, pinned: Boolean) {
        if (pinned) {
            val entry = HermesCacheMappers.parsePinKey(itemKey)
            db.pinnedEntryDao().upsert(entry.toEntity())
        } else {
            db.pinnedEntryDao().deleteByKey(itemKey)
        }
    }

    suspend fun replacePinnedKeys(keys: Set<String>) {
        db.withTransaction {
            db.pinnedEntryDao().clearAll()
            keys.forEachIndexed { idx, key ->
                val entry = HermesCacheMappers.parsePinKey(key)
                db.pinnedEntryDao().upsert(entry.toEntity(pinnedAtMillis = idx.toLong()))
            }
        }
    }

    suspend fun getWatermarksMap(): Map<String, Long> =
        db.watermarkDao().getAll().associate { it.sessionId to it.lastSeq }

    suspend fun getCachedReplayEpoch(): String? =
        db.watermarkDao().getAll()
            .filter { !it.replayEpoch.isNullOrBlank() }
            .maxByOrNull { it.updatedAtMillis }
            ?.replayEpoch

    suspend fun updateWatermark(
        sessionId: String,
        lastSeq: Long,
        replayEpoch: String?,
    ) {
        if (sessionId.isBlank()) return
        watermarkMutex.withLock {
            db.withTransaction {
                val existing = db.watermarkDao().getBySessionId(sessionId)
                val effectiveSeq = if (existing != null && existing.replayEpoch == replayEpoch) {
                    maxOf(existing.lastSeq, lastSeq)
                } else {
                    lastSeq
                }
                db.watermarkDao().upsert(
                    SyncWatermarkEntity(
                        sessionId = sessionId,
                        lastSeq = effectiveSeq,
                        replayEpoch = replayEpoch ?: existing?.replayEpoch,
                        updatedAtMillis = System.currentTimeMillis(),
                    ),
                )
            }
        }
    }

    suspend fun clearWatermarks() {
        watermarkMutex.withLock {
            db.withTransaction {
                db.watermarkDao().clearAll()
            }
        }
    }

    suspend fun replaceRoutines(routines: List<HermesRoutine>) {
        db.withTransaction {
            db.routineDao().clearAll()
            db.routineDao().insertAll(routines.mapIndexed { idx, r -> r.toEntity(idx) })
        }
    }

    suspend fun replaceProjectKanbanTasks(projectId: String, tasks: List<KanbanTask>) {
        db.withTransaction {
            db.kanbanTaskDao().deleteForProject(projectId)
            db.kanbanTaskDao().insertAll(tasks.mapIndexed { idx, t -> t.toEntity(projectId, idx) })
        }
    }

    suspend fun searchMessages(
        query: String,
        limit: Int = 50,
    ): List<CachedMessageSearchHit> =
        db.sessionDao().searchMessages(query = query, limit = limit).map { entity ->
            CachedMessageSearchHit(
                sessionKey = entity.sessionKey,
                message = entity.toDomain(),
            )
        }

    suspend fun loadPendingOutbox(): List<OutboxMessage> =
        db.outboxDao().loadAllPendingOrFailed().map { it.toDomain() }

    suspend fun loadOutboxForSession(sessionKey: String): List<OutboxMessage> =
        db.outboxDao().loadBySession(sessionKey).map { it.toDomain() }

    suspend fun getOutboxMessage(messageId: String): OutboxMessage? =
        db.outboxDao().getById(messageId)?.toDomain()

    suspend fun upsertOutbox(message: OutboxMessage) {
        db.withTransaction {
            db.outboxDao().upsert(message.toEntity())
            val msgStatus = if (message.status == OutboxStatus.SENT) null else message.status.name
            val msgError = if (message.status == OutboxStatus.FAILED) message.errorMessage else null
            db.sessionDao().updateMessageOutboxStatus(message.messageId, msgStatus, msgError)
        }
    }

    suspend fun markOutboxFailed(
        messageId: String,
        errorMessage: String?,
        attemptCount: Int,
    ) {
        db.withTransaction {
            db.outboxDao().updateStatus(
                messageId = messageId,
                statusName = OutboxStatus.FAILED.name,
                errorMessage = errorMessage,
                attemptCount = attemptCount,
            )
            db.sessionDao().updateMessageOutboxStatus(
                messageId = messageId,
                statusName = OutboxStatus.FAILED.name,
                errorMessage = errorMessage,
            )
        }
    }

    suspend fun markOutboxPending(
        messageId: String,
        attemptCount: Int,
    ) {
        db.withTransaction {
            db.outboxDao().updateStatus(
                messageId = messageId,
                statusName = OutboxStatus.PENDING.name,
                errorMessage = null,
                attemptCount = attemptCount,
            )
            db.sessionDao().updateMessageOutboxStatus(
                messageId = messageId,
                statusName = OutboxStatus.PENDING.name,
                errorMessage = null,
            )
        }
    }

    suspend fun markOutboxSent(messageId: String) {
        db.withTransaction {
            val existing = db.outboxDao().getById(messageId)
            db.outboxDao().updateStatus(
                messageId = messageId,
                statusName = OutboxStatus.SENT.name,
                errorMessage = null,
                attemptCount = existing?.attemptCount ?: 0,
            )
            db.sessionDao().updateMessageOutboxStatus(
                messageId = messageId,
                statusName = null,
                errorMessage = null,
            )
        }
    }

    suspend fun deleteOutbox(messageId: String) {
        db.withTransaction {
            db.outboxDao().deleteById(messageId)
            db.sessionDao().updateMessageOutboxStatus(
                messageId = messageId,
                statusName = null,
                errorMessage = null,
            )
        }
    }

    suspend fun pruneSentOutbox(olderThanMillis: Long) {
        db.outboxDao().deleteSentOlderThan(olderThanMillis)
    }

    suspend fun clearForServerSwitch() {
        watermarkMutex.withLock {
            db.withTransaction {
                db.agentDao().clearAll()
                db.groupDao().clearAll()
                db.projectDao().clearAll()
                db.sessionDao().clearAllMessages()
                db.sessionDao().clearAllSessions()
                db.watermarkDao().clearAll()
                db.routineDao().clearAll()
                db.kanbanTaskDao().clearAll()
                db.outboxDao().clearAll()
            }
        }
    }
}
