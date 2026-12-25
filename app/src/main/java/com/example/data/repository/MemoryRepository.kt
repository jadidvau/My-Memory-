package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.LearnedWordEntity
import com.example.data.local.MediaBlockEntity
import com.example.data.local.MemoryEntryEntity
import com.example.data.local.NotebookEntity
import com.example.data.local.PerfectMemoryDatabase
import com.example.data.model.BlockType
import com.example.data.model.MediaBlock
import com.example.data.model.MemoryEntry
import com.example.data.model.Notebook
import com.example.data.model.StorageStats
import com.example.data.service.LocalOnlyStorageSyncService
import com.example.data.service.SmartSuggestionEngine
import com.example.data.service.StorageSyncService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class MemoryRepository(
    private val context: Context,
    private val db: PerfectMemoryDatabase,
    val syncService: StorageSyncService = LocalOnlyStorageSyncService()
) {
    private val notebookDao = db.notebookDao()
    private val memoryDao = db.memoryDao()
    private val blockDao = db.mediaBlockDao()
    private val wordDao = db.learnedWordDao()

    val entriesFlow: Flow<List<MemoryEntry>> = combine(
        memoryDao.observeAll(),
        blockDao.observeAll()
    ) { entries, blocks ->
        val blocksByEntry = blocks.groupBy { it.entryId }
        entries.map { entity ->
            entity.toDomain(
                blocksByEntry[entity.id].orEmpty().map { it.toDomain() }
            )
        }
    }

    val notebooksFlow: Flow<List<Notebook>> = combine(
        notebookDao.observeAll(),
        memoryDao.observeAll()
    ) { notebooks, memories ->
        val memByNotebook = memories.groupBy { it.notebookId }
        notebooks.map { nb ->
            val list = memByNotebook[nb.id].orEmpty()
            Notebook(
                id = nb.id,
                title = nb.title,
                subtitle = nb.subtitle,
                coverHex = nb.coverHex,
                iconName = nb.iconName,
                createdAt = nb.createdAt,
                sortOrder = nb.sortOrder,
                entryCount = list.size,
                favoriteCount = list.count { it.isFavorite },
                lastUpdatedAt = list.maxOfOrNull { it.updatedAt } ?: nb.createdAt
            )
        }
    }

    val learnedWordsFlow: Flow<List<LearnedWordEntity>> = wordDao.observeTopWords()

    suspend fun saveNotebook(
        title: String,
        subtitle: String,
        coverHex: String,
        iconName: String,
        existingId: String? = null
    ): Notebook = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val id = existingId ?: "nb_${UUID.randomUUID().toString().take(8)}"
        val existing = existingId?.let { notebookDao.getById(it) }
        val entity = NotebookEntity(
            id = id,
            title = title.trim(),
            subtitle = subtitle.trim(),
            coverHex = coverHex,
            iconName = iconName,
            createdAt = existing?.createdAt ?: now,
            sortOrder = existing?.sortOrder ?: notebookDao.count()
        )
        notebookDao.upsert(entity)
        syncService.pushNotebooks(emptyList())
        Notebook(
            id = entity.id,
            title = entity.title,
            subtitle = entity.subtitle,
            coverHex = entity.coverHex,
            iconName = entity.iconName,
            createdAt = entity.createdAt,
            sortOrder = entity.sortOrder
        )
    }

    suspend fun deleteNotebook(id: String) = withContext(Dispatchers.IO) {
        notebookDao.deleteById(id)
    }

    suspend fun saveMemoryEntry(entry: MemoryEntry) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val entity = MemoryEntryEntity(
            id = entry.id,
            notebookId = entry.notebookId,
            title = entry.title.trim().ifBlank { "Untitled Memory" },
            createdAt = entry.createdAt,
            updatedAt = now,
            moodId = entry.moodId,
            weatherLabel = entry.weatherLabel,
            tagsCsv = entry.tags.distinct().joinToString(","),
            isFavorite = entry.isFavorite,
            locationName = entry.locationName?.trim()?.takeIf { it.isNotBlank() },
            latitude = entry.latitude,
            longitude = entry.longitude,
            paperStyle = entry.paperStyle
        )
        memoryDao.upsert(entity)

        val blockEntities = entry.blocks.mapIndexed { index, block ->
            MediaBlockEntity(
                id = block.id,
                entryId = entry.id,
                type = block.type.name,
                content = block.content,
                caption = block.caption,
                isPolaroid = block.isPolaroid,
                durationMs = block.durationMs,
                waveformData = block.waveformData,
                sortOrder = index
            )
        }
        blockDao.replaceForEntry(entry.id, blockEntities)

        // Learn words from title and text blocks for smart offline suggestions
        val textToLearn = buildString {
            append(entry.title).append(' ')
            entry.blocks.filter { it.type == BlockType.TEXT }.forEach {
                append(it.content).append(' ')
            }
        }
        val words = SmartSuggestionEngine.extractWordsForLearning(textToLearn)
        words.groupingBy { it }.eachCount().forEach { (word, delta) ->
            val existing = wordDao.getWord(word)
            wordDao.upsert(
                LearnedWordEntity(
                    word = word,
                    frequency = (existing?.frequency ?: 0) + delta,
                    lastUsedAt = now
                )
            )
        }
        syncService.pushEntries(listOf(entry))
    }

    suspend fun toggleFavorite(entryId: String, current: Boolean) = withContext(Dispatchers.IO) {
        memoryDao.setFavorite(entryId, !current, System.currentTimeMillis())
    }

    suspend fun deleteMemory(entryId: String) = withContext(Dispatchers.IO) {
        memoryDao.deleteById(entryId)
    }

    /**
     * Copies a selected Photo Picker / Video URI into internal app storage so it persists offline
     * forever without needing broad storage permissions.
     */
    suspend fun copyMediaToLocal(uri: Uri, extension: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.filesDir, "memories_media").apply { mkdirs() }
            val dest = File(dir, "media_${UUID.randomUUID()}.$extension")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                }
            } ?: return@withContext Result.failure(IllegalStateException("Unable to read selected file."))
            Result.success(dest.absolutePath)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun computeStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        val notebooks = notebookDao.getAll()
        val entries = memoryDao.getAll()
        val blocks = blockDao.getAll()
        val dbFile = context.getDatabasePath("perfect_memory.db")
        val mediaDir = File(context.filesDir, "memories_media")
        val mediaBytes = if (mediaDir.exists()) {
            mediaDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        } else 0L

        StorageStats(
            notebookCount = notebooks.size,
            entryCount = entries.size,
            photoCount = blocks.count { it.type == BlockType.PHOTO.name },
            videoCount = blocks.count { it.type == BlockType.VIDEO.name },
            audioCount = blocks.count { it.type == BlockType.AUDIO.name },
            mappedCount = entries.count { it.latitude != null && it.longitude != null },
            dbBytes = dbFile.takeIf { it.exists() }?.length() ?: 0L,
            mediaBytes = mediaBytes
        )
    }

    private fun MemoryEntryEntity.toDomain(blocks: List<MediaBlock>): MemoryEntry {
        return MemoryEntry(
            id = id,
            notebookId = notebookId,
            title = title,
            createdAt = createdAt,
            updatedAt = updatedAt,
            moodId = moodId,
            weatherLabel = weatherLabel,
            tags = tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
            isFavorite = isFavorite,
            locationName = locationName,
            latitude = latitude,
            longitude = longitude,
            paperStyle = paperStyle,
            blocks = blocks
        )
    }

    private fun MediaBlockEntity.toDomain(): MediaBlock {
        return MediaBlock(
            id = id,
            entryId = entryId,
            type = BlockType.entries.firstOrNull { it.name == type } ?: BlockType.TEXT,
            content = content,
            caption = caption,
            isPolaroid = isPolaroid,
            durationMs = durationMs,
            waveformData = waveformData,
            sortOrder = sortOrder
        )
    }
}
