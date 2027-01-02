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
        JourneyNodeEntity::class,
        TripExpenseEntity::class,
        FieldSessionEntity::class,
        WalkSessionEntity::class
    ],
    version = 8,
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
    abstract fun tripExpenseDao(): TripExpenseDao
    abstract fun fieldSessionDao(): FieldSessionDao
    abstract fun walkSessionDao(): WalkSessionDao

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

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `memories` ADD COLUMN `peopleCsv` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `media_items` ADD COLUMN `peopleCsv` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `journey_nodes` ADD COLUMN `peopleCsv` TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `trip_expenses` (
                        `id` TEXT NOT NULL,
                        `journeyId` TEXT NOT NULL,
                        `nodeId` TEXT,
                        `category` TEXT NOT NULL,
                        `amountBdt` REAL NOT NULL,
                        `payerName` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `spentAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`journeyId`) REFERENCES `journeys`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_expenses_journeyId` ON `trip_expenses` (`journeyId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_trip_expenses_spentAt` ON `trip_expenses` (`spentAt`)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `field_sessions` (
                        `id` TEXT NOT NULL,
                        `programCode` TEXT NOT NULL,
                        `dayNumber` INTEGER NOT NULL,
                        `dateIso` TEXT NOT NULL,
                        `dayLabel` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `startTimeLabel` TEXT NOT NULL,
                        `endTimeLabel` TEXT NOT NULL,
                        `startMinuteOfDay` INTEGER NOT NULL,
                        `endMinuteOfDay` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `completedAt` INTEGER,
                        `notes` TEXT NOT NULL,
                        `areaVillage` TEXT NOT NULL,
                        `personMet` TEXT NOT NULL,
                        `keyObservation` TEXT NOT NULL,
                        `actionItem` TEXT NOT NULL,
                        `photoPathsJson` TEXT NOT NULL,
                        `videoPathsJson` TEXT NOT NULL,
                        `locationName` TEXT,
                        `latitude` REAL,
                        `longitude` REAL,
                        `peopleCsv` TEXT NOT NULL,
                        `expenseBdt` REAL NOT NULL,
                        `expenseNote` TEXT NOT NULL,
                        `reminderEnabled` INTEGER NOT NULL,
                        `linkedJourneyId` TEXT,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_field_sessions_dayNumber` ON `field_sessions` (`dayNumber`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_field_sessions_dateIso` ON `field_sessions` (`dateIso`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_field_sessions_sortOrder` ON `field_sessions` (`sortOrder`)")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `walk_sessions` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `steps` INTEGER NOT NULL,
                        `distanceKm` REAL NOT NULL,
                        `durationSec` INTEGER NOT NULL,
                        `calories` INTEGER NOT NULL,
                        `startedAt` INTEGER NOT NULL,
                        `endedAt` INTEGER NOT NULL,
                        `routePointsJson` TEXT NOT NULL,
                        `stopsJson` TEXT NOT NULL,
                        `snapshotPath` TEXT,
                        `sensorSource` TEXT NOT NULL,
                        `avgPaceMinPerKm` REAL NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_walk_sessions_startedAt` ON `walk_sessions` (`startedAt`)")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `walk_sessions` ADD COLUMN `startPlaceName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `walk_sessions` ADD COLUMN `endPlaceName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `walk_sessions` ADD COLUMN `totalHaltSec` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `walk_sessions` ADD COLUMN `farthestDistanceKm` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `walk_sessions` ADD COLUMN `farthestPlaceName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `walk_sessions` ADD COLUMN `pdfPath` TEXT")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `walk_sessions` ADD COLUMN `districtsVisitedCsv` TEXT NOT NULL DEFAULT ''")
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
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
