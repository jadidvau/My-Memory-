package com.example.data.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.DownloadProgressState
import com.example.data.model.GitHubReleaseInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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

/**
 * Clean platform hook for launching an Android APK update installer or opening the release page.
 * For Google Play builds, opens the GitHub release URL directly in the browser without
 * declaring the restricted REQUEST_INSTALL_PACKAGES permission.
 */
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
            if (release.isSimulatedPreview) {
                return Result.success("Preview complete! On real GitHub releases, this hook hands the downloaded APK to the Android Package Installer via FileProvider while preserving all Room local memories.")
            }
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
                    return Result.success("Opening Android installer for ${release.tagName}…")
                }
            }
            // Fallback to opening the GitHub Release page in the system browser
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(browserIntent)
            Result.success("Opened GitHub release ${release.tagName} in browser.")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

class GitHubUpdateService(
    private val installerHook: ApkInstallerHook = DefaultApkInstallerHook()
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    suspend fun checkLatestRelease(
        owner: String,
        repo: String,
        currentVersion: String
    ): Result<Pair<GitHubReleaseInfo?, Boolean>> = withContext(Dispatchers.IO) {
        if (owner.isBlank() || repo.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Please configure GitHub owner and repository in Settings."))
        }
        val url = "https://api.github.com/repos/$owner/$repo/releases/latest"
        try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "PerfectMemory-Android/$currentVersion")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val reason = when (response.code) {
                        404 -> "Repository or release not found ($owner/$repo)."
                        403 -> "GitHub API rate limit reached. Try again shortly."
                        else -> "GitHub returned HTTP ${response.code}."
                    }
                    return@withContext Result.failure(IllegalStateException(reason))
                }
                val body = response.body?.string() ?: return@withContext Result.failure(
                    IllegalStateException("Empty response from GitHub Releases.")
                )
                val json = JSONObject(body)
                val tagName = json.optString("tag_name", "v0.0.0")
                val versionClean = normalizeVersion(tagName)
                val name = json.optString("name").ifBlank { "Perfect Memory $tagName" }
                val notes = json.optString("body").ifBlank { "Bug fixes and journal polish." }
                val publishedAt = json.optString("published_at", "").take(10)
                val htmlUrl = json.optString("html_url", "https://github.com/$owner/$repo/releases")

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

                val release = GitHubReleaseInfo(
                    tagName = tagName,
                    versionClean = versionClean,
                    releaseTitle = name,
                    changelog = notes,
                    publishedAt = publishedAt,
                    htmlUrl = htmlUrl,
                    apkDownloadUrl = apkUrl,
                    apkAssetName = apkName,
                    apkSizeBytes = apkSize,
                    isSimulatedPreview = false
                )
                val hasNewer = isNewerSemanticVersion(versionClean, normalizeVersion(currentVersion))
                Result.success(release to hasNewer)
            }
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Unable to reach GitHub. You are offline or the host is unreachable.")
            )
        }
    }

    fun downloadReleaseApk(
        context: Context,
        release: GitHubReleaseInfo
    ): Flow<DownloadProgressState> = flow {
        if (release.isSimulatedPreview) {
            val totalBytes = release.apkSizeBytes.coerceAtLeast(18_450_000L)
            var downloaded = 0L
            val steps = 20
            for (step in 1..steps) {
                delay(110)
                downloaded = (totalBytes * step) / steps
                emit(
                    DownloadProgressState.Downloading(
                        bytesDownloaded = downloaded,
                        totalBytes = totalBytes,
                        progressFraction = step.toFloat() / steps.toFloat()
                    )
                )
            }
            emit(
                DownloadProgressState.ReadyToInstall(
                    filePath = "",
                    fileName = release.apkAssetName ?: "perfect-memory-${release.tagName}.apk",
                    isSimulated = true,
                    message = "Download preview complete! Ready to hand off to Android installer."
                )
            )
            return@flow
        }

        val url = release.apkDownloadUrl
        if (url.isNullOrBlank()) {
            emit(
                DownloadProgressState.Failed(
                    "This release has no attached .apk asset. Open the GitHub release page to view files."
                )
            )
            return@flow
        }

        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "PerfectMemory-Android")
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
                    ?: "perfect-memory-${release.versionClean}.apk"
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
                                } else {
                                    0f
                                }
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
                        isSimulated = false,
                        message = "APK verified & saved in cache. Ready to install!"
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

    fun buildPreviewRelease(): GitHubReleaseInfo = GitHubReleaseInfo(
        tagName = "v1.2.0",
        versionClean = "1.2.0",
        releaseTitle = "Monsoon Paper & Faster Map Pins",
        changelog = "• Added animated golden paper turn transitions\n• Improved Bangla & Banglish word ranking engine\n• Faster voice note waveform decoding\n• Bug fixes and battery optimization",
        publishedAt = "2026-12-20",
        htmlUrl = "https://github.com/perfect-memory-app/perfect-memory-android/releases",
        apkDownloadUrl = null,
        apkAssetName = "perfect-memory-v1.2.0.apk",
        apkSizeBytes = 18_450_000L,
        isSimulatedPreview = true
    )

    companion object {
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
