package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

data class ImportedLineTrack(
    val title: String,
    val artist: String
)

class IntegrationsHelper(
    private val client: OkHttpClient = OkHttpClient()
) {
    val hasLastFmKey: Boolean
        get() = try {
            val k = BuildConfig.LASTFM_API_KEY.trim()
            k.isNotBlank() && k != "YOUR_LASTFM_API_KEY"
        } catch (_: Exception) {
            false
        }

    suspend fun fetchListenBrainzRecentListens(username: String, count: Int = 15): Result<List<ImportedLineTrack>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanUser = username.trim()
                if (cleanUser.isBlank()) throw IllegalStateException("Enter a ListenBrainz username first.")
                val encodedUser = URLEncoder.encode(cleanUser, "UTF-8")
                val safeCount = count.coerceIn(1, 50)
                val url = "https://api.listenbrainz.org/1/user/$encodedUser/listens?count=$safeCount"
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("ListenBrainz HTTP ${resp.code} — check username exists & is public.")
                    }
                    val root = JSONObject(resp.body?.string().orEmpty())
                    val listens = root.optJSONObject("payload")?.optJSONArray("listens")
                        ?: return@use emptyList()
                    buildList {
                        for (i in 0 until listens.length()) {
                            val meta = listens.optJSONObject(i)?.optJSONObject("track_metadata") ?: continue
                            val name = meta.optString("track_name").trim()
                            val artist = meta.optString("artist_name").trim()
                            if (name.isNotBlank()) add(ImportedLineTrack(name, artist.ifBlank { "Unknown" }))
                        }
                    }.distinctBy { "${it.title.lowercase()}|${it.artist.lowercase()}" }
                }
            }
        }

    suspend fun fetchLastFmTopTrackHint(username: String): Result<List<ImportedLineTrack>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!hasLastFmKey) {
                    throw IllegalStateException("Last.fm requires a paid Pro account for new API keys. Use free ListenBrainz instead!")
                }
                val encodedUser = URLEncoder.encode(username.trim(), "UTF-8")
                val url = "https://ws.audioscrobbler.com/2.0/?method=user.getrecenttracks&user=$encodedUser&api_key=${BuildConfig.LASTFM_API_KEY}&format=json&limit=15"
                val req = Request.Builder().url(url).build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("Last.fm HTTP ${resp.code}")
                    val root = JSONObject(resp.body?.string().orEmpty())
                    val tracks = root.optJSONObject("recenttracks")?.optJSONArray("track")
                        ?: return@use emptyList()
                    buildList {
                        for (i in 0 until tracks.length()) {
                            val obj = tracks.optJSONObject(i) ?: continue
                            val name = obj.optString("name").trim()
                            val artist = obj.optJSONObject("artist")?.optString("#text").orEmpty().trim()
                            if (name.isNotBlank()) add(ImportedLineTrack(name, artist.ifBlank { "Unknown" }))
                        }
                    }
                }
            }
        }

    /**
     * Parses pasted text lists ("Artist - Title"), M3U/M3U8 EXTINF entries, or CSV rows.
     */
    fun parsePlaylistText(raw: String): List<ImportedLineTrack> {
        val out = mutableListOf<ImportedLineTrack>()
        raw.lines().map { it.trim() }.filter { it.isNotBlank() }.forEach { line ->
            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    val afterComma = line.substringAfter(",", "").trim()
                    if (afterComma.contains("-")) {
                        val artist = afterComma.substringBefore("-").trim()
                        val title = afterComma.substringAfter("-").trim()
                        if (title.isNotBlank()) out.add(ImportedLineTrack(title, artist.ifBlank { "Unknown" }))
                    }
                }
                line.startsWith("#") || line.startsWith("http", ignoreCase = true) -> Unit
                line.contains(",") -> {
                    val parts = line.split(",").map { it.trim().trim('"') }
                    if (parts.size >= 2 && !parts[0].equals("title", true)) {
                        out.add(ImportedLineTrack(title = parts[0], artist = parts[1].ifBlank { "Unknown" }))
                    }
                }
                line.contains(" - ") -> {
                    val left = line.substringBefore(" - ").trim()
                    val right = line.substringAfter(" - ").trim()
                    if (right.isNotBlank()) out.add(ImportedLineTrack(title = right, artist = left.ifBlank { "Unknown" }))
                }
                else -> out.add(ImportedLineTrack(title = line, artist = "Unknown Artist"))
            }
        }
        return out.distinctBy { "${it.title.lowercase()}|${it.artist.lowercase()}" }.take(50)
    }

    fun formatDiscordPresenceText(title: String, artist: String, templateName: String, customNote: String): String =
        "Listening to $title — $artist • $templateName Skin on Lowkey${if (customNote.isNotBlank()) " | $customNote" else ""}"
}
