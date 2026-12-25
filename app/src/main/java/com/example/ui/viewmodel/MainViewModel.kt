package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.PerfectMemoryApp
import com.example.data.local.LearnedWordEntity
import com.example.data.model.AppLanguage
import com.example.data.model.AppSettings
import com.example.data.model.DownloadProgressState
import com.example.data.model.GitHubReleaseInfo
import com.example.data.model.Journey
import com.example.data.model.JourneyNode
import com.example.data.model.MapPin
import com.example.data.model.MediaItem
import com.example.data.model.MemoryEntry
import com.example.data.model.Notebook
import com.example.data.model.StorageStats
import com.example.data.model.UpdateCheckState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as PerfectMemoryApp).container
    private val repo = container.repository
    private val prefs = container.preferences
    private val backupService = container.backupService
    val updateService = container.gitHubUpdateService
    val audioRecorder = container.audioRecorder
    val audioPlayer = container.audioPlayer

    val notebooks: StateFlow<List<Notebook>> = repo.notebooksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allEntries: StateFlow<List<MemoryEntry>> = repo.entriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val photos: StateFlow<List<MediaItem>> = repo.photosFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val videos: StateFlow<List<MediaItem>> = repo.videosFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mapPins: StateFlow<List<MapPin>> = repo.mapPinsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val journeys: StateFlow<List<Journey>> = repo.journeysFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val learnedWords: StateFlow<List<LearnedWordEntity>> = repo.learnedWordsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _storageStats = MutableStateFlow(StorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _updateCheckState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val updateCheckState: StateFlow<UpdateCheckState> = _updateCheckState.asStateFlow()

    private val _activeUpdatePopup = MutableStateFlow<GitHubReleaseInfo?>(null)
    val activeUpdatePopup: StateFlow<GitHubReleaseInfo?> = _activeUpdatePopup.asStateFlow()

    private val _downloadState = MutableStateFlow<DownloadProgressState>(DownloadProgressState.Idle)
    val downloadState: StateFlow<DownloadProgressState> = _downloadState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isImportingMedia = MutableStateFlow(false)
    val isImportingMedia: StateFlow<Boolean> = _isImportingMedia.asStateFlow()

    val currentAppVersion: String = BuildConfig.VERSION_NAME

    val allTags: StateFlow<List<String>> = allEntries
        .combine(_searchQuery) { entries, _ ->
            entries.flatMap { it.tags }.distinct().take(20)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedPlaces: StateFlow<List<String>> = combine(allEntries, mapPins) { entries, pins ->
        (entries.mapNotNull { it.locationName } + pins.map { it.placeName })
            .filter { it.isNotBlank() }
            .distinct()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredEntries: StateFlow<List<MemoryEntry>> = combine(
        allEntries,
        notebooks,
        _searchQuery
    ) { entries, nbs, query ->
        val nbTitleById = nbs.associate { it.id to it.title.lowercase() }
        val q = query.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else entries.filter { entry ->
            entry.title.lowercase().contains(q) ||
                entry.previewText.lowercase().contains(q) ||
                entry.tags.any { it.lowercase().contains(q) } ||
                (entry.locationName?.lowercase()?.contains(q) == true) ||
                (nbTitleById[entry.notebookId]?.contains(q) == true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        refreshStorageStats()
        viewModelScope.launch {
            val s = prefs.settingsFlow.first()
            if (s.autoCheckUpdates) {
                checkForUpdates(silent = true)
            }
        }
    }

    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun clearToast() { _toastMessage.value = null }
    fun showToast(message: String) { _toastMessage.value = message }

    fun toggleDarkTheme(isDark: Boolean) {
        viewModelScope.launch { prefs.setDarkTheme(isDark) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { prefs.setLanguage(language) }
    }

    fun saveNotebook(title: String, subtitle: String, coverHex: String, iconName: String, existingId: String? = null) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repo.saveNotebook(title, subtitle, coverHex, iconName, existingId)
            refreshStorageStats()
            _toastMessage.value = if (existingId == null) "Created \"$title\"" else "Updated \"$title\""
        }
    }

    fun deleteNotebook(id: String) {
        viewModelScope.launch {
            repo.deleteNotebook(id)
            refreshStorageStats()
            _toastMessage.value = "Notebook deleted"
        }
    }

    fun saveMemoryEntry(entry: MemoryEntry, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repo.saveMemoryEntry(entry)
            refreshStorageStats()
            _toastMessage.value = "Entry saved"
            onSaved()
        }
    }

    fun toggleFavorite(entry: MemoryEntry) {
        viewModelScope.launch { repo.toggleFavorite(entry.id, entry.isFavorite) }
    }

    fun deleteMemory(entryId: String) {
        viewModelScope.launch {
            repo.deleteMemory(entryId)
            refreshStorageStats()
            _toastMessage.value = "Entry deleted"
        }
    }

    // Real Photos & Videos Timeline actions
    fun importPhotos(uris: List<Uri>, notebookId: String? = null) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isImportingMedia.value = true
            repo.importPhotos(uris, notebookId)
                .onSuccess { count ->
                    refreshStorageStats()
                    _toastMessage.value = "Saved $count ${if (count == 1) "photo" else "photos"} offline"
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to import photo" }
            _isImportingMedia.value = false
        }
    }

    fun importVideos(uris: List<Uri>, notebookId: String? = null) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isImportingMedia.value = true
            repo.importVideos(uris, notebookId)
                .onSuccess { count ->
                    refreshStorageStats()
                    _toastMessage.value = "Saved $count ${if (count == 1) "video" else "videos"} offline"
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to import video" }
            _isImportingMedia.value = false
        }
    }

    fun updateMediaItemMeta(item: MediaItem, caption: String, locationName: String?, notebookId: String?) {
        viewModelScope.launch {
            repo.updateMediaItemMeta(item, caption, locationName, notebookId)
            _toastMessage.value = "Details updated"
        }
    }

    fun deleteMediaItem(item: MediaItem) {
        viewModelScope.launch {
            repo.deleteMediaItem(item)
            refreshStorageStats()
            _toastMessage.value = "Removed from device storage"
        }
    }

    // Real Map Pins
    fun saveMapPin(
        title: String,
        note: String,
        placeName: String,
        latitude: Double,
        longitude: Double,
        notebookId: String? = null,
        existingId: String? = null
    ) {
        viewModelScope.launch {
            repo.saveMapPin(title, note, placeName, latitude, longitude, notebookId, existingId)
            refreshStorageStats()
            _toastMessage.value = if (existingId == null) "Pin saved" else "Pin updated"
        }
    }

    fun deleteMapPin(pinId: String) {
        viewModelScope.launch {
            repo.deleteMapPin(pinId)
            refreshStorageStats()
            _toastMessage.value = "Pin removed"
        }
    }

    // Journal Tree CRUD
    fun saveJourney(
        title: String,
        subtitle: String,
        startLabel: String,
        destinationLabel: String,
        coverHex: String,
        existingId: String? = null,
        onSaved: (Journey) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repo.saveJourney(title, subtitle, startLabel, destinationLabel, coverHex, existingId = existingId)
            refreshStorageStats()
            _toastMessage.value = if (existingId == null) "Created \"${saved.title}\"" else "Updated \"${saved.title}\""
            onSaved(saved)
        }
    }

    fun deleteJourney(journeyId: String) {
        viewModelScope.launch {
            repo.deleteJourney(journeyId)
            refreshStorageStats()
            _toastMessage.value = "Journey deleted"
        }
    }

    fun saveJourneyNode(node: JourneyNode) {
        viewModelScope.launch {
            repo.saveJourneyNode(node)
            refreshStorageStats()
            _toastMessage.value = "Stop saved"
        }
    }

    fun deleteJourneyNode(nodeId: String) {
        viewModelScope.launch {
            repo.deleteJourneyNode(nodeId)
            refreshStorageStats()
            _toastMessage.value = "Stop removed"
        }
    }

    fun reorderJourneyNodes(orderedIds: List<String>) {
        viewModelScope.launch { repo.reorderJourneyNodes(orderedIds) }
    }

    suspend fun copyMediaFileForEditor(uri: Uri, isVideo: Boolean): Result<String> {
        return repo.copyMediaFileForEditor(uri, isVideo)
    }

    fun refreshStorageStats() {
        viewModelScope.launch { _storageStats.value = repo.computeStorageStats() }
    }

    // Backup & Restore
    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            backupService.exportToUri(uri)
                .onSuccess { _toastMessage.value = it }
                .onFailure { _toastMessage.value = "Export failed: ${it.localizedMessage}" }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            backupService.importFromUri(uri)
                .onSuccess { res ->
                    refreshStorageStats()
                    _toastMessage.value = "Restored ${res.notebooksImported} notebooks, ${res.mediaItemsImported} media, ${res.pinsImported} pins"
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Import failed" }
        }
    }

    // Real GitHub Releases Auto-Update (jadidvau/My-Memory-)
    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch { prefs.setAutoCheckUpdates(enabled) }
    }

    fun saveGitHubRepo(owner: String, repoName: String) {
        viewModelScope.launch {
            prefs.setGitHubRepository(owner, repoName)
        }
    }

    fun checkForUpdates(silent: Boolean = false, forceRefresh: Boolean = false) {
        viewModelScope.launch {
            if (!silent) _updateCheckState.value = UpdateCheckState.Checking
            val s = prefs.settingsFlow.first()
            val result = updateService.checkLatestRelease(
                owner = s.gitHubOwner,
                repo = s.gitHubRepo,
                currentVersion = currentAppVersion,
                forceRefresh = forceRefresh
            )

            result.onSuccess { check ->
                if (!check.fromCache) {
                    prefs.setLastUpdateCheck(check.checkedAtMs)
                }
                val release = check.release
                if (release != null && check.hasNewerVersion) {
                    _updateCheckState.value = UpdateCheckState.UpdateAvailable(release)
                    _activeUpdatePopup.value = release
                    _downloadState.value = DownloadProgressState.Idle
                } else {
                    _updateCheckState.value = UpdateCheckState.UpToDate(currentAppVersion, check.checkedAtMs)
                    if (!silent) {
                        _toastMessage.value = if (check.fromCache) {
                            "Up to date (v$currentAppVersion, cached)"
                        } else {
                            "Up to date (v$currentAppVersion)"
                        }
                    }
                }
            }.onFailure { err ->
                if (!silent) {
                    val msg = err.localizedMessage ?: "Could not check for updates."
                    _updateCheckState.value = UpdateCheckState.Error(msg)
                    _toastMessage.value = msg
                } else {
                    _updateCheckState.value = UpdateCheckState.Idle
                }
            }
        }
    }

    fun dismissUpdatePopup() {
        _activeUpdatePopup.value = null
        if (_downloadState.value is DownloadProgressState.Downloading) {
            _downloadState.value = DownloadProgressState.Idle
        }
    }

    fun startUpdateDownload() {
        val release = _activeUpdatePopup.value ?: return
        viewModelScope.launch {
            updateService.downloadReleaseApk(getApplication(), release, currentAppVersion).collect { progress ->
                _downloadState.value = progress
            }
        }
    }

    fun installDownloadedUpdate(filePath: String?) {
        val release = _activeUpdatePopup.value ?: return
        updateService.triggerInstall(getApplication(), release, filePath)
            .onSuccess { _toastMessage.value = it }
            .onFailure { _toastMessage.value = "Install failed: ${it.localizedMessage}" }
    }

    override fun onCleared() {
        super.onCleared()
        audioRecorder.stopAndDiscard()
        audioPlayer.stop()
    }
}
