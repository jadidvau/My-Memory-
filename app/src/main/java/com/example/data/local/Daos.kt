package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface NotebookDao {
    @Query("SELECT * FROM notebooks ORDER BY sortOrder ASC, createdAt DESC")
    fun observeAll(): Flow<List<NotebookEntity>>

    @Query("SELECT * FROM notebooks ORDER BY sortOrder ASC, createdAt DESC")
    suspend fun getAll(): List<NotebookEntity>

    @Query("SELECT * FROM notebooks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): NotebookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(notebook: NotebookEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(notebooks: List<NotebookEntity>)

    @Query("DELETE FROM notebooks WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COUNT(*) FROM notebooks")
    suspend fun count(): Int
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MemoryEntryEntity>>

    @Query("SELECT * FROM memories ORDER BY createdAt DESC")
    suspend fun getAll(): List<MemoryEntryEntity>

    @Query("SELECT * FROM memories WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MemoryEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: MemoryEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<MemoryEntryEntity>)

    @Query("UPDATE memories SET isFavorite = :favorite, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean, updatedAt: Long)

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface MediaBlockDao {
    @Query("SELECT * FROM media_blocks ORDER BY sortOrder ASC")
    fun observeAll(): Flow<List<MediaBlockEntity>>

    @Query("SELECT * FROM media_blocks ORDER BY sortOrder ASC")
    suspend fun getAll(): List<MediaBlockEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(blocks: List<MediaBlockEntity>)

    @Query("DELETE FROM media_blocks WHERE entryId = :entryId")
    suspend fun deleteByEntry(entryId: String)

    @Transaction
    suspend fun replaceForEntry(entryId: String, blocks: List<MediaBlockEntity>) {
        deleteByEntry(entryId)
        if (blocks.isNotEmpty()) upsertAll(blocks)
    }
}

@Dao
interface MediaItemDao {
    @Query("SELECT * FROM media_items WHERE type = :type ORDER BY takenAt DESC, importedAt DESC")
    fun observeByType(type: String): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items ORDER BY takenAt DESC, importedAt DESC")
    fun observeAll(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items ORDER BY takenAt DESC, importedAt DESC")
    suspend fun getAll(): List<MediaItemEntity>

    @Query("SELECT * FROM media_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MediaItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: MediaItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<MediaItemEntity>)

    @Query("DELETE FROM media_items WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface MapPinDao {
    @Query("SELECT * FROM map_pins ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MapPinEntity>>

    @Query("SELECT * FROM map_pins ORDER BY createdAt DESC")
    suspend fun getAll(): List<MapPinEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(pin: MapPinEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(pins: List<MapPinEntity>)

    @Query("DELETE FROM map_pins WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface LearnedWordDao {
    @Query("SELECT * FROM learned_words ORDER BY frequency DESC, lastUsedAt DESC LIMIT 150")
    fun observeTopWords(): Flow<List<LearnedWordEntity>>

    @Query("SELECT * FROM learned_words WHERE word = :word LIMIT 1")
    suspend fun getWord(word: String): LearnedWordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LearnedWordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<LearnedWordEntity>)

    @Query("SELECT * FROM learned_words ORDER BY frequency DESC, lastUsedAt DESC")
    suspend fun getAll(): List<LearnedWordEntity>
}

@Dao
interface JourneyDao {
    @Query("SELECT * FROM journeys ORDER BY updatedAt DESC, createdAt DESC")
    fun observeAll(): Flow<List<JourneyEntity>>

    @Query("SELECT * FROM journeys ORDER BY updatedAt DESC, createdAt DESC")
    suspend fun getAll(): List<JourneyEntity>

    @Query("SELECT * FROM journeys WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): JourneyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(journey: JourneyEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(journeys: List<JourneyEntity>)

    @Query("DELETE FROM journeys WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface JourneyNodeDao {
    @Query("SELECT * FROM journey_nodes ORDER BY sortOrder ASC, arrivedAt ASC")
    fun observeAll(): Flow<List<JourneyNodeEntity>>

    @Query("SELECT * FROM journey_nodes WHERE journeyId = :journeyId ORDER BY sortOrder ASC, arrivedAt ASC")
    suspend fun getForJourney(journeyId: String): List<JourneyNodeEntity>

    @Query("SELECT * FROM journey_nodes ORDER BY sortOrder ASC, arrivedAt ASC")
    suspend fun getAll(): List<JourneyNodeEntity>

    @Query("SELECT COUNT(*) FROM journey_nodes WHERE journeyId = :journeyId")
    suspend fun countForJourney(journeyId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(node: JourneyNodeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(nodes: List<JourneyNodeEntity>)

    @Query("DELETE FROM journey_nodes WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE journey_nodes SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: String, sortOrder: Int)

    @Transaction
    suspend fun reorder(orderedIds: List<String>) {
        orderedIds.forEachIndexed { idx, id ->
            updateSortOrder(id, idx)
        }
    }
}

@Dao
interface TripExpenseDao {
    @Query("SELECT * FROM trip_expenses ORDER BY spentAt DESC")
    fun observeAll(): Flow<List<TripExpenseEntity>>

    @Query("SELECT * FROM trip_expenses WHERE journeyId = :journeyId ORDER BY spentAt DESC")
    fun observeForJourney(journeyId: String): Flow<List<TripExpenseEntity>>

    @Query("SELECT * FROM trip_expenses WHERE journeyId = :journeyId ORDER BY spentAt DESC")
    suspend fun getForJourney(journeyId: String): List<TripExpenseEntity>

    @Query("SELECT * FROM trip_expenses ORDER BY spentAt DESC")
    suspend fun getAll(): List<TripExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(expense: TripExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(expenses: List<TripExpenseEntity>)

    @Query("DELETE FROM trip_expenses WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface FieldSessionDao {
    @Query("SELECT * FROM field_sessions ORDER BY dayNumber ASC, sortOrder ASC")
    fun observeAll(): Flow<List<FieldSessionEntity>>

    @Query("SELECT * FROM field_sessions ORDER BY dayNumber ASC, sortOrder ASC")
    suspend fun getAll(): List<FieldSessionEntity>

    @Query("SELECT * FROM field_sessions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): FieldSessionEntity?

    @Query("SELECT COUNT(*) FROM field_sessions")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: FieldSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(sessions: List<FieldSessionEntity>)

    @Query("UPDATE field_sessions SET isCompleted = :completed, completedAt = :completedAt, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setCompleted(id: String, completed: Boolean, completedAt: Long?, updatedAt: Long)

    @Query("UPDATE field_sessions SET reminderEnabled = :enabled, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setReminderEnabled(id: String, enabled: Boolean, updatedAt: Long)

    @Query("UPDATE field_sessions SET linkedJourneyId = :journeyId, updatedAt = :updatedAt")
    suspend fun linkAllToJourney(journeyId: String, updatedAt: Long)

    @Query("DELETE FROM field_sessions")
    suspend fun deleteAll()
}

@Dao
interface WalkSessionDao {
    @Query("SELECT * FROM walk_sessions ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<WalkSessionEntity>>

    @Query("SELECT * FROM walk_sessions ORDER BY startedAt DESC")
    suspend fun getAll(): List<WalkSessionEntity>

    @Query("SELECT * FROM walk_sessions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): WalkSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: WalkSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(sessions: List<WalkSessionEntity>)

    @Query("UPDATE walk_sessions SET snapshotPath = :snapshotPath WHERE id = :id")
    suspend fun updateSnapshotPath(id: String, snapshotPath: String)

    @Query("UPDATE walk_sessions SET snapshotPath = :snapshotPath, pdfPath = :pdfPath WHERE id = :id")
    suspend fun updateRecapAssets(id: String, snapshotPath: String?, pdfPath: String?)

    @Query("DELETE FROM walk_sessions WHERE id = :id")
    suspend fun deleteById(id: String)
}


