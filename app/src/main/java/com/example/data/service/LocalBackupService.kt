package com.example.data.service

import android.content.Context
import android.net.Uri
import com.example.data.local.LearnedWordEntity
import com.example.data.local.MediaBlockEntity
import com.example.data.local.MemoryEntryEntity
import com.example.data.local.NotebookEntity
import com.example.data.local.PerfectMemoryDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class BackupImportResult(
    val notebooksImported: Int,
    val entriesImported: Int,
    val blocksImported: Int
)

class LocalBackupService(
    private val context: Context,
    private val db: PerfectMemoryDatabase
) {
    suspend fun exportToUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val notebooks = db.notebookDao().getAll()
            val memories = db.memoryDao().getAll()
            val blocks = db.mediaBlockDao().getAll()
            val words = db.learnedWordDao().getAll()

            val root = JSONObject().apply {
                put("app", "Perfect Memory")
                put("schemaVersion", 1)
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
                            put("isPolaroid", b.isPolaroid)
                            put("durationMs", b.durationMs)
                            put("waveformData", b.waveformData)
                            put("sortOrder", b.sortOrder)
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
            }

            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(root.toString(2).toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: return@withContext Result.failure(IllegalStateException("Could not open backup destination."))

            Result.success("Exported ${notebooks.size} notebooks & ${memories.size} memories.")
        } catch (e: Exception) {
            Result.failure(e)
        }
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
            val wordsJson = root.optJSONArray("learnedWords") ?: JSONArray()

            val notebooks = buildList {
                for (i in 0 until notebooksJson.length()) {
                    val o = notebooksJson.getJSONObject(i)
                    add(
                        NotebookEntity(
                            id = o.getString("id"),
                            title = o.getString("title"),
                            subtitle = o.optString("subtitle", ""),
                            coverHex = o.optString("coverHex", "#1A2E4C"),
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
                            title = o.optString("title", "Untitled Memory"),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                            moodId = o.optString("moodId", "joy"),
                            weatherLabel = o.optString("weatherLabel", "☀️ Golden Hour"),
                            tagsCsv = o.optString("tagsCsv", ""),
                            isFavorite = o.optBoolean("isFavorite", false),
                            locationName = if (o.isNull("locationName")) null else o.optString("locationName"),
                            latitude = if (o.isNull("latitude")) null else o.optDouble("latitude"),
                            longitude = if (o.isNull("longitude")) null else o.optDouble("longitude"),
                            paperStyle = o.optString("paperStyle", "DOTTED")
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
                            isPolaroid = o.optBoolean("isPolaroid", true),
                            durationMs = o.optLong("durationMs", 0L),
                            waveformData = o.optString("waveformData", ""),
                            sortOrder = o.optInt("sortOrder", i)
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

            if (notebooks.isNotEmpty()) db.notebookDao().upsertAll(notebooks)
            if (memories.isNotEmpty()) db.memoryDao().upsertAll(memories)
            if (blocks.isNotEmpty()) db.mediaBlockDao().upsertAll(blocks)
            if (words.isNotEmpty()) db.learnedWordDao().upsertAll(words)

            Result.success(BackupImportResult(notebooks.size, memories.size, blocks.size))
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Invalid backup file format: ${e.localizedMessage}"))
        }
    }
}
