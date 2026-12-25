package com.example.data.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.DownloadProgressState
import com.example.data.model.GitHubReleaseInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class CachedGitHubRelease(
    val repoKey: String,
    val jsonBody: String,
    val etag: String?,
    val timestampMs: Long
)

data class ReleaseCheckResult(
    val release: GitHubReleaseInfo?,
    val hasNewerVersion: Boolean,
    val fromCache: Boolean,
    val checkedAtMs: Long
)

interface GitHubReleaseCache {
    suspend fun getCachedRelease(repoKey: String): CachedGitHubRelease?
    suspend fun saveCachedRelease(cache: CachedGitHubRelease)
}

interface ApkInstallerHook {
    fun launchUpdateInstall(context: Context, release: GitHubReleaseInfo, apkFile: File?): Result<String>
}

class DefaultApkInstallerHook : ApkInstallerHook {
    override fun launchUpdateInstall(
        context: Context,
        release: GitHubReleaseInfo,
        apkFile: File?
    ): Result<String> {
        return try {
            if (apkFile != null && apkFile.exists()) {
                val contentUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    apkFile
                )
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(contentUri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (installIntent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(installIntent)
                    return Result.success("Opening Android installer for ${release.tagName}")
                }
            }
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(browserIntent)
            Result.success("Opened release ${release.tagName}")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

class GitHubUpdateService(
    private val installerHook: ApkInstallerHook = DefaultApkInstallerHook(),
    private val releaseCache: GitHubReleaseCache? = null,
    private val clock: () -> Long = System::currentTimeMillis,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()
) {
    suspend fun checkLatestRelease(
        owner: String,
        repo: String,
        currentVersion: String,
        forceRefresh: Boolean = false
    ): Result<ReleaseCheckResult> = withContext(Dispatchers.IO) {
        val cleanOwner = owner.trim().ifBlank { DEFAULT_OWNER }
        val cleanRepo = repo.trim().ifBlank { DEFAULT_REPO }
        val cacheKey = "$cleanOwner/$cleanRepo"
        val now = clock()
        val cached = releaseCache?.getCachedRelease(cacheKey)

        // Return cached response for 6 hours to avoid hitting GitHub API rate limits
        if (!forceRefresh && cached != null && (now - cached.timestampMs) in 0L until CACHE_TTL_MS) {
            return@withContext parseCachedBody(
                jsonBody = cached.jsonBody,
                cleanOwner = cleanOwner,
                cleanRepo = cleanRepo,
                currentVersion = currentVersion,
                fromCache = true,
                checkedAtMs = cached.timestampMs
            )
        }

        val url = "https://api.github.com/repos/$cleanOwner/$cleanRepo/releases/latest"
        val userAgent = buildUserAgent(currentVersion, cleanOwner, cleanRepo)
        try {
            val requestBuilder = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", GITHUB_API_VERSION)
                .header("User-Agent", userAgent)

            if (cached != null && !cached.etag.isNullOrBlank()) {
                requestBuilder.header("If-None-Match", cached.etag)
            }

            client.newCall(requestBuilder.build()).execute().use { response ->
                // HTTP 304 Not Modified reuses cached body and does not consume rate-limit quota
                if (response.code == 304 && cached != null) {
                    val refreshed = cached.copy(timestampMs = now)
                    releaseCache?.saveCachedRelease(refreshed)
                    return@withContext parseCachedBody(
                        jsonBody = cached.jsonBody,
                        cleanOwner = cleanOwner,
                        cleanRepo = cleanRepo,
                        currentVersion = currentVersion,
                        fromCache = true,
                        checkedAtMs = now
                    )
                }

                if (response.code == 404) {
                    releaseCache?.saveCachedRelease(
                        CachedGitHubRelease(
                            repoKey = cacheKey,
                            jsonBody = NO_RELEASE_SENTINEL,
                            etag = response.header("ETag"),
                            timestampMs = now
                        )
                    )
                    return@withContext Result.success(
                        ReleaseCheckResult(
                            release = null,
                            hasNewerVersion = false,
                            fromCache = false,
                            checkedAtMs = now
                        )
                    )
                }

                if (!response.isSuccessful) {
                    val reason = when (response.code) {
                        403, 429 -> "GitHub API rate limit reached."
                        else -> "HTTP ${response.code}"
                    }
                    return@withContext Result.failure(IllegalStateException(reason))
                }

                val body = response.body?.string() ?: return@withContext Result.failure(
                    IllegalStateException("Empty response from GitHub.")
                )
                val parsed = parseReleaseJson(body, cleanOwner, cleanRepo)
                releaseCache?.saveCachedRelease(
                    CachedGitHubRelease(
                        repoKey = cacheKey,
                        jsonBody = body,
                        etag = response.header("ETag"),
                        timestampMs = now
                    )
                )
                val hasNewer = isNewerSemanticVersion(parsed.versionClean, normalizeVersion(currentVersion))
                Result.success(
                    ReleaseCheckResult(
                        release = parsed,
                        hasNewerVersion = hasNewer,
                        fromCache = false,
                        checkedAtMs = now
                    )
                )
            }
        } catch (_: Exception) {
            Result.failure(IllegalStateException("Offline or unable to reach GitHub."))
        }
    }

    private fun parseCachedBody(
        jsonBody: String,
        cleanOwner: String,
        cleanRepo: String,
        currentVersion: String,
        fromCache: Boolean,
        checkedAtMs: Long
    ): Result<ReleaseCheckResult> {
        if (jsonBody == NO_RELEASE_SENTINEL) {
            return Result.success(
                ReleaseCheckResult(
                    release = null,
                    hasNewerVersion = false,
                    fromCache = fromCache,
                    checkedAtMs = checkedAtMs
                )
            )
        }
        return try {
            val release = parseReleaseJson(jsonBody, cleanOwner, cleanRepo)
            val hasNewer = isNewerSemanticVersion(release.versionClean, normalizeVersion(currentVersion))
            Result.success(
                ReleaseCheckResult(
                    release = release,
                    hasNewerVersion = hasNewer,
                    fromCache = fromCache,
                    checkedAtMs = checkedAtMs
                )
            )
        } catch (_: Exception) {
            Result.failure(IllegalStateException("Cached release data is invalid."))
        }
    }

    private fun parseReleaseJson(body: String, cleanOwner: String, cleanRepo: String): GitHubReleaseInfo {
        val json = JSONObject(body)
        val tagName = json.optString("tag_name", "v0.0.0")
        val versionClean = normalizeVersion(tagName)
        val name = json.optString("name").ifBlank { "Release $tagName" }
        val notes = json.optString("body").ifBlank { "Maintenance update." }
        val publishedAt = json.optString("published_at", "").take(10)
        val htmlUrl = json.optString("html_url", "https://github.com/$cleanOwner/$cleanRepo/releases")

        var apkUrl: String? = null
        var apkName: String? = null
        var apkSize = 0L
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val aName = asset.optString("name", "")
                if (aName.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url", null)
                    apkName = aName
                    apkSize = asset.optLong("size", 0L)
                    break
                }
            }
        }

        return GitHubReleaseInfo(
            tagName = tagName,
            versionClean = versionClean,
            releaseTitle = name,
            changelog = notes,
            publishedAt = publishedAt,
            htmlUrl = htmlUrl,
            apkDownloadUrl = apkUrl,
            apkAssetName = apkName,
            apkSizeBytes = apkSize
        )
    }

    fun downloadReleaseApk(
        context: Context,
        release: GitHubReleaseInfo,
        currentVersion: String = release.versionClean
    ): Flow<DownloadProgressState> = flow {
        val url = release.apkDownloadUrl
        if (url.isNullOrBlank()) {
            emit(DownloadProgressState.Failed("No .apk asset attached to ${release.tagName}."))
            return@flow
        }

        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", buildUserAgent(currentVersion, DEFAULT_OWNER, DEFAULT_REPO))
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    emit(DownloadProgressState.Failed("Download failed (HTTP ${response.code})."))
                    return@flow
                }
                val body = response.body ?: run {
                    emit(DownloadProgressState.Failed("Empty APK stream."))
                    return@flow
                }
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes
                val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
                val fileName = release.apkAssetName?.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    ?: "$DEFAULT_REPO-${release.versionClean}.apk"
                val destFile = File(updatesDir, fileName)

                body.byteStream().use { input ->
                    FileOutputStream(destFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var read: Int
                        var totalRead = 0L
                        var lastEmit = 0L
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            totalRead += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmit > 80L || totalRead == totalBytes) {
                                lastEmit = now
                                val fraction = if (totalBytes > 0L) {
                                    (totalRead.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                } else 0f
                                emit(
                                    DownloadProgressState.Downloading(
                                        bytesDownloaded = totalRead,
                                        totalBytes = totalBytes,
                                        progressFraction = fraction
                                    )
                                )
                            }
                        }
                    }
                }

