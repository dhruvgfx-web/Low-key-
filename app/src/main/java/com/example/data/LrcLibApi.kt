package com.example.data

import com.example.model.LyricLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class LrcLyricsPayload(
    val syncedLrc: String,
    val plainLyrics: String,
    val lines: List<LyricLine>
)

class LrcLibApi(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private val userAgent = "AuraMusicStudio/1.0 (https://auramusic.app)"

    suspend fun fetchLyrics(
        trackName: String,
        artistName: String,
        albumName: String = "",
        durationMs: Long = 0L
    ): Result<LrcLyricsPayload?> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTrack = trackName.replace(Regex("\\(.*?\\)|\\[.*?]"), "").trim().ifBlank { trackName.trim() }
            val cleanArtist = artistName.trim()
            if (cleanTrack.isBlank()) return@runCatching null

            // 1. Exact get lookup
            val exactUrl = buildString {
                append("https://lrclib.net/api/get?track_name=")
                append(URLEncoder.encode(cleanTrack, "UTF-8"))
                append("&artist_name=")
                append(URLEncoder.encode(cleanArtist, "UTF-8"))
                if (albumName.isNotBlank()) {
                    append("&album_name=")
                    append(URLEncoder.encode(albumName, "UTF-8"))
                }
                if (durationMs > 1000L) {
                    append("&duration=${durationMs / 1000L}")
                }
            }
            fetchSingle(exactUrl)?.let { return@runCatching it }

            // 2. Fuzzy search fallback
            val q = URLEncoder.encode("$cleanTrack $cleanArtist".trim(), "UTF-8")
            val searchUrl = "https://lrclib.net/api/search?q=$q"
            fetchFromSearch(searchUrl)
        }
    }

    private fun fetchSingle(url: String): LrcLyricsPayload? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "application/json")
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) return@use null
            val json = JSONObject(body)
            parseRecord(json)
        }
    }

    private fun fetchFromSearch(url: String): LrcLyricsPayload? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "application/json")
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) return@use null
            val arr = JSONArray(body)
            var fallbackPlain: LrcLyricsPayload? = null
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val parsed = parseRecord(obj) ?: continue
                if (parsed.syncedLrc.isNotBlank() && parsed.lines.isNotEmpty()) {
                    return@use parsed
                }
                if (fallbackPlain == null && parsed.plainLyrics.isNotBlank()) {
                    fallbackPlain = parsed
                }
            }
            fallbackPlain
        }
    }

    private fun parseRecord(json: JSONObject): LrcLyricsPayload? {
        val synced = json.optString("syncedLyrics").takeUnless { it == "null" }.orEmpty()
        val plain = json.optString("plainLyrics").takeUnless { it == "null" }.orEmpty()
        if (synced.isBlank() && plain.isBlank()) return null
        val lines = parseLrc(synced).ifEmpty {
            plain.lines()
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .mapIndexed { idx, line -> LyricLine(idx * 4000L, line) }
        }
        return LrcLyricsPayload(syncedLrc = synced, plainLyrics = plain, lines = lines)
    }

    companion object {
        private val LRC_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?](.*)""")

        fun parseLrc(lrc: String): List<LyricLine> {
            if (lrc.isBlank()) return emptyList()
            return lrc.lines().mapNotNull { raw ->
                val match = LRC_REGEX.find(raw.trim()) ?: return@mapNotNull null
                val mins = match.groupValues[1].toLongOrNull() ?: 0L
                val secs = match.groupValues[2].toLongOrNull() ?: 0L
                val fracRaw = match.groupValues[3]
                val ms = when (fracRaw.length) {
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    3 -> fracRaw.toLongOrNull() ?: 0L
                    else -> 0L
                }
                val text = match.groupValues[4].trim()
                if (text.isBlank()) return@mapNotNull null
                LyricLine(timeMs = mins * 60_000L + secs * 1000L + ms, text = text)
            }.sortedBy { it.timeMs }
        }
    }
}
