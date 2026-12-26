package com.example.data

import android.content.SharedPreferences
import com.example.model.AudioPreset
import com.example.model.CloudPlaylist
import com.example.model.CloudTrack
import com.example.model.ListeningLog
import org.json.JSONArray
import org.json.JSONObject

/**
 * Isolated local persistence for Guest Mode (`lowkey_guest_prefs`).
 * Stores likes, recently played tracks, custom playlists, listening stats,
 * Audio Lab presets, and last played track without touching Firestore.
 */
class GuestLocalStore(private val prefs: SharedPreferences) {

    fun loadTracks(): List<CloudTrack> = runCatching {
        val raw = prefs.getString(KEY_TRACKS, null) ?: return emptyList()
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(trackFromJson(o))
            }
        }
    }.getOrDefault(emptyList())

    fun saveTracks(tracks: List<CloudTrack>) {
        runCatching {
            val arr = JSONArray()
            tracks.take(150).forEach { arr.put(trackToJson(it)) }
            prefs.edit().putString(KEY_TRACKS, arr.toString()).apply()
        }
    }

    fun loadPlaylists(): List<CloudPlaylist> = runCatching {
        val raw = prefs.getString(KEY_PLAYLISTS, null) ?: return emptyList()
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val ids = o.optJSONArray("trackIds")?.let { j ->
                    List(j.length()) { idx -> j.optString(idx) }.filter { it.isNotBlank() }
                } ?: emptyList()
                add(
                    CloudPlaylist(
                        id = o.optString("id"),
                        userId = o.optString("userId"),
                        name = o.optString("name"),
                        description = o.optString("description"),
                        coverUrl = o.optString("coverUrl"),
                        source = o.optString("source", "CUSTOM"),
                        trackIds = ids,
                        moodTag = o.optString("moodTag")
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    fun savePlaylists(playlists: List<CloudPlaylist>) {
        runCatching {
            val arr = JSONArray()
            playlists.take(50).forEach { pl ->
                val ids = JSONArray().apply { pl.trackIds.forEach { put(it) } }
                arr.put(
                    JSONObject().apply {
                        put("id", pl.id)
                        put("userId", pl.userId)
                        put("name", pl.name)
                        put("description", pl.description)
                        put("coverUrl", pl.coverUrl)
                        put("source", pl.source)
                        put("trackIds", ids)
                        put("moodTag", pl.moodTag)
                    }
                )
            }
            prefs.edit().putString(KEY_PLAYLISTS, arr.toString()).apply()
        }
    }

    fun loadLogs(): List<ListeningLog> = runCatching {
        val raw = prefs.getString(KEY_LOGS, null) ?: return emptyList()
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    ListeningLog(
                        id = o.optString("id"),
                        userId = o.optString("userId"),
                        trackId = o.optString("trackId"),
                        title = o.optString("title"),
                        artist = o.optString("artist"),
                        genre = o.optString("genre"),
                        durationPlayedMs = o.optLong("durationPlayedMs", 0L)
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    fun saveLogs(logs: List<ListeningLog>) {
        runCatching {
            val arr = JSONArray()
            logs.take(80).forEach { l ->
                arr.put(
                    JSONObject().apply {
                        put("id", l.id)
                        put("userId", l.userId)
                        put("trackId", l.trackId)
                        put("title", l.title)
                        put("artist", l.artist)
                        put("genre", l.genre)
                        put("durationPlayedMs", l.durationPlayedMs)
                    }
                )
            }
            prefs.edit().putString(KEY_LOGS, arr.toString()).apply()
        }
    }

    fun loadAudioPreset(): AudioPreset? = runCatching {
        val raw = prefs.getString(KEY_AUDIO_PRESET, null) ?: return null
        val o = JSONObject(raw)
        val bands = o.optJSONArray("bandLevelsMb")?.let { j ->
            List(j.length()) { idx -> j.optLong(idx, 0L) }
        } ?: listOf(0L, 0L, 0L, 0L, 0L)
        AudioPreset(
            id = o.optString("id", "local_preset"),
            name = o.optString("name", "Flat Reference"),
            bandLevelsMb = bands,
            bassBoostStrength = o.optLong("bassBoostStrength", 0L),
            virtualizerStrength = o.optLong("virtualizerStrength", 0L),
            playbackSpeed = o.optDouble("playbackSpeed", 1.0),
            playbackPitch = o.optDouble("playbackPitch", 1.0),
            spatial8dEnabled = o.optBoolean("spatial8dEnabled", false),
            crossfadeSec = o.optLong("crossfadeSec", 4L),
            vinylCrackleEnabled = o.optBoolean("vinylCrackleEnabled", false),
            headphoneProfile = o.optString("headphoneProfile", "Flat Studio")
        )
    }.getOrNull()

    fun saveAudioPreset(preset: AudioPreset) {
        runCatching {
            val bands = JSONArray().apply { preset.bandLevelsMb.forEach { put(it) } }
            val o = JSONObject().apply {
                put("id", preset.id)
                put("name", preset.name)
                put("bandLevelsMb", bands)
                put("bassBoostStrength", preset.bassBoostStrength)
                put("virtualizerStrength", preset.virtualizerStrength)
                put("playbackSpeed", preset.playbackSpeed)
                put("playbackPitch", preset.playbackPitch)
                put("spatial8dEnabled", preset.spatial8dEnabled)
                put("crossfadeSec", preset.crossfadeSec)
                put("vinylCrackleEnabled", preset.vinylCrackleEnabled)
                put("headphoneProfile", preset.headphoneProfile)
            }
            prefs.edit().putString(KEY_AUDIO_PRESET, o.toString()).apply()
        }
    }

    fun loadLastTrack(): CloudTrack? = runCatching {
        val raw = prefs.getString(KEY_LAST_TRACK, null) ?: return null
        trackFromJson(JSONObject(raw))
    }.getOrNull()

    fun saveLastTrack(track: CloudTrack) {
        runCatching {
            prefs.edit().putString(KEY_LAST_TRACK, trackToJson(track).toString()).apply()
        }
    }

    fun loadTasteJson(): String? = prefs.getString(KEY_TASTE_DNA, null)

    fun saveTasteJson(json: String) {
        prefs.edit().putString(KEY_TASTE_DNA, json).apply()
    }

    private fun trackToJson(t: CloudTrack) = JSONObject().apply {
        put("id", t.id)
        put("userId", t.userId)
        put("title", t.title)
        put("artist", t.artist)
        put("album", t.album)
        put("genre", t.genre)
        put("durationMs", t.durationMs)
        put("source", t.source)
        put("streamOrUri", t.streamOrUri)
        put("artworkUrl", t.artworkUrl)
        put("favorite", t.favorite)
        put("playCount", t.playCount)
        put("localFolderLabel", t.localFolderLabel)
        put("cloudSyncStatus", t.cloudSyncStatus)
        put("externalId", t.externalId)
    }

    private fun trackFromJson(o: JSONObject) = CloudTrack(
        id = o.optString("id"),
        userId = o.optString("userId"),
        title = o.optString("title"),
        artist = o.optString("artist"),
        album = o.optString("album"),
        genre = o.optString("genre"),
        durationMs = o.optLong("durationMs", 0L),
        source = o.optString("source", "AUDIUS"),
        streamOrUri = o.optString("streamOrUri"),
        artworkUrl = o.optString("artworkUrl"),
        favorite = o.optBoolean("favorite", false),
        playCount = o.optLong("playCount", 0L),
        localFolderLabel = o.optString("localFolderLabel"),
        cloudSyncStatus = o.optString("cloudSyncStatus", "METADATA_ONLY"),
        externalId = o.optString("externalId")
    )

    companion object {
        private const val KEY_TRACKS = "guest_tracks_json"
        private const val KEY_PLAYLISTS = "guest_playlists_json"
        private const val KEY_LOGS = "guest_logs_json"
        private const val KEY_AUDIO_PRESET = "guest_audio_preset_json"
        private const val KEY_LAST_TRACK = "guest_last_track_json"
        private const val KEY_TASTE_DNA = "lowkey_taste_dna_json"
    }
}
