package com.example.data

import com.example.model.CloudSyncStatus
import com.example.model.CloudTrack
import com.example.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class AudiusApi(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    private val appName = "AuraMusicStudio"
    private val baseUrl = "https://api.audius.co/v1"

    suspend fun getTrendingTracks(genre: String? = null, limit: Int = 20): Result<List<CloudTrack>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val genreParam = if (!genre.isNullOrBlank() && !genre.equals("All", true)) {
                    "&genre=${URLEncoder.encode(genre, "UTF-8")}"
                } else ""
                val url = "$baseUrl/tracks/trending?app_name=$appName&limit=$limit$genreParam"
                fetchTrackList(url)
            }
        }

    suspend fun searchTracks(query: String, limit: Int = 20): Result<List<CloudTrack>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = query.trim()
                if (trimmed.isBlank()) return@runCatching emptyList()
                val encoded = URLEncoder.encode(trimmed, "UTF-8")
                val url = "$baseUrl/tracks/search?query=$encoded&app_name=$appName&limit=$limit"
                fetchTrackList(url)
            }
        }

    fun streamUrlFor(trackId: String): String =
        "$baseUrl/tracks/$trackId/stream?app_name=$appName"

    private fun fetchTrackList(url: String): List<CloudTrack> {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "$appName/1.0")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Audius API error HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return emptyList()
            val root = JSONObject(body)
            val data = root.optJSONArray("data") ?: return emptyList()
            val results = mutableListOf<CloudTrack>()
            for (i in 0 until data.length()) {
                val item = data.optJSONObject(i) ?: continue
                val id = item.optString("id").orEmpty()
                if (id.isBlank()) continue
                val title = item.optString("title").ifBlank { "Untitled Track" }
                val userObj = item.optJSONObject("user")
                val artist = userObj?.optString("name").orEmpty().ifBlank { "Independent Artist" }
                val genre = item.optString("genre").orEmpty().ifBlank { "Electronic" }
                val durationSec = item.optLong("duration", 180L)
                val artworkObj = item.optJSONObject("artwork")
                val artwork = artworkObj?.optString("480x480")
                    ?.ifBlank { artworkObj.optString("150x150") }
                    ?.ifBlank { artworkObj.optString("1000x1000") }
                    .orEmpty()
                results.add(
                    CloudTrack(
                        title = title,
                        artist = artist,
                        album = item.optString("mood").orEmpty().ifBlank { genre },
                        genre = genre,
                        durationMs = durationSec * 1000L,
                        source = TrackSource.AUDIUS.name,
                        streamOrUri = streamUrlFor(id),
                        artworkUrl = artwork,
                        cloudSyncStatus = CloudSyncStatus.SYNCED.name,
                        externalId = id
                    )
                )
            }
            return results
        }
    }
}
