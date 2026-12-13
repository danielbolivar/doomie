package dev.hermes.android.core.database

import android.content.Context
import androidx.room.withTransaction
import dev.hermes.android.core.database.HermesCacheMappers.toDomain
import dev.hermes.android.core.database.HermesCacheMappers.toEntity
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.GroupRoom
import dev.hermes.android.core.model.HermesProject
import dev.hermes.android.core.model.HermesRoutine
import dev.hermes.android.core.model.KanbanTask
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class CachedWorkspaceSnapshot(
    val agents: List<AgentProfile>,
    val groups: List<GroupRoom>,
    val projects: List<HermesProject>,
    val sessions: Map<String, ChatSession>,
    val pinnedKeys: Set<String>,
    val routines: List<HermesRoutine> = emptyList(),
    val projectKanbanTasks: Map<String, List<KanbanTask>> = emptyMap(),
) {
    val isEmpty: Boolean
        get() = agents.isEmpty() && groups.isEmpty() && projects.isEmpty() && sessions.isEmpty() && routines.isEmpty()
}

class HermesLocalCache(
    private val db: HermesDatabase,
) {
    private val watermarkMutex = Mutex()

    constructor(context: Context) : this(HermesDatabase.getInstance(context))

    suspend fun loadSnapshot(): CachedWorkspaceSnapshot {
        val agents = db.agentDao().getAll().map { it.toDomain() }
        val groups = db.groupDao().getAll().map { it.toDomain() }
        val projects = db.projectDao().getAll().map { it.toDomain() }
        val rawSessions = db.sessionDao().getAllSessions()
        val messagesByKey = db.sessionDao().getAllMessages().groupBy { it.sessionKey }
        val sessions = rawSessions.associate { entity ->
            entity.sessionKey to entity.toDomain(messagesByKey[entity.sessionKey].orEmpty())
        }
        val pinnedKeys = db.pinnedEntryDao().getAll().map { it.key }.toSet()
        val routines = db.routineDao().getAll().map { it.toDomain() }
        val kanbanByProject = db.kanbanTaskDao().getAll()
            .groupBy { it.projectId }
            .mapValues { (_, list) -> list.map { it.toDomain() } }
        return CachedWorkspaceSnapshot(
            agents = agents,
            groups = groups,
            projects = projects,
            sessions = sessions,
            pinnedKeys = pinnedKeys,
            routines = routines,
            projectKanbanTasks = kanbanByProject,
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
            }
        }
    }
}
