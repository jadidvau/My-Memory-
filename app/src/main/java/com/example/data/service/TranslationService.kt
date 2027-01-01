package com.example.data.service

import com.example.ui.theme.containsBangla
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class TranslationResult(
    val sourceText: String,
    val translatedText: String,
    val fromLang: String,
    val toLang: String
)

object TranslationService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /**
     * Translates between Bangla and English using the free MyMemory API (no API key).
     * Automatically detects direction based on script when [forceLangPair] is null.
     */
    suspend fun translateBnEn(
        text: String,
        forceLangPair: String? = null
    ): Result<TranslationResult> = withContext(Dispatchers.IO) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter some text to translate."))
        }
        val pair = forceLangPair ?: if (containsBangla(trimmed)) "bn|en" else "en|bn"
        val (fromLang, toLang) = pair.split("|").let {
            (it.getOrNull(0) ?: "bn") to (it.getOrNull(1) ?: "en")
        }

        try {
            // MyMemory free GET limit works best on <= 450-char chunks; split on newlines/sentences if longer.
            val chunks = chunkText(trimmed, 420)
            val outChunks = mutableListOf<String>()
            for (chunk in chunks) {
                val encoded = URLEncoder.encode(chunk, "UTF-8")
                val url = "https://api.mymemory.translated.net/get?q=$encoded&langpair=$pair"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "PerfectMemory-Android")
                    .header("Accept", "application/json")
                    .build()

                val translatedChunk = client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("Translation service unavailable (HTTP ${response.code})"))
                    }
                    val body = response.body?.string() ?: return@withContext Result.failure(IllegalStateException("Empty translation response"))
                    val root = JSONObject(body)
                    val status = root.optInt("responseStatus", 200)
                    val data = root.optJSONObject("responseData")
                    val candidate = data?.optString("translatedText", "").orEmpty().trim()
                    if (status != 200 && candidate.isBlank()) {
                        return@withContext Result.failure(IllegalStateException(root.optString("responseDetails", "Translation failed")))
                    }
                    decodeHtmlEntities(candidate.ifBlank { chunk })
                }
                outChunks.add(translatedChunk)
            }
            val finalText = outChunks.joinToString("\n").trim()
            Result.success(
                TranslationResult(
                    sourceText = trimmed,
                    translatedText = finalText,
                    fromLang = fromLang,
                    toLang = toLang
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Offline or translation unavailable."))
        }
    }

    private fun chunkText(input: String, maxLen: Int): List<String> {
        if (input.length <= maxLen) return listOf(input)
        val result = mutableListOf<String>()
        val paragraphs = input.split("\n")
        val current = StringBuilder()
        for (p in paragraphs) {
            if (current.length + p.length + 1 <= maxLen) {
                if (current.isNotEmpty()) current.append('\n')
                current.append(p)
            } else {
                if (current.isNotEmpty()) {
                    result.add(current.toString())
                    current.clear()
                }
                if (p.length <= maxLen) {
                    current.append(p)
                } else {
                    var start = 0
                    while (start < p.length) {
                        val end = (start + maxLen).coerceAtMost(p.length)
                        result.add(p.substring(start, end))
                        start = end
                    }
                }
            }
        }
        if (current.isNotEmpty()) result.add(current.toString())
        return result
    }

    private fun decodeHtmlEntities(input: String): String = input
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
}
