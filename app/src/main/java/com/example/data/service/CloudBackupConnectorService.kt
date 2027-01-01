package com.example.data.service

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

data class CloudConnectorConfig(
    val providerName: String = "Custom HTTPS",
    val endpointUrl: String = "",
    val authToken: String = "",
    val lastSyncedAtMs: Long = 0L
) {
    val isConfigured: Boolean
        get() = endpointUrl.trim().startsWith("https://", ignoreCase = true)
}

/**
 * Optional HTTPS cloud backup connector that uploads the local JSON backup snapshot
 * to any user-configured HTTPS endpoint (e.g., Supabase Edge Function, Firebase REST,
 * Google Apps Script / Drive webhook, or personal backup server).
 *
 * Strictly zero hardcoded keys and zero simulated sync states.
 */
class CloudBackupConnectorService(
    private val backupService: LocalBackupService
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun validateEndpoint(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter an HTTPS backup endpoint URL."))
        }
        val uri = try { Uri.parse(trimmed) } catch (_: Exception) {
            return Result.failure(IllegalArgumentException("Invalid endpoint URL."))
        }
        if (!uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("Endpoint must use https:// for secure backup."))
        }
        return Result.success(trimmed)
    }

    suspend fun testConnection(config: CloudConnectorConfig): Result<String> = withContext(Dispatchers.IO) {
        val url = validateEndpoint(config.endpointUrl).getOrElse { return@withContext Result.failure(it) }
        try {
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", "PerfectMemory-Android")
                .head()
            if (config.authToken.isNotBlank()) {
                builder.header("Authorization", "Bearer ${config.authToken.trim()}")
            }
            client.newCall(builder.build()).execute().use { resp ->
                if (resp.code in 200..399 || resp.code == 405) {
                    Result.success("Endpoint reachable (HTTP ${resp.code})")
                } else {
                    Result.failure(IllegalStateException("Endpoint returned HTTP ${resp.code}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Could not reach endpoint: ${e.localizedMessage ?: "network error"}"))
        }
    }

    suspend fun backupNow(
        config: CloudConnectorConfig,
        onProgress: (Float) -> Unit
    ): Result<Long> = withContext(Dispatchers.IO) {
        val url = validateEndpoint(config.endpointUrl).getOrElse { return@withContext Result.failure(it) }
        try {
            onProgress(0.15f)
            val jsonPayload = backupService.buildBackupJson().getOrElse {
                return@withContext Result.failure(it)
            }
            onProgress(0.50f)
            val reqBody = jsonPayload.toRequestBody("application/json; charset=utf-8".toMediaType())
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", "PerfectMemory-Android")
                .header("Content-Type", "application/json")
                .post(reqBody)
            if (config.authToken.isNotBlank()) {
                builder.header("Authorization", "Bearer ${config.authToken.trim()}")
            }
            onProgress(0.75f)
            client.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Backup failed (HTTP ${resp.code})"))
                }
                onProgress(1.0f)
                Result.success(System.currentTimeMillis())
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Cloud backup failed: ${e.localizedMessage ?: "network error"}"))
        }
    }
}
