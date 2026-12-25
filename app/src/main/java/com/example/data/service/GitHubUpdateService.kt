package com.example.data.service

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

data class ReleaseCheckResult(
    val release: GitHubReleaseInfo?,
    val hasNewerVersion: Boolean,
    val checkedAtMs: Long
)

sealed class InstallLaunchResult {
    data class Launched(val message: String) : InstallLaunchResult()
    data class PermissionRequired(val message: String) : InstallLaunchResult()
    data class Failed(val errorMessage: String) : InstallLaunchResult()
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun installApk(context: Context, apkFile: File): InstallLaunchResult {
    return try {
        val exists = apkFile.exists()
        val sizeBytes = if (exists) apkFile.length() else 0L
        if (!exists || sizeBytes <= GitHubUpdateService.MIN_VALID_APK_BYTES) {
            return InstallLaunchResult.Failed(
                "IllegalStateException: APK missing or incomplete (exists=$exists, size=$sizeBytes bytes, path=${apkFile.absolutePath})"
            )
        }

        val launchContext = context.findActivity() ?: context

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            launchContext.startActivity(permIntent)
            return InstallLaunchResult.PermissionRequired(
                "Allow 'Install unknown apps' permission, then return and tap Install"
            )
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launchContext.startActivity(installIntent)
        InstallLaunchResult.Launched("Opening Android installer for ${apkFile.name}…")
    } catch (e: Throwable) {
        InstallLaunchResult.Failed("${e.javaClass.simpleName}: ${e.message ?: "Unknown error"}")
    }
}

interface ApkInstallerHook {
    fun launchUpdateInstall(context: Context, release: GitHubReleaseInfo, apkFile: File?): InstallLaunchResult
    fun openInBrowser(context: Context, release: GitHubReleaseInfo): InstallLaunchResult
}

class DefaultApkInstallerHook : ApkInstallerHook {
    override fun launchUpdateInstall(
        context: Context,
        release: GitHubReleaseInfo,
        apkFile: File?
    ): InstallLaunchResult {
        if (apkFile == null) {
            return InstallLaunchResult.Failed(
                "IllegalStateException: No downloaded APK file path available for ${release.tagName}."
            )
        }
        return installApk(context, apkFile)
    }

    override fun openInBrowser(context: Context, release: GitHubReleaseInfo): InstallLaunchResult {
        return try {
            val directUrl = release.apkDownloadUrl?.takeIf { it.isNotBlank() }
                ?: GitHubUpdateService.buildDirectApkUrl(
                    GitHubUpdateService.DEFAULT_OWNER,
                    GitHubUpdateService.DEFAULT_REPO,
                    release.tagName
                )
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(directUrl))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            (context.findActivity() ?: context).startActivity(browserIntent)
            InstallLaunchResult.Launched("Opened APK download in browser.")
        } catch (e: Throwable) {
            InstallLaunchResult.Failed("${e.javaClass.simpleName}: ${e.message ?: "Unable to open browser"}")
        }
    }
}

