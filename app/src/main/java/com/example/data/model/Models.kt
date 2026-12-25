package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.ui.graphics.vector.ImageVector

enum class BlockType {
    TEXT,
    PHOTO,
    VIDEO,
    AUDIO
}

enum class NotebookIconType(val label: String, val icon: ImageVector) {
    SCHOOL("Campus", Icons.Rounded.School),
    EXPLORE("Tours", Icons.Rounded.Explore),
    MOUNTAIN("Hills", Icons.Rounded.Terrain),
    FLIGHT("Flights", Icons.Rounded.FlightTakeoff),
    CAFE("Adda", Icons.Rounded.LocalCafe),
    CAMERA("Frames", Icons.Rounded.CameraAlt),
    BOOK("Diary", Icons.Rounded.MenuBook),
    MUSIC("Music", Icons.Rounded.MusicNote),
    HEART("Moments", Icons.Rounded.Favorite),
    STORIES("Stories", Icons.Rounded.AutoStories);

    companion object {
        fun fromName(name: String): NotebookIconType {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: BOOK
        }
    }
}

data class MoodOption(
    val id: String,
    val emoji: String,
    val label: String,
    val labelBn: String
)

val AvailableMoods = listOf(
    MoodOption("joy", "✨", "Grateful", "কৃতজ্ঞ"),
    MoodOption("happy", "😊", "Joyful", "আনন্দিত"),
    MoodOption("nostalgic", "🌙", "Nostalgic", "স্মৃতিকাতর"),
    MoodOption("adventurous", "🏔️", "Wanderlust", "ভ্রমণপিয়াসী"),
    MoodOption("cozy", "☕", "Cozy", "আড্ডার মুড"),
    MoodOption("rainy", "🌧️", "Rainy", "বৃষ্টিবিলাস"),
    MoodOption("proud", "🎓", "Proud", "গর্বিত"),
    MoodOption("calm", "🍃", "Peaceful", "প্রশান্ত")
)

fun moodById(id: String): MoodOption {
    return AvailableMoods.firstOrNull { it.id == id } ?: AvailableMoods.first()
}

data class WeatherOption(
    val id: String,
    val emoji: String,
    val label: String
)

val AvailableWeathers = listOf(
    WeatherOption("sunny", "☀️", "Golden Hour"),
    WeatherOption("rainy", "🌧️", "Monsoon Rain"),
    WeatherOption("cloudy", "☁️", "Cloudy"),
    WeatherOption("misty", "🌫️", "Misty Hills"),
    WeatherOption("breezy", "🍃", "Breezy"),
    WeatherOption("night", "🌌", "Starry Night")
)

data class Notebook(
    val id: String,
    val title: String,
    val subtitle: String,
    val coverHex: String,
    val iconName: String,
    val createdAt: Long,
    val sortOrder: Int = 0,
    val entryCount: Int = 0,
    val favoriteCount: Int = 0,
    val lastUpdatedAt: Long = createdAt
)

data class MediaBlock(
    val id: String,
    val entryId: String,
    val type: BlockType,
    val content: String, // For TEXT: body text. For media: local file path, content URI, or "drawable:<name>"
    val caption: String = "",
    val isPolaroid: Boolean = true,
    val durationMs: Long = 0L,
    val waveformData: String = "", // Comma-separated normalized amplitudes 0..1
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
    val paperStyle: String = "DOTTED", // DOTTED or RULED
    val blocks: List<MediaBlock> = emptyList()
) {
    val previewText: String
        get() = blocks.firstOrNull { it.type == BlockType.TEXT && it.content.isNotBlank() }?.content.orEmpty()

    val heroPhotoRef: String?
        get() = blocks.firstOrNull { it.type == BlockType.PHOTO && it.content.isNotBlank() }?.content

    val hasLocation: Boolean
        get() = latitude != null && longitude != null
}

data class StorageStats(
    val notebookCount: Int = 0,
    val entryCount: Int = 0,
    val photoCount: Int = 0,
    val videoCount: Int = 0,
    val audioCount: Int = 0,
    val mappedCount: Int = 0,
    val dbBytes: Long = 0L,
    val mediaBytes: Long = 0L
) {
    val totalBytes: Long get() = dbBytes + mediaBytes
}

enum class SuggestionKind {
    PHRASE,
    LEARNED_WORD,
    LOCATION,
    TAG,
    TEMPLATE,
    MOOD
}

data class SmartSuggestion(
    val id: String,
    val displayText: String,
    val insertText: String,
    val kind: SuggestionKind,
    val badge: String? = null,
    val triggerMoodId: String? = null,
    val triggerTag: String? = null,
    val triggerWeather: String? = null,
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
    val apkSizeBytes: Long,
    val isSimulatedPreview: Boolean = false
)

sealed class UpdateCheckState {
    data object Idle : UpdateCheckState()
    data object Checking : UpdateCheckState()
    data class UpToDate(val checkedVersion: String, val checkedAt: Long) : UpdateCheckState()
    data class UpdateAvailable(val release: GitHubReleaseInfo) : UpdateCheckState()
    data class Error(val message: String) : UpdateCheckState()
}

sealed class DownloadProgressState {
    data object Idle : DownloadProgressState()
    data class Downloading(
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val progressFraction: Float
    ) : DownloadProgressState()
    data class ReadyToInstall(
        val filePath: String,
        val fileName: String,
        val isSimulated: Boolean,
        val message: String
    ) : DownloadProgressState()
    data class Failed(val message: String) : DownloadProgressState()
}

data class AppSettings(
    val isDarkTheme: Boolean = true,
    val gitHubOwner: String = "perfect-memory-app",
    val gitHubRepo: String = "perfect-memory-android",
    val autoCheckUpdates: Boolean = true,
    val lastUpdateCheckMs: Long = 0L,
    val cloudSyncEnabled: Boolean = false
)
