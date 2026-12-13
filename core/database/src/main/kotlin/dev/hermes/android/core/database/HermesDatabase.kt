package dev.hermes.android.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
        OutboxMessageEntity::class,
    ],
    version = 7,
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
    abstract fun outboxDao(): OutboxDao

    companion object {
        @Volatile
        private var instance: HermesDatabase? = null

        val MIGRATION_6_7: Migration = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `outbox` (
                        `messageId` TEXT NOT NULL,
                        `sessionKey` TEXT NOT NULL,
                        `text` TEXT NOT NULL,
                        `mentionsJson` TEXT NOT NULL,
                        `voiceTurn` INTEGER NOT NULL,
                        `localAudioPath` TEXT,
                        `attachmentsJson` TEXT NOT NULL,
                        `statusName` TEXT NOT NULL,
                        `errorMessage` TEXT,
                        `createdAtMillis` INTEGER NOT NULL,
                        `attemptCount` INTEGER NOT NULL,
                        PRIMARY KEY(`messageId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_outbox_sessionKey` ON `outbox` (`sessionKey`)",
                )
                db.execSQL("ALTER TABLE `cached_messages` ADD COLUMN `outboxStatusName` TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE `cached_messages` ADD COLUMN `outboxError` TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE `cached_messages` ADD COLUMN `usageJson` TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE `cached_groups` ADD COLUMN `pausedDiscussionEventId` TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE `cached_groups` ADD COLUMN `pendingGroupRetriesJson` TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE `cached_groups` ADD COLUMN `groupLastError` TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE `cached_sessions` ADD COLUMN `pausedDiscussionEventId` TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE `cached_sessions` ADD COLUMN `pendingGroupRetriesJson` TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE `cached_sessions` ADD COLUMN `groupLastError` TEXT DEFAULT NULL")
            }
        }

        fun getInstance(context: Context): HermesDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    HermesDatabase::class.java,
                    "hermes_offline_cache.db",
                )
                    .addMigrations(MIGRATION_6_7)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}
