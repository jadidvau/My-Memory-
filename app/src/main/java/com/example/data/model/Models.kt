package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.ui.graphics.vector.ImageVector

enum class BlockType {
    TEXT,
    PHOTO,
    VIDEO,
    AUDIO
}

enum class MediaItemType {
    PHOTO,
    VIDEO
}

enum class NotebookIconType(val label: String, val icon: ImageVector) {
    BOOK("Journal", Icons.Outlined.MenuBook),
    SCHOOL("University", Icons.Outlined.School),
    EXPLORE("Travel", Icons.Outlined.Explore),
    MOUNTAIN("Hills", Icons.Outlined.Terrain),
    FLIGHT("Flights", Icons.Outlined.FlightTakeoff),
    CAFE("Moments", Icons.Outlined.LocalCafe),
    CAMERA("Frames", Icons.Outlined.CameraAlt),
    BOOKMARK("Notes", Icons.Outlined.BookmarkBorder),
    STORIES("Archive", Icons.Outlined.AutoStories);

    companion object {
        fun fromName(name: String): NotebookIconType {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: BOOK
        }
    }
}

data class MoodOption(
    val id: String,
    val label: String,
    val labelBn: String
)

val AvailableMoods = listOf(
    MoodOption("calm", "Calm", "প্রশান্ত"),
    MoodOption("grateful", "Grateful", "কৃতজ্ঞ"),
    MoodOption("happy", "Happy", "আনন্দিত"),
    MoodOption("reflective", "Reflective", "চিন্তাশীল"),
    MoodOption("inspired", "Inspired", "অনুপ্রাণিত"),
    MoodOption("nostalgic", "Nostalgic", "স্মৃতিকাতর"),
    MoodOption("tired", "Quiet", "নীরব"),
    MoodOption("adventurous", "Exploring", "ভ্রমণে")
)

fun moodById(id: String): MoodOption {
    return AvailableMoods.firstOrNull { it.id == id } ?: AvailableMoods.first()
}

data class Notebook(
    val id: String,
    val title: String,
    val subtitle: String,
    val coverHex: String,
    val iconName: String,
    val createdAt: Long,
    val sortOrder: Int = 0,
    val entryCount: Int = 0,
    val lastUpdatedAt: Long = createdAt
)

data class MediaBlock(
    val id: String,
    val entryId: String,
    val type: BlockType,
    val content: String,
    val caption: String = "",
    val durationMs: Long = 0L,
    val waveformData: String = "",
    val sortOrder: Int = 0
)

data class MemoryEntry(
    val id: String,
    val notebookId: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val moodId: String,
    val weatherLabel: String,
    val tags: List<String>,
    val isFavorite: Boolean,
    val locationName: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val paperStyle: String = "PLAIN",
    val people: List<String> = emptyList(),
    val blocks: List<MediaBlock> = emptyList()
) {
    val previewText: String
        get() = blocks.firstOrNull { it.type == BlockType.TEXT && it.content.isNotBlank() }?.content.orEmpty()

    val heroPhotoPath: String?
        get() = blocks.firstOrNull { it.type == BlockType.PHOTO && it.content.isNotBlank() }?.content

    val hasLocation: Boolean
        get() = latitude != null && longitude != null
}

data class MediaItem(
    val id: String,
    val type: MediaItemType,
    val filePath: String,
    val thumbnailPath: String? = null,
    val caption: String = "",
    val takenAt: Long,
    val importedAt: Long,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val locationName: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val notebookId: String? = null,
    val people: List<String> = emptyList()
)

data class MapPin(
    val id: String,
    val title: String,
    val note: String = "",
    val placeName: String,
    val latitude: Double,
    val longitude: Double,
    val createdAt: Long,
    val notebookId: String? = null,
    val mediaItemId: String? = null
)

enum class JourneyNodeRole {
    START,
    STOP,
    DESTINATION;

