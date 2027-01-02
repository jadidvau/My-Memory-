package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.FieldSessionEntity
import com.example.data.local.JourneyEntity
import com.example.data.local.JourneyNodeEntity
import com.example.data.local.LearnedWordEntity
import com.example.data.local.MapPinEntity
import com.example.data.local.MediaBlockEntity
import com.example.data.local.MediaItemEntity
import com.example.data.local.MemoryEntryEntity
import com.example.data.local.NotebookEntity
import com.example.data.local.PerfectMemoryDatabase
import com.example.data.local.TripExpenseEntity
import com.example.data.model.BlockType
import com.example.data.model.ExpenseCategory
import com.example.data.model.FieldSession
import com.example.data.model.Journey
import com.example.data.model.JourneyNode
import com.example.data.model.JourneyNodeRole
import com.example.data.model.MapPin
import com.example.data.model.MediaBlock
import com.example.data.model.MediaItem
import com.example.data.model.MediaItemType
import com.example.data.model.MemoryEntry
import com.example.data.model.Notebook
import com.example.data.model.StorageStats
import com.example.data.model.TripExpense
import com.example.data.model.WalkSession
import com.example.data.service.LfeScheduleTemplate
import com.example.data.service.LocalOnlyStorageSyncService
import com.example.data.service.LocationHelper
import com.example.data.service.MediaImportHelper
import com.example.data.service.SmartSuggestionEngine
import com.example.data.service.StorageSyncService
import com.example.data.service.WalkSnapshotGenerator
import com.example.data.service.toDomain
import com.example.data.service.toEntity
import org.json.JSONArray
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class MemoryRepository(
    private val context: Context,
    private val db: PerfectMemoryDatabase,
    val syncService: StorageSyncService = LocalOnlyStorageSyncService()
) {
    private val notebookDao = db.notebookDao()
    private val memoryDao = db.memoryDao()
    private val blockDao = db.mediaBlockDao()
    private val mediaItemDao = db.mediaItemDao()
    private val mapPinDao = db.mapPinDao()
    private val wordDao = db.learnedWordDao()
    private val journeyDao = db.journeyDao()
    private val journeyNodeDao = db.journeyNodeDao()
    private val tripExpenseDao = db.tripExpenseDao()
    private val fieldSessionDao = db.fieldSessionDao()
    private val walkSessionDao = db.walkSessionDao()

    val entriesFlow: Flow<List<MemoryEntry>> = combine(
        memoryDao.observeAll(),
        blockDao.observeAll()
    ) { entries, blocks ->
        val blocksByEntry = blocks.groupBy { it.entryId }
        entries.map { entity ->
            entity.toDomain(blocksByEntry[entity.id].orEmpty().map { it.toDomain() })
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
                lastUpdatedAt = list.maxOfOrNull { it.updatedAt } ?: nb.createdAt
            )
        }
    }

    val photosFlow: Flow<List<MediaItem>> = mediaItemDao.observeByType(MediaItemType.PHOTO.name)
        .map { list -> list.map { it.toDomain() } }

    val videosFlow: Flow<List<MediaItem>> = mediaItemDao.observeByType(MediaItemType.VIDEO.name)
        .map { list -> list.map { it.toDomain() } }

    val mapPinsFlow: Flow<List<MapPin>> = mapPinDao.observeAll()
        .map { list -> list.map { it.toDomain() } }

    val learnedWordsFlow: Flow<List<LearnedWordEntity>> = wordDao.observeTopWords()

    val journeysFlow: Flow<List<Journey>> = combine(
        journeyDao.observeAll(),
        journeyNodeDao.observeAll(),
        tripExpenseDao.observeAll()
    ) { journeys, nodes, expenses ->
        val nodesByJourney = nodes.groupBy { it.journeyId }
        val expensesByJourney = expenses.groupBy { it.journeyId }
        journeys.map { entity ->
            val sortedNodes = nodesByJourney[entity.id].orEmpty()
                .sortedWith(compareBy<JourneyNodeEntity> { it.sortOrder }.thenBy { it.arrivedAt })
                .map { it.toDomain() }
            val sortedExpenses = expensesByJourney[entity.id].orEmpty()
                .sortedByDescending { it.spentAt }
                .map { it.toDomain() }
            entity.toDomain(sortedNodes, sortedExpenses)
        }
    }

    val fieldSessionsFlow: Flow<List<FieldSession>> = fieldSessionDao.observeAll()
        .map { list -> list.map { it.toDomain() } }

    val walkSessionsFlow: Flow<List<WalkSession>> = walkSessionDao.observeAll()
        .map { list -> list.map { it.toDomain() } }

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
            title = entry.title.trim().ifBlank { "Untitled" },
            createdAt = entry.createdAt,
            updatedAt = now,
            moodId = entry.moodId,
            weatherLabel = entry.weatherLabel,
            tagsCsv = entry.tags.distinct().joinToString(","),
            isFavorite = entry.isFavorite,
            locationName = entry.locationName?.trim()?.takeIf { it.isNotBlank() },
            latitude = entry.latitude,
            longitude = entry.longitude,
            paperStyle = entry.paperStyle,
            peopleCsv = encodeCsv(entry.people)
        )
        memoryDao.upsert(entity)

        val blockEntities = entry.blocks.mapIndexed { index, block ->
            MediaBlockEntity(
                id = block.id,
                entryId = entry.id,
                type = block.type.name,
                content = block.content,
                caption = block.caption,
                durationMs = block.durationMs,
                waveformData = block.waveformData,
                sortOrder = index
            )
        }
        blockDao.replaceForEntry(entry.id, blockEntities)

        val textToLearn = buildString {
            append(entry.title).append(' ')
            entry.blocks.filter { it.type == BlockType.TEXT }.forEach {
                append(it.content).append(' ')
            }
        }
        SmartSuggestionEngine.extractWordsForLearning(textToLearn)
            .groupingBy { it }
            .eachCount()
            .forEach { (word, delta) ->
                val existing = wordDao.getWord(word)
                wordDao.upsert(
                    LearnedWordEntity(
                        word = word,
                        frequency = (existing?.frequency ?: 0) + delta,
                        lastUsedAt = now
                    )
                )
            }
    }

    suspend fun toggleFavorite(entryId: String, current: Boolean) = withContext(Dispatchers.IO) {
        memoryDao.setFavorite(entryId, !current, System.currentTimeMillis())
    }

    suspend fun deleteMemory(entryId: String) = withContext(Dispatchers.IO) {
        memoryDao.deleteById(entryId)
    }

    suspend fun importPhotos(uris: List<Uri>, notebookId: String? = null): Result<Int> = withContext(Dispatchers.IO) {
        var count = 0
        val now = System.currentTimeMillis()
        for (uri in uris) {
            val meta = MediaImportHelper.importPhoto(context, uri).getOrNull() ?: continue
            val locName = if (meta.latitude != null && meta.longitude != null) {
                LocationHelper.reverseGeocodeSafe(context, meta.latitude, meta.longitude)
            } else null
            mediaItemDao.upsert(
                MediaItemEntity(
                    id = "ph_${UUID.randomUUID().toString().take(10)}",
                    type = MediaItemType.PHOTO.name,
                    filePath = meta.filePath,
                    thumbnailPath = meta.thumbnailPath,
                    caption = "",
                    takenAt = meta.takenAt,
                    importedAt = now,
                    durationMs = 0L,
                    sizeBytes = meta.sizeBytes,
                    locationName = locName,
                    latitude = meta.latitude,
                    longitude = meta.longitude,
                    notebookId = notebookId
                )
            )
            count++
        }
        if (count > 0) Result.success(count) else Result.failure(IllegalStateException("Could not import photos."))
    }

    suspend fun importVideos(uris: List<Uri>, notebookId: String? = null): Result<Int> = withContext(Dispatchers.IO) {
        var count = 0
        val now = System.currentTimeMillis()
        for (uri in uris) {
            val meta = MediaImportHelper.importVideo(context, uri).getOrNull() ?: continue
            val locName = if (meta.latitude != null && meta.longitude != null) {
                LocationHelper.reverseGeocodeSafe(context, meta.latitude, meta.longitude)
            } else null
            mediaItemDao.upsert(
                MediaItemEntity(
                    id = "vd_${UUID.randomUUID().toString().take(10)}",
                    type = MediaItemType.VIDEO.name,
                    filePath = meta.filePath,
                    thumbnailPath = meta.thumbnailPath,
                    caption = "",
                    takenAt = meta.takenAt,
                    importedAt = now,
                    durationMs = meta.durationMs,
                    sizeBytes = meta.sizeBytes,
                    locationName = locName,
                    latitude = meta.latitude,
                    longitude = meta.longitude,
                    notebookId = notebookId
                )
            )
            count++
        }
        if (count > 0) Result.success(count) else Result.failure(IllegalStateException("Could not import videos."))
    }

    suspend fun updateMediaItemMeta(
        item: MediaItem,
        caption: String,
        locationName: String?,
        notebookId: String?,
        people: List<String> = item.people
    ) = withContext(Dispatchers.IO) {
        mediaItemDao.upsert(
            MediaItemEntity(
                id = item.id,
                type = item.type.name,
                filePath = item.filePath,
                thumbnailPath = item.thumbnailPath,
                caption = caption.trim(),
                takenAt = item.takenAt,
                importedAt = item.importedAt,
                durationMs = item.durationMs,
                sizeBytes = item.sizeBytes,
                locationName = locationName?.trim()?.takeIf { it.isNotBlank() },
                latitude = item.latitude,
                longitude = item.longitude,
                notebookId = notebookId,
                peopleCsv = encodeCsv(people)
            )
        )
    }

    suspend fun deleteMediaItem(item: MediaItem) = withContext(Dispatchers.IO) {
        mediaItemDao.deleteById(item.id)
        try {
            File(item.filePath).takeIf { it.exists() }?.delete()
            item.thumbnailPath?.takeIf { it != item.filePath }?.let { t ->
                File(t).takeIf { it.exists() }?.delete()
            }
        } catch (_: Exception) {
        }
    }

    suspend fun saveMapPin(
        title: String,
        note: String,
        placeName: String,
        latitude: Double,
        longitude: Double,
        notebookId: String? = null,
        existingId: String? = null
    ): MapPin = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val id = existingId ?: "pin_${UUID.randomUUID().toString().take(8)}"
        val resolvedPlace = placeName.trim().ifBlank {
            LocationHelper.reverseGeocodeSafe(context, latitude, longitude)
        }
        val entity = MapPinEntity(
            id = id,
            title = title.trim().ifBlank { resolvedPlace },
            note = note.trim(),
            placeName = resolvedPlace,
            latitude = latitude,
            longitude = longitude,
            createdAt = now,
            notebookId = notebookId,
            mediaItemId = null
        )
        mapPinDao.upsert(entity)
        entity.toDomain()
    }

    suspend fun deleteMapPin(pinId: String) = withContext(Dispatchers.IO) {
        mapPinDao.deleteById(pinId)
    }

    suspend fun saveJourney(
        title: String,
        subtitle: String,
        startLabel: String,
        destinationLabel: String,
        coverHex: String,
        startedAt: Long = System.currentTimeMillis(),
        existingId: String? = null
    ): Journey = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val id = existingId ?: "jrn_${UUID.randomUUID().toString().take(8)}"
        val existing = existingId?.let { journeyDao.getById(it) }
        val entity = JourneyEntity(
            id = id,
            title = title.trim().ifBlank { "Untitled Journey" },
            subtitle = subtitle.trim(),
            startLabel = startLabel.trim(),
            destinationLabel = destinationLabel.trim(),
            coverHex = coverHex,
            startedAt = existing?.startedAt ?: startedAt,
            endedAt = existing?.endedAt,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        journeyDao.upsert(entity)
        val existingNodes = journeyNodeDao.getForJourney(id).map { it.toDomain() }
        val existingExpenses = tripExpenseDao.getForJourney(id).map { it.toDomain() }
        entity.toDomain(existingNodes, existingExpenses)
    }

    suspend fun deleteJourney(journeyId: String) = withContext(Dispatchers.IO) {
        journeyDao.deleteById(journeyId)
    }

    suspend fun saveJourneyNode(node: JourneyNode): JourneyNode = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val existingCount = journeyNodeDao.countForJourney(node.journeyId)
        val entity = JourneyNodeEntity(
            id = node.id.ifBlank { "node_${UUID.randomUUID().toString().take(8)}" },
            journeyId = node.journeyId,
            role = node.role.name,
            title = node.title.trim().ifBlank { node.placeName.ifBlank { "Stop" } },
            placeName = node.placeName.trim(),
            latitude = node.latitude,
            longitude = node.longitude,
            arrivedAt = node.arrivedAt,
            departedAt = node.departedAt,
            notes = node.notes.trim(),
            moodId = node.moodId,
            photoPathsJson = encodeStringList(node.photoPaths),
            videoPathsJson = encodeStringList(node.videoPaths),
            audioPath = node.audioPath?.takeIf { it.isNotBlank() },
            audioDurationMs = node.audioDurationMs,
            audioWaveformData = node.audioWaveformData,
            sortOrder = if (node.sortOrder >= 0) node.sortOrder else existingCount,
            peopleCsv = encodeCsv(node.people)
        )
        journeyNodeDao.upsert(entity)
        // Touch parent journey updatedAt
        journeyDao.getById(node.journeyId)?.let { parent ->
            journeyDao.upsert(parent.copy(updatedAt = now))
        }
        entity.toDomain()
    }

    suspend fun deleteJourneyNode(nodeId: String) = withContext(Dispatchers.IO) {
        journeyNodeDao.deleteById(nodeId)
    }

    suspend fun reorderJourneyNodes(orderedIds: List<String>) = withContext(Dispatchers.IO) {
        journeyNodeDao.reorder(orderedIds)
    }

    suspend fun saveTripExpense(expense: TripExpense): TripExpense = withContext(Dispatchers.IO) {
        val id = expense.id.ifBlank { "exp_${UUID.randomUUID().toString().take(8)}" }
        val entity = TripExpenseEntity(
            id = id,
            journeyId = expense.journeyId,
            nodeId = expense.nodeId?.takeIf { it.isNotBlank() },
            category = expense.category.name,
            amountBdt = expense.amountBdt.coerceAtLeast(0.0),
            payerName = expense.payerName.trim(),
            note = expense.note.trim(),
            spentAt = expense.spentAt
        )
        tripExpenseDao.upsert(entity)
        journeyDao.getById(expense.journeyId)?.let { parent ->
            journeyDao.upsert(parent.copy(updatedAt = System.currentTimeMillis()))
        }
        entity.toDomain()
    }

    suspend fun deleteTripExpense(expenseId: String) = withContext(Dispatchers.IO) {
        tripExpenseDao.deleteById(expenseId)
    }

    // LFE 201 Field Visit Companion
    suspend fun loadLfeTemplateIfEmpty(): Int = withContext(Dispatchers.IO) {
        if (fieldSessionDao.count() > 0) return@withContext 0
        val defaults = LfeScheduleTemplate.buildDefaultSessions()
        fieldSessionDao.upsertAll(defaults.map { it.toEntity() })
        defaults.size
    }

    suspend fun resetLfeSchedule(): Int = withContext(Dispatchers.IO) {
        val existingLink = fieldSessionDao.getAll().firstOrNull { !it.linkedJourneyId.isNullOrBlank() }?.linkedJourneyId
        fieldSessionDao.deleteAll()
        val defaults = LfeScheduleTemplate.buildDefaultSessions(linkedJourneyId = existingLink)
        fieldSessionDao.upsertAll(defaults.map { it.toEntity() })
        defaults.size
    }

    suspend fun saveFieldSession(session: FieldSession): FieldSession = withContext(Dispatchers.IO) {
        val updated = session.copy(
            notes = session.notes.trim(),
            areaVillage = session.areaVillage.trim(),
            personMet = session.personMet.trim(),
            keyObservation = session.keyObservation.trim(),
            actionItem = session.actionItem.trim(),
            locationName = session.locationName?.trim()?.takeIf { it.isNotBlank() },
            expenseBdt = session.expenseBdt.coerceAtLeast(0.0),
            expenseNote = session.expenseNote.trim(),
            updatedAt = System.currentTimeMillis()
        )
        fieldSessionDao.upsert(updated.toEntity())
        updated
    }

    suspend fun toggleFieldSessionCompleted(sessionId: String, completed: Boolean) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        fieldSessionDao.setCompleted(sessionId, completed, if (completed) now else null, now)
    }

    suspend fun setFieldSessionReminder(sessionId: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        fieldSessionDao.setReminderEnabled(sessionId, enabled, System.currentTimeMillis())
    }

    suspend fun createJourneyFromLfeSchedule(): Journey = withContext(Dispatchers.IO) {
        // Ensure the 12-day template is loaded first
        if (fieldSessionDao.count() == 0) {
            fieldSessionDao.upsertAll(LfeScheduleTemplate.buildDefaultSessions().map { it.toEntity() })
        }
        val existingLink = fieldSessionDao.getAll().firstOrNull { !it.linkedJourneyId.isNullOrBlank() }?.linkedJourneyId
        if (existingLink != null) {
            journeyDao.getById(existingLink)?.let { existing ->
                val nodes = journeyNodeDao.getForJourney(existing.id).map { it.toDomain() }
                val exps = tripExpenseDao.getForJourney(existing.id).map { it.toDomain() }
                return@withContext existing.toDomain(nodes, exps)
            }
        }
        val now = System.currentTimeMillis()
        val id = "jrn_lfe201_${UUID.randomUUID().toString().take(4)}"
        val startMs = LfeScheduleTemplate.sessionTimeMillis(LfeScheduleTemplate.FIRST_DATE_ISO, 540)
        val endMs = LfeScheduleTemplate.sessionTimeMillis(LfeScheduleTemplate.LAST_DATE_ISO, 960)
        val entity = JourneyEntity(
            id = id,
            title = "AU LFE 201 · PBN Field Visit",
            subtitle = "12-day field itinerary (2–13 Jan 2027)",
            startLabel = "Dhaka",
            destinationLabel = "PBN Field Site → Dhaka",
            coverHex = "#2E4036",
            startedAt = startMs,
            endedAt = endMs,
            createdAt = now,
            updatedAt = now
        )
        journeyDao.upsert(entity)
        val starterNodes = LfeScheduleTemplate.buildStarterJourneyNodes(id)
        journeyNodeDao.upsertAll(
            starterNodes.map { node ->
                JourneyNodeEntity(
                    id = node.id,
                    journeyId = node.journeyId,
                    role = node.role.name,
                    title = node.title,
                    placeName = node.placeName,
                    latitude = node.latitude,
                    longitude = node.longitude,
                    arrivedAt = node.arrivedAt,
                    departedAt = node.departedAt,
                    notes = node.notes,
                    moodId = node.moodId,
                    photoPathsJson = encodeStringList(node.photoPaths),
                    videoPathsJson = encodeStringList(node.videoPaths),
                    audioPath = node.audioPath,
                    audioDurationMs = node.audioDurationMs,
                    audioWaveformData = node.audioWaveformData,
                    sortOrder = node.sortOrder,
                    peopleCsv = encodeCsv(node.people)
                )
            }
        )
        fieldSessionDao.linkAllToJourney(id, now)
        entity.toDomain(starterNodes, emptyList())
    }

    suspend fun copyMediaFileForEditor(uri: Uri, isVideo: Boolean): Result<String> = withContext(Dispatchers.IO) {
        if (isVideo) {
            MediaImportHelper.importVideo(context, uri).map { it.filePath }
        } else {
            MediaImportHelper.importPhoto(context, uri).map { it.filePath }
        }
    }

    // Field Walk / Step Tracker CRUD & Journal Export
    suspend fun saveWalkSession(session: WalkSession) = withContext(Dispatchers.IO) {
        walkSessionDao.upsert(session.toEntity())
    }

    suspend fun updateWalkSnapshot(sessionId: String, snapshotPath: String) = withContext(Dispatchers.IO) {
        walkSessionDao.updateSnapshotPath(sessionId, snapshotPath)
    }

    suspend fun updateWalkRecapAssets(
        sessionId: String,
        posterPath: String?,
        pdfPath: String?
    ) = withContext(Dispatchers.IO) {
        walkSessionDao.updateRecapAssets(sessionId, posterPath, pdfPath)
    }

    suspend fun deleteWalkSession(sessionId: String) = withContext(Dispatchers.IO) {
        val existing = walkSessionDao.getById(sessionId)
        existing?.snapshotPath?.let { path ->
            try { File(path).takeIf { it.exists() }?.delete() } catch (_: Exception) {}
        }
        existing?.pdfPath?.let { path ->
            try { File(path).takeIf { it.exists() }?.delete() } catch (_: Exception) {}
        }
        walkSessionDao.deleteById(sessionId)
    }

    suspend fun saveWalkToNotebook(
        session: WalkSession,
        notebookId: String,
        snapshotPath: String?,
        isBangla: Boolean
    ): MemoryEntry = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val entryId = "ent_walk_${UUID.randomUUID().toString().take(8)}"
        val firstPt = session.routePoints.firstOrNull()
        val summaryText = WalkSnapshotGenerator.formatWalkSummaryText(session, isBangla)
        val blocks = buildList {
            if (!snapshotPath.isNullOrBlank() && File(snapshotPath).exists()) {
                add(
                    MediaBlock(
                        id = "blk_${UUID.randomUUID().toString().take(8)}",
                        entryId = entryId,
                        type = BlockType.PHOTO,
                        content = snapshotPath,
                        caption = "${session.steps} steps • ${"%.2f".format(java.util.Locale.US, session.distanceKm)} km",
                        sortOrder = 0
                    )
                )
            }
            add(
                MediaBlock(
                    id = "blk_${UUID.randomUUID().toString().take(8)}",
                    entryId = entryId,
                    type = BlockType.TEXT,
                    content = summaryText,
                    sortOrder = if (isEmpty()) 0 else 1
                )
            )
        }
        val entry = MemoryEntry(
            id = entryId,
            notebookId = notebookId,
            title = session.title,
            createdAt = session.startedAt,
            updatedAt = now,
            moodId = "adventurous",
            weatherLabel = "",
            tags = listOf("walk", "field-walk", "steps"),
            isFavorite = false,
            locationName = session.stops.firstOrNull()?.placeName,
            latitude = firstPt?.latitude,
            longitude = firstPt?.longitude,
            blocks = blocks
        )
        saveMemoryEntry(entry)
        entry
    }

    suspend fun saveWalkToJourney(
        session: WalkSession,
        journeyId: String,
        snapshotPath: String?,
        isBangla: Boolean
    ): JourneyNode = withContext(Dispatchers.IO) {
        val firstPt = session.routePoints.firstOrNull() ?: session.stops.firstOrNull()?.let {
            com.example.data.model.WalkPoint(it.latitude, it.longitude, it.arrivedAt)
        }
        val node = JourneyNode(
            id = "node_walk_${UUID.randomUUID().toString().take(8)}",
            journeyId = journeyId,
            role = JourneyNodeRole.STOP,
            title = session.title,
            placeName = session.stops.firstOrNull()?.placeName ?: "Field Walk Route",
            latitude = firstPt?.latitude,
            longitude = firstPt?.longitude,
            arrivedAt = session.startedAt,
            departedAt = session.endedAt,
            notes = WalkSnapshotGenerator.formatWalkSummaryText(session, isBangla),
            moodId = "adventurous",
            photoPaths = if (!snapshotPath.isNullOrBlank() && File(snapshotPath).exists()) listOf(snapshotPath) else emptyList(),
            sortOrder = -1
        )
        saveJourneyNode(node)
    }

    suspend fun saveWalkToFieldSession(
        session: WalkSession,
        fieldSessionId: String,
        snapshotPath: String?,
        isBangla: Boolean
    ): FieldSession? = withContext(Dispatchers.IO) {
        val existing = fieldSessionDao.getById(fieldSessionId)?.toDomain() ?: return@withContext null
        val summaryText = WalkSnapshotGenerator.formatWalkSummaryText(session, isBangla)
        val mergedNotes = if (existing.notes.isBlank()) summaryText else "${existing.notes}\n\n$summaryText"
        val mergedPhotos = if (!snapshotPath.isNullOrBlank() && File(snapshotPath).exists()) {
            (existing.photoPaths + snapshotPath).distinct()
        } else existing.photoPaths
        val firstPt = session.routePoints.firstOrNull()
        val updated = existing.copy(
            notes = mergedNotes,
            photoPaths = mergedPhotos,
            latitude = existing.latitude ?: firstPt?.latitude,
            longitude = existing.longitude ?: firstPt?.longitude,
            locationName = existing.locationName ?: session.stops.firstOrNull()?.placeName,
            updatedAt = System.currentTimeMillis()
        )
        saveFieldSession(updated)
    }

    suspend fun computeStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        val notebooks = notebookDao.getAll()
        val entries = memoryDao.getAll()
        val items = mediaItemDao.getAll()
        val pins = mapPinDao.getAll()
        val journeys = journeyDao.getAll()
        val dbFile = context.getDatabasePath("perfect_memory.db")
        val mediaDir = File(context.filesDir, "memories_media")
        val mediaBytes = if (mediaDir.exists()) {
            mediaDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        } else 0L

        StorageStats(
            notebookCount = notebooks.size,
            entryCount = entries.size,
            photoCount = items.count { it.type == MediaItemType.PHOTO.name },
            videoCount = items.count { it.type == MediaItemType.VIDEO.name },
            pinCount = pins.size,
            journeyCount = journeys.size,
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
            people = decodeCsv(peopleCsv),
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
            durationMs = durationMs,
            waveformData = waveformData,
            sortOrder = sortOrder
        )
    }

    private fun MediaItemEntity.toDomain(): MediaItem {
        return MediaItem(
            id = id,
            type = MediaItemType.entries.firstOrNull { it.name == type } ?: MediaItemType.PHOTO,
            filePath = filePath,
            thumbnailPath = thumbnailPath,
            caption = caption,
            takenAt = takenAt,
            importedAt = importedAt,
            durationMs = durationMs,
            sizeBytes = sizeBytes,
            locationName = locationName,
            latitude = latitude,
            longitude = longitude,
            notebookId = notebookId,
            people = decodeCsv(peopleCsv)
        )
    }

    private fun MapPinEntity.toDomain(): MapPin {
        return MapPin(
            id = id,
            title = title,
            note = note,
            placeName = placeName,
            latitude = latitude,
            longitude = longitude,
            createdAt = createdAt,
            notebookId = notebookId,
            mediaItemId = mediaItemId
        )
    }

    private fun JourneyEntity.toDomain(
        nodes: List<JourneyNode>,
        expenses: List<TripExpense> = emptyList()
    ): Journey {
        return Journey(
            id = id,
            title = title,
            subtitle = subtitle,
            startLabel = startLabel,
            destinationLabel = destinationLabel,
            coverHex = coverHex,
            startedAt = startedAt,
            endedAt = endedAt,
            createdAt = createdAt,
            updatedAt = updatedAt,
            nodes = nodes,
            expenses = expenses
        )
    }

    private fun JourneyNodeEntity.toDomain(): JourneyNode {
        return JourneyNode(
            id = id,
            journeyId = journeyId,
            role = JourneyNodeRole.fromName(role),
            title = title,
            placeName = placeName,
            latitude = latitude,
            longitude = longitude,
            arrivedAt = arrivedAt,
            departedAt = departedAt,
            notes = notes,
            moodId = moodId,
            photoPaths = decodeStringList(photoPathsJson),
            videoPaths = decodeStringList(videoPathsJson),
            audioPath = audioPath,
            audioDurationMs = audioDurationMs,
            audioWaveformData = audioWaveformData,
            sortOrder = sortOrder,
            people = decodeCsv(peopleCsv)
        )
    }

    private fun TripExpenseEntity.toDomain(): TripExpense {
        return TripExpense(
            id = id,
            journeyId = journeyId,
            nodeId = nodeId,
            category = ExpenseCategory.fromName(category),
            amountBdt = amountBdt,
            payerName = payerName,
            note = note,
            spentAt = spentAt
        )
    }

    private fun FieldSessionEntity.toDomain(): FieldSession {
        return FieldSession(
            id = id,
            programCode = programCode,
            dayNumber = dayNumber,
            dateIso = dateIso,
            dayLabel = dayLabel,
            sortOrder = sortOrder,
            startTimeLabel = startTimeLabel,
            endTimeLabel = endTimeLabel,
            startMinuteOfDay = startMinuteOfDay,
            endMinuteOfDay = endMinuteOfDay,
            title = title,
            isCompleted = isCompleted,
            completedAt = completedAt,
            notes = notes,
            areaVillage = areaVillage,
            personMet = personMet,
            keyObservation = keyObservation,
            actionItem = actionItem,
            photoPaths = decodeStringList(photoPathsJson),
            videoPaths = decodeStringList(videoPathsJson),
            locationName = locationName,
            latitude = latitude,
            longitude = longitude,
            people = decodeCsv(peopleCsv),
            expenseBdt = expenseBdt,
            expenseNote = expenseNote,
            reminderEnabled = reminderEnabled,
            linkedJourneyId = linkedJourneyId,
            updatedAt = updatedAt
        )
    }

    private fun FieldSession.toEntity(): FieldSessionEntity {
        return FieldSessionEntity(
            id = id,
            programCode = programCode,
            dayNumber = dayNumber,
            dateIso = dateIso,
            dayLabel = dayLabel,
            sortOrder = sortOrder,
            startTimeLabel = startTimeLabel,
            endTimeLabel = endTimeLabel,
            startMinuteOfDay = startMinuteOfDay,
            endMinuteOfDay = endMinuteOfDay,
            title = title,
            isCompleted = isCompleted,
            completedAt = completedAt,
            notes = notes,
            areaVillage = areaVillage,
            personMet = personMet,
            keyObservation = keyObservation,
            actionItem = actionItem,
            photoPathsJson = encodeStringList(photoPaths),
            videoPathsJson = encodeStringList(videoPaths),
            locationName = locationName,
            latitude = latitude,
            longitude = longitude,
            peopleCsv = encodeCsv(people),
            expenseBdt = expenseBdt,
            expenseNote = expenseNote,
            reminderEnabled = reminderEnabled,
            linkedJourneyId = linkedJourneyId,
            updatedAt = updatedAt
        )
    }

    private fun encodeCsv(list: List<String>): String {
        return list.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(",")
    }

    private fun decodeCsv(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    private fun encodeStringList(list: List<String>): String {
        val arr = JSONArray()
        list.filter { it.isNotBlank() }.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun decodeStringList(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "")
                    if (v.isNotBlank()) add(v)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
