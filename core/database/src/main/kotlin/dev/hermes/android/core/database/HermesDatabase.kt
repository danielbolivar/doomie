package dev.hermes.android.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CachedAgentEntity::class,
        CachedGroupEntity::class,
        CachedProjectEntity::class,
        CachedSessionEntity::class,
        CachedMessageEntity::class,
        PinnedEntryEntity::class,
        SyncWatermarkEntity::class,
        CachedRoutineEntity::class,
        CachedKanbanTaskEntity::class,
    ],
    version = 6,
    exportSchema = false,
)
abstract class HermesDatabase : RoomDatabase() {
    abstract fun agentDao(): AgentDao
    abstract fun groupDao(): GroupDao
    abstract fun projectDao(): ProjectDao
    abstract fun sessionDao(): SessionDao
    abstract fun pinnedEntryDao(): PinnedEntryDao
    abstract fun watermarkDao(): WatermarkDao
    abstract fun routineDao(): RoutineDao
    abstract fun kanbanTaskDao(): KanbanTaskDao

    companion object {
        @Volatile
        private var instance: HermesDatabase? = null

        fun getInstance(context: Context): HermesDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    HermesDatabase::class.java,
                    "hermes_offline_cache.db",
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}
