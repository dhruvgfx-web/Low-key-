package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.browser.customtabs.CustomTabsIntent
import com.example.BuildConfig
import com.example.model.CloudPlaylist
import com.example.model.CloudSyncStatus
import com.example.model.CloudTrack
import com.example.model.PlaylistSource
import com.example.model.SpotifyProfile
import com.example.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

data class SpotifyImportedData(
    val profile: SpotifyProfile,
    val playlists: List<Pair<CloudPlaylist, List<CloudTrack>>>,
    val savedTracks: List<CloudTrack>
)

class SpotifyAuthManager(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    private val prefs = context.getSharedPreferences("aura_spotify_pkce", Context.MODE_PRIVATE)
    val redirectUri = "auramusic://callback"

    val clientId: String
        get() = try {
            BuildConfig.SPOTIFY_CLIENT_ID.trim()
        } catch (_: Exception) {
            ""
        }

    val isConfigured: Boolean
        get() = clientId.isNotBlank() && clientId != "YOUR_SPOTIFY_CLIENT_ID"

    val isConnected: Boolean
        get() = !prefs.getString("access_token", null).isNullOrBlank()

    fun getSavedDisplayName(): String = prefs.getString("display_name", "").orEmpty()

    fun disconnect() {
        prefs.edit().clear().apply()
    }

    fun startOAuthFlow(): Result<Unit> {
        if (!isConfigured) {
            return Result.failure(
                IllegalStateException(
                    "Add SPOTIFY_CLIENT_ID in the AI Studio Secrets panel (redirect URI: $redirectUri) to enable real Spotify OAuth."
                )
            )
        }
        return runCatching {
            val verifier = generateCodeVerifier()
            val challenge = generateCodeChallenge(verifier)
            val state = generateCodeVerifier().take(24)
            prefs.edit()
                .putString("code_verifier", verifier)
                .putString("oauth_state", state)
                .apply()

            val scopes = listOf(
                "user-read-private",
                "user-read-email",
                "playlist-read-private",
                "playlist-read-collaborative",
                "user-library-read",
                "user-top-read"
            ).joinToString(" ")

            val authUri = Uri.Builder()
                .scheme("https")
                .authority("accounts.spotify.com")
                .path("authorize")
                .appendQueryParameter("client_id", clientId)
                .appendQueryParameter("response_type", "code")
                .appendQueryParameter("redirect_uri", redirectUri)
                .appendQueryParameter("code_challenge_method", "S256")
                .appendQueryParameter("code_challenge", challenge)
                .appendQueryParameter("scope", scopes)
                .appendQueryParameter("state", state)
                .build()

            val customTabs = CustomTabsIntent.Builder().setShowTitle(true).build()
            customTabs.launchUrl(context, authUri)
        }
    }

    suspend fun handleAuthCallback(uri: Uri): Result<SpotifyProfile> = withContext(Dispatchers.IO) {
        runCatching {
            val error = uri.getQueryParameter("error")
            if (!error.isNullOrBlank()) {
                throw IllegalStateException("Spotify sign-in denied: $error")
            }
            val code = uri.getQueryParameter("code")
                ?: throw IllegalStateException("Missing Spotify authorization code.")
            val expectedState = prefs.getString("oauth_state", null)
            val returnedState = uri.getQueryParameter("state")
            if (!expectedState.isNullOrBlank() && expectedState != returnedState) {
                throw IllegalStateException("Spotify state validation failed.")
            }
            val verifier = prefs.getString("code_verifier", null)
                ?: throw IllegalStateException("Missing PKCE verifier; restart Spotify connect.")

            val form = FormBody.Builder()
                .add("client_id", clientId)
                .add("grant_type", "authorization_code")
                .add("code", code)
                .add("redirect_uri", redirectUri)
                .add("code_verifier", verifier)
                .build()

            val tokenReq = Request.Builder()
                .url("https://accounts.spotify.com/api/token")
                .post(form)
                .build()

            val accessToken = client.newCall(tokenReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Spotify token exchange failed (HTTP ${resp.code})")
                }
                val json = JSONObject(body)
                val token = json.getString("access_token")
                val refresh = json.optString("refresh_token")
                prefs.edit()
                    .putString("access_token", token)
                    .putString("refresh_token", refresh)
                    .apply()
                token
            }

            val profile = fetchUserProfile(accessToken)
            prefs.edit().putString("display_name", profile.displayName).apply()
            profile
        }
    }

    suspend fun syncLibraryFromSpotify(): Result<SpotifyImportedData> = withContext(Dispatchers.IO) {
        runCatching {
            val token = prefs.getString("access_token", null)
                ?: throw IllegalStateException("Connect your Spotify account first.")
            val profile = fetchUserProfile(token)
            val savedTracks = fetchSavedTracks(token)
            val playlists = fetchPlaylistsWithTracks(token)
            SpotifyImportedData(profile, playlists, savedTracks)
        }
    }

    private fun fetchUserProfile(token: String): SpotifyProfile {
        val json = getJson("https://api.spotify.com/v1/me", token)
        val images = json.optJSONArray("images")
        val avatar = if (images != null && images.length() > 0) {
            images.optJSONObject(0)?.optString("url").orEmpty()
        } else ""
        return SpotifyProfile(
            id = json.optString("id"),
            displayName = json.optString("display_name").ifBlank { "Spotify User" },
            email = json.optString("email"),
            imageUrl = avatar
        )
    }

    private fun fetchSavedTracks(token: String): List<CloudTrack> {
        val json = getJson("https://api.spotify.com/v1/me/tracks?limit=25", token)
        val items = json.optJSONArray("items") ?: return emptyList()
        return buildList {
            for (i in 0 until items.length()) {
                val trackObj = items.optJSONObject(i)?.optJSONObject("track") ?: continue
                parseSpotifyTrack(trackObj)?.let(::add)
            }
        }
    }

    private fun fetchPlaylistsWithTracks(token: String): List<Pair<CloudPlaylist, List<CloudTrack>>> {
        val json = getJson("https://api.spotify.com/v1/me/playlists?limit=10", token)
        val items = json.optJSONArray("items") ?: return emptyList()
        return buildList {
            for (i in 0 until items.length()) {
                val pl = items.optJSONObject(i) ?: continue
                val plId = pl.optString("id")
                val name = pl.optString("name").ifBlank { "Spotify Playlist" }
                val desc = pl.optString("description")
                val images = pl.optJSONArray("images")
                val cover = if (images != null && images.length() > 0) {
                    images.optJSONObject(0)?.optString("url").orEmpty()
                } else ""
                val tracksJson = getJson("https://api.spotify.com/v1/playlists/$plId/tracks?limit=25", token)
                val tItems = tracksJson.optJSONArray("items")
                val tracks = buildList {
                    if (tItems != null) {
                        for (j in 0 until tItems.length()) {
                            val tObj = tItems.optJSONObject(j)?.optJSONObject("track") ?: continue
                            parseSpotifyTrack(tObj)?.let(::add)
                        }
                    }
                }
                add(
                    CloudPlaylist(
                        name = name,
                        description = desc.ifBlank { "Synced from Spotify" },
                        coverUrl = cover,
                        source = PlaylistSource.SPOTIFY.name,
                        moodTag = "Spotify Sync"
                    ) to tracks
                )
            }
        }
    }

    private fun parseSpotifyTrack(trackObj: JSONObject): CloudTrack? {
        val id = trackObj.optString("id")
        val title = trackObj.optString("name")
        if (id.isBlank() || title.isBlank()) return null
        val artists = trackObj.optJSONArray("artists")
        val artist = if (artists != null && artists.length() > 0) {
            (0 until artists.length()).joinToString(", ") {
                artists.optJSONObject(it)?.optString("name").orEmpty()
            }.ifBlank { "Unknown Artist" }
        } else "Unknown Artist"
        val albumObj = trackObj.optJSONObject("album")
        val album = albumObj?.optString("name").orEmpty()
        val images = albumObj?.optJSONArray("images")
        val art = if (images != null && images.length() > 0) {
            images.optJSONObject(0)?.optString("url").orEmpty()
        } else ""
        val previewUrl = trackObj.optString("preview_url").takeUnless { it == "null" }.orEmpty()
        val spotifyUri = trackObj.optJSONObject("external_urls")?.optString("spotify")
            ?.ifBlank { "https://open.spotify.com/track/$id" }
            ?: "https://open.spotify.com/track/$id"
        return CloudTrack(
            title = title,
            artist = artist,
            album = album,
            genre = "Spotify",
            durationMs = trackObj.optLong("duration_ms", 180_000L),
            source = TrackSource.SPOTIFY.name,
            streamOrUri = previewUrl.ifBlank { spotifyUri },
            artworkUrl = art,
            cloudSyncStatus = CloudSyncStatus.LINKED.name,
            externalId = id
        )
    }

    private fun getJson(url: String, token: String): JSONObject {
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Spotify API returned HTTP ${resp.code}")
            }
            return JSONObject(resp.body?.string().orEmpty().ifBlank { "{}" })
        }
    }

    private fun generateCodeVerifier(): String {
        val bytes = ByteArray(48)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun generateCodeChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }
}