    companion object {
        fun fromName(raw: String): JourneyNodeRole {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: STOP
        }
    }
}

data class JourneyNode(
    val id: String,
    val journeyId: String,
    val role: JourneyNodeRole = JourneyNodeRole.STOP,
    val title: String,
    val placeName: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val arrivedAt: Long,
    val departedAt: Long? = null,
    val notes: String = "",
    val moodId: String = "calm",
    val photoPaths: List<String> = emptyList(),
    val videoPaths: List<String> = emptyList(),
    val audioPath: String? = null,
    val audioDurationMs: Long = 0L,
    val audioWaveformData: String = "",
    val sortOrder: Int = 0,
    val people: List<String> = emptyList()
) {
    val hasLocation: Boolean get() = latitude != null && longitude != null
}

enum class ExpenseCategory {
    TRANSPORT,
    FOOD,
    STAY,
    TICKET,
    OTHER;

    companion object {
        fun fromName(raw: String): ExpenseCategory {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OTHER
        }
    }
}

data class TripExpense(
    val id: String,
    val journeyId: String,
    val nodeId: String? = null,
    val category: ExpenseCategory = ExpenseCategory.OTHER,
    val amountBdt: Double = 0.0,
    val payerName: String = "",
    val note: String = "",
    val spentAt: Long = System.currentTimeMillis()
)

data class Journey(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val startLabel: String = "",
    val destinationLabel: String = "",
    val coverHex: String = "#2E4036",
    val startedAt: Long,
    val endedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val nodes: List<JourneyNode> = emptyList(),
    val expenses: List<TripExpense> = emptyList()
) {
    val totalExpenseBdt: Double get() = expenses.sumOf { it.amountBdt }
}

data class StorageStats(
    val notebookCount: Int = 0,
    val entryCount: Int = 0,
    val photoCount: Int = 0,
    val videoCount: Int = 0,
    val pinCount: Int = 0,
    val journeyCount: Int = 0,
    val dbBytes: Long = 0L,
    val mediaBytes: Long = 0L
) {
    val totalBytes: Long get() = dbBytes + mediaBytes
}

enum class SuggestionKind {
    LEARNED_WORD,
    LOCATION,
    TAG,
    PHRASE
}

data class SmartSuggestion(
    val id: String,
    val displayText: String,
    val insertText: String,
    val kind: SuggestionKind,
    val triggerTag: String? = null,
    val isFullReplacement: Boolean = false
)

data class GitHubReleaseInfo(
    val tagName: String,
    val versionClean: String,
    val releaseTitle: String,
    val changelog: String,
    val publishedAt: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkAssetName: String?,
    val apkSizeBytes: Long
)

sealed class UpdateCheckState {
    data object Idle : UpdateCheckState()
    data object Checking : UpdateCheckState()
    data class UpToDate(val checkedVersion: String, val checkedAt: Long) : UpdateCheckState()
    data class UpdateAvailable(val release: GitHubReleaseInfo) : UpdateCheckState()
    data class Error(val message: String) : UpdateCheckState()
}

enum class AppLanguage(val code: String) {
    ENGLISH("en"),
    BANGLA("bn");

    companion object {
        fun fromCode(code: String?): AppLanguage {
            return if (code.equals("bn", ignoreCase = true)) BANGLA else ENGLISH
        }
    }
}

enum class AppThemeId(val id: String, val isDark: Boolean) {
    ALABASTER("alabaster", false),
    OBSIDIAN("obsidian", true),
    MIDNIGHT_FIELD("midnight_field", true),
    SAGE_BOTANICAL("sage_botanical", false),
    SEPIA_PARCHMENT("sepia_parchment", false);

    fun next(): AppThemeId {
        val list = entries
        return list[(ordinal + 1) % list.size]
    }

    companion object {
        fun fromId(raw: String?, fallbackDark: Boolean = false): AppThemeId {
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?.let { return it }
            return if (fallbackDark) OBSIDIAN else ALABASTER
        }
    }
}

