package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        NotebookEntity::class,
        MemoryEntryEntity::class,
        MediaBlockEntity::class,
        MediaItemEntity::class,
        MapPinEntity::class,
        LearnedWordEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class PerfectMemoryDatabase : RoomDatabase() {
    abstract fun notebookDao(): NotebookDao
    abstract fun memoryDao(): MemoryDao
    abstract fun mediaBlockDao(): MediaBlockDao
    abstract fun mediaItemDao(): MediaItemDao
    abstract fun mapPinDao(): MapPinDao
    abstract fun learnedWordDao(): LearnedWordDao

    companion object {
        @Volatile
        private var INSTANCE: PerfectMemoryDatabase? = null

        fun getInstance(context: Context): PerfectMemoryDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PerfectMemoryDatabase::class.java,
                    "perfect_memory.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
