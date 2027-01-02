package com.example.data.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan

/**
 * Exact Web Mercator projection bound to a canvas rectangle so real OpenStreetMap tiles
 * and glowing GPS route polylines/markers align pixel-perfectly for any trip scale
 * across all of Bangladesh (from a 500m village walk to a 300km highway trip).
 */
data class MercatorProjection(
    val zoom: Int,
    val centerWorldX: Double,
    val centerWorldY: Double,
    val viewCenterX: Float,
    val viewCenterY: Float
) {
    fun toX(lon: Double): Float {
        return (viewCenterX + (lonToWorldX(lon, zoom) - centerWorldX)).toFloat()
    }

    fun toY(lat: Double): Float {
        return (viewCenterY + (latToWorldY(lat, zoom) - centerWorldY)).toFloat()
    }

    companion object {
        const val TILE_SIZE = 256.0

        fun lonToWorldX(lon: Double, zoom: Int): Double {
            val scale = TILE_SIZE * 2.0.pow(zoom.toDouble())
            return ((lon + 180.0) / 360.0) * scale
        }

        fun latToWorldY(lat: Double, zoom: Int): Double {
            val clamped = lat.coerceIn(-85.0511, 85.0511)
            val rad = Math.toRadians(clamped)
            val scale = TILE_SIZE * 2.0.pow(zoom.toDouble())
            return ((1.0 - ln(tan(rad) + (1.0 / cos(rad))) / PI) / 2.0) * scale
        }

        /**
         * Computes the sharpest integer OSM zoom (7..17) that fits the route bounding box
         * inside the target pixel box with comfortable margins.
         */
        fun fitBounds(
            minLat: Double,
            maxLat: Double,
            minLon: Double,
            maxLon: Double,
            targetWidthPx: Float,
            targetHeightPx: Float,
            padX: Float,
            padTop: Float,
            padBottom: Float
        ): MercatorProjection {
            val safeMinLat = minLat.coerceIn(-85.0, 85.0)
            val safeMaxLat = maxLat.coerceIn(safeMinLat, 85.0)
            val safeMinLon = minLon.coerceIn(-180.0, 180.0)
            val safeMaxLon = maxLon.coerceIn(safeMinLon, 180.0)

            val availW = (targetWidthPx - padX * 2f).coerceAtLeast(180f).toDouble()
            val availH = (targetHeightPx - padTop - padBottom).coerceAtLeast(180f).toDouble()

            var bestZoom = 7
            for (z in 17 downTo 7) {
                val dx = kotlin.math.abs(lonToWorldX(safeMaxLon, z) - lonToWorldX(safeMinLon, z))
                val dy = kotlin.math.abs(latToWorldY(safeMaxLat, z) - latToWorldY(safeMinLat, z))
                if (dx <= availW && dy <= availH) {
                    bestZoom = z
                    break
                }
            }

            // Slightly avoid over-zooming single-point routes beyond street clarity
            if ((safeMaxLat - safeMinLat) < 0.0004 && (safeMaxLon - safeMinLon) < 0.0004) {
                bestZoom = bestZoom.coerceAtMost(16)
            }

            val cx = (lonToWorldX(safeMinLon, bestZoom) + lonToWorldX(safeMaxLon, bestZoom)) / 2.0
            val cy = (latToWorldY(safeMinLat, bestZoom) + latToWorldY(safeMaxLat, bestZoom)) / 2.0
            val viewCx = targetWidthPx / 2f
            val viewCy = padTop + ((targetHeightPx - padTop - padBottom) / 2f)

            return MercatorProjection(
                zoom = bestZoom,
                centerWorldX = cx,
                centerWorldY = cy,
                viewCenterX = viewCx,
                viewCenterY = viewCy
            )
        }
    }
}

object OsmTileStitcher {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(9, TimeUnit.SECONDS)
        .build()