data class AppSettings(
    val isDarkTheme: Boolean = false,
    val themeId: AppThemeId = AppThemeId.ALABASTER,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val gitHubOwner: String = "jadidvau",
    val gitHubRepo: String = "My-Memory-",
    val autoCheckUpdates: Boolean = true,
    val lastUpdateCheckMs: Long = 0L
)

data class FieldSession(
    val id: String,
    val programCode: String = "AU LFE 201 · PBN",
    val dayNumber: Int,
    val dateIso: String,
    val dayLabel: String,
    val sortOrder: Int,
    val startTimeLabel: String,
    val endTimeLabel: String,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val title: String,
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val notes: String = "",
    val areaVillage: String = "",
    val personMet: String = "",
    val keyObservation: String = "",
    val actionItem: String = "",
    val photoPaths: List<String> = emptyList(),
    val videoPaths: List<String> = emptyList(),
    val locationName: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val people: List<String> = emptyList(),
    val expenseBdt: Double = 0.0,
    val expenseNote: String = "",
    val reminderEnabled: Boolean = false,
    val linkedJourneyId: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val hasLocation: Boolean get() = latitude != null && longitude != null
    val hasStructuredData: Boolean
        get() = areaVillage.isNotBlank() || personMet.isNotBlank() ||
            keyObservation.isNotBlank() || actionItem.isNotBlank()
    val hasContent: Boolean
        get() = notes.isNotBlank() || hasStructuredData || photoPaths.isNotEmpty() ||
            videoPaths.isNotEmpty() || hasLocation || expenseBdt > 0.0 || people.isNotEmpty()
    val isFieldFocused: Boolean
        get() = title.contains("field", ignoreCase = true) ||
            title.contains("market", ignoreCase = true) ||
            title.contains("presentation", ignoreCase = true) ||
            title.contains("tour", ignoreCase = true)
    val timeRangeLabel: String get() = "$startTimeLabel – $endTimeLabel"
}

enum class WalkStopKind {
    AUTO,
    MANUAL,
    PAUSE;

    companion object {
        fun fromName(raw: String): WalkStopKind {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AUTO
        }
    }
}

data class WalkPoint(
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long,
    val accuracy: Float = 0f,
    val speedMps: Float = 0f,
    val mode: String = "WALK" // "WALK", "HALT", "TRANSIT"
)

data class WalkStop(
    val id: String,
    val kind: WalkStopKind = WalkStopKind.AUTO,
    val placeName: String,
    val latitude: Double,
    val longitude: Double,
    val arrivedAt: Long,
    val departedAt: Long = arrivedAt,
    val durationSec: Long = 0L,
    val note: String = "",
    val stepsAtStop: Int = 0,
    val distanceKmAtStop: Double = 0.0
)

data class WalkSession(
    val id: String,
    val title: String,
    val steps: Int,
    val distanceKm: Double,
    val durationSec: Long,
    val calories: Int,
    val startedAt: Long,
    val endedAt: Long,
    val routePoints: List<WalkPoint> = emptyList(),
    val stops: List<WalkStop> = emptyList(),
    val snapshotPath: String? = null,
    val sensorSource: String = "STEP_COUNTER",
    val avgPaceMinPerKm: Double = 0.0,
    val startPlaceName: String = "",
    val endPlaceName: String = "",
    val totalHaltSec: Long = 0L,
    val farthestDistanceKm: Double = 0.0,
    val farthestPlaceName: String = "",
    val pdfPath: String? = null,
    val districtsVisited: List<String> = emptyList()
) {
    val movingTimeSec: Long get() = (durationSec - totalHaltSec).coerceAtLeast(0L)
    val longestHaltStop: WalkStop? get() = stops.maxByOrNull { it.durationSec }
    val haltsOverOneMinuteCount: Int get() = stops.count { it.durationSec >= 60L }
}


