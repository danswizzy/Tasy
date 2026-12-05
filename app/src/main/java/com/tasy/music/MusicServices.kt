package com.tasy.music

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class Track(val id: String, val title: String, val artist: String, val thumbnail: String)
data class LyricLine(val timeMs: Long, val text: String)

private val http = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(20, TimeUnit.SECONDS)
    .build()

object YouTubeApi {
    suspend fun search(query: String): List<Track> = withContext(Dispatchers.IO) {
        val key = BuildConfig.YOUTUBE_API_KEY
        require(key.isNotBlank()) { "YouTube Data API key is missing. Add YOUTUBE_API_KEY to local.properties and rebuild." }
        val url = "https://www.googleapis.com/youtube/v3/search".toHttpUrl().newBuilder()
            .addQueryParameter("part", "snippet")
            .addQueryParameter("q", query)
            .addQueryParameter("type", "video")
            .addQueryParameter("videoCategoryId", "10")
            .addQueryParameter("maxResults", "20")
            .addQueryParameter("key", key)
            .build()
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        http.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching { JSONObject(body).getJSONObject("error").getString("message") }.getOrNull()
                error(message ?: "YouTube search failed (${response.code}).")
            }
            val items = JSONObject(body).optJSONArray("items") ?: JSONArray()
            buildList {
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    val id = item.optJSONObject("id")?.optString("videoId").orEmpty()
                    val snippet = item.optJSONObject("snippet") ?: continue
                    if (id.isBlank()) continue
                    val thumbs = snippet.optJSONObject("thumbnails")
                    val thumbnail = thumbs?.optJSONObject("high")?.optString("url")
                        ?: thumbs?.optJSONObject("medium")?.optString("url")
                        ?: thumbs?.optJSONObject("default")?.optString("url").orEmpty()
                    add(Track(id, snippet.optString("title", "Unknown track"), snippet.optString("channelTitle", "Unknown artist"), thumbnail))
                }
            }
        }
    }
}

object LyricsApi {
    private val timestamp = Regex("\\[(\\d{2}):(\\d{2})(?:\\.(\\d{2,3}))?](.*)")

    suspend fun fetch(track: Track): List<LyricLine> = withContext(Dispatchers.IO) {
        val url = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", "${track.artist} ${track.title}")
            .build()
        val request = Request.Builder().url(url).header("Accept", "application/json").header("User-Agent", "TasyAndroid/1.0 (Android music player)").build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Lyrics service returned ${response.code}.")
            val items = JSONArray(response.body?.string().orEmpty())
            val candidates = (0 until items.length()).mapNotNull { items.optJSONObject(it) }
            val chosen = candidates.firstOrNull { !it.optString("syncedLyrics").isNullOrBlank() }
                ?: return@withContext emptyList()
            parse(chosen.optString("syncedLyrics"))
        }
    }

    private fun parse(lrc: String): List<LyricLine> = lrc.lineSequence().flatMap { row ->
        val match = timestamp.find(row) ?: return@flatMap emptySequence()
        val minutes = match.groupValues[1].toLongOrNull() ?: return@flatMap emptySequence()
        val seconds = match.groupValues[2].toLongOrNull() ?: return@flatMap emptySequence()
        val fractionRaw = match.groupValues[3]
        val fractionMs = when (fractionRaw.length) {
            2 -> (fractionRaw.toLongOrNull() ?: 0L) * 10
            3 -> fractionRaw.toLongOrNull() ?: 0L
            else -> 0L
        }
        sequenceOf(LyricLine((minutes * 60 + seconds) * 1000 + fractionMs, match.groupValues[4].trim()))
    }.sortedBy { it.timeMs }.toList()
}
