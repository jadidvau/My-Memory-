package com.example.data.service

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetAddress
import java.util.concurrent.TimeUnit

data class LinkPreview(
    val url: String,
    val title: String,
    val host: String
)

object LinkPreviewService {
    private val urlRegex = Regex("""https://[^\s<>"')\]}]+""", RegexOption.IGNORE_CASE)
    private val titleRegex = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val cache = LinkedHashMap<String, LinkPreview>()

    fun extractUrls(text: String): List<String> {
        if (text.isBlank() || !text.contains("https://", ignoreCase = true)) return emptyList()
        return urlRegex.findAll(text)
            .map { it.value.trimEnd('.', ',', ';', ':') }
            .filter { isSafePublicHttpsUrl(it) }
            .distinct()
            .take(5)
            .toList()
    }

    private fun isSafePublicHttpsUrl(rawUrl: String): Boolean {
        val uri = try { Uri.parse(rawUrl) } catch (_: Exception) { return false }
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase()?.trim() ?: return false
        if (host.isBlank() || host == "localhost" || host.endsWith(".local")) return false
        if (host.startsWith("127.") || host.startsWith("10.") || host.startsWith("192.168.") || host == "::1") {
            return false
        }
        return true
    }

    suspend fun fetchTitle(rawUrl: String): Result<LinkPreview> = withContext(Dispatchers.IO) {
        if (!isSafePublicHttpsUrl(rawUrl)) {
            return@withContext Result.failure(IllegalArgumentException("Unsupported URL"))
        }
        synchronized(cache) {
            cache[rawUrl]?.let { return@withContext Result.success(it) }
        }
        try {
            val host = Uri.parse(rawUrl).host.orEmpty().removePrefix("www.")
            // Extra private-IP guard on resolved host
            val addr = try { InetAddress.getByName(host) } catch (_: Exception) { null }
            if (addr != null && (addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress)) {
                return@withContext Result.failure(IllegalArgumentException("Blocked local host"))
            }

            val request = Request.Builder()
                .url(rawUrl)
                .header("User-Agent", "PerfectMemory-Android")
                .header("Accept", "text/html,application/xhtml+xml")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("HTTP ${response.code}"))
                }
                val contentType = response.header("Content-Type").orEmpty()
                if (contentType.isNotBlank() && !contentType.contains("html", ignoreCase = true) && !contentType.contains("text", ignoreCase = true)) {
                    val preview = LinkPreview(rawUrl, host.ifBlank { rawUrl }, host)
                    return@withContext Result.success(preview)
                }
                val stream = response.body?.byteStream() ?: return@withContext Result.failure(IllegalStateException("Empty body"))
                val buffer = ByteArray(64 * 1024) // Cap read to 64 KB
                var totalRead = 0
                while (totalRead < buffer.size) {
                    val n = stream.read(buffer, totalRead, buffer.size - totalRead)
                    if (n <= 0) break
                    totalRead += n
                    val snippet = String(buffer, 0, totalRead, Charsets.UTF_8)
                    if (snippet.contains("</title>", ignoreCase = true) || snippet.contains("</head>", ignoreCase = true)) break
                }
                val html = String(buffer, 0, totalRead, Charsets.UTF_8)
                val rawTitle = titleRegex.find(html)?.groupValues?.getOrNull(1)
                    ?.replace(Regex("""\s+"""), " ")
                    ?.trim()
                val title = rawTitle?.takeIf { it.isNotBlank() }?.let { decodeHtml(it) }?.take(96)
                    ?: host.ifBlank { rawUrl }
                val preview = LinkPreview(rawUrl, title, host)
                synchronized(cache) {
                    if (cache.size > 60) cache.keys.firstOrNull()?.let { cache.remove(it) }
                    cache[rawUrl] = preview
                }
                Result.success(preview)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun decodeHtml(input: String): String = input
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&#x27;", "'")
        .replace("&ndash;", "–")
        .replace("&mdash;", "—")
        .replace("&nbsp;", " ")
}
