package com.cartvr.app.data.recipe

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class YouTubeMetadata(
    val url: String,
    val title: String,
    val description: String
)

/**
 * Lightweight metadata fetcher for public YouTube & YouTube Shorts links.
 * Grabs title and full video description so recipes listed in Shorts descriptions
 * extract cleanly without needing the built-in browser unless it fails.
 */
object YouTubeRecipeFetcher {

    private val json = Json { ignoreUnknownKeys = true }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    suspend fun fetch(url: String): YouTubeMetadata? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                )
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()

            val html = client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) null else resp.body?.string()
            }

            if (!html.isNullOrBlank()) {
                val playerJson = extractBalancedJsonObject(html, "ytInitialPlayerResponse")
                if (playerJson != null) {
                    val root = runCatching { json.parseToJsonElement(playerJson).jsonObject }.getOrNull()
                    val details = root?.get("videoDetails")?.jsonObject
                    val title = details?.get("title")?.jsonPrimitive?.content?.trim().orEmpty()
                    val description = details?.get("shortDescription")?.jsonPrimitive?.content?.trim().orEmpty()
                    if (title.isNotEmpty() || description.isNotEmpty()) {
                        return@withContext YouTubeMetadata(
                            url = url,
                            title = title,
                            description = description
                        )
                    }
                }
            }

            // Lightweight oEmbed fallback for title when player JSON isn't present
            val encoded = URLEncoder.encode(url, "UTF-8")
            val oembedReq = Request.Builder()
                .url("https://www.youtube.com/oembed?url=$encoded&format=json")
                .build()
            val oembedBody = client.newCall(oembedReq).execute().use { resp ->
                if (!resp.isSuccessful) null else resp.body?.string()
            }
            if (!oembedBody.isNullOrBlank()) {
                val obj = runCatching { json.parseToJsonElement(oembedBody).jsonObject }.getOrNull()
                val title = obj?.get("title")?.jsonPrimitive?.content?.trim().orEmpty()
                if (title.isNotEmpty()) {
                    return@withContext YouTubeMetadata(
                        url = url,
                        title = title,
                        description = ""
                    )
                }
            }

            null
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        }
    }

    private fun extractBalancedJsonObject(html: String, marker: String): String? {
        val markerIdx = html.indexOf(marker)
        if (markerIdx < 0) return null
        val startBrace = html.indexOf('{', markerIdx)
        if (startBrace < 0) return null

        var depth = 0
        var inString = false
        var escaped = false
        val limit = (startBrace + 350_000).coerceAtMost(html.length)
        for (i in startBrace until limit) {
            val ch = html[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) {
                            return html.substring(startBrace, i + 1)
                        }
                    }
                }
            }
        }
        return null
    }
}