class GitHubUpdateService(
    private val installerHook: ApkInstallerHook = DefaultApkInstallerHook(),
    private val clock: () -> Long = System::currentTimeMillis,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    private val isDownloading = AtomicBoolean(false)
    /**
     * Checks the latest GitHub release using ONLY the normal GitHub web URL redirect
     * (never touches api.github.com, so it has zero API rate limit).
     */
    suspend fun checkLatestRelease(
        owner: String,
        repo: String,
        currentVersion: String
    ): Result<ReleaseCheckResult> = withContext(Dispatchers.IO) {
        val cleanOwner = owner.trim().ifBlank { DEFAULT_OWNER }
        val cleanRepo = repo.trim().ifBlank { DEFAULT_REPO }
        val now = clock()
        val latestUrl = "https://github.com/$cleanOwner/$cleanRepo/releases/latest"

        try {
            var response = requestRedirectLocation(latestUrl, method = "HEAD")
            // Some networks or proxies reject HEAD with 405/501; fall back to lightweight GET without redirects.
            if (response.code == HttpURLConnection.HTTP_BAD_METHOD || response.code == HttpURLConnection.HTTP_NOT_IMPLEMENTED) {
                response = requestRedirectLocation(latestUrl, method = "GET")
            }

            if (response.code == HttpURLConnection.HTTP_NOT_FOUND) {
                return@withContext Result.success(
                    ReleaseCheckResult(
                        release = null,
                        hasNewerVersion = false,
                        checkedAtMs = now
                    )
                )
            }

            val location = response.location
            if (location.isNullOrBlank()) {
                return@withContext if (response.code in 200..299 || response.code in 300..399) {
                    Result.success(
                        ReleaseCheckResult(
                            release = null,
                            hasNewerVersion = false,
                            checkedAtMs = now
                        )
                    )
                } else {
                    Result.failure(IllegalStateException("Unable to check releases (HTTP ${response.code})."))
                }
            }

            val tagName = extractTagFromLocation(location)
                ?: return@withContext Result.success(
                    ReleaseCheckResult(
                        release = null,
                        hasNewerVersion = false,
                        checkedAtMs = now
                    )
                )

            val versionClean = normalizeVersion(tagName)
            val hasNewer = isNewerSemanticVersion(versionClean, normalizeVersion(currentVersion))
            val release = GitHubReleaseInfo(
                tagName = tagName,
                versionClean = versionClean,
                releaseTitle = "Perfect Memory $tagName",
                changelog = "A new version ($tagName) is ready on GitHub Releases.\n\nTap \"Update Now\" to download and install $APK_FILE_NAME directly inside the app.",
                publishedAt = "",
                htmlUrl = buildReleasePageUrl(cleanOwner, cleanRepo, tagName),
                apkDownloadUrl = buildDirectApkUrl(cleanOwner, cleanRepo, tagName),
                apkAssetName = APK_FILE_NAME,
                apkSizeBytes = 0L
            )

            Result.success(
                ReleaseCheckResult(
                    release = release,
                    hasNewerVersion = hasNewer,
                    checkedAtMs = now
                )
            )
        } catch (_: Exception) {
            Result.failure(IllegalStateException("Offline or unable to reach GitHub."))
        }
    }

    private data class RedirectResponse(val code: Int, val location: String?)

    private fun requestRedirectLocation(urlString: String, method: String): RedirectResponse {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            instanceFollowRedirects = false
            useCaches = false
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "*/*")
        }
        return try {
            val code = connection.responseCode
            val location = connection.getHeaderField("Location")
                ?: connection.headerFields.entries
                    .firstOrNull { it.key.equals("location", ignoreCase = true) }
                    ?.value
                    ?.firstOrNull()
            RedirectResponse(code = code, location = location)
        } finally {
            connection.disconnect()
        }
    }

    fun downloadReleaseApk(
        context: Context,
        release: GitHubReleaseInfo
    ): Flow<DownloadProgressState> = flow {
        val url = release.apkDownloadUrl
        if (url.isNullOrBlank() || !url.startsWith("https://github.com/")) {
            emit(DownloadProgressState.Failed("Invalid APK download URL for ${release.tagName}."))
            return@flow
        }

        if (!isDownloading.compareAndSet(false, true)) {
            return@flow
        }

        val updatesDir = File(context.cacheDir, "updates")
        val fileName = (release.apkAssetName ?: APK_FILE_NAME)
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val destFile = File(updatesDir, fileName)
        val tempFile = File(updatesDir, "app-debug.apk.tmp")

        try {
            updatesDir.mkdirs()
            if (!updatesDir.exists() && !updatesDir.mkdirs()) {
                emit(DownloadProgressState.Failed("Could not create update folder: ${updatesDir.absolutePath}"))
                return@flow
            }
            if (tempFile.exists()) tempFile.delete()

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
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

                // Stream completely into a fresh .tmp file, flush/sync, and close before moving.
                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var read: Int
                        var totalRead = 0L
                        var lastEmit = 0L
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            totalRead += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmit > 80L || (totalBytes > 0L && totalRead == totalBytes)) {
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
                        output.flush()
                        runCatching { output.fd.sync() }
                    }
                }

                if (!tempFile.exists() || tempFile.length() <= MIN_VALID_APK_BYTES) {
                    val actualSize = if (tempFile.exists()) tempFile.length() else 0L
                    if (tempFile.exists()) tempFile.delete()
                    emit(DownloadProgressState.Failed("Downloaded APK is incomplete ($actualSize bytes)."))
                    return@flow
                }

                if (destFile.exists()) destFile.delete()
                val renamed = tempFile.renameTo(destFile)
                if (!renamed) {
                    if (!tempFile.exists()) {
                        emit(DownloadProgressState.Failed("Download interrupted: temporary APK disappeared before finalizing."))
                        return@flow
                    }
                    tempFile.copyTo(destFile, overwrite = true)
                    tempFile.delete()
                }

                if (!destFile.exists() || destFile.length() <= MIN_VALID_APK_BYTES) {
                    val actualSize = if (destFile.exists()) destFile.length() else 0L
                    emit(DownloadProgressState.Failed("Saved APK verification failed ($actualSize bytes)."))
                    return@flow
                }

                val sizeMb = "%.1f MB".format(destFile.length() / (1024f * 1024f))
                emit(
                    DownloadProgressState.ReadyToInstall(
                        filePath = destFile.absolutePath,
                        fileName = destFile.name,
                        message = "Downloaded ${destFile.name} ($sizeMb). Tap Install to launch the Android installer."
                    )
                )
            }
        } catch (e: Exception) {
            if (tempFile.exists()) tempFile.delete()
            emit(DownloadProgressState.Failed("Download interrupted: ${e.javaClass.simpleName}: ${e.localizedMessage ?: "Network error"}"))
        } finally {
            isDownloading.set(false)
        }
    }.flowOn(Dispatchers.IO)

    fun triggerInstall(context: Context, release: GitHubReleaseInfo, filePath: String?): InstallLaunchResult {
        val file = filePath?.takeIf { it.isNotBlank() }?.let { File(it) }
        return installerHook.launchUpdateInstall(context, release, file)
    }

    fun openReleaseApkInBrowser(context: Context, release: GitHubReleaseInfo): InstallLaunchResult {
        return installerHook.openInBrowser(context, release)
    }

    companion object {
        const val DEFAULT_OWNER = "jadidvau"
        const val DEFAULT_REPO = "My-Memory-"
        const val USER_AGENT = "PerfectMemory-Android"
        const val APK_FILE_NAME = "app-debug.apk"
        const val MIN_VALID_APK_BYTES = 1_000_000L

        fun extractTagFromLocation(location: String): String? {
            val marker = "/tag/"
            val idx = location.indexOf(marker)
            if (idx == -1) return null
            val rawTag = location.substring(idx + marker.length)
                .substringBefore("?")
                .substringBefore("#")
                .substringBefore("/")
                .trim()
            if (rawTag.isEmpty()) return null
            return runCatching { Uri.decode(rawTag) }.getOrDefault(rawTag).ifBlank { null }
        }

        fun buildReleasePageUrl(owner: String, repo: String, tagName: String): String {
            return "https://github.com/$owner/$repo/releases/tag/$tagName"
        }

        fun buildDirectApkUrl(owner: String, repo: String, tagName: String): String {
            return "https://github.com/$owner/$repo/releases/download/$tagName/$APK_FILE_NAME"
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