    /**
     * Fetches and stitches real OpenStreetMap tiles for the exact Mercator projection rectangle,
     * styled into a sleek dark navy/charcoal cartographic layer. Caches tiles locally in
     * cacheDir/recap_tiles/ so regenerations stay instant and offline-resilient.
     *
     * Returns true if at least one real OSM tile was rendered onto the canvas.
     */
    suspend fun drawDarkOsmTiles(
        context: Context,
        canvas: Canvas,
        width: Int,
        height: Int,
        projection: MercatorProjection
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val z = projection.zoom
            val maxTileIndex = (1 shl z) - 1

            val topLeftWorldX = projection.centerWorldX - projection.viewCenterX
            val topLeftWorldY = projection.centerWorldY - projection.viewCenterY
            val bottomRightWorldX = topLeftWorldX + width
            val bottomRightWorldY = topLeftWorldY + height

            val startTileX = floor(topLeftWorldX / MercatorProjection.TILE_SIZE).toInt().coerceIn(0, maxTileIndex)
            val endTileX = floor(bottomRightWorldX / MercatorProjection.TILE_SIZE).toInt().coerceIn(0, maxTileIndex)
            val startTileY = floor(topLeftWorldY / MercatorProjection.TILE_SIZE).toInt().coerceIn(0, maxTileIndex)
            val endTileY = floor(bottomRightWorldY / MercatorProjection.TILE_SIZE).toInt().coerceIn(0, maxTileIndex)

            // Guard against unexpectedly huge tile grids
            val totalTiles = (endTileX - startTileX + 1) * (endTileY - startTileY + 1)
            if (totalTiles > 42) return@withContext false

            val darkPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                val invertDarkMatrix = ColorMatrix(
                    floatArrayOf(
                        -0.66f, 0f, 0f, 0f, 172f,
                        0f, -0.60f, 0f, 0f, 174f,
                        0f, 0f, -0.50f, 0f, 186f,
                        0f, 0f, 0f, 0.80f, 0f
                    )
                )
                colorFilter = ColorMatrixColorFilter(invertDarkMatrix)
            }

            val cacheDir = File(context.cacheDir, "recap_tiles").apply { mkdirs() }
            var renderedAny = false

            for (tx in startTileX..endTileX) {
                for (ty in startTileY..endTileY) {
                    val tileBmp = loadTileCached(cacheDir, z, tx, ty) ?: continue
                    val drawLeft = (tx * MercatorProjection.TILE_SIZE - topLeftWorldX).toFloat()
                    val drawTop = (ty * MercatorProjection.TILE_SIZE - topLeftWorldY).toFloat()
                    val dst = RectF(
                        drawLeft,
                        drawTop,
                        drawLeft + MercatorProjection.TILE_SIZE.toFloat() + 0.6f,
                        drawTop + MercatorProjection.TILE_SIZE.toFloat() + 0.6f
                    )
                    val src = Rect(0, 0, tileBmp.width, tileBmp.height)
                    canvas.drawBitmap(tileBmp, src, dst, darkPaint)
                    tileBmp.recycle()
                    renderedAny = true
                }
            }

            if (renderedAny) {
                // Subtle slate vignette tint to make glowing amber/cyan/coral routes pop cleanly
                canvas.drawRect(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    Paint().apply { color = Color.argb(92, 9, 14, 24) }
                )
            }
            renderedAny
        } catch (_: Exception) {
            false
        }
    }

    private fun loadTileCached(cacheDir: File, z: Int, x: Int, y: Int): Bitmap? {
        val file = File(cacheDir, "${z}_${x}_${y}.png")
        if (file.exists() && file.length() > 100L) {
            val cached = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
            if (cached != null) return cached
        }
        return try {
            val url = "https://tile.openstreetmap.org/$z/$x/$y.png"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "PerfectMemory-Android/1.0 (Bangladesh Field Journal)")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val bytes = resp.body?.bytes() ?: return null
                if (bytes.size < 100) return null
                runCatching { FileOutputStream(file).use { it.write(bytes) } }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        } catch (_: Exception) {
            null
        }
    }
}
