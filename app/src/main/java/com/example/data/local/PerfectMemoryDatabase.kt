package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        NotebookEntity::class,
        MemoryEntryEntity::class,
        MediaBlockEntity::class,
        MediaItemEntity::class,
        MapPinEntity::class,
        LearnedWordEntity::class,
        JourneyEntity::class,
        JourneyNodeEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class PerfectMemoryDatabase : RoomDatabase() {
    abstract fun notebookDao(): NotebookDao
    abstract fun memoryDao(): MemoryDao
    abstract fun mediaBlockDao(): MediaBlockDao
    abstract fun mediaItemDao(): MediaItemDao
    abstract fun mapPinDao(): MapPinDao
    abstract fun learnedWordDao(): LearnedWordDao
    abstract fun journeyDao(): JourneyDao
    abstract fun journeyNodeDao(): JourneyNodeDao

    companion object {
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `journeys` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subtitle` TEXT NOT NULL,
                        `startLabel` TEXT NOT NULL,
                        `destinationLabel` TEXT NOT NULL,
                        `coverHex` TEXT NOT NULL,
                        `startedAt` INTEGER NOT NULL,
                        `endedAt` INTEGER,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_journeys_updatedAt` ON `journeys` (`updatedAt`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `journey_nodes` (
                        `id` TEXT NOT NULL,
                        `journeyId` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `placeName` TEXT NOT NULL,
                        `latitude` REAL,
                        `longitude` REAL,
                        `arrivedAt` INTEGER NOT NULL,
                        `departedAt` INTEGER,
                        `notes` TEXT NOT NULL,
                        `moodId` TEXT NOT NULL,
                        `photoPathsJson` TEXT NOT NULL,
                        `videoPathsJson` TEXT NOT NULL,
                        `audioPath` TEXT,
                        `audioDurationMs` INTEGER NOT NULL,
                        `audioWaveformData` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`journeyId`) REFERENCES `journeys`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_journey_nodes_journeyId` ON `journey_nodes` (`journeyId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_journey_nodes_sortOrder` ON `journey_nodes` (`sortOrder`)")
            }
        }

        @Volatile
        private var INSTANCE: PerfectMemoryDatabase? = null

        fun getInstance(context: Context): PerfectMemoryDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PerfectMemoryDatabase::class.java,
                    "perfect_memory.db"
                )
                    .addMigrations(MIGRATION_2_3)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
