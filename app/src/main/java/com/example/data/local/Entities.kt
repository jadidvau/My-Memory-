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
    val paperStyle: String = "PLAIN",
    val peopleCsv: String = ""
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
    val durationMs: Long,
    val waveformData: String,
    val sortOrder: Int
)

@Entity(tableName = "media_items", indices = [Index("type"), Index("takenAt")])
data class MediaItemEntity(
    @PrimaryKey val id: String,
    val type: String, // "PHOTO" or "VIDEO"
    val filePath: String,
    val thumbnailPath: String?,
    val caption: String,
    val takenAt: Long,
    val importedAt: Long,
    val durationMs: Long,
    val sizeBytes: Long,
    val locationName: String?,
    val latitude: Double?,
    val longitude: Double?,
    val notebookId: String?,
    val peopleCsv: String = ""
)

@Entity(tableName = "map_pins", indices = [Index("createdAt")])
data class MapPinEntity(
    @PrimaryKey val id: String,
    val title: String,
    val note: String,
    val placeName: String,
    val latitude: Double,
    val longitude: Double,
    val createdAt: Long,
    val notebookId: String?,
    val mediaItemId: String?
)

@Entity(tableName = "learned_words")
data class LearnedWordEntity(
    @PrimaryKey val word: String,
    val frequency: Int,
    val lastUsedAt: Long
)

@Entity(tableName = "journeys", indices = [Index("updatedAt")])
data class JourneyEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subtitle: String,
    val startLabel: String,
    val destinationLabel: String,
    val coverHex: String,
    val startedAt: Long,
    val endedAt: Long?,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "journey_nodes",
    foreignKeys = [
        ForeignKey(
            entity = JourneyEntity::class,
            parentColumns = ["id"],
            childColumns = ["journeyId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("journeyId"), Index("sortOrder")]
)
data class JourneyNodeEntity(
    @PrimaryKey val id: String,
    val journeyId: String,
    val role: String, // "START", "STOP", "DESTINATION"
    val title: String,
    val placeName: String,
    val latitude: Double?,
    val longitude: Double?,
    val arrivedAt: Long,
    val departedAt: Long?,
    val notes: String,
    val moodId: String,
    val photoPathsJson: String,
    val videoPathsJson: String,
    val audioPath: String?,
    val audioDurationMs: Long,
    val audioWaveformData: String,
    val sortOrder: Int,
    val peopleCsv: String = ""
)

@Entity(
    tableName = "trip_expenses",
    foreignKeys = [
        ForeignKey(
            entity = JourneyEntity::class,
            parentColumns = ["id"],
            childColumns = ["journeyId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("journeyId"), Index("spentAt")]
)
data class TripExpenseEntity(
    @PrimaryKey val id: String,
    val journeyId: String,
    val nodeId: String?,
    val category: String, // "TRANSPORT", "FOOD", "STAY", "TICKET", "OTHER"
    val amountBdt: Double,
    val payerName: String,
    val note: String,
    val spentAt: Long
)

@Entity(
    tableName = "field_sessions",
    indices = [Index("dayNumber"), Index("dateIso"), Index("sortOrder")]
)
data class FieldSessionEntity(
    @PrimaryKey val id: String,
    val programCode: String,
    val dayNumber: Int,
    val dateIso: String,
    val dayLabel: String,
    val sortOrder: Int,
    val startTimeLabel: String,
    val endTimeLabel: String,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val title: String,
    val isCompleted: Boolean,
    val completedAt: Long?,
    val notes: String,
    val areaVillage: String,
    val personMet: String,
    val keyObservation: String,
    val actionItem: String,
    val photoPathsJson: String,
    val videoPathsJson: String,
    val locationName: String?,
    val latitude: Double?,
    val longitude: Double?,
    val peopleCsv: String,
    val expenseBdt: Double,
    val expenseNote: String,
    val reminderEnabled: Boolean,
    val linkedJourneyId: String?,
    val updatedAt: Long
)

@Entity(
    tableName = "walk_sessions",
    indices = [Index("startedAt")]
)
data class WalkSessionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val steps: Int,
    val distanceKm: Double,
    val durationSec: Long,
    val calories: Int,
    val startedAt: Long,
    val endedAt: Long,
    val routePointsJson: String,
    val stopsJson: String,
    val snapshotPath: String?,
    val sensorSource: String,
    val avgPaceMinPerKm: Double,
    val startPlaceName: String = "",
    val endPlaceName: String = "",
    val totalHaltSec: Long = 0L,
    val farthestDistanceKm: Double = 0.0,
    val farthestPlaceName: String = "",
    val pdfPath: String? = null,
    val districtsVisitedCsv: String = ""
)