                emit(
                    DownloadProgressState.ReadyToInstall(
                        filePath = destFile.absolutePath,
                        fileName = destFile.name,
                        message = "Downloaded ${destFile.name}. Ready to install."
                    )
                )
            }
        } catch (e: Exception) {
            emit(DownloadProgressState.Failed("Download interrupted: ${e.localizedMessage ?: "Network error"}"))
        }
    }.flowOn(Dispatchers.IO)

    fun triggerInstall(context: Context, release: GitHubReleaseInfo, filePath: String?): Result<String> {
        val file = filePath?.takeIf { it.isNotBlank() }?.let { File(it) }
        return installerHook.launchUpdateInstall(context, release, file)
    }

    companion object {
        const val DEFAULT_OWNER = "jadidvau"
        const val DEFAULT_REPO = "My-Memory-"
        const val CACHE_TTL_MS = 6L * 60L * 60L * 1000L
        private const val GITHUB_API_VERSION = "2022-11-28"
        private const val NO_RELEASE_SENTINEL = "__NO_PUBLISHED_RELEASE__"

        fun buildUserAgent(version: String, owner: String, repo: String): String {
            return "PerfectMemory-Android/$version (+https://github.com/$owner/$repo)"
        }

        fun normalizeVersion(raw: String): String {
            return raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")
        }

        fun isNewerSemanticVersion(remote: String, local: String): Boolean {
            val rParts = remote.split(".").map { it.toIntOrNull() ?: 0 }
            val lParts = local.split(".").map { it.toIntOrNull() ?: 0 }
            val maxLen = maxOf(rParts.size, lParts.size)
            for (i in 0 until maxLen) {
                val r = rParts.getOrElse(i) { 0 }
                val l = lParts.getOrElse(i) { 0 }
                if (r > l) return true
                if (r < l) return false
            }
            return false
        }
    }
}
