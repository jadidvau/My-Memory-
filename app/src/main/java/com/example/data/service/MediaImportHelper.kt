package com.example.data.service

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID

data class ImportedMediaMeta(
    val filePath: String,
    val thumbnailPath: String?,
    val takenAt: Long,
    val durationMs: Long,
    val sizeBytes: Long,
    val latitude: Double?,
    val longitude: Double?
)

object MediaImportHelper {

    suspend fun importPhoto(context: Context, uri: Uri): Result<ImportedMediaMeta> = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.filesDir, "memories_media/photos").apply { mkdirs() }
            val dest = File(dir, "photo_${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                }
            } ?: return@withContext Result.failure(IllegalStateException("Unable to read photo."))

            var takenAt = System.currentTimeMillis()
            var lat: Double? = null
            var lon: Double? = null
            try {
                val exif = ExifInterface(dest.absolutePath)
                val dateStr = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                if (!dateStr.isNullOrBlank()) {
                    val fmt = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US)
                    fmt.parse(dateStr)?.time?.let { takenAt = it }
                }
                val latLong = exif.latLong
                if (latLong != null && latLong.size == 2) {
                    lat = latLong[0]
                    lon = latLong[1]
                }
            } catch (_: Exception) {
                // Keep picker timestamp if EXIF metadata is unavailable
            }

            Result.success(
                ImportedMediaMeta(
                    filePath = dest.absolutePath,
                    thumbnailPath = dest.absolutePath,
                    takenAt = takenAt,
                    durationMs = 0L,
                    sizeBytes = dest.length(),
                    latitude = lat,
                    longitude = lon
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importVideo(context: Context, uri: Uri): Result<ImportedMediaMeta> = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.filesDir, "memories_media/videos").apply { mkdirs() }
            val thumbDir = File(context.filesDir, "memories_media/thumbs").apply { mkdirs() }
            val dest = File(dir, "video_${UUID.randomUUID()}.mp4")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: return@withContext Result.failure(IllegalStateException("Unable to read video."))

            var durationMs = 0L
            var takenAt = System.currentTimeMillis()
            var thumbPath: String? = null
            var lat: Double? = null
            var lon: Double? = null

            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(dest.absolutePath)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.let { durationMs = it }

                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE)
                    ?.let { rawDate ->
                        parseVideoDate(rawDate)?.let { takenAt = it }
                    }

                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION)
                    ?.let { rawLoc ->
                        parseIso6709Location(rawLoc)?.let { (la, lo) ->
                            lat = la
                            lon = lo
                        }
                    }

                val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (frame != null) {
                    val thumbFile = File(thumbDir, "thumb_${UUID.randomUUID()}.jpg")
                    FileOutputStream(thumbFile).use { out ->
                        frame.compress(Bitmap.CompressFormat.JPEG, 82, out)
                    }
                    frame.recycle()
                    thumbPath = thumbFile.absolutePath
                }
            } catch (_: Exception) {
                // Keep defaults if metadata frame extraction is unavailable
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }

            Result.success(
                ImportedMediaMeta(
                    filePath = dest.absolutePath,
                    thumbnailPath = thumbPath,
                    takenAt = takenAt,
                    durationMs = durationMs,
                    sizeBytes = dest.length(),
                    latitude = lat,
                    longitude = lon
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseVideoDate(raw: String): Long? {
        val cleaned = raw.trim()
        val formats = listOf("yyyyMMdd'T'HHmmss.SSS'Z'", "yyyyMMdd'T'HHmmss'Z'", "yyyy-MM-dd HH:mm:ss")
        for (pattern in formats) {
            try {
                return SimpleDateFormat(pattern, Locale.US).parse(cleaned)?.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun parseIso6709Location(raw: String): Pair<Double, Double>? {
        val match = Regex("([+-]\\d+\\.?\\d*)([+-]\\d+\\.?\\d*)").find(raw) ?: return null
        val lat = match.groupValues[1].toDoubleOrNull() ?: return null
        val lon = match.groupValues[2].toDoubleOrNull() ?: return null
        return lat to lon
    }
}
