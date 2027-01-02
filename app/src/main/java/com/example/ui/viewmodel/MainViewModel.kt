package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.PerfectMemoryApp
import com.example.data.local.LearnedWordEntity
import com.example.data.model.AppLanguage
import com.example.data.model.AppSettings
import com.example.data.model.AppThemeId
import com.example.data.model.FieldSession
import com.example.data.model.GitHubReleaseInfo
import com.example.data.model.Journey
import com.example.data.model.JourneyNode
import com.example.data.model.MapPin
import com.example.data.model.MediaItem
import com.example.data.model.MemoryEntry
import com.example.data.model.Notebook
import com.example.data.model.StorageStats
import com.example.data.model.TripExpense
import com.example.data.model.UpdateCheckState
import com.example.data.model.WalkSession
import com.example.data.service.BookPdfCompiler
import com.example.data.service.CloudConnectorConfig
import com.example.data.service.FieldReminderScheduler
import com.example.data.service.FieldWalkTrackingStateHolder
import com.example.data.service.LfeScheduleTemplate
import com.example.data.service.LiveWeather
import com.example.data.service.LocationHelper
import com.example.data.service.PdfBookExporter
import com.example.data.service.WalkRecapGenerator
import com.example.data.service.WalkSnapshotGenerator
import com.example.data.service.WalkTrackingState
import com.example.data.service.WeatherService
import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlinx.coroutines.flow.SharedFlow
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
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
    private val cloudConnector = container.cloudBackupConnector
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

    val fieldSessions: StateFlow<List<FieldSession>> = repo.fieldSessionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val walkSessions: StateFlow<List<WalkSession>> = repo.walkSessionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val walkTrackingState: StateFlow<WalkTrackingState> = FieldWalkTrackingStateHolder.state
    val completedWalkEvent: SharedFlow<WalkSession> = FieldWalkTrackingStateHolder.completedWalk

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

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isImportingMedia = MutableStateFlow(false)
    val isImportingMedia: StateFlow<Boolean> = _isImportingMedia.asStateFlow()

    val liveWeather: StateFlow<LiveWeather?> = prefs.cachedWeatherFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _isRefreshingWeather = MutableStateFlow(false)
    val isRefreshingWeather: StateFlow<Boolean> = _isRefreshingWeather.asStateFlow()

    val cloudConfig: StateFlow<CloudConnectorConfig> = prefs.cloudConfigFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CloudConnectorConfig())

    private val _cloudSyncProgress = MutableStateFlow<Float?>(null)
    val cloudSyncProgress: StateFlow<Float?> = _cloudSyncProgress.asStateFlow()

    private val _cloudStatusMessage = MutableStateFlow<String?>(null)
    val cloudStatusMessage: StateFlow<String?> = _cloudStatusMessage.asStateFlow()

    private val _isGeneratingWalkRecap = MutableStateFlow(false)
    val isGeneratingWalkRecap: StateFlow<Boolean> = _isGeneratingWalkRecap.asStateFlow()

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

    val allPeople: StateFlow<List<String>> = combine(allEntries, photos, videos, journeys, fieldSessions) { entries, ph, vd, jrns, fss ->
        buildList {
            entries.forEach { addAll(it.people) }
            ph.forEach { addAll(it.people) }
            vd.forEach { addAll(it.people) }
            jrns.forEach { j ->
                j.nodes.forEach { addAll(it.people) }
                j.expenses.forEach { if (it.payerName.isNotBlank()) add(it.payerName.trim()) }
            }
            fss.forEach { s ->
                addAll(s.people)
                if (s.personMet.isNotBlank()) add(s.personMet.trim())
            }
        }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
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
                entry.people.any { it.lowercase().contains(q) } ||
                (entry.locationName?.lowercase()?.contains(q) == true) ||
                (nbTitleById[entry.notebookId]?.contains(q) == true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredMedia: StateFlow<List<MediaItem>> = combine(photos, videos, _searchQuery) { ph, vd, query ->
        val q = query.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else (ph + vd).filter { item ->
            item.caption.lowercase().contains(q) ||
                (item.locationName?.lowercase()?.contains(q) == true) ||
                item.people.any { it.lowercase().contains(q) }
        }.sortedByDescending { it.takenAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredJourneyNodes: StateFlow<List<Pair<Journey, JourneyNode>>> = combine(journeys, _searchQuery) { jrns, query ->
        val q = query.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else jrns.flatMap { j ->
            j.nodes.filter { n ->
                n.title.lowercase().contains(q) ||
                    n.placeName.lowercase().contains(q) ||
                    n.notes.lowercase().contains(q) ||
                    n.people.any { it.lowercase().contains(q) }
            }.map { j to it }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        init {
        refreshStorageStats()
        viewModelScope.launch {
            val s = prefs.settingsFlow.first()
            if (s.autoCheckUpdates) {
                checkForUpdates(silent = true)
            }
            refreshLiveWeather(force = false)
        }
    }

    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun clearToast() { _toastMessage.value = null }
    fun showToast(message: String) { _toastMessage.value = message }

    fun toggleDarkTheme(isDark: Boolean) {
        viewModelScope.launch { prefs.setDarkTheme(isDark) }
    }

    fun setThemeId(themeId: AppThemeId) {
        viewModelScope.launch { prefs.setThemeId(themeId) }
    }

    fun cycleTheme() {
        val next = settings.value.themeId.next()
        viewModelScope.launch { prefs.setThemeId(next) }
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

    fun updateMediaItemMeta(
        item: MediaItem,
        caption: String,
        locationName: String?,
        notebookId: String?,
        people: List<String> = item.people
    ) {
        viewModelScope.launch {
            repo.updateMediaItemMeta(item, caption, locationName, notebookId, people)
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

    fun saveTripExpense(expense: TripExpense) {
        viewModelScope.launch {
            repo.saveTripExpense(expense)
            _toastMessage.value = "Expense saved"
        }
    }

    fun deleteTripExpense(expenseId: String) {
        viewModelScope.launch {
            repo.deleteTripExpense(expenseId)
            _toastMessage.value = "Expense removed"
        }
    }

    fun exportNotebookPdf(notebook: Notebook, entries: List<MemoryEntry>, isBangla: Boolean, shareTitle: String, errorMsg: String) {
        viewModelScope.launch {
            _toastMessage.value = if (isBangla) "PDF বই তৈরি হচ্ছে…" else "Preparing PDF book…"
            PdfBookExporter.exportNotebookPdf(getApplication(), notebook, entries, isBangla)
                .onSuccess { file ->
                    PdfBookExporter.sharePdfFile(getApplication(), file, shareTitle)
                        .onFailure { _toastMessage.value = errorMsg }
                }
                .onFailure { _toastMessage.value = errorMsg }
        }
    }

    fun exportJourneyPdf(journey: Journey, isBangla: Boolean, shareTitle: String, errorMsg: String) {
        viewModelScope.launch {
            _toastMessage.value = if (isBangla) "PDF বই তৈরি হচ্ছে…" else "Preparing PDF book…"
            PdfBookExporter.exportJourneyPdf(getApplication(), journey, isBangla)
                .onSuccess { file ->
                    PdfBookExporter.sharePdfFile(getApplication(), file, shareTitle)
                        .onFailure { _toastMessage.value = errorMsg }
                }
                .onFailure { _toastMessage.value = errorMsg }
        }
    }

    // LFE 201 Field Visit Companion actions
    fun loadLfeTemplate() {
        viewModelScope.launch {
            val count = repo.loadLfeTemplateIfEmpty()
            if (count > 0) {
                _toastMessage.value = "Loaded 12-day AU LFE 201 schedule ($count sessions)"
            }
        }
    }

    fun resetLfeSchedule() {
        viewModelScope.launch {
            val current = fieldSessions.value
            current.filter { it.reminderEnabled }.forEach {
                FieldReminderScheduler.cancelReminder(getApplication(), it.id)
            }
            val count = repo.resetLfeSchedule()
            _toastMessage.value = "Reset LFE 201 schedule ($count sessions)"
        }
    }

    fun saveFieldSession(session: FieldSession) {
        viewModelScope.launch {
            repo.saveFieldSession(session)
            if (session.reminderEnabled) {
                FieldReminderScheduler.scheduleReminder(getApplication(), session)
            } else {
                FieldReminderScheduler.cancelReminder(getApplication(), session.id)
            }
            _toastMessage.value = "Session saved"
        }
    }

    fun toggleFieldSessionCompleted(sessionId: String, completed: Boolean) {
        viewModelScope.launch {
            repo.toggleFieldSessionCompleted(sessionId, completed)
        }
    }

    fun toggleFieldSessionReminder(session: FieldSession, enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                val scheduled = FieldReminderScheduler.scheduleReminder(getApplication(), session)
                repo.setFieldSessionReminder(session.id, true)
                _toastMessage.value = if (scheduled) {
                    "Reminder set 10 min before ${session.startTimeLabel}"
                } else {
                    "Reminder saved (session start time has passed)"
                }
            } else {
                FieldReminderScheduler.cancelReminder(getApplication(), session.id)
                repo.setFieldSessionReminder(session.id, false)
                _toastMessage.value = "Reminder turned off"
            }
        }
    }

    fun createOrOpenJourneyFromLfe(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val journey = repo.createJourneyFromLfeSchedule()
            refreshStorageStats()
            onReady(journey.id)
        }
    }

    fun exportFieldDayPdf(
        dayNumber: Int,
        dayLabel: String,
        daySessions: List<FieldSession>,
        isBangla: Boolean,
        shareTitle: String,
        errorMsg: String
    ) {
        viewModelScope.launch {
            _toastMessage.value = if (isBangla) "দিনের PDF রিপোর্ট তৈরি হচ্ছে…" else "Preparing Day $dayNumber PDF report…"
            PdfBookExporter.exportFieldDayReportPdf(getApplication(), dayNumber, dayLabel, daySessions, isBangla)
                .onSuccess { file ->
                    PdfBookExporter.sharePdfFile(getApplication(), file, shareTitle)
                        .onFailure { _toastMessage.value = errorMsg }
                }
                .onFailure { _toastMessage.value = errorMsg }
        }
    }

    fun exportFullLfePdf(isBangla: Boolean, shareTitle: String, errorMsg: String) {
        val list = fieldSessions.value
        if (list.isEmpty()) return
        viewModelScope.launch {
            _toastMessage.value = if (isBangla) "সম্পূর্ণ LFE PDF বই তৈরি হচ্ছে…" else "Preparing full LFE 201 PDF book…"
            PdfBookExporter.exportFullLfeBookPdf(getApplication(), list, isBangla)
                .onSuccess { file ->
                    PdfBookExporter.sharePdfFile(getApplication(), file, shareTitle)
                        .onFailure { _toastMessage.value = errorMsg }
                }
                .onFailure { _toastMessage.value = errorMsg }
        }
    }

    fun compileLfe12DayBook(
        bookTitle: String,
        authorName: String,
        themeId: AppThemeId,
        isBangla: Boolean,
        compilingMsg: String,
        shareTitle: String,
        errorMsg: String
    ) {
        val list = fieldSessions.value
        if (list.isEmpty()) return
        viewModelScope.launch {
            _toastMessage.value = compilingMsg
            val chapters = BookPdfCompiler.chaptersFromFieldSessions(list, isBangla)
            BookPdfCompiler.compileBookPdf(
                context = getApplication(),
                bookTitle = bookTitle,
                authorName = authorName,
                dateSpan = LfeScheduleTemplate.PROGRAM_DATE_SPAN,
                themeId = themeId,
                chapters = chapters,
                isBangla = isBangla,
                weatherStamp = liveWeather.value?.formatStamp(isBangla).orEmpty()
            ).onSuccess { file ->
                PdfBookExporter.sharePdfFile(getApplication(), file, shareTitle)
                    .onFailure { _toastMessage.value = errorMsg }
            }.onFailure { _toastMessage.value = errorMsg }
        }
    }

    fun compileJourneyBook(
        journey: Journey,
        bookTitle: String,
        authorName: String,
        themeId: AppThemeId,
        isBangla: Boolean,
        compilingMsg: String,
        shareTitle: String,
        errorMsg: String
    ) {
        viewModelScope.launch {
            _toastMessage.value = compilingMsg
            val chapters = BookPdfCompiler.chaptersFromJourney(journey)
            val expTotals = journey.expenses.groupBy { it.category }.mapValues { (_, list) -> list.sumOf { it.amountBdt } }
            val span = if (journey.startLabel.isNotBlank() || journey.destinationLabel.isNotBlank()) {
                "${journey.startLabel.ifBlank { "—" }} → ${journey.destinationLabel.ifBlank { "—" }}"
            } else LfeScheduleTemplate.PROGRAM_DATE_SPAN
            BookPdfCompiler.compileBookPdf(
                context = getApplication(),
                bookTitle = bookTitle,
                authorName = authorName,
                dateSpan = span,
                themeId = themeId,
                chapters = chapters,
                extraExpenses = expTotals,
                isBangla = isBangla,
                weatherStamp = liveWeather.value?.formatStamp(isBangla).orEmpty()
            ).onSuccess { file ->
                PdfBookExporter.sharePdfFile(getApplication(), file, shareTitle)
                    .onFailure { _toastMessage.value = errorMsg }
            }.onFailure { _toastMessage.value = errorMsg }
        }
    }

    suspend fun copyMediaFileForEditor(uri: Uri, isVideo: Boolean): Result<String> {
        return repo.copyMediaFileForEditor(uri, isVideo)
    }

    // Field Walk / Step Tracker actions
    fun renameWalkSession(session: WalkSession, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repo.saveWalkSession(session.copy(title = clean))
            _toastMessage.value = "Updated \"$clean\""
        }
    }

    fun deleteWalkSession(sessionId: String) {
        viewModelScope.launch {
            repo.deleteWalkSession(sessionId)
            _toastMessage.value = "Walk deleted"
        }
    }

    fun updateWalkSnapshotPath(sessionId: String, snapshotPath: String) {
        viewModelScope.launch {
            repo.updateWalkSnapshot(sessionId, snapshotPath)
        }
    }

    fun generateWalkRecapAssets(
        session: WalkSession,
        isBangla: Boolean,
        baseMapBitmap: Bitmap? = null,
        readyMsg: String? = null,
        errorMsg: String? = null,
        onDone: (posterPath: String?, pdfPath: String?) -> Unit = { _, _ -> }
    ) {
        if (_isGeneratingWalkRecap.value) {
            onDone(session.snapshotPath, session.pdfPath)
            return
        }
        viewModelScope.launch {
            _isGeneratingWalkRecap.value = true
            try {
                val app = getApplication<Application>()
                val posterPath = WalkRecapGenerator.generateDarkPosterPng(
                    context = app,
                    session = session,
                    isBangla = isBangla,
                    baseMapBitmap = baseMapBitmap
                ).getOrNull() ?: session.snapshotPath

                val pdfPath = WalkRecapGenerator.generateWalkPdfReport(
                    context = app,
                    session = session,
                    posterPath = posterPath,
                    isBangla = isBangla
                ).getOrNull() ?: session.pdfPath

                if (posterPath != null || pdfPath != null) {
                    repo.updateWalkRecapAssets(session.id, posterPath, pdfPath)
                    if (!readyMsg.isNullOrBlank()) _toastMessage.value = readyMsg
                } else if (!errorMsg.isNullOrBlank()) {
                    _toastMessage.value = errorMsg
                }
                onDone(posterPath, pdfPath)
            } catch (_: Exception) {
                if (!errorMsg.isNullOrBlank()) _toastMessage.value = errorMsg
                onDone(session.snapshotPath, session.pdfPath)
            } finally {
                _isGeneratingWalkRecap.value = false
            }
        }
    }

    fun shareWalkPosterPng(
        context: Context,
        session: WalkSession,
        isBangla: Boolean,
        chooserTitle: String,
        errorMsg: String
    ) {
        val existing = session.snapshotPath
        if (!existing.isNullOrBlank() && File(existing).exists() && existing.contains("walk_recap_")) {
            WalkRecapGenerator.shareFile(context, existing, "image/png", chooserTitle)
                .onFailure { _toastMessage.value = errorMsg }
            return
        }
        generateWalkRecapAssets(
            session = session,
            isBangla = isBangla,
            errorMsg = errorMsg
        ) { posterPath, _ ->
            if (!posterPath.isNullOrBlank()) {
                WalkRecapGenerator.shareFile(context, posterPath, "image/png", chooserTitle)
                    .onFailure { _toastMessage.value = errorMsg }
            } else {
                _toastMessage.value = errorMsg
            }
        }
    }

    fun shareWalkPdfReport(
        context: Context,
        session: WalkSession,
        isBangla: Boolean,
        chooserTitle: String,
        errorMsg: String
    ) {
        val existing = session.pdfPath
        if (!existing.isNullOrBlank() && File(existing).exists()) {
            WalkRecapGenerator.shareFile(context, existing, "application/pdf", chooserTitle)
                .onFailure { _toastMessage.value = errorMsg }
            return
        }
        generateWalkRecapAssets(
            session = session,
            isBangla = isBangla,
            errorMsg = errorMsg
        ) { _, pdfPath ->
            if (!pdfPath.isNullOrBlank()) {
                WalkRecapGenerator.shareFile(context, pdfPath, "application/pdf", chooserTitle)
                    .onFailure { _toastMessage.value = errorMsg }
            } else {
                _toastMessage.value = errorMsg
            }
        }
    }

    private suspend fun ensurePosterPath(session: WalkSession, isBangla: Boolean): String? {
        val existing = session.snapshotPath
        if (!existing.isNullOrBlank() && withContext(Dispatchers.IO) { File(existing).exists() }) {
            return existing
        }
        val generated = WalkRecapGenerator.generateDarkPosterPng(getApplication(), session, isBangla).getOrNull()
        if (generated != null) {
            repo.updateWalkRecapAssets(session.id, generated, session.pdfPath)
        }
        return generated
    }

    fun saveWalkToNotebook(session: WalkSession, notebookId: String, isBangla: Boolean, successMsg: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val snap = ensurePosterPath(session, isBangla)
            repo.saveWalkToNotebook(session, notebookId, snap, isBangla)
            refreshStorageStats()
            _toastMessage.value = successMsg
            onDone()
        }
    }

    fun saveWalkToJourney(session: WalkSession, journeyId: String, isBangla: Boolean, successMsg: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val snap = ensurePosterPath(session, isBangla)
            repo.saveWalkToJourney(session, journeyId, snap, isBangla)
            refreshStorageStats()
            _toastMessage.value = successMsg
            onDone()
        }
    }

    fun saveWalkToFieldSession(session: WalkSession, fieldSessionId: String, isBangla: Boolean, successMsg: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val snap = ensurePosterPath(session, isBangla)
            repo.saveWalkToFieldSession(session, fieldSessionId, snap, isBangla)
            _toastMessage.value = successMsg
            onDone()
        }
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

    // Live Weather (Open-Meteo, cached offline in DataStore)
    fun refreshLiveWeather(force: Boolean = true) {
        if (_isRefreshingWeather.value) return
        viewModelScope.launch {
            val cached = prefs.cachedWeatherFlow.first()
            val ageMs = System.currentTimeMillis() - (cached?.fetchedAtMs ?: 0L)
            if (!force && cached != null && ageMs < LiveWeather.CACHE_MAX_AGE_MS) {
                return@launch
            }
            _isRefreshingWeather.value = true
            try {
                val appCtx = getApplication<Application>()
                val hasLoc = ContextCompat.checkSelfPermission(appCtx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(appCtx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                val coords = if (hasLoc) {
                    LocationHelper.getLastKnownLocation(appCtx).getOrNull()?.let { it.latitude to it.longitude }
                } else null
                val (lat, lon) = coords ?: (LocationHelper.BD_CENTER_LAT to LocationHelper.BD_CENTER_LON)
                WeatherService.fetchCurrentWeather(lat, lon)
                    .onSuccess { w ->
                        prefs.saveCachedWeather(w)
                    }
                    .onFailure {
                        // Fail silently on weak/offline networks — keep cached weather visible
                    }
            } finally {
                _isRefreshingWeather.value = false
            }
        }
    }

    // Optional HTTPS Cloud Backup Connector
    fun saveCloudConnectorConfig(providerName: String, endpointUrl: String, authToken: String, savedMsg: String) {
        viewModelScope.launch {
            prefs.saveCloudConnectorConfig(providerName, endpointUrl, authToken)
            _cloudStatusMessage.value = null
            _toastMessage.value = savedMsg
        }
    }

    fun clearCloudConnectorConfig() {
        viewModelScope.launch {
            prefs.clearCloudConnectorConfig()
            _cloudStatusMessage.value = null
        }
    }

    fun testCloudConnection() {
        viewModelScope.launch {
            val cfg = prefs.cloudConfigFlow.first()
            _cloudStatusMessage.value = "Testing…"
            cloudConnector.testConnection(cfg)
                .onSuccess { msg ->
                    _cloudStatusMessage.value = msg
                    _toastMessage.value = msg
                }
                .onFailure { err ->
                    val m = err.localizedMessage ?: "Connection failed"
                    _cloudStatusMessage.value = m
                    _toastMessage.value = m
                }
        }
    }

    fun runCloudBackupNow(successMsg: String) {
        if (_cloudSyncProgress.value != null) return
        viewModelScope.launch {
            val cfg = prefs.cloudConfigFlow.first()
            _cloudSyncProgress.value = 0.05f
            _cloudStatusMessage.value = "Uploading backup…"
            cloudConnector.backupNow(cfg) { p ->
                _cloudSyncProgress.value = p
            }.onSuccess { ts ->
                prefs.setCloudLastSync(ts)
                _cloudStatusMessage.value = successMsg
                _toastMessage.value = successMsg
            }.onFailure { err ->
                val m = err.localizedMessage ?: "Cloud backup failed"
                _cloudStatusMessage.value = m
                _toastMessage.value = m
            }
            _cloudSyncProgress.value = null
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

    fun checkForUpdates(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) _updateCheckState.value = UpdateCheckState.Checking
            val s = prefs.settingsFlow.first()
            val result = updateService.checkLatestRelease(
                owner = s.gitHubOwner,
                repo = s.gitHubRepo,
                currentVersion = currentAppVersion
            )

            result.onSuccess { check ->
                prefs.setLastUpdateCheck(check.checkedAtMs)
                val release = check.release
                if (release != null && check.hasNewerVersion) {
                    _updateCheckState.value = UpdateCheckState.UpdateAvailable(release)
                    _activeUpdatePopup.value = release
                } else {
                    _updateCheckState.value = UpdateCheckState.UpToDate(currentAppVersion, check.checkedAtMs)
                    if (!silent) {
                        _toastMessage.value = "Up to date (v$currentAppVersion)"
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
    }

    fun openUpdateDownload(context: Context) {
        val release = _activeUpdatePopup.value ?: return
        _activeUpdatePopup.value = null
        updateService.openApkDownload(context, release)
            .onFailure { _toastMessage.value = it.message ?: "Unable to open browser" }
    }

    fun openReleaseNotes(context: Context) {
        val release = _activeUpdatePopup.value ?: return
        updateService.openReleaseNotes(context, release)
            .onFailure { _toastMessage.value = it.message ?: "Unable to open release notes" }
    }

    override fun onCleared() {
        super.onCleared()
        audioRecorder.stopAndDiscard()
        audioPlayer.stop()
    }
}
