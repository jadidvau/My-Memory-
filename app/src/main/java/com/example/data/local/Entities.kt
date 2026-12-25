package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "notebooks")
data class NotebookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subtitle: String,
    val coverHex: String,
    val iconName: String,
    val createdAt: Long,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "memories",
    foreignKeys = [
        ForeignKey(
            entity = NotebookEntity::class,
            parentColumns = ["id"],
            childColumns = ["notebookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("notebookId")]
)
data class MemoryEntryEntity(
    @PrimaryKey val id: String,
    val notebookId: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val moodId: String,
    val weatherLabel: String,
    val tagsCsv: String,
    val isFavorite: Boolean,
    val locationName: String?,
    val latitude: Double?,
    val longitude: Double?,
    val paperStyle: String = "DOTTED"
)

@Entity(
    tableName = "media_blocks",
    foreignKeys = [
        ForeignKey(
            entity = MemoryEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("entryId")]
)
data class MediaBlockEntity(
    @PrimaryKey val id: String,
    val entryId: String,
    val type: String,
    val content: String,
    val caption: String,
    val isPolaroid: Boolean,
    val durationMs: Long,
    val waveformData: String,
    val sortOrder: Int
)

@Entity(tableName = "learned_words")
data class LearnedWordEntity(
    @PrimaryKey val word: String,
    val frequency: Int,
    val lastUsedAt: Long
)
