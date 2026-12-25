package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.PerfectMemoryApp
import com.example.data.local.LearnedWordEntity
import com.example.data.model.AppSettings
import com.example.data.model.DownloadProgressState
import com.example.data.model.GitHubReleaseInfo
import com.example.data.model.MemoryEntry
import com.example.data.model.Notebook
import com.example.data.model.StorageStats
import com.example.data.model.UpdateCheckState
import com.example.ui.components.DateFormatters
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

    val learnedWords: StateFlow<List<LearnedWordEntity>> = repo.learnedWordsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeFilterTag = MutableStateFlow<String?>(null)
    val activeFilterTag: StateFlow<String?> = _activeFilterTag.asStateFlow()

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

    private val _sparkleEvent = MutableStateFlow(0L)
    val sparkleEvent: StateFlow<Long> = _sparkleEvent.asStateFlow()

    val currentAppVersion: String = BuildConfig.VERSION_NAME

    val throwbackEntry: StateFlow<MemoryEntry?> = allEntries
        .combine(_searchQuery) { entries, _ ->
            if (entries.isEmpty()) return@combine null
            entries.firstOrNull { DateFormatters.isSameMonthAndDay(it.createdAt) }
                ?: entries.firstOrNull { it.isFavorite }
                ?: entries.first()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allTags: StateFlow<List<String>> = allEntries
        .combine(_activeFilterTag) { entries, _ ->
            val dynamic = entries.flatMap { it.tags }
            (dynamic + listOf("#Campus", "#Tour", "#Friends", "#Hangout")).distinct().take(12)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf("#Campus", "#Tour", "#Friends", "#Hangout"))

    val savedPlaces: StateFlow<List<String>> = allEntries
        .combine(_searchQuery) { entries, _ ->
            entries.mapNotNull { it.locationName?.takeIf { n -> n.isNotBlank() } }.distinct()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredEntries: StateFlow<List<MemoryEntry>> = combine(
        allEntries,
        notebooks,
        _searchQuery,
        _activeFilterTag
    ) { entries, nbs, query, tag ->
        val nbTitleById = nbs.associate { it.id to it.title.lowercase() }
        val q = query.trim().lowercase()
        entries.filter { entry ->
            val matchesTag = tag == null || entry.tags.any { it.equals(tag, ignoreCase = true) }
            val matchesQuery = q.isEmpty() ||
                entry.title.lowercase().contains(q) ||
                entry.previewText.lowercase().contains(q) ||
                entry.tags.any { it.lowercase().contains(q) } ||
                (entry.locationName?.lowercase()?.contains(q) == true) ||
                (nbTitleById[entry.notebookId]?.contains(q) == true)
            matchesTag && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mappedEntries: StateFlow<List<MemoryEntry>> = allEntries
        .combine(_searchQuery) { entries, _ ->
            entries.filter { it.hasLocation }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        refreshStorageStats()
        viewModelScope.launch {
            val s = prefs.settingsFlow.first()
            if (s.autoCheckUpdates) {
                checkForUpdates(silent = true)
            }
        }
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun toggleFilterTag(tag: String?) {
        _activeFilterTag.value = if (_activeFilterTag.value == tag) null else tag
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun toggleDarkTheme(isDark: Boolean) {
        viewModelScope.launch {
            prefs.setDarkTheme(isDark)
        }
    }

    fun saveNotebook(
        title: String,
        subtitle: String,
        coverHex: String,
        iconName: String,
        existingId: String? = null
    ) {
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
            _toastMessage.value = "Notebook removed."
        }
    }

    fun saveMemoryEntry(entry: MemoryEntry, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repo.saveMemoryEntry(entry)
            refreshStorageStats()
            _sparkleEvent.value = System.currentTimeMillis()
            _toastMessage.value = "Memory preserved in your journal ✨"
            onSaved()
        }
    }

    fun toggleFavorite(entry: MemoryEntry) {
        viewModelScope.launch {
            repo.toggleFavorite(entry.id, entry.isFavorite)
        }
    }

    fun deleteMemory(entryId: String) {
        viewModelScope.launch {
            repo.deleteMemory(entryId)
            refreshStorageStats()
            _toastMessage.value = "Page removed from notebook."
        }
    }

    suspend fun copyMediaToLocal(uri: Uri, extension: String): Result<String> {
        return repo.copyMediaToLocal(uri, extension)
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            _storageStats.value = repo.computeStorageStats()
        }
    }

    // Backup & Restore
    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val result = backupService.exportToUri(uri)
            result.onSuccess { msg -> _toastMessage.value = msg }
                .onFailure { err -> _toastMessage.value = "Export failed: ${err.localizedMessage}" }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            val result = backupService.importFromUri(uri)
            result.onSuccess { res ->
                refreshStorageStats()
                _toastMessage.value = "Restored ${res.notebooksImported} notebooks & ${res.entriesImported} memories."
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to import backup."
            }
        }
    }

    // GitHub Smart Auto-Update
    fun updateGitHubRepo(owner: String, repoName: String) {
        viewModelScope.launch {
            prefs.setGitHubRepository(owner, repoName)
            _toastMessage.value = "Saved repository: $owner/$repoName"
        }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setAutoCheckUpdates(enabled)
        }
    }

    fun checkForUpdates(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) _updateCheckState.value = UpdateCheckState.Checking
            val s = prefs.settingsFlow.first()
            val result = updateService.checkLatestRelease(s.gitHubOwner, s.gitHubRepo, currentAppVersion)
            val now = System.currentTimeMillis()
            prefs.setLastUpdateCheck(now)

            result.onSuccess { (release, hasNewer) ->
                if (release != null && hasNewer) {
                    _updateCheckState.value = UpdateCheckState.UpdateAvailable(release)
                    _activeUpdatePopup.value = release
                    _downloadState.value = DownloadProgressState.Idle
                } else {
                    _updateCheckState.value = UpdateCheckState.UpToDate(currentAppVersion, now)
                    if (!silent) _toastMessage.value = "You're on the latest version (v$currentAppVersion)."
                }
            }.onFailure { err ->
                if (!silent) {
                    val msg = err.localizedMessage ?: "Could not check GitHub Releases."
                    _updateCheckState.value = UpdateCheckState.Error(msg)
                    _toastMessage.value = msg
                }
            }
        }
    }

    fun previewUpdatePopup() {
        val preview = updateService.buildPreviewRelease()
        _downloadState.value = DownloadProgressState.Idle
        _activeUpdatePopup.value = preview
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
            updateService.downloadReleaseApk(getApplication(), release).collect { progress ->
                _downloadState.value = progress
            }
        }
    }

    fun installDownloadedUpdate(filePath: String?) {
        val release = _activeUpdatePopup.value ?: return
        val result = updateService.triggerInstall(getApplication(), release, filePath)
        result.onSuccess { msg ->
            _toastMessage.value = msg
            if (release.isSimulatedPreview) {
                _activeUpdatePopup.value = null
                _downloadState.value = DownloadProgressState.Idle
            }
        }.onFailure { err ->
            _toastMessage.value = "Install hook failed: ${err.localizedMessage}"
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioRecorder.stopAndDiscard()
        audioPlayer.stop()
    }
}
