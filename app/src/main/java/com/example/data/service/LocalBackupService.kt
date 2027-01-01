package com.example.data.service

import android.content.Context
import android.net.Uri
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class BackupImportResult(
    val notebooksImported: Int,
    val entriesImported: Int,
    val mediaItemsImported: Int,
    val pinsImported: Int,
    val journeysImported: Int = 0
)

class LocalBackupService(
    private val context: Context,
    private val db: PerfectMemoryDatabase
) {
    suspend fun buildBackupJson(): Result<String> = withContext(Dispatchers.IO) {
        try {
            val payload = buildBackupObject().first.toString(2)
            Result.success(payload)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportToUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val (root, summary) = buildBackupObject()
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(root.toString(2).toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: return@withContext Result.failure(IllegalStateException("Could not open export file."))

            Result.success(summary)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun buildBackupObject(): Pair<JSONObject, String> {
            val notebooks = db.notebookDao().getAll()
            val memories = db.memoryDao().getAll()
            val blocks = db.mediaBlockDao().getAll()
            val mediaItems = db.mediaItemDao().getAll()
            val pins = db.mapPinDao().getAll()
            val words = db.learnedWordDao().getAll()
            val journeys = db.journeyDao().getAll()
            val journeyNodes = db.journeyNodeDao().getAll()
            val tripExpenses = db.tripExpenseDao().getAll()

            val root = JSONObject().apply {
                put("app", "Perfect Memory")
                put("schemaVersion", 4)
                put("exportedAt", System.currentTimeMillis())

                put("notebooks", JSONArray().apply {
                    notebooks.forEach { n ->
                        put(JSONObject().apply {
                            put("id", n.id)
                            put("title", n.title)
                            put("subtitle", n.subtitle)
                            put("coverHex", n.coverHex)
                            put("iconName", n.iconName)
                            put("createdAt", n.createdAt)
                            put("sortOrder", n.sortOrder)
                        })
                    }
                })

                put("memories", JSONArray().apply {
                    memories.forEach { m ->
                        put(JSONObject().apply {
                            put("id", m.id)
                            put("notebookId", m.notebookId)
                            put("title", m.title)
                            put("createdAt", m.createdAt)
                            put("updatedAt", m.updatedAt)
                            put("moodId", m.moodId)
                            put("weatherLabel", m.weatherLabel)
                            put("tagsCsv", m.tagsCsv)
                            put("isFavorite", m.isFavorite)
                            put("locationName", m.locationName ?: JSONObject.NULL)
                            put("latitude", m.latitude ?: JSONObject.NULL)
                            put("longitude", m.longitude ?: JSONObject.NULL)
                            put("paperStyle", m.paperStyle)
                            put("peopleCsv", m.peopleCsv)
                        })
                    }
                })

                put("mediaBlocks", JSONArray().apply {
                    blocks.forEach { b ->
                        put(JSONObject().apply {
                            put("id", b.id)
                            put("entryId", b.entryId)
                            put("type", b.type)
                            put("content", b.content)
                            put("caption", b.caption)
                            put("durationMs", b.durationMs)
                            put("waveformData", b.waveformData)
                            put("sortOrder", b.sortOrder)
                        })
                    }
                })

                put("mediaItems", JSONArray().apply {
                    mediaItems.forEach { item ->
                        put(JSONObject().apply {
                            put("id", item.id)
                            put("type", item.type)
                            put("filePath", item.filePath)
                            put("thumbnailPath", item.thumbnailPath ?: JSONObject.NULL)
                            put("caption", item.caption)
                            put("takenAt", item.takenAt)
                            put("importedAt", item.importedAt)
                            put("durationMs", item.durationMs)
                            put("sizeBytes", item.sizeBytes)
                            put("locationName", item.locationName ?: JSONObject.NULL)
                            put("latitude", item.latitude ?: JSONObject.NULL)
                            put("longitude", item.longitude ?: JSONObject.NULL)
                            put("notebookId", item.notebookId ?: JSONObject.NULL)
                            put("peopleCsv", item.peopleCsv)
                        })
                    }
                })

                put("mapPins", JSONArray().apply {
                    pins.forEach { p ->
                        put(JSONObject().apply {
                            put("id", p.id)
                            put("title", p.title)
                            put("note", p.note)
                            put("placeName", p.placeName)
                            put("latitude", p.latitude)
                            put("longitude", p.longitude)
                            put("createdAt", p.createdAt)
                            put("notebookId", p.notebookId ?: JSONObject.NULL)
                            put("mediaItemId", p.mediaItemId ?: JSONObject.NULL)
                        })
                    }
                })

                put("learnedWords", JSONArray().apply {
                    words.forEach { w ->
                        put(JSONObject().apply {
                            put("word", w.word)
                            put("frequency", w.frequency)
                            put("lastUsedAt", w.lastUsedAt)
                        })
                    }
                })

                put("journeys", JSONArray().apply {
                    journeys.forEach { j ->
                        put(JSONObject().apply {
                            put("id", j.id)
                            put("title", j.title)
                            put("subtitle", j.subtitle)
                            put("startLabel", j.startLabel)
                            put("destinationLabel", j.destinationLabel)
                            put("coverHex", j.coverHex)
                            put("startedAt", j.startedAt)
                            put("endedAt", j.endedAt ?: JSONObject.NULL)
                            put("createdAt", j.createdAt)
                            put("updatedAt", j.updatedAt)
                        })
                    }
                })

                put("journeyNodes", JSONArray().apply {
                    journeyNodes.forEach { n ->
                        put(JSONObject().apply {
                            put("id", n.id)
                            put("journeyId", n.journeyId)
                            put("role", n.role)
                            put("title", n.title)
                            put("placeName", n.placeName)
                            put("latitude", n.latitude ?: JSONObject.NULL)
                            put("longitude", n.longitude ?: JSONObject.NULL)
                            put("arrivedAt", n.arrivedAt)
                            put("departedAt", n.departedAt ?: JSONObject.NULL)
                            put("notes", n.notes)
                            put("moodId", n.moodId)
                            put("photoPathsJson", n.photoPathsJson)
                            put("videoPathsJson", n.videoPathsJson)
                            put("audioPath", n.audioPath ?: JSONObject.NULL)
                            put("audioDurationMs", n.audioDurationMs)
                            put("audioWaveformData", n.audioWaveformData)
                            put("sortOrder", n.sortOrder)
                            put("peopleCsv", n.peopleCsv)
                        })
                    }
                })

                put("tripExpenses", JSONArray().apply {
                    tripExpenses.forEach { e ->
                        put(JSONObject().apply {
                            put("id", e.id)
                            put("journeyId", e.journeyId)
                            put("nodeId", e.nodeId ?: JSONObject.NULL)
                            put("category", e.category)
                            put("amountBdt", e.amountBdt)
                            put("payerName", e.payerName)
                            put("note", e.note)
                            put("spentAt", e.spentAt)
                        })
                    }
                })
            }

            val summary = "Exported ${notebooks.size} notebooks, ${journeys.size} journeys, ${memories.size} entries, ${mediaItems.size} media, ${pins.size} pins."
            return root to summary
    }

    suspend fun importFromUri(uri: Uri): Result<BackupImportResult> = withContext(Dispatchers.IO) {
        try {
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            } ?: return@withContext Result.failure(IllegalStateException("Could not read backup file."))

            val root = JSONObject(raw)
            val notebooksJson = root.optJSONArray("notebooks") ?: JSONArray()
            val memoriesJson = root.optJSONArray("memories") ?: JSONArray()
            val blocksJson = root.optJSONArray("mediaBlocks") ?: JSONArray()
            val mediaItemsJson = root.optJSONArray("mediaItems") ?: JSONArray()
            val pinsJson = root.optJSONArray("mapPins") ?: JSONArray()
            val wordsJson = root.optJSONArray("learnedWords") ?: JSONArray()
            val journeysJson = root.optJSONArray("journeys") ?: JSONArray()
            val journeyNodesJson = root.optJSONArray("journeyNodes") ?: JSONArray()
            val tripExpensesJson = root.optJSONArray("tripExpenses") ?: JSONArray()

            val notebooks = buildList {
                for (i in 0 until notebooksJson.length()) {
                    val o = notebooksJson.getJSONObject(i)
                    add(
                        NotebookEntity(
                            id = o.getString("id"),
                            title = o.getString("title"),
                            subtitle = o.optString("subtitle", ""),
                            coverHex = o.optString("coverHex", "#2B2D33"),
                            iconName = o.optString("iconName", "BOOK"),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            sortOrder = o.optInt("sortOrder", i)
                        )
                    )
                }
            }

            val memories = buildList {
                for (i in 0 until memoriesJson.length()) {
                    val o = memoriesJson.getJSONObject(i)
                    add(
                        MemoryEntryEntity(
                            id = o.getString("id"),
                            notebookId = o.getString("notebookId"),
                            title = o.optString("title", "Untitled"),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                            moodId = o.optString("moodId", "calm"),
                            weatherLabel = o.optString("weatherLabel", ""),
                            tagsCsv = o.optString("tagsCsv", ""),
                            isFavorite = o.optBoolean("isFavorite", false),
                            locationName = if (o.isNull("locationName")) null else o.optString("locationName"),
                            latitude = if (o.isNull("latitude")) null else o.optDouble("latitude"),
                            longitude = if (o.isNull("longitude")) null else o.optDouble("longitude"),
                            paperStyle = o.optString("paperStyle", "PLAIN"),
                            peopleCsv = o.optString("peopleCsv", "")
                        )
                    )
                }
            }

            val blocks = buildList {
                for (i in 0 until blocksJson.length()) {
                    val o = blocksJson.getJSONObject(i)
                    add(
                        MediaBlockEntity(
                            id = o.getString("id"),
                            entryId = o.getString("entryId"),
                            type = o.optString("type", "TEXT"),
                            content = o.optString("content", ""),
                            caption = o.optString("caption", ""),
                            durationMs = o.optLong("durationMs", 0L),
                            waveformData = o.optString("waveformData", ""),
                            sortOrder = o.optInt("sortOrder", i)
                        )
                    )
                }
            }

            val mediaItems = buildList {
                for (i in 0 until mediaItemsJson.length()) {
                    val o = mediaItemsJson.getJSONObject(i)
                    add(
                        MediaItemEntity(
                            id = o.getString("id"),
                            type = o.optString("type", "PHOTO"),
                            filePath = o.getString("filePath"),
                            thumbnailPath = if (o.isNull("thumbnailPath")) null else o.optString("thumbnailPath"),
                            caption = o.optString("caption", ""),
                            takenAt = o.optLong("takenAt", System.currentTimeMillis()),
                            importedAt = o.optLong("importedAt", System.currentTimeMillis()),
                            durationMs = o.optLong("durationMs", 0L),
                            sizeBytes = o.optLong("sizeBytes", 0L),
                            locationName = if (o.isNull("locationName")) null else o.optString("locationName"),
                            latitude = if (o.isNull("latitude")) null else o.optDouble("latitude"),
                            longitude = if (o.isNull("longitude")) null else o.optDouble("longitude"),
                            notebookId = if (o.isNull("notebookId")) null else o.optString("notebookId"),
                            peopleCsv = o.optString("peopleCsv", "")
                        )
                    )
                }
            }

            val pins = buildList {
                for (i in 0 until pinsJson.length()) {
                    val o = pinsJson.getJSONObject(i)
                    add(
                        MapPinEntity(
                            id = o.getString("id"),
                            title = o.optString("title", "Pinned Location"),
                            note = o.optString("note", ""),
                            placeName = o.optString("placeName", ""),
                            latitude = o.getDouble("latitude"),
                            longitude = o.getDouble("longitude"),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            notebookId = if (o.isNull("notebookId")) null else o.optString("notebookId"),
                            mediaItemId = if (o.isNull("mediaItemId")) null else o.optString("mediaItemId")
                        )
                    )
                }
            }

            val words = buildList {
                for (i in 0 until wordsJson.length()) {
                    val o = wordsJson.getJSONObject(i)
                    add(
                        LearnedWordEntity(
                            word = o.getString("word"),
                            frequency = o.optInt("frequency", 1),
                            lastUsedAt = o.optLong("lastUsedAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            val journeys = buildList {
                for (i in 0 until journeysJson.length()) {
                    val o = journeysJson.getJSONObject(i)
                    add(
                        JourneyEntity(
                            id = o.getString("id"),
                            title = o.optString("title", "Untitled Journey"),
                            subtitle = o.optString("subtitle", ""),
                            startLabel = o.optString("startLabel", ""),
                            destinationLabel = o.optString("destinationLabel", ""),
                            coverHex = o.optString("coverHex", "#2E4036"),
                            startedAt = o.optLong("startedAt", System.currentTimeMillis()),
                            endedAt = if (o.isNull("endedAt")) null else o.optLong("endedAt"),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            val journeyNodes = buildList {
                for (i in 0 until journeyNodesJson.length()) {
                    val o = journeyNodesJson.getJSONObject(i)
                    add(
                        JourneyNodeEntity(
                            id = o.getString("id"),
                            journeyId = o.getString("journeyId"),
                            role = o.optString("role", "STOP"),
                            title = o.optString("title", "Stop"),
                            placeName = o.optString("placeName", ""),
                            latitude = if (o.isNull("latitude")) null else o.optDouble("latitude"),
                            longitude = if (o.isNull("longitude")) null else o.optDouble("longitude"),
                            arrivedAt = o.optLong("arrivedAt", System.currentTimeMillis()),
                            departedAt = if (o.isNull("departedAt")) null else o.optLong("departedAt"),
                            notes = o.optString("notes", ""),
                            moodId = o.optString("moodId", "calm"),
                            photoPathsJson = o.optString("photoPathsJson", "[]"),
                            videoPathsJson = o.optString("videoPathsJson", "[]"),
                            audioPath = if (o.isNull("audioPath")) null else o.optString("audioPath"),
                            audioDurationMs = o.optLong("audioDurationMs", 0L),
                            audioWaveformData = o.optString("audioWaveformData", ""),
                            sortOrder = o.optInt("sortOrder", i),
                            peopleCsv = o.optString("peopleCsv", "")
                        )
                    )
                }
            }

            val tripExpenses = buildList {
                for (i in 0 until tripExpensesJson.length()) {
                    val o = tripExpensesJson.getJSONObject(i)
                    add(
                        TripExpenseEntity(
                            id = o.getString("id"),
                            journeyId = o.getString("journeyId"),
                            nodeId = if (o.isNull("nodeId")) null else o.optString("nodeId"),
                            category = o.optString("category", "OTHER"),
                            amountBdt = o.optDouble("amountBdt", 0.0),
                            payerName = o.optString("payerName", ""),
                            note = o.optString("note", ""),
                            spentAt = o.optLong("spentAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            if (notebooks.isNotEmpty()) db.notebookDao().upsertAll(notebooks)
            if (memories.isNotEmpty()) db.memoryDao().upsertAll(memories)
            if (blocks.isNotEmpty()) db.mediaBlockDao().upsertAll(blocks)
            if (mediaItems.isNotEmpty()) db.mediaItemDao().upsertAll(mediaItems)
            if (pins.isNotEmpty()) db.mapPinDao().upsertAll(pins)
            if (words.isNotEmpty()) db.learnedWordDao().upsertAll(words)
            if (journeys.isNotEmpty()) db.journeyDao().upsertAll(journeys)
            if (journeyNodes.isNotEmpty()) db.journeyNodeDao().upsertAll(journeyNodes)
            if (tripExpenses.isNotEmpty()) db.tripExpenseDao().upsertAll(tripExpenses)

            Result.success(
                BackupImportResult(
                    notebooksImported = notebooks.size,
                    entriesImported = memories.size,
                    mediaItemsImported = mediaItems.size,
                    pinsImported = pins.size,
                    journeysImported = journeys.size
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Invalid backup file: ${e.localizedMessage}"))
        }
    }
}
